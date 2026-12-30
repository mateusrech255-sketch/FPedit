package br.com.fpagency.fpedit.core.auth

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import com.google.firebase.auth.GoogleAuthProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseAuthRepositoryTest {

    private val firebaseAuth: FirebaseAuth = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val recruiterProfileDataSource: RecruiterProfileDataSource = mockk()
    private val context: Context = mockk(relaxed = true)

    @Before
    fun setUp() {
        coEvery { recruiterProfileDataSource.fetchProfile(any()) } returns Result.failure(IOException("offline"))
        coEvery { userPreferencesRepository.getSnapshot() } returns UserPreferences()
        every { userPreferencesRepository.lastAuthMethod } returns flowOf(null)
    }

    @Test
    fun `initial state is Authenticated immediately when FirebaseAuth has persisted currentUser`() = runTest {
        val photoUri: Uri = mockk()
        every { photoUri.toString() } returns "https://cdn.fpagency.com.br/avatar.jpg"

        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-99"
        every { firebaseUser.email } returns "recrutador@fpagency.com.br"
        every { firebaseUser.displayName } returns "João Recrutador"
        every { firebaseUser.photoUrl } returns photoUri
        every { firebaseUser.isEmailVerified } returns true
        every { firebaseAuth.currentUser } returns firebaseUser
        coEvery { userPreferencesRepository.getSnapshot() } returns UserPreferences(
            authUid = "uid-99",
            authRole = "Recrutador Sênior"
        )

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )

        val state = repository.authState.value
        assertTrue(state is AuthState.Authenticated)
        val profile = (state as AuthState.Authenticated).profile
        assertEquals("uid-99", profile.uid)
        assertEquals("João Recrutador", profile.displayName)
        assertEquals("https://cdn.fpagency.com.br/avatar.jpg", profile.effectivePhotoUrl)
    }

    @Test
    fun `signInWithEmail succeeds even when recruiter API fails silently and saves EMAIL as lastAuthMethod`() = runTest {
        every { firebaseAuth.currentUser } returns null

        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-1"
        every { firebaseUser.email } returns "ana@fpagency.com.br"
        every { firebaseUser.displayName } returns ""
        every { firebaseUser.photoUrl } returns null

        val authResult: AuthResult = mockk()
        every { authResult.user } returns firebaseUser
        every { firebaseAuth.signInWithEmailAndPassword("ana@fpagency.com.br", "123456") } returns
            Tasks.forResult(authResult)

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )
        val result = repository.signInWithEmail("ana@fpagency.com.br", "123456")

        assertTrue(result.isSuccess)
        val profile = result.getOrThrow()
        assertEquals("ana", profile.displayName)
        coVerify { userPreferencesRepository.saveAuthProfile(profile) }
        coVerify(exactly = 1) { userPreferencesRepository.saveLastAuthMethod(AuthMethod.EMAIL) }
        assertTrue(repository.authState.value is AuthState.Authenticated)
    }

    @Test
    fun `signInWithGoogleIdToken saves GOOGLE as lastAuthMethod on success`() = runTest {
        every { firebaseAuth.currentUser } returns null

        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-g"
        every { firebaseUser.email } returns "g@fpagency.com.br"
        every { firebaseUser.displayName } returns "Gabriel"
        every { firebaseUser.photoUrl } returns null

        val authResult: AuthResult = mockk()
        every { authResult.user } returns firebaseUser
        every { firebaseAuth.signInWithCredential(any()) } returns Tasks.forResult(authResult)

        mockkStatic(GoogleAuthProvider::class)
        try {
            every { GoogleAuthProvider.getCredential("google-jwt", null) } returns mockk(relaxed = true)
            val repository = FirebaseAuthRepository(
                firebaseAuth = firebaseAuth,
                userPreferencesRepository = userPreferencesRepository,
                recruiterProfileDataSource = recruiterProfileDataSource,
                context = context
            )
            val result = repository.signInWithGoogleIdToken("google-jwt")

            assertTrue(result.isSuccess)
            coVerify(exactly = 1) { userPreferencesRepository.saveLastAuthMethod(AuthMethod.GOOGLE) }
        } finally {
            unmockkStatic(GoogleAuthProvider::class)
        }
    }

    @Test
    fun `syncRecruiterProfile updates displayName customPhotoUrl and caches in DataStore`() = runTest {
        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-1"
        every { firebaseUser.email } returns "ana@fpagency.com.br"
        every { firebaseUser.displayName } returns ""
        every { firebaseUser.photoUrl } returns null
        every { firebaseAuth.currentUser } returns firebaseUser

        val tokenResult: GetTokenResult = mockk()
        every { tokenResult.token } returns "jwt-firebase-id-token"
        every { firebaseUser.getIdToken(false) } returns Tasks.forResult(tokenResult)

        coEvery { recruiterProfileDataSource.fetchProfile("jwt-firebase-id-token") } returns Result.success(
            RecruiterProfilePayload(
                nome = "Ana Paula Recrutadora",
                fotoUrl = "https://firebasestorage.googleapis.com/v0/b/fp-agency/o/ana.jpg",
                role = "Recrutadora",
                status = "active"
            )
        )

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )
        val syncResult = repository.syncRecruiterProfile()

        assertTrue(syncResult.isSuccess)
        val updated = syncResult.getOrThrow()
        assertEquals("Ana Paula Recrutadora", updated.displayName)
        assertEquals("Ana Paula Recrutadora", updated.customDisplayName)
        assertEquals("https://firebasestorage.googleapis.com/v0/b/fp-agency/o/ana.jpg", updated.customPhotoUrl)
        assertEquals("https://firebasestorage.googleapis.com/v0/b/fp-agency/o/ana.jpg", updated.effectivePhotoUrl)
        assertEquals("Recrutadora", updated.role)
        coVerify(atLeast = 1) { userPreferencesRepository.saveAuthProfile(updated) }
        assertEquals(AuthState.Authenticated(updated), repository.authState.value)
    }

    @Test
    fun `syncRecruiterProfile revokes session with notice when backend returns forbidden authorization`() = runTest {
        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-1"
        every { firebaseUser.email } returns "ana@fpagency.com.br"
        every { firebaseUser.displayName } returns "Ana"
        every { firebaseAuth.currentUser } returns firebaseUser
        every { firebaseAuth.signOut() } answers {
            every { firebaseAuth.currentUser } returns null
        }

        val tokenResult: GetTokenResult = mockk()
        every { tokenResult.token } returns "jwt-token"
        every { firebaseUser.getIdToken(false) } returns Tasks.forResult(tokenResult)

        coEvery { recruiterProfileDataSource.fetchProfile("jwt-token") } returns
            Result.failure(RecruiterAuthorizationException(httpCode = 403))

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )
        val result = repository.syncRecruiterProfile()

        assertTrue(result.isFailure)
        assertEquals(AuthState.Unauthenticated, repository.authState.value)
        assertEquals("Sua conta não possui acesso ao FPEdit.", repository.sessionNotice.value)

        repository.clearSessionNotice()
        assertNull(repository.sessionNotice.value)
    }

    @Test
    fun `syncRecruiterProfile revokes session when account status is blocked`() = runTest {
        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-2"
        every { firebaseUser.email } returns "blocked@fpagency.com.br"
        every { firebaseUser.displayName } returns "User"
        every { firebaseAuth.currentUser } returns firebaseUser
        every { firebaseAuth.signOut() } answers {
            every { firebaseAuth.currentUser } returns null
        }

        val tokenResult: GetTokenResult = mockk()
        every { tokenResult.token } returns "jwt-token"
        every { firebaseUser.getIdToken(false) } returns Tasks.forResult(tokenResult)

        coEvery { recruiterProfileDataSource.fetchProfile("jwt-token") } returns Result.success(
            RecruiterProfilePayload(nome = "User", status = "blocked")
        )

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )
        val result = repository.syncRecruiterProfile()

        assertTrue(result.isFailure)
        assertEquals(AuthErrorKind.Unauthorized, (result.exceptionOrNull() as AuthException).kind)
        assertEquals(AuthState.Unauthenticated, repository.authState.value)
        assertEquals("Sua conta não possui acesso ao FPEdit.", repository.sessionNotice.value)
    }

    @Test
    fun `signInWithEmail maps Firebase errors to human messages without leaking internal codes`() = runTest {
        every { firebaseAuth.currentUser } returns null
        val invalidCreds: FirebaseAuthInvalidCredentialsException = mockk(relaxed = true) {
            every { errorCode } returns "ERROR_WRONG_PASSWORD"
        }
        val networkErr: FirebaseNetworkException = mockk(relaxed = true)
        val disabledErr: FirebaseAuthInvalidUserException = mockk(relaxed = true) {
            every { errorCode } returns "ERROR_USER_DISABLED"
        }

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )

        every { firebaseAuth.signInWithEmailAndPassword("a@b.com", "bad") } returns Tasks.forException(invalidCreds)
        val r1 = repository.signInWithEmail("a@b.com", "bad").exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.InvalidCredentials, r1.kind)
        assertEquals("Verifique seu e-mail e sua senha.", r1.userMessage)
        assertFalse(r1.userMessage.contains("ERROR_"))

        every { firebaseAuth.signInWithEmailAndPassword("a@b.com", "net") } returns Tasks.forException(networkErr)
        val r2 = repository.signInWithEmail("a@b.com", "net").exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Network, r2.kind)
        assertEquals("Não foi possível conectar. Verifique sua internet.", r2.userMessage)

        every { firebaseAuth.signInWithEmailAndPassword("a@b.com", "dis") } returns Tasks.forException(disabledErr)
        val r3 = repository.signInWithEmail("a@b.com", "dis").exceptionOrNull() as AuthException
        assertEquals(AuthErrorKind.Unauthorized, r3.kind)
        assertEquals("Sua conta não possui acesso ao FPEdit.", r3.userMessage)
    }

    @Test
    fun `getIdToken returns JWT token from current FirebaseUser`() = runTest {
        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-1"
        every { firebaseUser.email } returns "ana@fpagency.com.br"
        every { firebaseUser.displayName } returns "Ana"
        every { firebaseAuth.currentUser } returns firebaseUser

        val tokenResult: GetTokenResult = mockk()
        every { tokenResult.token } returns "jwt-firebase-id-token"
        every { firebaseUser.getIdToken(false) } returns Tasks.forResult(tokenResult)

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )
        val result = repository.getIdToken()

        assertEquals("jwt-firebase-id-token", result.getOrNull())
    }

    @Test
    fun `signOut clears FirebaseAuth session and DataStore auth cache`() = runTest {
        val firebaseUser: FirebaseUser = mockk(relaxed = true)
        every { firebaseUser.uid } returns "uid-1"
        every { firebaseUser.email } returns "ana@fpagency.com.br"
        every { firebaseUser.displayName } returns "Ana"
        every { firebaseAuth.currentUser } returns firebaseUser
        every { firebaseAuth.signOut() } answers {
            every { firebaseAuth.currentUser } returns null
        }

        val repository = FirebaseAuthRepository(
            firebaseAuth = firebaseAuth,
            userPreferencesRepository = userPreferencesRepository,
            recruiterProfileDataSource = recruiterProfileDataSource,
            context = context
        )
        repository.signOut()

        verify(exactly = 1) { firebaseAuth.signOut() }
        coVerify(exactly = 1) { userPreferencesRepository.clearAuthSession() }
        assertEquals(AuthState.Unauthenticated, repository.authState.value)
    }
}
