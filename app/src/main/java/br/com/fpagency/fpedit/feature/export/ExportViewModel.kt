package br.com.fpagency.fpedit.feature.export

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.data.templates.PublishTemplateRequest
import br.com.fpagency.fpedit.data.templates.PublishTemplateState
import br.com.fpagency.fpedit.data.templates.TemplatesRepository
import br.com.fpagency.fpedit.domain.export.ExportEstimator
import br.com.fpagency.fpedit.domain.export.ExportRepository
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TrackType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val projectRepository: ProjectRepository,
    private val exportRepository: ExportRepository,
    private val templatesRepository: TemplatesRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null
    private var publishJob: Job? = null

    init {
        val projectId: String? = savedStateHandle["projectId"]
        if (!projectId.isNullOrEmpty()) {
            loadProject(projectId)
        }
        viewModelScope.launch {
            authRepository.authState.collect { authState ->
                val user = (authState as? AuthState.Authenticated)?.profile
                _uiState.update { it.copy(currentUser = user) }
            }
        }
    }

    fun loadProject(projectId: String) {
        viewModelScope.launch {
            val project = projectRepository.getProjectById(projectId)
            if (project != null) {
                _uiState.update { currentState ->
                    val settings = project.exportSettings
                    val normalizedBitrate = if (settings.bitrate > 200) 15 else settings.bitrate
                    val updatedSettings = settings.copy(bitrate = normalizedBitrate)
                    val bytes = ExportEstimator.calculateSizeBytes(updatedSettings.bitrate, project.durationUs)
                    val formatted = ExportEstimator.formatSizeBytes(bytes)

                    currentState.copy(
                        project = project,
                        settings = updatedSettings,
                        estimatedSizeBytes = bytes,
                        estimatedSizeFormatted = formatted,
                        templateTitle = currentState.templateTitle.ifBlank { project.name }
                    )
                }
            }
        }
    }

    fun updateResolution(res: String) {
        val newSettings = _uiState.value.settings.copy(resolution = res)
        recalculateEstimate(newSettings)
    }

    fun updateFrameRate(fps: Int) {
        val newSettings = _uiState.value.settings.copy(frameRate = fps)
        recalculateEstimate(newSettings)
    }

    fun updateBitrate(mbps: Int) {
        val newSettings = _uiState.value.settings.copy(bitrate = mbps)
        recalculateEstimate(newSettings)
    }

    fun updateCodec(codec: String) {
        val newSettings = _uiState.value.settings.copy(codec = codec)
        recalculateEstimate(newSettings)
    }

    fun updateFormat(format: String) {
        val newSettings = _uiState.value.settings.copy(format = format)
        recalculateEstimate(newSettings)
    }

    fun togglePublishAfterExport(enabled: Boolean) {
        val current = _uiState.value
        val nextSettings = if (enabled && current.settings.format.equals("mkv", ignoreCase = true)) {
            current.settings.copy(format = "mp4")
        } else {
            current.settings
        }
        val durationUs = current.project?.durationUs ?: 0L
        val bytes = ExportEstimator.calculateSizeBytes(nextSettings.bitrate, durationUs)
        val formatted = ExportEstimator.formatSizeBytes(bytes)
        _uiState.update {
            it.copy(
                publishAfterExport = enabled,
                settings = nextSettings,
                estimatedSizeBytes = bytes,
                estimatedSizeFormatted = formatted
            )
        }
    }

    fun openPublishTemplateSheet() {
        val project = _uiState.value.project
        _uiState.update { current ->
            current.copy(
                isPublishSheetVisible = true,
                templateTitle = current.templateTitle.ifBlank { project?.name.orEmpty() },
                publishState = if (current.publishState is PublishTemplateState.Error) {
                    PublishTemplateState.Idle
                } else {
                    current.publishState
                }
            )
        }
    }

    fun dismissPublishTemplateSheet() {
        if (_uiState.value.publishState is PublishTemplateState.Uploading) return
        _uiState.update { it.copy(isPublishSheetVisible = false) }
    }

    fun updateTemplateTitle(title: String) {
        _uiState.update {
            it.copy(
                templateTitle = title.take(80),
                publishState = if (it.publishState is PublishTemplateState.Error) {
                    PublishTemplateState.Idle
                } else {
                    it.publishState
                }
            )
        }
    }

    fun updateTemplateDescription(description: String) {
        _uiState.update { it.copy(templateDescription = description.take(240)) }
    }

    fun updateTemplateCategory(category: String) {
        _uiState.update { it.copy(templateCategory = category) }
    }

    fun publishAsTemplate() {
        val state = _uiState.value
        if (state.publishState is PublishTemplateState.Uploading) return

        val outputUriString = (state.exportState as? ExportState.Completed)?.outputUriString ?: return
        val project = state.project ?: return
        val user = state.currentUser ?: (authRepository.authState.value as? AuthState.Authenticated)?.profile
        if (user == null) {
            _uiState.update {
                it.copy(
                    publishState = PublishTemplateState.Error(
                        "Faça login na sua conta FP Agency para publicar modelos."
                    )
                )
            }
            return
        }

        val request = PublishTemplateRequest(
            videoUriString = outputUriString,
            title = state.templateTitle.trim(),
            description = state.templateDescription.trim(),
            category = state.templateCategory,
            aspectRatio = resolveAspectRatioLabel(project),
            clipsCount = resolveClipsCount(project),
            durationSeconds = (project.durationUs / 1_000_000L).toInt().coerceAtLeast(1),
            resolution = state.settings.resolution,
            fps = state.settings.frameRate,
            format = state.settings.format,
            authorName = user.displayName,
            authorUid = user.uid,
            authorAvatar = user.effectivePhotoUrl
        )

        publishJob?.cancel()
        publishJob = viewModelScope.launch {
            templatesRepository.publishTemplate(request).collect { publishState ->
                _uiState.update { it.copy(publishState = publishState) }
            }
        }
    }

    private fun recalculateEstimate(newSettings: ExportSettings) {
        val durationUs = _uiState.value.project?.durationUs ?: 0L
        val bytes = ExportEstimator.calculateSizeBytes(newSettings.bitrate, durationUs)
        val formatted = ExportEstimator.formatSizeBytes(bytes)
        _uiState.update { currentState ->
            currentState.copy(
                settings = newSettings,
                estimatedSizeBytes = bytes,
                estimatedSizeFormatted = formatted
            )
        }
    }

    fun startExport() {
        val project = _uiState.value.project ?: return
        val settings = _uiState.value.settings

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            exportRepository.exportProject(project, settings).collect { state ->
                _uiState.update { current ->
                    val shouldOpenPublish = state is ExportState.Completed && current.publishAfterExport
                    current.copy(
                        exportState = state,
                        publishState = if (state is ExportState.Validating) PublishTemplateState.Idle else current.publishState,
                        isPublishSheetVisible = if (shouldOpenPublish) true else current.isPublishSheetVisible
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportRepository.cancelExport()
        exportJob?.cancel()
        exportJob = null
        publishJob?.cancel()
        publishJob = null
        _uiState.update {
            it.copy(
                exportState = ExportState.Idle,
                isPublishSheetVisible = false,
                publishState = PublishTemplateState.Idle
            )
        }
    }

    companion object {
        fun resolveAspectRatioLabel(project: Project): String {
            val ratio = if (project.aspectRatio > 0f) {
                project.aspectRatio
            } else if (project.height > 0) {
                project.width.toFloat() / project.height.toFloat()
            } else {
                9f / 16f
            }
            return when {
                ratio < 0.8f -> "9:16"
                ratio > 1.25f -> "16:9"
                else -> "1:1"
            }
        }

        fun resolveClipsCount(project: Project): Int {
            val videoClips = project.tracks
                .filter { it.type == TrackType.VIDEO }
                .sumOf { it.clips.size }
            return videoClips.coerceAtLeast(1)
        }
    }
}
