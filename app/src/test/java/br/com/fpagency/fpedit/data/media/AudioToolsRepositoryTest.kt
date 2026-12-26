package br.com.fpagency.fpedit.data.media

import android.content.Context
import br.com.fpagency.fpedit.domain.model.AutoCaptionConfig
import br.com.fpagency.fpedit.domain.model.CaptionLanguage
import br.com.fpagency.fpedit.domain.model.CaptionSourceType
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.SubtitleClip
import br.com.fpagency.fpedit.domain.model.SubtitleWord
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioToolsRepositoryTest {

    private val context: Context = mockk(relaxed = true)
    private val speechTranscriber: SpeechTranscriber = mockk()
    private val repository = AudioToolsRepository(context, speechTranscriber)

    private fun sampleProject(): Project {
        val videoClip = VideoClip(
            id = "v1",
            sourceUri = "file:///video.mp4",
            startPositionUs = 1_000_000L,
            sourceStartUs = 0L,
            sourceEndUs = 6_000_000L,
            durationUs = 3_000_000L,
            playbackSpeed = 2.0f,
            volume = 1.0f,
            rotation = 0
        )
        return Project(
            id = "p1",
            name = "Projeto",
            thumbnail = null,
            createdAt = 0L,
            updatedAt = 0L,
            durationUs = 4_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            aspectRatio = 9f / 16f,
            tracks = listOf(
                TimelineTrack(
                    id = "t-video",
                    projectId = "p1",
                    type = TrackType.VIDEO,
                    name = "Video",
                    clips = listOf(videoClip),
                    isMuted = false,
                    isVisible = true,
                    volume = 1.0f,
                    order = 0
                )
            ),
            exportSettings = ExportSettings("mp4", "1080p", 30, 10000, "h264", false, false, false)
        )
    }

    @Test
    fun `generateAutoSubtitles chunks CapCut segments applies template and removes filler words`() = runTest {
        val segment = TranscribedSegment(
            text = "Olá pessoal éé hoje vamos testar legendas incríveis no editor",
            words = listOf(
                TranscribedWord("Olá", 0L, 400L),
                TranscribedWord("pessoal", 420L, 900L),
                TranscribedWord("éé", 920L, 1200L),
                TranscribedWord("hoje", 1250L, 1600L),
                TranscribedWord("vamos", 1620L, 2000L),
                TranscribedWord("testar", 2020L, 2450L),
                TranscribedWord("legendas", 2480L, 3000L),
                TranscribedWord("incríveis", 3020L, 3600L),
                TranscribedWord("no", 3620L, 3850L),
                TranscribedWord("editor", 3870L, 4400L)
            ),
            startMs = 0L,
            endMs = 4400L
        )

        coEvery {
            speechTranscriber.transcribeClip(
                uriString = "file:///video.mp4",
                sourceStartUs = 0L,
                sourceEndUs = 6_000_000L,
                languageTag = "pt-BR",
                onProgress = any()
            )
        } returns TranscriptionOutput(
            segments = listOf(segment),
            durationMs = 6000L,
            status = TranscriptionStatus.SUCCESS
        )

        val config = AutoCaptionConfig(
            source = CaptionSourceType.VIDEO,
            language = CaptionLanguage.PT_BR,
            templateId = "hormozi_yellow",
            removeFillerWords = true,
            dynamicWordHighlight = true
        )

        val result = repository.generateAutoSubtitles(sampleProject(), config)

        assertEquals(TranscriptionStatus.SUCCESS, result.status)
        assertTrue(result.clips.size >= 2)
        val joined = result.clips.joinToString(" ") { it.text }
        assertFalse(joined.contains("éé"))
        assertTrue(joined.contains("Olá pessoal"))
        assertTrue(joined.contains("editor"))

        val first = result.clips.first()
        assertEquals("hormozi_yellow", first.templateId)
        assertEquals("karaoke", first.animation)
        assertEquals("#FFE600", first.highlightColor)
        assertEquals(1_000_000L, first.startPositionUs)
        assertTrue(first.words.isNotEmpty())
    }

    @Test
    fun `removeFillerWords removes standalone hesitations and keeps meaningful words`() {
        val clip = SubtitleClip(
            id = "s1",
            text = "hm então uh vamos começar agora",
            startPositionUs = 0L,
            durationUs = 2_000_000L,
            words = listOf(
                SubtitleWord("hm", 0L, 300_000L),
                SubtitleWord("então", 300_000L, 700_000L),
                SubtitleWord("uh", 700_000L, 950_000L),
                SubtitleWord("vamos", 950_000L, 1_300_000L),
                SubtitleWord("começar", 1_300_000L, 1_650_000L),
                SubtitleWord("agora", 1_650_000L, 2_000_000L)
            )
        )

        val cleaned = repository.removeFillerWords(listOf(clip))
        assertEquals(1, cleaned.size)
        assertEquals("então vamos começar agora", cleaned.first().text)
        assertEquals(4, cleaned.first().words.size)
    }

    @Test
    fun `removeFillerWords preserves Portuguese article um when language is pt-BR`() {
        val clip = SubtitleClip(
            id = "s-pt",
            text = "Eu fiz um vídeo hoje",
            startPositionUs = 1_000_000L,
            durationUs = 2_000_000L,
            words = listOf(
                SubtitleWord("Eu", 0L, 300_000L),
                SubtitleWord("fiz", 300_000L, 650_000L),
                SubtitleWord("um", 650_000L, 850_000L),
                SubtitleWord("vídeo", 850_000L, 1_400_000L),
                SubtitleWord("hoje", 1_400_000L, 2_000_000L)
            )
        )

        val cleanedPt = repository.removeFillerWords(listOf(clip), languageTag = "pt-BR")
        assertEquals("Eu fiz um vídeo hoje", cleanedPt.first().text)

        val cleanedEn = repository.removeFillerWords(listOf(clip), languageTag = "en-US")
        assertEquals("Eu fiz vídeo hoje", cleanedEn.first().text)
    }

    @Test
    fun `removeFillerWords shifts startPositionUs and rebases words when leading filler is removed`() {
        val clip = SubtitleClip(
            id = "s-lead",
            text = "hm vamos testar agora",
            startPositionUs = 1_000_000L,
            durationUs = 2_000_000L,
            words = listOf(
                SubtitleWord("hm", 0L, 350_000L),
                SubtitleWord("vamos", 400_000L, 900_000L),
                SubtitleWord("testar", 920_000L, 1_400_000L),
                SubtitleWord("agora", 1_420_000L, 1_950_000L)
            )
        )

        val cleaned = repository.removeFillerWords(listOf(clip), languageTag = "pt-BR").single()
        assertEquals("vamos testar agora", cleaned.text)
        assertEquals(1_400_000L, cleaned.startPositionUs)
        assertEquals(1_550_000L, cleaned.durationUs)
        assertEquals(0L, cleaned.words.first().startOffsetUs)
        assertEquals(500_000L, cleaned.words.first().endOffsetUs)
        assertEquals(1_550_000L, cleaned.words.last().endOffsetUs)
    }

    @Test
    fun `buildCapCutSubtitleClips prevents overlap between consecutive rapid captions`() {
        val segment = TranscribedSegment(
            text = "Oi! Tudo bem?",
            words = listOf(
                TranscribedWord("Oi!", 1_000L, 1_120L),
                TranscribedWord("Tudo", 1_400L, 1_650L),
                TranscribedWord("bem?", 1_660L, 1_950L)
            ),
            startMs = 1_000L,
            endMs = 1_950L
        )

        val clips = repository.buildCapCutSubtitleClips(
            segments = listOf(segment),
            timelineStartUs = 0L,
            playbackSpeed = 1.0f
        )

        assertEquals(2, clips.size)
        val firstEndUs = clips[0].startPositionUs + clips[0].durationUs
        assertTrue(
            "Expected no overlap: firstEndUs=$firstEndUs vs secondStartUs=${clips[1].startPositionUs}",
            firstEndUs <= clips[1].startPositionUs
        )
    }
}
