package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class BackgroundCutoutResult(
    val matteUri: String,
    val isImageCutout: Boolean,
    val processedFrames: Int
)

/**
 * Processador de Remoção Automática de Fundo (Recorte IA) usando ML Kit Selfie Segmentation.
 * - Para imagens: gera PNG com canal alfa transparente (ou invertido).
 * - Para vídeos: gera um vídeo MP4 matte em tons de cinza sincronizado quadro a quadro,
 *   consumido em tempo real pelo Preview e pela Exportação Media3 (OpenGL ES).
 */
@Singleton
class BackgroundCutoutProcessor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) {

    suspend fun generateAutoCutout(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        isImage: Boolean,
        invertCutout: Boolean = false,
        edgeFeather: Float = 0.08f,
        onProgress: (Float) -> Unit = {}
    ): BackgroundCutoutResult? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "cutouts").apply { mkdirs() }
        if (isImage) {
            return@withContext generateImageAlphaCutout(
                sourceUri = sourceUri,
                outDir = dir,
                invertCutout = invertCutout,
                edgeFeather = edgeFeather,
                onProgress = onProgress
            )
        }
        generateVideoMatte(
            sourceUri = sourceUri,
            sourceStartUs = sourceStartUs,
            sourceEndUs = sourceEndUs,
            outDir = dir,
            invertCutout = invertCutout,
            edgeFeather = edgeFeather,
            onProgress = onProgress
        )
    }

    private suspend fun generateImageAlphaCutout(
        sourceUri: String,
        outDir: File,
        invertCutout: Boolean,
        edgeFeather: Float,
        onProgress: (Float) -> Unit
    ): BackgroundCutoutResult? {
        onProgress(0.15f)
        val uri = parseUri(sourceUri)
        val segmenter = Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
        )
        return try {
            val image = InputImage.fromFilePath(context, uri)
            val mask = segmenter.process(image).await()
            onProgress(0.65f)
            val srcBitmap = image.bitmapInternal ?: decodeBitmapFromUri(uri) ?: return null
            val outBmp = applyMaskToImageBitmap(srcBitmap, mask, invertCutout, edgeFeather)
            val outFile = File(outDir, "cutout_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { fos ->
                outBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            outBmp.recycle()
            onProgress(1.0f)
            BackgroundCutoutResult(
                matteUri = Uri.fromFile(outFile).toString(),
                isImageCutout = true,
                processedFrames = 1
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { segmenter.close() }
        }
    }

    private suspend fun generateVideoMatte(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        outDir: File,
        invertCutout: Boolean,
        edgeFeather: Float,
        onProgress: (Float) -> Unit
    ): BackgroundCutoutResult? {
        val hintSession = hardwareAccelerationManager.startHintSessionForCurrentThread(targetDurationMs = 16L)
        val retriever = MediaMetadataRetriever()
        val segmenter = Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
                .build()
        )
        val outFile = File(outDir, "matte_${UUID.randomUUID()}.mp4")
        var encoder: EglBitmapVideoEncoder? = null

        try {
            val uri = parseUri(sourceUri)
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(sourceUri)
            }

            val firstFrame = retriever.getFrameAtTime(sourceStartUs.coerceAtLeast(0L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val (matteW, matteH) = fitDimensionMaxEdge(firstFrame.width, firstFrame.height, maxEdge = 360)
            firstFrame.recycle()

            val spanUs = (sourceEndUs - sourceStartUs).coerceAtLeast(100_000L)
            val targetFps = 15
            val frameCount = ((spanUs * targetFps) / 1_000_000L).toInt().coerceIn(2, 360)

            encoder = EglBitmapVideoEncoder(
                outputFile = outFile,
                width = matteW,
                height = matteH,
                fps = targetFps,
                bitrateBps = 1_600_000,
                hasAudioTrack = false
            )

            var lastAlphaPixels: IntArray? = null
            val matteBitmap = Bitmap.createBitmap(matteW, matteH, Bitmap.Config.ARGB_8888)
            var encodedCount = 0

            try {
                for (i in 0 until frameCount) {
                    currentCoroutineContext().ensureActive()
                    val frac = if (frameCount == 1) 0f else i.toFloat() / (frameCount - 1).toFloat()
                    val srcPtsUs = sourceStartUs + (spanUs * frac).toLong()
                    val raw = retriever.getFrameAtTime(srcPtsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(srcPtsUs, MediaMetadataRetriever.OPTION_CLOSEST)

                    val alphaPixels = if (raw != null) {
                        val scaled = Bitmap.createScaledBitmap(raw, matteW, matteH, true)
                        if (scaled !== raw) raw.recycle()
                        val mask = try {
                            segmenter.process(InputImage.fromBitmap(scaled, 0)).await()
                        } catch (_: Exception) {
                            null
                        } finally {
                            scaled.recycle()
                        }
                        if (mask != null) {
                            maskToGrayscalePixels(mask, matteW, matteH, invertCutout, edgeFeather)
                        } else {
                            lastAlphaPixels
                        }
                    } else {
                        lastAlphaPixels
                    }

                    val pixelsToWrite = alphaPixels ?: IntArray(matteW * matteH) { Color.WHITE }
                    lastAlphaPixels = pixelsToWrite
                    matteBitmap.setPixels(pixelsToWrite, 0, matteW, 0, 0, matteW, matteH)

                    val outPtsUs = (i.toLong() * spanUs) / frameCount
                    encoder.encodeFrame(matteBitmap, outPtsUs)
                    encodedCount++
                    onProgress(0.05f + 0.90f * ((i + 1).toFloat() / frameCount.toFloat()))
                }
                encoder.finish()
            } finally {
                matteBitmap.recycle()
            }

            if (!outFile.exists() || outFile.length() <= 0L) return null
            onProgress(1.0f)
            return BackgroundCutoutResult(
                matteUri = Uri.fromFile(outFile).toString(),
                isImageCutout = false,
                processedFrames = encodedCount
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        } finally {
            encoder?.releaseQuietly()
            runCatching { segmenter.close() }
            runCatching { retriever.release() }
            runCatching { hintSession?.close() }
        }
    }

    private fun maskToGrayscalePixels(
        mask: SegmentationMask,
        targetW: Int,
        targetH: Int,
        invert: Boolean,
        edgeFeather: Float
    ): IntArray {
        val mw = mask.width
        val mh = mask.height
        val buf = mask.buffer
        buf.rewind()
        val confidences = FloatArray(mw * mh)
        for (i in confidences.indices) {
            confidences[i] = buf.float
        }

        val lowEdge = (0.5f - (0.08f + edgeFeather * 0.35f)).coerceIn(0.05f, 0.48f)
        val highEdge = (0.5f + (0.08f + edgeFeather * 0.35f)).coerceIn(0.52f, 0.95f)
        val out = IntArray(targetW * targetH)
        for (y in 0 until targetH) {
            val sy = ((y.toFloat() / targetH) * mh).toInt().coerceIn(0, mh - 1)
            for (x in 0 until targetW) {
                val sx = ((x.toFloat() / targetW) * mw).toInt().coerceIn(0, mw - 1)
                val rawConf = confidences[sy * mw + sx]
                val conf = if (invert) 1f - rawConf else rawConf
                val smooth = smoothStep(lowEdge, highEdge, conf)
                val gray = (smooth * 255f).toInt().coerceIn(0, 255)
                out[y * targetW + x] = Color.argb(255, gray, gray, gray)
            }
        }
        return out
    }

    private fun applyMaskToImageBitmap(
        src: Bitmap,
        mask: SegmentationMask,
        invert: Boolean,
        edgeFeather: Float
    ): Bitmap {
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val mw = mask.width
        val mh = mask.height
        val buf = mask.buffer
        buf.rewind()
        val confidences = FloatArray(mw * mh)
        for (i in confidences.indices) {
            confidences[i] = buf.float
        }

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val lowEdge = (0.5f - (0.08f + edgeFeather * 0.35f)).coerceIn(0.05f, 0.48f)
        val highEdge = (0.5f + (0.08f + edgeFeather * 0.35f)).coerceIn(0.52f, 0.95f)

        for (y in 0 until h) {
            val sy = ((y.toFloat() / h) * mh).toInt().coerceIn(0, mh - 1)
            for (x in 0 until w) {
                val sx = ((x.toFloat() / w) * mw).toInt().coerceIn(0, mw - 1)
                val rawConf = confidences[sy * mw + sx]
                val conf = if (invert) 1f - rawConf else rawConf
                val alpha = (smoothStep(lowEdge, highEdge, conf) * 255f).toInt().coerceIn(0, 255)
                val p = pixels[y * w + x]
                pixels[y * w + x] = (p and 0x00FFFFFF) or (alpha shl 24)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun decodeBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }
}
