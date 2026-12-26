package br.com.fpagency.fpedit.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.inbox.Aviso
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val inboxRepository: InboxRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(InboxUiState(isLoading = true))
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<InboxEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<InboxEvent> = _events.asSharedFlow()

    init {
        observeRepositoryData()
        loadInitialData()
    }

    private fun observeRepositoryData() {
        viewModelScope.launch {
            combine(
                inboxRepository.observeAvisos(),
                inboxRepository.observeUnreadCount()
            ) { avisos, unreadCount ->
                avisos to unreadCount
            }.collect { (avisos, unreadCount) ->
                _uiState.update { currentState ->
                    val updatedSelected = currentState.selectedAviso?.let { selected ->
                        avisos.find { it.id == selected.id } ?: selected
                    }
                    currentState.copy(
                        avisos = avisos,
                        unreadCount = unreadCount,
                        selectedAviso = updatedSelected,
                        errorMessage = if (avisos.isNotEmpty()) null else currentState.errorMessage,
                        isLoading = if (currentState.isRefreshing || avisos.isNotEmpty()) {
                            false
                        } else {
                            currentState.isLoading
                        }
                    )
                }
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isLoading = current.avisos.isEmpty(),
                    errorMessage = null
                )
            }
            val result = inboxRepository.refreshAvisos()
            _uiState.update { currentState ->
                currentState.copy(
                    isLoading = false,
                    errorMessage = if (result.isFailure && currentState.avisos.isEmpty()) {
                        result.exceptionOrNull()?.message ?: "Não foi possível carregar os avisos."
                    } else {
                        null
                    }
                )
            }
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val result = inboxRepository.refreshAvisos()
            val hasCachedItems = _uiState.value.avisos.isNotEmpty()
            val failureMsg = result.exceptionOrNull()?.message ?: "Sem conexão para atualizar os avisos."

            _uiState.update { currentState ->
                currentState.copy(
                    isRefreshing = false,
                    isLoading = false,
                    errorMessage = if (result.isFailure && currentState.avisos.isEmpty()) {
                        failureMsg
                    } else {
                        null
                    }
                )
            }

            if (result.isFailure && hasCachedItems) {
                _events.tryEmit(InboxEvent.ShowMessage(failureMsg))
            }
        }
    }

    fun selectAviso(aviso: Aviso) {
        _uiState.update { it.copy(selectedAviso = aviso.copy(isRead = true)) }
        if (!aviso.isRead) {
            viewModelScope.launch {
                inboxRepository.markAsRead(aviso.id)
            }
        }
    }

    fun markAllAsRead() {
        if (_uiState.value.unreadCount <= 0) return
        viewModelScope.launch {
            inboxRepository.markAllAsRead()
        }
    }

    fun dismissDetail() {
        _uiState.update { it.copy(selectedAviso = null) }
    }
}
