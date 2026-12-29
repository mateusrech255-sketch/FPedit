package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicInteractionTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Barra de ferramentas Morphic: faixa de ações ancorada (por exemplo, ações de seleção).
 * [docked] = true estende a matéria sob a barra de navegação do sistema e aplica o inset de gestos,
 * mantendo o conteúdo fora da área de gestos.
 */
@Composable
fun MorphicToolbar(
    modifier: Modifier = Modifier,
    docked: Boolean = true,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    content: @Composable RowScope.() -> Unit,
) {
    val shape: Shape = if (docked) {
        RoundedCornerShape(topStart = MorphicShapeTokens.lg, topEnd = MorphicShapeTokens.lg)
    } else MorphicShapeTokens.shapeXl
    MorphicSurface(
        modifier = modifier.fillMaxWidth(),
        material = material,
        shape = shape,
        elevation = MorphicElevation.Floating,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (docked) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                .heightIn(min = 64.dp)
                .padding(horizontal = MorphicSpacingTokens.md, vertical = MorphicSpacingTokens.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            content = content,
        )
    }
}

/** Ação de um [MorphicDock]. */
data class MorphicDockAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val selected: Boolean = false,
)

/**
 * Dock flutuante de ferramentas contextuais: botões de ícone em uma pílula de matéria.
 * Posição e ordem das ações são estáveis (definidas por quem chama) — previsibilidade para ferramentas profissionais.
 */
@Composable
fun MorphicDock(
    actions: List<MorphicDockAction>,
    modifier: Modifier = Modifier,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
) {
    MorphicSurface(
        modifier = modifier,
        material = material,
        shape = MorphicShapeTokens.shapePill,
        elevation = MorphicElevation.Floating,
    ) {
        Row(
            Modifier.padding(horizontal = MorphicSpacingTokens.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { a ->
                MorphicIconButton(
                    icon = a.icon, contentDescription = a.label, onClick = a.onClick,
                    enabled = a.enabled, selected = a.selected,
                )
            }
        }
    }
}

/**
 * Alça de gesto para painéis expansíveis. Arraste para cima expande; para baixo contrai (limiar em
 * [MorphicInteractionTokens.gestureThreshold]); toque alterna. O traço "estica" durante o arrasto (feedback
 * contínuo) e o háptico de limite dispara ao cruzar o limiar. Expõe ação de acessibilidade equivalente.
 */
@Composable
fun MorphicGestureHandle(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    expandLabel: String = "Expandir ferramentas",
    collapseLabel: String = "Recolher ferramentas",
) {
    val palette = LocalMorphicPalette.current
    val haptics = LocalMorphicHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    var drag by remember { mutableFloatStateOf(0f) }
    val label = if (expanded) collapseLabel else expandLabel

    Box(
        modifier = modifier
            .morphicClickable(
                interactionSource = interaction,
                role = Role.Button,
                haptic = MorphicHapticEvent.Selection,
                onClick = { onExpandedChange(!expanded) },
            )
            .pointerInput(expanded) {
                val threshold = MorphicInteractionTokens.gestureThreshold.toPx()
                var fired = false
                detectVerticalDragGestures(
                    onDragStart = { fired = false },
                    onDragEnd = { drag = 0f },
                    onDragCancel = { drag = 0f },
                ) { change, amount ->
                    change.consume()
                    drag = (drag + amount).coerceIn(-threshold * 2f, threshold * 2f)
                    if (!fired) {
                        if (drag <= -threshold && !expanded) {
                            fired = true; haptics.perform(MorphicHapticEvent.Limit); onExpandedChange(true)
                        } else if (drag >= threshold && expanded) {
                            fired = true; haptics.perform(MorphicHapticEvent.Limit); onExpandedChange(false)
                        }
                    }
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = if (expanded) "Expandido" else "Recolhido"
                role = Role.Button
                onClick(label = label) { onExpandedChange(!expanded); true }
            }
            .padding(vertical = 10.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 40.dp, height = 6.dp)) {
            val stretch = 1f + (kotlin.math.abs(drag) / (MorphicInteractionTokens.gestureThreshold.toPx() * 2f)) * 0.5f +
                press.progress * 0.15f
            val w = size.width * stretch
            val h = size.height * (1f - press.progress * 0.2f)
            drawRoundRect(
                color = palette.onSurfaceMuted,
                topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f),
            )
        }
    }
}
