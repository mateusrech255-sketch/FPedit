package br.com.fpagency.fpedit.feature.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FPAgencyBodyParserTest {

    @Test
    fun `parseBody extracts CTA button correctly`() {
        // Given
        val body = "Confira a novidade: @https://fpagency.com.br/portal+¿Acessar Portal¿@"

        // When
        val nodes = FPAgencyBodyParser.parseBody(body)

        // Then
        val ctaNodes = nodes.filterIsInstance<BodyNode.CtaButtonNode>()
        assertEquals(1, ctaNodes.size)
        assertEquals("https://fpagency.com.br/portal", ctaNodes[0].url)
        assertEquals("Acessar Portal", ctaNodes[0].label)
    }

    @Test
    fun `parseBody handles headings blockquotes and dividers`() {
        // Given
        val body = """
            # Título Principal
            ## Subtítulo
            > Citação importante
            ---
        """.trimIndent()

        // When
        val nodes = FPAgencyBodyParser.parseBody(body)

        // Then
        assertEquals(4, nodes.size)
        assertTrue(nodes[0] is BodyNode.Heading && (nodes[0] as BodyNode.Heading).level == 1)
        assertTrue(nodes[1] is BodyNode.Heading && (nodes[1] as BodyNode.Heading).level == 2)
        assertTrue(nodes[2] is BodyNode.BlockQuote)
        assertTrue(nodes[3] is BodyNode.Divider)
    }

    @Test
    fun `parseInlineText formats bold italic strikethrough and code`() {
        // Given
        val text = "Texto *negrito*, _itálico_, ~riscado~ e `código` com [TAG]"

        // When
        val annotated = FPAgencyBodyParser.parseInlineText(text)

        // Then
        assertTrue(annotated.text.contains("negrito"))
        assertTrue(annotated.text.contains("itálico"))
        assertTrue(annotated.text.contains("riscado"))
        assertTrue(annotated.text.contains("código"))
        assertTrue(annotated.text.contains("[TAG]"))
    }

    @Test
    fun `extractPreviewText returns clean text without markdown markup`() {
        // Given
        val body = """
            # Atenção Criadores
            [NOVIDADE] Confira @https://fpagency.com.br+¿Abrir¿@
        """.trimIndent()

        // When
        val preview = FPAgencyBodyParser.extractPreviewText(body)

        // Then
        assertEquals("Atenção Criadores", preview)
    }
}
