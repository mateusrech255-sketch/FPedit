package br.com.fpagency.fpedit.core.morphic.performance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf

/**
 * Registro de cargas de trabalho multimídia ativas. Telas que executam reprodução ou processamento pesado
 * declaram sua carga via [MorphicWorkloadEffect]; o governador reduz a complexidade visual da UI enquanto
 * a carga existir. Contagem de referências: várias telas/ações podem declarar ao mesmo tempo.
 */
@Stable
class MorphicWorkloadRegistry {
    private val counts = IntArray(MorphicWorkload.entries.size)

    /** Maior carga atualmente declarada. Leitura barata (sem alocação). */
    @Volatile
    var current: MorphicWorkload = MorphicWorkload.Idle
        private set

    @Synchronized
    fun acquire(workload: MorphicWorkload) {
        counts[workload.ordinal]++
        recompute()
    }

    @Synchronized
    fun release(workload: MorphicWorkload) {
        if (counts[workload.ordinal] > 0) counts[workload.ordinal]--
        recompute()
    }

    private fun recompute() {
        current = MorphicWorkload.entries.lastOrNull { counts[it.ordinal] > 0 } ?: MorphicWorkload.Idle
    }
}

val LocalMorphicWorkload = compositionLocalOf { MorphicWorkloadRegistry() }

/**
 * Declara que, enquanto este composable estiver na composição, existe uma carga [workload] ativa.
 * Use `Playback` para reprodução/scrubbing e `Intensive` para exportação/IA.
 */
@Composable
fun MorphicWorkloadEffect(workload: MorphicWorkload) {
    if (workload == MorphicWorkload.Idle) return
    val registry = LocalMorphicWorkload.current
    DisposableEffect(registry, workload) {
        registry.acquire(workload)
        onDispose { registry.release(workload) }
    }
}
