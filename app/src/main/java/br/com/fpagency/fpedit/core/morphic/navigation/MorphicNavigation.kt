package br.com.fpagency.fpedit.core.morphic.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.components.MorphicBadge
import br.com.fpagency.fpedit.core.morphic.components.MorphicSurface
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.morphicSelectable
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicWindow
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowClass
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicMotionTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/**
 * Indicador de seleção integrado reutilizável: superfície elevada/tingida com borda direcional.
 * Utilizado em abas, listas de opções e barras laterais.
 */
@Composable
fun MorphicSelectionIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = MorphicShapeTokens.shapePill,
    content: @Composable () -> Unit,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val presence = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected, motion) {
        presence.animateTo(if (selected) 1f else 0f, motion.settle)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val p = presence.value.coerceIn(0f, 1f)
                if (p <= 0.01f) return@drawBehind
                val r = CornerRadius(size.height / 2f)
                if (palette.isHighContrast) {
                    drawRoundRect(palette.surfaceHigh, cornerRadius = r, alpha = p)
                    drawRoundRect(
                        palette.accent,
                        cornerRadius = r,
                        style = Stroke(MorphicAccessibilityTokens.highContrastOutlineWidth.toPx()),
                        alpha = p,
                    )
                } else {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                lerp(palette.surfaceHigh, palette.accent, 0.24f),
                                lerp(palette.surface, palette.accent, 0.09f),
                            ),
                        ),
                        cornerRadius = r,
                        alpha = p,
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(palette.accent.copy(alpha = 0.55f), palette.accent.copy(alpha = 0.10f)),
                        ),
                        cornerRadius = r,
                        style = Stroke(1.dp.toPx()),
                        alpha = p,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Abas horizontais Morphic com indicador contínuo animado por mola e semântica `Role.Tab`. */
@Composable
fun MorphicTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val rowModifier = if (scrollable) {
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    } else {
        Modifier.fillMaxWidth()
    }
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = MorphicMaterials.Matte,
        shape = MorphicShapeTokens.shapePill,
        elevation = MorphicElevation.Flat,
    ) {
        Row(
            modifier = rowModifier
                .selectableGroup()
                .padding(MorphicSpacingTokens.xs),
            horizontalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                val press = rememberMorphicPressState(interaction)
                val tint by animateColorAsState(
                    targetValue = if (selected) palette.accentOnSurface else palette.onSurfaceMuted,
                    animationSpec = motion.tweenSpec(MorphicMotionTokens.durationQuick),
                    label = "morphic-tab-tint",
                )
                val itemModifier = if (scrollable) Modifier.widthIn(min = 72.dp) else Modifier.weight(1f)
                MorphicSelectionIndicator(
                    selected = selected,
                    modifier = itemModifier
                        .heightIn(min = 40.dp)
                        .morphicSelectable(selected, interaction, role = Role.Tab, onClick = { onSelect(index) })
                        .morphicFocusRing(interaction, MorphicShapeTokens.shapePill)
                        .morphicPressDeform(press),
                ) {
                    Text(
                        text = label,
                        color = tint,
                        style = if (selected) MorphicTypographyTokens.labelSelected else MorphicTypographyTokens.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = MorphicSpacingTokens.md, vertical = MorphicSpacingTokens.xs),
                    )
                }
            }
        }
    }
}

/** Barra lateral vertical Morphic para tablets, dobráveis abertos e orientação paisagem. */
@Composable
fun MorphicNavigationRail(
    items: List<MorphicBarItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    MorphicSurface(
        modifier = modifier.fillMaxHeight().width(84.dp),
        material = material,
        shape = MorphicShapeTokens.shapeLg,
        elevation = MorphicElevation.Floating,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = MorphicSpacingTokens.xs, vertical = MorphicSpacingTokens.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (header != null) {
                header()
                Spacer(Modifier.height(MorphicSpacingTokens.md))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.sm, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val interaction = remember { MutableInteractionSource() }
                    val press = rememberMorphicPressState(interaction)
                    val tint by animateColorAsState(
                        targetValue = if (selected) palette.accentOnSurface else palette.onSurfaceMuted,
                        animationSpec = motion.tweenSpec(MorphicMotionTokens.durationQuick),
                        label = "morphic-rail-tint",
                    )
                    MorphicSelectionIndicator(
                        selected = selected,
                        shape = MorphicShapeTokens.shapeMd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .morphicSelectable(selected, interaction, role = Role.Tab, onClick = { onSelect(index) })
                            .morphicFocusRing(interaction, MorphicShapeTokens.shapeMd)
                            .morphicPressDeform(press),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = MorphicSpacingTokens.xs),
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                                when (val b = item.badge) {
                                    MorphicBarBadge.None -> Unit
                                    MorphicBarBadge.Dot -> MorphicBadge(Modifier.offset(x = 4.dp, y = (-2).dp))
                                    is MorphicBarBadge.Count -> MorphicBadge(Modifier.offset(x = 8.dp, y = (-6).dp), count = b.value)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                color = tint,
                                style = if (selected) MorphicTypographyTokens.barLabelSelected else MorphicTypographyTokens.barLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (footer != null) {
                Spacer(Modifier.height(MorphicSpacingTokens.md))
                footer()
            }
        }
    }
}

/**
 * Contêiner de navegação adaptativa FP Morphic: usa [MorphicNavigationRail] lateral quando a janela é
 * `Expanded` (tablet/desktop) ou em altura compacta (paisagem) se [adaptiveRail] = true; caso contrário
 * renderiza a [MorphicBar] inferior preservando estado e ordem das ações.
 */
@Composable
fun MorphicNavigation(
    items: List<MorphicBarItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    adaptiveRail: Boolean = true,
    barStyle: MorphicBarStyle = MorphicBarStyle.Auto,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    content: @Composable (Modifier) -> Unit,
) {
    val window = LocalMorphicWindow.current
    val useRail = adaptiveRail && (window.widthClass == MorphicWindowClass.Expanded || window.compactHeight)

    if (useRail) {
        Row(modifier = modifier.fillMaxWidth().fillMaxHeight()) {
            MorphicNavigationRail(
                items = items,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                material = material,
                modifier = Modifier.padding(MorphicSpacingTokens.sm),
            )
            content(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier = modifier.fillMaxWidth().fillMaxHeight()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content(Modifier.fillMaxWidth().fillMaxHeight())
            }
            MorphicBar(
                items = items,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                style = barStyle,
                material = material,
            )
        }
    }
}
