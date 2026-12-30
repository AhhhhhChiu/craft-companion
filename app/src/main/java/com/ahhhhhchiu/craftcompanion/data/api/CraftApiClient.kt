package com.ahhhhhchiu.craftcompanion.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

interface CraftApi {
    suspend fun testConnection(config: CraftConfig): ConnectionTestResult
    suspend fun fetchBlock(config: CraftConfig, blockId: String, maxDepth: Int = 1): CraftBlock
    suspend fun appendMarkdown(config: CraftConfig, pageId: String, markdown: String): InsertBlocksResponse

    suspend fun listDocuments(
        config: CraftConfig,
        folderId: String? = null,
        location: String? = null
    ): List<CraftDocumentSummary> {
        throw UnsupportedOperationException("listDocuments not implemented")
    }

    suspend fun listFolders(config: CraftConfig): List<CraftFolder> {
        throw UnsupportedOperationException("listFolders not implemented")
    }

    suspend fun searchDocuments(config: CraftConfig, query: String): List<CraftSearchHit> {
        throw UnsupportedOperationException("searchDocuments not implemented")
    }

    suspend fun insertAfterSibling(config: CraftConfig, siblingId: String, markdown: String): InsertBlocksResponse {
        throw UnsupportedOperationException("insertAfterSibling not implemented")
    }

    suspend fun updateBlock(config: CraftConfig, payload: BlockUpdatePayload): InsertBlocksResponse {
        throw UnsupportedOperationException("updateBlock not implemented")
    }

    suspend fun deleteBlocks(config: CraftConfig, blockIds: List<String>) {
        throw UnsupportedOperationException("deleteBlocks not implemented")
    }

    suspend fun deleteDocuments(config: CraftConfig, documentIds: List<String>) {
        throw UnsupportedOperationException("deleteDocuments not implemented")
    }

    suspend fun searchWithinBlock(
        config: CraftConfig,
        blockId: String,
        pattern: String = "."
    ): List<BlockSearchMatch> {
        throw UnsupportedOperationException("searchWithinBlock not implemented")
    }
}

