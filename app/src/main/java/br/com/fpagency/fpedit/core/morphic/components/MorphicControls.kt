package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.morphicSelectable
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.morphicSurface
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Chip selecionável (filtro/opção). Selecionado = superfície tingida + borda de acento + rótulo em negrito
 * (a seleção nunca é transmitida somente por cor).
 */
@Composable
fun MorphicChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val palette = LocalMorphicPalette.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val shape = MorphicShapeTokens.shapePill
    val style = rememberMorphicSurfaceStyle(
        material = if (selected) MorphicMaterials.Aurora else MorphicMaterials.Matte,
        shape = shape, elevation = MorphicElevation.Flat, selected = selected,
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .morphicSelectable(selected, interaction, enabled, Role.RadioButton, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .morphicPressDeform(press)
            .morphicSurface(style, press)
            .clip(shape)
            .morphicFocusRing(interaction, shape)
            .defaultMinSize(minHeight = 32.dp)
            .padding(horizontal = MorphicSpacingTokens.md, vertical = MorphicSpacingTokens.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (selected) palette.accentOnSurface else palette.onSurface
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(MorphicSpacingTokens.xs))
        }
        Text(
            label, color = fg, maxLines = 1,
            style = if (selected) MorphicTypographyTokens.labelSelected else MorphicTypographyTokens.label,
        )
    }
}

/** Distintivo numérico ([count] > 0) ou pontual ([count] = null). Anuncia a contagem ao TalkBack. */
@Composable
fun MorphicBadge(
    modifier: Modifier = Modifier,
    count: Int? = null,
    description: String? = null,
) {
    val palette = LocalMorphicPalette.current
    val text = count?.let { if (it > 99) "99+" else it.toString() }
    val sem = Modifier.semantics {
        contentDescription = description ?: text?.let { "$it novos" } ?: "Novo"
    }
    if (text == null) {
        Box(modifier.then(sem).size(8.dp).clip(CircleShape).background(palette.accent))
    } else {
        Box(
            modifier = modifier.then(sem)
                .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                .clip(MorphicShapeTokens.shapePill)
                .background(palette.accent)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = palette.onAccent, style = MorphicTypographyTokens.barLabelSelected, maxLines = 1)
        }
    }
}

/**
 * Interruptor Morphic. O polegar é "matéria": estica ao ser pressionado e em movimento (mola interrompível),
 * e a posição é a única fonte de verdade da animação — alternar no meio do percurso reverte sem salto.
 * Estado também é indicado por glifos (traço/anel), não só por cor.
 */
@Composable
fun MorphicSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val haptics = LocalMorphicHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val position = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked, motion) { position.animateTo(if (checked) 1f else 0f, motion.settle) }

    Canvas(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = {
                    haptics.perform(if (it) MorphicHapticEvent.ToggleOn else MorphicHapticEvent.ToggleOff)
                    onCheckedChange(it)
                },
            )
            .alpha(if (enabled) 1f else 0.38f)
            .size(width = 52.dp, height = 30.dp),
    ) {
        val t = position.value
        val p = press.progress
        val h = size.height
        val pad = 3.dp.toPx()
        val track = lerp(palette.surfaceHighest, palette.accent, t.coerceIn(0f, 1f))
        drawRoundRect(track, size = size, cornerRadius = CornerRadius(h / 2f))
        drawRoundRect(
            palette.outlineStrong.copy(alpha = if (palette.isHighContrast) 1f else 0.7f),
            size = size, cornerRadius = CornerRadius(h / 2f), style = Stroke(1.5.dp.toPx()),
        )
        val baseW = h - 2 * pad
        val thumbW = baseW + (4.dp.toPx() * p) + (6.dp.toPx() * abs(t - (if (checked) 1f else 0f)).coerceAtMost(1f))
        val travel = size.width - 2 * pad - thumbW
        val x = pad + travel * t.coerceIn(-0.1f, 1.1f)
        val thumbColor = if (t > 0.5f) palette.onAccent else palette.onSurface
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(lerp(thumbColor, Color.White, 0.25f), lerp(thumbColor, Color.Black, 0.18f)),
                startY = pad, endY = h - pad,
            ),
            topLeft = Offset(x, pad), size = Size(thumbW, baseW), cornerRadius = CornerRadius(baseW / 2f),
        )
        // Glifos de estado (alternativa à cor): traço = ligado, anel = desligado.
        val glyph = if (t > 0.5f) palette.accent else palette.onSurfaceMuted
        val cy = h / 2f
        if (t > 0.5f) {
            drawLine(glyph, Offset(x + thumbW / 2f, cy - 5.dp.toPx()), Offset(x + thumbW / 2f, cy + 5.dp.toPx()), 2.dp.toPx())
        } else {
            drawCircle(glyph, radius = 4.dp.toPx(), center = Offset(x + thumbW / 2f, cy), style = Stroke(2.dp.toPx()))
        }
    }
}

