package com.euuen.personai

import com.euuen.personai.data.local.ChatMessageEntity
import com.euuen.personai.data.local.MemoryEntity
import com.euuen.personai.data.local.MemoryKind
import com.euuen.personai.data.memory.*
import org.junit.Assert.*
import org.junit.Test

class MemoryTest {
    private val now = parseMemoryDate("2026-12-29")!!
    private val source = ChatMessageEntity.user(1, "昨天去爬山了").copy(id = 3, createdAt = now)

    @Test fun eventsAreDistinctAcrossDays() {
        val op = MemoryPrompts.parse("""{"operations":[{"op":"add","category":"diary","date":"2026-12-28","content":"爬山"}]}""").single()
        val row = op.candidate(source, now)!!
        assertEquals("2026-12-28", memoryDate(row.occurredAt))
        assertTrue(row.duplicates(row.copy(content = "爬山 ")))
        assertFalse(row.duplicates(row.copy(occurredAt = now)))
        assertNull(op.copy(date = "2026-02-30").candidate(source, now))
        assertNull(op.copy(content = "密码: test").candidate(source, now))
    }

    @Test fun promptUsesRelevantHistoryButExcludesExpiredMoodAndMetadata() {
        val old = now - 30 * 86400000L
        val rows = listOf(MemoryEntity(category = MemoryKind.MOOD, content = "紧张", occurredAt = old),
            MemoryEntity(category = MemoryKind.DIARY, content = "参加登山活动", occurredAt = old),
            MemoryEntity(category = MemoryKind.DIARY, content = "开始绘画", occurredAt = old),
            MemoryEntity(category = MemoryKind.PREFERENCE, content = "喜欢简短回答", userEdited = true))
        val context = MemoryPrompts.context(rows, "登山带什么？", now)!!
        assertTrue(context.contains("参加登山活动"))
        assertTrue(context.contains("喜欢简短回答"))
        assertFalse(context.contains("紧张") || context.contains("绘画") || context.contains("manual"))
        assertNull(MemoryPrompts.context(rows.take(1), "紧张", now))
    }

    @Test fun timeSensitiveMemoriesStopAtExpiry() {
        val mood = MemoryOp("add", category = "mood", content = "今天很高兴").candidate(source, now)!!
        assertFalse(mood.expired(now + 86400000L))
        assertTrue(mood.expired(now + 2 * 86400000L))
        assertNull(MemoryOp("add", category = "recent_activity", content = "正在学习", date = "2026-12-01").candidate(source, now))
    }
}
