package br.com.fpagency.fpedit.feature.inbox

import br.com.fpagency.fpedit.data.inbox.Aviso
import br.com.fpagency.fpedit.data.inbox.AvisoType
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val inboxRepository: InboxRepository = mockk(relaxed = true)

    private val sampleAviso = Aviso(
        id = "aviso-1",
        title = "Bem-vindo ao FPedit",
        date = "12/12/2026 18:00",
        body = "Conteúdo oficial",
        type = AvisoType.INFO,
        category = "fpedit",
        isRead = false
    )

    private val avisosFlow = MutableStateFlow(listOf(sampleAviso))
    private val unreadCountFlow = MutableStateFlow(1)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { inboxRepository.observeAvisos() } returns avisosFlow
        every { inboxRepository.observeUnreadCount() } returns unreadCountFlow
        coEvery { inboxRepository.refreshAvisos() } returns Result.success(Unit)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initialization observes repository and updates uiState`() = runTest {
        // When
        val viewModel = InboxViewModel(inboxRepository)

        // Then
        val state = viewModel.uiState.value
        assertEquals(1, state.avisos.size)
        assertEquals(1, state.unreadCount)
        assertEquals("aviso-1", state.avisos.first().id)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun `selectAviso marks aviso as read and updates selectedAviso`() = runTest {
        // Given
        val viewModel = InboxViewModel(inboxRepository)

        // When
        viewModel.selectAviso(sampleAviso)

        // Then
        coVerify(exactly = 1) { inboxRepository.markAsRead("aviso-1") }
        val selected = viewModel.uiState.value.selectedAviso
        assertEquals("aviso-1", selected?.id)
        assertTrue(selected?.isRead == true)
    }

    @Test
    fun `dismissDetail clears selectedAviso`() = runTest {
        // Given
        val viewModel = InboxViewModel(inboxRepository)
        viewModel.selectAviso(sampleAviso)

        // When
        viewModel.dismissDetail()

        // Then
        assertNull(viewModel.uiState.value.selectedAviso)
    }

    @Test
    fun `refresh triggers repository refreshAvisos`() = runTest {
        // Given
        val viewModel = InboxViewModel(inboxRepository)

        // When
        viewModel.refresh()

        // Then
        coVerify(atLeast = 2) { inboxRepository.refreshAvisos() }
    }
}
