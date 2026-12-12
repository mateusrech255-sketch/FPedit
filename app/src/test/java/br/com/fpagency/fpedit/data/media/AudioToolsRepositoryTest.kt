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
}
