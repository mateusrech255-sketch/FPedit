package br.com.fpagency.fpedit.core.auth

/**
 * Modelo unificado de perfil do ecossistema FP Agency.
 * Usa os campos do Firebase Auth como base imediata e mantém campos extensíveis
 * para futura sincronização com o painel do recrutador (fpagency.com.br) via JWT idToken.
 */
data class UserProfile(
    val uid: String,
    val email: String? = null,
    val displayName: String,
    val photoUrl: String? = null,
    val emailVerified: Boolean = false,
    // Campos extensíveis para dados vindos da API do recrutador
    val customDisplayName: String? = null,
    val customPhotoUrl: String? = null,
    val role: String? = null,
    val level: String? = null,
    val status: String? = null
) {
    val effectivePhotoUrl: String?
        get() = customPhotoUrl?.takeIf { it.isNotBlank() } ?: photoUrl?.takeIf { it.isNotBlank() }

    val initials: String
        get() = displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "FP" }

    companion object {
        fun resolveDisplayName(rawName: String?, email: String?): String {
            val trimmedName = rawName?.trim()
            if (!trimmedName.isNullOrEmpty()) return trimmedName
            val emailPrefix = email?.substringBefore("@")?.trim()
            if (!emailPrefix.isNullOrEmpty()) return emailPrefix
            return "Recrutador FP Agency"
        }
    }
}
