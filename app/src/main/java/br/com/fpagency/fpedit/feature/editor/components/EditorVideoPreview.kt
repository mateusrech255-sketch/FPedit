package br.com.fpagency.fpedit.feature.editor.components

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridGoldenratio
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import br.com.fpagency.fpedit.R
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalConfig
import br.com.fpagency.fpedit.domain.model.BackgroundRemovalMode
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundCatalog
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.ClipAnimationEvaluator
import br.com.fpagency.fpedit.domain.assets.TransitionEvaluator
import br.com.fpagency.fpedit.domain.model.ClipMask
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.KeyframeTransform
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.StabilizationInterpolator
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoCrop
import br.com.fpagency.fpedit.domain.model.VideoFxEvaluator
import br.com.fpagency.fpedit.domain.model.clipKeyframes
import br.com.fpagency.fpedit.domain.model.effectiveBackground
import br.com.fpagency.fpedit.domain.timeline.durationUs
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun EditorVideoPreview(
    mediaPlayerController: MediaPlayerController,
    project: Project?,
    isPlaying: Boolean,
    currentPositionUs: Long,
    durationUs: Long,
    selectedClipId: String?,
    playbackPositionUs: StateFlow<Long>? = null,
    isFullscreen: Boolean = false,
    isBackgroundEditing: Boolean = false,
    isKeyframeEditing: Boolean = false,
    isMaskEditing: Boolean = false,
    maskTargetClip: ClipMask? = null,
    isCameraTrackingPointMode: Boolean = false,
    cameraTrackingAnchor: Pair<Float, Float> = 0.5f to 0.5f,
    liveAdjustmentsOverride: Pair<String?, ImageAdjustments>? = null,
    onTogglePlayPause: () -> Unit,
    onToggleFullscreen: () -> Unit = {},
    onSelectClip: (trackId: String?, clipId: String?) -> Unit = { _, _ -> },
    onMoveTextOverlay: (trackId: String, clipId: String, posX: Float, posY: Float) -> Unit = { _, _, _, _ -> },
    onTransformTextOverlay: (trackId: String, clipId: String, posX: Float, posY: Float, scale: Float, rotation: Float) -> Unit = { _, _, _, _, _, _ -> },
    onResizeTextOverlay: (trackId: String, clipId: String, fontSize: Float) -> Unit = { _, _, _ -> },
    onDeleteTextOverlay: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onDeleteClip: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onMoveOverlayClip: (trackId: String, clipId: String, posX: Float, posY: Float) -> Unit = { _, _, _, _ -> },
    onResizeOverlayClip: (trackId: String, clipId: String, scale: Float) -> Unit = { _, _, _ -> },
    onRotateOverlayClip: (trackId: String, clipId: String, rotation: Float) -> Unit = { _, _, _ -> },
    onTransformOverlayClip: (trackId: String, clipId: String, posX: Float, posY: Float, scale: Float, rotation: Float) -> Unit = { _, _, _, _, _, _ -> },
    onOpenTextEditor: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onTransformSubtitle: (trackId: String, clipId: String, fontSize: Float?, positionY: Float?, rotation: Float?) -> Unit = { _, _, _, _, _ -> },
    onOpenSubtitleEditor: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onTransformMainVideo: (clipId: String, scale: Float, offsetX: Float, offsetY: Float, rotation: Float) -> Unit = { _, _, _, _, _ -> },
    onUpdateMask: (ClipMask) -> Unit = {},
    onUpdateCameraTrackingAnchor: (Float, Float) -> Unit = { _, _ -> },
    showSafeZones: Boolean = false,
    modifier: Modifier = Modifier
) {
    val livePosUs by if (playbackPositionUs != null) {
        playbackPositionUs.collectAsStateWithLifecycle()
    } else {
        rememberUpdatedState(currentPositionUs)
    }

    val targetRatio = remember(project?.aspectRatio) {
        (project?.aspectRatio ?: (16f / 9f)).coerceIn(0.2f, 5f)
    }

    val activeVideoEntry = remember(project, livePosUs, durationUs) {
        val videoTrack = project?.tracks?.firstOrNull { it.type == TrackType.VIDEO }
        val clips = videoTrack?.clips?.filterIsInstance<VideoClip>()?.sortedBy { it.startPositionUs }.orEmpty()
        val match = clips.firstOrNull { livePosUs >= it.startPositionUs && livePosUs < it.endPositionUs }
            ?: if (livePosUs >= durationUs && durationUs > 0L) {
                clips.lastOrNull { abs(livePosUs - it.endPositionUs) <= 50_000L }
            } else null
        if (videoTrack != null && match != null) videoTrack to match else null
    }
    val activeVideoClip = activeVideoEntry?.second

    val activeOverlays = remember(project, livePosUs) {
        project?.tracks
            ?.filter { it.type == TrackType.OVERLAY && it.isVisible }
            ?.flatMap { track ->
                track.clips.filterIsInstance<OverlayClip>()
                    .filter { livePosUs >= it.startPositionUs && livePosUs < it.endPositionUs }
                    .map { track.id to it }
            }.orEmpty()
    }

    val activeTexts = remember(project, livePosUs) {
        project?.tracks
            ?.filter { it.type == TrackType.TEXT && it.isVisible }
            ?.flatMap { track ->
                track.clips.filterIsInstance<TextOverlay>()
                    .filter { livePosUs >= it.startPositionUs && livePosUs < it.endPositionUs }
                    .map { track.id to it }
            }.orEmpty()
    }

    val activeSubtitles = remember(project, livePosUs) {
        project?.tracks
            ?.filter { it.type == TrackType.SUBTITLE && it.isVisible }
            ?.flatMap { track ->
                track.clips.filterIsInstance<SubtitleClip>()
                    .filter { livePosUs >= it.startPositionUs && livePosUs < it.endPositionUs }
                    .map { track.id to it }
            }.orEmpty()
    }

    // Progresso da transição [0f..1f]
    val transitionProgress = remember(activeVideoClip, livePosUs) {
        val clip = activeVideoClip ?: return@remember 1f
        val transition = clip.transitionIn
        val dur = clip.transitionDurationUs.coerceAtLeast(100_000L)
        if (transition.isNullOrBlank() || transition == "none") {
            1f
        } else {
            val elapsed = (livePosUs - clip.startPositionUs).coerceAtLeast(0L)
            (elapsed.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }
    }

    val colorMatrix = remember(activeVideoClip?.filterId) {
        getComposeColorMatrixForFilter(activeVideoClip?.filterId)
    }

    val context = LocalContext.current
    val activeBackground = remember(activeVideoClip, project) {
        activeVideoClip.effectiveBackground(project)
    }
    var mainTextureView by remember { mutableStateOf<TextureView?>(null) }
    var blurFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val blurBitmaps = remember {
        arrayOf(
            Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        )
    }
    val blurActiveIndex = remember { intArrayOf(0) }
    val blurCanvasPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val blurRetrieverLock = remember { Any() }
    val blurRetrieverUri = activeVideoClip?.takeIf { !it.isImage }?.sourceUri
    val blurRetrieverHolder = remember(blurRetrieverUri) {
        object {
            var retriever: MediaMetadataRetriever? = null
            var initialized: Boolean = false
        }
    }
    DisposableEffect(blurRetrieverHolder) {
        onDispose {
            synchronized(blurRetrieverLock) {
                try {
                    blurRetrieverHolder.retriever?.release()
                } catch (_: Exception) {}
                blurRetrieverHolder.retriever = null
                blurRetrieverHolder.initialized = false
            }
        }
    }

    val blurScrubBucket = if (isPlaying) -1L else (livePosUs / 120_000L)
    LaunchedEffect(
        activeBackground.type,
        activeBackground.blurLevel,
        activeVideoClip?.id,
        activeVideoClip?.isImage,
        isPlaying,
        blurScrubBucket
    ) {
        if (activeBackground.type != CanvasBackgroundType.BLUR ||
            activeBackground.blurLevel <= 0 ||
            activeVideoClip == null ||
            activeVideoClip.isImage
        ) {
            return@LaunchedEffect
        }

        val tex = mainTextureView
        val nextIdx = (blurActiveIndex[0] + 1) and 1
        val targetBmp = blurBitmaps[nextIdx]
        val liveGrab = tex?.let {
            if (it.isAvailable && it.width > 0 && it.height > 0) {
                try { it.getBitmap(targetBmp) } catch (_: Exception) { null }
            } else null
        }
        if (liveGrab != null) {
            blurActiveIndex[0] = nextIdx
            blurFrameBitmap = liveGrab
        } else {
            val localTimeUs = activeVideoClip.sourceStartUs +
                (((livePosUs - activeVideoClip.startPositionUs).coerceAtLeast(0L)) *
                    activeVideoClip.playbackSpeed).toLong()
            val clipUriStr = activeVideoClip.sourceUri
            val fallbackFrame = withContext(Dispatchers.IO) {
                synchronized(blurRetrieverLock) {
                    try {
                        val retriever = blurRetrieverHolder.retriever ?: MediaMetadataRetriever().also {
                            val uri = Uri.parse(clipUriStr)
                            if (uri.scheme == "content" || uri.scheme == "file") {
                                it.setDataSource(context, uri)
                            } else {
                                it.setDataSource(clipUriStr)
                            }
                            blurRetrieverHolder.retriever = it
                            blurRetrieverHolder.initialized = true
                        }
                        val frame = retriever.getFrameAtTime(localTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (frame != null) {
                            val canvas = AndroidCanvas(targetBmp)
                            canvas.drawBitmap(
                                frame,
                                null,
                                Rect(0, 0, targetBmp.width, targetBmp.height),
                                blurCanvasPaint
                            )
                            if (frame != targetBmp) frame.recycle()
                            targetBmp
                        } else null
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            if (fallbackFrame != null) {
                blurActiveIndex[0] = nextIdx
                blurFrameBitmap = fallbackFrame
            }
        }

        if (isPlaying) {
            while (isActive) {
                delay(120L)
                val playingTex = mainTextureView
                if (playingTex != null && playingTex.isAvailable && playingTex.width > 0 && playingTex.height > 0) {
                    val idx = (blurActiveIndex[0] + 1) and 1
                    val bmp = blurBitmaps[idx]
                    val nextBmp = try { playingTex.getBitmap(bmp) } catch (_: Exception) { null }
                    if (nextBmp != null) {
                        blurActiveIndex[0] = idx
                        blurFrameBitmap = nextBmp
                    }
                }
            }
        }
    }

    var snapGuideX by remember { mutableStateOf(false) }
    var snapGuideY by remember { mutableStateOf(false) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    var prevSnapX by remember { mutableStateOf(false) }
    var prevSnapY by remember { mutableStateOf(false) }
    LaunchedEffect(snapGuideX, snapGuideY) {
        if ((snapGuideX && !prevSnapX) || (snapGuideY && !prevSnapY)) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        prevSnapX = snapGuideX
        prevSnapY = snapGuideY
    }

    val hasVisualProcessing = remember(activeVideoClip, liveAdjustmentsOverride) {
        val clip = activeVideoClip
        if (clip == null) {
            false
        } else {
            val hasFilter = !clip.filterId.isNullOrBlank() && clip.filterId != "none"
            val hasAdj = !clip.adjustments.isDefault() ||
                (liveAdjustmentsOverride != null && !liveAdjustmentsOverride.second.isDefault())
            val hasFx = clip.effects.any { it.isNotBlank() && it != "none" }
            hasFilter || hasAdj || hasFx
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .preferredFrameRate(if (isPlaying) FrameRateCategory.High else FrameRateCategory.Default)
            .background(Color(0xFF0A0B0E))
            .padding(vertical = if (isFullscreen) 0.dp else 4.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val containerRatio = if (maxH.value > 0f) maxW.value / maxH.value else 16f / 9f
            val canvasModifier = if (targetRatio > containerRatio) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(targetRatio)
            } else {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(targetRatio)
            }

            val evaluatedVideoTransform = remember(activeVideoClip, livePosUs) {
                activeVideoClip?.let { KeyframeInterpolator.evaluateVideoClip(it, livePosUs) }
                    ?: KeyframeTransform(1.0f, 0.5f, 0.5f, 0.0f, 1.0f)
            }

            var liveVideoScale by remember(activeVideoClip?.id, evaluatedVideoTransform.scale) {
                mutableFloatStateOf(evaluatedVideoTransform.scale)
            }
            var liveVideoOffsetX by remember(activeVideoClip?.id, evaluatedVideoTransform.positionX) {
                mutableFloatStateOf(evaluatedVideoTransform.positionX)
            }
            var liveVideoOffsetY by remember(activeVideoClip?.id, evaluatedVideoTransform.positionY) {
                mutableFloatStateOf(evaluatedVideoTransform.positionY)
            }
            var liveVideoRotation by remember(activeVideoClip?.id, evaluatedVideoTransform.rotation) {
                mutableFloatStateOf(evaluatedVideoTransform.rotation)
            }
            val liveVideoOpacity = evaluatedVideoTransform.opacity.coerceIn(0f, 1f)

            val canvasBgColor = remember(activeBackground) {
                if (activeBackground.type == CanvasBackgroundType.COLOR) {
                    parseComposeColor(activeBackground.colorHex, Color.Black)
                } else {
                    Color.Black
                }
            }

            var canvasCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            BoxWithConstraints(
                modifier = canvasModifier
                    .clipToBounds()
                    .onGloballyPositioned { canvasCoords = it }
                    .background(canvasBgColor)
                    .then(
                        if (!isFullscreen) {
                            Modifier.border(0.8.dp, Color.White.copy(alpha = 0.08f))
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onTogglePlayPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val canvasWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val canvasHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val canvasAspect = canvasWidthPx / canvasHeightPx

                val activeCrop = remember(activeVideoClip?.crop) {
                    activeVideoClip?.crop?.normalized() ?: VideoCrop()
                }
                val clipSourceAspect = rememberClipDisplayAspectRatio(
                    clip = activeVideoClip,
                    player = mediaPlayerController.player,
                    fallbackAspectRatio = targetRatio
                )
                val croppedAspect = remember(activeCrop, clipSourceAspect) {
                    activeCrop.croppedAspectRatio(clipSourceAspect)
                }
                val cropVpWidthPx: Float
                val cropVpHeightPx: Float
                if (activeCrop.isDefault()) {
                    cropVpWidthPx = canvasWidthPx
                    cropVpHeightPx = canvasHeightPx
                } else if (croppedAspect > canvasAspect) {
                    cropVpWidthPx = canvasWidthPx
                    cropVpHeightPx = canvasWidthPx / croppedAspect
                } else {
                    cropVpHeightPx = canvasHeightPx
                    cropVpWidthPx = canvasHeightPx * croppedAspect
                }

                val effectiveAdjustments = remember(activeVideoClip, liveAdjustmentsOverride) {
                    val override = liveAdjustmentsOverride
                    if (override != null && (override.first == null || override.first == activeVideoClip?.id)) {
                        override.second
                    } else {
                        activeVideoClip?.adjustments ?: ImageAdjustments()
                    }
                }
                val timeSeed = if (effectiveAdjustments.grain > 0.001f) {
                    ((livePosUs / 8_333L) % 1000L).toFloat() * 0.13f
                } else {
                    0f
                }
                val combinedRenderEffect = remember(
                    colorMatrix,
                    effectiveAdjustments,
                    cropVpWidthPx,
                    cropVpHeightPx,
                    timeSeed
                ) {
                    createCombinedVideoRenderEffect(
                        filterColorMatrix = colorMatrix,
                        adjustments = effectiveAdjustments,
                        widthPx = cropVpWidthPx,
                        heightPx = cropVpHeightPx,
                        timeSeed = timeSeed
                    )?.asComposeRenderEffect()
                }

                // 0. Plano de Fundo do Canvas (Cor, Imagem/Preset ou Desfoque estilo CapCut)
                when (activeBackground.type) {
                    CanvasBackgroundType.IMAGE -> {
                        val customUri = activeBackground.imageUri
                        if (!customUri.isNullOrBlank()) {
                            AsyncImage(
                                model = Uri.parse(customUri),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CanvasBackgroundCatalog.findPreset(activeBackground.presetId)?.let { preset ->
                                CanvasBackgroundPresetBox(
                                    preset = preset,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    CanvasBackgroundType.BLUR -> {
                        val blurDp = CanvasBackgroundCatalog.findBlur(activeBackground.blurLevel).previewBlurDp.dp
                        if (activeVideoClip != null && activeVideoEntry.first.isVisible) {
                            if (activeVideoClip.isImage) {
                                AsyncImage(
                                    model = Uri.parse(activeVideoClip.sourceUri),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            if (combinedRenderEffect != null) {
                                                renderEffect = combinedRenderEffect
                                            }
                                        }
                                        .blur(blurDp)
                                )
                            } else {
                                blurFrameBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                if (combinedRenderEffect != null) {
                                                    renderEffect = combinedRenderEffect
                                                }
                                            }
                                            .blur(blurDp)
                                    )
                                }
                            }
                        }
                    }
                    else -> Unit
                }

                val transitionType = activeVideoClip?.transitionIn
                val canDirectTransformVideo = activeVideoClip != null && !isFullscreen && (
                    isBackgroundEditing ||
                        isKeyframeEditing ||
                        activeVideoClip.id == selectedClipId
                    )
                val latestOnDeleteClip by rememberUpdatedState(onDeleteClip)
                val latestOnDeleteTextOverlay by rememberUpdatedState(onDeleteTextOverlay)
                val latestOnTransformOverlayClip by rememberUpdatedState(onTransformOverlayClip)
                val latestOnTransformMainVideo by rememberUpdatedState(onTransformMainVideo)
                val latestOnSelectClipGlobal by rememberUpdatedState(onSelectClip)

                // Estado compartilhado de rotação/snap para vídeo, camada, texto e legenda
                var activeRotateClipId by remember { mutableStateOf<String?>(null) }
                var activeAngleSnapped by remember { mutableStateOf(false) }
                var badgeClipId by remember { mutableStateOf<String?>(null) }
                var prevGlobalAngleSnap by remember { mutableStateOf(false) }
                LaunchedEffect(activeRotateClipId, activeAngleSnapped) {
                    if (activeRotateClipId != null && activeAngleSnapped && !prevGlobalAngleSnap) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    prevGlobalAngleSnap = activeAngleSnapped
                }
                LaunchedEffect(activeRotateClipId) {
                    if (activeRotateClipId != null) {
                        badgeClipId = activeRotateClipId
                    } else if (badgeClipId != null) {
                        delay(650L)
                        badgeClipId = null
                    }
                }

                // Alça flutuante ativa renderizada por último para ficar sempre acima de todas as camadas
                var pendingHandlesDraw: (@Composable () -> Unit)? = null

                val bgGestureModifier = if (canDirectTransformVideo) {
                    Modifier.pointerInput(activeVideoClip.id, canvasWidthPx, canvasHeightPx) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            var totalPan = Offset.Zero
                            var isTransforming = false
                            var didRotate = false
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount == 0) break
                                    val pan = event.calculatePan()
                                    val zoom = event.calculateZoom()
                                    val rotationChange = event.calculateRotation()
                                    totalPan += pan
                                    if (!isTransforming) {
                                        val movedPastSlop = totalPan.getDistance() > touchSlop
                                        val multiTouch = pressedCount >= 2 && (abs(zoom - 1f) > 0.008f || abs(rotationChange) > 0.3f)
                                        if (movedPastSlop || multiTouch) {
                                            isTransforming = true
                                        }
                                    }
                                    if (isTransforming) {
                                        val hasGesture = pan != Offset.Zero || abs(zoom - 1f) > 0.004f || abs(rotationChange) > 0.15f
                                        if (hasGesture) {
                                            event.changes.forEach { it.consume() }
                                            val rawScale = (liveVideoScale * zoom).coerceIn(0.25f, 3.0f)
                                            val snappedScale = if (abs(rawScale - 1f) < 0.025f) 1f else rawScale
                                            val rawX = (liveVideoOffsetX + pan.x / canvasWidthPx).coerceIn(0.0f, 1.0f)
                                            val rawY = (liveVideoOffsetY + pan.y / canvasHeightPx).coerceIn(0.0f, 1.0f)
                                            val snappedX = if (abs(rawX - 0.5f) < 0.025f) 0.5f else rawX
                                            val snappedY = if (abs(rawY - 0.5f) < 0.025f) 0.5f else rawY
                                            val (snappedRot, angleSnapped) = if (abs(rotationChange) > 0.15f) {
                                                didRotate = true
                                                activeRotateClipId = activeVideoClip.id
                                                snapRotationAngle(liveVideoRotation + rotationChange)
                                            } else {
                                                liveVideoRotation to activeAngleSnapped
                                            }
                                            snapGuideX = snappedX == 0.5f
                                            snapGuideY = snappedY == 0.5f
                                            activeAngleSnapped = angleSnapped
                                            liveVideoScale = snappedScale
                                            liveVideoOffsetX = snappedX
                                            liveVideoOffsetY = snappedY
                                            liveVideoRotation = snappedRot
                                            latestOnTransformMainVideo(activeVideoClip.id, snappedScale, snappedX, snappedY, snappedRot)
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                if (isTransforming) {
                                    snapGuideX = false
                                    snapGuideY = false
                                }
                                if (didRotate && activeRotateClipId == activeVideoClip.id) {
                                    activeRotateClipId = null
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }

                // 1. Camada Principal de Vídeo ou Foto (com suporte a recorte, estabilização, máscara e remoção de fundo em tempo real)
                if (activeVideoClip != null && activeVideoEntry.first.isVisible) {
                    val vpWdp = with(density) { cropVpWidthPx.toDp() }
                    val vpHdp = with(density) { cropVpHeightPx.toDp() }
                    val localClipTimeUs = (livePosUs - activeVideoClip.startPositionUs).coerceAtLeast(0L)
                    val stabTransform = remember(activeVideoClip.stabilization, localClipTimeUs) {
                        StabilizationInterpolator.evaluate(activeVideoClip.stabilization, localClipTimeUs)
                    }
                    val animDelta = remember(activeVideoClip.animation, localClipTimeUs, activeVideoClip.durationUs) {
                        ClipAnimationEvaluator.evaluate(activeVideoClip.animation, localClipTimeUs, activeVideoClip.durationUs)
                    }
                    val fxEval = remember(activeVideoClip.effects, localClipTimeUs, isComparingOriginal) {
                        if (isComparingOriginal) {
                            VideoFxEvaluator.evaluate(emptyList(), localClipTimeUs)
                        } else {
                            VideoFxEvaluator.evaluate(activeVideoClip.effects, localClipTimeUs)
                        }
                    }
                    val mainMatteUri = if (!activeVideoClip.isImage &&
                        activeVideoClip.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT
                    ) activeVideoClip.backgroundRemoval.matteUri else null
                    val mainMatteBmp = rememberVideoMatteBitmap(
                        matteUri = mainMatteUri,
                        localSourceUs = (localClipTimeUs * activeVideoClip.playbackSpeed).toLong()
                    )
                    val composedFx = remember(
                        colorMatrix,
                        effectiveAdjustments,
                        cropVpWidthPx,
                        cropVpHeightPx,
                        timeSeed,
                        activeVideoClip.backgroundRemoval,
                        isComparingOriginal,
                        fxEval.noirStrength,
                        fxEval.dreamyStrength,
                        fxEval.vhsStrength,
                        fxEval.neonStrength
                    ) {
                        val rawAdjust = if (isComparingOriginal) {
                            null
                        } else {
                            val fxAdjusted = if (fxEval.hasAny()) {
                                effectiveAdjustments.copy(
                                    saturation = (effectiveAdjustments.saturation - fxEval.noirStrength * 50f + fxEval.neonStrength * 28f + fxEval.dreamyStrength * 12f).coerceIn(-50f, 50f),
                                    contrast = (effectiveAdjustments.contrast + fxEval.noirStrength * 24f + fxEval.neonStrength * 18f - fxEval.dreamyStrength * 10f).coerceIn(-50f, 50f),
                                    temperature = (effectiveAdjustments.temperature + fxEval.vhsStrength * 14f - fxEval.neonStrength * 10f).coerceIn(-50f, 50f),
                                    brightness = (effectiveAdjustments.brightness + fxEval.dreamyStrength * 10f).coerceIn(-50f, 50f),
                                    fade = (effectiveAdjustments.fade + fxEval.vhsStrength * 18f + fxEval.dreamyStrength * 14f).coerceIn(0f, 100f),
                                    vignette = (effectiveAdjustments.vignette + fxEval.noirStrength * 28f + fxEval.vhsStrength * 20f).coerceIn(-50f, 50f)
                                )
                            } else {
                                effectiveAdjustments
                            }
                            createCombinedVideoRenderEffect(
                                filterColorMatrix = colorMatrix,
                                adjustments = fxAdjusted,
                                widthPx = cropVpWidthPx,
                                heightPx = cropVpHeightPx,
                                timeSeed = timeSeed
                            )
                        }
                        val rawChroma = buildChromaKeyRenderEffect(activeVideoClip.backgroundRemoval)
                        when {
                            rawAdjust != null && rawChroma != null ->
                                AndroidRenderEffect.createChainEffect(rawAdjust, rawChroma).asComposeRenderEffect()
                            rawAdjust != null -> rawAdjust.asComposeRenderEffect()
                            rawChroma != null -> rawChroma.asComposeRenderEffect()
                            else -> null
                        }
                    }

                    val innerMediaModifier = if (activeCrop.isDefault()) {
                        Modifier.fillMaxSize()
                    } else {
                        val baseWpx: Float
                        val baseHpx: Float
                        if (clipSourceAspect > canvasAspect) {
                            baseWpx = canvasWidthPx
                            baseHpx = canvasWidthPx / clipSourceAspect
                        } else {
                            baseHpx = canvasHeightPx
                            baseWpx = canvasHeightPx * clipSourceAspect
                        }
                        val srcWpx = cropVpWidthPx / activeCrop.width
                        val srcHpx = cropVpHeightPx / activeCrop.height
                        val autoScale = activeCrop.requiredAutoScale(clipSourceAspect)
                        val cropZoom = (srcWpx / baseWpx.coerceAtLeast(1f)) * autoScale
                        val cropTransX = (0.5f - activeCrop.centerX) * srcWpx
                        val cropTransY = (0.5f - activeCrop.centerY) * srcHpx
                        val baseWdp = with(density) { baseWpx.toDp() }
                        val baseHdp = with(density) { baseHpx.toDp() }

                        Modifier
                            .requiredSize(baseWdp, baseHdp)
                            .graphicsLayer {
                                scaleX = cropZoom
                                scaleY = cropZoom
                                rotationZ = activeCrop.rotationDegrees
                                translationX = cropTransX
                                translationY = cropTransY
                            }
                    }.then(
                        if (activeVideoClip.stabilization.isActive()) {
                            Modifier.graphicsLayer {
                                scaleX = stabTransform.scale
                                scaleY = stabTransform.scale
                                translationX = stabTransform.offsetX * cropVpWidthPx
                                translationY = stabTransform.offsetY * cropVpHeightPx
                                rotationZ = stabTransform.rotationDegrees
                            }
                        } else {
                            Modifier
                        }
                    )

                    val resolvedMainImageUri = if (
                        activeVideoClip.isImage &&
                        activeVideoClip.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT &&
                        !activeVideoClip.backgroundRemoval.matteUri.isNullOrBlank()
                    ) {
                        activeVideoClip.backgroundRemoval.matteUri
                    } else {
                        activeVideoClip.sourceUri
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(bgGestureModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(vpWdp, vpHdp)
                                .graphicsLayer {
                                    val evalTrans = TransitionEvaluator.evaluate(transitionType, transitionProgress)
                                    var sX = liveVideoScale * animDelta.scaleMultiplier * fxEval.zoomMultiplier * evalTrans.scaleMultiplier
                                    var sY = liveVideoScale * animDelta.scaleMultiplier * fxEval.zoomMultiplier * evalTrans.scaleMultiplier
                                    var tX = (liveVideoOffsetX - 0.5f + animDelta.offsetXFraction + fxEval.shakeOffsetXFraction + evalTrans.offsetXFraction) * canvasWidthPx
                                    val tY = (liveVideoOffsetY - 0.5f + animDelta.offsetYFraction + fxEval.shakeOffsetYFraction + evalTrans.offsetYFraction) * canvasHeightPx
                                    var effectiveAlpha = liveVideoOpacity * animDelta.alphaMultiplier * evalTrans.clipAlphaMultiplier
                                    if (activeVideoClip.isMirrored) {
                                        sX *= -1f
                                    }
                                    alpha = effectiveAlpha.coerceIn(0f, 1f)
                                    scaleX = sX
                                    scaleY = sY
                                    rotationZ = liveVideoRotation + animDelta.rotationDeltaDegrees
                                    translationX = tX
                                    translationY = tY
                                    if (composedFx != null) {
                                        renderEffect = composedFx
                                    }
                                }
                                .clipToBounds()
                                .applyClipMaskAndCutout(
                                    mask = activeVideoClip.mask,
                                    bgRemoval = activeVideoClip.backgroundRemoval,
                                    matteBitmap = mainMatteBmp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeVideoClip.isImage) {
                                AsyncImage(
                                    model = Uri.parse(resolvedMainImageUri),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = innerMediaModifier
                                )
                            } else {
                                AndroidView(
                                    factory = { ctx ->
                                        (LayoutInflater.from(ctx).inflate(
                                            R.layout.editor_player_view,
                                            null,
                                            false
                                        ) as PlayerView).apply {
                                            player = mediaPlayerController.player
                                            setBackgroundColor(AndroidColor.TRANSPARENT)
                                            setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                                            mainTextureView = videoSurfaceView as? TextureView
                                        }
                                    },
                                    update = { playerView ->
                                        if (playerView.player != mediaPlayerController.player) {
                                            playerView.player = mediaPlayerController.player
                                        }
                                        playerView.setBackgroundColor(AndroidColor.TRANSPARENT)
                                        playerView.setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                                        val tex = playerView.videoSurfaceView as? TextureView
                                        if (tex != mainTextureView) {
                                            mainTextureView = tex
                                        }
                                    },
                                    modifier = innerMediaModifier
                                )
                            }
                        }
                    }

                    // Fallback visual de Vinheta para Android 12 (API 31-32) caso RuntimeShader não esteja disponível
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && abs(effectiveAdjustments.vignette) > 0.5f) {
                        val vigNorm = (effectiveAdjustments.vignette / 50f).coerceIn(-1f, 1f)
                        val vigColor = if (vigNorm > 0f) {
                            Color.Black.copy(alpha = vigNorm * 0.72f)
                        } else {
                            Color.White.copy(alpha = (-vigNorm) * 0.55f)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        0.35f to Color.Transparent,
                                        1.0f to vigColor
                                    )
                                )
                        )
                    }

                    val evalTransOverlay = TransitionEvaluator.evaluate(transitionType, transitionProgress)
                    if (evalTransOverlay.overlayAlpha > 0.01f && !evalTransOverlay.overlayColorHex.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    parseComposeColor(evalTransOverlay.overlayColorHex, Color.White)
                                        .copy(alpha = evalTransOverlay.overlayAlpha.coerceIn(0f, 1f))
                                )
                        )
                    }

                    // Overlays visuais em tempo real para Efeitos FX (Glitch RGB, VHS, Flash Ritmo, Sonho, Neon)
                    if (!isComparingOriginal && activeVideoClip != null && activeVideoClip.effects.isNotEmpty()) {
                        val localFxUs = (livePosUs - activeVideoClip.startPositionUs).coerceAtLeast(0L)
                        val fxOverlayEval = remember(activeVideoClip.effects, localFxUs) {
                            VideoFxEvaluator.evaluate(activeVideoClip.effects, localFxUs)
                        }
                        if (fxOverlayEval.strobeAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = fxOverlayEval.strobeAlpha))
                            )
                        }
                        if (fxOverlayEval.glitchStrength > 0.02f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val alphaBand = fxOverlayEval.glitchStrength * 0.22f
                                drawRect(
                                    color = Color(0xFF00F0FF).copy(alpha = alphaBand),
                                    topLeft = Offset(0f, size.height * 0.18f),
                                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.07f)
                                )
                                drawRect(
                                    color = Color(0xFFFF006E).copy(alpha = alphaBand),
                                    topLeft = Offset(0f, size.height * 0.62f),
                                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.05f)
                                )
                            }
                        }
                        if (fxOverlayEval.vhsStrength > 0.02f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 4.dp.toPx()
                                var y = 0f
                                while (y < size.height) {
                                    drawLine(
                                        color = Color.Black.copy(alpha = 0.16f),
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    y += step
                                }
                            }
                        }
                        if (fxOverlayEval.dreamyStrength > 0.02f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.radialGradient(
                                            0.15f to Color(0xFFFFCCE6).copy(alpha = 0.18f * fxOverlayEval.dreamyStrength),
                                            1.0f to Color.Transparent
                                        )
                                    )
                            )
                        }
                        if (fxOverlayEval.neonStrength > 0.02f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFF00D8F5).copy(alpha = 0.14f * fxOverlayEval.neonStrength),
                                                Color.Transparent,
                                                Color(0xFFA855F7).copy(alpha = 0.18f * fxOverlayEval.neonStrength)
                                            )
                                        )
                                    )
                            )
                        }
                    }

                    // Registra alças estilo CapCut para o vídeo principal quando selecionado
                    if (activeVideoClip.id == selectedClipId && !isFullscreen && !isMaskEditing && !isCameraTrackingPointMode) {
                        val videoTrackId = activeVideoEntry.first.id
                        val videoId = activeVideoClip.id
                        val videoCx = (liveVideoOffsetX + animDelta.offsetXFraction + fxEval.shakeOffsetXFraction) * canvasWidthPx
                        val videoCy = (liveVideoOffsetY + animDelta.offsetYFraction + fxEval.shakeOffsetYFraction) * canvasHeightPx
                        val videoBoxW = cropVpWidthPx * abs(liveVideoScale * animDelta.scaleMultiplier * fxEval.zoomMultiplier)
                        val videoBoxH = cropVpHeightPx * abs(liveVideoScale * animDelta.scaleMultiplier * fxEval.zoomMultiplier)
                        val videoTotalRot = liveVideoRotation + animDelta.rotationDeltaDegrees
                        pendingHandlesDraw = {
                            SelectionTransformHandles(
                                clipId = videoId,
                                centerX = videoCx,
                                centerY = videoCy,
                                boxWidthPx = videoBoxW,
                                boxHeightPx = videoBoxH,
                                rotationDegrees = videoTotalRot,
                                canvasWidthPx = canvasWidthPx,
                                canvasHeightPx = canvasHeightPx,
                                canvasCoords = canvasCoords,
                                isRotating = activeRotateClipId == videoId,
                                isAngleSnapped = activeAngleSnapped,
                                showAngleBadge = badgeClipId == videoId,
                                drawSelectionBorder = true,
                                borderCornerRadiusDp = 0.dp,
                                deleteContentDescription = "Excluir vídeo",
                                onDeleteClick = {
                                    snapGuideX = false
                                    snapGuideY = false
                                    activeRotateClipId = null
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnDeleteClip(videoTrackId, videoId)
                                },
                                currentScaleProvider = { liveVideoScale },
                                currentRotationProvider = { liveVideoRotation },
                                onRotateScaleStart = {
                                    activeRotateClipId = videoId
                                    activeAngleSnapped = snapRotationAngle(liveVideoRotation).second
                                },
                                onRotateScaleUpdate = { startScale, startRotation, distRatio, deltaAngleDeg ->
                                    val rawScale = (startScale * distRatio).coerceIn(0.25f, 3.0f)
                                    val snappedScale = if (abs(rawScale - 1f) < 0.025f) 1f else rawScale
                                    val (snappedRot, snapped) = snapRotationAngle(startRotation + deltaAngleDeg)
                                    liveVideoScale = snappedScale
                                    liveVideoRotation = snappedRot
                                    activeAngleSnapped = snapped
                                    latestOnTransformMainVideo(videoId, snappedScale, liveVideoOffsetX, liveVideoOffsetY, snappedRot)
                                },
                                onRotateScaleEnd = {
                                    if (activeRotateClipId == videoId) activeRotateClipId = null
                                }
                            )
                        }
                    }
                }

                // 2. Camadas Picture-in-Picture (Overlay) com arraste + pinça + rotação + alças estilo CapCut + keyframes
                activeOverlays.forEach { (trackId, overlay) ->
                    val isSelected = overlay.id == selectedClipId
                    val evalOverlay = remember(overlay, livePosUs) {
                        KeyframeInterpolator.evaluateOverlayClip(overlay, livePosUs)
                    }
                    var liveScale by remember(overlay.id, evalOverlay.scale) { mutableFloatStateOf(evalOverlay.scale) }
                    var dragOffsetX by remember(overlay.id, evalOverlay.positionX) { mutableFloatStateOf(evalOverlay.positionX) }
                    var dragOffsetY by remember(overlay.id, evalOverlay.positionY) { mutableFloatStateOf(evalOverlay.positionY) }
                    var liveRotation by remember(overlay.id, evalOverlay.rotation) { mutableFloatStateOf(evalOverlay.rotation) }

                    val boxW = (canvasWidthPx * liveScale).coerceIn(48f, canvasWidthPx * 1.4f)
                    val boxH = boxW * 0.75f
                    val offsetX = ((dragOffsetX * canvasWidthPx) - (boxW / 2f)).roundToInt()
                    val offsetY = ((dragOffsetY * canvasHeightPx) - (boxH / 2f)).roundToInt()

                    val overlayMatteUri = if (!overlay.isImage &&
                        overlay.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT
                    ) overlay.backgroundRemoval.matteUri else null
                    val overlayMatteBmp = rememberVideoMatteBitmap(
                        matteUri = overlayMatteUri,
                        localSourceUs = (((livePosUs - overlay.startPositionUs).coerceAtLeast(0L)) * overlay.playbackSpeed).toLong()
                    )
                    val overlayChromaFx = remember(overlay.backgroundRemoval) {
                        buildChromaKeyRenderEffect(overlay.backgroundRemoval)?.asComposeRenderEffect()
                    }
                    val resolvedOverlayImageUri = if (
                        overlay.isImage &&
                        overlay.backgroundRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT &&
                        !overlay.backgroundRemoval.matteUri.isNullOrBlank()
                    ) {
                        overlay.backgroundRemoval.matteUri
                    } else {
                        overlay.sourceUri
                    }

                    val localOverlayUs = (livePosUs - overlay.startPositionUs).coerceAtLeast(0L)
                    val overlayAnim = remember(overlay.animation, localOverlayUs, overlay.durationUs) {
                        ClipAnimationEvaluator.evaluate(overlay.animation, localOverlayUs, overlay.durationUs)
                    }
                    val isOverlayRotating = activeRotateClipId == overlay.id
                    val overlayBorderColor = if (isOverlayRotating && activeAngleSnapped) Color(0xFF00D8F5) else Color.White
                    val latestOverlaySelected by rememberUpdatedState(isSelected)
                    val latestOnMoveOverlay by rememberUpdatedState(onMoveOverlayClip)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(
                                width = with(density) { boxW.toDp() },
                                height = with(density) { boxH.toDp() }
                            )
                            .graphicsLayer {
                                scaleX = overlayAnim.scaleMultiplier * (if (overlay.isMirrored) -1f else 1f)
                                scaleY = overlayAnim.scaleMultiplier
                                translationX = overlayAnim.offsetXFraction * canvasWidthPx
                                translationY = overlayAnim.offsetYFraction * canvasHeightPx
                                rotationZ = liveRotation + overlayAnim.rotationDeltaDegrees
                                alpha = (evalOverlay.opacity * overlayAnim.alphaMultiplier).coerceIn(0f, 1f)
                                if (overlayChromaFx != null) {
                                    renderEffect = overlayChromaFx
                                }
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .then(
                                if (isSelected && !isFullscreen) Modifier.border(1.8.dp, overlayBorderColor, RoundedCornerShape(6.dp))
                                else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            )
                            .applyClipMaskAndCutout(
                                mask = overlay.mask,
                                bgRemoval = overlay.backgroundRemoval,
                                matteBitmap = overlayMatteBmp
                            )
                            .pointerInput(overlay.id, canvasWidthPx, canvasHeightPx) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    val touchSlop = viewConfiguration.touchSlop
                                    var totalPan = Offset.Zero
                                    var isTransforming = false
                                    var didRotate = false
                                    try {
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            if (pressedCount == 0) break

                                            val pan = event.calculatePan()
                                            val zoom = event.calculateZoom()
                                            val rotationChange = event.calculateRotation()
                                            totalPan += pan
                                            if (!isTransforming) {
                                                val movedPastSlop = totalPan.getDistance() > touchSlop
                                                val multiTouch = pressedCount >= 2 && (abs(zoom - 1f) > 0.01f || abs(rotationChange) > 0.5f)
                                                if (movedPastSlop || multiTouch) {
                                                    isTransforming = true
                                                    if (!latestOverlaySelected) {
                                                        latestOnSelectClipGlobal(trackId, overlay.id)
                                                    }
                                                }
                                            }
                                            if (isTransforming) {
                                                event.changes.forEach { it.consume() }
                                                val curRad = Math.toRadians(liveRotation.toDouble())
                                                val mirrorSign = if (overlay.isMirrored) -1f else 1f
                                                val localPanX = pan.x * mirrorSign
                                                val c = kotlin.math.cos(curRad).toFloat()
                                                val s = kotlin.math.sin(curRad).toFloat()
                                                val canvasPanX = localPanX * c - pan.y * s
                                                val canvasPanY = localPanX * s + pan.y * c

                                                val rawX = (dragOffsetX + canvasPanX / canvasWidthPx).coerceIn(0.05f, 0.95f)
                                                val rawY = (dragOffsetY + canvasPanY / canvasHeightPx).coerceIn(0.05f, 0.95f)
                                                val snappedX = if (abs(rawX - 0.5f) < 0.025f) 0.5f else rawX
                                                val snappedY = if (abs(rawY - 0.5f) < 0.025f) 0.5f else rawY
                                                snapGuideX = snappedX == 0.5f
                                                snapGuideY = snappedY == 0.5f
                                                dragOffsetX = snappedX
                                                dragOffsetY = snappedY

                                                var changedScaleOrRot = false
                                                if (abs(zoom - 1f) > 0.005f) {
                                                    liveScale = (liveScale * zoom).coerceIn(0.12f, 1.5f)
                                                    changedScaleOrRot = true
                                                }
                                                if (abs(rotationChange) > 0.15f) {
                                                    val (snappedRot, snapped) = snapRotationAngle(liveRotation + rotationChange)
                                                    liveRotation = snappedRot
                                                    activeAngleSnapped = snapped
                                                    activeRotateClipId = overlay.id
                                                    didRotate = true
                                                    changedScaleOrRot = true
                                                }
                                                if (changedScaleOrRot) {
                                                    latestOnTransformOverlayClip(trackId, overlay.id, snappedX, snappedY, liveScale, liveRotation)
                                                } else {
                                                    latestOnMoveOverlay(trackId, overlay.id, snappedX, snappedY)
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    } finally {
                                        if (isTransforming) {
                                            snapGuideX = false
                                            snapGuideY = false
                                        }
                                        if (didRotate && activeRotateClipId == overlay.id) {
                                            activeRotateClipId = null
                                        }
                                    }
                                }
                            }
                            .pointerInput(overlay.id) {
                                detectTapGestures(
                                    onTap = {
                                        snapGuideX = false
                                        snapGuideY = false
                                        latestOnSelectClipGlobal(trackId, overlay.id)
                                    }
                                )
                            }
                    ) {
                        if (overlay.isImage) {
                            AsyncImage(
                                model = Uri.parse(resolvedOverlayImageUri),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AndroidView(
                                factory = { context ->
                                    (LayoutInflater.from(context).inflate(
                                        R.layout.editor_player_view,
                                        null,
                                        false
                                    ) as PlayerView).apply {
                                        player = mediaPlayerController.overlayPlayer
                                    }
                                },
                                update = { playerView ->
                                    if (playerView.player != mediaPlayerController.overlayPlayer) {
                                        playerView.player = mediaPlayerController.overlayPlayer
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    if (isSelected && !isFullscreen && !isMaskEditing) {
                        val ovCx = (dragOffsetX + overlayAnim.offsetXFraction) * canvasWidthPx
                        val ovCy = (dragOffsetY + overlayAnim.offsetYFraction) * canvasHeightPx
                        val ovBoxW = boxW * overlayAnim.scaleMultiplier
                        val ovBoxH = boxH * overlayAnim.scaleMultiplier
                        val ovRot = liveRotation + overlayAnim.rotationDeltaDegrees
                        pendingHandlesDraw = {
                            SelectionTransformHandles(
                                clipId = overlay.id,
                                centerX = ovCx,
                                centerY = ovCy,
                                boxWidthPx = ovBoxW,
                                boxHeightPx = ovBoxH,
                                rotationDegrees = ovRot,
                                canvasWidthPx = canvasWidthPx,
                                canvasHeightPx = canvasHeightPx,
                                canvasCoords = canvasCoords,
                                isRotating = activeRotateClipId == overlay.id,
                                isAngleSnapped = activeAngleSnapped,
                                showAngleBadge = badgeClipId == overlay.id,
                                drawSelectionBorder = false,
                                deleteContentDescription = "Excluir camada",
                                onDeleteClick = {
                                    snapGuideX = false
                                    snapGuideY = false
                                    activeRotateClipId = null
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnDeleteClip(trackId, overlay.id)
                                },
                                currentScaleProvider = { liveScale },
                                currentRotationProvider = { liveRotation },
                                onRotateScaleStart = {
                                    activeRotateClipId = overlay.id
                                    activeAngleSnapped = snapRotationAngle(liveRotation).second
                                },
                                onRotateScaleUpdate = { startScale, startRotation, distRatio, deltaAngleDeg ->
                                    val nextScale = (startScale * distRatio).coerceIn(0.12f, 1.5f)
                                    val (snappedRot, snapped) = snapRotationAngle(startRotation + deltaAngleDeg)
                                    liveScale = nextScale
                                    liveRotation = snappedRot
                                    activeAngleSnapped = snapped
                                    latestOnTransformOverlayClip(trackId, overlay.id, dragOffsetX, dragOffsetY, nextScale, snappedRot)
                                },
                                onRotateScaleEnd = {
                                    if (activeRotateClipId == overlay.id) activeRotateClipId = null
                                }
                            )
                        }
                    }
                }

                // Fator de escala WYSIWYG proporcional ao canvas (mesma referência de 360px usada na exportação)
                val previewScaleFactor = (minOf(canvasWidthPx, canvasHeightPx) / 360f).coerceAtLeast(0.15f)

                // 3. Camadas de Texto estilo CapCut (arraste + pinça + rotação + alças reutilizáveis)
                activeTexts.forEach { (trackId, textOverlay) ->
                    val isSelected = textOverlay.id == selectedClipId
                    val animElapsed = (livePosUs - textOverlay.startPositionUs).coerceAtLeast(0L)
                    val animProgress = (animElapsed / 350_000f).coerceIn(0f, 1f)
                    val evalText = remember(textOverlay, livePosUs) {
                        KeyframeInterpolator.evaluateTextOverlay(textOverlay, livePosUs)
                    }

                    var posX by remember(textOverlay.id, evalText.positionX) { mutableFloatStateOf(evalText.positionX) }
                    var posY by remember(textOverlay.id, evalText.positionY) { mutableFloatStateOf(evalText.positionY) }
                    var liveScale by remember(textOverlay.id, evalText.scale) { mutableFloatStateOf(evalText.scale) }
                    var liveRotation by remember(textOverlay.id, evalText.rotation) { mutableFloatStateOf(evalText.rotation) }
                    var liveFontSize by remember(textOverlay.id, textOverlay.fontSize) { mutableFloatStateOf(textOverlay.fontSize) }
                    var textBoxSize by remember(textOverlay.id) { mutableStateOf(IntSize.Zero) }

                    val latestIsSelected by rememberUpdatedState(isSelected)
                    val latestOnMoveTextOverlay by rememberUpdatedState(onMoveTextOverlay)
                    val latestOnTransformTextOverlay by rememberUpdatedState(onTransformTextOverlay)
                    val latestOnOpenTextEditor by rememberUpdatedState(onOpenTextEditor)

                    val isTextRotating = activeRotateClipId == textOverlay.id
                    val zoomAnimMult = if (textOverlay.animation == "zoom") (0.5f + 0.5f * animProgress) else 1f
                    val effScale = (liveScale * zoomAnimMult).coerceAtLeast(0.1f)
                    val effAlpha = (if (textOverlay.animation == "fade") animProgress else 1f) * evalText.opacity.coerceIn(0f, 1f)
                    val slideOffsetY = if (textOverlay.animation == "slide") (1f - animProgress) * 40f * previewScaleFactor else 0f

                    val scaledTextFontSizeSp = with(density) {
                        (liveFontSize.coerceIn(10f, 48f) * effScale * previewScaleFactor).toSp()
                    }
                    val textMaxWidthDp = with(density) { (canvasWidthPx * 0.85f).toDp() }
                    val textPadXDp = with(density) { (14f * previewScaleFactor).coerceAtLeast(3f).toDp() }
                    val textPadYDp = with(density) { (8f * previewScaleFactor).coerceAtLeast(2f).toDp() }
                    val textCornerDp = with(density) { (10f * previewScaleFactor).coerceAtLeast(3f).toDp() }
                    val textBorderDp = (1.5f * previewScaleFactor).coerceIn(1f, 2f).dp
                    val selectionBorderColor = if (isTextRotating && activeAngleSnapped) Color(0xFF00D8F5) else Color.White

                    val textColor = parseComposeColor(textOverlay.color, Color.White)
                    val bgColor = textOverlay.backgroundColor?.let { parseComposeColor(it, Color.Transparent) } ?: Color.Transparent

                    val cx = posX * canvasWidthPx
                    val cy = posY * canvasHeightPx + slideOffsetY

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .onSizeChanged { textBoxSize = it }
                            .offset {
                                IntOffset(
                                    x = (cx - textBoxSize.width / 2f).roundToInt(),
                                    y = (cy - textBoxSize.height / 2f).roundToInt()
                                )
                            }
                            .widthIn(max = textMaxWidthDp)
                            .graphicsLayer {
                                alpha = effAlpha.coerceIn(0f, 1f)
                                rotationZ = liveRotation
                            }
                            .clip(RoundedCornerShape(textCornerDp))
                            .background(bgColor)
                            .then(
                                if (isSelected && !isFullscreen) {
                                    Modifier.border(textBorderDp, selectionBorderColor, RoundedCornerShape(textCornerDp))
                                } else {
                                    Modifier
                                }
                            )
                            .pointerInput(textOverlay.id, canvasWidthPx, canvasHeightPx) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    val touchSlop = viewConfiguration.touchSlop
                                    var totalPan = Offset.Zero
                                    var isTransforming = false
                                    var didRotate = false
                                    try {
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            if (pressedCount == 0) break

                                            val pan = event.calculatePan()
                                            val zoom = event.calculateZoom()
                                            val rotationChange = event.calculateRotation()

                                            totalPan += pan
                                            if (!isTransforming) {
                                                val movedPastSlop = totalPan.getDistance() > touchSlop
                                                val multiTouch = pressedCount >= 2 && (abs(zoom - 1f) > 0.01f || abs(rotationChange) > 0.5f)
                                                if (movedPastSlop || multiTouch) {
                                                    isTransforming = true
                                                    if (!latestIsSelected) {
                                                        latestOnSelectClipGlobal(trackId, textOverlay.id)
                                                    }
                                                }
                                            }

                                            if (isTransforming) {
                                                event.changes.forEach { it.consume() }
                                                val curRad = Math.toRadians(liveRotation.toDouble())
                                                val c = kotlin.math.cos(curRad).toFloat()
                                                val s = kotlin.math.sin(curRad).toFloat()
                                                val canvasPanX = pan.x * c - pan.y * s
                                                val canvasPanY = pan.x * s + pan.y * c

                                                val rawX = (posX + canvasPanX / canvasWidthPx).coerceIn(0.05f, 0.95f)
                                                val rawY = (posY + canvasPanY / canvasHeightPx).coerceIn(0.05f, 0.95f)
                                                val snappedX = if (abs(rawX - 0.5f) < 0.025f) 0.5f else rawX
                                                val snappedY = if (abs(rawY - 0.5f) < 0.025f) 0.5f else rawY
                                                snapGuideX = snappedX == 0.5f
                                                snapGuideY = snappedY == 0.5f
                                                posX = snappedX
                                                posY = snappedY

                                                var changedScaleOrRot = false
                                                if (abs(zoom - 1f) > 0.005f) {
                                                    liveScale = (liveScale * zoom).coerceIn(0.25f, 3.0f)
                                                    changedScaleOrRot = true
                                                }
                                                if (abs(rotationChange) > 0.15f) {
                                                    val (snappedRot, snapped) = snapRotationAngle(liveRotation + rotationChange)
                                                    liveRotation = snappedRot
                                                    activeAngleSnapped = snapped
                                                    activeRotateClipId = textOverlay.id
                                                    didRotate = true
                                                    changedScaleOrRot = true
                                                }

                                                if (changedScaleOrRot) {
                                                    latestOnTransformTextOverlay(trackId, textOverlay.id, snappedX, snappedY, liveScale, liveRotation)
                                                } else {
                                                    latestOnMoveTextOverlay(trackId, textOverlay.id, snappedX, snappedY)
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    } finally {
                                        if (isTransforming) {
                                            snapGuideX = false
                                            snapGuideY = false
                                        }
                                        if (didRotate && activeRotateClipId == textOverlay.id) {
                                            activeRotateClipId = null
                                        }
                                    }
                                }
                            }
                            .pointerInput(textOverlay.id) {
                                detectTapGestures(
                                    onTap = {
                                        snapGuideX = false
                                        snapGuideY = false
                                        if (latestIsSelected) {
                                            latestOnOpenTextEditor(trackId, textOverlay.id)
                                        } else {
                                            latestOnSelectClipGlobal(trackId, textOverlay.id)
                                        }
                                    },
                                    onDoubleTap = {
                                        snapGuideX = false
                                        snapGuideY = false
                                        latestOnSelectClipGlobal(trackId, textOverlay.id)
                                        latestOnOpenTextEditor(trackId, textOverlay.id)
                                    }
                                )
                            }
                            .padding(horizontal = textPadXDp, vertical = textPadYDp)
                    ) {
                        val cloudTextShadow = remember(textOverlay.shadowColor, textOverlay.strokeColor) {
                            val glowHex = textOverlay.shadowColor ?: textOverlay.strokeColor
                            glowHex?.let {
                                androidx.compose.ui.graphics.Shadow(
                                    color = parseComposeColor(it, Color.Black),
                                    offset = Offset(0f, 0f),
                                    blurRadius = if (textOverlay.shadowColor != null) 14f else 4f
                                )
                            }
                        }
                        Text(
                            text = textOverlay.content,
                            color = textColor,
                            fontSize = scaledTextFontSizeSp,
                            lineHeight = scaledTextFontSizeSp * 1.18f,
                            fontFamily = parseComposeFontFamily(textOverlay.fontFamily),
                            fontWeight = if (textOverlay.fontFamily == "bold") FontWeight.ExtraBold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            style = if (cloudTextShadow != null) TextStyle(shadow = cloudTextShadow) else TextStyle.Default
                        )
                    }

                    if (isSelected && !isFullscreen && textBoxSize != IntSize.Zero) {
                        pendingHandlesDraw = {
                            SelectionTransformHandles(
                                clipId = textOverlay.id,
                                centerX = cx,
                                centerY = cy,
                                boxWidthPx = textBoxSize.width.toFloat(),
                                boxHeightPx = textBoxSize.height.toFloat(),
                                rotationDegrees = liveRotation,
                                canvasWidthPx = canvasWidthPx,
                                canvasHeightPx = canvasHeightPx,
                                canvasCoords = canvasCoords,
                                isRotating = activeRotateClipId == textOverlay.id,
                                isAngleSnapped = activeAngleSnapped,
                                showAngleBadge = badgeClipId == textOverlay.id,
                                drawSelectionBorder = false,
                                deleteContentDescription = "Excluir texto",
                                onDeleteClick = {
                                    snapGuideX = false
                                    snapGuideY = false
                                    activeRotateClipId = null
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnDeleteTextOverlay(trackId, textOverlay.id)
                                },
                                currentScaleProvider = { liveScale },
                                currentRotationProvider = { liveRotation },
                                onRotateScaleStart = {
                                    activeRotateClipId = textOverlay.id
                                    activeAngleSnapped = snapRotationAngle(liveRotation).second
                                },
                                onRotateScaleUpdate = { startScale, startRotation, distRatio, deltaAngleDeg ->
                                    val nextScale = (startScale * distRatio).coerceIn(0.25f, 3.0f)
                                    val (snappedRot, snapped) = snapRotationAngle(startRotation + deltaAngleDeg)
                                    liveScale = nextScale
                                    liveRotation = snappedRot
                                    activeAngleSnapped = snapped
                                    latestOnTransformTextOverlay(trackId, textOverlay.id, posX, posY, nextScale, snappedRot)
                                },
                                onRotateScaleEnd = {
                                    if (activeRotateClipId == textOverlay.id) activeRotateClipId = null
                                }
                            )
                        }
                    }
                }

                // 4. Legendas estilo CapCut (escala WYSIWYG + arraste vertical + pinça + rotação + alças estilo CapCut)
                activeSubtitles.forEach { (trackId, subtitle) ->
                    val isSelected = subtitle.id == selectedClipId
                    val elapsedUs = (livePosUs - subtitle.startPositionUs).coerceAtLeast(0L)
                    val animProgress = (elapsedUs / 240_000f).coerceIn(0f, 1f)
                    val subAlpha = if (subtitle.animation == "fade") animProgress else 1f
                    val subScale = if (subtitle.animation == "bounce") {
                        0.72f + 0.28f * kotlin.math.sin(animProgress * kotlin.math.PI.toFloat() * 0.65f) /
                            kotlin.math.sin(kotlin.math.PI.toFloat() * 0.65f)
                    } else 1f

                    var liveSubFontSize by remember(subtitle.id) {
                        mutableFloatStateOf(subtitle.fontSize.coerceIn(6f, 56f))
                    }
                    var liveSubPosY by remember(subtitle.id) {
                        mutableFloatStateOf(subtitle.positionY.coerceIn(0.08f, 0.94f))
                    }
                    var liveSubRotation by remember(subtitle.id) {
                        mutableFloatStateOf(subtitle.rotation.coerceIn(-180f, 180f))
                    }
                    var subBoxSize by remember(subtitle.id) { mutableStateOf(IntSize.Zero) }
                    LaunchedEffect(subtitle.fontSize) {
                        liveSubFontSize = subtitle.fontSize.coerceIn(6f, 56f)
                    }
                    LaunchedEffect(subtitle.positionY) {
                        liveSubPosY = subtitle.positionY.coerceIn(0.08f, 0.94f)
                    }
                    LaunchedEffect(subtitle.rotation) {
                        liveSubRotation = subtitle.rotation.coerceIn(-180f, 180f)
                    }

                    val latestIsSubSelected by rememberUpdatedState(isSelected)
                    val latestOnTransformSubtitle by rememberUpdatedState(onTransformSubtitle)
                    val latestOnOpenSubtitleEditor by rememberUpdatedState(onOpenSubtitleEditor)

                    val isSubRotating = activeRotateClipId == subtitle.id
                    val subBorderColor = if (isSubRotating && activeAngleSnapped) Color(0xFF00D8F5) else Color.White

                    val scaledFontSizeSp = with(density) {
                        (liveSubFontSize.coerceIn(6f, 56f) * subScale * previewScaleFactor).toSp()
                    }
                    val scaledPopFontSizeSp = with(density) {
                        (liveSubFontSize.coerceIn(6f, 56f) * 1.16f * subScale * previewScaleFactor).toSp()
                    }
                    val maxSubWidthDp = with(density) { (canvasWidthPx * 0.88f).toDp() }
                    val padXDp = with(density) { (14f * previewScaleFactor).coerceAtLeast(4f).toDp() }
                    val padYDp = with(density) { (6f * previewScaleFactor).coerceAtLeast(2f).toDp() }
                    val cornerDp = with(density) { (10f * previewScaleFactor).coerceAtLeast(4f).toDp() }
                    val shadowOffsetPx = (2f * previewScaleFactor).coerceAtLeast(0.8f)
                    val shadowBlurPx = (4f * previewScaleFactor).coerceAtLeast(1.5f)

                    val baseColor = parseComposeColor(subtitle.color, Color.White)
                    val highlightColor = parseComposeColor(subtitle.highlightColor, Color(0xFFFFE600))
                    val bgColor = parseComposeColor(subtitle.backgroundColor, Color.Black.copy(alpha = 0.72f))
                    val strokeShadow = subtitle.strokeColor?.let { hex ->
                        Shadow(
                            color = parseComposeColor(hex, Color.Black),
                            offset = Offset(shadowOffsetPx, shadowOffsetPx),
                            blurRadius = shadowBlurPx
                        )
                    }

                    val annotatedCaption = remember(subtitle, elapsedUs, baseColor, highlightColor, scaledPopFontSizeSp) {
                        val useDynamic = (subtitle.animation == "karaoke" || subtitle.animation == "pop") &&
                            subtitle.words.isNotEmpty()
                        buildAnnotatedString {
                            if (!useDynamic) {
                                append(subtitle.text)
                            } else {
                                subtitle.words.forEachIndexed { idx, w ->
                                    if (idx > 0) append(" ")
                                    val isCurrentWord = elapsedUs >= w.startOffsetUs && elapsedUs <= w.endOffsetUs
                                    val isSpoken = elapsedUs >= w.startOffsetUs
                                    val wordStyle = when {
                                        isCurrentWord && subtitle.animation == "pop" -> SpanStyle(
                                            color = highlightColor,
                                            fontSize = scaledPopFontSizeSp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        isCurrentWord -> SpanStyle(
                                            color = highlightColor,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        isSpoken -> SpanStyle(
                                            color = baseColor.copy(alpha = 0.95f)
                                        )
                                        else -> SpanStyle(
                                            color = baseColor.copy(alpha = 0.80f)
                                        )
                                    }
                                    withStyle(wordStyle) {
                                        append(w.text)
                                    }
                                }
                            }
                        }
                    }

                    val subCx = canvasWidthPx / 2f
                    val subCy = liveSubPosY * canvasHeightPx
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .onSizeChanged { subBoxSize = it }
                            .offset {
                                IntOffset(
                                    x = (subCx - subBoxSize.width / 2f).roundToInt(),
                                    y = (subCy - subBoxSize.height / 2f).roundToInt()
                                )
                            }
                            .widthIn(max = maxSubWidthDp)
                            .graphicsLayer {
                                alpha = subAlpha
                                rotationZ = liveSubRotation
                            }
                            .clip(RoundedCornerShape(cornerDp))
                            .background(bgColor)
                            .then(
                                if (isSelected && !isFullscreen) Modifier.border(1.5.dp, subBorderColor, RoundedCornerShape(cornerDp))
                                else Modifier
                            )
                            .pointerInput(subtitle.id, canvasWidthPx, canvasHeightPx) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    val touchSlop = viewConfiguration.touchSlop
                                    var totalPan = Offset.Zero
                                    var isTransforming = false
                                    var didRotate = false
                                    try {
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            if (pressedCount == 0) break

                                            val pan = event.calculatePan()
                                            val zoom = event.calculateZoom()
                                            val rotationChange = event.calculateRotation()
                                            totalPan += pan
                                            if (!isTransforming) {
                                                val movedPastSlop = totalPan.getDistance() > touchSlop
                                                val multiTouch = pressedCount >= 2 && (abs(zoom - 1f) > 0.008f || abs(rotationChange) > 0.4f)
                                                if (movedPastSlop || multiTouch) {
                                                    isTransforming = true
                                                    if (!latestIsSubSelected) {
                                                        latestOnSelectClipGlobal(trackId, subtitle.id)
                                                    }
                                                }
                                            }
                                            if (isTransforming) {
                                                event.changes.forEach { it.consume() }
                                                val curRad = Math.toRadians(liveSubRotation.toDouble())
                                                val c = kotlin.math.cos(curRad).toFloat()
                                                val s = kotlin.math.sin(curRad).toFloat()
                                                val canvasPanY = pan.x * s + pan.y * c

                                                var changedSize: Float? = null
                                                var changedPosY: Float? = null
                                                var changedRot: Float? = null
                                                if (abs(canvasPanY) > 0.4f) {
                                                    val rawY = (liveSubPosY + canvasPanY / canvasHeightPx).coerceIn(0.08f, 0.94f)
                                                    val snappedY = if (abs(rawY - 0.5f) < 0.02f) 0.5f else rawY
                                                    snapGuideY = snappedY == 0.5f
                                                    liveSubPosY = snappedY
                                                    changedPosY = snappedY
                                                }
                                                if (abs(zoom - 1f) > 0.005f) {
                                                    val nextSize = (liveSubFontSize * zoom).coerceIn(6f, 56f)
                                                    liveSubFontSize = nextSize
                                                    changedSize = nextSize
                                                }
                                                if (abs(rotationChange) > 0.15f) {
                                                    val (snappedRot, snapped) = snapRotationAngle(liveSubRotation + rotationChange)
                                                    liveSubRotation = snappedRot
                                                    activeAngleSnapped = snapped
                                                    activeRotateClipId = subtitle.id
                                                    didRotate = true
                                                    changedRot = snappedRot
                                                }
                                                if (changedSize != null || changedPosY != null || changedRot != null) {
                                                    latestOnTransformSubtitle(trackId, subtitle.id, changedSize, changedPosY, changedRot)
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    } finally {
                                        if (isTransforming) {
                                            snapGuideY = false
                                        }
                                        if (didRotate && activeRotateClipId == subtitle.id) {
                                            activeRotateClipId = null
                                        }
                                    }
                                }
                            }
                            .pointerInput(subtitle.id, trackId) {
                                detectTapGestures(
                                    onTap = {
                                        snapGuideY = false
                                        if (latestIsSubSelected) {
                                            latestOnOpenSubtitleEditor(trackId, subtitle.id)
                                        } else {
                                            latestOnSelectClipGlobal(trackId, subtitle.id)
                                        }
                                    },
                                    onDoubleTap = {
                                        snapGuideY = false
                                        latestOnSelectClipGlobal(trackId, subtitle.id)
                                        latestOnOpenSubtitleEditor(trackId, subtitle.id)
                                    }
                                )
                            }
                            .padding(horizontal = padXDp, vertical = padYDp)
                    ) {
                        Text(
                            text = annotatedCaption,
                            color = baseColor,
                            fontSize = scaledFontSizeSp,
                            lineHeight = with(density) {
                                (liveSubFontSize.coerceIn(6f, 56f) * 1.24f * subScale * previewScaleFactor).toSp()
                            },
                            fontFamily = parseComposeFontFamily(subtitle.fontFamily),
                            fontWeight = if (subtitle.fontFamily == "bold") FontWeight.ExtraBold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            style = TextStyle(shadow = strokeShadow)
                        )
                    }

                    if (isSelected && !isFullscreen && subBoxSize != IntSize.Zero) {
                        pendingHandlesDraw = {
                            SelectionTransformHandles(
                                clipId = subtitle.id,
                                centerX = subCx,
                                centerY = subCy,
                                boxWidthPx = subBoxSize.width.toFloat(),
                                boxHeightPx = subBoxSize.height.toFloat(),
                                rotationDegrees = liveSubRotation,
                                canvasWidthPx = canvasWidthPx,
                                canvasHeightPx = canvasHeightPx,
                                canvasCoords = canvasCoords,
                                isRotating = activeRotateClipId == subtitle.id,
                                isAngleSnapped = activeAngleSnapped,
                                showAngleBadge = badgeClipId == subtitle.id,
                                drawSelectionBorder = false,
                                deleteContentDescription = "Excluir legenda",
                                onDeleteClick = {
                                    snapGuideX = false
                                    snapGuideY = false
                                    activeRotateClipId = null
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnDeleteClip(trackId, subtitle.id)
                                },
                                currentScaleProvider = { liveSubFontSize },
                                currentRotationProvider = { liveSubRotation },
                                onRotateScaleStart = {
                                    activeRotateClipId = subtitle.id
                                    activeAngleSnapped = snapRotationAngle(liveSubRotation).second
                                },
                                onRotateScaleUpdate = { startFontSize, startRotation, distRatio, deltaAngleDeg ->
                                    val nextFontSize = (startFontSize * distRatio).coerceIn(6f, 56f)
                                    val (snappedRot, snapped) = snapRotationAngle(startRotation + deltaAngleDeg)
                                    liveSubFontSize = nextFontSize
                                    liveSubRotation = snappedRot
                                    activeAngleSnapped = snapped
                                    latestOnTransformSubtitle(trackId, subtitle.id, nextFontSize, null, snappedRot)
                                },
                                onRotateScaleEnd = {
                                    if (activeRotateClipId == subtitle.id) activeRotateClipId = null
                                }
                            )
                        }
                    }
                }

                // 4.5. Alças flutuantes estilo CapCut sempre por cima de todas as camadas (vídeo, camada, texto e legenda)
                pendingHandlesDraw?.invoke()

                // 5. Linhas guia de alinhamento central (estilo CapCut)
                if (snapGuideX || snapGuideY) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        if (snapGuideX) {
                            drawLine(
                                color = Color(0xFF00D8F5),
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dash
                            )
                        }
                        if (snapGuideY) {
                            drawLine(
                                color = Color(0xFF00D8F5),
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dash
                            )
                        }
                    }
                }

                // 6. Overlay interativo de Máscara (arraste / pinça / rotação diretamente no vídeo)
                if (isMaskEditing && maskTargetClip != null && maskTargetClip.isActive() && !isFullscreen) {
                    val latestMask by rememberUpdatedState(maskTargetClip)
                    val latestOnUpdateMask by rememberUpdatedState(onUpdateMask)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(maskTargetClip.type, canvasWidthPx, canvasHeightPx) {
                                detectTransformGestures { _, pan, zoom, rotationChange ->
                                    val cur = latestMask
                                    val nextX = (cur.centerX + pan.x / canvasWidthPx).coerceIn(0.05f, 0.95f)
                                    val nextY = (cur.centerY + pan.y / canvasHeightPx).coerceIn(0.05f, 0.95f)
                                    val nextW = (cur.width * zoom).coerceIn(0.08f, 1.8f)
                                    val nextH = (cur.height * zoom).coerceIn(0.08f, 1.8f)
                                    val nextRot = ((cur.rotationDegrees + rotationChange + 180f).mod(360f) - 180f)
                                    latestOnUpdateMask(
                                        cur.copy(
                                            centerX = nextX,
                                            centerY = nextY,
                                            width = nextW,
                                            height = nextH,
                                            rotationDegrees = nextRot
                                        ).normalized()
                                    )
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val maskPath = MaskPathBuilder.buildComposeMaskPath(
                                mask = latestMask,
                                width = size.width,
                                height = size.height
                            )
                            drawPath(
                                path = maskPath,
                                color = Color(0xFF00D8F5),
                                style = Stroke(
                                    width = 1.8.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                )
                            )
                            drawCircle(
                                color = Color(0xFF00D8F5),
                                radius = 5.dp.toPx(),
                                center = Offset(
                                    latestMask.centerX * size.width,
                                    latestMask.centerY * size.height
                                )
                            )
                        }
                    }
                }

                // 7. Mira interativa de Rastreio da Câmera (modo Ponto / Objeto)
                if (isCameraTrackingPointMode && !isFullscreen) {
                    val latestAnchor by rememberUpdatedState(cameraTrackingAnchor)
                    val latestOnAnchor by rememberUpdatedState(onUpdateCameraTrackingAnchor)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(canvasWidthPx, canvasHeightPx) {
                                detectTapGestures { offset ->
                                    latestOnAnchor(
                                        (offset.x / canvasWidthPx).coerceIn(0.06f, 0.94f),
                                        (offset.y / canvasHeightPx).coerceIn(0.06f, 0.94f)
                                    )
                                }
                            }
                            .pointerInput(canvasWidthPx, canvasHeightPx) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    latestOnAnchor(
                                        (latestAnchor.first + dragAmount.x / canvasWidthPx).coerceIn(0.06f, 0.94f),
                                        (latestAnchor.second + dragAmount.y / canvasHeightPx).coerceIn(0.06f, 0.94f)
                                    )
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = latestAnchor.first * size.width
                            val cy = latestAnchor.second * size.height
                            val radius = 22.dp.toPx()
                            drawCircle(
                                color = Color(0xFF00D8F5),
                                radius = radius,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawLine(
                                color = Color(0xFF00D8F5),
                                start = Offset(cx - radius - 8.dp.toPx(), cy),
                                end = Offset(cx + radius + 8.dp.toPx(), cy),
                                strokeWidth = 1.6.dp.toPx()
                            )
                            drawLine(
                                color = Color(0xFF00D8F5),
                                start = Offset(cx, cy - radius - 8.dp.toPx()),
                                end = Offset(cx, cy + radius + 8.dp.toPx()),
                                strokeWidth = 1.6.dp.toPx()
                            )
                        }
                    }
                }
                // 7. Guias de Zona Segura Social (TikTok / Reels / Shorts)
                if (showSafeZones && !isFullscreen) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        val dangerColor = Color(0xFFFF6B6B).copy(alpha = 0.22f)
                        val guideColor = Color(0xFF00D8F5).copy(alpha = 0.72f)
                        val topLimit = size.height * 0.11f
                        val bottomLimit = size.height * 0.77f
                        val rightLimit = size.width * 0.82f

                        // Área do topo (barra de status / tabs)
                        drawRect(
                            color = dangerColor,
                            topLeft = Offset.Zero,
                            size = androidx.compose.ui.geometry.Size(size.width, topLimit)
                        )
                        // Área inferior (legenda, @usuario, música)
                        drawRect(
                            color = dangerColor,
                            topLeft = Offset(0f, bottomLimit),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height - bottomLimit)
                        )
                        // Coluna direita (like, comentários, compartilhar)
                        drawRect(
                            color = dangerColor,
                            topLeft = Offset(rightLimit, topLimit),
                            size = androidx.compose.ui.geometry.Size(size.width - rightLimit, bottomLimit - topLimit)
                        )
                        // Moldura tracejada da área segura
                        drawRect(
                            color = guideColor,
                            topLeft = Offset(6.dp.toPx(), topLimit),
                            size = androidx.compose.ui.geometry.Size(rightLimit - 6.dp.toPx(), bottomLimit - topLimit),
                            style = Stroke(width = 1.4.dp.toPx(), pathEffect = dash)
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Zona segura • Reels / TikTok",
                            color = Color(0xFF00D8F5),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // Botão Flutuante Antes / Depois ("Segure: Original")
        if (hasVisualProcessing && !isFullscreen) {
            Surface(
                color = if (isComparingOriginal) Color(0xFF00D8F5) else Color.Black.copy(alpha = 0.62f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 10.dp)
                    .border(
                        width = 0.8.dp,
                        color = if (isComparingOriginal) Color.White else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .pointerInput(activeVideoClip?.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            isComparingOriginal = true
                            try {
                                waitForUpOrCancellation()
                            } finally {
                                isComparingOriginal = false
                            }
                        }
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = "Segure para comparar com o original",
                        tint = if (isComparingOriginal) Color(0xFF061318) else Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isComparingOriginal) "Original" else "Antes",
                        color = if (isComparingOriginal) Color(0xFF061318) else Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (isBackgroundEditing && !isFullscreen) {
            Surface(
                color = Color.Black.copy(alpha = 0.60f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            ) {
                Text(
                    text = "Use os dois dedos para redimensionar o vídeo",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Controles flutuantes no modo Tela Cheia
        if (isFullscreen) {
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = formatTimeProgress(livePosUs, durationUs),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = "Sair da Tela Cheia",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Barra dedicada de Controle de Reprodução estilo CapCut (entre o Preview e a Timeline).
 * Esquerda: Contador de tempo + seletor rápido de Proporção.
 * Centro: Botão Play/Pause central.
 * Direita: Botão de Tela Cheia.
 */
@Composable
fun EditorPlayControlBar(
    isPlaying: Boolean,
    currentPositionUs: Long,
    durationUs: Long,
    aspectRatioLabel: String,
    isFullscreen: Boolean,
    playbackPositionUs: StateFlow<Long>? = null,
    keyframeTargetClip: Clip? = null,
    showKeyframeControls: Boolean = false,
    isOnKeyframe: Boolean = false,
    hasMultipleKeyframes: Boolean = false,
    isKeyframePanelOpen: Boolean = false,
    onTogglePlayPause: () -> Unit,
    onOpenAspectRatio: () -> Unit,
    onToggleKeyframe: () -> Unit = {},
    onOpenKeyframeGraph: () -> Unit = {},
    onToggleFullscreen: () -> Unit,
    showSafeZones: Boolean = false,
    onToggleSafeZones: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val morphicEnabled = LocalMorphicEnabled.current
    val haptics = LocalMorphicHaptics.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(if (morphicEnabled) Morphic.palette.surfaceLow else Color(0xFF0B0C10))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
        ) {
            // Esquerda: Contador em tempo real + Proporção
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveTimeCounterText(
                    fallbackPositionUs = currentPositionUs,
                    durationUs = durationUs,
                    playbackPositionUs = playbackPositionUs
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (morphicEnabled) Morphic.palette.surface else Color(0xFF14161D),
                    border = androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        if (morphicEnabled) Morphic.palette.outline else Color(0xFF232634)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                            onOpenAspectRatio()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = "Proporção",
                            tint = Color(0xFF00D8F5),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = aspectRatioLabel,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Centro: Play / Pause Central
            IconButton(
                onClick = {
                    if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                    onTogglePlayPause()
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                    tint = Color.White,
                    modifier = Modifier.size(27.dp)
                )
            }

            // Direita: Gráficos (Curva) + Quadro-Chave (losango +/-) estilo CapCut + Tela Cheia
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LiveKeyframeControls(
                    keyframeTargetClip = keyframeTargetClip,
                    playbackPositionUs = playbackPositionUs,
                    fallbackShowControls = showKeyframeControls,
                    fallbackIsOnKeyframe = isOnKeyframe,
                    fallbackHasMultiple = hasMultipleKeyframes,
                    isKeyframePanelOpen = isKeyframePanelOpen,
                    onToggleKeyframe = {
                        if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                        onToggleKeyframe()
                    },
                    onOpenKeyframeGraph = onOpenKeyframeGraph
                )

                IconButton(
                    onClick = {
                        if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                        onToggleSafeZones()
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridGoldenratio,
                        contentDescription = if (showSafeZones) "Ocultar zona segura" else "Mostrar zona segura Reels/TikTok",
                        tint = if (showSafeZones) Color(0xFF00D8F5) else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        if (morphicEnabled) haptics.perform(MorphicHapticEvent.Selection)
                        onToggleFullscreen()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullscreen) "Sair da Tela Cheia" else "Visualizar em Tela Cheia",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.8.dp)
                .background(if (morphicEnabled) Morphic.palette.outline else Color(0xFF1A1C24))
        )
    }
}

@Composable
private fun LiveTimeCounterText(
    fallbackPositionUs: Long,
    durationUs: Long,
    playbackPositionUs: StateFlow<Long>?
) {
    val livePosUs by if (playbackPositionUs != null) {
        playbackPositionUs.collectAsStateWithLifecycle()
    } else {
        rememberUpdatedState(fallbackPositionUs)
    }
    Text(
        text = formatTimeProgress(livePosUs, durationUs),
        color = Color.White.copy(alpha = 0.88f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}

@Composable
private fun LiveKeyframeControls(
    keyframeTargetClip: Clip?,
    playbackPositionUs: StateFlow<Long>?,
    fallbackShowControls: Boolean,
    fallbackIsOnKeyframe: Boolean,
    fallbackHasMultiple: Boolean,
    isKeyframePanelOpen: Boolean,
    onToggleKeyframe: () -> Unit,
    onOpenKeyframeGraph: () -> Unit
) {
    if (keyframeTargetClip != null && playbackPositionUs != null) {
        val livePosUs by playbackPositionUs.collectAsStateWithLifecycle()
        val isInside = livePosUs >= keyframeTargetClip.startPositionUs &&
            livePosUs <= keyframeTargetClip.endPositionUs
        if (isInside) {
            val localUs = (livePosUs - keyframeTargetClip.startPositionUs)
                .coerceIn(0L, keyframeTargetClip.durationUs)
            val isOnKf = KeyframeInterpolator.findKeyframeNear(keyframeTargetClip.clipKeyframes, localUs) != null
            val hasMulti = keyframeTargetClip.clipKeyframes.size >= 2
            if (hasMulti) {
                CapCutGraphButton(
                    isActive = isKeyframePanelOpen,
                    onClick = onOpenKeyframeGraph
                )
            }
            CapCutKeyframeButton(
                isOnKeyframe = isOnKf,
                onClick = onToggleKeyframe
            )
        }
    } else if (fallbackShowControls) {
        if (fallbackHasMultiple) {
            CapCutGraphButton(
                isActive = isKeyframePanelOpen,
                onClick = onOpenKeyframeGraph
            )
        }
        CapCutKeyframeButton(
            isOnKeyframe = fallbackIsOnKeyframe,
            onClick = onToggleKeyframe
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EditorVideoPreviewPreview() {
    val mockController = object : MediaPlayerController {
        override val currentPositionUs: StateFlow<Long> = MutableStateFlow(4_000_000L)
        override val durationUs: StateFlow<Long> = MutableStateFlow(18_000_000L)
        override val isPlaying: StateFlow<Boolean> = MutableStateFlow(false)
        override fun initialize() {}
        override fun play() {}
        override fun pause() {}
        override fun seekTo(positionUs: Long) {}
        override fun setMediaItems(uris: List<String>) {}
        override fun release() {}
    }

    FPeditTheme(darkTheme = true) {
        EditorVideoPreview(
            mediaPlayerController = mockController,
            project = null,
            isPlaying = false,
            currentPositionUs = 4_000_000L,
            durationUs = 18_000_000L,
            selectedClipId = null,
            onTogglePlayPause = {}
        )
    }
}

@Composable
private fun rememberVideoMatteBitmap(
    matteUri: String?,
    localSourceUs: Long
): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(matteUri) { mutableStateOf<Bitmap?>(null) }
    val holder = remember(matteUri) {
        object {
            var retriever: MediaMetadataRetriever? = null
        }
    }
    DisposableEffect(matteUri) {
        onDispose {
            runCatching { holder.retriever?.release() }
            holder.retriever = null
        }
    }

    val frameBucket = (localSourceUs.coerceAtLeast(0L) / 66_000L)
    LaunchedEffect(matteUri, frameBucket) {
        if (matteUri.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            try {
                val ret = holder.retriever ?: MediaMetadataRetriever().also {
                    val uri = Uri.parse(matteUri)
                    if (uri.scheme == "content" || uri.scheme == "file") {
                        it.setDataSource(context, uri)
                    } else {
                        it.setDataSource(matteUri)
                    }
                    holder.retriever = it
                }
                ret.getFrameAtTime(frameBucket * 66_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: ret.getFrameAtTime(frameBucket * 66_000L, MediaMetadataRetriever.OPTION_CLOSEST)
            } catch (_: Exception) {
                null
            }
        }
        if (decoded != null) {
            bitmap = decoded
        }
    }
    return bitmap
}

private fun buildChromaKeyRenderEffect(
    config: BackgroundRemovalConfig
): AndroidRenderEffect? {
    if (config.mode != BackgroundRemovalMode.CHROMA_KEY) return null
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    val colorInt = try {
        AndroidColor.parseColor(config.chromaColorHex)
    } catch (_: Exception) {
        AndroidColor.GREEN
    }
    val keyR = AndroidColor.red(colorInt) / 255f
    val keyG = AndroidColor.green(colorInt) / 255f
    val keyB = AndroidColor.blue(colorInt) / 255f

    return try {
        val shader = RuntimeShader(CHROMA_KEY_AGSL)
        shader.setFloatUniform("uKeyColor", keyR, keyG, keyB)
        shader.setFloatUniform("uSimilarity", config.chromaSimilarity.coerceIn(0.05f, 0.85f))
        shader.setFloatUniform("uSmoothness", config.chromaSmoothness.coerceIn(0.01f, 0.50f))
        shader.setFloatUniform("uInvert", if (config.invertCutout) 1f else 0f)
        AndroidRenderEffect.createRuntimeShaderEffect(shader, "uContent")
    } catch (_: Exception) {
        null
    }
}

private fun Modifier.applyClipMaskAndCutout(
    mask: ClipMask,
    bgRemoval: BackgroundRemovalConfig,
    matteBitmap: Bitmap?
): Modifier {
    val hasMatte = bgRemoval.mode == BackgroundRemovalMode.AUTO_CUTOUT && matteBitmap != null
    if (!mask.isActive() && !hasMatte) return this

    return this
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            if (hasMatte && matteBitmap != null && !matteBitmap.isRecycled) {
                val mattePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = LUMA_TO_ALPHA_FILTER
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                }
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawBitmap(
                        matteBitmap,
                        null,
                        android.graphics.RectF(0f, 0f, size.width, size.height),
                        mattePaint
                    )
                }
            }
            if (mask.isActive()) {
                val path = MaskPathBuilder.buildAndroidMaskPath(mask, size.width, size.height)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.WHITE
                    if (mask.feather > 0.005f) {
                        val blurRadius = (mask.feather * minOf(size.width, size.height) * 0.16f).coerceIn(1f, 80f)
                        maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
                    }
                    xfermode = PorterDuffXfermode(
                        if (mask.inverted) PorterDuff.Mode.DST_OUT else PorterDuff.Mode.DST_IN
                    )
                }
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawPath(path, maskPaint)
                }
            }
        }
}

private val LUMA_TO_ALPHA_FILTER = ColorMatrixColorFilter(
    floatArrayOf(
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f,
        0.299f, 0.587f, 0.114f, 0f, 0f
    )
)

private const val CHROMA_KEY_AGSL = """
    uniform shader uContent;
    uniform float3 uKeyColor;
    uniform float uSimilarity;
    uniform float uSmoothness;
    uniform float uInvert;

    half4 main(float2 fragCoord) {
        half4 c = uContent.eval(fragCoord);
        float3 rgb = float3(c.rgb);
        float keyCb = -0.169 * uKeyColor.r - 0.331 * uKeyColor.g + 0.500 * uKeyColor.b;
        float keyCr = 0.500 * uKeyColor.r - 0.419 * uKeyColor.g - 0.081 * uKeyColor.b;
        float cb = -0.169 * rgb.r - 0.331 * rgb.g + 0.500 * rgb.b;
        float cr = 0.500 * rgb.r - 0.419 * rgb.g - 0.081 * rgb.b;
        float dist = distance(float2(cb, cr), float2(keyCb, keyCr)) + 0.25 * abs(dot(rgb - uKeyColor, float3(0.299, 0.587, 0.114)));
        float alpha = smoothstep(uSimilarity, uSimilarity + uSmoothness, dist);
        if (uInvert > 0.5) {
            alpha = 1.0 - alpha;
        }
        return half4(c.rgb * alpha, c.a * alpha);
    }
"""

private fun snapRotationAngle(rawDegrees: Float, thresholdDeg: Float = 3.5f): Pair<Float, Boolean> {
    val normalized = ((rawDegrees + 180f).mod(360f) - 180f)
    val cardinalAngles = floatArrayOf(0f, 90f, -90f, 180f, -180f)
    for (target in cardinalAngles) {
        if (abs(normalized - target) <= thresholdDeg) {
            return (if (target == -180f) 180f else target) to true
        }
    }
    return normalized to false
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.SelectionTransformHandles(
    clipId: String,
    centerX: Float,
    centerY: Float,
    boxWidthPx: Float,
    boxHeightPx: Float,
    rotationDegrees: Float,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    canvasCoords: LayoutCoordinates?,
    isRotating: Boolean,
    isAngleSnapped: Boolean,
    showAngleBadge: Boolean,
    drawSelectionBorder: Boolean,
    borderCornerRadiusDp: androidx.compose.ui.unit.Dp = 6.dp,
    deleteContentDescription: String,
    onDeleteClick: () -> Unit,
    currentScaleProvider: () -> Float,
    currentRotationProvider: () -> Float,
    onRotateScaleStart: () -> Unit,
    onRotateScaleUpdate: (startScale: Float, startRotation: Float, distRatio: Float, deltaAngleDeg: Float) -> Unit,
    onRotateScaleEnd: () -> Unit
) {
    val density = LocalDensity.current
    var rotateHandleCoords by remember(clipId) { mutableStateOf<LayoutCoordinates?>(null) }

    val latestCanvasCoords by rememberUpdatedState(canvasCoords)
    val latestCenterX by rememberUpdatedState(centerX)
    val latestCenterY by rememberUpdatedState(centerY)
    val latestOnDelete by rememberUpdatedState(onDeleteClick)
    val latestScaleProvider by rememberUpdatedState(currentScaleProvider)
    val latestRotationProvider by rememberUpdatedState(currentRotationProvider)
    val latestOnStart by rememberUpdatedState(onRotateScaleStart)
    val latestOnUpdate by rememberUpdatedState(onRotateScaleUpdate)
    val latestOnEnd by rememberUpdatedState(onRotateScaleEnd)

    val hw = (boxWidthPx / 2f).coerceAtLeast(1f)
    val hh = (boxHeightPx / 2f).coerceAtLeast(1f)
    val rotRad = Math.toRadians(rotationDegrees.toDouble())
    val cosR = kotlin.math.cos(rotRad).toFloat()
    val sinR = kotlin.math.sin(rotRad).toFloat()
    fun rotatedCorner(lx: Float, ly: Float): Offset = Offset(
        x = centerX + lx * cosR - ly * sinR,
        y = centerY + lx * sinR + ly * cosR
    )

    val borderColor = if (isRotating && isAngleSnapped) Color(0xFF00D8F5) else Color.White

    // Borda de seleção nítida (espessura constante em qualquer nível de zoom) + guia angular ciano
    if (drawSelectionBorder || (isRotating && isAngleSnapped)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isRotating && isAngleSnapped) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                val isVerticalSnap = abs(abs(rotationDegrees) - 90f) < 5f
                if (isVerticalSnap) {
                    val x = centerX.coerceIn(0f, size.width)
                    drawLine(
                        color = Color(0xFF00D8F5),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dash
                    )
                } else {
                    val y = centerY.coerceIn(0f, size.height)
                    drawLine(
                        color = Color(0xFF00D8F5),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dash
                    )
                }
            }
            if (drawSelectionBorder) {
                val cornerPx = borderCornerRadiusDp.toPx()
                val strokePx = 1.6.dp.toPx()
                rotate(degrees = rotationDegrees, pivot = Offset(centerX, centerY)) {
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(centerX - hw, centerY - hh),
                        size = Size(hw * 2f, hh * 2f),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
    }

    val handleTouchDp = 38.dp
    val handleVisualDp = 24.dp
    val handleHalfTouchPx = with(density) { (handleTouchDp / 2f).toPx() }
    val handlePadEdgePx = with(density) { 14.dp.toPx() }

    val topLeftCorner = rotatedCorner(-hw, -hh)
    val bottomRightCorner = rotatedCorner(hw, hh)

    val maxX = (canvasWidthPx - handlePadEdgePx).coerceAtLeast(handlePadEdgePx)
    val maxY = (canvasHeightPx - handlePadEdgePx).coerceAtLeast(handlePadEdgePx)
    val deleteCenterX = topLeftCorner.x.coerceIn(handlePadEdgePx, maxX)
    val deleteCenterY = topLeftCorner.y.coerceIn(handlePadEdgePx, maxY)
    val resizeCenterX = bottomRightCorner.x.coerceIn(handlePadEdgePx, maxX)
    val resizeCenterY = bottomRightCorner.y.coerceIn(handlePadEdgePx, maxY)

    // Botão circular × (canto superior esquerdo) para excluir
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    x = (deleteCenterX - handleHalfTouchPx).roundToInt(),
                    y = (deleteCenterY - handleHalfTouchPx).roundToInt()
                )
            }
            .size(handleTouchDp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                latestOnDelete()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(handleVisualDp)
                .clip(CircleShape)
                .background(Color(0xE8161A1E))
                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = deleteContentDescription,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }

    // Alça circular (canto inferior direito) para redimensionar e girar com 1 dedo ao redor do centro
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    x = (resizeCenterX - handleHalfTouchPx).roundToInt(),
                    y = (resizeCenterY - handleHalfTouchPx).roundToInt()
                )
            }
            .size(handleTouchDp)
            .onGloballyPositioned { rotateHandleCoords = it }
            .pointerInput(clipId, canvasWidthPx, canvasHeightPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    val centerAtStart = Offset(latestCenterX, latestCenterY)
                    val pStart = latestCanvasCoords
                    val hStart = rotateHandleCoords
                    val startFinger = if (pStart?.isAttached == true && hStart?.isAttached == true) {
                        pStart.localPositionOf(hStart, down.position)
                    } else {
                        Offset(resizeCenterX, resizeCenterY)
                    }
                    val startDist = kotlin.math.hypot(
                        startFinger.x - centerAtStart.x,
                        startFinger.y - centerAtStart.y
                    ).coerceAtLeast(18f)
                    val startAngleDeg = Math.toDegrees(
                        kotlin.math.atan2(
                            (startFinger.y - centerAtStart.y).toDouble(),
                            (startFinger.x - centerAtStart.x).toDouble()
                        )
                    ).toFloat()
                    val startScale = latestScaleProvider()
                    val startRotation = latestRotationProvider()
                    latestOnStart()

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) break
                            change.consume()

                            val pCur = latestCanvasCoords
                            val hCur = rotateHandleCoords
                            if (pCur?.isAttached == true && hCur?.isAttached == true) {
                                val curFinger = pCur.localPositionOf(hCur, change.position)
                                val dx = curFinger.x - centerAtStart.x
                                val dy = curFinger.y - centerAtStart.y
                                val curDist = kotlin.math.hypot(dx, dy).coerceAtLeast(12f)
                                val curAngleDeg = Math.toDegrees(
                                    kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                                ).toFloat()
                                latestOnUpdate(startScale, startRotation, curDist / startDist, curAngleDeg - startAngleDeg)
                            }
                        }
                    } finally {
                        latestOnEnd()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(handleVisualDp)
                .clip(CircleShape)
                .background(Color(0xE8161A1E))
                .border(
                    width = 1.dp,
                    color = if (isRotating && isAngleSnapped) Color(0xFF00D8F5) else Color.White.copy(alpha = 0.4f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(13.dp)) {
                val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val w = size.width
                val h = size.height
                val color = if (isRotating && isAngleSnapped) Color(0xFF00D8F5) else Color.White
                val topPath = Path().apply {
                    moveTo(w * 0.14f, h * 0.48f)
                    lineTo(w * 0.14f, h * 0.24f)
                    lineTo(w * 0.80f, h * 0.24f)
                }
                drawPath(topPath, color = color, style = stroke)
                val topHead = Path().apply {
                    moveTo(w * 0.62f, h * 0.08f)
                    lineTo(w * 0.82f, h * 0.24f)
                    lineTo(w * 0.62f, h * 0.40f)
                }
                drawPath(topHead, color = color, style = stroke)
                val botPath = Path().apply {
                    moveTo(w * 0.86f, h * 0.52f)
                    lineTo(w * 0.86f, h * 0.76f)
                    lineTo(w * 0.20f, h * 0.76f)
                }
                drawPath(botPath, color = color, style = stroke)
                val botHead = Path().apply {
                    moveTo(w * 0.38f, h * 0.60f)
                    lineTo(w * 0.18f, h * 0.76f)
                    lineTo(w * 0.38f, h * 0.92f)
                }
                drawPath(botHead, color = color, style = stroke)
            }
        }
    }

    // Badge flutuante horizontal de ângulo de rotação (ex: 35° / 0°)
    if (showAngleBadge) {
        val topMostY = minOf(
            rotatedCorner(-hw, -hh).y,
            rotatedCorner(hw, -hh).y,
            rotatedCorner(-hw, hh).y,
            rotatedCorner(hw, hh).y
        )
        val displayDeg = rotationDegrees.roundToInt().let { if (it == -180) 180 else if (it == 0) 0 else it }
        val badgeHalfW = with(density) { 22.dp.toPx() }
        val badgeOffsetTop = with(density) { 26.dp.toPx() }
        val badgeX = (centerX - badgeHalfW).coerceIn(4f, (canvasWidthPx - badgeHalfW * 2f).coerceAtLeast(4f))
        val badgeY = (topMostY - badgeOffsetTop).coerceIn(4f, (canvasHeightPx - badgeOffsetTop).coerceAtLeast(4f))

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(badgeX.roundToInt(), badgeY.roundToInt()) }
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xCC0D1114))
                .border(
                    width = 0.8.dp,
                    color = if (isAngleSnapped) Color(0xFF00D8F5) else Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = "${displayDeg}°",
                color = if (isAngleSnapped) Color(0xFF00D8F5) else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

