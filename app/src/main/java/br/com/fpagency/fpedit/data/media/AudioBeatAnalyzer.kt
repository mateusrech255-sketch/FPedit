package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.domain.model.BeatGenerationMode
import br.com.fpagency.fpedit.domain.model.BeatMarker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Detector de batidas/ritmos estilo CapCut ("Ritmos" -> Ritmo 1 / Ritmo 2).
 * Decodifica o áudio do clipe via MediaExtractor + MediaCodec e identifica picos
 * rítmicos de energia/transiente (fluxo espectral de baixa/média frequência).
 */
@Singleton
class AudioBeatAnalyzer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val hardwareAccelerationManager: HardwareAccelerationManager
) {

    suspend fun detectBeats(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long,
        playbackSpeed: Float,
        mode: BeatGenerationMode
    ): List<BeatMarker> = withContext(Dispatchers.IO) {
        val decoded = decodeMonoSamples(sourceUri, sourceStartUs, sourceEndUs) ?: return@withContext emptyList()
        val (samples, sampleRate) = decoded
        if (samples.isEmpty() || sampleRate <= 0) return@withContext emptyList()

        withContext(hardwareAccelerationManager.cpuWorkerDispatcher) {
            hardwareAccelerationManager.withCpuPerformanceHint(targetDurationMs = 16L) {
                detectBeatsFromMonoPcm(
                    samples = samples,
                    sampleRate = sampleRate,
                    playbackSpeed = playbackSpeed,
                    mode = mode
                )
            }
        }
    }

    private suspend fun decodeMonoSamples(
        sourceUri: String,
        sourceStartUs: Long,
        sourceEndUs: Long
    ): Pair<FloatArray, Int>? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            val uri = parseUri(sourceUri)
            if (uri.scheme == "content" || uri.scheme == "file") {
                extractor.setDataSource(context, uri, null)
            } else {
                extractor.setDataSource(sourceUri)
            }

            var audioIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioIndex < 0 || trackFormat == null) return null

            extractor.selectTrack(audioIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = trackFormat.getIntegerSafe(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var channels = trackFormat.getIntegerSafe(MediaFormat.KEY_CHANNEL_COUNT, 2).coerceAtLeast(1)
            var pcmEncoding = trackFormat.getIntegerSafe(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)

            val startUs = sourceStartUs.coerceAtLeast(0L)
            val endUs = sourceEndUs.coerceAtLeast(startUs + 100_000L)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(trackFormat, null, null, 0)
                start()
            }

            // Downsample para ~2000Hz envelope / análise rápida em blocos de 20ms,
            // ou acumula energia de 20ms diretamente em memória constante!
            val maxSamples = 180 * 48000 // até 3 minutos completos; além disso sub-amostra para manter RAM baixa
            val collected = ArrayList<Float>(65536)
            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            var strideStep = 1

            while (!sawOutputEos) {
                currentCoroutineContext().ensureActive()
                if (!sawInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)!!
                        val readSize = extractor.readSampleData(inBuf, 0)
                        val sampleTimeUs = extractor.sampleTime
                        if (readSize < 0 || sampleTimeUs > endUs + 150_000L) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, readSize, sampleTimeUs, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outFmt = decoder.outputFormat
                    sampleRate = outFmt.getIntegerSafe(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                    channels = outFmt.getIntegerSafe(MediaFormat.KEY_CHANNEL_COUNT, channels).coerceAtLeast(1)
                    pcmEncoding = outFmt.getIntegerSafe(MediaFormat.KEY_PCM_ENCODING, pcmEncoding)
                    val totalSpanSec = ((endUs - startUs) / 1_000_000.0).coerceAtLeast(1.0)
                    val estimatedFrames = totalSpanSec * sampleRate
                    strideStep = if (estimatedFrames > maxSamples) (estimatedFrames / maxSamples).toInt().coerceAtLeast(1) else 1
                } else if (outIdx >= 0) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= startUs) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            val totalFloats = bufferInfo.size / 4
                            val frames = totalFloats / channels
                            var f = 0
                            while (f < frames) {
                                var sum = 0f
                                for (c in 0 until channels) {
                                    sum += outBuf.getFloat(bufferInfo.offset + (f * channels + c) * 4)
                                }
                                if (f % strideStep == 0) {
                                    collected.add(sum / channels)
                                }
                                f++
                            }
                        } else {
                            val totalShorts = bufferInfo.size / 2
                            val frames = totalShorts / channels
                            var f = 0
                            while (f < frames) {
                                var sum = 0f
                                for (c in 0 until channels) {
                                    sum += outBuf.getShort(bufferInfo.offset + (f * channels + c) * 2) / 32768f
                                }
                                if (f % strideStep == 0) {
                                    collected.add(sum / channels)
                                }
                                f++
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && sawInputEos) {
                    break
                }
            }

            if (collected.isEmpty()) return null
            val effectiveRate = (sampleRate / strideStep).coerceAtLeast(1000)
            return collected.toFloatArray() to effectiveRate
        } catch (_: Exception) {
            return null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    private fun MediaFormat.getIntegerSafe(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }

    companion object {
        /**
         * Detecta batidas rítmicas diretamente de amostras PCM mono [-1f..1f].
         */
        fun detectBeatsFromMonoPcm(
            samples: FloatArray,
            sampleRate: Int,
            playbackSpeed: Float = 1.0f,
            mode: BeatGenerationMode = BeatGenerationMode.DOWNBEAT
        ): List<BeatMarker> {
            if (samples.isEmpty() || sampleRate <= 0) return emptyList()
            val windowSize = (sampleRate * 0.020f).toInt().coerceAtLeast(16) // 20ms
            val hopSize = (windowSize / 2).coerceAtLeast(8) // 10ms de resolução
            val numFrames = ((samples.size - windowSize) / hopSize) + 1
            if (numFrames < 4) return emptyList()

            val rmsEnergy = FloatArray(numFrames)
            val lowEnergy = FloatArray(numFrames)
            var lp = 0f
            val alphaLp = 0.08f // Realça graves (bumbo / kick) ~200Hz

            for (frame in 0 until numFrames) {
                val start = frame * hopSize
                var sumSq = 0.0
                var lowSq = 0.0
                for (i in 0 until windowSize) {
                    val s = samples[start + i]
                    lp += alphaLp * (s - lp)
                    sumSq += s * s
                    lowSq += lp * lp
                }
                rmsEnergy[frame] = sqrt(sumSq / windowSize).toFloat()
                lowEnergy[frame] = sqrt(lowSq / windowSize).toFloat()
            }

            // Função de novidade (onset flux): combinação de subida de energia total + subida nos graves
            val flux = FloatArray(numFrames)
            for (frame in 1 until numFrames) {
                val dTotal = max(0f, rmsEnergy[frame] - rmsEnergy[frame - 1])
                val dLow = max(0f, lowEnergy[frame] - lowEnergy[frame - 1])
                flux[frame] = dTotal * 0.55f + dLow * 0.90f
            }

            val globalMeanFlux = flux.average().toFloat()
            val globalPeak = flux.maxOrNull() ?: 0f
            if (globalPeak < 0.002f) return emptyList()

            val safeSpeed = playbackSpeed.coerceIn(0.1f, 8.0f)
            val localHalfWin = 14 // +-140ms janela local
            val minGapUs = mode.minIntervalUs
            val result = mutableListOf<BeatMarker>()
            var lastBeatTimeUs = -minGapUs

            for (frame in 2 until numFrames - 1) {
                val cur = flux[frame]
                if (cur <= flux[frame - 1] || cur < flux[frame + 1]) continue

                var localSum = 0f
                var localCount = 0
                val wStart = max(0, frame - localHalfWin)
                val wEnd = min(numFrames - 1, frame + localHalfWin)
                for (k in wStart..wEnd) {
                    localSum += flux[k]
                    localCount++
                }
                val localAvg = localSum / localCount.coerceAtLeast(1)
                val threshold = max(localAvg * mode.sensitivity, globalMeanFlux * 1.15f)
                    .coerceAtLeast(globalPeak * 0.14f)

                if (cur >= threshold) {
                    val sourceTimeUs = ((frame * hopSize.toLong()) * 1_000_000L) / sampleRate
                    val clipTimeUs = (sourceTimeUs / safeSpeed).toLong()
                    if (clipTimeUs - lastBeatTimeUs >= minGapUs) {
                        lastBeatTimeUs = clipTimeUs
                        result.add(
                            BeatMarker(
                                id = UUID.randomUUID().toString(),
                                timeOffsetUs = clipTimeUs,
                                strength = (cur / globalPeak).coerceIn(0.2f, 1.0f),
                                isAutoGenerated = true
                            )
                        )
                    } else if (result.isNotEmpty() && cur / globalPeak > result.last().strength * 1.25f) {
                        // Substitui por pico mais forte dentro da janela mínima
                        result[result.lastIndex] = result.last().copy(
                            timeOffsetUs = clipTimeUs,
                            strength = (cur / globalPeak).coerceIn(0.2f, 1.0f)
                        )
                        lastBeatTimeUs = clipTimeUs
                    }
                }
            }
            return result
        }
    }
}
