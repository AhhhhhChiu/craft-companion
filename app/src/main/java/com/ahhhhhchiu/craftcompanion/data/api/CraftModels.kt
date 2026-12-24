package com.ahhhhhchiu.craftcompanion.data.api

import kotlinx.serialization.Serializable

@Serializable
data class CraftConfig(
    val baseUrl: String = "",
    val token: String = "",
    val inboxDocId: String = ""
) {
    fun normalized(): CraftConfig = copy(
        baseUrl = baseUrl.trim().trimEnd('/'),
        token = token.trim(),
        inboxDocId = inboxDocId.trim()
    )

    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && inboxDocId.isNotBlank()
}

@Serializable
data class CraftConnectionResponse(
    val space: CraftSpace? = null
)

@Serializable
data class CraftSpace(
    val id: String = "",
    val name: String = "",
    val timezone: String? = null
)

@Serializable
data class CraftBlock(
    val id: String = "",
    val type: String = "text",
    val textStyle: String? = null,
    val decorations: List<String> = emptyList(),
    val markdown: String = "",
    val content: List<CraftBlock> = emptyList()
)

@Serializable
data class InsertMarkdownRequest(
    val markdown: String,
    val position: InsertPosition
)

@Serializable
data class InsertPosition(
    val position: String = "end",
    val pageId: String
)

@Serializable
data class InsertBlocksResponse(
    val items: List<CraftBlock> = emptyList()
)

data class ConnectionTestResult(
    val httpCode: Int,
    val spaceName: String,
    val inboxTitle: String
)

class CraftApiException(
    val httpCode: Int?,
    override val message: String,
    val isRetryable: Boolean,
    cause: Throwable? = null
) : Exception(message, cause)
