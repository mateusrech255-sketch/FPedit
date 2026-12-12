package br.com.fpagency.fpedit.feature.editor.components

import android.graphics.Bitmap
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import br.com.fpagency.fpedit.R
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundCatalog
import br.com.fpagency.fpedit.domain.model.CanvasBackgroundType
import br.com.fpagency.fpedit.domain.model.ImageAdjustments
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.effectiveBackground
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
    isFullscreen: Boolean = false,
    isBackgroundEditing: Boolean = false,
    liveAdjustmentsOverride: Pair<String?, ImageAdjustments>? = null,
    onTogglePlayPause: () -> Unit,
    onToggleFullscreen: () -> Unit = {},
    onSelectClip: (trackId: String?, clipId: String?) -> Unit = { _, _ -> },
    onMoveTextOverlay: (trackId: String, clipId: String, posX: Float, posY: Float) -> Unit = { _, _, _, _ -> },
    onResizeTextOverlay: (trackId: String, clipId: String, fontSize: Float) -> Unit = { _, _, _ -> },
    onMoveOverlayClip: (trackId: String, clipId: String, posX: Float, posY: Float) -> Unit = { _, _, _, _ -> },
    onResizeOverlayClip: (trackId: String, clipId: String, scale: Float) -> Unit = { _, _, _ -> },
    onOpenTextEditor: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onTransformMainVideo: (clipId: String, scale: Float, offsetX: Float, offsetY: Float) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val selectedAspectRatio = remember(project?.aspectRatio) {
        val ratio = project?.aspectRatio ?: (16f / 9f)
        when {
            abs(ratio - (9f / 16f)) < 0.08f -> "9:16"
            abs(ratio - 1f) < 0.08f -> "1:1"
            else -> "16:9"
        }
    }

    val targetRatio = when (selectedAspectRatio) {
        "9:16" -> 9f / 16f
        "1:1" -> 1f
        else -> 16f / 9f
    }

    val activeVideoEntry = remember(project, currentPositionUs, durationUs) {
        val videoTrack = project?.tracks?.firstOrNull { it.type == TrackType.VIDEO }
        val clips = videoTrack?.clips?.filterIsInstance<VideoClip>()?.sortedBy { it.startPositionUs }.orEmpty()
        val match = clips.firstOrNull { currentPositionUs >= it.startPositionUs && currentPositionUs < it.endPositionUs }
            ?: if (currentPositionUs >= durationUs && durationUs > 0L) {
                clips.lastOrNull { abs(currentPositionUs - it.endPositionUs) <= 50_000L }
            } else null
        if (videoTrack != null && match != null) videoTrack to match else null
    }
    val activeVideoClip = activeVideoEntry?.second

    val activeOverlays = remember(project, currentPositionUs) {
        project?.tracks
            ?.filter { it.type == TrackType.OVERLAY && it.isVisible }
            ?.flatMap { track ->
                track.clips.filterIsInstance<OverlayClip>()
                    .filter { currentPositionUs >= it.startPositionUs && currentPositionUs < it.endPositionUs }
                    .map { track.id to it }
            }.orEmpty()
    }

    val activeTexts = remember(project, currentPositionUs) {
        project?.tracks
            ?.filter { it.type == TrackType.TEXT && it.isVisible }
            ?.flatMap { track ->
                track.clips.filterIsInstance<TextOverlay>()
                    .filter { currentPositionUs >= it.startPositionUs && currentPositionUs < it.endPositionUs }
                    .map { track.id to it }
            }.orEmpty()
    }

    val activeSubtitles = remember(project, currentPositionUs) {
        project?.tracks
            ?.filter { it.type == TrackType.SUBTITLE && it.isVisible }
            ?.flatMap { track ->
                track.clips.filterIsInstance<SubtitleClip>()
                    .filter { currentPositionUs >= it.startPositionUs && currentPositionUs < it.endPositionUs }
                    .map { track.id to it }
            }.orEmpty()
    }

    // Progresso da transição [0f..1f]
    val transitionProgress = remember(activeVideoClip, currentPositionUs) {
        val clip = activeVideoClip ?: return@remember 1f
        val transition = clip.transitionIn
        val dur = clip.transitionDurationUs.coerceAtLeast(100_000L)
        if (transition.isNullOrBlank() || transition == "none") {
            1f
        } else {
            val elapsed = (currentPositionUs - clip.startPositionUs).coerceAtLeast(0L)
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

    LaunchedEffect(
        activeBackground.type,
        activeBackground.blurLevel,
        activeVideoClip?.id,
        activeVideoClip?.isImage,
        isPlaying,
        currentPositionUs / 120_000L
    ) {
        if (activeBackground.type != CanvasBackgroundType.BLUR ||
            activeBackground.blurLevel <= 0 ||
            activeVideoClip == null ||
            activeVideoClip.isImage
        ) {
            return@LaunchedEffect
        }

        val tex = mainTextureView
        val liveGrab = tex?.let {
            if (it.isAvailable && it.width > 0 && it.height > 0) {
                try { it.getBitmap(180, 180) } catch (_: Exception) { null }
            } else null
        }
        if (liveGrab != null) {
            blurFrameBitmap = liveGrab
        } else {
            val localTimeUs = activeVideoClip.sourceStartUs +
                (((currentPositionUs - activeVideoClip.startPositionUs).coerceAtLeast(0L)) *
                    activeVideoClip.playbackSpeed).toLong()
            val fallbackFrame = withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    val uri = Uri.parse(activeVideoClip.sourceUri)
                    if (uri.scheme == "content" || uri.scheme == "file") {
                        retriever.setDataSource(context, uri)
                    } else {
                        retriever.setDataSource(activeVideoClip.sourceUri)
                    }
                    val frame = retriever.getFrameAtTime(localTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val scaled = Bitmap.createScaledBitmap(frame, 180, 180, true)
                        if (scaled != frame) frame.recycle()
                        scaled
                    } else null
                } catch (_: Exception) {
                    null
                } finally {
                    try { retriever.release() } catch (_: Exception) {}
                }
            }
            if (fallbackFrame != null) {
                blurFrameBitmap = fallbackFrame
            }
        }

        if (isPlaying) {
            while (isActive) {
                delay(75L)
                val playingTex = mainTextureView
                if (playingTex != null && playingTex.isAvailable && playingTex.width > 0 && playingTex.height > 0) {
                    val nextBmp = try { playingTex.getBitmap(180, 180) } catch (_: Exception) { null }
                    if (nextBmp != null) blurFrameBitmap = nextBmp
                }
            }
        }
    }

    var snapGuideX by remember { mutableStateOf(false) }
    var snapGuideY by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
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

            var liveVideoScale by remember(activeVideoClip?.id, activeVideoClip?.canvasScale) {
                mutableFloatStateOf(activeVideoClip?.canvasScale ?: 1.0f)
            }
            var liveVideoOffsetX by remember(activeVideoClip?.id, activeVideoClip?.canvasOffsetX) {
                mutableFloatStateOf(activeVideoClip?.canvasOffsetX ?: 0.5f)
            }
            var liveVideoOffsetY by remember(activeVideoClip?.id, activeVideoClip?.canvasOffsetY) {
                mutableFloatStateOf(activeVideoClip?.canvasOffsetY ?: 0.5f)
            }

            val canvasBgColor = remember(activeBackground) {
                if (activeBackground.type == CanvasBackgroundType.COLOR) {
                    parseComposeColor(activeBackground.colorHex, Color.Black)
                } else {
                    Color.Black
                }
            }

            BoxWithConstraints(
                modifier = canvasModifier
                    .clipToBounds()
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

                val effectiveAdjustments = remember(activeVideoClip, liveAdjustmentsOverride) {
                    val override = liveAdjustmentsOverride
                    if (override != null && (override.first == null || override.first == activeVideoClip?.id)) {
                        override.second
                    } else {
                        activeVideoClip?.adjustments ?: ImageAdjustments()
                    }
                }
                val timeSeed = ((currentPositionUs / 33_333L) % 1000L).toFloat() * 0.13f
                val combinedRenderEffect = remember(
                    colorMatrix,
                    effectiveAdjustments,
                    canvasWidthPx,
                    canvasHeightPx,
                    timeSeed
                ) {
                    createCombinedVideoRenderEffect(
                        filterColorMatrix = colorMatrix,
                        adjustments = effectiveAdjustments,
                        widthPx = canvasWidthPx,
                        heightPx = canvasHeightPx,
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
                val mediaGraphicsModifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isBackgroundEditing && activeVideoClip != null) {
                            Modifier.pointerInput(activeVideoClip.id, canvasWidthPx, canvasHeightPx) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val rawScale = (liveVideoScale * zoom).coerceIn(0.25f, 2.5f)
                                    val snappedScale = if (abs(rawScale - 1f) < 0.025f) 1f else rawScale
                                    val rawX = (liveVideoOffsetX + pan.x / canvasWidthPx).coerceIn(0.0f, 1.0f)
                                    val rawY = (liveVideoOffsetY + pan.y / canvasHeightPx).coerceIn(0.0f, 1.0f)
                                    val snappedX = if (abs(rawX - 0.5f) < 0.025f) 0.5f else rawX
                                    val snappedY = if (abs(rawY - 0.5f) < 0.025f) 0.5f else rawY
                                    snapGuideX = snappedX == 0.5f
                                    snapGuideY = snappedY == 0.5f
                                    liveVideoScale = snappedScale
                                    liveVideoOffsetX = snappedX
                                    liveVideoOffsetY = snappedY
                                    onTransformMainVideo(activeVideoClip.id, snappedScale, snappedX, snappedY)
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer {
                        var sX = liveVideoScale
                        var sY = liveVideoScale
                        var tX = (liveVideoOffsetX - 0.5f) * canvasWidthPx
                        val tY = (liveVideoOffsetY - 0.5f) * canvasHeightPx
                        when (transitionType) {
                            "fade" -> alpha = transitionProgress
                            "zoom" -> {
                                val s = 0.7f + (0.3f * transitionProgress)
                                sX *= s
                                sY *= s
                                alpha = transitionProgress
                            }
                            "slide_left" -> {
                                tX += (1f - transitionProgress) * canvasWidthPx * 0.6f
                            }
                        }
                        scaleX = sX
                        scaleY = sY
                        translationX = tX
                        translationY = tY
                        if (combinedRenderEffect != null) {
                            renderEffect = combinedRenderEffect
                        }
                    }

                // 1. Camada Principal de Vídeo ou Foto
                if (activeVideoClip != null && activeVideoEntry.first.isVisible) {
                    if (activeVideoClip.isImage) {
                        AsyncImage(
                            model = Uri.parse(activeVideoClip.sourceUri),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = mediaGraphicsModifier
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
                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    mainTextureView = videoSurfaceView as? TextureView
                                }
                            },
                            update = { playerView ->
                                if (playerView.player != mediaPlayerController.player) {
                                    playerView.player = mediaPlayerController.player
                                }
                                playerView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                playerView.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                val tex = playerView.videoSurfaceView as? TextureView
                                if (tex != mainTextureView) {
                                    mainTextureView = tex
                                }
                            },
                            modifier = mediaGraphicsModifier
                        )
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

                    if (transitionType == "flash" && transitionProgress < 1f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = (1f - transitionProgress) * 0.85f))
                        )
                    }
                }

                // 2. Camadas Picture-in-Picture (Overlay) com arraste + pinça + snap central
                activeOverlays.forEach { (trackId, overlay) ->
                    val isSelected = overlay.id == selectedClipId
                    var liveScale by remember(overlay.id, overlay.scale) { mutableFloatStateOf(overlay.scale) }
                    var dragOffsetX by remember(overlay.id, overlay.positionX) { mutableFloatStateOf(overlay.positionX) }
                    var dragOffsetY by remember(overlay.id, overlay.positionY) { mutableFloatStateOf(overlay.positionY) }

                    val boxW = (canvasWidthPx * liveScale).coerceIn(48f, canvasWidthPx * 0.92f)
                    val boxH = boxW * 0.75f
                    val offsetX = ((dragOffsetX * canvasWidthPx) - (boxW / 2f)).roundToInt()
                    val offsetY = ((dragOffsetY * canvasHeightPx) - (boxH / 2f)).roundToInt()

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(
                                width = with(density) { boxW.toDp() },
                                height = with(density) { boxH.toDp() }
                            )
                            .alpha(overlay.opacity.coerceIn(0.1f, 1f))
                            .clip(RoundedCornerShape(6.dp))
                            .then(
                                if (isSelected) Modifier.border(2.dp, Color.White, RoundedCornerShape(6.dp))
                                else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            )
                            .pointerInput(overlay.id, canvasWidthPx, canvasHeightPx) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val rawX = (dragOffsetX + pan.x / canvasWidthPx).coerceIn(0.1f, 0.9f)
                                    val rawY = (dragOffsetY + pan.y / canvasHeightPx).coerceIn(0.1f, 0.9f)
                                    val snappedX = if (abs(rawX - 0.5f) < 0.025f) 0.5f else rawX
                                    val snappedY = if (abs(rawY - 0.5f) < 0.025f) 0.5f else rawY
                                    snapGuideX = snappedX == 0.5f
                                    snapGuideY = snappedY == 0.5f
                                    dragOffsetX = snappedX
                                    dragOffsetY = snappedY
                                    if (abs(zoom - 1f) > 0.01f) {
                                        liveScale = (liveScale * zoom).coerceIn(0.18f, 0.90f)
                                    }
                                    onMoveOverlayClip(trackId, overlay.id, snappedX, snappedY)
                                    if (abs(zoom - 1f) > 0.01f) {
                                        onResizeOverlayClip(trackId, overlay.id, liveScale)
                                    }
                                }
                            }
                            .pointerInput(overlay.id) {
                                detectTapGestures(
                                    onTap = {
                                        snapGuideX = false
                                        snapGuideY = false
                                        onSelectClip(trackId, overlay.id)
                                    }
                                )
                            }
                    ) {
                        if (overlay.isImage) {
                            AsyncImage(
                                model = Uri.parse(overlay.sourceUri),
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
                }

                // 3. Camadas de Texto com arraste + pinça + snap central + duplo toque para editar
                activeTexts.forEach { (trackId, textOverlay) ->
                    val isSelected = textOverlay.id == selectedClipId
                    val animElapsed = (currentPositionUs - textOverlay.startPositionUs).coerceAtLeast(0L)
                    val animProgress = (animElapsed / 350_000f).coerceIn(0f, 1f)

                    var posX by remember(textOverlay.id, textOverlay.positionX) { mutableFloatStateOf(textOverlay.positionX) }
                    var posY by remember(textOverlay.id, textOverlay.positionY) { mutableFloatStateOf(textOverlay.positionY) }
                    var liveFontSize by remember(textOverlay.id, textOverlay.fontSize) { mutableFloatStateOf(textOverlay.fontSize) }

                    val textColor = parseComposeColor(textOverlay.color, Color.White)
                    val bgColor = textOverlay.backgroundColor?.let { parseComposeColor(it, Color.Transparent) } ?: Color.Transparent

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    x = ((posX * canvasWidthPx) - 60f).roundToInt(),
                                    y = ((posY * canvasHeightPx) - 24f).roundToInt()
                                )
                            }
                            .graphicsLayer {
                                when (textOverlay.animation) {
                                    "fade" -> alpha = animProgress
                                    "zoom" -> {
                                        val s = 0.5f + 0.5f * animProgress
                                        scaleX = s
                                        scaleY = s
                                    }
                                    "slide" -> translationY = (1f - animProgress) * 40f
                                }
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .background(bgColor)
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(6.dp))
                                else Modifier
                            )
                            .pointerInput(textOverlay.id, canvasWidthPx, canvasHeightPx) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val rawX = (posX + pan.x / canvasWidthPx).coerceIn(0.05f, 0.95f)
                                    val rawY = (posY + pan.y / canvasHeightPx).coerceIn(0.05f, 0.95f)
                                    val snappedX = if (abs(rawX - 0.5f) < 0.025f) 0.5f else rawX
                                    val snappedY = if (abs(rawY - 0.5f) < 0.025f) 0.5f else rawY
                                    snapGuideX = snappedX == 0.5f
                                    snapGuideY = snappedY == 0.5f
                                    posX = snappedX
                                    posY = snappedY
                                    onMoveTextOverlay(trackId, textOverlay.id, snappedX, snappedY)
                                    if (abs(zoom - 1f) > 0.01f) {
                                        liveFontSize = (liveFontSize * zoom).coerceIn(12f, 48f)
                                        onResizeTextOverlay(trackId, textOverlay.id, liveFontSize)
                                    }
                                }
                            }
                            .pointerInput(textOverlay.id) {
                                detectTapGestures(
                                    onTap = {
                                        snapGuideX = false
                                        snapGuideY = false
                                        if (isSelected) {
                                            onOpenTextEditor(trackId, textOverlay.id)
                                        } else {
                                            onSelectClip(trackId, textOverlay.id)
                                        }
                                    },
                                    onDoubleTap = {
                                        onSelectClip(trackId, textOverlay.id)
                                        onOpenTextEditor(trackId, textOverlay.id)
                                    }
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = textOverlay.content,
                            color = textColor,
                            fontSize = liveFontSize.coerceIn(10f, 48f).sp,
                            fontFamily = parseComposeFontFamily(textOverlay.fontFamily),
                            fontWeight = if (textOverlay.fontFamily == "bold") FontWeight.ExtraBold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // 4. Legendas estilo CapCut (com destaque dinâmico por palavra, sombra e animação)
                activeSubtitles.forEach { (trackId, subtitle) ->
                    val isSelected = subtitle.id == selectedClipId
                    val elapsedUs = (currentPositionUs - subtitle.startPositionUs).coerceAtLeast(0L)
                    val animProgress = (elapsedUs / 240_000f).coerceIn(0f, 1f)
                    val subAlpha = if (subtitle.animation == "fade") animProgress else 1f
                    val subScale = if (subtitle.animation == "bounce") {
                        0.72f + 0.28f * kotlin.math.sin(animProgress * kotlin.math.PI.toFloat() * 0.65f) /
                            kotlin.math.sin(kotlin.math.PI.toFloat() * 0.65f)
                    } else 1f

                    val baseColor = parseComposeColor(subtitle.color, Color.White)
                    val highlightColor = parseComposeColor(subtitle.highlightColor, Color(0xFFFFE600))
                    val bgColor = parseComposeColor(subtitle.backgroundColor, Color.Black.copy(alpha = 0.72f))
                    val strokeShadow = subtitle.strokeColor?.let { hex ->
                        Shadow(
                            color = parseComposeColor(hex, Color.Black),
                            offset = Offset(2f, 2f),
                            blurRadius = 4f
                        )
                    }

                    val annotatedCaption = remember(subtitle, elapsedUs, baseColor, highlightColor) {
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
                                            fontSize = (subtitle.fontSize.coerceIn(11f, 30f) * 1.16f).sp,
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

                    val verticalBias = (subtitle.positionY * 2f - 1f).coerceIn(-0.86f, 0.86f)
                    Box(
                        modifier = Modifier
                            .align(androidx.compose.ui.BiasAlignment(0f, verticalBias))
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                alpha = subAlpha
                                scaleX = subScale
                                scaleY = subScale
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(bgColor)
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, Color(0xFF00D8F5), RoundedCornerShape(8.dp))
                                else Modifier
                            )
                            .clickable { onSelectClip(trackId, subtitle.id) }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = annotatedCaption,
                            color = baseColor,
                            fontSize = subtitle.fontSize.coerceIn(11f, 30f).sp,
                            fontFamily = parseComposeFontFamily(subtitle.fontFamily),
                            fontWeight = if (subtitle.fontFamily == "bold") FontWeight.ExtraBold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            style = TextStyle(shadow = strokeShadow)
                        )
                    }
                }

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
                        text = formatTimeProgress(currentPositionUs, durationUs),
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
    onTogglePlayPause: () -> Unit,
    onOpenAspectRatio: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(Color(0xFF0B0C10))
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
                Text(
                    text = formatTimeProgress(currentPositionUs, durationUs),
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF14161D),
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF232634)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenAspectRatio)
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
                onClick = onTogglePlayPause,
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

            // Direita: Alternar Tela Cheia
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp)
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = if (isFullscreen) "Sair da Tela Cheia" else "Visualizar em Tela Cheia",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.8.dp)
                .background(Color(0xFF1A1C24))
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

