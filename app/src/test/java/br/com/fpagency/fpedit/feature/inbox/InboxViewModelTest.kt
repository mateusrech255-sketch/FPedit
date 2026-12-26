package br.com.fpagency.fpedit.feature.inbox

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import br.com.fpagency.fpedit.data.inbox.Aviso
import br.com.fpagency.fpedit.data.inbox.AvisoDto
import br.com.fpagency.fpedit.data.inbox.AvisoType
import br.com.fpagency.fpedit.data.inbox.InboxRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
        val viewModel = InboxViewModel(inboxRepository)

        val state = viewModel.uiState.value
        assertEquals(1, state.avisos.size)
        assertEquals(1, state.unreadCount)
        assertEquals("aviso-1", state.avisos.first().id)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun `offline failure keeps cached avisos without showing full-screen error and emits event on refresh`() = runTest {
        coEvery { inboxRepository.refreshAvisos() } returns Result.failure(
            IOException("Sem conexão com a internet.")
        )

        val viewModel = InboxViewModel(inboxRepository)
        assertEquals(1, viewModel.uiState.value.avisos.size)
        assertNull(viewModel.uiState.value.errorMessage)

        val collectedEvents = mutableListOf<InboxEvent>()
        val job = backgroundScope.launch(testDispatcher) {
            viewModel.events.collect { collectedEvents.add(it) }
        }

        viewModel.refresh()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(
            listOf(InboxEvent.ShowMessage("Sem conexão com a internet.")),
            collectedEvents
        )
        job.cancel()
    }

    @Test
    fun `offline failure exposes errorMessage when cache is empty`() = runTest {
        avisosFlow.value = emptyList()
        unreadCountFlow.value = 0
        coEvery { inboxRepository.refreshAvisos() } returns Result.failure(
            IllegalStateException("Sem conexão com a internet.")
        )

        val viewModel = InboxViewModel(inboxRepository)

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.avisos.isEmpty())
        assertEquals("Sem conexão com a internet.", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `selectAviso marks unread aviso as read and updates selectedAviso`() = runTest {
        val viewModel = InboxViewModel(inboxRepository)

        viewModel.selectAviso(sampleAviso)

        coVerify(exactly = 1) { inboxRepository.markAsRead("aviso-1") }
        val selected = viewModel.uiState.value.selectedAviso
        assertEquals("aviso-1", selected?.id)
        assertTrue(selected?.isRead == true)
    }

    @Test
    fun `markAllAsRead delegates to repository when unreadCount is positive`() = runTest {
        val viewModel = InboxViewModel(inboxRepository)

        viewModel.markAllAsRead()

        coVerify(exactly = 1) { inboxRepository.markAllAsRead() }
    }

    @Test
    fun `dismissDetail clears selectedAviso`() = runTest {
        val viewModel = InboxViewModel(inboxRepository)
        viewModel.selectAviso(sampleAviso)

        viewModel.dismissDetail()

        assertNull(viewModel.uiState.value.selectedAviso)
    }

    @Test
    fun `category filter accepts fpedit todos all ambos across categoria category destino and ignores recruiter`() {
        val dtos = listOf(
            AvisoDto(title = "App 1", date = "12/12/2026 18:00", body = "A", type = "info", categoria = "FPedit"),
            AvisoDto(title = "App 2", date = "12/12/2026 18:05", body = "B", type = "normal", category = "TODOS"),
            AvisoDto(title = "App 3", date = "12/12/2026 18:10", body = "C", type = "alta", destino = "All"),
            AvisoDto(title = "App 4", date = "12/12/2026 18:15", body = "D", type = "atenção", categoria = "", destino = "ambos"),
            AvisoDto(title = "Ignorar Recrutador", date = "12/12/2026 18:20", body = "E", categoria = "recrutador"),
            AvisoDto(title = "Ignorar Recrutador Upper", date = "12/12/2026 18:25", body = "F", category = "RECRUTADOR"),
            AvisoDto(title = "Ignorar Sem Categoria", date = "12/12/2026 18:30", body = "G"),
            AvisoDto(title = "Ignorar Outra", date = "12/12/2026 18:35", body = "H", destino = "interno")
        )

        val mapped = dtos.mapNotNull { Aviso.fromDtoOrNull(it) }

        assertEquals(4, mapped.size)
        assertEquals(listOf("App 1", "App 2", "App 3", "App 4"), mapped.map { it.title })
        assertEquals(
            listOf(AvisoType.INFO, AvisoType.NORMAL, AvisoType.ALTA, AvisoType.ATENCAO),
            mapped.map { it.type }
        )
        assertEquals(listOf("fpedit", "todos", "all", "ambos"), mapped.map { it.category })
    }

    @Test
    fun `FP Agency body parser parses headings blockquotes dividers tags CTAs and clickable links`() {
        val rawBody = """
            [NOVO] [FPEDIT]
            # Atualização 2.0
            ## Recursos Liberados
            ### Detalhes Técnicos
            > Confira o guia em https://fpagency.com.br/guia.
            ---
            Texto *negrito*, _itálico_, ~riscado~, `destaque` e [URGENTE] no https://fpagency.com.br/modelos!
            Clique aqui: @https://fpagency.com.br/portal+¿Abrir Portal FP¿@ Obrigado!
        """.trimIndent()

        val nodes = FPAgencyBodyParser.parseBody(rawBody)

        val tagBadge = nodes[0] as BodyNode.TagBadgeNode
        assertEquals(listOf("NOVO", "FPEDIT"), tagBadge.tags)

        assertEquals(BodyNode.Heading("Atualização 2.0", level = 1), nodes[1])
        assertEquals(BodyNode.Heading("Recursos Liberados", level = 2), nodes[2])
        assertEquals(BodyNode.Heading("Detalhes Técnicos", level = 3), nodes[3])

        val quote = nodes[4] as BodyNode.BlockQuote
        val quoteLinks = quote.annotatedText.getLinkAnnotations(0, quote.annotatedText.length)
        assertEquals(1, quoteLinks.size)
        assertEquals("https://fpagency.com.br/guia", (quoteLinks.first().item as LinkAnnotation.Url).url)

        assertEquals(BodyNode.Divider, nodes[5])

        val richParagraph = (nodes[6] as BodyNode.TextBlock).annotatedText
        assertTrue(richParagraph.text.contains("negrito"))
        assertTrue(richParagraph.text.contains("itálico"))
        assertTrue(richParagraph.text.contains("riscado"))
        assertTrue(richParagraph.text.contains("destaque"))
        assertTrue(richParagraph.text.contains("[URGENTE]"))
        assertTrue(richParagraph.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(richParagraph.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
        assertTrue(richParagraph.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough })
        assertTrue(richParagraph.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })

        val paragraphLinks = richParagraph.getLinkAnnotations(0, richParagraph.length)
        assertEquals(1, paragraphLinks.size)
        assertEquals("https://fpagency.com.br/modelos", (paragraphLinks.first().item as LinkAnnotation.Url).url)

        // Preserva ordem exata: texto antes -> botão CTA -> texto depois
        val beforeCta = nodes[7] as BodyNode.TextBlock
        assertEquals("Clique aqui:", beforeCta.annotatedText.text)

        val cta = nodes[8] as BodyNode.CtaButtonNode
        assertEquals("https://fpagency.com.br/portal", cta.url)
        assertEquals("Abrir Portal FP", cta.label)

        val afterCta = nodes[9] as BodyNode.TextBlock
        assertNotNull(afterCta)
        assertEquals("Obrigado!", afterCta.annotatedText.text)

        val preview = FPAgencyBodyParser.extractPreviewText(rawBody)
        assertEquals("NOVO FPEDIT", preview)
    }
}
