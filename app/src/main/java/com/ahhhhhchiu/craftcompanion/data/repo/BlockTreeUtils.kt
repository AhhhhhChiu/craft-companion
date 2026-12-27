package com.ahhhhhchiu.craftcompanion.data.repo

import com.ahhhhhchiu.craftcompanion.data.api.BlockSearchMatch
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftFolder
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Serializable
data class PreviewSnippetLine(
    val kind: String,
    val text: String
)

data class DiscoveredSubPage(
    val id: String,
    val title: String,
    val preview: String?
)

/**
 * 纯函数工具集：块树递归更新/删除、前导 Emoji 提取、相对时间格式化、子文件夹递归收集、微缩预览提取。
 */
object BlockTreeUtils {

    private val MM_DD_FORMATTER = DateTimeFormatter.ofPattern("MM-dd")
    private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)]\([^)]+\)""")
    private val BLOCK_PREFIX_REGEX = Regex("^(#{1,6}\\s+|[-*+]\\s+\\[[ xX]]\\s+|[-*+]\\s+|\\d+\\.\\s+|>\\s+)")
    private val TASK_PREFIX_REGEX = Regex("^[-*+]\\s+\\[[ xX]]\\s+")
    private val BULLET_PREFIX_REGEX = Regex("^[-*+]\\s+")
    private val INLINE_EMPHASIS_REGEX = Regex("""(\*\*|__|\*|_|`)""")

    fun updateBlockInTree(
        root: CraftBlock,
        blockId: String,
        transform: (CraftBlock) -> CraftBlock
    ): CraftBlock {
        val updatedSelf = if (root.id == blockId) transform(root) else root
        if (updatedSelf.content.isEmpty()) return updatedSelf
        val updatedChildren = updatedSelf.content.map { child ->
            updateBlockInTree(child, blockId, transform)
        }
        return if (updatedChildren == updatedSelf.content) {
            updatedSelf
        } else {
            updatedSelf.copy(content = updatedChildren)
        }
    }

    fun removeBlockFromTree(root: CraftBlock, blockId: String): CraftBlock {
        if (root.content.isEmpty()) return root
        val filtered = root.content
            .filterNot { it.id == blockId }
            .map { removeBlockFromTree(it, blockId) }
        return if (filtered == root.content) root else root.copy(content = filtered)
    }

    /**
     * 递归收集文件夹自身及所有子孙文件夹 ID（去重保序）。
     */
    fun collectFolderIds(folder: CraftFolder): List<String> {
        val result = LinkedHashSet<String>()
        fun walk(node: CraftFolder) {
            if (node.id.isNotBlank()) {
                result.add(node.id)
            }
            node.folders.forEach(::walk)
        }
        walk(folder)
        return result.toList()
    }

    /**
     * 递归累计文件夹自身及所有子孙文件夹的文档数。
     */
    fun collectFolderDocCount(folder: CraftFolder): Int =
        folder.documentCount + folder.folders.sumOf(::collectFolderDocCount)

    /**
     * 提取文档前 N 个结构化微缩块，供双列微缩纸面卡片渲染（Craft 官方风格）。
     */
    fun extractPreviewSnippets(root: CraftBlock, maxItems: Int = 8): List<PreviewSnippetLine> {
        if (maxItems <= 0 || root.content.isEmpty()) return emptyList()
        val lines = mutableListOf<PreviewSnippetLine>()

        for (child in root.content) {
            if (lines.size >= maxItems) break
            if (child.type == "line") continue

            val isCallout = child.decorations.contains("callout")
            val kind = when {
                isCallout -> "callout"
                child.type == "code" -> "code"
                child.listStyle == "task" -> "task"
                child.listStyle == "bullet" || child.listStyle == "numbered" -> "bullet"
                child.type == "page" -> "heading"
                child.textStyle in setOf("h1", "h2", "h3", "h4") -> "heading"
                else -> "text"
            }

            val rawText = when (child.type) {
                "code" -> child.rawCode ?: child.markdown.removePrefix("```").removeSuffix("```")
                "page" -> child.title?.takeIf { it.isNotBlank() } ?: child.markdown
                "richUrl" -> child.title?.takeIf { it.isNotBlank() } ?: child.url.orEmpty()
                "image" -> child.altText?.takeIf { it.isNotBlank() } ?: "[图片]"
                "table" -> child.markdown.lines().firstOrNull { it.contains('|') }?.replace('|', ' ') ?: "[表格]"
                else -> child.markdown
            }

            val clean = cleanSnippetText(rawText, isCallout)
            if (clean.isEmpty()) continue

            val truncated = if (clean.length > 72) clean.take(72).trimEnd() + "…" else clean
            lines += PreviewSnippetLine(kind = kind, text = truncated)
        }
        return lines
    }

    private fun cleanSnippetText(raw: String, isCallout: Boolean): String {
        var s = raw
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
        if (isCallout) {
            s = s.removePrefix("<callout>").removeSuffix("</callout>").trim()
        }
        s = s.replace(BLOCK_PREFIX_REGEX, "")
        s = s.replace(MARKDOWN_LINK_REGEX, "$1")
        s = s.replace(INLINE_EMPHASIS_REGEX, "")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    /**
     * 若标题开头是 Emoji（含修饰符/变体选择符/ZWJ 序列），将其拆出作为独立视觉前缀。
     */
    fun extractLeadingEmoji(rawTitle: String): Pair<String?, String> {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return null to ""

        val firstCp = trimmed.codePointAt(0)
        if (!isEmojiStart(firstCp)) return null to trimmed

        var idx = Character.charCount(firstCp)
        while (idx < trimmed.length) {
            val cp = trimmed.codePointAt(idx)
            val charLen = Character.charCount(cp)
            val isJoiner = cp == 0x200D || cp == 0xFE0F || cp == 0xFE0E ||
                (cp in 0x1F3FB..0x1F3FF)
            if (isJoiner) {
                idx += charLen
                if (cp == 0x200D && idx < trimmed.length) {
                    val nextCp = trimmed.codePointAt(idx)
                    idx += Character.charCount(nextCp)
                }
            } else {
                break
            }
        }
        val emoji = trimmed.substring(0, idx)
        val rest = trimmed.substring(idx).trim()
        return if (rest.isEmpty()) emoji to trimmed else emoji to rest
    }

    private fun isEmojiStart(cp: Int): Boolean {
        if (cp in 0x2600..0x27BF) return true // 杂项符号 / Dingbats
        if (cp in 0x1F000..0x1FAFF) return true // 表情/象形符号
        if (cp in 0x2300..0x23FF) return true // 技术符号（如 ⏰）
        if (cp in 0x2B00..0x2BFF) return true // 箭头/星星
        if (cp in 0x1F1E6..0x1F1FF) return true // 旗帜
        return false
    }

    /**
     * 将 ISO-8601 时间字符串转为简洁中文相对时间（刚刚 / X 分钟前 / X 小时前 / 昨天 / X 天前 / MM-dd）。
     */
    fun formatRelativeTime(
        isoString: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (isoString.isNullOrBlank()) return ""
        val instant = runCatching { Instant.parse(isoString) }
            .recoverCatching { OffsetDateTime.parse(isoString).toInstant() }
            .getOrNull() ?: return ""

        val diffSec = ((nowMillis - instant.toEpochMilli()) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "刚刚"
            diffSec < 3600L -> "${diffSec / 60L} 分钟前"
            diffSec < 86_400L -> "${diffSec / 3600L} 小时前"
            else -> {
                val targetDate = instant.atZone(zoneId).toLocalDate()
                val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
                val days = java.time.temporal.ChronoUnit.DAYS.between(targetDate, today)
                when {
                    days == 1L -> "昨天"
                    days in 2L..13L -> "${days} 天前"
                    targetDate.year == today.year -> targetDate.format(MM_DD_FORMATTER)
                    else -> targetDate.toString()
                }
            }
        }
    }

    fun hasTableBlock(root: CraftBlock): Boolean {
        if (root.type == "table") return true
        return root.content.any(::hasTableBlock)
    }

    fun normalizeCellTitleKey(raw: String): String = raw
        .replace(MARKDOWN_LINK_REGEX, "$1")
        .replace(INLINE_EMPHASIS_REGEX, "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .lowercase()

    /**
     * 从 GET /blocks/search 返回的 pageBlockPath 中提取文档内嵌套子页面（含表格单元格内的子页面）。
     */
    fun extractTableSubPages(
        rootDocId: String,
        matches: List<BlockSearchMatch>
    ): Map<String, DiscoveredSubPage> {
        val result = LinkedHashMap<String, DiscoveredSubPage>()
        for (match in matches) {
            val cleanedMatch = cleanSnippetText(match.markdown, isCallout = match.markdown.contains("<callout>"))
            for (node in match.pageBlockPath) {
                if (node.id.isBlank() || node.id == rootDocId || node.content.isBlank()) continue
                val key = normalizeCellTitleKey(node.content)
                if (key.isEmpty()) continue
                val existing = result[key]
                val titleKey = normalizeCellTitleKey(node.content)
                val previewCandidate = cleanedMatch.takeIf {
                    it.isNotBlank() && normalizeCellTitleKey(it) != titleKey
                }?.let {
                    if (it.length > 36) it.take(36).trimEnd() + "…" else it
                }
                if (existing == null) {
                    result[key] = DiscoveredSubPage(
                        id = node.id,
                        title = node.content.trim(),
                        preview = previewCandidate
                    )
                } else if (existing.preview == null && previewCandidate != null) {
                    result[key] = existing.copy(preview = previewCandidate)
                }
            }
        }
        return result
    }

    /**
     * 剥离常见的块级 Markdown 前缀与 <callout> 标签，用于编辑弹卡展示纯文本内容。
     */
    fun stripEditableWrappers(markdown: String, isCallout: Boolean): String {
        var result = markdown.trim()
        if (isCallout) {
            result = result
                .removePrefix("<callout>")
                .removeSuffix("</callout>")
                .trim()
        }
        return result
    }

    /**
     * 剥离页面/子页面标题在列表或待办形态下携带的块级标记（如 `- [x] ` 或 `- `），保留前导 Emoji 与数字编号。
     */
    fun stripPageTitlePrefix(rawTitle: String, listStyle: String? = null): String {
        val trimmed = rawTitle.trim()
        return when (listStyle) {
            "task" -> trimmed.replace(TASK_PREFIX_REGEX, "").trim()
            "bullet" -> trimmed.replace(BULLET_PREFIX_REGEX, "").trim()
            else -> trimmed
        }
    }

    /**
     * 归一化文档/页面标题为单行文本，防止换行符触发 Craft PUT /blocks 多段拆块。
     */
    fun sanitizeSingleLineTitle(rawTitle: String): String =
        rawTitle.replace(Regex("[\\r\\n]+"), " ").replace(Regex("\\s+"), " ").trim()
}
