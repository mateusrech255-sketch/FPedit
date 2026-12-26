package br.com.fpagency.fpedit.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.abs

/**
 * Curvas de velocidade (Gráficos/Easing) entre quadros-chave, estilo CapCut.
 * Aplicada no segmento que sai de um quadro-chave até o próximo.
 */
@Serializable
enum class KeyframeEasing(val id: String, val label: String) {
    LINEAR("linear", "Linear"),
    EASE_IN("ease_in", "Acelerar"),
    EASE_OUT("ease_out", "Desacelerar"),
    EASE_IN_OUT("ease_in_out", "Suave"),
    EASE_OUT_BACK("ease_out_back", "Elástico"),
    BOUNCE_OUT("bounce_out", "Quique");

    companion object {
        fun fromId(id: String?): KeyframeEasing =
            entries.firstOrNull { it.id == id } ?: LINEAR
    }
}

/**
 * Quadro-chave (Keyframe) associado a um instante relativo ao início do clipe.
 */
@Serializable
data class ClipKeyframe(
    val id: String = UUID.randomUUID().toString(),
    /** Tempo em microssegundos relativo ao início do clipe (0..clip.durationUs). */
    val timeOffsetUs: Long,
    val scale: Float = 1.0f,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.5f,
    val rotation: Float = 0.0f,
    val opacity: Float = 1.0f,
    val easing: KeyframeEasing = KeyframeEasing.LINEAR
)

/**
 * Estado visual interpolado de um clipe em um instante específico.
 */
data class KeyframeTransform(
    val scale: Float,
    val positionX: Float,
    val positionY: Float,
    val rotation: Float,
    val opacity: Float
)

val Clip.supportsKeyframes: Boolean
    get() = this is VideoClip || this is OverlayClip || this is TextOverlay

val Clip.clipKeyframes: List<ClipKeyframe>
    get() = when (this) {
        is VideoClip -> keyframes
        is OverlayClip -> keyframes
        is TextOverlay -> keyframes
        else -> emptyList()
    }

object KeyframeInterpolator {

    /** Tolerância (65ms) para considerar a agulha posicionada sobre um quadro-chave existente. */
    const val KEYFRAME_MATCH_TOLERANCE_US: Long = 65_000L

