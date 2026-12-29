package br.com.fpagency.fpedit.core.morphic

import androidx.compose.ui.graphics.Color
import br.com.fpagency.fpedit.core.morphic.accessibility.auditContrast
import br.com.fpagency.fpedit.core.morphic.brand.FPAgencyBrand
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPerformanceTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import br.com.fpagency.fpedit.core.morphic.tokens.contrastRatio
import br.com.fpagency.fpedit.core.morphic.tokens.ensureContrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphicTokensAndContrastTest {

    @Test
    fun `all theme modes pass WCAG 2_2 AA contrast with FPAgencyBrand`() {
        val modes = listOf(
            MorphicThemeMode.Dark,
            MorphicThemeMode.Amoled,
            MorphicThemeMode.Light,
            MorphicThemeMode.HighContrast,
            MorphicThemeMode.Adaptive,
        )
        modes.forEach { mode ->
            val palette = MorphicPalette.resolve(
                brand = FPAgencyBrand,
                mode = mode,
                systemDark = mode != MorphicThemeMode.Light,
                systemHighContrast = mode == MorphicThemeMode.HighContrast,
            )
            val audit = palette.auditContrast()
            assertTrue(
                "Mode $mode failed WCAG AA: text=${audit.textContrast}, muted=${audit.mutedContrast}, accent=${audit.accentOnSurfaceContrast}",
                audit.passesWcagAA,
            )
        }
    }

    @Test
    fun `high contrast mode meets enhanced AAA contrast in both dark and light`() {
        listOf(true, false).forEach { systemDark ->
            val palette = MorphicPalette.resolve(
                brand = FPAgencyBrand,
                mode = MorphicThemeMode.HighContrast,
                systemDark = systemDark,
            )
            val audit = palette.auditContrast()
            assertTrue(
                "HighContrast(dark=$systemDark) failed AAA: text=${audit.textContrast}, accent=${audit.accentOnSurfaceContrast}",
                audit.passesEnhanced,
            )
        }
    }

    @Test
    fun `amoled mode uses pure black canvas`() {
        val palette = MorphicPalette.resolve(FPAgencyBrand, MorphicThemeMode.Amoled)
        assertEquals(Color.Black, palette.canvas)
        assertTrue(palette.isDark)
    }

    @Test
    fun `ensureContrast preserves already accessible colors and adjusts low contrast ones`() {
        val whiteOnBlack = Color.White.ensureContrast(Color.Black, MorphicAccessibilityTokens.minTextContrast)
        assertEquals(Color.White, whiteOnBlack)

        val darkGrayOnBlack = Color(0xFF202020).ensureContrast(Color.Black, MorphicAccessibilityTokens.minTextContrast)
        assertTrue(contrastRatio(darkGrayOnBlack, Color.Black) >= MorphicAccessibilityTokens.minTextContrast)
    }

    @Test
    fun `frame budgets match refresh rates`() {
        assertEquals(16.666f, MorphicPerformanceTokens.frameBudgetMs(60f), 0.01f)
        assertEquals(11.111f, MorphicPerformanceTokens.frameBudgetMs(90f), 0.01f)
        assertEquals(8.333f, MorphicPerformanceTokens.frameBudgetMs(120f), 0.01f)
        assertEquals(6.944f, MorphicPerformanceTokens.frameBudgetMs(144f), 0.01f)
        assertEquals(6.060f, MorphicPerformanceTokens.frameBudgetMs(165f), 0.01f)
    }
}