/**
 * Caixa de seleção Morphic: superfície elevada com check vetorial animado e borda de alto contraste.
 * Alvo mínimo de toque garantido (48dp), alternativa não-cromática por glifo explícito.
 */
@Composable
fun MorphicCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val haptics = LocalMorphicHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked, motion) { progress.animateTo(if (checked) 1f else 0f, motion.settle) }

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onValueChange = {
                    haptics.perform(if (it) MorphicHapticEvent.ToggleOn else MorphicHapticEvent.ToggleOff)
                    onCheckedChange(it)
                },
            )
            .alpha(if (enabled) 1f else 0.38f)
            .morphicFocusRing(interaction, MorphicShapeTokens.shapeSm)
            .padding(horizontal = if (label != null) MorphicSpacingTokens.xs else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            modifier = Modifier
                .morphicPressDeform(press)
                .size(22.dp),
        ) {
            val t = progress.value.coerceIn(0f, 1f)
            val corner = CornerRadius(6.dp.toPx())
            val fill = lerp(palette.surfaceHigh, palette.accent, t)
            drawRoundRect(fill, size = size, cornerRadius = corner)
            drawRoundRect(
                color = if (t > 0.5f) palette.accent else palette.outlineStrong,
                size = size,
                cornerRadius = corner,
                style = Stroke(width = if (palette.isHighContrast) 2.dp.toPx() else 1.5.dp.toPx()),
            )
            if (t > 0.05f) {
                val p = Path().apply {
                    moveTo(size.width * 0.24f, size.height * 0.52f)
                    lineTo(size.width * 0.43f, size.height * 0.72f)
                    lineTo(size.width * 0.78f, size.height * 0.30f)
                }
                drawPath(
                    path = p,
                    color = palette.onAccent,
                    alpha = t,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
        if (!label.isNullOrBlank()) {
            Spacer(Modifier.width(MorphicSpacingTokens.sm))
            Text(label, style = MorphicTypographyTokens.body, color = palette.onSurface)
        }
    }
}

/**
 * Botão de rádio Morphic com núcleo elástico animado por mola (interrompível) e alvo mínimo de 48dp.
 */
@Composable
fun MorphicRadioButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val scale = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected, motion) { scale.animateTo(if (selected) 1f else 0f, motion.settle) }

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .morphicSelectable(selected, interaction, enabled, Role.RadioButton, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .morphicFocusRing(interaction, MorphicShapeTokens.shapeSm)
            .padding(horizontal = if (label != null) MorphicSpacingTokens.xs else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            modifier = Modifier
                .morphicPressDeform(press)
                .size(22.dp),
        ) {
            val t = scale.value.coerceIn(0f, 1.15f)
            val stroke = if (palette.isHighContrast) 2.2.dp.toPx() else 2.dp.toPx()
            val outerColor = if (selected) palette.accentOnSurface else palette.outlineStrong
            drawCircle(
                color = outerColor,
                radius = (size.minDimension - stroke) / 2f,
                style = Stroke(stroke),
            )
            if (t > 0.02f) {
                drawCircle(
                    color = palette.accent,
                    radius = (size.minDimension * 0.28f) * t,
                )
            }
        }
        if (!label.isNullOrBlank()) {
            Spacer(Modifier.width(MorphicSpacingTokens.sm))
            Text(label, style = MorphicTypographyTokens.body, color = palette.onSurface)
        }
    }
}

