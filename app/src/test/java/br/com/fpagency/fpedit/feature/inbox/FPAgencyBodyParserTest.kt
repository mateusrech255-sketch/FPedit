package br.com.fpagency.fpedit.feature.inbox

import androidx.compose.ui.text.LinkAnnotation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FPAgencyBodyParserTest {

    @Test
    fun `parseBody extracts CTA button and preserves reading order`() {
        val body = "Confira a novidade: @https://fpagency.com.br/portal+¿Acessar Portal¿@ agora mesmo!"

        val nodes = FPAgencyBodyParser.parseBody(body)

        assertEquals(3, nodes.size)
        assertEquals("Confira a novidade:", (nodes[0] as BodyNode.TextBlock).annotatedText.text)
        val cta = nodes[1] as BodyNode.CtaButtonNode
        assertEquals("https://fpagency.com.br/portal", cta.url)
        assertEquals("Acessar Portal", cta.label)
        assertEquals("agora mesmo!", (nodes[2] as BodyNode.TextBlock).annotatedText.text)
    }

    @Test
    fun `parseBody handles headings blockquotes dividers and standalone tag badges`() {
        val body = """
            [FPEDIT] [IMPORTANTE]
            # Título Principal
            ## Subtítulo
            ### Seção
            > Citação importante
            ---
        """.trimIndent()

        val nodes = FPAgencyBodyParser.parseBody(body)

        assertEquals(6, nodes.size)
        assertEquals(listOf("FPEDIT", "IMPORTANTE"), (nodes[0] as BodyNode.TagBadgeNode).tags)
        assertTrue(nodes[1] is BodyNode.Heading && (nodes[1] as BodyNode.Heading).level == 1)
        assertTrue(nodes[2] is BodyNode.Heading && (nodes[2] as BodyNode.Heading).level == 2)
        assertTrue(nodes[3] is BodyNode.Heading && (nodes[3] as BodyNode.Heading).level == 3)
        assertTrue(nodes[4] is BodyNode.BlockQuote)
        assertTrue(nodes[5] is BodyNode.Divider)
    }

    @Test
    fun `parseInlineText formats bold italic strikethrough code inline tags and clickable links`() {
        val text = "Texto *negrito*, _itálico_, ~riscado~ e `código` com [TAG] em https://fpagency.com.br/modelos."

        val annotated = FPAgencyBodyParser.parseInlineText(text)

        assertTrue(annotated.text.contains("negrito"))
        assertTrue(annotated.text.contains("itálico"))
        assertTrue(annotated.text.contains("riscado"))
        assertTrue(annotated.text.contains("código"))
        assertTrue(annotated.text.contains("[TAG]"))

        val links = annotated.getLinkAnnotations(0, annotated.length)
        assertEquals(1, links.size)
        assertEquals("https://fpagency.com.br/modelos", (links.first().item as LinkAnnotation.Url).url)
    }

    @Test
    fun `extractPreviewText returns clean text without markdown markup`() {
        val body = """
            # Atenção Criadores
            [NOVIDADE] Confira @https://fpagency.com.br+¿Abrir¿@
        """.trimIndent()

        val preview = FPAgencyBodyParser.extractPreviewText(body)

        assertEquals("Atenção Criadores", preview)
    }
}
