package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import br.com.fpagency.fpedit.domain.timeline.endPositionUs
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs

/**
 * Componente Principal da Timeline Multitrack Interativa estilo CapCut.
 * Playhead central branco fixo, régua tabular com sub-segundos, pinça para zoom,
 * trilhas compactas apenas para faixas ativas, botão "+ Adicionar áudio" e transições [|].
 */
@Composable
fun InteractiveTimeline(
    project: Project?,
    currentPositionUs: Long,
    durationUs: Long,
    selectedClipId: String?,
    zoomLevel: Float,
    thumbnailRepository: ThumbnailRepository?,
    playbackPositionUs: StateFlow<Long>? = null,
    onSeek: (Long) -> Unit,
    onScrubStart: () -> Unit = {},
    onScrubEnd: () -> Unit = {},
    onSelectClip: (trackId: String?, clipId: String?) -> Unit,
    onMoveClip: (trackId: String, clipId: String, newStartUs: Long) -> Unit = { _, _, _ -> },
    onTrimClip: (trackId: String, clipId: String, newSourceStartUs: Long, newSourceEndUs: Long) -> Unit = { _, _, _, _ -> },
    onAddMedia: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onTransitionBadgeClick: (trackId: String, clipId: String) -> Unit = { _, _ -> },
    onKeyframeClick: (trackId: String, clipId: String, timeOffsetUs: Long) -> Unit = { _, _, _ -> },
    onToggleMainVideoMute: () -> Unit = {},
    onQuickAddAudio: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    val basePxPerUs = with(density) { 80.dp.toPx() / 1_000_000f }
    val pxPerUs = remember(zoomLevel, density) { basePxPerUs * zoomLevel }

    val effectiveDurationUs = durationUs.coerceAtLeast(project?.durationUs ?: 5_000_000L).coerceAtLeast(5_000_000L)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0C0D11))
    ) {
        // Barra Superior compacta da Timeline (+ Mídia e Controles de Zoom)
        TimelineControlHeader(
            zoomLevel = zoomLevel,
            onAddMedia = onAddMedia,
            onZoomChange = onZoomChange
        )

        if (project == null || project.tracks.isEmpty()) {
            EmptyTimelinePlaceholder(
                onAddMedia = onAddMedia,
                modifier = Modifier.weight(1f)
            )
        } else {
            val latestZoom by rememberUpdatedState(zoomLevel)
            val latestOnZoomChange by rememberUpdatedState(onZoomChange)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomFactor = event.calculateZoom()
                                    if (abs(zoomFactor - 1f) > 0.01f) {
                                        latestOnZoomChange((latestZoom * zoomFactor).coerceIn(0.2f, 5.0f))
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            ) {
                val viewportWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(100f)
                val playheadOffsetX = viewportWidthPx / 2f

                val horizontalScrollState = rememberScrollState()
                val verticalScrollState = rememberScrollState()

                val latestOnSeek by rememberUpdatedState(onSeek)
                val latestOnScrubStart by rememberUpdatedState(onScrubStart)
                val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)
                var latestLivePosUs by remember { mutableLongStateOf(currentPositionUs) }
                if (playbackPositionUs == null) {
                    latestLivePosUs = currentPositionUs
                }
                var wasUserScrolling by remember { mutableStateOf(false) }

                // Sincroniza o scroll sem recompor toda a timeline durante playback 60Hz
                LaunchedEffect(playbackPositionUs, pxPerUs) {
                    val flow = playbackPositionUs ?: return@LaunchedEffect
                    flow.collect { posUs ->
                        latestLivePosUs = posUs
                        if (!horizontalScrollState.isScrollInProgress) {
                            val targetScrollPx = (posUs * pxPerUs).toInt()
                            if (abs(horizontalScrollState.value - targetScrollPx) > 2) {
                                horizontalScrollState.scrollTo(targetScrollPx.coerceIn(0, horizontalScrollState.maxValue))
                            }
                        }
                    }
                }
                if (playbackPositionUs == null) {
                    val targetScrollPx = (currentPositionUs * pxPerUs).toInt()
                    LaunchedEffect(targetScrollPx, pxPerUs) {
                        if (!horizontalScrollState.isScrollInProgress && abs(horizontalScrollState.value - targetScrollPx) > 2) {
                            horizontalScrollState.scrollTo(targetScrollPx.coerceIn(0, horizontalScrollState.maxValue))
                        }
                    }
                }

                // Sincronização do arrasto manual da timeline -> Seek (ScrollState -> Media Player) + Haptics nos batimentos/cortes
                val haptic = LocalHapticFeedback.current
                val magneticTargetsUs = remember(project.tracks) {
                    val targets = mutableListOf<Long>()
                    project.tracks.forEach { track ->
                        track.clips.forEach { clip ->
                            targets.add(clip.startPositionUs)
                            targets.add(clip.endPositionUs)
                            when (clip) {
                                is VideoClip -> clip.beatMarkers.forEach { targets.add(clip.startPositionUs + it.timeOffsetUs) }
                                is AudioClip -> clip.beatMarkers.forEach { targets.add(clip.startPositionUs + it.timeOffsetUs) }
                                else -> Unit
                            }
                        }
                    }
                    targets.distinct()
                }
                LaunchedEffect(horizontalScrollState, pxPerUs, effectiveDurationUs, magneticTargetsUs) {
                    var lastHapticTimeMs = 0L
                    var lastScrubUs = latestLivePosUs
                    snapshotFlow { horizontalScrollState.value to horizontalScrollState.isScrollInProgress }
                        .collect { (scrollValue, isScrolling) ->
                            if (isScrolling) {
                                if (!wasUserScrolling) {
                                    wasUserScrolling = true
                                    latestOnScrubStart()
                                }
                                val newPosUs = (scrollValue / pxPerUs).toLong().coerceIn(0L, effectiveDurationUs)
                                val nowMs = android.os.SystemClock.elapsedRealtime()
                                if (nowMs - lastHapticTimeMs >= 60L) {
                                    val low = minOf(lastScrubUs, newPosUs)
                                    val high = maxOf(lastScrubUs, newPosUs)
                                    if (low != high && magneticTargetsUs.any { it in (low + 1)..high }) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        lastHapticTimeMs = nowMs
                                    }
                                }
                                lastScrubUs = newPosUs
                                if (abs(newPosUs - latestLivePosUs) > 5_000L) {
                                    latestOnSeek(newPosUs)
                                }
                            } else if (wasUserScrolling) {
                                wasUserScrolling = false
                                val finalPosUs = (scrollValue / pxPerUs).toLong().coerceIn(0L, effectiveDurationUs)
                                lastScrubUs = finalPosUs
                                latestOnSeek(finalPosUs)
                                latestOnScrubEnd()
                            }
                        }
                }

                // Exibe faixa principal de vídeo + apenas trilhas que possuem clipes (como no CapCut)
                val visibleTracks = remember(project.tracks) {
                    project.tracks
                        .filter { it.type == TrackType.VIDEO || it.clips.isNotEmpty() }
                        .sortedBy { it.order }
                }
                val hasAudioTrack = remember(visibleTracks) {
                    visibleTracks.any { it.type == TrackType.AUDIO && it.clips.isNotEmpty() }
                }
                val rulerHeight = 26.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .preferredFrameRate(
                            if (wasUserScrolling) FrameRateCategory.High else FrameRateCategory.Default
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        TimelineRuler(
                            durationUs = effectiveDurationUs,
                            zoomLevel = zoomLevel,
                            pxPerUs = pxPerUs,
                            startPaddingPx = playheadOffsetX,
                            endPaddingPx = playheadOffsetX,
                            height = rulerHeight,
                            onRulerClick = { seekTimeUs ->
                                onScrubStart()
                                onSeek(seekTimeUs)
                            }
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(verticalScrollState)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    onSelectClip(null, null)
                                },
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Spacer(modifier = Modifier.height(3.dp))
                            visibleTracks.forEach { track ->
                                TimelineTrackView(
                                    track = track,
                                    selectedClipId = selectedClipId,
                                    currentPositionUs = currentPositionUs,
                                    playbackPositionUs = playbackPositionUs,
                                    zoomLevel = zoomLevel,
                                    pxPerUs = pxPerUs,
                                    startPaddingPx = playheadOffsetX,
                                    endPaddingPx = playheadOffsetX,
                                    totalDurationUs = effectiveDurationUs,
                                    thumbnailRepository = thumbnailRepository,
                                    onSelectClip = onSelectClip,
                                    onEmptyClick = { onSelectClip(null, null) },
                                    onMoveClip = onMoveClip,
                                    onTrimClip = onTrimClip,
                                    onTransitionBadgeClick = onTransitionBadgeClick,
                                    onKeyframeClick = onKeyframeClick,
                                    onToggleMainVideoMute = onToggleMainVideoMute,
                                    onAddMediaAtEnd = onAddMedia
                                )
                            }

                            // Faixa rápida estilo CapCut "+ Adicionar áudio" compacta logo abaixo das faixas ativas
                            if (!hasAudioTrack) {
                                val ghostStartDp = with(density) { playheadOffsetX.toDp() }
                                Box(
                                    modifier = Modifier
                                        .width(with(density) { ((effectiveDurationUs * pxPerUs) + playheadOffsetX * 2).toDp() })
                                        .height(34.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF15171E),
                                        modifier = Modifier
                                            .offset(x = ghostStartDp)
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(0.8.dp, Color(0xFF252834), RoundedCornerShape(6.dp))
                                            .clickable(onClick = onQuickAddAudio)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Audiotrack,
                                                contentDescription = null,
                                                tint = Color(0xFF00D8F5),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "+ Adicionar áudio",
                                                color = Color.White.copy(alpha = 0.82f),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }

                    // Agulha / Playhead Central Branca estilo CapCut
                    PlayheadNeedleOverlay(
                        playheadOffsetX = playheadOffsetX,
                        rulerHeightPx = with(density) { rulerHeight.toPx() }
                    )

                    // Pill discreto de tempo preciso durante scrubbing manual
                    ScrubbingTimePill(
                        visible = wasUserScrolling,
                        fallbackPositionUs = currentPositionUs,
                        playbackPositionUs = playbackPositionUs,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 8.dp, top = 32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrubbingTimePill(
    visible: Boolean,
    fallbackPositionUs: Long,
    playbackPositionUs: StateFlow<Long>?,
    modifier: Modifier = Modifier
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val livePosUs by if (playbackPositionUs != null) {
            playbackPositionUs.collectAsStateWithLifecycle()
        } else {
            rememberUpdatedState(fallbackPositionUs)
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0xCC161820),
            modifier = Modifier.border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
        ) {
            val sec = livePosUs.coerceAtLeast(0L) / 1_000_000.0
            Text(
                text = String.format(Locale.ROOT, "%.2fs", sec),
                style = TextStyle(
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun TimelineControlHeader(
    zoomLevel: Float,
    onAddMedia: () -> Unit,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F1015))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddMedia,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1E2029),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(25.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Adicionar Mídia",
                    tint = Color(0xFF00D8F5),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Mídia",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { onZoomChange((zoomLevel / 1.25f).coerceAtLeast(0.2f)) },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOut,
                        contentDescription = "Reduzir Zoom",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = "${(zoomLevel * 100).toInt()}%",
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.padding(horizontal = 3.dp)
                )

                IconButton(
                    onClick = { onZoomChange((zoomLevel * 1.25f).coerceAtMost(5.0f)) },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Aumentar Zoom",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF1A1C24))
    }
}

@Composable
private fun PlayheadNeedleOverlay(
    playheadOffsetX: Float,
    rulerHeightPx: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val playheadOffsetDp = with(density) { playheadOffsetX.toDp() }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .offset(x = playheadOffsetDp - 5.dp)
            .width(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val capY = (rulerHeightPx * 0.78f).coerceAtLeast(10.dp.toPx())

            // Sombra sutil para destacar sobre miniaturas claras
            drawLine(
                color = Color.Black.copy(alpha = 0.45f),
                start = Offset(centerX, capY),
                end = Offset(centerX, size.height),
                strokeWidth = 3.8.dp.toPx()
            )

            // Linha branca fina estilo CapCut
            drawLine(
                color = Color.White,
                start = Offset(centerX, capY),
                end = Offset(centerX, size.height),
                strokeWidth = 1.8.dp.toPx()
            )

            // Cabeça circular discreta na régua
            drawCircle(
                color = Color.White,
                radius = 3.2.dp.toPx(),
                center = Offset(centerX, capY)
            )
        }
    }
}

@Composable
private fun EmptyTimelinePlaceholder(
    onAddMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0C0D11)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AddPhotoAlternate,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = "Nenhuma mídia adicionada na linha do tempo",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Button(
                onClick = onAddMedia,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00D8F5),
                    contentColor = Color(0xFF090B0D)
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Adicionar Mídia", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun InteractiveTimelinePreview() {
    FPeditTheme(darkTheme = true) {
        InteractiveTimeline(
            project = null,
            currentPositionUs = 2_000_000L,
            durationUs = 10_000_000L,
            selectedClipId = null,
            zoomLevel = 1.0f,
            thumbnailRepository = null,
            onSeek = {},
            onSelectClip = { _, _ -> },
            onAddMedia = {},
            onZoomChange = {}
        )
    }
}
