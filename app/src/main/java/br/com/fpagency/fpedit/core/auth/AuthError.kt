package br.com.fpagency.fpedit.core.auth

import android.util.Log

/**
 * Taxonomia semântica de falhas de autenticação e autorização.
 * Separa validação local, rede, credenciais, autorização, sessão expirada, cancelamento e configuração.
 */
enum class AuthErrorKind {
    Validation,
    Network,
    InvalidCredentials,
    AccountNotFound,
    Unauthorized,
    SessionExpired,
    TooManyRequests,
    AccountCollision,
    Cancelled,
    NoCredentialsAvailable,
    ProviderUnavailable,
    Configuration,
    Unknown,
}

/**
 * Exceção de domínio com mensagem segura para exibição ao usuário ([userMessage])
 * e código interno apenas para diagnóstico ([diagnosticCode]).
 */
class AuthException(
    val kind: AuthErrorKind,
    val userMessage: String,
    val diagnosticCode: String,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

/**
 * Registro diagnóstico seguro para autenticação.
 * Nunca registra senhas, tokens, JWTs ou e-mails de usuários.
 */
object AuthDiagnostics {
    private const val TAG = "FPEditAuth"

    fun logInfo(event: String, detail: String? = null) {
        runCatching {
            val suffix = detail?.let { " | $it" }.orEmpty()
            Log.i(TAG, "[$event]$suffix")
        }
    }

    fun logWarning(
        diagnosticCode: String,
        kind: AuthErrorKind,
        detail: String? = null,
        throwable: Throwable? = null,
    ) {
        runCatching {
            val exceptionName = throwable?.javaClass?.simpleName ?: "none"
            val suffix = detail?.let { " | detail=$it" }.orEmpty()
            Log.w(TAG, "[$diagnosticCode] kind=$kind exception=$exceptionName$suffix")
        }
    }
}
