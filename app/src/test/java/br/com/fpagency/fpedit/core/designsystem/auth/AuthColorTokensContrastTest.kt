package br.com.fpagency.fpedit.core.designsystem.auth

import br.com.fpagency.fpedit.core.morphic.brand.FPAgencyBrand
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import br.com.fpagency.fpedit.core.morphic.tokens.contrastRatio
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthColorTokensContrastTest {

    @Test
    fun `all concrete auth themes meet WCAG AA text contrast across key foreground pairs`() {
        val modes = listOf(
            MorphicThemeMode.Dark,
            MorphicThemeMode.Light,
            MorphicThemeMode.Amoled,
            MorphicThemeMode.HighContrast,
        )
        val minAA = MorphicAccessibilityTokens.minTextContrast

        modes.forEach { mode ->
            val palette = MorphicPalette.resolve(FPAgencyBrand, mode, systemDark = true)
            val tokens = AuthColorTokens.from(palette)

            assertTrue(
                "title/canvasBase contrast failed for $mode",
                contrastRatio(tokens.title, tokens.canvasBase) >= minAA,
            )
            assertTrue(
                "subtitle/canvasBase contrast failed for $mode",
                contrastRatio(tokens.subtitle, tokens.canvasBase) >= minAA,
            )
            assertTrue(
                "accentText/canvasBase contrast failed for $mode",
                contrastRatio(tokens.accentText, tokens.canvasBase) >= minAA,
            )
            assertTrue(
                "onAccent/accent contrast failed for $mode",
                contrastRatio(tokens.onAccent, tokens.accent) >= minAA,
            )
            assertTrue(
                "socialContent/socialContainer contrast failed for $mode",
                contrastRatio(tokens.socialContent, tokens.socialContainer) >= minAA,
            )
            assertTrue(
                "error/canvasBase contrast failed for $mode",
                contrastRatio(tokens.error, tokens.canvasBase) >= minAA,
            )
            assertTrue(
                "warning/canvasBase contrast failed for $mode",
                contrastRatio(tokens.warning, tokens.canvasBase) >= minAA,
            )
            assertTrue(
                "success/canvasBase contrast failed for $mode",
                contrastRatio(tokens.success, tokens.canvasBase) >= minAA,
            )
        }
    }
}
