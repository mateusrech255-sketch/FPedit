package br.com.fpagency.fpedit.core.morphic.performance

import androidx.compose.runtime.Immutable
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicPerformanceTokens

/**
 * Níveis de qualidade visual do FP Morphic. Ordem crescente de custo (ordinal = custo).
 * "Morphic Auto" não é um nível: é um [MorphicQualityMode] que escolhe entre estes.
 */
enum class MorphicQuality(val displayName: String) {
    Essential("Morphic Essential"),
    Balanced("Morphic Balanced"),
    Advanced("Morphic Advanced"),
    Ultra("Morphic Ultra");

    val features: MorphicFeatures get() = MorphicFeatures.forQuality(this)

    fun cappedAt(cap: MorphicQuality): MorphicQuality = if (ordinal <= cap.ordinal) this else cap
}

/** Modo de seleção de qualidade: automático (governador) ou fixo (preferência do usuário). */
sealed interface MorphicQualityMode {
    data object Auto : MorphicQualityMode
    data class Fixed(val quality: MorphicQuality) : MorphicQualityMode
}

/** Recursos visuais habilitados por nível. Valores centralizados: nenhum componente decide isso sozinho. */
@Immutable
data class MorphicFeatures(
    val elevationShadow: Boolean,
    val shadowScale: Float,
    val microTexture: Boolean,
    val sheen: Boolean,
    val dynamicLight: Boolean,
    val runtimeShader: Boolean,
    val crest: Boolean,
    val indicatorStretch: Boolean,
    val motionIntensity: Float,
) {
    companion object {
        private val essential = MorphicFeatures(
            elevationShadow = false, shadowScale = 0f, microTexture = false, sheen = false,
            dynamicLight = false, runtimeShader = false, crest = false, indicatorStretch = false,
            motionIntensity = 0.35f,
        )
        private val balanced = MorphicFeatures(
            elevationShadow = true, shadowScale = 0.6f, microTexture = false, sheen = true,
            dynamicLight = true, runtimeShader = false, crest = true, indicatorStretch = false,
            motionIntensity = 0.75f,
        )
        private val advanced = MorphicFeatures(
            elevationShadow = true, shadowScale = 1f, microTexture = true, sheen = true,
            dynamicLight = true, runtimeShader = false, crest = true, indicatorStretch = true,
            motionIntensity = 1f,
        )
        private val ultra = advanced.copy(runtimeShader = true)

        fun forQuality(q: MorphicQuality): MorphicFeatures = when (q) {
            MorphicQuality.Essential -> essential
            MorphicQuality.Balanced -> balanced
            MorphicQuality.Advanced -> advanced
            MorphicQuality.Ultra -> ultra
        }
    }
}

/** Carga de trabalho do pipeline multimídia. A UI cede recursos para ele, nunca o contrário. */
enum class MorphicWorkload(val qualityCap: MorphicQuality) {
    /** Nenhuma carga relevante. */
    Idle(MorphicQuality.Ultra),
    /** Reprodução/scrubbing em tempo real: a UI não pode competir por GPU/CPU. */
    Playback(MorphicQuality.Balanced),
    /** Exportação, transcodificação, inferência de IA: UI no mínimo. */
    Intensive(MorphicQuality.Essential),
}

/** Capacidades estáticas do aparelho (sondadas uma única vez; sem benchmark). */
@Immutable
data class MorphicDeviceProfile(
    val sdkInt: Int,
    val memoryClassMb: Int,
    val cpuCores: Int,
    val isLowRamDevice: Boolean,
    val maxRefreshHz: Float,
) {
    val supportsAgsl: Boolean get() = sdkInt >= 33

    /** Teto determinístico de qualidade para este hardware. */
    fun baselineQuality(): MorphicQuality = when {
        isLowRamDevice || memoryClassMb < 192 || cpuCores <= 4 -> MorphicQuality.Essential
        memoryClassMb < 256 || cpuCores < 8 -> MorphicQuality.Balanced
        !supportsAgsl || memoryClassMb < 384 -> MorphicQuality.Advanced
        else -> MorphicQuality.Ultra
    }
}

/** Sinais dinâmicos observados em tempo de execução. */
@Immutable
data class MorphicRuntimeSignals(
    val thermalStatus: Int = 0,
    val powerSave: Boolean = false,
    val memoryCritical: Boolean = false,
    val workload: MorphicWorkload = MorphicWorkload.Idle,
    val jankRatio: Float = 0f,
    val sampledFrames: Int = 0,
)

