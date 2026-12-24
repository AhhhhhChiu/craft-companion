package com.ahhhhhchiu.craftcompanion.ui.docs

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
import androidx.compose.ui.unit.sp

/**
 * 轻量 Craft 行内 Markdown -> AnnotatedString 解析器：
 * 支持 **粗体**、*斜体*、`行内代码`、[文字](url) 可点击链接。
 * 自动剥离 <callout> / </callout> 包裹标签与块级列表/标题前缀。
 */
internal object MarkdownRender {

    private val BLOCK_PREFIX_REGEX = Regex("^(#{1,6}\\s+|[-*+]\\s+\\[[ xX]]\\s+|[-*+]\\s+|\\d+\\.\\s+|>\\s+)")
    private val TOKEN_REGEX = Regex(
        """(\[([^\]]+)]\((https?://[^)\s]+)\)|\*\*([^*]+)\*\*|`([^`]+)`|\*([^*\n]+)\*)"""
    )
    private val BOLD_ONLY_REGEX = Regex("""\*\*([^*]+)\*\*""")

    fun stripBlockPrefix(raw: String, isCallout: Boolean = false, isQuote: Boolean = false): String {
        var s = raw.trim()
        if (isCallout) {
            s = s.removePrefix("<callout>").removeSuffix("</callout>").trim()
        }
        if (isQuote) {
            s = s.removePrefix(">").trim()
        }
        return s.replace(BLOCK_PREFIX_REGEX, "")
    }

    fun parseInline(
        raw: String,
        accentColor: Color,
        codeBgColor: Color,
        codeTextColor: Color,
        onOpenUrl: ((String) -> Unit)? = null
    ): AnnotatedString = buildAnnotatedString {
        var cursor = 0
        TOKEN_REGEX.findAll(raw).forEach { match ->
            if (match.range.first > cursor) {
                append(raw.substring(cursor, match.range.first))
            }

            val linkLabel = match.groups[2]?.value
            val linkUrl = match.groups[3]?.value
            val boldText = match.groups[4]?.value
            val codeText = match.groups[5]?.value
            val italicText = match.groups[6]?.value

            when {
                linkLabel != null && linkUrl != null -> {
                    val start = length
                    append(linkLabel)
                    val end = length
                    addStyle(
                        style = SpanStyle(
                            color = accentColor,
                            textDecoration = TextDecoration.Underline
                        ),
                        start = start,
                        end = end
                    )
                    if (onOpenUrl != null) {
                        addLink(
                            clickable = LinkAnnotation.Clickable(
                                tag = linkUrl,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = accentColor,
                                        textDecoration = TextDecoration.Underline
                                    )
                                ),
                                linkInteractionListener = { onOpenUrl(linkUrl) }
                            ),
                            start = start,
                            end = end
                        )
                    }
                }
                boldText != null -> {
                    val start = length
                    append(boldText)
                    addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, length)
                }
                codeText != null -> {
                    val start = length
                    append(codeText)
                    addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            background = codeBgColor,
                            color = codeTextColor
                        ),
                        start,
                        length
                    )
                }
                italicText != null -> {
                    val start = length
                    append(italicText)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                }
                else -> append(match.value)
            }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            append(raw.substring(cursor))
        }
    }

    /**
     * 解析 Craft 搜索接口返回的 **命中词** 高亮片段。
     */
    fun parseSearchSnippet(
        raw: String,
        highlightColor: Color,
        highlightBg: Color
    ): AnnotatedString = buildAnnotatedString {
        val clean = raw
            .replace("<callout>", "")
            .replace("</callout>", "")
            .replace("\n", " ")
            .trim()

        var cursor = 0
        BOLD_ONLY_REGEX.findAll(clean).forEach { match ->
            if (match.range.first > cursor) {
                append(clean.substring(cursor, match.range.first))
            }
            val start = length
            append(match.groupValues[1])
            addStyle(
                SpanStyle(
                    color = highlightColor,
                    background = highlightBg,
                    fontWeight = FontWeight.SemiBold
                ),
                start,
                length
            )
            cursor = match.range.last + 1
        }
        if (cursor < clean.length) {
            append(clean.substring(cursor))
        }
    }

    /**
     * 解析 Markdown 表格文本为二维行数组（自动跳过 |---|---| 分隔行）。
     */
    fun parseMarkdownTable(raw: String): List<List<String>> {
        val sentinel = "\u0000PIPE\u0000"
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() && it.contains('|') }
        val rows = mutableListOf<List<String>>()
        for (line in lines) {
            val escaped = line.replace("\\|", sentinel)
            val trimmed = escaped.trim('|')
            val cells = trimmed.split('|').map { it.replace(sentinel, "|").trim() }
            val isDivider = cells.all { cell -> cell.isEmpty() || cell.matches(Regex("^:?-{2,}:?$")) }
            if (!isDivider && cells.isNotEmpty()) {
                rows += cells
            }
        }
        return rows
    }
}
