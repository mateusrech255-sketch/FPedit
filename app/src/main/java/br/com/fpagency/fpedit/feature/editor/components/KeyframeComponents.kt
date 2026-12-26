package br.com.fpagency.fpedit.feature.editor.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.domain.model.ClipKeyframe
import br.com.fpagency.fpedit.domain.model.KeyframeEasing
import br.com.fpagency.fpedit.domain.model.KeyframeInterpolator
import br.com.fpagency.fpedit.domain.model.KeyframeTransform
import java.util.Locale
import kotlin.math.roundToInt

private val CapCutKeyframeRed = Color(0xFFFF3B5C)
private val CapCutAccentCyan = Color(0xFF00D8F5)

/**
 * Botão icônico de Quadro-Chave (losango com + / -) estilo CapCut.
 * Fica branco com "+" quando não há keyframe na agulha e vermelho com "-" quando está sobre um keyframe.
 */
@Composable
fun CapCutKeyframeButton(
    isOnKeyframe: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val label = if (isOnKeyframe) "Remover quadro-chave" else "Adicionar quadro-chave"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (isOnKeyframe && enabled) CapCutKeyframeRed.copy(alpha = 0.16f)
                else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.44f

            val diamond = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }

            val alpha = if (enabled) 1f else 0.35f
            if (isOnKeyframe) {
                drawPath(path = diamond, color = CapCutKeyframeRed.copy(alpha = alpha))
                drawPath(
                    path = diamond,
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                )
            } else {
                drawPath(
                    path = diamond,
                    color = Color.White.copy(alpha = alpha * 0.92f),
                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
                )
            }

            val signHalf = r * 0.42f
            val signColor = Color.White.copy(alpha = alpha)
            val signStroke = 1.6.dp.toPx()
            // Traço horizontal (- ou parte do +)
            drawLine(
                color = signColor,
                start = Offset(cx - signHalf, cy),
                end = Offset(cx + signHalf, cy),
                strokeWidth = signStroke,
                cap = StrokeCap.Round
            )
            // Traço vertical apenas no modo "+"
            if (!isOnKeyframe) {
                drawLine(
                    color = signColor,
                    start = Offset(cx, cy - signHalf),
                    end = Offset(cx, cy + signHalf),
                    strokeWidth = signStroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Botão de Gráficos / Curva de Velocidade de Keyframes estilo CapCut.
 */
@Composable
fun CapCutGraphButton(
    isActive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) CapCutAccentCyan.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = "Gráficos de quadro-chave"
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(17.dp)) {
            val w = size.width
            val h = size.height
            val color = when {
                !enabled -> Color.White.copy(alpha = 0.35f)
                isActive -> CapCutAccentCyan
                else -> Color.White.copy(alpha = 0.88f)
            }
            val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)

            // Eixos sutis em L
            drawLine(
                color = color.copy(alpha = 0.45f),
                start = Offset(1.dp.toPx(), 1.dp.toPx()),
                end = Offset(1.dp.toPx(), h - 1.dp.toPx()),
                strokeWidth = 1.1.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color.copy(alpha = 0.45f),
                start = Offset(1.dp.toPx(), h - 1.dp.toPx()),
                end = Offset(w - 1.dp.toPx(), h - 1.dp.toPx()),
                strokeWidth = 1.1.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Curva S estilo Ease In-Out
            val curve = Path().apply {
                moveTo(2.5.dp.toPx(), h - 2.5.dp.toPx())
                cubicTo(
                    w * 0.48f, h - 2.dp.toPx(),
                    w * 0.52f, 2.dp.toPx(),
                    w - 2.dp.toPx(), 2.5.dp.toPx()
                )
            }
            drawPath(path = curve, color = color, style = stroke)
            drawCircle(color = color, radius = 1.8.dp.toPx(), center = Offset(2.5.dp.toPx(), h - 2.5.dp.toPx()))
            drawCircle(color = color, radius = 1.8.dp.toPx(), center = Offset(w - 2.dp.toPx(), 2.5.dp.toPx()))
        }
    }
}

/**
 * Marcador de losango (diamante) desenhado diretamente sobre um clipe na Timeline.
 */
