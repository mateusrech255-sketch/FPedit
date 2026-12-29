package br.com.fpagency.fpedit.feature.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.assets.CloudAssetsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CloudAssetsStorageUiState(
    val downloadedCount: Int = 0,
    val totalBytes: Long = 0L,
    val sizeFormatted: String = "0 B",
    val isClearing: Boolean = false
)

@HiltViewModel
class CloudAssetsStorageViewModel @Inject constructor(
    private val cloudAssetsRepository: CloudAssetsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CloudAssetsStorageUiState())
    val uiState: StateFlow<CloudAssetsStorageUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val (count, bytes) = cloudAssetsRepository.getStorageSummary()
            _uiState.update {
                it.copy(
                    downloadedCount = count,
                    totalBytes = bytes,
                    sizeFormatted = MeViewModel.formatBytes(bytes)
                )
            }
        }
    }

    fun clearDownloadedAssets(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true) }
            cloudAssetsRepository.clearDownloadedAssets()
            val (count, bytes) = cloudAssetsRepository.getStorageSummary()
            _uiState.update {
                it.copy(
                    downloadedCount = count,
                    totalBytes = bytes,
                    sizeFormatted = MeViewModel.formatBytes(bytes),
                    isClearing = false
                )
            }
            onDone()
        }
    }
}