class CraftApiClient(
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val json: Json = defaultJson(),
    private val updateJson: Json = defaultUpdateJson()
) : CraftApi {

    // 共享连接池，但对非幂等 POST 插入禁用 OkHttp 底层连接故障静默重放，交回 OutboxSyncEngine 先核实再决定重试
    private val nonIdempotentHttpClient: OkHttpClient = httpClient.newBuilder()
        .retryOnConnectionFailure(false)
        .build()

    override suspend fun testConnection(config: CraftConfig): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            val normalized = config.normalized()
            requireBaseUrl(normalized)

            val connectionBody = executeGet(
                config = normalized,
                pathSegments = listOf("connection")
            )
            val connection = json.decodeFromString<CraftConnectionResponse>(connectionBody)
            val spaceName = connection.space?.name?.ifBlank { "Craft Space" } ?: "Craft Space"

            val inboxTitle = if (normalized.inboxDocId.isNotBlank()) {
                val block = fetchBlockInternal(normalized, normalized.inboxDocId, maxDepth = 0)
                block.markdown.ifBlank { normalized.inboxDocId }
            } else {
                "未配置默认 Inbox ID"
            }

            ConnectionTestResult(
                httpCode = 200,
                spaceName = spaceName,
                inboxTitle = inboxTitle
            )
        }

    override suspend fun fetchBlock(
        config: CraftConfig,
        blockId: String,
        maxDepth: Int
    ): CraftBlock = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)
        fetchBlockInternal(normalized, blockId.trim(), maxDepth)
    }

    override suspend fun appendMarkdown(
        config: CraftConfig,
        pageId: String,
        markdown: String
    ): InsertBlocksResponse = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)

        val url = buildUrl(normalized.baseUrl, listOf("blocks"))
        val payload = InsertMarkdownRequest(
            markdown = markdown,
            position = InsertPosition(position = "end", pageId = pageId.trim())
        )
        val body = json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE)
        val request = buildRequest(url, normalized.token)
            .post(body)
            .build()

        val responseText = executeRequest(request, client = nonIdempotentHttpClient)
        json.decodeFromString<InsertBlocksResponse>(responseText)
    }

    override suspend fun listDocuments(
        config: CraftConfig,
        folderId: String?,
        location: String?
    ): List<CraftDocumentSummary> = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)

        val params = buildMap {
            put("fetchMetadata", "true")
            if (!folderId.isNullOrBlank()) {
                put("folderId", folderId.trim())
            } else if (!location.isNullOrBlank()) {
                put("location", location.trim())
            }
        }
        val responseText = executeGet(
            config = normalized,
            pathSegments = listOf("documents"),
            queryParams = params
        )
        json.decodeFromString<CraftDocumentsResponse>(responseText).items
    }

    override suspend fun listFolders(config: CraftConfig): List<CraftFolder> =
        withContext(Dispatchers.IO) {
            val normalized = config.normalized()
            requireBaseUrl(normalized)

            val responseText = executeGet(
                config = normalized,
                pathSegments = listOf("folders")
            )
            json.decodeFromString<CraftFoldersResponse>(responseText).items
        }

    override suspend fun searchDocuments(
        config: CraftConfig,
        query: String
    ): List<CraftSearchHit> = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val responseText = executeGet(
            config = normalized,
            pathSegments = listOf("documents", "search"),
            queryParams = mapOf(
                "include" to trimmed,
                "fetchMetadata" to "true"
            )
        )
        json.decodeFromString<CraftSearchResponse>(responseText).items
    }

    override suspend fun insertAfterSibling(
        config: CraftConfig,
        siblingId: String,
        markdown: String
    ): InsertBlocksResponse = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)

        val url = buildUrl(normalized.baseUrl, listOf("blocks"))
        val payload = InsertSiblingMarkdownRequest(
            markdown = markdown,
            position = InsertSiblingPosition(position = "after", siblingId = siblingId.trim())
        )
        val body = json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE)
        val request = buildRequest(url, normalized.token)
            .post(body)
            .build()

        val responseText = executeRequest(request, client = nonIdempotentHttpClient)
        json.decodeFromString<InsertBlocksResponse>(responseText)
    }

    override suspend fun updateBlock(
        config: CraftConfig,
        payload: BlockUpdatePayload
    ): InsertBlocksResponse = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)

        val url = buildUrl(normalized.baseUrl, listOf("blocks"))
        val body = updateJson.encodeToString(UpdateBlocksRequest(blocks = listOf(payload)))
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = buildRequest(url, normalized.token)
            .put(body)
            .build()

        val responseText = executeRequest(request)
        json.decodeFromString<InsertBlocksResponse>(responseText)
    }

    override suspend fun deleteBlocks(
        config: CraftConfig,
        blockIds: List<String>
    ): Unit = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)
        val cleanIds = blockIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIds.isEmpty()) return@withContext

        val url = buildUrl(normalized.baseUrl, listOf("blocks"))
        val body = json.encodeToString(DeleteBlocksRequest(blockIds = cleanIds))
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = buildRequest(url, normalized.token)
            .delete(body)
            .build()

        executeRequest(request)
    }

    override suspend fun deleteDocuments(
        config: CraftConfig,
        documentIds: List<String>
    ): Unit = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)
        val cleanIds = documentIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIds.isEmpty()) return@withContext

        val url = buildUrl(normalized.baseUrl, listOf("documents"))
        val body = json.encodeToString(DeleteDocumentsRequest(documentIds = cleanIds))
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = buildRequest(url, normalized.token)
            .delete(body)
            .build()

        executeRequest(request)
    }

    override suspend fun searchWithinBlock(
        config: CraftConfig,
        blockId: String,
        pattern: String
    ): List<BlockSearchMatch> = withContext(Dispatchers.IO) {
        val normalized = config.normalized()
        requireBaseUrl(normalized)
        val cleanId = blockId.trim()
        if (cleanId.isEmpty()) return@withContext emptyList()

        val responseText = executeGet(
            config = normalized,
            pathSegments = listOf("blocks", "search"),
            queryParams = mapOf(
                "blockId" to cleanId,
                "pattern" to pattern
            )
        )
        json.decodeFromString<BlockSearchResponse>(responseText).items
    }

    private fun fetchBlockInternal(
        config: CraftConfig,
        blockId: String,
        maxDepth: Int
    ): CraftBlock {
        if (blockId.isBlank()) {
            throw CraftApiException(null, "文档 ID 不能为空", isRetryable = false)
        }
        val responseText = executeGet(
            config = config,
            pathSegments = listOf("blocks"),
            queryParams = mapOf(
                "id" to blockId,
                "maxDepth" to maxDepth.toString()
            )
        )
        return json.decodeFromString<CraftBlock>(responseText)
    }

    private fun executeGet(
        config: CraftConfig,
        pathSegments: List<String>,
        queryParams: Map<String, String> = emptyMap()
    ): String {
        val url = buildUrl(config.baseUrl, pathSegments, queryParams)
        val request = buildRequest(url, config.token)
            .get()
            .build()
        return executeRequest(request)
    }

    private fun buildUrl(
        baseUrl: String,
        pathSegments: List<String>,
        queryParams: Map<String, String> = emptyMap()
    ): String {
        val parsed = baseUrl.toHttpUrlOrNull()
            ?: throw CraftApiException(null, "Base URL 格式无效：$baseUrl", isRetryable = false)
        val builder = parsed.newBuilder()
        pathSegments.forEach { builder.addPathSegment(it) }
        queryParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun buildRequest(url: String, token: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private fun executeRequest(
        request: Request,
        client: OkHttpClient = httpClient
    ): String {
        return try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val code = response.code
                    val retryable = code == 408 || code == 429 || code >= 500
                    val preview = bodyString.take(200).ifBlank { response.message }
                    throw CraftApiException(
                        httpCode = code,
                        message = "HTTP $code: $preview",
                        isRetryable = retryable
                    )
                }
                bodyString
            }
        } catch (e: CraftApiException) {
            throw e
        } catch (e: IOException) {
            throw CraftApiException(
                httpCode = null,
                message = "网络异常：${e.message ?: e.javaClass.simpleName}",
                isRetryable = true,
                cause = e
            )
        }
    }

    private fun requireBaseUrl(config: CraftConfig) {
        if (config.baseUrl.isBlank()) {
            throw CraftApiException(null, "请先配置 Craft API Base URL", isRetryable = false)
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        @OptIn(ExperimentalSerializationApi::class)
        fun defaultUpdateJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = false
            explicitNulls = false
        }
    }
}
