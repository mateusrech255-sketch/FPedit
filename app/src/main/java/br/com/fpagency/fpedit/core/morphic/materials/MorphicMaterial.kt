package br.com.fpagency.fpedit.core.morphic.materials

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.performance.MorphicFeatures
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette

/** Microtexturas procedurais disponíveis (geradas uma vez, em tiles 64×64, compartilhadas por todo o app). */
enum class MorphicTexture { None, Grain, Weave, Brushed }

/**
 * Descrição paramétrica de um material digital. Todos os campos são normalizados (0..1) exceto o ângulo.
 *
 * @property tone posição na rampa de superfícies da paleta (0 = mais baixa, 1 = mais alta).
 * @property accentMix quanto do acento da marca tinge a base.
 * @property roughness rugosidade visual: 0 = polido (brilho nítido), 1 = fosco (sem brilho).
 * @property lightIntensity intensidade da iluminação direcional.
 * @property lightAngleDeg direção da luz (0° = vem da esquerda, 90° = vem de cima).
 * @property depth profundidade: sombra, borda inferior e contraste vertical.
 * @property opacity opacidade do preenchimento (nunca translucidez excessiva).
 * @property texture microtextura procedural e [textureIntensity] sua força.
 * @property anisotropy alongamento do reflexo (0 = isotrópico, 1 = escovado/estirado).
 * @property intensity multiplicador global do efeito do material.
 * @property adaptive quando true, o material é resolvido por contexto (ver [MorphicMaterials.resolveAdaptive]).
 */
@Immutable
data class MorphicMaterial(
    val id: String,
    val displayName: String,
    val tone: Float,
    val accentMix: Float,
    val roughness: Float,
    val lightIntensity: Float,
    val lightAngleDeg: Float,
    val depth: Float,
    val opacity: Float,
    val texture: MorphicTexture,
    val textureIntensity: Float,
    val anisotropy: Float,
    val intensity: Float = 1f,
    val adaptive: Boolean = false,
) {
    fun withIntensity(value: Float) = copy(intensity = value.coerceIn(0f, 1.5f))
}

/** Catálogo oficial de materiais FP Morphic. */
object MorphicMaterials {
    val Core = MorphicMaterial(
        id = "core", displayName = "Morphic Core",
        tone = 0.45f, accentMix = 0f, roughness = 0.5f, lightIntensity = 0.5f, lightAngleDeg = 60f,
        depth = 0.45f, opacity = 1f, texture = MorphicTexture.None, textureIntensity = 0f, anisotropy = 0.3f,
    )
    val Satin = MorphicMaterial(
        id = "satin", displayName = "Morphic Satin",
        tone = 0.55f, accentMix = 0f, roughness = 0.25f, lightIntensity = 0.85f, lightAngleDeg = 55f,
        depth = 0.45f, opacity = 1f, texture = MorphicTexture.None, textureIntensity = 0f, anisotropy = 0.85f,
    )
    val Carbon = MorphicMaterial(
        id = "carbon", displayName = "Morphic Carbon",
        tone = 0.2f, accentMix = 0f, roughness = 0.7f, lightIntensity = 0.35f, lightAngleDeg = 60f,
        depth = 0.8f, opacity = 1f, texture = MorphicTexture.Weave, textureIntensity = 0.6f, anisotropy = 0.3f,
    )
    val Ceramic = MorphicMaterial(
        id = "ceramic", displayName = "Morphic Ceramic",
        tone = 0.65f, accentMix = 0f, roughness = 0.1f, lightIntensity = 1f, lightAngleDeg = 70f,
        depth = 0.5f, opacity = 1f, texture = MorphicTexture.Grain, textureIntensity = 0.15f, anisotropy = 0.2f,
    )
    val Titanium = MorphicMaterial(
        id = "titanium", displayName = "Morphic Titanium",
        tone = 0.6f, accentMix = 0f, roughness = 0.4f, lightIntensity = 0.7f, lightAngleDeg = 45f,
        depth = 0.6f, opacity = 1f, texture = MorphicTexture.Brushed, textureIntensity = 0.7f, anisotropy = 1f,
    )
    val Aurora = MorphicMaterial(
        id = "aurora", displayName = "Morphic Aurora",
        tone = 0.5f, accentMix = 0.55f, roughness = 0.35f, lightIntensity = 0.75f, lightAngleDeg = 50f,
        depth = 0.5f, opacity = 0.97f, texture = MorphicTexture.Grain, textureIntensity = 0.2f, anisotropy = 0.6f,
    )
    val Matte = MorphicMaterial(
        id = "matte", displayName = "Morphic Matte",
        tone = 0.5f, accentMix = 0f, roughness = 1f, lightIntensity = 0.12f, lightAngleDeg = 60f,
        depth = 0.2f, opacity = 1f, texture = MorphicTexture.None, textureIntensity = 0f, anisotropy = 0f,
    )
    /** Resolvido por contexto (qualidade, contraste, seleção). Os parâmetros aqui são apenas placeholders. */
    val Adaptive = Core.copy(id = "adaptive", displayName = "Morphic Adaptive", adaptive = true)

