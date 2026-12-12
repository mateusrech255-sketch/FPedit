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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.CanvasBackground
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.effectiveBackground
import br.com.fpagency.fpedit.feature.editor.components.AdjustCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.AdjustInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.AspectRatioInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.AudioCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.AudioSfxInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.AutoCaptionsSetupSheet
import br.com.fpagency.fpedit.feature.editor.components.BackgroundBlurInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.BackgroundCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.BackgroundColorInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.BackgroundImageInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.ContextualToolsRow
import br.com.fpagency.fpedit.feature.editor.components.EditorBottomBar
import br.com.fpagency.fpedit.feature.editor.components.EditorBottomTab
import br.com.fpagency.fpedit.feature.editor.components.EditorPlayControlBar
import br.com.fpagency.fpedit.feature.editor.components.EditorTopBar
import br.com.fpagency.fpedit.feature.editor.components.EditorVideoPreview
import br.com.fpagency.fpedit.feature.editor.components.EffectsCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.ExitEditorDialog
import br.com.fpagency.fpedit.feature.editor.components.ExportQualityPopover
import br.com.fpagency.fpedit.feature.editor.components.FiltersInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.InteractiveTimeline
import br.com.fpagency.fpedit.feature.editor.components.LayerAdjustInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.LayerCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.SpeedControlBar
import br.com.fpagency.fpedit.feature.editor.components.SubtitleBatchEditSheet
import br.com.fpagency.fpedit.feature.editor.components.SubtitleInlineEditorPanel
import br.com.fpagency.fpedit.feature.editor.components.SubtitleStyleInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.SubtitlesCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.SubtitlesStripInlinePanel
import br.com.fpagency.fpedit.feature.editor.components.TextCategoryDock
import br.com.fpagency.fpedit.feature.editor.components.TextInlineEditorPanel
import br.com.fpagency.fpedit.feature.editor.components.TransitionsInlinePanel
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
    viewModel: EditorViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    LaunchedEffect(projectId) {
        if (!projectId.isNullOrEmpty()) {
            viewModel.loadProject(projectId)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceoverRecording()
        }
    }

    var showAutoCaptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showBatchEditSubtitlesSheet by rememberSaveable { mutableStateOf(false) }

    val launchAutoCaptionsGeneration: (AutoCaptionConfig) -> Unit = { config ->
        viewModel.generateAutoSubtitles(config) { ok ->
            if (ok) showAutoCaptionsSheet = false
        }
    }

    // Estado de navegação Nível 1 / Nível 2 estilo CapCut
    var activeCategory by remember { mutableStateOf<EditorBottomTab?>(null) }
    var activeSubPanel by remember { mutableStateOf<String?>(null) }
    var transitionTargetClipId by remember { mutableStateOf<String?>(null) }
    var bgApplyToAll by rememberSaveable { mutableStateOf(true) }
    var adjustApplyToAll by rememberSaveable { mutableStateOf(false) }
    var adjustMode by rememberSaveable { mutableStateOf("custom") }
    var liveAdjustPreview by remember { mutableStateOf<Pair<String?, ImageAdjustments>?>(null) }
    LaunchedEffect(activeSubPanel, uiState.selectedClipId) {
        if (activeSubPanel != "adjust") {
            liveAdjustPreview = null
        }
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showQualityPopover by remember { mutableStateOf(false) }

    val handleExitRequest = {
        viewModel.pausePlayback()
        showExitDialog = true
    }

    BackHandler(enabled = true) {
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
            abs(ratio - (9f / 16f)) < 0.08f -> "9:16"
            abs(ratio - 1f) < 0.08f -> "1:1"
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF0A0B0E),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                            onSubtitleStyleClick = {
                                activeSubPanel = if (activeSubPanel == "subtitle_style") null else "subtitle_style"
                            },
                            onBatchEditSubtitlesClick = { showBatchEditSubtitlesSheet = true },
                            onRemoveFillerWordsClick = { viewModel.removeFillerWordsFromSubtitles() }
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
                                            val videoTrack = uiState.project?.tracks?.firstOrNull { it.type == TrackType.VIDEO }
                                            val underPlayhead = videoTrack?.clips?.firstOrNull {
                                                val dur = (it as? VideoClip)?.durationUs ?: 0L
                                                uiState.currentPositionUs >= it.startPositionUs &&
                                                    uiState.currentPositionUs < it.startPositionUs + dur
                                            } ?: videoTrack?.clips?.firstOrNull()
                                            if (videoTrack != null && underPlayhead != null) {
                                                viewModel.selectClip(videoTrack.id, underPlayhead.id)
                                            }
                                        }
                                    }
                                    EditorBottomTab.EFFECTS -> {
                                        activeCategory = EditorBottomTab.EFFECTS
                                        activeSubPanel = "filters"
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
                CircularProgressIndicator(color = Color(0xFF00D8F5))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(Color(0xFF0A0B0E))
            ) {
                // 1. Preview limpo estilo CapCut
                EditorVideoPreview(
                    mediaPlayerController = viewModel.mediaPlayerController,
                    project = uiState.project,
                    isPlaying = uiState.isPlaying,
                    currentPositionUs = uiState.currentPositionUs,
                    durationUs = uiState.durationUs,
                    selectedClipId = uiState.selectedClipId,
                    isFullscreen = isFullscreen,
                    isBackgroundEditing = activeCategory == EditorBottomTab.BACKGROUND,
                    liveAdjustmentsOverride = liveAdjustPreview,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                    onSelectClip = { trackId, clipId ->
                        viewModel.selectClip(trackId, clipId)
                        if (trackId != null && clipId != null) {
                            activeCategory = null
                            activeSubPanel = null
                        }
                    },
                    onMoveTextOverlay = { trackId, clipId, x, y ->
                        viewModel.moveTextOverlay(trackId, clipId, x, y)
                    },
                    onResizeTextOverlay = { trackId, clipId, fontSize ->
                        viewModel.updateTextOverlay(trackId, clipId, fontSize = fontSize)
                    },
                    onMoveOverlayClip = { trackId, clipId, x, y ->
                        viewModel.updateOverlayClip(trackId, clipId, posX = x, posY = y)
                    },
                    onResizeOverlayClip = { trackId, clipId, scale ->
                        viewModel.updateOverlayClip(trackId, clipId, scale = scale)
                    },
                    onOpenTextEditor = { trackId, clipId ->
                        viewModel.selectClip(trackId, clipId)
                        activeCategory = EditorBottomTab.TEXT
                        activeSubPanel = "text_edit"
                    },
                    onTransformMainVideo = { clipId, scale, x, y ->
                        viewModel.updateVideoCanvasTransform(
                            clipId = clipId,
                            scale = scale,
                            offsetX = x,
                            offsetY = y
                        )
                    },
                    modifier = if (isFullscreen) Modifier.weight(1f) else Modifier.weight(0.46f)
                )

                if (!isFullscreen) {
                    // 2. Barra de Reprodução Dedicada (Contador, Proporção, Play/Pause Central, Tela Cheia)
                    EditorPlayControlBar(
                        isPlaying = uiState.isPlaying,
                        currentPositionUs = uiState.currentPositionUs,
                        durationUs = uiState.durationUs,
                        aspectRatioLabel = aspectRatioLabel,
                        isFullscreen = isFullscreen,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onOpenAspectRatio = {
                            activeSubPanel = if (activeSubPanel == "ratio") null else "ratio"
                        },
                        onToggleFullscreen = { isFullscreen = true }
                    )

                    // 3. Timeline Full-Width estilo CapCut (com pinça, playhead branco, [|], + Adicionar áudio)
                    InteractiveTimeline(
                        project = uiState.project,
                        currentPositionUs = uiState.currentPositionUs,
                        durationUs = uiState.durationUs,
                        selectedClipId = uiState.selectedClipId,
                        zoomLevel = uiState.zoomLevel,
                        thumbnailRepository = viewModel.thumbnailRepository,
                        onSeek = { positionUs -> viewModel.seekTo(positionUs) },
                        onScrubStart = { viewModel.pausePlayback() },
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
                        onToggleMainVideoMute = { viewModel.toggleMainVideoTrackMute() },
                        onQuickAddAudio = {
                            activeCategory = EditorBottomTab.AUDIO
                            activeSubPanel = "sfx"
                        },
                        modifier = Modifier.weight(0.54f)
                    )

                    // 4. Painéis Inline estilo CapCut (sobrepõem abaixo mantendo o Preview visível!)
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
                            onClose = { activeSubPanel = null }
                        )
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
                        TextInlineEditorPanel(
                            initial = editingTarget,
                            onLiveUpdate = { content, font, color, bg, size, dur, anim ->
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
                                    animation = anim
                                )
                            },
                            onCancel = { activeSubPanel = null },
                            onConfirm = { content, font, color, bg, size, dur, anim ->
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
                                        animation = anim
                                    )
                                } else {
                                    viewModel.addTextOverlay(
                                        content = content,
                                        fontFamily = font,
                                        color = color,
                                        backgroundColor = bg,
                                        fontSize = size,
                                        durationUs = dur,
                                        animation = anim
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

                    AnimatedVisibility(visible = activeSubPanel == "subtitle_style") {
                        val targetSub = (selectedClip as? SubtitleClip) ?: allSubtitles.firstOrNull()
                        SubtitleStyleInlinePanel(
                            selectedSubtitle = targetSub,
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
                            activeSubPanel != "subtitle_style"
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
                            onConfirm = { text, durUs, color ->
                                if (editingSub != null && subtitleTrack != null) {
                                    viewModel.updateSubtitleClip(subtitleTrack.id, editingSub.id, text, durUs, color)
                                } else {
                                    viewModel.addManualSubtitle(text, durUs, color)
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
}

