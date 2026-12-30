package br.com.fpagency.fpedit.feature.auth

import android.content.Context
import br.com.fpagency.fpedit.core.auth.AuthErrorKind
import br.com.fpagency.fpedit.core.auth.AuthException
import br.com.fpagency.fpedit.core.auth.AuthMethod
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.auth.GoogleSignInCancelledException
import br.com.fpagency.fpedit.core.auth.GoogleSignInHelper
import br.com.fpagency.fpedit.core.auth.UserProfile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    private val lastAuthMethodFlow = MutableStateFlow<AuthMethod?>(null)
    private val sessionNoticeFlow = MutableStateFlow<String?>(null)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val googleSignInHelper: GoogleSignInHelper = mockk(relaxed = true)
    private val activityContext: Context = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.authState } returns authStateFlow
        every { authRepository.lastAuthMethod } returns lastAuthMethodFlow
        every { authRepository.sessionNotice } returns sessionNoticeFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `observes persisted lastAuthMethod without marking user authenticated`() = runTest {
        lastAuthMethodFlow.value = AuthMethod.GOOGLE

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)

        assertEquals(AuthMethod.GOOGLE, viewModel.uiState.value.lastAuthMethod)
        assertFalse(viewModel.uiState.value.authSucceeded)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `consumes expired session notice and surfaces warning feedback once`() = runTest {
        sessionNoticeFlow.value = "Sua sessão expirou. Entre novamente para continuar."

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)

        assertEquals(
            "Sua sessão expirou. Entre novamente para continuar.",
            viewModel.uiState.value.feedback?.message
        )
        assertEquals(AuthFeedbackKind.Warning, viewModel.uiState.value.feedback?.kind)
        verify(exactly = 1) { authRepository.clearSessionNotice() }
    }

    @Test
    fun `returning to Unauthenticated after sign out resets authSucceeded, password, and isBusy`() = runTest {
        val profile = UserProfile(uid = "uid-1", email = "ana@fpagency.com.br", displayName = "Ana")
        coEvery { authRepository.signInWithEmail("ana@fpagency.com.br", "secret123") } returns Result.success(profile)

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("ana@fpagency.com.br")
        viewModel.onPasswordChange("secret123")
        viewModel.signInWithEmail()

        assertTrue(viewModel.uiState.value.authSucceeded)
        assertTrue(viewModel.uiState.value.isBusy)

        authStateFlow.value = AuthState.Authenticated(profile)
        authStateFlow.value = AuthState.Unauthenticated

        assertFalse(viewModel.uiState.value.authSucceeded)
        assertFalse(viewModel.uiState.value.isBusy)
        assertEquals("", viewModel.uiState.value.password)
    }

    @Test
    fun `signInWithEmail delegates trimmed email and marks authSucceeded on success`() = runTest {
        val profile = UserProfile(uid = "uid-1", email = "ana@fpagency.com.br", displayName = "Ana")
        coEvery { authRepository.signInWithEmail("ana@fpagency.com.br", "secret123") } returns Result.success(profile)

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("  ana@fpagency.com.br  ")
        viewModel.onPasswordChange("secret123")
        viewModel.signInWithEmail()

        coVerify(exactly = 1) { authRepository.signInWithEmail("ana@fpagency.com.br", "secret123") }
        assertFalse(viewModel.uiState.value.isEmailLoading)
        assertTrue(viewModel.uiState.value.authSucceeded)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `signInWithEmail validates malformed email inline without calling repository`() = runTest {
        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("email-invalido")
        viewModel.onPasswordChange("secret123")
        viewModel.signInWithEmail()

        coVerify(exactly = 0) { authRepository.signInWithEmail(any(), any()) }
        assertEquals("Informe um e-mail válido.", viewModel.uiState.value.emailError)
        assertNull(viewModel.uiState.value.passwordError)
    }

    @Test
    fun `signInWithEmail surfaces safe error message and sanitizes technical leaks`() = runTest {
        coEvery { authRepository.signInWithEmail(any(), any()) } returns
            Result.failure(IllegalStateException("Firebase OAuth SHA-1 mismatch 28444"))

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("ana@fpagency.com.br")
        viewModel.onPasswordChange("wrong")
        viewModel.signInWithEmail()

        assertFalse(viewModel.uiState.value.isEmailLoading)
        assertEquals("Verifique seu e-mail e sua senha.", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `signInWithEmail applies cooldown after repeated invalid credential failures`() = runTest {
        coEvery { authRepository.signInWithEmail(any(), any()) } returns Result.failure(
            AuthException(
                kind = AuthErrorKind.InvalidCredentials,
                userMessage = "Verifique seu e-mail e sua senha.",
                diagnosticCode = "firebase_invalid_credential",
            )
        )

        var now = 1_000L
        val viewModel = LoginViewModel(authRepository, googleSignInHelper).apply {
            nowMsProvider = { now }
        }
        viewModel.onEmailChange("ana@fpagency.com.br")
        viewModel.onPasswordChange("wrong")

        repeat(5) {
            viewModel.signInWithEmail()
        }

        // 6ª tentativa imediata deve ser bloqueada pelo cooldown local
        viewModel.signInWithEmail()

        coVerify(exactly = 5) { authRepository.signInWithEmail("ana@fpagency.com.br", "wrong") }
        assertEquals(AuthFeedbackKind.Warning, viewModel.uiState.value.feedback?.kind)
        assertTrue(viewModel.uiState.value.feedback?.message.orEmpty().contains("Aguarde"))

        // Após expirar o cooldown, permite nova tentativa
        now += 20_000L
        viewModel.signInWithEmail()
        coVerify(exactly = 6) { authRepository.signInWithEmail("ana@fpagency.com.br", "wrong") }
    }

    @Test
    fun `signInWithGoogle exchanges Credential Manager token with Firebase Auth`() = runTest {
        val profile = UserProfile(uid = "uid-g", email = "g@fpagency.com.br", displayName = "Google User")
        coEvery { googleSignInHelper.requestGoogleIdToken(activityContext) } returns Result.success("google-id-token")
        coEvery { authRepository.signInWithGoogleIdToken("google-id-token") } returns Result.success(profile)

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activityContext)

        coVerify(exactly = 1) { authRepository.signInWithGoogleIdToken("google-id-token") }
        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertTrue(viewModel.uiState.value.authSucceeded)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `signInWithGoogle ignores cancellation without setting error`() = runTest {
        coEvery { googleSignInHelper.requestGoogleIdToken(activityContext) } returns
            Result.failure(GoogleSignInCancelledException())

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activityContext)

        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.feedback)
    }

    @Test
    fun `signInWithGoogle falls back to Firebase OAuthProvider when Credential Manager fails with Configuration on Activity`() = runTest {
        val activity: android.app.Activity = mockk(relaxed = true)
        val profile = UserProfile(uid = "uid-oauth", email = "vilma@gmail.com", displayName = "Vilma")
        coEvery { googleSignInHelper.requestGoogleIdToken(activity) } returns Result.failure(
            AuthException(
                kind = AuthErrorKind.Configuration,
                userMessage = "Não foi possível entrar com esta conta Google. Tente novamente ou use e-mail e senha.",
                diagnosticCode = "google_account_reauth_failed",
            )
        )
        coEvery { authRepository.signInWithGoogleOAuthProvider(activity) } returns Result.success(profile)

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activity)

        coVerify(exactly = 1) { authRepository.signInWithGoogleOAuthProvider(activity) }
        assertTrue(viewModel.uiState.value.authSucceeded)
        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `signInWithGoogle does not trigger OAuth fallback on genuine user cancellation`() = runTest {
        val activity: android.app.Activity = mockk(relaxed = true)
        coEvery { googleSignInHelper.requestGoogleIdToken(activity) } returns
            Result.failure(GoogleSignInCancelledException())

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activity)

        coVerify(exactly = 0) { authRepository.signInWithGoogleOAuthProvider(any()) }
        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertNull(viewModel.uiState.value.feedback)
    }

    @Test
    fun `signInWithGoogle surfaces human message when no credentials available`() = runTest {
        coEvery { googleSignInHelper.requestGoogleIdToken(activityContext) } returns Result.failure(
            AuthException(
                kind = AuthErrorKind.NoCredentialsAvailable,
                userMessage = "Não encontramos uma conta Google disponível para entrar.",
                diagnosticCode = "google_no_credential",
            )
        )

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activityContext)

        assertEquals(
            "Não encontramos uma conta Google disponível para entrar.",
            viewModel.uiState.value.errorMessage
        )
    }

    @Test
    fun `sendPasswordReset validates email inside dialog before closing`() = runTest {
        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.openForgotPasswordDialog()
        viewModel.onForgotPasswordEmailChange("nao-e-email")
        viewModel.sendPasswordReset()

        assertTrue(viewModel.uiState.value.showForgotPasswordDialog)
        assertNotNull(viewModel.uiState.value.forgotPasswordError)
        coVerify(exactly = 0) { authRepository.sendPasswordResetEmail(any()) }
    }

    @Test
    fun `sendPasswordReset pre-fills email and shows confirmation message`() = runTest {
        coEvery { authRepository.sendPasswordResetEmail("ana@fpagency.com.br") } returns Result.success(Unit)

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("ana@fpagency.com.br")
        viewModel.openForgotPasswordDialog()

        assertTrue(viewModel.uiState.value.showForgotPasswordDialog)
        assertEquals("ana@fpagency.com.br", viewModel.uiState.value.forgotPasswordEmail)

        viewModel.sendPasswordReset()

        coVerify(exactly = 1) { authRepository.sendPasswordResetEmail("ana@fpagency.com.br") }
        assertFalse(viewModel.uiState.value.showForgotPasswordDialog)
        assertEquals(AuthFeedbackKind.Success, viewModel.uiState.value.feedback?.kind)
        assertEquals(
            "Enviamos um link de recuperação para ana@fpagency.com.br.",
            viewModel.uiState.value.infoMessage
        )
    }

    @Test
    fun `signInWithGoogle skips doomed OAuth fallback when primary error is hard OAuth SHA-1 misconfiguration`() = runTest {
        val activity: android.app.Activity = mockk(relaxed = true)
        coEvery { googleSignInHelper.requestGoogleIdToken(activity) } returns Result.failure(
            AuthException(
                kind = AuthErrorKind.Configuration,
                userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                diagnosticCode = "google_oauth_configuration_error",
            )
        )

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activity)

        coVerify(exactly = 0) { authRepository.signInWithGoogleOAuthProvider(any()) }
        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertEquals(
            "Não foi possível entrar com o Google. Tente novamente.",
            viewModel.uiState.value.errorMessage,
        )
    }

    @Test
    fun `signInWithGoogle preserves specific primary reauth message when OAuth fallback fails with generic Configuration`() = runTest {
        val activity: android.app.Activity = mockk(relaxed = true)
        coEvery { googleSignInHelper.requestGoogleIdToken(activity) } returns Result.failure(
            AuthException(
                kind = AuthErrorKind.Configuration,
                userMessage = "Não foi possível entrar com esta conta Google. Tente novamente ou use e-mail e senha.",
                diagnosticCode = "google_account_reauth_failed",
            )
        )
        coEvery { authRepository.signInWithGoogleOAuthProvider(activity) } returns Result.failure(
            AuthException(
                kind = AuthErrorKind.Configuration,
                userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                diagnosticCode = "firebase_error_invalid_cert_hash",
            )
        )

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.signInWithGoogle(activity)

        coVerify(exactly = 1) { authRepository.signInWithGoogleOAuthProvider(activity) }
        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertEquals(
            "Não foi possível entrar com esta conta Google. Tente novamente ou use e-mail e senha.",
            viewModel.uiState.value.errorMessage,
        )
    }
}