@Immutable
data class MorphicGovernorConfig(
    val jankHigh: Float = MorphicPerformanceTokens.jankHighRatio,
    val jankLow: Float = MorphicPerformanceTokens.jankLowRatio,
    val minFrames: Int = MorphicPerformanceTokens.minSampledFrames,
    val penaltyDwellMs: Long = MorphicPerformanceTokens.penaltyDwellMs,
    val recoveryDwellMs: Long = MorphicPerformanceTokens.recoveryDwellMs,
    val upgradeDwellMs: Long = MorphicPerformanceTokens.upgradeDwellMs,
)

/**
 * Governador de qualidade (Morphic Auto). Lógica pura e determinística — sem Android, sem relógio próprio —
 * portanto totalmente testável em JVM.
 *
 * Regras:
 *  1. **Teto duro**: hardware ∩ térmico ∩ economia de bateria ∩ memória ∩ carga multimídia. Quedas por teto
 *     são aplicadas imediatamente (segurança e prioridade ao pipeline de mídia).
 *  2. **Penalidade suave** (apenas Auto): jank observado reduz 1 nível por vez, respeitando um tempo mínimo.
 *  3. **Histerese**: subidas só ocorrem de 1 em 1 nível e após [MorphicGovernorConfig.upgradeDwellMs] sem
 *     mudança — impede oscilação constante.
 */
class MorphicQualityGovernor(
    private val baseline: MorphicQuality,
    initial: MorphicQuality = baseline,
    private val config: MorphicGovernorConfig = MorphicGovernorConfig(),
) {
    var current: MorphicQuality = initial
        private set

    private var softPenalty = 0
    private var lastPenaltyChangeMs = Long.MIN_VALUE / 2
    private var lastChangeMs = Long.MIN_VALUE / 2

    fun hardCeiling(mode: MorphicQualityMode, s: MorphicRuntimeSignals): MorphicQuality {
        var ceiling = when (mode) {
            MorphicQualityMode.Auto -> baseline
            is MorphicQualityMode.Fixed -> mode.quality
        }
        ceiling = ceiling.cappedAt(thermalCap(s.thermalStatus))
        if (s.powerSave) ceiling = ceiling.cappedAt(MorphicQuality.Balanced)
        if (s.memoryCritical) ceiling = ceiling.cappedAt(MorphicQuality.Essential)
        ceiling = ceiling.cappedAt(s.workload.qualityCap)
        return ceiling
    }

    fun update(mode: MorphicQualityMode, signals: MorphicRuntimeSignals, nowMs: Long): MorphicQuality {
        val ceiling = hardCeiling(mode, signals)

        if (mode is MorphicQualityMode.Auto && signals.sampledFrames >= config.minFrames) {
            val since = nowMs - lastPenaltyChangeMs
            if (signals.jankRatio >= config.jankHigh &&
                since >= config.penaltyDwellMs &&
                ceiling.ordinal - softPenalty > 0
            ) {
                softPenalty++
                lastPenaltyChangeMs = nowMs
            } else if (signals.jankRatio <= config.jankLow && softPenalty > 0 && since >= config.recoveryDwellMs) {
                softPenalty--
                lastPenaltyChangeMs = nowMs
            }
        } else if (mode !is MorphicQualityMode.Auto) {
            softPenalty = 0
        }
        softPenalty = softPenalty.coerceAtMost(ceiling.ordinal)

        val target = MorphicQuality.entries[(ceiling.ordinal - softPenalty).coerceAtLeast(0)]
        if (target.ordinal < current.ordinal) {
            current = target
            lastChangeMs = nowMs
        } else if (target.ordinal > current.ordinal && nowMs - lastChangeMs >= config.upgradeDwellMs) {
            current = MorphicQuality.entries[current.ordinal + 1]
            lastChangeMs = nowMs
        }
        return current
    }

    companion object {
        /** Mapeia `PowerManager.THERMAL_STATUS_*` (0..6) para o teto de qualidade. */
        fun thermalCap(status: Int): MorphicQuality = when {
            status >= 3 -> MorphicQuality.Essential // SEVERE+
            status == 2 -> MorphicQuality.Balanced  // MODERATE
            status == 1 -> MorphicQuality.Advanced  // LIGHT
            else -> MorphicQuality.Ultra
        }
    }
}
