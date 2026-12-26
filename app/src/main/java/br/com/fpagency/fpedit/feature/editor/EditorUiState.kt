package br.com.fpagency.fpedit.feature.editor

import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.Project

data class EditorUiState(
    val project: Project? = null,
    val currentPositionUs: Long = 0L,
    val durationUs: Long = 0L,
    val isPlaying: Boolean = false,
    val selectedTrackId: String? = null,
    val selectedClipId: String? = null,
    val zoomLevel: Float = 1.0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoading: Boolean = true,
    val hasUnsavedChanges: Boolean = false,
    val isRecordingVoiceover: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val isGeneratingSubtitles: Boolean = false,
    val subtitleGenerationStatus: String? = null,
    val autoCaptionConfig: AutoCaptionConfig = AutoCaptionConfig(),
    val isProcessingClipTool: Boolean = false,
    val processingToolTitle: String? = null,
    val processingToolProgress: Float? = null,
    val feedbackMessage: String? = null,
)
