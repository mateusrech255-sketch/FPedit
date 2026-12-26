package br.com.fpagency.fpedit.feature.inbox

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import java.util.regex.Pattern

sealed interface BodyNode {
    data class TextBlock(val annotatedText: AnnotatedString) : BodyNode
    data class Heading(val text: String, val level: Int) : BodyNode
    data class BlockQuote(val annotatedText: AnnotatedString) : BodyNode
    data object Divider : BodyNode
    data class CtaButtonNode(val url: String, val label: String) : BodyNode
    data class TagBadgeNode(val tags: List<String>) : BodyNode
}

object FPAgencyBodyParser {

    private val CTA_REGEX = Pattern.compile("@(https?://[^+\\s@]+)\\+¿([^¿]+)¿@")
    private val URL_REGEX = Pattern.compile("https?://[^\\s<>\"]+")
    private val TAG_REGEX = Pattern.compile("\\[([^\\]\\n]+)\\]")
    private val STANDALONE_TAGS_LINE_REGEX = Pattern.compile("^\\s*(?:\\[[^\\]\\n]+\\]\\s*)+$")
    private val DIVIDER_LINE_REGEX = Pattern.compile("^-{3,}$")

    fun parseBody(body: String): List<BodyNode> {
        if (body.isBlank()) return emptyList()

        val nodes = mutableListOf<BodyNode>()
        val lines = body.lines()

        for (line in lines) {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue

            when {
                DIVIDER_LINE_REGEX.matcher(trimmedLine).matches() -> {
                    nodes.add(BodyNode.Divider)
                }
                trimmedLine.startsWith("### ") || (trimmedLine.startsWith("###") && trimmedLine.length > 3 && trimmedLine[3] != '#') -> {
                    nodes.add(
                        BodyNode.Heading(
                            text = trimmedLine.removePrefix("###").trim(),
                            level = 3
                        )
                    )
                }
                trimmedLine.startsWith("## ") || (trimmedLine.startsWith("##") && trimmedLine.length > 2 && trimmedLine[2] != '#') -> {
                    nodes.add(
                        BodyNode.Heading(
                            text = trimmedLine.removePrefix("##").trim(),
                            level = 2
                        )
                    )
                }
                trimmedLine.startsWith("# ") || (trimmedLine.startsWith("#") && trimmedLine.length > 1 && trimmedLine[1] != '#') -> {
                    nodes.add(
                        BodyNode.Heading(
                            text = trimmedLine.removePrefix("#").trim(),
                            level = 1
                        )
                    )
                }
                trimmedLine.startsWith(">") -> {
                    val content = trimmedLine.removePrefix(">").trim()
                    if (content.isNotEmpty()) {
                        nodes.add(BodyNode.BlockQuote(parseInlineText(content)))
                    }
                }
                else -> {
                    parseLineWithCtasAndTags(line, nodes)
                }
            }
        }
        return nodes
    }

    private fun parseLineWithCtasAndTags(line: String, nodes: MutableList<BodyNode>) {
        val matcher = CTA_REGEX.matcher(line)
        var lastEnd = 0
        var foundCta = false

        while (matcher.find()) {
            foundCta = true
            val start = matcher.start()
            val end = matcher.end()
            val url = matcher.group(1)?.trim().orEmpty()
            val label = matcher.group(2)?.trim().orEmpty()

            if (start > lastEnd) {
                appendTextOrTagNodes(line.substring(lastEnd, start), nodes)
            }
            if (url.isNotEmpty() && label.isNotEmpty()) {
                nodes.add(BodyNode.CtaButtonNode(url = url, label = label))
            }
            lastEnd = end
        }

        if (!foundCta) {
            appendTextOrTagNodes(line, nodes)
        } else if (lastEnd < line.length) {
            appendTextOrTagNodes(line.substring(lastEnd), nodes)
        }
    }

    private fun appendTextOrTagNodes(segment: String, nodes: MutableList<BodyNode>) {
        val trimmed = segment.trim()
        if (trimmed.isEmpty()) return

        if (STANDALONE_TAGS_LINE_REGEX.matcher(trimmed).matches()) {
            val extractedTags = mutableListOf<String>()
            val tagMatcher = TAG_REGEX.matcher(trimmed)
            while (tagMatcher.find()) {
                val tag = tagMatcher.group(1)?.trim().orEmpty()
                if (tag.isNotEmpty()) {
                    extractedTags.add(tag)
                }
            }
            if (extractedTags.isNotEmpty()) {
                nodes.add(BodyNode.TagBadgeNode(extractedTags))
                return
            }
        }

        val annotated = parseInlineText(trimmed)
        if (annotated.text.isNotBlank()) {
            nodes.add(BodyNode.TextBlock(annotated))
        }
    }

    fun parseInlineText(text: String): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")

