package br.com.fpagency.fpedit.core.morphic.gestures

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import br.com.fpagency.fpedit.core.morphic.haptics.MorphicHapticEvent
import br.com.fpagency.fpedit.core.morphic.theme.LocalMorphicHaptics
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicInteractionTokens
import kotlin.math.abs

/** Direção de arrasto reconhecida pelo rastreador de gestos Morphic. */
enum class MorphicSwipeDirection { None, Positive, Negative }

/**
 * Rastreador puro e testável de limiar de arrasto com histerese.
 * Dispara o cruzamento uma única vez por ciclo de gesto, evitando múltiplos hápticos/callbacks.
 */
class MorphicDragThresholdTracker(
    private val thresholdPx: Float,
    private val resetHysteresisFactor: Float = 0.5f,
) {
    var accumulatedPx: Float = 0f
        private set

    var firedDirection: MorphicSwipeDirection = MorphicSwipeDirection.None
        private set

    /**
     * Atualiza o deslocamento acumulado. Retorna uma direção diferente de [MorphicSwipeDirection.None]
     * exatamente no instante em que o limiar é cruzado.
     */
    fun onDelta(deltaPx: Float): MorphicSwipeDirection {
        accumulatedPx += deltaPx
        val safeThreshold = thresholdPx.coerceAtLeast(1f)
        val resetZone = safeThreshold * resetHysteresisFactor.coerceIn(0.1f, 0.9f)

        if (firedDirection != MorphicSwipeDirection.None && abs(accumulatedPx) < resetZone) {
            firedDirection = MorphicSwipeDirection.None
        }

        if (firedDirection == MorphicSwipeDirection.None) {
            when {
                accumulatedPx >= safeThreshold -> {
                    firedDirection = MorphicSwipeDirection.Positive
                    return MorphicSwipeDirection.Positive
                }
                accumulatedPx <= -safeThreshold -> {
                    firedDirection = MorphicSwipeDirection.Negative
                    return MorphicSwipeDirection.Negative
                }
            }
        }
        return MorphicSwipeDirection.None
    }

    fun reset() {
        accumulatedPx = 0f
        firedDirection = MorphicSwipeDirection.None
    }
}

/**
 * Reconhecedor de gesto direcional (horizontal ou vertical) com feedback háptico de limite opcional.
 */
@Composable
fun Modifier.morphicDirectionalSwipe(
    vertical: Boolean,
    threshold: Dp = MorphicInteractionTokens.gestureThreshold,
    enabled: Boolean = true,
    onProgress: (Float) -> Unit = {},
    onSwipePositive: () -> Unit = {},
    onSwipeNegative: () -> Unit = {},
): Modifier {
    if (!enabled) return this
    val haptics = LocalMorphicHaptics.current
    return this.pointerInput(vertical, threshold, haptics) {
        val thresholdPx = threshold.toPx().coerceAtLeast(1f)
        val tracker = MorphicDragThresholdTracker(thresholdPx)
        val handleDelta: (Float) -> Unit = { delta ->
            val crossed = tracker.onDelta(delta)
            onProgress((tracker.accumulatedPx / thresholdPx).coerceIn(-1f, 1f))
            when (crossed) {
                MorphicSwipeDirection.Positive -> {
                    haptics.perform(MorphicHapticEvent.Limit)
                    onSwipePositive()
                }
                MorphicSwipeDirection.Negative -> {
                    haptics.perform(MorphicHapticEvent.Limit)
                    onSwipeNegative()
                }
                MorphicSwipeDirection.None -> Unit
            }
        }
        val finish = {
            tracker.reset()
            onProgress(0f)
        }
        if (vertical) {
            detectVerticalDragGestures(
                onDragStart = { tracker.reset() },
                onDragEnd = { finish() },
                onDragCancel = { finish() },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    handleDelta(dragAmount)
                },
            )
        } else {
            detectHorizontalDragGestures(
                onDragStart = { tracker.reset() },
                onDragEnd = { finish() },
                onDragCancel = { finish() },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    handleDelta(dragAmount)
                },
            )
        }
    }
}
