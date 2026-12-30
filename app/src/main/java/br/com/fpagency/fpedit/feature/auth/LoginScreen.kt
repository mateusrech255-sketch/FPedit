package br.com.fpagency.fpedit.feature.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.LocalAutofillHighlightBrush
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.fpagency.fpedit.core.auth.AuthMethod
import br.com.fpagency.fpedit.core.auth.AuthProvidersConfig
import br.com.fpagency.fpedit.core.designsystem.auth.AuthCinematicBackdrop
import br.com.fpagency.fpedit.core.designsystem.auth.AuthColorTokens
import br.com.fpagency.fpedit.core.designsystem.auth.AuthElevationTokens
import br.com.fpagency.fpedit.core.designsystem.auth.AuthGoogleSignInButton
import br.com.fpagency.fpedit.core.designsystem.auth.AuthInlineNotice
import br.com.fpagency.fpedit.core.designsystem.auth.AuthLegalFooter
import br.com.fpagency.fpedit.core.designsystem.auth.AuthMotionTokens
import br.com.fpagency.fpedit.core.designsystem.auth.AuthPrimaryButton
import br.com.fpagency.fpedit.core.designsystem.auth.AuthSectionDivider
import br.com.fpagency.fpedit.core.designsystem.auth.AuthShapeTokens
import br.com.fpagency.fpedit.core.designsystem.auth.AuthSpacingTokens
import br.com.fpagency.fpedit.core.designsystem.auth.AuthTextField
import br.com.fpagency.fpedit.core.designsystem.auth.AuthTypographyTokens
import br.com.fpagency.fpedit.core.designsystem.auth.FPEditBrandHeader
import br.com.fpagency.fpedit.core.designsystem.auth.rememberAuthColors
import br.com.fpagency.fpedit.core.designsystem.theme.FPeditTheme
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.interaction.morphicClickable
import br.com.fpagency.fpedit.core.morphic.interaction.morphicFocusRing
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.core.morphic.theme.MorphicUserPreferences
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import br.com.fpagency.fpedit.feature.legal.LegalSection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onOpenLegalSection: (LegalSection) -> Unit = {},
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LoginScreenContent(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
        onSignInWithEmail = viewModel::signInWithEmail,
        onSignInWithGoogle = { viewModel.signInWithGoogle(context.findActivityContext()) },
        onOpenForgotPassword = viewModel::openForgotPasswordDialog,
        onDismissForgotPassword = viewModel::dismissForgotPasswordDialog,
        onForgotPasswordEmailChange = viewModel::onForgotPasswordEmailChange,
        onSendPasswordReset = viewModel::sendPasswordReset,
        onOpenLegalSection = onOpenLegalSection,
        modifier = modifier,
    )
}

