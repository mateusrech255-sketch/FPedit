package br.com.fpagency.fpedit.core.auth

/**
 * Identificador não sensível do método de autenticação usado com sucesso no dispositivo.
 * Nunca representa uma sessão autenticada e nunca armazena credenciais ou tokens.
 */
enum class AuthMethod(val storageKey: String) {
    GOOGLE("google"),
    EMAIL("email"),
    APPLE("apple");

    companion object {
        fun fromStorageKey(key: String?): AuthMethod? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key.trim(), ignoreCase = true) }
        }
    }
}

/**
 * Capacidades de provedores efetivamente configurados e autorizados neste build.
 * Métodos indisponíveis permanecem ocultos na interface.
 */
object AuthProvidersConfig {
    const val IS_GOOGLE_ENABLED: Boolean = true
    const val IS_APPLE_ENABLED: Boolean = false
}
