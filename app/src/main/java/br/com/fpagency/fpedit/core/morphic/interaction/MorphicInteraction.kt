package br.com.fpagency.fpedit.core.morphic.interaction

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicInteractionTokens
import kotlinx.coroutines.launch

/**
 * Estado de compressão ao toque (0 = repouso, 1 = totalmente comprimido). Animado por mola e **interrompível**:
 * um novo toque/soltura cancela a animação em curso preservando a velocidade (sem saltos).
 * [progress] só deve ser lido em fases de desenho/layer (lambdas de `graphicsLayer`, nós de desenho),
 * garantindo zero recomposição durante a interação.
 */
@Stable
class MorphicPressState internal constructor() {
    internal val anim = Animatable(0f)
    val progress: Float get() = anim.value
    val isPressed: Boolean get() = anim.targetValue > 0.5f
}

/** Observa [interactionSource] e anima o [MorphicPressState] conforme a política de movimento. */
@Composable
fun rememberMorphicPressState(interactionSource: InteractionSource): MorphicPressState {
    val state = remember { MorphicPressState() }
    val motion = LocalMorphicMotion.current
    LaunchedEffect(interactionSource, motion) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> launch { state.anim.animateTo(1f, motion.press) }
                is PressInteraction.Release, is PressInteraction.Cancel ->
                    launch { state.anim.animateTo(0f, motion.release) }
            }
        }
    }
    return state
}

/**
 * Deformação sutil ao toque: compressão anisotrópica (mais em Y que em X) com leve rebaixamento.
 * Executa em camada de GPU (`graphicsLayer`) — sem relayout e sem recomposição.
 */
fun Modifier.morphicPressDeform(
    state: MorphicPressState,
    intensity: Float = 1f,
): Modifier = graphicsLayer {
    val p = state.progress * intensity
    scaleX = 1f - MorphicInteractionTokens.pressScaleX * p
    scaleY = 1f - MorphicInteractionTokens.pressScaleY * p
}

/** Anel de foco acessível (navegação por teclado/D-pad/switch). Contraste ≥ 3:1 com o fundo. */
@Composable
fun Modifier.morphicFocusRing(interactionSource: InteractionSource, shape: Shape): Modifier {
    var focused by remember(interactionSource) { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect {
            when (it) {
                is FocusInteraction.Focus -> focused = true
                is FocusInteraction.Unfocus -> focused = false
            }
        }
    }
    val color = LocalMorphicPalette.current.accentOnSurface
    return if (focused) this.border(MorphicAccessibilityTokens.focusRingWidth, color, shape) else this
}

/**
 * Clique Morphic: sem indicação de ripple (a resposta é a deformação + iluminação), alvo mínimo de 48dp,
 * háptico opcional e semântica de papel. [haptic] = null desativa o háptico deste elemento.
 */
@Composable
fun Modifier.morphicClickable(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    haptic: MorphicHapticEvent? = MorphicHapticEvent.Selection,
    minTarget: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val haptics = LocalMorphicHaptics.current
    val base = if (minTarget) this.minimumInteractiveComponentSize() else this
    return base.clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = role,
        onClick = {
            if (haptic != null) haptics.perform(haptic)
            onClick()
        },
    )
}

/** Seleção Morphic (abas, chips, rádios): igual a [morphicClickable], porém com semântica `selected`. */
@Composable
fun Modifier.morphicSelectable(
    selected: Boolean,
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    role: Role? = Role.Tab,
    haptic: MorphicHapticEvent? = MorphicHapticEvent.Selection,
    onClick: () -> Unit,
): Modifier {
    val haptics = LocalMorphicHaptics.current
    return this.selectable(
        selected = selected,
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = role,
        onClick = {
            if (haptic != null && !selected) haptics.perform(haptic)
            onClick()
        },
    )
}
