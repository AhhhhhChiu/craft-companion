package com.ahhhhhchiu.craftcompanion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OutboxDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: OutboxItemEntity): Long

    @Query("SELECT * FROM outbox_items ORDER BY id DESC")
    fun observeAll(): Flow<List<OutboxItemEntity>>

    @Query("SELECT * FROM outbox_items WHERE status != 'SYNCED' ORDER BY id ASC")
    fun observeActive(): Flow<List<OutboxItemEntity>>

    @Query("SELECT * FROM outbox_items WHERE status = 'PENDING' ORDER BY id ASC LIMIT 1")
    suspend fun getNextPending(): OutboxItemEntity?

    @Query("SELECT COUNT(*) FROM outbox_items WHERE status = 'PENDING'")
    suspend fun countPending(): Int

    @Query("UPDATE outbox_items SET status = 'PENDING', retry_count = retry_count + 1 WHERE status = 'SENDING'")
    suspend fun resetStuckSending(): Int

    @Query("UPDATE outbox_items SET status = 'SENDING' WHERE id = :id")
    suspend fun markSending(id: Long)

    @Query("UPDATE outbox_items SET status = 'SYNCED', last_error = NULL WHERE id = :id")
    suspend fun markSynced(id: Long)

    @Query("UPDATE outbox_items SET status = 'PENDING', retry_count = :retryCount, last_error = :error WHERE id = :id")
    suspend fun markRetryPending(id: Long, retryCount: Int, error: String?)

    @Query("UPDATE outbox_items SET status = 'FAILED', retry_count = :retryCount, last_error = :error WHERE id = :id")
    suspend fun markFailed(id: Long, retryCount: Int, error: String?)

    @Query("UPDATE outbox_items SET status = 'PENDING', last_error = NULL WHERE status = 'FAILED'")
    suspend fun retryAllFailed(): Int

    @Query("UPDATE outbox_items SET status = 'PENDING', last_error = NULL WHERE id = :id")
    suspend fun retryById(id: Long)

    @Query("DELETE FROM outbox_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM outbox_items WHERE status = 'SYNCED' AND created_at < :cutoffMillis")
    suspend fun pruneOldSynced(cutoffMillis: Long): Int
}
