package br.com.fpagency.fpedit.feature.audioconvert

import br.com.fpagency.fpedit.data.media.AudioConversionResult
import br.com.fpagency.fpedit.data.media.AudioOutputFormat
import br.com.fpagency.fpedit.domain.model.Project
import java.util.Locale

data class AudioConvertUiState(
    val recentVideoProjects: List<Project> = emptyList(),
    val selectedVideoUri: String? = null,
    val selectedProjectId: String? = null,
    val sourceTitle: String = "",
    val sourceThumbnailUri: String? = null,
    val sourceDurationUs: Long = 0L,
    val selectedFormat: AudioOutputFormat = AudioOutputFormat.M4A_AAC,
    val selectedBitrateKbps: Int = AudioOutputFormat.M4A_AAC.defaultBitrateKbps,
    val selectedSampleRate: Int = AudioOutputFormat.M4A_AAC.defaultSampleRate,
    val selectedChannelCount: Int = 2,
    val outputName: String = "",
    val isConverting: Boolean = false,
    val progress: Float = 0f,
    val progressMessage: String = "",
    val errorMessage: String? = null,
    val result: AudioConversionResult.Success? = null,
    val isPlayingPreview: Boolean = false,
    val feedbackMessage: String? = null
) {
    val hasSource: Boolean
        get() = !selectedVideoUri.isNullOrBlank() || !selectedProjectId.isNullOrBlank()

    val estimatedSizeFormatted: String
        get() {
            if (sourceDurationUs <= 0L) return "—"
            val seconds = sourceDurationUs / 1_000_000.0
            val estimatedBytes = when (selectedFormat) {
                AudioOutputFormat.WAV_PCM -> {
                    (seconds * selectedSampleRate * selectedChannelCount * 2.0).toLong() + 44L
                }
                AudioOutputFormat.FLAC -> {
                    ((seconds * selectedSampleRate * selectedChannelCount * 2.0) * 0.55).toLong()
                }
                AudioOutputFormat.AMR_WB -> {
                    ((seconds * 23_850.0) / 8.0).toLong()
                }
                else -> {
                    ((seconds * selectedBitrateKbps.coerceAtLeast(64) * 1000.0) / 8.0).toLong()
                }
            }
            return formatBytes(estimatedBytes)
        }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.ROOT, "%.0f KB", kb.coerceAtLeast(1.0))
            val mb = kb / 1024.0
            return String.format(Locale.ROOT, "%.1f MB", mb)
        }

        fun formatDurationMs(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
