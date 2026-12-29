package com.euuen.personai.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MemoryKind(val key: String, val label: String, val days: Int? = null) {
    PREFERENCE("preference", "偏好"), FACT("fact", "事实"), DIARY("diary", "日记"),
    ACTIVITY("recent_activity", "近况", 7), MOOD("mood", "心情", 2);

    fun expiry(time: Long) = days?.let { time + it * 86_400_000L }
}

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: MemoryKind,
    val content: String,
    val tags: String = "",
    val occurredAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = category.expiry(occurredAt),
    val sourceConversationId: Long? = null,
    val sourceMessageId: Long? = null,
    val userEdited: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
) {
    fun expired(now: Long) = expiresAt != null && expiresAt <= now
}
