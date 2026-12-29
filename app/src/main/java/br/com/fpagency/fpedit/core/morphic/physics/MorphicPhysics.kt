package br.com.fpagency.fpedit.core.morphic.physics

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPhysicsTokens
import kotlin.math.abs
import kotlin.math.tanh

/**
 * FP Morphic — Física pura e determinística (sem dependências Android; testável em JVM).
 *
 * Modela amortecimento dinâmico sensível à velocidade e resistência assintótica nos limites de gesto.
 */
object MorphicSpringPhysics {

    /**
     * Calcula o amortecimento efetivo conforme a velocidade atual: gestos muito rápidos recebem
     * amortecimento levemente maior para evitar oscilações descontroladas ao parar.
     */
    fun dynamicDamping(
        baseDamping: Float,
        velocity: Float,
        velocityReference: Float = 8f,
        maxExtraDamping: Float = 0.25f,
    ): Float {
        val ratio = (abs(velocity) / velocityReference.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        return (baseDamping + maxExtraDamping * ratio).coerceIn(0.2f, 1f)
    }

    /**
     * Deslocamento elástico com resistência assintótica (curva `tanh`) para feedback de limite
     * (overscroll / bordas de arrasto), nunca ultrapassando [maxDisplacement].
     */
    fun elasticDisplacement(
        delta: Float,
        resistance: Float = 0.55f,
        maxDisplacement: Float = 48f,
    ): Float {
        if (maxDisplacement <= 0f || delta == 0f) return 0f
        val effectiveResistance = resistance.coerceIn(0.05f, 1f)
        return (maxDisplacement * tanh((delta * effectiveResistance) / maxDisplacement))
            .coerceIn(-maxDisplacement, maxDisplacement)
    }

    /**
     * Interpola linearmente o raio de canto entre dois estados geométricos (ex.: recolhido ↔ expandido).
     */
    fun morphCornerRadius(collapsedDp: Float, expandedDp: Float, progress: Float): Float {
        val t = progress.coerceIn(0f, 1f)
        return collapsedDp + (expandedDp - collapsedDp) * t
    }
}

/**
 * Raio de canto animado por mola ([MorphicPhysicsTokens.morph]), respeitando redução de movimento.
 */
@Composable
fun rememberMorphicAnimatedCornerRadius(
    targetRadius: Dp,
    label: String = "morphic-corner-radius",
): State<Dp> {
    val motion = LocalMorphicMotion.current
    return animateDpAsState(
        targetValue = targetRadius,
        animationSpec = motion.springSpec(MorphicPhysicsTokens.morph),
        label = label,
    )
}

/**
 * Forma arredondada com *shape morphing* contínuo e interrompível.
 */
@Composable
fun rememberMorphicAnimatedShape(
    targetRadius: Dp,
    label: String = "morphic-shape",
): Shape {
    val radius = rememberMorphicAnimatedCornerRadius(targetRadius, label)
    val value = radius.value.coerceAtLeast(0.dp)
    return remember(value) { RoundedCornerShape(value) }
}
