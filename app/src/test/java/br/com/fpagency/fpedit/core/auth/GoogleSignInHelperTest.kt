package br.com.fpagency.fpedit.core.auth

import android.content.Context
import android.content.res.Resources
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import br.com.fpagency.fpedit.R
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GoogleSignInHelperTest {

    private val resources: Resources = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true) {
        every { this@mockk.resources } returns this@GoogleSignInHelperTest.resources
        every { packageName } returns "br.com.fpagency.fpedit"
    }

    private val helper = GoogleSignInHelper(context)

    @Test
    fun `missing web client id fails with safe configuration error without technical details`() = runTest {
        every { context.getString(R.string.fp_web_client_id) } returns ""
        every { resources.getIdentifier("default_web_client_id", "string", "br.com.fpagency.fpedit") } returns 0

        val result = helper.requestGoogleIdToken(context)

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Configuration, error.kind)
        assertEquals("google_missing_web_client_id", error.diagnosticCode)
        assertSafeUserMessage(error.userMessage)
    }

    @Test
    fun `cancellation exception maps to GoogleSignInCancelledException`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw GetCredentialCancellationException("Activity is cancelled by the user.")
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is GoogleSignInCancelledException)
    }

    @Test
    fun `gms status 16 cancelled by user maps to GoogleSignInCancelledException`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw GetCredentialCancellationException("[16] Cancelled by user.")
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is GoogleSignInCancelledException)
    }

    @Test
    fun `account reauth failed inside cancellation exception surfaces actionable error instead of silent cancel`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw GetCredentialCancellationException("[16] Account reauth failed.")
        }

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Configuration, error.kind)
        assertEquals("google_account_reauth_failed", error.diagnosticCode)
        assertEquals(
            "Não foi possível entrar com esta conta Google. Tente novamente ou use e-mail e senha.",
            error.userMessage,
        )
        assertSafeUserMessage(error.userMessage)
    }

    @Test
    fun `oauth error inside cancellation exception is not swallowed`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw GetCredentialCancellationException("[28444] Developer console is not set up correctly")
        }

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Configuration, error.kind)
        assertEquals("google_oauth_configuration_error", error.diagnosticCode)
        assertSafeUserMessage(error.userMessage)
    }

    @Test
    fun `no credential without oauth signature maps to NoCredentialsAvailable`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw NoCredentialException("No credentials available")
        }

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.NoCredentialsAvailable, error.kind)
        assertEquals("Não encontramos uma conta Google disponível para entrar.", error.userMessage)
        assertSafeUserMessage(error.userMessage)
    }

    @Test
    fun `oauth developer console 28444 error maps to Configuration without leaking SHA-1 or codes`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw NoCredentialException("[28444] Developer console is not set up correctly for SHA-1")
        }

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Configuration, error.kind)
        assertEquals("google_oauth_configuration_error", error.diagnosticCode)
        assertEquals("Não foi possível entrar com o Google. Tente novamente.", error.userMessage)
        assertSafeUserMessage(error.userMessage)
    }

    @Test
    fun `provider configuration and unsupported exceptions map to ProviderUnavailable`() = runTest {
        val configResult = helper.requestCredentialWithExecutor {
            throw GetCredentialProviderConfigurationException("no provider dependencies found")
        }
        val unsupportedResult = helper.requestCredentialWithExecutor {
            throw GetCredentialUnsupportedException("unsupported")
        }

        assertEquals(AuthErrorKind.ProviderUnavailable, (configResult.exceptionOrNull() as AuthException).kind)
        assertEquals(AuthErrorKind.ProviderUnavailable, (unsupportedResult.exceptionOrNull() as AuthException).kind)
    }

    @Test
    fun `interrupted and IO errors map to Network`() = runTest {
        val interrupted = helper.requestCredentialWithExecutor {
            throw GetCredentialInterruptedException("interrupted")
        }
        val ioFailure = helper.requestCredentialWithExecutor {
            throw IOException("network unreachable")
        }

        assertEquals(AuthErrorKind.Network, (interrupted.exceptionOrNull() as AuthException).kind)
        assertEquals(AuthErrorKind.Network, (ioFailure.exceptionOrNull() as AuthException).kind)
    }

    @Test
    fun `custom credential network error maps to Network`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw GetCredentialCustomException("custom.type", "7: NETWORK_ERROR timeout")
        }

        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Network, error.kind)
        assertEquals("Não foi possível conectar. Verifique sua internet.", error.userMessage)
    }

    @Test
    fun `token parsing exception maps to Configuration without technical message`() = runTest {
        val result = helper.requestCredentialWithExecutor {
            throw GoogleIdTokenParsingException(null)
        }

        val error = result.exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Configuration, error.kind)
        assertSafeUserMessage(error.userMessage)
    }

    @Test
    fun `valid GoogleIdTokenCredential extracts idToken`() = runTest {
        val customCredential: CustomCredential = mockk(relaxed = true)
        every { customCredential.type } returns GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        val response: GetCredentialResponse = mockk {
            every { credential } returns customCredential
        }
        val parsed: GoogleIdTokenCredential = mockk {
            every { idToken } returns "valid-google-id-token"
        }

        mockkObject(GoogleIdTokenCredential.Companion)
        try {
            every { GoogleIdTokenCredential.createFrom(any()) } returns parsed
            val result = helper.requestCredentialWithExecutor { response }

            assertTrue(result.isSuccess)
            assertEquals("valid-google-id-token", result.getOrNull())
        } finally {
            unmockkObject(GoogleIdTokenCredential.Companion)
        }
    }

    private fun assertSafeUserMessage(message: String) {
        val lower = message.lowercase()
        assertFalse("Mensagem não pode expor SHA-1: $message", lower.contains("sha-1") || lower.contains("sha1"))
        assertFalse("Mensagem não pode expor Firebase Console: $message", lower.contains("firebase"))
        assertFalse("Mensagem não pode expor OAuth: $message", lower.contains("oauth"))
        assertFalse("Mensagem não pode expor códigos internos: $message", lower.contains("28444") || lower.contains("[16]"))
        assertFalse("Mensagem não pode expor reauth: $message", lower.contains("reauth"))
        assertFalse("Mensagem não pode expor WEB_CLIENT_ID: $message", lower.contains("web_client_id"))
    }
}
