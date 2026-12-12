package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

data class TranscribedWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val confidence: Double = 1.0
)

data class TranscribedSegment(
    val text: String,
    val words: List<TranscribedWord>,
    val startMs: Long,
    val endMs: Long
)

enum class TranscriptionStatus {
    SUCCESS,
    NO_SPEECH,
    PERMISSION_DENIED,
    ENGINE_UNAVAILABLE,
    NETWORK_OR_MODEL_UNAVAILABLE
}

data class TranscriptionOutput(
    val segments: List<TranscribedSegment> = emptyList(),
    val vadWindowsMs: List<Pair<Long, Long>> = emptyList(),
    val durationMs: Long = 0L,
    val detectedLanguage: String? = null,
    val status: TranscriptionStatus,
    val errorMessage: String? = null
)

interface SpeechTranscriber {
    suspend fun transcribeClip(
        uriString: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        languageTag: String?,
        onProgress: (String) -> Unit = {}
    ): TranscriptionOutput
}

@Singleton
class AndroidSpeechTranscriber @Inject constructor(
    @param:ApplicationContext private val context: Context
) : SpeechTranscriber {

    private enum class VoskLang(
        val key: String,
        val bcp47: String,
        val label: String,
        val modelUrl: String
    ) {
        PT(
            key = "pt",
            bcp47 = "pt-BR",
            label = "Português",
            modelUrl = "https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip"
        ),
        EN_US(
            key = "en-us",
            bcp47 = "en-US",
            label = "Inglês",
            modelUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
        ),
        ES(
            key = "es",
            bcp47 = "es-ES",
            label = "Espanhol",
            modelUrl = "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip"
        );

        companion object {
            fun fromTag(tag: String?): VoskLang? {
                if (tag.isNullOrBlank()) return null
                val lower = tag.lowercase(Locale.ROOT)
                return when {
                    lower.startsWith("pt") -> PT
                    lower.startsWith("en") -> EN_US
                    lower.startsWith("es") -> ES
                    else -> null
                }
            }
        }
    }

    private data class DecodedAudio(
        val pcm16kMono: ByteArray,
        val durationMs: Long,
        val vadWindowsMs: List<Pair<Long, Long>>
    )

    private val modelMutex = Mutex()
    private val loadedModels = mutableMapOf<String, Model>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    init {
        try {
            LibVosk.setLogLevel(LogLevel.WARNINGS)
        } catch (_: Throwable) {
        }
    }

    override suspend fun transcribeClip(
        uriString: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        languageTag: String?,
        onProgress: (String) -> Unit
    ): TranscriptionOutput = withContext(Dispatchers.IO) {
        onProgress("Extraindo áudio do clipe...")
        val decoded = decodeTo16kMonoPcm(uriString, sourceStartUs, sourceEndUs)
        if (decoded == null || decoded.pcm16kMono.isEmpty() || decoded.durationMs <= 0L) {
            return@withContext TranscriptionOutput(
                status = TranscriptionStatus.NO_SPEECH,
                errorMessage = "Nenhuma faixa de áudio encontrada neste clipe."
            )
        }

        val explicitLang = VoskLang.fromTag(languageTag)
        if (explicitLang != null) {
            val model = ensureModelLoaded(explicitLang, onProgress)
                ?: return@withContext TranscriptionOutput(
                    vadWindowsMs = decoded.vadWindowsMs,
                    durationMs = decoded.durationMs,
                    status = TranscriptionStatus.NETWORK_OR_MODEL_UNAVAILABLE,
                    errorMessage = "Sem conexão para baixar o pacote de voz (${explicitLang.label}) na primeira utilização."
                )

            onProgress("Transcrevendo áudio (${explicitLang.label})...")
            val segments = transcribeWithVosk(model, decoded.pcm16kMono, explicitLang)
            if (segments.isEmpty()) {
                return@withContext TranscriptionOutput(
                    vadWindowsMs = decoded.vadWindowsMs,
                    durationMs = decoded.durationMs,
                    detectedLanguage = explicitLang.bcp47,
                    status = TranscriptionStatus.NO_SPEECH,
                    errorMessage = "Nenhuma fala clara detectada em ${explicitLang.label}."
                )
            }
            return@withContext TranscriptionOutput(
                segments = segments,
                vadWindowsMs = decoded.vadWindowsMs,
                durationMs = decoded.durationMs,
                detectedLanguage = explicitLang.bcp47,
                status = TranscriptionStatus.SUCCESS
            )
        }

        // Detectar automaticamente entre Português e Inglês usando uma amostra real de fala
        val candidates = listOf(VoskLang.PT, VoskLang.EN_US)
        val probeSlice = extractProbePcm(decoded)
        var bestLang: VoskLang? = null
        var bestModel: Model? = null
        var bestScore = -1.0

        for (lang in candidates) {
            val model = ensureModelLoaded(lang, onProgress) ?: continue
            onProgress("Analisando idioma (${lang.label})...")
            val probeSegs = transcribeWithVosk(model, probeSlice, lang)
            val score = scoreTranscription(probeSegs)
            Log.d(TAG, "Auto-detect probe lang=${lang.key} words=${probeSegs.sumOf { it.words.size }} score=$score")
            if (score > bestScore) {
                bestScore = score
                bestLang = lang
                bestModel = model
            }
        }

        if (bestModel == null || bestLang == null) {
            return@withContext TranscriptionOutput(
                vadWindowsMs = decoded.vadWindowsMs,
                durationMs = decoded.durationMs,
                status = TranscriptionStatus.NETWORK_OR_MODEL_UNAVAILABLE,
                errorMessage = "Conecte-se à internet uma vez para baixar os modelos de voz offline."
            )
        }

        onProgress("Transcrevendo áudio (${bestLang.label})...")
        val finalSegments = transcribeWithVosk(bestModel, decoded.pcm16kMono, bestLang)
        if (finalSegments.isEmpty()) {
            return@withContext TranscriptionOutput(
                vadWindowsMs = decoded.vadWindowsMs,
                durationMs = decoded.durationMs,
                detectedLanguage = bestLang.bcp47,
                status = TranscriptionStatus.NO_SPEECH,
                errorMessage = "Nenhuma fala clara foi detectada neste áudio."
            )
        }

        TranscriptionOutput(
            segments = finalSegments,
            vadWindowsMs = decoded.vadWindowsMs,
            durationMs = decoded.durationMs,
            detectedLanguage = bestLang.bcp47,
            status = TranscriptionStatus.SUCCESS
        )
    }

    private suspend fun ensureModelLoaded(
        lang: VoskLang,
        onProgress: (String) -> Unit
    ): Model? = modelMutex.withLock {
        loadedModels[lang.key]?.let { return@withLock it }

        val modelsRoot = File(context.filesDir, "vosk_models").apply { mkdirs() }
        val modelDir = File(modelsRoot, lang.key)
        if (!isValidModelDir(modelDir)) {
            onProgress("Baixando modelo offline (${lang.label})...")
            val ok = downloadAndUnpackModel(lang, modelDir)
            if (!ok || !isValidModelDir(modelDir)) {
                return@withLock null
            }
        }

        return@withLock try {
            val loaded = Model(modelDir.absolutePath)
            loadedModels[lang.key] = loaded
            loaded
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Vosk model ${lang.key}", e)
            modelDir.deleteRecursively()
            null
        }
    }

    private fun isValidModelDir(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        return File(dir, "am/final.mdl").exists() || File(dir, "conf/model.conf").exists()
    }

    private fun downloadAndUnpackModel(lang: VoskLang, targetDir: File): Boolean {
        val parent = targetDir.parentFile ?: return false
        val zipFile = File(parent, "${lang.key}.zip.tmp")
        val unpackTmp = File(parent, "${lang.key}.dir.tmp")
        return try {
            zipFile.delete()
            unpackTmp.deleteRecursively()
            unpackTmp.mkdirs()

            val request = Request.Builder().url(lang.modelUrl).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Model download HTTP ${response.code} for ${lang.modelUrl}")
                    return false
                }
                val body = response.body
                body.byteStream().use { input ->
                    FileOutputStream(zipFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
            }

            unzipStrippingTopFolder(zipFile, unpackTmp)
            if (!isValidModelDir(unpackTmp)) {
                unpackTmp.deleteRecursively()
                return false
            }

            targetDir.deleteRecursively()
            val renamed = unpackTmp.renameTo(targetDir)
            if (!renamed) {
                unpackTmp.copyRecursively(targetDir, overwrite = true)
                unpackTmp.deleteRecursively()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed downloading/unpacking Vosk model ${lang.key}", e)
            unpackTmp.deleteRecursively()
            false
        } finally {
            zipFile.delete()
        }
    }

    private fun unzipStrippingTopFolder(zipFile: File, destDir: File) {
        val destCanonical = destDir.canonicalPath + File.separator
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val rawName = entry.name.replace('\\', '/')
                val stripped = if (rawName.contains('/')) {
                    rawName.substringAfter('/')
                } else {
                    rawName
                }
                if (stripped.isNotEmpty()) {
                    val outFile = File(destDir, stripped)
                    val outCanonical = outFile.canonicalPath
                    if (!outCanonical.startsWith(destCanonical) && outCanonical != destDir.canonicalPath) {
                        throw SecurityException("Invalid zip entry path: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            zis.copyTo(fos, bufferSize = 32 * 1024)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun transcribeWithVosk(
        model: Model,
        pcmBytes: ByteArray,
        lang: VoskLang
    ): List<TranscribedSegment> {
        if (pcmBytes.isEmpty()) return emptyList()
        val segments = mutableListOf<TranscribedSegment>()
        try {
            Recognizer(model, TARGET_SAMPLE_RATE.toFloat()).use { recognizer ->
                recognizer.setWords(true)
                recognizer.setEndpointerMode(Recognizer.EndpointerMode.SHORT)

                val chunkSize = 4096
                var offset = 0
                while (offset < pcmBytes.size) {
                    val len = minOf(chunkSize, pcmBytes.size - offset)
                    val slice = if (offset == 0 && len == pcmBytes.size) {
                        pcmBytes
                    } else {
                        pcmBytes.copyOfRange(offset, offset + len)
                    }
                    if (recognizer.acceptWaveForm(slice, len)) {
                        parseVoskResultJson(recognizer.result, lang)?.let { segments.add(it) }
                    }
                    offset += len
                }
                parseVoskResultJson(recognizer.finalResult, lang)?.let { segments.add(it) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Vosk recognition error for ${lang.key}", e)
        }
        return segments
    }

    private fun parseVoskResultJson(jsonStr: String?, lang: VoskLang): TranscribedSegment? {
        if (jsonStr.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(jsonStr)
            val resultArray = obj.optJSONArray("result")
            if (resultArray != null && resultArray.length() > 0) {
                val words = mutableListOf<TranscribedWord>()
                for (i in 0 until resultArray.length()) {
                    val item = resultArray.optJSONObject(i) ?: continue
                    val rawWord = item.optString("word").trim()
                    if (rawWord.isEmpty() || rawWord == "[unk]") continue
                    val wordText = formatRecognizedWord(rawWord, isSentenceStart = words.isEmpty(), lang = lang)
                    val startMs = (item.optDouble("start", 0.0) * 1000.0).roundToLong().coerceAtLeast(0L)
                    val endMs = (item.optDouble("end", 0.0) * 1000.0).roundToLong()
                        .coerceAtLeast(startMs + 80L)
                    val conf = item.optDouble("conf", 1.0).coerceIn(0.0, 1.0)
                    words.add(
                        TranscribedWord(
                            text = wordText,
                            startMs = startMs,
                            endMs = endMs,
                            confidence = conf
                        )
                    )
                }
                if (words.isNotEmpty()) {
                    return TranscribedSegment(
                        text = words.joinToString(" ") { it.text },
                        words = words,
                        startMs = words.first().startMs,
                        endMs = words.last().endMs
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun formatRecognizedWord(
        rawWord: String,
        isSentenceStart: Boolean,
        lang: VoskLang
    ): String {
        val normalized = if (lang == VoskLang.EN_US) {
            when (rawWord.lowercase(Locale.ROOT)) {
                "i" -> "I"
                "i'm" -> "I'm"
                "i've" -> "I've"
                "i'll" -> "I'll"
                "i'd" -> "I'd"
                else -> rawWord
            }
        } else {
            rawWord
        }
        return if (isSentenceStart) {
            normalized.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
        } else {
            normalized
        }
    }

    private fun extractProbePcm(decoded: DecodedAudio): ByteArray {
        val maxProbeBytes = TARGET_SAMPLE_RATE * 2 * 12 // 12 seconds of 16kHz 16-bit mono
        val startMs = decoded.vadWindowsMs.firstOrNull()?.first ?: 0L
        val startByte = (((startMs * TARGET_SAMPLE_RATE) / 1000L) * 2L)
            .toInt()
            .coerceIn(0, (decoded.pcm16kMono.size - 2).coerceAtLeast(0))
            .let { it - (it % 2) }
        val endByte = minOf(decoded.pcm16kMono.size, startByte + maxProbeBytes)
        return if (startByte < endByte) {
            decoded.pcm16kMono.copyOfRange(startByte, endByte)
        } else {
            decoded.pcm16kMono.copyOfRange(0, minOf(decoded.pcm16kMono.size, maxProbeBytes))
        }
    }

    private fun scoreTranscription(segments: List<TranscribedSegment>): Double {
        val words = segments.flatMap { it.words }
        if (words.isEmpty()) return 0.0
        val weightedConf = words.sumOf { w ->
            val lenFactor = w.text.length.coerceIn(1, 8) / 4.0
            w.confidence * lenFactor
        }
        val shortPenalty = 1.0 + words.count { it.text.length <= 2 } * 0.15
        return weightedConf / shortPenalty
    }

    private fun decodeTo16kMonoPcm(
        uriString: String,
        sourceStartUs: Long,
        sourceEndUs: Long
    ): DecodedAudio? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content" || uri.scheme == "file") {
                extractor.setDataSource(context, uri, null)
            } else {
                extractor.setDataSource(uriString)
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            extractor.seekTo(sourceStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = audioFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var channelCount = audioFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1)
            var pcmEncoding = audioFormat.getIntegerOrDefault(
                MediaFormat.KEY_PCM_ENCODING,
                AudioFormat.ENCODING_PCM_16BIT
            )

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val pcmOut = ByteArrayOutputStream(256 * 1024)
            val vadEnergy = mutableListOf<Pair<Long, Double>>()
            var sawInputEOS = false
            var sawOutputEOS = false
            val effectiveEndUs = if (sourceEndUs > sourceStartUs) sourceEndUs else Long.MAX_VALUE
            val maxDurationUs = minOf(effectiveEndUs, sourceStartUs + 600_000_000L) // cap 10 min per clip
            var totalResampledSamples = 0L

            while (!sawOutputEOS) {
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTime = extractor.sampleTime
                            if (sampleSize < 0 || sampleTime > maxDurationUs) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEOS = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = codec.outputFormat
                    sampleRate = newFmt.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                    channelCount = newFmt.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                    pcmEncoding = newFmt.getIntegerOrDefault(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                } else if (outIdx >= 0) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= sourceStartUs) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val resampled = downmixAndResample16k(outBuf, channelCount, sampleRate, pcmEncoding)
                        if (resampled.isNotEmpty()) {
                            val rms = computeShortRms(resampled)
                            val timeMs = (totalResampledSamples * 1000L) / TARGET_SAMPLE_RATE
                            vadEnergy.add(timeMs to rms)
                            totalResampledSamples += resampled.size
                            val byteBuf = ByteBuffer.allocate(resampled.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                            for (s in resampled) byteBuf.putShort(s)
                            pcmOut.write(byteBuf.array())
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEOS) {
                    break
                }
            }

            val durationMs = (totalResampledSamples * 1000L) / TARGET_SAMPLE_RATE
            val vadWindows = extractVadWindows(vadEnergy)
            DecodedAudio(
                pcm16kMono = pcmOut.toByteArray(),
                durationMs = durationMs,
                vadWindowsMs = vadWindows
            )
        } catch (e: Exception) {
            Log.e(TAG, "Audio decode error for $uriString", e)
            null
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    private fun downmixAndResample16k(
        buffer: ByteBuffer,
        channelCount: Int,
        inputSampleRate: Int,
        pcmEncoding: Int
    ): ShortArray {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val channels = channelCount.coerceAtLeast(1)
        val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val frameCount = dup.remaining() / (bytesPerSample * channels)
        if (frameCount <= 0) return ShortArray(0)

        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0.0
            for (c in 0 until channels) {
                sum += if (isFloat) {
                    (dup.float.coerceIn(-1f, 1f) * 32767.0)
                } else {
                    dup.short.toDouble()
                }
            }
            mono[i] = (sum / channels).roundToInt().coerceIn(-32767, 32767).toShort()
        }

        if (inputSampleRate == TARGET_SAMPLE_RATE) return mono

        val ratio = inputSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
        val outCount = (frameCount / ratio).toInt().coerceAtLeast(1)
        val out = ShortArray(outCount)
        for (i in 0 until outCount) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, frameCount - 1)
            val idx1 = (idx0 + 1).coerceAtMost(frameCount - 1)
            val frac = srcPos - idx0
            val interpolated = mono[idx0] * (1.0 - frac) + mono[idx1] * frac
            out[i] = interpolated.roundToInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun computeShortRms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSq = 0.0
        for (s in samples) {
            val norm = s.toDouble() / 32768.0
            sumSq += norm * norm
        }
        return sqrt(sumSq / samples.size)
    }

    private fun extractVadWindows(energy: List<Pair<Long, Double>>): List<Pair<Long, Long>> {
        if (energy.isEmpty()) return emptyList()
        val avg = energy.map { it.second }.average()
        val threshold = (avg * 0.5).coerceAtLeast(0.01)
        val raw = mutableListOf<Pair<Long, Long>>()
        var start: Long? = null
        var lastActive = 0L
        for ((timeMs, rms) in energy) {
            if (rms >= threshold) {
                if (start == null) start = timeMs
                lastActive = timeMs + 150L
            } else if (start != null && timeMs - lastActive > 350L) {
                if (lastActive - start >= 300L) raw.add(start to lastActive)
                start = null
            }
        }
        if (start != null && lastActive - start >= 300L) {
            raw.add(start to lastActive)
        }
        return raw
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }

    companion object {
        private const val TAG = "SpeechTranscriber"
        private const val TARGET_SAMPLE_RATE = 16_000
    }
}
