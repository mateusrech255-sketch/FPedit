package br.com.fpagency.fpedit.feature.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.GoogleSignInCancelledException
import br.com.fpagency.fpedit.core.auth.GoogleSignInHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignInHelper: GoogleSignInHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, errorMessage = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun signInWithEmail() {
        val current = _uiState.value
        if (current.isBusy) return
        val email = current.email.trim()
        val password = current.password
        if (email.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Preencha seu e-mail e senha.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isEmailLoading = true,
                    errorMessage = null,
                    infoMessage = null
                )
            }
            val result = authRepository.signInWithEmail(email, password)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isEmailLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isEmailLoading = false,
                            errorMessage = error.message ?: "Não foi possível entrar com e-mail e senha."
                        )
                    }
                }
            )
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGoogleLoading = true,
                    errorMessage = null,
                    infoMessage = null
                )
            }

            val tokenResult = googleSignInHelper.requestGoogleIdToken(activityContext)
            tokenResult.fold(
                onSuccess = { idToken ->
                    val authResult = authRepository.signInWithGoogleIdToken(idToken)
                    authResult.fold(
                        onSuccess = {
                            _uiState.update { it.copy(isGoogleLoading = false) }
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isGoogleLoading = false,
                                    errorMessage = error.message ?: "Não foi possível autenticar com o Google."
                                )
                            }
                        }
                    )
                },
                onFailure = { error ->
                    if (error is GoogleSignInCancelledException) {
                        _uiState.update { it.copy(isGoogleLoading = false) }
                    } else {
                        _uiState.update {
                            it.copy(
                                isGoogleLoading = false,
                                errorMessage = error.message ?: "Falha ao entrar com o Google."
                            )
                        }
                    }
                }
            )
        }
    }

    fun openForgotPasswordDialog() {
        _uiState.update {
            it.copy(
                showForgotPasswordDialog = true,
                forgotPasswordEmail = it.email.trim(),
                errorMessage = null
            )
        }
    }

    fun dismissForgotPasswordDialog() {
        if (_uiState.value.isResetPasswordLoading) return
        _uiState.update { it.copy(showForgotPasswordDialog = false) }
    }

    fun onForgotPasswordEmailChange(email: String) {
        _uiState.update { it.copy(forgotPasswordEmail = email) }
    }

    fun sendPasswordReset() {
        val current = _uiState.value
        if (current.isResetPasswordLoading) return
        val email = current.forgotPasswordEmail.trim()
        if (email.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Informe o e-mail da conta para redefinir a senha.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResetPasswordLoading = true,
                    errorMessage = null,
                    infoMessage = null
                )
            }
            val result = authRepository.sendPasswordResetEmail(email)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isResetPasswordLoading = false,
                            showForgotPasswordDialog = false,
                            infoMessage = "Enviamos um e-mail de recuperação para $email."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isResetPasswordLoading = false,
                            showForgotPasswordDialog = false,
                            errorMessage = error.message ?: "Não foi possível enviar o e-mail de recuperação."
                        )
                    }
                }
            )
        }
    }
}
