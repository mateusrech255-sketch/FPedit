package br.com.fpagency.fpedit.core.designsystem.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.fpagency.fpedit.R
import br.com.fpagency.fpedit.core.morphic.components.MorphicLoading
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.interaction.morphicPressDeform
import br.com.fpagency.fpedit.core.morphic.interaction.rememberMorphicPressState
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.feature.auth.AuthFeedback
import br.com.fpagency.fpedit.feature.auth.AuthFeedbackKind

/**
 * Fundo contínuo, edge-to-edge e cinematográfico do FPEdit.
 *
 * Utiliza [drawWithCache] para alocar gradientes e linhas de precisão uma única vez por tamanho/tema,
 * sem recomposições nem shaders pesados — fluido em 60Hz, 90Hz e 120Hz.
 */
@Composable
fun AuthCinematicBackdrop(
    colors: AuthColorTokens,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height

                val baseGradient = Brush.verticalGradient(
                    colors = listOf(colors.canvasBase, colors.canvasDepth),
                    startY = 0f,
                    endY = height,
                )

                val keyLightCobalt = Brush.radialGradient(
                    colors = listOf(
                        colors.ambientCobalt,
                        Color.Transparent,
                    ),
                    center = Offset(width * 0.82f, height * 0.11f),
                    radius = (maxOf(width, height) * 0.62f).coerceAtLeast(1f),
                )

                val fillLightCyan = Brush.radialGradient(
                    colors = listOf(
                        colors.ambientCyan,
                        Color.Transparent,
                    ),
                    center = Offset(width * 0.18f, height * 0.24f),
                    radius = (maxOf(width, height) * 0.52f).coerceAtLeast(1f),
                )

                val strokePx = 1.dp.toPx()
                val marginPx = 20.dp.toPx()
                val tickPx = 14.dp.toPx()
                val hairlineColor = colors.viewfinderLine
                val drawStudioMarks = !colors.isHighContrast && hairlineColor.alpha > 0f

                onDrawBehind {
                    drawRect(brush = baseGradient)
                    if (!colors.isHighContrast) {
                        drawRect(brush = keyLightCobalt)
                        drawRect(brush = fillLightCyan)
                    }
                    if (drawStudioMarks && width > marginPx * 4f && height > marginPx * 4f) {
                        // Discretas marcas de enquadramento óptico (referência ao visor de estúdio audiovisual)
                        val left = marginPx
                        val right = width - marginPx
                        val top = marginPx
                        val bottom = height - marginPx

                        // Canto superior esquerdo
                        drawLine(hairlineColor, Offset(left, top), Offset(left + tickPx, top), strokePx)
                        drawLine(hairlineColor, Offset(left, top), Offset(left, top + tickPx), strokePx)

                        // Canto superior direito
                        drawLine(hairlineColor, Offset(right - tickPx, top), Offset(right, top), strokePx)
                        drawLine(hairlineColor, Offset(right, top), Offset(right, top + tickPx), strokePx)

                        // Canto inferior esquerdo
                        drawLine(hairlineColor, Offset(left, bottom), Offset(left + tickPx, bottom), strokePx)
                        drawLine(hairlineColor, Offset(left, bottom - tickPx), Offset(left, bottom), strokePx)

                        // Canto inferior direito
                        drawLine(hairlineColor, Offset(right - tickPx, bottom), Offset(right, bottom), strokePx)
                        drawLine(hairlineColor, Offset(right, bottom - tickPx), Offset(right, bottom), strokePx)
                    }
                }
            },
    )
}

/** Identidade visual oficial do FPEdit (monograma vetorial oficial + wordmark limpo). */
@Composable
fun FPEditBrandHeader(
    colors: AuthColorTokens,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AuthSpacingTokens.sm),
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_fpedit_logo),
            contentDescription = "Logotipo FPEdit",
            modifier = Modifier.size(44.dp),
        )
        Text(
            text = "FPEdit",
            style = AuthTypographyTokens.brandWordmark,
            color = colors.title,
        )
    }
}

/**
 * Botão oficial "Continuar com o Google" com logotipo vetorial oficial de 4 cores,
 * feedback tátil em GPU, acessibilidade e indicação contextual de último acesso.
 */
