package br.com.fpagency.fpedit.data.media

import android.content.ContentValues
import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class AudioOutputFormat(
    val id: String,
    val label: String,
    val codecBadge: String,
    val extension: String,
    val mimeType: String,
    val description: String,
    val supportsBitrateSelection: Boolean,
    val bitrateOptionsKbps: List<Int>,
    val defaultBitrateKbps: Int,
    val supportedSampleRates: List<Int>,
    val defaultSampleRate: Int,
    val supportsStereo: Boolean
) {
    M4A_AAC(
        id = "m4a_aac",
        label = "M4A (AAC)",
        codecBadge = "AAC-LC",
        extension = "m4a",
        mimeType = "audio/mp4",
        description = "Compatível com quase todos os apps e dispositivos",
        supportsBitrateSelection = true,
        bitrateOptionsKbps = listOf(128, 192, 256, 320),
        defaultBitrateKbps = 192,
        supportedSampleRates = listOf(44100, 48000),
        defaultSampleRate = 44100,
        supportsStereo = true
    ),
    AAC_ADTS(
        id = "aac_adts",
        label = "AAC",
        codecBadge = "ADTS",
        extension = "aac",
        mimeType = "audio/aac",
        description = "Fluxo AAC puro, leve e direto para reprodução",
        supportsBitrateSelection = true,
        bitrateOptionsKbps = listOf(128, 192, 256, 320),
        defaultBitrateKbps = 192,
        supportedSampleRates = listOf(44100, 48000),
        defaultSampleRate = 44100,
        supportsStereo = true
    ),
    OGG_OPUS(
        id = "ogg_opus",
        label = "OGG (Opus)",
        codecBadge = "Opus",
        extension = "ogg",
        mimeType = "audio/ogg",
        description = "Alta eficiência moderna com arquivos menores",
        supportsBitrateSelection = true,
        bitrateOptionsKbps = listOf(64, 96, 128, 192),
        defaultBitrateKbps = 128,
        supportedSampleRates = listOf(16000, 24000, 48000),
        defaultSampleRate = 48000,
        supportsStereo = true
    ),
    FLAC(
        id = "flac",
        label = "FLAC",
        codecBadge = "Lossless",
        extension = "flac",
        mimeType = "audio/flac",
        description = "Qualidade de estúdio sem perdas com compressão",
        supportsBitrateSelection = false,
        bitrateOptionsKbps = emptyList(),
        defaultBitrateKbps = 0,
        supportedSampleRates = listOf(44100, 48000),
        defaultSampleRate = 44100,
        supportsStereo = true
    ),
    WAV_PCM(
        id = "wav_pcm",
        label = "WAV",
        codecBadge = "PCM 16-bit",
        extension = "wav",
        mimeType = "audio/wav",
        description = "Áudio bruto sem compressão para edição e DAWs",
        supportsBitrateSelection = false,
        bitrateOptionsKbps = emptyList(),
        defaultBitrateKbps = 0,
        supportedSampleRates = listOf(44100, 48000),
        defaultSampleRate = 44100,
        supportsStereo = true
    ),
    AMR_WB(
        id = "amr_wb",
        label = "AMR-WB",
        codecBadge = "Voz HD",
        extension = "amr",
        mimeType = "audio/amr-wb",
        description = "Formato ultracompacto otimizado para voz e fala",
        supportsBitrateSelection = false,
        bitrateOptionsKbps = listOf(24),
        defaultBitrateKbps = 24,
        supportedSampleRates = listOf(16000),
        defaultSampleRate = 16000,
        supportsStereo = false
    )
}

data class AudioConversionSegment(
    val uriString: String,
    val startUs: Long = 0L,
    val endUs: Long = Long.MAX_VALUE
)

data class AudioConversionRequest(
    val segments: List<AudioConversionSegment>,
    val outputBaseName: String,
    val format: AudioOutputFormat,
    val bitrateKbps: Int = format.defaultBitrateKbps,
    val sampleRate: Int = format.defaultSampleRate,
    val channelCount: Int = if (format.supportsStereo) 2 else 1
)

sealed interface AudioConversionResult {
    data class Success(
        val outputUri: String,
        val displayName: String,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val format: AudioOutputFormat,
        val bitrateKbps: Int,
        val sampleRate: Int,
        val channelCount: Int
    ) : AudioConversionResult

