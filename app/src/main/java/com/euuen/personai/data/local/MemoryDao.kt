package com.euuen.personai.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC, id DESC")
    fun observe(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE expiresAt IS NULL OR expiresAt > :now ORDER BY updatedAt DESC, id DESC")
    suspend fun active(now: Long): List<MemoryEntity>

    @Insert suspend fun insert(row: MemoryEntity)
    @Update suspend fun update(row: MemoryEntity)
    @Delete suspend fun delete(row: MemoryEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE id = :id AND conversationId = :conversation)")
    suspend fun sourceExists(id: Long, conversation: Long): Boolean
}
