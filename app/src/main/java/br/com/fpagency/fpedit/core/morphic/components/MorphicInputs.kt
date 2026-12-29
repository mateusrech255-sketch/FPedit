package br.com.fpagency.fpedit.core.morphic.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.materials.morphicSurface
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicElevation
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicShapeTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpacingTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicTypographyTokens

/**
 * Campo de texto FP Morphic sobre [BasicTextField] e matéria digital ([MorphicMaterials.Matte]/[MorphicMaterials.Core]).
 * Erro nunca é indicado apenas por cor: exibe ícone e texto de apoio + semântica `error`.
 */
@Composable
fun MorphicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    shape: Shape = MorphicShapeTokens.shapeMd,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val palette = LocalMorphicPalette.current
    val focused by interactionSource.collectIsFocusedAsState()
    val tint = if (isError) palette.error.copy(alpha = 0.14f) else null
    val style = rememberMorphicSurfaceStyle(
        material = if (focused) MorphicMaterials.Core else MorphicMaterials.Matte,
        shape = shape,
        elevation = MorphicElevation.Flat,
        selected = focused && !isError,
        tint = tint,
    )
    val textStyle = MorphicTypographyTokens.body.copy(color = palette.onSurface)

    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(MorphicSpacingTokens.xs),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MorphicTypographyTokens.label,
                color = when {
                    isError -> palette.error
                    focused -> palette.accentOnSurface
                    else -> palette.onSurfaceMuted
                },
            )
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .morphicSurface(style)
                .clip(shape)
                .morphicFocusRing(interactionSource, shape)
                .defaultMinSize(minHeight = 48.dp)
                .semantics {
                    if (isError && !supportingText.isNullOrBlank()) error(supportingText)
                },
            enabled = enabled,
            singleLine = singleLine,
            textStyle = textStyle,
            cursorBrush = SolidColor(if (isError) palette.error else palette.accentOnSurface),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MorphicSpacingTokens.md, vertical = MorphicSpacingTokens.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = when {
                                isError -> palette.error
                                focused -> palette.accentOnSurface
                                else -> palette.onSurfaceMuted
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(MorphicSpacingTokens.sm))
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && !placeholder.isNullOrBlank()) {
                            Text(
                                text = placeholder,
                                style = MorphicTypographyTokens.body,
                                color = palette.onSurfaceMuted,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                    if (isError && trailingIcon == null) {
                        Spacer(Modifier.width(MorphicSpacingTokens.sm))
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Erro",
                            tint = palette.error,
                            modifier = Modifier.size(20.dp),
                        )
                    } else if (trailingIcon != null) {
                        Spacer(Modifier.width(MorphicSpacingTokens.xs))
                        trailingIcon()
                    }
                }
            },
        )

        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MorphicTypographyTokens.barLabel,
                color = if (isError) palette.error else palette.onSurfaceMuted,
            )
        }
    }
}

/** Barra de busca em pílula com ícone de pesquisa e ação rápida de limpeza acessível. */
@Composable
fun MorphicSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Buscar...",
    onClear: (() -> Unit)? = { onQueryChange("") },
    trailingAction: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    MorphicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = Icons.Rounded.Search,
        shape = MorphicShapeTokens.shapePill,
        singleLine = true,
        enabled = enabled,
        trailingIcon = if (query.isNotEmpty() && onClear != null) {
            {
                MorphicIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Limpar busca",
                    onClick = onClear,
                    haptic = MorphicHapticEvent.Selection,
                    modifier = Modifier.size(36.dp),
                )
            }
        } else {
            trailingAction
        },
    )
}
