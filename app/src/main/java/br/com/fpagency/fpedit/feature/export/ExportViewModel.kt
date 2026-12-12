package br.com.fpagency.fpedit.feature.export

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.export.ExportEstimator
import br.com.fpagency.fpedit.domain.export.ExportRepository
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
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
    private val exportRepository: ExportRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null

    init {
        val projectId: String? = savedStateHandle["projectId"]
        if (!projectId.isNullOrEmpty()) {
            loadProject(projectId)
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
                        estimatedSizeFormatted = formatted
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
                _uiState.update { it.copy(exportState = state) }
            }
        }
    }

    fun cancelExport() {
        exportRepository.cancelExport()
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }
}
