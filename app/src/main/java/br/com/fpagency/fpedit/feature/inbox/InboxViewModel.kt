package br.com.fpagency.fpedit.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.inbox.Aviso
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
                        isLoading = if (currentState.isRefreshing) false else currentState.isLoading && avisos.isEmpty()
                    )
                }
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = inboxRepository.refreshAvisos()
            _uiState.update { currentState ->
                currentState.copy(
                    isLoading = false,
                    errorMessage = if (result.isFailure && currentState.avisos.isEmpty()) {
                        result.exceptionOrNull()?.message ?: "Erro ao carregar avisos."
                    } else null
                )
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val result = inboxRepository.refreshAvisos()
            _uiState.update { currentState ->
                currentState.copy(
                    isRefreshing = false,
                    errorMessage = if (result.isFailure && currentState.avisos.isEmpty()) {
                        result.exceptionOrNull()?.message ?: "Erro ao carregar avisos."
                    } else null
                )
            }
        }
    }

    fun selectAviso(aviso: Aviso) {
        viewModelScope.launch {
            if (!aviso.isRead) {
                inboxRepository.markAsRead(aviso.id)
            }
            _uiState.update { it.copy(selectedAviso = aviso.copy(isRead = true)) }
        }
    }

    fun dismissDetail() {
        _uiState.update { it.copy(selectedAviso = null) }
    }
}
