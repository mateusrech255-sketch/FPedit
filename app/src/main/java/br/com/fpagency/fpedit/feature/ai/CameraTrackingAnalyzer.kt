package br.com.fpagency.fpedit.feature.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.domain.model.CameraTrackingConfig
import br.com.fpagency.fpedit.domain.model.CameraTrackingTargetType
import br.com.fpagency.fpedit.domain.model.ClipKeyframe
import br.com.fpagency.fpedit.domain.model.KeyframeEasing
import br.com.fpagency.fpedit.domain.model.VideoClip
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class CameraTrackingResult(
    val keyframes: List<ClipKeyframe>,
    val trackedPointsCount: Int,
    val detectedTargetSummary: String
)

/**
 * Analisador de Rastreio da Câmera estilo CapCut.
 * Segue o rosto (ML Kit), um ponto/objeto selecionado pelo usuário (rastreamento por patch SAD),
 * ou o sujeito principal automático, gerando quadros-chave suaves para manter o alvo centralizado.
 */
@Singleton
class CameraTrackingAnalyzer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) {

    suspend fun trackSubject(
        clip: VideoClip,
        config: CameraTrackingConfig,
        targetAspectRatio: Float,
        onProgress: (Float) -> Unit = {}
    ): CameraTrackingResult = withContext(Dispatchers.IO) {
        if (clip.isImage) {
            val (ox, oy) = MlKitSmartReframeAnalyzer.computeReframeCanvasOffset(
                subjectX = config.anchorX,
                subjectY = config.anchorY,
                scale = config.zoomStrength,
                sourceAspectRatio = resolveSourceAspect(clip, targetAspectRatio),
                targetAspectRatio = targetAspectRatio
            )
            return@withContext CameraTrackingResult(
                keyframes = listOf(
                    ClipKeyframe(
                        timeOffsetUs = 0L,
                        scale = config.zoomStrength,
                        positionX = ox,
                        positionY = oy,
                        rotation = 0f,
                        opacity = clip.opacity,
                        easing = KeyframeEasing.EASE_IN_OUT
                    )
                ),
                trackedPointsCount = 1,
                detectedTargetSummary = "Ponto fixado na imagem"
            )
        }

        val spanUs = (clip.sourceEndUs - clip.sourceStartUs).coerceAtLeast(250_000L)
        val sampleCount = ((spanUs / 220_000L).toInt()).coerceIn(6, 28)
        val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
        val sourceAspect = resolveSourceAspect(clip, targetAspectRatio)

        val detector = if (config.targetType != CameraTrackingTargetType.POINT) {
            runCatching {
                FaceDetection.getClient(
                    FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                        .setMinFaceSize(0.08f)
                        .build()
                )
            }.getOrNull()
        } else {
            null
        }

        val retriever = MediaMetadataRetriever()
        val rawTargets = ArrayList<Pair<Long, Pair<Float, Float>>>(sampleCount)
        var faceHits = 0
        var templatePatch: ByteArray? = null
        var curAnchorX = config.anchorX.coerceIn(0.08f, 0.92f)
        var curAnchorY = config.anchorY.coerceIn(0.08f, 0.92f)

        try {
            val uri = parseUri(clip.sourceUri)
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(clip.sourceUri)
            }

            for (i in 0 until sampleCount) {
                currentCoroutineContext().ensureActive()
                val frac = if (sampleCount == 1) 0f else i.toFloat() / (sampleCount - 1).toFloat()
                val sourceUs = clip.sourceStartUs + (spanUs * frac).toLong()
                val localTimeUs = (((sourceUs - clip.sourceStartUs) / speed).toLong()).coerceAtLeast(0L)
                val frame = retriever.getFrameAtTime(sourceUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(sourceUs, MediaMetadataRetriever.OPTION_CLOSEST)

                if (frame != null) {
                    try {
                        val pos: Pair<Float, Float>? = when (config.targetType) {
                            CameraTrackingTargetType.FACE -> {
                                val face = detector?.let { detectPrimaryFaceCenter(it, frame) }
                                if (face != null) {
                                    faceHits++
                                    face
                                } else {
                                    null
                                }
                            }
                            CameraTrackingTargetType.POINT -> {
                                val luma = toLumaGrid(frame, TRACK_W, TRACK_H)
                                val patch = templatePatch
                                if (patch == null) {
                                    templatePatch = extractPatch(luma, TRACK_W, TRACK_H, curAnchorX, curAnchorY)
                                    curAnchorX to curAnchorY
                                } else {
                                    val found = trackPatch(luma, TRACK_W, TRACK_H, patch, curAnchorX, curAnchorY)
                                    curAnchorX = found.first
                                    curAnchorY = found.second
                                    found
                                }
                            }
                            CameraTrackingTargetType.AUTO -> {
                                val face = detector?.let { detectPrimaryFaceCenter(it, frame) }
                                if (face != null) {
                                    faceHits++
                                    face
                                } else {
                                    computeSaliencyCenter(frame)
                                }
                            }
                        }

                        if (pos != null) {
                            curAnchorX = pos.first
                            curAnchorY = pos.second
                            rawTargets.add(localTimeUs to pos)
                        } else if (rawTargets.isNotEmpty()) {
                            rawTargets.add(localTimeUs to rawTargets.last().second)
                        }
                    } finally {
                        if (!frame.isRecycled) frame.recycle()
                    }
                }
                onProgress(0.08f + 0.85f * ((i + 1).toFloat() / sampleCount.toFloat()))
            }
        } catch (_: Exception) {
            // Fallback seguro caso o vídeo não possa ser decodificado
        } finally {
            runCatching { detector?.close() }
            runCatching { retriever.release() }
        }

        val smoothed = buildKeyframesFromObservations(
            observations = rawTargets.ifEmpty {
                listOf(0L to (config.anchorX to config.anchorY))
            },
            zoomStrength = config.zoomStrength,
            smoothing = config.smoothing,
            opacity = clip.opacity,
            sourceAspectRatio = sourceAspect,
            targetAspectRatio = targetAspectRatio
        )

        val summary = when {
            config.targetType == CameraTrackingTargetType.POINT -> "Rastreio de ponto (${smoothed.size} pontos)"
            faceHits > 0 -> "Rosto rastreado ($faceHits quadros)"
            else -> "Sujeito automático (${smoothed.size} quadros)"
        }
        onProgress(1.0f)
        CameraTrackingResult(
            keyframes = smoothed,
            trackedPointsCount = smoothed.size,
            detectedTargetSummary = summary
        )
    }

