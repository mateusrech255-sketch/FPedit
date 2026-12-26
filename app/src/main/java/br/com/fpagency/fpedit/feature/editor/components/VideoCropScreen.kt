package br.com.fpagency.fpedit.feature.editor.components

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import br.com.fpagency.fpedit.R
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.media.MediaPlayerController
import br.com.fpagency.fpedit.domain.model.CropAspectRatioCatalog
import br.com.fpagency.fpedit.domain.model.CropAspectRatioPreset
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.VideoCrop
import br.com.fpagency.fpedit.domain.model.displayAspectRatioOrNull
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Alças interativas do retângulo de recorte (4 cantos, 4 bordas e arraste interno).
 */
internal enum class CropDragHandle {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
    MOVE
}

/**
 * Matemática pura e testável de manipulação das alças do retângulo de recorte.
 */
internal object VideoCropGestureMath {

    fun detectHandle(
        touchX: Float,
        touchY: Float,
        cropLeftPx: Float,
        cropTopPx: Float,
        cropRightPx: Float,
        cropBottomPx: Float,
        hitRadiusPx: Float
    ): CropDragHandle? {
        val corners = listOf(
            CropDragHandle.TOP_LEFT to Offset(cropLeftPx, cropTopPx),
            CropDragHandle.TOP_RIGHT to Offset(cropRightPx, cropTopPx),
            CropDragHandle.BOTTOM_LEFT to Offset(cropLeftPx, cropBottomPx),
            CropDragHandle.BOTTOM_RIGHT to Offset(cropRightPx, cropBottomPx)
        )
        var bestCorner: CropDragHandle? = null
        var bestCornerDist = hitRadiusPx
        for ((handle, pos) in corners) {
            val d = hypot(touchX - pos.x, touchY - pos.y)
            if (d <= bestCornerDist) {
                bestCornerDist = d
                bestCorner = handle
            }
        }
        if (bestCorner != null) return bestCorner

        val midX = (cropLeftPx + cropRightPx) * 0.5f
        val midY = (cropTopPx + cropBottomPx) * 0.5f

        val onTop = abs(touchY - cropTopPx) <= hitRadiusPx &&
            touchX >= cropLeftPx - hitRadiusPx * 0.5f && touchX <= cropRightPx + hitRadiusPx * 0.5f
        val onBottom = abs(touchY - cropBottomPx) <= hitRadiusPx &&
            touchX >= cropLeftPx - hitRadiusPx * 0.5f && touchX <= cropRightPx + hitRadiusPx * 0.5f
        val onLeft = abs(touchX - cropLeftPx) <= hitRadiusPx &&
            touchY >= cropTopPx - hitRadiusPx * 0.5f && touchY <= cropBottomPx + hitRadiusPx * 0.5f
        val onRight = abs(touchX - cropRightPx) <= hitRadiusPx &&
            touchY >= cropTopPx - hitRadiusPx * 0.5f && touchY <= cropBottomPx + hitRadiusPx * 0.5f

        val edgeCandidates = buildList {
            if (onTop) add(CropDragHandle.TOP to abs(touchY - cropTopPx))
            if (onBottom) add(CropDragHandle.BOTTOM to abs(touchY - cropBottomPx))
            if (onLeft) add(CropDragHandle.LEFT to abs(touchX - cropLeftPx))
            if (onRight) add(CropDragHandle.RIGHT to abs(touchX - cropRightPx))
        }
        if (edgeCandidates.isNotEmpty()) {
            return edgeCandidates.minBy { it.second }.first
        }

        // Também prioriza centro das bordas mesmo em retângulos muito pequenos
        val edgeMidpoints = listOf(
            CropDragHandle.TOP to Offset(midX, cropTopPx),
            CropDragHandle.BOTTOM to Offset(midX, cropBottomPx),
            CropDragHandle.LEFT to Offset(cropLeftPx, midY),
            CropDragHandle.RIGHT to Offset(cropRightPx, midY)
        )
        val midMatch = edgeMidpoints.minByOrNull { hypot(touchX - it.second.x, touchY - it.second.y) }
        if (midMatch != null && hypot(touchX - midMatch.second.x, touchY - midMatch.second.y) <= hitRadiusPx) {
            return midMatch.first
        }

        val inside = touchX in cropLeftPx..cropRightPx && touchY in cropTopPx..cropBottomPx
        return if (inside) CropDragHandle.MOVE else null
    }

