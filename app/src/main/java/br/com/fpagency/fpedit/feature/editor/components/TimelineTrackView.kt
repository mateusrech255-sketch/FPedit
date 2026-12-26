package br.com.fpagency.fpedit.feature.editor.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Clip
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.OverlayClip
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.TextOverlay
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.model.clipKeyframes
import br.com.fpagency.fpedit.domain.timeline.durationUs
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Trilha da timeline estilo CapCut:
 * filmstrip contínuo sem lacunas, borda e alças brancas de trim ao selecionar,
 * badges de duração livres de sobreposição, botões de transição [|] e "+" ao final.
 */
@Composable
fun TimelineTrackView(
    track: TimelineTrack,
    selectedClipId: String?,
    currentPositionUs: Long = 0L,
    playbackPositionUs: StateFlow<Long>? = null,
    zoomLevel: Float,
    pxPerUs: Float,
    startPaddingPx: Float,
    endPaddingPx: Float,
    totalDurationUs: Long,
    thumbnailRepository: ThumbnailRepository?,
    onSelectClip: (trackId: String, clipId: String) -> Unit,
    onEmptyClick: () -> Unit = {},
    onMoveClip: (trackId: String, clipId: String, newStartUs: Long) -> Unit = { _, _, _ -> },
    onTrimClip: (trackId: String, clipId: String, newSourceStartUs: Long, newSourceEndUs: Long) -> Unit = { _, _, _, _ -> },
    onTransitionBadgeClick: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onKeyframeClick: (trackId: String, clipId: String, timeOffsetUs: Long) -> Unit = { _, _, _ -> },
    onToggleMainVideoMute: () -> Unit = {},
    onAddMediaAtEnd: () -> Unit = {},
    modifier: Modifier = Modifier,
    trackHeight: Dp = if (track.type == TrackType.VIDEO) 62.dp else 38.dp
) {
    val density = LocalDensity.current
    val totalWidthPx = remember(totalDurationUs, pxPerUs, zoomLevel, startPaddingPx, endPaddingPx) {
        (totalDurationUs * pxPerUs) + startPaddingPx + endPaddingPx
    }
    val totalWidthDp = with(density) { totalWidthPx.toDp() }

    val trackBgColor = if (track.type == TrackType.VIDEO) Color(0xFF0F1015) else Color(0xFF0D0E12)
    val sortedClips = remember(track.clips) { track.clips.sortedBy { it.startPositionUs } }

    Box(
        modifier = modifier
            .width(totalWidthDp)
            .height(trackHeight)
            .background(trackBgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onEmptyClick
            )
    ) {
        // Botão estilo CapCut "Silenciar áudio" à esquerda de t=0 na faixa principal de vídeo
        if (track.type == TrackType.VIDEO && startPaddingPx > with(density) { 64.dp.toPx() }) {
            val muteBtnX = with(density) { (startPaddingPx - 64.dp.toPx()).toDp() }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = muteBtnX)
                    .width(54.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (track.isMuted) Color(0xFF2E1B20) else Color(0xFF191B22))
                    .border(
                        width = 0.8.dp,
                        color = if (track.isMuted) Color(0xFFFF6B6B).copy(alpha = 0.45f) else Color(0xFF282B36),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onToggleMainVideoMute)
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (track.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (track.isMuted) "Ativar áudio do vídeo" else "Silenciar áudio do vídeo",
                    tint = if (track.isMuted) Color(0xFFFF7B7B) else Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (track.isMuted) "Mudo" else "Silenciar",
                    color = if (track.isMuted) Color(0xFFFF9E9E) else Color.White.copy(alpha = 0.72f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }

        sortedClips.forEachIndexed { index, clip ->
            var dragDeltaPx by remember(clip.id, clip.startPositionUs) { mutableFloatStateOf(0f) }
            var leftTrimDeltaPx by remember(clip.id, clip.durationUs) { mutableFloatStateOf(0f) }
            var rightTrimDeltaPx by remember(clip.id, clip.durationUs) { mutableFloatStateOf(0f) }

            val baseStartPx = startPaddingPx + (clip.startPositionUs * pxPerUs)
            val baseWidthPx = clip.durationUs * pxPerUs

            val effectiveStartPx = (baseStartPx + dragDeltaPx + leftTrimDeltaPx).coerceAtLeast(startPaddingPx)
            val effectiveWidthPx = (baseWidthPx - leftTrimDeltaPx + rightTrimDeltaPx)
                .coerceAtLeast(with(density) { 22.dp.toPx() })

            val clipStartDp = with(density) { effectiveStartPx.toDp() }
            val clipWidthDp = with(density) { effectiveWidthPx.toDp() }
            val previewDurationUs = (effectiveWidthPx / pxPerUs.coerceAtLeast(1e-6f)).toLong().coerceAtLeast(100_000L)

            val isSelected = clip.id == selectedClipId
            val allowHorizontalMove = track.type != TrackType.VIDEO
            val hasLeftSeam = track.type == TrackType.VIDEO && index > 0 &&
                abs(clip.startPositionUs - sortedClips[index - 1].endPositionUs) <= 50_000L

            TimelineClipItem(
                clip = clip,
                trackType = track.type,
                isSelected = isSelected,
                hasLeftSeam = hasLeftSeam,
                previewDurationUs = previewDurationUs,
                thumbnailRepository = thumbnailRepository,
                onClick = { onSelectClip(track.id, clip.id) },
                onMoveDelta = if (allowHorizontalMove) {
                    { delta ->
                        dragDeltaPx = (dragDeltaPx + delta).coerceAtLeast(-clip.startPositionUs * pxPerUs)
                    }
                } else null,
                onMoveEnd = if (allowHorizontalMove) {
                    {
                        val newStartUs = (clip.startPositionUs + (dragDeltaPx / pxPerUs).toLong()).coerceAtLeast(0L)
                        dragDeltaPx = 0f
                        onMoveClip(track.id, clip.id, newStartUs)
                    }
                } else null,
                onTrimLeftDelta = { delta ->
                    val maxRight = baseWidthPx - with(density) { 26.dp.toPx() }
                    leftTrimDeltaPx = (leftTrimDeltaPx + delta).coerceIn(-baseWidthPx, maxRight)
                },
                onTrimLeftEnd = {
                    val deltaUs = (leftTrimDeltaPx / pxPerUs).toLong()
                    leftTrimDeltaPx = 0f
                    applyTrimDelta(clip, deltaStartUs = deltaUs, deltaEndUs = 0L) { s, e ->
                        onTrimClip(track.id, clip.id, s, e)
                    }
                },
                onTrimRightDelta = { delta ->
                    val minDelta = -(baseWidthPx - with(density) { 26.dp.toPx() })
                    rightTrimDeltaPx = (rightTrimDeltaPx + delta).coerceAtLeast(minDelta)
                },
                onTrimRightEnd = {
                    val deltaUs = (rightTrimDeltaPx / pxPerUs).toLong()
                    rightTrimDeltaPx = 0f
                    applyTrimDelta(clip, deltaStartUs = 0L, deltaEndUs = deltaUs) { s, e ->
                        onTrimClip(track.id, clip.id, s, e)
                    }
                },
                modifier = Modifier
                    .offset(x = clipStartDp)
                    .width(clipWidthDp)
                    .fillMaxHeight()
                    .padding(vertical = if (track.type == TrackType.VIDEO) 4.dp else 3.dp)
                    .zIndex(if (isSelected) 1.5f else 0f)
            )

            // Marcadores de losango (Quadros-Chave) isolados em sub-composable para evitar recomposição da trilha em 60Hz
            val keyframes = clip.clipKeyframes
            if (keyframes.isNotEmpty()) {
                ClipKeyframeDiamondsOverlay(
                    trackId = track.id,
                    clip = clip,
                    keyframes = keyframes,
                    isClipSelected = isSelected,
                    baseStartPx = baseStartPx,
                    dragDeltaPx = dragDeltaPx,
                    effectiveStartPx = effectiveStartPx,
                    effectiveWidthPx = effectiveWidthPx,
                    pxPerUs = pxPerUs,
                    fallbackPositionUs = currentPositionUs,
                    playbackPositionUs = playbackPositionUs,
                    onKeyframeClick = onKeyframeClick,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }

            // Marcadores de Ritmo (Beats) estilo CapCut (pontos amarelos clicáveis)
            val beats = when (clip) {
                is VideoClip -> clip.beatMarkers
                is AudioClip -> clip.beatMarkers
                else -> emptyList()
            }
            if (beats.isNotEmpty()) {
                beats.forEach { beat ->
                    val beatX = baseStartPx + dragDeltaPx + (beat.timeOffsetUs * pxPerUs)
                    if (beatX >= effectiveStartPx - 3f && beatX <= effectiveStartPx + effectiveWidthPx + 3f) {
                        val beatDp = with(density) { beatX.toDp() } - 4.dp
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = beatDp, y = (-6).dp)
                                .size(8.dp)
                                .zIndex(2.5f)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color(0xFFFFD600))
                                .border(0.8.dp, Color(0xFF0A0B0E), androidx.compose.foundation.shape.CircleShape)
                                .clickable { onKeyframeClick(track.id, clip.id, beat.timeOffsetUs) }
                        )
                    }
                }
            }
        }

        // Botões de Transição [|] entre clipes adjacentes de vídeo + botão "+" no final da trilha
        if (track.type == TrackType.VIDEO) {
            for (i in 0 until sortedClips.size - 1) {
                val prevClip = sortedClips[i]
                val nextClip = sortedClips[i + 1] as? VideoClip ?: continue
                if (abs(nextClip.startPositionUs - prevClip.endPositionUs) > 50_000L) continue

                val seamX = startPaddingPx + (nextClip.startPositionUs * pxPerUs)
                val seamDp = with(density) { seamX.toDp() } - 9.dp
                val hasTransition = !nextClip.transitionIn.isNullOrBlank() && nextClip.transitionIn != "none"

                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (hasTransition) Color(0xFF00D8F5) else Color(0xFF1A1C23),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = seamDp)
                        .size(18.dp)
                        .zIndex(3f)
                        .border(
                            width = 1.2.dp,
                            color = if (hasTransition) Color.White else Color.White.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(5.dp)
                        )
                        .clickable { onTransitionBadgeClick(track.id, nextClip.id) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(9.dp)
                                .background(if (hasTransition) Color(0xFF0A0B0E) else Color.White, RoundedCornerShape(1.dp))
                        )
                    }
                }
            }

            val videoEndUs = sortedClips.maxOfOrNull { it.endPositionUs } ?: 0L
            val addBtnX = with(density) { (startPaddingPx + videoEndUs * pxPerUs).toDp() } + 8.dp
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF20222A),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = addBtnX)
                    .size(width = 38.dp, height = 44.dp)
                    .border(1.dp, Color(0xFF333644), RoundedCornerShape(8.dp))
                    .clickable(onClick = onAddMediaAtEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Adicionar clipe ao final",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipKeyframeDiamondsOverlay(
    trackId: String,
    clip: Clip,
    keyframes: List<br.com.fpagency.fpedit.domain.model.ClipKeyframe>,
    isClipSelected: Boolean,
    baseStartPx: Float,
    dragDeltaPx: Float,
    effectiveStartPx: Float,
    effectiveWidthPx: Float,
    pxPerUs: Float,
    fallbackPositionUs: Long,
    playbackPositionUs: StateFlow<Long>?,
    onKeyframeClick: (trackId: String, clipId: String, timeOffsetUs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val livePosUs by if (playbackPositionUs != null) {
        playbackPositionUs.collectAsStateWithLifecycle()
    } else {
        rememberUpdatedState(fallbackPositionUs)
    }
    val clipLocalPlayheadUs = livePosUs - clip.startPositionUs
    val activeNearKfId = KeyframeInterpolator.findKeyframeNear(keyframes, clipLocalPlayheadUs)?.id
    val insideClip = livePosUs >= clip.startPositionUs && livePosUs <= clip.endPositionUs

    keyframes.forEach { kf ->
        val kfXpx = baseStartPx + dragDeltaPx + (kf.timeOffsetUs * pxPerUs)
        if (kfXpx >= effectiveStartPx - 4f && kfXpx <= effectiveStartPx + effectiveWidthPx + 4f) {
            val kfDp = with(density) { kfXpx.toDp() } - 10.dp
            KeyframeDiamondMarker(
                isActive = kf.id == activeNearKfId && insideClip,
                isClipSelected = isClipSelected,
                onClick = { onKeyframeClick(trackId, clip.id, kf.timeOffsetUs) },
                modifier = modifier
                    .offset(x = kfDp)
                    .zIndex(2.4f)
            )
        }
    }
}

private fun applyTrimDelta(
    clip: Clip,
    deltaStartUs: Long,
    deltaEndUs: Long,
    onCommit: (Long, Long) -> Unit
) {
    when (clip) {
        is VideoClip -> {
            val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
            val newStart = (clip.sourceStartUs + (deltaStartUs * speed).toLong()).coerceAtLeast(0L)
            val newEnd = (clip.sourceEndUs + (deltaEndUs * speed).toLong()).coerceAtLeast(newStart + 100_000L)
            onCommit(newStart, newEnd)
        }
        is AudioClip -> {
            val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
            val newStart = (clip.sourceStartUs + (deltaStartUs * speed).toLong()).coerceAtLeast(0L)
            val newEnd = (clip.sourceEndUs + (deltaEndUs * speed).toLong()).coerceAtLeast(newStart + 100_000L)
            onCommit(newStart, newEnd)
        }
        is OverlayClip -> {
            val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
            val newStart = (clip.sourceStartUs + (deltaStartUs * speed).toLong()).coerceAtLeast(0L)
            val newEnd = (clip.sourceEndUs + (deltaEndUs * speed).toLong()).coerceAtLeast(newStart + 100_000L)
            onCommit(newStart, newEnd)
        }
        is TextOverlay -> {
            val newDur = (clip.durationUs + deltaEndUs - deltaStartUs).coerceAtLeast(200_000L)
            onCommit(0L, newDur)
        }
        is SubtitleClip -> {
            val newDur = (clip.durationUs + deltaEndUs - deltaStartUs).coerceAtLeast(200_000L)
            onCommit(0L, newDur)
        }
    }
}

@Composable
private fun TimelineClipItem(
    clip: Clip,
    trackType: TrackType,
    isSelected: Boolean,
    hasLeftSeam: Boolean,
    previewDurationUs: Long,
    thumbnailRepository: ThumbnailRepository?,
    onClick: () -> Unit,
    onMoveDelta: ((Float) -> Unit)? = null,
    onMoveEnd: (() -> Unit)? = null,
    onTrimLeftDelta: (Float) -> Unit = {},
    onTrimLeftEnd: () -> Unit = {},
    onTrimRightDelta: (Float) -> Unit = {},
    onTrimRightEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedColor = Color.White
    val cornerRadius = if (trackType == TrackType.VIDEO) 7.dp else 6.dp
    val cornerShape = RoundedCornerShape(cornerRadius)
    val handleWidth = if (trackType == TrackType.VIDEO) 14.dp else 11.dp

    val (bgColor, unselectedBorderColor) = when (trackType) {
        TrackType.VIDEO -> Color(0xFF191D26) to Color(0xFF2B3140)
        TrackType.AUDIO -> Color(0xFF143C42) to Color(0xFF205E68)
        TrackType.TEXT -> Color(0xFF4B2823) to Color(0xFF6F3E37)
        TrackType.EFFECT -> Color(0xFF3E294D) to Color(0xFF63417A)
        TrackType.OVERLAY -> Color(0xFF1D3352) to Color(0xFF2F5382)
        TrackType.SUBTITLE -> Color(0xFF3E2E19) to Color(0xFF664D2B)
    }

    Box(
        modifier = modifier
            .clip(cornerShape)
            .background(bgColor)
            .then(
                if (onMoveDelta != null && onMoveEnd != null) {
                    Modifier.pointerInput(clip.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = { onMoveEnd() },
                            onDragCancel = { onMoveEnd() }
                        ) { change, dragAmount ->
                            change.consume()
                            onMoveDelta(dragAmount)
                        }
                    }
                } else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        when (clip) {
            is VideoClip -> VideoClipContent(
                clip = clip,
                isSelected = isSelected,
                hasLeftSeam = hasLeftSeam,
                previewDurationUs = previewDurationUs,
                thumbnailRepository = thumbnailRepository
            )
            is AudioClip -> AudioClipContent(clip = clip)
            is TextOverlay -> TextClipContent(clip = clip)
            is OverlayClip -> OverlayClipContent(clip = clip)
            is SubtitleClip -> SubtitleClipContent(clip = clip)
        }

        // Borda nítida sobreposta
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (isSelected) 2.dp else 0.8.dp,
                    color = if (isSelected) selectedColor else unselectedBorderColor,
                    shape = cornerShape
                )
        )

        // Alças brancas de Trim estilo CapCut com barra vertical interna
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(handleWidth)
                    .fillMaxHeight()
                    .background(selectedColor, shape = RoundedCornerShape(topStart = cornerRadius, bottomStart = cornerRadius))
                    .pointerInput(clip.id, "left") {
                        detectHorizontalDragGestures(
                            onDragEnd = { onTrimLeftEnd() },
                            onDragCancel = { onTrimLeftEnd() }
                        ) { change, dragAmount ->
                            change.consume()
                            onTrimLeftDelta(dragAmount)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.2.dp)
                        .height(if (trackType == TrackType.VIDEO) 16.dp else 12.dp)
                        .background(Color(0xFF14151A), RoundedCornerShape(2.dp))
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(handleWidth)
                    .fillMaxHeight()
                    .background(selectedColor, shape = RoundedCornerShape(topEnd = cornerRadius, bottomEnd = cornerRadius))
                    .pointerInput(clip.id, "right") {
                        detectHorizontalDragGestures(
                            onDragEnd = { onTrimRightEnd() },
                            onDragCancel = { onTrimRightEnd() }
                        ) { change, dragAmount ->
                            change.consume()
                            onTrimRightDelta(dragAmount)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.2.dp)
                        .height(if (trackType == TrackType.VIDEO) 16.dp else 12.dp)
                        .background(Color(0xFF14151A), RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun VideoClipContent(
    clip: VideoClip,
    isSelected: Boolean,
    hasLeftSeam: Boolean,
    previewDurationUs: Long,
    thumbnailRepository: ThumbnailRepository?,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val clipWidthDp = maxWidth
        val slotCount = ceil(clipWidthDp / 42.dp).toInt().coerceIn(1, 48)
        val sourceSpanUs = (clip.sourceEndUs - clip.sourceStartUs).coerceAtLeast(0L)

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Start
        ) {
            repeat(slotCount) { i ->
                val rawTimeUs = if (slotCount <= 1) {
                    clip.sourceStartUs
                } else {
                    clip.sourceStartUs + (i * sourceSpanUs / slotCount)
                }
                // Quantiza em 100ms para reaproveitar cache durante zoom por pinça
                val quantizedTimeUs = (rawTimeUs / 100_000L) * 100_000L
                AsyncVideoThumbnailItem(
                    sourceUri = clip.sourceUri,
                    timeUs = quantizedTimeUs,
                    isImage = clip.isImage,
                    thumbnailRepository = thumbnailRepository,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Oculta badges quando o clipe estiver muito estreito para evitar cortes/quebras de texto
        if (clipWidthDp >= 40.dp) {
            val badgeStartPad = when {
                isSelected -> 18.dp
                hasLeftSeam -> 13.dp
                else -> 6.dp
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = badgeStartPad, end = if (isSelected) 16.dp else 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val durationSec = previewDurationUs / 1_000_000f
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.58f)
                ) {
                    Text(
                        text = String.format(Locale.ROOT, "%.1fs", durationSec),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                if (clipWidthDp >= 78.dp && abs(clip.playbackSpeed - 1.0f) > 0.05f) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF00D8F5).copy(alpha = 0.92f)
                    ) {
                        Text(
                            text = "${String.format(Locale.ROOT, "%.1f", clip.playbackSpeed)}x",
                            color = Color(0xFF090B0D),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                if (clipWidthDp >= 72.dp && (clip.isMuted || clip.volume == 0f)) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier
                                .padding(2.dp)
                                .size(10.dp)
                        )
                    }
                }

                if (clipWidthDp >= 64.dp && clip.isFreezeFrame) {
                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF00D8F5).copy(alpha = 0.85f)) {
                        Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = "Congelado",
                            tint = Color(0xFF090B0D),
                            modifier = Modifier.padding(2.dp).size(10.dp)
                        )
                    }
                }

                if (clipWidthDp >= 64.dp && clip.isReversed) {
                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF00D8F5).copy(alpha = 0.85f)) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Reverso",
                            tint = Color(0xFF090B0D),
                            modifier = Modifier.padding(2.dp).size(10.dp)
                        )
                    }
                }

                if (clipWidthDp >= 64.dp && clip.linkGroupId != null) {
                    Surface(shape = RoundedCornerShape(4.dp), color = Color.Black.copy(alpha = 0.65f)) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Vinculado",
                            tint = Color(0xFF00D8F5),
                            modifier = Modifier.padding(2.dp).size(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AsyncVideoThumbnailItem(
    sourceUri: String,
    timeUs: Long,
    isImage: Boolean,
    thumbnailRepository: ThumbnailRepository?,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(sourceUri, timeUs) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(sourceUri, timeUs, isImage, thumbnailRepository) {
        if (!isImage && thumbnailRepository != null) {
            bitmap = thumbnailRepository.getThumbnail(sourceUri, timeUs)
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF1A202C)),
        contentAlignment = Alignment.Center
    ) {
        val currentBitmap = bitmap
        if (isImage) {
            coil.compose.AsyncImage(
                model = android.net.Uri.parse(sourceUri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.22f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun AudioClipContent(
    clip: AudioClip,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val bottomY = height - 4.dp.toPx()
            val barSpacing = 3.5.dp.toPx()
            val barWidth = 1.8.dp.toPx()
            var x = 14.dp.toPx()

            val waveformHeights = listOf(0.35f, 0.72f, 0.28f, 0.92f, 0.55f, 0.80f, 0.22f, 0.65f, 0.96f, 0.42f, 0.75f, 0.30f)
            var index = 0

            while (x < width - 14.dp.toPx()) {
                val amplitude = waveformHeights[index % waveformHeights.size]
                val barHeight = (height * 0.62f) * amplitude
                drawLine(
                    color = (if (clip.isMuted) Color.Gray else Color(0xFF00D8F5)).copy(alpha = 0.48f),
                    start = Offset(x, bottomY - barHeight),
                    end = Offset(x, bottomY),
                    strokeWidth = barWidth
                )
                x += barSpacing + barWidth
                index++
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (clip.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.Audiotrack,
                contentDescription = null,
                tint = if (clip.isMuted) Color(0xFFFF8A80) else Color(0xFF00D8F5),
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = clip.title.ifBlank { clip.sourceUri.substringAfterLast('/') },
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TextClipContent(
    clip: TextOverlay,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (clip.isPersistent) Icons.Rounded.AllInclusive else Icons.Rounded.TextFields,
            contentDescription = null,
            tint = if (clip.isPersistent) Color(0xFF00D8F5) else Color(0xFFFFA086),
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = clip.content.ifEmpty { "Texto" },
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OverlayClipContent(
    clip: OverlayClip,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = null,
            tint = Color(0xFF82B1FF),
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "Camada: ${clip.sourceUri.substringAfterLast('/')}",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SubtitleClipContent(
    clip: SubtitleClip,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.ClosedCaption,
            contentDescription = null,
            tint = Color(0xFFFFD54F),
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = clip.text.ifEmpty { "Legenda" },
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TimelineTrackViewPreview() {
    FPeditTheme(darkTheme = true) {
        val density = LocalDensity.current
        val pxPerUs = with(density) { 80.dp.toPx() / 1_000_000f }

        val mockVideoClip = VideoClip(
            id = "clip_1",
            sourceUri = "sample.mp4",
            startPositionUs = 1_000_000L,
            sourceStartUs = 0L,
            sourceEndUs = 5_000_000L,
            durationUs = 5_000_000L,
            playbackSpeed = 1.0f,
            volume = 1.0f,
            rotation = 0
        )

        val mockTrack = TimelineTrack(
            id = "track_1",
            projectId = "p1",
            type = TrackType.VIDEO,
            name = "Vídeo 1",
            clips = listOf(mockVideoClip),
            isMuted = false,
            isVisible = true,
            volume = 1.0f,
            order = 0
        )

        TimelineTrackView(
            track = mockTrack,
            selectedClipId = "clip_1",
            zoomLevel = 1.0f,
            pxPerUs = pxPerUs,
            startPaddingPx = 100f,
            endPaddingPx = 100f,
            totalDurationUs = 10_000_000L,
            thumbnailRepository = null,
            onSelectClip = { _, _ -> }
        )
    }
}
