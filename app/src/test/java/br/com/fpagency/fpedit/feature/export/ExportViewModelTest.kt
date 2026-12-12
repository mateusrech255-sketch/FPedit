package br.com.fpagency.fpedit.feature.export

import androidx.lifecycle.SavedStateHandle
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.export.ExportRepository
import br.com.fpagency.fpedit.domain.export.ExportState
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val exportRepository: ExportRepository = mockk(relaxed = true)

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
        tracks = emptyList(),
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
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init with projectId loads project and calculates size estimation`() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("projectId" to "proj123"))
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject

        val viewModel = ExportViewModel(savedStateHandle, projectRepository, exportRepository)

        val state = viewModel.uiState.value
        assertEquals(sampleProject, state.project)
        assertEquals("1080p", state.settings.resolution)
        assertEquals(15, state.settings.bitrate)
        assertNotNull(state.estimatedSizeFormatted)
        assertEquals(true, state.estimatedSizeBytes > 0)
    }

    @Test
    fun `updateResolution updates settings and recalculates size`() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("projectId" to "proj123"))
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        val viewModel = ExportViewModel(savedStateHandle, projectRepository, exportRepository)

        viewModel.updateResolution("4K")

        assertEquals("4K", viewModel.uiState.value.settings.resolution)
    }

    @Test
    fun `updateBitrate updates bitrate and size estimation`() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("projectId" to "proj123"))
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        val viewModel = ExportViewModel(savedStateHandle, projectRepository, exportRepository)

        viewModel.updateBitrate(50)

        assertEquals(50, viewModel.uiState.value.settings.bitrate)
        val expectedBytes = ((50 * 1_000_000L * 10.0) / 8.0).toLong()
        assertEquals(expectedBytes, viewModel.uiState.value.estimatedSizeBytes)
    }

    @Test
    fun `startExport collects state from exportRepository`() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("projectId" to "proj123"))
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        every { exportRepository.exportProject(any(), any()) } returns flowOf(
            ExportState.Validating,
            ExportState.Exporting(0.5f),
            ExportState.Completed("content://media/external/video/1")
        )

        val viewModel = ExportViewModel(savedStateHandle, projectRepository, exportRepository)
        viewModel.startExport()

        val finalState = viewModel.uiState.value.exportState
        assertEquals(ExportState.Completed("content://media/external/video/1"), finalState)
    }

    @Test
    fun `cancelExport cancels active export and resets state`() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("projectId" to "proj123"))
        coEvery { projectRepository.getProjectById("proj123") } returns sampleProject
        val viewModel = ExportViewModel(savedStateHandle, projectRepository, exportRepository)

        viewModel.cancelExport()

        verify(exactly = 1) { exportRepository.cancelExport() }
        assertEquals(ExportState.Idle, viewModel.uiState.value.exportState)
    }
}