    /**
     * Aplica um deslocamento normalizado [dxNorm], [dyNorm] à alça [handle].
     * Se [lockedAspectRatio] != null, preserva a proporção física alvo considerando [sourceAspectRatio].
     */
    fun applyDrag(
        crop: VideoCrop,
        handle: CropDragHandle,
        dxNorm: Float,
        dyNorm: Float,
        sourceAspectRatio: Float,
        lockedAspectRatio: Float?
    ): VideoCrop {
        val norm = crop.normalized()
        val minSize = VideoCrop.MIN_CROP_SIZE

        if (handle == CropDragHandle.MOVE) {
            val w = norm.width
            val h = norm.height
            val newLeft = (norm.left + dxNorm).coerceIn(0f, 1f - w)
            val newTop = (norm.top + dyNorm).coerceIn(0f, 1f - h)
            return norm.copy(
                left = newLeft,
                top = newTop,
                right = newLeft + w,
                bottom = newTop + h
            )
        }

        if (lockedAspectRatio == null) {
            var l = norm.left
            var t = norm.top
            var r = norm.right
            var b = norm.bottom
            when (handle) {
                CropDragHandle.TOP_LEFT -> {
                    l = (l + dxNorm).coerceIn(0f, r - minSize)
                    t = (t + dyNorm).coerceIn(0f, b - minSize)
                }
                CropDragHandle.TOP_RIGHT -> {
                    r = (r + dxNorm).coerceIn(l + minSize, 1f)
                    t = (t + dyNorm).coerceIn(0f, b - minSize)
                }
                CropDragHandle.BOTTOM_LEFT -> {
                    l = (l + dxNorm).coerceIn(0f, r - minSize)
                    b = (b + dyNorm).coerceIn(t + minSize, 1f)
                }
                CropDragHandle.BOTTOM_RIGHT -> {
                    r = (r + dxNorm).coerceIn(l + minSize, 1f)
                    b = (b + dyNorm).coerceIn(t + minSize, 1f)
                }
                CropDragHandle.LEFT -> l = (l + dxNorm).coerceIn(0f, r - minSize)
                CropDragHandle.RIGHT -> r = (r + dxNorm).coerceIn(l + minSize, 1f)
                CropDragHandle.TOP -> t = (t + dyNorm).coerceIn(0f, b - minSize)
                CropDragHandle.BOTTOM -> b = (b + dyNorm).coerceIn(t + minSize, 1f)
                else -> Unit
            }
            return norm.copy(left = l, top = t, right = r, bottom = b).normalized()
        }

        // Modo proporção travada: w / h = normRatio = lockedAspectRatio / sourceAspectRatio
        val safeSrc = sourceAspectRatio.coerceIn(0.1f, 10f)
        val normRatio = (lockedAspectRatio / safeSrc).coerceIn(0.05f, 20f)
        val minW = maxOf(minSize, minSize * normRatio).coerceAtMost(1f)
        val minH = (minW / normRatio).coerceAtLeast(minSize).coerceAtMost(1f)
        val effectiveMinW = (minH * normRatio).coerceAtMost(1f)

        return when (handle) {
            CropDragHandle.TOP_LEFT -> {
                val anchorX = norm.right
                val anchorY = norm.bottom
                val maxW = minOf(anchorX, anchorY * normRatio)
                val targetW = if (abs(dxNorm) >= abs(dyNorm) * normRatio) {
                    anchorX - (norm.left + dxNorm)
                } else {
                    (anchorY - (norm.top + dyNorm)) * normRatio
                }.coerceIn(effectiveMinW.coerceAtMost(maxW), maxW)
                val targetH = targetW / normRatio
                norm.copy(
                    left = (anchorX - targetW).coerceAtLeast(0f),
                    top = (anchorY - targetH).coerceAtLeast(0f),
                    right = anchorX,
                    bottom = anchorY
                )
            }
            CropDragHandle.TOP_RIGHT -> {
                val anchorX = norm.left
                val anchorY = norm.bottom
                val maxW = minOf(1f - anchorX, anchorY * normRatio)
                val targetW = if (abs(dxNorm) >= abs(dyNorm) * normRatio) {
                    (norm.right + dxNorm) - anchorX
                } else {
                    (anchorY - (norm.top + dyNorm)) * normRatio
                }.coerceIn(effectiveMinW.coerceAtMost(maxW), maxW)
                val targetH = targetW / normRatio
                norm.copy(
                    left = anchorX,
                    top = (anchorY - targetH).coerceAtLeast(0f),
                    right = (anchorX + targetW).coerceAtMost(1f),
                    bottom = anchorY
                )
            }
            CropDragHandle.BOTTOM_LEFT -> {
                val anchorX = norm.right
                val anchorY = norm.top
                val maxW = minOf(anchorX, (1f - anchorY) * normRatio)
                val targetW = if (abs(dxNorm) >= abs(dyNorm) * normRatio) {
                    anchorX - (norm.left + dxNorm)
                } else {
                    ((norm.bottom + dyNorm) - anchorY) * normRatio
                }.coerceIn(effectiveMinW.coerceAtMost(maxW), maxW)
                val targetH = targetW / normRatio
                norm.copy(
                    left = (anchorX - targetW).coerceAtLeast(0f),
                    top = anchorY,
                    right = anchorX,
                    bottom = (anchorY + targetH).coerceAtMost(1f)
                )
            }
            CropDragHandle.BOTTOM_RIGHT -> {
                val anchorX = norm.left
                val anchorY = norm.top
                val maxW = minOf(1f - anchorX, (1f - anchorY) * normRatio)
                val targetW = if (abs(dxNorm) >= abs(dyNorm) * normRatio) {
                    (norm.right + dxNorm) - anchorX
                } else {
                    ((norm.bottom + dyNorm) - anchorY) * normRatio
                }.coerceIn(effectiveMinW.coerceAtMost(maxW), maxW)
                val targetH = targetW / normRatio
                norm.copy(
                    left = anchorX,
                    top = anchorY,
                    right = (anchorX + targetW).coerceAtMost(1f),
                    bottom = (anchorY + targetH).coerceAtMost(1f)
                )
            }
            CropDragHandle.LEFT -> {
                val anchorX = norm.right
                val maxW = minOf(anchorX, normRatio)
                val targetW = (anchorX - (norm.left + dxNorm)).coerceIn(effectiveMinW.coerceAtMost(maxW), maxW)
                val targetH = (targetW / normRatio).coerceAtMost(1f)
                val top = (norm.centerY - targetH * 0.5f).coerceIn(0f, 1f - targetH)
                norm.copy(
                    left = (anchorX - targetW).coerceAtLeast(0f),
                    top = top,
                    right = anchorX,
                    bottom = (top + targetH).coerceAtMost(1f)
                )
            }
            CropDragHandle.RIGHT -> {
                val anchorX = norm.left
                val maxW = minOf(1f - anchorX, normRatio)
                val targetW = ((norm.right + dxNorm) - anchorX).coerceIn(effectiveMinW.coerceAtMost(maxW), maxW)
                val targetH = (targetW / normRatio).coerceAtMost(1f)
                val top = (norm.centerY - targetH * 0.5f).coerceIn(0f, 1f - targetH)
                norm.copy(
                    left = anchorX,
                    top = top,
                    right = (anchorX + targetW).coerceAtMost(1f),
                    bottom = (top + targetH).coerceAtMost(1f)
                )
            }
            CropDragHandle.TOP -> {
                val anchorY = norm.bottom
                val maxH = minOf(anchorY, 1f / normRatio)
                val targetH = (anchorY - (norm.top + dyNorm)).coerceIn(minH.coerceAtMost(maxH), maxH)
                val targetW = (targetH * normRatio).coerceAtMost(1f)
                val left = (norm.centerX - targetW * 0.5f).coerceIn(0f, 1f - targetW)
                norm.copy(
                    left = left,
                    top = (anchorY - targetH).coerceAtLeast(0f),
                    right = (left + targetW).coerceAtMost(1f),
                    bottom = anchorY
                )
            }
            CropDragHandle.BOTTOM -> {
                val anchorY = norm.top
                val maxH = minOf(1f - anchorY, 1f / normRatio)
                val targetH = ((norm.bottom + dyNorm) - anchorY).coerceIn(minH.coerceAtMost(maxH), maxH)
                val targetW = (targetH * normRatio).coerceAtMost(1f)
                val left = (norm.centerX - targetW * 0.5f).coerceIn(0f, 1f - targetW)
                norm.copy(
                    left = left,
                    top = anchorY,
                    right = (left + targetW).coerceAtMost(1f),
                    bottom = (anchorY + targetH).coerceAtMost(1f)
                )
            }
            else -> norm
        }
    }
}

