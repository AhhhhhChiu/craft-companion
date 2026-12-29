package com.ahhhhhchiu.craftcompanion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DocIndexDao {

    @Query(
        """
        SELECT * FROM doc_index
        ORDER BY is_pinned DESC,
                 COALESCE(last_modified_at, '') DESC,
                 title ASC
        """
    )
    fun observeAll(): Flow<List<DocIndexEntity>>

    @Query("SELECT * FROM doc_index")
    suspend fun getAllSnapshot(): List<DocIndexEntity>

    @Query("SELECT * FROM doc_index WHERE doc_id = :docId")
    suspend fun getById(docId: String): DocIndexEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DocIndexEntity>)

    @Query("UPDATE doc_index SET is_pinned = :pinned WHERE doc_id = :docId")
    suspend fun updatePinned(docId: String, pinned: Boolean)

    @Query("UPDATE doc_index SET is_pinned = :pinned WHERE doc_id IN (:docIds)")
    suspend fun updatePinnedBatch(docIds: List<String>, pinned: Boolean)

    @Query("DELETE FROM doc_index WHERE doc_id IN (:docIds)")
    suspend fun deleteByIds(docIds: List<String>)

    @Query("UPDATE doc_index SET title = :title, updated_at_ms = :updatedAtMs WHERE doc_id = :docId")
    suspend fun updateTitle(docId: String, title: String, updatedAtMs: Long)

    @Query("UPDATE doc_index SET folder_id = :folderId WHERE doc_id IN (:docIds)")
    suspend fun updateFolderIds(docIds: List<String>, folderId: String)

    @Query("UPDATE doc_index SET preview_json = :previewJson WHERE doc_id = :docId")
    suspend fun updatePreview(docId: String, previewJson: String)

    @Transaction
    suspend fun updatePreviewsBatch(updates: Map<String, String>) {
        updates.forEach { (docId, json) -> updatePreview(docId, json) }
    }

    @Query("DELETE FROM doc_index WHERE doc_id NOT IN (:validIds)")
    suspend fun deleteNotIn(validIds: List<String>)
}

@Dao
interface FolderDao {

    @Query("SELECT * FROM cached_folders ORDER BY sort_order ASC")
    fun observeAll(): Flow<List<CachedFolderEntity>>

    @Query("SELECT * FROM cached_folders WHERE folder_id = :folderId")
    suspend fun getById(folderId: String): CachedFolderEntity?

    @Query("DELETE FROM cached_folders")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(folders: List<CachedFolderEntity>)

    @Transaction
    suspend fun replaceAll(folders: List<CachedFolderEntity>) {
        clearAll()
        if (folders.isNotEmpty()) {
            insertAll(folders)
        }
    }
}
