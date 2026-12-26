package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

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

    fun releaseCachedModels() {}
}

internal enum class NeuralLang(
    val key: String,
    val bcp47: String,
    val label: String,
    val hasNativePunctuationAndCase: Boolean,
    val modelUrl: String?,
    val tokensUrl: String?,
    val fallbackTarBz2Url: String?
) {
    PT(
        key = "pt_fastconformer_v1",
        bcp47 = "pt-BR",
        label = "Português",
        hasNativePunctuationAndCase = true,
        modelUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-stt_pt_fastconformer_hybrid_large_pc-int8/resolve/main/model.int8.onnx",
        tokensUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-stt_pt_fastconformer_hybrid_large_pc-int8/resolve/main/tokens.txt",
        fallbackTarBz2Url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-stt_pt_fastconformer_hybrid_large_pc-int8.tar.bz2"
    ),
    EN_US(
        key = "en_conformer_v1",
        bcp47 = "en-US",
        label = "Inglês",
        hasNativePunctuationAndCase = false,
        modelUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-ctc-en-conformer-medium/resolve/main/model.int8.onnx",
        tokensUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-ctc-en-conformer-medium/resolve/main/tokens.txt",
        fallbackTarBz2Url = null
    ),
    ES(
        key = "es_fastconformer_v1",
        bcp47 = "es-ES",
        label = "Espanhol",
        hasNativePunctuationAndCase = true,
        modelUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-fast-conformer-ctc-es-1424-int8/resolve/main/model.int8.onnx",
        tokensUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-fast-conformer-ctc-es-1424-int8/resolve/main/tokens.txt",
        fallbackTarBz2Url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-fast-conformer-ctc-es-1424-int8.tar.bz2"
    ),
    FR(
        key = "fr_fastconformer_v1",
        bcp47 = "fr-FR",
        label = "Francês",
        hasNativePunctuationAndCase = false,
        modelUrl = null,
        tokensUrl = null,
        fallbackTarBz2Url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-fast-conformer-ctc-en-de-es-fr-14288-int8.tar.bz2"
    );

    companion object {
        fun fromTag(tag: String?): NeuralLang? {
            if (tag.isNullOrBlank()) return null
            val lower = tag.lowercase(Locale.ROOT)
            return when {
                lower.startsWith("pt") -> PT
                lower.startsWith("en") -> EN_US
                lower.startsWith("es") -> ES
                lower.startsWith("fr") -> FR
                else -> null
            }
        }
    }
}

internal data class SpeechChunk(
    val startSample: Int,
    val endSample: Int
) {
    val startMs: Long get() = (startSample * 1000L) / TARGET_SAMPLE_RATE
    val endMs: Long get() = (endSample * 1000L) / TARGET_SAMPLE_RATE
}

internal class FloatBufferAccumulator(initialCapacity: Int = TARGET_SAMPLE_RATE) {
    private var data = FloatArray(initialCapacity.coerceAtLeast(64))
    var size: Int = 0
        private set

    fun append(sample: Float) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = sample
    }

    fun appendZeros(count: Int) {
        if (count <= 0) return
        val required = size + count
        if (required > data.size) {
            var newCap = data.size
            while (newCap < required) newCap *= 2
            data = data.copyOf(newCap)
        }
        data.fill(0f, size, required)
        size = required
    }

    fun toFloatArray(): FloatArray = data.copyOf(size)
}

internal class StreamingAudioResampler16k(
    private val inputSampleRate: Int
) {
    private val highPass = BiquadFilter.highPass(
        sampleRate = inputSampleRate.toDouble(),
        cutoffHz = 75.0,
        q = 0.7071
    )
    private val needsLowPass = inputSampleRate > TARGET_SAMPLE_RATE
    // Cascata Butterworth 4ª ordem para atenuação > 20 dB acima da frequência de Nyquist (8 kHz)
    private val lowPass1 = if (needsLowPass) {
        BiquadFilter.lowPass(inputSampleRate.toDouble(), cutoffHz = 6_800.0, q = 0.5412)
    } else null
    private val lowPass2 = if (needsLowPass) {
        BiquadFilter.lowPass(inputSampleRate.toDouble(), cutoffHz = 6_800.0, q = 1.3066)
    } else null

    private val step: Double = inputSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
    private var hasPrev: Boolean = false
    private var prevSample: Float = 0f
    private var srcPhase: Double = 0.0

    fun process(monoSamples: FloatArray, offset: Int, length: Int, out: FloatBufferAccumulator) {
        val end = (offset + length).coerceAtMost(monoSamples.size)
        for (i in offset until end) {
            var s = highPass.process(monoSamples[i].toDouble())
            if (lowPass1 != null && lowPass2 != null) {
                s = lowPass2.process(lowPass1.process(s))
            }
            val filtered = s.toFloat().coerceIn(-1f, 1f)
            if (inputSampleRate == TARGET_SAMPLE_RATE) {
                out.append(filtered)
            } else if (!hasPrev) {
                prevSample = filtered
                hasPrev = true
                srcPhase = 0.0
            } else {
                while (srcPhase < 1.0) {
                    val interp = prevSample + ((filtered - prevSample) * srcPhase).toFloat()
                    out.append(interp.coerceIn(-1f, 1f))
                    srcPhase += step
                }
                srcPhase -= 1.0
                prevSample = filtered
            }
        }
    }

    fun reset() {
        highPass.reset()
        lowPass1?.reset()
        lowPass2?.reset()
        hasPrev = false
        prevSample = 0f
        srcPhase = 0.0
    }

    private class BiquadFilter(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }

        companion object {
            fun highPass(sampleRate: Double, cutoffHz: Double, q: Double): BiquadFilter {
                val safeRate = sampleRate.coerceAtLeast(8_000.0)
                val omega = 2.0 * PI * cutoffHz.coerceIn(10.0, safeRate * 0.45) / safeRate
                val sinW = sin(omega)
                val cosW = cos(omega)
                val alpha = sinW / (2.0 * q)
                val a0 = 1.0 + alpha
                val b0 = ((1.0 + cosW) * 0.5) / a0
                val b1 = -(1.0 + cosW) / a0
                val b2 = b0
                val a1 = (-2.0 * cosW) / a0
                val a2 = (1.0 - alpha) / a0
                return BiquadFilter(b0, b1, b2, a1, a2)
            }

            fun lowPass(sampleRate: Double, cutoffHz: Double, q: Double): BiquadFilter {
                val safeRate = sampleRate.coerceAtLeast(8_000.0)
                val omega = 2.0 * PI * cutoffHz.coerceIn(100.0, safeRate * 0.45) / safeRate
                val sinW = sin(omega)
                val cosW = cos(omega)
                val alpha = sinW / (2.0 * q)
                val a0 = 1.0 + alpha
                val b0 = ((1.0 - cosW) * 0.5) / a0
                val b1 = (1.0 - cosW) / a0
                val b2 = b0
                val a1 = (-2.0 * cosW) / a0
                val a2 = (1.0 - alpha) / a0
                return BiquadFilter(b0, b1, b2, a1, a2)
            }
        }
    }
}