@Composable
fun AuthGoogleSignInButton(
    onClick: () -> Unit,
    colors: AuthColorTokens,
    enabled: Boolean,
    loading: Boolean,
    isLastUsed: Boolean,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val fontScale = LocalDensity.current.fontScale
    val stackLastUsed = isLastUsed && (fontScale > 1.05f || Morphic.window.widthDp < 400f)
    val borderWidth = if (colors.isHighContrast) AuthElevationTokens.highContrastStroke else AuthElevationTokens.hairlineStroke
    val active = enabled && !loading

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AuthSpacingTokens.controlHeight)
            .alpha(if (enabled || loading) 1f else 0.50f)
            .morphicPressDeform(press, intensity = 0.75f)
            .clip(AuthShapeTokens.control)
            .background(colors.socialContainer)
            .border(borderWidth, colors.socialBorder, AuthShapeTokens.control)
            .morphicFocusRing(interaction, AuthShapeTokens.control)
            .morphicClickable(
                interactionSource = interaction,
                enabled = active,
                role = Role.Button,
                haptic = MorphicHapticEvent.Confirm,
                onClick = onClick,
            )
            .padding(horizontal = AuthSpacingTokens.md, vertical = AuthSpacingTokens.sm)
            .semantics {
                if (loading) {
                    stateDescription = "Entrando com o Google"
                } else if (isLastUsed) {
                    stateDescription = "Último método de acesso utilizado"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (loading) {
            MorphicLoading(
                diameter = 18.dp,
                color = colors.socialContent,
            )
            Spacer(modifier = Modifier.width(AuthSpacingTokens.sm))
            Text(
                text = "Conectando com o Google...",
                style = AuthTypographyTokens.button,
                color = colors.socialContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.ic_google_logo),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(AuthSpacingTokens.sm))
            if (stackLastUsed) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "Continuar com o Google",
                        style = AuthTypographyTokens.button,
                        color = colors.socialContent,
                    )
                    Text(
                        text = "Último acesso",
                        style = AuthTypographyTokens.microTag,
                        color = colors.socialSubtleBadgeText,
                    )
                }
            } else {
                Text(
                    text = "Continuar com o Google",
                    style = AuthTypographyTokens.button,
                    color = colors.socialContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isLastUsed) {
                    Spacer(modifier = Modifier.width(AuthSpacingTokens.xs))
                    LastUsedMicroTag(
                        backgroundColor = colors.socialSubtleBadgeBg,
                        contentColor = colors.socialSubtleBadgeText,
                    )
                }
            }
        }
    }
}

/**
 * Botão principal de autenticação com cor institucional FP Cyan, contraste WCAG AAA,
 * deformação tátil em GPU e indicação contextual quando e-mail foi o último método utilizado.
 */
@Composable
fun AuthPrimaryButton(
    text: String,
    onClick: () -> Unit,
    colors: AuthColorTokens,
    enabled: Boolean,
    loading: Boolean,
    modifier: Modifier = Modifier,
    isLastUsed: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val press = rememberMorphicPressState(interaction)
    val motion = Morphic.motion
    val fontScale = LocalDensity.current.fontScale
    val active = enabled && !loading

    val containerColor by animateColorAsState(
        targetValue = if (enabled || loading) colors.accent else colors.primaryDisabledContainer,
        animationSpec = motion.tweenSpec(AuthMotionTokens.stateDurationMs),
        label = "primary-button-container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled || loading) colors.onAccent else colors.primaryDisabledContent,
        animationSpec = motion.tweenSpec(AuthMotionTokens.stateDurationMs),
        label = "primary-button-content",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AuthSpacingTokens.controlHeight)
            .morphicPressDeform(press, intensity = 0.8f)
            .clip(AuthShapeTokens.control)
            .background(containerColor)
            .morphicFocusRing(interaction, AuthShapeTokens.control)
            .morphicClickable(
                interactionSource = interaction,
                enabled = active,
                role = Role.Button,
                haptic = MorphicHapticEvent.Confirm,
                onClick = onClick,
            )
            .padding(horizontal = AuthSpacingTokens.md, vertical = AuthSpacingTokens.sm)
            .semantics {
                if (loading) {
                    stateDescription = "Entrando"
                } else if (isLastUsed) {
                    stateDescription = "Último método de acesso utilizado"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (loading) {
            MorphicLoading(
                diameter = 18.dp,
                color = contentColor,
            )
            Spacer(modifier = Modifier.width(AuthSpacingTokens.sm))
            Text(
                text = "Entrando...",
                style = AuthTypographyTokens.button,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (isLastUsed && fontScale > 1.2f) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    style = AuthTypographyTokens.button,
                    color = contentColor,
                )
                Text(
                    text = "Último acesso",
                    style = AuthTypographyTokens.microTag,
                    color = contentColor.copy(alpha = 0.82f),
                )
            }
        } else {
            Text(
                text = text,
                style = AuthTypographyTokens.button,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isLastUsed) {
                Spacer(modifier = Modifier.width(AuthSpacingTokens.xs))
                LastUsedMicroTag(
                    backgroundColor = if (enabled) colors.primaryBadgeBg else contentColor.copy(alpha = 0.12f),
                    contentColor = if (enabled) colors.primaryBadgeText else contentColor,
                )
            }
        }
    }
}

