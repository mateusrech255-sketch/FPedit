package br.com.fpagency.fpedit.core.designsystem.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import br.com.fpagency.fpedit.core.morphic.brand.FPAgencyBrand
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkloadRegistry
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.core.morphic.theme.MorphicTheme
import br.com.fpagency.fpedit.core.morphic.theme.MorphicUserPreferences
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode

/**
 * Feature flag em runtime do FP Morphic Design System.
 * Quando `false`, os pontos de integração preservam a aparência clássica do aplicativo.
 */
val LocalMorphicEnabled = staticCompositionLocalOf { true }

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private fun MorphicPalette.toMaterialColorScheme(): ColorScheme {
    val base = if (isDark) DarkColorScheme else LightColorScheme
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        background = canvas,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = onSurfaceMuted,
        outline = outline,
        outlineVariant = outlineStrong,
        error = error,
        onError = onError,
        scrim = scrim,
    )
}

@Composable
fun FPeditTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    morphicEnabled: Boolean = true,
    morphicPreferences: MorphicUserPreferences = MorphicUserPreferences(
        themeMode = if (darkTheme) MorphicThemeMode.Dark else MorphicThemeMode.Light
    ),
    workloadRegistry: MorphicWorkloadRegistry = remember { MorphicWorkloadRegistry() },
    content: @Composable () -> Unit
) {
    MorphicTheme(
        brand = FPAgencyBrand,
        preferences = morphicPreferences,
        workloadRegistry = workloadRegistry,
    ) {
        val palette = Morphic.palette
        val context = LocalContext.current
        val colorScheme = when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (palette.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            morphicEnabled -> remember(palette) { palette.toMaterialColorScheme() }
            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }

        CompositionLocalProvider(LocalMorphicEnabled provides morphicEnabled) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = Typography,
                content = content
            )
        }
    }
}
