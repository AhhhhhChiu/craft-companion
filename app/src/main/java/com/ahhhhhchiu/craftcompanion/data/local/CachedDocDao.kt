package com.ahhhhhchiu.craftcompanion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedDocDao {

    @Query("SELECT * FROM cached_docs WHERE doc_id = :docId")
    fun observeDoc(docId: String): Flow<CachedDocEntity?>

    @Query("SELECT * FROM cached_docs WHERE doc_id = :docId")
    suspend fun getDoc(docId: String): CachedDocEntity?

    @Query("SELECT doc_id FROM cached_docs")
    fun observeCachedDocIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: CachedDocEntity)

    @Query("DELETE FROM cached_docs WHERE doc_id IN (:docIds)")
    suspend fun deleteByIds(docIds: List<String>)
}