    fun applyEasing(rawT: Float, easing: KeyframeEasing): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (easing) {
            KeyframeEasing.LINEAR -> t
            KeyframeEasing.EASE_IN -> t * t * t
            KeyframeEasing.EASE_OUT -> {
                val inv = 1f - t
                1f - inv * inv * inv
            }
            KeyframeEasing.EASE_IN_OUT -> {
                if (t < 0.5f) {
                    4f * t * t * t
                } else {
                    val f = -2f * t + 2f
                    1f - (f * f * f) / 2f
                }
            }
            KeyframeEasing.EASE_OUT_BACK -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                val tm1 = t - 1f
                1f + c3 * tm1 * tm1 * tm1 + c1 * tm1 * tm1
            }
            KeyframeEasing.BOUNCE_OUT -> {
                val n1 = 7.5625f
                val d1 = 2.75f
                when {
                    t < 1f / d1 -> n1 * t * t
                    t < 2f / d1 -> {
                        val x = t - 1.5f / d1
                        n1 * x * x + 0.75f
                    }
                    t < 2.5f / d1 -> {
                        val x = t - 2.25f / d1
                        n1 * x * x + 0.9375f
                    }
                    else -> {
                        val x = t - 2.625f / d1
                        n1 * x * x + 0.984375f
                    }
                }
            }
        }
    }

    fun evaluate(
        keyframes: List<ClipKeyframe>,
        localTimeUs: Long,
        fallback: KeyframeTransform
    ): KeyframeTransform {
        if (keyframes.isEmpty()) return fallback
        val sorted = if (isSortedByTime(keyframes)) keyframes else keyframes.sortedBy { it.timeOffsetUs }
        if (sorted.size == 1 || localTimeUs <= sorted.first().timeOffsetUs) {
            return sorted.first().toTransform()
        }
        val last = sorted.last()
        if (localTimeUs >= last.timeOffsetUs) {
            return last.toTransform()
        }

        var prev = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (localTimeUs <= next.timeOffsetUs) {
                val span = (next.timeOffsetUs - prev.timeOffsetUs).coerceAtLeast(1L)
                val rawT = (localTimeUs - prev.timeOffsetUs).toFloat() / span.toFloat()
                val easedT = applyEasing(rawT, prev.easing)
                return KeyframeTransform(
                    scale = lerp(prev.scale, next.scale, easedT).coerceAtLeast(0.05f),
                    positionX = lerp(prev.positionX, next.positionX, easedT),
                    positionY = lerp(prev.positionY, next.positionY, easedT),
                    rotation = lerp(prev.rotation, next.rotation, easedT),
                    opacity = lerp(prev.opacity, next.opacity, easedT).coerceIn(0f, 1f)
                )
            }
            prev = next
        }
        return last.toTransform()
    }

    fun baseTransformOf(clip: Clip): KeyframeTransform? = when (clip) {
        is VideoClip -> KeyframeTransform(
            scale = clip.canvasScale,
            positionX = clip.canvasOffsetX,
            positionY = clip.canvasOffsetY,
            rotation = clip.canvasRotation,
            opacity = clip.opacity
        )
        is OverlayClip -> KeyframeTransform(
            scale = clip.scale,
            positionX = clip.positionX,
            positionY = clip.positionY,
            rotation = clip.rotation,
            opacity = clip.opacity
        )
        is TextOverlay -> KeyframeTransform(
            scale = clip.scale,
            positionX = clip.positionX,
            positionY = clip.positionY,
            rotation = clip.rotation,
            opacity = clip.opacity
        )
        else -> null
    }

    fun evaluateVideoClip(clip: VideoClip, timelinePositionUs: Long): KeyframeTransform {
        val localTimeUs = (timelinePositionUs - clip.startPositionUs).coerceIn(0L, clip.durationUs.coerceAtLeast(0L))
        return evaluateVideoClipLocal(clip, localTimeUs)
    }

    fun evaluateVideoClipLocal(clip: VideoClip, localTimeUs: Long): KeyframeTransform {
        val fallback = KeyframeTransform(
            scale = clip.canvasScale,
            positionX = clip.canvasOffsetX,
            positionY = clip.canvasOffsetY,
            rotation = clip.canvasRotation,
            opacity = clip.opacity
        )
        return evaluate(clip.keyframes, localTimeUs, fallback)
    }

    fun evaluateOverlayClip(clip: OverlayClip, timelinePositionUs: Long): KeyframeTransform {
        val localTimeUs = (timelinePositionUs - clip.startPositionUs).coerceIn(0L, clip.durationUs.coerceAtLeast(0L))
        val fallback = KeyframeTransform(
            scale = clip.scale,
            positionX = clip.positionX,
            positionY = clip.positionY,
            rotation = clip.rotation,
            opacity = clip.opacity
        )
        return evaluate(clip.keyframes, localTimeUs, fallback)
    }

    fun evaluateTextOverlay(clip: TextOverlay, timelinePositionUs: Long): KeyframeTransform {
        val localTimeUs = (timelinePositionUs - clip.startPositionUs).coerceIn(0L, clip.durationUs.coerceAtLeast(0L))
        val fallback = KeyframeTransform(
            scale = clip.scale,
            positionX = clip.positionX,
            positionY = clip.positionY,
            rotation = clip.rotation,
            opacity = clip.opacity
        )
        return evaluate(clip.keyframes, localTimeUs, fallback)
    }

    fun evaluateClip(clip: Clip, timelinePositionUs: Long): KeyframeTransform? = when (clip) {
        is VideoClip -> evaluateVideoClip(clip, timelinePositionUs)
        is OverlayClip -> evaluateOverlayClip(clip, timelinePositionUs)
        is TextOverlay -> evaluateTextOverlay(clip, timelinePositionUs)
        else -> null
    }

    fun findKeyframeNear(
        keyframes: List<ClipKeyframe>,
        localTimeUs: Long,
        toleranceUs: Long = KEYFRAME_MATCH_TOLERANCE_US
    ): ClipKeyframe? {
        return keyframes
            .filter { abs(it.timeOffsetUs - localTimeUs) <= toleranceUs }
            .minByOrNull { abs(it.timeOffsetUs - localTimeUs) }
    }

    fun findPreviousKeyframe(
        clip: Clip,
        timelinePositionUs: Long,
        toleranceUs: Long = KEYFRAME_MATCH_TOLERANCE_US
    ): ClipKeyframe? {
        val localTimeUs = timelinePositionUs - clip.startPositionUs
        return clip.clipKeyframes
            .filter { it.timeOffsetUs < localTimeUs - toleranceUs }
            .maxByOrNull { it.timeOffsetUs }
    }

    fun findNextKeyframe(
        clip: Clip,
        timelinePositionUs: Long,
        toleranceUs: Long = KEYFRAME_MATCH_TOLERANCE_US
    ): ClipKeyframe? {
        val localTimeUs = timelinePositionUs - clip.startPositionUs
        return clip.clipKeyframes
            .filter { it.timeOffsetUs > localTimeUs + toleranceUs }
            .minByOrNull { it.timeOffsetUs }
    }

    /**
     * Encontra o quadro-chave cujo segmento de easing está ativo na posição atual
     * (ou seja, o quadro-chave imediatamente anterior ou igual à agulha que possui um sucessor).
     */
    fun findActiveSegmentSourceKeyframe(
        keyframes: List<ClipKeyframe>,
        localTimeUs: Long,
        toleranceUs: Long = KEYFRAME_MATCH_TOLERANCE_US
    ): ClipKeyframe? {
        val sorted = keyframes.sortedBy { it.timeOffsetUs }
        if (sorted.size < 2) return null
        val near = findKeyframeNear(sorted, localTimeUs, toleranceUs)
        if (near != null) {
            val idx = sorted.indexOfFirst { it.id == near.id }
            return if (idx in 0 until sorted.lastIndex) sorted[idx] else sorted[sorted.lastIndex - 1]
        }
        val prevIdx = sorted.indexOfLast { it.timeOffsetUs < localTimeUs }
        return when {
            prevIdx in 0 until sorted.lastIndex -> sorted[prevIdx]
            prevIdx < 0 -> sorted.first()
            else -> sorted[sorted.lastIndex - 1]
        }
    }

    fun upsertKeyframe(
        keyframes: List<ClipKeyframe>,
        localTimeUs: Long,
        transform: KeyframeTransform,
        easing: KeyframeEasing? = null,
        toleranceUs: Long = KEYFRAME_MATCH_TOLERANCE_US
    ): List<ClipKeyframe> {
        val existing = findKeyframeNear(keyframes, localTimeUs, toleranceUs)
        val updated = if (existing != null) {
            keyframes.map { kf ->
                if (kf.id == existing.id) {
                    kf.copy(
                        scale = transform.scale,
                        positionX = transform.positionX,
                        positionY = transform.positionY,
                        rotation = transform.rotation,
                        opacity = transform.opacity,
                        easing = easing ?: kf.easing
                    )
                } else {
                    kf
                }
            }
        } else {
            keyframes + ClipKeyframe(
                timeOffsetUs = localTimeUs.coerceAtLeast(0L),
                scale = transform.scale,
                positionX = transform.positionX,
                positionY = transform.positionY,
                rotation = transform.rotation,
                opacity = transform.opacity,
                easing = easing ?: KeyframeEasing.LINEAR
            )
        }
        return updated.sortedBy { it.timeOffsetUs }
    }

    fun splitKeyframes(
        keyframes: List<ClipKeyframe>,
        splitOffsetUs: Long,
        fallback: KeyframeTransform
    ): Pair<List<ClipKeyframe>, List<ClipKeyframe>> {
        if (keyframes.isEmpty()) return emptyList<ClipKeyframe>() to emptyList()
        val sorted = keyframes.sortedBy { it.timeOffsetUs }
        val leftBase = sorted.filter { it.timeOffsetUs < splitOffsetUs }
        val rightBase = sorted.filter { it.timeOffsetUs >= splitOffsetUs }
            .map { it.copy(id = UUID.randomUUID().toString(), timeOffsetUs = (it.timeOffsetUs - splitOffsetUs).coerceAtLeast(0L)) }

        val crossesSplit = sorted.any { it.timeOffsetUs < splitOffsetUs } && sorted.any { it.timeOffsetUs > splitOffsetUs }
        val splitTransform = evaluate(sorted, splitOffsetUs, fallback)

        val leftResult = if (crossesSplit && leftBase.none { abs(it.timeOffsetUs - splitOffsetUs) <= 1_000L }) {
            leftBase + ClipKeyframe(
                timeOffsetUs = splitOffsetUs,
                scale = splitTransform.scale,
                positionX = splitTransform.positionX,
                positionY = splitTransform.positionY,
                rotation = splitTransform.rotation,
                opacity = splitTransform.opacity
            )
        } else {
            leftBase
        }

        val rightResult = if (crossesSplit && rightBase.none { it.timeOffsetUs <= 1_000L }) {
            val prevEasing = sorted.lastOrNull { it.timeOffsetUs < splitOffsetUs }?.easing ?: KeyframeEasing.LINEAR
            listOf(
                ClipKeyframe(
                    timeOffsetUs = 0L,
                    scale = splitTransform.scale,
                    positionX = splitTransform.positionX,
                    positionY = splitTransform.positionY,
                    rotation = splitTransform.rotation,
                    opacity = splitTransform.opacity,
                    easing = prevEasing
                )
            ) + rightBase
        } else {
            rightBase
        }

        return leftResult.sortedBy { it.timeOffsetUs } to rightResult.sortedBy { it.timeOffsetUs }
    }

    fun trimKeyframes(
        keyframes: List<ClipKeyframe>,
        deltaStartUs: Long,
        newDurationUs: Long
    ): List<ClipKeyframe> {
        if (keyframes.isEmpty()) return emptyList()
        return keyframes
            .mapNotNull { kf ->
                val shifted = kf.timeOffsetUs - deltaStartUs
                if (shifted in 0L..newDurationUs) kf.copy(timeOffsetUs = shifted) else null
            }
            .sortedBy { it.timeOffsetUs }
    }

    private fun ClipKeyframe.toTransform(): KeyframeTransform = KeyframeTransform(
        scale = scale,
        positionX = positionX,
        positionY = positionY,
        rotation = rotation,
        opacity = opacity
    )

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction

    private fun isSortedByTime(keyframes: List<ClipKeyframe>): Boolean {
        for (i in 1 until keyframes.size) {
            if (keyframes[i].timeOffsetUs < keyframes[i - 1].timeOffsetUs) return false
        }
        return true
    }
}
