package com.ahhhhhchiu.craftcompanion.data.repo

import android.content.Context
import com.ahhhhhchiu.craftcompanion.data.api.ConnectionTestResult
import com.ahhhhhchiu.craftcompanion.data.api.CraftApi
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import com.ahhhhhchiu.craftcompanion.data.local.AppLogoStyle
import com.ahhhhhchiu.craftcompanion.data.local.CachedDocDao
import com.ahhhhhchiu.craftcompanion.data.local.CachedDocEntity
import com.ahhhhhchiu.craftcompanion.data.local.DefaultStartTab
import com.ahhhhhchiu.craftcompanion.data.local.OutboxDao
import com.ahhhhhchiu.craftcompanion.data.local.OutboxItemEntity
import com.ahhhhhchiu.craftcompanion.data.local.OutboxStatus
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import com.ahhhhhchiu.craftcompanion.data.local.ThemeMode
import com.ahhhhhchiu.craftcompanion.data.local.UiPreferences
import com.ahhhhhchiu.craftcompanion.data.sync.OutboxSyncEngine
import com.ahhhhhchiu.craftcompanion.data.sync.OutboxSyncWorker
import com.ahhhhhchiu.craftcompanion.data.sync.SyncOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class CaptureRepository(
    private val appContext: Context,
    private val appScope: CoroutineScope,
    private val api: CraftApi,
    private val outboxDao: OutboxDao,
    private val cachedDocDao: CachedDocDao,
    private val settingsStore: SettingsStore,
    private val syncEngine: OutboxSyncEngine,
    private val json: Json
) {
    val configFlow: Flow<CraftConfig> = settingsStore.configFlow
    val uiPrefsFlow: Flow<UiPreferences> = settingsStore.uiPrefsFlow
    val activeOutboxFlow: Flow<List<OutboxItemEntity>> = outboxDao.observeActive()
    val allOutboxFlow: Flow<List<OutboxItemEntity>> = outboxDao.observeAll()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncingFlow: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun observeCachedBlock(docId: String): Flow<CraftBlock?> =
        cachedDocDao.observeDoc(docId).map { entity ->
            entity?.let {
                runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull()
            }
        }

    suspend fun saveConfig(config: CraftConfig) {
        settingsStore.saveConfig(config)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        settingsStore.setThemeMode(mode)
    }

    suspend fun setLiquidGlassEnabled(enabled: Boolean) {
        settingsStore.setLiquidGlassEnabled(enabled)
    }

    suspend fun setDefaultStartTab(tab: DefaultStartTab) {
        settingsStore.setDefaultStartTab(tab)
    }

    suspend fun setLogoStyle(style: AppLogoStyle) {
        settingsStore.setLogoStyle(style)
    }

    suspend fun testConnection(config: CraftConfig): Result<ConnectionTestResult> = runCatching {
        api.testConnection(config)
    }

    suspend fun enqueueNote(rawText: String, targetPageId: String? = null): Boolean {
        val formatted = CaptureFormatter.formatNote(rawText)
        if (formatted.isBlank()) return false
        return enqueueFormattedMarkdown(formatted, targetPageId)
    }

    suspend fun enqueueShare(
        title: String,
        url: String?,
        note: String,
        targetPageId: String? = null
    ): Boolean {
        val formatted = CaptureFormatter.formatShare(title, url, note)
        if (formatted.isBlank()) return false
        return enqueueFormattedMarkdown(formatted, targetPageId)
    }

    suspend fun enqueueFormattedMarkdown(markdown: String, targetPageId: String? = null): Boolean {
        val trimmed = markdown.trim()
        if (trimmed.isEmpty()) return false

        val config = settingsStore.getConfig().normalized()
        val resolvedPageId = targetPageId?.trim().orEmpty().ifBlank { config.inboxDocId }

        outboxDao.insert(
            OutboxItemEntity(
                targetPageId = resolvedPageId,
                markdown = trimmed,
                createdAt = System.currentTimeMillis(),
                status = OutboxStatus.PENDING
            )
        )

        // 双保险：立即挂起 WorkManager 断网兜底 + 进程内即时尝试同步（小米 HyperOS 在线秒达）
        OutboxSyncWorker.schedule(appContext)
        triggerImmediateSync()
        return true
    }

    fun triggerImmediateSync() {
        appScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            try {
                val outcome = syncEngine.drainPending()
                if (outcome is SyncOutcome.RetryLater) {
                    OutboxSyncWorker.schedule(appContext, replaceExisting = true)
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    suspend fun retryAllFailed() {
        outboxDao.retryAllFailed()
        OutboxSyncWorker.schedule(appContext, replaceExisting = true)
        triggerImmediateSync()
    }

    suspend fun retryItem(id: Long) {
        outboxDao.retryById(id)
        OutboxSyncWorker.schedule(appContext, replaceExisting = true)
        triggerImmediateSync()
    }

    suspend fun deleteOutboxItem(id: Long) {
        outboxDao.deleteById(id)
    }

    suspend fun refreshInbox(): Result<CraftBlock> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.isConfigured) { "请先在设置页配置 Base URL 与默认 Inbox ID" }

        val block = api.fetchBlock(config, config.inboxDocId, maxDepth = 1)
        cachedDocDao.upsert(
            CachedDocEntity(
                docId = config.inboxDocId,
                title = block.markdown.ifBlank { "Inbox" },
                contentJson = json.encodeToString(block),
                isPinned = true,
                lastSyncedAt = System.currentTimeMillis()
            )
        )
        block
    }
}
