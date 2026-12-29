package br.com.fpagency.fpedit.core.morphic.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/**
 * FP Morphic — Color Tokens.
 *
 * O design system NÃO define cores institucionais. Ele recebe uma [MorphicBrand] (fornecida pelo app
 * hospedeiro; no FPedit, ver `brand/FPAgencyBrand.kt`) e deriva todas as variações tonais por
 * interpolação determinística. Assim a identidade institucional é preservada e o sistema é reutilizável
 * em outros aplicativos da FP Agency.
 */
@Immutable
data class MorphicBrand(
    val accentDark: Color,
    val onAccentDark: Color,
    val accentLight: Color,
    val onAccentLight: Color,
    val canvasDark: Color,
    val surfaceDark: Color,
    val surfaceHighDark: Color,
    val onSurfaceDark: Color,
    val onSurfaceMutedDark: Color,
    val canvasLight: Color,
    val surfaceLight: Color,
    val surfaceHighLight: Color,
    val onSurfaceLight: Color,
    val onSurfaceMutedLight: Color,
    val errorDark: Color,
    val onErrorDark: Color,
    val errorLight: Color,
    val onErrorLight: Color,
)

/** Modos de aparência suportados. [Adaptive] segue o sistema (claro/escuro e contraste elevado). */
enum class MorphicThemeMode { Light, Dark, Amoled, HighContrast, Adaptive }

