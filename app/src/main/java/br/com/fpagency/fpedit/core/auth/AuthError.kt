package br.com.fpagency.fpedit.core.auth

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import java.security.MessageDigest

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

    /**
     * Registra no Logcat (tag FPEditAuth) o resumo público de assinatura do APK em execução
     * (pacote, flag debuggable e hashes SHA-1/SHA-256 do certificado X.509) para diagnóstico
     * imediato de divergência com o Firebase Console / Google Cloud OAuth.
     */
    fun logSigningCertificateSummary(context: Context) {
        runCatching {
            val pkg = context.packageName
            val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            val pkgInfo = context.packageManager.getPackageInfo(
                pkg,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
            val signingInfo = pkgInfo.signingInfo ?: return
            val signatures = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return
            val sha1 = digestHexColon("SHA-1", certBytes)
            val sha256 = digestHexColon("SHA-256", certBytes)
            Log.w(
                TAG,
                "[apk_signing_fingerprint] package=$pkg debuggable=$debuggable sha1=$sha1 sha256=$sha256",
            )
        }
    }

    private fun digestHexColon(algorithm: String, bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString(":") { b -> "%02X".format(b) }
    }
}
