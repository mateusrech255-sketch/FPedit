package br.com.fpagency.fpedit.feature.auth

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isEmailLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val isResetPasswordLoading: Boolean = false,
    val showForgotPasswordDialog: Boolean = false,
    val forgotPasswordEmail: String = "",
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val isBusy: Boolean
        get() = isEmailLoading || isGoogleLoading || isResetPasswordLoading

    val canSubmitEmail: Boolean
        get() = !isBusy && email.isNotBlank() && password.isNotBlank()
}
