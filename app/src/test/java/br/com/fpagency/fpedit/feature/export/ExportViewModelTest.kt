package br.com.fpagency.fpedit.feature.export

import androidx.lifecycle.SavedStateHandle
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.data.templates.PublishTemplateRequest
import br.com.fpagency.fpedit.data.templates.PublishTemplateState
import br.com.fpagency.fpedit.data.templates.TemplatesRepository
import br.com.fpagency.fpedit.data.templates.VideoTemplate
import br.com.fpagency.fpedit.domain.export.ExportRepository
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import br.com.fpagency.fpedit.domain.model.TimelineTrack
import br.com.fpagency.fpedit.domain.model.TrackType
import br.com.fpagency.fpedit.domain.model.VideoClip
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val exportRepository: ExportRepository = mockk(relaxed = true)
    private val templatesRepository: TemplatesRepository = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)

    private val testUser = UserProfile(
        uid = "uid-recruiter",
        email = "recruiter@fpagency.com.br",
        displayName = "Vilma FP",
        customPhotoUrl = "https://firebasestorage.googleapis.com/avatar.jpg"
    )
    private val authFlow = MutableStateFlow<AuthState>(AuthState.Authenticated(testUser))

    private val sampleProject = Project(
        id = "proj123",
        name = "Projeto Teste",
        thumbnail = null,
        createdAt = 1000L,
        updatedAt = 1000L,
        durationUs = 10_000_000L, // 10 segundos
        width = 1080,
        height = 1920,
        frameRate = 30,
        aspectRatio = 9f / 16f,
        tracks = listOf(
            TimelineTrack(
                id = "t1",
                projectId = "proj123",
                type = TrackType.VIDEO,
                name = "Vídeo 1",
                clips = listOf(
                    VideoClip(
                        id = "c1",
                        sourceUri = "content://video/1",
                        startPositionUs = 0L,
                        sourceStartUs = 0L,
                        sourceEndUs = 5_000_000L,
                        durationUs = 5_000_000L,
                        playbackSpeed = 1f,
                        volume = 1f,
                        rotation = 0
                    ),
                    VideoClip(
                        id = "c2",
                        sourceUri = "content://video/2",
                        startPositionUs = 5_000_000L,
                        sourceStartUs = 0L,
                        sourceEndUs = 5_000_000L,
                        durationUs = 5_000_000L,
                        playbackSpeed = 1f,
                        volume = 1f,
                        rotation = 0
                    )
                ),
                isMuted = false,
                isVisible = true,
                volume = 1f,
                order = 0
            )
        ),
        exportSettings = ExportSettings(
            format = "mp4",
            resolution = "1080p",
            frameRate = 30,
            bitrate = 15,
            codec = "h264",
            watermarkEnabled = false,
            aiUpscalingEnabled = false,
            opticalFlowEnabled = false
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.authState } returns authFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(projectId: String = "proj123"): ExportViewModel {
        val savedStateHandle = SavedStateHandle(mapOf("projectId" to projectId))
        return ExportViewModel(
            savedStateHandle = savedStateHandle,
            projectRepository = projectRepository,
            exportRepository = exportRepository,
            templatesRepository = templatesRepository,
            authRepository = authRepository
        )
    }

    @Test
    fun `init with projectId loads project and calculates size estimation`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject

        val viewModel = createViewModel()

        val state = viewModel.uiState.value
        assertEquals(sampleProject, state.project)
        assertEquals("1080p", state.settings.resolution)
        assertEquals(15, state.settings.bitrate)
        assertEquals("Projeto Teste", state.templateTitle)
        assertEquals(testUser, state.currentUser)
        assertNotNull(state.estimatedSizeFormatted)
        assertTrue(state.estimatedSizeBytes > 0)
    }

    @Test
    fun `updateResolution updates settings and recalculates size`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        val viewModel = createViewModel()

        viewModel.updateResolution("4K")

        assertEquals("4K", viewModel.uiState.value.settings.resolution)
    }

    @Test
    fun `updateBitrate updates bitrate and size estimation`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        val viewModel = createViewModel()

        viewModel.updateBitrate(50)

        assertEquals(50, viewModel.uiState.value.settings.bitrate)
        val expectedBytes = ((50 * 1_000_000L * 10.0) / 8.0).toLong()
        assertEquals(expectedBytes, viewModel.uiState.value.estimatedSizeBytes)
    }

    @Test
    fun `startExport collects state from exportRepository`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        every { exportRepository.exportProject(any(), any()) } returns flowOf(
            ExportState.Validating,
            ExportState.Exporting(0.5f),
            ExportState.Completed("content://media/external/video/1")
        )

        val viewModel = createViewModel()
        viewModel.startExport()

        val finalState = viewModel.uiState.value.exportState
        assertEquals(ExportState.Completed("content://media/external/video/1"), finalState)
        assertFalse(viewModel.uiState.value.isPublishSheetVisible)
    }

    @Test
    fun `togglePublishAfterExport switches mkv to mp4 and opens publish sheet when export completes`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        every { exportRepository.exportProject(any(), any()) } returns flowOf(
            ExportState.Completed("content://media/external/video/99")
        )

        val viewModel = createViewModel()
        viewModel.updateFormat("mkv")
        viewModel.togglePublishAfterExport(true)

        assertEquals("mp4", viewModel.uiState.value.settings.format)
        assertTrue(viewModel.uiState.value.publishAfterExport)

        viewModel.startExport()

        assertTrue(viewModel.uiState.value.isPublishSheetVisible)
    }

    @Test
    fun `publishAsTemplate sends project metadata and updates publishState`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        every { exportRepository.exportProject(any(), any()) } returns flowOf(
            ExportState.Completed("content://media/external/video/77")
        )
        val requestSlot = slot<PublishTemplateRequest>()
        val publishedTemplate = VideoTemplate(
            id = "vídeos-modelos/modelo.mp4",
            title = "Meu Gancho Kwai",
            description = "Dica de corte",
            category = "Narrastars",
            videoUrl = "https://firebasestorage.googleapis.com/modelo.mp4"
        )
        every { templatesRepository.publishTemplate(capture(requestSlot)) } returns flowOf(
            PublishTemplateState.Uploading(0.5f),
            PublishTemplateState.Success(publishedTemplate)
        )

        val viewModel = createViewModel()
        viewModel.startExport()
        viewModel.openPublishTemplateSheet()
        viewModel.updateTemplateTitle("Meu Gancho Kwai")
        viewModel.updateTemplateDescription("Dica de corte")
        viewModel.updateTemplateCategory("Narrastars")

        viewModel.publishAsTemplate()

        val req = requestSlot.captured
        assertEquals("content://media/external/video/77", req.videoUriString)
        assertEquals("Meu Gancho Kwai", req.title)
        assertEquals("Dica de corte", req.description)
        assertEquals("Narrastars", req.category)
        assertEquals("9:16", req.aspectRatio)
        assertEquals(2, req.clipsCount)
        assertEquals(10, req.durationSeconds)
        assertEquals("1080p", req.resolution)
        assertEquals(30, req.fps)
        assertEquals("Vilma FP", req.authorName)
        assertEquals("uid-recruiter", req.authorUid)
        assertEquals("https://firebasestorage.googleapis.com/avatar.jpg", req.authorAvatar)

        assertEquals(PublishTemplateState.Success(publishedTemplate), viewModel.uiState.value.publishState)
    }

    @Test
    fun `publishAsTemplate emits error when unauthenticated`() = runTest {
        authFlow.value = AuthState.Unauthenticated
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        every { exportRepository.exportProject(any(), any()) } returns flowOf(
            ExportState.Completed("content://media/external/video/77")
        )

        val viewModel = createViewModel()
        viewModel.startExport()
        viewModel.openPublishTemplateSheet()
        viewModel.publishAsTemplate()

        assertTrue(viewModel.uiState.value.publishState is PublishTemplateState.Error)
    }

    @Test
    fun `cancelExport cancels active export and resets state`() = runTest {
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        val viewModel = createViewModel()

        viewModel.cancelExport()

        verify(exactly = 1) { exportRepository.cancelExport() }
        assertEquals(ExportState.Idle, viewModel.uiState.value.exportState)
        assertFalse(viewModel.uiState.value.isPublishSheetVisible)
    }
}
