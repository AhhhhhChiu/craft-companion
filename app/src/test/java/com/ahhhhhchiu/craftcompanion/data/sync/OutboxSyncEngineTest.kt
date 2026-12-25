package com.ahhhhhchiu.craftcompanion.data.sync

import com.ahhhhhchiu.craftcompanion.data.api.ConnectionTestResult
import com.ahhhhhchiu.craftcompanion.data.api.CraftApi
import com.ahhhhhchiu.craftcompanion.data.api.CraftApiException
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.api.InsertBlocksResponse
import com.ahhhhhchiu.craftcompanion.data.local.OutboxItemEntity
import com.ahhhhhchiu.craftcompanion.data.local.OutboxStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutboxSyncEngineTest {

    private class FakeOutboxStore(initial: List<OutboxItemEntity>) : OutboxStore {
        val items = initial.toMutableList()

        override suspend fun resetStuckSending(): Int {
            var count = 0
            items.replaceAll {
                if (it.status == OutboxStatus.SENDING) {
                    count++
                    it.copy(status = OutboxStatus.PENDING, retryCount = it.retryCount + 1)
                } else it
            }
            return count
        }

        override suspend fun getNextPending(): OutboxItemEntity? =
            items.filter { it.status == OutboxStatus.PENDING }.minByOrNull { it.id }

        override suspend fun markSending(id: Long) = update(id) { it.copy(status = OutboxStatus.SENDING) }
        override suspend fun markSynced(id: Long) = update(id) { it.copy(status = OutboxStatus.SYNCED, lastError = null) }
        override suspend fun markRetryPending(id: Long, retryCount: Int, error: String?) =
            update(id) { it.copy(status = OutboxStatus.PENDING, retryCount = retryCount, lastError = error) }

        override suspend fun markFailed(id: Long, retryCount: Int, error: String?) =
            update(id) { it.copy(status = OutboxStatus.FAILED, retryCount = retryCount, lastError = error) }

        override suspend fun pruneOldSynced(cutoffMillis: Long): Int {
            val before = items.size
            items.removeAll { it.status == OutboxStatus.SYNCED && it.createdAt < cutoffMillis }
            return before - items.size
        }

        private fun update(id: Long, transform: (OutboxItemEntity) -> OutboxItemEntity) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) items[idx] = transform(items[idx])
        }
    }

    private class FakeCraftApi(
        val remoteContent: MutableList<CraftBlock> = mutableListOf(),
        private val onAppend: suspend (pageId: String, markdown: String) -> Unit
    ) : CraftApi {
        val sent = mutableListOf<Pair<String, String>>()

        override suspend fun testConnection(config: CraftConfig): ConnectionTestResult =
            ConnectionTestResult(200, "Space", "Inbox")

        override suspend fun fetchBlock(config: CraftConfig, blockId: String, maxDepth: Int): CraftBlock =
            CraftBlock(id = blockId, markdown = "Inbox", content = remoteContent.toList())

        override suspend fun appendMarkdown(
            config: CraftConfig,
            pageId: String,
            markdown: String
        ): InsertBlocksResponse {
            onAppend(pageId, markdown)
            sent += pageId to markdown
            return InsertBlocksResponse(items = listOf(CraftBlock(id = "ok", markdown = markdown)))
        }
    }

    private val validConfig = CraftConfig(
        baseUrl = "https://connect.craft.do/links/demo/api/v1",
        token = "pdk_demo",
        inboxDocId = "inbox-1"
    )

    @Test
    fun drainPending_sendsInStrictFifoOrderAndPreventsConcurrentDuplicates() = runTest {
        val store = FakeOutboxStore(
            listOf(
                OutboxItemEntity(id = 1, targetPageId = "inbox-1", markdown = "- [2026-12-24] first", createdAt = 1000L),
                OutboxItemEntity(id = 2, targetPageId = "inbox-1", markdown = "- [2026-12-24] second", createdAt = 2000L)
            )
        )
        val api = FakeCraftApi { _, _ -> delay(20) }
        val engine = OutboxSyncEngine(store, api, { validConfig }, nowMillis = { 5000L })

        val outcomes = listOf(
            async { engine.drainPending() },
            async { engine.drainPending() },
            async { engine.drainPending() }
        ).awaitAll()

        assertEquals(
            listOf("inbox-1" to "- [2026-12-24] first", "inbox-1" to "- [2026-12-24] second"),
            api.sent
        )
        assertTrue(store.items.all { it.status == OutboxStatus.SYNCED })
        assertEquals(2, outcomes.filterIsInstance<SyncOutcome.Completed>().sumOf { it.syncedCount })
    }

    @Test
    fun drainPending_retryableErrorStopsFifoAndPreservesOrder() = runTest {
        val store = FakeOutboxStore(
            listOf(
                OutboxItemEntity(id = 1, targetPageId = "inbox-1", markdown = "msg-1", createdAt = 1000L),
                OutboxItemEntity(id = 2, targetPageId = "inbox-1", markdown = "msg-2", createdAt = 2000L)
            )
        )
        var failFirst = true
        val api = FakeCraftApi { _, _ ->
            if (failFirst) {
                failFirst = false
                throw CraftApiException(null, "network down", isRetryable = true)
            }
        }
        val engine = OutboxSyncEngine(store, api, { validConfig }, nowMillis = { 5000L })

        val firstOutcome = engine.drainPending()
        assertTrue(firstOutcome is SyncOutcome.RetryLater)
        assertEquals(0, api.sent.size)
        assertEquals(OutboxStatus.PENDING, store.items[0].status)
        assertEquals(1, store.items[0].retryCount)

        val secondOutcome = engine.drainPending()
        assertEquals(SyncOutcome.Completed(2), secondOutcome)
        assertEquals(listOf("inbox-1" to "msg-1", "inbox-1" to "msg-2"), api.sent)
    }

    @Test
    fun drainPending_401MarksPermanentFailureAndStops() = runTest {
        val store = FakeOutboxStore(
            listOf(
                OutboxItemEntity(id = 1, targetPageId = "inbox-1", markdown = "msg-1", createdAt = 1000L),
                OutboxItemEntity(id = 2, targetPageId = "inbox-1", markdown = "msg-2", createdAt = 2000L)
            )
        )
        val api = FakeCraftApi { _, _ ->
            throw CraftApiException(401, "Unauthorized", isRetryable = false)
        }
        val engine = OutboxSyncEngine(store, api, { validConfig }, nowMillis = { 5000L })

        val outcome = engine.drainPending()
        assertTrue(outcome is SyncOutcome.FailedPermanent)
        assertEquals(OutboxStatus.FAILED, store.items[0].status)
        assertEquals(OutboxStatus.PENDING, store.items[1].status)
    }

    @Test
    fun drainPending_whenPreviousAttemptTimedOutAfterServerWrite_verifiesAndSkipsDuplicatePost() = runTest {
        val note = "- [2026-12-25] 极氪手机钥匙经常罚站"
        val store = FakeOutboxStore(
            listOf(
                OutboxItemEntity(id = 1, targetPageId = "inbox-1", markdown = note, createdAt = 1000L)
            )
        )
        val remoteBlocks = mutableListOf<CraftBlock>()
        var postCalls = 0
        val api = FakeCraftApi(remoteContent = remoteBlocks) { _, markdown ->
            postCalls++
            // 模拟服务端其实已落盘，但回包途中因 VPN/网络抖动抛出超时异常
            if (postCalls == 1) {
                remoteBlocks += CraftBlock(id = "remote-1", markdown = markdown)
                throw CraftApiException(null, "timeout after write", isRetryable = true)
            }
        }
        var cachedVerifiedBlock: CraftBlock? = null
        val engine = OutboxSyncEngine(
            store = store,
            api = api,
            configProvider = { validConfig },
            nowMillis = { 5000L },
            onBeforeMarkSynced = { _, verified -> cachedVerifiedBlock = verified }
        )

        val firstOutcome = engine.drainPending()
        assertTrue(firstOutcome is SyncOutcome.RetryLater)
        assertEquals(1, postCalls)
        assertEquals(1, store.items[0].retryCount)

        // 第二次重试前会核实远端已存在该条目，直接跳过二次 POST 并标记 SYNCED
        val secondOutcome = engine.drainPending()
        assertEquals(SyncOutcome.Completed(1), secondOutcome)
        assertEquals(1, postCalls)
        assertEquals(OutboxStatus.SYNCED, store.items[0].status)
        assertEquals(1, cachedVerifiedBlock?.content?.size)
    }

    @Test
    fun recoverStuckItems_marksRetryCountAndPreventsDuplicatePostWhenAlreadyOnRemote() = runTest {
        val note = "- [2026-12-25] 进程中断恢复防重核实"
        val store = FakeOutboxStore(
            listOf(
                OutboxItemEntity(
                    id = 1,
                    targetPageId = "inbox-1",
                    markdown = note,
                    createdAt = 1000L,
                    status = OutboxStatus.SENDING,
                    retryCount = 0
                )
            )
        )
        val remoteBlocks = mutableListOf(CraftBlock(id = "remote-1", markdown = note))
        var postCalls = 0
        val api = FakeCraftApi(remoteContent = remoteBlocks) { _, _ -> postCalls++ }
        val engine = OutboxSyncEngine(store, api, { validConfig }, nowMillis = { 5000L })

        engine.recoverStuckItems()
        assertEquals(OutboxStatus.PENDING, store.items[0].status)
        assertEquals(1, store.items[0].retryCount)

        val outcome = engine.drainPending()
        assertEquals(SyncOutcome.Completed(1), outcome)
        assertEquals(0, postCalls)
        assertEquals(OutboxStatus.SYNCED, store.items[0].status)
    }
}
