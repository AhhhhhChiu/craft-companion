package com.ahhhhhchiu.craftcompanion.data.repo

import com.ahhhhhchiu.craftcompanion.data.api.BlockPathNode
import com.ahhhhhchiu.craftcompanion.data.api.BlockSearchMatch
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftFolder
import com.ahhhhhchiu.craftcompanion.data.api.CraftTaskInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class BlockTreeUtilsTest {

    @Test
    fun updateBlockInTree_updatesNestedChildWithoutMutatingSiblings() {
        val tree = CraftBlock(
            id = "root",
            type = "page",
            content = listOf(
                CraftBlock(id = "b1", markdown = "hello"),
                CraftBlock(
                    id = "toggle-1",
                    listStyle = "toggle",
                    content = listOf(
                        CraftBlock(id = "task-1", listStyle = "task", taskInfo = CraftTaskInfo("todo"), markdown = "item")
                    )
                )
            )
        )

        val updated = BlockTreeUtils.updateBlockInTree(tree, "task-1") {
            it.copy(taskInfo = CraftTaskInfo("done"))
        }

        assertEquals("hello", updated.content[0].markdown)
        assertEquals("done", updated.content[1].content[0].taskInfo?.state)
    }

    @Test
    fun removeBlockFromTree_removesTargetAtAnyDepth() {
        val tree = CraftBlock(
            id = "root",
            type = "page",
            content = listOf(
                CraftBlock(id = "b1", markdown = "keep"),
                CraftBlock(
                    id = "parent",
                    content = listOf(
                        CraftBlock(id = "b2", markdown = "remove"),
                        CraftBlock(id = "b3", markdown = "keep-nested")
                    )
                )
            )
        )

        val result = BlockTreeUtils.removeBlockFromTree(tree, "b2")
        assertEquals(2, result.content.size)
        assertEquals(listOf("b3"), result.content[1].content.map { it.id })
    }

    @Test
    fun extractLeadingEmoji_splitsEmojiAndTitle() {
        val (emoji1, title1) = BlockTreeUtils.extractLeadingEmoji("🗂 Inbox")
        assertEquals("🗂", emoji1)
        assertEquals("Inbox", title1)

        val (emoji2, title2) = BlockTreeUtils.extractLeadingEmoji("普通标题")
        assertNull(emoji2)
        assertEquals("普通标题", title2)
    }

    @Test
    fun formatRelativeTime_formatsRangesCorrectly() {
        val now = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
        val zone = ZoneOffset.UTC

        assertEquals("刚刚", BlockTreeUtils.formatRelativeTime("2026-12-24T11:59:30Z", now, zone))
        assertEquals("15 分钟前", BlockTreeUtils.formatRelativeTime("2026-12-24T11:45:00Z", now, zone))
        assertEquals("3 小时前", BlockTreeUtils.formatRelativeTime("2026-12-24T09:00:00Z", now, zone))
        assertEquals("昨天", BlockTreeUtils.formatRelativeTime("2026-12-23T10:00:00Z", now, zone))
        assertEquals("5 天前", BlockTreeUtils.formatRelativeTime("2026-12-19T10:00:00Z", now, zone))
        assertEquals("11-02", BlockTreeUtils.formatRelativeTime("2026-11-02T10:00:00Z", now, zone))
    }

    @Test
    fun collectFolderIds_recursivelyCollectsDescendantsWithoutDuplicates() {
        val tree = CraftFolder(
            id = "root",
            name = "Work",
            documentCount = 0,
            folders = listOf(
                CraftFolder(
                    id = "child-1",
                    name = "Eng",
                    documentCount = 4,
                    folders = listOf(
                        CraftFolder(id = "grand-1", name = "Mobile", documentCount = 2)
                    )
                ),
                CraftFolder(id = "child-1", name = "Dup", documentCount = 0),
                CraftFolder(id = "child-2", name = "Growth", documentCount = 5)
            )
        )

        assertEquals(listOf("root", "child-1", "grand-1", "child-2"), BlockTreeUtils.collectFolderIds(tree))
        assertEquals(11, BlockTreeUtils.collectFolderDocCount(tree))
    }

    @Test
    fun extractPreviewSnippets_mapsKindsStripsMarkupAndTruncates() {
        val longText = "这是一段非常长用于验证自动截断功能的示例正文内容".repeat(4)
        val root = CraftBlock(
            id = "doc",
            type = "page",
            content = listOf(
                CraftBlock(id = "l0", type = "line"),
                CraftBlock(id = "c1", decorations = listOf("callout"), markdown = "<callout>📌 核心提示</callout>"),
                CraftBlock(id = "h1", textStyle = "h2", markdown = "## 一、背景"),
                CraftBlock(id = "b1", listStyle = "bullet", markdown = "- 包含 **粗体** 和 [链接](https://example.com)"),
                CraftBlock(id = "t1", listStyle = "task", markdown = "- [ ] 完成待办"),
                CraftBlock(id = "cd", type = "code", rawCode = "val x = 1"),
                CraftBlock(id = "tx", markdown = longText),
                CraftBlock(id = "extra", markdown = "should be capped")
            )
        )

        val snippets = BlockTreeUtils.extractPreviewSnippets(root, maxItems = 6)
        assertEquals(6, snippets.size)
        assertEquals(PreviewSnippetLine("callout", "📌 核心提示"), snippets[0])
        assertEquals(PreviewSnippetLine("heading", "一、背景"), snippets[1])
        assertEquals(PreviewSnippetLine("bullet", "包含 粗体 和 链接"), snippets[2])
        assertEquals(PreviewSnippetLine("task", "完成待办"), snippets[3])
        assertEquals(PreviewSnippetLine("code", "val x = 1"), snippets[4])
        assertEquals("text", snippets[5].kind)
        assertTrue(snippets[5].text.endsWith("…"))
        assertTrue(snippets[5].text.length <= 73)
    }

    @Test
    fun hasTableBlock_and_extractTableSubPages_discoversNestedCells() {
        val root = CraftBlock(
            id = "doc-root",
            type = "page",
            content = listOf(
                CraftBlock(id = "t1", type = "table", markdown = "| **列** |\n| --- |\n| 1. 示例项 |")
            )
        )
        assertTrue(BlockTreeUtils.hasTableBlock(root))

        val matches = listOf(
            BlockSearchMatch(
                blockId = "b-inner",
                markdown = "### 核心定义",
                pageBlockPath = listOf(
                    BlockPathNode(id = "doc-root", content = "主文档"),
                    BlockPathNode(id = "sub-1", content = "1. 示例项")
                )
            ),
            BlockSearchMatch(
                blockId = "b-inner-2",
                markdown = "这里是一段补充说明",
                pageBlockPath = listOf(
                    BlockPathNode(id = "doc-root", content = "主文档"),
                    BlockPathNode(id = "sub-1", content = "1. 示例项")
                )
            )
        )

        val discovered = BlockTreeUtils.extractTableSubPages("doc-root", matches)
        val key = BlockTreeUtils.normalizeCellTitleKey("**1. 示例项**")
        assertEquals("sub-1", discovered[key]?.id)
        assertEquals("1. 示例项", discovered[key]?.title)
        assertEquals("核心定义", discovered[key]?.preview)
    }

    @Test
    fun stripPageTitlePrefix_handlesTaskAndBulletWhilePreservingEmojiAndNumber() {
        assertEquals("rxjs是什么？", BlockTreeUtils.stripPageTitlePrefix("- [x] rxjs是什么？", listStyle = "task"))
        assertEquals("待办子页", BlockTreeUtils.stripPageTitlePrefix("- [ ] 待办子页", listStyle = "task"))
        assertEquals("列表子页", BlockTreeUtils.stripPageTitlePrefix("- 列表子页", listStyle = "bullet"))
        assertEquals("🗂 Inbox", BlockTreeUtils.stripPageTitlePrefix("🗂 Inbox", listStyle = null))
        assertEquals("1. 示例项", BlockTreeUtils.stripPageTitlePrefix("1. 示例项", listStyle = null))
        assertEquals("- 保留前缀", BlockTreeUtils.stripPageTitlePrefix("- 保留前缀", listStyle = "none"))
    }

    @Test
    fun sanitizeSingleLineTitle_collapsesNewlinesAndWhitespace() {
        assertEquals("新标题 第二行", BlockTreeUtils.sanitizeSingleLineTitle("  新标题\n\r  第二行  "))
        assertEquals("", BlockTreeUtils.sanitizeSingleLineTitle(" \n\t\r "))
    }
}
