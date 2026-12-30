package br.com.fpagency.fpedit.feature.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthErrorKind
import br.com.fpagency.fpedit.core.auth.AuthException
import br.com.fpagency.fpedit.core.auth.AuthMethod
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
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
    private val googleSignInHelper: GoogleSignInHelper,
) : ViewModel() {

    internal var nowMsProvider: () -> Long = { System.currentTimeMillis() }

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var consecutiveEmailFailures = 0
    private var emailCooldownUntilMs = 0L

    init {
        viewModelScope.launch {
            authRepository.authState.collect { state ->
                if (state is AuthState.Unauthenticated) {
                    consecutiveEmailFailures = 0
                    emailCooldownUntilMs = 0L
                    _uiState.update {
                        it.copy(
                            password = "",
                            emailError = null,
                            passwordError = null,
                            isPasswordVisible = false,
                            activeMethodLoading = null,
                            isResetPasswordLoading = false,
                            authSucceeded = false,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            authRepository.lastAuthMethod.collect { method ->
                _uiState.update { it.copy(lastAuthMethod = method) }
            }
        }
        viewModelScope.launch {
            authRepository.sessionNotice.collect { notice ->
                if (!notice.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            feedback = AuthFeedback(
                                message = notice,
                                kind = AuthFeedbackKind.Warning,
                            )
                        )
                    }
                    authRepository.clearSessionNotice()
                }
            }
        }
    }

    fun onEmailChange(email: String) {
        if (email.trim() != _uiState.value.email.trim()) {
            consecutiveEmailFailures = 0
            emailCooldownUntilMs = 0L
        }
        _uiState.update {
            it.copy(
                email = email,
                emailError = null,
                feedback = it.feedback?.takeUnless { fb -> fb.kind == AuthFeedbackKind.Error },
            )
        }
    }

    fun onPasswordChange(password: String) {
        _uiState.update {
            it.copy(
                password = password,
                passwordError = null,
                feedback = it.feedback?.takeUnless { fb -> fb.kind == AuthFeedbackKind.Error },
            )
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun signInWithEmail() {
        val current = _uiState.value
        if (current.isBusy) return

        val nowMs = nowMsProvider()
        if (emailCooldownUntilMs > nowMs) {
            val remainingSeconds = ((emailCooldownUntilMs - nowMs + 999L) / 1000L).coerceAtLeast(1L)
            _uiState.update {
                it.copy(
                    feedback = AuthFeedback(
                        message = "Muitas tentativas seguidas. Aguarde ${remainingSeconds}s para tentar novamente.",
                        kind = AuthFeedbackKind.Warning,
                    )
                )
            }
            return
        }

        val email = current.email.trim()
        val password = current.password
        val emailValidationError = validateEmail(email)
        val passwordValidationError = if (password.isEmpty()) "Informe sua senha." else null

        if (emailValidationError != null || passwordValidationError != null) {
            _uiState.update {
                it.copy(
                    emailError = emailValidationError,
                    passwordError = passwordValidationError,
                    feedback = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeMethodLoading = AuthMethod.EMAIL,
                    emailError = null,
                    passwordError = null,
                    feedback = null,
                )
            }
            val result = authRepository.signInWithEmail(email, password)
            result.fold(
                onSuccess = {
                    consecutiveEmailFailures = 0
                    emailCooldownUntilMs = 0L
                    _uiState.update {
                        it.copy(
                            activeMethodLoading = null,
                            authSucceeded = true,
                            feedback = null,
                        )
                    }
                },
                onFailure = { error ->
                    val authError = error as? AuthException
                    if (authError?.kind == AuthErrorKind.InvalidCredentials ||
                        authError?.kind == AuthErrorKind.AccountNotFound
                    ) {
                        consecutiveEmailFailures++
                        if (consecutiveEmailFailures >= MAX_CONSECUTIVE_FAILURES) {
                            val multiplier = (consecutiveEmailFailures - MAX_CONSECUTIVE_FAILURES + 1).coerceAtMost(4)
                            emailCooldownUntilMs = nowMsProvider() + BASE_COOLDOWN_MS * multiplier
                        }
                    } else if (authError?.kind == AuthErrorKind.TooManyRequests) {
                        emailCooldownUntilMs = nowMsProvider() + SERVER_COOLDOWN_MS
                    }

                    _uiState.update {
                        it.copy(
                            activeMethodLoading = null,
                            feedback = AuthFeedback(
                                message = resolveUserFacingMessage(
                                    error = error,
                                    fallback = "Verifique seu e-mail e sua senha.",
                                ),
                                kind = resolveFeedbackKind(authError?.kind),
                            ),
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
                    activeMethodLoading = AuthMethod.GOOGLE,
                    emailError = null,
                    passwordError = null,
                    feedback = null,
                )
            }

            val tokenResult = googleSignInHelper.requestGoogleIdToken(activityContext)
            tokenResult.fold(
                onSuccess = { idToken ->
                    val authResult = authRepository.signInWithGoogleIdToken(idToken)
                    authResult.fold(
                        onSuccess = {
                            _uiState.update {
                                it.copy(
                                    activeMethodLoading = null,
                                    authSucceeded = true,
                                    feedback = null,
                                )
                            }
                        },
                        onFailure = { error ->
                            val authError = error as? AuthException
                            _uiState.update {
                                it.copy(
                                    activeMethodLoading = null,
                                    feedback = AuthFeedback(
                                        message = resolveUserFacingMessage(
                                            error = error,
                                            fallback = "Não foi possível entrar com o Google. Tente novamente.",
                                        ),
                                        kind = resolveFeedbackKind(authError?.kind),
                                    ),
                                )
                            }
                        }
                    )
                },
                onFailure = { error ->
                    if (error is GoogleSignInCancelledException ||
                        (error as? AuthException)?.kind == AuthErrorKind.Cancelled
                    ) {
                        _uiState.update { it.copy(activeMethodLoading = null) }
                    } else {
                        val authError = error as? AuthException
                        val activity = activityContext.findActivityOrNull()
                        val shouldTryOAuthFallback = authError?.kind in setOf(
                            AuthErrorKind.Configuration,
                            AuthErrorKind.ProviderUnavailable,
                            AuthErrorKind.NoCredentialsAvailable,
                        )
                        if (shouldTryOAuthFallback && activity != null) {
                            val fallbackResult = authRepository.signInWithGoogleOAuthProvider(activity)
                            fallbackResult.fold(
                                onSuccess = {
                                    _uiState.update {
                                        it.copy(
                                            activeMethodLoading = null,
                                            authSucceeded = true,
                                            feedback = null,
                                        )
                                    }
                                },
                                onFailure = { fallbackError ->
                                    if (fallbackError is GoogleSignInCancelledException ||
                                        (fallbackError as? AuthException)?.kind == AuthErrorKind.Cancelled
                                    ) {
                                        _uiState.update { it.copy(activeMethodLoading = null) }
                                    } else {
                                        val fbAuthError = fallbackError as? AuthException
                                        _uiState.update {
                                            it.copy(
                                                activeMethodLoading = null,
                                                feedback = AuthFeedback(
                                                    message = resolveUserFacingMessage(
                                                        error = fallbackError,
                                                        fallback = "Não foi possível entrar com o Google. Tente novamente.",
                                                    ),
                                                    kind = resolveFeedbackKind(fbAuthError?.kind),
                                                ),
                                            )
                                        }
                                    }
                                },
                            )
                        } else {
                            _uiState.update {
                                it.copy(
                                    activeMethodLoading = null,
                                    feedback = AuthFeedback(
                                        message = resolveUserFacingMessage(
                                            error = error,
                                            fallback = "Não foi possível entrar com o Google. Tente novamente.",
                                        ),
                                        kind = resolveFeedbackKind(authError?.kind),
                                    ),
                                )
                            }
                        }
                    }
                }
            )
        }
    }

    fun openForgotPasswordDialog() {
        if (_uiState.value.isBusy) return
        _uiState.update {
            it.copy(
                showForgotPasswordDialog = true,
                forgotPasswordEmail = it.email.trim(),
                forgotPasswordError = null,
            )
        }
    }

    fun dismissForgotPasswordDialog() {
        if (_uiState.value.isResetPasswordLoading) return
        _uiState.update {
            it.copy(
                showForgotPasswordDialog = false,
                forgotPasswordError = null,
            )
        }
    }

    fun onForgotPasswordEmailChange(email: String) {
        _uiState.update {
            it.copy(
                forgotPasswordEmail = email,
                forgotPasswordError = null,
            )
        }
    }

    fun sendPasswordReset() {
        val current = _uiState.value
        if (current.isResetPasswordLoading) return
        val email = current.forgotPasswordEmail.trim()
        val emailValidationError = validateEmail(email)
        if (emailValidationError != null) {
            _uiState.update { it.copy(forgotPasswordError = emailValidationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResetPasswordLoading = true,
                    forgotPasswordError = null,
                    feedback = null,
                )
            }
            val result = authRepository.sendPasswordResetEmail(email)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isResetPasswordLoading = false,
                            showForgotPasswordDialog = false,
                            forgotPasswordError = null,
                            feedback = AuthFeedback(
                                message = "Enviamos um link de recuperação para $email.",
                                kind = AuthFeedbackKind.Success,
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    val authError = error as? AuthException
                    val message = resolveUserFacingMessage(
                        error = error,
                        fallback = "Não foi possível enviar o link de recuperação. Tente novamente.",
                    )
                    if (authError?.kind == AuthErrorKind.Validation || authError?.kind == AuthErrorKind.AccountNotFound) {
                        _uiState.update {
                            it.copy(
                                isResetPasswordLoading = false,
                                forgotPasswordError = message,
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isResetPasswordLoading = false,
                                showForgotPasswordDialog = false,
                                feedback = AuthFeedback(
                                    message = message,
                                    kind = resolveFeedbackKind(authError?.kind),
                                ),
                            )
                        }
                    }
                }
            )
        }
    }

    private fun validateEmail(email: String): String? {
        if (email.isBlank()) return "Informe seu e-mail."
        if (!EMAIL_REGEX.matches(email)) return "Informe um e-mail válido."
        return null
    }

    private fun resolveUserFacingMessage(error: Throwable, fallback: String): String {
        if (error is AuthException) return error.userMessage
        val raw = error.message?.trim().orEmpty()
        if (raw.isBlank()) return fallback
        val lower = raw.lowercase()
        val containsTechnicalDetails = TECHNICAL_LEAK_TOKENS.any { lower.contains(it) }
        return if (containsTechnicalDetails) fallback else raw
    }

    private fun resolveFeedbackKind(kind: AuthErrorKind?): AuthFeedbackKind = when (kind) {
        AuthErrorKind.TooManyRequests,
        AuthErrorKind.SessionExpired,
        AuthErrorKind.Network -> AuthFeedbackKind.Warning
        else -> AuthFeedbackKind.Error
    }

    private tailrec fun Context.findActivityOrNull(): Activity? {
        return when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivityOrNull()
            else -> null
        }
    }

    private companion object {
        const val MAX_CONSECUTIVE_FAILURES = 5
        const val BASE_COOLDOWN_MS = 15_000L
        const val SERVER_COOLDOWN_MS = 30_000L
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        val TECHNICAL_LEAK_TOKENS = listOf(
            "sha-1",
            "sha1",
            "oauth",
            "firebase",
            "google-services",
            "web_client_id",
            "exception",
            "jwt",
            "28444",
            "developer console",
            "stacktrace",
        )
    }
}
