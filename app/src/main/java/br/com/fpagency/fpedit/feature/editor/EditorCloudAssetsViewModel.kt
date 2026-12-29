package br.com.fpagency.fpedit.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.assets.CloudAssetsRepository
import br.com.fpagency.fpedit.data.assets.ProAssetRequiredException
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.preferences.hasActivePaidPlan
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset
import br.com.fpagency.fpedit.domain.assets.CreativeAssetType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditorCloudAssetsUiState(
    val textStyles: List<CloudCreativeAsset> = emptyList(),
    val stickers: List<CloudCreativeAsset> = emptyList(),
    val effects: List<CloudCreativeAsset> = emptyList(),
    val filters: List<CloudCreativeAsset> = emptyList(),
    val transitions: List<CloudCreativeAsset> = emptyList(),
    val downloadingIds: Set<String> = emptySet(),
    val isSyncing: Boolean = false,
    val hasActivePaidPlan: Boolean = false,
    val proLockedPromptAsset: CloudCreativeAsset? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class EditorCloudAssetsViewModel @Inject constructor(
    private val cloudAssetsRepository: CloudAssetsRepository,
    userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private data class PromptState(
        val proLockedPromptAsset: CloudCreativeAsset? = null,
        val errorMessage: String? = null
    )

    private val promptState = MutableStateFlow(PromptState())

    val uiState: StateFlow<EditorCloudAssetsUiState> = combine(
        cloudAssetsRepository.assetsFlow,
        cloudAssetsRepository.downloadingIds,
        cloudAssetsRepository.isSyncingCatalog,
        userPreferencesRepository.userPreferences,
        promptState
    ) { assets, downloadingIds, isSyncing, prefs, prompts ->
        EditorCloudAssetsUiState(
            textStyles = assets.filter { it.assetType == CreativeAssetType.TEXT_STYLE },
            stickers = assets.filter { it.assetType == CreativeAssetType.STICKER },
            effects = assets.filter { it.assetType == CreativeAssetType.EFFECT },
            filters = assets.filter { it.assetType == CreativeAssetType.FILTER },
            transitions = assets.filter { it.assetType == CreativeAssetType.TRANSITION },
            downloadingIds = downloadingIds,
            isSyncing = isSyncing,
            hasActivePaidPlan = prefs.hasActivePaidPlan(),
            proLockedPromptAsset = prompts.proLockedPromptAsset,
            errorMessage = prompts.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EditorCloudAssetsUiState()
    )

    init {
        viewModelScope.launch {
            cloudAssetsRepository.syncCatalog(force = false)
        }
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            cloudAssetsRepository.syncCatalog(force = true)
        }
    }

    fun selectCloudAsset(
        asset: CloudCreativeAsset,
        onReady: (CloudCreativeAsset) -> Unit
    ) {
        if (asset.isPro && !uiState.value.hasActivePaidPlan) {
            promptState.update { it.copy(proLockedPromptAsset = asset) }
            return
        }
        if (asset.isDownloaded) {
            viewModelScope.launch {
                val res = cloudAssetsRepository.downloadAsset(asset.id)
                res.fold(
                    onSuccess = { hydrated -> onReady(hydrated) },
                    onFailure = { err ->
                        if (err is ProAssetRequiredException) {
                            promptState.update { it.copy(proLockedPromptAsset = asset) }
                        } else {
                            promptState.update {
                                it.copy(errorMessage = err.message ?: "Não foi possível abrir o pacote.")
                            }
                        }
                    }
                )
            }
            return
        }
        if (asset.id in uiState.value.downloadingIds) return

        viewModelScope.launch {
            val result = cloudAssetsRepository.downloadAsset(asset.id)
            result.fold(
                onSuccess = { downloaded -> onReady(downloaded) },
                onFailure = { err ->
                    if (err is ProAssetRequiredException) {
                        promptState.update { it.copy(proLockedPromptAsset = asset) }
                    } else {
                        promptState.update {
                            it.copy(errorMessage = err.message ?: "Falha ao baixar \"${asset.name}\".")
                        }
                    }
                }
            )
        }
    }

    fun dismissProSheet() {
        promptState.update { it.copy(proLockedPromptAsset = null) }
    }

    fun clearError() {
        promptState.update { it.copy(errorMessage = null) }
    }
}
