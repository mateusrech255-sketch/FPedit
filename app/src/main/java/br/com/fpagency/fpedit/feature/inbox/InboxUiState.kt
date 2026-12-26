package br.com.fpagency.fpedit.feature.inbox

import br.com.fpagency.fpedit.data.inbox.Aviso

data class InboxUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val avisos: List<Aviso> = emptyList(),
    val unreadCount: Int = 0,
    val selectedAviso: Aviso? = null
)

sealed interface InboxEvent {
    data class ShowMessage(val message: String) : InboxEvent
}
