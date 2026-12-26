package br.com.fpagency.fpedit.feature.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.domain.model.ClipKeyframe
import br.com.fpagency.fpedit.domain.model.KeyframeEasing
import br.com.fpagency.fpedit.domain.model.VideoClip
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class SubjectObservation(
    val timeOffsetUs: Long,
    val normalizedX: Float,
    val normalizedY: Float,
    val subjectWidthFraction: Float,
    val usedMlModel: Boolean
)

data class SmartReframeResult(
    val canvasScale: Float,
    val canvasOffsetX: Float,
    val canvasOffsetY: Float,
    val keyframes: List<ClipKeyframe> = emptyList(),
    val detectedFacesCount: Int = 0
)

interface SmartReframeAnalyzer {
    suspend fun analyzeClip(
        clip: VideoClip,
        targetAspectRatio: Float
    ): SmartReframeResult
}

@Singleton
class MlKitSmartReframeAnalyzer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) : SmartReframeAnalyzer {

    override suspend fun analyzeClip(
        clip: VideoClip,
        targetAspectRatio: Float
    ): SmartReframeResult = withContext(Dispatchers.IO) {
        val sampleFrames = extractSampleFrames(clip)
        if (sampleFrames.isEmpty()) {
            return@withContext SmartReframeResult(
                canvasScale = 1.0f,
                canvasOffsetX = 0.5f,
                canvasOffsetY = 0.5f
            )
        }

        val observations = mutableListOf<SubjectObservation>()
        var faceHits = 0
        val detector = runCatching {
            val opts = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.08f)
                .build()
            FaceDetection.getClient(opts)
        }.getOrNull()

        try {
            for ((timeOffsetUs, bitmap) in sampleFrames) {
                try {
                    val mlObs = if (detector != null) {
                        detectPrimaryFace(detector, bitmap, timeOffsetUs)
                    } else {
                        null
                    }
                    if (mlObs != null) {
                        faceHits++
                        observations.add(mlObs)
                    } else {
                        val saliency = withContext(hardwareAccelerationManager.cpuWorkerDispatcher) {
                            hardwareAccelerationManager.withCpuPerformanceHint(targetDurationMs = 12L) {
                                computeSaliencyCenter(bitmap, timeOffsetUs)
                            }
                        }
                        observations.add(saliency)
                    }
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            }
        } finally {
            runCatching { detector?.close() }
        }

        val sourceAspect = if (clip.sourceWidth > 0 && clip.sourceHeight > 0) {
            clip.sourceWidth.toFloat() / clip.sourceHeight.toFloat()
        } else {
            16f / 9f
        }

        buildReframeFromObservations(
            observations = observations,
            sourceAspectRatio = sourceAspect,
            targetAspectRatio = targetAspectRatio,
            detectedFacesCount = faceHits
        )
    }