        return buildAnnotatedString {
            var index = 0
            val length = text.length

            while (index < length) {
                when {
                    // Links clicáveis http:// ou https://
                    text.startsWith("http://", index, ignoreCase = true) ||
                        text.startsWith("https://", index, ignoreCase = true) -> {
                        val remaining = text.substring(index)
                        val urlMatcher = URL_REGEX.matcher(remaining)
                        if (urlMatcher.find() && urlMatcher.start() == 0) {
                            val rawUrl = urlMatcher.group()
                            val cleanUrl = stripTrailingUrlPunctuation(rawUrl)
                            if (cleanUrl.isNotEmpty()) {
                                withLink(
                                    LinkAnnotation.Url(
                                        url = cleanUrl,
                                        styles = TextLinkStyles(
                                            style = SpanStyle(
                                                color = Color(0xFF00D8F5),
                                                textDecoration = TextDecoration.Underline,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    )
                                ) {
                                    append(cleanUrl)
                                }
                                index += cleanUrl.length
                            } else {
                                append(text[index].toString())
                                index++
                            }
                        } else {
                            append(text[index].toString())
                            index++
                        }
                    }

                    // Destaque inline `texto`
                    text[index] == '`' && findClosingDelimiter(text, '`', index + 1) > index + 1 -> {
                        val end = findClosingDelimiter(text, '`', index + 1)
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

                    // Tags inline [TEXTO]
                    text[index] == '[' && findClosingDelimiter(text, ']', index + 1) > index + 1 -> {
                        val end = findClosingDelimiter(text, ']', index + 1)
                        val tagContent = text.substring(index + 1, end).trim()
                        if (tagContent.isNotEmpty()) {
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
                        } else {
                            append(text[index].toString())
                            index++
                        }
                    }

                    // Negrito *texto*
                    text[index] == '*' && findClosingDelimiter(text, '*', index + 1) > index + 1 -> {
                        val end = findClosingDelimiter(text, '*', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(parseInlineText(stripCtas(innerText)))
                        }
                        index = end + 1
                    }

                    // Itálico _texto_
                    text[index] == '_' && findClosingDelimiter(text, '_', index + 1) > index + 1 -> {
                        val end = findClosingDelimiter(text, '_', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(parseInlineText(stripCtas(innerText)))
                        }
                        index = end + 1
                    }

                    // Riscado ~texto~
                    text[index] == '~' && findClosingDelimiter(text, '~', index + 1) > index + 1 -> {
                        val end = findClosingDelimiter(text, '~', index + 1)
                        val innerText = text.substring(index + 1, end)
                        withStyle(
                            SpanStyle(
                                textDecoration = TextDecoration.LineThrough,
                                color = Color(0xFF9EA3B4)
                            )
                        ) {
                            append(parseInlineText(stripCtas(innerText)))
                        }
                        index = end + 1
                    }

                    else -> {
                        append(text[index].toString())
                        index++
                    }
                }
            }
        }
    }

    private fun findClosingDelimiter(text: String, delimiter: Char, startIndex: Int): Int {
        val pos = text.indexOf(delimiter, startIndex)
        if (pos < 0) return -1
        val newlinePos = text.indexOf('\n', startIndex)
        return if (newlinePos in startIndex until pos) -1 else pos
    }

    private fun stripCtas(text: String): String {
        return text.replace(CTA_REGEX.toRegex(), "").trim()
    }

    private fun stripTrailingUrlPunctuation(rawUrl: String): String {
        var result = rawUrl
        while (result.isNotEmpty()) {
            val last = result.last()
            val shouldTrim = when (last) {
                '.', ',', ';', ':', '!', '?' -> true
                ')' -> result.count { it == '(' } < result.count { it == ')' }
                else -> false
            }
            if (shouldTrim) {
                result = result.dropLast(1)
            } else {
                break
            }
        }
        return result
    }

    fun extractPreviewText(body: String): String {
        if (body.isBlank()) return ""
        val cleaned = body
            .replace(CTA_REGEX.toRegex(), "")
            .replace(TAG_REGEX.toRegex(), "$1")
            .replace(Regex("^-{3,}\\s*$", RegexOption.MULTILINE), "")
            .replace(Regex("^[#>\\s]+", RegexOption.MULTILINE), "")
            .replace(Regex("[*_~`\\[\\]]"), "")
            .trim()
        return cleaned.lines()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }

    fun extractUrls(text: String): List<String> {
        val urls = mutableListOf<String>()
        val matcher = URL_REGEX.matcher(text)
        while (matcher.find()) {
            val cleanUrl = stripTrailingUrlPunctuation(matcher.group())
            if (cleanUrl.isNotEmpty() && !urls.contains(cleanUrl)) {
                urls.add(cleanUrl)
            }
        }
        return urls
    }
}
