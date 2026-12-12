package br.com.fpagency.fpedit.feature.export

import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.data.templates.PublishTemplateState
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project

data class ExportUiState(
    val project: Project? = null,
    val settings: ExportSettings = ExportSettings(
        format = "mp4",
        resolution = "1080p",
        frameRate = 30,
        bitrate = 15,
        codec = "h264",
        watermarkEnabled = false,
        aiUpscalingEnabled = false,
        opticalFlowEnabled = false
    ),
    val estimatedSizeBytes: Long = 0L,
    val estimatedSizeFormatted: String = "",
    val exportState: ExportState = ExportState.Idle,
    val currentUser: UserProfile? = null,
    val publishAfterExport: Boolean = false,
    val isPublishSheetVisible: Boolean = false,
    val templateTitle: String = "",
    val templateDescription: String = "",
    val templateCategory: String = "Kwai Cut",
    val publishState: PublishTemplateState = PublishTemplateState.Idle
)
