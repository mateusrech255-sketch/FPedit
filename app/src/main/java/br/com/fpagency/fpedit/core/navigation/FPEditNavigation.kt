package br.com.fpagency.fpedit.core.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.designsystem.theme.LocalMorphicEnabled
import br.com.fpagency.fpedit.core.morphic.components.MorphicLoading
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicMotion
import br.com.fpagency.fpedit.core.morphic.theme.Morphic
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicMotionTokens
import br.com.fpagency.fpedit.feature.audioconvert.AudioConvertScreen
import br.com.fpagency.fpedit.feature.auth.LoginScreen
import br.com.fpagency.fpedit.feature.editor.EditorScreen
import br.com.fpagency.fpedit.feature.export.ExportScreen
import br.com.fpagency.fpedit.feature.home.HomeScreen
import br.com.fpagency.fpedit.feature.home.HomeViewModel
import br.com.fpagency.fpedit.feature.legal.LegalScreen
import br.com.fpagency.fpedit.feature.legal.LegalSection
import br.com.fpagency.fpedit.feature.subscription.SubscriptionScreen
import br.com.fpagency.fpedit.feature.subscription.SubscriptionSyncViewModel
import br.com.fpagency.fpedit.feature.transcribe.TranscribeScreen

@Composable
fun FPEditNavigation(
    authSessionViewModel: AuthSessionViewModel = hiltViewModel()
) {
    // Dispara sincronização silenciosa de plano e saldo de créditos IA para usuários autenticados
    hiltViewModel<SubscriptionSyncViewModel>()
    val authState by authSessionViewModel.authState.collectAsStateWithLifecycle()
    val morphicEnabled = LocalMorphicEnabled.current
    val motion = LocalMorphicMotion.current

    if (authState is AuthState.Loading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (morphicEnabled) Morphic.palette.canvas else MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            if (morphicEnabled) {
                MorphicLoading()
            } else {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    val backStack = rememberNavBackStack(
        if (authState is AuthState.Authenticated) HomeRoute else LoginRoute
    )

    LaunchedEffect(authState) {
        when (authState) {
            is AuthState.Authenticated -> {
                if (backStack.contains(LoginRoute) || backStack.isEmpty()) {
                    backStack.clear()
                    backStack.add(HomeRoute)
                }
            }
            is AuthState.Unauthenticated -> {
                if (backStack.firstOrNull() != LoginRoute) {
                    backStack.clear()
                    backStack.add(LoginRoute)
                }
            }
            AuthState.Loading -> Unit
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        },
        transitionSpec = {
            fadeIn(motion.tweenSpec(MorphicMotionTokens.durationQuick)) togetherWith
                fadeOut(motion.tweenSpec(MorphicMotionTokens.durationQuick))
        },
        popTransitionSpec = {
            fadeIn(motion.tweenSpec(MorphicMotionTokens.durationQuick)) togetherWith
                fadeOut(motion.tweenSpec(MorphicMotionTokens.durationQuick))
        },
        entryProvider = { key ->
            when (key) {
                is LoginRoute -> NavEntry(key) {
                    LoginScreen(
                        onOpenLegalSection = { section ->
                            backStack.add(LegalRoute(section.key))
                        }
                    )
                }

                is HomeRoute -> NavEntry(key) {
                    val viewModel = hiltViewModel<HomeViewModel>()
                    HomeScreen(
                        viewModel = viewModel,
                        onNavigateToEditor = { projectId ->
                            backStack.add(EditorRoute(projectId))
                        },
                        onNavigateToEditorWithTool = { projectId, initialTool ->
                            backStack.add(EditorRoute(projectId, initialTool))
                        },
                        onNavigateToTranscribe = {
                            backStack.add(TranscribeRoute)
                        },
                        onNavigateToAudioConvert = {
                            backStack.add(AudioConvertRoute)
                        },
                        onNavigateToLegal = { section ->
                            backStack.add(LegalRoute(section.key))
                        },
                        onNavigateToSubscription = {
                            backStack.add(SubscriptionRoute)
                        }
                    )
                }

                is EditorRoute -> NavEntry(key) {
                    EditorScreen(
                        projectId = key.projectId,
                        initialTool = key.initialTool,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToExport = { projectId ->
                            backStack.add(ExportRoute(projectId))
                        },
                        onNavigateToSubscription = {
                            backStack.add(SubscriptionRoute)
                        }
                    )
                }

                is ExportRoute -> NavEntry(key) {
                    ExportScreen(
                        projectId = key.projectId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateHome = {
                            backStack.clear()
                            backStack.add(HomeRoute)
                        }
                    )
                }

                is TranscribeRoute -> NavEntry(key) {
                    TranscribeScreen(
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToEditor = { projectId ->
                            backStack.add(EditorRoute(projectId))
                        }
                    )
                }

                is AudioConvertRoute -> NavEntry(key) {
                    AudioConvertScreen(
                        onNavigateBack = { backStack.removeLastOrNull() }
                    )
                }

                is LegalRoute -> NavEntry(key) {
                    LegalScreen(
                        initialSection = LegalSection.fromKey(key.sectionKey),
                        onNavigateBack = {
                            if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                        }
                    )
                }

                is SubscriptionRoute -> NavEntry(key) {
                    SubscriptionScreen(
                        onNavigateBack = {
                            if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                        },
                        onOpenLegalSection = { section ->
                            backStack.add(LegalRoute(section.key))
                        }
                    )
                }

                else -> {
                    error("Unknown route: $key")
                }
            }
        }
    )
}
