package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import br.com.fpagency.fpedit.domain.model.AudioClip
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.CaptionSourceType
import br.com.fpagency.fpedit.domain.model.CaptionTemplate
import br.com.fpagency.fpedit.domain.model.CaptionTemplateCatalog
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.SubtitleWord
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

data class BuiltInSfx(
    val id: String,
    val label: String,
    val durationUs: Long
)

data class AutoCaptionResult(
    val clips: List<SubtitleClip>,
    val status: TranscriptionStatus,
    val message: String? = null
)

@Singleton
class AudioToolsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val speechTranscriber: SpeechTranscriber
) {
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null

    val builtInSfxCatalog: List<BuiltInSfx> = listOf(
        BuiltInSfx("whoosh", "Whoosh", 800_000L),
        BuiltInSfx("pop", "Pop", 200_000L),
        BuiltInSfx("chime", "Sino", 1_000_000L),
        BuiltInSfx("impact", "Impacto", 550_000L),
        BuiltInSfx("click", "Clique", 140_000L),
        BuiltInSfx("rise", "Subida", 900_000L)
    )

    fun startVoiceoverRecording(): File {
        stopRecorderSafely()
        val dir = File(context.filesDir, "voiceovers").apply { mkdirs() }
        val outFile = File(dir, "narracao_${System.currentTimeMillis()}.m4a")

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        recorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(128000)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }

        mediaRecorder = recorder
        currentRecordingFile = outFile
        return outFile
    }

    fun stopVoiceoverRecording(): File? {
        val file = currentRecordingFile
        stopRecorderSafely()
        currentRecordingFile = null
        return if (file != null && file.exists() && file.length() > 0L) file else null
    }

    fun cancelVoiceoverRecording() {
        val file = currentRecordingFile
        stopRecorderSafely()
        currentRecordingFile = null
        if (file != null && file.exists()) {
            file.delete()
        }
    }

    private fun stopRecorderSafely() {
        val r = mediaRecorder
        mediaRecorder = null
        if (r != null) {
            try {
                r.stop()
            } catch (_: Exception) {}
            try {
                r.release()
            } catch (_: Exception) {}
        }
    }

    suspend fun getOrCreateSfxFile(sfxId: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        val file = File(dir, "sfx_$sfxId.wav")
        if (file.exists() && file.length() > 44L) {
            return@withContext file
        }

        val sampleRate = 44100
        val samples = when (sfxId) {
            "pop" -> synthesizePop(sampleRate)
            "chime" -> synthesizeChime(sampleRate)
            "impact" -> synthesizeImpact(sampleRate)
            "click" -> synthesizeClick(sampleRate)
            "rise" -> synthesizeRise(sampleRate)
            else -> synthesizeWhoosh(sampleRate)
        }

        writeWavFile(file, sampleRate, samples)
        file
    }

    suspend fun generateAutoSubtitles(project: Project): List<SubtitleClip> =
        generateAutoSubtitles(project, AutoCaptionConfig()).clips

    suspend fun generateAutoSubtitles(
        project: Project,
        config: AutoCaptionConfig,
        onProgress: (String) -> Unit = {}
    ): AutoCaptionResult = withContext(Dispatchers.IO) {
        val template = CaptionTemplateCatalog.findById(config.templateId)

        val videoSources = if (config.source == CaptionSourceType.VIDEO || config.source == CaptionSourceType.ALL) {
            project.tracks
                .filter { it.type == TrackType.VIDEO && !it.isMuted }
                .flatMap { it.clips.filterIsInstance<VideoClip>() }
                .filter { !it.isImage && !it.isMuted }
                .sortedBy { it.startPositionUs }
                .map { AudioSourceSlice(it.sourceUri, it.sourceStartUs, it.sourceEndUs, it.startPositionUs, it.playbackSpeed) }
        } else {
            emptyList()
        }

        val audioSources = if (config.source == CaptionSourceType.VOICEOVER || config.source == CaptionSourceType.ALL) {
            val allAudio = project.tracks
                .filter { it.type == TrackType.AUDIO && !it.isMuted }
                .flatMap { it.clips.filterIsInstance<AudioClip>() }
                .filter { !it.isMuted }
                .sortedBy { it.startPositionUs }
            val filtered = if (config.source == CaptionSourceType.VOICEOVER) {
                val voiceovers = allAudio.filter { it.category == "voiceover" }
                voiceovers.ifEmpty { allAudio }
            } else {
                allAudio
            }
            filtered.map { AudioSourceSlice(it.sourceUri, it.sourceStartUs, it.sourceEndUs, it.startPositionUs, it.playbackSpeed) }
        } else {
            emptyList()
        }

        val sources = (videoSources + audioSources).sortedBy { it.timelineStartUs }
        if (sources.isEmpty()) {
            return@withContext AutoCaptionResult(
                clips = emptyList(),
                status = TranscriptionStatus.NO_SPEECH,
                message = if (config.source == CaptionSourceType.VOICEOVER) {
                    "Nenhuma narração ou áudio ativo encontrado na linha do tempo."
                } else {
                    "Nenhum áudio ativo encontrado nos clipes selecionados."
                }
            )
        }

        val allClips = mutableListOf<SubtitleClip>()
        var lastNonSuccessStatus: TranscriptionStatus? = null
        var lastErrorMsg: String? = null
        var resolvedLanguageTag: String? = config.language.bcp47Tag

        for (source in sources) {
            val output = speechTranscriber.transcribeClip(
                uriString = source.uriString,
                sourceStartUs = source.sourceStartUs,
                sourceEndUs = source.sourceEndUs,
                languageTag = resolvedLanguageTag,
                onProgress = onProgress
            )
            if (output.status == TranscriptionStatus.SUCCESS && output.segments.isNotEmpty()) {
                if (resolvedLanguageTag == null && !output.detectedLanguage.isNullOrBlank()) {
                    resolvedLanguageTag = output.detectedLanguage
                }
                val chunked = buildCapCutSubtitleClips(
                    segments = output.segments,
                    timelineStartUs = source.timelineStartUs,
                    playbackSpeed = source.playbackSpeed,
                    template = template,
                    dynamicWordHighlight = config.dynamicWordHighlight
                )
                allClips.addAll(chunked)
            } else {
                if (output.status == TranscriptionStatus.PERMISSION_DENIED) {
                    return@withContext AutoCaptionResult(
                        clips = emptyList(),
                        status = TranscriptionStatus.PERMISSION_DENIED,
                        message = output.errorMessage
                    )
                }
                lastNonSuccessStatus = output.status
                if (!output.errorMessage.isNullOrBlank()) {
                    lastErrorMsg = output.errorMessage
                }
            }
        }

        val finalClips = if (config.removeFillerWords) {
            removeFillerWords(allClips, resolvedLanguageTag)
        } else {
            allClips
        }

        if (finalClips.isNotEmpty()) {
            AutoCaptionResult(
                clips = finalClips.sortedBy { it.startPositionUs },
                status = TranscriptionStatus.SUCCESS
            )
        } else {
            AutoCaptionResult(
                clips = emptyList(),
                status = lastNonSuccessStatus ?: TranscriptionStatus.NO_SPEECH,
                message = lastErrorMsg ?: "Nenhuma fala reconhecida neste áudio."
            )
        }
    }

    fun removeFillerWords(
        clips: List<SubtitleClip>,
        languageTag: String? = null
    ): List<SubtitleClip> {
        return clips.mapNotNull { clip ->
            val cleanedWords = cleanFillerWordList(clip.words, clip.text, languageTag)
            val cleanedText = cleanedWords.joinToString(" ") { it.text }.trim()
            if (cleanedText.isBlank()) {
                null
            } else if (clip.words.isNotEmpty() && cleanedWords.isNotEmpty()) {
                val firstOffset = cleanedWords.first().startOffsetUs.coerceAtLeast(0L)
                val lastEnd = cleanedWords.last().endOffsetUs.coerceAtLeast(firstOffset + 60_000L)
                val newStartUs = clip.startPositionUs + firstOffset
                val newDurationUs = (lastEnd - firstOffset)
                    .coerceAtLeast(300_000L)
                    .coerceAtMost(clip.durationUs)
                val rebasedWords = cleanedWords.map { w ->
                    val wStart = (w.startOffsetUs - firstOffset).coerceIn(0L, newDurationUs)
                    val wEnd = (w.endOffsetUs - firstOffset).coerceIn(wStart + 60_000L, newDurationUs)
                    w.copy(startOffsetUs = wStart, endOffsetUs = wEnd)
                }
                clip.copy(
                    text = cleanedText,
                    startPositionUs = newStartUs,
                    durationUs = newDurationUs,
                    words = rebasedWords
                )
            } else {
                val updatedWords = if (cleanedWords.isNotEmpty()) {
                    cleanedWords
                } else {
                    rebuildProportionalWords(cleanedText, clip.durationUs)
                }
                clip.copy(text = cleanedText, words = updatedWords)
            }
        }
    }

    fun rebuildProportionalWords(text: String, durationUs: Long): List<SubtitleWord> {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val totalDur = durationUs.coerceAtLeast(300_000L)
        val totalWeight = tokens.sumOf { it.length + 1 }.toDouble().coerceAtLeast(1.0)
        var cursor = 0.0
        return tokens.map { token ->
            val weight = (token.length + 1) / totalWeight
            val wDur = totalDur * weight
            val startOffset = cursor.toLong()
            val endOffset = (cursor + wDur).toLong().coerceIn(startOffset + 60_000L, totalDur)
            cursor += wDur
            SubtitleWord(text = token, startOffsetUs = startOffset, endOffsetUs = endOffset)
        }
    }

    private data class AudioSourceSlice(
        val uriString: String,
        val sourceStartUs: Long,
        val sourceEndUs: Long,
        val timelineStartUs: Long,
        val playbackSpeed: Float
    )

    fun buildCapCutSubtitleClips(
        segments: List<TranscribedSegment>,
        timelineStartUs: Long,
        playbackSpeed: Float,
        template: CaptionTemplate = CaptionTemplateCatalog.findById("hormozi_yellow"),
        dynamicWordHighlight: Boolean = true
    ): List<SubtitleClip> {
        val speed = playbackSpeed.coerceAtLeast(0.1f)
        val allWords = mutableListOf<TranscribedWord>()
        for (segment in segments) {
            if (segment.words.isNotEmpty()) {
                allWords.addAll(segment.words)
            } else {
                val tokens = segment.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                if (tokens.isNotEmpty()) {
                    val span = (segment.endMs - segment.startMs).coerceAtLeast(tokens.size * 220L)
                    val perWord = span / tokens.size
                    tokens.forEachIndexed { idx, token ->
                        val s = segment.startMs + idx * perWord
                        allWords.add(TranscribedWord(token, s, s + perWord))
                    }
                }
            }
        }
        if (allWords.isEmpty()) return emptyList()

        val result = mutableListOf<SubtitleClip>()
        val chunk = mutableListOf<TranscribedWord>()
        var charCount = 0

        fun flushChunk() {
            if (chunk.isEmpty()) return
            val firstStartUs = timelineStartUs + ((chunk.first().startMs * 1000L) / speed).toLong()
            val lastEndUs = timelineStartUs + ((chunk.last().endMs * 1000L) / speed).toLong()
            val durationUs = (lastEndUs - firstStartUs).coerceIn(550_000L, 6_000_000L)
            val phraseText = chunk.joinToString(" ") { it.text }.trim()
            if (phraseText.isNotEmpty()) {
                val words = if (dynamicWordHighlight) {
                    chunk.map { w ->
                        val wStart = (((w.startMs * 1000L) / speed).toLong() + timelineStartUs - firstStartUs)
                            .coerceIn(0L, durationUs)
                        val wEnd = (((w.endMs * 1000L) / speed).toLong() + timelineStartUs - firstStartUs)
                            .coerceIn(wStart + 60_000L, durationUs)
                        SubtitleWord(text = w.text, startOffsetUs = wStart, endOffsetUs = wEnd)
                    }
                } else {
                    emptyList()
                }
                result.add(
                    SubtitleClip(
                        id = UUID.randomUUID().toString(),
                        text = phraseText,
                        startPositionUs = firstStartUs,
                        durationUs = durationUs,
                        fontSize = template.fontSize,
                        color = template.textColor,
                        backgroundColor = template.backgroundColor,
                        positionY = 0.84f,
                        isAutoGenerated = true,
                        templateId = template.id,
                        fontFamily = template.fontFamily,
                        highlightColor = template.highlightColor,
                        animation = template.animation,
                        strokeColor = template.strokeColor,
                        words = words
                    )
                )
            }
            chunk.clear()
            charCount = 0
        }

        for (word in allWords) {
            val prevWord = chunk.lastOrNull()
            val gapMs = if (prevWord != null) word.startMs - prevWord.endMs else 0L
            val lastChar = prevWord?.text?.lastOrNull()
            val endsClause = lastChar != null && lastChar in charArrayOf('.', '!', '?', ',', ';', ':') && chunk.size >= 2
            val endsShortSentence = lastChar != null && lastChar in charArrayOf('.', '!', '?') && chunk.isNotEmpty() && gapMs >= 250L
            val exceedsLength = chunk.size >= 5 || (charCount + word.text.length + 1 > 28 && chunk.isNotEmpty())
            if (chunk.isNotEmpty() && (gapMs > 450L || endsClause || endsShortSentence || exceedsLength)) {
                flushChunk()
            }
            chunk.add(word)
            charCount += word.text.length + 1
        }
        flushChunk()

        // Garante zero sobreposição temporal entre legendas consecutivas rápidas
        for (i in 0 until result.lastIndex) {
            val current = result[i]
            val next = result[i + 1]
            val maxAllowedEndUs = next.startPositionUs - 15_000L
            if (current.startPositionUs + current.durationUs > maxAllowedEndUs &&
                next.startPositionUs > current.startPositionUs + 160_000L
            ) {
                val clampedDur = (maxAllowedEndUs - current.startPositionUs).coerceAtLeast(145_000L)
                val clampedWords = current.words.map { w ->
                    val wStart = w.startOffsetUs.coerceIn(0L, clampedDur)
                    val wEnd = w.endOffsetUs.coerceIn(wStart, clampedDur)
                    w.copy(startOffsetUs = wStart, endOffsetUs = wEnd)
                }
                result[i] = current.copy(durationUs = clampedDur, words = clampedWords)
            }
        }

        return result
    }

    private fun cleanFillerWordList(
        words: List<SubtitleWord>,
        fallbackText: String,
        languageTag: String? = null
    ): List<SubtitleWord> {
        val sourceWords = if (words.isNotEmpty()) {
            words
        } else {
            fallbackText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                .map { SubtitleWord(it, 0L, 0L) }
        }
        val isEnglish = languageTag?.startsWith("en", ignoreCase = true) == true
        val filtered = mutableListOf<SubtitleWord>()
        for (word in sourceWords) {
            val normalized = word.text
                .lowercase(Locale.ROOT)
                .replace(Regex("[^\\p{L}\\p{N}]"), "")
            val isFiller = normalized in COMMON_FILLER_WORDS || (isEnglish && normalized == "um")
            val prevWordText = filtered.lastOrNull()?.text.orEmpty()
            val prevEndsWithPunctuation = prevWordText.lastOrNull()?.let { it in charArrayOf(',', '.', '!', '?', ';', ':') } == true
            val prevNormalized = prevWordText
                .lowercase(Locale.ROOT)
                .replace(Regex("[^\\p{L}\\p{N}]"), "")
            val isConsecutiveRepeat = !prevEndsWithPunctuation && normalized.isNotEmpty() && normalized == prevNormalized
            if (!isFiller && !isConsecutiveRepeat) {
                filtered.add(word)
            }
        }
        return filtered
    }

    private fun synthesizeWhoosh(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.8).toInt()
        val out = ShortArray(count)
        var prev = 0.0
        val rand = Random(42)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = sin(PI * t)
            val noise = rand.nextDouble(-1.0, 1.0)
            prev = prev * 0.78 + noise * 0.22
            out[i] = (prev * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizePop(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.18).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val freq = 700.0 * exp(-t * 14.0) + 120.0
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 18.0)
            out[i] = (sin(phase) * env * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeChime(sampleRate: Int): ShortArray {
        val count = (sampleRate * 1.0).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 4.2)
            val wave = 0.6 * sin(2.0 * PI * 880.0 * t) +
                0.3 * sin(2.0 * PI * 1318.5 * t) +
                0.15 * sin(2.0 * PI * 1760.0 * t)
            out[i] = (wave * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeImpact(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.55).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val freq = 140.0 * exp(-t * 7.0) + 38.0
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.5)
            out[i] = (sin(phase) * env * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeClick(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.12).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 45.0)
            val wave = sin(2.0 * PI * 2100.0 * t)
            out[i] = (wave * env * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeRise(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.9).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val norm = i.toDouble() / count
            val t = i.toDouble() / sampleRate
            val freq = 220.0 + 980.0 * norm * norm
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * norm)
            out[i] = (sin(phase) * env * 21000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, sampleRate: Int, samples: ShortArray) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(1.toShort()) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2.toShort())
            putShort(16.toShort())
            put("data".toByteArray())
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { body.putShort(it) }

        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(body.array())
        }
    }

    companion object {
        private val COMMON_FILLER_WORDS = setOf(
            "uh", "uhm", "ahm", "hm", "hmm", "er", "éé", "ãhn", "ahn"
        )
    }
}
