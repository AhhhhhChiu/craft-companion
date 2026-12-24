package com.ahhhhhchiu.craftcompanion.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

object OutboxStatus {
    const val PENDING = "PENDING"
    const val SENDING = "SENDING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
}

@Entity(tableName = "outbox_items")
data class OutboxItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "target_page_id")
    val targetPageId: String,
    val markdown: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    val status: String = OutboxStatus.PENDING,
    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,
    @ColumnInfo(name = "last_error")
    val lastError: String? = null
)
