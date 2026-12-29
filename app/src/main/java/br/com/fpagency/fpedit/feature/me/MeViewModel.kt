package br.com.fpagency.fpedit.feature.me

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class MeViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val projectRepository: ProjectRepository,
    private val thumbnailRepository: ThumbnailRepository,
    private val authRepository: AuthRepository,
    private val hardwareAccelerationManager: HardwareAccelerationManager,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private data class LocalActionState(
        val cacheSizeBytes: Long = 0L,
        val hardwareSummary: String = "",
        val isClearingCache: Boolean = false,
        val feedbackMessage: String? = null
    )

    private val localActionState = MutableStateFlow(LocalActionState())

    private val appVersion: String by lazy {
        try {
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pkgInfo.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    val uiState: StateFlow<MeUiState> = combine(
        userPreferencesRepository.userPreferences,
        projectRepository.getAllProjects(),
        authRepository.authState,
        localActionState
    ) { prefs, projects, authState, local ->
        val totalDurationUs = projects.sumOf { it.durationUs.coerceAtLeast(0L) }
        val authProfile = (authState as? AuthState.Authenticated)?.profile
        MeUiState(
            preferences = prefs,
            authProfile = authProfile,
            projectsCount = projects.size,
            totalDurationFormatted = formatTotalDuration(totalDurationUs),
            cacheSizeBytes = local.cacheSizeBytes,
            cacheSizeFormatted = formatBytes(local.cacheSizeBytes),
            appVersion = appVersion,
            hardwareSummary = local.hardwareSummary,
            isClearingCache = local.isClearingCache,
            feedbackMessage = local.feedbackMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MeUiState(appVersion = appVersion)
    )

    init {
        refreshCacheSize()
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                runCatching { hardwareAccelerationManager.capabilities.formatSummaryLine() }.getOrDefault("")
            }
            if (summary.isNotBlank()) {
                localActionState.update { it.copy(hardwareSummary = summary) }
            }
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = try {
                userPreferencesRepository.calculateCacheSizeBytes()
            } catch (_: Exception) {
                0L
            }
            localActionState.update { it.copy(cacheSizeBytes = bytes) }
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateProfile(displayName, handle, bio)
            localActionState.update { it.copy(feedbackMessage = "Perfil atualizado.") }
        }
    }

    fun updateAvatarUri(uriString: String?) {
        viewModelScope.launch {
            userPreferencesRepository.updateAvatarUri(uriString)
            localActionState.update {
                it.copy(
                    feedbackMessage = if (uriString == null) "Foto de perfil removida." else "Foto de perfil atualizada."
                )
            }
        }
    }

    fun updateDefaultExportQuality(
        resolution: String,
        frameRate: Int,
        codec: String,
        bitrateMbps: Int
    ) {
        viewModelScope.launch {
            userPreferencesRepository.updateDefaultExportQuality(
                resolution = resolution,
                frameRate = frameRate,
                codec = codec,
                bitrateMbps = bitrateMbps
            )
            localActionState.update {
                it.copy(feedbackMessage = "Padrão de exportação salvo: ${resolution.uppercase()} · ${frameRate}fps")
            }
        }
    }

    fun updateDefaultAspectRatio(aspectRatio: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateDefaultAspectRatio(aspectRatio)
            val label = when (aspectRatio) {
                "auto" -> "Automática (Mídia)"
                else -> aspectRatio
            }
            localActionState.update {
                it.copy(feedbackMessage = "Proporção padrão definida: $label")
            }
        }
    }

    fun setAutoSaveDraft(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateEditorSwitches(autoSaveDraft = enabled)
        }
    }

    fun setSnapGuidesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateEditorSwitches(snapGuidesEnabled = enabled)
        }
    }

    fun setHighQualityPreview(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateEditorSwitches(highQualityPreview = enabled)
        }
    }

    fun setMorphicEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateMorphicPreferences(enabled = enabled)
            localActionState.update {
                it.copy(
                    feedbackMessage = if (enabled) "FP Morphic ativado." else "Interface clássica restaurada."
                )
            }
        }
    }

    fun setMorphicThemeMode(themeMode: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateMorphicPreferences(themeMode = themeMode)
            localActionState.update {
                it.copy(feedbackMessage = "Modo visual atualizado.")
            }
        }
    }

    fun setMorphicQualityMode(qualityMode: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateMorphicPreferences(qualityMode = qualityMode)
            localActionState.update {
                it.copy(feedbackMessage = "Nível de desempenho FP Morphic atualizado.")
            }
        }
    }

    fun setMorphicHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateMorphicPreferences(hapticsEnabled = enabled)
        }
    }

    fun setMorphicReduceMotion(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateMorphicPreferences(reduceMotion = enabled)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            localActionState.update { it.copy(isClearingCache = true) }
            thumbnailRepository.clearCache()
            val remainingBytes = try {
                userPreferencesRepository.clearCache()
            } catch (_: Exception) {
                0L
            }
            localActionState.update {
                it.copy(
                    isClearingCache = false,
                    cacheSizeBytes = remainingBytes,
                    feedbackMessage = "Cache de mídia e miniaturas limpo."
                )
            }
        }
    }

    fun resetDefaults() {
        viewModelScope.launch {
            userPreferencesRepository.resetDefaults()
            localActionState.update {
                it.copy(feedbackMessage = "Preferências padrão restauradas.")
            }
        }
    }

    fun clearFeedbackMessage() {
        localActionState.update { it.copy(feedbackMessage = null) }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    companion object {
        fun formatTotalDuration(durationUs: Long): String {
            val totalSeconds = (durationUs / 1_000_000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.ROOT, "%dh %02dm", hours, minutes)
            } else {
                String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.ROOT, "%.0f KB", kb.coerceAtLeast(1.0))
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
            val gb = mb / 1024.0
            return String.format(Locale.ROOT, "%.2f GB", gb)
        }
    }
}
