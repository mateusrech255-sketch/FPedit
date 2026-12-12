package br.com.fpagency.fpedit.feature.audioconvert

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.data.media.AudioConversionRequest
import br.com.fpagency.fpedit.data.media.AudioConversionResult
import br.com.fpagency.fpedit.data.media.AudioOutputFormat
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.media.VideoToAudioConverter
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import io.mockk.coEvery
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioConvertViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val converter: VideoToAudioConverter = mockk(relaxed = true)
    private val mediaInspector: MediaInspector = mockk(relaxed = true)
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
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

    private fun createViewModel() = AudioConvertViewModel(
        converter = converter,
        mediaInspector = mediaInspector,
        projectRepository = projectRepository,
        context = context
    ).apply {
        ioDispatcher = testDispatcher
    }

    private fun sampleProject(
        id: String,
        name: String,
        isImage: Boolean = false
    ): Project {
        val clip = VideoClip(
            id = "clip_$id",
            sourceUri = "content://media/$id.mp4",
            startPositionUs = 0L,
            sourceStartUs = 0L,
            sourceEndUs = 12_000_000L,
            durationUs = 12_000_000L,
            playbackSpeed = 1.0f,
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
            durationUs = 12_000_000L,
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
        val videoProj = sampleProject("v1", "Clipe", isImage = false)
        val photoProj = sampleProject("p1", "Foto", isImage = true)
        every { projectRepository.getAllProjects() } returns flowOf(listOf(videoProj, photoProj))

        val vm = createViewModel()

        assertEquals(1, vm.uiState.value.recentVideoProjects.size)
        assertEquals("v1", vm.uiState.value.recentVideoProjects.first().id)
    }

    @Test
    fun `selectVideoUri populates source metadata and rejects images`() = runTest {
        every { mediaInspector.inspectMedia("file:///sdcard/foto.jpg") } returns MediaMetadataResult(
            durationUs = 0L,
            width = 1080,
            height = 1080,
            frameRate = 0,
            rotation = 0,
            isImage = true
        )
        every { mediaInspector.inspectMedia("file:///sdcard/show.mp4") } returns MediaMetadataResult(
            durationUs = 20_000_000L,
            width = 1920,
            height = 1080,
            frameRate = 30,
            rotation = 0,
            isImage = false
        )

        val vm = createViewModel()
        vm.selectVideoUri("file:///sdcard/foto.jpg")
        assertFalse(vm.uiState.value.hasSource)
        assertNotNull(vm.uiState.value.feedbackMessage)

        vm.selectVideoUri("file:///sdcard/show.mp4")
        val state = vm.uiState.value
        assertEquals("show.mp4", state.sourceTitle)
        assertEquals("show", state.outputName)
        assertEquals(20_000_000L, state.sourceDurationUs)
    }

    @Test
    fun `selectFormat updates defaults and forces mono on AMR_WB`() {
        val vm = createViewModel()

        vm.selectFormat(AudioOutputFormat.OGG_OPUS)
        assertEquals(AudioOutputFormat.OGG_OPUS, vm.uiState.value.selectedFormat)
        assertEquals(128, vm.uiState.value.selectedBitrateKbps)
        assertEquals(48000, vm.uiState.value.selectedSampleRate)
        assertEquals(2, vm.uiState.value.selectedChannelCount)

        vm.selectFormat(AudioOutputFormat.AMR_WB)
        assertEquals(16000, vm.uiState.value.selectedSampleRate)
        assertEquals(1, vm.uiState.value.selectedChannelCount)
    }

    @Test
    fun `startConversion delegates request parameters and emits success result`() = runTest {
        every { mediaInspector.inspectMedia("file:///sdcard/clip.mp4") } returns MediaMetadataResult(
            durationUs = 10_000_000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            rotation = 0,
            isImage = false
        )
        val reqSlot = slot<AudioConversionRequest>()
        coEvery { converter.convert(capture(reqSlot), any()) } returns AudioConversionResult.Success(
            outputUri = "content://media/external/audio/media/42",
            displayName = "clip_123.ogg",
            fileSizeBytes = 160_000L,
            durationMs = 10_000L,
            format = AudioOutputFormat.OGG_OPUS,
            bitrateKbps = 96,
            sampleRate = 48000,
            channelCount = 2
        )

        val vm = createViewModel()
        vm.selectVideoUri("file:///sdcard/clip.mp4")
        vm.selectFormat(AudioOutputFormat.OGG_OPUS)
        vm.setBitrateKbps(96)
        vm.startConversion()

        assertEquals(AudioOutputFormat.OGG_OPUS, reqSlot.captured.format)
        assertEquals(96, reqSlot.captured.bitrateKbps)
        assertEquals(48000, reqSlot.captured.sampleRate)
        assertEquals(2, reqSlot.captured.channelCount)
        assertNotNull(vm.uiState.value.result)
        assertEquals("clip_123.ogg", vm.uiState.value.result?.displayName)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `startConversion on project populates segment and handles failure`() = runTest {
        val proj = sampleProject("p1", "Podcast")
        coEvery { converter.convert(any(), any()) } returns AudioConversionResult.Failure(
            "Este vídeo não possui faixa de áudio para converter."
        )

        val vm = createViewModel()
        vm.selectProject(proj)
        vm.selectFormat(AudioOutputFormat.FLAC)
        vm.startConversion()

        assertFalse(vm.uiState.value.isConverting)
        assertNull(vm.uiState.value.result)
        assertEquals(
            "Este vídeo não possui faixa de áudio para converter.",
            vm.uiState.value.errorMessage
        )
    }

    @Test
    fun `format helpers return readable size and duration strings`() {
        assertEquals("512 KB", AudioConvertUiState.formatBytes(512 * 1024L))
        assertEquals("2.5 MB", AudioConvertUiState.formatBytes((2.5 * 1024 * 1024).toLong()))
        assertEquals("01:05", AudioConvertUiState.formatDurationMs(65_000L))
    }
}
