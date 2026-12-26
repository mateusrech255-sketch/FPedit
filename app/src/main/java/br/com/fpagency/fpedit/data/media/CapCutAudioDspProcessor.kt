package br.com.fpagency.fpedit.data.media

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import br.com.fpagency.fpedit.domain.model.AudioEnhancementSettings
import br.com.fpagency.fpedit.domain.model.VoiceIsolationMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Processador de áudio em tempo real (ExoPlayer Preview + Media3 Transformer Export)
 * implementando os recursos do CapCut:
 * - Volume até 1000% (0.0f .. 10.0f) com soft-limiter sem distorção digital
 * - Redução de ruído espectral (STFT 1024-pt + filtro passa-alta 85Hz + estimativa adaptativa de piso)
 * - Isolamento de voz (Manter voz / Remover voz via separação Mid/Side e máscara espectral vocal)
 */
@OptIn(UnstableApi::class)
class CapCutAudioDspProcessor(
    initialVolumeGain: Float = 1.0f,
    initialEnhancement: AudioEnhancementSettings = AudioEnhancementSettings(),
    private val fadeInUs: Long = 0L,
    private val fadeOutUs: Long = 0L,
    private val clipDurationUs: Long = 0L
) : BaseAudioProcessor() {

    @Volatile
    private var volumeGain: Float = initialVolumeGain.coerceIn(0f, 10f)

    @Volatile
    private var noiseReductionEnabled: Boolean = initialEnhancement.noiseReductionEnabled

    @Volatile
    private var noiseReductionIntensity: Float = initialEnhancement.noiseReductionIntensity.coerceIn(0f, 1f)

    @Volatile
    private var voiceIsolationMode: VoiceIsolationMode = initialEnhancement.voiceIsolationMode

    @Volatile
    private var voiceIsolationIntensity: Float = initialEnhancement.voiceIsolationIntensity.coerceIn(0f, 1f)

    private var sampleRate: Int = 44100
    private var channelCount: Int = 2

    // Buffers OLA (Overlap-Add) de STFT por canal
    private var inRing0 = FloatArray(FFT_SIZE)
    private var inRing1 = FloatArray(FFT_SIZE)
    private var outAccum0 = FloatArray(FFT_SIZE)
    private var outAccum1 = FloatArray(FFT_SIZE)
    private var outReady0 = FloatArray(HOP_SIZE)
    private var outReady1 = FloatArray(HOP_SIZE)
    private var hopFillCount: Int = 0

    // Janela seno para análise e síntese: w^2[i] + w^2[i + N/2] = 1.0 exato em 50% overlap
    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        sin(PI * i / FFT_SIZE).toFloat()
    }
    private val fftRe0 = FloatArray(FFT_SIZE)
    private val fftIm0 = FloatArray(FFT_SIZE)
    private val fftRe1 = FloatArray(FFT_SIZE)
    private val fftIm1 = FloatArray(FFT_SIZE)

    // Estimativa adaptativa do piso de ruído e suavização temporal de ganhos
    private val halfBins = FFT_SIZE / 2 + 1
    private val noisePower0 = FloatArray(halfBins) { 1e-5f }
    private val noisePower1 = FloatArray(halfBins) { 1e-5f }
    private val prevGain0 = FloatArray(halfBins) { 1f }
    private val prevGain1 = FloatArray(halfBins) { 1f }
    private val binGain0 = FloatArray(halfBins) { 1f }
    private val binGain1 = FloatArray(halfBins) { 1f }
    private var stftFramesSeen: Int = 0
    private var processedFrames: Long = 0L

    fun updateSettings(
        volumeGain: Float = this.volumeGain,
        enhancement: AudioEnhancementSettings = AudioEnhancementSettings(
            noiseReductionEnabled = this.noiseReductionEnabled,
            noiseReductionIntensity = this.noiseReductionIntensity,
            voiceIsolationMode = this.voiceIsolationMode,
            voiceIsolationIntensity = this.voiceIsolationIntensity
        )
    ) {
        this.volumeGain = volumeGain.coerceIn(0f, 10f)
        this.noiseReductionEnabled = enhancement.noiseReductionEnabled
        this.noiseReductionIntensity = enhancement.noiseReductionIntensity.coerceIn(0f, 1f)
        this.voiceIsolationMode = enhancement.voiceIsolationMode
        this.voiceIsolationIntensity = enhancement.voiceIsolationIntensity.coerceIn(0f, 1f)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.channelCount !in 1..2
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        resetDspState()
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        resetDspState()
    }

    override fun onReset() {
        resetDspState()
    }

    private fun resetDspState() {
        inRing0.fill(0f)
        inRing1.fill(0f)
        outAccum0.fill(0f)
        outAccum1.fill(0f)
        outReady0.fill(0f)
        outReady1.fill(0f)
        hopFillCount = 0
        noisePower0.fill(1e-5f)
        noisePower1.fill(1e-5f)
        prevGain0.fill(1f)
        prevGain1.fill(1f)
        stftFramesSeen = 0
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val bytesPerFrame = 2 * channelCount
        val frameCount = remaining / bytesPerFrame
        if (frameCount <= 0) return

        val gain = volumeGain
        val nrEnabled = noiseReductionEnabled && noiseReductionIntensity > 0.02f
        val viMode = voiceIsolationMode
        val viIntensity = voiceIsolationIntensity
        val needsSpectralDsp = nrEnabled || (viMode != VoiceIsolationMode.NONE && viIntensity > 0.02f)
        val hasFadeEnvelope = clipDurationUs > 0L && (fadeInUs > 0L || fadeOutUs > 0L)

        val outBuf = replaceOutputBuffer(frameCount * bytesPerFrame)
        outBuf.order(ByteOrder.LITTLE_ENDIAN)

        // Caminho rápido: sem DSP espectral (apenas ganho até 1000% com soft-limiter, fade ou bypass)
        if (!needsSpectralDsp) {
            if (abs(gain - 1.0f) < 0.005f && !hasFadeEnvelope) {
                processedFrames += frameCount
                outBuf.put(inputBuffer)
                outBuf.flip()
                return
            }
            for (i in 0 until frameCount) {
                val frameGain = gain * computeFadeGain(processedFrames, hasFadeEnvelope)
                processedFrames++
                for (ch in 0 until channelCount) {
                    val sample = inputBuffer.short.toFloat() / 32768f
                    val scaled = applySoftLimiter(sample * frameGain)
                    outBuf.putShort((scaled * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                }
            }
            outBuf.flip()
            return
        }

        // Caminho DSP espectral STFT (50% overlap, janela seno 1024 amostras -> soma exata 1.0)
        for (i in 0 until frameCount) {
            val s0 = inputBuffer.short.toFloat() / 32768f
            val s1 = if (channelCount == 2) inputBuffer.short.toFloat() / 32768f else s0

            inRing0[HOP_SIZE + hopFillCount] = s0
            inRing1[HOP_SIZE + hopFillCount] = s1

            val frameGain = gain * computeFadeGain(processedFrames, hasFadeEnvelope)
            processedFrames++
            val out0 = applySoftLimiter(outReady0[hopFillCount] * frameGain)
            outBuf.putShort((out0 * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            if (channelCount == 2) {
                val out1 = applySoftLimiter(outReady1[hopFillCount] * frameGain)
                outBuf.putShort((out1 * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            }

            hopFillCount++
            if (hopFillCount >= HOP_SIZE) {
                processStftHop(
                    nrEnabled = nrEnabled,
                    nrIntensity = noiseReductionIntensity,
                    viMode = viMode,
                    viIntensity = viIntensity
                )
                // Emite o bloco OLA completo (cauda anterior + cabeça atual) para outReady
                System.arraycopy(outAccum0, 0, outReady0, 0, HOP_SIZE)
                System.arraycopy(outAccum1, 0, outReady1, 0, HOP_SIZE)
                // Desliza entrada e acumulador de saída por HOP_SIZE
                System.arraycopy(inRing0, HOP_SIZE, inRing0, 0, HOP_SIZE)
                System.arraycopy(inRing1, HOP_SIZE, inRing1, 0, HOP_SIZE)
                System.arraycopy(outAccum0, HOP_SIZE, outAccum0, 0, HOP_SIZE)
                System.arraycopy(outAccum1, HOP_SIZE, outAccum1, 0, HOP_SIZE)
                outAccum0.fill(0f, HOP_SIZE, FFT_SIZE)
                outAccum1.fill(0f, HOP_SIZE, FFT_SIZE)
                hopFillCount = 0
            }
        }
        outBuf.flip()
    }

    private fun processStftHop(
        nrEnabled: Boolean,
        nrIntensity: Float,
        viMode: VoiceIsolationMode,
        viIntensity: Float
    ) {
        stftFramesSeen++
        val isStereo = channelCount == 2

        // Para isolamento de voz em estéreo, operamos no domínio Mid/Side
        val useMidSide = isStereo && viMode != VoiceIsolationMode.NONE && viIntensity > 0.02f
        if (useMidSide) {
            for (i in 0 until FFT_SIZE) {
                val w = hannWindow[i]
                val l = inRing0[i] * w
                val r = inRing1[i] * w
                fftRe0[i] = (l + r) * 0.5f // Mid
                fftIm0[i] = 0f
                fftRe1[i] = (l - r) * 0.5f // Side
                fftIm1[i] = 0f
            }
            fft(fftRe0, fftIm0, invert = false)
            fft(fftRe1, fftIm1, invert = false)
        } else {
            for (i in 0 until FFT_SIZE) {
                val w = hannWindow[i]
                fftRe0[i] = inRing0[i] * w
                fftIm0[i] = 0f
                if (isStereo) {
                    fftRe1[i] = inRing1[i] * w
                    fftIm1[i] = 0f
                }
            }
            fft(fftRe0, fftIm0, invert = false)
            if (isStereo) fft(fftRe1, fftIm1, invert = false)
        }

        val freqPerBin = sampleRate.toFloat() / FFT_SIZE.toFloat()

        // Calcula ganhos por bin de frequência
        for (k in 0 until halfBins) {
            val freq = k * freqPerBin
            val p0 = fftRe0[k] * fftRe0[k] + fftIm0[k] * fftIm0[k]
            var g0 = 1.0f
            var g1 = 1.0f

            if (nrEnabled) {
                g0 *= computeNoiseReductionGain(
                    bin = k,
                    freqHz = freq,
                    power = p0,
                    noiseFloor = noisePower0,
                    prevGain = prevGain0,
                    intensity = nrIntensity
                )
                if (isStereo) {
                    val p1 = fftRe1[k] * fftRe1[k] + fftIm1[k] * fftIm1[k]
                    g1 *= computeNoiseReductionGain(
                        bin = k,
                        freqHz = freq,
                        power = p1,
                        noiseFloor = noisePower1,
                        prevGain = prevGain1,
                        intensity = nrIntensity
                    )
                }
            }

            when (viMode) {
                VoiceIsolationMode.KEEP_VOICE -> {
                    val voiceBandWeight = computeVoiceBandMask(freq)
                    val nonVoiceAtten = 1.0f - (1.0f - voiceBandWeight) * (0.86f * viIntensity)
                    val clarityBoost = if (freq in 250f..3600f) (1.0f + 0.22f * viIntensity) else 1.0f
                    g0 *= nonVoiceAtten * clarityBoost
                    if (useMidSide) {
                        // Atenua componente estéreo (Side), mantendo o centro vocal (Mid)
                        g1 *= (1.0f - 0.88f * viIntensity)
                    } else if (isStereo) {
                        g1 *= nonVoiceAtten * clarityBoost
                    }
                }
                VoiceIsolationMode.REMOVE_VOICE -> {
                    // Atenua frequências vocais no canal central (Mid), preservando graves e Side
                    val vocalCutMask = when {
                        freq < 140f -> 0.0f // mantém bumbo/baixo
                        freq < 220f -> (freq - 140f) / 80f
                        freq <= 4200f -> 1.0f
                        freq <= 6500f -> 1.0f - ((freq - 4200f) / 2300f) * 0.7f
                        else -> 0.2f
                    }
                    g0 *= (1.0f - vocalCutMask * 0.88f * viIntensity)
                    if (useMidSide) {
                        g1 *= (1.0f + 0.18f * viIntensity)
                    }
                }
                VoiceIsolationMode.NONE -> Unit
            }

            binGain0[k] = g0.coerceIn(0.03f, 1.45f)
            binGain1[k] = g1.coerceIn(0.03f, 1.45f)
        }

        // Suavização espectral leve [0.2, 0.6, 0.2] reduz artefatos de ruído musical
        for (k in 0 until halfBins) {
            val g0Smooth = if (k in 1 until halfBins - 1) {
                0.2f * binGain0[k - 1] + 0.6f * binGain0[k] + 0.2f * binGain0[k + 1]
            } else {
                binGain0[k]
            }
            applyBinGainSymmetrically(fftRe0, fftIm0, k, g0Smooth)

            if (isStereo) {
                val g1Smooth = if (k in 1 until halfBins - 1) {
                    0.2f * binGain1[k - 1] + 0.6f * binGain1[k] + 0.2f * binGain1[k + 1]
                } else {
                    binGain1[k]
                }
                applyBinGainSymmetrically(fftRe1, fftIm1, k, g1Smooth)
            }
        }

        fft(fftRe0, fftIm0, invert = true)
        if (isStereo) fft(fftRe1, fftIm1, invert = true)

        // Overlap-Add com janela seno: w^2[i] + w^2[i + N/2] = 1.0 (ganho unitário exato)
        if (useMidSide) {
            for (i in 0 until FFT_SIZE) {
                val mid = fftRe0[i] * hannWindow[i]
                val side = fftRe1[i] * hannWindow[i]
                outAccum0[i] += mid + side
                outAccum1[i] += mid - side
            }
        } else {
            for (i in 0 until FFT_SIZE) {
                val w = hannWindow[i]
                outAccum0[i] += fftRe0[i] * w
                if (isStereo) {
                    outAccum1[i] += fftRe1[i] * w
                }
            }
        }
    }

    private fun computeNoiseReductionGain(
        bin: Int,
        freqHz: Float,
        power: Float,
        noiseFloor: FloatArray,
        prevGain: FloatArray,
        intensity: Float
    ): Float {
        // Filtro passa-alta suave abaixo de 85Hz para eliminar vento e ruído de manuseio
        val hpFactor = if (freqHz < 85f) {
            (freqHz / 85f).coerceIn(0.08f, 1f)
        } else {
            1f
        }

        // Normaliza potência do bin FFT pela escala do tamanho da janela (~[0..1] para seno de escala completa)
        val normScale = 1.0f / (FFT_SIZE * FFT_SIZE * 0.25f)
        val normPower = power * normScale

        val currentNoise = noiseFloor[bin]
        val updatedNoise = when {
            stftFramesSeen <= 3 -> {
                // Inicializa piso apenas até -26dBFS para não classificar fala inicial forte como ruído
                val seeded = normPower.coerceAtMost(0.0025f)
                if (stftFramesSeen == 1) seeded else (currentNoise * 0.6f + seeded * 0.4f)
            }
            normPower < currentNoise -> currentNoise * 0.72f + normPower * 0.28f
            else -> minOf(currentNoise * 1.015f + 1e-7f, currentNoise * 0.997f + normPower * 0.003f)
        }.coerceIn(1e-7f, 0.01f)
        noiseFloor[bin] = updatedNoise

        val overSubAlpha = 1.4f + 2.8f * intensity
        val minFloor = 1.0f - 0.92f * intensity
        val cleanPower = max(0f, normPower - overSubAlpha * updatedNoise)
        val rawGain = (cleanPower / (normPower + 1e-8f)).coerceIn(minFloor, 1.0f)
        val smoothed = (0.40f * prevGain[bin] + 0.60f * rawGain) * hpFactor
        prevGain[bin] = smoothed
        return smoothed
    }

    private fun computeVoiceBandMask(freqHz: Float): Float {
        return when {
            freqHz < 85f -> 0.08f
            freqHz < 180f -> 0.08f + ((freqHz - 85f) / 95f) * 0.72f
            freqHz <= 4200f -> 1.0f
            freqHz <= 7200f -> 1.0f - ((freqHz - 4200f) / 3000f) * 0.78f
            else -> 0.15f
        }
    }

    private fun applyBinGainSymmetrically(re: FloatArray, im: FloatArray, bin: Int, gain: Float) {
        re[bin] *= gain
        im[bin] *= gain
        if (bin in 1 until (FFT_SIZE / 2)) {
            val mirror = FFT_SIZE - bin
            re[mirror] *= gain
            im[mirror] *= gain
        }
    }

    private fun computeFadeGain(frameIndex: Long, hasFadeEnvelope: Boolean): Float {
        if (!hasFadeEnvelope) return 1f
        val safeSr = sampleRate.coerceAtLeast(1).toLong()
        val timeUs = (frameIndex * 1_000_000L) / safeSr
        val fadeInGain = if (fadeInUs > 0L && timeUs < fadeInUs) {
            (timeUs.toFloat() / fadeInUs.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val remainingUs = (clipDurationUs - timeUs).coerceAtLeast(0L)
        val fadeOutGain = if (fadeOutUs > 0L && remainingUs < fadeOutUs) {
            (remainingUs.toFloat() / fadeOutUs.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        return (fadeInGain * fadeOutGain).coerceIn(0f, 1f)
    }

    private fun applySoftLimiter(sample: Float): Float {
        val absVal = abs(sample)
        if (absVal <= 0.84f) return sample
        val sign = if (sample >= 0f) 1f else -1f
        val excess = (absVal - 0.84f) / 0.16f
        return sign * (0.84f + 0.158f * tanh(excess.toDouble()).toFloat())
    }

    /**
     * Radix-2 Cooley-Tukey FFT in-place (tamanho fixo potência de 2 = 1024).
     */
    private fun fft(re: FloatArray, im: FloatArray, invert: Boolean) {
        val n = FFT_SIZE
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]
                re[i] = re[j]
                re[j] = tr
                val ti = im[i]
                im[i] = im[j]
                im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val half = len shr 1
            val angle = (2.0 * PI / len) * if (invert) 1.0 else -1.0
            val wLenRe = cos(angle).toFloat()
            val wLenIm = sin(angle).toFloat()

            var i = 0
            while (i < n) {
                var wRe = 1.0f
                var wIm = 0.0f
                for (k in 0 until half) {
                    val idx1 = i + k
                    val idx2 = idx1 + half
                    val uRe = re[idx1]
                    val uIm = im[idx1]
                    val vRe = re[idx2] * wRe - im[idx2] * wIm
                    val vIm = re[idx2] * wIm + im[idx2] * wRe
                    re[idx1] = uRe + vRe
                    im[idx1] = uIm + vIm
                    re[idx2] = uRe - vRe
                    im[idx2] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }

        if (invert) {
            val invN = 1.0f / n.toFloat()
            for (i in 0 until n) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }

    companion object {
        const val FFT_SIZE = 1024
        const val HOP_SIZE = 512
    }
}