    data class Failure(
        val message: String
    ) : AudioConversionResult
}

interface VideoToAudioConverter {
    suspend fun convert(
        request: AudioConversionRequest,
        onProgress: (progress: Float, statusMessage: String) -> Unit
    ): AudioConversionResult
}

@Singleton
class AndroidVideoToAudioConverter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) : VideoToAudioConverter {

    override suspend fun convert(
        request: AudioConversionRequest,
        onProgress: (progress: Float, statusMessage: String) -> Unit
    ): AudioConversionResult = withContext(Dispatchers.IO) {
        if (request.segments.isEmpty()) {
            return@withContext AudioConversionResult.Failure("Nenhum vídeo selecionado para conversão.")
        }

        val targetSampleRate = if (request.sampleRate in request.format.supportedSampleRates) {
            request.sampleRate
        } else {
            request.format.defaultSampleRate
        }
        val targetChannels = if (request.format.supportsStereo) {
            request.channelCount.coerceIn(1, 2)
        } else {
            1
        }
        val targetBitrateKbps = when {
            request.format == AudioOutputFormat.AMR_WB -> 24
            request.format.supportsBitrateSelection -> request.bitrateKbps.coerceIn(32, 512)
            else -> 0
        }

        val cleanBase = request.outputBaseName
            .trim()
            .substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "FPEdit_Audio" }
        val displayName = "${cleanBase}_${System.currentTimeMillis()}.${request.format.extension}"
        val tempFile = File(context.cacheDir, "conv_${System.nanoTime()}.${request.format.extension}")

