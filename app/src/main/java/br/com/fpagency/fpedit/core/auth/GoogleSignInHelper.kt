package br.com.fpagency.fpedit.core.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import br.com.fpagency.fpedit.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

class GoogleSignInCancelledException : Exception("Login com o Google cancelado.")

@Singleton
class GoogleSignInHelper @Inject constructor(
    @param:ApplicationContext private val appContext: Context
) {
    /**
     * Resolve o Web Client ID do projeto Firebase:
     * 1. R.string.fp_web_client_id (configuração explícita opcional)
     * 2. R.string.default_web_client_id (gerado automaticamente pelo plugin google-services via google-services.json)
     */
    fun resolveWebClientId(): String? {
        val explicitId = runCatching {
            appContext.getString(R.string.fp_web_client_id).trim()
        }.getOrNull().orEmpty()
        if (explicitId.isNotBlank()) return explicitId

        val defaultResId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName
        )
        if (defaultResId != 0) {
            val generatedId = runCatching {
                appContext.getString(defaultResId).trim()
            }.getOrNull().orEmpty()
            if (generatedId.isNotBlank()) return generatedId
        }
        return null
    }

    suspend fun requestGoogleIdToken(activityContext: Context): Result<String> {
        val webClientId = resolveWebClientId()
            ?: return Result.failure(
                IllegalStateException(
                    "WEB_CLIENT_ID não configurado. Adicione google-services.json em app/ ou informe fp_web_client_id em strings.xml."
                )
            )

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                context = activityContext,
                request = request
            )

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(googleIdTokenCredential.idToken)
            } else {
                Result.failure(IllegalStateException("Tipo de credencial inesperado ao entrar com o Google."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(GoogleSignInCancelledException())
        } catch (_: NoCredentialException) {
            Result.failure(
                IllegalStateException(
                    "Nenhuma conta Google disponível neste dispositivo ou SHA-1 ainda não autorizado no Firebase Console."
                )
            )
        } catch (e: GoogleIdTokenParsingException) {
            Result.failure(IllegalStateException("Não foi possível ler o token da conta Google.", e))
        } catch (e: GetCredentialException) {
            Result.failure(
                IllegalStateException(
                    e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Falha ao autenticar com o Google.",
                    e
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Erro inesperado ao entrar com o Google.", e))
        }
    }
}
