package br.com.fpagency.fpedit.feature.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.BuiltInSfx
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.media.TranscriptionStatus
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.AdjustParamType
import br.com.fpagency.fpedit.domain.model.AdjustQualityCatalog
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.CaptionTemplate
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.timeline.AddClipOrCreateTrackCommand
import br.com.fpagency.fpedit.domain.timeline.TimelineEngine
import br.com.fpagency.fpedit.domain.timeline.durationUs
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class EditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val projectRepository: ProjectRepository,
    val timelineEngine: TimelineEngine,
    val mediaPlayerController: MediaPlayerController,
    val thumbnailRepository: ThumbnailRepository,
    private val mediaInspector: MediaInspector,
    private val audioToolsRepository: AudioToolsRepository,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    private data class LocalUiState(
        val selectedTrackId: String? = null,
        val selectedClipId: String? = null,
        val zoomLevel: Float = 1.0f,
        val isLoading: Boolean = true,
        val hasUnsavedChanges: Boolean = false,
        val isRecordingVoiceover: Boolean = false,
        val recordingDurationMs: Long = 0L,
        val isGeneratingSubtitles: Boolean = false,
        val subtitleGenerationStatus: String? = null,
        val autoCaptionConfig: AutoCaptionConfig = AutoCaptionConfig(),
        val feedbackMessage: String? = null,
    )

    private val _localUiState = MutableStateFlow(LocalUiState())
    private var initialProjectSnapshot: Project? = null
    private var recordingTimerJob: Job? = null

    val builtInSfxCatalog: List<BuiltInSfx>
        get() = audioToolsRepository.builtInSfxCatalog

    val uiState: StateFlow<EditorUiState> = combine(
        timelineEngine.projectState,
        mediaPlayerController.currentPositionUs,
        mediaPlayerController.durationUs,
        mediaPlayerController.isPlaying,
        _localUiState
    ) { project, currentPositionUs, playerDurationUs, isPlaying, local ->
        val durationUs = if (project.durationUs > 0L) project.durationUs else playerDurationUs
        EditorUiState(
            project = project,
            currentPositionUs = currentPositionUs,
            durationUs = durationUs,
            isPlaying = isPlaying,
            selectedTrackId = local.selectedTrackId,
            selectedClipId = local.selectedClipId,
            zoomLevel = local.zoomLevel,
            canUndo = timelineEngine.canUndo(),
            canRedo = timelineEngine.canRedo(),
            isLoading = local.isLoading,
            hasUnsavedChanges = local.hasUnsavedChanges,
            isRecordingVoiceover = local.isRecordingVoiceover,
            recordingDurationMs = local.recordingDurationMs,
            isGeneratingSubtitles = local.isGeneratingSubtitles,
            subtitleGenerationStatus = local.subtitleGenerationStatus,
            autoCaptionConfig = local.autoCaptionConfig,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EditorUiState()
    )

    init {
        mediaPlayerController.initialize()
        timelineEngine.projectState
            .onEach { project ->
                mediaPlayerController.syncWithProject(project)
            }
            .launchIn(viewModelScope)

        val projectId: String? = savedStateHandle["projectId"]
        if (!projectId.isNullOrEmpty()) {
            loadProject(projectId)
        } else {
            _localUiState.update { it.copy(isLoading = false) }
        }
    }

    fun loadProject(projectId: String) {
        viewModelScope.launch {
            _localUiState.update { it.copy(isLoading = true) }
            val project = projectRepository.getProjectById(projectId)
            if (project != null) {
                initialProjectSnapshot = project
                timelineEngine.setProject(project)
                mediaPlayerController.syncWithProject(project)
                val firstClip = project.tracks
                    .firstOrNull { it.type == TrackType.VIDEO }
                    ?.let { track -> track.clips.firstOrNull()?.let { track.id to it.id } }
                _localUiState.update {
                    it.copy(
                        selectedTrackId = firstClip?.first,
                        selectedClipId = firstClip?.second,
                        hasUnsavedChanges = false
                    )
                }
            }
            _localUiState.update { it.copy(isLoading = false) }
        }
    }

    fun clearFeedbackMessage() {
        _localUiState.update { it.copy(feedbackMessage = null) }
    }

    fun togglePlayPause() {
        if (mediaPlayerController.isPlaying.value) {
            mediaPlayerController.pause()
        } else {
            mediaPlayerController.play()
        }
    }

    fun pausePlayback() {
        if (mediaPlayerController.isPlaying.value) {
            mediaPlayerController.pause()
        }
    }

    fun seekTo(positionUs: Long) {
        mediaPlayerController.seekTo(positionUs)
    }

    fun selectClip(trackId: String?, clipId: String?) {
        _localUiState.update {
            it.copy(selectedTrackId = trackId, selectedClipId = clipId)
        }
    }

    fun getSelectedClip(): Pair<TimelineTrack, Clip>? {
        val project = timelineEngine.currentProject
        val trackId = _localUiState.value.selectedTrackId
        val clipId = _localUiState.value.selectedClipId
        if (trackId != null && clipId != null) {
            val track = project.tracks.find { it.id == trackId }
            val clip = track?.clips?.find { it.id == clipId }
            if (track != null && clip != null) return track to clip
        }
        return null
    }

    private fun resolveTargetClipOrVideoUnderPlayhead(): Pair<TimelineTrack, Clip>? {
        getSelectedClip()?.let { return it }
        val posUs = mediaPlayerController.currentPositionUs.value
        val videoTrack = timelineEngine.currentProject.tracks.firstOrNull { it.type == TrackType.VIDEO }
        val clip = videoTrack?.clips?.firstOrNull { posUs >= it.startPositionUs && posUs < it.endPositionUs }
        return if (videoTrack != null && clip != null) videoTrack to clip else null
    }

    fun splitCurrentClip() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um clipe para dividir")
            return
        }
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        val minMarginUs = 50_000L
        if (currentPosUs <= clip.startPositionUs + minMarginUs || currentPosUs >= clip.endPositionUs - minMarginUs) {
            showFeedback("Mova a agulha para dentro do clipe para dividir")
            return
        }
        val newClipId = UUID.randomUUID().toString()
        timelineEngine.splitClip(
            trackId = track.id,
            clipId = clip.id,
            splitPositionUs = currentPosUs,
            newClipId = newClipId
        )
        selectClip(track.id, newClipId)
        markDirtyAndPersist()
    }

    fun removeSelectedClip() {
        val trackId = _localUiState.value.selectedTrackId ?: return
        val clipId = _localUiState.value.selectedClipId ?: return
        timelineEngine.removeClip(trackId = trackId, clipId = clipId)
        selectClip(null, null)
        markDirtyAndPersist()
    }

    fun duplicateSelectedClip() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um clipe para duplicar")
            return
        }
        val newClipId = UUID.randomUUID().toString()
        val insertPosUs = clip.endPositionUs
        val duplicatedClip: Clip = when (clip) {
            is VideoClip -> clip.copy(id = newClipId, startPositionUs = insertPosUs)
            is AudioClip -> clip.copy(id = newClipId, startPositionUs = insertPosUs)
            is TextOverlay -> clip.copy(id = newClipId, startPositionUs = insertPosUs)
            is OverlayClip -> clip.copy(id = newClipId, startPositionUs = insertPosUs)
            is SubtitleClip -> clip.copy(id = newClipId, startPositionUs = insertPosUs)
        }

        if (track.type == TrackType.VIDEO) {
            val shiftUs = clip.durationUs
            timelineEngine.updateProject { project ->
                project.copy(
                    tracks = project.tracks.map { t ->
                        if (t.id != track.id) {
                            t
                        } else {
                            val updatedClips = mutableListOf<Clip>()
                            t.clips.sortedBy { it.startPositionUs }.forEach { existing ->
                                if (existing.id == clip.id) {
                                    updatedClips.add(existing)
                                    updatedClips.add(duplicatedClip)
                                } else if (existing.startPositionUs >= insertPosUs) {
                                    val shifted = when (existing) {
                                        is VideoClip -> existing.copy(startPositionUs = existing.startPositionUs + shiftUs)
                                        is AudioClip -> existing.copy(startPositionUs = existing.startPositionUs + shiftUs)
                                        is TextOverlay -> existing.copy(startPositionUs = existing.startPositionUs + shiftUs)
                                        is OverlayClip -> existing.copy(startPositionUs = existing.startPositionUs + shiftUs)
                                        is SubtitleClip -> existing.copy(startPositionUs = existing.startPositionUs + shiftUs)
                                    }
                                    updatedClips.add(shifted)
                                } else {
                                    updatedClips.add(existing)
                                }
                            }
                            t.copy(clips = updatedClips)
                        }
                    }
                )
            }
        } else {
            timelineEngine.addClip(track.id, duplicatedClip)
        }

        selectClip(track.id, newClipId)
        markDirtyAndPersist()
    }

    fun toggleMainVideoTrackMute() {
        val videoTrack = timelineEngine.currentProject.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val nextMuted = !videoTrack.isMuted
        timelineEngine.updateProject { project ->
            project.copy(
                tracks = project.tracks.map { t ->
                    if (t.type == TrackType.VIDEO) t.copy(isMuted = nextMuted) else t
                }
            )
        }
        markDirtyAndPersist()
    }

    fun moveClip(trackId: String, clipId: String, newStartUs: Long) {
        val snappedUs = timelineEngine.snapPosition(newStartUs.coerceAtLeast(0L))
        timelineEngine.moveClip(trackId, clipId, snappedUs)
        markDirtyAndPersist()
    }

    fun trimClip(trackId: String, clipId: String, newSourceStartUs: Long, newSourceEndUs: Long) {
        timelineEngine.trimClip(trackId, clipId, newSourceStartUs, newSourceEndUs)
        markDirtyAndPersist()
    }

    fun setSelectedClipSpeed(speed: Float) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = true) { target ->
            when (target) {
                is VideoClip -> {
                    val newDur = ((target.sourceEndUs - target.sourceStartUs) / safeSpeed).toLong()
                        .coerceAtLeast(100_000L)
                    target.copy(playbackSpeed = safeSpeed, durationUs = newDur)
                }
                is AudioClip -> target.copy(playbackSpeed = safeSpeed)
                is OverlayClip -> {
                    val newDur = ((target.sourceEndUs - target.sourceStartUs) / safeSpeed).toLong()
                        .coerceAtLeast(100_000L)
                    target.copy(playbackSpeed = safeSpeed, durationUs = newDur)
                }
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun setSelectedClipVolume(volume: Float) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val safeVol = volume.coerceIn(0.0f, 2.0f)
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(volume = safeVol, isMuted = safeVol == 0f)
                is AudioClip -> target.copy(volume = safeVol, isMuted = safeVol == 0f)
                is OverlayClip -> target.copy(volume = safeVol, isMuted = safeVol == 0f)
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun toggleMuteSelectedClip() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> {
                    val nextMuted = !target.isMuted
                    val restoredVol = if (!nextMuted && target.volume == 0f) 1.0f else target.volume
                    target.copy(isMuted = nextMuted, volume = restoredVol)
                }
                is AudioClip -> {
                    val nextMuted = !target.isMuted
                    val restoredVol = if (!nextMuted && target.volume == 0f) 1.0f else target.volume
                    target.copy(isMuted = nextMuted, volume = restoredVol)
                }
                is OverlayClip -> {
                    val nextMuted = !target.isMuted
                    val restoredVol = if (!nextMuted && target.volume == 0f) 1.0f else target.volume
                    target.copy(isMuted = nextMuted, volume = restoredVol)
                }
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun undo() {
        if (timelineEngine.canUndo()) {
            timelineEngine.undo()
            markDirtyAndPersist()
        }
    }

    fun redo() {
        if (timelineEngine.canRedo()) {
            timelineEngine.redo()
            markDirtyAndPersist()
        }
    }

    fun setAspectRatio(ratioLabel: String) {
        val (aspect, width, height) = when (ratioLabel) {
            "9:16" -> Triple(9f / 16f, 1080, 1920)
            "1:1" -> Triple(1f, 1080, 1080)
            else -> Triple(16f / 9f, 1920, 1080)
        }
        timelineEngine.updateProject { project ->
            project.copy(
                aspectRatio = aspect,
                width = width,
                height = height
            )
        }
        markDirtyAndPersist()
    }

    fun applyCanvasBackground(
        background: CanvasBackground,
        applyToAll: Boolean = true,
        targetClipId: String? = null
    ) {
        if (background.type == CanvasBackgroundType.IMAGE && !background.imageUri.isNullOrBlank()) {
            takePersistablePermission(background.imageUri)
        }
        val normalized = if (background.type == CanvasBackgroundType.NONE) {
            CanvasBackground()
        } else {
            background
        }

        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO }
        val resolvedTargetId = targetClipId
            ?: (getSelectedClip()?.second as? VideoClip)?.id
            ?: (resolveTargetClipOrVideoUnderPlayhead()?.second as? VideoClip)?.id
            ?: videoTrack?.clips?.filterIsInstance<VideoClip>()?.firstOrNull()?.id

        if (applyToAll || resolvedTargetId == null || videoTrack == null) {
            timelineEngine.updateProject { project ->
                project.copy(
                    tracks = project.tracks.map { track ->
                        if (track.type == TrackType.VIDEO) {
                            track.copy(
                                clips = track.clips.map { clip ->
                                    if (clip is VideoClip) clip.copy(background = normalized) else clip
                                }
                            )
                        } else {
                            track
                        }
                    },
                    exportSettings = project.exportSettings.copy(canvasBackground = normalized)
                )
            }
        } else {
            timelineEngine.updateClip(videoTrack.id, resolvedTargetId, rippleFollowingOnVideo = false) { target ->
                if (target is VideoClip) target.copy(background = normalized) else target
            }
        }
        markDirtyAndPersist()
    }

    fun updateVideoCanvasTransform(
        clipId: String? = null,
        scale: Float? = null,
        offsetX: Float? = null,
        offsetY: Float? = null,
        reset: Boolean = false
    ) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val resolvedId = clipId
            ?: (getSelectedClip()?.second as? VideoClip)?.id
            ?: (resolveTargetClipOrVideoUnderPlayhead()?.second as? VideoClip)?.id
            ?: videoTrack.clips.filterIsInstance<VideoClip>().firstOrNull()?.id
            ?: return

        timelineEngine.updateClip(videoTrack.id, resolvedId, rippleFollowingOnVideo = false) { target ->
            if (target !is VideoClip) return@updateClip target
            if (reset) {
                target.copy(canvasScale = 1.0f, canvasOffsetX = 0.5f, canvasOffsetY = 0.5f)
            } else {
                target.copy(
                    canvasScale = scale?.coerceIn(0.25f, 2.5f) ?: target.canvasScale,
                    canvasOffsetX = offsetX?.coerceIn(0f, 1f) ?: target.canvasOffsetX,
                    canvasOffsetY = offsetY?.coerceIn(0f, 1f) ?: target.canvasOffsetY
                )
            }
        }
        markDirtyAndPersist()
    }

    fun updateExportQuality(resolution: String, frameRate: Int) {
        val baseBitrate = when {
            resolution.contains("4K", ignoreCase = true) -> 35
            resolution.contains("2K", ignoreCase = true) -> 22
            resolution.contains("720", ignoreCase = true) -> 6
            else -> 12
        }
        val recommendedBitrate = if (frameRate >= 50) (baseBitrate * 1.35f).toInt() else baseBitrate
        timelineEngine.updateProject { project ->
            project.copy(
                frameRate = frameRate,
                exportSettings = project.exportSettings.copy(
                    resolution = resolution,
                    frameRate = frameRate,
                    bitrate = recommendedBitrate
                )
            )
        }
        markDirtyAndPersist()
    }

    fun addMediaClip(uri: String) {
        addMediaClips(listOf(uri))
    }

    fun addMediaClips(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val currentProj = timelineEngine.currentProject
            val existingVideoTrack = currentProj.tracks.firstOrNull { it.type == TrackType.VIDEO }
            val videoTrackTemplate = existingVideoTrack ?: TimelineTrack(
                id = UUID.randomUUID().toString(),
                projectId = currentProj.id,
                type = TrackType.VIDEO,
                name = "Vídeo 1",
                clips = emptyList(),
                isMuted = false,
                isVisible = true,
                volume = 1.0f,
                order = 0
            )

            var cursorUs = existingVideoTrack?.clips?.maxOfOrNull { it.endPositionUs } ?: 0L
            val commands = mutableListOf<AddClipOrCreateTrackCommand>()
            var lastClipId: String? = null

            for (uri in uris) {
                takePersistablePermission(uri)
                val metadata = mediaInspector.inspectMedia(uri)
                val clipDurationUs = metadata?.durationUs?.takeIf { it > 0 } ?: 5_000_000L
                val clipId = UUID.randomUUID().toString()
                val newClip = VideoClip(
                    id = clipId,
                    sourceUri = uri,
                    startPositionUs = cursorUs,
                    sourceStartUs = 0L,
                    sourceEndUs = clipDurationUs,
                    durationUs = clipDurationUs,
                    playbackSpeed = 1.0f,
                    volume = 1.0f,
                    rotation = metadata?.rotation ?: 0,
                    isImage = metadata?.isImage == true
                )
                commands.add(
                    AddClipOrCreateTrackCommand(
                        targetTrackId = existingVideoTrack?.id,
                        newTrackTemplate = videoTrackTemplate,
                        clip = newClip
                    )
                )
                cursorUs += clipDurationUs
                lastClipId = clipId
            }

            if (commands.size == 1) {
                timelineEngine.addClipOrCreateTrack(
                    targetTrackId = existingVideoTrack?.id,
                    newTrackTemplate = videoTrackTemplate,
                    clip = commands[0].clip
                )
            } else {
                timelineEngine.addClipsBatch(commands)
            }

            selectClip(videoTrackTemplate.id, lastClipId)
            markDirtyAndPersist()
        }
    }

    // --- ÁUDIO ---
    fun addAudioClip(uri: String, title: String? = null, category: String = "music") {
        viewModelScope.launch {
            takePersistablePermission(uri)
            val metadata = mediaInspector.inspectMedia(uri)
            val durationUs = metadata?.durationUs?.takeIf { it > 0L } ?: 10_000_000L
            val startUs = mediaPlayerController.currentPositionUs.value.coerceAtLeast(0L)
            val proj = timelineEngine.currentProject
            val existingAudioTrack = proj.tracks.firstOrNull { it.type == TrackType.AUDIO }
            val audioTrackTemplate = existingAudioTrack ?: TimelineTrack(
                id = UUID.randomUUID().toString(),
                projectId = proj.id,
                type = TrackType.AUDIO,
                name = "Áudio",
                clips = emptyList(),
                isMuted = false,
                isVisible = true,
                volume = 1.0f,
                order = 1
            )

            val displayTitle = title?.takeIf { it.isNotBlank() }
                ?: Uri.parse(uri).lastPathSegment?.substringAfterLast('/')
                ?: "Áudio"

            val clip = AudioClip(
                id = UUID.randomUUID().toString(),
                sourceUri = uri,
                startPositionUs = startUs,
                sourceStartUs = 0L,
                sourceEndUs = durationUs,
                volume = 1.0f,
                fadeInUs = 0L,
                fadeOutUs = 0L,
                title = displayTitle,
                category = category
            )

            timelineEngine.addClipOrCreateTrack(
                targetTrackId = existingAudioTrack?.id,
                newTrackTemplate = audioTrackTemplate,
                clip = clip
            )
            selectClip(audioTrackTemplate.id, clip.id)
            markDirtyAndPersist()
            showFeedback("Áudio \"$displayTitle\" adicionado")
        }
    }

    fun addBuiltInSfx(sfx: BuiltInSfx) {
        viewModelScope.launch {
            val file = audioToolsRepository.getOrCreateSfxFile(sfx.id)
            val uri = Uri.fromFile(file).toString()
            addAudioClip(uri = uri, title = "SFX: ${sfx.label}", category = "sfx")
        }
    }

    fun startVoiceoverRecording() {
        pausePlayback()
        try {
            audioToolsRepository.startVoiceoverRecording()
            _localUiState.update { it.copy(isRecordingVoiceover = true, recordingDurationMs = 0L) }
            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                val startMs = System.currentTimeMillis()
                while (isActive) {
                    _localUiState.update {
                        it.copy(recordingDurationMs = System.currentTimeMillis() - startMs)
                    }
                    delay(100L)
                }
            }
        } catch (e: Exception) {
            _localUiState.update { it.copy(isRecordingVoiceover = false, recordingDurationMs = 0L) }
            showFeedback("Não foi possível iniciar a gravação: ${e.localizedMessage}")
        }
    }

    fun stopVoiceoverRecordingAndAddClip() {
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        val file: File? = audioToolsRepository.stopVoiceoverRecording()
        _localUiState.update { it.copy(isRecordingVoiceover = false, recordingDurationMs = 0L) }
        if (file != null) {
            addAudioClip(
                uri = Uri.fromFile(file).toString(),
                title = "Narração",
                category = "voiceover"
            )
        } else {
            showFeedback("Gravação vazia descartada")
        }
    }

    fun cancelVoiceoverRecording() {
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        audioToolsRepository.cancelVoiceoverRecording()
        _localUiState.update { it.copy(isRecordingVoiceover = false, recordingDurationMs = 0L) }
    }

    fun updateSelectedAudioFades(fadeInUs: Long, fadeOutUs: Long) {
        val (track, clip) = getSelectedClip() ?: return
        if (clip !is AudioClip) return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            (target as AudioClip).copy(
                fadeInUs = fadeInUs.coerceAtLeast(0L),
                fadeOutUs = fadeOutUs.coerceAtLeast(0L)
            )
        }
        markDirtyAndPersist()
    }

    // --- TEXTO ---
    fun addTextOverlay(
        content: String,
        fontFamily: String = "sans",
        color: String = "#FFFFFF",
        backgroundColor: String? = null,
        fontSize: Float = 24f,
        durationUs: Long = 3_000_000L,
        animation: String? = "fade"
    ) {
        if (content.isBlank()) return
        val proj = timelineEngine.currentProject
        val existingTextTrack = proj.tracks.firstOrNull { it.type == TrackType.TEXT }
        val textTrackTemplate = existingTextTrack ?: TimelineTrack(
            id = UUID.randomUUID().toString(),
            projectId = proj.id,
            type = TrackType.TEXT,
            name = "Texto",
            clips = emptyList(),
            isMuted = false,
            isVisible = true,
            volume = 1.0f,
            order = 3
        )

        val startUs = mediaPlayerController.currentPositionUs.value.coerceAtLeast(0L)
        val clip = TextOverlay(
            id = UUID.randomUUID().toString(),
            content = content.trim(),
            startPositionUs = startUs,
            durationUs = durationUs.coerceIn(500_000L, 30_000_000L),
            fontSize = fontSize.coerceIn(12f, 48f),
            color = color,
            positionX = 0.5f,
            positionY = 0.5f,
            animation = animation,
            fontFamily = fontFamily,
            backgroundColor = backgroundColor
        )

        timelineEngine.addClipOrCreateTrack(
            targetTrackId = existingTextTrack?.id,
            newTrackTemplate = textTrackTemplate,
            clip = clip
        )
        selectClip(textTrackTemplate.id, clip.id)
        markDirtyAndPersist()
    }

    fun updateTextOverlay(
        trackId: String,
        clipId: String,
        content: String? = null,
        fontFamily: String? = null,
        color: String? = null,
        backgroundColor: String? = null,
        clearBackground: Boolean = false,
        fontSize: Float? = null,
        durationUs: Long? = null,
        animation: String? = null
    ) {
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is TextOverlay) return@updateClip target
            target.copy(
                content = content ?: target.content,
                fontFamily = fontFamily ?: target.fontFamily,
                color = color ?: target.color,
                backgroundColor = if (clearBackground) null else (backgroundColor ?: target.backgroundColor),
                fontSize = fontSize ?: target.fontSize,
                durationUs = durationUs ?: target.durationUs,
                animation = animation ?: target.animation
            )
        }
        markDirtyAndPersist()
    }

    fun moveTextOverlay(trackId: String, clipId: String, posX: Float, posY: Float) {
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is TextOverlay) return@updateClip target
            target.copy(positionX = posX.coerceIn(0.05f, 0.95f), positionY = posY.coerceIn(0.05f, 0.95f))
        }
        markDirtyAndPersist()
    }

    // --- EFEITOS E TRANSIÇÕES ---
    fun applyFilterToClip(filterId: String, applyToAll: Boolean = false) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val normalizedFilter = if (filterId == "none") null else filterId

        if (applyToAll) {
            timelineEngine.updateProject { project ->
                project.copy(
                    tracks = project.tracks.map { track ->
                        if (track.type == TrackType.VIDEO) {
                            track.copy(
                                clips = track.clips.map { clip ->
                                    if (clip is VideoClip) clip.copy(filterId = normalizedFilter) else clip
                                }
                            )
                        } else track
                    }
                )
            }
        } else {
            val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
            if (clip !is VideoClip) return
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                (target as VideoClip).copy(filterId = normalizedFilter)
            }
        }
        markDirtyAndPersist()
    }

    // --- AJUSTE DE QUALIDADE DE IMAGEM (CapCut) ---
    fun updateVideoAdjustments(
        adjustments: ImageAdjustments,
        applyToAll: Boolean = false,
        targetClipId: String? = null
    ) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val clamped = clampImageAdjustments(adjustments)

        if (applyToAll) {
            timelineEngine.updateProject { project ->
                project.copy(
                    tracks = project.tracks.map { track ->
                        if (track.type == TrackType.VIDEO) {
                            track.copy(
                                clips = track.clips.map { clip ->
                                    if (clip is VideoClip) clip.copy(adjustments = clamped) else clip
                                }
                            )
                        } else {
                            track
                        }
                    }
                )
            }
        } else {
            val resolvedId = targetClipId
                ?: (getSelectedClip()?.second as? VideoClip)?.id
                ?: (resolveTargetClipOrVideoUnderPlayhead()?.second as? VideoClip)?.id
                ?: videoTrack.clips.filterIsInstance<VideoClip>().firstOrNull()?.id
                ?: return
            timelineEngine.updateClip(videoTrack.id, resolvedId, rippleFollowingOnVideo = false) { target ->
                if (target is VideoClip) target.copy(adjustments = clamped) else target
            }
        }
        markDirtyAndPersist()
    }

    fun applyAutoImageAdjustments(
        presetId: String = "auto",
        applyToAll: Boolean = false,
        targetClipId: String? = null
    ) {
        val preset = AdjustQualityCatalog.findById(presetId) ?: AdjustQualityCatalog.autoEnhance
        updateVideoAdjustments(
            adjustments = preset.adjustments,
            applyToAll = applyToAll,
            targetClipId = targetClipId
        )
        showFeedback("${preset.label} aplicado")
    }

    fun resetVideoAdjustments(
        param: AdjustParamType? = null,
        applyToAll: Boolean = false,
        targetClipId: String? = null
    ) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        if (param == null) {
            updateVideoAdjustments(
                adjustments = ImageAdjustments(),
                applyToAll = applyToAll,
                targetClipId = targetClipId
            )
            return
        }

        if (applyToAll) {
            timelineEngine.updateProject { project ->
                project.copy(
                    tracks = project.tracks.map { track ->
                        if (track.type == TrackType.VIDEO) {
                            track.copy(
                                clips = track.clips.map { clip ->
                                    if (clip is VideoClip) {
                                        clip.copy(adjustments = clip.adjustments.resetParam(param))
                                    } else clip
                                }
                            )
                        } else track
                    }
                )
            }
        } else {
            val resolvedId = targetClipId
                ?: (getSelectedClip()?.second as? VideoClip)?.id
                ?: (resolveTargetClipOrVideoUnderPlayhead()?.second as? VideoClip)?.id
                ?: videoTrack.clips.filterIsInstance<VideoClip>().firstOrNull()?.id
                ?: return
            timelineEngine.updateClip(videoTrack.id, resolvedId, rippleFollowingOnVideo = false) { target ->
                if (target is VideoClip) {
                    target.copy(adjustments = target.adjustments.resetParam(param))
                } else target
            }
        }
        markDirtyAndPersist()
    }

    private fun clampImageAdjustments(adj: ImageAdjustments): ImageAdjustments {
        var result = adj
        AdjustParamType.entries.forEach { p ->
            result = result.withParam(p, result.valueOf(p))
        }
        return result
    }

    fun applyTransitionToClip(
        transitionId: String,
        durationUs: Long = 500_000L,
        targetClipId: String? = null
    ) {
        val videoTrack = timelineEngine.currentProject.tracks.firstOrNull { it.type == TrackType.VIDEO }
        val (track, clip) = if (targetClipId != null && videoTrack != null) {
            val found = videoTrack.clips.find { it.id == targetClipId } ?: return
            videoTrack to found
        } else {
            resolveTargetClipOrVideoUnderPlayhead() ?: run {
                showFeedback("Selecione um clipe de vídeo para aplicar transição")
                return
            }
        }
        if (clip !is VideoClip) return
        val normalized = if (transitionId == "none") null else transitionId
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            (target as VideoClip).copy(
                transitionIn = normalized,
                transitionDurationUs = durationUs.coerceIn(200_000L, 1_500_000L)
            )
        }
        markDirtyAndPersist()
    }

    // --- CAMADA (OVERLAY / PiP) ---
    fun addOverlayMedia(uri: String) {
        viewModelScope.launch {
            takePersistablePermission(uri)
            val metadata = mediaInspector.inspectMedia(uri)
            val durationUs = metadata?.durationUs?.takeIf { it > 0L } ?: 5_000_000L
            val isImage = metadata?.isImage == true
            val startUs = mediaPlayerController.currentPositionUs.value.coerceAtLeast(0L)

            val proj = timelineEngine.currentProject
            val existingOverlayTrack = proj.tracks.firstOrNull { it.type == TrackType.OVERLAY }
            val overlayTrackTemplate = existingOverlayTrack ?: TimelineTrack(
                id = UUID.randomUUID().toString(),
                projectId = proj.id,
                type = TrackType.OVERLAY,
                name = "Camada",
                clips = emptyList(),
                isMuted = false,
                isVisible = true,
                volume = 1.0f,
                order = 2
            )

            val clip = OverlayClip(
                id = UUID.randomUUID().toString(),
                sourceUri = uri,
                isImage = isImage,
                startPositionUs = startUs,
                sourceStartUs = 0L,
                sourceEndUs = durationUs,
                durationUs = durationUs
            )

            timelineEngine.addClipOrCreateTrack(
                targetTrackId = existingOverlayTrack?.id,
                newTrackTemplate = overlayTrackTemplate,
                clip = clip
            )
            selectClip(overlayTrackTemplate.id, clip.id)
            markDirtyAndPersist()
        }
    }

    fun updateOverlayClip(
        trackId: String,
        clipId: String,
        scale: Float? = null,
        opacity: Float? = null,
        posX: Float? = null,
        posY: Float? = null,
        volume: Float? = null,
        isMuted: Boolean? = null
    ) {
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is OverlayClip) return@updateClip target
            target.copy(
                scale = scale?.coerceIn(0.15f, 0.9f) ?: target.scale,
                opacity = opacity?.coerceIn(0.1f, 1.0f) ?: target.opacity,
                positionX = posX?.coerceIn(0.1f, 0.9f) ?: target.positionX,
                positionY = posY?.coerceIn(0.1f, 0.9f) ?: target.positionY,
                volume = volume?.coerceIn(0f, 1f) ?: target.volume,
                isMuted = isMuted ?: target.isMuted
            )
        }
        markDirtyAndPersist()
    }

    // --- LEGENDAS ---
    fun updateAutoCaptionConfig(transform: (AutoCaptionConfig) -> AutoCaptionConfig) {
        _localUiState.update { it.copy(autoCaptionConfig = transform(it.autoCaptionConfig)) }
    }

    fun addManualSubtitle(
        text: String,
        durationUs: Long = 2_500_000L,
        color: String = "#FFFFFF"
    ) {
        if (text.isBlank()) return
        val proj = timelineEngine.currentProject
        val existingSubTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE }
        val subTrackTemplate = existingSubTrack ?: TimelineTrack(
            id = UUID.randomUUID().toString(),
            projectId = proj.id,
            type = TrackType.SUBTITLE,
            name = "Legendas",
            clips = emptyList(),
            isMuted = false,
            isVisible = true,
            volume = 1.0f,
            order = 4
        )

        val startUs = mediaPlayerController.currentPositionUs.value.coerceAtLeast(0L)
        val safeDur = durationUs.coerceIn(500_000L, 15_000_000L)
        val trimmed = text.trim()
        val clip = SubtitleClip(
            id = UUID.randomUUID().toString(),
            text = trimmed,
            startPositionUs = startUs,
            durationUs = safeDur,
            color = color,
            isAutoGenerated = false,
            words = audioToolsRepository.rebuildProportionalWords(trimmed, safeDur)
        )

        timelineEngine.addClipOrCreateTrack(
            targetTrackId = existingSubTrack?.id,
            newTrackTemplate = subTrackTemplate,
            clip = clip
        )
        selectClip(subTrackTemplate.id, clip.id)
        markDirtyAndPersist()
    }

    fun updateSubtitleClip(
        trackId: String,
        clipId: String,
        text: String,
        durationUs: Long,
        color: String
    ) {
        val trimmed = text.trim()
        val safeDur = durationUs.coerceIn(400_000L, 20_000_000L)
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is SubtitleClip) return@updateClip target
            target.copy(
                text = trimmed,
                durationUs = safeDur,
                color = color,
                words = audioToolsRepository.rebuildProportionalWords(trimmed, safeDur)
            )
        }
        markDirtyAndPersist()
    }

    fun applySubtitleTemplate(
        template: CaptionTemplate,
        targetClipId: String? = _localUiState.value.selectedClipId,
        applyToAll: Boolean = true
    ) {
        val proj = timelineEngine.currentProject
        val subTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE } ?: return
        val updatedClips = subTrack.clips.map { clip ->
            if (clip !is SubtitleClip) return@map clip
            if (applyToAll || clip.id == targetClipId) {
                val words = if (template.isDynamic && clip.words.isEmpty()) {
                    audioToolsRepository.rebuildProportionalWords(clip.text, clip.durationUs)
                } else {
                    clip.words
                }
                clip.copy(
                    templateId = template.id,
                    fontFamily = template.fontFamily,
                    fontSize = template.fontSize,
                    color = template.textColor,
                    highlightColor = template.highlightColor,
                    backgroundColor = template.backgroundColor,
                    strokeColor = template.strokeColor,
                    animation = template.animation,
                    words = words
                )
            } else {
                clip
            }
        }
        timelineEngine.replaceTrackClips(subTrack.id, updatedClips)
        markDirtyAndPersist()
    }

    fun updateSubtitleStyle(
        targetClipId: String?,
        applyToAll: Boolean,
        fontFamily: String? = null,
        color: String? = null,
        highlightColor: String? = null,
        backgroundColor: String? = null,
        strokeColor: String? = null,
        clearStroke: Boolean = false,
        fontSize: Float? = null,
        positionY: Float? = null,
        animation: String? = null
    ) {
        val proj = timelineEngine.currentProject
        val subTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE } ?: return
        val updatedClips = subTrack.clips.map { clip ->
            if (clip !is SubtitleClip) return@map clip
            if (applyToAll || clip.id == targetClipId) {
                val nextAnim = animation ?: clip.animation
                val words = if ((nextAnim == "karaoke" || nextAnim == "pop") && clip.words.isEmpty()) {
                    audioToolsRepository.rebuildProportionalWords(clip.text, clip.durationUs)
                } else {
                    clip.words
                }
                clip.copy(
                    fontFamily = fontFamily ?: clip.fontFamily,
                    color = color ?: clip.color,
                    highlightColor = highlightColor ?: clip.highlightColor,
                    backgroundColor = backgroundColor ?: clip.backgroundColor,
                    strokeColor = if (clearStroke) null else (strokeColor ?: clip.strokeColor),
                    fontSize = fontSize?.coerceIn(11f, 32f) ?: clip.fontSize,
                    positionY = positionY?.coerceIn(0.15f, 0.90f) ?: clip.positionY,
                    animation = nextAnim,
                    words = words
                )
            } else {
                clip
            }
        }
        timelineEngine.replaceTrackClips(subTrack.id, updatedClips)
        markDirtyAndPersist()
    }

    fun batchUpdateSubtitles(editedTexts: Map<String, String>) {
        val proj = timelineEngine.currentProject
        val subTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE } ?: return
        val updatedClips = subTrack.clips.mapNotNull { clip ->
            if (clip !is SubtitleClip) return@mapNotNull clip
            val newText = editedTexts[clip.id]?.trim() ?: clip.text
            if (newText.isBlank()) {
                null
            } else if (newText != clip.text) {
                clip.copy(
                    text = newText,
                    words = audioToolsRepository.rebuildProportionalWords(newText, clip.durationUs)
                )
            } else {
                clip
            }
        }
        timelineEngine.replaceTrackClips(subTrack.id, updatedClips)
        val selectedStillExists = updatedClips.any { it.id == _localUiState.value.selectedClipId }
        if (!selectedStillExists) {
            selectClip(subTrack.id, updatedClips.firstOrNull()?.id)
        }
        markDirtyAndPersist()
        showFeedback("Legendas atualizadas")
    }

    fun deleteSubtitlesByIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        val proj = timelineEngine.currentProject
        val subTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE } ?: return
        val remaining = subTrack.clips.filterNot { it.id in ids }
        timelineEngine.replaceTrackClips(subTrack.id, remaining)
        if (_localUiState.value.selectedClipId in ids) {
            selectClip(
                trackId = if (remaining.isNotEmpty()) subTrack.id else null,
                clipId = remaining.firstOrNull()?.id
            )
        }
        markDirtyAndPersist()
        showFeedback("${ids.size} legenda(s) removida(s)")
    }

    fun mergeSubtitlesByIds(ids: Set<String>) {
        if (ids.size < 2) return
        val proj = timelineEngine.currentProject
        val subTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE } ?: return
        val targets = subTrack.clips
            .filterIsInstance<SubtitleClip>()
            .filter { it.id in ids }
            .sortedBy { it.startPositionUs }
        if (targets.size < 2) return

        val first = targets.first()
        val last = targets.last()
        val mergedStart = first.startPositionUs
        val mergedEnd = maxOf(last.endPositionUs, mergedStart + 600_000L)
        val mergedDuration = mergedEnd - mergedStart
        val mergedText = targets.joinToString(" ") { it.text.trim() }.trim()
        val mergedClip = first.copy(
            text = mergedText,
            durationUs = mergedDuration,
            words = audioToolsRepository.rebuildProportionalWords(mergedText, mergedDuration)
        )
        val remaining = subTrack.clips
            .filterNot { it.id in ids }
            .plus(mergedClip)
            .sortedBy { it.startPositionUs }
        timelineEngine.replaceTrackClips(subTrack.id, remaining)
        selectClip(subTrack.id, mergedClip.id)
        markDirtyAndPersist()
        showFeedback("Legendas mescladas")
    }

    fun removeFillerWordsFromSubtitles() {
        val proj = timelineEngine.currentProject
        val subTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE } ?: return
        val existingSubs = subTrack.clips.filterIsInstance<SubtitleClip>()
        if (existingSubs.isEmpty()) return
        val cleaned = audioToolsRepository.removeFillerWords(existingSubs)
        if (cleaned == existingSubs) {
            showFeedback("Nenhuma palavra extra encontrada")
            return
        }
        val otherClips = subTrack.clips.filterNot { it is SubtitleClip }
        timelineEngine.replaceTrackClips(subTrack.id, otherClips + cleaned)
        markDirtyAndPersist()
        showFeedback("Palavras extras removidas")
    }

    fun generateAutoSubtitles(
        config: AutoCaptionConfig = _localUiState.value.autoCaptionConfig,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val proj = timelineEngine.currentProject
        if (proj.durationUs <= 0L) {
            showFeedback("Adicione um vídeo ou áudio antes de gerar legendas")
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _localUiState.update {
                it.copy(
                    isGeneratingSubtitles = true,
                    subtitleGenerationStatus = "Preparando áudio...",
                    autoCaptionConfig = config
                )
            }
            val result = audioToolsRepository.generateAutoSubtitles(proj, config) { status ->
                _localUiState.update { it.copy(subtitleGenerationStatus = status) }
            }
            if (result.clips.isNotEmpty()) {
                val existingSubTrack = proj.tracks.firstOrNull { it.type == TrackType.SUBTITLE }
                val subTrackTemplate = existingSubTrack ?: TimelineTrack(
                    id = UUID.randomUUID().toString(),
                    projectId = proj.id,
                    type = TrackType.SUBTITLE,
                    name = "Legendas",
                    clips = emptyList(),
                    isMuted = false,
                    isVisible = true,
                    volume = 1.0f,
                    order = 4
                )
                // Replace previous auto-generated captions while keeping manual subtitles
                val preservedManual = existingSubTrack?.clips
                    ?.filter { it !is SubtitleClip || !it.isAutoGenerated }
                    .orEmpty()
                timelineEngine.replaceTrackClips(
                    trackId = subTrackTemplate.id,
                    newClips = preservedManual + result.clips,
                    newTrackTemplate = subTrackTemplate
                )
                val firstSub = result.clips.first()
                selectClip(subTrackTemplate.id, firstSub.id)
                seekTo(firstSub.startPositionUs)
                markDirtyAndPersist()
                showFeedback("${result.clips.size} legendas sincronizadas geradas")
                _localUiState.update {
                    it.copy(isGeneratingSubtitles = false, subtitleGenerationStatus = null)
                }
                onComplete?.invoke(true)
            } else {
                val msg = when (result.status) {
                    TranscriptionStatus.PERMISSION_DENIED ->
                        result.message ?: "Permissão de áudio necessária para transcrever falas."
                    TranscriptionStatus.NETWORK_OR_MODEL_UNAVAILABLE ->
                        result.message ?: "Conecte-se à internet para baixar o pacote de voz offline."
                    TranscriptionStatus.ENGINE_UNAVAILABLE ->
                        result.message ?: "Reconhecimento de fala indisponível neste dispositivo."
                    else ->
                        result.message ?: "Não foi possível detectar falas no áudio selecionado"
                }
                showFeedback(msg)
                _localUiState.update {
                    it.copy(isGeneratingSubtitles = false, subtitleGenerationStatus = null)
                }
                onComplete?.invoke(false)
            }
        }
    }

    fun setZoomLevel(zoom: Float) {
        _localUiState.update { it.copy(zoomLevel = zoom.coerceIn(0.2f, 5.0f)) }
    }

    // --- SAIR / SALVAR RASCUNHO / DESCARTAR / EXPORTAR ---
    fun saveDraftAndExit(onDone: () -> Unit) {
        pausePlayback()
        viewModelScope.launch {
            projectRepository.updateProject(timelineEngine.currentProject)
            _localUiState.update { it.copy(hasUnsavedChanges = false) }
            onDone()
        }
    }

    fun discardChangesAndExit(onDone: () -> Unit) {
        pausePlayback()
        viewModelScope.launch {
            val snapshot = initialProjectSnapshot
            if (snapshot != null) {
                projectRepository.updateProject(snapshot)
                timelineEngine.setProject(snapshot)
            }
            _localUiState.update { it.copy(hasUnsavedChanges = false) }
            onDone()
        }
    }

    fun prepareForExport(onReady: (String) -> Unit) {
        pausePlayback()
        viewModelScope.launch {
            val current = timelineEngine.currentProject
            projectRepository.updateProject(current)
            initialProjectSnapshot = current
            _localUiState.update { it.copy(hasUnsavedChanges = false) }
            onReady(current.id)
        }
    }

    private fun takePersistablePermission(uri: String) {
        val parsedUri = Uri.parse(uri)
        if ((parsedUri.scheme == "content") || uri.startsWith("content://")) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    parsedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
        }
    }

    private fun markDirtyAndPersist() {
        _localUiState.update { it.copy(hasUnsavedChanges = true) }
        persistCurrentProject()
    }

    private fun showFeedback(message: String) {
        _localUiState.update { it.copy(feedbackMessage = message) }
    }

    private fun persistCurrentProject() {
        viewModelScope.launch {
            projectRepository.updateProject(timelineEngine.currentProject)
        }
    }

    override fun onCleared() {
        super.onCleared()
        recordingTimerJob?.cancel()
        audioToolsRepository.cancelVoiceoverRecording()
        mediaPlayerController.pause()
    }
}
