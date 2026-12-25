package com.ahhhhhchiu.craftcompanion.data.sync

import com.ahhhhhchiu.craftcompanion.data.api.CraftApi
import com.ahhhhhchiu.craftcompanion.data.api.CraftApiException
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.local.OutboxDao
import com.ahhhhhchiu.craftcompanion.data.local.OutboxItemEntity
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureFormatter
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface OutboxStore {
    suspend fun resetStuckSending(): Int
    suspend fun getNextPending(): OutboxItemEntity?
    suspend fun markSending(id: Long)
    suspend fun markSynced(id: Long)
    suspend fun markRetryPending(id: Long, retryCount: Int, error: String?)
    suspend fun markFailed(id: Long, retryCount: Int, error: String?)
    suspend fun pruneOldSynced(cutoffMillis: Long): Int
}

class RoomOutboxStore(private val dao: OutboxDao) : OutboxStore {
    override suspend fun resetStuckSending(): Int = dao.resetStuckSending()
    override suspend fun getNextPending(): OutboxItemEntity? = dao.getNextPending()
    override suspend fun markSending(id: Long) = dao.markSending(id)
    override suspend fun markSynced(id: Long) = dao.markSynced(id)
    override suspend fun markRetryPending(id: Long, retryCount: Int, error: String?) =
        dao.markRetryPending(id, retryCount, error)
    override suspend fun markFailed(id: Long, retryCount: Int, error: String?) =
        dao.markFailed(id, retryCount, error)
    override suspend fun pruneOldSynced(cutoffMillis: Long): Int = dao.pruneOldSynced(cutoffMillis)
}

sealed interface SyncOutcome {
    data class Completed(val syncedCount: Int) : SyncOutcome
    data class RetryLater(val syncedCount: Int, val error: String) : SyncOutcome
    data class FailedPermanent(val syncedCount: Int, val error: String) : SyncOutcome
    data object NotConfigured : SyncOutcome
}

class OutboxSyncEngine(
    private val store: OutboxStore,
    private val api: CraftApi,
    private val configProvider: suspend () -> CraftConfig,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val maxAutoRetries: Int = 8,
    private val onBeforeMarkSynced: suspend (pageId: String, verifiedRemoteBlock: CraftBlock?) -> Unit = { _, _ -> }
) {
    private val syncMutex = Mutex()

    suspend fun recoverStuckItems() {
        syncMutex.withLock {
            store.resetStuckSending()
        }
    }

    suspend fun drainPending(): SyncOutcome = syncMutex.withLock {
        val config = configProvider().normalized()
        if (config.baseUrl.isBlank()) {
            return@withLock SyncOutcome.NotConfigured
        }

        var syncedCount = 0
        while (true) {
            val item = store.getNextPending() ?: break
            val targetPageId = item.targetPageId.ifBlank { config.inboxDocId }
            if (targetPageId.isBlank()) {
                store.markFailed(item.id, item.retryCount, "未配置目标文档 ID（Inbox Doc ID）")
                return@withLock SyncOutcome.FailedPermanent(syncedCount, "未配置目标文档 ID")
            }

            store.markSending(item.id)
            try {
                // 重试或进程重启恢复（retryCount > 0）前，先向远端核实该条目是否已在上一轮超时请求中落盘，杜绝重复插入
                if (item.retryCount > 0) {
                    val remoteDoc = api.fetchBlock(
                        config = config,
                        blockId = targetPageId,
                        maxDepth = 1
                    )
                    if (isAlreadyAppendedOnRemote(item.markdown, remoteDoc)) {
                        runCatching { onBeforeMarkSynced(targetPageId, remoteDoc) }
                        store.markSynced(item.id)
                        syncedCount++
                        continue
                    }
                }

                api.appendMarkdown(
                    config = config,
                    pageId = targetPageId,
                    markdown = item.markdown
                )
                // 先静默拉取最新文档落盘缓存，再标记已同步，彻底消灭条目“先消失再闪现”的竞态
                runCatching { onBeforeMarkSynced(targetPageId, null) }
                store.markSynced(item.id)
                syncedCount++
            } catch (e: CraftApiException) {
                val nextRetry = item.retryCount + 1
                if (e.isRetryable && nextRetry < maxAutoRetries) {
                    store.markRetryPending(item.id, nextRetry, e.message)
                    return@withLock SyncOutcome.RetryLater(syncedCount, e.message)
                } else {
                    store.markFailed(item.id, nextRetry, e.message)
                    if (e.httpCode == 401 || e.httpCode == 403) {
                        return@withLock SyncOutcome.FailedPermanent(syncedCount, e.message)
                    }
                }
            } catch (e: Exception) {
                val nextRetry = item.retryCount + 1
                val msg = e.message ?: e.javaClass.simpleName
                if (nextRetry < maxAutoRetries) {
                    store.markRetryPending(item.id, nextRetry, msg)
                    return@withLock SyncOutcome.RetryLater(syncedCount, msg)
                } else {
                    store.markFailed(item.id, nextRetry, msg)
                }
            }
        }

        val cutoff = nowMillis() - SYNCED_RETENTION_MILLIS
        store.pruneOldSynced(cutoff)
        SyncOutcome.Completed(syncedCount)
    }

    companion object {
        private const val SYNCED_RETENTION_MILLIS = 24L * 60L * 60L * 1000L
        private const val VERIFY_TAIL_WINDOW = 20
        private const val MIN_NORMALIZED_BODY_LENGTH = 4

        internal fun isAlreadyAppendedOnRemote(
            itemMarkdown: String,
            remoteDoc: CraftBlock
        ): Boolean {
            val expectedFull = itemMarkdown.trim()
            if (expectedFull.isEmpty()) return false

            val tailBlocks = remoteDoc.content.takeLast(VERIFY_TAIL_WINDOW)
            if (tailBlocks.isEmpty()) return false

            val expectedFirstLine = expectedFull.lineSequence().first().trim()
            val expectedParsed = CaptureFormatter.parseEntry(expectedFirstLine)

            return tailBlocks.any { block ->
                val remoteFull = block.markdown.trim()
                if (remoteFull.isEmpty()) return@any false
                if (remoteFull == expectedFull) return@any true

                if (expectedParsed.body.length >= MIN_NORMALIZED_BODY_LENGTH) {
                    val remoteFirstLine = remoteFull.lineSequence().first().trim()
                    val remoteParsed = CaptureFormatter.parseEntry(remoteFirstLine)
                    val dateMatches = expectedParsed.dateBadge == null ||
                        remoteParsed.dateBadge == null ||
                        remoteParsed.dateBadge == expectedParsed.dateBadge
                    if (dateMatches && remoteParsed.body == expectedParsed.body) {
                        return@any true
                    }
                }
                false
            }
        }
    }
}
