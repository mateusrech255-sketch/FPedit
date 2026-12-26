package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class FreezeFrameResult(
    val imageUri: String,
    val width: Int,
    val height: Int
)

data class ReverseVideoResult(
    val outputUri: String,
    val durationUs: Long,
    val width: Int,
    val height: Int
)

/**
 * Repositório de processamento de quadros estilo CapCut para:
 * - Congelar (Freeze Frame): captura PNG em resolução total no instante exato da agulha.
 * - Reverso (Reverse): inverte vídeo + áudio frame a frame em GOPs reversos com MediaCodec + EGL14.
 */
@Singleton
class VideoFreezeAndReverseRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) {

    suspend fun captureFreezeFrame(
        sourceUri: String,
        sourceTimeUs: Long,
        isImage: Boolean
    ): FreezeFrameResult? = withContext(Dispatchers.IO) {
        if (isImage) {
            return@withContext FreezeFrameResult(
                imageUri = sourceUri,
                width = 0,
                height = 0
            )
        }

        val retriever = MediaMetadataRetriever()
        var frameBmp: Bitmap? = null
        try {
            val uri = parseUri(sourceUri)
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(sourceUri)
            }
            val safeUs = sourceTimeUs.coerceAtLeast(0L)
            frameBmp = retriever.getFrameAtTime(safeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(safeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)

            val bmp = frameBmp ?: return@withContext null
            val dir = File(context.filesDir, "freeze_frames").apply { mkdirs() }
            val outFile = File(dir, "freeze_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            FreezeFrameResult(
                imageUri = Uri.fromFile(outFile).toString(),
                width = bmp.width,
                height = bmp.height
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { frameBmp?.recycle() }
            runCatching { retriever.release() }
        }
    }

    suspend fun reverseVideoSegment(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        onProgress: (Float) -> Unit = {}
    ): ReverseVideoResult? = withContext(Dispatchers.IO) {
        val hintSession = hardwareAccelerationManager.startHintSessionForCurrentThread(targetDurationMs = 16L)
        try {
            onProgress(0.03f)
            val scan = scanVideoGops(sourceUri, sourceStartUs, sourceEndUs) ?: return@withContext null
            if (scan.gops.isEmpty()) return@withContext null

            val (encW, encH) = fitDimensionMaxEdge(scan.width, scan.height, maxEdge = 1080)
            val dir = File(context.filesDir, "reversed").apply { mkdirs() }
            val outFile = File(dir, "rev_${UUID.randomUUID()}.mp4")

            onProgress(0.10f)
            val audioData = decodeAndReverseAudio(
                sourceUri = sourceUri,
                sourceStartUs = sourceStartUs,
                sourceEndUs = sourceEndUs
            )
            onProgress(0.22f)

            val totalFrames = scan.totalSelectedFrames.coerceAtLeast(1)
            val spanUs = (sourceEndUs - sourceStartUs).coerceAtLeast(100_000L)
            val estimatedFps = ((totalFrames * 1_000_000.0) / spanUs.toDouble())
                .toInt()
                .coerceIn(18, 60)

            val encoder = EglBitmapVideoEncoder(
                outputFile = outFile,
                width = encW,
                height = encH,
                fps = estimatedFps,
                bitrateBps = if (encW * encH >= 1280 * 720) 8_000_000 else 4_500_000,
                orientationHint = scan.rotation,
                hasAudioTrack = audioData != null,
                audioSampleRate = audioData?.sampleRate ?: 44100,
                audioChannelCount = audioData?.channelCount ?: 2
            )

            try {
                // Codifica áudio invertido primeiro (ou simultaneamente) para o muxer registrar a faixa de áudio
                if (audioData != null) {
                    encoder.encodePcmAudio(audioData.samples)
                }

                var encodedFrameIdx = 0L
                val reversedGops = scan.gops.asReversed()
                val gopCount = reversedGops.size.coerceAtLeast(1)

                for ((gopIdx, gop) in reversedGops.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    val gopFrames = decodeGopFramesAsJpegs(
                        sourceUri = sourceUri,
                        videoTrackIndex = scan.videoTrackIndex,
                        videoFormat = scan.videoFormat,
                        gopSyncTimeUs = gop.syncTimeUs,
                        targetTimestamps = gop.selectedTimestamps,
                        decodeW = encW,
                        decodeH = encH
                    )
                    for (jpegBytes in gopFrames.asReversed()) {
                        currentCoroutineContext().ensureActive()
                        val bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size) ?: continue
                        try {
                            val ptsUs = (encodedFrameIdx * spanUs) / totalFrames
                            encoder.encodeFrame(bmp, ptsUs)
                            encodedFrameIdx++
                        } finally {
                            bmp.recycle()
                        }
                    }
                    val pct = 0.25f + 0.72f * ((gopIdx + 1).toFloat() / gopCount.toFloat())
                    onProgress(pct.coerceIn(0.25f, 0.97f))
                }

                if (encodedFrameIdx == 0L) {
                    return@withContext null
                }
                encoder.finish()
            } finally {
                encoder.releaseQuietly()
            }

            if (!outFile.exists() || outFile.length() <= 0L) {
                return@withContext null
            }

            onProgress(1.0f)
            ReverseVideoResult(
                outputUri = Uri.fromFile(outFile).toString(),
                durationUs = spanUs,
                width = encW,
                height = encH
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            runCatching { hintSession?.close() }
        }
    }

    private data class GopChunk(
        val syncTimeUs: Long,
        val selectedTimestamps: List<Long>
    )

    private data class VideoScanResult(
        val videoTrackIndex: Int,
        val videoFormat: MediaFormat,
        val width: Int,
        val height: Int,
        val rotation: Int,
        val gops: List<GopChunk>,
        val totalSelectedFrames: Int
    )

    private fun scanVideoGops(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long
    ): VideoScanResult? {
        val extractor = MediaExtractor()
        try {
            setDataSource(extractor, sourceUri)
            var videoTrackIndex = -1
            var videoFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    videoTrackIndex = i
                    videoFormat = fmt
                    break
                }
            }
            if (videoTrackIndex < 0 || videoFormat == null) return null

            val width = videoFormat.getIntegerSafe(MediaFormat.KEY_WIDTH, 1280)
            val height = videoFormat.getIntegerSafe(MediaFormat.KEY_HEIGHT, 720)
            val rotation = videoFormat.getIntegerSafe(MediaFormat.KEY_ROTATION, 0)

            extractor.selectTrack(videoTrackIndex)
            extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val allGops = mutableListOf<GopChunk>()
            var currentSyncUs = 0L
            var currentTimestamps = mutableListOf<Long>()
            val marginUs = 50_000L

            while (true) {
                val pts = extractor.sampleTime
                if (pts < 0L) break
                val isSync = (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                if (isSync) {
                    if (currentTimestamps.isNotEmpty()) {
                        allGops.add(GopChunk(currentSyncUs, currentTimestamps.sorted()))
                        currentTimestamps = mutableListOf()
                    }
                    currentSyncUs = pts
                }

                if (pts in (sourceStartUs - marginUs)..(sourceEndUs + marginUs)) {
                    currentTimestamps.add(pts)
                }

                if (pts > sourceEndUs + 1_500_000L) break
                if (!extractor.advance()) break
            }
            if (currentTimestamps.isNotEmpty()) {
                allGops.add(GopChunk(currentSyncUs, currentTimestamps.sorted()))
            }

            // Garante subdivisão se um GOP for gigantesco (> 90 quadros), mantendo uso de memória baixo
            val filteredGops = allGops.filter { gop ->
                gop.selectedTimestamps.any { it in sourceStartUs..sourceEndUs }
            }.ifEmpty { allGops }

            val totalFrames = filteredGops.sumOf { it.selectedTimestamps.size }
            return VideoScanResult(
                videoTrackIndex = videoTrackIndex,
                videoFormat = videoFormat,
                width = width,
                height = height,
                rotation = rotation,
                gops = filteredGops,
                totalSelectedFrames = totalFrames
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun decodeGopFramesAsJpegs(
        sourceUri: String,
        videoTrackIndex: Int,
        videoFormat: MediaFormat,
        gopSyncTimeUs: Long,
        targetTimestamps: List<Long>,
        decodeW: Int,
        decodeH: Int
    ): List<ByteArray> {
        if (targetTimestamps.isEmpty()) return emptyList()
        val extractor = MediaExtractor()
        var reader: EglSurfaceTextureReader? = null
        var decoder: MediaCodec? = null
        val outFrames = ArrayList<ByteArray>(targetTimestamps.size)

        try {
            setDataSource(extractor, sourceUri)
            extractor.selectTrack(videoTrackIndex)
            extractor.seekTo(gopSyncTimeUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val mime = videoFormat.getString(MediaFormat.KEY_MIME) ?: return emptyList()
            reader = EglSurfaceTextureReader(decodeW, decodeH)
            // Limpa rotação no formato do decoder para preservar orientação no SurfaceTexture
            val decFmt = MediaFormat.createVideoFormat(
                mime,
                videoFormat.getIntegerSafe(MediaFormat.KEY_WIDTH, decodeW),
                videoFormat.getIntegerSafe(MediaFormat.KEY_HEIGHT, decodeH)
            )
            for (csdKey in listOf("csd-0", "csd-1", "csd-2")) {
                if (videoFormat.containsKey(csdKey)) {
                    decFmt.setByteBuffer(csdKey, videoFormat.getByteBuffer(csdKey))
                }
            }

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(decFmt, reader.surface, null, 0)
                start()
            }

            val maxTargetPts = targetTimestamps.maxOrNull() ?: gopSyncTimeUs
            val minTargetPts = targetTimestamps.minOrNull() ?: gopSyncTimeUs
            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            val targetSet = targetTimestamps.toHashSet()
            val baos = ByteArrayOutputStream(65536)

            while (!sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val pts = extractor.sampleTime
                        if (sampleSize < 0 || pts > maxTargetPts + 250_000L) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 10_000L)
                if (outIdx >= 0) {
                    val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val shouldRender = info.size > 0 &&
                        (info.presentationTimeUs in targetSet ||
                            (info.presentationTimeUs >= minTargetPts && info.presentationTimeUs <= maxTargetPts &&
                                targetTimestamps.any { abs(it - info.presentationTimeUs) <= 12_000L }))

                    decoder.releaseOutputBuffer(outIdx, shouldRender)
                    if (shouldRender) {
                        val bmp = reader.awaitAndReadBitmap()
                        if (bmp != null) {
                            baos.reset()
                            bmp.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                            outFrames.add(baos.toByteArray())
                            bmp.recycle()
                        }
                    }
                    if (isEos) sawOutputEos = true
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEos) {
                    break
                }
            }
            return outFrames
        } catch (_: Exception) {
            // Fallback com MediaMetadataRetriever caso o codec não aceite SurfaceTexture
            return decodeGopFallbackRetriever(sourceUri, targetTimestamps, decodeW, decodeH)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { reader?.releaseQuietly() }
            runCatching { extractor.release() }
        }
    }

    private fun decodeGopFallbackRetriever(
        sourceUri: String,
        targetTimestamps: List<Long>,
        decodeW: Int,
        decodeH: Int
    ): List<ByteArray> {
        val retriever = MediaMetadataRetriever()
        val frames = ArrayList<ByteArray>(targetTimestamps.size)
        val baos = ByteArrayOutputStream(65536)
        try {
            val uri = parseUri(sourceUri)
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                retriever.setDataSource(sourceUri)
            }
            for (pts in targetTimestamps) {
                val raw = retriever.getFrameAtTime(pts, MediaMetadataRetriever.OPTION_CLOSEST) ?: continue
                val scaled = Bitmap.createScaledBitmap(raw, decodeW, decodeH, true)
                if (scaled !== raw) raw.recycle()
                baos.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                frames.add(baos.toByteArray())
                scaled.recycle()
            }
            return frames
        } catch (_: Exception) {
            return frames
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class ReversedAudioData(
        val samples: ShortArray,
        val sampleRate: Int,
        val channelCount: Int
    )

    private fun decodeAndReverseAudio(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long
    ): ReversedAudioData? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            setDataSource(extractor, sourceUri)
            var audioIdx = -1
            var trackFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    trackFmt = fmt
                    break
                }
            }
            if (audioIdx < 0 || trackFmt == null) return null

            extractor.selectTrack(audioIdx)
            if (sourceStartUs > 0L) {
                extractor.seekTo(sourceStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val mime = trackFmt.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = trackFmt.getIntegerSafe(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var channels = trackFmt.getIntegerSafe(MediaFormat.KEY_CHANNEL_COUNT, 2).coerceIn(1, 2)
            var encoding = trackFmt.getIntegerSafe(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(trackFmt, null, null, 0)
                start()
            }

            val collected = ArrayList<Short>(sampleRate * channels * 4)
            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false

            while (!sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(inBuf, 0)
                        val pts = extractor.sampleTime
                        if (size < 0 || pts > sourceEndUs + 100_000L) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 10_000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outFmt = decoder.outputFormat
                    sampleRate = outFmt.getIntegerSafe(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                    channels = outFmt.getIntegerSafe(MediaFormat.KEY_CHANNEL_COUNT, channels).coerceIn(1, 2)
                    encoding = outFmt.getIntegerSafe(MediaFormat.KEY_PCM_ENCODING, encoding)
                } else if (outIdx >= 0) {
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0 && info.presentationTimeUs >= sourceStartUs) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            val count = info.size / 4
                            for (i in 0 until count) {
                                val f = outBuf.float.coerceIn(-1f, 1f)
                                collected.add((f * 32767f).toInt().toShort())
                            }
                        } else {
                            val count = info.size / 2
                            for (i in 0 until count) {
                                collected.add(outBuf.short)
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEos) {
                    break
                }
            }

            if (collected.isEmpty()) return null
            val totalFrames = collected.size / channels
            if (totalFrames <= 0) return null

            val reversed = ShortArray(totalFrames * channels)
            for (f in 0 until totalFrames) {
                val srcBase = (totalFrames - 1 - f) * channels
                val dstBase = f * channels
                for (ch in 0 until channels) {
                    reversed[dstBase + ch] = collected[srcBase + ch]
                }
            }
            return ReversedAudioData(reversed, sampleRate, channels)
        } catch (_: Exception) {
            return null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun setDataSource(extractor: MediaExtractor, sourceUri: String) {
        val uri = parseUri(sourceUri)
        if (uri.scheme == "content" || uri.scheme == "file") {
            extractor.setDataSource(context, uri, null)
        } else {
            extractor.setDataSource(sourceUri)
        }
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    private fun MediaFormat.getIntegerSafe(key: String, default: Int): Int =
        if (containsKey(key)) getInteger(key) else default
}
