package br.com.fpagency.fpedit.feature.auth

import androidx.compose.runtime.Immutable
import br.com.fpagency.fpedit.core.auth.AuthMethod

enum class AuthFeedbackKind {
    Error,
    Warning,
    Info,
    Success,
}

@Immutable
data class AuthFeedback(
    val message: String,
    val kind: AuthFeedbackKind,
)

@Immutable
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val isPasswordVisible: Boolean = false,
    val activeMethodLoading: AuthMethod? = null,
    val isResetPasswordLoading: Boolean = false,
    val showForgotPasswordDialog: Boolean = false,
    val forgotPasswordEmail: String = "",
    val forgotPasswordError: String? = null,
    val lastAuthMethod: AuthMethod? = null,
    val feedback: AuthFeedback? = null,
    val authSucceeded: Boolean = false,
) {
    val isEmailLoading: Boolean
        get() = activeMethodLoading == AuthMethod.EMAIL

    val isGoogleLoading: Boolean
        get() = activeMethodLoading == AuthMethod.GOOGLE

    val isBusy: Boolean
        get() = activeMethodLoading != null || isResetPasswordLoading || authSucceeded

    val canSubmitEmail: Boolean
        get() = !isBusy && email.isNotBlank() && password.isNotBlank()

    val errorMessage: String?
        get() = feedback?.takeIf { it.kind == AuthFeedbackKind.Error || it.kind == AuthFeedbackKind.Warning }?.message

    val infoMessage: String?
        get() = feedback?.takeIf { it.kind == AuthFeedbackKind.Info || it.kind == AuthFeedbackKind.Success }?.message
}
