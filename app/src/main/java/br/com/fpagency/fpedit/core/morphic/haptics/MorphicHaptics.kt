package br.com.fpagency.fpedit.core.morphic.haptics

import androidx.compose.runtime.Immutable
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicInteractionTokens

/** Eventos táteis semânticos do FP Morphic. Mapeados para os tipos nativos do sistema. */
enum class MorphicHapticEvent {
    /** Troca de seleção (aba, chip, item). */
    Selection,
    /** Alternância ligar/desligar. */
    ToggleOn,
    ToggleOff,
    /** Ação concluída com sucesso. */
    Confirm,
    /** Ação recusada / erro. */
    Error,
    /** Limite alcançado (fim de faixa, arrasto máximo). */
    Limit,
    /** Passo discreto durante um gesto contínuo (cruzar um item). */
    GestureTick,
    /** Pressão longa reconhecida. */
    LongPress,
}

/**
 * Limitador de frequência puro e testável: impede rajadas de vibração.
 * [nowMs] é injetado para permitir testes determinísticos.
 */
class MorphicHapticGate(private val minIntervalMs: Long = MorphicInteractionTokens.hapticMinIntervalMs) {
    private var lastMs = Long.MIN_VALUE / 2

    fun allow(nowMs: Long): Boolean {
        if (nowMs - lastMs < minIntervalMs) return false
        lastMs = nowMs
        return true
    }
}

/**
 * Fachada háptica do FP Morphic. Usa o [HapticFeedback] do Compose (que delega ao `View.performHapticFeedback`
 * e portanto **respeita** a configuração "feedback ao toque" do sistema). Háptico é opcional ([enabled]) e
 * limitado em frequência. Não assume sensor de pressão.
 */
@Immutable
class MorphicHaptics(
    private val delegate: HapticFeedback?,
    val enabled: Boolean,
    private val gate: MorphicHapticGate = MorphicHapticGate(),
    private val clock: () -> Long = { android.os.SystemClock.uptimeMillis() },
) {
    fun perform(event: MorphicHapticEvent) {
        if (!enabled) return
        val d = delegate ?: return
        if (!gate.allow(clock())) return
        d.performHapticFeedback(typeFor(event))
    }

    companion object {
        val Disabled = MorphicHaptics(delegate = null, enabled = false)

        internal fun typeFor(event: MorphicHapticEvent): HapticFeedbackType = when (event) {
            MorphicHapticEvent.Selection -> HapticFeedbackType.SegmentTick
            MorphicHapticEvent.ToggleOn -> HapticFeedbackType.ToggleOn
            MorphicHapticEvent.ToggleOff -> HapticFeedbackType.ToggleOff
            MorphicHapticEvent.Confirm -> HapticFeedbackType.Confirm
            MorphicHapticEvent.Error -> HapticFeedbackType.Reject
            MorphicHapticEvent.Limit -> HapticFeedbackType.GestureThresholdActivate
            MorphicHapticEvent.GestureTick -> HapticFeedbackType.SegmentFrequentTick
            MorphicHapticEvent.LongPress -> HapticFeedbackType.LongPress
        }
    }
}
