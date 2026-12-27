package com.ahhhhhchiu.craftcompanion.data.api

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CraftApiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: CraftApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = CraftApiClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun testConnection_checksConnectionAndInboxRoot() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"space":{"id":"sp-1","name":"Personal Space"}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"id":"inbox-1","type":"page","markdown":"🗂 Inbox","content":[]}""")
        )

        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )
        val result = client.testConnection(cfg)

        assertEquals(200, result.httpCode)
        assertEquals("Personal Space", result.spaceName)
        assertEquals("🗂 Inbox", result.inboxTitle)

        val req1 = server.takeRequest()
        assertEquals("/links/demo/api/v1/connection", req1.path)
        assertEquals("Bearer pdk_demo", req1.getHeader("Authorization"))

        val req2 = server.takeRequest()
        assertEquals("/links/demo/api/v1/blocks?id=inbox-1&maxDepth=0", req2.path)
    }

    @Test
    fun appendMarkdown_sendsExpectedJsonPayload() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"items":[{"id":"blk-1","type":"text","markdown":"- [2026-12-24] hello"}]}""")
        )

        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )
        val resp = client.appendMarkdown(cfg, "inbox-1", "- [2026-12-24] hello")

        assertEquals(1, resp.items.size)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/links/demo/api/v1/blocks", req.path)
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"markdown\":\"- [2026-12-24] hello\""))
        assertTrue(body.contains("\"position\":\"end\""))
        assertTrue(body.contains("\"pageId\":\"inbox-1\""))
    }

    @Test
    fun appendMarkdown_401IsNotRetryable_503IsRetryable() = runTest {
        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "bad",
            inboxDocId = "inbox-1"
        )

        server.enqueue(MockResponse().setResponseCode(401).setBody("Unauthorized"))
        try {
            client.appendMarkdown(cfg, "inbox-1", "test")
            error("Expected exception")
        } catch (e: CraftApiException) {
            assertEquals(401, e.httpCode)
            assertFalse(e.isRetryable)
        }

        server.enqueue(MockResponse().setResponseCode(503).setBody("Unavailable"))
        try {
            client.appendMarkdown(cfg, "inbox-1", "test")
            error("Expected exception")
        } catch (e: CraftApiException) {
            assertEquals(503, e.httpCode)
            assertTrue(e.isRetryable)
        }
    }

    @Test
    fun listDocuments_listFolders_searchDocuments_hitExpectedPaths() = runTest {
        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"items":[{"id":"d1","title":"Demo Doc","lastModifiedAt":"2026-12-24T10:00:00Z"}]}""")
        )
        val docs = client.listDocuments(cfg, folderId = "f1")
        assertEquals(1, docs.size)
        assertEquals("d1", docs[0].id)
        val docsReq = server.takeRequest()
        assertEquals("GET", docsReq.method)
        assertEquals("/links/demo/api/v1/documents?fetchMetadata=true&folderId=f1", docsReq.path)

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"items":[{"id":"f1","name":"Work","documentCount":3,"folders":[]}]}""")
        )
        val folders = client.listFolders(cfg)
        assertEquals(1, folders.size)
        assertEquals("Work", folders[0].name)
        assertEquals("/links/demo/api/v1/folders", server.takeRequest().path)

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"items":[{"documentId":"d1","blockIds":["b1"],"markdown":"hello **world**"}]}""")
        )
        val hits = client.searchDocuments(cfg, "world")
        assertEquals(1, hits.size)
        assertEquals("d1", hits[0].documentId)
        assertEquals("/links/demo/api/v1/documents/search?include=world&fetchMetadata=true", server.takeRequest().path)
    }

    @Test
    fun updateBlock_omitsNullFieldsAndPreservesStyle() = runTest {
        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"items":[{"id":"b1","type":"text","markdown":"updated"}]}""")
        )

        client.updateBlock(
            cfg,
            BlockUpdatePayload(
                id = "b1",
                markdown = "updated",
                textStyle = "h2",
                listStyle = null,
                indentationLevel = null
            )
        )
        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("/links/demo/api/v1/blocks", req.path)
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"id\":\"b1\""))
        assertTrue(body.contains("\"markdown\":\"updated\""))
        assertTrue(body.contains("\"textStyle\":\"h2\""))
        assertFalse(body.contains("listStyle"))
        assertFalse(body.contains("indentationLevel"))
        assertFalse(body.contains("null"))
    }

    @Test
    fun insertAfterSibling_and_deleteBlocks_sendExpectedRequests() = runTest {
        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"items":[{"id":"b2","type":"text","markdown":"new line"}]}""")
        )
        client.insertAfterSibling(cfg, "b1", "new line")
        val insertReq = server.takeRequest()
        assertEquals("POST", insertReq.method)
        val insertBody = insertReq.body.readUtf8()
        assertTrue(insertBody.contains("\"position\":\"after\""))
        assertTrue(insertBody.contains("\"siblingId\":\"b1\""))
        assertTrue(insertBody.contains("\"markdown\":\"new line\""))

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"items":[{"id":"b2"}]}""")
        )
        client.deleteBlocks(cfg, listOf("b2"))
        val delReq = server.takeRequest()
        assertEquals("DELETE", delReq.method)
        assertEquals("/links/demo/api/v1/blocks", delReq.path)
        assertTrue(delReq.body.readUtf8().contains("\"blockIds\":[\"b2\"]"))
    }

    @Test
    fun searchWithinBlock_parsesPageBlockPath() = runTest {
        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "items": [
                    {
                      "blockId": "inner-1",
                      "markdown": "核心定义正文",
                      "pageBlockPath": [
                        {"id": "doc-root", "content": "主文档"},
                        {"id": "cell-sub-1", "content": "1. 示例项"}
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val matches = client.searchWithinBlock(cfg, "doc-root", pattern = ".")
        assertEquals(1, matches.size)
        assertEquals(2, matches[0].pageBlockPath.size)
        assertEquals("cell-sub-1", matches[0].pageBlockPath[1].id)
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/links/demo/api/v1/blocks/search?blockId=doc-root&pattern=.", req.path)
    }

    @Test
    fun updateBlock_documentTitleOnlySerializesIdAndMarkdown() = runTest {
        val cfg = CraftConfig(
            baseUrl = server.url("/links/demo/api/v1").toString(),
            token = "pdk_demo",
            inboxDocId = "inbox-1"
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"items":[{"id":"doc-1","type":"page","markdown":"🚀 新标题"}]}""")
        )

        client.updateBlock(
            cfg,
            BlockUpdatePayload(
                id = "doc-1",
                markdown = "🚀 新标题"
            )
        )
        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("/links/demo/api/v1/blocks", req.path)
        assertEquals("""{"blocks":[{"id":"doc-1","markdown":"🚀 新标题"}]}""", req.body.readUtf8())
    }
}
