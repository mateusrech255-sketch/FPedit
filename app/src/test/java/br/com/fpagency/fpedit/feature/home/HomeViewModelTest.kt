package br.com.fpagency.fpedit.feature.home

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
class HomeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val mediaInspector: MediaInspector = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val inboxRepository: InboxRepository = mockk(relaxed = true)
    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    private val unreadCountFlow = MutableStateFlow(0)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.authState } returns authStateFlow
        every { inboxRepository.observeUnreadCount() } returns unreadCountFlow
        coEvery { inboxRepository.refreshAvisos() } returns Result.success(Unit)
        every { userPreferencesRepository.userPreferences } returns flowOf(UserPreferences())
        coEvery { userPreferencesRepository.getSnapshot() } returns UserPreferences()
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val str = firstArg<String>()
            val uri = mockk<Uri>(relaxed = true)
            every { uri.scheme } returns if (str.startsWith("content://")) "content" else "file"
            uri
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkStatic(Uri::class)
    }

    private fun createViewModel(): HomeViewModel = HomeViewModel(
        projectRepository = projectRepository,
        mediaInspector = mediaInspector,
        context = context,
        userPreferencesRepository = userPreferencesRepository,
        authRepository = authRepository,
        inboxRepository = inboxRepository
    )

    @Test
    fun `projects stateFlow emits list of projects from repository`() = runTest {
        val sampleProject = Project(
            id = "1",
            name = "Test Project",
            thumbnail = null,
            createdAt = 1000L,
            updatedAt = 1000L,
            durationUs = 5000000L,
            width = 1080,
            height = 1920,
            frameRate = 30,
            aspectRatio = 9f / 16f,
            tracks = emptyList(),
            exportSettings = ExportSettings(
                format = "mp4",
                resolution = "1080p",
                frameRate = 30,
                bitrate = 10000,
                codec = "h264",
                watermarkEnabled = false,
                aiUpscalingEnabled = false,
                opticalFlowEnabled = false
            )
        )
        val expectedProjects = listOf(sampleProject)
        every { projectRepository.getAllProjects() } returns flowOf(expectedProjects)

        val viewModel = createViewModel()

        val collectedProjects = mutableListOf<List<Project>>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.projects.collect { collectedProjects.add(it) }
        }

        assertEquals(expectedProjects, viewModel.projects.value)
        assertEquals(expectedProjects, collectedProjects.last())
        job.cancel()
    }

    @Test
    fun `hasUnreadInbox reflects unread count and refreshes avisos on authentication`() = runTest {
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        val viewModel = createViewModel()

        val job = backgroundScope.launch(testDispatcher) {
            viewModel.hasUnreadInbox.collect {}
        }

        assertFalse(viewModel.hasUnreadInbox.value)

        unreadCountFlow.value = 3
        assertTrue(viewModel.hasUnreadInbox.value)

        authStateFlow.value = AuthState.Authenticated(
            UserProfile(uid = "uid-1", displayName = "Recrutador")
        )
        coVerify(exactly = 1) { inboxRepository.refreshAvisos() }

        unreadCountFlow.value = 0
        assertFalse(viewModel.hasUnreadInbox.value)
        job.cancel()
    }

    @Test
    fun `createNewProject calls projectRepository createProject and inspects media`() = runTest {
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        coEvery { projectRepository.createProject(any()) } returns Unit
        coEvery { userPreferencesRepository.getSnapshot() } returns UserPreferences(
            defaultResolution = "4K",
            defaultFrameRate = 60,
            defaultCodec = "hevc",
            defaultBitrateMbps = 25,
            defaultAspectRatio = "9:16"
        )
        every { mediaInspector.inspectMedia("content://path/to/media.mp4") } returns MediaMetadataResult(
            durationUs = 10_000_000L,
            width = 1920,
            height = 1080,
            frameRate = 30,
            rotation = 0
        )
        val viewModel = createViewModel()

        viewModel.createNewProject(listOf("content://path/to/media.mp4"))

        val slot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.createProject(capture(slot)) }
        val created = slot.captured
        assertEquals(10_000_000L, created.durationUs)
        assertEquals(1920, created.width)
        assertEquals(1080, created.height)
        assertEquals(60, created.frameRate)
        assertEquals(9f / 16f, created.aspectRatio, 0.001f)
        assertEquals("4K", created.exportSettings.resolution)
        assertEquals(60, created.exportSettings.frameRate)
        assertEquals("hevc", created.exportSettings.codec)
        assertEquals(25000, created.exportSettings.bitrate)
        assertEquals(1, created.tracks.size)
        assertEquals(TrackType.VIDEO, created.tracks.first().type)
        val clip = created.tracks.first().clips.first() as VideoClip
        assertEquals("content://path/to/media.mp4", clip.sourceUri)
        assertEquals(10_000_000L, clip.durationUs)
    }

    @Test
    fun `duplicateProject calls projectRepository duplicateProject`() = runTest {
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        coEvery { projectRepository.duplicateProject(any()) } returns Unit
        val viewModel = createViewModel()

        viewModel.duplicateProject("proj-123")

        coVerify(exactly = 1) { projectRepository.duplicateProject("proj-123") }
    }

    @Test
    fun `renameProject calls projectRepository renameProject`() = runTest {
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        coEvery { projectRepository.renameProject(any(), any()) } returns Unit
        val viewModel = createViewModel()

        viewModel.renameProject("proj-123", "Novo Nome")

        coVerify(exactly = 1) { projectRepository.renameProject("proj-123", "Novo Nome") }
    }

    @Test
    fun `deleteProject calls projectRepository deleteProject`() = runTest {
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        coEvery { projectRepository.deleteProject(any()) } returns Unit
        val viewModel = createViewModel()

        viewModel.deleteProject("proj-123")

        coVerify(exactly = 1) { projectRepository.deleteProject("proj-123") }
    }
}