/** Paleta resolvida (sempre concreta: nunca [MorphicThemeMode.Adaptive]). */
@Immutable
class MorphicPalette(
    val mode: MorphicThemeMode,
    val isDark: Boolean,
    val canvas: Color,
    val surfaceLow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val outline: Color,
    val outlineStrong: Color,
    val accent: Color,
    val onAccent: Color,
    /** Variante do acento com contraste ≥ 4.5:1 sobre [surface] — segura para texto/ícones pequenos. */
    val accentOnSurface: Color,
    val error: Color,
    val onError: Color,
    val scrim: Color,
    val edgeLight: Color,
    val edgeShade: Color,
) {
    val isHighContrast: Boolean get() = mode == MorphicThemeMode.HighContrast

    companion object {
        /** Resolve a paleta concreta. [systemDark]/[systemHighContrast] só afetam [MorphicThemeMode.Adaptive]. */
        fun resolve(
            brand: MorphicBrand,
            mode: MorphicThemeMode,
            systemDark: Boolean = true,
            systemHighContrast: Boolean = false,
        ): MorphicPalette {
            val concrete = when (mode) {
                MorphicThemeMode.Adaptive -> when {
                    systemHighContrast -> MorphicThemeMode.HighContrast
                    systemDark -> MorphicThemeMode.Dark
                    else -> MorphicThemeMode.Light
                }
                else -> mode
            }
            return when (concrete) {
                MorphicThemeMode.Light -> light(brand)
                MorphicThemeMode.Dark -> dark(brand, amoled = false)
                MorphicThemeMode.Amoled -> dark(brand, amoled = true)
                else -> highContrast(brand, dark = systemDark)
            }
        }

        private fun dark(b: MorphicBrand, amoled: Boolean): MorphicPalette {
            val canvas = if (amoled) Color.Black else b.canvasDark
            val surface = if (amoled) lerp(Color.Black, b.surfaceDark, 0.55f) else b.surfaceDark
            val high = if (amoled) lerp(Color.Black, b.surfaceHighDark, 0.7f) else b.surfaceHighDark
            val low = lerp(canvas, surface, 0.5f)
            val highest = lerp(high, b.onSurfaceDark, 0.06f)
            return MorphicPalette(
                mode = if (amoled) MorphicThemeMode.Amoled else MorphicThemeMode.Dark,
                isDark = true,
                canvas = canvas,
                surfaceLow = low,
                surface = surface,
                surfaceHigh = high,
                surfaceHighest = highest,
                onSurface = b.onSurfaceDark,
                onSurfaceMuted = b.onSurfaceMutedDark.ensureContrast(surface, MorphicAccessibilityTokens.minTextContrast),
                outline = lerp(surface, b.onSurfaceDark, 0.10f),
                outlineStrong = lerp(surface, b.onSurfaceDark, 0.28f),
                accent = b.accentDark,
                onAccent = b.onAccentDark,
                accentOnSurface = b.accentDark.ensureContrast(surface, MorphicAccessibilityTokens.minTextContrast),
                error = b.errorDark,
                onError = b.onErrorDark,
                scrim = Color.Black.copy(alpha = 0.60f),
                edgeLight = Color.White.copy(alpha = 0.16f),
                edgeShade = Color.Black.copy(alpha = 0.55f),
            )
        }

        private fun light(b: MorphicBrand): MorphicPalette {
            val canvas = b.canvasLight
            val surface = b.surfaceLight
            val high = b.surfaceHighLight
            return MorphicPalette(
                mode = MorphicThemeMode.Light,
                isDark = false,
                canvas = canvas,
                surfaceLow = lerp(canvas, high, 0.4f),
                surface = surface,
                surfaceHigh = high,
                surfaceHighest = lerp(high, b.onSurfaceLight, 0.06f),
                onSurface = b.onSurfaceLight,
                onSurfaceMuted = b.onSurfaceMutedLight.ensureContrast(surface, MorphicAccessibilityTokens.minTextContrast),
                outline = lerp(surface, b.onSurfaceLight, 0.12f),
                outlineStrong = lerp(surface, b.onSurfaceLight, 0.34f),
                accent = b.accentLight,
                onAccent = b.onAccentLight,
                accentOnSurface = b.accentLight.ensureContrast(surface, MorphicAccessibilityTokens.minTextContrast),
                error = b.errorLight,
                onError = b.onErrorLight,
                scrim = Color.Black.copy(alpha = 0.40f),
                edgeLight = Color.White.copy(alpha = 0.90f),
                edgeShade = Color.Black.copy(alpha = 0.18f),
            )
        }

        private fun highContrast(b: MorphicBrand, dark: Boolean): MorphicPalette {
            val canvas = if (dark) Color.Black else Color.White
            val fg = if (dark) Color.White else Color.Black
            val accentBase = if (dark) b.accentDark else b.accentLight
            val accent = accentBase.ensureContrast(canvas, MorphicAccessibilityTokens.enhancedContrast)
            return MorphicPalette(
                mode = MorphicThemeMode.HighContrast,
                isDark = dark,
                canvas = canvas,
                surfaceLow = canvas,
                surface = canvas,
                surfaceHigh = lerp(canvas, fg, 0.08f),
                surfaceHighest = lerp(canvas, fg, 0.14f),
                onSurface = fg,
                onSurfaceMuted = fg.copy(alpha = 0.92f),
                outline = fg,
                outlineStrong = fg,
                accent = accent,
                onAccent = if (accent.luminance() > 0.4f) Color.Black else Color.White,
                accentOnSurface = accent,
                error = (if (dark) b.errorDark else b.errorLight).ensureContrast(canvas, MorphicAccessibilityTokens.enhancedContrast),
                onError = canvas,
                scrim = Color.Black.copy(alpha = 0.75f),
                edgeLight = fg.copy(alpha = 0.0f),
                edgeShade = fg.copy(alpha = 0.0f),
            )
        }
    }
}

/** Razão de contraste WCAG entre duas cores opacas. */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}

/**
 * Devolve uma variante tonal de `this` com contraste ≥ [target] sobre [background], escurecendo ou
 * clareando em direção ao polo oposto do fundo. Não altera o matiz: é uma variação derivada, não uma nova cor.
 * Se já atende, a cor é devolvida sem alteração.
 */
fun Color.ensureContrast(background: Color, target: Float): Color {
    val opaque = this.copy(alpha = 1f)
    if (contrastRatio(opaque, background) >= target) return this
    val pole = if (background.luminance() > 0.5f) Color.Black else Color.White
    var step = 1
    while (step <= 20) {
        val candidate = lerp(opaque, pole, step / 20f)
        if (contrastRatio(candidate, background) >= target) return candidate.copy(alpha = this.alpha)
        step++
    }
    return pole
}
