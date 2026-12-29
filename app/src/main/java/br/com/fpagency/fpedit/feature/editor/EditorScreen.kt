package br.com.fpagency.fpedit.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicLoading
import br.com.fpagency.fpedit.core.morphic.components.MorphicSnackbarHost
import br.com.fpagency.fpedit.core.morphic.context.MorphicContentType
import br.com.fpagency.fpedit.core.morphic.context.MorphicEditingState
import br.com.fpagency.fpedit.core.morphic.context.MorphicScreenKind
import br.com.fpagency.fpedit.core.morphic.context.ProvideMorphicContext
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AudioEnhancementSettings
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.BeatMarkerHelper
import br.com.fpagency.fpedit.domain.model.CameraTrackingTargetType
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.KeyframeEasing
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.KeyframeTransform
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.clipKeyframes
import br.com.fpagency.fpedit.domain.model.effectiveBackground
import br.com.fpagency.fpedit.domain.model.supportsKeyframes
import br.com.fpagency.fpedit.domain.timeline.durationUs
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import br.com.fpagency.fpedit.feature.editor.components.AdjustCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.AdjustInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.AspectRatioInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.AudioCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.AudioFadeControlPanel
import br.com.fpagency.fpedit.feature.editor.components.AudioSfxInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.AutoCaptionsSetupSheet
import br.com.fpagency.fpedit.feature.editor.components.AutoReframePanel
import br.com.fpagency.fpedit.feature.editor.components.BackgroundBlurInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.BackgroundCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.BackgroundColorInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.BackgroundImageInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.BackgroundRemovalPanel
import br.com.fpagency.fpedit.feature.editor.components.BeatsControlPanel
import br.com.fpagency.fpedit.feature.editor.components.CameraTrackingPanel
import br.com.fpagency.fpedit.feature.editor.components.CapCutProcessingOverlay
import br.com.fpagency.fpedit.feature.editor.components.ClipAnimationPanel
import br.com.fpagency.fpedit.feature.editor.components.ContextualToolsRow
import br.com.fpagency.fpedit.feature.editor.components.EditorBottomBar
import br.com.fpagency.fpedit.feature.editor.components.EditorBottomTab
import br.com.fpagency.fpedit.feature.editor.components.EditorPlayControlBar
import br.com.fpagency.fpedit.feature.editor.components.EditorTopBar
import br.com.fpagency.fpedit.feature.editor.components.CapCutProAssetDialog
import br.com.fpagency.fpedit.feature.editor.components.EditorVideoPreview
import br.com.fpagency.fpedit.feature.editor.components.EffectsCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.ExitEditorDialog
import br.com.fpagency.fpedit.feature.editor.components.ExportQualityPopover
import br.com.fpagency.fpedit.feature.editor.components.FiltersInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.InteractiveTimeline
import br.com.fpagency.fpedit.feature.editor.components.KeyframeInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.LayerAdjustInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.LayerCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.LinkClipsInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.MaskControlPanel
import br.com.fpagency.fpedit.feature.editor.components.NoiseReductionPanel
import br.com.fpagency.fpedit.feature.editor.components.OpacityControlBar
import br.com.fpagency.fpedit.feature.editor.components.SpeedControlBar
import br.com.fpagency.fpedit.feature.editor.components.StabilizationPanel
import br.com.fpagency.fpedit.feature.editor.components.StickersInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.SubtitleBatchEditSheet
import br.com.fpagency.fpedit.feature.editor.components.SubtitleInlineEditorPanel
import br.com.fpagency.fpedit.feature.editor.components.SubtitleStyleInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.SubtitlesCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.SubtitlesStripInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.TextCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.TextInlineEditorPanel
import br.com.fpagency.fpedit.feature.editor.components.TransitionsInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.VideoCropScreen
import br.com.fpagency.fpedit.feature.editor.components.VideoEffectsInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.VoiceIsolationPanel
import br.com.fpagency.fpedit.feature.editor.components.VolumeControlBar
import kotlin.math.abs

/**
 * Tela principal do Editor de Vídeo do FPedit com experiência inspirada no CapCut:
 * TopBar com X, Undo/Redo, Qualidade suspensa e Exportar em ciano;
 * Preview limpo + PlayControlBar dedicada (Play central, contador, proporção, tela cheia);
 * Timeline full-width com pinça para zoom, playhead branco, [|] transições e "+ Adicionar áudio";
 * Dock unificado Nível 1 / Nível 2 com botão "<" e painéis inline ao vivo.
 */
