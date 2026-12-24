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
}
