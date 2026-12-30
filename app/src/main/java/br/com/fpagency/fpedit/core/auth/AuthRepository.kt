package br.com.fpagency.fpedit.core.auth

import android.app.Activity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>

    /**
     * Último método de autenticação concluído com sucesso neste dispositivo.
     * Nunca representa uma sessão ativa.
     */
    val lastAuthMethod: Flow<AuthMethod?>

    /**
     * Aviso transitório de sessão (ex.: sessão expirada ou acesso revogado pelo backend).
     */
    val sessionNotice: StateFlow<String?>

    fun clearSessionNotice()

    suspend fun signInWithEmail(email: String, password: String): Result<UserProfile>

    suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile>

    /**
     * Fluxo oficial federado do Firebase Auth (`OAuthProvider("google.com")` via Custom Tabs)
     * usado como fallback quando o Credential Manager falha por reautenticação/configuração
     * local ou ausência de Play Services.
     */
    suspend fun signInWithGoogleOAuthProvider(activity: Activity): Result<UserProfile>

    suspend fun sendPasswordResetEmail(email: String): Result<Unit>

    /**
     * Obtém o ID Token (JWT) do Firebase Auth para autenticar chamadas à API da FP Agency.
     * Nunca armazena ou utiliza segredos internos de servidor no aplicativo.
     */
    suspend fun getIdToken(forceRefresh: Boolean = false): Result<String>

    suspend fun syncRecruiterProfile(): Result<UserProfile>

    suspend fun signOut()
}
