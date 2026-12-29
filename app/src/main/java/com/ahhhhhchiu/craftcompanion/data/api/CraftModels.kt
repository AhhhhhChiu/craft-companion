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
data class CraftTaskInfo(
    val state: String = "todo"
)

@Serializable
data class CraftBlock(
    val id: String = "",
    val type: String = "text",
    val title: String? = null,
    val textStyle: String? = null,
    val decorations: List<String> = emptyList(),
    val indentationLevel: Int = 0,
    val listStyle: String? = null,
    val taskInfo: CraftTaskInfo? = null,
    val rawCode: String? = null,
    val language: String? = null,
    val url: String? = null,
    val altText: String? = null,
    val description: String? = null,
    val fileName: String? = null,
    val markdown: String = "",
    val content: List<CraftBlock> = emptyList()
)

@Serializable
data class CraftDocumentSummary(
    val id: String = "",
    val title: String = "",
    val lastModifiedAt: String? = null,
    val createdAt: String? = null
)

@Serializable
data class CraftDocumentsResponse(
    val items: List<CraftDocumentSummary> = emptyList()
)

@Serializable
data class CraftFolder(
    val id: String = "",
    val name: String = "",
    val documentCount: Int = 0,
    val folders: List<CraftFolder> = emptyList()
)

@Serializable
data class CraftFoldersResponse(
    val items: List<CraftFolder> = emptyList()
)

@Serializable
data class CraftSearchHit(
    val documentId: String = "",
    val blockIds: List<String> = emptyList(),
    val markdown: String = "",
    val lastModifiedAt: String? = null
)

@Serializable
data class CraftSearchResponse(
    val items: List<CraftSearchHit> = emptyList()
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
data class InsertSiblingMarkdownRequest(
    val markdown: String,
    val position: InsertSiblingPosition
)

@Serializable
data class InsertSiblingPosition(
    val position: String = "after",
    val siblingId: String
)

@Serializable
data class BlockUpdatePayload(
    val id: String,
    val markdown: String? = null,
    val textStyle: String? = null,
    val listStyle: String? = null,
    val indentationLevel: Int? = null,
    val decorations: List<String>? = null,
    val taskInfo: CraftTaskInfo? = null
)

@Serializable
data class UpdateBlocksRequest(
    val blocks: List<BlockUpdatePayload>
)

@Serializable
data class DeleteBlocksRequest(
    val blockIds: List<String>
)

@Serializable
data class DeleteDocumentsRequest(
    val documentIds: List<String>
)

@Serializable
data class BlockPathNode(
    val id: String = "",
    val content: String = ""
)

@Serializable
data class BlockSearchMatch(
    val blockId: String = "",
    val markdown: String = "",
    val pageBlockPath: List<BlockPathNode> = emptyList()
)

@Serializable
data class BlockSearchResponse(
    val items: List<BlockSearchMatch> = emptyList()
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
