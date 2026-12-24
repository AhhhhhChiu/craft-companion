package com.ahhhhhchiu.craftcompanion.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_docs")
data class CachedDocEntity(
    @PrimaryKey
    @ColumnInfo(name = "doc_id")
    val docId: String,
    val title: String,
    @ColumnInfo(name = "content_json")
    val contentJson: String,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "last_synced_at")
    val lastSyncedAt: Long
)