@Composable
internal fun LoginScreenContent(
    uiState: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSignInWithEmail: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    onDismissForgotPassword: () -> Unit,
    onForgotPasswordEmailChange: (String) -> Unit,
    onSendPasswordReset: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLegalSection: (LegalSection) -> Unit = {},
) {
    val colors = rememberAuthColors()
    val motion = Morphic.motion
    val haptics = Morphic.haptics
    val window = Morphic.window
    val autofillManager = LocalAutofillManager.current

    // Coreografia discreta de entrada em GPU (respeita redução de movimento do sistema e Preview).
    val skipMotion = motion.reducedMotion || motion.isInstant || LocalInspectionMode.current
    val headerProgress = remember(skipMotion) { Animatable(if (skipMotion) 1f else 0f) }
    val formProgress = remember(skipMotion) { Animatable(if (skipMotion) 1f else 0f) }
    val footerProgress = remember(skipMotion) { Animatable(if (skipMotion) 1f else 0f) }
    val successTransition = remember(skipMotion) { Animatable(1f) }

    LaunchedEffect(skipMotion) {
        if (skipMotion) return@LaunchedEffect
        val spec = tween<Float>(
            durationMillis = motion.scaled(AuthMotionTokens.entranceDurationMs),
            easing = AuthMotionTokens.entranceEasing,
        )
        launch { headerProgress.animateTo(1f, spec) }
        launch {
            delay(AuthMotionTokens.entranceStaggerMs.milliseconds)
            formProgress.animateTo(1f, spec)
        }
        launch {
            delay((AuthMotionTokens.entranceStaggerMs * 2).milliseconds)
            footerProgress.animateTo(1f, spec)
        }
    }

    // Feedback háptico contextual apenas quando uma nova mensagem ou sucesso ocorre.
    LaunchedEffect(uiState.feedback) {
        val feedback = uiState.feedback ?: return@LaunchedEffect
        when (feedback.kind) {
            AuthFeedbackKind.Error,
            AuthFeedbackKind.Warning -> haptics.perform(MorphicHapticEvent.Error)
            AuthFeedbackKind.Success -> haptics.perform(MorphicHapticEvent.Confirm)
            AuthFeedbackKind.Info -> Unit
        }
    }

    // Confirma salvamento no gerenciador de credenciais Android e suaviza transição pós-login.
    LaunchedEffect(uiState.authSucceeded) {
        if (!uiState.authSucceeded) return@LaunchedEffect
        autofillManager?.commit()
        haptics.perform(MorphicHapticEvent.Confirm)
        if (!skipMotion) {
            successTransition.animateTo(
                targetValue = 0.96f,
                animationSpec = tween(durationMillis = AuthMotionTokens.stateDurationMs),
            )
        }
    }

    if (uiState.showForgotPasswordDialog) {
        ForgotPasswordModal(
            email = uiState.forgotPasswordEmail,
            errorText = uiState.forgotPasswordError,
            isLoading = uiState.isResetPasswordLoading,
            colors = colors,
            onEmailChange = onForgotPasswordEmailChange,
            onDismiss = onDismissForgotPassword,
            onConfirm = onSendPasswordReset,
        )
    }

    val slidePx = with(LocalDensity.current) { 10.dp.toPx() }
    val useTwoColumnLayout = window.widthDp >= 760f && !window.compactHeight
    val horizontalPadding = when {
        useTwoColumnLayout -> AuthSpacingTokens.xxl
        window.widthDp >= 600f -> AuthSpacingTokens.xl
        else -> AuthSpacingTokens.lg
    }

    CompositionLocalProvider(LocalAutofillHighlightBrush provides SolidColor(colors.autofillHighlight)) {
        Box(modifier = modifier.fillMaxSize()) {
            // 1. Fundo contínuo cinematográfico edge-to-edge (atrás de barras do sistema e recortes).
            AuthCinematicBackdrop(
                colors = colors,
                modifier = Modifier.fillMaxSize(),
            )

            // 2. Conteúdo responsivo respeitando safeDrawing (status bar, cutouts, nav bar e IME).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .graphicsLayer {
                        val scale = successTransition.value
                        scaleX = scale
                        scaleY = scale
                        alpha = if (uiState.authSucceeded && !skipMotion) {
                            ((scale - 0.92f) / 0.08f).coerceIn(0.65f, 1f)
                        } else {
                            1f
                        }
                    },
            ) {
                if (useTwoColumnLayout) {
                    ExpandedAuthLayout(
                        uiState = uiState,
                        colors = colors,
                        horizontalPadding = horizontalPadding,
                        headerProgress = { headerProgress.value },
                        formProgress = { formProgress.value },
                        footerProgress = { footerProgress.value },
                        slidePx = slidePx,
                        onEmailChange = onEmailChange,
                        onPasswordChange = onPasswordChange,
                        onTogglePasswordVisibility = onTogglePasswordVisibility,
                        onSignInWithEmail = onSignInWithEmail,
                        onSignInWithGoogle = onSignInWithGoogle,
                        onOpenForgotPassword = onOpenForgotPassword,
                        onOpenLegalSection = onOpenLegalSection,
                    )
                } else {
                    CompactAuthLayout(
                        uiState = uiState,
                        colors = colors,
                        compactHeight = window.compactHeight,
                        horizontalPadding = horizontalPadding,
                        headerProgress = { headerProgress.value },
                        formProgress = { formProgress.value },
                        footerProgress = { footerProgress.value },
                        slidePx = slidePx,
                        onEmailChange = onEmailChange,
                        onPasswordChange = onPasswordChange,
                        onTogglePasswordVisibility = onTogglePasswordVisibility,
                        onSignInWithEmail = onSignInWithEmail,
                        onSignInWithGoogle = onSignInWithGoogle,
                        onOpenForgotPassword = onOpenForgotPassword,
                        onOpenLegalSection = onOpenLegalSection,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactAuthLayout(
    uiState: LoginUiState,
    colors: AuthColorTokens,
    compactHeight: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    headerProgress: () -> Float,
    formProgress: () -> Float,
    footerProgress: () -> Float,
    slidePx: Float,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSignInWithEmail: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    onOpenLegalSection: (LegalSection) -> Unit,
) {
    val scrollState = rememberScrollState()
    val topSpacing = if (compactHeight) AuthSpacingTokens.md else AuthSpacingTokens.xl

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = horizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = AuthSpacingTokens.maxFormWidth)
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .padding(top = topSpacing, bottom = AuthSpacingTokens.sm),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!compactHeight) {
                        Spacer(modifier = Modifier.height(AuthSpacingTokens.sm))
                    }
                    AuthIdentityHeader(
                        colors = colors,
                        expanded = false,
                        modifier = Modifier.graphicsLayer {
                            val p = headerProgress()
                            alpha = p
                            translationY = (1f - p) * slidePx
                        },
                    )

                    Spacer(modifier = Modifier.height(if (compactHeight) AuthSpacingTokens.lg else AuthSpacingTokens.xl))

                    AuthInteractionForm(
                        uiState = uiState,
                        colors = colors,
                        onEmailChange = onEmailChange,
                        onPasswordChange = onPasswordChange,
                        onTogglePasswordVisibility = onTogglePasswordVisibility,
                        onSignInWithEmail = onSignInWithEmail,
                        onSignInWithGoogle = onSignInWithGoogle,
                        onOpenForgotPassword = onOpenForgotPassword,
                        modifier = Modifier.graphicsLayer {
                            val p = formProgress()
                            alpha = p
                            translationY = (1f - p) * slidePx
                        },
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(AuthSpacingTokens.lg))
                    AuthLegalFooter(
                        colors = colors,
                        onPrivacyClick = { onOpenLegalSection(LegalSection.PRIVACY_POLICY) },
                        onTermsClick = { onOpenLegalSection(LegalSection.TERMS_OF_SERVICE) },
                        onLegalNoticeClick = { onOpenLegalSection(LegalSection.LEGAL_NOTICE) },
                        modifier = Modifier.graphicsLayer { alpha = footerProgress() },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedAuthLayout(
    uiState: LoginUiState,
    colors: AuthColorTokens,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    headerProgress: () -> Float,
    formProgress: () -> Float,
    footerProgress: () -> Float,
    slidePx: Float,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSignInWithEmail: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    onOpenLegalSection: (LegalSection) -> Unit,
) {
    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .heightIn(min = viewportHeight)
                .padding(horizontal = horizontalPadding, vertical = AuthSpacingTokens.xl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AuthSpacingTokens.xxl, Alignment.CenterHorizontally),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = headerProgress()
                            alpha = p
                            translationY = (1f - p) * slidePx
                        },
                    verticalArrangement = Arrangement.Center,
                ) {
                    AuthIdentityHeader(
                        colors = colors,
                        expanded = true,
                    )
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = AuthSpacingTokens.maxFormWidth)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AuthInteractionForm(
                        uiState = uiState,
                        colors = colors,
                        onEmailChange = onEmailChange,
                        onPasswordChange = onPasswordChange,
                        onTogglePasswordVisibility = onTogglePasswordVisibility,
                        onSignInWithEmail = onSignInWithEmail,
                        onSignInWithGoogle = onSignInWithGoogle,
                        onOpenForgotPassword = onOpenForgotPassword,
                        modifier = Modifier.graphicsLayer {
                            val p = formProgress()
                            alpha = p
                            translationY = (1f - p) * slidePx
                        },
                    )

                    Spacer(modifier = Modifier.height(AuthSpacingTokens.xl))

                    AuthLegalFooter(
                        colors = colors,
                        onPrivacyClick = { onOpenLegalSection(LegalSection.PRIVACY_POLICY) },
                        onTermsClick = { onOpenLegalSection(LegalSection.TERMS_OF_SERVICE) },
                        onLegalNoticeClick = { onOpenLegalSection(LegalSection.LEGAL_NOTICE) },
                        modifier = Modifier.graphicsLayer { alpha = footerProgress() },
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthIdentityHeader(
    colors: AuthColorTokens,
    expanded: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // 1. Identidade visual oficial do FPEdit
        FPEditBrandHeader(colors = colors)

        Spacer(modifier = Modifier.height(if (expanded) AuthSpacingTokens.xl else AuthSpacingTokens.lg))

        // 2. Título curto, acolhedor e objetivo
        Text(
            text = "Bem-vindo ao FPEdit",
            style = if (expanded) AuthTypographyTokens.headlineExpanded else AuthTypographyTokens.headline,
            color = colors.title,
            modifier = Modifier.semantics { heading() },
        )

        Spacer(modifier = Modifier.height(AuthSpacingTokens.xs))

        Text(
            text = "Seu próximo grande projeto começa aqui.",
            style = AuthTypographyTokens.subtitle,
            color = colors.subtitle,
        )
    }
}

@Composable
private fun AuthInteractionForm(
    uiState: LoginUiState,
    colors: AuthColorTokens,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSignInWithEmail: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onOpenForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier.fillMaxWidth()) {
        // 3. Autenticação social prioritária (apenas provedores funcionalmente configurados)
        if (AuthProvidersConfig.IS_GOOGLE_ENABLED) {
            AuthGoogleSignInButton(
                onClick = {
                    focusManager.clearFocus()
                    onSignInWithGoogle()
                },
                colors = colors,
                enabled = !uiState.isBusy,
                loading = uiState.isGoogleLoading,
                isLastUsed = uiState.lastAuthMethod == AuthMethod.GOOGLE,
            )
        }

        // 4. Separador visual discreto
        Spacer(modifier = Modifier.height(AuthSpacingTokens.lg))
        AuthSectionDivider(colors = colors)
        Spacer(modifier = Modifier.height(AuthSpacingTokens.lg))

        // Feedback contextual (exibido somente após tentativa ou aviso de sessão)
        AuthInlineNotice(
            feedback = uiState.feedback,
            colors = colors,
            modifier = Modifier.padding(bottom = if (uiState.feedback != null) AuthSpacingTokens.md else 0.dp),
        )

        // 5. Campo de e-mail (limpo, sem ícone decorativo, com Autofill)
        AuthTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            label = "E-mail",
            placeholder = "nome@exemplo.com",
            colors = colors,
            errorText = uiState.emailError,
            enabled = !uiState.isBusy,
            autofillContentType = ContentType.EmailAddress + ContentType.Username,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
            ),
        )

        Spacer(modifier = Modifier.height(AuthSpacingTokens.md))

        // 6. Campo de senha (alternância mostrar/ocultar + Autofill seguro)
        AuthTextField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = "Senha",
            placeholder = "Sua senha",
            colors = colors,
            errorText = uiState.passwordError,
            enabled = !uiState.isBusy,
            isPassword = true,
            isPasswordVisible = uiState.isPasswordVisible,
            onTogglePasswordVisibility = onTogglePasswordVisibility,
            autofillContentType = ContentType.Password,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    if (!uiState.isBusy) onSignInWithEmail()
                },
            ),
        )

        // 7. Recuperação de senha
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AuthSpacingTokens.xxs),
            horizontalArrangement = Arrangement.End,
        ) {
            val forgotInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(AuthShapeTokens.tag)
                    .morphicFocusRing(forgotInteraction, AuthShapeTokens.tag)
                    .morphicClickable(
                        interactionSource = forgotInteraction,
                        enabled = !uiState.isBusy,
                        role = Role.Button,
                        haptic = MorphicHapticEvent.Selection,
                        minTarget = true,
                        onClick = {
                            focusManager.clearFocus()
                            onOpenForgotPassword()
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = "Esqueci minha senha",
                    style = AuthTypographyTokens.actionLink,
                    color = colors.accentText,
                )
            }
        }

        Spacer(modifier = Modifier.height(AuthSpacingTokens.sm))

        // 8. Botão principal de autenticação
        AuthPrimaryButton(
            text = "Entrar",
            onClick = {
                focusManager.clearFocus()
                onSignInWithEmail()
            },
            colors = colors,
            enabled = uiState.canSubmitEmail,
            loading = uiState.isEmailLoading,
            isLastUsed = uiState.lastAuthMethod == AuthMethod.EMAIL,
        )
    }
}

