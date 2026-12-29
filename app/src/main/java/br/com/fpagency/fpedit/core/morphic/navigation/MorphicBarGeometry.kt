package br.com.fpagency.fpedit.core.morphic.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowClass
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowMetrics
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPhysicsTokens
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/**
 * Métricas adaptativas da Morphic Bar. Não é "ampliar proporcionalmente": cada classe de janela e a escala
 * de fonte alteram a *geometria* (altura, posição do rótulo, largura máxima, estilo).
 */
@Immutable
data class MorphicBarMetrics(
    val itemHeight: Dp,
    val iconSize: Dp,
    val labelBeside: Boolean,
    val maxContentWidth: Dp,
    val floating: Boolean,
    val cornerRadius: Dp,
    val itemMinWidth: Dp,
) {
    companion object {
        /**
         * @param preferFloating `null` = decidir pelo contexto (Compact → ancorada; Medium/Expanded → flutuante).
         */
        fun resolve(
            window: MorphicWindowMetrics,
            fontScale: Float,
            preferFloating: Boolean? = null,
        ): MorphicBarMetrics {
            val wide = window.widthClass != MorphicWindowClass.Compact
            val compactHeight = window.compactHeight
            val floating = preferFloating ?: wide
            val baseHeight = if (compactHeight) 48.dp else 60.dp
            // Fonte ampliada → mais altura, nunca texto cortado (WCAG 1.4.4).
            val fontExtra = (fontScale - 1f).coerceIn(0f, 0.6f) * 28f
            return MorphicBarMetrics(
                itemHeight = baseHeight + fontExtra.dp,
                iconSize = if (compactHeight) 22.dp else 24.dp,
                labelBeside = compactHeight || window.widthClass == MorphicWindowClass.Expanded,
                maxContentWidth = when (window.widthClass) {
                    MorphicWindowClass.Compact -> Dp.Unspecified
                    MorphicWindowClass.Medium -> 560.dp
                    MorphicWindowClass.Expanded -> 640.dp
                },
                floating = floating,
                cornerRadius = if (floating) 32.dp else 22.dp,
                itemMinWidth = if (compactHeight) 88.dp else 72.dp,
            )
        }
    }
}

/** Funções puras de geometria do indicador (testáveis em JVM). */
object MorphicBarGeometry {

    /**
     * Interpola [values] (um valor por item) em uma posição fracionária de índice [position].
     * Posições fora de [0, count-1] são limitadas — o overshoot elástico nunca sai da barra.
     */
    fun interpolate(values: FloatArray, count: Int, position: Float): Float {
        if (count <= 0) return 0f
        val p = position.coerceIn(0f, (count - 1).toFloat())
        val lo = floor(p).toInt().coerceIn(0, count - 1)
        val hi = min(lo + 1, count - 1)
        val f = p - lo
        return values[lo] + (values[hi] - values[lo]) * f
    }

    /**
     * Esticamento do indicador por velocidade (itens/segundo): proporcional ao módulo, saturado em [maxStretch].
     * Retorna 0 quando o recurso está desligado (qualidade baixa).
     */
    fun stretch(
        velocity: Float,
        enabled: Boolean,
        gain: Float = MorphicPhysicsTokens.indicatorStretchGain,
        maxStretch: Float = MorphicPhysicsTokens.indicatorMaxStretch,
    ): Float = if (!enabled) 0f else (abs(velocity) * gain).coerceIn(0f, maxStretch)

    /**
     * Posição fracionária de índice sob a coordenada [x], dados os centros dos itens (interpolação linear
     * entre centros; limitada às extremidades). Usada pelo gesto de arrastar sobre a barra.
     */
    fun fractionalIndexAt(x: Float, centers: FloatArray, count: Int): Float {
        if (count <= 1) return 0f
        if (x <= centers[0]) return 0f
        if (x >= centers[count - 1]) return (count - 1).toFloat()
        for (i in 0 until count - 1) {
            val a = centers[i]
            val b = centers[i + 1]
            if (x in a..b) return i + if (b > a) (x - a) / (b - a) else 0f
        }
        return 0f
    }

    /** Índice do item mais próximo da posição fracionária. */
    fun nearestIndex(position: Float, count: Int): Int =
        if (count <= 0) 0 else (position + 0.5f).toInt().coerceIn(0, count - 1)

    /**
     * Crista: altura reduzida pelo movimento (matéria "puxada" achata) e proporcional à presença do indicador.
     */
    fun crestHeight(maxHeightPx: Float, presence: Float, velocity: Float, enabled: Boolean): Float {
        if (!enabled || presence <= 0f) return 0f
        val flatten = 1f - 0.35f * (abs(velocity) / 6f).coerceIn(0f, 1f)
        return maxHeightPx * presence.coerceIn(0f, 1f) * flatten
    }
}
