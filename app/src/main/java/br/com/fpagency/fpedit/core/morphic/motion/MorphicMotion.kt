package br.com.fpagency.fpedit.core.morphic.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicMotionTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPhysicsTokens
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicSpringToken

/**
 * Política de movimento resolvida. Centraliza redução de movimento (preferência do app OU escala de
 * animações do Android = 0) e a intensidade por nível de qualidade.
 *
 * - [reducedMotion] = true → nenhum overshoot/estiramento; transições viram fades curtos ou `snap`.
 * - [intensity] ∈ [0,1] → 1 mantém a elasticidade do token; 0 torna a mola criticamente amortecida.
 */
@Immutable
class MorphicMotionPolicy(
    val reducedMotion: Boolean,
    val animatorScale: Float,
    val intensity: Float,
) {
    /** Animação instantânea (escala do sistema = 0): não animar. */
    val isInstant: Boolean get() = animatorScale <= 0f

    fun <T> springSpec(token: MorphicSpringToken): FiniteAnimationSpec<T> = when {
        isInstant -> snap()
        reducedMotion -> tween(MorphicMotionTokens.durationInstant, easing = MorphicMotionTokens.easeOut)
        else -> spring(
            dampingRatio = dampingFor(token),
            stiffness = token.stiffness,
        )
    }

    fun <T> tweenSpec(durationMs: Int = MorphicMotionTokens.durationStandard): FiniteAnimationSpec<T> = when {
        isInstant -> snap()
        else -> tween(
            durationMillis = scaled(durationMs).coerceAtMost(MorphicMotionTokens.durationMax),
            easing = MorphicMotionTokens.easeInOut,
        )
    }

    /** Razão de amortecimento efetiva: interpola do crítico (1.0) ao do token conforme [intensity]. */
    fun dampingFor(token: MorphicSpringToken): Float =
        (1f - (1f - token.dampingRatio) * intensity.coerceIn(0f, 1f)).coerceIn(0.2f, 1f)

    fun scaled(durationMs: Int): Int = (durationMs * animatorScale.coerceIn(0.25f, 2f)).toInt()

    val press: FiniteAnimationSpec<Float> get() = springSpec(MorphicPhysicsTokens.press)
    val release: FiniteAnimationSpec<Float> get() = springSpec(MorphicPhysicsTokens.release)
    val settle: FiniteAnimationSpec<Float> get() = springSpec(MorphicPhysicsTokens.settle)
    val morph: FiniteAnimationSpec<Float> get() = springSpec(MorphicPhysicsTokens.morph)
    val gentle: FiniteAnimationSpec<Float> get() = springSpec(MorphicPhysicsTokens.gentle)

    companion object {
        val Default = MorphicMotionPolicy(reducedMotion = false, animatorScale = 1f, intensity = 1f)
    }
}

/** Lê a escala de animações do sistema e observa mudanças (sem polling). */
@Composable
fun rememberSystemAnimatorScale(): Float {
    val context = LocalContext.current
    var scale by remember(context) { mutableFloatStateOf(readAnimatorScale(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scale = readAnimatorScale(context)
            }
        }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        runCatching { context.contentResolver.registerContentObserver(uri, false, observer) }
        onDispose { runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }
    return scale
}

private fun readAnimatorScale(context: Context): Float = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}.getOrDefault(1f)
