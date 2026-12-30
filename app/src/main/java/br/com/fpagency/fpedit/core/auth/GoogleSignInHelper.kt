package br.com.fpagency.fpedit.core.auth

import android.content.Context
import android.content.MutableContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import br.com.fpagency.fpedit.R
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class GoogleSignInCancelledException : Exception("Login com o Google cancelado.")

/**
 * Orquestra o fluxo oficial "Sign in with Google" via Android Credential Manager.
 *
 * Usa [GetSignInWithGoogleOption] para o fluxo explícito de botão, conforme a documentação
 * oficial do Google Identity:
 * - Funciona mesmo quando "Google Account Sign-in Prompts" (One Tap) está desativado no aparelho;
 * - Permite adicionar/reautenticar conta Google quando nenhuma credencial está pronta;
 * - Evita falhas conhecidas de TransactionTooLargeException com múltiplas contas no Android 14+;
 * - Usa [MutableContextWrapper] para evitar vazamento de Activity em mudanças de configuração;
 * - Separa cancelamento genuíno do usuário de falhas técnicas retornadas como
 *   [GetCredentialCancellationException] (como `[16] Account reauth failed.`),
 *   nunca engolindo erros de reautenticação/OAuth nem expondo detalhes internos na UI.
 */
@Singleton
class GoogleSignInHelper @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
) {
    /**
     * Resolve o Web Client ID (OAuth client_type 3) do projeto Firebase:
     * 1. R.string.fp_web_client_id (sobrescrita explícita opcional)
     * 2. R.string.default_web_client_id (gerado pelo plugin google-services a partir de google-services.json)
     */
    fun resolveWebClientId(): String? {
        val explicitId = runCatching {
            appContext.getString(R.string.fp_web_client_id).trim()
        }.getOrNull().orEmpty()
        if (explicitId.isNotBlank()) return explicitId

        val defaultResId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName,
        )
        if (defaultResId != 0) {
            val generatedId = runCatching {
                appContext.getString(defaultResId).trim()
            }.getOrNull().orEmpty()
            if (generatedId.isNotBlank()) return generatedId
        }
        return null
    }

    fun isPlayServicesAvailable(): Boolean {
        return runCatching {
            val status = GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(appContext)
            status == ConnectionResult.SUCCESS
        }.getOrDefault(true)
    }

    suspend fun requestGoogleIdToken(activityContext: Context): Result<String> {
        val webClientId = resolveWebClientId()
        if (webClientId.isNullOrBlank()) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_missing_web_client_id",
                kind = AuthErrorKind.Configuration,
                detail = "default_web_client_id/fp_web_client_id ausente",
            )
            return Result.failure(
                AuthException(
                    kind = AuthErrorKind.Configuration,
                    userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                    diagnosticCode = "google_missing_web_client_id",
                )
            )
        }

        if (!isPlayServicesAvailable()) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_play_services_unavailable",
                kind = AuthErrorKind.ProviderUnavailable,
            )
            return Result.failure(
                AuthException(
                    kind = AuthErrorKind.ProviderUnavailable,
                    userMessage = "O login com o Google não está disponível neste dispositivo.",
                    diagnosticCode = "google_play_services_unavailable",
                )
            )
        }

        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(
            serverClientId = webClientId,
        ).build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        return requestCredentialWithExecutor(
            executor = {
                val mutableContext = MutableContextWrapper(activityContext)
                CredentialManager.create(mutableContext).getCredential(
                    context = mutableContext,
                    request = request,
                )
            },
        )
    }

    internal suspend fun requestCredentialWithExecutor(
        executor: suspend () -> GetCredentialResponse,
    ): Result<String> {
        return try {
            val response = executor()
            extractGoogleIdToken(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val rawMessage = (e.errorMessage?.toString() ?: e.message).orEmpty()
            if (isGenuineUserCancellation(rawMessage)) {
                val rawDetail = sanitizeDiagnosticDetail(rawMessage)
                AuthDiagnostics.logInfo("google_signin_cancelled", rawDetail)
                Result.failure(GoogleSignInCancelledException())
            } else {
                // O Google Play Services também usa TYPE_USER_CANCELED para falhas técnicas
                // como "[16] Account reauth failed." (ex.: SHA-1/OAuth ausente ou reautenticação pendente).
                val classified = classifyCredentialFailure(
                    rawMessage = "${e.type} $rawMessage",
                    defaultKind = AuthErrorKind.Unknown,
                    defaultDiagnostic = "google_cancelled_with_error",
                    defaultUserMessage = "Não foi possível entrar com o Google. Tente novamente.",
                    cause = e,
                )
                Result.failure(classified)
            }
        } catch (e: GetCredentialInterruptedException) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_signin_interrupted",
                kind = AuthErrorKind.Network,
                throwable = e,
            )
            Result.failure(
                AuthException(
                    kind = AuthErrorKind.Network,
                    userMessage = "O login com o Google foi interrompido. Tente novamente.",
                    diagnosticCode = "google_signin_interrupted",
                    cause = e,
                )
            )
        } catch (e: NoCredentialException) {
            val classified = classifyCredentialFailure(
                rawMessage = e.errorMessage?.toString() ?: e.message,
                defaultKind = AuthErrorKind.NoCredentialsAvailable,
                defaultDiagnostic = "google_no_credential",
                defaultUserMessage = "Não encontramos uma conta Google disponível para entrar.",
                cause = e,
            )
            Result.failure(classified)
        } catch (e: GetCredentialProviderConfigurationException) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_provider_configuration",
                kind = AuthErrorKind.ProviderUnavailable,
                throwable = e,
            )
            Result.failure(
                AuthException(
                    kind = AuthErrorKind.ProviderUnavailable,
                    userMessage = "O login com o Google não está disponível neste dispositivo.",
                    diagnosticCode = "google_provider_configuration",
                    cause = e,
                )
            )
        } catch (e: GetCredentialUnsupportedException) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_credential_unsupported",
                kind = AuthErrorKind.ProviderUnavailable,
                throwable = e,
            )
            Result.failure(
                AuthException(
                    kind = AuthErrorKind.ProviderUnavailable,
                    userMessage = "O login com o Google não está disponível neste dispositivo.",
                    diagnosticCode = "google_credential_unsupported",
                    cause = e,
                )
            )
        } catch (e: GoogleIdTokenParsingException) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_token_parsing_error",
                kind = AuthErrorKind.Configuration,
                throwable = e,
            )
            Result.failure(
                AuthException(
                    kind = AuthErrorKind.Configuration,
                    userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                    diagnosticCode = "google_token_parsing_error",
                    cause = e,
                )
            )
        } catch (e: GetCredentialCustomException) {
            val classified = classifyCredentialFailure(
                rawMessage = "${e.type} ${e.errorMessage ?: e.message.orEmpty()}",
                defaultKind = AuthErrorKind.Unknown,
                defaultDiagnostic = "google_custom_credential_error",
                defaultUserMessage = "Não foi possível entrar com o Google. Tente novamente.",
                cause = e,
            )
            Result.failure(classified)
        } catch (e: GetCredentialException) {
            val classified = classifyCredentialFailure(
                rawMessage = "${e.type} ${e.errorMessage ?: e.message.orEmpty()}",
                defaultKind = AuthErrorKind.Unknown,
                defaultDiagnostic = "google_credential_error",
                defaultUserMessage = "Não foi possível entrar com o Google. Tente novamente.",
                cause = e,
            )
            Result.failure(classified)
        } catch (e: IOException) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_network_io",
                kind = AuthErrorKind.Network,
                throwable = e,
            )
            Result.failure(
                AuthException(
                    kind = AuthErrorKind.Network,
                    userMessage = "Não foi possível conectar. Verifique sua internet.",
                    diagnosticCode = "google_network_io",
                    cause = e,
                )
            )
        } catch (e: Exception) {
            AuthDiagnostics.logWarning(
                diagnosticCode = "google_unexpected_error",
                kind = AuthErrorKind.Unknown,
                throwable = e,
            )
            Result.failure(
                AuthException(
                    kind = AuthErrorKind.Unknown,
                    userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                    diagnosticCode = "google_unexpected_error",
                    cause = e,
                )
            )
        }
    }

    internal fun isGenuineUserCancellation(rawMessage: String?): Boolean {
        val normalized = rawMessage.orEmpty().trim().lowercase()
        if (normalized.isEmpty()) return true

        val technicalMarkers = listOf(
            "reauth",
            "[10]",
            "10:",
            "28444",
            "developer console",
            "developer_error",
            "sha-1",
            "sha1",
            "oauth",
            "client_id",
            "network",
            "timeout",
            "[7]",
            "7:",
            "failed",
            "error",
            "blocked",
        )
        if (technicalMarkers.any { normalized.contains(it) }) return false

        val cancellationMarkers = listOf(
            "activity is cancelled by the user",
            "activity is canceled by the user",
            "cancelled by the user",
            "canceled by the user",
            "cancelled by user",
            "canceled by user",
            "user cancelled",
            "user canceled",
            "cancelado pelo usuario",
            "cancelado pelo usuário",
            "cancelada pelo usuario",
            "cancelada pelo usuário",
            "back pressed",
            "dismissed",
        )
        return cancellationMarkers.any { normalized.contains(it) }
    }

    private fun extractGoogleIdToken(response: GetCredentialResponse): Result<String> {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            if (idToken.isBlank()) {
                AuthDiagnostics.logWarning(
                    diagnosticCode = "google_empty_id_token",
                    kind = AuthErrorKind.Configuration,
                )
                return Result.failure(
                    AuthException(
                        kind = AuthErrorKind.Configuration,
                        userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                        diagnosticCode = "google_empty_id_token",
                    )
                )
            }
            return Result.success(idToken)
        }

        AuthDiagnostics.logWarning(
            diagnosticCode = "google_unexpected_credential_type",
            kind = AuthErrorKind.Configuration,
            detail = credential.type,
        )
        return Result.failure(
            AuthException(
                kind = AuthErrorKind.Configuration,
                userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                diagnosticCode = "google_unexpected_credential_type",
            )
        )
    }

    internal fun classifyCredentialFailure(
        rawMessage: String?,
        defaultKind: AuthErrorKind,
        defaultDiagnostic: String,
        defaultUserMessage: String,
        cause: Throwable? = null,
    ): AuthException {
        val normalized = rawMessage.orEmpty().lowercase()

        val isNetwork = normalized.contains("network") ||
            normalized.contains("timeout") ||
            normalized.contains("unable to resolve host") ||
            normalized.contains("offline") ||
            normalized.contains("7:") ||
            normalized.contains("[7]")

        val isAccountReauth = normalized.contains("reauth") ||
            normalized.contains("[16] account") ||
            (normalized.contains("[16]") && !isGenuineUserCancellation(rawMessage))

        val isOAuthConfig = normalized.contains("28444") ||
            normalized.contains("developer console") ||
            normalized.contains("developer_error") ||
            normalized.contains("sha-1") ||
            normalized.contains("sha1") ||
            normalized.contains("oauth") ||
            normalized.contains("10:") ||
            normalized.contains("[10]") ||
            normalized.contains("client_id") ||
            normalized.contains("caller has been temporarily blocked")

        val isAccountMissing = normalized.contains("no credentials") ||
            normalized.contains("no matching") ||
            normalized.contains("no account") ||
            normalized.contains("cannot find a matching credential")

        return when {
            isNetwork -> {
                AuthDiagnostics.logWarning(
                    diagnosticCode = "google_network_failure",
                    kind = AuthErrorKind.Network,
                    detail = sanitizeDiagnosticDetail(rawMessage),
                    throwable = cause,
                )
                AuthException(
                    kind = AuthErrorKind.Network,
                    userMessage = "Não foi possível conectar. Verifique sua internet.",
                    diagnosticCode = "google_network_failure",
                    cause = cause,
                )
            }
            isOAuthConfig -> {
                AuthDiagnostics.logWarning(
                    diagnosticCode = "google_oauth_configuration_error",
                    kind = AuthErrorKind.Configuration,
                    detail = sanitizeDiagnosticDetail(rawMessage),
                    throwable = cause,
                )
                AuthDiagnostics.logSigningCertificateSummary(appContext)
                AuthException(
                    kind = AuthErrorKind.Configuration,
                    userMessage = "Não foi possível entrar com o Google. Tente novamente.",
                    diagnosticCode = "google_oauth_configuration_error",
                    cause = cause,
                )
            }
            isAccountReauth -> {
                AuthDiagnostics.logWarning(
                    diagnosticCode = "google_account_reauth_failed",
                    kind = AuthErrorKind.Configuration,
                    detail = sanitizeDiagnosticDetail(rawMessage),
                    throwable = cause,
                )
                AuthDiagnostics.logSigningCertificateSummary(appContext)
                AuthException(
                    kind = AuthErrorKind.Configuration,
                    userMessage = "Não foi possível entrar com esta conta Google. Tente novamente ou use e-mail e senha.",
                    diagnosticCode = "google_account_reauth_failed",
                    cause = cause,
                )
            }
            isAccountMissing && defaultKind == AuthErrorKind.NoCredentialsAvailable -> {
                AuthDiagnostics.logWarning(
                    diagnosticCode = defaultDiagnostic,
                    kind = AuthErrorKind.NoCredentialsAvailable,
                    detail = sanitizeDiagnosticDetail(rawMessage),
                    throwable = cause,
                )
                AuthException(
                    kind = AuthErrorKind.NoCredentialsAvailable,
                    userMessage = "Não encontramos uma conta Google disponível para entrar.",
                    diagnosticCode = defaultDiagnostic,
                    cause = cause,
                )
            }
            else -> {
                AuthDiagnostics.logWarning(
                    diagnosticCode = defaultDiagnostic,
                    kind = defaultKind,
                    detail = sanitizeDiagnosticDetail(rawMessage),
                    throwable = cause,
                )
                AuthException(
                    kind = defaultKind,
                    userMessage = defaultUserMessage,
                    diagnosticCode = defaultDiagnostic,
                    cause = cause,
                )
            }
        }
    }

    private fun sanitizeDiagnosticDetail(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        // Remove possíveis endereços de e-mail antes de registrar diagnóstico.
        return raw.replace(EMAIL_REDACTION_REGEX, "[redacted-email]").take(180)
    }

    private companion object {
        val EMAIL_REDACTION_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    }
}
