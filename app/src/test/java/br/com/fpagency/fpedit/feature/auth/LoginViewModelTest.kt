package br.com.fpagency.fpedit.feature.auth

import android.content.Context
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.GoogleSignInCancelledException
import br.com.fpagency.fpedit.core.auth.GoogleSignInHelper
import br.com.fpagency.fpedit.core.auth.UserProfile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val googleSignInHelper: GoogleSignInHelper = mockk(relaxed = true)
    private val activityContext: Context = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `signInWithEmail delegates trimmed email and clears loading on success`() = runTest {
        val profile = UserProfile(uid = "uid-1", email = "ana@fpagency.com.br", displayName = "Ana")
        coEvery { authRepository.signInWithEmail("ana@fpagency.com.br", "secret123") } returns Result.success(profile)

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("  ana@fpagency.com.br  ")
        viewModel.onPasswordChange("secret123")
        viewModel.signInWithEmail()

        coVerify(exactly = 1) { authRepository.signInWithEmail("ana@fpagency.com.br", "secret123") }
        assertFalse(viewModel.uiState.value.isEmailLoading)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `signInWithEmail surfaces error message on failure`() = runTest {
        coEvery { authRepository.signInWithEmail(any(), any()) } returns
            Result.failure(IllegalStateException("E-mail ou senha incorretos."))

        val viewModel = LoginViewModel(authRepository, googleSignInHelper)
        viewModel.onEmailChange("ana@fpagency.com.br")
        viewModel.onPasswordChange("wrong")
        viewModel.signInWithEmail()

        assertFalse(viewModel.uiState.value.isEmailLoading)
        assertEquals("E-mail ou senha incorretos.", viewModel.uiState.value.errorMessage)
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
        assertEquals(
            "Enviamos um e-mail de recuperação para ana@fpagency.com.br.",
            viewModel.uiState.value.infoMessage
        )
    }
}
