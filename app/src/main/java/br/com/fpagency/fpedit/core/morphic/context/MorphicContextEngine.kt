package br.com.fpagency.fpedit.core.morphic.context

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterial
import br.com.fpagency.fpedit.core.morphic.materials.MorphicMaterials
import br.com.fpagency.fpedit.core.morphic.navigation.MorphicBarStyle
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkload
import br.com.fpagency.fpedit.core.morphic.performance.MorphicWorkloadEffect
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicPalette
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicWindow
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowClass
import br.com.fpagency.fpedit.core.morphic.theme.MorphicWindowMetrics

/** Tipo funcional de tela onde o FP Morphic está operando. */
enum class MorphicScreenKind {
    Home,
    Templates,
    AiLab,
    Editor,
    Export,
    Transcribe,
    AudioConvert,
    Inbox,
    Profile,
    Auth,
    Legal,
    Subscription,
}

/** Estado operacional da tarefa do usuário. */
enum class MorphicEditingState {
    Browsing,
    Selecting,
    TimelineEditing,
    RealTimePlayback,
    Scrubbing,
    HeavyProcessing,
}

/** Tipo de mídia em foco na interface. */
enum class MorphicContentType {
    General,
    Video,
    Audio,
    Photo,
    Subtitles,
    AiGeneration,
}

/** Complexidade da operação em andamento (determina prioridade de recursos). */
enum class MorphicTaskComplexity {
    Low,
    Medium,
    High,
    Critical,
}

/** Estado contextual de entrada avaliado por regras determinísticas (sem IA/ML/NPU). */
@Immutable
data class MorphicContextState(
    val screen: MorphicScreenKind = MorphicScreenKind.Home,
    val selectedTool: String? = null,
    val editingState: MorphicEditingState = MorphicEditingState.Browsing,
    val contentType: MorphicContentType = MorphicContentType.General,
    val taskComplexity: MorphicTaskComplexity = MorphicTaskComplexity.Low,
    val window: MorphicWindowMetrics = MorphicWindowMetrics(360f, 800f),
    val isDarkTheme: Boolean = true,
    val highContrast: Boolean = false,
)

/** Decisão de adaptação determinística produzida pelo [MorphicContextEngine]. */
@Immutable
data class MorphicContextDecision(
    val workload: MorphicWorkload,
    val recommendedMaterial: MorphicMaterial,
    val barStyle: MorphicBarStyle,
    val compactChrome: Boolean,
    val protectColorAccuracy: Boolean,
)

/**
 * **Morphic Context Engine** — mecanismo determinístico de adaptação de interface.
 *
 * Não utiliza modelos de IA, ML ou NPU: todas as decisões derivam de regras puras e previsíveis
 * que preservam consistência espacial e protegem o pipeline multimídia de aplicativos como o FPedit.
 */
object MorphicContextEngine {

    fun evaluate(state: MorphicContextState): MorphicContextDecision {
        val isColorCriticalScreen =
            state.screen == MorphicScreenKind.Editor || state.screen == MorphicScreenKind.Export

        val workload = when {
            state.editingState == MorphicEditingState.HeavyProcessing -> MorphicWorkload.Intensive
            state.taskComplexity == MorphicTaskComplexity.Critical &&
                (state.screen == MorphicScreenKind.Export ||
                    state.screen == MorphicScreenKind.Transcribe ||
                    state.screen == MorphicScreenKind.AudioConvert ||
                    state.screen == MorphicScreenKind.AiLab) &&
                state.editingState != MorphicEditingState.Browsing -> MorphicWorkload.Intensive
            state.editingState == MorphicEditingState.RealTimePlayback ||
                state.editingState == MorphicEditingState.Scrubbing -> MorphicWorkload.Playback
            else -> MorphicWorkload.Idle
        }

        val recommendedMaterial = when {
            state.highContrast -> MorphicMaterials.Matte
            state.screen == MorphicScreenKind.Editor -> MorphicMaterials.Carbon
            state.screen == MorphicScreenKind.Export &&
                state.editingState == MorphicEditingState.HeavyProcessing -> MorphicMaterials.Matte
            state.contentType == MorphicContentType.AiGeneration -> MorphicMaterials.Adaptive
            state.editingState == MorphicEditingState.Selecting -> MorphicMaterials.Satin
            else -> MorphicMaterials.Adaptive
        }

        val barStyle = when {
            state.screen == MorphicScreenKind.Editor -> MorphicBarStyle.Docked
            state.screen == MorphicScreenKind.Export ||
                state.screen == MorphicScreenKind.Transcribe ||
                state.screen == MorphicScreenKind.AudioConvert -> MorphicBarStyle.Docked
            state.window.widthClass != MorphicWindowClass.Compact -> MorphicBarStyle.Floating
            else -> MorphicBarStyle.Auto
        }

        val compactChrome = state.window.compactHeight ||
            (state.screen == MorphicScreenKind.Editor && state.window.heightDp < 640f)

        return MorphicContextDecision(
            workload = workload,
            recommendedMaterial = recommendedMaterial,
            barStyle = barStyle,
            compactChrome = compactChrome,
            protectColorAccuracy = isColorCriticalScreen,
        )
    }

    val DefaultDecision = evaluate(MorphicContextState())
}

val LocalMorphicContext = compositionLocalOf { MorphicContextEngine.DefaultDecision }

/**
 * Avalia o contexto da tela atual, publica [LocalMorphicContext] para os componentes filhos
 * e informa automaticamente a carga multimídia correspondente ao governador de desempenho.
 */
@Composable
fun ProvideMorphicContext(
    screen: MorphicScreenKind,
    selectedTool: String? = null,
    editingState: MorphicEditingState = MorphicEditingState.Browsing,
    contentType: MorphicContentType = MorphicContentType.General,
    taskComplexity: MorphicTaskComplexity = MorphicTaskComplexity.Low,
    content: @Composable () -> Unit,
) {
    val window = LocalMorphicWindow.current
    val palette = LocalMorphicPalette.current
    val decision = remember(screen, selectedTool, editingState, contentType, taskComplexity, window, palette.isDark, palette.isHighContrast) {
        MorphicContextEngine.evaluate(
            MorphicContextState(
                screen = screen,
                selectedTool = selectedTool,
                editingState = editingState,
                contentType = contentType,
                taskComplexity = taskComplexity,
                window = window,
                isDarkTheme = palette.isDark,
                highContrast = palette.isHighContrast,
            ),
        )
    }

    MorphicWorkloadEffect(decision.workload)

    CompositionLocalProvider(
        LocalMorphicContext provides decision,
        content = content,
    )
}
