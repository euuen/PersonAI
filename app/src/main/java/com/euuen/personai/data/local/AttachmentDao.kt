package com.euuen.personai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AttachmentDao {
    @Insert
    suspend fun insertAll(attachments: List<AttachmentEntity>)

    @Query(
        "SELECT a.* FROM attachments a INNER JOIN messages m ON a.messageId = m.id " +
            "WHERE m.conversationId = :conversationId ORDER BY a.id ASC",
    )
    fun observeForConversation(conversationId: Long): Flow<List<AttachmentEntity>>

    @Query(
        "SELECT a.* FROM attachments a INNER JOIN messages m ON a.messageId = m.id " +
            "WHERE m.conversationId = :conversationId ORDER BY a.id ASC",
    )
    suspend fun getForConversation(conversationId: Long): List<AttachmentEntity>

    @Query(
        "SELECT a.* FROM attachments a INNER JOIN messages m ON a.messageId = m.id " +
            "WHERE m.conversationId = :conversationId AND m.id > :afterMessageId ORDER BY a.id ASC",
    )
    suspend fun getAfter(conversationId: Long, afterMessageId: Long): List<AttachmentEntity>

    @Query("DELETE FROM attachments WHERE messageId = :messageId")
    suspend fun deleteForMessage(messageId: Long)

    @Query(
        "DELETE FROM attachments WHERE messageId IN " +
            "(SELECT id FROM messages WHERE conversationId = :conversationId)",
    )
    suspend fun deleteForConversation(conversationId: Long)

    @Query(
        "DELETE FROM attachments WHERE messageId IN " +
            "(SELECT id FROM messages WHERE conversationId = :conversationId AND id > :afterMessageId)",
    )
    suspend fun deleteAfter(conversationId: Long, afterMessageId: Long)

    @Query("SELECT localPath FROM attachments")
    suspend fun getAllPaths(): List<String>
}
