package br.com.fpagency.fpedit.feature.transcribe

import br.com.fpagency.fpedit.data.media.TranscribedWord
import br.com.fpagency.fpedit.data.media.TranscriptionStatus
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.Project

enum class TranscribeViewMode {
    FULL_TEXT,
    SEGMENTS
}

data class TranscribedSegmentItem(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val words: List<TranscribedWord> = emptyList()
)

data class TranscribeUiState(
    val recentVideoProjects: List<Project> = emptyList(),
    val selectedVideoUri: String? = null,
    val selectedProjectId: String? = null,
    val sourceTitle: String = "",
    val sourceThumbnailUri: String? = null,
    val sourceDurationUs: Long = 0L,
    val sourceWidth: Int = 1080,
    val sourceHeight: Int = 1920,
    val sourceRotation: Int = 0,
    val language: CaptionLanguage = CaptionLanguage.AUTO,
    val detectedLanguage: String? = null,
    val isTranscribing: Boolean = false,
    val progressMessage: String = "",
    val status: TranscriptionStatus? = null,
    val errorMessage: String? = null,
    val segments: List<TranscribedSegmentItem> = emptyList(),
    val fullText: String = "",
    val viewMode: TranscribeViewMode = TranscribeViewMode.FULL_TEXT,
    val includeTimestamps: Boolean = false,
    val searchQuery: String = "",
    val isCreatingProject: Boolean = false,
    val feedbackMessage: String? = null
) {
    val hasSource: Boolean
        get() = !selectedVideoUri.isNullOrBlank() || !selectedProjectId.isNullOrBlank()

    val wordCount: Int
        get() = fullText.trim()
            .split(Regex("\\s+"))
            .count { it.isNotBlank() }
}