/**
 * Resolve a proporção de exibição real (largura/altura já considerando rotação EXIF/MP4)
 * de um [VideoClip], reutilizando metadados persistidos, VideoSize do ExoPlayer ou inspeção IO.
 */
@Composable
fun rememberClipDisplayAspectRatio(
    clip: VideoClip?,
    player: Player?,
    fallbackAspectRatio: Float
): Float {
    val context = LocalContext.current
    val persisted = clip?.displayAspectRatioOrNull()
    var resolvedAspect by remember(clip?.id, clip?.sourceUri, persisted) {
        mutableFloatStateOf(persisted ?: fallbackAspectRatio.coerceIn(0.1f, 10f))
    }

    DisposableEffect(player, clip?.id, clip?.isImage, persisted) {
        if (persisted != null || player == null || clip == null || clip.isImage) {
            return@DisposableEffect onDispose {}
        }
        fun updateFromVideoSize(size: VideoSize) {
            if (size.width > 0 && size.height > 0 && player.currentMediaItem?.mediaId == clip.id) {
                val ratio = (size.width.toFloat() * size.pixelWidthHeightRatio) / size.height.toFloat()
                if (ratio in 0.1f..10f) {
                    resolvedAspect = ratio
                }
            }
        }
        updateFromVideoSize(player.videoSize)
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                updateFromVideoSize(videoSize)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(clip?.id, clip?.sourceUri, clip?.isImage, persisted) {
        if (persisted != null || clip == null) return@LaunchedEffect
        val probed = withContext(Dispatchers.IO) {
            probeClipDisplayAspectRatio(context, clip)
        }
        if (probed != null) {
            resolvedAspect = probed
        }
    }

    return resolvedAspect
}

private fun probeClipDisplayAspectRatio(context: Context, clip: VideoClip): Float? {
    val uri = clip.sourceUri.toUri().let { parsed ->
        if (parsed.scheme == null) Uri.fromFile(File(clip.sourceUri)) else parsed
    }
    return if (clip.isImage) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var w = bounds.outWidth
            var h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            val orientation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                orientation == ExifInterface.ORIENTATION_TRANSVERSE
            ) {
                val tmp = w
                w = h
                h = tmp
            }
            (w.toFloat() / h.toFloat()).coerceIn(0.1f, 10f)
        } catch (_: Exception) {
            null
        }
    } else {
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(clip.sourceUri)
            }
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
                ?: clip.rotation
            if (w <= 0 || h <= 0) return null
            val swap = rot == 90 || rot == 270
            val dispW = if (swap) h else w
            val dispH = if (swap) w else h
            (dispW.toFloat() / dispH.toFloat()).coerceIn(0.1f, 10f)
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }
}

