package br.com.fpagency.fpedit.feature.inbox

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import java.util.regex.Pattern

sealed interface BodyNode {
    data class TextBlock(val annotatedText: AnnotatedString) : BodyNode
    data class Heading(val text: String, val level: Int) : BodyNode
    data class BlockQuote(val annotatedText: AnnotatedString) : BodyNode
    object Divider : BodyNode
    data class CtaButtonNode(val url: String, val label: String) : BodyNode
    data class TagBadgeNode(val tags: List<String>) : BodyNode
}

object FPAgencyBodyParser {

    private val CTA_REGEX = Pattern.compile("@(https?://[^\\+\\s@]+)\\+¿([^¿]+)¿@")
    private val URL_REGEX = Pattern.compile("https?://[a-zA-Z0-9.\\-_~:/?#\\[\\]@!$&'()*+,;=%]+")
    private val TAG_REGEX = Pattern.compile("\\[([^\\]\\n]+)\\]")

    fun parseBody(body: String): List<BodyNode> {
        if (body.isBlank()) return emptyList()

        val nodes = mutableListOf<BodyNode>()
        val lines = body.lines()

        for (line in lines) {
            val trimmedLine = line.trim()
            when {
                trimmedLine == "---" -> {
                    nodes.add(BodyNode.Divider)
                }
                trimmedLine.startsWith("### ") -> {
                    nodes.add(BodyNode.Heading(trimmedLine.removePrefix("### ").trim(), level = 3))
                }
                trimmedLine.startsWith("## ") -> {
                    nodes.add(BodyNode.Heading(trimmedLine.removePrefix("## ").trim(), level = 2))
                }
                trimmedLine.startsWith("# ") -> {
                    nodes.add(BodyNode.Heading(trimmedLine.removePrefix("# ").trim(), level = 1))
                }
                trimmedLine.startsWith("> ") -> {
                    val content = trimmedLine.removePrefix("> ").trim()
                    nodes.add(BodyNode.BlockQuote(parseInlineText(content)))
                }
                else -> {
                    parseLineWithCtasAndTags(line, nodes)
                }
            }
        }
        return nodes
    }

    private fun parseLineWithCtasAndTags(line: String, nodes: MutableList<BodyNode>) {
        var currentText = line
        val matcher = CTA_REGEX.matcher(currentText)

        var lastEnd = 0
        val ctaNodes = mutableListOf<BodyNode.CtaButtonNode>()
        val textSegments = mutableListOf<String>()

        while (matcher.find()) {
            val start = matcher.start()
            val end = matcher.end()
            val url = matcher.group(1) ?: ""
            val label = matcher.group(2) ?: ""

            if (start > lastEnd) {
                textSegments.add(currentText.substring(lastEnd, start))
            }
            ctaNodes.add(BodyNode.CtaButtonNode(url = url, label = label))
            lastEnd = end
        }

        if (lastEnd < currentText.length) {
            textSegments.add(currentText.substring(lastEnd))
        }

        if (ctaNodes.isEmpty()) {
            val annotated = parseInlineText(line)
            if (annotated.text.isNotBlank()) {
                nodes.add(BodyNode.TextBlock(annotated))
            }
        } else {
            for (segment in textSegments) {
                val annotated = parseInlineText(segment)
                if (annotated.text.isNotBlank()) {
                    nodes.add(BodyNode.TextBlock(annotated))
                }
            }
            nodes.addAll(ctaNodes)
        }
    }

    fun parseInlineText(text: String): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")

        return buildAnnotatedString {
            var index = 0
            val length = text.length

            while (index < length) {
                when {
                    // Bold *text*
                    text[index] == '*' && text.indexOf('*', index + 1) > index -> {
                        val end = text.indexOf('*', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(parseInlineSubText(innerText))
                        }
                        index = end + 1
                    }
                    // Italic _text_
                    text[index] == '_' && text.indexOf('_', index + 1) > index -> {
                        val end = text.indexOf('_', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(parseInlineSubText(innerText))
                        }
                        index = end + 1
                    }
                    // Strikethrough ~text~
                    text[index] == '~' && text.indexOf('~', index + 1) > index -> {
                        val end = text.indexOf('~', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = Color(0xFF9EA3B4))) {
                            append(parseInlineSubText(innerText))
                        }
                        index = end + 1
                    }
                    // Highlighted code `text`
                    text[index] == '`' && text.indexOf('`', index + 1) > index -> {
                        val end = text.indexOf('`', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = Color(0xFF1E2836),
                                color = Color(0xFF00D8F5),
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(" $innerText ")
                        }
                        index = end + 1
                    }
                    // Tags [TEXTO]
                    text[index] == '[' && text.indexOf(']', index + 1) > index -> {
                        val end = text.indexOf(']', index + 1)
                        val tagContent = text.substring(index + 1, end)
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00D8F5),
                                background = Color(0xFF152A36)
                            )
                        ) {
                            append(" [$tagContent] ")
                        }
                        index = end + 1
                    }
                    // URLs https://...
                    text.startsWith("http://", index) || text.startsWith("https://", index) -> {
                        val remaining = text.substring(index)
                        val urlMatcher = URL_REGEX.matcher(remaining)
                        if (urlMatcher.find() && urlMatcher.start() == 0) {
                            val url = urlMatcher.group()
                            withStyle(
                                SpanStyle(
                                    color = Color(0xFF00D8F5),
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Medium
                                )
                            ) {
                                append(url)
                            }
                            index += url.length
                        } else {
                            append(text[index].toString())
                            index++
                        }
                    }
                    else -> {
                        append(text[index].toString())
                        index++
                    }
                }
            }
        }
    }

    private fun parseInlineSubText(text: String): String {
        return text.replace(CTA_REGEX.toRegex(), "")
    }

    fun extractPreviewText(body: String): String {
        if (body.isBlank()) return ""
        val cleaned = body
            .replace(CTA_REGEX.toRegex(), "")
            .replace(TAG_REGEX.toRegex(), "$1")
            .replace(Regex("^[#>\\-\\s]+", RegexOption.MULTILINE), "")
            .replace(Regex("[*_~`\\[\\]]"), "")
            .trim()
        return cleaned.lines().firstOrNull { it.isNotBlank() } ?: ""
    }

    fun extractUrls(text: String): List<String> {
        val urls = mutableListOf<String>()
        val matcher = URL_REGEX.matcher(text)
        while (matcher.find()) {
            val url = matcher.group()
            if (!urls.contains(url)) {
                urls.add(url)
            }
        }
        return urls
    }
}
