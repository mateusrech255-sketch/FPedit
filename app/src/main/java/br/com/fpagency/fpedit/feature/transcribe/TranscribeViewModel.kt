package br.com.fpagency.fpedit.feature.transcribe

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.SpeechTranscriber
import br.com.fpagency.fpedit.data.media.TranscribedSegment
import br.com.fpagency.fpedit.data.media.TranscribedWord
import br.com.fpagency.fpedit.data.media.TranscriptionStatus
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.CaptionTemplateCatalog
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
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
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class TranscribeViewModel @Inject constructor(
    private val speechTranscriber: SpeechTranscriber,
    private val mediaInspector: MediaInspector,
    private val audioToolsRepository: AudioToolsRepository,
    private val projectRepository: ProjectRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(TranscribeUiState())
    val uiState: StateFlow<TranscribeUiState> = _uiState.asStateFlow()

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    private var transcriptionJob: Job? = null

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

    fun setLanguage(language: CaptionLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun setViewMode(mode: TranscribeViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setIncludeTimestamps(include: Boolean) {
        _uiState.update { it.copy(includeTimestamps = include) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearSource() {
        transcriptionJob?.cancel()
        _uiState.update { current ->
            TranscribeUiState(
                recentVideoProjects = current.recentVideoProjects,
                language = current.language
            )
        }
    }

    fun cancelTranscription() {
        transcriptionJob?.cancel()
        _uiState.update {
            it.copy(
                isTranscribing = false,
                progressMessage = "",
                feedbackMessage = "Transcrição cancelada."
            )
        }
    }

    fun transcribeVideoUri(uriString: String) {
        transcriptionJob?.cancel()
        transcriptionJob = viewModelScope.launch {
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
                    it.copy(
                        feedbackMessage = "Selecione um arquivo de vídeo com áudio para transcrever."
                    )
                }
                return@launch
            }

            val durationUs = metadata?.durationUs?.takeIf { it > 0L } ?: 0L
            val width = metadata?.width?.takeIf { it > 0 } ?: 1080
            val height = metadata?.height?.takeIf { it > 0 } ?: 1920
            val rotation = metadata?.rotation ?: 0

            _uiState.update {
                it.copy(
                    selectedVideoUri = uriString,
                    selectedProjectId = null,
                    sourceTitle = displayName,
                    sourceThumbnailUri = uriString,
                    sourceDurationUs = durationUs,
                    sourceWidth = width,
                    sourceHeight = height,
                    sourceRotation = rotation,
                    isTranscribing = true,
                    progressMessage = "Preparando áudio do vídeo...",
                    status = null,
                    errorMessage = null,
                    segments = emptyList(),
                    fullText = "",
                    detectedLanguage = null,
                    searchQuery = ""
                )
            }

            val output = speechTranscriber.transcribeClip(
                uriString = uriString,
                sourceStartUs = 0L,
                sourceEndUs = if (durationUs > 0L) durationUs else Long.MAX_VALUE,
                languageTag = _uiState.value.language.bcp47Tag,
                onProgress = { msg ->
                    _uiState.update { it.copy(progressMessage = msg) }
                }
            )

            if (output.status == TranscriptionStatus.SUCCESS && output.segments.isNotEmpty()) {
                val items = output.segments.mapIndexed { idx, seg ->
                    TranscribedSegmentItem(
                        id = "seg_${idx}_${seg.startMs}",
                        text = seg.text,
                        startMs = seg.startMs,
                        endMs = seg.endMs,
                        words = seg.words
                    )
                }
                val combinedText = items.joinToString("\n") { it.text.trim() }.trim()
                val resolvedDurationUs = if (durationUs > 0L) durationUs else output.durationMs * 1000L
                _uiState.update {
                    it.copy(
                        sourceDurationUs = resolvedDurationUs,
                        isTranscribing = false,
                        progressMessage = "",
                        status = TranscriptionStatus.SUCCESS,
                        detectedLanguage = output.detectedLanguage,
                        segments = items,
                        fullText = combinedText,
                        errorMessage = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isTranscribing = false,
                        progressMessage = "",
                        status = output.status,
                        detectedLanguage = output.detectedLanguage,
                        errorMessage = output.errorMessage ?: "Não foi possível detectar fala neste vídeo."
                    )
                }
            }
        }
    }

    fun transcribeProject(project: Project) {
        val videoClips = project.tracks
            .filter { it.type == TrackType.VIDEO && !it.isMuted }
            .flatMap { it.clips.filterIsInstance<VideoClip>() }
            .filter { !it.isImage && !it.isMuted }
            .sortedBy { it.startPositionUs }

        if (videoClips.isEmpty()) {
            _uiState.update {
                it.copy(feedbackMessage = "Este projeto não possui clipes de vídeo com áudio ativo.")
            }
            return
        }

        transcriptionJob?.cancel()
        transcriptionJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedVideoUri = null,
                    selectedProjectId = project.id,
                    sourceTitle = project.name,
                    sourceThumbnailUri = project.thumbnail ?: videoClips.firstOrNull()?.sourceUri,
                    sourceDurationUs = project.durationUs,
                    sourceWidth = project.width,
                    sourceHeight = project.height,
                    sourceRotation = 0,
                    isTranscribing = true,
                    progressMessage = "Preparando áudio do projeto...",
                    status = null,
                    errorMessage = null,
                    segments = emptyList(),
                    fullText = "",
                    detectedLanguage = null,
                    searchQuery = ""
                )
            }

            val collectedSegments = mutableListOf<TranscribedSegmentItem>()
            var lastStatus: TranscriptionStatus? = null
            var lastError: String? = null
            var detectedLang: String? = null
            val languageTag = _uiState.value.language.bcp47Tag
            var effectiveLanguageTag: String? = languageTag

            for ((clipIndex, clip) in videoClips.withIndex()) {
                val clipLabel = if (videoClips.size > 1) {
                    "Clipe ${clipIndex + 1}/${videoClips.size}: "
                } else ""

                val output = speechTranscriber.transcribeClip(
                    uriString = clip.sourceUri,
                    sourceStartUs = clip.sourceStartUs,
                    sourceEndUs = clip.sourceEndUs,
                    languageTag = effectiveLanguageTag,
                    onProgress = { msg ->
                        _uiState.update { it.copy(progressMessage = "$clipLabel$msg") }
                    }
                )

                if (output.status == TranscriptionStatus.SUCCESS && output.segments.isNotEmpty()) {
                    if (detectedLang == null) detectedLang = output.detectedLanguage
                    if (effectiveLanguageTag == null && !output.detectedLanguage.isNullOrBlank()) {
                        effectiveLanguageTag = output.detectedLanguage
                    }
                    val timelineOffsetMs = clip.startPositionUs / 1000L
                    val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
                    output.segments.forEachIndexed { segIdx, seg ->
                        val mappedWords = seg.words.map { w ->
                            TranscribedWord(
                                text = w.text,
                                startMs = timelineOffsetMs + (w.startMs / speed).toLong(),
                                endMs = timelineOffsetMs + (w.endMs / speed).toLong(),
                                confidence = w.confidence
                            )
                        }
                        val mappedStart = timelineOffsetMs + (seg.startMs / speed).toLong()
                        val mappedEnd = timelineOffsetMs + (seg.endMs / speed).toLong()
                        collectedSegments.add(
                            TranscribedSegmentItem(
                                id = "proj_${clipIndex}_${segIdx}_$mappedStart",
                                text = seg.text,
                                startMs = mappedStart,
                                endMs = mappedEnd.coerceAtLeast(mappedStart + 100L),
                                words = mappedWords
                            )
                        )
                    }
                } else {
                    lastStatus = output.status
                    if (!output.errorMessage.isNullOrBlank()) {
                        lastError = output.errorMessage
                    }
                }
            }

            if (collectedSegments.isNotEmpty()) {
                val sorted = collectedSegments.sortedBy { it.startMs }
                val combinedText = sorted.joinToString("\n") { it.text.trim() }.trim()
                _uiState.update {
                    it.copy(
                        isTranscribing = false,
                        progressMessage = "",
                        status = TranscriptionStatus.SUCCESS,
                        detectedLanguage = detectedLang,
                        segments = sorted,
                        fullText = combinedText,
                        errorMessage = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isTranscribing = false,
                        progressMessage = "",
                        status = lastStatus ?: TranscriptionStatus.NO_SPEECH,
                        errorMessage = lastError ?: "Nenhuma fala reconhecida nos clipes deste projeto."
                    )
                }
            }
        }
    }

    fun retryTranscription() {
        val state = _uiState.value
        val uri = state.selectedVideoUri
        val projectId = state.selectedProjectId
        if (!uri.isNullOrBlank()) {
            transcribeVideoUri(uri)
        } else if (!projectId.isNullOrBlank()) {
            val proj = state.recentVideoProjects.firstOrNull { it.id == projectId }
            if (proj != null) {
                transcribeProject(proj)
            }
        }
    }

    fun updateFullText(newText: String) {
        _uiState.update { it.copy(fullText = newText) }
    }

    fun updateSegmentText(segmentId: String, newText: String) {
        _uiState.update { state ->
            val updated = state.segments.map { seg ->
                if (seg.id == segmentId) {
                    val tokens = newText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                    val span = (seg.endMs - seg.startMs).coerceAtLeast(tokens.size * 180L)
                    val perWord = if (tokens.isNotEmpty()) span / tokens.size else 0L
                    val rebuiltWords = tokens.mapIndexed { idx, w ->
                        val s = seg.startMs + idx * perWord
                        TranscribedWord(text = w, startMs = s, endMs = s + perWord)
                    }
                    seg.copy(text = newText, words = rebuiltWords)
                } else {
                    seg
                }
            }
            val combined = updated.joinToString("\n") { it.text.trim() }.trim()
            state.copy(segments = updated, fullText = combined)
        }
    }

    fun buildExportableText(): String {
        val state = _uiState.value
        return if (state.includeTimestamps && state.segments.isNotEmpty()) {
            state.segments.joinToString("\n") { seg ->
                "[${formatTimestampMs(seg.startMs)} - ${formatTimestampMs(seg.endMs)}] ${seg.text.trim()}"
            }
        } else {
            state.fullText.trim()
        }
    }

    fun saveTranscriptToUri(outputUri: Uri) {
        val content = buildExportableText()
        if (content.isBlank()) {
            _uiState.update { it.copy(feedbackMessage = "Nenhum texto para exportar.") }
            return
        }
        viewModelScope.launch {
            val success = withContext(ioDispatcher) {
                try {
                    context.contentResolver.openOutputStream(outputUri)?.use { stream ->
                        stream.write(content.toByteArray(Charsets.UTF_8))
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            _uiState.update {
                it.copy(
                    feedbackMessage = if (success) {
                        "Transcrição salva em arquivo .txt."
                    } else {
                        "Não foi possível salvar o arquivo .txt."
                    }
                )
            }
        }
    }

    fun notifyCopied(message: String = "Transcrição copiada para a área de transferência.") {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun openInEditorWithSubtitles(onOpenEditor: (String) -> Unit) {
        val state = _uiState.value
        if (state.segments.isEmpty() || state.isCreatingProject) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingProject = true) }
            try {
                val template = CaptionTemplateCatalog.findById("hormozi_yellow")
                val rawSegments = state.segments.map {
                    TranscribedSegment(
                        text = it.text.trim(),
                        words = it.words,
                        startMs = it.startMs,
                        endMs = it.endMs
                    )
                }
                val subtitleClips = audioToolsRepository.buildCapCutSubtitleClips(
                    segments = rawSegments,
                    timelineStartUs = 0L,
                    playbackSpeed = 1.0f,
                    template = template,
                    dynamicWordHighlight = true
                )

                val existingProjectId = state.selectedProjectId
                if (!existingProjectId.isNullOrBlank()) {
                    val existing = projectRepository.getProjectById(existingProjectId)
                    if (existing != null) {
                        val existingSubTrack = existing.tracks.firstOrNull { it.type == TrackType.SUBTITLE }
                        val updatedTracks = if (existingSubTrack != null) {
                            existing.tracks.map { tr ->
                                if (tr.id == existingSubTrack.id) tr.copy(clips = subtitleClips) else tr
                            }
                        } else {
                            existing.tracks + TimelineTrack(
                                id = UUID.randomUUID().toString(),
                                projectId = existing.id,
                                type = TrackType.SUBTITLE,
                                name = "Legendas",
                                clips = subtitleClips,
                                isMuted = false,
                                isVisible = true,
                                volume = 1.0f,
                                order = existing.tracks.size
                            )
                        }
                        projectRepository.updateProject(
                            existing.copy(
                                tracks = updatedTracks,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        _uiState.update { it.copy(isCreatingProject = false) }
                        onOpenEditor(existing.id)
                        return@launch
                    }
                }

                val uri = state.selectedVideoUri ?: return@launch
                val prefs = try {
                    userPreferencesRepository.getSnapshot()
                } catch (_: Exception) {
                    UserPreferences()
                }
                val projectId = UUID.randomUUID().toString()
                val durUs = state.sourceDurationUs.coerceAtLeast(1_000_000L)
                val videoTrack = TimelineTrack(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    type = TrackType.VIDEO,
                    name = "Vídeo 1",
                    clips = listOf(
                        VideoClip(
                            id = UUID.randomUUID().toString(),
                            sourceUri = uri,
                            startPositionUs = 0L,
                            sourceStartUs = 0L,
                            sourceEndUs = durUs,
                            durationUs = durUs,
                            playbackSpeed = 1.0f,
                            volume = 1.0f,
                            rotation = state.sourceRotation
                        )
                    ),
                    isMuted = false,
                    isVisible = true,
                    volume = 1.0f,
                    order = 0
                )
                val subtitleTrack = TimelineTrack(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    type = TrackType.SUBTITLE,
                    name = "Legendas",
                    clips = subtitleClips,
                    isMuted = false,
                    isVisible = true,
                    volume = 1.0f,
                    order = 1
                )
                val resolvedAspectRatio = when (prefs.defaultAspectRatio) {
                    "9:16" -> 9f / 16f
                    "16:9" -> 16f / 9f
                    "1:1" -> 1f
                    else -> state.sourceWidth.toFloat() / state.sourceHeight.coerceAtLeast(1).toFloat()
                }
                val newProject = Project(
                    id = projectId,
                    name = state.sourceTitle.substringBeforeLast('.').ifBlank { "Transcrição" },
                    thumbnail = uri,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    durationUs = durUs,
                    width = state.sourceWidth,
                    height = state.sourceHeight,
                    frameRate = prefs.defaultFrameRate,
                    aspectRatio = resolvedAspectRatio,
                    tracks = listOf(videoTrack, subtitleTrack),
                    exportSettings = ExportSettings(
                        format = "mp4",
                        resolution = prefs.defaultResolution,
                        frameRate = prefs.defaultFrameRate,
                        bitrate = prefs.defaultBitrateMbps.coerceIn(5, 100) * 1000,
                        codec = prefs.defaultCodec,
                        watermarkEnabled = false,
                        aiUpscalingEnabled = false,
                        opticalFlowEnabled = false
                    )
                )
                projectRepository.createProject(newProject)
                _uiState.update { it.copy(isCreatingProject = false) }
                onOpenEditor(projectId)
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isCreatingProject = false,
                        feedbackMessage = "Não foi possível abrir o vídeo no editor."
                    )
                }
            }
        }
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

    companion object {
        fun formatTimestampMs(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