/**
 * Tela dedicada de Recorte / Redimensionamento de vídeo estilo CapCut:
 * - Barra superior: X (cancelar), título "Redimensionar", ✓ (confirmar)
 * - Preview interativo com grid 3x3, alças nos 4 cantos e 4 bordas, máscara escurecida externa e auto-zoom na rotação
 * - Scrubber de tempo do clipe (00:00 — o ---- — duração)
 * - Aba "Recortar" com indicador ciano
 * - Régua graduada "Girar" (-45° a +45°) com agulha central ciano
 * - Carrossel "Proporção de tela" (Personalizar, 9:16, 16:9, 1:1, 4:3, 2:1, 5.8", 2.35:1, 3:4, 1.85:1)
 * - Botão "Redefinir"
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoCropScreen(
    clip: VideoClip,
    mediaPlayerController: MediaPlayerController,
    currentPositionUs: Long,
    fallbackAspectRatio: Float,
    onSeekToTimelineUs: (Long) -> Unit,
    onCancel: () -> Unit,
    onConfirm: (VideoCrop) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCancel)

    var draftCrop by remember(clip.id) { mutableStateOf(clip.crop.normalized()) }
    val sourceAspectRatio = rememberClipDisplayAspectRatio(
        clip = clip,
        player = mediaPlayerController.player,
        fallbackAspectRatio = fallbackAspectRatio
    )

    val clipDurationUs = clip.durationUs.coerceAtLeast(100_000L)
    var localSeekUs by remember(clip.id) {
        val initial = (currentPositionUs - clip.startPositionUs).coerceIn(0L, clipDurationUs)
        mutableLongStateOf(initial)
    }

    // Garante que o player esteja pausado e posicionado dentro do clipe selecionado ao abrir
    LaunchedEffect(clip.id) {
        mediaPlayerController.pause()
        val clampedTimelinePos = (clip.startPositionUs + localSeekUs)
            .coerceIn(clip.startPositionUs, (clip.endPositionUs - 33_000L).coerceAtLeast(clip.startPositionUs))
        onSeekToTimelineUs(clampedTimelinePos)
    }

    val colorMatrix = remember(clip.filterId) {
        getComposeColorMatrixForFilter(clip.filterId)
    }
    val autoScale = remember(draftCrop, sourceAspectRatio) {
        draftCrop.requiredAutoScale(sourceAspectRatio)
    }
    val activePreset = remember(draftCrop.aspectPresetId) {
        CropAspectRatioCatalog.findById(draftCrop.aspectPresetId)
    }
    val canReset = !draftCrop.isDefault() || draftCrop.aspectPresetId != "custom"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E))
    ) {
        // 1. Barra Superior (X | Redimensionar | ✓)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F1014))
                .statusBarsPadding()
                .heightIn(min = 54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancelar recorte",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "Redimensionar",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onConfirm(draftCrop.normalized()) }) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Confirmar recorte",
                    tint = Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        // 2. Área de Preview com Retângulo de Recorte Interativo
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val containerWpx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHpx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val paddingPx = with(density) { 18.dp.toPx() }
            val availW = (containerWpx - paddingPx * 2f).coerceAtLeast(1f)
            val availH = (containerHpx - paddingPx * 2f).coerceAtLeast(1f)
            val availRatio = availW / availH

            val videoWpx: Float
            val videoHpx: Float
            if (sourceAspectRatio > availRatio) {
                videoWpx = availW
                videoHpx = availW / sourceAspectRatio
            } else {
                videoHpx = availH
                videoWpx = availH * sourceAspectRatio
            }
            val videoOriginX = (containerWpx - videoWpx) * 0.5f
            val videoOriginY = (containerHpx - videoHpx) * 0.5f

            val videoWdp = with(density) { videoWpx.toDp() }
            val videoHdp = with(density) { videoHpx.toDp() }

            val combinedRenderEffect = remember(colorMatrix, clip.adjustments, videoWpx, videoHpx) {
                createCombinedVideoRenderEffect(
                    filterColorMatrix = colorMatrix,
                    adjustments = clip.adjustments,
                    widthPx = videoWpx,
                    heightPx = videoHpx,
                    timeSeed = 0.13f
                )?.asComposeRenderEffect()
            }

            // Camada de vídeo/imagem rotacionada + auto-escalada sob a grade de recorte
            val mediaModifier = Modifier
                .size(videoWdp, videoHdp)
                .graphicsLayer {
                    scaleX = autoScale
                    scaleY = autoScale
                    rotationZ = draftCrop.rotationDegrees
                    if (combinedRenderEffect != null) {
                        renderEffect = combinedRenderEffect
                    }
                }

            if (clip.isImage) {
                AsyncImage(
                    model = clip.sourceUri.toUri(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = mediaModifier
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
                        }
                    },
                    update = { playerView ->
                        if (playerView.player != mediaPlayerController.player) {
                            playerView.player = mediaPlayerController.player
                        }
                    },
                    modifier = mediaModifier
                )
            }

            // Sobreposição interativa de recorte: máscara escurecida externa + grid 3x3 + cantos e bordas brancas
            CropRectInteractiveOverlay(
                crop = draftCrop,
                videoOriginX = videoOriginX,
                videoOriginY = videoOriginY,
                videoWidthPx = videoWpx,
                videoHeightPx = videoHpx,
                sourceAspectRatio = sourceAspectRatio,
                lockedAspectRatio = activePreset.aspectRatio,
                onCropChange = { draftCrop = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Painel Inferior (Scrubber + Aba Recortar + Régua Girar + Proporção + Redefinir)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F1014))
                .navigationBarsPadding()
        ) {
            // 3a. Barra de tempo do clipe (00:00  o-------  08:25)
            CropClipScrubberRow(
                positionUs = localSeekUs,
                durationUs = clipDurationUs,
                onSeekLocalUs = { newLocalUs ->
                    localSeekUs = newLocalUs
                    val targetTimelineUs = (clip.startPositionUs + newLocalUs)
                        .coerceIn(
                            clip.startPositionUs,
                            (clip.endPositionUs - 33_000L).coerceAtLeast(clip.startPositionUs)
                        )
                    onSeekToTimelineUs(targetTimelineUs)
                }
            )

            // 3b. Aba "Recortar" com indicador ciano
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "Recortar",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF00D8F5))
                    )
                }
            }
            HorizontalDivider(thickness = 0.7.dp, color = Color(0xFF1F222C))

            Spacer(Modifier.height(14.dp))

            // 3c. Controle "Girar" com régua graduada (-45° a +45°)
            CropRotationRulerSection(
                rotationDegrees = draftCrop.rotationDegrees,
                onRotationChange = { newDegrees ->
                    draftCrop = draftCrop.copy(
                        rotationDegrees = newDegrees.coerceIn(
                            VideoCrop.MIN_ROTATION_DEGREES,
                            VideoCrop.MAX_ROTATION_DEGREES
                        )
                    )
                }
            )

            Spacer(Modifier.height(14.dp))

            // 3d. Seção "Proporção de tela"
            Text(
                text = "Proporção de tela",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(CropAspectRatioCatalog.presets, key = { it.id }) { preset ->
                    val isSelected = draftCrop.aspectPresetId == preset.id
                    CropAspectRatioCard(
                        preset = preset,
                        isSelected = isSelected,
                        onClick = {
                            draftCrop = draftCrop.fittedToAspectPreset(preset, sourceAspectRatio)
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3e. Botão "Redefinir"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (canReset) Color(0xFF3A3E4C) else Color(0xFF232630)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .alpha(if (canReset) 1f else 0.45f)
                        .clickable(enabled = canReset) {
                            draftCrop = VideoCrop()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Redefinir",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Redefinir",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CropRectInteractiveOverlay(
    crop: VideoCrop,
    videoOriginX: Float,
    videoOriginY: Float,
    videoWidthPx: Float,
    videoHeightPx: Float,
    sourceAspectRatio: Float,
    lockedAspectRatio: Float?,
    onCropChange: (VideoCrop) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }

    val latestCrop by rememberUpdatedState(crop)
    val latestSourceAspect by rememberUpdatedState(sourceAspectRatio)
    val latestLockedAspect by rememberUpdatedState(lockedAspectRatio)
    val latestOnCropChange by rememberUpdatedState(onCropChange)

    Canvas(
        modifier = modifier.pointerInput(videoOriginX, videoOriginY, videoWidthPx, videoHeightPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val current = latestCrop.normalized()
                val leftPx = videoOriginX + current.left * videoWidthPx
                val topPx = videoOriginY + current.top * videoHeightPx
                val rightPx = videoOriginX + current.right * videoWidthPx
                val bottomPx = videoOriginY + current.bottom * videoHeightPx

                val activeHandle = VideoCropGestureMath.detectHandle(
                    touchX = down.position.x,
                    touchY = down.position.y,
                    cropLeftPx = leftPx,
                    cropTopPx = topPx,
                    cropRightPx = rightPx,
                    cropBottomPx = bottomPx,
                    hitRadiusPx = hitRadiusPx
                ) ?: return@awaitEachGesture

                down.consume()
                var prevPos = down.position

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - prevPos
                    prevPos = change.position
                    if (delta != Offset.Zero) {
                        change.consume()
                        val dxNorm = delta.x / videoWidthPx.coerceAtLeast(1f)
                        val dyNorm = delta.y / videoHeightPx.coerceAtLeast(1f)
                        val updated = VideoCropGestureMath.applyDrag(
                            crop = latestCrop,
                            handle = activeHandle,
                            dxNorm = dxNorm,
                            dyNorm = dyNorm,
                            sourceAspectRatio = latestSourceAspect,
                            lockedAspectRatio = latestLockedAspect
                        )
                        latestOnCropChange(updated)
                    }
                }
            }
        }
    ) {
        val norm = crop.normalized()
        val left = videoOriginX + norm.left * videoWidthPx
        val top = videoOriginY + norm.top * videoHeightPx
        val right = videoOriginX + norm.right * videoWidthPx
        val bottom = videoOriginY + norm.bottom * videoHeightPx
        val rectW = (right - left).coerceAtLeast(1f)
        val rectH = (bottom - top).coerceAtLeast(1f)

        // 1. Máscara escura fora do retângulo de recorte (4 faixas sem precisar de offscreen layer)
        val scrimColor = Color.Black.copy(alpha = 0.58f)
        if (top > 0f) {
            drawRect(scrimColor, topLeft = Offset.Zero, size = Size(size.width, top))
        }
        if (bottom < size.height) {
            drawRect(scrimColor, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
        }
        if (left > 0f) {
            drawRect(scrimColor, topLeft = Offset(0f, top), size = Size(left, rectH))
        }
        if (right < size.width) {
            drawRect(scrimColor, topLeft = Offset(right, top), size = Size(size.width - right, rectH))
        }

        // 2. Borda externa branca do retângulo de recorte
        val borderStroke = 1.1.dp.toPx()
        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            style = Stroke(width = borderStroke)
        )

        // 3. Grade 3x3 (regra dos terços)
        val gridColor = Color.White.copy(alpha = 0.78f)
        val gridStroke = 0.85.dp.toPx()
        for (i in 1..2) {
            val gx = left + rectW * (i / 3f)
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = gridStroke)
            val gy = top + rectH * (i / 3f)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = gridStroke)
        }

        // 4. Alças em L brancas grossas nos 4 cantos
        val handleStroke = 3.2.dp.toPx()
        val cornerLen = minOf(20.dp.toPx(), rectW * 0.28f, rectH * 0.28f)
        val halfStroke = handleStroke * 0.5f

        // Top-Left
        drawLine(Color.White, Offset(left - halfStroke, top), Offset(left + cornerLen, top), handleStroke, StrokeCap.Square)
        drawLine(Color.White, Offset(left, top - halfStroke), Offset(left, top + cornerLen), handleStroke, StrokeCap.Square)
        // Top-Right
        drawLine(Color.White, Offset(right - cornerLen, top), Offset(right + halfStroke, top), handleStroke, StrokeCap.Square)
        drawLine(Color.White, Offset(right, top - halfStroke), Offset(right, top + cornerLen), handleStroke, StrokeCap.Square)
        // Bottom-Left
        drawLine(Color.White, Offset(left - halfStroke, bottom), Offset(left + cornerLen, bottom), handleStroke, StrokeCap.Square)
        drawLine(Color.White, Offset(left, bottom - cornerLen), Offset(left, bottom + halfStroke), handleStroke, StrokeCap.Square)
        // Bottom-Right
        drawLine(Color.White, Offset(right - cornerLen, bottom), Offset(right + halfStroke, bottom), handleStroke, StrokeCap.Square)
        drawLine(Color.White, Offset(right, bottom - cornerLen), Offset(right, bottom + halfStroke), handleStroke, StrokeCap.Square)

        // 5. Barras brancas grossas no ponto médio das 4 bordas
        val edgeBarH = minOf(28.dp.toPx(), rectW * 0.28f)
        val edgeBarV = minOf(28.dp.toPx(), rectH * 0.28f)
        val midX = (left + right) * 0.5f
        val midY = (top + bottom) * 0.5f

        drawLine(Color.White, Offset(midX - edgeBarH * 0.5f, top), Offset(midX + edgeBarH * 0.5f, top), handleStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(midX - edgeBarH * 0.5f, bottom), Offset(midX + edgeBarH * 0.5f, bottom), handleStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(left, midY - edgeBarV * 0.5f), Offset(left, midY + edgeBarV * 0.5f), handleStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(right, midY - edgeBarV * 0.5f), Offset(right, midY + edgeBarV * 0.5f), handleStroke, StrokeCap.Round)
    }
}

@Composable
private fun CropClipScrubberRow(
    positionUs: Long,
    durationUs: Long,
    onSeekLocalUs: (Long) -> Unit
) {
    val safeDuration = durationUs.coerceAtLeast(1L)
    val fraction = (positionUs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val latestOnSeek by rememberUpdatedState(onSeekLocalUs)
    val latestDuration by rememberUpdatedState(safeDuration)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = formatUsToTimeString(positionUs),
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum")
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        fun seekAt(x: Float) {
                            val ratio = (x / widthPx).coerceIn(0f, 1f)
                            latestOnSeek((ratio * latestDuration).toLong())
                        }
                        down.consume()
                        seekAt(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            seekAt(change.position.x)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackY = size.height * 0.5f
                val thumbRadius = 7.5.dp.toPx()
                val startX = thumbRadius
                val endX = (size.width - thumbRadius).coerceAtLeast(startX)
                val thumbX = startX + (endX - startX) * fraction
                val trackHeight = 2.4.dp.toPx()

                // Trilha inativa
                drawLine(
                    color = Color(0xFF3E414C),
                    start = Offset(startX, trackY),
                    end = Offset(endX, trackY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round
                )
                // Trilha ativa
                if (thumbX > startX) {
                    drawLine(
                        color = Color.White,
                        start = Offset(startX, trackY),
                        end = Offset(thumbX, trackY),
                        strokeWidth = trackHeight,
                        cap = StrokeCap.Round
                    )
                }
                // Polegar circular vazado estilo CapCut (fundo escuro + anel branco)
                drawCircle(
                    color = Color(0xFF0F1014),
                    radius = thumbRadius,
                    center = Offset(thumbX, trackY)
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius,
                    center = Offset(thumbX, trackY),
                    style = Stroke(width = 2.3.dp.toPx())
                )
            }
        }

        Text(
            text = formatUsToTimeString(safeDuration),
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun CropRotationRulerSection(
    rotationDegrees: Float,
    onRotationChange: (Float) -> Unit
) {
    val displayDegrees = rotationDegrees.roundToInt()
    val latestRotation by rememberUpdatedState(rotationDegrees)
    val latestOnRotation by rememberUpdatedState(onRotationChange)
    val density = LocalDensity.current
    val pxPerDegree = with(density) { 8.5.dp.toPx() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Girar",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Text(
                text = "${displayDegrees}°",
                color = if (displayDegrees != 0) Color(0xFF00D8F5) else Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onRotationChange(0f)
                    }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pointerInput(pxPerDegree) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val raw = (latestRotation - dragAmount / pxPerDegree)
                                .coerceIn(VideoCrop.MIN_ROTATION_DEGREES, VideoCrop.MAX_ROTATION_DEGREES)
                            val snapped = if (abs(raw) < 0.45f) 0f else raw
                            latestOnRotation(snapped)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width * 0.5f
                val ticksTop = 8.dp.toPx()
                val majorHeight = 14.dp.toPx()
                val minorHeight = 10.dp.toPx()
                val majorStroke = 1.6.dp.toPx()
                val minorStroke = 1.dp.toPx()

                for (deg in -44..44 step 2) {
                    val x = centerX + (deg - rotationDegrees) * pxPerDegree
                    if (x < -20f || x > size.width + 20f) continue
                    val isMajor = deg % 10 == 0
                    val tickH = if (isMajor) majorHeight else minorHeight
                    val yTop = ticksTop + (majorHeight - tickH) * 0.5f
                    drawLine(
                        color = if (isMajor) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.32f),
                        start = Offset(x, yTop),
                        end = Offset(x, yTop + tickH),
                        strokeWidth = if (isMajor) majorStroke else minorStroke,
                        cap = StrokeCap.Round
                    )
                }

                // Agulha fixa central em ciano
                drawLine(
                    color = Color(0xFF00D8F5),
                    start = Offset(centerX, 2.dp.toPx()),
                    end = Offset(centerX, ticksTop + majorHeight + 4.dp.toPx()),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Rótulos de 10 em 10 graus abaixo das marcas principais
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(22.dp)
                    .clipToBounds()
            ) {
                val widthPx = with(density) { maxWidth.toPx() }
                val halfLabelPx = with(density) { 20.dp.toPx() }
                val centerX = widthPx * 0.5f
                for (deg in -40..40 step 10) {
                    val xPx = centerX + (deg - rotationDegrees) * pxPerDegree
                    if (xPx in -30f..(widthPx + 30f)) {
                        Text(
                            text = "${abs(deg)}°",
                            color = if (deg == 0) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.45f),
                            fontSize = 11.sp,
                            fontWeight = if (deg == 0) FontWeight.Medium else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .offset { IntOffset((xPx - halfLabelPx).roundToInt(), 0) }
                                .width(40.dp)
                        )
                    }
                }
            }

            // Gradiente de desvanecimento lateral esquerdo e direito (como no CapCut)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(46.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0F1014), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(46.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0xFF0F1014))
                        )
                    )
            )
        }
    }
}

@Composable
private fun CropAspectRatioCard(
    preset: CropAspectRatioPreset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(66.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1D1F27))
                .then(
                    if (isSelected) {
                        Modifier.border(1.6.dp, Color.White, RoundedCornerShape(14.dp))
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (preset.aspectRatio == null) {
                Icon(
                    imageVector = Icons.Rounded.CropFree,
                    contentDescription = preset.label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val ratio = preset.aspectRatio
                    val maxEdge = size.minDimension * 0.88f
                    val rectW: Float
                    val rectH: Float
                    if (ratio >= 1f) {
                        rectW = maxEdge
                        rectH = (maxEdge / ratio).coerceAtLeast(maxEdge * 0.36f)
                    } else {
                        rectH = maxEdge
                        rectW = (maxEdge * ratio).coerceAtLeast(maxEdge * 0.36f)
                    }
                    val left = (size.width - rectW) * 0.5f
                    val top = (size.height - rectH) * 0.5f
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(left, top),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 1.7.dp.toPx())
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = preset.label,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VideoCropScreenPreview() {
    val mockController = object : MediaPlayerController {
        override val currentPositionUs: StateFlow<Long> = MutableStateFlow(0L)
        override val durationUs: StateFlow<Long> = MutableStateFlow(10_000_000L)
        override val isPlaying: StateFlow<Boolean> = MutableStateFlow(false)
        override fun initialize() {}
        override fun play() {}
        override fun pause() {}
        override fun seekTo(positionUs: Long) {}
        override fun setMediaItems(uris: List<String>) {}
        override fun release() {}
    }

    FPeditTheme(darkTheme = true) {
        VideoCropScreen(
            clip = VideoClip(
                id = "clip-1",
                sourceUri = "",
                startPositionUs = 0L,
                sourceStartUs = 0L,
                sourceEndUs = 505_000_000L,
                durationUs = 505_000_000L,
                playbackSpeed = 1f,
                volume = 1f,
                rotation = 0,
                isImage = true,
                sourceWidth = 1920,
                sourceHeight = 1080
            ),
            mediaPlayerController = mockController,
            currentPositionUs = 0L,
            fallbackAspectRatio = 16f / 9f,
            onSeekToTimelineUs = {},
            onCancel = {},
            onConfirm = {}
        )
    }
}
