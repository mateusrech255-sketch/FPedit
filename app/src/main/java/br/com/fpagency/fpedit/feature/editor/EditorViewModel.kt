package br.com.fpagency.fpedit.feature.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.data.media.AudioBeatAnalyzer
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.BackgroundCutoutProcessor
import br.com.fpagency.fpedit.data.media.BuiltInSfx
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.media.TranscriptionStatus
import br.com.fpagency.fpedit.data.media.VideoFreezeAndReverseRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.assets.CloudAssetRuntimeRegistry
import br.com.fpagency.fpedit.domain.assets.CloudCreativeAsset
import br.com.fpagency.fpedit.domain.model.AdjustParamType
import br.com.fpagency.fpedit.domain.model.AdjustQualityCatalog
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AudioEnhancementSettings
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.AutoReframePreset
import br.com.fpagency.fpedit.domain.model.AutoReframeSpeed
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalConfig
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalMode
import br.com.fpagency.fpedit.domain.model.BeatGenerationMode
import br.com.fpagency.fpedit.domain.model.BeatMarker
import br.com.fpagency.fpedit.domain.model.BeatMarkerHelper
import br.com.fpagency.fpedit.domain.model.CameraTrackingConfig
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.CaptionTemplate
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ClipAnimationConfig
import br.com.fpagency.fpedit.domain.model.ClipKeyframe
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.ClipStabilization
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.KeyframeEasing
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.KeyframeTransform
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SpeedCurvePreset
import br.com.fpagency.fpedit.domain.model.StabilizationInterpolator
import br.com.fpagency.fpedit.domain.model.StabilizationLevel
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoCrop
import br.com.fpagency.fpedit.domain.model.ViralStickerPreset
import br.com.fpagency.fpedit.domain.model.clipKeyframes
import br.com.fpagency.fpedit.domain.model.supportsKeyframes
import br.com.fpagency.fpedit.domain.timeline.AddClipOrCreateTrackCommand
import br.com.fpagency.fpedit.domain.timeline.TimelineCommand
import br.com.fpagency.fpedit.domain.timeline.TimelineEngine
import br.com.fpagency.fpedit.domain.timeline.UpdateClipCommand
import br.com.fpagency.fpedit.domain.timeline.durationUs
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import br.com.fpagency.fpedit.domain.timeline.withLinkGroupId
import br.com.fpagency.fpedit.domain.timeline.withStartPosition
import br.com.fpagency.fpedit.feature.ai.CameraTrackingAnalyzer
import br.com.fpagency.fpedit.feature.ai.SmartReframeAnalyzer
import br.com.fpagency.fpedit.feature.ai.VideoStabilizerAnalyzer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    private val videoFreezeAndReverseRepository: VideoFreezeAndReverseRepository,
    private val audioBeatAnalyzer: AudioBeatAnalyzer,
    private val backgroundCutoutProcessor: BackgroundCutoutProcessor,
    private val videoStabilizerAnalyzer: VideoStabilizerAnalyzer,
    private val cameraTrackingAnalyzer: CameraTrackingAnalyzer,
    private val smartReframeAnalyzer: SmartReframeAnalyzer,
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
        val isProcessingClipTool: Boolean = false,
        val processingToolTitle: String? = null,
        val processingToolProgress: Float? = null,
        val feedbackMessage: String? = null,
    )

    private val _localUiState = MutableStateFlow(LocalUiState())
    private var initialProjectSnapshot: Project? = null
    private var recordingTimerJob: Job? = null
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    val builtInSfxCatalog: List<BuiltInSfx>
        get() = audioToolsRepository.builtInSfxCatalog

    /**
     * Fluxo de posição em 60Hz isolado do [uiState] para evitar recompor toda a tela do editor
     * durante a reprodução contínua.
     */
    val playbackPositionUs: StateFlow<Long> = mediaPlayerController.currentPositionUs

    @OptIn(ExperimentalCoroutinesApi::class)
    private val settledPositionUsFlow = mediaPlayerController.isPlaying.flatMapLatest { playing ->
        if (playing) {
            flowOf(mediaPlayerController.currentPositionUs.value)
        } else {
            mediaPlayerController.currentPositionUs
        }
    }

    val uiState: StateFlow<EditorUiState> = combine(
        timelineEngine.projectState,
        settledPositionUsFlow,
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
            isProcessingClipTool = local.isProcessingClipTool,
            processingToolTitle = local.processingToolTitle,
            processingToolProgress = local.processingToolProgress,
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

    fun setScrubbing(isScrubbing: Boolean) {
        mediaPlayerController.setScrubbing(isScrubbing)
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
        removeClip(trackId = trackId, clipId = clipId)
    }

    fun removeClip(trackId: String, clipId: String) {
        timelineEngine.removeClip(trackId = trackId, clipId = clipId)
        if (_localUiState.value.selectedClipId == clipId) {
            selectClip(null, null)
        }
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
            is VideoClip -> clip.copy(
                id = newClipId,
                startPositionUs = insertPosUs,
                linkGroupId = null,
                keyframes = clip.keyframes.map { it.copy(id = UUID.randomUUID().toString()) }
            )
            is AudioClip -> clip.copy(id = newClipId, startPositionUs = insertPosUs, linkGroupId = null)
            is TextOverlay -> clip.copy(
                id = newClipId,
                startPositionUs = insertPosUs,
                isPersistent = false,
                linkGroupId = null,
                keyframes = clip.keyframes.map { it.copy(id = UUID.randomUUID().toString()) }
            )
            is OverlayClip -> clip.copy(
                id = newClipId,
                startPositionUs = insertPosUs,
                linkGroupId = null,
                keyframes = clip.keyframes.map { it.copy(id = UUID.randomUUID().toString()) }
            )
            is SubtitleClip -> clip.copy(id = newClipId, startPositionUs = insertPosUs, linkGroupId = null)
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
        val safeSpeed = speed.coerceIn(0.25f, 4.0f)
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
        val safeVol = volume.coerceIn(0.0f, 10.0f)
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
            "3:4" -> Triple(3f / 4f, 1080, 1440)
            "4:3" -> Triple(4f / 3f, 1440, 1080)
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

    // --- CAPCUT: OPACIDADE, MASCARAR, CONGELAR, REVERSO, VINCULAR, ÁUDIO DSP, RITMOS, ESTABILIZAÇÃO, RASTREIO, REFRAME, REMOÇÃO DE FUNDO ---

    fun setSelectedClipOpacity(opacity: Float) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val clamped = opacity.coerceIn(0f, 1f)
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        when (clip) {
            is VideoClip -> updateVideoCanvasTransform(clipId = clip.id, opacity = clamped)
            is OverlayClip -> updateOverlayClip(trackId = track.id, clipId = clip.id, opacity = clamped)
            is TextOverlay -> {
                timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                    if (target !is TextOverlay) return@updateClip target
                    if (target.keyframes.isNotEmpty() && isPlayheadInsideClip(target, currentPosUs)) {
                        val localUs = (currentPosUs - target.startPositionUs).coerceIn(0L, target.durationUs)
                        val cur = KeyframeInterpolator.evaluateTextOverlay(target, currentPosUs)
                        target.copy(
                            keyframes = KeyframeInterpolator.upsertKeyframe(
                                target.keyframes,
                                localUs,
                                cur.copy(opacity = clamped)
                            )
                        )
                    } else {
                        target.copy(opacity = clamped)
                    }
                }
                markDirtyAndPersist()
            }
            else -> Unit
        }
    }

    fun updateSelectedClipMask(mask: ClipMask) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val normalized = mask.normalized()
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(mask = normalized)
                is OverlayClip -> target.copy(mask = normalized)
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun freezeSelectedClipAtPlayhead() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um vídeo ou camada para congelar")
            return
        }
        if (clip !is VideoClip && clip !is OverlayClip) {
            showFeedback("Congelar disponível para Vídeo e Camada")
            return
        }
        pausePlayback()
        val playheadUs = mediaPlayerController.currentPositionUs.value
            .coerceIn(clip.startPositionUs, clip.endPositionUs)
        val localUs = (playheadUs - clip.startPositionUs).coerceIn(0L, clip.durationUs)
        val speed = when (clip) {
            is VideoClip -> clip.playbackSpeed.coerceAtLeast(0.1f)
            is OverlayClip -> clip.playbackSpeed.coerceAtLeast(0.1f)
            else -> 1.0f
        }
        val sourceUri = if (clip is VideoClip) clip.sourceUri else (clip as OverlayClip).sourceUri
        val sourceStart = if (clip is VideoClip) clip.sourceStartUs else (clip as OverlayClip).sourceStartUs
        val isImg = if (clip is VideoClip) clip.isImage else (clip as OverlayClip).isImage
        val capturePtsUs = sourceStart + (localUs * speed).toLong()

        viewModelScope.launch {
            setProcessingTool("Capturando quadro congelado...", null)
            try {
                val captured = withContext(ioDispatcher) {
                    videoFreezeAndReverseRepository.captureFreezeFrame(
                        sourceUri = sourceUri,
                        sourceTimeUs = capturePtsUs,
                        isImage = isImg
                    )
                }
                if (captured == null) {
                    showFeedback("Não foi possível capturar o quadro neste instante")
                    return@launch
                }

                val freezeDurationUs = 3_000_000L
                val freezeId = UUID.randomUUID().toString()
                val minMarginUs = 80_000L

                if (clip is VideoClip) {
                    val splitInside = playheadUs > clip.startPositionUs + minMarginUs &&
                        playheadUs < clip.endPositionUs - minMarginUs
                    val atStart = playheadUs <= clip.startPositionUs + minMarginUs

                    timelineEngine.updateProject { project ->
                        val targetTrack = project.tracks.firstOrNull { it.id == track.id } ?: return@updateProject project
                        val orig = targetTrack.clips.firstOrNull { it.id == clip.id } as? VideoClip
                            ?: return@updateProject project

                        val freezeInsertPosUs: Long
                        val rippleBoundaryUs: Long
                        val replacementClips: List<Clip>

                        if (splitInside) {
                            val leftSourceEndUs = orig.sourceStartUs + ((playheadUs - orig.startPositionUs) * orig.playbackSpeed).toLong()
                            val leftDurUs = ((leftSourceEndUs - orig.sourceStartUs) / orig.playbackSpeed).toLong().coerceAtLeast(50_000L)
                            val (leftKfs, rightKfs) = KeyframeInterpolator.splitKeyframes(
                                orig.keyframes,
                                playheadUs - orig.startPositionUs,
                                KeyframeInterpolator.baseTransformOf(orig)!!
                            )
                            val (leftBeats, rightBeats) = BeatMarkerHelper.splitBeats(orig.beatMarkers, playheadUs - orig.startPositionUs)
                            val (leftStab, rightStab) = StabilizationInterpolator.splitSamples(orig.stabilization, playheadUs - orig.startPositionUs)

                            val leftClip = orig.copy(
                                sourceEndUs = leftSourceEndUs,
                                durationUs = leftDurUs,
                                keyframes = leftKfs,
                                beatMarkers = leftBeats,
                                stabilization = leftStab
                            )
                            freezeInsertPosUs = leftClip.endPositionUs
                            val freezeClip = orig.copy(
                                id = freezeId,
                                sourceUri = captured.imageUri,
                                startPositionUs = freezeInsertPosUs,
                                sourceStartUs = 0L,
                                sourceEndUs = freezeDurationUs,
                                durationUs = freezeDurationUs,
                                playbackSpeed = 1.0f,
                                volume = 0f,
                                isMuted = true,
                                isImage = true,
                                isFreezeFrame = true,
                                isReversed = false,
                                originalSourceUri = null,
                                reversedSourceUri = null,
                                rotation = if (captured.width > 0) 0 else orig.rotation,
                                sourceWidth = if (captured.width > 0) captured.width else orig.sourceWidth,
                                sourceHeight = if (captured.height > 0) captured.height else orig.sourceHeight,
                                keyframes = emptyList(),
                                stabilization = ClipStabilization(),
                                beatMarkers = emptyList(),
                                linkGroupId = null
                            )
                            val rightDurUs = ((orig.sourceEndUs - leftSourceEndUs) / orig.playbackSpeed).toLong().coerceAtLeast(50_000L)
                            val rightClip = orig.copy(
                                id = UUID.randomUUID().toString(),
                                startPositionUs = freezeInsertPosUs + freezeDurationUs,
                                sourceStartUs = leftSourceEndUs,
                                durationUs = rightDurUs,
                                keyframes = rightKfs,
                                beatMarkers = rightBeats,
                                stabilization = rightStab,
                                linkGroupId = null
                            )
                            rippleBoundaryUs = orig.startPositionUs
                            replacementClips = listOf(leftClip, freezeClip, rightClip)
                        } else if (atStart) {
                            freezeInsertPosUs = orig.startPositionUs
                            val freezeClip = orig.copy(
                                id = freezeId,
                                sourceUri = captured.imageUri,
                                startPositionUs = freezeInsertPosUs,
                                sourceStartUs = 0L,
                                sourceEndUs = freezeDurationUs,
                                durationUs = freezeDurationUs,
                                playbackSpeed = 1.0f,
                                volume = 0f,
                                isMuted = true,
                                isImage = true,
                                isFreezeFrame = true,
                                isReversed = false,
                                originalSourceUri = null,
                                reversedSourceUri = null,
                                rotation = if (captured.width > 0) 0 else orig.rotation,
                                sourceWidth = if (captured.width > 0) captured.width else orig.sourceWidth,
                                sourceHeight = if (captured.height > 0) captured.height else orig.sourceHeight,
                                keyframes = emptyList(),
                                stabilization = ClipStabilization(),
                                beatMarkers = emptyList(),
                                linkGroupId = null
                            )
                            val shiftedOrig = orig.copy(startPositionUs = orig.startPositionUs + freezeDurationUs)
                            rippleBoundaryUs = orig.startPositionUs
                            replacementClips = listOf(freezeClip, shiftedOrig)
                        } else {
                            freezeInsertPosUs = orig.endPositionUs
                            val freezeClip = orig.copy(
                                id = freezeId,
                                sourceUri = captured.imageUri,
                                startPositionUs = freezeInsertPosUs,
                                sourceStartUs = 0L,
                                sourceEndUs = freezeDurationUs,
                                durationUs = freezeDurationUs,
                                playbackSpeed = 1.0f,
                                volume = 0f,
                                isMuted = true,
                                isImage = true,
                                isFreezeFrame = true,
                                isReversed = false,
                                originalSourceUri = null,
                                reversedSourceUri = null,
                                rotation = if (captured.width > 0) 0 else orig.rotation,
                                sourceWidth = if (captured.width > 0) captured.width else orig.sourceWidth,
                                sourceHeight = if (captured.height > 0) captured.height else orig.sourceHeight,
                                keyframes = emptyList(),
                                stabilization = ClipStabilization(),
                                beatMarkers = emptyList(),
                                linkGroupId = null
                            )
                            rippleBoundaryUs = orig.startPositionUs
                            replacementClips = listOf(orig, freezeClip)
                        }

                        val shiftedLinkGroups = targetTrack.clips
                            .filter { it.id != orig.id && (it.startPositionUs > rippleBoundaryUs || (atStart && it.id == orig.id)) }
                            .mapNotNull { it.linkGroupId }
                            .toMutableSet()
                        if (atStart) orig.linkGroupId?.let { shiftedLinkGroups.add(it) }

                        project.copy(
                            tracks = project.tracks.map { t ->
                                when {
                                    t.id == track.id -> {
                                        val rest = t.clips.filterNot { it.id == orig.id }.map { c ->
                                            if (c.startPositionUs > rippleBoundaryUs) {
                                                c.withStartPosition(c.startPositionUs + freezeDurationUs)
                                            } else {
                                                c
                                            }
                                        }
                                        t.copy(clips = (rest + replacementClips).sortedBy { it.startPositionUs })
                                    }
                                    shiftedLinkGroups.isNotEmpty() && t.type != TrackType.VIDEO -> {
                                        t.copy(
                                            clips = t.clips.map { c ->
                                                if (c.linkGroupId != null && c.linkGroupId in shiftedLinkGroups) {
                                                    c.withStartPosition(c.startPositionUs + freezeDurationUs)
                                                } else c
                                            }.sortedBy { it.startPositionUs }
                                        )
                                    }
                                    else -> t
                                }
                            }
                        )
                    }
                    selectClip(track.id, freezeId)
                } else if (clip is OverlayClip) {
                    val freezeOverlay = clip.copy(
                        id = freezeId,
                        sourceUri = captured.imageUri,
                        isImage = true,
                        isFreezeFrame = true,
                        startPositionUs = clip.endPositionUs,
                        sourceStartUs = 0L,
                        sourceEndUs = freezeDurationUs,
                        durationUs = freezeDurationUs,
                        playbackSpeed = 1.0f,
                        volume = 0f,
                        isMuted = true,
                        isReversed = false,
                        originalSourceUri = null,
                        reversedSourceUri = null,
                        keyframes = emptyList(),
                        linkGroupId = null
                    )
                    timelineEngine.addClip(track.id, freezeOverlay)
                    selectClip(track.id, freezeId)
                }

                markDirtyAndPersist()
                showFeedback("Quadro congelado inserido (3,0s)")
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun toggleReverseSelectedClip() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um clipe de vídeo para reverter")
            return
        }
        if (clip !is VideoClip && clip !is OverlayClip) return
        val isImg = if (clip is VideoClip) clip.isImage else (clip as OverlayClip).isImage
        if (isImg) {
            showFeedback("Reverso disponível apenas para vídeos")
            return
        }

        // Alternância instantânea se já existir versão reversa em cache ou original salva
        val alreadyReversed = if (clip is VideoClip) clip.isReversed else (clip as OverlayClip).isReversed
        val existingReversedUri = if (clip is VideoClip) clip.reversedSourceUri else (clip as OverlayClip).reversedSourceUri
        val origUri = if (clip is VideoClip) clip.originalSourceUri else (clip as OverlayClip).originalSourceUri

        if (alreadyReversed && !origUri.isNullOrBlank()) {
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = true) { target ->
                when (target) {
                    is VideoClip -> {
                        val s = target.originalSourceStartUs ?: 0L
                        val e = target.originalSourceEndUs ?: (s + target.durationUs)
                        val dur = ((e - s) / target.playbackSpeed.coerceAtLeast(0.1f)).toLong().coerceAtLeast(100_000L)
                        target.copy(
                            sourceUri = origUri,
                            sourceStartUs = s,
                            sourceEndUs = e,
                            durationUs = dur,
                            isReversed = false
                        )
                    }
                    is OverlayClip -> {
                        val s = target.originalSourceStartUs ?: 0L
                        val e = target.originalSourceEndUs ?: (s + target.durationUs)
                        val dur = ((e - s) / target.playbackSpeed.coerceAtLeast(0.1f)).toLong().coerceAtLeast(100_000L)
                        target.copy(
                            sourceUri = origUri,
                            sourceStartUs = s,
                            sourceEndUs = e,
                            durationUs = dur,
                            isReversed = false
                        )
                    }
                    else -> target
                }
            }
            markDirtyAndPersist()
            showFeedback("Reprodução normal restaurada")
            return
        }

        if (!alreadyReversed && !existingReversedUri.isNullOrBlank() && File(Uri.parse(existingReversedUri).path ?: "").exists()) {
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = true) { target ->
                when (target) {
                    is VideoClip -> target.copy(
                        originalSourceUri = target.sourceUri,
                        originalSourceStartUs = target.sourceStartUs,
                        originalSourceEndUs = target.sourceEndUs,
                        sourceUri = existingReversedUri,
                        sourceStartUs = 0L,
                        sourceEndUs = (target.sourceEndUs - target.sourceStartUs).coerceAtLeast(100_000L),
                        isReversed = true
                    )
                    is OverlayClip -> target.copy(
                        originalSourceUri = target.sourceUri,
                        originalSourceStartUs = target.sourceStartUs,
                        originalSourceEndUs = target.sourceEndUs,
                        sourceUri = existingReversedUri,
                        sourceStartUs = 0L,
                        sourceEndUs = (target.sourceEndUs - target.sourceStartUs).coerceAtLeast(100_000L),
                        isReversed = true
                    )
                    else -> target
                }
            }
            markDirtyAndPersist()
            showFeedback("Reverso aplicado")
            return
        }

        pausePlayback()
        val srcUri = if (clip is VideoClip) clip.sourceUri else (clip as OverlayClip).sourceUri
        val srcStart = if (clip is VideoClip) clip.sourceStartUs else (clip as OverlayClip).sourceStartUs
        val srcEnd = if (clip is VideoClip) clip.sourceEndUs else (clip as OverlayClip).sourceEndUs

        viewModelScope.launch {
            setProcessingTool("Invertendo vídeo e áudio...", 0.02f)
            try {
                val result = videoFreezeAndReverseRepository.reverseVideoSegment(
                    sourceUri = srcUri,
                    sourceStartUs = srcStart,
                    sourceEndUs = srcEnd,
                    onProgress = { pct -> setProcessingTool("Invertendo vídeo e áudio...", pct) }
                )
                if (result == null) {
                    showFeedback("Não foi possível inverter este clipe de vídeo")
                    return@launch
                }
                timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = true) { target ->
                    when (target) {
                        is VideoClip -> {
                            val newDur = (result.durationUs / target.playbackSpeed.coerceAtLeast(0.1f)).toLong().coerceAtLeast(100_000L)
                            target.copy(
                                originalSourceUri = target.sourceUri,
                                originalSourceStartUs = target.sourceStartUs,
                                originalSourceEndUs = target.sourceEndUs,
                                reversedSourceUri = result.outputUri,
                                sourceUri = result.outputUri,
                                sourceStartUs = 0L,
                                sourceEndUs = result.durationUs,
                                durationUs = newDur,
                                isReversed = true
                            )
                        }
                        is OverlayClip -> {
                            val newDur = (result.durationUs / target.playbackSpeed.coerceAtLeast(0.1f)).toLong().coerceAtLeast(100_000L)
                            target.copy(
                                originalSourceUri = target.sourceUri,
                                originalSourceStartUs = target.sourceStartUs,
                                originalSourceEndUs = target.sourceEndUs,
                                reversedSourceUri = result.outputUri,
                                sourceUri = result.outputUri,
                                sourceStartUs = 0L,
                                sourceEndUs = result.durationUs,
                                durationUs = newDur,
                                isReversed = true
                            )
                        }
                        else -> target
                    }
                }
                markDirtyAndPersist()
                showFeedback("Vídeo invertido com sucesso")
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun toggleLinkWithClip(partnerClipId: String) {
        val (_, selected) = getSelectedClip() ?: resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (selected.id == partnerClipId) return

        timelineEngine.updateProject { project ->
            val allClips = project.tracks.flatMap { it.clips }
            val currentSel = allClips.firstOrNull { it.id == selected.id } ?: return@updateProject project
            val currentPartner = allClips.firstOrNull { it.id == partnerClipId } ?: return@updateProject project

            val selGroup = currentSel.linkGroupId
            val partnerGroup = currentPartner.linkGroupId

            val updatedTracks: List<TimelineTrack> = if (selGroup != null && partnerGroup == selGroup) {
                // Desvincula o parceiro (e limpa grupo se restar só 1 clipe)
                val remainingInGroup = allClips.count { it.linkGroupId == selGroup && it.id != partnerClipId }
                project.tracks.map { t ->
                    t.copy(
                        clips = t.clips.map { c ->
                            when {
                                c.id == partnerClipId -> c.withLinkGroupId(null)
                                remainingInGroup < 2 && c.linkGroupId == selGroup -> c.withLinkGroupId(null)
                                else -> c
                            }
                        }
                    )
                }
            } else {
                val targetGroup = selGroup ?: partnerGroup ?: UUID.randomUUID().toString()
                project.tracks.map { t ->
                    t.copy(
                        clips = t.clips.map { c ->
                            when {
                                c.id == selected.id || c.id == partnerClipId -> c.withLinkGroupId(targetGroup)
                                partnerGroup != null && c.linkGroupId == partnerGroup -> c.withLinkGroupId(targetGroup)
                                else -> c
                            }
                        }
                    )
                }
            }
            project.copy(tracks = updatedTracks)
        }
        markDirtyAndPersist()
    }

    fun autoLinkOverlappingClips() {
        val (_, selected) = getSelectedClip() ?: resolveTargetClipOrVideoUnderPlayhead() ?: return
        val proj = timelineEngine.currentProject
        val overlappingIds = proj.tracks
            .flatMap { it.clips }
            .filter {
                it.id != selected.id &&
                    it.startPositionUs < selected.endPositionUs &&
                    it.endPositionUs > selected.startPositionUs
            }
            .map { it.id }
            .toSet()

        if (overlappingIds.isEmpty()) {
            showFeedback("Nenhum clipe sobreposto encontrado para vincular")
            return
        }

        val groupId = selected.linkGroupId ?: UUID.randomUUID().toString()
        timelineEngine.updateProject { project ->
            project.copy(
                tracks = project.tracks.map { t ->
                    t.copy(
                        clips = t.clips.map { c ->
                            if (c.id == selected.id || c.id in overlappingIds) {
                                c.withLinkGroupId(groupId)
                            } else {
                                c
                            }
                        }
                    )
                }
            )
        }
        markDirtyAndPersist()
        showFeedback("${overlappingIds.size + 1} clipes vinculados")
    }

    fun unlinkSelectedClipGroup() {
        val (_, selected) = getSelectedClip() ?: resolveTargetClipOrVideoUnderPlayhead() ?: return
        val groupId = selected.linkGroupId ?: return
        timelineEngine.updateProject { project ->
            project.copy(
                tracks = project.tracks.map { t ->
                    t.copy(
                        clips = t.clips.map { c ->
                            if (c.linkGroupId == groupId) c.withLinkGroupId(null) else c
                        }
                    )
                }
            )
        }
        markDirtyAndPersist()
        showFeedback("Clipes desvinculados")
    }

    fun updateSelectedClipAudioEnhancement(enhancement: AudioEnhancementSettings) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(audioEnhancement = enhancement)
                is AudioClip -> target.copy(audioEnhancement = enhancement)
                is OverlayClip -> target.copy(audioEnhancement = enhancement)
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun generateBeatsForSelectedClip(mode: BeatGenerationMode) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip && clip !is AudioClip) return
        if (clip is VideoClip && clip.isImage) {
            showFeedback("Ritmos disponível para vídeos com áudio ou faixas de áudio")
            return
        }
        pausePlayback()
        val srcUri = if (clip is VideoClip) clip.sourceUri else (clip as AudioClip).sourceUri
        val srcStart = if (clip is VideoClip) clip.sourceStartUs else (clip as AudioClip).sourceStartUs
        val srcEnd = if (clip is VideoClip) clip.sourceEndUs else (clip as AudioClip).sourceEndUs
        val speed = if (clip is VideoClip) clip.playbackSpeed else (clip as AudioClip).playbackSpeed

        viewModelScope.launch {
            setProcessingTool("Detectando batidas (${mode.label})...", null)
            try {
                val beats = audioBeatAnalyzer.detectBeats(
                    sourceUri = srcUri,
                    sourceStartUs = srcStart,
                    sourceEndUs = srcEnd,
                    playbackSpeed = speed,
                    mode = mode
                )
                timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                    when (target) {
                        is VideoClip -> target.copy(beatMarkers = beats)
                        is AudioClip -> target.copy(beatMarkers = beats)
                        else -> target
                    }
                }
                markDirtyAndPersist()
                if (beats.isEmpty()) {
                    showFeedback("Nenhuma batida forte detectada neste áudio")
                } else {
                    showFeedback("${beats.size} marcações de ritmo adicionadas")
                }
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun toggleBeatAtPlayhead() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip && clip !is AudioClip) return
        val playheadUs = mediaPlayerController.currentPositionUs.value
        if (!isPlayheadInsideClip(clip, playheadUs)) {
            showFeedback("Posicione a agulha dentro do clipe para marcar o ritmo")
            return
        }
        val localUs = (playheadUs - clip.startPositionUs).coerceIn(0L, clip.durationUs)
        val currentBeats = when (clip) {
            is VideoClip -> clip.beatMarkers
            is AudioClip -> clip.beatMarkers
            else -> emptyList()
        }
        val existing = BeatMarkerHelper.hasBeatNear(currentBeats, localUs)
        val updated = if (existing != null) {
            currentBeats.filterNot { it.id == existing.id }
        } else {
            (currentBeats + BeatMarker(timeOffsetUs = localUs, strength = 1.0f, isAutoGenerated = false))
                .sortedBy { it.timeOffsetUs }
        }
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(beatMarkers = updated)
                is AudioClip -> target.copy(beatMarkers = updated)
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun jumpToPreviousBeat() {
        val (_, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val beats = (clip as? VideoClip)?.beatMarkers ?: (clip as? AudioClip)?.beatMarkers ?: return
        val localUs = (mediaPlayerController.currentPositionUs.value - clip.startPositionUs).coerceAtLeast(0L)
        val prev = beats.lastOrNull { it.timeOffsetUs < localUs - 40_000L } ?: return
        pausePlayback()
        seekTo(clip.startPositionUs + prev.timeOffsetUs)
    }

    fun jumpToNextBeat() {
        val (_, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val beats = (clip as? VideoClip)?.beatMarkers ?: (clip as? AudioClip)?.beatMarkers ?: return
        val localUs = (mediaPlayerController.currentPositionUs.value - clip.startPositionUs).coerceAtLeast(0L)
        val next = beats.firstOrNull { it.timeOffsetUs > localUs + 40_000L } ?: return
        pausePlayback()
        seekTo(clip.startPositionUs + next.timeOffsetUs)
    }

    fun clearAllBeats() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(beatMarkers = emptyList())
                is AudioClip -> target.copy(beatMarkers = emptyList())
                else -> target
            }
        }
        markDirtyAndPersist()
        showFeedback("Marcações de ritmo removidas")
    }

    fun applyStabilizationToSelectedClip(level: StabilizationLevel) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip || clip.isImage) return
        if (level == StabilizationLevel.NONE) {
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                if (target is VideoClip) target.copy(stabilization = ClipStabilization()) else target
            }
            markDirtyAndPersist()
            showFeedback("Estabilização desativada")
            return
        }
        pausePlayback()
        viewModelScope.launch {
            setProcessingTool("Estabilizando vídeo (${level.label})...", 0.05f)
            try {
                val stab = videoStabilizerAnalyzer.analyzeStabilization(
                    clip = clip,
                    level = level,
                    onProgress = { pct -> setProcessingTool("Estabilizando vídeo (${level.label})...", pct) }
                )
                timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                    if (target is VideoClip) target.copy(stabilization = stab) else target
                }
                markDirtyAndPersist()
                showFeedback(
                    if (stab.isActive()) "Estabilização aplicada (${level.label})"
                    else "Não foi possível analisar movimento neste vídeo"
                )
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun updateCameraTrackingConfig(config: CameraTrackingConfig) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip) return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            if (target is VideoClip) target.copy(cameraTracking = config) else target
        }
        markDirtyAndPersist()
    }

    fun startCameraTracking(config: CameraTrackingConfig) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip) return
        pausePlayback()
        val targetRatio = timelineEngine.currentProject.aspectRatio
        viewModelScope.launch {
            setProcessingTool("Rastreando câmera (${config.targetType.label})...", 0.05f)
            try {
                val result = cameraTrackingAnalyzer.trackSubject(
                    clip = clip,
                    config = config,
                    targetAspectRatio = targetRatio,
                    onProgress = { pct -> setProcessingTool("Rastreando câmera (${config.targetType.label})...", pct) }
                )
                val updatedConfig = config.copy(
                    enabled = true,
                    trackedPointsCount = result.trackedPointsCount
                )
                timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                    if (target is VideoClip) {
                        target.copy(
                            cameraTracking = updatedConfig,
                            keyframes = result.keyframes
                        )
                    } else target
                }
                markDirtyAndPersist()
                showFeedback(result.detectedTargetSummary)
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun clearCameraTracking() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip) return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            if (target is VideoClip) {
                target.copy(
                    cameraTracking = CameraTrackingConfig(),
                    keyframes = emptyList(),
                    canvasScale = 1.0f,
                    canvasOffsetX = 0.5f,
                    canvasOffsetY = 0.5f
                )
            } else target
        }
        markDirtyAndPersist()
        showFeedback("Rastreio da câmera removido")
    }

    fun applyAutoReframeInEditor(
        preset: AutoReframePreset,
        speed: AutoReframeSpeed,
        applyBlurBackground: Boolean = true
    ) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip) return
        pausePlayback()
        viewModelScope.launch {
            setProcessingTool("Reequadrando para ${preset.label}...", null)
            try {
                val reframe = smartReframeAnalyzer.analyzeClip(clip, preset.aspectRatio)
                val smoothedKeyframes = if (reframe.keyframes.size >= 2) {
                    val alpha = (1f - speed.smoothingFactor).coerceIn(0.15f, 0.9f)
                    var sx = reframe.keyframes.first().positionX
                    var sy = reframe.keyframes.first().positionY
                    reframe.keyframes.map { kf ->
                        sx += alpha * (kf.positionX - sx)
                        sy += alpha * (kf.positionY - sy)
                        kf.copy(positionX = sx, positionY = sy)
                    }
                } else {
                    reframe.keyframes
                }

                val blurBg = if (applyBlurBackground) {
                    CanvasBackground(type = CanvasBackgroundType.BLUR, blurLevel = 3)
                } else {
                    clip.background ?: CanvasBackground()
                }

                timelineEngine.updateProject { project ->
                    project.copy(
                        width = preset.width,
                        height = preset.height,
                        aspectRatio = preset.aspectRatio,
                        tracks = project.tracks.map { t ->
                            if (t.id != track.id) t
                            else t.copy(
                                clips = t.clips.map { c ->
                                    if (c.id == clip.id && c is VideoClip) {
                                        c.copy(
                                            background = blurBg,
                                            canvasScale = reframe.canvasScale,
                                            canvasOffsetX = reframe.canvasOffsetX,
                                            canvasOffsetY = reframe.canvasOffsetY,
                                            keyframes = smoothedKeyframes
                                        )
                                    } else c
                                }
                            )
                        },
                        exportSettings = project.exportSettings.copy(
                            canvasBackground = if (applyBlurBackground) blurBg else project.exportSettings.canvasBackground
                        )
                    )
                }
                markDirtyAndPersist()
                showFeedback("Reequadramento automático ${preset.label} aplicado")
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun applyAutoBackgroundCutout(invert: Boolean = false, edgeFeather: Float = 0.08f) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (clip !is VideoClip && clip !is OverlayClip) return
        pausePlayback()

        val srcUri = if (clip is VideoClip) clip.sourceUri else (clip as OverlayClip).sourceUri
        val srcStart = if (clip is VideoClip) clip.sourceStartUs else (clip as OverlayClip).sourceStartUs
        val srcEnd = if (clip is VideoClip) clip.sourceEndUs else (clip as OverlayClip).sourceEndUs
        val isImg = if (clip is VideoClip) clip.isImage else (clip as OverlayClip).isImage

        viewModelScope.launch {
            setProcessingTool("Removendo fundo com IA...", 0.04f)
            try {
                val result = backgroundCutoutProcessor.generateAutoCutout(
                    sourceUri = srcUri,
                    sourceStartUs = srcStart,
                    sourceEndUs = srcEnd,
                    isImage = isImg,
                    invertCutout = invert,
                    edgeFeather = edgeFeather,
                    onProgress = { pct -> setProcessingTool("Removendo fundo com IA...", pct) }
                )
                if (result == null) {
                    showFeedback("Não foi possível segmentar o fundo deste clipe")
                    return@launch
                }
                val newConfig = BackgroundRemovalConfig(
                    mode = BackgroundRemovalMode.AUTO_CUTOUT,
                    matteUri = result.matteUri,
                    edgeFeather = edgeFeather,
                    invertCutout = invert
                )
                timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                    when (target) {
                        is VideoClip -> target.copy(backgroundRemoval = newConfig)
                        is OverlayClip -> target.copy(backgroundRemoval = newConfig)
                        else -> target
                    }
                }
                markDirtyAndPersist()
                showFeedback("Remoção de fundo aplicada")
            } finally {
                clearProcessingTool()
            }
        }
    }

    fun updateChromaKeyConfig(config: BackgroundRemovalConfig) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val next = config.copy(mode = BackgroundRemovalMode.CHROMA_KEY)
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(backgroundRemoval = next)
                is OverlayClip -> target.copy(backgroundRemoval = next)
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun resetBackgroundRemoval() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(backgroundRemoval = BackgroundRemovalConfig())
                is OverlayClip -> target.copy(backgroundRemoval = BackgroundRemovalConfig())
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    private fun setProcessingTool(title: String, progress: Float?) {
        _localUiState.update {
            it.copy(
                isProcessingClipTool = true,
                processingToolTitle = title,
                processingToolProgress = progress
            )
        }
    }

    private fun clearProcessingTool() {
        _localUiState.update {
            it.copy(
                isProcessingClipTool = false,
                processingToolTitle = null,
                processingToolProgress = null
            )
        }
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
        rotation: Float? = null,
        opacity: Float? = null,
        reset: Boolean = false
    ) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val resolvedId = clipId
            ?: (getSelectedClip()?.second as? VideoClip)?.id
            ?: (resolveTargetClipOrVideoUnderPlayhead()?.second as? VideoClip)?.id
            ?: videoTrack.clips.filterIsInstance<VideoClip>().firstOrNull()?.id
            ?: return
        val currentPosUs = mediaPlayerController.currentPositionUs.value

        timelineEngine.updateClip(videoTrack.id, resolvedId, rippleFollowingOnVideo = false) { target ->
            if (target !is VideoClip) return@updateClip target
            if (reset) {
                if (target.keyframes.isNotEmpty() && isPlayheadInsideClip(target, currentPosUs)) {
                    val localUs = (currentPosUs - target.startPositionUs).coerceIn(0L, target.durationUs)
                    val resetTransform = KeyframeTransform(
                        scale = 1.0f,
                        positionX = 0.5f,
                        positionY = 0.5f,
                        rotation = 0.0f,
                        opacity = 1.0f
                    )
                    target.copy(
                        keyframes = KeyframeInterpolator.upsertKeyframe(
                            keyframes = target.keyframes,
                            localTimeUs = localUs,
                            transform = resetTransform
                        )
                    )
                } else {
                    target.copy(
                        canvasScale = 1.0f,
                        canvasOffsetX = 0.5f,
                        canvasOffsetY = 0.5f,
                        canvasRotation = 0.0f,
                        opacity = 1.0f
                    )
                }
            } else if (target.keyframes.isNotEmpty() && isPlayheadInsideClip(target, currentPosUs)) {
                // Auto-Keyframe estilo CapCut: editar propriedades com keyframes ativos grava automaticamente no instante da agulha
                val localUs = (currentPosUs - target.startPositionUs).coerceIn(0L, target.durationUs)
                val current = KeyframeInterpolator.evaluateVideoClipLocal(target, localUs)
                val nextTransform = KeyframeTransform(
                    scale = scale?.coerceIn(0.25f, 3.0f) ?: current.scale,
                    positionX = offsetX?.coerceIn(0f, 1f) ?: current.positionX,
                    positionY = offsetY?.coerceIn(0f, 1f) ?: current.positionY,
                    rotation = rotation?.coerceIn(-180f, 180f) ?: current.rotation,
                    opacity = opacity?.coerceIn(0f, 1f) ?: current.opacity
                )
                target.copy(
                    keyframes = KeyframeInterpolator.upsertKeyframe(
                        keyframes = target.keyframes,
                        localTimeUs = localUs,
                        transform = nextTransform
                    )
                )
            } else {
                target.copy(
                    canvasScale = scale?.coerceIn(0.25f, 3.0f) ?: target.canvasScale,
                    canvasOffsetX = offsetX?.coerceIn(0f, 1f) ?: target.canvasOffsetX,
                    canvasOffsetY = offsetY?.coerceIn(0f, 1f) ?: target.canvasOffsetY,
                    canvasRotation = rotation?.coerceIn(-180f, 180f) ?: target.canvasRotation,
                    opacity = opacity?.coerceIn(0f, 1f) ?: target.opacity
                )
            }
        }
        markDirtyAndPersist()
    }

    // --- KEYFRAMES (QUADROS-CHAVE ESTILO CAPCUT) ---

    private fun isPlayheadInsideClip(clip: Clip, positionUs: Long): Boolean {
        return positionUs >= clip.startPositionUs && positionUs <= clip.endPositionUs
    }

    fun toggleKeyframeAtPlayhead() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um clipe para adicionar quadro-chave")
            return
        }
        if (!clip.supportsKeyframes) {
            showFeedback("Quadros-chave disponíveis para Vídeo, Camada e Texto")
            return
        }
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        if (!isPlayheadInsideClip(clip, currentPosUs)) {
            showFeedback("Posicione a agulha dentro do clipe selecionado")
            return
        }

        val localTimeUs = (currentPosUs - clip.startPositionUs).coerceIn(0L, clip.durationUs)
        val existingNear = KeyframeInterpolator.findKeyframeNear(clip.clipKeyframes, localTimeUs)

        if (_localUiState.value.selectedClipId != clip.id) {
            selectClip(track.id, clip.id)
        }

        var removed = false
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            val currentList = target.clipKeyframes
            val updatedList = if (existingNear != null) {
                removed = true
                currentList.filterNot { it.id == existingNear.id }
            } else {
                val evaluated = KeyframeInterpolator.evaluateClip(target, currentPosUs)
                    ?: return@updateClip target
                KeyframeInterpolator.upsertKeyframe(
                    keyframes = currentList,
                    localTimeUs = localTimeUs,
                    transform = evaluated
                )
            }
            target.withKeyframes(updatedList)
        }
        markDirtyAndPersist()
        showFeedback(if (removed) "Quadro-chave removido" else "Quadro-chave adicionado")
    }

    fun updateKeyframeTransform(
        scale: Float? = null,
        positionX: Float? = null,
        positionY: Float? = null,
        rotation: Float? = null,
        opacity: Float? = null
    ) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (!clip.supportsKeyframes) return
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        if (!isPlayheadInsideClip(clip, currentPosUs)) {
            showFeedback("Posicione a agulha dentro do clipe selecionado")
            return
        }
        if (_localUiState.value.selectedClipId != clip.id) {
            selectClip(track.id, clip.id)
        }
        val localTimeUs = (currentPosUs - clip.startPositionUs).coerceIn(0L, clip.durationUs)

        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            val current = KeyframeInterpolator.evaluateClip(target, currentPosUs)
                ?: return@updateClip target
            val clampedScale = when (target) {
                is OverlayClip -> scale?.coerceIn(0.12f, 1.5f)
                else -> scale?.coerceIn(0.25f, 3.0f)
            } ?: current.scale
            val nextTransform = KeyframeTransform(
                scale = clampedScale,
                positionX = positionX?.coerceIn(0f, 1f) ?: current.positionX,
                positionY = positionY?.coerceIn(0f, 1f) ?: current.positionY,
                rotation = rotation?.coerceIn(-180f, 180f) ?: current.rotation,
                opacity = opacity?.coerceIn(0f, 1f) ?: current.opacity
            )
            val updatedList = KeyframeInterpolator.upsertKeyframe(
                keyframes = target.clipKeyframes,
                localTimeUs = localTimeUs,
                transform = nextTransform
            )
            target.withKeyframes(updatedList)
        }
        markDirtyAndPersist()
    }

    fun setKeyframeEasing(easing: KeyframeEasing) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (!clip.supportsKeyframes) return
        val kfs = clip.clipKeyframes
        if (kfs.size < 2) {
            showFeedback("Adicione pelo menos 2 quadros-chave para usar curvas")
            return
        }
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        val localTimeUs = (currentPosUs - clip.startPositionUs).coerceIn(0L, clip.durationUs)
        val sourceKf = KeyframeInterpolator.findActiveSegmentSourceKeyframe(kfs, localTimeUs) ?: return

        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            val updated = target.clipKeyframes.map { kf ->
                if (kf.id == sourceKf.id) kf.copy(easing = easing) else kf
            }
            target.withKeyframes(updated)
        }
        markDirtyAndPersist()
    }

    fun jumpToPreviousKeyframe() {
        val (_, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (!clip.supportsKeyframes) return
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        val prev = KeyframeInterpolator.findPreviousKeyframe(clip, currentPosUs) ?: return
        pausePlayback()
        seekTo(clip.startPositionUs + prev.timeOffsetUs)
    }

    fun jumpToNextKeyframe() {
        val (_, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (!clip.supportsKeyframes) return
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        val next = KeyframeInterpolator.findNextKeyframe(clip, currentPosUs) ?: return
        pausePlayback()
        seekTo(clip.startPositionUs + next.timeOffsetUs)
    }

    fun seekToKeyframe(trackId: String, clipId: String, keyframeTimeOffsetUs: Long) {
        val track = timelineEngine.currentProject.tracks.find { it.id == trackId } ?: return
        val clip = track.clips.find { it.id == clipId } ?: return
        pausePlayback()
        selectClip(trackId, clipId)
        val targetUs = (clip.startPositionUs + keyframeTimeOffsetUs).coerceIn(
            clip.startPositionUs,
            clip.endPositionUs
        )
        seekTo(targetUs)
    }

    fun clearAllKeyframes() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        if (!clip.supportsKeyframes || clip.clipKeyframes.isEmpty()) return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            target.withKeyframes(emptyList())
        }
        markDirtyAndPersist()
        showFeedback("Todos os quadros-chave removidos")
    }

    private fun Clip.withKeyframes(keyframes: List<ClipKeyframe>): Clip = when (this) {
        is VideoClip -> copy(keyframes = keyframes)
        is OverlayClip -> copy(keyframes = keyframes)
        is TextOverlay -> copy(keyframes = keyframes)
        else -> this
    }

    fun updateVideoCrop(
        clipId: String? = null,
        crop: VideoCrop
    ) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val resolvedId = clipId
            ?: (getSelectedClip()?.second as? VideoClip)?.id
            ?: (resolveTargetClipOrVideoUnderPlayhead()?.second as? VideoClip)?.id
            ?: videoTrack.clips.filterIsInstance<VideoClip>().firstOrNull()?.id
            ?: return

        val normalizedCrop = crop.normalized()
        val existing = videoTrack.clips.filterIsInstance<VideoClip>().firstOrNull { it.id == resolvedId } ?: return
        if (existing.crop == normalizedCrop) return

        timelineEngine.updateClip(videoTrack.id, resolvedId, rippleFollowingOnVideo = false) { target ->
            if (target is VideoClip) target.copy(crop = normalizedCrop) else target
        }
        markDirtyAndPersist()
    }

    fun resetVideoCrop(clipId: String? = null) {
        updateVideoCrop(clipId = clipId, crop = VideoCrop())
    }

    fun updateExportQuality(resolution: String, frameRate: Int) {
        val baseBitrate = when {
            resolution.contains("4K", ignoreCase = true) -> 35
            resolution.contains("2K", ignoreCase = true) -> 22
            resolution.contains("720", ignoreCase = true) -> 6
            else -> 12
        }
        val recommendedBitrate = when {
            frameRate >= 120 -> (baseBitrate * 1.9f).toInt()
            frameRate >= 90 -> (baseBitrate * 1.6f).toInt()
            frameRate >= 50 -> (baseBitrate * 1.35f).toInt()
            else -> baseBitrate
        }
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
                val metadata = withContext(ioDispatcher) { mediaInspector.inspectMedia(uri) }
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
                    isImage = metadata?.isImage == true,
                    sourceWidth = metadata?.width ?: 0,
                    sourceHeight = metadata?.height ?: 0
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
            val metadata = withContext(ioDispatcher) { mediaInspector.inspectMedia(uri) }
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

    // --- CAPCUT & FILMORA UPGRADE: VELOCIDADE CURVA, EXTRAIR ÁUDIO, AUTO-DUCKING, TRANSFORMAR, SUBSTITUIR, ANIMAÇÃO, FX, STICKERS ---

    fun applySpeedCurvePreset(preset: SpeedCurvePreset) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um vídeo para aplicar curva de velocidade")
            return
        }
        if (track.type != TrackType.VIDEO || clip !is VideoClip) {
            showFeedback("Curvas de velocidade estão disponíveis apenas para vídeos")
            return
        }
        if (clip.isImage) {
            showFeedback("Curvas de velocidade não se aplicam a fotos")
            return
        }
        val sourceSpanUs = clip.sourceEndUs - clip.sourceStartUs
        if (sourceSpanUs < 900_000L) {
            showFeedback("O clipe precisa ter ao menos 0,9s para aplicar curva")
            return
        }

        val sortedClips = track.clips.sortedBy { it.startPositionUs }
        val targetIndex = sortedClips.indexOfFirst { it.id == clip.id }
        if (targetIndex < 0) return

        val segments = preset.segmentRatiosAndSpeeds
        val generatedSegments = mutableListOf<Clip>()
        var srcCursorUs = clip.sourceStartUs
        var timelineCursorUs = clip.startPositionUs

        segments.forEachIndexed { idx, (ratio, speed) ->
            val safeSpeed = speed.coerceIn(0.25f, 4.0f)
            val segSourceEndUs = if (idx == segments.lastIndex) {
                clip.sourceEndUs
            } else {
                (srcCursorUs + (sourceSpanUs * ratio).toLong()).coerceIn(srcCursorUs + 100_000L, clip.sourceEndUs)
            }
            val segSourceSpanUs = (segSourceEndUs - srcCursorUs).coerceAtLeast(100_000L)
            val segDurationUs = (segSourceSpanUs / safeSpeed).toLong().coerceAtLeast(100_000L)
            val segClip = clip.copy(
                id = if (idx == 0) clip.id else UUID.randomUUID().toString(),
                startPositionUs = timelineCursorUs,
                sourceStartUs = srcCursorUs,
                sourceEndUs = segSourceEndUs,
                durationUs = segDurationUs,
                playbackSpeed = safeSpeed,
                transitionIn = if (idx == 0) clip.transitionIn else null,
                keyframes = if (idx == 0) clip.keyframes else emptyList(),
                beatMarkers = if (idx == 0) clip.beatMarkers else emptyList(),
                animation = when {
                    segments.size == 1 -> clip.animation
                    idx == 0 -> clip.animation.copy(outPresetId = "none")
                    idx == segments.lastIndex -> clip.animation.copy(inPresetId = "none")
                    else -> ClipAnimationConfig()
                },
                linkGroupId = if (idx == 0) clip.linkGroupId else null
            )
            generatedSegments.add(segClip)
            srcCursorUs = segSourceEndUs
            timelineCursorUs += segDurationUs
        }

        val deltaUs = timelineCursorUs - clip.endPositionUs
        val updatedClips = mutableListOf<Clip>()
        sortedClips.forEachIndexed { idx, existing ->
            when {
                idx < targetIndex -> updatedClips.add(existing)
                idx == targetIndex -> updatedClips.addAll(generatedSegments)
                else -> updatedClips.add(existing.withStartPosition((existing.startPositionUs + deltaUs).coerceAtLeast(0L)))
            }
        }
        timelineEngine.replaceTrackClips(track.id, updatedClips)
        selectClip(track.id, clip.id)
        markDirtyAndPersist()
        showFeedback("Curva \"${preset.label}\" aplicada (${segments.size} segmentos)")
    }

    fun extractAudioFromSelectedVideo() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um vídeo para extrair o áudio")
            return
        }
        if (clip !is VideoClip || clip.isImage) {
            showFeedback("Selecione um clipe de vídeo (não imagem) para extrair o áudio")
            return
        }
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
        val extractedAudio = AudioClip(
            id = UUID.randomUUID().toString(),
            sourceUri = clip.sourceUri,
            startPositionUs = clip.startPositionUs,
            sourceStartUs = clip.sourceStartUs,
            sourceEndUs = clip.sourceEndUs,
            volume = if (clip.volume > 0f) clip.volume else 1.0f,
            fadeInUs = 0L,
            fadeOutUs = 0L,
            title = "Áudio extraído",
            category = "extracted",
            isMuted = false,
            playbackSpeed = clip.playbackSpeed,
            audioEnhancement = clip.audioEnhancement,
            beatMarkers = clip.beatMarkers
        )
        val muteVideoCommand = UpdateClipCommand(
            trackId = track.id,
            clipId = clip.id,
            rippleFollowingOnVideo = false
        ) { target ->
            if (target is VideoClip) target.copy(isMuted = true) else target
        }
        val addAudioCommand = AddClipOrCreateTrackCommand(
            targetTrackId = existingAudioTrack?.id,
            newTrackTemplate = audioTrackTemplate,
            clip = extractedAudio
        )
        timelineEngine.addClipsBatch(listOf(muteVideoCommand, addAudioCommand))
        selectClip(audioTrackTemplate.id, extractedAudio.id)
        markDirtyAndPersist()
        showFeedback("Áudio extraído para a trilha de áudio")
    }

    fun applySmartAudioDucking(targetMusicVolume: Float = 0.22f) {
        val proj = timelineEngine.currentProject
        val audioTrack = proj.tracks.firstOrNull { it.type == TrackType.AUDIO } ?: run {
            showFeedback("Adicione uma música na trilha de áudio para usar o Auto-Ducking")
            return
        }
        val musicClips = audioTrack.clips.filterIsInstance<AudioClip>()
            .filter { it.category == "music" }
        if (musicClips.isEmpty()) {
            showFeedback("Nenhuma música encontrada para aplicar Auto-Ducking")
            return
        }
        val alreadyDucked = musicClips.all { it.volume <= 0.35f }
        val nextVol = if (alreadyDucked) 1.0f else targetMusicVolume.coerceIn(0.05f, 0.8f)
        val commands: List<TimelineCommand> = musicClips.map { clip ->
            UpdateClipCommand(
                trackId = audioTrack.id,
                clipId = clip.id,
                rippleFollowingOnVideo = false
            ) { target ->
                if (target is AudioClip) {
                    target.copy(
                        volume = nextVol,
                        isMuted = false,
                        fadeInUs = if (alreadyDucked) target.fadeInUs else 400_000L,
                        fadeOutUs = if (alreadyDucked) target.fadeOutUs else 600_000L
                    )
                } else {
                    target
                }
            }
        }
        timelineEngine.addClipsBatch(commands)
        markDirtyAndPersist()
        showFeedback(
            if (alreadyDucked) "Volume da música restaurado para 100%"
            else "Auto-Ducking ativado: música reduzida para ${(nextVol * 100).toInt()}%"
        )
    }

    fun toggleMirrorSelectedClip() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        val nextMirrored = when (clip) {
            is VideoClip -> !clip.isMirrored
            is OverlayClip -> !clip.isMirrored
            else -> return
        }
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(isMirrored = !target.isMirrored)
                is OverlayClip -> target.copy(isMirrored = !target.isMirrored)
                else -> target
            }
        }
        markDirtyAndPersist()
        showFeedback(if (nextMirrored) "Clipe espelhado" else "Espelhamento removido")
    }

    fun rotateSelectedClip90() {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
        var appliedDeg = 0
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> {
                    val nextRot = (target.rotation + 90) % 360
                    appliedDeg = nextRot
                    target.copy(rotation = nextRot)
                }
                is OverlayClip -> {
                    val nextRot = ((target.rotation + 90f + 180f).mod(360f) - 180f)
                    appliedDeg = nextRot.toInt()
                    target.copy(rotation = nextRot)
                }
                else -> target
            }
        }
        markDirtyAndPersist()
        showFeedback("Rotação ajustada (${appliedDeg}°)")
    }

    fun replaceSelectedVideoClip(newUri: String) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um clipe de vídeo para substituir")
            return
        }
        if (clip !is VideoClip) return
        viewModelScope.launch {
            takePersistablePermission(newUri)
            val metadata = withContext(ioDispatcher) { mediaInspector.inspectMedia(newUri) }
            val isImage = metadata?.isImage == true
            val mediaDurUs = metadata?.durationUs?.takeIf { it > 0L } ?: clip.durationUs
            val keptDurationUs = clip.durationUs.coerceAtLeast(300_000L)
            val speed = if (clip.playbackSpeed > 0f) clip.playbackSpeed else 1f
            val newSourceEndUs = if (isImage) {
                keptDurationUs
            } else {
                (keptDurationUs * speed).toLong().coerceIn(300_000L, mediaDurUs.coerceAtLeast(300_000L))
            }
            val finalDurUs = if (isImage) {
                keptDurationUs
            } else {
                (newSourceEndUs / speed).toLong().coerceAtLeast(300_000L)
            }
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = true) { target ->
                if (target is VideoClip) {
                    target.copy(
                        sourceUri = newUri,
                        sourceStartUs = 0L,
                        sourceEndUs = newSourceEndUs,
                        durationUs = finalDurUs,
                        isImage = isImage,
                        rotation = metadata?.rotation ?: 0,
                        sourceWidth = metadata?.width ?: target.sourceWidth,
                        sourceHeight = metadata?.height ?: target.sourceHeight,
                        isReversed = false,
                        isFreezeFrame = false,
                        originalSourceUri = null,
                        originalSourceStartUs = null,
                        originalSourceEndUs = null,
                        reversedSourceUri = null
                    )
                } else {
                    target
                }
            }
            markDirtyAndPersist()
            showFeedback("Mídia substituída mantendo efeitos e posição")
        }
    }

    fun updateSelectedClipAnimation(config: ClipAnimationConfig) {
        val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
            showFeedback("Selecione um vídeo ou camada para animar")
            return
        }
        if (clip !is VideoClip && clip !is OverlayClip) return
        timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
            when (target) {
                is VideoClip -> target.copy(animation = config)
                is OverlayClip -> target.copy(animation = config)
                else -> target
            }
        }
        markDirtyAndPersist()
    }

    fun toggleVideoEffect(effectId: String, applyToAll: Boolean = false) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        val normalized = effectId.trim().lowercase()
        val applyEffect: (List<String>) -> List<String> = { current ->
            if (normalized.isBlank() || normalized == "none") {
                emptyList()
            } else if (normalized in current) {
                current - normalized
            } else {
                (current + normalized).distinct()
            }
        }
        if (applyToAll) {
            val targetPair = resolveTargetClipOrVideoUnderPlayhead()
            val seedList = (targetPair?.second as? VideoClip)?.effects.orEmpty()
            val nextEffects = applyEffect(seedList)
            val updatedClips = videoTrack.clips.map { clip ->
                if (clip is VideoClip) clip.copy(effects = nextEffects) else clip
            }
            timelineEngine.replaceTrackClips(videoTrack.id, updatedClips)
        } else {
            val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: run {
                showFeedback("Selecione um clipe de vídeo para aplicar efeitos")
                return
            }
            if (clip !is VideoClip) return
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                if (target is VideoClip) {
                    target.copy(effects = applyEffect(target.effects))
                } else {
                    target
                }
            }
        }
        markDirtyAndPersist()
    }

    fun clearVideoEffects(applyToAll: Boolean = false) {
        val proj = timelineEngine.currentProject
        val videoTrack = proj.tracks.firstOrNull { it.type == TrackType.VIDEO } ?: return
        if (applyToAll) {
            val updatedClips = videoTrack.clips.map { clip ->
                if (clip is VideoClip) clip.copy(effects = emptyList()) else clip
            }
            timelineEngine.replaceTrackClips(videoTrack.id, updatedClips)
        } else {
            val (track, clip) = resolveTargetClipOrVideoUnderPlayhead() ?: return
            if (clip !is VideoClip) return
            timelineEngine.updateClip(track.id, clip.id, rippleFollowingOnVideo = false) { target ->
                if (target is VideoClip) target.copy(effects = emptyList()) else target
            }
        }
        markDirtyAndPersist()
        showFeedback("Efeitos removidos")
    }

    fun addViralSticker(preset: ViralStickerPreset) {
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
        val stickerOverlay = TextOverlay(
            id = UUID.randomUUID().toString(),
            content = preset.text,
            startPositionUs = startUs,
            durationUs = preset.durationUs,
            fontSize = preset.fontSize,
            color = preset.textColorHex,
            positionX = 0.5f,
            positionY = preset.positionY,
            animation = preset.animation,
            fontFamily = preset.fontFamily,
            backgroundColor = preset.bgColorHex,
            isPersistent = false
        )
        timelineEngine.addClipOrCreateTrack(
            targetTrackId = existingTextTrack?.id,
            newTrackTemplate = textTrackTemplate,
            clip = stickerOverlay
        )
        selectClip(textTrackTemplate.id, stickerOverlay.id)
        markDirtyAndPersist()
        showFeedback("Sticker \"${preset.label}\" adicionado")
    }

    // --- TEXTO ---
    private fun resolveFullVideoDurationUs(proj: Project): Long {
        val videoEndUs = proj.tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .maxOfOrNull { it.endPositionUs } ?: 0L
        return when {
            videoEndUs > 0L -> videoEndUs
            proj.durationUs > 0L -> proj.durationUs
            mediaPlayerController.durationUs.value > 0L -> mediaPlayerController.durationUs.value
            else -> 3_000_000L
        }
    }

    fun addCloudSticker(asset: CloudCreativeAsset) {
        val payload = CloudAssetRuntimeRegistry.getSticker(asset.id) ?: return
        val proj = timelineEngine.currentProject
        val startUs = mediaPlayerController.currentPositionUs.value.coerceAtLeast(0L)
        val extraPath = asset.localExtraFilePath?.takeIf { it.isNotBlank() && File(it).exists() }

        if (payload.kind.equals("graphic", ignoreCase = true) && extraPath != null) {
            val existingOverlayTrack = proj.tracks.firstOrNull { it.type == TrackType.OVERLAY }
            val overlayTrackTemplate = existingOverlayTrack ?: TimelineTrack(
                id = UUID.randomUUID().toString(),
                projectId = proj.id,
                type = TrackType.OVERLAY,
                name = "Stickers",
                clips = emptyList(),
                isMuted = true,
                isVisible = true,
                volume = 0f,
                order = 2
            )
            val overlayClip = OverlayClip(
                id = UUID.randomUUID().toString(),
                sourceUri = Uri.fromFile(File(extraPath)).toString(),
                isImage = true,
                startPositionUs = startUs,
                sourceStartUs = 0L,
                sourceEndUs = payload.durationUs,
                durationUs = payload.durationUs,
                positionX = payload.positionX.coerceIn(0.08f, 0.92f),
                positionY = payload.positionY.coerceIn(0.08f, 0.92f),
                scale = payload.scale.coerceIn(0.16f, 0.95f),
                animation = ClipAnimationConfig(inPresetId = payload.animationIn)
            )
            timelineEngine.addClipOrCreateTrack(
                targetTrackId = existingOverlayTrack?.id,
                newTrackTemplate = overlayTrackTemplate,
                clip = overlayClip
            )
            selectClip(overlayTrackTemplate.id, overlayClip.id)
        } else {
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
            val stickerText = TextOverlay(
                id = UUID.randomUUID().toString(),
                content = payload.text.ifBlank { asset.name },
                startPositionUs = startUs,
                durationUs = payload.durationUs,
                fontSize = 22f,
                color = payload.textColorHex,
                positionX = payload.positionX.coerceIn(0.08f, 0.92f),
                positionY = payload.positionY.coerceIn(0.08f, 0.92f),
                animation = "zoom",
                fontFamily = "bold",
                backgroundColor = payload.bgColorHex,
                strokeColor = payload.accentColorHex,
                shadowColor = payload.accentColorHex
            )
            timelineEngine.addClipOrCreateTrack(
                targetTrackId = existingTextTrack?.id,
                newTrackTemplate = textTrackTemplate,
                clip = stickerText
            )
            selectClip(textTrackTemplate.id, stickerText.id)
        }
        markDirtyAndPersist()
        showFeedback("Sticker \"${asset.name}\" adicionado")
    }

    fun addTextOverlay(
        content: String,
        fontFamily: String = "sans",
        color: String = "#FFFFFF",
        backgroundColor: String? = null,
        fontSize: Float = 24f,
        durationUs: Long = 3_000_000L,
        animation: String? = "fade",
        isPersistent: Boolean = false,
        strokeColor: String? = null,
        shadowColor: String? = null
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

        val startUs = if (isPersistent) {
            0L
        } else {
            mediaPlayerController.currentPositionUs.value.coerceAtLeast(0L)
        }
        val finalDurationUs = if (isPersistent) {
            resolveFullVideoDurationUs(proj).coerceAtLeast(500_000L)
        } else {
            durationUs.coerceIn(500_000L, 30_000_000L)
        }
        val clip = TextOverlay(
            id = UUID.randomUUID().toString(),
            content = content.trim(),
            startPositionUs = startUs,
            durationUs = finalDurationUs,
            fontSize = fontSize.coerceIn(12f, 48f),
            color = color,
            positionX = 0.5f,
            positionY = 0.5f,
            animation = animation,
            fontFamily = fontFamily,
            backgroundColor = backgroundColor,
            isPersistent = isPersistent,
            strokeColor = strokeColor,
            shadowColor = shadowColor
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
        animation: String? = null,
        isPersistent: Boolean? = null,
        strokeColor: String? = null,
        clearStroke: Boolean = false,
        shadowColor: String? = null,
        clearShadow: Boolean = false
    ) {
        val fullVideoDurationUs = resolveFullVideoDurationUs(timelineEngine.currentProject).coerceAtLeast(500_000L)
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is TextOverlay) return@updateClip target
            val nextPersistent = isPersistent ?: target.isPersistent
            val nextStartUs = if (nextPersistent) 0L else target.startPositionUs
            val nextDurationUs = when {
                nextPersistent -> fullVideoDurationUs
                isPersistent == false && target.isPersistent ->
                    (durationUs ?: 3_000_000L).coerceIn(500_000L, fullVideoDurationUs.coerceAtLeast(3_000_000L))
                else -> durationUs ?: target.durationUs
            }
            target.copy(
                content = content ?: target.content,
                fontFamily = fontFamily ?: target.fontFamily,
                color = color ?: target.color,
                backgroundColor = if (clearBackground) null else (backgroundColor ?: target.backgroundColor),
                fontSize = fontSize ?: target.fontSize,
                startPositionUs = nextStartUs,
                durationUs = nextDurationUs,
                animation = animation ?: target.animation,
                isPersistent = nextPersistent,
                strokeColor = if (clearStroke) null else (strokeColor ?: target.strokeColor),
                shadowColor = if (clearShadow) null else (shadowColor ?: target.shadowColor)
            )
        }
        markDirtyAndPersist()
    }

    fun togglePersistentTextOverlay(trackId: String, clipId: String) {
        val track = timelineEngine.currentProject.tracks.firstOrNull { it.id == trackId } ?: return
        val target = track.clips.firstOrNull { it.id == clipId } as? TextOverlay ?: return
        val nextPersistent = !target.isPersistent
        updateTextOverlay(
            trackId = trackId,
            clipId = clipId,
            durationUs = if (nextPersistent) null else 3_000_000L,
            isPersistent = nextPersistent
        )
        showFeedback(
            if (nextPersistent) "Texto estendido para todo o vídeo" else "Texto duradouro desativado"
        )
    }

    fun moveTextOverlay(
        trackId: String,
        clipId: String,
        posX: Float,
        posY: Float,
        scale: Float? = null,
        rotation: Float? = null
    ) {
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is TextOverlay) return@updateClip target
            val clampedX = posX.coerceIn(0.05f, 0.95f)
            val clampedY = posY.coerceIn(0.05f, 0.95f)
            if (target.keyframes.isNotEmpty() && isPlayheadInsideClip(target, currentPosUs)) {
                val localUs = (currentPosUs - target.startPositionUs).coerceIn(0L, target.durationUs)
                val current = KeyframeInterpolator.evaluateTextOverlay(target, currentPosUs)
                val nextTransform = KeyframeTransform(
                    scale = scale?.coerceIn(0.25f, 3.0f) ?: current.scale,
                    positionX = clampedX,
                    positionY = clampedY,
                    rotation = rotation?.coerceIn(-180f, 180f) ?: current.rotation,
                    opacity = current.opacity
                )
                target.copy(
                    keyframes = KeyframeInterpolator.upsertKeyframe(
                        keyframes = target.keyframes,
                        localTimeUs = localUs,
                        transform = nextTransform
                    )
                )
            } else {
                target.copy(
                    positionX = clampedX,
                    positionY = clampedY,
                    scale = scale?.coerceIn(0.25f, 3.0f) ?: target.scale,
                    rotation = rotation?.coerceIn(-180f, 180f) ?: target.rotation
                )
            }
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
            val metadata = withContext(ioDispatcher) { mediaInspector.inspectMedia(uri) }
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
        rotation: Float? = null,
        volume: Float? = null,
        isMuted: Boolean? = null
    ) {
        val currentPosUs = mediaPlayerController.currentPositionUs.value
        val hasVisualTransformChange = scale != null || opacity != null || posX != null || posY != null || rotation != null
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is OverlayClip) return@updateClip target
            if (hasVisualTransformChange && target.keyframes.isNotEmpty() && isPlayheadInsideClip(target, currentPosUs)) {
                val localUs = (currentPosUs - target.startPositionUs).coerceIn(0L, target.durationUs)
                val current = KeyframeInterpolator.evaluateOverlayClip(target, currentPosUs)
                val nextTransform = KeyframeTransform(
                    scale = scale?.coerceIn(0.12f, 1.5f) ?: current.scale,
                    positionX = posX?.coerceIn(0.05f, 0.95f) ?: current.positionX,
                    positionY = posY?.coerceIn(0.05f, 0.95f) ?: current.positionY,
                    rotation = rotation?.coerceIn(-180f, 180f) ?: current.rotation,
                    opacity = opacity?.coerceIn(0f, 1f) ?: current.opacity
                )
                target.copy(
                    volume = volume?.coerceIn(0f, 1f) ?: target.volume,
                    isMuted = isMuted ?: target.isMuted,
                    keyframes = KeyframeInterpolator.upsertKeyframe(
                        keyframes = target.keyframes,
                        localTimeUs = localUs,
                        transform = nextTransform
                    )
                )
            } else {
                target.copy(
                    scale = scale?.coerceIn(0.12f, 1.5f) ?: target.scale,
                    opacity = opacity?.coerceIn(0f, 1.0f) ?: target.opacity,
                    positionX = posX?.coerceIn(0.05f, 0.95f) ?: target.positionX,
                    positionY = posY?.coerceIn(0.05f, 0.95f) ?: target.positionY,
                    rotation = rotation?.coerceIn(-180f, 180f) ?: target.rotation,
                    volume = volume?.coerceIn(0f, 1f) ?: target.volume,
                    isMuted = isMuted ?: target.isMuted
                )
            }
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
        color: String = "#FFFFFF",
        fontSize: Float = 16f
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
            fontSize = fontSize.coerceIn(6f, 56f),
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
        color: String,
        fontSize: Float? = null
    ) {
        val trimmed = text.trim()
        val safeDur = durationUs.coerceIn(400_000L, 20_000_000L)
        timelineEngine.updateClip(trackId, clipId, rippleFollowingOnVideo = false) { target ->
            if (target !is SubtitleClip) return@updateClip target
            target.copy(
                text = trimmed,
                durationUs = safeDur,
                color = color,
                fontSize = fontSize?.coerceIn(6f, 56f) ?: target.fontSize,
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
        rotation: Float? = null,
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
                    fontSize = fontSize?.coerceIn(6f, 56f) ?: clip.fontSize,
                    positionY = positionY?.coerceIn(0.08f, 0.94f) ?: clip.positionY,
                    rotation = rotation?.coerceIn(-180f, 180f) ?: clip.rotation,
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