    private suspend fun detectPrimaryFace(
        detector: com.google.mlkit.vision.face.FaceDetector,
        bitmap: Bitmap,
        timeOffsetUs: Long
    ): SubjectObservation? {
        val image = InputImage.fromBitmap(bitmap, 0)
        val faces = withTimeoutOrNull(1_500L) {
            runCatching { detector.process(image).await() }.getOrNull()
        } ?: return null

        val primary = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } ?: return null
        val box = primary.boundingBox
        val cx = (box.exactCenterX() / bitmap.width.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
        val cy = (box.exactCenterY() / bitmap.height.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
        val wFrac = (box.width().toFloat() / bitmap.width.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
        return SubjectObservation(
            timeOffsetUs = timeOffsetUs,
            normalizedX = cx,
            normalizedY = cy,
            subjectWidthFraction = wFrac,
            usedMlModel = true
        )
    }

    private fun extractSampleFrames(clip: VideoClip): List<Pair<Long, Bitmap>> {
        val uri = parseUri(clip.sourceUri)
        if (clip.isImage) {
            val bmp = decodeDownsampledImage(uri) ?: return emptyList()
            return listOf(0L to bmp)
        }

        val spanUs = (clip.sourceEndUs - clip.sourceStartUs).coerceAtLeast(100_000L)
        val sampleCount = when {
            spanUs >= 6_000_000L -> 5
            spanUs >= 2_000_000L -> 4
            else -> 2
        }

        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                try {
                    retriever.setDataSource(context, uri)
                } catch (_: Exception) {
                    retriever.setDataSource(clip.sourceUri)
                }
            }

            val frames = mutableListOf<Pair<Long, Bitmap>>()
            for (i in 0 until sampleCount) {
                val frac = if (sampleCount == 1) 0.5f else (i.toFloat() / (sampleCount - 1).toFloat())
                val offsetUs = (spanUs * frac).toLong().coerceIn(0L, spanUs)
                val sourceUs = clip.sourceStartUs + offsetUs
                val frame = retriever.getScaledFrameAtTime(
                    sourceUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    ANALYSIS_MAX_EDGE_PX,
                    ANALYSIS_MAX_EDGE_PX
                )
                if (frame != null) {
                    frames.add(offsetUs to frame)
                }
            }
            frames
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeDownsampledImage(uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while ((bounds.outWidth / sample) > ANALYSIS_MAX_EDGE_PX * 2 ||
                (bounds.outHeight / sample) > ANALYSIS_MAX_EDGE_PX * 2
            ) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    companion object {
        private const val ANALYSIS_MAX_EDGE_PX = 320

        /**
         * Fallback rápido em CPU baseado em centroide de energia de bordas e luminância
         * quando nenhum rosto é detectado pelo ML Kit.
         */
        fun computeSaliencyCenter(bitmap: Bitmap, timeOffsetUs: Long): SubjectObservation {
            val w = bitmap.width.coerceAtLeast(1)
            val h = bitmap.height.coerceAtLeast(1)
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            var weightSum = 0.0
            var wx = 0.0
            var wy = 0.0

            val step = if (w > 160 || h > 160) 2 else 1
            var y = step
            while (y < h - step) {
                var x = step
                while (x < w - step) {
                    val idx = y * w + x
                    val c = pixels[idx]
                    val right = pixels[idx + step]
                    val down = pixels[idx + step * w]
                    val lumaC = ((c shr 16 and 0xFF) * 30 + (c shr 8 and 0xFF) * 59 + (c and 0xFF) * 11)
                    val lumaR = ((right shr 16 and 0xFF) * 30 + (right shr 8 and 0xFF) * 59 + (right and 0xFF) * 11)
                    val lumaD = ((down shr 16 and 0xFF) * 30 + (down shr 8 and 0xFF) * 59 + (down and 0xFF) * 11)
                    val edge = (abs(lumaC - lumaR) + abs(lumaC - lumaD)) / 25500.0
                    // Leve viés central para evitar ruído nas bordas
                    val nx = x.toFloat() / w
                    val ny = y.toFloat() / h
                    val centerPrior = 1.0 - 0.35 * (abs(nx - 0.5) + abs(ny - 0.5))
                    val weight = (edge * edge) * centerPrior
                    if (weight > 0.002) {
                        weightSum += weight
                        wx += nx * weight
                        wy += ny * weight
                    }
                    x += step
                }
                y += step
            }

            return if (weightSum > 0.05) {
                SubjectObservation(
                    timeOffsetUs = timeOffsetUs,
                    normalizedX = (wx / weightSum).toFloat().coerceIn(0.15f, 0.85f),
                    normalizedY = (wy / weightSum).toFloat().coerceIn(0.15f, 0.85f),
                    subjectWidthFraction = 0.28f,
                    usedMlModel = false
                )
            } else {
                SubjectObservation(
                    timeOffsetUs = timeOffsetUs,
                    normalizedX = 0.5f,
                    normalizedY = 0.5f,
                    subjectWidthFraction = 0.3f,
                    usedMlModel = false
                )
            }
        }

        fun buildReframeFromObservations(
            observations: List<SubjectObservation>,
            sourceAspectRatio: Float,
            targetAspectRatio: Float,
            detectedFacesCount: Int
        ): SmartReframeResult {
            if (observations.isEmpty()) {
                return SmartReframeResult(
                    canvasScale = 1.0f,
                    canvasOffsetX = 0.5f,
                    canvasOffsetY = 0.5f,
                    detectedFacesCount = detectedFacesCount
                )
            }

            val avgX = observations.map { it.normalizedX }.average().toFloat()
            val avgY = observations.map { it.normalizedY }.average().toFloat()
            val hasSignificantOffCenter = abs(avgX - 0.5f) > 0.06f || abs(avgY - 0.5f) > 0.08f
            val spanX = observations.maxOf { it.normalizedX } - observations.minOf { it.normalizedX }
            val hasMotion = observations.size >= 2 && spanX > 0.12f

            // Aplica zoom sutil apenas quando há sujeito claro/rosto fora do centro,
            // mantendo o fundo Blur visível como assinatura visual do Auto Enquadramento.
            val scale = when {
                detectedFacesCount > 0 && (hasSignificantOffCenter || hasMotion) -> 1.32f
                detectedFacesCount > 0 -> 1.18f
                hasSignificantOffCenter -> 1.15f
                else -> 1.0f
            }

            val (baseOffsetX, baseOffsetY) = computeReframeCanvasOffset(
                subjectX = avgX,
                subjectY = avgY,
                scale = scale,
                sourceAspectRatio = sourceAspectRatio,
                targetAspectRatio = targetAspectRatio
            )

            val keyframes = if (hasMotion) {
                observations.map { obs ->
                    val (ox, oy) = computeReframeCanvasOffset(
                        subjectX = obs.normalizedX,
                        subjectY = obs.normalizedY,
                        scale = scale,
                        sourceAspectRatio = sourceAspectRatio,
                        targetAspectRatio = targetAspectRatio
                    )
                    ClipKeyframe(
                        id = UUID.randomUUID().toString(),
                        timeOffsetUs = obs.timeOffsetUs,
                        scale = scale,
                        positionX = ox,
                        positionY = oy,
                        rotation = 0f,
                        opacity = 1f,
                        easing = KeyframeEasing.EASE_IN_OUT
                    )
                }
            } else {
                emptyList()
            }

            return SmartReframeResult(
                canvasScale = scale,
                canvasOffsetX = baseOffsetX,
                canvasOffsetY = baseOffsetY,
                keyframes = keyframes,
                detectedFacesCount = detectedFacesCount
            )
        }

        fun computeReframeCanvasOffset(
            subjectX: Float,
            subjectY: Float,
            scale: Float,
            sourceAspectRatio: Float,
            targetAspectRatio: Float
        ): Pair<Float, Float> {
            val safeSrc = sourceAspectRatio.coerceIn(0.2f, 5f)
            val safeDst = targetAspectRatio.coerceIn(0.2f, 5f)
            val fitW = if (safeSrc > safeDst) 1.0f else (safeSrc / safeDst)
            val fitH = if (safeSrc > safeDst) (safeDst / safeSrc) else 1.0f
            val fgW = fitW * scale
            val fgH = fitH * scale

            val rawOffsetX = 0.5f - (subjectX.coerceIn(0f, 1f) - 0.5f) * fgW
            val rawOffsetY = 0.5f - (subjectY.coerceIn(0f, 1f) - 0.5f) * fgH

            val maxPanX = maxOf((fgW - 1.0f) * 0.5f, 0.14f)
            val maxPanY = maxOf((fgH - 1.0f) * 0.5f, 0.10f)

            return rawOffsetX.coerceIn(0.5f - maxPanX, 0.5f + maxPanX) to
                rawOffsetY.coerceIn(0.5f - maxPanY, 0.5f + maxPanY)
        }
    }
}
