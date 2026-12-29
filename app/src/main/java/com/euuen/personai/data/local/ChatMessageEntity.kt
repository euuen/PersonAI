package com.euuen.personai.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [Index("conversationId")],
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long = 0,
    val role: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val speedLabel: String? = null,
    val reasoning: String? = null,
    val reasoningMs: Long? = null,
) {
    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"

        fun user(conversationId: Long, content: String) = ChatMessageEntity(
            conversationId = conversationId,
            role = ROLE_USER,
            content = content,
        )

        fun assistant(conversationId: Long, content: String) = ChatMessageEntity(
            conversationId = conversationId,
            role = ROLE_ASSISTANT,
            content = content,
        )

        fun error(conversationId: Long, message: String) = ChatMessageEntity(
            conversationId = conversationId,
            role = ROLE_ASSISTANT,
            content = message,
            isError = true,
        )
    }
}
