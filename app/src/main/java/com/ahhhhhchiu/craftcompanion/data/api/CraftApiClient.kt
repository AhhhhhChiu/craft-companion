package com.ahhhhhchiu.craftcompanion.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
}

class CraftApiClient(
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val json: Json = defaultJson()
) : CraftApi {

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

        val responseText = executeRequest(request)
        json.decodeFromString<InsertBlocksResponse>(responseText)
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

    private fun executeRequest(request: Request): String {
        return try {
            httpClient.newCall(request).execute().use { response ->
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
    }
}
