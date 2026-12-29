package br.com.fpagency.fpedit.core.morphic.accessibility

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.contrastRatio

/** Resultado auditável de contraste WCAG 2.2 para uma [MorphicPalette]. */
@Immutable
data class MorphicContrastAudit(
    val textContrast: Float,
    val mutedContrast: Float,
    val accentOnSurfaceContrast: Float,
    val passesWcagAA: Boolean,
    val passesEnhanced: Boolean,
)

/** Calcula as razões de contraste principais da paleta frente às metas WCAG 2.2 AA / AAA. */
fun MorphicPalette.auditContrast(): MorphicContrastAudit {
    val textRatio = contrastRatio(onSurface, surface)
    val mutedRatio = contrastRatio(onSurfaceMuted, surface)
    val accentRatio = contrastRatio(accentOnSurface, surface)
    val minAA = MorphicAccessibilityTokens.minTextContrast
    val minAAA = MorphicAccessibilityTokens.enhancedContrast
    return MorphicContrastAudit(
        textContrast = textRatio,
        mutedContrast = mutedRatio,
        accentOnSurfaceContrast = accentRatio,
        passesWcagAA = textRatio >= minAA && mutedRatio >= minAA && accentRatio >= minAA,
        passesEnhanced = textRatio >= minAAA && accentRatio >= minAAA,
    )
}

/**
 * Reforça semântica de seleção com descrição explícita para TalkBack, evitando depender
 * exclusivamente de cor para comunicar o estado ativo.
 */
fun Modifier.morphicSelectionSemantics(
    selected: Boolean,
    selectedLabel: String = "Selecionado",
    unselectedLabel: String = "Não selecionado",
): Modifier = semantics {
    stateDescription = if (selected) selectedLabel else unselectedLabel
}
