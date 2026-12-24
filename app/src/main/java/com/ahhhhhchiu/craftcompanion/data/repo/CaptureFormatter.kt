package com.ahhhhhchiu.craftcompanion.data.repo

import java.net.URI
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class SharedPayload(
    val title: String,
    val url: String?,
    val rawText: String
)

data class ParsedEntry(
    val dateBadge: String?,
    val body: String
)

object CaptureFormatter {

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val URL_REGEX = Regex("""https?://[^\s\u4e00-\u9fff》】）"'<>]+""")
    private val ENTRY_DATE_REGEX = Regex("""^[-*]\s*\[(\d{4}-(\d{2}-\d{2}))]\s*(.*)$""", setOf(RegexOption.DOT_MATCHES_ALL))

    fun extractDisplayDomain(url: String?): String {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return runCatching {
            val host = URI(raw).host.orEmpty()
            host.removePrefix("www.").ifBlank { raw }
        }.getOrDefault(raw)
    }

    fun parseEntry(markdown: String): ParsedEntry {
        val trimmed = markdown.trim()
        val match = ENTRY_DATE_REGEX.matchEntire(trimmed) ?: return ParsedEntry(
            dateBadge = null,
            body = trimmed.removePrefix("- ").removePrefix("* ").trimStart()
        )
        return ParsedEntry(
            dateBadge = match.groupValues[2],
            body = match.groupValues[3].trim()
        )
    }

    fun formatNote(input: String, date: LocalDate = LocalDate.now()): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        val dateTag = "[${date.format(DATE_FORMATTER)}]"
        if (trimmed.startsWith("- [$") || trimmed.startsWith("- [20")) {
            return trimmed
        }

        val lines = trimmed.lines().map { it.trimEnd() }
        val firstLine = lines.first().removePrefix("- ").removePrefix("* ").trimStart()
        val header = "- $dateTag $firstLine"

        if (lines.size == 1) return header

        val rest = lines.drop(1)
            .filter { it.isNotBlank() }
            .joinToString("\n") { "  $it" }
        return if (rest.isEmpty()) header else "$header\n$rest"
    }

    fun parseSharedText(subject: String?, sharedText: String?): SharedPayload {
        val cleanText = sharedText.orEmpty().trim()
        val cleanSubject = subject.orEmpty().trim()

        val matchedUrl = URL_REGEX.find(cleanText)?.value?.trimEnd('.', ',', ';', ')', ']', '！', '。', '，')
        val textWithoutUrl = if (matchedUrl != null) {
            cleanText.replace(matchedUrl, "").trim().trim('-', '|', '：', ':')
        } else {
            cleanText
        }

        val resolvedTitle = when {
            cleanSubject.isNotBlank() && cleanSubject != matchedUrl -> cleanSubject
            textWithoutUrl.isNotBlank() -> textWithoutUrl.lineSequence().first().take(120).trim()
            else -> ""
        }

        return SharedPayload(
            title = resolvedTitle,
            url = matchedUrl,
            rawText = cleanText
        )
    }

    fun formatShare(
        title: String,
        url: String?,
        note: String,
        date: LocalDate = LocalDate.now()
    ): String {
        val cleanUrl = url?.trim().orEmpty()
        val cleanTitle = title.trim()
            .replace("[", "（")
            .replace("]", "）")
        val cleanNote = note.trim()
        val dateTag = "[${date.format(DATE_FORMATTER)}]"

        if (cleanUrl.isEmpty()) {
            val combined = listOf(cleanTitle, cleanNote).filter { it.isNotBlank() }.joinToString(" — ")
            return formatNote(combined, date)
        }

        val linkPart = if (cleanTitle.isNotBlank()) "[$cleanTitle]($cleanUrl)" else cleanUrl
        return if (cleanNote.isNotBlank()) {
            "- $dateTag $linkPart — $cleanNote"
        } else {
            "- $dateTag $linkPart"
        }
    }
}
