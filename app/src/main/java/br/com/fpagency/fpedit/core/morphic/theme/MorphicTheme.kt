package br.com.fpagency.fpedit.core.morphic.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHaptics
import br.com.fpagency.fpedit.core.morphic.motion.MorphicMotionPolicy
import br.com.fpagency.fpedit.core.morphic.motion.rememberSystemAnimatorScale
import br.com.fpagency.fpedit.core.morphic.performance.LocalMorphicWorkload
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityMode
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkloadRegistry
import br.com.fpagency.fpedit.core.morphic.performance.rememberMorphicQualityController
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicBrand
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode

/** Preferências de usuário relevantes ao design system (persistidas pelo app hospedeiro). */
@Immutable
data class MorphicUserPreferences(
    val hapticsEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val qualityMode: MorphicQualityMode = MorphicQualityMode.Auto,
    val themeMode: MorphicThemeMode = MorphicThemeMode.Dark,
)

/** Classes de janela adaptativas (breakpoints do Material, aplicados à geometria Morphic). */
enum class MorphicWindowClass {
    /** Largura < 600dp (telefone em retrato). */
    Compact,
    /** 600dp ≤ largura < 840dp (tablet pequeno, dobrável aberto, paisagem). */
    Medium,
    /** Largura ≥ 840dp (tablet, desktop, multijanela larga). */
    Expanded;

    companion object {
        fun fromWidthDp(widthDp: Float): MorphicWindowClass = when {
            widthDp < 600f -> Compact
            widthDp < 840f -> Medium
            else -> Expanded
        }
    }
}

/** Altura compacta (telefone em paisagem): barras ficam mais baixas. */
fun isCompactHeight(heightDp: Float): Boolean = heightDp < 480f

@Immutable
data class MorphicWindowMetrics(
    val widthDp: Float,
    val heightDp: Float,
) {
    val widthClass: MorphicWindowClass get() = MorphicWindowClass.fromWidthDp(widthDp)
    val compactHeight: Boolean get() = isCompactHeight(heightDp)
}

val LocalMorphicPalette = staticCompositionLocalOf<MorphicPalette> {
    error("MorphicTheme não foi fornecido. Envolva a UI em MorphicTheme { ... }.")
}
val LocalMorphicQuality = compositionLocalOf { MorphicQuality.Balanced }
val LocalMorphicMotion = compositionLocalOf { MorphicMotionPolicy.Default }
val LocalMorphicHaptics = compositionLocalOf { MorphicHaptics.Disabled }
val LocalMorphicWindow = compositionLocalOf { MorphicWindowMetrics(360f, 800f) }

/** Ponto único de acesso aos valores do tema: `Morphic.palette`, `Morphic.quality`… */
object Morphic {
    val palette: MorphicPalette
        @Composable @ReadOnlyComposable get() = LocalMorphicPalette.current
    val quality: MorphicQuality
        @Composable @ReadOnlyComposable get() = LocalMorphicQuality.current
    val motion: MorphicMotionPolicy
        @Composable @ReadOnlyComposable get() = LocalMorphicMotion.current
    val haptics: MorphicHaptics
        @Composable @ReadOnlyComposable get() = LocalMorphicHaptics.current
    val window: MorphicWindowMetrics
        @Composable @ReadOnlyComposable get() = LocalMorphicWindow.current
}

/**
 * Raiz do FP Morphic. Fornece paleta, qualidade adaptativa, política de movimento, háptico e métricas de janela.
 *
 * @param brand identidade institucional do app hospedeiro (nunca definida pelo design system).
 * @param workloadRegistry registro de cargas multimídia; compartilhe a mesma instância entre telas.
 */
@Composable
fun MorphicTheme(
    brand: MorphicBrand,
    preferences: MorphicUserPreferences = MorphicUserPreferences(),
    workloadRegistry: MorphicWorkloadRegistry = remember { MorphicWorkloadRegistry() },
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val systemHighContrast = remember(context) {
        runCatching {
            Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) == 1
        }.getOrDefault(false)
    }
    val palette = remember(brand, preferences.themeMode, systemDark, systemHighContrast) {
        MorphicPalette.resolve(brand, preferences.themeMode, systemDark, systemHighContrast)
    }

    val controller = rememberMorphicQualityController(preferences.qualityMode, workloadRegistry)
    val animatorScale = rememberSystemAnimatorScale()
    val quality = controller.quality
    val reduced = preferences.reduceMotion || animatorScale <= 0f
    val motion = remember(reduced, animatorScale, quality) {
        MorphicMotionPolicy(
            reducedMotion = reduced,
            animatorScale = animatorScale,
            intensity = if (reduced) 0f else quality.features.motionIntensity,
        )
    }

    val hapticDelegate = LocalHapticFeedback.current
    val haptics = remember(hapticDelegate, preferences.hapticsEnabled) {
        MorphicHaptics(hapticDelegate, preferences.hapticsEnabled)
    }

    val containerSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val window = remember(containerSize, density) {
        MorphicWindowMetrics(
            widthDp = containerSize.width / density.density,
            heightDp = containerSize.height / density.density,
        )
    }

    CompositionLocalProvider(
        LocalMorphicPalette provides palette,
        LocalMorphicQuality provides quality,
        LocalMorphicMotion provides motion,
        LocalMorphicHaptics provides haptics,
        LocalMorphicWindow provides window,
        LocalMorphicWorkload provides workloadRegistry,
        content = content,
    )
}