    private suspend fun detectPrimaryFaceCenter(
        detector: com.google.mlkit.vision.face.FaceDetector,
        bitmap: Bitmap
    ): Pair<Float, Float>? {
        val image = InputImage.fromBitmap(bitmap, 0)
        val faces = withTimeoutOrNull(1200L) {
            runCatching { detector.process(image).await() }.getOrNull()
        } ?: return null
        val primary = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } ?: return null
        val box = primary.boundingBox
        val cx = (box.exactCenterX() / bitmap.width.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
        val cy = (box.exactCenterY() / bitmap.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
        return cx to cy
    }

    private fun computeSaliencyCenter(bitmap: Bitmap): Pair<Float, Float> {
        val w = 48
        val h = 48
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap) scaled.recycle()

        var meanLuma = 0.0
        val lumas = DoubleArray(pixels.size)
        for (i in pixels.indices) {
            val c = pixels[i]
            val l = (0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)) / 255.0
            lumas[i] = l
            meanLuma += l
        }
        meanLuma /= pixels.size.coerceAtLeast(1)

        var wSum = 0.0
        var wx = 0.0
        var wy = 0.0
        for (y in 2 until h - 2) {
            for (x in 2 until w - 2) {
                val nx = x.toDouble() / w
                val ny = y.toDouble() / h
                val diff = abs(lumas[y * w + x] - meanLuma)
                val centerBias = 1.0 - 0.35 * (abs(nx - 0.5) + abs(ny - 0.5))
                val weight = diff * centerBias
                wSum += weight
                wx += nx * weight
                wy += ny * weight
            }
        }
        return if (wSum > 0.01) {
            (wx / wSum).toFloat().coerceIn(0.15f, 0.85f) to (wy / wSum).toFloat().coerceIn(0.15f, 0.85f)
        } else {
            0.5f to 0.5f
        }
    }

    private fun toLumaGrid(bitmap: Bitmap, targetW: Int, targetH: Int): ByteArray {
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        if (scaled !== bitmap) scaled.recycle()
        val out = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val c = pixels[i]
            out[i] = ((((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8).toByte()
        }
        return out
    }

    private fun extractPatch(luma: ByteArray, w: Int, h: Int, normX: Float, normY: Float): ByteArray {
        val cx = (normX * w).toInt().coerceIn(PATCH_HALF, w - 1 - PATCH_HALF)
        val cy = (normY * h).toInt().coerceIn(PATCH_HALF, h - 1 - PATCH_HALF)
        val patch = ByteArray(PATCH_SIDE * PATCH_SIDE)
        var idx = 0
        for (dy in -PATCH_HALF..PATCH_HALF) {
            val row = (cy + dy) * w
            for (dx in -PATCH_HALF..PATCH_HALF) {
                patch[idx++] = luma[row + cx + dx]
            }
        }
        return patch
    }

    private fun trackPatch(
        luma: ByteArray,
        w: Int,
        h: Int,
        patch: ByteArray,
        prevNormX: Float,
        prevNormY: Float
    ): Pair<Float, Float> {
        val prevCx = (prevNormX * w).toInt().coerceIn(PATCH_HALF, w - 1 - PATCH_HALF)
        val prevCy = (prevNormY * h).toInt().coerceIn(PATCH_HALF, h - 1 - PATCH_HALF)
        val searchR = 14
        var bestX = prevCx
        var bestY = prevCy
        var bestSad = Long.MAX_VALUE

        val minX = (prevCx - searchR).coerceAtLeast(PATCH_HALF)
        val maxX = (prevCx + searchR).coerceAtMost(w - 1 - PATCH_HALF)
        val minY = (prevCy - searchR).coerceAtLeast(PATCH_HALF)
        val maxY = (prevCy + searchR).coerceAtMost(h - 1 - PATCH_HALF)

        for (cy in minY..maxY) {
            for (cx in minX..maxX) {
                var sad = 0L
                var pIdx = 0
                for (dy in -PATCH_HALF..PATCH_HALF) {
                    val row = (cy + dy) * w
                    for (dx in -PATCH_HALF..PATCH_HALF) {
                        val a = luma[row + cx + dx].toInt() and 0xFF
                        val b = patch[pIdx++].toInt() and 0xFF
                        sad += abs(a - b)
                    }
                }
                if (sad < bestSad) {
                    bestSad = sad
                    bestX = cx
                    bestY = cy
                }
            }
        }
        return (bestX.toFloat() / w.toFloat()).coerceIn(0.08f, 0.92f) to
            (bestY.toFloat() / h.toFloat()).coerceIn(0.08f, 0.92f)
    }

    private fun resolveSourceAspect(clip: VideoClip, fallback: Float): Float {
        if (clip.sourceWidth <= 0 || clip.sourceHeight <= 0) return fallback
        val swap = !clip.isImage && (clip.rotation == 90 || clip.rotation == 270)
        val w = if (swap) clip.sourceHeight else clip.sourceWidth
        val h = if (swap) clip.sourceWidth else clip.sourceHeight
        return (w.toFloat() / h.toFloat()).coerceIn(0.2f, 5f)
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    companion object {
        private const val TRACK_W = 128
        private const val TRACK_H = 128
        private const val PATCH_HALF = 7
        private const val PATCH_SIDE = PATCH_HALF * 2 + 1

        fun buildKeyframesFromObservations(
            observations: List<Pair<Long, Pair<Float, Float>>>,
            zoomStrength: Float,
            smoothing: Float,
            opacity: Float,
            sourceAspectRatio: Float,
            targetAspectRatio: Float
        ): List<ClipKeyframe> {
            if (observations.isEmpty()) return emptyList()
            val alpha = (1f - smoothing.coerceIn(0f, 0.92f)).coerceIn(0.08f, 1f)
            val safeScale = zoomStrength.coerceIn(1.05f, 2.5f)
            var sx = observations.first().second.first
            var sy = observations.first().second.second

            return observations.map { (timeUs, target) ->
                sx += alpha * (target.first - sx)
                sy += alpha * (target.second - sy)
                val (offsetX, offsetY) = MlKitSmartReframeAnalyzer.computeReframeCanvasOffset(
                    subjectX = sx,
                    subjectY = sy,
                    scale = safeScale,
                    sourceAspectRatio = sourceAspectRatio,
                    targetAspectRatio = targetAspectRatio
                )
                ClipKeyframe(
                    id = UUID.randomUUID().toString(),
                    timeOffsetUs = timeUs,
                    scale = safeScale,
                    positionX = offsetX,
                    positionY = offsetY,
                    rotation = 0f,
                    opacity = opacity.coerceIn(0f, 1f),
                    easing = KeyframeEasing.EASE_IN_OUT
                )
            }
        }
    }
}
