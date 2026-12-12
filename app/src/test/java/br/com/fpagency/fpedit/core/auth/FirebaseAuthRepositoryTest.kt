package br.com.fpagency.fpedit.core.auth

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    fun `signInWithEmail succeeds even when recruiter API fails silently`() = runTest {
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
        assertTrue(repository.authState.value is AuthState.Authenticated)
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
                role = "Recrutadora"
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
