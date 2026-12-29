package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.morphicSurface
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicAccessibilityTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/** Ênfase do botão. [Primary] usa o acento da marca; [Destructive] usa a cor de erro do tema. */
enum class MorphicButtonVariant { Primary, Secondary, Tonal, Destructive }

private const val DISABLED_ALPHA = 0.38f

/**
 * Botão Morphic. Resposta ao toque: compressão elástica (interrompível) + escurecimento de superfície + háptico.
 * Estados: [enabled], [loading] (bloqueia cliques e anuncia "Carregando" ao TalkBack).
 */
@Composable
fun MorphicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: MorphicButtonVariant = MorphicButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    haptic: MorphicHapticEvent? = MorphicHapticEvent.Confirm,
) {
    val palette = LocalMorphicPalette.current
    val shape = MorphicShapeTokens.shapePill
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)

    val (material, tint, content) = when (variant) {
        MorphicButtonVariant.Primary -> Triple(MorphicMaterials.Satin, palette.accent, palette.onAccent)
        MorphicButtonVariant.Destructive -> Triple(MorphicMaterials.Satin, palette.error, palette.onError)
        MorphicButtonVariant.Secondary -> Triple(MorphicMaterials.Adaptive, null, palette.onSurface)
        MorphicButtonVariant.Tonal -> Triple(MorphicMaterials.Matte, null, palette.onSurface)
    }
    val elevation = if (variant == MorphicButtonVariant.Tonal) MorphicElevation.Flat else MorphicElevation.Raised
    val style = rememberMorphicSurfaceStyle(material, shape, elevation, tint = tint)
    val active = enabled && !loading

    Row(
        modifier = modifier
            .morphicClickable(
                interactionSource = interaction,
                enabled = active,
                role = Role.Button,
                haptic = haptic,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .morphicPressDeform(press)
            .morphicSurface(style, press)
            .clip(shape)
            .morphicFocusRing(interaction, shape)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = MorphicSpacingTokens.xl, vertical = MorphicSpacingTokens.sm)
            .semantics { if (loading) stateDescription = "Carregando" },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            MorphicLoading(diameter = 18.dp, color = content)
            Spacer(Modifier.width(MorphicSpacingTokens.sm))
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(MorphicSpacingTokens.sm))
        }
        Text(text = text, style = MorphicTypographyTokens.button, color = content, maxLines = 1)
    }
}

/**
 * Botão de ícone circular (alvo ≥ 48dp). [contentDescription] é obrigatório: ícone sem rótulo é um erro de acessibilidade.
 * Com [selected] vira um botão alternável (aparência "afundada" + borda de acento, nunca só cor).
 */
@Composable
fun MorphicIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    tint: Color? = null,
    material: MorphicMaterial = MorphicMaterials.Adaptive,
    elevation: MorphicElevation = MorphicElevation.Flat,
    haptic: MorphicHapticEvent? = MorphicHapticEvent.Selection,
) {
    val palette = LocalMorphicPalette.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val style = rememberMorphicSurfaceStyle(material, CircleShape, elevation, selected)
    val iconColor = tint ?: if (selected) palette.accentOnSurface else palette.onSurface

    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .morphicClickable(interaction, enabled, Role.Button, haptic = haptic, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .morphicPressDeform(press)
            .morphicSurface(style, press)
            .clip(CircleShape)
            .morphicFocusRing(interaction, CircleShape)
            .size(MorphicAccessibilityTokens.minTouchTarget)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
    }
}

/**
 * Botão flutuante com **shape morphing**: círculo ↔ pílula conforme [text] e [extended].
 * A largura anima por mola (interrompível); o rótulo entra/sai com expansão horizontal.
 */
@Composable
fun MorphicFloatingButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    extended: Boolean = text != null,
    enabled: Boolean = true,
) {
    val palette = LocalMorphicPalette.current
    val motion = LocalMorphicMotion.current
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val shape = MorphicShapeTokens.shapePill
    val style = rememberMorphicSurfaceStyle(
        MorphicMaterials.Satin, shape, MorphicElevation.Floating, tint = palette.accent,
    )
    val sizeSpec: FiniteAnimationSpec<IntSize> = motion.springSpec(
        br.com.fpagency.fpedit.core.morphic.tokens.MorphicPhysicsTokens.morph,
    )

    Row(
        modifier = modifier
            .morphicClickable(interaction, enabled, Role.Button, haptic = MorphicHapticEvent.Confirm, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .morphicPressDeform(press)
            .morphicSurface(style, press)
            .clip(shape)
            .morphicFocusRing(interaction, shape)
            .animateContentSize(sizeSpec)
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
            .padding(horizontal = 16.dp)
            .semantics { this.contentDescription = contentDescription },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(24.dp))
        AnimatedVisibility(
            visible = extended && text != null,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Row {
                Spacer(Modifier.width(MorphicSpacingTokens.sm))
                Text(text.orEmpty(), style = MorphicTypographyTokens.button, color = palette.onAccent, maxLines = 1)
            }
        }
    }
}