@Composable
private fun ForgotPasswordModal(
    email: String,
    errorText: String?,
    isLoading: Boolean,
    colors: AuthColorTokens,
    onEmailChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val borderWidth = if (colors.isHighContrast) {
        AuthElevationTokens.highContrastStroke
    } else {
        AuthElevationTokens.hairlineStroke
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = !isLoading,
            dismissOnClickOutside = !isLoading,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AuthShapeTokens.modal)
                .background(colors.modalContainer)
                .border(borderWidth, colors.modalBorder, AuthShapeTokens.modal)
                .padding(AuthSpacingTokens.lg),
        ) {
            Text(
                text = "Recuperar senha",
                style = AuthTypographyTokens.brandWordmark.copy(fontSize = AuthTypographyTokens.headline.fontSize * 0.72f),
                color = colors.title,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(modifier = Modifier.height(AuthSpacingTokens.xs))

            Text(
                text = "Informe seu e-mail para receber o link de redefinição de senha.",
                style = AuthTypographyTokens.subtitle,
                color = colors.subtitle,
            )

            Spacer(modifier = Modifier.height(AuthSpacingTokens.md))

            AuthTextField(
                value = email,
                onValueChange = onEmailChange,
                label = "E-mail",
                placeholder = "nome@exemplo.com",
                colors = colors,
                errorText = errorText,
                enabled = !isLoading,
                autofillContentType = ContentType.EmailAddress,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        if (!isLoading && email.isNotBlank()) onConfirm()
                    },
                ),
            )

            Spacer(modifier = Modifier.height(AuthSpacingTokens.lg))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AuthSpacingTokens.sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cancelInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(AuthShapeTokens.control)
                        .morphicFocusRing(cancelInteraction, AuthShapeTokens.control)
                        .morphicClickable(
                            interactionSource = cancelInteraction,
                            enabled = !isLoading,
                            role = Role.Button,
                            haptic = MorphicHapticEvent.Selection,
                            minTarget = true,
                            onClick = onDismiss,
                        )
                        .padding(horizontal = AuthSpacingTokens.md, vertical = AuthSpacingTokens.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Cancelar",
                        style = AuthTypographyTokens.actionLink,
                        color = colors.muted,
                    )
                }

                AuthPrimaryButton(
                    text = "Enviar link",
                    onClick = {
                        focusManager.clearFocus()
                        onConfirm()
                    },
                    colors = colors,
                    enabled = !isLoading && email.isNotBlank(),
                    loading = isLoading,
                    modifier = Modifier.width(156.dp),
                )
            }
        }
    }
}

