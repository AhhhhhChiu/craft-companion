package com.ahhhhhchiu.craftcompanion.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "doc_index")
data class DocIndexEntity(
    @PrimaryKey
    @ColumnInfo(name = "doc_id")
    val docId: String,
    val title: String,
    @ColumnInfo(name = "folder_id")
    val folderId: String? = null,
    @ColumnInfo(name = "last_modified_at")
    val lastModifiedAt: String? = null,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long = 0L,
    @ColumnInfo(name = "preview_json")
    val previewJson: String? = null
)

@Entity(tableName = "cached_folders")
data class CachedFolderEntity(
    @PrimaryKey
    @ColumnInfo(name = "folder_id")
    val folderId: String,
    val name: String,
    @ColumnInfo(name = "document_count")
    val documentCount: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "descendant_ids_csv")
    val descendantIdsCsv: String = ""
)
