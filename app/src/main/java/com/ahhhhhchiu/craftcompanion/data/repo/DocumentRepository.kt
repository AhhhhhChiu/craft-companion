package com.ahhhhhchiu.craftcompanion.data.repo

import androidx.compose.runtime.Immutable
import com.ahhhhhchiu.craftcompanion.data.api.BlockUpdatePayload
import com.ahhhhhchiu.craftcompanion.data.api.CraftApi
import com.ahhhhhchiu.craftcompanion.data.api.CraftBlock
import com.ahhhhhchiu.craftcompanion.data.api.CraftDocumentSummary
import com.ahhhhhchiu.craftcompanion.data.api.CraftSearchHit
import com.ahhhhhchiu.craftcompanion.data.api.CraftTaskInfo
import com.ahhhhhchiu.craftcompanion.data.local.CachedDocDao
import com.ahhhhhchiu.craftcompanion.data.local.CachedDocEntity
import com.ahhhhhchiu.craftcompanion.data.local.CachedFolderEntity
import com.ahhhhhchiu.craftcompanion.data.local.DocIndexDao
import com.ahhhhhchiu.craftcompanion.data.local.DocIndexEntity
import com.ahhhhhchiu.craftcompanion.data.local.FolderDao
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class DocCardItem(
    val docId: String,
    val title: String,
    val folderId: String?,
    val isPinned: Boolean,
    val isCached: Boolean,
    val timeLabel: String,
    val snippets: List<PreviewSnippetLine>?
)

