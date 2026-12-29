package br.com.fpagency.fpedit.core.morphic.tokens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** FP Morphic — Shape Tokens (geometria adaptativa parte destes raios-base). */
object MorphicShapeTokens {
    val xs: Dp = 6.dp
    val sm: Dp = 10.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp

    val shapeXs: CornerBasedShape = RoundedCornerShape(xs)
    val shapeSm: CornerBasedShape = RoundedCornerShape(sm)
    val shapeMd: CornerBasedShape = RoundedCornerShape(md)
    val shapeLg: CornerBasedShape = RoundedCornerShape(lg)
    val shapeXl: CornerBasedShape = RoundedCornerShape(xl)
    val shapePill: CornerBasedShape = RoundedCornerShape(percent = 50)
}

/** FP Morphic — Spacing Tokens (grade de 4dp). */
object MorphicSpacingTokens {
    val none: Dp = 0.dp
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
}

/**
 * FP Morphic — Elevation Tokens. A profundidade é hierarquia funcional (Spatial Hierarchy):
 * quanto mais "alto" o nível, mais próximo do usuário o elemento está.
 */
enum class MorphicElevation(val dp: Dp, val depth: Float) {
    Flat(0.dp, 0f),
    Raised(2.dp, 0.25f),
    Floating(6.dp, 0.5f),
    Overlay(12.dp, 0.75f),
    Modal(20.dp, 1f),
}

/** FP Morphic — Typography Tokens. Tamanhos em `sp` (respeitam a escala de fonte do usuário). */
object MorphicTypographyTokens {
    val label = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
    val labelSelected = label.copy(fontWeight = FontWeight.Bold)
    val barLabel = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp)
    val barLabelSelected = barLabel.copy(fontWeight = FontWeight.Bold)
    val body = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
    val button = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp)
    val title = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
}

/**
 * FP Morphic — Motion Tokens. Nenhuma duração passa de [durationMax]: nada bloqueia a navegação.
 * Tempo em milissegundos.
 */
object MorphicMotionTokens {
    const val durationInstant = 90
    const val durationQuick = 160
    const val durationStandard = 240
    const val durationEmphasized = 360
    const val durationMax = 400

    /** Saída acentuada (desacelera no fim) — entrada de elementos. */
    val easeOut: Easing = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)
    /** Curva simétrica — transições de estado reversíveis. */
    val easeInOut: Easing = CubicBezierEasing(0.65f, 0.0f, 0.35f, 1.0f)
    /** Entrada acelerada — saídas de elementos. */
    val easeIn: Easing = CubicBezierEasing(0.50f, 0.0f, 0.80f, 0.20f)
}

/** Par massa-mola: razão de amortecimento (0..1+) e rigidez. Ver também [MorphicPhysicsTokens]. */
@Immutable
data class MorphicSpringToken(val dampingRatio: Float, val stiffness: Float)

/** FP Morphic — Physics Tokens: constantes das molas e da "matéria" da interface. */
object MorphicPhysicsTokens {
    /** Compressão ao toque: rápida, sem oscilação visível. */
    val press = MorphicSpringToken(dampingRatio = 0.85f, stiffness = 1600f)
    /** Retorno do toque: leve overshoot (elasticidade). */
    val release = MorphicSpringToken(dampingRatio = 0.55f, stiffness = 900f)
    /** Deslocamento do indicador/seleção entre itens. */
    val settle = MorphicSpringToken(dampingRatio = 0.68f, stiffness = 520f)
    /** Mudança de geometria (expandir/contrair, shape morph). */
    val morph = MorphicSpringToken(dampingRatio = 0.82f, stiffness = 620f)
    /** Entrada/saída de painéis. */
    val gentle = MorphicSpringToken(dampingRatio = 1.0f, stiffness = 380f)

    /** Esticamento máximo (fração da largura) do indicador sob velocidade. */
    const val indicatorMaxStretch = 0.32f
    /** Ganho do esticamento por unidade de velocidade (itens/segundo). */
    const val indicatorStretchGain = 0.045f
    /** Altura máxima da crista (Morphic Crest) em dp. */
    val crestHeight: Dp = 5.dp
}

/** FP Morphic — Interaction Tokens. */
object MorphicInteractionTokens {
    /** Compressão visual controlada (fração). Não simula sensor de pressão. */
    const val pressScaleX = 0.030f
    const val pressScaleY = 0.050f
    const val pressShade = 0.16f
    /** Intervalo mínimo entre hápticos para evitar vibração excessiva. */
    const val hapticMinIntervalMs = 45L
    /** Limiar de arrasto vertical para expandir/contrair painéis contextuais. */
    val gestureThreshold: Dp = 24.dp
}

/** FP Morphic — Accessibility Tokens (WCAG 2.2 AA como referência). */
object MorphicAccessibilityTokens {
    /** Alvo mínimo de toque (WCAG 2.5.8 recomenda ≥ 24dp; Android recomenda 48dp). */
    val minTouchTarget: Dp = 48.dp
    const val minTextContrast = 4.5f
    const val minNonTextContrast = 3.0f
    const val enhancedContrast = 7.0f
    val focusRingWidth: Dp = 2.dp
    val highContrastOutlineWidth: Dp = 2.dp
}

/** FP Morphic — Performance Tokens. Orçamentos teóricos por quadro (metas, não garantias). */
object MorphicPerformanceTokens {
    fun frameBudgetMs(refreshHz: Float): Float = 1000f / refreshHz.coerceAtLeast(1f)

    val supportedRefreshRatesHz = floatArrayOf(60f, 90f, 120f, 144f, 165f)

    /** Fração de quadros "janky" acima da qual o modo Auto reduz a qualidade. */
    const val jankHighRatio = 0.10f
    /** Fração abaixo da qual o modo Auto pode recuperar qualidade. */
    const val jankLowRatio = 0.03f
    /** Mínimo de quadros amostrados para a métrica ser considerada. */
    const val minSampledFrames = 60
    /** Janela deslizante de quadros. */
    const val frameWindow = 120
    const val penaltyDwellMs = 2_500L
    const val recoveryDwellMs = 10_000L
    const val upgradeDwellMs = 8_000L
    const val signalTickMs = 1_000L
}
