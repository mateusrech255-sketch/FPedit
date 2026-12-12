package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Régua horizontal de tempo estilo CapCut:
 * rótulos tabulares limpos, pontos sutis intermediários, suporte a sub-segundos em zoom alto
 * e linha divisória inferior discreta.
 */
@Composable
fun TimelineRuler(
    durationUs: Long,
    zoomLevel: Float,
    pxPerUs: Float,
    startPaddingPx: Float,
    endPaddingPx: Float,
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    onRulerClick: ((Long) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val labelTextStyle = MaterialTheme.typography.labelSmall.copy(
        color = Color(0xFF9396A4),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )

    val secondInPx = pxPerUs * 1_000_000f
    val majorStepSec = remember(secondInPx, zoomLevel) {
        val targetPx = with(density) { 86.dp.toPx() }
        val targetSec = (targetPx / secondInPx.coerceAtLeast(0.0001f)).coerceAtLeast(0.1f)
        val candidates = listOf(0.2f, 0.5f, 1.0f, 2.0f, 5.0f, 10.0f, 30.0f, 60.0f)
        candidates.minByOrNull { abs(it - targetSec) } ?: 1.0f
    }

    val majorStepUs = (majorStepSec * 1_000_000.0).roundToLong().coerceAtLeast(100_000L)
    val minorDivisions = if (majorStepSec < 1.0f) 4 else 4
    val minorStepUs = (majorStepUs / minorDivisions).coerceAtLeast(50_000L)

    val totalWidthPx = (durationUs * pxPerUs) + startPaddingPx + endPaddingPx
    val totalWidthDp = with(density) { totalWidthPx.toDp() }

    val tickColorMajor = Color(0xFF6B6E7B)
    val tickColorMinor = Color(0xFF474A56)
    val backgroundColor = Color(0xFF0C0D11)
    val bottomHairlineColor = Color(0xFF1D1F28)

    Box(
        modifier = modifier
            .width(totalWidthDp)
            .height(height)
            .background(backgroundColor)
            .pointerInput(durationUs, pxPerUs, startPaddingPx, onRulerClick) {
                if (onRulerClick != null) {
                    detectTapGestures { offset ->
                        val clickedX = offset.x - startPaddingPx
                        val clickedUs = (clickedX / pxPerUs).toLong().coerceIn(0L, durationUs)
                        onRulerClick(clickedUs)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val canvasHeight = size.height
            val centerY = canvasHeight * 0.48f
            val dotRadius = 1.15.dp.toPx()
            val majorTickHeight = 4.dp.toPx()

            var stepIndex = 0L
            var timeUs = 0L
            while (timeUs <= durationUs + minorStepUs / 2) {
                val clampedTimeUs = timeUs.coerceAtMost(durationUs)
                val x = startPaddingPx + (clampedTimeUs * pxPerUs)
                val isMajor = (stepIndex % minorDivisions) == 0L

                if (isMajor) {
                    val timeText = formatRulerLabel(clampedTimeUs, majorStepSec)
                    val textLayout = textMeasurer.measure(
                        text = timeText,
                        style = labelTextStyle
                    )
                    val textX = x - (textLayout.size.width / 2f)
                    val textY = (centerY - textLayout.size.height / 2f).coerceAtLeast(1f)

                    drawText(
                        textLayoutResult = textLayout,
                        topLeft = Offset(textX, textY)
                    )
                    drawLine(
                        color = tickColorMajor,
                        start = Offset(x, canvasHeight - majorTickHeight),
                        end = Offset(x, canvasHeight - 0.8.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                } else if (clampedTimeUs < durationUs) {
                    drawCircle(
                        color = tickColorMinor,
                        radius = dotRadius,
                        center = Offset(x, centerY)
                    )
                }

                stepIndex++
                timeUs = stepIndex * minorStepUs
                if (clampedTimeUs >= durationUs && stepIndex * minorStepUs > durationUs) break
            }

            // Linha divisória inferior estilo CapCut (topAlignLine)
            drawLine(
                color = bottomHairlineColor,
                start = Offset(0f, canvasHeight - 0.5.dp.toPx()),
                end = Offset(size.width, canvasHeight - 0.5.dp.toPx()),
                strokeWidth = 0.8.dp.toPx()
            )
        }
    }
}

private fun formatRulerLabel(timeUs: Long, majorStepSec: Float): String {
    if (majorStepSec < 1.0f && (timeUs % 1_000_000L) != 0L) {
        val sec = timeUs / 1_000_000f
        return String.format(Locale.ROOT, "%.1fs", sec)
    }
    val totalSeconds = (timeUs.coerceAtLeast(0L) / 1_000_000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

@Preview(showBackground = true)
@Composable
private fun TimelineRulerPreview() {
    FPeditTheme(darkTheme = true) {
        val density = LocalDensity.current
        val pxPerUs = with(density) { 80.dp.toPx() / 1_000_000f }
        TimelineRuler(
            durationUs = 15_000_000L,
            zoomLevel = 1.0f,
            pxPerUs = pxPerUs,
            startPaddingPx = 100f,
            endPaddingPx = 100f
        )
    }
}