private tailrec fun Context.findActivityContext(): Context {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivityContext()
        else -> this
    }
}

@Preview(name = "Login Escuro — Google Último Acesso", device = Devices.PHONE, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
    FPeditTheme(
        darkTheme = true,
        dynamicColor = false,
        morphicPreferences = MorphicUserPreferences(themeMode = MorphicThemeMode.Dark),
    ) {
        LoginScreenContent(
            uiState = LoginUiState(
                lastAuthMethod = AuthMethod.GOOGLE,
            ),
            onEmailChange = {},
            onPasswordChange = {},
            onTogglePasswordVisibility = {},
            onSignInWithEmail = {},
            onSignInWithGoogle = {},
            onOpenForgotPassword = {},
            onDismissForgotPassword = {},
            onForgotPasswordEmailChange = {},
            onSendPasswordReset = {},
        )
    }
}

@Preview(name = "Login Claro — E-mail Último Acesso", device = Devices.PHONE, showSystemUi = true)
@Composable
private fun LoginScreenLightPreview() {
    FPeditTheme(
        darkTheme = false,
        dynamicColor = false,
        morphicPreferences = MorphicUserPreferences(themeMode = MorphicThemeMode.Light),
    ) {
        LoginScreenContent(
            uiState = LoginUiState(
                email = "criador@fpagency.com.br",
                password = "••••••••",
                lastAuthMethod = AuthMethod.EMAIL,
            ),
            onEmailChange = {},
            onPasswordChange = {},
            onTogglePasswordVisibility = {},
            onSignInWithEmail = {},
            onSignInWithGoogle = {},
            onOpenForgotPassword = {},
            onDismissForgotPassword = {},
            onForgotPasswordEmailChange = {},
            onSendPasswordReset = {},
        )
    }
}

@Preview(name = "Login Tablet — Split Layout", device = Devices.TABLET, showSystemUi = true)
@Composable
private fun LoginScreenTabletPreview() {
    FPeditTheme(
        darkTheme = true,
        dynamicColor = false,
        morphicPreferences = MorphicUserPreferences(themeMode = MorphicThemeMode.Dark),
    ) {
        LoginScreenContent(
            uiState = LoginUiState(
                lastAuthMethod = AuthMethod.GOOGLE,
            ),
            onEmailChange = {},
            onPasswordChange = {},
            onTogglePasswordVisibility = {},
            onSignInWithEmail = {},
            onSignInWithGoogle = {},
            onOpenForgotPassword = {},
            onDismissForgotPassword = {},
            onForgotPasswordEmailChange = {},
            onSendPasswordReset = {},
        )
    }
}
