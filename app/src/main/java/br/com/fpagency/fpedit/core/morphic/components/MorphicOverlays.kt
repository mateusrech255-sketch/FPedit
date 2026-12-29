package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/** Item reutilizável de menu/dropdown/context menu Morphic. */
@Immutable
data class MorphicMenuItemData(
    val label: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** Folha inferior modal Morphic respeitando insets de barra de navegação e com alça acessível. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorphicBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalMorphicPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = MorphicShapeTokens.shapeXl,
        containerColor = palette.surfaceHigh,
        contentColor = palette.onSurface,
        scrimColor = palette.scrim,
        dragHandle = {
            MorphicGestureHandle(
                expanded = true,
                onExpandedChange = { if (!it) onDismissRequest() },
                collapseLabel = "Fechar painel",
            )
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        MorphicSurface(
            modifier = modifier.fillMaxWidth(),
            material = material,
            shape = MorphicShapeTokens.shapeXl,
            elevation = MorphicElevation.Modal,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = MorphicSpacingTokens.xl, vertical = MorphicSpacingTokens.md),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MorphicTypographyTokens.title,
                        color = palette.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(MorphicSpacingTokens.md))
                }
                content()
            }
        }
    }
}

/** Gaveta lateral modal estilizada com matéria digital Morphic. */
@Composable
fun MorphicDrawer(
    drawerState: DrawerState,
    drawerContent: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    gesturesEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = LocalMorphicPalette.current
    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        scrimColor = palette.scrim,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = palette.surface,
                drawerContentColor = palette.onSurface,
            ) {
                MorphicSurface(
                    material = MorphicMaterials.Adaptive,
                    shape = MorphicShapeTokens.shapeLg,
                    elevation = MorphicElevation.Overlay,
                ) {
                    Column(
                        modifier = Modifier.padding(MorphicSpacingTokens.lg),
                        content = drawerContent,
                    )
                }
            }
        },
        content = content,
    )
}

/** Menu flutuante reutilizável com itens táteis e semântica acessível. */
@Composable
fun MorphicMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<MorphicMenuItemData>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMorphicPalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        containerColor = palette.surfaceHigh,
        shape = MorphicShapeTokens.shapeMd,
    ) {
        items.forEach { item ->
            val interaction = remember { MutableInteractionSource() }
            val press = rememberMorphicPressState(interaction)
            val color = when {
                item.destructive -> palette.error
                else -> palette.onSurface
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .morphicClickable(
                        interactionSource = interaction,
                        enabled = item.enabled,
                        role = Role.Button,
                        haptic = if (item.destructive) MorphicHapticEvent.Error else MorphicHapticEvent.Selection,
                        onClick = {
                            onDismissRequest()
                            item.onClick()
                        },
                    )
                    .alpha(if (item.enabled) 1f else 0.4f)
                    .morphicPressDeform(press)
                    .padding(horizontal = MorphicSpacingTokens.lg, vertical = MorphicSpacingTokens.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.icon != null) {
                    Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(MorphicSpacingTokens.sm))
                }
                Text(item.label, style = MorphicTypographyTokens.body, color = color)
            }
        }
    }
}

/** Menu contextual (alias semântico para [MorphicMenu] acionado por clique longo ou botão de opções). */
@Composable
fun MorphicContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<MorphicMenuItemData>,
    modifier: Modifier = Modifier,
) {
    MorphicMenu(expanded = expanded, onDismissRequest = onDismissRequest, items = items, modifier = modifier)
}

/** Seletor dropdown composto por gatilho tátil + [MorphicMenu]. */
@Composable
fun MorphicDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MorphicMenuItemData>,
    modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier.morphicClickable(
                interactionSource = remember { MutableInteractionSource() },
                role = Role.DropdownList,
                onClick = { onExpandedChange(!expanded) },
            ),
        ) {
            anchor()
        }
        MorphicMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            items = items,
        )
    }
}

/** Dica contextual acessível (Tooltip) com superfície elevada Morphic. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorphicTooltip(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalMorphicPalette.current
    val state = rememberTooltipState()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                containerColor = palette.surfaceHighest,
                contentColor = palette.onSurface,
                shape = MorphicShapeTokens.shapeSm,
            ) {
                Text(text, style = MorphicTypographyTokens.barLabel)
            }
        },
        state = state,
        modifier = modifier,
        content = content,
    )
}

/** Snackbar FP Morphic compatível diretamente com [SnackbarData] do Material 3. */
@Composable
fun MorphicSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMorphicPalette.current
    val actionLabel = snackbarData.visuals.actionLabel
    MorphicNotification(
        message = snackbarData.visuals.message,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MorphicSpacingTokens.lg, vertical = MorphicSpacingTokens.sm),
        action = if (!actionLabel.isNullOrBlank()) {
            {
                Row(
                    modifier = Modifier
                        .morphicClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            role = Role.Button,
                            haptic = MorphicHapticEvent.Confirm,
                            onClick = { snackbarData.performAction() },
                        )
                        .padding(horizontal = MorphicSpacingTokens.sm, vertical = MorphicSpacingTokens.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = MorphicTypographyTokens.labelSelected,
                        color = palette.accentOnSurface,
                    )
                }
            }
        } else null,
    )
}

/** Host de snackbars estilizado para uso imediato em `Scaffold(snackbarHost = ...)`. */
@Composable
fun MorphicSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        MorphicSnackbar(snackbarData = data)
    }
}