        try {
            onProgress(0.02f, "Preparando codificador ${request.format.label}...")

            val totalFrames = encodeSegmentsToFile(
                segments = request.segments,
                tempFile = tempFile,
                format = request.format,
                targetSampleRate = targetSampleRate,
                targetChannels = targetChannels,
                targetBitrateKbps = targetBitrateKbps,
                onProgress = onProgress
            )

            currentCoroutineContext().ensureActive()

            if (!tempFile.exists() || tempFile.length() <= 0L || totalFrames <= 0L) {
                return@withContext AudioConversionResult.Failure(
                    "Não foi possível extrair áudio válido deste vídeo."
                )
            }

            onProgress(0.96f, "Salvando áudio em Música/FPEdit...")
            val savedUri = saveAudioToMediaStore(
                sourceFile = tempFile,
                displayName = displayName,
                mimeType = request.format.mimeType
            )

            val durationMs = (totalFrames * 1000L) / targetSampleRate
            val fileSize = tempFile.length()
            val effectiveBitrate = if (targetBitrateKbps > 0) {
                targetBitrateKbps
            } else if (durationMs > 0L) {
                ((fileSize * 8L) / durationMs).toInt().coerceAtLeast(1)
            } else {
                0
            }

            onProgress(1.0f, "Conversão concluída!")
            AudioConversionResult.Success(
                outputUri = savedUri,
                displayName = displayName,
                fileSizeBytes = fileSize,
                durationMs = durationMs,
                format = request.format,
                bitrateKbps = effectiveBitrate,
                sampleRate = targetSampleRate,
                channelCount = targetChannels
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: NoAudioTrackException) {
            AudioConversionResult.Failure(e.message ?: "Este vídeo não possui faixa de áudio.")
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao converter vídeo para ${request.format.label}", e)
            AudioConversionResult.Failure(
                "Erro ao codificar em ${request.format.label}: ${e.localizedMessage ?: "formato não suportado neste dispositivo."}"
            )
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private suspend fun encodeSegmentsToFile(
        segments: List<AudioConversionSegment>,
        tempFile: File,
        format: AudioOutputFormat,
        targetSampleRate: Int,
        targetChannels: Int,
        targetBitrateKbps: Int,
        onProgress: (Float, String) -> Unit
    ): Long {
        val sink = createAudioSink(
            outputFile = tempFile,
            format = format,
            sampleRate = targetSampleRate,
            channelCount = targetChannels,
            bitrateKbps = targetBitrateKbps
        )

        var totalTargetFrames = 0L
        var hadAudioTrack = false
        val hintSession = hardwareAccelerationManager.startHintSessionForCurrentThread(targetDurationMs = 16L)
        try {
            for ((index, seg) in segments.withIndex()) {
                currentCoroutineContext().ensureActive()
                val segStartNs = System.nanoTime()
                val segFrames = decodeSegmentAndFeedSink(
                    segment = seg,
                    segmentIndex = index,
                    totalSegments = segments.size,
                    targetSampleRate = targetSampleRate,
                    targetChannels = targetChannels,
                    existingFrames = totalTargetFrames,
                    sink = sink,
                    onProgress = onProgress
                )
                hintSession?.let { s ->
                    runCatching { s.reportActualWorkDuration((System.nanoTime() - segStartNs).coerceAtLeast(1L)) }
                }
                if (segFrames >= 0L) {
                    hadAudioTrack = true
                    totalTargetFrames += segFrames
                }
            }

            if (!hadAudioTrack) {
                throw NoAudioTrackException("Este vídeo não possui faixa de áudio para converter.")
            }

            onProgress(0.92f, "Finalizando arquivo ${format.extension.uppercase()}...")
            sink.finish()
            return totalTargetFrames
        } finally {
            runCatching { hintSession?.close() }
            sink.closeQuietly()
        }
    }

    private suspend fun decodeSegmentAndFeedSink(
        segment: AudioConversionSegment,
        segmentIndex: Int,
        totalSegments: Int,
        targetSampleRate: Int,
        targetChannels: Int,
        existingFrames: Long,
        sink: AudioSink,
        onProgress: (Float, String) -> Unit
    ): Long {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            val uri = Uri.parse(segment.uriString)
            if (uri.scheme == "content" || uri.scheme == "file") {
                extractor.setDataSource(context, uri, null)
            } else {
                extractor.setDataSource(segment.uriString)
            }

            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }

            if (audioTrackIndex < 0 || trackFormat == null) {
                return -1L
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: return -1L
            val trackDurationUs = trackFormat.getLongOrDefault(MediaFormat.KEY_DURATION, 0L)
            var inputSampleRate = trackFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, targetSampleRate)
            var inputChannels = trackFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 2)
            var pcmEncoding = trackFormat.getIntegerOrDefault(
                MediaFormat.KEY_PCM_ENCODING,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val startUs = segment.startUs.coerceAtLeast(0L)
            val endUs = when {
                segment.endUs > startUs && segment.endUs != Long.MAX_VALUE -> segment.endUs
                trackDurationUs > startUs -> trackDurationUs
                else -> Long.MAX_VALUE
            }

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(trackFormat, null, null, 0)
            decoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false
            var segmentFrames = 0L
            val resampler = StreamingPcmResampler(
                targetSampleRate = targetSampleRate,
                targetChannels = targetChannels
            )
            val effectiveSpanUs = if (endUs != Long.MAX_VALUE && endUs > startUs) {
                (endUs - startUs).coerceAtLeast(1L)
            } else {
                trackDurationUs.coerceAtLeast(1_000_000L)
            }
            var lastReportedPct = -1

            while (!sawOutputEOS) {
                currentCoroutineContext().ensureActive()

                if (!sawInputEOS) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTime = extractor.sampleTime
                            if (sampleSize < 0 || (endUs != Long.MAX_VALUE && sampleTime > endUs)) {
                                decoder.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                sawInputEOS = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = decoder.outputFormat
                    inputSampleRate = newFmt.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, inputSampleRate)
                    inputChannels = newFmt.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, inputChannels)
                    pcmEncoding = newFmt.getIntegerOrDefault(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                } else if (outIdx >= 0) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= startUs) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val resampled = resampler.process(
                            buffer = outBuf,
                            inputSampleRate = inputSampleRate,
                            inputChannels = inputChannels,
                            pcmEncoding = pcmEncoding
                        )
                        if (resampled.isNotEmpty()) {
                            val frames = resampled.size / targetChannels
                            val ptsUs = ((existingFrames + segmentFrames) * 1_000_000L) / targetSampleRate
                            sink.writePcm(resampled, ptsUs)
                            segmentFrames += frames
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)

                    val segRatio = ((bufferInfo.presentationTimeUs - startUs).toFloat() / effectiveSpanUs.toFloat())
                        .coerceIn(0f, 1f)
                    val totalRatio = ((segmentIndex + segRatio) / totalSegments.toFloat())
                        .coerceIn(0f, 1f)
                    val uiProgress = 0.05f + totalRatio * 0.85f
                    val pct = (uiProgress * 100).toInt()
                    if (pct > lastReportedPct) {
                        lastReportedPct = pct
                        onProgress(uiProgress, "Convertendo áudio... $pct%")
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEOS) {
                    break
                }
            }
            return segmentFrames
        } finally {
            try { decoder?.stop() } catch (_: Exception) {}
            try { decoder?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    private fun createAudioSink(
        outputFile: File,
        format: AudioOutputFormat,
        sampleRate: Int,
        channelCount: Int,
        bitrateKbps: Int
    ): AudioSink {
        return when (format) {
            AudioOutputFormat.WAV_PCM -> WavFileSink(
                outputFile = outputFile,
                sampleRate = sampleRate,
                channelCount = channelCount
            )
            AudioOutputFormat.M4A_AAC -> MediaCodecMuxerSink(
                outputFile = outputFile,
                encoderMime = MediaFormat.MIMETYPE_AUDIO_AAC,
                muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                sampleRate = sampleRate,
                channelCount = channelCount,
                bitrateBps = bitrateKbps * 1000,
                aacProfile = MediaCodecInfo.CodecProfileLevel.AACObjectLC
            )
            AudioOutputFormat.OGG_OPUS -> MediaCodecMuxerSink(
                outputFile = outputFile,
                encoderMime = MediaFormat.MIMETYPE_AUDIO_OPUS,
                muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG,
                sampleRate = sampleRate,
                channelCount = channelCount,
                bitrateBps = bitrateKbps * 1000
            )
            AudioOutputFormat.AAC_ADTS -> AacAdtsFileSink(
                outputFile = outputFile,
                sampleRate = sampleRate,
                channelCount = channelCount,
                bitrateBps = bitrateKbps * 1000
            )
            AudioOutputFormat.FLAC -> RawCodecStreamSink(
                outputFile = outputFile,
                encoderMime = MediaFormat.MIMETYPE_AUDIO_FLAC,
                sampleRate = sampleRate,
                channelCount = channelCount,
                bitrateBps = 0,
                flacCompressionLevel = 5,
                fileHeader = null,
                writeCodecConfig = true,
                patchFlacTotalSamples = true
            )
            AudioOutputFormat.AMR_WB -> RawCodecStreamSink(
                outputFile = outputFile,
                encoderMime = MediaFormat.MIMETYPE_AUDIO_AMR_WB,
                sampleRate = 16000,
                channelCount = 1,
                bitrateBps = 23850,
                flacCompressionLevel = null,
                fileHeader = "#!AMR-WB\n".toByteArray(Charsets.US_ASCII),
                writeCodecConfig = false,
                patchFlacTotalSamples = false
            )
        }
    }

    private fun saveAudioToMediaStore(
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): String {
        val contentValues = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/FPEdit")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: throw IOException("Não foi possível salvar o áudio no armazenamento.")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: throw IOException("Não foi possível abrir o arquivo de áudio de destino.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            return uri.toString()
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private interface AudioSink {
        fun writePcm(samples: ShortArray, ptsUs: Long)
        fun finish()
        fun closeQuietly()
    }

    private class WavFileSink(
        private val outputFile: File,
        private val sampleRate: Int,
        private val channelCount: Int
    ) : AudioSink {
        private val stream = BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024)
        private var dataBytes = 0L
        private var scratchBytes = ByteArray(8192)
        private var scratchBuf = ByteBuffer.wrap(scratchBytes).order(ByteOrder.LITTLE_ENDIAN)

        init {
            // Reserva 44 bytes para cabeçalho RIFF WAVE
            stream.write(ByteArray(44))
        }

        override fun writePcm(samples: ShortArray, ptsUs: Long) {
            val neededBytes = samples.size * 2
            if (scratchBytes.size < neededBytes) {
                scratchBytes = ByteArray(neededBytes)
                scratchBuf = ByteBuffer.wrap(scratchBytes).order(ByteOrder.LITTLE_ENDIAN)
            } else {
                scratchBuf.clear()
            }
            for (s in samples) {
                scratchBuf.putShort(s)
            }
            stream.write(scratchBytes, 0, neededBytes)
            dataBytes += neededBytes.toLong()
        }

        override fun finish() {
            stream.flush()
            stream.close()
            val byteRate = sampleRate * channelCount * 2
            val blockAlign = channelCount * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt((36L + dataBytes).toInt())
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM fmt chunk size
                putShort(1) // PCM format = 1
                putShort(channelCount.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(16) // 16 bits/sample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataBytes.toInt())
            }.array()
            RandomAccessFile(outputFile, "rw").use { raf ->
                raf.seek(0L)
                raf.write(header)
            }
        }

        override fun closeQuietly() {
            try { stream.close() } catch (_: Exception) {}
        }
    }

    private abstract class BaseEncoderSink(
        encoderMime: String,
        protected val sampleRate: Int,
        protected val channelCount: Int,
        bitrateBps: Int,
        aacProfile: Int? = null,
        flacCompressionLevel: Int? = null
    ) : AudioSink {
        protected val encoder: MediaCodec = MediaCodec.createEncoderByType(encoderMime)
        private var encodedFramesTotal = 0L
        private val bufferInfo = MediaCodec.BufferInfo()

        init {
            val format = MediaFormat.createAudioFormat(encoderMime, sampleRate, channelCount).apply {
                if (bitrateBps > 0) {
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
                }
                if (aacProfile != null) {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, aacProfile)
                }
                if (flacCompressionLevel != null) {
                    setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, flacCompressionLevel)
                }
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
            }
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
        }

        private var scratchBytes = ByteArray(8192)
        private var scratchBuf = ByteBuffer.wrap(scratchBytes).order(ByteOrder.LITTLE_ENDIAN)

        override fun writePcm(samples: ShortArray, ptsUs: Long) {
            val neededBytes = samples.size * 2
            if (scratchBytes.size < neededBytes) {
                scratchBytes = ByteArray(neededBytes)
                scratchBuf = ByteBuffer.wrap(scratchBytes).order(ByteOrder.LITTLE_ENDIAN)
            } else {
                scratchBuf.clear()
            }
            scratchBuf.asShortBuffer().put(samples)
            var offset = 0
            while (offset < neededBytes) {
                val inIdx = encoder.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val inBuf = encoder.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        inBuf.clear()
                        val chunk = (neededBytes - offset).coerceAtMost(inBuf.remaining())
                        inBuf.put(scratchBytes, offset, chunk)
                        val chunkFrames = chunk / (2 * channelCount)
                        val chunkPtsUs = (encodedFramesTotal * 1_000_000L) / sampleRate
                        encoder.queueInputBuffer(inIdx, 0, chunk, chunkPtsUs, 0)
                        encodedFramesTotal += chunkFrames
                        offset += chunk
                    }
                }
                drainEncoder(endOfStream = false)
            }
        }

        override fun finish() {
            var queuedEos = false
            while (!queuedEos) {
                val inIdx = encoder.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val eosPtsUs = (encodedFramesTotal * 1_000_000L) / sampleRate
                    encoder.queueInputBuffer(
                        inIdx,
                        0,
                        0,
                        eosPtsUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                    queuedEos = true
                } else {
                    drainEncoder(endOfStream = false)
                }
            }
            drainEncoder(endOfStream = true)
            onFinished()
        }

        private fun drainEncoder(endOfStream: Boolean) {
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        onOutputFormatChanged(encoder.outputFormat)
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            onEncodedBuffer(outBuf, bufferInfo)
                        }
                        val eos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        encoder.releaseOutputBuffer(outIdx, false)
                        if (eos) break
                    }
                }
            }
        }

        protected open fun onOutputFormatChanged(newFormat: MediaFormat) {}
        protected abstract fun onEncodedBuffer(buffer: ByteBuffer, info: MediaCodec.BufferInfo)
        protected open fun onFinished() {}

        override fun closeQuietly() {
            try { encoder.stop() } catch (_: Exception) {}
            try { encoder.release() } catch (_: Exception) {}
        }
    }

    private class MediaCodecMuxerSink(
        outputFile: File,
        encoderMime: String,
        muxerFormat: Int,
        sampleRate: Int,
        channelCount: Int,
        bitrateBps: Int,
        aacProfile: Int? = null
    ) : BaseEncoderSink(
        encoderMime = encoderMime,
        sampleRate = sampleRate,
        channelCount = channelCount,
        bitrateBps = bitrateBps,
        aacProfile = aacProfile
    ) {
        private val muxer = MediaMuxer(outputFile.absolutePath, muxerFormat)
        private var trackIndex = -1
        private var muxerStarted = false

        override fun onOutputFormatChanged(newFormat: MediaFormat) {
            if (!muxerStarted) {
                trackIndex = muxer.addTrack(newFormat)
                muxer.start()
                muxerStarted = true
            }
        }

        override fun onEncodedBuffer(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) return
            if (!muxerStarted) {
                trackIndex = muxer.addTrack(encoder.outputFormat)
                muxer.start()
                muxerStarted = true
            }
            if (trackIndex >= 0) {
                muxer.writeSampleData(trackIndex, buffer, info)
            }
        }

        override fun onFinished() {
            if (muxerStarted) {
                try { muxer.stop() } catch (_: Exception) {}
            }
        }

        override fun closeQuietly() {
            super.closeQuietly()
            try { muxer.release() } catch (_: Exception) {}
        }
    }

    private class AacAdtsFileSink(
        outputFile: File,
        sampleRate: Int,
        channelCount: Int,
        bitrateBps: Int
    ) : BaseEncoderSink(
        encoderMime = MediaFormat.MIMETYPE_AUDIO_AAC,
        sampleRate = sampleRate,
        channelCount = channelCount,
        bitrateBps = bitrateBps,
        aacProfile = MediaCodecInfo.CodecProfileLevel.AACObjectLC
    ) {
        private val stream = BufferedOutputStream(FileOutputStream(outputFile), 32 * 1024)
        private val freqIdx = adtsFreqIndex(sampleRate)

        override fun onEncodedBuffer(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) return
            val payloadSize = buffer.remaining()
            if (payloadSize <= 0) return
            val packetLen = payloadSize + 7
            val header = byteArrayOf(
                0xFF.toByte(),
                0xF1.toByte(),
                ((1 shl 6) or (freqIdx shl 2) or (channelCount shr 2)).toByte(),
                (((channelCount and 3) shl 6) or (packetLen shr 11)).toByte(),
                ((packetLen and 0x7FF) shr 3).toByte(),
                (((packetLen and 7) shl 5) or 0x1F).toByte(),
                0xFC.toByte()
            )
            stream.write(header)
            val data = ByteArray(payloadSize)
            buffer.get(data)
            stream.write(data)
        }

        override fun onFinished() {
            stream.flush()
            stream.close()
        }

        override fun closeQuietly() {
            super.closeQuietly()
            try { stream.close() } catch (_: Exception) {}
        }
    }

    private class RawCodecStreamSink(
        private val outputFile: File,
        encoderMime: String,
        sampleRate: Int,
        channelCount: Int,
        bitrateBps: Int,
        flacCompressionLevel: Int?,
        fileHeader: ByteArray?,
        private val writeCodecConfig: Boolean,
        private val patchFlacTotalSamples: Boolean = false
    ) : BaseEncoderSink(
        encoderMime = encoderMime,
        sampleRate = sampleRate,
        channelCount = channelCount,
        bitrateBps = bitrateBps,
        flacCompressionLevel = flacCompressionLevel
    ) {
        private val stream = BufferedOutputStream(FileOutputStream(outputFile), 32 * 1024)
        private var inputFrameCount = 0L

        init {
            if (fileHeader != null) {
                stream.write(fileHeader)
            }
        }

        override fun writePcm(samples: ShortArray, ptsUs: Long) {
            inputFrameCount += (samples.size / channelCount)
            super.writePcm(samples, ptsUs)
        }

        override fun onEncodedBuffer(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
            val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
            if (isConfig && !writeCodecConfig) return
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            if (data.isNotEmpty()) {
                stream.write(data)
            }
        }

        override fun onFinished() {
            stream.flush()
            stream.close()
            if (patchFlacTotalSamples && inputFrameCount > 0L && outputFile.length() >= 42L) {
                try {
                    RandomAccessFile(outputFile, "rw").use { raf ->
                        val magic = ByteArray(4)
                        raf.seek(0L)
                        raf.readFully(magic)
                        if (String(magic, Charsets.US_ASCII) == "fLaC") {
                            raf.seek(18L)
                            val packed = raf.readLong()
                            val cleared = packed and (-1L shl 36)
                            val updated = cleared or (inputFrameCount and 0xFFFFFFFFFL)
                            raf.seek(18L)
                            raf.writeLong(updated)
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        override fun closeQuietly() {
            super.closeQuietly()
            try { stream.close() } catch (_: Exception) {}
        }
    }

    private class StreamingPcmResampler(
        private val targetSampleRate: Int,
        private val targetChannels: Int
    ) {
        fun process(
            buffer: ByteBuffer,
            inputSampleRate: Int,
            inputChannels: Int,
            pcmEncoding: Int
        ): ShortArray {
            val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            val srcChannels = inputChannels.coerceAtLeast(1)
            val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
            val bytesPerSample = if (isFloat) 4 else 2
            val srcFrames = dup.remaining() / (bytesPerSample * srcChannels)
            if (srcFrames <= 0) return ShortArray(0)

            val srcInterleaved = ShortArray(srcFrames * targetChannels)
            for (i in 0 until srcFrames) {
                if (srcChannels == 1) {
                    val sample = readSampleAsShort(dup, isFloat)
                    if (targetChannels == 1) {
                        srcInterleaved[i] = sample
                    } else {
                        srcInterleaved[i * 2] = sample
                        srcInterleaved[i * 2 + 1] = sample
                    }
                } else {
                    val left = readSampleAsShort(dup, isFloat)
                    val right = readSampleAsShort(dup, isFloat)
                    var extraSum = 0.0
                    repeat((srcChannels - 2).coerceAtLeast(0)) {
                        extraSum += readSampleAsShort(dup, isFloat).toDouble()
                    }
                    if (targetChannels == 1) {
                        val avg = (left.toDouble() + right.toDouble() + extraSum) / srcChannels
                        srcInterleaved[i] = avg.roundToInt().coerceIn(-32767, 32767).toShort()
                    } else {
                        srcInterleaved[i * 2] = left
                        srcInterleaved[i * 2 + 1] = right
                    }
                }
            }

            if (inputSampleRate == targetSampleRate) {
                return srcInterleaved
            }

            val ratio = inputSampleRate.toDouble() / targetSampleRate.toDouble()
            val outFrames = (srcFrames / ratio).toInt().coerceAtLeast(1)
            val out = ShortArray(outFrames * targetChannels)
            for (i in 0 until outFrames) {
                val srcPos = i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
                val idx1 = (idx0 + 1).coerceAtMost(srcFrames - 1)
                val frac = srcPos - idx0
                for (c in 0 until targetChannels) {
                    val s0 = srcInterleaved[idx0 * targetChannels + c]
                    val s1 = srcInterleaved[idx1 * targetChannels + c]
                    val interp = s0 * (1.0 - frac) + s1 * frac
                    out[i * targetChannels + c] = interp.roundToInt().coerceIn(-32767, 32767).toShort()
                }
            }
            return out
        }

        private fun readSampleAsShort(buf: ByteBuffer, isFloat: Boolean): Short {
            return if (isFloat) {
                (buf.float.coerceIn(-1f, 1f) * 32767.0).roundToInt().coerceIn(-32767, 32767).toShort()
            } else {
                buf.short
            }
        }
    }

    private class NoAudioTrackException(message: String) : IllegalStateException(message)

    companion object {
        private const val TAG = "VideoToAudioConverter"

        private fun adtsFreqIndex(sampleRate: Int): Int = when (sampleRate) {
            96000 -> 0
            88200 -> 1
            64000 -> 2
            48000 -> 3
            44100 -> 4
            32000 -> 5
            24000 -> 6
            22050 -> 7
            16000 -> 8
            12000 -> 9
            11025 -> 10
            8000 -> 11
            else -> 4
        }

        private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
            return if (containsKey(key)) getInteger(key) else default
        }

        private fun MediaFormat.getLongOrDefault(key: String, default: Long): Long {
            return if (containsKey(key)) getLong(key) else default
        }
    }
}