private const val TARGET_SAMPLE_RATE = 16_000
private const val MIN_MODEL_BYTES = 8_000_000L
private const val MIN_TOKENS_BYTES = 64L
private const val PARALLEL_RANGE_MIN_BYTES = 4_000_000L
private const val DOWNLOAD_WORKERS = 4
private const val VAD_FRAME_SAMPLES = 320 // 20 ms at 16 kHz
private const val PRE_ROLL_FRAMES = 12 // 240 ms
private const val POST_ROLL_FRAMES = 14 // 280 ms
private const val MERGE_GAP_SAMPLES = 7_200 // 450 ms
private const val MIN_SPEECH_SAMPLES = 1_920 // 120 ms
private const val CHUNK_SPLIT_TRIGGER_SAMPLES = 18 * TARGET_SAMPLE_RATE
private const val CHUNK_SPLIT_MIN_SAMPLES = 12 * TARGET_SAMPLE_RATE
private const val CHUNK_SPLIT_MAX_SAMPLES = 20 * TARGET_SAMPLE_RATE
private const val CHUNK_HARD_CAP_SAMPLES = 24 * TARGET_SAMPLE_RATE
private const val AUTO_PROBE_MAX_MS = 6_000L

@Singleton
class AndroidSpeechTranscriber @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) : SpeechTranscriber {

    private data class DecodedAudio(
        val pcm16kMono: FloatArray,
        val durationMs: Long,
        val speechChunks: List<SpeechChunk>,
        val vadWindowsMs: List<Pair<Long, Long>>
    )

    private data class LoadedRecognizer(
        val recognizer: OfflineRecognizer,
        val intraOpThreads: Int
    )

    private val modelMutex = Mutex()
    private val loadedRecognizers = mutableMapOf<String, LoadedRecognizer>()
    private var legacyCleanupDone = false

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    override fun releaseCachedModels() {
        if (!modelMutex.tryLock()) return
        try {
            loadedRecognizers.values.forEach { loaded ->
                runCatching { loaded.recognizer.release() }
            }
            loadedRecognizers.clear()
        } finally {
            modelMutex.unlock()
        }
    }

