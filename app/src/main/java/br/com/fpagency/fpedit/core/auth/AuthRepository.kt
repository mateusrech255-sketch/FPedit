package br.com.fpagency.fpedit.core.auth

import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>

    suspend fun signInWithEmail(email: String, password: String): Result<UserProfile>

    suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile>

    suspend fun sendPasswordResetEmail(email: String): Result<Unit>

    /**
     * Obtém o ID Token (JWT) do Firebase Auth para autenticar futuras chamadas à API da FP Agency.
     * Nunca armazena ou utiliza segredos internos de servidor no aplicativo.
     */
    suspend fun getIdToken(forceRefresh: Boolean = false): Result<String>

    suspend fun syncRecruiterProfile(): Result<UserProfile>

    suspend fun signOut()
}
