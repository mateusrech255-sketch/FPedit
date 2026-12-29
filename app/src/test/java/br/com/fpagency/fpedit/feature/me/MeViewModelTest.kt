package br.com.fpagency.fpedit.feature.me

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import br.com.fpagency.fpedit.core.auth.AuthRepository
import br.com.fpagency.fpedit.core.auth.AuthState
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.core.hardware.HardwareAccelerationManager
import br.com.fpagency.fpedit.data.media.ThumbnailRepository
import br.com.fpagency.fpedit.data.preferences.UserPreferences
import br.com.fpagency.fpedit.data.preferences.UserPreferencesRepository
import br.com.fpagency.fpedit.data.project.ProjectRepository
import br.com.fpagency.fpedit.domain.model.ExportSettings
import br.com.fpagency.fpedit.domain.model.Project
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val thumbnailRepository: ThumbnailRepository = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val hardwareAccelerationManager: HardwareAccelerationManager = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)
    private val packageManager: PackageManager = mockk(relaxed = true)
    private val authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.authState } returns authStateFlow
        every { context.packageName } returns "br.com.fpagency.fpedit"
        every { context.packageManager } returns packageManager
        val pkgInfo = PackageInfo().apply { versionName = "1.0.0" }
        @Suppress("DEPRECATION")
        every { packageManager.getPackageInfo("br.com.fpagency.fpedit", 0) } returns pkgInfo
        coEvery { userPreferencesRepository.calculateCacheSizeBytes() } returns 2_621_440L
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `uiState aggregates project count total duration and cache size`() = runTest {
        val prefsFlow = MutableStateFlow(UserPreferences(displayName = "Felipe", handle = "@felipe"))
        every { userPreferencesRepository.userPreferences } returns prefsFlow
        val sampleExport = ExportSettings("mp4", "1080p", 30, 15000, "h264", false, false, false)
        val projects = listOf(
            Project("1", "P1", null, 1L, 1L, 12_000_000L, 1080, 1920, 30, 9f / 16f, emptyList(), sampleExport),
            Project("2", "P2", null, 2L, 2L, 53_000_000L, 1080, 1920, 30, 9f / 16f, emptyList(), sampleExport)
        )
        every { projectRepository.getAllProjects() } returns flowOf(projects)
        authStateFlow.value = AuthState.Authenticated(
            UserProfile(uid = "u1", email = "felipe@fpagency.com.br", displayName = "Felipe FP")
        )

        val viewModel = MeViewModel(userPreferencesRepository, projectRepository, thumbnailRepository, authRepository, hardwareAccelerationManager, context)
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        val state = viewModel.uiState.value
        assertEquals(2, state.projectsCount)
        assertEquals("01:05", state.totalDurationFormatted)
        assertEquals("2.5 MB", state.cacheSizeFormatted)
        assertEquals("Felipe", state.preferences.displayName)
        assertEquals("@felipe", state.preferences.handle)
        assertEquals("Felipe FP", state.authProfile?.displayName)
        job.cancel()
    }

    @Test
    fun `clearCache clears thumbnail and disk cache and updates feedback`() = runTest {
        every { userPreferencesRepository.userPreferences } returns flowOf(UserPreferences())
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())
        coEvery { userPreferencesRepository.clearCache() } returns 0L

        val viewModel = MeViewModel(userPreferencesRepository, projectRepository, thumbnailRepository, authRepository, hardwareAccelerationManager, context)
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        viewModel.clearCache()

        verify(exactly = 1) { thumbnailRepository.clearCache() }
        coVerify(exactly = 1) { userPreferencesRepository.clearCache() }
        assertEquals("0 B", viewModel.uiState.value.cacheSizeFormatted)
        assertEquals("Cache de mídia e miniaturas limpo.", viewModel.uiState.value.feedbackMessage)
        job.cancel()
    }

    @Test
    fun `updateDefaultExportQuality delegates to repository and emits feedback`() = runTest {
        every { userPreferencesRepository.userPreferences } returns flowOf(UserPreferences())
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())

        val viewModel = MeViewModel(userPreferencesRepository, projectRepository, thumbnailRepository, authRepository, hardwareAccelerationManager, context)
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        viewModel.updateDefaultExportQuality("4K", 60, "hevc", 35)

        coVerify(exactly = 1) {
            userPreferencesRepository.updateDefaultExportQuality("4K", 60, "hevc", 35)
        }
        assertEquals("Padrão de exportação salvo: 4K · 60fps", viewModel.uiState.value.feedbackMessage)
        job.cancel()
    }

    @Test
    fun `format helpers produce expected strings`() {
        assertEquals("00:19", MeViewModel.formatTotalDuration(19_000_000L))
        assertEquals("1h 05m", MeViewModel.formatTotalDuration(3_900_000_000L))
        assertEquals("0 B", MeViewModel.formatBytes(0L))
        assertEquals("512 KB", MeViewModel.formatBytes(512 * 1024L))
        assertEquals("12.5 MB", MeViewModel.formatBytes((12.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `signOut delegates to authRepository`() = runTest {
        every { userPreferencesRepository.userPreferences } returns flowOf(UserPreferences())
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())

        val viewModel = MeViewModel(userPreferencesRepository, projectRepository, thumbnailRepository, authRepository, hardwareAccelerationManager, context)
        viewModel.signOut()

        coVerify(exactly = 1) { authRepository.signOut() }
    }

    @Test
    fun `morphic preferences setters delegate to repository`() = runTest {
        every { userPreferencesRepository.userPreferences } returns flowOf(UserPreferences())
        every { projectRepository.getAllProjects() } returns flowOf(emptyList())

        val viewModel = MeViewModel(userPreferencesRepository, projectRepository, thumbnailRepository, authRepository, hardwareAccelerationManager, context)
        viewModel.setMorphicEnabled(false)
        viewModel.setMorphicThemeMode("amoled")
        viewModel.setMorphicQualityMode("balanced")
        viewModel.setMorphicHapticsEnabled(false)
        viewModel.setMorphicReduceMotion(true)

        coVerify(exactly = 1) { userPreferencesRepository.updateMorphicPreferences(enabled = false) }
        coVerify(exactly = 1) { userPreferencesRepository.updateMorphicPreferences(themeMode = "amoled") }
        coVerify(exactly = 1) { userPreferencesRepository.updateMorphicPreferences(qualityMode = "balanced") }
        coVerify(exactly = 1) { userPreferencesRepository.updateMorphicPreferences(hapticsEnabled = false) }
        coVerify(exactly = 1) { userPreferencesRepository.updateMorphicPreferences(reduceMotion = true) }
    }
}
