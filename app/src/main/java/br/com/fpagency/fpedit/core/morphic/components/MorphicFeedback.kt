package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/**
 * Indicador de carregamento circular. Sob redução de movimento o arco fica estático (informação preservada
 * pelo rótulo semântico "Carregando"), sem animação contínua.
 */
@Composable
fun MorphicLoading(
    modifier: Modifier = Modifier,
    diameter: Dp = 32.dp,
    color: Color = LocalMorphicPalette.current.accentOnSurface,
) {
    val motion = LocalMorphicMotion.current
    // State lido na fase de desenho: a animação contínua nunca recompõe.
    val rotation: State<Float> = if (motion.reducedMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "morphic-loading").animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
            label = "rotation",
        )
    }
    Canvas(
        modifier = modifier
            .size(diameter)
            .semantics { contentDescription = "Carregando" },
    ) {
        val stroke = this.size.minDimension / 9f
        val inset = stroke / 2f
        drawArc(
            color = color.copy(alpha = 0.22f), startAngle = 0f, sweepAngle = 360f, useCenter = false,
            topLeft = Offset(inset, inset), size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(stroke),
        )
        drawArc(
            color = color, startAngle = rotation.value - 90f, sweepAngle = 100f, useCenter = false,
            topLeft = Offset(inset, inset), size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * Barra de progresso linear. [progress] ∈ [0,1] = determinada; `null` = indeterminada
 * (segmento deslizante; estático sob redução de movimento).
 */
@Composable
fun MorphicProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    color: Color = LocalMorphicPalette.current.accent,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val sweep: State<Float> = if (progress == null && !motion.reducedMotion) {
        rememberInfiniteTransition(label = "morphic-progress").animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "sweep",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val sem = Modifier.semantics {
        progressBarRangeInfo = if (progress != null) ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        else ProgressBarRangeInfo.Indeterminate
    }
    Canvas(modifier = modifier.fillMaxWidth().height(height).then(sem)) {
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(palette.surfaceHighest, size = size, cornerRadius = r)
        val (start, w) = when {
            progress != null -> 0f to size.width * progress.coerceIn(0f, 1f)
            motion.reducedMotion -> 0f to size.width * 0.4f
            else -> {
                val seg = size.width * 0.35f
                (size.width + seg) * sweep.value - seg to seg
            }
        }
        val left = start.coerceAtLeast(0f)
        val right = (start + w).coerceAtMost(size.width)
        if (right > left) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(lerp(color, Color.White, 0.22f), lerp(color, Color.Black, 0.15f)),
                    startY = 0f, endY = size.height,
                ),
                topLeft = Offset(left, 0f), size = Size(right - left, size.height), cornerRadius = r,
            )
        }
    }
}

/** Placeholder de carregamento de conteúdo (shimmer desligado sob redução de movimento). */
@Composable
fun MorphicSkeleton(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MorphicShapeTokens.shapeSm,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val phase: State<Float> = if (motion.reducedMotion) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "morphic-skeleton").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "shimmer",
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val base = palette.surfaceHigh
                val hi = lerp(base, palette.onSurface, 0.08f)
                onDrawBehind {
                    val w = size.width
                    val x = (w * 2f) * phase.value - w
                    drawRect(
                        Brush.horizontalGradient(listOf(base, hi, base), startX = x, endX = x + w),
                    )
                }
            }
            .semantics { contentDescription = "Carregando conteúdo" },
    )
}

/** Diálogo modal Morphic: superfície `Modal` com título semântico, conteúdo e ações. */
@Composable
fun MorphicDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    properties: DialogProperties = DialogProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMorphicPalette.current
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        MorphicSurface(
            modifier = modifier.fillMaxWidth(),
            material = MorphicMaterials.Adaptive,
            shape = MorphicShapeTokens.shapeXl,
            elevation = MorphicElevation.Modal,
        ) {
            Column(Modifier.padding(MorphicSpacingTokens.xl)) {
                Text(
                    title, style = MorphicTypographyTokens.title, color = palette.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(MorphicSpacingTokens.md))
                content()
                Spacer(Modifier.height(MorphicSpacingTokens.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions() }
            }
        }
    }
}

/** Notificação/snackbar inline: mensagem anunciada ao TalkBack (live region) com ação opcional. */
@Composable
fun MorphicNotification(
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val palette = LocalMorphicPalette.current
    MorphicSurface(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        material = MorphicMaterials.Adaptive,
        shape = MorphicShapeTokens.shapeMd,
        elevation = MorphicElevation.Overlay,
    ) {
        Row(
            Modifier.padding(horizontal = MorphicSpacingTokens.lg, vertical = MorphicSpacingTokens.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.md),
        ) {
            Text(message, color = palette.onSurface, style = MorphicTypographyTokens.body, modifier = Modifier.weight(1f, fill = false))
            action?.invoke()
        }
    }
}
