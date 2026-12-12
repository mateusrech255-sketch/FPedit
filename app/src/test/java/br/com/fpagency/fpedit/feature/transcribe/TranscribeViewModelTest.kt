package br.com.fpagency.fpedit.feature.transcribe

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.data.media.AudioToolsRepository
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.media.SpeechTranscriber
import br.com.fpagency.fpedit.data.media.TranscribedSegment
import br.com.fpagency.fpedit.data.media.TranscribedWord
import br.com.fpagency.fpedit.data.media.TranscriptionOutput
import br.com.fpagency.fpedit.data.media.TranscriptionStatus
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranscribeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val speechTranscriber: SpeechTranscriber = mockk(relaxed = true)
    private val mediaInspector: MediaInspector = mockk(relaxed = true)
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)
    private val audioToolsRepository: AudioToolsRepository = AudioToolsRepository(context, speechTranscriber)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        coEvery { userPreferencesRepository.getSnapshot() } returns UserPreferences()
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val str = firstArg<String>()
            val uri = mockk<Uri>(relaxed = true)
            every { uri.scheme } returns if (str.startsWith("content://")) "content" else "file"
            every { uri.lastPathSegment } returns str.substringAfterLast('/')
            uri
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Uri::class)
    }

    private fun createViewModel() = TranscribeViewModel(
        speechTranscriber = speechTranscriber,
        mediaInspector = mediaInspector,
        audioToolsRepository = audioToolsRepository,
        projectRepository = projectRepository,
        userPreferencesRepository = userPreferencesRepository,
        context = context
    ).apply {
        ioDispatcher = testDispatcher
    }

    private fun sampleProject(
        id: String,
        name: String,
        isImage: Boolean = false,
        playbackSpeed: Float = 1.0f,
        startPositionUs: Long = 0L
    ): Project {
        val clip = VideoClip(
            id = "clip_$id",
            sourceUri = "content://media/$id.mp4",
            startPositionUs = startPositionUs,
            sourceStartUs = 0L,
            sourceEndUs = 10_000_000L,
            durationUs = 10_000_000L,
            playbackSpeed = playbackSpeed,
            volume = 1.0f,
            rotation = 0,
            isImage = isImage
        )
        return Project(
            id = id,
            name = name,
            thumbnail = clip.sourceUri,
            createdAt = 1L,
            updatedAt = 2L,
            durationUs = 10_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            aspectRatio = 9f / 16f,
            tracks = listOf(
                TimelineTrack(
                    id = "track_$id",
                    projectId = id,
                    type = TrackType.VIDEO,
                    name = "Vídeo 1",
                    clips = listOf(clip),
                    isMuted = false,
                    isVisible = true,
                    volume = 1.0f,
                    order = 0
                )
            ),
            exportSettings = ExportSettings("mp4", "1080p", 30, 15000, "h264", false, false, false)
        )
    }

    @Test
    fun `recentVideoProjects filters out image-only projects`() = runTest {
        val videoProj = sampleProject("v1", "Video", isImage = false)
        val photoProj = sampleProject("p1", "Foto", isImage = true)
        every { projectRepository.getAllProjects() } returns flowOf(listOf(videoProj, photoProj))

        val vm = createViewModel()

        assertEquals(1, vm.uiState.value.recentVideoProjects.size)
        assertEquals("v1", vm.uiState.value.recentVideoProjects.first().id)
    }

    @Test
    fun `transcribeVideoUri populates segments fullText and detectedLanguage on success`() = runTest {
        every { mediaInspector.inspectMedia("file:///sdcard/aula.mp4") } returns MediaMetadataResult(
            durationUs = 8_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0,
            isImage = false
        )
        coEvery {
            speechTranscriber.transcribeClip(
                uriString = "file:///sdcard/aula.mp4",
                sourceStartUs = 0L,
                sourceEndUs = 8_000_000L,
                languageTag = null,
                onProgress = any()
            )
        } returns TranscriptionOutput(
            status = TranscriptionStatus.SUCCESS,
            segments = listOf(
                TranscribedSegment(
                    text = "Olá pessoal tudo bem",
                    words = listOf(
                        TranscribedWord("Olá", 0L, 400L),
                        TranscribedWord("pessoal", 450L, 900L),
                        TranscribedWord("tudo", 950L, 1200L),
                        TranscribedWord("bem", 1250L, 1600L)
                    ),
                    startMs = 0L,
                    endMs = 1600L
                ),
                TranscribedSegment(
                    text = "Sejam bem vindos",
                    words = listOf(
                        TranscribedWord("Sejam", 2000L, 2400L),
                        TranscribedWord("bem", 2450L, 2700L),
                        TranscribedWord("vindos", 2750L, 3300L)
                    ),
                    startMs = 2000L,
                    endMs = 3300L
                )
            ),
            detectedLanguage = "pt-BR",
            durationMs = 8000L
        )

        val vm = createViewModel()
        vm.transcribeVideoUri("file:///sdcard/aula.mp4")

        val state = vm.uiState.value
        assertFalse(state.isTranscribing)
        assertEquals(TranscriptionStatus.SUCCESS, state.status)
        assertEquals("pt-BR", state.detectedLanguage)
        assertEquals(2, state.segments.size)
        assertEquals("Olá pessoal tudo bem\nSejam bem vindos", state.fullText)
        assertEquals(7, state.wordCount)
    }

    @Test
    fun `transcribeVideoUri sets errorMessage when no speech is detected`() = runTest {
        every { mediaInspector.inspectMedia("file:///sdcard/silent.mp4") } returns MediaMetadataResult(
            durationUs = 4_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0,
            isImage = false
        )
        coEvery {
            speechTranscriber.transcribeClip(any(), any(), any(), any(), any())
        } returns TranscriptionOutput(
            status = TranscriptionStatus.NO_SPEECH,
            segments = emptyList(),
            errorMessage = "Nenhuma fala reconhecida neste trecho."
        )

        val vm = createViewModel()
        vm.transcribeVideoUri("file:///sdcard/silent.mp4")

        val state = vm.uiState.value
        assertFalse(state.isTranscribing)
        assertTrue(state.segments.isEmpty())
        assertEquals("Nenhuma fala reconhecida neste trecho.", state.errorMessage)
    }

    @Test
    fun `transcribeProject maps segment timestamps using clip startPositionUs and speed`() = runTest {
        val proj = sampleProject(
            id = "proj1",
            name = "Meu Projeto",
            isImage = false,
            playbackSpeed = 2.0f,
            startPositionUs = 3_000_000L // 3000ms
        )
        coEvery {
            speechTranscriber.transcribeClip(
                uriString = "content://media/proj1.mp4",
                sourceStartUs = 0L,
                sourceEndUs = 10_000_000L,
                languageTag = any(),
                onProgress = any()
            )
        } returns TranscriptionOutput(
            status = TranscriptionStatus.SUCCESS,
            segments = listOf(
                TranscribedSegment(
                    text = "Teste rápido",
                    words = listOf(
                        TranscribedWord("Teste", 1000L, 1800L),
                        TranscribedWord("rápido", 2000L, 3000L)
                    ),
                    startMs = 1000L,
                    endMs = 3000L
                )
            ),
            detectedLanguage = "pt-BR"
        )

        val vm = createViewModel()
        vm.transcribeProject(proj)

        val seg = vm.uiState.value.segments.single()
        assertEquals(3500L, seg.startMs) // 3000 + 1000/2
        assertEquals(4500L, seg.endMs)   // 3000 + 3000/2
    }

    @Test
    fun `updateSegmentText and buildExportableText reflect edits and timestamp flag`() = runTest {
        every { mediaInspector.inspectMedia(any()) } returns MediaMetadataResult(
            durationUs = 5_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0,
            isImage = false
        )
        coEvery {
            speechTranscriber.transcribeClip(any(), any(), any(), any(), any())
        } returns TranscriptionOutput(
            status = TranscriptionStatus.SUCCESS,
            segments = listOf(
                TranscribedSegment(
                    text = "Texto antigo",
                    words = emptyList(),
                    startMs = 2000L,
                    endMs = 5000L
                )
            )
        )

        val vm = createViewModel()
        vm.transcribeVideoUri("file:///sdcard/clip.mp4")

        val segId = vm.uiState.value.segments.first().id
        vm.updateSegmentText(segId, "Texto corrigido")

        assertEquals("Texto corrigido", vm.uiState.value.fullText)
        assertEquals("Texto corrigido", vm.buildExportableText())

        vm.setIncludeTimestamps(true)
        assertEquals("[00:02 - 00:05] Texto corrigido", vm.buildExportableText())
    }

    @Test
    fun `openInEditorWithSubtitles creates project with subtitle track and invokes callback`() = runTest {
        every { mediaInspector.inspectMedia("file:///sdcard/video.mp4") } returns MediaMetadataResult(
            durationUs = 6_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0,
            isImage = false
        )
        coEvery {
            speechTranscriber.transcribeClip(any(), any(), any(), any(), any())
        } returns TranscriptionOutput(
            status = TranscriptionStatus.SUCCESS,
            segments = listOf(
                TranscribedSegment(
                    text = "Primeira frase",
                    words = listOf(
                        TranscribedWord("Primeira", 0L, 500L),
                        TranscribedWord("frase", 550L, 1100L)
                    ),
                    startMs = 0L,
                    endMs = 1100L
                )
            )
        )

        val vm = createViewModel()
        vm.transcribeVideoUri("file:///sdcard/video.mp4")

        var openedId: String? = null
        vm.openInEditorWithSubtitles { openedId = it }

        val projectSlot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.createProject(capture(projectSlot)) }
        val saved = projectSlot.captured
        assertEquals(saved.id, openedId)
        assertTrue(saved.tracks.any { it.type == TrackType.VIDEO })
        val subTrack = saved.tracks.first { it.type == TrackType.SUBTITLE }
        assertTrue(subTrack.clips.isNotEmpty())
    }

    @Test
    fun `openInEditorWithSubtitles updates existing project subtitle track`() = runTest {
        val existingProj = sampleProject("existing_1", "Meu Projeto")
        coEvery { projectRepository.getProjectById("existing_1") } returns existingProj
        coEvery {
            speechTranscriber.transcribeClip(any(), any(), any(), any(), any())
        } returns TranscriptionOutput(
            status = TranscriptionStatus.SUCCESS,
            segments = listOf(
                TranscribedSegment(
                    text = "Legenda existente",
                    words = listOf(
                        TranscribedWord("Legenda", 0L, 400L),
                        TranscribedWord("existente", 450L, 950L)
                    ),
                    startMs = 0L,
                    endMs = 950L
                )
            )
        )

        val vm = createViewModel()
        vm.transcribeProject(existingProj)

        var openedId: String? = null
        vm.openInEditorWithSubtitles { openedId = it }

        val updatedSlot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.updateProject(capture(updatedSlot)) }
        assertEquals("existing_1", openedId)
        val subTrack = updatedSlot.captured.tracks.first { it.type == TrackType.SUBTITLE }
        assertTrue(subTrack.clips.isNotEmpty())
    }
}
