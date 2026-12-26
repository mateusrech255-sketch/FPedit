package br.com.fpagency.fpedit.feature.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.domain.model.ClipStabilization
import br.com.fpagency.fpedit.domain.model.StabilizationLevel
import br.com.fpagency.fpedit.domain.model.StabilizationSample
import br.com.fpagency.fpedit.domain.model.VideoClip
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Analisador de Estabilização de vídeo estilo CapCut.
 * Estima o movimento global da câmera quadro a quadro via correspondência de blocos 3x3
 * com filtragem mediana (ignorando objetos em movimento) e suaviza a trajetória com
 * filtro gaussiano temporal, mantendo margem segura de zoom sem bordas pretas.
 */
@Singleton
class VideoStabilizerAnalyzer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) {

    suspend fun analyzeStabilization(
        clip: VideoClip,
        level: StabilizationLevel,
        onProgress: (Float) -> Unit = {}
    ): ClipStabilization = withContext(Dispatchers.IO) {
        if (level == StabilizationLevel.NONE || clip.isImage) {
            return@withContext ClipStabilization(level = StabilizationLevel.NONE)
        }

        val spanUs = (clip.sourceEndUs - clip.sourceStartUs).coerceAtLeast(200_000L)
        val sampleCount = ((spanUs / 85_000L).toInt()).coerceIn(8, 120)
        val lumaFrames = ArrayList<Pair<Long, ByteArray>>(sampleCount)
        val retriever = MediaMetadataRetriever()

        try {
            val uri = parseUri(clip.sourceUri)
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(clip.sourceUri)
            }

            val speed = clip.playbackSpeed.coerceAtLeast(0.1f)
            for (i in 0 until sampleCount) {
                currentCoroutineContext().ensureActive()
                val frac = if (sampleCount == 1) 0f else i.toFloat() / (sampleCount - 1).toFloat()
                val sourceUs = clip.sourceStartUs + (spanUs * frac).toLong()
                val timelineOffsetUs = (((sourceUs - clip.sourceStartUs) / speed).toLong()).coerceAtLeast(0L)
                val raw = retriever.getFrameAtTime(sourceUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(sourceUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (raw != null) {
                    val luma = downsampleLuma(raw, ANALYSIS_W, ANALYSIS_H)
                    if (!raw.isRecycled) raw.recycle()
                    lumaFrames.add(timelineOffsetUs to luma)
                }
                onProgress(0.05f + 0.65f * ((i + 1).toFloat() / sampleCount.toFloat()))
            }
        } catch (_: Exception) {
            return@withContext ClipStabilization(level = StabilizationLevel.NONE)
        } finally {
            runCatching { retriever.release() }
        }

        if (lumaFrames.size < 3) {
            return@withContext ClipStabilization(level = StabilizationLevel.NONE)
        }

        val result = withContext(hardwareAccelerationManager.cpuWorkerDispatcher) {
            hardwareAccelerationManager.withCpuPerformanceHint(targetDurationMs = 16L) {
                val frameMotions = ArrayList<Pair<Float, Float>>(lumaFrames.size - 1)
                for (i in 1 until lumaFrames.size) {
                    val (dx, dy) = estimateGlobalMotion(
                        prev = lumaFrames[i - 1].second,
                        curr = lumaFrames[i].second,
                        w = ANALYSIS_W,
                        h = ANALYSIS_H
                    )
                    frameMotions.add(dx / ANALYSIS_W.toFloat() to dy / ANALYSIS_H.toFloat())
                }
                onProgress(0.85f)
                buildStabilizationFromFrameDeltas(
                    timestampsUs = lumaFrames.map { it.first },
                    frameDeltas = frameMotions,
                    level = level
                )
            }
        }
        onProgress(1.0f)
        result
    }

    private fun downsampleLuma(bitmap: Bitmap, targetW: Int, targetH: Int): ByteArray {
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        if (scaled !== bitmap) scaled.recycle()
        val luma = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            luma[i] = ((r * 77 + g * 150 + b * 29) shr 8).toByte()
        }
        return luma
    }