    override suspend fun transcribeClip(
        uriString: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        languageTag: String?,
        onProgress: (String) -> Unit
    ): TranscriptionOutput = withContext(Dispatchers.IO) {
        onProgress("Extraindo áudio em alta fidelidade...")
        val decoded = decodeTo16kMonoFloat(uriString, sourceStartUs, sourceEndUs)
        if (decoded == null || decoded.pcm16kMono.isEmpty() || decoded.durationMs <= 0L) {
            return@withContext TranscriptionOutput(
                status = TranscriptionStatus.NO_SPEECH,
                errorMessage = "Nenhuma faixa de áudio encontrada neste clipe."
            )
        }

        val chunks = decoded.speechChunks
        if (chunks.isEmpty()) {
            return@withContext TranscriptionOutput(
                vadWindowsMs = emptyList(),
                durationMs = decoded.durationMs,
                status = TranscriptionStatus.NO_SPEECH,
                errorMessage = "Nenhuma fala clara foi detectada neste áudio."
            )
        }

        val explicitLang = NeuralLang.fromTag(languageTag)
        if (explicitLang != null) {
            val loaded = ensureRecognizerLoaded(explicitLang, chunks.size, onProgress)
                ?: return@withContext TranscriptionOutput(
                    vadWindowsMs = decoded.vadWindowsMs,
                    durationMs = decoded.durationMs,
                    status = TranscriptionStatus.NETWORK_OR_MODEL_UNAVAILABLE,
                    errorMessage = "Sem conexão para baixar o motor neural HD (${explicitLang.label}) na primeira utilização."
                )

            val segments = transcribeChunksWithSherpa(
                loaded = loaded,
                pcm = decoded.pcm16kMono,
                chunks = chunks,
                lang = explicitLang,
                onProgress = onProgress
            )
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

        // Resolução rápida em modo AUTO: prioriza idioma do aparelho e reaproveita chunks do probe
        val primaryLang = defaultPrimaryLang()
        val secondaryLang = if (primaryLang == NeuralLang.PT) NeuralLang.EN_US else NeuralLang.PT
        val probeChunks = selectProbeChunks(chunks)
        val totalActiveSpeechMs = chunks.sumOf { it.endMs - it.startMs }
        val minFastWords = if (totalActiveSpeechMs <= 2_500L) 2 else 3

        val primaryLoaded = ensureRecognizerLoaded(primaryLang, chunks.size, onProgress)
        if (primaryLoaded != null) {
            onProgress("Detectando idioma (${primaryLang.label})...")
            val primaryProbeSegments = transcribeChunksWithSherpa(
                loaded = primaryLoaded,
                pcm = decoded.pcm16kMono,
                chunks = probeChunks,
                lang = primaryLang,
                reportChunkProgress = false,
                onProgress = onProgress
            )
            val primaryWordCount = primaryProbeSegments.sumOf { it.words.size }
            if (primaryWordCount >= minFastWords) {
                val remainingChunks = chunks.drop(probeChunks.size)
                val remainingSegments = if (remainingChunks.isNotEmpty()) {
                    transcribeChunksWithSherpa(
                        loaded = primaryLoaded,
                        pcm = decoded.pcm16kMono,
                        chunks = remainingChunks,
                        lang = primaryLang,
                        completedOffset = probeChunks.size,
                        totalChunkCount = chunks.size,
                        onProgress = onProgress
                    )
                } else {
                    emptyList()
                }
                val combined = (primaryProbeSegments + remainingSegments).sortedBy { it.startMs }
                return@withContext TranscriptionOutput(
                    segments = combined,
                    vadWindowsMs = decoded.vadWindowsMs,
                    durationMs = decoded.durationMs,
                    detectedLanguage = primaryLang.bcp47,
                    status = TranscriptionStatus.SUCCESS
                )
            }

            // Fallback ao idioma secundário apenas se o probe primário teve pouca fala reconhecida
            val secondaryLoaded = ensureRecognizerLoaded(secondaryLang, chunks.size, onProgress)
            if (secondaryLoaded != null) {
                onProgress("Analisando idioma (${secondaryLang.label})...")
                val secondaryProbeSegments = transcribeChunksWithSherpa(
                    loaded = secondaryLoaded,
                    pcm = decoded.pcm16kMono,
                    chunks = probeChunks,
                    lang = secondaryLang,
                    reportChunkProgress = false,
                    onProgress = onProgress
                )
                val primaryScore = scoreTranscription(primaryProbeSegments)
                val secondaryScore = scoreTranscription(secondaryProbeSegments)
                val useSecondary = secondaryScore > primaryScore
                val chosenLang = if (useSecondary) secondaryLang else primaryLang
                val chosenLoaded = if (useSecondary) secondaryLoaded else primaryLoaded
                val chosenProbeSegs = if (useSecondary) secondaryProbeSegments else primaryProbeSegments

                val remainingChunks = chunks.drop(probeChunks.size)
                val remainingSegments = if (remainingChunks.isNotEmpty()) {
                    transcribeChunksWithSherpa(
                        loaded = chosenLoaded,
                        pcm = decoded.pcm16kMono,
                        chunks = remainingChunks,
                        lang = chosenLang,
                        completedOffset = probeChunks.size,
                        totalChunkCount = chunks.size,
                        onProgress = onProgress
                    )
                } else {
                    emptyList()
                }
                val combined = (chosenProbeSegs + remainingSegments).sortedBy { it.startMs }
                if (combined.isNotEmpty()) {
                    return@withContext TranscriptionOutput(
                        segments = combined,
                        vadWindowsMs = decoded.vadWindowsMs,
                        durationMs = decoded.durationMs,
                        detectedLanguage = chosenLang.bcp47,
                        status = TranscriptionStatus.SUCCESS
                    )
                }
            } else if (primaryProbeSegments.isNotEmpty()) {
                val remainingChunks = chunks.drop(probeChunks.size)
                val remainingSegments = if (remainingChunks.isNotEmpty()) {
                    transcribeChunksWithSherpa(
                        loaded = primaryLoaded,
                        pcm = decoded.pcm16kMono,
                        chunks = remainingChunks,
                        lang = primaryLang,
                        completedOffset = probeChunks.size,
                        totalChunkCount = chunks.size,
                        onProgress = onProgress
                    )
                } else {
                    emptyList()
                }
                val combined = (primaryProbeSegments + remainingSegments).sortedBy { it.startMs }
                return@withContext TranscriptionOutput(
                    segments = combined,
                    vadWindowsMs = decoded.vadWindowsMs,
                    durationMs = decoded.durationMs,
                    detectedLanguage = primaryLang.bcp47,
                    status = TranscriptionStatus.SUCCESS
                )
            }

            return@withContext TranscriptionOutput(
                vadWindowsMs = decoded.vadWindowsMs,
                durationMs = decoded.durationMs,
                detectedLanguage = primaryLang.bcp47,
                status = TranscriptionStatus.NO_SPEECH,
                errorMessage = "Nenhuma fala clara foi detectada neste áudio."
            )
        }

        val secondaryLoaded = ensureRecognizerLoaded(secondaryLang, chunks.size, onProgress)
            ?: return@withContext TranscriptionOutput(
                vadWindowsMs = decoded.vadWindowsMs,
                durationMs = decoded.durationMs,
                status = TranscriptionStatus.NETWORK_OR_MODEL_UNAVAILABLE,
                errorMessage = "Conecte-se à internet uma vez para baixar o motor neural de legendas offline."
            )

        val finalSegments = transcribeChunksWithSherpa(
            loaded = secondaryLoaded,
            pcm = decoded.pcm16kMono,
            chunks = chunks,
            lang = secondaryLang,
            onProgress = onProgress
        )
        if (finalSegments.isEmpty()) {
            return@withContext TranscriptionOutput(
                vadWindowsMs = decoded.vadWindowsMs,
                durationMs = decoded.durationMs,
                detectedLanguage = secondaryLang.bcp47,
                status = TranscriptionStatus.NO_SPEECH,
                errorMessage = "Nenhuma fala clara foi detectada neste áudio."
            )
        }

        TranscriptionOutput(
            segments = finalSegments,
            vadWindowsMs = decoded.vadWindowsMs,
            durationMs = decoded.durationMs,
            detectedLanguage = secondaryLang.bcp47,
            status = TranscriptionStatus.SUCCESS
        )
    }

    private fun defaultPrimaryLang(): NeuralLang {
        return when (Locale.getDefault().language.lowercase(Locale.ROOT)) {
            "pt" -> NeuralLang.PT
            "es" -> NeuralLang.ES
            "fr" -> NeuralLang.FR
            "en" -> NeuralLang.EN_US
            else -> NeuralLang.PT
        }
    }

    private fun selectProbeChunks(chunks: List<SpeechChunk>): List<SpeechChunk> {
        val selected = mutableListOf<SpeechChunk>()
        var accumulated = 0L
        for (chunk in chunks) {
            selected.add(chunk)
            accumulated += (chunk.endMs - chunk.startMs).coerceAtLeast(1L)
            if (accumulated >= AUTO_PROBE_MAX_MS) break
        }
        return selected
    }

    private fun computeThreadBudget(chunkCount: Int): Pair<Int, Int> {
        val baseTotal = (hardwareAccelerationManager.capabilities.cpuCores - 2).coerceIn(2, 6)
        val totalThreads = if (hardwareAccelerationManager.isThermallyThrottled()) {
            (baseTotal / 2).coerceAtLeast(2)
        } else {
            baseTotal
        }
        val parallelWorkers = if (chunkCount >= 2 && totalThreads >= 4) 2 else 1
        val intraOpThreads = (totalThreads / parallelWorkers).coerceAtLeast(2)
        return parallelWorkers to intraOpThreads
    }

    private suspend fun ensureRecognizerLoaded(
        lang: NeuralLang,
        expectedChunkCount: Int,
        onProgress: (String) -> Unit
    ): LoadedRecognizer? = modelMutex.withLock {
        if (!legacyCleanupDone) {
            legacyCleanupDone = true
            runCatching {
                val legacyDir = File(context.filesDir, "vosk_models")
                if (legacyDir.exists()) legacyDir.deleteRecursively()
            }
        }

        loadedRecognizers[lang.key]?.let { return@withLock it }

        val modelsRoot = File(context.filesDir, "sherpa_models").apply { mkdirs() }
        val modelDir = File(modelsRoot, lang.key)
        if (!isValidModelDir(modelDir)) {
            val downloaded = downloadModelFiles(lang, modelDir, onProgress)
            if (!downloaded || !isValidModelDir(modelDir)) {
                return@withLock null
            }
        }

        val (_, intraOpThreads) = computeThreadBudget(expectedChunkCount)
        onProgress("Inicializando motor neural (${lang.label})...")
        return@withLock try {
            val config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    nemo = OfflineNemoEncDecCtcModelConfig(
                        model = File(modelDir, "model.int8.onnx").absolutePath
                    ),
                    tokens = File(modelDir, "tokens.txt").absolutePath,
                    numThreads = intraOpThreads,
                    provider = "cpu",
                    debug = false
                ),
                decodingMethod = "greedy_search"
            )
            val recognizer = OfflineRecognizer(config = config)
            val loaded = LoadedRecognizer(recognizer = recognizer, intraOpThreads = intraOpThreads)
            loadedRecognizers[lang.key] = loaded
            loaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Sherpa-ONNX model ${lang.key}", e)
            modelDir.deleteRecursively()
            null
        }
    }

    internal fun isValidModelDir(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val modelFile = File(dir, "model.int8.onnx")
        val tokensFile = File(dir, "tokens.txt")
        return modelFile.exists() &&
            modelFile.length() >= MIN_MODEL_BYTES &&
            tokensFile.exists() &&
            tokensFile.length() >= MIN_TOKENS_BYTES
    }

    private suspend fun downloadModelFiles(
        lang: NeuralLang,
        targetDir: File,
        onProgress: (String) -> Unit
    ): Boolean {
        targetDir.mkdirs()
        val tmpModel = File(targetDir, "model.int8.onnx.tmp")
        val tmpTokens = File(targetDir, "tokens.txt.tmp")
        val finalModel = File(targetDir, "model.int8.onnx")
        val finalTokens = File(targetDir, "tokens.txt")

        return try {
            if (lang.modelUrl != null && lang.tokensUrl != null) {
                onProgress("Baixando motor neural HD (${lang.label}) · 0%...")
                val tokensOk = downloadSingleFile(lang.tokensUrl, tmpTokens)
                if (tokensOk) {
                    val parallelOk = downloadWithParallelRanges(
                        url = lang.modelUrl,
                        destination = tmpModel,
                        label = lang.label,
                        onProgress = onProgress
                    )
                    val modelOk = if (parallelOk) {
                        true
                    } else {
                        downloadSingleFile(
                            url = lang.modelUrl,
                            destination = tmpModel,
                            label = lang.label,
                            onProgress = onProgress
                        )
                    }
                    if (modelOk && tmpModel.length() >= MIN_MODEL_BYTES && tmpTokens.length() >= MIN_TOKENS_BYTES) {
                        moveAtomically(tmpTokens, finalTokens)
                        moveAtomically(tmpModel, finalModel)
                        return true
                    }
                }
            }

            if (lang.fallbackTarBz2Url != null) {
                return downloadAndExtractTarBz2(lang, targetDir, onProgress)
            }
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed downloading neural model ${lang.key}", e)
            false
        } finally {
            tmpModel.delete()
            tmpTokens.delete()
        }
    }

    private fun downloadSingleFile(
        url: String,
        destination: File,
        label: String? = null,
        onProgress: ((String) -> Unit)? = null
    ): Boolean {
        return try {
            destination.delete()
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Download HTTP ${response.code} for $url")
                    return false
                }
                val body = response.body
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastPct = -2
                body.byteStream().use { input ->
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (label != null && onProgress != null && totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct - lastPct >= 2 || pct == 100) {
                                    lastPct = pct
                                    onProgress("Baixando motor neural HD ($label) · $pct%...")
                                }
                            }
                        }
                    }
                }
            }
            destination.exists() && destination.length() > 0L
        } catch (e: Exception) {
            Log.e(TAG, "Single-stream download error for $url", e)
            destination.delete()
            false
        }
    }

    private suspend fun downloadWithParallelRanges(
        url: String,
        destination: File,
        label: String,
        onProgress: (String) -> Unit
    ): Boolean {
        val probeRequest = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
            .build()

        val (resolvedUrl, totalBytes) = try {
            httpClient.newCall(probeRequest).execute().use { response ->
                if (response.code != 206) {
                    return false
                }
                val contentRange = response.header("Content-Range") ?: return false
                val total = contentRange.substringAfter('/', "").trim().toLongOrNull() ?: return false
                if (total < PARALLEL_RANGE_MIN_BYTES) return false
                response.request.url.toString() to total
            }
        } catch (e: Exception) {
            Log.w(TAG, "Range probe failed for $url, falling back to single stream", e)
            return false
        }

        return withContext(Dispatchers.IO) {
            try {
                destination.delete()
                RandomAccessFile(destination, "rw").use { it.setLength(totalBytes) }

            val chunkSize = (totalBytes + DOWNLOAD_WORKERS - 1L) / DOWNLOAD_WORKERS
            val bytesReceived = AtomicLong(0L)
            val lastPct = AtomicInteger(-2)

            FileChannel.open(destination.toPath(), StandardOpenOption.WRITE).use { channel ->
                coroutineScope {
                    val jobs = (0 until DOWNLOAD_WORKERS).map { workerIdx ->
                        val start = workerIdx * chunkSize
                        val end = minOf(totalBytes - 1L, start + chunkSize - 1L)
                        async(Dispatchers.IO) {
                            if (start > end) return@async true
                            val req = Request.Builder()
                                .url(resolvedUrl)
                                .header("Range", "bytes=$start-$end")
                                .build()
                            httpClient.newCall(req).execute().use { resp ->
                                if (resp.code != 206 && !(workerIdx == 0 && resp.code == 200)) {
                                    throw IllegalStateException("Range download HTTP ${resp.code}")
                                }
                                val body = resp.body
                                var writePos = start
                                val buffer = ByteArray(64 * 1024)
                                body.byteStream().use { input ->
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        val byteBuf = ByteBuffer.wrap(buffer, 0, read)
                                        while (byteBuf.hasRemaining()) {
                                            writePos += channel.write(byteBuf, writePos)
                                        }
                                        val totalDone = bytesReceived.addAndGet(read.toLong())
                                        val pct = ((totalDone * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                        val prev = lastPct.get()
                                        if ((pct - prev >= 2 || pct == 100) && lastPct.compareAndSet(prev, pct)) {
                                            onProgress("Baixando motor neural HD ($label) · $pct%...")
                                        }
                                    }
                                }
                            }
                            true
                        }
                    }
                    jobs.awaitAll()
                }
            }
                destination.length() == totalBytes
            } catch (e: CancellationException) {
                destination.delete()
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Parallel range download failed for $url, falling back to single stream", e)
                destination.delete()
                false
            }
        }
    }

    private fun downloadAndExtractTarBz2(
        lang: NeuralLang,
        targetDir: File,
        onProgress: (String) -> Unit
    ): Boolean {
        val url = lang.fallbackTarBz2Url ?: return false
        val archiveFile = File(targetDir, "archive.tar.bz2.tmp")
        val tmpModel = File(targetDir, "model.int8.onnx.tmp")
        val tmpTokens = File(targetDir, "tokens.txt.tmp")
        val finalModel = File(targetDir, "model.int8.onnx")
        val finalTokens = File(targetDir, "tokens.txt")

        return try {
            onProgress("Baixando motor neural HD (${lang.label}) · 0%...")
            if (!downloadSingleFile(url, archiveFile, lang.label, onProgress)) {
                return false
            }

            onProgress("Extraindo motor neural (${lang.label})...")
            var gotModel = false
            var gotTokens = false
            TarArchiveInputStream(
                BZip2CompressorInputStream(
                    BufferedInputStream(FileInputStream(archiveFile), 64 * 1024)
                )
            ).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val baseName = entry.name.replace('\\', '/').substringAfterLast('/')
                    when (baseName) {
                        "model.int8.onnx" -> {
                            FileOutputStream(tmpModel).use { fos ->
                                tar.copyTo(fos, bufferSize = 64 * 1024)
                            }
                            gotModel = tmpModel.length() >= MIN_MODEL_BYTES
                        }
                        "tokens.txt" -> {
                            FileOutputStream(tmpTokens).use { fos ->
                                tar.copyTo(fos, bufferSize = 16 * 1024)
                            }
                            gotTokens = tmpTokens.length() >= MIN_TOKENS_BYTES
                        }
                    }
                    if (gotModel && gotTokens) break
                }
            }

            if (gotModel && gotTokens) {
                moveAtomically(tmpTokens, finalTokens)
                moveAtomically(tmpModel, finalModel)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed extracting tar.bz2 model for ${lang.key}", e)
            false
        } finally {
            archiveFile.delete()
            tmpModel.delete()
            tmpTokens.delete()
        }
    }

    private fun moveAtomically(src: File, dst: File) {
        if (dst.exists()) dst.delete()
        if (!src.renameTo(dst)) {
            src.copyTo(dst, overwrite = true)
            src.delete()
        }
    }

    private suspend fun transcribeChunksWithSherpa(
        loaded: LoadedRecognizer,
        pcm: FloatArray,
        chunks: List<SpeechChunk>,
        lang: NeuralLang,
        reportChunkProgress: Boolean = true,
        completedOffset: Int = 0,
        totalChunkCount: Int = chunks.size,
        onProgress: (String) -> Unit
    ): List<TranscribedSegment> = withContext(hardwareAccelerationManager.cpuWorkerDispatcher) {
        if (chunks.isEmpty()) return@withContext emptyList()
        val (parallelWorkers, _) = computeThreadBudget(chunks.size)
        val semaphore = Semaphore(parallelWorkers)
        val completedCount = AtomicInteger(completedOffset)

        val perChunkResults = coroutineScope {
            chunks.map { chunk ->
                async {
                    semaphore.withPermit {
                        currentCoroutineContext().ensureActive()
                        val hintSession = hardwareAccelerationManager.startHintSessionForCurrentThread(targetDurationMs = 48L)
                        val startNs = System.nanoTime()
                        val stream = try {
                            val slice = pcm.copyOfRange(
                                chunk.startSample.coerceIn(0, pcm.size),
                                chunk.endSample.coerceIn(0, pcm.size)
                            )
                            if (slice.isEmpty()) return@withPermit emptyList()
                            normalizeSpeechChunkInPlace(slice)

                            val created = loaded.recognizer.createStream()
                            try {
                                created.acceptWaveform(slice, TARGET_SAMPLE_RATE)
                                loaded.recognizer.decode(created)
                                val result = loaded.recognizer.getResult(created)
                                assembleSegmentsFromCtcTokens(
                                    tokens = result.tokens,
                                    timestampsSec = result.timestamps,
                                    chunkOffsetMs = chunk.startMs,
                                    chunkEndMs = chunk.endMs,
                                    lang = lang
                                )
                            } finally {
                                runCatching { created.release() }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e(TAG, "Sherpa-ONNX chunk decode failed (${lang.key})", e)
                            emptyList()
                        } finally {
                            hintSession?.let { s ->
                                val elapsed = (System.nanoTime() - startNs).coerceAtLeast(1L)
                                runCatching { s.reportActualWorkDuration(elapsed) }
                                runCatching { s.close() }
                            }
                        }

                        if (reportChunkProgress) {
                            val done = completedCount.incrementAndGet()
                            onProgress("Transcrevendo fala ($done/$totalChunkCount)...")
                        }
                        stream
                    }
                }
            }.awaitAll()
        }

        perChunkResults.flatten().sortedBy { it.startMs }
    }

    private suspend fun decodeTo16kMonoFloat(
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
            val safeStartUs = sourceStartUs.coerceAtLeast(0L)
            extractor.seekTo(safeStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = audioFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44_100)
            var channelCount = audioFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1)
            var pcmEncoding = audioFormat.getIntegerOrDefault(
                MediaFormat.KEY_PCM_ENCODING,
                AudioFormat.ENCODING_PCM_16BIT
            )

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            var resampler = StreamingAudioResampler16k(sampleRate)
            val pcmAcc = FloatBufferAccumulator(TARGET_SAMPLE_RATE * 8)
            var monoScratch = FloatArray(4096)
            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEOS = false
            var sawOutputEOS = false
            val effectiveEndUs = if (sourceEndUs > safeStartUs) sourceEndUs else Long.MAX_VALUE
            val maxDurationUs = minOf(effectiveEndUs, safeStartUs + 600_000_000L)
            var expectedPtsUs = safeStartUs

            while (!sawOutputEOS) {
                currentCoroutineContext().ensureActive()
                var fedInput = false
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(2_000L)
                    if (inIdx >= 0) {
                        fedInput = true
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

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, if (fedInput) 0L else 2_000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = codec.outputFormat
                    val newSampleRate = newFmt.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                    if (newSampleRate != sampleRate) {
                        sampleRate = newSampleRate
                        resampler = StreamingAudioResampler16k(sampleRate)
                    }
                    channelCount = newFmt.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                    pcmEncoding = newFmt.getIntegerOrDefault(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                } else if (outIdx >= 0) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val dup = outBuf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                        val channels = channelCount.coerceAtLeast(1)
                        val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                        val bytesPerSample = if (isFloat) 4 else 2
                        val frameCount = dup.remaining() / (bytesPerSample * channels)
                        if (frameCount > 0) {
                            val bufDurationUs = (frameCount * 1_000_000L) / sampleRate.coerceAtLeast(1)
                            val bufPtsUs = bufferInfo.presentationTimeUs
                            val bufEndPtsUs = bufPtsUs + bufDurationUs

                            if (bufPtsUs >= maxDurationUs) {
                                sawOutputEOS = true
                            } else if (bufEndPtsUs > safeStartUs) {
                                val sliceStartFrame = if (bufPtsUs < safeStartUs) {
                                    (((safeStartUs - bufPtsUs) * sampleRate) / 1_000_000L)
                                        .toInt()
                                        .coerceIn(0, frameCount)
                                } else {
                                    0
                                }
                                val sliceEndFrame = if (bufEndPtsUs > maxDurationUs) {
                                    sawOutputEOS = true
                                    (frameCount - (((bufEndPtsUs - maxDurationUs) * sampleRate) / 1_000_000L).toInt())
                                        .coerceIn(sliceStartFrame, frameCount)
                                } else {
                                    frameCount
                                }
                                val sliceFrames = sliceEndFrame - sliceStartFrame
                                if (sliceFrames > 0) {
                                    if (monoScratch.size < frameCount) {
                                        monoScratch = FloatArray(frameCount)
                                    }
                                    val invChannels = 1f / channels
                                    for (i in 0 until frameCount) {
                                        var sum = 0f
                                        for (c in 0 until channels) {
                                            sum += if (isFloat) {
                                                dup.float.coerceIn(-1f, 1f)
                                            } else {
                                                dup.short.toFloat() / 32_768f
                                            }
                                        }
                                        monoScratch[i] = (sum * invChannels).coerceIn(-1f, 1f)
                                    }

                                    val effectiveSlicePtsUs =
                                        bufPtsUs + (sliceStartFrame * 1_000_000L) / sampleRate.coerceAtLeast(1)
                                    val gapUs = effectiveSlicePtsUs - expectedPtsUs
                                    if (gapUs > 30_000L) {
                                        val padSamples = ((gapUs.coerceAtMost(5_000_000L) * TARGET_SAMPLE_RATE) / 1_000_000L).toInt()
                                        pcmAcc.appendZeros(padSamples)
                                        resampler.reset()
                                    }

                                    resampler.process(monoScratch, sliceStartFrame, sliceFrames, pcmAcc)
                                    val sliceDurationUs = (sliceFrames * 1_000_000L) / sampleRate.coerceAtLeast(1)
                                    expectedPtsUs = maxOf(expectedPtsUs, effectiveSlicePtsUs) + sliceDurationUs
                                }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEOS) {
                    break
                }
            }

            val pcm = pcmAcc.toFloatArray()
            val durationMs = (pcm.size * 1000L) / TARGET_SAMPLE_RATE
            val speechChunks = extractSpeechChunks(pcm)
            val vadWindows = speechChunks.map { it.startMs to it.endMs }
            DecodedAudio(
                pcm16kMono = pcm,
                durationMs = durationMs,
                speechChunks = speechChunks,
                vadWindowsMs = vadWindows
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio decode error for $uriString", e)
            null
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    private fun scoreTranscription(segments: List<TranscribedSegment>): Double {
        val words = segments.flatMap { it.words }
        if (words.isEmpty()) return 0.0
        val weighted = words.sumOf { w ->
            w.text.length.coerceIn(1, 8) / 4.0
        }
        val shortPenalty = 1.0 + words.count { it.text.length <= 2 } * 0.12
        return weighted / shortPenalty
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }

    companion object {
        private const val TAG = "SpeechTranscriber"
    }
}

private data class RawWordSpan(
    var text: String,
    val firstTokenSec: Float,
    var lastTokenSec: Float
)

internal fun extractSpeechChunks(samples: FloatArray): List<SpeechChunk> {
    if (samples.isEmpty()) return emptyList()
    val frameCount = (samples.size + VAD_FRAME_SAMPLES - 1) / VAD_FRAME_SAMPLES
    if (frameCount <= 0) return emptyList()

    val frameRms = FloatArray(frameCount)
    for (f in 0 until frameCount) {
        val start = f * VAD_FRAME_SAMPLES
        val end = minOf(samples.size, start + VAD_FRAME_SAMPLES)
        var sumSq = 0.0
        for (i in start until end) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        frameRms[f] = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
    }

    val sortedRms = frameRms.copyOf().also { it.sort() }
    val p15Index = ((sortedRms.size - 1) * 0.15).toInt().coerceIn(0, sortedRms.lastIndex)
    val noiseFloor = sortedRms[p15Index]
    val onsetThreshold = (noiseFloor * 2.2f).coerceIn(0.0045f, 0.035f)
    val sustainThreshold = onsetThreshold * 0.72f

    val rawIntervals = mutableListOf<Pair<Int, Int>>()
    var activeStartFrame = -1
    for (f in 0 until frameCount) {
        val rms = frameRms[f]
        if (activeStartFrame < 0) {
            if (rms >= onsetThreshold) {
                activeStartFrame = f
            }
        } else if (rms < sustainThreshold) {
            val paddedStart = ((activeStartFrame - PRE_ROLL_FRAMES).coerceAtLeast(0)) * VAD_FRAME_SAMPLES
            val paddedEnd = minOf(samples.size, (f + POST_ROLL_FRAMES) * VAD_FRAME_SAMPLES)
            if (paddedEnd - paddedStart >= MIN_SPEECH_SAMPLES) {
                rawIntervals.add(paddedStart to paddedEnd)
            }
            activeStartFrame = -1
        }
    }
    if (activeStartFrame >= 0) {
        val paddedStart = ((activeStartFrame - PRE_ROLL_FRAMES).coerceAtLeast(0)) * VAD_FRAME_SAMPLES
        val paddedEnd = samples.size
        if (paddedEnd - paddedStart >= MIN_SPEECH_SAMPLES) {
            rawIntervals.add(paddedStart to paddedEnd)
        }
    }

    if (rawIntervals.isEmpty()) return emptyList()

    val merged = mutableListOf<Pair<Int, Int>>()
    for (interval in rawIntervals) {
        if (merged.isEmpty()) {
            merged.add(interval)
        } else {
            val last = merged.last()
            if (interval.first - last.second < MERGE_GAP_SAMPLES) {
                merged[merged.lastIndex] = last.first to maxOf(last.second, interval.second)
            } else {
                merged.add(interval)
            }
        }
    }

    val result = mutableListOf<SpeechChunk>()
    for ((start, end) in merged) {
        var cursor = start
        while (end - cursor > CHUNK_SPLIT_TRIGGER_SAMPLES) {
            val searchStartSample = cursor + CHUNK_SPLIT_MIN_SAMPLES
            val searchEndSample = minOf(end, cursor + CHUNK_SPLIT_MAX_SAMPLES)
            val startFrame = (searchStartSample / VAD_FRAME_SAMPLES).coerceIn(0, frameCount - 1)
            val endFrame = (searchEndSample / VAD_FRAME_SAMPLES).coerceIn(startFrame, frameCount - 1)

            var minEnergy = Float.MAX_VALUE
            var bestFrame = endFrame
            for (f in startFrame..endFrame) {
                if (frameRms[f] < minEnergy) {
                    minEnergy = frameRms[f]
                    bestFrame = f
                }
            }
            val splitSample = minOf(
                end,
                minOf((bestFrame + 1) * VAD_FRAME_SAMPLES, cursor + CHUNK_HARD_CAP_SAMPLES)
            )
            if (splitSample - cursor >= MIN_SPEECH_SAMPLES) {
                result.add(SpeechChunk(cursor, splitSample))
            }
            cursor = splitSample
        }
        if (end - cursor >= MIN_SPEECH_SAMPLES) {
            result.add(SpeechChunk(cursor, end))
        }
    }

    return result
}

internal fun normalizeSpeechChunkInPlace(samples: FloatArray) {
    if (samples.isEmpty()) return
    var sumSq = 0.0
    var activeCount = 0
    val frameCount = (samples.size + VAD_FRAME_SAMPLES - 1) / VAD_FRAME_SAMPLES
    for (f in 0 until frameCount) {
        val start = f * VAD_FRAME_SAMPLES
        val end = minOf(samples.size, start + VAD_FRAME_SAMPLES)
        var fSumSq = 0.0
        for (i in start until end) {
            val v = samples[i].toDouble()
            fSumSq += v * v
        }
        val rms = sqrt(fSumSq / (end - start).coerceAtLeast(1))
        if (rms > 0.003) {
            sumSq += fSumSq
            activeCount += (end - start)
        }
    }
    if (activeCount == 0) return
    val activeRms = sqrt(sumSq / activeCount).toFloat()
    if (activeRms <= 1e-5f) return

    val gain = (0.12f / activeRms).coerceIn(0.6f, 7.5f)
    for (i in samples.indices) {
        val scaled = samples[i] * gain
        val absVal = abs(scaled)
        samples[i] = if (absVal <= 0.85f) {
            scaled
        } else {
            val limited = 0.85f + 0.14f * tanh(((absVal - 0.85f) / 0.14f).toDouble()).toFloat()
            if (scaled >= 0f) limited else -limited
        }
    }
}

internal fun assembleSegmentsFromCtcTokens(
    tokens: Array<String>,
    timestampsSec: FloatArray,
    chunkOffsetMs: Long,
    chunkEndMs: Long,
    lang: NeuralLang
): List<TranscribedSegment> {
    if (tokens.isEmpty()) return emptyList()
    val safeChunkEnd = chunkEndMs.coerceAtLeast(chunkOffsetMs + 80L)
    val rawWords = mutableListOf<RawWordSpan>()
    var nextStartsNewWord = true

    for (i in tokens.indices) {
        val rawToken = tokens[i]
        if (rawToken.isEmpty() || rawToken == "<unk>" || rawToken == "<blk>" || rawToken == "<eps>" || rawToken == "<blank>") {
            continue
        }
        if (rawToken.all { it == ' ' || it == '\u2581' }) {
            nextStartsNewWord = true
            continue
        }
        if (rawToken.length == 1 && rawToken[0] in STANDALONE_PUNCTUATION) {
            if (rawWords.isNotEmpty()) {
                rawWords.last().text += rawToken
                val ts = timestampsSec.getOrElse(i) { rawWords.last().lastTokenSec }
                if (ts > rawWords.last().lastTokenSec) rawWords.last().lastTokenSec = ts
            }
            continue
        }
        val ts = timestampsSec.getOrElse(i) { rawWords.lastOrNull()?.lastTokenSec ?: 0f }.coerceAtLeast(0f)
        val hasWordPrefix = rawToken[0] == ' ' || rawToken[0] == '\u2581'
        val cleanToken = rawToken.trimStart(' ', '\u2581')
        if (cleanToken.isEmpty()) {
            nextStartsNewWord = true
            continue
        }
        if (cleanToken.all { it in STANDALONE_PUNCTUATION } && rawWords.isNotEmpty()) {
            rawWords.last().text += cleanToken
            if (ts > rawWords.last().lastTokenSec) rawWords.last().lastTokenSec = ts
            continue
        }

        if (rawWords.isEmpty() || nextStartsNewWord || hasWordPrefix) {
            rawWords.add(RawWordSpan(text = cleanToken, firstTokenSec = ts, lastTokenSec = ts))
        } else {
            val current = rawWords.last()
            current.text += cleanToken
            if (ts >= current.lastTokenSec) current.lastTokenSec = ts
        }
        nextStartsNewWord = false
    }

    if (rawWords.isEmpty()) return emptyList()

    val starts = LongArray(rawWords.size)
    val prelimEnds = LongArray(rawWords.size)
    for (i in rawWords.indices) {
        val raw = rawWords[i]
        val computedStart = ((raw.firstTokenSec * 1000.0).roundToLong() + chunkOffsetMs - 35L)
            .coerceIn(chunkOffsetMs, safeChunkEnd)
        starts[i] = if (i == 0) {
            computedStart
        } else {
            maxOf(computedStart, starts[i - 1] + 50L).coerceAtMost(safeChunkEnd)
        }
        val rawLastMs = ((raw.lastTokenSec * 1000.0).roundToLong() + chunkOffsetMs).coerceAtLeast(starts[i])
        val minWordDurMs = (raw.text.length * 42L).coerceIn(110L, 420L)
        prelimEnds[i] = maxOf(rawLastMs + 65L, starts[i] + minWordDurMs).coerceAtMost(safeChunkEnd)
    }

    val calibratedWords = mutableListOf<TranscribedWord>()
    var isSentenceStart = true
    for (i in rawWords.indices) {
        val wordStart = starts[i]
        var wordEnd = prelimEnds[i]
        if (i < rawWords.lastIndex) {
            val nextStart = starts[i + 1]
            if (wordEnd > nextStart - 10L) {
                wordEnd = (nextStart - 10L).coerceAtLeast(wordStart + 45L)
            } else if (nextStart - wordEnd in 1L..220L) {
                wordEnd = nextStart - 12L
            }
        }
        wordEnd = wordEnd.coerceAtLeast(wordStart + 45L)

        val formatted = formatNeuralWord(
            rawWord = rawWords[i].text,
            isSentenceStart = isSentenceStart,
            lang = lang
        )
        calibratedWords.add(
            TranscribedWord(
                text = formatted,
                startMs = wordStart,
                endMs = wordEnd,
                confidence = 1.0
            )
        )
        val lastChar = formatted.lastOrNull()
        isSentenceStart = lastChar != null && lastChar in SENTENCE_END_PUNCTUATION
    }

    val segments = mutableListOf<TranscribedSegment>()
    val bucket = mutableListOf<TranscribedWord>()
    for (i in calibratedWords.indices) {
        val word = calibratedWords[i]
        val prev = bucket.lastOrNull()
        if (prev != null) {
            val gapMs = word.startMs - prev.endMs
            val lastCh = prev.text.lastOrNull()
            val prevEndsSentence = lastCh != null && lastCh in SENTENCE_END_PUNCTUATION
            if (prevEndsSentence || gapMs > 650L || bucket.size >= 14) {
                segments.add(
                    TranscribedSegment(
                        text = bucket.joinToString(" ") { it.text },
                        words = bucket.toList(),
                        startMs = bucket.first().startMs,
                        endMs = bucket.last().endMs
                    )
                )
                bucket.clear()
            }
        }
        bucket.add(word)
    }
    if (bucket.isNotEmpty()) {
        segments.add(
            TranscribedSegment(
                text = bucket.joinToString(" ") { it.text },
                words = bucket.toList(),
                startMs = bucket.first().startMs,
                endMs = bucket.last().endMs
            )
        )
    }
    return segments
}

private fun formatNeuralWord(
    rawWord: String,
    isSentenceStart: Boolean,
    lang: NeuralLang
): String {
    if (lang.hasNativePunctuationAndCase) {
        return rawWord
    }
    val normalized = if (lang == NeuralLang.EN_US) {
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

private val STANDALONE_PUNCTUATION = charArrayOf('.', ',', '?', '!', ';', ':', '¿', '¡')
private val SENTENCE_END_PUNCTUATION = charArrayOf('.', '!', '?')