private fun snapToSteps(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int): Float {
    val clamped = value.coerceIn(range.start, range.endInclusive)
    if (steps <= 0) return clamped
    val span = (range.endInclusive - range.start).coerceAtLeast(1e-6f)
    val intervals = steps + 1
    val stepIndex = (((clamped - range.start) / span) * intervals).roundToInt().coerceIn(0, intervals)
    return (range.start + (stepIndex.toFloat() / intervals) * span).coerceIn(range.start, range.endInclusive)
}

/**
 * Slider FP Morphic com deformação elástica no polegar durante arrasto, háptico nos extremos
 * (`Limit`) e nos passos discretos (`GestureTick`), além de suporte completo a TalkBack (`setProgress`).
 */
@Composable
fun MorphicSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val palette = LocalMorphicPalette.current
    val haptics = LocalMorphicHaptics.current
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinish by rememberUpdatedState(onValueChangeFinished)
    var dragging by remember { mutableStateOf(false) }
    var lastStep by remember { mutableIntStateOf(-1) }
    var wasAtLimit by remember { mutableStateOf(false) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)

    fun dispatchValue(rawFraction: Float) {
        val raw = valueRange.start + rawFraction.coerceIn(0f, 1f) * span
        val next = snapToSteps(raw, valueRange, steps)
        val atLimit = next <= valueRange.start + 1e-5f || next >= valueRange.endInclusive - 1e-5f
        if (atLimit && !wasAtLimit) {
            haptics.perform(MorphicHapticEvent.Limit)
        } else if (steps > 0) {
            val stepIdx = (((next - valueRange.start) / span) * (steps + 1)).roundToInt()
            if (stepIdx != lastStep) {
                if (lastStep != -1) haptics.perform(MorphicHapticEvent.GestureTick)
                lastStep = stepIdx
            }
        }
        wasAtLimit = atLimit
        currentOnChange(next)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, valueRange, steps)
                setProgress { targetValue ->
                    if (!enabled) false else {
                        currentOnChange(snapToSteps(targetValue, valueRange, steps))
                        currentOnFinish?.invoke()
                        true
                    }
                }
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(valueRange, steps) {
                            detectTapGestures { offset ->
                                val pad = 12.dp.toPx()
                                val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                                dispatchValue((offset.x - pad) / usable)
                                currentOnFinish?.invoke()
                            }
                        }
                        .pointerInput(valueRange, steps) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    dragging = true
                                    val pad = 12.dp.toPx()
                                    val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                                    dispatchValue((offset.x - pad) / usable)
                                },
                                onDragEnd = {
                                    dragging = false
                                    lastStep = -1
                                    currentOnFinish?.invoke()
                                },
                                onDragCancel = {
                                    dragging = false
                                    lastStep = -1
                                },
                            ) { change, _ ->
                                change.consume()
                                val pad = 12.dp.toPx()
                                val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                                dispatchValue((change.position.x - pad) / usable)
                            }
                        }
                } else Modifier
            ),
    ) {
        val pad = 12.dp.toPx()
        val trackH = 6.dp.toPx()
        val cy = size.height / 2f
        val usable = (size.width - 2f * pad).coerceAtLeast(1f)
        val thumbX = pad + usable * fraction
        val r = CornerRadius(trackH / 2f)

        drawRoundRect(
            color = palette.surfaceHighest,
            topLeft = Offset(pad, cy - trackH / 2f),
            size = Size(usable, trackH),
            cornerRadius = r,
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(lerp(palette.accent, Color.White, 0.14f), palette.accent),
                startX = pad,
                endX = thumbX.coerceAtLeast(pad + 1f),
            ),
            topLeft = Offset(pad, cy - trackH / 2f),
            size = Size((thumbX - pad).coerceAtLeast(0f), trackH),
            cornerRadius = r,
        )
        if (steps > 0) {
            val intervals = steps + 1
            for (i in 1 until intervals) {
                val tx = pad + usable * (i.toFloat() / intervals)
                drawCircle(
                    color = if (tx <= thumbX) palette.onAccent.copy(alpha = 0.55f) else palette.onSurfaceMuted.copy(alpha = 0.4f),
                    radius = 2.dp.toPx(),
                    center = Offset(tx, cy),
                )
            }
        }
        val thumbR = if (dragging) 12.dp.toPx() else 10.dp.toPx()
        drawCircle(color = palette.accent, radius = thumbR, center = Offset(thumbX, cy))
        drawCircle(color = palette.onAccent, radius = thumbR * 0.42f, center = Offset(thumbX, cy))
    }
}

