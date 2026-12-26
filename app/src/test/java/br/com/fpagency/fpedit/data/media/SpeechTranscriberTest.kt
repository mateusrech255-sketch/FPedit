package br.com.fpagency.fpedit.data.media

import android.content.Context
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class SpeechTranscriberTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context: Context = mockk(relaxed = true)
    private val hardwareAccelerationManager: HardwareAccelerationManager = mockk(relaxed = true)
    private val transcriber = AndroidSpeechTranscriber(context, hardwareAccelerationManager)

    @Test
    fun `isValidModelDir accepts valid sherpa ONNX model directory`() {
        val dir = tempFolder.newFolder("pt_fastconformer_v1")
        val modelFile = File(dir, "model.int8.onnx")
        RandomAccessFile(modelFile, "rw").use { it.setLength(8_500_000L) }
        val tokensFile = File(dir, "tokens.txt")
        tokensFile.writeText((0..20).joinToString("\n") { "tok_$it $it" })

        assertTrue(transcriber.isValidModelDir(dir))
    }

    @Test
    fun `isValidModelDir rejects missing or undersized model directories`() {
        val emptyDir = tempFolder.newFolder("empty")
        assertFalse(transcriber.isValidModelDir(emptyDir))

        val onlyModel = tempFolder.newFolder("only_model")
        RandomAccessFile(File(onlyModel, "model.int8.onnx"), "rw").use { it.setLength(8_500_000L) }
        assertFalse(transcriber.isValidModelDir(onlyModel))

        val undersizedModel = tempFolder.newFolder("undersized")
        File(undersizedModel, "model.int8.onnx").writeBytes(ByteArray(1024))
        File(undersizedModel, "tokens.txt").writeText((0..20).joinToString("\n") { "tok_$it $it" })
        assertFalse(transcriber.isValidModelDir(undersizedModel))
    }

    @Test
    fun `StreamingAudioResampler16k keeps exact sample count preserves speech and attenuates aliasing`() {
        val sampleRate = 48_000
        val totalInputSamples = sampleRate // 1.0 second
        val chunkSize = 1024 // typical AAC MediaCodec frame

        // 440 Hz vocal-band sine wave
        val vocalInput = FloatArray(totalInputSamples) { i ->
            (0.5 * sin(2.0 * PI * 440.0 * i / sampleRate)).toFloat()
        }
        val vocalResampler = StreamingAudioResampler16k(sampleRate)
        val vocalOutAcc = FloatBufferAccumulator()
        var offset = 0
        while (offset < vocalInput.size) {
            val len = minOf(chunkSize, vocalInput.size - offset)
            vocalResampler.process(vocalInput, offset, len, vocalOutAcc)
            offset += len
        }
        val vocalOut = vocalOutAcc.toFloatArray()
        assertTrue(
            "Expected ~16000 samples, got ${vocalOut.size}",
            vocalOut.size in 15_990..16_010
        )
        val vocalRms = computeRms(vocalOut, start = 1000, end = vocalOut.size - 100)
        assertTrue("Expected vocal band RMS > 0.30, got $vocalRms", vocalRms > 0.30)

        // 13 kHz ultrasonic tone above 16 kHz Nyquist (8 kHz)
        val highInput = FloatArray(totalInputSamples) { i ->
            (0.5 * sin(2.0 * PI * 13_000.0 * i / sampleRate)).toFloat()
        }
        val highResampler = StreamingAudioResampler16k(sampleRate)
        val highOutAcc = FloatBufferAccumulator()
        offset = 0
        while (offset < highInput.size) {
            val len = minOf(chunkSize, highInput.size - offset)
            highResampler.process(highInput, offset, len, highOutAcc)
            offset += len
        }
        val highOut = highOutAcc.toFloatArray()
        val inRms = computeRms(highInput, start = 1000, end = highInput.size)
        val outRms = computeRms(highOut, start = 1000, end = highOut.size - 100)
        val attenuationDb = 20.0 * log10((inRms / outRms.coerceAtLeast(1e-9)))
        assertTrue(
            "Expected > 15 dB anti-aliasing attenuation at 13 kHz, got %.2f dB".format(attenuationDb),
            attenuationDb > 15.0
        )
    }

    @Test
    fun `extractSpeechChunks skips silence captures soft speech and splits long continuous speech`() {
        val sr = 16_000
        // 2s silence + 1s soft speech (amp 0.02) + 2s silence
        val softSpeech = FloatArray(sr * 5)
        for (i in (sr * 2) until (sr * 3)) {
            softSpeech[i] = (0.02 * sin(2.0 * PI * 440.0 * i / sr)).toFloat()
        }
        val chunks = extractSpeechChunks(softSpeech)
        assertEquals(1, chunks.size)
        val chunk = chunks.first()
        assertTrue("Expected pre-roll before 2000ms, got ${chunk.startMs}", chunk.startMs in 1_650L..2_000L)
        assertTrue("Expected post-roll after 3000ms, got ${chunk.endMs}", chunk.endMs in 3_000L..3_400L)

        // 25s continuous speech -> should split cleanly under 24s hard cap
        val longSpeech = FloatArray(sr * 25) { i ->
            (0.05 * sin(2.0 * PI * 300.0 * i / sr)).toFloat()
        }
        val splitChunks = extractSpeechChunks(longSpeech)
        assertTrue("Expected >= 2 split chunks, got ${splitChunks.size}", splitChunks.size >= 2)
        var prevEnd = -1
        for (c in splitChunks) {
            assertTrue("Expected monotonic startSample", c.startSample >= prevEnd)
            assertTrue("Expected chunk <= 24s, got ${c.endMs - c.startMs}ms", (c.endSample - c.startSample) <= 24 * sr)
            prevEnd = c.endSample
        }
        assertEquals(longSpeech.size, splitChunks.last().endSample)
    }

    @Test
    fun `assembleSegmentsFromCtcTokens merges subwords attaches punctuation and keeps monotonic timestamps`() {
        val tokens = arrayOf("▁Olá", ",", "▁pes", "soal", "!", "▁Vamos", "▁test", "ar", ".")
        val timestamps = floatArrayOf(0.10f, 0.25f, 0.40f, 0.55f, 0.70f, 1.00f, 1.15f, 1.30f, 1.45f)

        val segments = assembleSegmentsFromCtcTokens(
            tokens = tokens,
            timestampsSec = timestamps,
            chunkOffsetMs = 2_000L,
            chunkEndMs = 4_000L,
            lang = NeuralLang.PT
        )

        assertEquals(2, segments.size)
        assertEquals("Olá, pessoal!", segments[0].text)
        assertEquals("Vamos testar.", segments[1].text)
        assertEquals(listOf("Olá,", "pessoal!"), segments[0].words.map { it.text })
        assertEquals(listOf("Vamos", "testar."), segments[1].words.map { it.text })

        val allWords = segments.flatMap { it.words }
        assertTrue("Expected chunk offset applied", allWords.first().startMs >= 2_000L)
        for (i in 0 until allWords.lastIndex) {
            assertTrue(
                "Expected monotonic non-overlapping words: ${allWords[i]} vs ${allWords[i + 1]}",
                allWords[i].endMs <= allWords[i + 1].startMs
            )
        }
    }

    @Test
    fun `assembleSegmentsFromCtcTokens capitalizes English sentence starts and pronoun I`() {
        val tokens = arrayOf("▁hello", "▁i", "'m", "▁ready", ".")
        val timestamps = floatArrayOf(0.10f, 0.35f, 0.45f, 0.65f, 0.90f)

        val segments = assembleSegmentsFromCtcTokens(
            tokens = tokens,
            timestampsSec = timestamps,
            chunkOffsetMs = 0L,
            chunkEndMs = 2_000L,
            lang = NeuralLang.EN_US
        )

        assertEquals(1, segments.size)
        assertEquals("Hello I'm ready.", segments.first().text)
    }

    private fun computeRms(samples: FloatArray, start: Int, end: Int): Double {
        var sumSq = 0.0
        val count = (end - start).coerceAtLeast(1)
        for (i in start until end) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / count)
    }
}