@Composable
private fun LastUsedMicroTag(
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(AuthShapeTokens.tag)
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Último acesso",
            style = AuthTypographyTokens.microTag,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** Separador horizontal discreto entre autenticação social e credenciais tradicionais. */
@Composable
fun AuthSectionDivider(
    colors: AuthColorTokens,
    modifier: Modifier = Modifier,
    label: String = "ou",
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = AuthElevationTokens.hairlineStroke,
            color = colors.divider,
        )
        Text(
            text = label,
            style = AuthTypographyTokens.caption,
            color = colors.muted,
            modifier = Modifier.padding(horizontal = AuthSpacingTokens.sm),
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = AuthElevationTokens.hairlineStroke,
            color = colors.divider,
        )
    }
}

/**
 * Campo de autenticação editorial sem ícones decorativos, construído sobre [BasicTextField].
 * Suporta Android Autofill ([autofillContentType]), gerenciadores de senhas, estados suaves de foco/erro
 * e acessibilidade TalkBack.
 */
@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    colors: AuthColorTokens,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    isPasswordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    autofillContentType: ContentType? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val focused by interactionSource.collectIsFocusedAsState()
    val motion = Morphic.motion
    val haptics = Morphic.haptics
    val hasError = !errorText.isNullOrBlank()

    val borderColor by animateColorAsState(
        targetValue = when {
            hasError -> colors.error
            focused -> colors.fieldBorderFocused
            else -> colors.fieldBorder
        },
        animationSpec = motion.tweenSpec(AuthMotionTokens.stateDurationMs),
        label = "auth-field-border",
    )

    val labelColor by animateColorAsState(
        targetValue = when {
            hasError -> colors.error
            focused -> colors.accentText
            else -> colors.label
        },
        animationSpec = motion.tweenSpec(AuthMotionTokens.stateDurationMs),
        label = "auth-field-label",
    )

    val containerColor by animateColorAsState(
        targetValue = if (focused) colors.fieldContainerFocused else colors.fieldContainer,
        animationSpec = motion.tweenSpec(AuthMotionTokens.stateDurationMs),
        label = "auth-field-container",
    )

    val strokeWidth = when {
        colors.isHighContrast -> AuthElevationTokens.highContrastStroke
        focused || hasError -> AuthElevationTokens.focusedStroke
        else -> AuthElevationTokens.hairlineStroke
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.56f),
    ) {
        Text(
            text = label,
            style = AuthTypographyTokens.fieldLabel,
            color = labelColor,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = AuthTypographyTokens.fieldInput.copy(color = colors.title),
            cursorBrush = SolidColor(if (hasError) colors.error else colors.accentText),
            visualTransformation = if (isPassword && !isPasswordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = AuthSpacingTokens.fieldMinHeight)
                .clip(AuthShapeTokens.control)
                .background(containerColor)
                .border(strokeWidth, borderColor, AuthShapeTokens.control)
                .semantics {
                    if (autofillContentType != null) {
                        contentType = autofillContentType
                    }
                    if (!errorText.isNullOrBlank()) {
                        error(errorText)
                    }
                },
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 14.dp,
                            end = if (isPassword && onTogglePasswordVisibility != null) 4.dp else 14.dp,
                            top = 2.dp,
                            bottom = 2.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = AuthTypographyTokens.fieldInput,
                                color = colors.fieldPlaceholder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (isPassword && onTogglePasswordVisibility != null) {
                        IconButton(
                            onClick = {
                                haptics.perform(MorphicHapticEvent.Selection)
                                onTogglePasswordVisibility()
                            },
                            enabled = enabled,
                            modifier = Modifier.size(AuthSpacingTokens.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = if (isPasswordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (isPasswordVisible) {
                                    "Ocultar senha"
                                } else {
                                    "Mostrar senha"
                                },
                                tint = if (focused) colors.title else colors.muted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            },
        )

        AnimatedVisibility(
            visible = hasError,
            enter = fadeIn(motion.tweenSpec(AuthMotionTokens.stateDurationMs)) + expandVertically(),
            exit = fadeOut(motion.tweenSpec(AuthMotionTokens.stateDurationMs)) + shrinkVertically(),
        ) {
            Text(
                text = errorText.orEmpty(),
                style = AuthTypographyTokens.caption,
                color = colors.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/**
 * Feedback contextual discreto. Exibido apenas quando há uma mensagem ativa após tentativa
 * ou aviso de sessão, com região viva para TalkBack.
 */
@Composable
fun AuthInlineNotice(
    feedback: AuthFeedback?,
    colors: AuthColorTokens,
    modifier: Modifier = Modifier,
) {
    val motion = Morphic.motion
    AnimatedVisibility(
        visible = feedback != null,
        enter = fadeIn(motion.tweenSpec(AuthMotionTokens.stateDurationMs)) + expandVertically(),
        exit = fadeOut(motion.tweenSpec(AuthMotionTokens.stateDurationMs)) + shrinkVertically(),
        modifier = modifier,
    ) {
        val current = feedback ?: return@AnimatedVisibility
        val (bg, border, fg, icon) = when (current.kind) {
            AuthFeedbackKind.Error -> Quadruple(
                colors.errorSurface,
                colors.errorBorder,
                colors.error,
                Icons.Rounded.ErrorOutline,
            )
            AuthFeedbackKind.Warning -> Quadruple(
                colors.warningSurface,
                colors.warningBorder,
                colors.warning,
                Icons.Rounded.ErrorOutline,
            )
            AuthFeedbackKind.Success -> Quadruple(
                colors.successSurface,
                colors.successBorder,
                colors.success,
                Icons.Rounded.CheckCircleOutline,
            )
            AuthFeedbackKind.Info -> Quadruple(
                colors.ambientCyan,
                colors.accentText.copy(alpha = 0.35f),
                colors.accentText,
                Icons.Rounded.Info,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AuthShapeTokens.notice)
                .background(bg)
                .border(AuthElevationTokens.hairlineStroke, border, AuthShapeTokens.notice)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = current.message,
                style = AuthTypographyTokens.caption,
                color = fg,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Rodapé legal discreto com alvos de toque acessíveis (≥ 48dp) e quebra elegante para
 * fontes ampliadas ou telas compactas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthLegalFooter(
    colors: AuthColorTokens,
    onPrivacyClick: () -> Unit,
    onTermsClick: () -> Unit,
    onLegalNoticeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.Center,
    ) {
        LegalFooterLink(
            text = "Privacidade",
            color = colors.muted,
            onClick = onPrivacyClick,
        )
        LegalFooterSeparator(color = colors.muted.copy(alpha = 0.78f))
        LegalFooterLink(
            text = "Termos de Uso",
            color = colors.muted,
            onClick = onTermsClick,
        )
        LegalFooterSeparator(color = colors.muted.copy(alpha = 0.78f))
        LegalFooterLink(
            text = "Aviso Legal",
            color = colors.muted,
            onClick = onLegalNoticeClick,
        )
    }
}

@Composable
private fun LegalFooterLink(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = AuthSpacingTokens.minTouchTarget, minHeight = AuthSpacingTokens.minTouchTarget)
            .clip(AuthShapeTokens.tag)
            .morphicFocusRing(interaction, AuthShapeTokens.tag)
            .morphicClickable(
                interactionSource = interaction,
                role = Role.Button,
                haptic = MorphicHapticEvent.Selection,
                minTarget = false,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = AuthTypographyTokens.caption,
            color = color,
        )
    }
}

@Composable
private fun LegalFooterSeparator(color: Color) {
    Box(
        modifier = Modifier
            .height(AuthSpacingTokens.minTouchTarget)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "·",
            style = AuthTypographyTokens.caption,
            color = color,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