@Composable
fun EditorScreen(
    onNavigateBack: () -> Unit,
    onNavigateToExport: (projectId: String) -> Unit,
    modifier: Modifier = Modifier,
    projectId: String? = null,
    initialTool: String? = null,
    onNavigateToSubscription: () -> Unit = {},
    viewModel: EditorViewModel = hiltViewModel(),
    cloudAssetsViewModel: EditorCloudAssetsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    LaunchedEffect(projectId) {
        if (!projectId.isNullOrEmpty()) {
            viewModel.loadProject(projectId)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudUiState by cloudAssetsViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    LaunchedEffect(cloudUiState.errorMessage) {
        val err = cloudUiState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            cloudAssetsViewModel.clearError()
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addMediaClips(uris.map { it.toString() })
        }
    }

    val overlayPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addOverlayMedia(uri.toString())
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addAudioClip(uri.toString(), category = "music")
        }
    }

    val replaceMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.replaceSelectedVideoClip(uri.toString())
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceoverRecording()
        }
    }

    var showAutoCaptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showBatchEditSubtitlesSheet by rememberSaveable { mutableStateOf(false) }
    var showSafeZones by rememberSaveable { mutableStateOf(false) }
    var appliedInitialTool by rememberSaveable(projectId, initialTool) { mutableStateOf(false) }

    val launchAutoCaptionsGeneration: (AutoCaptionConfig) -> Unit = { config ->
        viewModel.generateAutoSubtitles(config) { ok ->
            if (ok) showAutoCaptionsSheet = false
        }
    }

    // Estado de navegação Nível 1 / Nível 2 estilo CapCut
    var activeCategory by remember { mutableStateOf<EditorBottomTab?>(null) }
    var activeSubPanel by remember { mutableStateOf<String?>(null) }
    var keyframePanelInitialTab by remember { mutableIntStateOf(0) }
    var transitionTargetClipId by remember { mutableStateOf<String?>(null) }
    var cropTargetClipId by remember { mutableStateOf<String?>(null) }
    var bgApplyToAll by rememberSaveable { mutableStateOf(true) }
    var subtitleApplyToAll by rememberSaveable { mutableStateOf(true) }
    var adjustApplyToAll by rememberSaveable { mutableStateOf(false) }
    var adjustMode by rememberSaveable { mutableStateOf("custom") }
    var liveAdjustPreview by remember { mutableStateOf<Pair<String?, ImageAdjustments>?>(null) }
    LaunchedEffect(activeSubPanel, uiState.selectedClipId) {
        if (activeSubPanel != "adjust") {
            liveAdjustPreview = null
        }
    }
    LaunchedEffect(uiState.isLoading, initialTool, appliedInitialTool) {
        if (!uiState.isLoading && !appliedInitialTool && !initialTool.isNullOrBlank()) {
            appliedInitialTool = true
            when (initialTool.lowercase()) {
                "adjust" -> {
                    activeCategory = EditorBottomTab.ADJUST
                    adjustMode = "custom"
                    activeSubPanel = "adjust"
                }
                "captions", "subtitles" -> {
                    activeCategory = EditorBottomTab.SUBTITLES
                    showAutoCaptionsSheet = true
                }
                "effects", "fx" -> {
                    activeCategory = EditorBottomTab.EFFECTS
                    activeSubPanel = "video_fx"
                }
                "filters" -> {
                    activeCategory = EditorBottomTab.EFFECTS
                    activeSubPanel = "filters"
                }
                "stickers" -> {
                    activeCategory = EditorBottomTab.STICKERS
                    activeSubPanel = "stickers"
                }
                "audio" -> {
                    activeCategory = EditorBottomTab.AUDIO
                }
                "text" -> {
                    activeCategory = EditorBottomTab.TEXT
                    activeSubPanel = "text_add"
                }
                "ratio" -> {
                    activeCategory = null
                    activeSubPanel = "ratio"
                }
            }
        }
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showQualityPopover by remember { mutableStateOf(false) }

    val handleExitRequest = {
        viewModel.pausePlayback()
        showExitDialog = true
    }

    BackHandler(enabled = cropTargetClipId == null) {
        when {
            isFullscreen -> isFullscreen = false
            activeSubPanel != null -> activeSubPanel = null
            activeCategory != null -> {
                activeCategory = null
                viewModel.selectClip(null, null)
            }
            uiState.selectedClipId != null -> viewModel.selectClip(null, null)
            else -> handleExitRequest()
        }
    }

    if (showExitDialog) {
        ExitEditorDialog(
            onSaveDraft = {
                showExitDialog = false
                viewModel.saveDraftAndExit(onNavigateBack)
            },
            onDiscardChanges = {
                showExitDialog = false
                viewModel.discardChangesAndExit(onNavigateBack)
            },
            onDismiss = { showExitDialog = false }
        )
    }

    val exportSettings = uiState.project?.exportSettings
    val resolutionText = remember(exportSettings?.resolution, exportSettings?.frameRate) {
        val res = exportSettings?.resolution?.uppercase() ?: "1080P"
        val fps = exportSettings?.frameRate ?: 30
        "$res ${fps}fps"
    }

    val aspectRatioLabel = remember(uiState.project?.aspectRatio) {
        val ratio = uiState.project?.aspectRatio ?: (16f / 9f)
        when {
            abs(ratio - (9f / 16f)) < 0.06f -> "9:16"
            abs(ratio - (3f / 4f)) < 0.06f -> "3:4"
            abs(ratio - 1f) < 0.06f -> "1:1"
            abs(ratio - (4f / 3f)) < 0.06f -> "4:3"
            else -> "16:9"
        }
    }

    if (showQualityPopover) {
        ExportQualityPopover(
            currentResolution = exportSettings?.resolution ?: "1080p",
            currentFrameRate = exportSettings?.frameRate ?: 30,
            durationUs = uiState.durationUs,
            onSelectQuality = { res, fps -> viewModel.updateExportQuality(res, fps) },
            onDismiss = { showQualityPopover = false }
        )
    }

    val selectedTrack = remember(uiState.project, uiState.selectedTrackId) {
        uiState.project?.tracks?.find { it.id == uiState.selectedTrackId }
    }
    val selectedClip = remember(selectedTrack, uiState.selectedClipId) {
        selectedTrack?.clips?.find { it.id == uiState.selectedClipId }
    }

    // Quando o usuário deseleciona tudo e está em EDIT, volta naturalmente para Nível 1
    val showClipLevel2 = activeCategory == EditorBottomTab.EDIT ||
        (activeCategory == null && selectedClip != null)

    val subtitleTrack = remember(uiState.project) {
        uiState.project?.tracks?.firstOrNull { it.type == TrackType.SUBTITLE }
    }
    val allSubtitles = remember(subtitleTrack) {
        subtitleTrack?.clips?.filterIsInstance<SubtitleClip>().orEmpty()
    }

    val activeOrSelectedVideo = remember(selectedClip, uiState.project, uiState.currentPositionUs, transitionTargetClipId) {
        val videoTrack = uiState.project?.tracks?.firstOrNull { it.type == TrackType.VIDEO }
        val clips = videoTrack?.clips?.filterIsInstance<VideoClip>().orEmpty()
        (transitionTargetClipId?.let { targetId -> clips.find { it.id == targetId } })
            ?: (selectedClip as? VideoClip)
            ?: clips.firstOrNull {
                uiState.currentPositionUs >= it.startPositionUs &&
                    uiState.currentPositionUs < it.startPositionUs + it.durationUs
            }
    }

    val keyframeTargetClip = remember(selectedClip, activeOrSelectedVideo) {
        when {
            selectedClip != null && selectedClip.supportsKeyframes -> selectedClip
            selectedClip == null -> activeOrSelectedVideo
            else -> null
        }
    }
    val isPlayheadInsideKeyframeClip = keyframeTargetClip != null &&
        uiState.currentPositionUs >= keyframeTargetClip.startPositionUs &&
        uiState.currentPositionUs <= keyframeTargetClip.endPositionUs
    val keyframeLocalTimeUs = if (keyframeTargetClip != null) {
        (uiState.currentPositionUs - keyframeTargetClip.startPositionUs)
            .coerceIn(0L, keyframeTargetClip.durationUs)
    } else {
        0L
    }
    val isOnExistingKeyframe = isPlayheadInsideKeyframeClip &&
        KeyframeInterpolator.findKeyframeNear(keyframeTargetClip.clipKeyframes, keyframeLocalTimeUs) != null
    val hasMultipleKeyframes = (keyframeTargetClip?.clipKeyframes?.size ?: 0) >= 2

    val bgImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.applyCanvasBackground(
                background = CanvasBackground(
                    type = CanvasBackgroundType.IMAGE,
                    imageUri = uri.toString()
                ),
                applyToAll = bgApplyToAll,
                targetClipId = activeOrSelectedVideo?.id
            )
        }
    }

    val cropTargetClip = remember(cropTargetClipId, uiState.project) {
        val id = cropTargetClipId ?: return@remember null
        uiState.project?.tracks
            ?.firstOrNull { it.type == TrackType.VIDEO }
            ?.clips
            ?.filterIsInstance<VideoClip>()
            ?.firstOrNull { it.id == id }
    }

    if (cropTargetClip != null) {
        VideoCropScreen(
            clip = cropTargetClip,
            mediaPlayerController = viewModel.mediaPlayerController,
            currentPositionUs = uiState.currentPositionUs,
            fallbackAspectRatio = uiState.project?.aspectRatio ?: (16f / 9f),
            onSeekToTimelineUs = { posUs -> viewModel.seekTo(posUs) },
            onCancel = { cropTargetClipId = null },
            onConfirm = { newCrop ->
                viewModel.updateVideoCrop(clipId = cropTargetClip.id, crop = newCrop)
                cropTargetClipId = null
            },
            modifier = modifier
        )
        return
    }

    val morphicEnabled = LocalMorphicEnabled.current
    val editorEditingState = when {
        uiState.isRecordingVoiceover || uiState.isProcessingClipTool -> MorphicEditingState.HeavyProcessing
        uiState.isPlaying -> MorphicEditingState.RealTimePlayback
        else -> MorphicEditingState.TimelineEditing
    }

    ProvideMorphicContext(
        screen = MorphicScreenKind.Editor,
        selectedTool = activeSubPanel ?: activeCategory?.name,
        editingState = editorEditingState,
        contentType = MorphicContentType.Video,
    ) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (morphicEnabled) Morphic.palette.canvas else Color(0xFF0A0B0E),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            if (morphicEnabled) {
                MorphicSnackbarHost(snackbarHostState)
            } else {
                SnackbarHost(snackbarHostState)
            }
        },
        topBar = {
            if (!isFullscreen) {
                EditorTopBar(
                    canUndo = uiState.canUndo,
                    canRedo = uiState.canRedo,
                    resolutionText = resolutionText,
                    onBackClick = handleExitRequest,
                    onResolutionClick = { showQualityPopover = !showQualityPopover },
                    onUndoClick = { viewModel.undo() },
                    onRedoClick = { viewModel.redo() },
                    onExportClick = {
                        viewModel.prepareForExport { projId ->
                            onNavigateToExport(projId)
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (!isFullscreen) {
                when {
                    activeCategory == EditorBottomTab.AUDIO -> {
                        AudioCategoryDock(
                            isRecording = uiState.isRecordingVoiceover,
                            recordingDurationMs = uiState.recordingDurationMs,
                            selectedAudioClip = selectedClip as? AudioClip,
                            activeSubPanel = activeSubPanel,
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                viewModel.selectClip(null, null)
                            },
                            onImportMusic = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            onToggleSfxPanel = {
                                activeSubPanel = if (activeSubPanel == "sfx") null else "sfx"
                            },
                            onToggleRecording = {
                                if (uiState.isRecordingVoiceover) {
                                    viewModel.stopVoiceoverRecordingAndAddClip()
                                    if (activeSubPanel == "sfx") activeSubPanel = null
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.startVoiceoverRecording()
                                        activeSubPanel = "sfx"
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            onOpenVolumePanel = {
                                activeSubPanel = if (activeSubPanel == "volume") null else "volume"
                            },
                            onToggleMuteAudio = { viewModel.toggleMuteSelectedClip() },
                            onOpenBeatsPanel = {
                                activeSubPanel = if (activeSubPanel == "beats") null else "beats"
                            },
                            onOpenNoiseReductionPanel = {
                                activeSubPanel = if (activeSubPanel == "noise_reduction") null else "noise_reduction"
                            },
                            onOpenVoiceIsolationPanel = {
                                activeSubPanel = if (activeSubPanel == "voice_isolation") null else "voice_isolation"
                            },
                            onOpenLinkPanel = {
                                activeSubPanel = if (activeSubPanel == "link") null else "link"
                            },
                            onOpenFadePanel = {
                                activeSubPanel = if (activeSubPanel == "audio_fade") null else "audio_fade"
                            },
                            onSmartDuckingClick = {
                                viewModel.applySmartAudioDucking()
                            },
                            onDeleteSelectedAudio = {
                                activeSubPanel = null
                                viewModel.removeSelectedClip()
                            }
                        )
                    }

                    activeCategory == EditorBottomTab.TEXT -> {
                        TextCategoryDock(
                            selectedText = selectedClip as? TextOverlay,
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                viewModel.selectClip(null, null)
                            },
                            onAddTextClick = {
                                activeSubPanel = "text_add"
                            },
                            onEditTextClick = {
                                activeSubPanel = "text_edit"
                            },
                            onAutoSubtitlesClick = {
                                activeCategory = EditorBottomTab.SUBTITLES
                                activeSubPanel = null
                                showAutoCaptionsSheet = true
                            },
                            onDeleteSelectedText = {
                                activeSubPanel = null
                                viewModel.removeSelectedClip()
                            },
                            onTogglePersistentText = {
                                val tId = selectedTrack?.id ?: return@TextCategoryDock
                                val cId = (selectedClip as? TextOverlay)?.id ?: return@TextCategoryDock
                                viewModel.togglePersistentTextOverlay(tId, cId)
                            },
                            onOpenStickersClick = {
                                activeCategory = EditorBottomTab.STICKERS
                                activeSubPanel = "stickers"
                            }
                        )
                    }

                    activeCategory == EditorBottomTab.STICKERS -> {
                        StickersInlinePanel(
                            onSelectSticker = { preset ->
                                viewModel.addViralSticker(preset)
                            },
                            cloudStickers = cloudUiState.stickers,
                            downloadingIds = cloudUiState.downloadingIds,
                            isSyncingCloud = cloudUiState.isSyncing,
                            onSelectCloudSticker = { asset ->
                                cloudAssetsViewModel.selectCloudAsset(asset) { ready ->
                                    viewModel.addCloudSticker(ready)
                                }
                            },
                            onRefreshCloud = cloudAssetsViewModel::refreshCatalog,
                            onClose = {
                                activeCategory = null
                                activeSubPanel = null
                            }
                        )
                    }

                    activeCategory == EditorBottomTab.EFFECTS -> {
                        EffectsCategoryDock(
                            activeSubPanel = activeSubPanel,
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                transitionTargetClipId = null
                                liveAdjustPreview = null
                            },
                            onOpenVideoFx = {
                                liveAdjustPreview = null
                                activeSubPanel = if (activeSubPanel == "video_fx") null else "video_fx"
                            },
                            onOpenFilters = {
                                liveAdjustPreview = null
                                activeSubPanel = if (activeSubPanel == "filters") null else "filters"
                            },
                            onOpenAdjust = {
                                liveAdjustPreview = null
                                activeSubPanel = if (activeSubPanel == "adjust") null else "adjust"
                            },
                            onOpenTransitions = {
                                liveAdjustPreview = null
                                activeSubPanel = if (activeSubPanel == "transitions") null else "transitions"
                            }
                        )
                    }

                    activeCategory == EditorBottomTab.ADJUST -> {
                        val currentAdj = activeOrSelectedVideo?.adjustments ?: ImageAdjustments()
                        AdjustCategoryDock(
                            activeMode = adjustMode,
                            hasModifications = !currentAdj.isDefault(),
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                liveAdjustPreview = null
                            },
                            onSelectMode = { nextMode ->
                                adjustMode = nextMode
                                activeSubPanel = "adjust"
                            },
                            onAutoEnhance = {
                                liveAdjustPreview = null
                                viewModel.applyAutoImageAdjustments(
                                    presetId = "auto",
                                    applyToAll = adjustApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                                activeSubPanel = "adjust"
                            },
                            onResetAll = {
                                liveAdjustPreview = null
                                viewModel.resetVideoAdjustments(
                                    param = null,
                                    applyToAll = adjustApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            }
                        )
                    }

                    activeCategory == EditorBottomTab.LAYER -> {
                        LayerCategoryDock(
                            selectedOverlay = selectedClip as? OverlayClip,
                            activeSubPanel = activeSubPanel,
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                viewModel.selectClip(null, null)
                            },
                            onAddOverlayMedia = {
                                overlayPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            onToggleAdjustPanel = {
                                activeSubPanel = if (activeSubPanel == "layer_adjust") null else "layer_adjust"
                            },
                            onOpenOpacityPanel = {
                                activeSubPanel = if (activeSubPanel == "opacity") null else "opacity"
                            },
                            onOpenMaskPanel = {
                                activeSubPanel = if (activeSubPanel == "mask") null else "mask"
                            },
                            onOpenBackgroundRemovalPanel = {
                                activeSubPanel = if (activeSubPanel == "bg_removal") null else "bg_removal"
                            },
                            onOpenLinkPanel = {
                                activeSubPanel = if (activeSubPanel == "link") null else "link"
                            },
                            onToggleMuteOverlay = { viewModel.toggleMuteSelectedClip() },
                            onDeleteSelectedOverlay = {
                                activeSubPanel = null
                                viewModel.removeSelectedClip()
                            }
                        )
                    }

                    activeCategory == EditorBottomTab.SUBTITLES -> {
                        SubtitlesCategoryDock(
                            selectedSubtitle = selectedClip as? SubtitleClip,
                            hasSubtitles = allSubtitles.isNotEmpty(),
                            isGenerating = uiState.isGeneratingSubtitles,
                            activeSubPanel = if (showBatchEditSubtitlesSheet) "subtitle_batch" else activeSubPanel,
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                viewModel.selectClip(null, null)
                            },
                            onOpenAutoCaptionsSheet = { showAutoCaptionsSheet = true },
                            onAddManualSubtitleClick = { activeSubPanel = "subtitle_add" },
                            onOpenSubtitleStyleClick = {
                                activeSubPanel = if (activeSubPanel == "subtitle_style") null else "subtitle_style"
                            },
                            onOpenSubtitleSizeClick = {
                                activeSubPanel = if (activeSubPanel == "subtitle_size") null else "subtitle_size"
                            },
                            onOpenBatchEditClick = { showBatchEditSubtitlesSheet = true },
                            onSplitSelectedSubtitle = { viewModel.splitCurrentClip() },
                            onDuplicateSelectedSubtitle = { viewModel.duplicateSelectedClip() },
                            onEditSubtitleClick = { activeSubPanel = "subtitle_edit" },
                            onDeleteSelectedSubtitle = {
                                activeSubPanel = null
                                viewModel.removeSelectedClip()
                            },
                            onRemoveFillerWordsClick = { viewModel.removeFillerWordsFromSubtitles() }
                        )
                    }

                    activeCategory == EditorBottomTab.BACKGROUND -> {
                        BackgroundCategoryDock(
                            activeSubPanel = activeSubPanel,
                            currentBackground = activeOrSelectedVideo.effectiveBackground(uiState.project),
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                viewModel.selectClip(null, null)
                            },
                            onOpenColor = {
                                activeSubPanel = if (activeSubPanel == "bg_color") null else "bg_color"
                            },
                            onOpenImage = {
                                activeSubPanel = if (activeSubPanel == "bg_image") null else "bg_image"
                            },
                            onOpenBlur = {
                                activeSubPanel = if (activeSubPanel == "bg_blur") null else "bg_blur"
                            },
                            onResetBackground = {
                                viewModel.applyCanvasBackground(
                                    background = CanvasBackground(),
                                    applyToAll = bgApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    reset = true
                                )
                            }
                        )
                    }

                    showClipLevel2 -> {
                        val isClipMuted = when (selectedClip) {
                            is VideoClip -> selectedClip.isMuted || selectedClip.volume == 0f
                            is AudioClip -> selectedClip.isMuted || selectedClip.volume == 0f
                            is OverlayClip -> selectedClip.isMuted || selectedClip.volume == 0f
                            else -> false
                        }
                        ContextualToolsRow(
                            selectedClip = selectedClip,
                            isMuted = isClipMuted,
                            activeControl = if (showBatchEditSubtitlesSheet) "subtitle_batch" else activeSubPanel,
                            onBackClick = {
                                activeCategory = null
                                activeSubPanel = null
                                transitionTargetClipId = null
                                viewModel.selectClip(null, null)
                            },
                            onSplitClick = { viewModel.splitCurrentClip() },
                            onDeleteClick = {
                                activeSubPanel = null
                                viewModel.removeSelectedClip()
                            },
                            onSpeedClick = {
                                activeSubPanel = if (activeSubPanel == "speed") null else "speed"
                            },
                            onVolumeClick = {
                                activeSubPanel = if (activeSubPanel == "volume") null else "volume"
                            },
                            onMuteClick = { viewModel.toggleMuteSelectedClip() },
                            onDuplicateClick = { viewModel.duplicateSelectedClip() },
                            onCropClick = {
                                val target = (selectedClip as? VideoClip) ?: activeOrSelectedVideo
                                if (target != null) {
                                    viewModel.pausePlayback()
                                    activeSubPanel = null
                                    liveAdjustPreview = null
                                    cropTargetClipId = target.id
                                }
                            },
                            onFiltersClick = {
                                liveAdjustPreview = null
                                activeSubPanel = if (activeSubPanel == "filters") null else "filters"
                            },
                            onAdjustClick = {
                                liveAdjustPreview = null
                                activeSubPanel = if (activeSubPanel == "adjust") null else "adjust"
                            },
                            onTransitionClick = {
                                liveAdjustPreview = null
                                transitionTargetClipId = (selectedClip as? VideoClip)?.id
                                activeSubPanel = if (activeSubPanel == "transitions") null else "transitions"
                            },
                            onKeyframeClick = {
                                liveAdjustPreview = null
                                keyframePanelInitialTab = 0
                                activeSubPanel = if (activeSubPanel == "keyframe") null else "keyframe"
                            },
                            onEditOverlayOrTextClick = {
                                when (selectedClip) {
                                    is TextOverlay -> activeSubPanel = "text_edit"
                                    is SubtitleClip -> activeSubPanel = "subtitle_edit"
                                    is OverlayClip -> {
                                        activeSubPanel = if (activeSubPanel == "layer_adjust") null else "layer_adjust"
                                    }
                                    else -> Unit
                                }
                            },
                            onTogglePersistentTextClick = {
                                val tId = selectedTrack?.id ?: return@ContextualToolsRow
                                val cId = (selectedClip as? TextOverlay)?.id ?: return@ContextualToolsRow
                                viewModel.togglePersistentTextOverlay(tId, cId)
                            },
                            onSubtitleStyleClick = {
                                activeSubPanel = if (activeSubPanel == "subtitle_style") null else "subtitle_style"
                            },
                            onSubtitleSizeClick = {
                                activeSubPanel = if (activeSubPanel == "subtitle_size") null else "subtitle_size"
                            },
                            onBatchEditSubtitlesClick = { showBatchEditSubtitlesSheet = true },
                            onRemoveFillerWordsClick = { viewModel.removeFillerWordsFromSubtitles() },
                            onFreezeClick = {
                                activeSubPanel = null
                                viewModel.freezeSelectedClipAtPlayhead()
                            },
                            onReverseClick = {
                                activeSubPanel = null
                                viewModel.toggleReverseSelectedClip()
                            },
                            onMaskClick = {
                                activeSubPanel = if (activeSubPanel == "mask") null else "mask"
                            },
                            onLinkClick = {
                                activeSubPanel = if (activeSubPanel == "link") null else "link"
                            },
                            onNoiseReductionClick = {
                                activeSubPanel = if (activeSubPanel == "noise_reduction") null else "noise_reduction"
                            },
                            onVoiceIsolationClick = {
                                activeSubPanel = if (activeSubPanel == "voice_isolation") null else "voice_isolation"
                            },
                            onCameraTrackingClick = {
                                activeSubPanel = if (activeSubPanel == "camera_tracking") null else "camera_tracking"
                            },
                            onStabilizationClick = {
                                activeSubPanel = if (activeSubPanel == "stabilization") null else "stabilization"
                            },
                            onAutoReframeClick = {
                                activeSubPanel = if (activeSubPanel == "auto_reframe") null else "auto_reframe"
                            },
                            onOpacityClick = {
                                activeSubPanel = if (activeSubPanel == "opacity") null else "opacity"
                            },
                            onBackgroundRemovalClick = {
                                activeSubPanel = if (activeSubPanel == "bg_removal") null else "bg_removal"
                            },
                            onBeatsClick = {
                                activeSubPanel = if (activeSubPanel == "beats") null else "beats"
                            },
                            onAnimationClick = {
                                activeSubPanel = if (activeSubPanel == "animation") null else "animation"
                            },
                            onExtractAudioClick = {
                                activeSubPanel = null
                                viewModel.extractAudioFromSelectedVideo()
                            },
                            onVideoFxClick = {
                                activeSubPanel = if (activeSubPanel == "video_fx") null else "video_fx"
                            },
                            onAudioFadeClick = {
                                activeSubPanel = if (activeSubPanel == "audio_fade") null else "audio_fade"
                            },
                            onReplaceClick = {
                                replaceMediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            onRotate90Click = {
                                viewModel.rotateSelectedClip90()
                            },
                            onMirrorClick = {
                                viewModel.toggleMirrorSelectedClip()
                            }
                        )
                    }

                    else -> {
                        EditorBottomBar(
                            selectedTab = if (activeSubPanel == "ratio") EditorBottomTab.RATIO else null,
                            onTabSelected = { tab ->
                                activeSubPanel = null
                                transitionTargetClipId = null
                                when (tab) {
                                    EditorBottomTab.EDIT -> {
                                        activeCategory = EditorBottomTab.EDIT
                                        if (selectedClip == null) {
                                            val livePos = viewModel.playbackPositionUs.value
                                            val videoTrack = uiState.project?.tracks?.firstOrNull { it.type == TrackType.VIDEO }
                                            val underPlayhead = videoTrack?.clips?.firstOrNull {
                                                val dur = (it as? VideoClip)?.durationUs ?: 0L
                                                livePos >= it.startPositionUs &&
                                                    livePos < it.startPositionUs + dur
                                            } ?: videoTrack?.clips?.firstOrNull()
                                            if (videoTrack != null && underPlayhead != null) {
                                                viewModel.selectClip(videoTrack.id, underPlayhead.id)
                                            }
                                        }
                                    }
                                    EditorBottomTab.STICKERS -> {
                                        activeCategory = EditorBottomTab.STICKERS
                                        activeSubPanel = "stickers"
                                    }
                                    EditorBottomTab.EFFECTS -> {
                                        activeCategory = EditorBottomTab.EFFECTS
                                        activeSubPanel = "video_fx"
                                    }
                                    EditorBottomTab.ADJUST -> {
                                        activeCategory = EditorBottomTab.ADJUST
                                        adjustMode = "custom"
                                        activeSubPanel = "adjust"
                                    }
                                    EditorBottomTab.RATIO -> {
                                        activeCategory = null
                                        activeSubPanel = "ratio"
                                    }
                                    EditorBottomTab.BACKGROUND -> {
                                        activeCategory = EditorBottomTab.BACKGROUND
                                        activeSubPanel = when (activeOrSelectedVideo.effectiveBackground(uiState.project).type) {
                                            CanvasBackgroundType.IMAGE -> "bg_image"
                                            CanvasBackgroundType.BLUR -> "bg_blur"
                                            else -> "bg_color"
                                        }
                                    }
                                    EditorBottomTab.SUBTITLES -> {
                                        activeCategory = EditorBottomTab.SUBTITLES
                                        if (allSubtitles.isEmpty()) {
                                            showAutoCaptionsSheet = true
                                        }
                                    }
                                    else -> activeCategory = tab
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                if (morphicEnabled) {
                    MorphicLoading(diameter = 36.dp)
                } else {
                    CircularProgressIndicator(color = Color(0xFF00D8F5))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .background(Color(0xFF0A0B0E))
            ) {
                // 1. Preview limpo estilo CapCut
                val maskForPreview: ClipMask? = when (selectedClip) {
                    is VideoClip -> selectedClip.mask
                    is OverlayClip -> selectedClip.mask
                    else -> activeOrSelectedVideo?.mask
                }
                val trackingVideo = (selectedClip as? VideoClip) ?: activeOrSelectedVideo
                val isTrackingPointMode = activeSubPanel == "camera_tracking" &&
                    trackingVideo?.cameraTracking?.targetType == CameraTrackingTargetType.POINT
                val trackingAnchor = trackingVideo?.cameraTracking?.let { it.anchorX to it.anchorY } ?: (0.5f to 0.5f)

                EditorVideoPreview(
                    mediaPlayerController = viewModel.mediaPlayerController,
                    project = uiState.project,
                    isPlaying = uiState.isPlaying,
                    currentPositionUs = uiState.currentPositionUs,
                    durationUs = uiState.durationUs,
                    selectedClipId = uiState.selectedClipId,
                    playbackPositionUs = viewModel.playbackPositionUs,
                    isFullscreen = isFullscreen,
                    isBackgroundEditing = activeCategory == EditorBottomTab.BACKGROUND,
                    isKeyframeEditing = activeSubPanel == "keyframe",
                    isMaskEditing = activeSubPanel == "mask",
                    maskTargetClip = maskForPreview,
                    isCameraTrackingPointMode = isTrackingPointMode,
                    cameraTrackingAnchor = trackingAnchor,
                    liveAdjustmentsOverride = liveAdjustPreview,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                    onUpdateMask = { updatedMask -> viewModel.updateSelectedClipMask(updatedMask) },
                    onUpdateCameraTrackingAnchor = { ax, ay ->
                        val baseCfg = trackingVideo?.cameraTracking ?: return@EditorVideoPreview
                        viewModel.updateCameraTrackingConfig(baseCfg.copy(anchorX = ax, anchorY = ay))
                    },
                    onSelectClip = { trackId, clipId ->
                        viewModel.selectClip(trackId, clipId)
                        if (trackId != null && clipId != null) {
                            val isSubtitleTrack = trackId == subtitleTrack?.id
                            activeCategory = null
                            if (!isSubtitleTrack || (activeSubPanel != "subtitle_style" && activeSubPanel != "subtitle_size")) {
                                activeSubPanel = null
                            }
                        }
                    },
                    onMoveTextOverlay = { trackId, clipId, x, y ->
                        viewModel.moveTextOverlay(trackId, clipId, x, y)
                    },
                    onTransformTextOverlay = { trackId, clipId, x, y, scale, rotation ->
                        viewModel.moveTextOverlay(
                            trackId = trackId,
                            clipId = clipId,
                            posX = x,
                            posY = y,
                            scale = scale,
                            rotation = rotation
                        )
                    },
                    onResizeTextOverlay = { trackId, clipId, fontSize ->
                        viewModel.updateTextOverlay(trackId, clipId, fontSize = fontSize)
                    },
                    onDeleteTextOverlay = { trackId, clipId ->
                        if (uiState.selectedClipId == clipId) {
                            activeSubPanel = null
                        }
                        viewModel.removeClip(trackId, clipId)
                    },
                    onDeleteClip = { trackId, clipId ->
                        if (uiState.selectedClipId == clipId) {
                            activeSubPanel = null
                        }
                        viewModel.removeClip(trackId, clipId)
                    },
                    onMoveOverlayClip = { trackId, clipId, x, y ->
                        viewModel.updateOverlayClip(trackId, clipId, posX = x, posY = y)
                    },
                    onResizeOverlayClip = { trackId, clipId, scale ->
                        viewModel.updateOverlayClip(trackId, clipId, scale = scale)
                    },
                    onRotateOverlayClip = { trackId, clipId, rotation ->
                        viewModel.updateOverlayClip(trackId, clipId, rotation = rotation)
                    },
                    onTransformOverlayClip = { trackId, clipId, x, y, scale, rotation ->
                        viewModel.updateOverlayClip(
                            trackId = trackId,
                            clipId = clipId,
                            posX = x,
                            posY = y,
                            scale = scale,
                            rotation = rotation
                        )
                    },
                    onOpenTextEditor = { trackId, clipId ->
                        viewModel.selectClip(trackId, clipId)
                        activeCategory = EditorBottomTab.TEXT
                        activeSubPanel = "text_edit"
                    },
                    onTransformSubtitle = { trackId, clipId, fontSize, positionY, rotation ->
                        if (uiState.selectedClipId != clipId) {
                            viewModel.selectClip(trackId, clipId)
                        }
                        viewModel.updateSubtitleStyle(
                            targetClipId = clipId,
                            applyToAll = subtitleApplyToAll,
                            fontSize = fontSize,
                            positionY = positionY,
                            rotation = rotation
                        )
                    },
                    onOpenSubtitleEditor = { trackId, clipId ->
                        viewModel.selectClip(trackId, clipId)
                        activeCategory = null
                        activeSubPanel = "subtitle_edit"
                    },
                    onTransformMainVideo = { clipId, scale, x, y, rotation ->
                        viewModel.updateVideoCanvasTransform(
                            clipId = clipId,
                            scale = scale,
                            offsetX = x,
                            offsetY = y,
                            rotation = rotation
                        )
                    },
                    showSafeZones = showSafeZones,
                    modifier = if (isFullscreen) Modifier.weight(1f) else Modifier.weight(0.46f)
                )

                if (!isFullscreen) {
                    // 2. Barra de Reprodução Dedicada (Contador, Proporção, Play/Pause Central, Keyframe, Safe Zones, Tela Cheia)
                    EditorPlayControlBar(
                        isPlaying = uiState.isPlaying,
                        currentPositionUs = uiState.currentPositionUs,
                        durationUs = uiState.durationUs,
                        aspectRatioLabel = aspectRatioLabel,
                        isFullscreen = isFullscreen,
                        playbackPositionUs = viewModel.playbackPositionUs,
                        keyframeTargetClip = keyframeTargetClip,
                        showKeyframeControls = isPlayheadInsideKeyframeClip,
                        isOnKeyframe = isOnExistingKeyframe,
                        hasMultipleKeyframes = hasMultipleKeyframes,
                        isKeyframePanelOpen = activeSubPanel == "keyframe",
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onOpenAspectRatio = {
                            activeSubPanel = if (activeSubPanel == "ratio") null else "ratio"
                        },
                        onToggleKeyframe = { viewModel.toggleKeyframeAtPlayhead() },
                        onOpenKeyframeGraph = {
                            keyframePanelInitialTab = 1
                            activeSubPanel = if (activeSubPanel == "keyframe") null else "keyframe"
                        },
                        onToggleFullscreen = { isFullscreen = true },
                        showSafeZones = showSafeZones,
                        onToggleSafeZones = { showSafeZones = !showSafeZones }
                    )

                    // 3. Timeline Full-Width estilo CapCut (com pinça, playhead branco, [|], diamantes de keyframe, + Adicionar áudio)
                    InteractiveTimeline(
                        project = uiState.project,
                        currentPositionUs = uiState.currentPositionUs,
                        durationUs = uiState.durationUs,
                        selectedClipId = uiState.selectedClipId,
                        zoomLevel = uiState.zoomLevel,
                        thumbnailRepository = viewModel.thumbnailRepository,
                        playbackPositionUs = viewModel.playbackPositionUs,
                        onSeek = { positionUs -> viewModel.seekTo(positionUs) },
                        onScrubStart = {
                            viewModel.pausePlayback()
                            viewModel.setScrubbing(true)
                        },
                        onScrubEnd = {
                            viewModel.setScrubbing(false)
                        },
                        onSelectClip = { trackId, clipId ->
                            viewModel.selectClip(trackId, clipId)
                            if (trackId == null && clipId == null) {
                                activeSubPanel = null
                                transitionTargetClipId = null
                                if (activeCategory == EditorBottomTab.EDIT) {
                                    activeCategory = null
                                }
                            } else {
                                val clickedTrack = uiState.project?.tracks?.find { it.id == trackId }
                                if (clickedTrack?.type == TrackType.VIDEO && activeCategory != EditorBottomTab.BACKGROUND) {
                                    activeCategory = EditorBottomTab.EDIT
                                }
                            }
                        },
                        onMoveClip = { trackId, clipId, newStartUs ->
                            viewModel.moveClip(trackId, clipId, newStartUs)
                        },
                        onTrimClip = { trackId, clipId, s, e ->
                            viewModel.trimClip(trackId, clipId, s, e)
                        },
                        onAddMedia = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onZoomChange = { newZoom -> viewModel.setZoomLevel(newZoom) },
                        onTransitionBadgeClick = { trackId, clipId ->
                            viewModel.selectClip(trackId, clipId)
                            transitionTargetClipId = clipId
                            activeCategory = EditorBottomTab.EFFECTS
                            activeSubPanel = "transitions"
                        },
                        onKeyframeClick = { trackId, clipId, timeOffsetUs ->
                            viewModel.seekToKeyframe(trackId, clipId, timeOffsetUs)
                        },
                        onToggleMainVideoMute = { viewModel.toggleMainVideoTrackMute() },
                        onQuickAddAudio = {
                            activeCategory = EditorBottomTab.AUDIO
                            activeSubPanel = "sfx"
                        },
                        modifier = Modifier.weight(0.54f)
                    )

                    // 4. Painéis Inline estilo CapCut (sobrepõem abaixo mantendo o Preview visível!)
                    AnimatedVisibility(visible = activeSubPanel == "keyframe" && keyframeTargetClip != null) {
                        val target = keyframeTargetClip
                        if (target != null) {
                            val livePanelPosUs by viewModel.playbackPositionUs.collectAsStateWithLifecycle()
                            val livePanelLocalUs = (livePanelPosUs - target.startPositionUs).coerceIn(0L, target.durationUs)
                            val livePanelIsInside = livePanelPosUs >= target.startPositionUs && livePanelPosUs <= target.endPositionUs
                            val livePanelOnKf = livePanelIsInside &&
                                KeyframeInterpolator.findKeyframeNear(target.clipKeyframes, livePanelLocalUs) != null
                            val clipLabel = when (target) {
                                is VideoClip -> "Vídeo"
                                is OverlayClip -> "Camada"
                                is TextOverlay -> "Texto"
                                else -> "Clipe"
                            }
                            val evaluated = KeyframeInterpolator.evaluateClip(target, livePanelPosUs)
                                ?: KeyframeTransform(1f, 0.5f, 0.5f, 0f, 1f)
                            val prevKf = KeyframeInterpolator.findPreviousKeyframe(target, livePanelPosUs)
                            val nextKf = KeyframeInterpolator.findNextKeyframe(target, livePanelPosUs)
                            val activeSegmentEasing = KeyframeInterpolator
                                .findActiveSegmentSourceKeyframe(target.clipKeyframes, livePanelLocalUs)
                                ?.easing ?: KeyframeEasing.LINEAR
                            KeyframeInlinePanel(
                                clipLabel = clipLabel,
                                keyframes = target.clipKeyframes,
                                localTimeUs = livePanelLocalUs,
                                currentTransform = evaluated,
                                isOnKeyframe = livePanelOnKf,
                                hasPreviousKeyframe = prevKf != null,
                                hasNextKeyframe = nextKf != null,
                                activeSegmentEasing = activeSegmentEasing,
                                initialTab = keyframePanelInitialTab,
                                isOverlayScaleRange = target is OverlayClip,
                                onToggleKeyframe = { viewModel.toggleKeyframeAtPlayhead() },
                                onPreviousKeyframe = { viewModel.jumpToPreviousKeyframe() },
                                onNextKeyframe = { viewModel.jumpToNextKeyframe() },
                                onTransformChange = { scale, posX, posY, rot, opacity ->
                                    viewModel.updateKeyframeTransform(
                                        scale = scale,
                                        positionX = posX,
                                        positionY = posY,
                                        rotation = rot,
                                        opacity = opacity
                                    )
                                },
                                onResetTransform = {
                                    viewModel.updateKeyframeTransform(
                                        scale = if (target is OverlayClip) 0.35f else 1.0f,
                                        positionX = 0.5f,
                                        positionY = 0.5f,
                                        rotation = 0.0f,
                                        opacity = 1.0f
                                    )
                                },
                                onSelectEasing = { easing -> viewModel.setKeyframeEasing(easing) },
                                onClearAllKeyframes = { viewModel.clearAllKeyframes() },
                                onClose = { activeSubPanel = null }
                            )
                        }
                    }
                    AnimatedVisibility(visible = activeSubPanel == "speed" && selectedClip != null) {
                        val videoOrOverlay = selectedClip as? VideoClip
                        val audioClip = selectedClip as? AudioClip
                        val overlayClip = selectedClip as? OverlayClip
                        val speed = videoOrOverlay?.playbackSpeed
                            ?: audioClip?.playbackSpeed
                            ?: overlayClip?.playbackSpeed
                            ?: 1.0f
                        val sourceDur = when (selectedClip) {
                            is VideoClip -> selectedClip.sourceEndUs - selectedClip.sourceStartUs
                            is AudioClip -> selectedClip.sourceEndUs - selectedClip.sourceStartUs
                            is OverlayClip -> selectedClip.sourceEndUs - selectedClip.sourceStartUs
                            else -> 1_000_000L
                        }
                        SpeedControlBar(
                            currentSpeed = speed,
                            sourceDurationUs = sourceDur,
                            onSpeedChanged = { viewModel.setSelectedClipSpeed(it) },
                            onClose = { activeSubPanel = null },
                            showCurveTab = selectedClip is VideoClip && !selectedClip.isImage,
                            onApplySpeedCurvePreset = { preset ->
                                viewModel.applySpeedCurvePreset(preset)
                                activeSubPanel = null
                            }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "animation" && (selectedClip is VideoClip || selectedClip is OverlayClip)) {
                        val currentAnim = when (selectedClip) {
                            is VideoClip -> selectedClip.animation
                            is OverlayClip -> selectedClip.animation
                            else -> br.com.fpagency.fpedit.domain.model.ClipAnimationConfig()
                        }
                        ClipAnimationPanel(
                            currentConfig = currentAnim,
                            clipDurationUs = selectedClip?.durationUs ?: 1_000_000L,
                            onUpdateConfig = { viewModel.updateSelectedClipAnimation(it) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "video_fx") {
                        VideoEffectsInlinePanel(
                            activeEffects = activeOrSelectedVideo?.effects.orEmpty(),
                            onToggleEffect = { effectId, applyToAll ->
                                viewModel.toggleVideoEffect(effectId, applyToAll)
                            },
                            onClearEffects = { applyToAll ->
                                viewModel.clearVideoEffects(applyToAll)
                            },
                            cloudEffects = cloudUiState.effects,
                            downloadingIds = cloudUiState.downloadingIds,
                            isSyncingCloud = cloudUiState.isSyncing,
                            onSelectCloudEffect = { asset, applyToAll ->
                                cloudAssetsViewModel.selectCloudAsset(asset) { ready ->
                                    viewModel.toggleVideoEffect(ready.id, applyToAll)
                                }
                            },
                            onRefreshCloud = cloudAssetsViewModel::refreshCatalog,
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "audio_fade" && selectedClip is AudioClip) {
                        val audioSel = selectedClip as? AudioClip
                        val hasMusicClips = uiState.project?.tracks
                            ?.firstOrNull { it.type == TrackType.AUDIO }
                            ?.clips?.filterIsInstance<AudioClip>()
                            ?.any { it.category == "music" } == true
                        if (audioSel != null) {
                            AudioFadeControlPanel(
                                fadeInUs = audioSel.fadeInUs,
                                fadeOutUs = audioSel.fadeOutUs,
                                clipDurationUs = audioSel.durationUs,
                                hasMusicClips = hasMusicClips,
                                onFadesChanged = { fadeIn, fadeOut ->
                                    viewModel.updateSelectedAudioFades(fadeIn, fadeOut)
                                },
                                onSmartDuckingClick = { viewModel.applySmartAudioDucking() },
                                onClose = { activeSubPanel = null }
                            )
                        }
                    }

                    AnimatedVisibility(visible = activeSubPanel == "volume" && selectedClip != null) {
                        val (vol, muted) = when (selectedClip) {
                            is VideoClip -> selectedClip.volume to selectedClip.isMuted
                            is AudioClip -> selectedClip.volume to selectedClip.isMuted
                            is OverlayClip -> selectedClip.volume to selectedClip.isMuted
                            else -> 1.0f to false
                        }
                        VolumeControlBar(
                            currentVolume = vol,
                            isMuted = muted,
                            onVolumeChanged = { viewModel.setSelectedClipVolume(it) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "opacity" && selectedClip != null) {
                        val currentOpacity = when (selectedClip) {
                            is VideoClip -> selectedClip.opacity
                            is OverlayClip -> selectedClip.opacity
                            is TextOverlay -> selectedClip.opacity
                            else -> 1.0f
                        }
                        OpacityControlBar(
                            currentOpacity = currentOpacity,
                            onOpacityChanged = { viewModel.setSelectedClipOpacity(it) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "mask" && (selectedClip is VideoClip || selectedClip is OverlayClip)) {
                        val currentMask = when (selectedClip) {
                            is VideoClip -> selectedClip.mask
                            is OverlayClip -> selectedClip.mask
                            else -> ClipMask()
                        }
                        MaskControlPanel(
                            currentMask = currentMask,
                            onMaskChanged = { viewModel.updateSelectedClipMask(it) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "bg_removal" && (selectedClip is VideoClip || selectedClip is OverlayClip)) {
                        val currentBgRem = when (selectedClip) {
                            is VideoClip -> selectedClip.backgroundRemoval
                            is OverlayClip -> selectedClip.backgroundRemoval
                            else -> br.com.fpagency.fpedit.domain.model.BackgroundRemovalConfig()
                        }
                        BackgroundRemovalPanel(
                            currentConfig = currentBgRem,
                            onApplyAutoCutout = { inv, feather ->
                                viewModel.applyAutoBackgroundCutout(invert = inv, edgeFeather = feather)
                            },
                            onUpdateChromaKey = { cfg -> viewModel.updateChromaKeyConfig(cfg) },
                            onResetBackgroundRemoval = { viewModel.resetBackgroundRemoval() },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeSubPanel == "noise_reduction" &&
                            (selectedClip is VideoClip || selectedClip is AudioClip || (selectedClip is OverlayClip && !selectedClip.isImage))
                    ) {
                        val enh = when (selectedClip) {
                            is VideoClip -> selectedClip.audioEnhancement
                            is AudioClip -> selectedClip.audioEnhancement
                            is OverlayClip -> selectedClip.audioEnhancement
                            else -> AudioEnhancementSettings()
                        }
                        NoiseReductionPanel(
                            settings = enh,
                            onUpdate = { viewModel.updateSelectedClipAudioEnhancement(it) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeSubPanel == "voice_isolation" &&
                            (selectedClip is VideoClip || selectedClip is AudioClip || (selectedClip is OverlayClip && !selectedClip.isImage))
                    ) {
                        val enh = when (selectedClip) {
                            is VideoClip -> selectedClip.audioEnhancement
                            is AudioClip -> selectedClip.audioEnhancement
                            is OverlayClip -> selectedClip.audioEnhancement
                            else -> AudioEnhancementSettings()
                        }
                        VoiceIsolationPanel(
                            settings = enh,
                            onUpdate = { viewModel.updateSelectedClipAudioEnhancement(it) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "stabilization" && selectedClip is VideoClip && !selectedClip.isImage) {
                        val vClip = selectedClip as? VideoClip
                        if (vClip != null) {
                            StabilizationPanel(
                                currentStabilization = vClip.stabilization,
                                onSelectLevel = { level -> viewModel.applyStabilizationToSelectedClip(level) },
                                onClose = { activeSubPanel = null }
                            )
                        }
                    }

                    AnimatedVisibility(visible = activeSubPanel == "camera_tracking" && selectedClip is VideoClip) {
                        val vClip = selectedClip as? VideoClip
                        if (vClip != null) {
                            CameraTrackingPanel(
                                config = vClip.cameraTracking,
                                onConfigChange = { cfg -> viewModel.updateCameraTrackingConfig(cfg) },
                                onStartTracking = { cfg -> viewModel.startCameraTracking(cfg) },
                                onClearTracking = { viewModel.clearCameraTracking() },
                                onClose = { activeSubPanel = null }
                            )
                        }
                    }

                    AnimatedVisibility(visible = activeSubPanel == "auto_reframe" && selectedClip is VideoClip) {
                        AutoReframePanel(
                            currentAspectRatio = uiState.project?.aspectRatio ?: (16f / 9f),
                            onApplyAutoReframe = { preset, spd, blurBg ->
                                viewModel.applyAutoReframeInEditor(preset, spd, blurBg)
                            },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "beats" && (selectedClip is VideoClip || selectedClip is AudioClip)) {
                        val beats = when (selectedClip) {
                            is VideoClip -> selectedClip.beatMarkers
                            is AudioClip -> selectedClip.beatMarkers
                            else -> emptyList()
                        }
                        val clipStartUs = selectedClip?.startPositionUs ?: 0L
                        val livePosUs by viewModel.playbackPositionUs.collectAsStateWithLifecycle()
                        val localUs = (livePosUs - clipStartUs).coerceAtLeast(0L)
                        val nearBeat = BeatMarkerHelper.hasBeatNear(beats, localUs) != null
                        BeatsControlPanel(
                            beats = beats,
                            isNearBeatAtPlayhead = nearBeat,
                            onGenerateAutoBeats = { mode -> viewModel.generateBeatsForSelectedClip(mode) },
                            onToggleBeatAtPlayhead = { viewModel.toggleBeatAtPlayhead() },
                            onPreviousBeat = { viewModel.jumpToPreviousBeat() },
                            onNextBeat = { viewModel.jumpToNextBeat() },
                            onClearAllBeats = { viewModel.clearAllBeats() },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "link" && selectedClip != null) {
                        val selClip = selectedClip
                        val selTrackId = selectedTrack?.id
                        if (selClip != null && selTrackId != null) {
                            val candidates = remember(uiState.project, selClip.id) {
                                uiState.project?.tracks
                                    ?.filter { it.id != selTrackId }
                                    ?.flatMap { t -> t.clips.map { c -> t.type to c } }
                                    .orEmpty()
                            }
                            LinkClipsInlinePanel(
                                selectedClip = selClip,
                                candidateEntries = candidates,
                                onToggleLinkWith = { partner -> viewModel.toggleLinkWithClip(partner.id) },
                                onAutoLinkOverlapping = { viewModel.autoLinkOverlappingClips() },
                                onUnlinkAll = { viewModel.unlinkSelectedClipGroup() },
                                onClose = { activeSubPanel = null }
                            )
                        }
                    }

                    AnimatedVisibility(visible = activeSubPanel == "ratio") {
                        AspectRatioInlinePanel(
                            currentRatioLabel = aspectRatioLabel,
                            onSelectRatio = { ratio -> viewModel.setAspectRatio(ratio) },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeCategory == EditorBottomTab.BACKGROUND && activeSubPanel == "bg_color") {
                        BackgroundColorInlinePanel(
                            currentBackground = activeOrSelectedVideo.effectiveBackground(uiState.project),
                            canvasScale = activeOrSelectedVideo?.canvasScale ?: 1.0f,
                            applyToAll = bgApplyToAll,
                            onToggleApplyToAll = { bgApplyToAll = !bgApplyToAll },
                            onSelectBackground = { bg ->
                                viewModel.applyCanvasBackground(
                                    background = bg,
                                    applyToAll = bgApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onScaleChange = { newScale ->
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    scale = newScale
                                )
                            },
                            onResetTransform = {
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    reset = true
                                )
                            },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeCategory == EditorBottomTab.BACKGROUND && activeSubPanel == "bg_image") {
                        BackgroundImageInlinePanel(
                            currentBackground = activeOrSelectedVideo.effectiveBackground(uiState.project),
                            canvasScale = activeOrSelectedVideo?.canvasScale ?: 1.0f,
                            applyToAll = bgApplyToAll,
                            onToggleApplyToAll = { bgApplyToAll = !bgApplyToAll },
                            onSelectBackground = { bg ->
                                viewModel.applyCanvasBackground(
                                    background = bg,
                                    applyToAll = bgApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onPickGalleryImage = {
                                bgImagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onScaleChange = { newScale ->
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    scale = newScale
                                )
                            },
                            onResetTransform = {
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    reset = true
                                )
                            },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeCategory == EditorBottomTab.BACKGROUND && activeSubPanel == "bg_blur") {
                        BackgroundBlurInlinePanel(
                            currentBackground = activeOrSelectedVideo.effectiveBackground(uiState.project),
                            canvasScale = activeOrSelectedVideo?.canvasScale ?: 1.0f,
                            applyToAll = bgApplyToAll,
                            onToggleApplyToAll = { bgApplyToAll = !bgApplyToAll },
                            onSelectBackground = { bg ->
                                viewModel.applyCanvasBackground(
                                    background = bg,
                                    applyToAll = bgApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onScaleChange = { newScale ->
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    scale = newScale
                                )
                            },
                            onResetTransform = {
                                viewModel.updateVideoCanvasTransform(
                                    clipId = activeOrSelectedVideo?.id,
                                    reset = true
                                )
                            },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "sfx" || uiState.isRecordingVoiceover) {
                        AudioSfxInlinePanel(
                            sfxCatalog = viewModel.builtInSfxCatalog,
                            isRecording = uiState.isRecordingVoiceover,
                            recordingDurationMs = uiState.recordingDurationMs,
                            onAddSfx = { sfx -> viewModel.addBuiltInSfx(sfx) },
                            onStopRecording = {
                                viewModel.stopVoiceoverRecordingAndAddClip()
                                activeSubPanel = null
                            },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeSubPanel == "text_add" ||
                            (activeSubPanel == "text_edit" && selectedClip is TextOverlay)
                    ) {
                        val editingTarget = if (activeSubPanel == "text_edit") selectedClip as? TextOverlay else null
                        val videoSpanUs = uiState.project?.tracks
                            ?.filter { it.type == TrackType.VIDEO }
                            ?.flatMap { it.clips.filterIsInstance<VideoClip>() }
                            ?.maxOfOrNull { it.startPositionUs + it.durationUs }
                            ?.takeIf { it > 0L }
                            ?: uiState.durationUs
                        TextInlineEditorPanel(
                            initial = editingTarget,
                            videoDurationUs = videoSpanUs,
                            cloudTextStyles = cloudUiState.textStyles,
                            downloadingIds = cloudUiState.downloadingIds,
                            isSyncingCloud = cloudUiState.isSyncing,
                            onSelectCloudTextStyle = { asset, onReady ->
                                cloudAssetsViewModel.selectCloudAsset(asset, onReady)
                            },
                            onRefreshCloud = cloudAssetsViewModel::refreshCatalog,
                            onLiveUpdateStyled = { content, font, color, bg, stroke, shadow, size, dur, anim, isPersistent ->
                                val tId = selectedTrack?.id ?: return@TextInlineEditorPanel
                                val cId = editingTarget?.id ?: return@TextInlineEditorPanel
                                viewModel.updateTextOverlay(
                                    trackId = tId,
                                    clipId = cId,
                                    content = content,
                                    fontFamily = font,
                                    color = color,
                                    backgroundColor = bg,
                                    clearBackground = bg == null,
                                    fontSize = size,
                                    durationUs = dur,
                                    animation = anim,
                                    isPersistent = isPersistent,
                                    strokeColor = stroke,
                                    clearStroke = stroke == null,
                                    shadowColor = shadow,
                                    clearShadow = shadow == null
                                )
                            },
                            onConfirmStyled = { content, font, color, bg, stroke, shadow, size, dur, anim, isPersistent ->
                                if (editingTarget != null && selectedTrack != null) {
                                    viewModel.updateTextOverlay(
                                        trackId = selectedTrack.id,
                                        clipId = editingTarget.id,
                                        content = content,
                                        fontFamily = font,
                                        color = color,
                                        backgroundColor = bg,
                                        clearBackground = bg == null,
                                        fontSize = size,
                                        durationUs = dur,
                                        animation = anim,
                                        isPersistent = isPersistent,
                                        strokeColor = stroke,
                                        clearStroke = stroke == null,
                                        shadowColor = shadow,
                                        clearShadow = shadow == null
                                    )
                                } else {
                                    viewModel.addTextOverlay(
                                        content = content,
                                        fontFamily = font,
                                        color = color,
                                        backgroundColor = bg,
                                        fontSize = size,
                                        durationUs = dur,
                                        animation = anim,
                                        isPersistent = isPersistent,
                                        strokeColor = stroke,
                                        shadowColor = shadow
                                    )
                                }
                                activeSubPanel = null
                            },
                            onLiveUpdate = { content, font, color, bg, size, dur, anim, isPersistent ->
                                val tId = selectedTrack?.id ?: return@TextInlineEditorPanel
                                val cId = editingTarget?.id ?: return@TextInlineEditorPanel
                                viewModel.updateTextOverlay(
                                    trackId = tId,
                                    clipId = cId,
                                    content = content,
                                    fontFamily = font,
                                    color = color,
                                    backgroundColor = bg,
                                    clearBackground = bg == null,
                                    fontSize = size,
                                    durationUs = dur,
                                    animation = anim,
                                    isPersistent = isPersistent
                                )
                            },
                            onCancel = { activeSubPanel = null },
                            onConfirm = { content, font, color, bg, size, dur, anim, isPersistent ->
                                if (editingTarget != null && selectedTrack != null) {
                                    viewModel.updateTextOverlay(
                                        trackId = selectedTrack.id,
                                        clipId = editingTarget.id,
                                        content = content,
                                        fontFamily = font,
                                        color = color,
                                        backgroundColor = bg,
                                        clearBackground = bg == null,
                                        fontSize = size,
                                        durationUs = dur,
                                        animation = anim,
                                        isPersistent = isPersistent
                                    )
                                } else {
                                    viewModel.addTextOverlay(
                                        content = content,
                                        fontFamily = font,
                                        color = color,
                                        backgroundColor = bg,
                                        fontSize = size,
                                        durationUs = dur,
                                        animation = anim,
                                        isPersistent = isPersistent
                                    )
                                }
                                activeSubPanel = null
                            }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "filters") {
                        FiltersInlinePanel(
                            selectedVideoClip = activeOrSelectedVideo,
                            onApplyFilter = { filterId, applyAll ->
                                viewModel.applyFilterToClip(filterId, applyAll)
                            },
                            cloudFilters = cloudUiState.filters,
                            downloadingIds = cloudUiState.downloadingIds,
                            isSyncingCloud = cloudUiState.isSyncing,
                            onSelectCloudFilter = { asset, applyAll ->
                                cloudAssetsViewModel.selectCloudAsset(asset) { ready ->
                                    viewModel.applyFilterToClip(ready.id, applyAll)
                                }
                            },
                            onRefreshCloud = cloudAssetsViewModel::refreshCatalog,
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "adjust") {
                        val currentAdjustments = activeOrSelectedVideo?.adjustments ?: ImageAdjustments()
                        AdjustInlinePanel(
                            adjustments = currentAdjustments,
                            mode = adjustMode,
                            applyToAll = adjustApplyToAll,
                            onModeChange = { adjustMode = it },
                            onToggleApplyToAll = { adjustApplyToAll = !adjustApplyToAll },
                            onLivePreview = { previewAdj ->
                                liveAdjustPreview = Pair(
                                    if (adjustApplyToAll) null else activeOrSelectedVideo?.id,
                                    previewAdj
                                )
                            },
                            onCommitAdjustments = { committed ->
                                liveAdjustPreview = null
                                viewModel.updateVideoAdjustments(
                                    adjustments = committed,
                                    applyToAll = adjustApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onApplyPreset = { presetId ->
                                liveAdjustPreview = null
                                viewModel.applyAutoImageAdjustments(
                                    presetId = presetId,
                                    applyToAll = adjustApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onResetParam = { param ->
                                liveAdjustPreview = null
                                viewModel.resetVideoAdjustments(
                                    param = param,
                                    applyToAll = adjustApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onResetAll = {
                                liveAdjustPreview = null
                                viewModel.resetVideoAdjustments(
                                    param = null,
                                    applyToAll = adjustApplyToAll,
                                    targetClipId = activeOrSelectedVideo?.id
                                )
                            },
                            onClose = {
                                liveAdjustPreview = null
                                activeSubPanel = null
                                if (activeCategory == EditorBottomTab.ADJUST) {
                                    activeCategory = null
                                }
                            }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "transitions") {
                        TransitionsInlinePanel(
                            selectedVideoClip = activeOrSelectedVideo,
                            onApplyTransition = { transId, durUs ->
                                viewModel.applyTransitionToClip(
                                    transitionId = transId,
                                    durationUs = durUs,
                                    targetClipId = transitionTargetClipId ?: activeOrSelectedVideo?.id
                                )
                            },
                            cloudTransitions = cloudUiState.transitions,
                            downloadingIds = cloudUiState.downloadingIds,
                            isSyncingCloud = cloudUiState.isSyncing,
                            onSelectCloudTransition = { asset, durUs ->
                                cloudAssetsViewModel.selectCloudAsset(asset) { ready ->
                                    viewModel.applyTransitionToClip(
                                        transitionId = ready.id,
                                        durationUs = durUs,
                                        targetClipId = transitionTargetClipId ?: activeOrSelectedVideo?.id
                                    )
                                }
                            },
                            onRefreshCloud = cloudAssetsViewModel::refreshCatalog,
                            onClose = {
                                activeSubPanel = null
                                transitionTargetClipId = null
                            }
                        )
                    }

                    AnimatedVisibility(visible = activeSubPanel == "layer_adjust" && selectedClip is OverlayClip) {
                        val overlayTarget = selectedClip as? OverlayClip
                        if (overlayTarget != null && selectedTrack != null) {
                            LayerAdjustInlinePanel(
                                selectedOverlay = overlayTarget,
                                onUpdateScale = { scale ->
                                    viewModel.updateOverlayClip(selectedTrack.id, overlayTarget.id, scale = scale)
                                },
                                onUpdateOpacity = { opacity ->
                                    viewModel.updateOverlayClip(selectedTrack.id, overlayTarget.id, opacity = opacity)
                                },
                                onClose = { activeSubPanel = null }
                            )
                        }
                    }

                    AnimatedVisibility(visible = activeSubPanel == "subtitle_style" || activeSubPanel == "subtitle_size") {
                        val targetSub = (selectedClip as? SubtitleClip) ?: allSubtitles.firstOrNull()
                        SubtitleStyleInlinePanel(
                            selectedSubtitle = targetSub,
                            initialTab = if (activeSubPanel == "subtitle_size") 1 else 0,
                            applyToAllExternal = subtitleApplyToAll,
                            onApplyToAllChange = { subtitleApplyToAll = it },
                            onApplyTemplate = { tpl, applyToAll ->
                                viewModel.applySubtitleTemplate(
                                    template = tpl,
                                    targetClipId = targetSub?.id,
                                    applyToAll = applyToAll
                                )
                            },
                            onUpdateStyle = { applyToAll, fontFamily, color, highlightColor, backgroundColor, strokeColor, clearStroke, fontSize, positionY, animation ->
                                viewModel.updateSubtitleStyle(
                                    targetClipId = targetSub?.id,
                                    applyToAll = applyToAll,
                                    fontFamily = fontFamily,
                                    color = color,
                                    highlightColor = highlightColor,
                                    backgroundColor = backgroundColor,
                                    strokeColor = strokeColor,
                                    clearStroke = clearStroke,
                                    fontSize = fontSize,
                                    positionY = positionY,
                                    animation = animation
                                )
                            },
                            onClose = { activeSubPanel = null }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeCategory == EditorBottomTab.SUBTITLES &&
                            activeSubPanel != "subtitle_add" &&
                            activeSubPanel != "subtitle_edit" &&
                            activeSubPanel != "subtitle_style" &&
                            activeSubPanel != "subtitle_size"
                    ) {
                        SubtitlesStripInlinePanel(
                            subtitles = allSubtitles,
                            selectedSubtitle = selectedClip as? SubtitleClip,
                            isGenerating = uiState.isGeneratingSubtitles,
                            onSelectSubtitle = { sub ->
                                val tId = subtitleTrack?.id ?: return@SubtitlesStripInlinePanel
                                viewModel.selectClip(tId, sub.id)
                                viewModel.seekTo(sub.startPositionUs)
                            },
                            onEditSubtitle = { sub ->
                                val tId = subtitleTrack?.id ?: return@SubtitlesStripInlinePanel
                                viewModel.selectClip(tId, sub.id)
                                activeSubPanel = "subtitle_edit"
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeSubPanel == "subtitle_add" ||
                            (activeSubPanel == "subtitle_edit" && selectedClip is SubtitleClip)
                    ) {
                        val editingSub = if (activeSubPanel == "subtitle_edit") selectedClip as? SubtitleClip else null
                        SubtitleInlineEditorPanel(
                            initial = editingSub,
                            onCancel = { activeSubPanel = null },
                            onConfirm = { text, durUs, color, fontSize ->
                                if (editingSub != null && subtitleTrack != null) {
                                    viewModel.updateSubtitleClip(subtitleTrack.id, editingSub.id, text, durUs, color, fontSize)
                                } else {
                                    viewModel.addManualSubtitle(text, durUs, color, fontSize)
                                }
                                activeSubPanel = null
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAutoCaptionsSheet) {
        AutoCaptionsSetupSheet(
            config = uiState.autoCaptionConfig,
            isGenerating = uiState.isGeneratingSubtitles,
            generationStatus = uiState.subtitleGenerationStatus,
            onConfigChange = { updated -> viewModel.updateAutoCaptionConfig { updated } },
            onDismiss = { showAutoCaptionsSheet = false },
            onGenerateClick = { config -> launchAutoCaptionsGeneration(config) }
        )
    }

    if (showBatchEditSubtitlesSheet) {
        SubtitleBatchEditSheet(
            subtitles = allSubtitles,
            selectedSubtitleId = (selectedClip as? SubtitleClip)?.id,
            onPlayFromSubtitle = { sub ->
                subtitleTrack?.id?.let { tId -> viewModel.selectClip(tId, sub.id) }
                viewModel.seekTo(sub.startPositionUs)
                viewModel.mediaPlayerController.play()
            },
            onSaveBatchEdits = { editedMap -> viewModel.batchUpdateSubtitles(editedMap) },
            onDeleteSubtitles = { ids -> viewModel.deleteSubtitlesByIds(ids) },
            onMergeSubtitles = { ids -> viewModel.mergeSubtitlesByIds(ids) },
            onRemoveFillerWords = { viewModel.removeFillerWordsFromSubtitles() },
            onDismiss = { showBatchEditSubtitlesSheet = false }
        )
    }

    if (uiState.isProcessingClipTool) {
        CapCutProcessingOverlay(
            title = uiState.processingToolTitle ?: "Processando...",
            progress = uiState.processingToolProgress,
            modifier = Modifier.fillMaxSize()
        )
    }

    cloudUiState.proLockedPromptAsset?.let { lockedAsset ->
        CapCutProAssetDialog(
            asset = lockedAsset,
            onUpgradeClick = {
                cloudAssetsViewModel.dismissProSheet()
                onNavigateToSubscription()
            },
            onDismiss = cloudAssetsViewModel::dismissProSheet
        )
    }
    }
}

