package com.ahhhhhchiu.craftcompanion

import android.app.Application
import com.ahhhhhchiu.craftcompanion.data.api.CraftApiClient
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.local.AppDatabase
import com.ahhhhhchiu.craftcompanion.data.local.CachedDocEntity
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import com.ahhhhhchiu.craftcompanion.data.repo.CaptureRepository
import com.ahhhhhchiu.craftcompanion.data.repo.DocumentRepository
import com.ahhhhhchiu.craftcompanion.data.sync.OutboxSyncEngine
import com.ahhhhhchiu.craftcompanion.data.sync.OutboxSyncWorker
import com.ahhhhhchiu.craftcompanion.data.sync.RoomOutboxStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val json = CraftApiClient.defaultJson()
    val apiClient = CraftApiClient(json = json)
    val database = AppDatabase.build(app)
    val settingsStore = SettingsStore(app)
    val syncEngine = OutboxSyncEngine(
        store = RoomOutboxStore(database.outboxDao()),
        api = apiClient,
        configProvider = { settingsStore.getConfig() },
        onBeforeMarkSynced = { pageId, verifiedRemoteBlock ->
            val cfg = settingsStore.getConfig().normalized()
            if (cfg.isConfigured && pageId == cfg.inboxDocId) {
                val block = verifiedRemoteBlock ?: apiClient.fetchBlock(cfg, cfg.inboxDocId, maxDepth = 1)
                database.cachedDocDao().upsert(
                    CachedDocEntity(
                        docId = cfg.inboxDocId,
                        title = block.markdown.ifBlank { "Inbox" },
                        contentJson = json.encodeToString(CraftBlock.serializer(), block),
                        isPinned = true,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            } else if (cfg.baseUrl.isNotBlank()) {
                val existing = database.cachedDocDao().getDoc(pageId)
                if (existing != null) {
                    val block = apiClient.fetchBlock(cfg, pageId, maxDepth = -1)
                    database.cachedDocDao().upsert(
                        existing.copy(
                            title = block.title?.takeIf { it.isNotBlank() }
                                ?: block.markdown.ifBlank { existing.title },
                            contentJson = json.encodeToString(CraftBlock.serializer(), block),
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    )
    val captureRepository = CaptureRepository(
        appContext = app,
        appScope = appScope,
        api = apiClient,
        outboxDao = database.outboxDao(),
        cachedDocDao = database.cachedDocDao(),
        settingsStore = settingsStore,
        syncEngine = syncEngine,
        json = json
    )
    val documentRepository = DocumentRepository(
        appScope = appScope,
        api = apiClient,
        docIndexDao = database.docIndexDao(),
        folderDao = database.folderDao(),
        cachedDocDao = database.cachedDocDao(),
        settingsStore = settingsStore,
        json = json
    )
}

class CraftCompanionApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // 进程启动时恢复异常中断的 SENDING 条目并触发一次队列补发
        container.appScope.launch(Dispatchers.IO) {
            container.syncEngine.recoverStuckItems()
            if (container.database.outboxDao().countPending() > 0) {
                OutboxSyncWorker.schedule(this@CraftCompanionApp)
                container.captureRepository.triggerImmediateSync()
            }
        }
    }
}
