package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import br.com.fpagency.fpedit.core.morphic.interaction.MorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.MorphicSurfaceStyle
import br.com.fpagency.fpedit.core.morphic.materials.morphicSurface
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicQuality
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/**
 * Resolve (e memoriza) o estilo final de uma superfície a partir do tema vigente.
 * Todos os componentes Morphic usam esta função: um único caminho de resolução de material.
 */
@Composable
fun rememberMorphicSurfaceStyle(
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    shape: Shape = MorphicShapeTokens.shapeMd,
    elevation: MorphicElevation = MorphicElevation.Raised,
    selected: Boolean = false,
    tint: androidx.compose.ui.graphics.Color? = null,
): MorphicSurfaceStyle {
    val palette = LocalMorphicPalette.current
    val quality = LocalMorphicQuality.current
    return remember(material, shape, elevation, selected, tint, palette, quality) {
        MorphicSurfaceStyle.resolve(material, palette, quality, shape, elevation, selected, tint)
    }
}

/** Superfície base do FP Morphic (matéria digital). Não é interativa; ver [MorphicCard] e [MorphicButton]. */
@Composable
fun MorphicSurface(
    modifier: Modifier = Modifier,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    shape: Shape = MorphicShapeTokens.shapeMd,
    elevation: MorphicElevation = MorphicElevation.Raised,
    selected: Boolean = false,
    press: MorphicPressState? = null,
    contentAlignment: androidx.compose.ui.Alignment = androidx.compose.ui.Alignment.TopStart,
    content: @Composable () -> Unit,
) {
    val style = rememberMorphicSurfaceStyle(material, shape, elevation, selected)
    Box(
        modifier = modifier.morphicSurface(style, press).clip(shape),
        contentAlignment = contentAlignment,
    ) { content() }
}

/** Cartão: superfície com preenchimento interno padrão. */
@Composable
fun MorphicCard(
    modifier: Modifier = Modifier,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    shape: Shape = MorphicShapeTokens.shapeMd,
    elevation: MorphicElevation = MorphicElevation.Raised,
    contentPadding: PaddingValues = PaddingValues(MorphicSpacingTokens.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    MorphicSurface(modifier = modifier, material = material, shape = shape, elevation = elevation) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** Contêiner sem elevação (agrupamento estrutural sobre o canvas). */
@Composable
fun MorphicContainer(
    modifier: Modifier = Modifier,
    material: MorphicMaterial = MorphicMaterials.Matte,
    shape: Shape = MorphicShapeTokens.shapeLg,
    contentPadding: PaddingValues = PaddingValues(MorphicSpacingTokens.md),
    content: @Composable ColumnScope.() -> Unit,
) {
    MorphicSurface(modifier = modifier, material = material, shape = shape, elevation = MorphicElevation.Flat) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** Painel com título semântico (heading) — útil para painéis de ferramentas e inspetores. */
@Composable
fun MorphicPanel(
    title: String,
    modifier: Modifier = Modifier,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    shape: Shape = MorphicShapeTokens.shapeLg,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMorphicPalette.current
    MorphicCard(modifier = modifier, material = material, shape = shape, elevation = MorphicElevation.Floating) {
        Text(
            text = title,
            style = MorphicTypographyTokens.title,
            color = palette.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = MorphicSpacingTokens.sm))
        content()
    }
}