class DocumentRepository(
    private val appScope: CoroutineScope,
    private val api: CraftApi,
    private val docIndexDao: DocIndexDao,
    private val folderDao: FolderDao,
    private val cachedDocDao: CachedDocDao,
    private val settingsStore: SettingsStore,
    private val json: Json
) {
    val docsFlow: Flow<List<DocIndexEntity>> = docIndexDao.observeAll()
    val foldersFlow: Flow<List<CachedFolderEntity>> = folderDao.observeAll()
    val cachedDocIdsFlow: Flow<Set<String>> = cachedDocDao.observeCachedDocIds().map { it.toSet() }

    // 后台线程完成 JSON 解码与相对时间格式化，确保主线程 120Hz 滚动零解析、全 @Immutable 可跳过重组
    val docCardsFlow: Flow<List<DocCardItem>> = combine(
        docsFlow,
        cachedDocIdsFlow
    ) { docs, cachedIds ->
        val now = System.currentTimeMillis()
        docs.map { entity ->
            val parsedSnippets = entity.previewJson?.let { raw ->
                runCatching { json.decodeFromString<List<PreviewSnippetLine>>(raw) }.getOrNull()
            }
            DocCardItem(
                docId = entity.docId,
                title = entity.title,
                folderId = entity.folderId,
                isPinned = entity.isPinned,
                isCached = entity.docId in cachedIds,
                timeLabel = BlockTreeUtils.formatRelativeTime(entity.lastModifiedAt, now),
                snippets = parsedSnippets
            )
        }
    }.flowOn(Dispatchers.Default)

    private val previewSemaphore = Semaphore(3)
    private val inFlightPreviews = Collections.synchronizedSet(mutableSetOf<String>())
    private val pendingPreviewWrites = ConcurrentHashMap<String, String>()
    @Volatile
    private var flushPreviewJob: Job? = null

    fun observeDocument(docId: String): Flow<CraftBlock?> =
        cachedDocDao.observeDoc(docId).map { entity ->
            entity?.let {
                runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull()
            }
        }

    suspend fun refreshLibrary(): Result<Unit> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val folders = api.listFolders(config)
            .filter { f -> f.id !in VIRTUAL_FOLDER_IDS && f.name.isNotBlank() }
        folderDao.replaceAll(
            folders.mapIndexed { index, folder ->
                val allIds = BlockTreeUtils.collectFolderIds(folder)
                CachedFolderEntity(
                    folderId = folder.id,
                    name = folder.name,
                    documentCount = BlockTreeUtils.collectFolderDocCount(folder),
                    sortOrder = index,
                    descendantIdsCsv = allIds.joinToString(",")
                )
            }
        )

        val (allRemoteDocs, trashDocs) = coroutineScope {
            val allDeferred = async(Dispatchers.IO) { api.listDocuments(config) }
            val trashDeferred = async(Dispatchers.IO) {
                runCatching { api.listDocuments(config, location = "trash") }.getOrDefault(emptyList())
            }
            allDeferred.await() to trashDeferred.await()
        }
        val trashIds = trashDocs.mapTo(HashSet()) { it.id }
        val remoteDocs = allRemoteDocs.filter { it.id !in trashIds }
        val existingMap = docIndexDao.getAllSnapshot().associateBy { it.docId }
        val now = System.currentTimeMillis()
        val entities = remoteDocs
            .filter { it.id.isNotBlank() }
            .map { doc ->
                val prev = existingMap[doc.id]
                DocIndexEntity(
                    docId = doc.id,
                    title = doc.title.ifBlank { "无标题文档" },
                    folderId = prev?.folderId,
                    lastModifiedAt = doc.lastModifiedAt ?: prev?.lastModifiedAt,
                    isPinned = prev?.isPinned ?: false,
                    updatedAtMs = now,
                    previewJson = prev?.previewJson
                )
            }

        if (entities.isNotEmpty()) {
            docIndexDao.upsertAll(entities)
            docIndexDao.deleteNotIn(entities.map { it.docId })
        }
    }

    suspend fun refreshFolderDocs(folderId: String): Result<List<String>> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val folderEntity = folderDao.getById(folderId)
        val targetFolderIds = folderEntity?.descendantIdsCsv
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(folderId)

        val fetchedLists = coroutineScope {
            targetFolderIds.map { subId ->
                async(Dispatchers.IO) {
                    runCatching { api.listDocuments(config, folderId = subId) }.getOrNull()
                }
            }.awaitAll()
        }

        if (fetchedLists.all { it == null }) {
            error("分类文档拉取失败，请检查网络或重试")
        }

        val uniqueDocs = LinkedHashMap<String, CraftDocumentSummary>()
        fetchedLists.forEach { list ->
            list.orEmpty().forEach { doc ->
                if (doc.id.isNotBlank()) {
                    uniqueDocs.putIfAbsent(doc.id, doc)
                }
            }
        }

        val docIds = uniqueDocs.keys.toList()
        if (docIds.isNotEmpty()) {
            val existingMap = docIndexDao.getAllSnapshot().associateBy { it.docId }
            val now = System.currentTimeMillis()
            val merged = uniqueDocs.values.map { doc ->
                val prev = existingMap[doc.id]
                DocIndexEntity(
                    docId = doc.id,
                    title = doc.title.ifBlank { prev?.title ?: "无标题文档" },
                    folderId = folderId,
                    lastModifiedAt = doc.lastModifiedAt ?: prev?.lastModifiedAt,
                    isPinned = prev?.isPinned ?: false,
                    updatedAtMs = now,
                    previewJson = prev?.previewJson
                )
            }
            docIndexDao.upsertAll(merged)
            docIndexDao.updateFolderIds(docIds, folderId)
        }
        docIds
    }

    /**
     * 按可见窗口限流懒加载微缩预览，并通过 260ms 批量事务防抖落盘，消除列表连续重组掉帧。
     */
    fun ensurePreviewsLoaded(docIds: List<String>) {
        docIds.distinct().forEach { docId ->
            if (docId.isBlank()) return@forEach
            if (!inFlightPreviews.add(docId)) return@forEach

            appScope.launch(Dispatchers.IO) {
                try {
                    val indexRow = docIndexDao.getById(docId)
                    if (indexRow == null || indexRow.previewJson != null) return@launch

                    val cached = cachedDocDao.getDoc(docId)
                    if (cached != null) {
                        val cachedRoot = runCatching {
                            json.decodeFromString<CraftBlock>(cached.contentJson)
                        }.getOrNull()
                        if (cachedRoot != null) {
                            val snippets = BlockTreeUtils.extractPreviewSnippets(cachedRoot, maxItems = 8)
                            stagePreviewWrite(docId, json.encodeToString(snippets))
                            return@launch
                        }
                    }

                    previewSemaphore.withPermit {
                        val config = settingsStore.getConfig().normalized()
                        if (config.baseUrl.isBlank()) return@withPermit
                        val root = runCatching {
                            api.fetchBlock(config, docId, maxDepth = 1)
                        }.getOrNull() ?: return@withPermit
                        val snippets = BlockTreeUtils.extractPreviewSnippets(root, maxItems = 8)
                        stagePreviewWrite(docId, json.encodeToString(snippets))
                    }
                } finally {
                    inFlightPreviews.remove(docId)
                }
            }
        }
    }

    private fun stagePreviewWrite(docId: String, previewJson: String) {
        pendingPreviewWrites[docId] = previewJson
        flushPreviewJob?.cancel()
        flushPreviewJob = appScope.launch(Dispatchers.IO) {
            delay(260)
            val snapshot = HashMap<String, String>()
            val iterator = pendingPreviewWrites.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                snapshot[entry.key] = entry.value
                iterator.remove()
            }
            if (snapshot.isNotEmpty()) {
                docIndexDao.updatePreviewsBatch(snapshot)
            }
        }
    }

    suspend fun searchRemote(query: String): Result<List<CraftSearchHit>> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }
        api.searchDocuments(config, query)
    }

    suspend fun discoverTableSubPages(docId: String): Map<String, DiscoveredSubPage> = runCatching {
        val config = settingsStore.getConfig().normalized()
        if (config.baseUrl.isBlank()) return@runCatching emptyMap()
        val matches = api.searchWithinBlock(config, docId, pattern = ".")
        BlockTreeUtils.extractTableSubPages(docId, matches)
    }.getOrDefault(emptyMap())

    suspend fun togglePin(docId: String) {
        val current = docIndexDao.getById(docId)
        val newPinned = !(current?.isPinned ?: false)
        if (current != null) {
            docIndexDao.updatePinned(docId, newPinned)
        } else {
            val cached = cachedDocDao.getDoc(docId)
            docIndexDao.upsertAll(
                listOf(
                    DocIndexEntity(
                        docId = docId,
                        title = cached?.title ?: "无标题文档",
                        isPinned = newPinned,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            )
        }
        if (newPinned) {
            appScope.launch(Dispatchers.IO) {
                runCatching { refreshDocument(docId) }
            }
        }
    }

    suspend fun setPinnedBatch(docIds: List<String>, pinned: Boolean) {
        val cleanIds = docIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return
        docIndexDao.updatePinnedBatch(cleanIds, pinned)
        if (pinned) {
            appScope.launch(Dispatchers.IO) {
                cleanIds.forEach { docId ->
                    runCatching { refreshDocument(docId) }
                }
            }
        }
    }

    suspend fun deleteDocuments(docIds: List<String>): Result<Unit> = runCatching {
        val cleanIds = docIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return@runCatching
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        api.deleteDocuments(config, cleanIds)
        docIndexDao.deleteByIds(cleanIds)
        cachedDocDao.deleteByIds(cleanIds)
    }

    suspend fun refreshDocument(docId: String): Result<CraftBlock> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val block = api.fetchBlock(config, docId, maxDepth = -1)
        val existingDoc = cachedDocDao.getDoc(docId)
        cachedDocDao.upsert(
            CachedDocEntity(
                docId = docId,
                title = (block.title?.takeIf { it.isNotBlank() } ?: block.markdown.ifBlank { existingDoc?.title ?: "无标题文档" }),
                contentJson = json.encodeToString(block),
                isPinned = existingDoc?.isPinned ?: false,
                lastSyncedAt = System.currentTimeMillis()
            )
        )
        val snippets = BlockTreeUtils.extractPreviewSnippets(block, maxItems = 8)
        docIndexDao.updatePreview(docId, json.encodeToString(snippets))
        block
    }

    suspend fun updateDocumentTitle(
        docId: String,
        newTitle: String,
        parentDocId: String? = null
    ): Result<String> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val sanitized = BlockTreeUtils.sanitizeSingleLineTitle(newTitle)
        require(sanitized.isNotEmpty()) { "标题不能为空" }

        val oldEntity = cachedDocDao.getDoc(docId)
        val oldRoot = oldEntity?.let {
            runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull()
        }
        val oldIndex = docIndexDao.getById(docId)

        val validParentId = parentDocId?.takeIf { it.isNotBlank() && it != docId }
        val oldParentEntity = validParentId?.let { cachedDocDao.getDoc(it) }
        val oldParentRoot = oldParentEntity?.let {
            runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull()
        }
        val oldParentIndex = validParentId?.let { docIndexDao.getById(it) }

        val now = System.currentTimeMillis()

        if (oldEntity != null && oldRoot != null) {
            val optimisticRoot = oldRoot.copy(
                title = if (oldRoot.title != null) sanitized else null,
                markdown = sanitized
            )
            cachedDocDao.upsert(
                oldEntity.copy(
                    title = sanitized,
                    contentJson = json.encodeToString(optimisticRoot),
                    lastSyncedAt = now
                )
            )
        }
        if (oldIndex != null) {
            docIndexDao.updateTitle(docId, sanitized, now)
        }
        if (validParentId != null && oldParentEntity != null && oldParentRoot != null) {
            val optimisticParentRoot = BlockTreeUtils.updateBlockInTree(oldParentRoot, docId) { node ->
                node.copy(
                    title = if (node.title != null) sanitized else null,
                    markdown = sanitized
                )
            }
            cachedDocDao.upsert(
                oldParentEntity.copy(
                    contentJson = json.encodeToString(optimisticParentRoot),
                    lastSyncedAt = now
                )
            )
            docIndexDao.updatePreview(
                validParentId,
                json.encodeToString(BlockTreeUtils.extractPreviewSnippets(optimisticParentRoot, maxItems = 8))
            )
        }

        try {
            api.updateBlock(
                config,
                BlockUpdatePayload(
                    id = docId,
                    markdown = sanitized
                )
            )
            if (oldEntity == null) {
                runCatching { refreshDocument(docId) }
            }
        } catch (e: Throwable) {
            if (oldEntity != null) {
                cachedDocDao.upsert(oldEntity)
            }
            if (oldIndex != null) {
                docIndexDao.updateTitle(docId, oldIndex.title, oldIndex.updatedAtMs)
            }
            if (validParentId != null && oldParentEntity != null) {
                cachedDocDao.upsert(oldParentEntity)
                val oldPreview = oldParentIndex?.previewJson
                if (oldPreview != null) {
                    docIndexDao.updatePreview(validParentId, oldPreview)
                }
            }
            throw e
        }

        sanitized
    }

    suspend fun updateBlockText(
        docId: String,
        block: CraftBlock,
        newMarkdown: String
    ): Result<Unit> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val oldEntity = cachedDocDao.getDoc(docId)
        val oldRoot = oldEntity?.let { runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull() }

        val isCallout = block.decorations.contains("callout")
        val finalMarkdown = if (isCallout && !newMarkdown.trimStart().startsWith("<callout>")) {
            "<callout>${newMarkdown.trim()}</callout>"
        } else {
            newMarkdown
        }

        if (oldEntity != null && oldRoot != null) {
            val optimisticRoot = BlockTreeUtils.updateBlockInTree(oldRoot, block.id) {
                it.copy(markdown = finalMarkdown)
            }
            cachedDocDao.upsert(
                oldEntity.copy(
                    contentJson = json.encodeToString(optimisticRoot),
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            docIndexDao.updatePreview(
                docId,
                json.encodeToString(BlockTreeUtils.extractPreviewSnippets(optimisticRoot, maxItems = 8))
            )
        }

        val payload = BlockUpdatePayload(
            id = block.id,
            markdown = finalMarkdown,
            textStyle = block.textStyle,
            listStyle = block.listStyle,
            indentationLevel = block.indentationLevel.takeIf { it > 0 },
            decorations = block.decorations.takeIf { it.isNotEmpty() },
            taskInfo = if (block.listStyle == "task") (block.taskInfo ?: CraftTaskInfo("todo")) else null
        )

        try {
            api.updateBlock(config, payload)
        } catch (e: Throwable) {
            if (oldEntity != null) {
                cachedDocDao.upsert(oldEntity)
            }
            throw e
        }
    }

    suspend fun toggleTaskBlock(docId: String, block: CraftBlock): Result<Unit> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val oldEntity = cachedDocDao.getDoc(docId)
        val oldRoot = oldEntity?.let { runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull() }

        val currentState = block.taskInfo?.state ?: "todo"
        val nextState = if (currentState == "done") "todo" else "done"
        val nextTaskInfo = CraftTaskInfo(state = nextState)

        if (oldEntity != null && oldRoot != null) {
            val optimisticRoot = BlockTreeUtils.updateBlockInTree(oldRoot, block.id) {
                it.copy(taskInfo = nextTaskInfo)
            }
            cachedDocDao.upsert(
                oldEntity.copy(
                    contentJson = json.encodeToString(optimisticRoot),
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
        }

        val payload = BlockUpdatePayload(
            id = block.id,
            listStyle = "task",
            taskInfo = nextTaskInfo
        )
        try {
            api.updateBlock(config, payload)
        } catch (e: Throwable) {
            if (oldEntity != null) {
                cachedDocDao.upsert(oldEntity)
            }
            throw e
        }
    }

    suspend fun insertBlockAfter(
        docId: String,
        siblingId: String,
        markdown: String
    ): Result<Unit> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }
        val trimmed = markdown.trim()
        require(trimmed.isNotEmpty()) { "内容不能为空" }

        api.insertAfterSibling(config, siblingId, trimmed)
        refreshDocument(docId).getOrThrow()
    }

    suspend fun deleteBlock(docId: String, blockId: String): Result<Unit> = runCatching {
        val config = settingsStore.getConfig().normalized()
        require(config.baseUrl.isNotBlank()) { "请先在设置页配置 Craft 连接" }

        val oldEntity = cachedDocDao.getDoc(docId)
        val oldRoot = oldEntity?.let { runCatching { json.decodeFromString<CraftBlock>(it.contentJson) }.getOrNull() }

        if (oldEntity != null && oldRoot != null) {
            val optimisticRoot = BlockTreeUtils.removeBlockFromTree(oldRoot, blockId)
            cachedDocDao.upsert(
                oldEntity.copy(
                    contentJson = json.encodeToString(optimisticRoot),
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            docIndexDao.updatePreview(
                docId,
                json.encodeToString(BlockTreeUtils.extractPreviewSnippets(optimisticRoot, maxItems = 8))
            )
        }

        try {
            api.deleteBlocks(config, listOf(blockId))
        } catch (e: Throwable) {
            if (oldEntity != null) {
                cachedDocDao.upsert(oldEntity)
            }
            throw e
        }
    }

    companion object {
        private val VIRTUAL_FOLDER_IDS = setOf("unsorted", "trash", "templates", "daily_notes")
    }
}
