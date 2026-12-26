package br.com.fpagency.fpedit.feature.templates

import android.content.Context
import android.net.Uri
import br.com.fpagency.fpedit.core.ads.AdsterraManager
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.data.media.MediaInspector
import br.com.fpagency.fpedit.data.media.MediaMetadataResult
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.data.templates.TemplatesRepository
import br.com.fpagency.fpedit.data.templates.VideoTemplate
import br.com.fpagency.fpedit.domain.model.Project
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TemplatesViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val templatesRepository: TemplatesRepository = mockk()
    private val adsterraManager: AdsterraManager = mockk(relaxed = true)
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val mediaInspector: MediaInspector = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)
    private val activityContext: Context = mockk(relaxed = true)

    private val sampleTemplates = listOf(
        VideoTemplate(
            id = "videos_modelos/kwai_gancho.mp4",
            title = "Gancho Viral Kwai",
            description = "Corte rápido nos primeiros 3 segundos",
            category = "Kwai Cut",
            videoUrl = "https://firebasestorage.googleapis.com/kwai.mp4",
            aspectRatio = "9:16",
            clipsCount = 6,
            durationSeconds = 15,
            authorName = "Felipe FP",
            resolution = "1080p",
            fps = 60
        ),
        VideoTemplate(
            id = "videos_modelos/narrastars_story.mp4",
            title = "Story Narrado Dinâmico",
            description = "Legendas destacadas para retenção",
            category = "Narrastars",
            videoUrl = "https://firebasestorage.googleapis.com/narrastars.mp4",
            aspectRatio = "16:9",
            clipsCount = 4,
            durationSeconds = 30,
            authorName = "Ana Agency",
            resolution = "4K",
            fps = 30
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { templatesRepository.templatesUpdates } returns emptyFlow()
        every { authRepository.authState } returns kotlinx.coroutines.flow.MutableStateFlow<AuthState>(AuthState.Unauthenticated)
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

    private fun createViewModel(): TemplatesViewModel = TemplatesViewModel(
        templatesRepository = templatesRepository,
        adsterraManager = adsterraManager,
        projectRepository = projectRepository,
        mediaInspector = mediaInspector,
        userPreferencesRepository = userPreferencesRepository,
        authRepository = authRepository,
        context = context
    )

    @Test
    fun `loadTemplates populates state and filters by category and search query`() = runTest {
        coEvery { templatesRepository.getTemplates() } returns Result.success(sampleTemplates)

        val viewModel = createViewModel()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(2, viewModel.uiState.value.filteredTemplates.size)

        viewModel.onCategorySelected("Kwai Cut")
        assertEquals(1, viewModel.uiState.value.filteredTemplates.size)
        assertEquals("Gancho Viral Kwai", viewModel.uiState.value.filteredTemplates.first().title)

        viewModel.onCategorySelected(TemplateCategories.ALL)
        viewModel.onSearchQueryChange("ana agency")
        assertEquals(1, viewModel.uiState.value.filteredTemplates.size)
        assertEquals("Story Narrado Dinâmico", viewModel.uiState.value.filteredTemplates.first().title)
    }

    @Test
    fun `loadTemplates exposes friendly error when empty and offline`() = runTest {
        coEvery { templatesRepository.getTemplates() } returns Result.failure(IOException("offline"))

        val viewModel = createViewModel()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.templates.isEmpty())
        assertEquals("offline", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `onUseTemplateClicked opens media picker after resume when Adsterra ad opens`() = runTest {
        coEvery { templatesRepository.getTemplates() } returns Result.success(sampleTemplates)
        coEvery { adsterraManager.openDirectLinkIfAllowed(activityContext, any()) } returns true

        val viewModel = createViewModel()
        val events = mutableListOf<TemplatesEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { events.add(it) }
        }

        val template = sampleTemplates.first()
        viewModel.openPreview(template)
        viewModel.onUseTemplateClicked(template, activityContext)

        assertNull(viewModel.uiState.value.selectedTemplateForPreview)
        assertEquals(template, viewModel.uiState.value.pendingTemplateAfterAd)
        assertTrue(events.isEmpty())

        viewModel.onAppResumed()

        assertNull(viewModel.uiState.value.pendingTemplateAfterAd)
        assertEquals(listOf(TemplatesEvent.LaunchMediaPicker(template)), events)
        job.cancel()
    }

    @Test
    fun `onUseTemplateClicked launches media picker immediately during Adsterra cooldown`() = runTest {
        coEvery { templatesRepository.getTemplates() } returns Result.success(sampleTemplates)
        coEvery { adsterraManager.openDirectLinkIfAllowed(activityContext, any()) } returns false

        val viewModel = createViewModel()
        val events = mutableListOf<TemplatesEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { events.add(it) }
        }

        val template = sampleTemplates.last()
        viewModel.onUseTemplateClicked(template, activityContext)

        assertNull(viewModel.uiState.value.pendingTemplateAfterAd)
        assertEquals(listOf(TemplatesEvent.LaunchMediaPicker(template)), events)
        job.cancel()
    }

    @Test
    fun `createProjectFromTemplate creates project with template aspect ratio and navigates to editor`() = runTest {
        coEvery { templatesRepository.getTemplates() } returns Result.success(sampleTemplates)
        every { mediaInspector.inspectMedia("content://media/clip1.mp4") } returns MediaMetadataResult(
            durationUs = 7_500_000L,
            width = 1920,
            height = 1080,
            frameRate = 30,
            rotation = 0
        )

        val viewModel = createViewModel()
        val events = mutableListOf<TemplatesEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { events.add(it) }
        }

        val template = sampleTemplates.first() // 9:16, 1080p, 60fps
        viewModel.createProjectFromTemplate(template, listOf("content://media/clip1.mp4"))

        val projectSlot = slot<Project>()
        coVerify(exactly = 1) { projectRepository.createProject(capture(projectSlot)) }
        val created = projectSlot.captured
        assertEquals("Gancho Viral Kwai", created.name)
        assertEquals(1080, created.width)
        assertEquals(1920, created.height)
        assertEquals(60, created.frameRate)
        assertEquals(9f / 16f, created.aspectRatio, 0.001f)
        assertEquals("1080p", created.exportSettings.resolution)
        assertEquals(7_500_000L, created.durationUs)

        val navEvent = events.firstOrNull() as? TemplatesEvent.NavigateToEditor
        assertNotNull(navEvent)
        assertEquals(created.id, navEvent?.projectId)
        job.cancel()
    }
}
