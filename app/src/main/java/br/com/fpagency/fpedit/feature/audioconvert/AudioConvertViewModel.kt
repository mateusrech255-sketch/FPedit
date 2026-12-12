package br.com.fpagency.fpedit.feature.audioconvert

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.media.AudioConversionRequest
import br.com.fpagency.fpedit.data.media.AudioConversionResult
import br.com.fpagency.fpedit.data.media.AudioConversionSegment
import br.com.fpagency.fpedit.data.media.AudioOutputFormat
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.VideoToAudioConverter
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AudioConvertViewModel @Inject constructor(
    private val converter: VideoToAudioConverter,
    private val mediaInspector: MediaInspector,
    private val projectRepository: ProjectRepository,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AudioConvertUiState())
    val uiState: StateFlow<AudioConvertUiState> = _uiState.asStateFlow()

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    private var conversionJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var selectedProjectClips: List<VideoClip> = emptyList()

    init {
        observeRecentVideoProjects()
    }

    private fun observeRecentVideoProjects() {
        viewModelScope.launch {
            projectRepository.getAllProjects().collect { projects ->
                val videoProjects = projects.filter { project ->
                    project.tracks
                        .filter { it.type == TrackType.VIDEO }
                        .flatMap { it.clips }
                        .filterIsInstance<VideoClip>()
                        .any { !it.isImage }
                }
                _uiState.update { it.copy(recentVideoProjects = videoProjects) }
            }
        }
    }

    fun selectVideoUri(uriString: String) {
        stopPreviewPlayback()
        conversionJob?.cancel()
        viewModelScope.launch {
            val parsedUri = Uri.parse(uriString)
            if (parsedUri.scheme == "content") {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        parsedUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {}
            }

            val displayName = withContext(ioDispatcher) {
                resolveDisplayName(parsedUri)
            }
            val metadata = withContext(ioDispatcher) {
                mediaInspector.inspectMedia(uriString)
            }

            if (metadata?.isImage == true) {
                _uiState.update {
                    it.copy(feedbackMessage = "Selecione um arquivo de vídeo com áudio para converter.")
                }
                return@launch
            }

            val durationUs = metadata?.durationUs?.takeIf { it > 0L } ?: 0L
            val baseName = displayName.substringBeforeLast('.').ifBlank { "Audio_FPEdit" }
            selectedProjectClips = emptyList()

            _uiState.update { current ->
                current.copy(
                    selectedVideoUri = uriString,
                    selectedProjectId = null,
                    sourceTitle = displayName,
                    sourceThumbnailUri = uriString,
                    sourceDurationUs = durationUs,
                    outputName = baseName,
                    isConverting = false,
                    progress = 0f,
                    progressMessage = "",
                    errorMessage = null,
                    result = null
                )
            }
        }
    }

    fun selectProject(project: Project) {
        stopPreviewPlayback()
        conversionJob?.cancel()
        val videoClips = project.tracks
            .filter { it.type == TrackType.VIDEO && !it.isMuted }
            .flatMap { it.clips.filterIsInstance<VideoClip>() }
            .filter { !it.isImage && !it.isMuted }

        if (videoClips.isEmpty()) {
            _uiState.update {
                it.copy(feedbackMessage = "Este projeto não possui clipes de vídeo com áudio ativo.")
            }
            return
        }

        selectedProjectClips = videoClips.sortedBy { it.startPositionUs }
        _uiState.update { current ->
            current.copy(
                selectedVideoUri = null,
                selectedProjectId = project.id,
                sourceTitle = project.name,
                sourceThumbnailUri = project.thumbnail ?: videoClips.firstOrNull()?.sourceUri,
                sourceDurationUs = project.durationUs,
                outputName = project.name.ifBlank { "Audio_FPEdit" },
                isConverting = false,
                progress = 0f,
                progressMessage = "",
                errorMessage = null,
                result = null
            )
        }
    }

    fun selectFormat(format: AudioOutputFormat) {
        stopPreviewPlayback()
        _uiState.update { current ->
            current.copy(
                selectedFormat = format,
                selectedBitrateKbps = format.defaultBitrateKbps,
                selectedSampleRate = format.defaultSampleRate,
                selectedChannelCount = if (format.supportsStereo) {
                    current.selectedChannelCount.coerceIn(1, 2)
                } else {
                    1
                },
                errorMessage = null,
                result = null
            )
        }
    }

    fun setBitrateKbps(kbps: Int) {
        _uiState.update { current ->
            val allowed = current.selectedFormat.bitrateOptionsKbps
            val resolved = if (allowed.isEmpty() || kbps in allowed) kbps else current.selectedBitrateKbps
            current.copy(selectedBitrateKbps = resolved, result = null, errorMessage = null)
        }
    }

    fun setSampleRate(sampleRate: Int) {
        _uiState.update { current ->
            val allowed = current.selectedFormat.supportedSampleRates
            val resolved = if (sampleRate in allowed) sampleRate else current.selectedSampleRate
            current.copy(selectedSampleRate = resolved, result = null, errorMessage = null)
        }
    }

    fun setChannelCount(channels: Int) {
        _uiState.update { current ->
            val resolved = if (current.selectedFormat.supportsStereo) {
                channels.coerceIn(1, 2)
            } else {
                1
            }
            current.copy(selectedChannelCount = resolved, result = null, errorMessage = null)
        }
    }

    fun setOutputName(name: String) {
        _uiState.update { it.copy(outputName = name) }
    }

    fun clearSource() {
        stopPreviewPlayback()
        conversionJob?.cancel()
        selectedProjectClips = emptyList()
        _uiState.update { current ->
            AudioConvertUiState(
                recentVideoProjects = current.recentVideoProjects,
                selectedFormat = current.selectedFormat,
                selectedBitrateKbps = current.selectedBitrateKbps,
                selectedSampleRate = current.selectedSampleRate,
                selectedChannelCount = current.selectedChannelCount
            )
        }
    }

    fun cancelConversion() {
        conversionJob?.cancel()
        _uiState.update {
            it.copy(
                isConverting = false,
                progress = 0f,
                progressMessage = "",
                feedbackMessage = "Conversão cancelada."
            )
        }
    }

    fun startConversion() {
        val state = _uiState.value
        if (!state.hasSource || state.isConverting) return

        stopPreviewPlayback()
        val segments = buildSegments(state)
        if (segments.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Nenhum clipe de vídeo válido encontrado para extrair o áudio.")
            }
            return
        }

        val request = AudioConversionRequest(
            segments = segments,
            outputBaseName = state.outputName.ifBlank { state.sourceTitle.ifBlank { "FPEdit_Audio" } },
            format = state.selectedFormat,
            bitrateKbps = state.selectedBitrateKbps,
            sampleRate = state.selectedSampleRate,
            channelCount = state.selectedChannelCount
        )

        conversionJob?.cancel()
        conversionJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isConverting = true,
                    progress = 0.01f,
                    progressMessage = "Iniciando conversão...",
                    errorMessage = null,
                    result = null
                )
            }

            val output = converter.convert(request) { progress, msg ->
                _uiState.update {
                    it.copy(
                        progress = progress.coerceIn(0f, 1f),
                        progressMessage = msg
                    )
                }
            }

            when (output) {
                is AudioConversionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isConverting = false,
                            progress = 1f,
                            progressMessage = "",
                            result = output,
                            errorMessage = null,
                            feedbackMessage = "Áudio salvo em Música/FPEdit."
                        )
                    }
                }
                is AudioConversionResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isConverting = false,
                            progress = 0f,
                            progressMessage = "",
                            errorMessage = output.message,
                            result = null
                        )
                    }
                }
            }
        }
    }

    private fun buildSegments(state: AudioConvertUiState): List<AudioConversionSegment> {
        val uri = state.selectedVideoUri
        if (!uri.isNullOrBlank()) {
            return listOf(
                AudioConversionSegment(
                    uriString = uri,
                    startUs = 0L,
                    endUs = if (state.sourceDurationUs > 0L) state.sourceDurationUs else Long.MAX_VALUE
                )
            )
        }

        val projId = state.selectedProjectId ?: return emptyList()
        val clips = selectedProjectClips.ifEmpty {
            state.recentVideoProjects.firstOrNull { it.id == projId }
                ?.tracks
                ?.filter { it.type == TrackType.VIDEO && !it.isMuted }
                ?.flatMap { it.clips.filterIsInstance<VideoClip>() }
                ?.filter { !it.isImage && !it.isMuted }
                ?.sortedBy { it.startPositionUs }
                .orEmpty()
        }
        return clips.map { clip ->
            AudioConversionSegment(
                uriString = clip.sourceUri,
                startUs = clip.sourceStartUs,
                endUs = clip.sourceEndUs
            )
        }
    }

    fun togglePreviewPlayback() {
        val result = _uiState.value.result ?: return
        if (_uiState.value.isPlayingPreview) {
            stopPreviewPlayback()
            return
        }

        try {
            stopPreviewPlayback()
            val player = MediaPlayer().apply {
                setDataSource(context, Uri.parse(result.outputUri))
                setOnCompletionListener {
                    stopPreviewPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPreviewPlayback()
                    _uiState.update {
                        it.copy(feedbackMessage = "Não foi possível reproduzir este formato no player.")
                    }
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _uiState.update { it.copy(isPlayingPreview = true) }
        } catch (_: Exception) {
            stopPreviewPlayback()
            _uiState.update {
                it.copy(feedbackMessage = "Não foi possível reproduzir a prévia do áudio.")
            }
        }
    }

    fun stopPreviewPlayback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        _uiState.update { it.copy(isPlayingPreview = false) }
    }

    fun saveCopyToUri(destinationUri: Uri) {
        val result = _uiState.value.result ?: return
        viewModelScope.launch {
            val copied = withContext(ioDispatcher) {
                try {
                    val srcUri = Uri.parse(result.outputUri)
                    context.contentResolver.openInputStream(srcUri)?.use { input ->
                        context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                            input.copyTo(output)
                        }
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            _uiState.update {
                it.copy(
                    feedbackMessage = if (copied) {
                        "Arquivo exportado com sucesso."
                    } else {
                        "Não foi possível exportar o arquivo para o destino escolhido."
                    }
                )
            }
        }
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    override fun onCleared() {
        stopPreviewPlayback()
        conversionJob?.cancel()
        super.onCleared()
    }

    private fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) {
                                val name = cursor.getString(idx)
                                if (!name.isNullOrBlank()) return name
                            }
                        }
                    }
            } catch (_: Exception) {}
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Vídeo selecionado"
    }
}