    private fun estimateGlobalMotion(
        prev: ByteArray,
        curr: ByteArray,
        w: Int,
        h: Int
    ): Pair<Float, Float> {
        val searchR = 10
        val blockW = 20
        val blockH = 14
        val gridX = intArrayOf(w / 4 - blockW / 2, w / 2 - blockW / 2, (3 * w) / 4 - blockW / 2)
        val gridY = intArrayOf(h / 4 - blockH / 2, h / 2 - blockH / 2, (3 * h) / 4 - blockH / 2)

        val dxs = ArrayList<Float>(9)
        val dys = ArrayList<Float>(9)

        for (by in gridY) {
            for (bx in gridX) {
                var bestDx = 0
                var bestDy = 0
                var bestSad = Long.MAX_VALUE

                for (dy in -searchR..searchR step 2) {
                    for (dx in -searchR..searchR step 2) {
                        val sad = computeBlockSad(prev, curr, w, h, bx, by, blockW, blockH, dx, dy)
                        if (sad < bestSad) {
                            bestSad = sad
                            bestDx = dx
                            bestDy = dy
                        }
                    }
                }
                // Refinamento 1px ao redor do melhor candidato
                val baseX = bestDx
                val baseY = bestDy
                for (dy in (baseY - 1)..(baseY + 1)) {
                    for (dx in (baseX - 1)..(baseX + 1)) {
                        val sad = computeBlockSad(prev, curr, w, h, bx, by, blockW, blockH, dx, dy)
                        if (sad < bestSad) {
                            bestSad = sad
                            bestDx = dx
                            bestDy = dy
                        }
                    }
                }

                dxs.add(bestDx.toFloat())
                dys.add(bestDy.toFloat())
            }
        }

        dxs.sort()
        dys.sort()
        val medX = dxs[dxs.size / 2]
        val medY = dys[dys.size / 2]
        return medX to medY
    }

    private fun computeBlockSad(
        prev: ByteArray,
        curr: ByteArray,
        w: Int,
        h: Int,
        bx: Int,
        by: Int,
        bw: Int,
        bh: Int,
        dx: Int,
        dy: Int
    ): Long {
        var sad = 0L
        val maxX = w - 1
        val maxY = h - 1
        for (y in 0 until bh) {
            val py = (by + y).coerceIn(0, maxY)
            val cy = (by + y + dy).coerceIn(0, maxY)
            val prevRow = py * w
            val currRow = cy * w
            for (x in 0 until bw) {
                val px = (bx + x).coerceIn(0, maxX)
                val cx = (bx + x + dx).coerceIn(0, maxX)
                val pVal = prev[prevRow + px].toInt() and 0xFF
                val cVal = curr[currRow + cx].toInt() and 0xFF
                sad += abs(pVal - cVal)
            }
        }
        return sad
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    companion object {
        private const val ANALYSIS_W = 144
        private const val ANALYSIS_H = 84

        /**
         * Constrói [ClipStabilization] a partir de deslocamentos relativos normalizados frame-a-frame.
         */
        fun buildStabilizationFromFrameDeltas(
            timestampsUs: List<Long>,
            frameDeltas: List<Pair<Float, Float>>,
            level: StabilizationLevel
        ): ClipStabilization {
            if (level == StabilizationLevel.NONE || timestampsUs.size < 2) {
                return ClipStabilization(level = StabilizationLevel.NONE)
            }

            val n = timestampsUs.size
            val rawX = FloatArray(n)
            val rawY = FloatArray(n)
            for (i in 1 until n) {
                val delta = frameDeltas.getOrNull(i - 1) ?: (0f to 0f)
                // Remove deriva lenta (high-pass) para que pans intencionais sigam a câmera
                rawX[i] = rawX[i - 1] * 0.90f + delta.first
                rawY[i] = rawY[i - 1] * 0.90f + delta.second
            }

            val radius = level.smoothingRadius.coerceAtLeast(2)
            val sigma = (radius * 0.55f).coerceAtLeast(1f)
            val smoothX = FloatArray(n)
            val smoothY = FloatArray(n)

            for (i in 0 until n) {
                var wSum = 0f
                var sx = 0f
                var sy = 0f
                val kStart = max(0, i - radius)
                val kEnd = min(n - 1, i + radius)
                for (j in kStart..kEnd) {
                    val d = (j - i).toFloat()
                    val w = exp(-(d * d) / (2f * sigma * sigma))
                    wSum += w
                    sx += rawX[j] * w
                    sy += rawY[j] * w
                }
                smoothX[i] = sx / wSum.coerceAtLeast(1e-5f)
                smoothY[i] = sy / wSum.coerceAtLeast(1e-5f)
            }

            // Margem máxima segura dentro do zoom de corte para nunca revelar borda preta
            val maxShift = ((level.cropScale - 1.0f) * 0.44f).coerceAtLeast(0.015f)
            val samples = ArrayList<StabilizationSample>(n)
            for (i in 0 until n) {
                val corrX = (smoothX[i] - rawX[i]).coerceIn(-maxShift, maxShift)
                val corrY = (smoothY[i] - rawY[i]).coerceIn(-maxShift, maxShift)
                samples.add(
                    StabilizationSample(
                        timeOffsetUs = timestampsUs[i],
                        offsetX = corrX,
                        offsetY = corrY,
                        rotationDegrees = 0f
                    )
                )
            }

            return ClipStabilization(
                level = level,
                cropScale = level.cropScale,
                samples = samples
            )
        }
    }
}