    val all: List<MorphicMaterial> = listOf(Core, Satin, Carbon, Ceramic, Titanium, Aurora, Matte, Adaptive)

    /**
     * Resolução determinística do material adaptativo:
     * alto contraste ou Essential → Matte (máxima legibilidade e menor custo); Balanced → Core;
     * Advanced → Satin (Aurora quando selecionado); Ultra → Titanium (Aurora quando selecionado).
     */
    fun resolveAdaptive(quality: MorphicQuality, highContrast: Boolean, selected: Boolean): MorphicMaterial = when {
        highContrast || quality == MorphicQuality.Essential -> Matte
        quality == MorphicQuality.Balanced -> if (selected) Aurora.copy(texture = MorphicTexture.None) else Core
        quality == MorphicQuality.Advanced -> if (selected) Aurora else Satin
        else -> if (selected) Aurora else Titanium
    }
}

/**
 * Estilo de superfície totalmente resolvido (cores finais + recursos). Imutável, com igualdade estrutural:
 * o nó de desenho só reconstrói pincéis quando o estilo realmente muda.
 */
@Immutable
data class MorphicSurfaceStyle(
    val material: MorphicMaterial,
    val shape: Shape,
    val elevation: MorphicElevation,
    val features: MorphicFeatures,
    val top: Color,
    val bottom: Color,
    val aurora: Color?,
    val sheen: Color,
    val edgeLight: Color,
    val edgeShade: Color,
    val outline: Color,
    val outlineWidth: Dp,
    val shadowAmbient: Color,
    val shadowSpot: Color,
    val lightTexture: Boolean,
    val selected: Boolean,
    val highContrast: Boolean,
) {
    val textureEnabled: Boolean
        get() = features.microTexture && material.texture != MorphicTexture.None && !highContrast
    val shadowDp: Dp
        get() = if (features.elevationShadow && !highContrast) elevation.dp * features.shadowScale else 0.dp

    companion object {
        /** Função pura: mesma entrada → mesmo estilo. Coberta por testes unitários. */
        fun resolve(
            requested: MorphicMaterial,
            palette: MorphicPalette,
            quality: MorphicQuality,
            shape: Shape,
            elevation: MorphicElevation,
            selected: Boolean,
            tint: Color? = null,
        ): MorphicSurfaceStyle {
            val hc = palette.isHighContrast
            val m = if (requested.adaptive) {
                MorphicMaterials.resolveAdaptive(quality, hc, selected)
            } else if (hc) {
                MorphicMaterials.Matte
            } else {
                requested
            }
            val f = quality.features
            val k = m.intensity
            val dark = palette.isDark

            // `tint` = superfície de ênfase (acento da marca ou erro): a base passa a ser a própria cor.
            var base = tint?.copy(alpha = 1f) ?: lerp(palette.surfaceLow, palette.surfaceHighest, m.tone)
            val mix = (m.accentMix * 0.30f * k) + if (selected) 0.10f else 0f
            if (tint == null && mix > 0f) base = lerp(base, palette.accent, mix.coerceAtMost(0.45f))

            val top: Color
            val bottom: Color
            if (hc) {
                top = base; bottom = base
            } else {
                top = lerp(base, Color.White, m.lightIntensity * k * (if (dark) 0.10f else 0.45f))
                bottom = lerp(base, Color.Black, m.depth * k * (if (dark) 0.28f else 0.07f))
            }

            val sheenAlpha = if (f.sheen && !hc) {
                (0.20f * m.lightIntensity * (1f - 0.6f * m.roughness) * k * (if (dark) 1f else 0.85f)).coerceIn(0f, 0.35f)
            } else 0f

            val aurora = if (tint == null && m.accentMix > 0.3f && !hc) lerp(base, palette.accent, 0.32f * k) else null

            val outlineColor = when {
                hc -> palette.outline
                selected -> palette.accent.copy(alpha = 0.70f)
                else -> Color.Transparent
            }
            val outlineW = when {
                hc -> MorphicAccessibilityTokens.highContrastOutlineWidth
                selected -> 1.dp
                else -> 0.dp
            }
            val depthK = m.depth * k
            return MorphicSurfaceStyle(
                material = m,
                shape = shape,
                elevation = elevation,
                features = f,
                top = top,
                bottom = bottom,
                aurora = aurora,
                sheen = Color.White.copy(alpha = sheenAlpha),
                edgeLight = palette.edgeLight.copy(alpha = palette.edgeLight.alpha * (0.6f + 0.4f * m.lightIntensity)),
                edgeShade = palette.edgeShade.copy(alpha = palette.edgeShade.alpha * (0.4f + 0.6f * depthK)),
                outline = outlineColor,
                outlineWidth = outlineW,
                shadowAmbient = Color.Black.copy(alpha = if (dark) 0.55f else 0.14f),
                shadowSpot = Color.Black.copy(alpha = if (dark) 0.75f else 0.22f),
                lightTexture = dark,
                selected = selected,
                highContrast = hc,
            )
        }
    }
}
