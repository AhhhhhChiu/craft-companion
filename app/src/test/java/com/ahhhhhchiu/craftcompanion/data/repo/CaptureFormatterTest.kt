package com.ahhhhhchiu.craftcompanion.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CaptureFormatterTest {

    private val fixedDate = LocalDate.of(2026, 12, 24)

    @Test
    fun formatNote_singleLine_addsDatePrefix() {
        val result = CaptureFormatter.formatNote("买一根短款 C2C 数据线", fixedDate)
        assertEquals("- [2026-12-24] 买一根短款 C2C 数据线", result)
    }

    @Test
    fun formatNote_existingBullet_doesNotDuplicateBullet() {
        val result = CaptureFormatter.formatNote("- 整理桌面走线", fixedDate)
        assertEquals("- [2026-12-24] 整理桌面走线", result)
    }

    @Test
    fun formatNote_alreadyDated_keepsOriginal() {
        val raw = "- [2026-12-20] 手动写好日期的条目"
        assertEquals(raw, CaptureFormatter.formatNote(raw, fixedDate))
    }

    @Test
    fun formatNote_multiLine_indentsContinuationLines() {
        val result = CaptureFormatter.formatNote("第一行想法\n第二行补充\n\n第三行细节", fixedDate)
        assertEquals("- [2026-12-24] 第一行想法\n  第二行补充\n  第三行细节", result)
    }

    @Test
    fun parseSharedText_extractsTitleAndUrlFromChineseAppFormat() {
        val payload = CaptureFormatter.parseSharedText(
            subject = null,
            sharedText = "【超轻量离线笔记架构】https://example.com/posts/123"
        )
        assertEquals("https://example.com/posts/123", payload.url)
        assertEquals("【超轻量离线笔记架构】", payload.title)
    }

    @Test
    fun parseSharedText_prefersSubjectOverBodySnippet() {
        val payload = CaptureFormatter.parseSharedText(
            subject = "Craft API Guide",
            sharedText = "https://craft.do/docs"
        )
        assertEquals("Craft API Guide", payload.title)
        assertEquals("https://craft.do/docs", payload.url)
    }

    @Test
    fun parseSharedText_plainTextWithoutUrl() {
        val payload = CaptureFormatter.parseSharedText(
            subject = null,
            sharedText = "纯文本灵感摘录"
        )
        assertNull(payload.url)
        assertEquals("纯文本灵感摘录", payload.title)
    }

    @Test
    fun formatShare_withTitleUrlAndNote() {
        val result = CaptureFormatter.formatShare(
            title = "Craft [API] 文档",
            url = "https://example.com/api",
            note = "值得参考的 Outbox 思路",
            date = fixedDate
        )
        assertEquals(
            "- [2026-12-24] [Craft （API） 文档](https://example.com/api) — 值得参考的 Outbox 思路",
            result
        )
    }

    @Test
    fun extractDisplayDomain_stripsWwwAndPath() {
        assertEquals("craft.do", CaptureFormatter.extractDisplayDomain("https://www.craft.do/docs/api?ref=1"))
        assertEquals("example.com", CaptureFormatter.extractDisplayDomain("http://example.com/path"))
        assertEquals("", CaptureFormatter.extractDisplayDomain(null))
    }

    @Test
    fun parseEntry_extractsShortDateBadge() {
        val parsed = CaptureFormatter.parseEntry("- [2026-12-24] 测试 Craft 纸面流")
        assertEquals("12-24", parsed.dateBadge)
        assertEquals("测试 Craft 纸面流", parsed.body)

        val plain = CaptureFormatter.parseEntry("普通段落文本")
        assertNull(plain.dateBadge)
        assertEquals("普通段落文本", plain.body)
    }
}