/**
 * Seletor de intervalo Morphic com dois polegares independentes, sem cruzamento,
 * deformação ao arrastar e háptico nos limites do intervalo.
 */
@Composable
fun MorphicRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val palette = LocalMorphicPalette.current
    val haptics = LocalMorphicHaptics.current
    val currentRange by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinish by rememberUpdatedState(onValueChangeFinished)
    var activeThumb by remember { mutableIntStateOf(0) } // 0 = none, 1 = start, 2 = end
    var wasLimit by remember { mutableStateOf(false) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val startVal = value.start.coerceIn(valueRange.start, valueRange.endInclusive)
    val endVal = value.endInclusive.coerceIn(startVal, valueRange.endInclusive)
    val startFrac = ((startVal - valueRange.start) / span).coerceIn(0f, 1f)
    val endFrac = ((endVal - valueRange.start) / span).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .then(
                if (enabled) {
                    Modifier.pointerInput(valueRange, steps) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val pad = 12.dp.toPx()
                                val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                                val touchFrac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                                val sFrac = ((currentRange.start - valueRange.start) / span).coerceIn(0f, 1f)
                                val eFrac = ((currentRange.endInclusive - valueRange.start) / span).coerceIn(0f, 1f)
                                activeThumb = if (abs(touchFrac - sFrac) <= abs(touchFrac - eFrac)) 1 else 2
                            },
                            onDragEnd = {
                                activeThumb = 0
                                wasLimit = false
                                currentOnFinish?.invoke()
                            },
                            onDragCancel = {
                                activeThumb = 0
                                wasLimit = false
                            },
                        ) { change, _ ->
                            change.consume()
                            val pad = 12.dp.toPx()
                            val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                            val frac = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                            val snapped = snapToSteps(valueRange.start + frac * span, valueRange, steps)
                            val cur = currentRange
                            val nextRange = if (activeThumb == 1) {
                                val nextStart = snapped.coerceAtMost(cur.endInclusive)
                                if (nextStart == valueRange.start || nextStart == cur.endInclusive) {
                                    if (!wasLimit) haptics.perform(MorphicHapticEvent.Limit)
                                    wasLimit = true
                                } else wasLimit = false
                                nextStart..cur.endInclusive
                            } else {
                                val nextEnd = snapped.coerceAtLeast(cur.start)
                                if (nextEnd == valueRange.endInclusive || nextEnd == cur.start) {
                                    if (!wasLimit) haptics.perform(MorphicHapticEvent.Limit)
                                    wasLimit = true
                                } else wasLimit = false
                                cur.start..nextEnd
                            }
                            currentOnChange(nextRange)
                        }
                    }
                } else Modifier
            ),
    ) {
        val pad = 12.dp.toPx()
        val trackH = 6.dp.toPx()
        val cy = size.height / 2f
        val usable = (size.width - 2f * pad).coerceAtLeast(1f)
        val sx = pad + usable * startFrac
        val ex = pad + usable * endFrac
        val r = CornerRadius(trackH / 2f)

        drawRoundRect(
            color = palette.surfaceHighest,
            topLeft = Offset(pad, cy - trackH / 2f),
            size = Size(usable, trackH),
            cornerRadius = r,
        )
        drawRoundRect(
            color = palette.accent,
            topLeft = Offset(sx, cy - trackH / 2f),
            size = Size((ex - sx).coerceAtLeast(0f), trackH),
            cornerRadius = r,
        )
        val sr = if (activeThumb == 1) 12.dp.toPx() else 10.dp.toPx()
        val er = if (activeThumb == 2) 12.dp.toPx() else 10.dp.toPx()
        drawCircle(color = palette.accent, radius = sr, center = Offset(sx, cy))
        drawCircle(color = palette.onAccent, radius = sr * 0.4f, center = Offset(sx, cy))
        drawCircle(color = palette.accent, radius = er, center = Offset(ex, cy))
        drawCircle(color = palette.onAccent, radius = er * 0.4f, center = Offset(ex, cy))
    }
}