@Composable
fun KeyframeDiamondMarker(
    isActive: Boolean,
    isClipSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hitSize = 20.dp
    Box(
        modifier = modifier
            .size(hitSize)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Quadro-chave"
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(if (isActive) 12.dp else 9.5.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = minOf(size.width, size.height) * 0.46f
            val diamond = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }
            val fill = when {
                isActive -> CapCutKeyframeRed
                isClipSelected -> Color.White
                else -> CapCutAccentCyan.copy(alpha = 0.92f)
            }
            val border = when {
                isActive -> Color.White
                else -> Color(0xFF0A0B0E)
            }
            drawPath(path = diamond, color = fill)
            drawPath(
                path = diamond,
                color = border,
                style = Stroke(width = if (isActive) 1.5.dp.toPx() else 1.1.dp.toPx(), join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Painel inline de Quadros-Chave estilo CapCut:
 * - Navegação entre keyframes (<, contador, >), botão losango +/-, limpar todos
 * - Aba "Transformar": Escala, Posição X/Y, Rotação, Opacidade (auto-grava keyframe)
 * - Aba "Gráficos": Presets de Curva (Easing) com mini-gráfico vetorial
 */
@Composable
fun KeyframeInlinePanel(
    clipLabel: String,
    keyframes: List<ClipKeyframe>,
    localTimeUs: Long,
    currentTransform: KeyframeTransform,
    isOnKeyframe: Boolean,
    hasPreviousKeyframe: Boolean,
    hasNextKeyframe: Boolean,
    activeSegmentEasing: KeyframeEasing,
    initialTab: Int = 0,
    isOverlayScaleRange: Boolean = false,
    onToggleKeyframe: () -> Unit,
    onPreviousKeyframe: () -> Unit,
    onNextKeyframe: () -> Unit,
    onTransformChange: (scale: Float?, posX: Float?, posY: Float?, rotation: Float?, opacity: Float?) -> Unit,
    onResetTransform: () -> Unit,
    onSelectEasing: (KeyframeEasing) -> Unit,
    onClearAllKeyframes: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var selectedTransformParam by remember { mutableStateOf(KeyframeTransformParam.SCALE) }

    val sortedKfs = remember(keyframes) { keyframes.sortedBy { it.timeOffsetUs } }
    val activeKfIndex = remember(sortedKfs, localTimeUs) {
        val near = KeyframeInterpolator.findKeyframeNear(sortedKfs, localTimeUs)
        if (near != null) sortedKfs.indexOfFirst { it.id == near.id } else -1
    }

    Surface(
        color = Color(0xFF101218),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.8.dp, color = Color(0xFF222532))

            // Cabeçalho: Abas + Navegação de Keyframes + Fechar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Abas Transformar / Gráficos
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeyframePanelTabChip(
                        label = "Transformar",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 }
                    )
                    KeyframePanelTabChip(
                        label = "Gráficos",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 }
                    )
                }

                // Controles de navegação e ação rápida
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onPreviousKeyframe,
                        enabled = hasPreviousKeyframe,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Quadro-chave anterior",
                            tint = if (hasPreviousKeyframe) Color.White else Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    val counterText = when {
                        sortedKfs.isEmpty() -> "0 KF"
                        activeKfIndex >= 0 -> "${activeKfIndex + 1}/${sortedKfs.size}"
                        else -> "${sortedKfs.size} KF"
                    }
                    Text(
                        text = counterText,
                        color = if (isOnKeyframe) CapCutKeyframeRed else Color.White.copy(alpha = 0.82f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )

                    IconButton(
                        onClick = onNextKeyframe,
                        enabled = hasNextKeyframe,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Próximo quadro-chave",
                            tint = if (hasNextKeyframe) Color.White else Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    CapCutKeyframeButton(
                        isOnKeyframe = isOnKeyframe,
                        onClick = onToggleKeyframe,
                        size = 28.dp
                    )

                    if (sortedKfs.isNotEmpty()) {
                        IconButton(
                            onClick = onClearAllKeyframes,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Limpar quadros-chave",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Concluir",
                            tint = CapCutAccentCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                // Aba TRANSFORMAR: seletor de parâmetro + slider preciso
                val scaleMin = if (isOverlayScaleRange) 0.12f else 0.25f
                val scaleMax = if (isOverlayScaleRange) 1.5f else 3.0f

                val (paramLabel, valueText, sliderValue, valueRange) = when (selectedTransformParam) {
                    KeyframeTransformParam.SCALE -> Quad(
                        "Escala ($clipLabel)",
                        "${(currentTransform.scale * 100f).roundToInt()}%",
                        currentTransform.scale.coerceIn(scaleMin, scaleMax),
                        scaleMin..scaleMax
                    )
                    KeyframeTransformParam.POS_X -> Quad(
                        "Posição X",
                        "${((currentTransform.positionX - 0.5f) * 200f).roundToInt()}%",
                        currentTransform.positionX.coerceIn(0f, 1f),
                        0f..1f
                    )
                    KeyframeTransformParam.POS_Y -> Quad(
                        "Posição Y",
                        "${((currentTransform.positionY - 0.5f) * 200f).roundToInt()}%",
                        currentTransform.positionY.coerceIn(0f, 1f),
                        0f..1f
                    )
                    KeyframeTransformParam.ROTATION -> Quad(
                        "Rotação",
                        "${currentTransform.rotation.roundToInt()}°",
                        currentTransform.rotation.coerceIn(-180f, 180f),
                        -180f..180f
                    )
                    KeyframeTransformParam.OPACITY -> Quad(
                        "Opacidade",
                        "${(currentTransform.opacity * 100f).roundToInt()}%",
                        currentTransform.opacity.coerceIn(0f, 1f),
                        0f..1f
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = paramLabel,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = valueText,
                                color = CapCutAccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF1A1D27))
                                    .clickable(onClick = onResetTransform)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Resetar",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "Resetar",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Slider(
                        value = sliderValue,
                        onValueChange = { nextVal ->
                            when (selectedTransformParam) {
                                KeyframeTransformParam.SCALE -> onTransformChange(nextVal, null, null, null, null)
                                KeyframeTransformParam.POS_X -> onTransformChange(null, nextVal, null, null, null)
                                KeyframeTransformParam.POS_Y -> onTransformChange(null, null, nextVal, null, null)
                                KeyframeTransformParam.ROTATION -> onTransformChange(null, null, null, nextVal, null)
                                KeyframeTransformParam.OPACITY -> onTransformChange(null, null, null, null, nextVal)
                            }
                        },
                        valueRange = valueRange,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = CapCutAccentCyan,
                            inactiveTrackColor = Color(0xFF2A2D3A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )

                    // Chips de parâmetro (Escala, Pos X, Pos Y, Rotação, Opacidade)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 4.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KeyframeTransformParam.entries.forEach { param ->
                            val isSelected = selectedTransformParam == param
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0xFF1F2433) else Color(0xFF151821))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) CapCutAccentCyan else Color(0xFF252836),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedTransformParam = param }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = param.label,
                                    color = if (isSelected) CapCutAccentCyan else Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            } else {
                // Aba GRÁFICOS (Curvas de velocidade estilo CapCut)
                if (sortedKfs.size < 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Adicione pelo menos 2 quadros-chave em momentos diferentes para aplicar uma curva de movimento.",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CapCutAccentCyan)
                                .clickable(onClick = onToggleKeyframe)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "+ Quadro-chave",
                                color = Color(0xFF0A0B0E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    val timeSec = String.format(Locale.ROOT, "%.2fs", localTimeUs / 1_000_000.0)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Curva do segmento atual ($timeSec)",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KeyframeEasing.entries.forEach { easing ->
                                EasingCurveCard(
                                    easing = easing,
                                    selected = activeSegmentEasing == easing,
                                    onClick = { onSelectEasing(easing) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyframePanelTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF1D2230) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) CapCutAccentCyan.copy(alpha = 0.65f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (selected) CapCutAccentCyan else Color.White.copy(alpha = 0.65f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun EasingCurveCard(
    easing: KeyframeEasing,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(66.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF1A2330) else Color(0xFF161820))
            .border(
                width = if (selected) 1.4.dp else 0.8.dp,
                color = if (selected) CapCutAccentCyan else Color(0xFF262936),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 48.dp, height = 30.dp)
                .padding(2.dp)
        ) {
            val w = size.width
            val h = size.height
            // Grade sutil
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, 0f),
                end = Offset(0f, h),
                strokeWidth = 1.dp.toPx()
            )
            // Curva real amostrada de KeyframeInterpolator.applyEasing
            val path = Path()
            val steps = 28
            for (i in 0..steps) {
                val t = i.toFloat() / steps.toFloat()
                val v = KeyframeInterpolator.applyEasing(t, easing)
                val x = t * w
                // Espaço de margem vertical para acomodar leve overshoot (EASE_OUT_BACK)
                val y = (h * 0.88f) - (v * h * 0.72f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = if (selected) CapCutAccentCyan else Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = easing.label,
            color = if (selected) CapCutAccentCyan else Color.White.copy(alpha = 0.82f),
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private enum class KeyframeTransformParam(val label: String) {
    SCALE("Escala"),
    POS_X("Pos X"),
    POS_Y("Pos Y"),
    ROTATION("Rotação"),
    OPACITY("Opacidade")
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Preview(showBackground = true)
@Composable
private fun KeyframeInlinePanelPreview() {
    FPeditTheme(darkTheme = true) {
        KeyframeInlinePanel(
            clipLabel = "Vídeo",
            keyframes = listOf(
                ClipKeyframe(id = "1", timeOffsetUs = 0L, scale = 1f),
                ClipKeyframe(id = "2", timeOffsetUs = 2_000_000L, scale = 1.4f, easing = KeyframeEasing.EASE_IN_OUT)
            ),
            localTimeUs = 0L,
            currentTransform = KeyframeTransform(1f, 0.5f, 0.5f, 0f, 1f),
            isOnKeyframe = true,
            hasPreviousKeyframe = false,
            hasNextKeyframe = true,
            activeSegmentEasing = KeyframeEasing.EASE_IN_OUT,
            onToggleKeyframe = {},
            onPreviousKeyframe = {},
            onNextKeyframe = {},
            onTransformChange = { _, _, _, _, _ -> },
            onResetTransform = {},
            onSelectEasing = {},
            onClearAllKeyframes = {},
            onClose = {}
        )
    }
}
