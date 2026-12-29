package com.euuen.personai.data.memory

import androidx.room.withTransaction
import com.euuen.personai.data.local.*
import com.euuen.personai.data.remote.ApiMessage
import com.euuen.personai.data.remote.ChatApiClient
import com.euuen.personai.data.remote.StreamEvent
import com.euuen.personai.data.settings.Account
import com.euuen.personai.data.settings.MemoryOptions
import com.euuen.personai.data.settings.SettingsRepository
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonPrimitive

internal fun MemoryOptions.canExtract() = enabled && automatic

internal fun MemoryOp.candidate(source: ChatMessageEntity, now: Long): MemoryEntity? {
    val kind = MemoryKind.entries.find { it.key == category } ?: return null
    if (content.isBlank() || content.length > 200 || MemoryPrompts.sensitive(content + tags.joinToString())) return null
    val time = if (date.isNullOrBlank() || date == memoryDate(source.createdAt)) source.createdAt
        else parseMemoryDate(date) ?: return null
    if (time > now) return null
    return MemoryEntity(category = kind, content = content.trim(), occurredAt = time,
        tags = tags.take(5).joinToString(",") { it.trim().take(20) },
        sourceConversationId = source.conversationId, sourceMessageId = source.id,
        createdAt = now, updatedAt = now).takeUnless { it.expired(now) }
}

internal fun MemoryEntity.duplicates(other: MemoryEntity): Boolean =
    category == other.category && content.trim().equals(other.content.trim(), true) &&
        (category != MemoryKind.DIARY || memoryDate(occurredAt) == memoryDate(other.occurredAt))

class MemoryRepository(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val client: ChatApiClient,
) {
    private val dao = db.memoryDao()
    private val queue = Mutex()
    val entries = dao.observe()
    val options = settings.memoryOptions
    val status = MutableStateFlow<String?>(null)

    suspend fun configure(value: MemoryOptions) = settings.setMemoryOptions(value)
    suspend fun delete(row: MemoryEntity) = dao.delete(row)

    suspend fun save(row: MemoryEntity) = db.withTransaction {
        val now = System.currentTimeMillis()
        val manual = row.copy(userEdited = true, updatedAt = now)
        if (row.id != 0L) dao.update(manual) else {
            val same = dao.active(now).find { it.duplicates(row) }
            if (same == null) dao.insert(manual) else dao.update(manual.copy(id = same.id, createdAt = same.createdAt))
        }
    }

    suspend fun context(query: String): String? = withContext(Dispatchers.Default) {
        if (!options.first().enabled) return@withContext null
        val now = System.currentTimeMillis()
        MemoryPrompts.context(dao.active(now), query, now)
    }

    suspend fun collectFrom(source: ChatMessageEntity, account: Account) {
        if (source.role != ChatMessageEntity.ROLE_USER || source.content.isBlank() ||
            source.content.length > 6000 || MemoryPrompts.sensitive(source.content)) return
        try {
            queue.withLock {
                if (!options.first().canExtract() || !dao.sourceExists(source.id, source.conversationId)) return
                if (settings.settings.first().accounts.none { it.id == account.id && it.apiKey == account.apiKey && it.baseUrl == account.baseUrl }) return
                val now = System.currentTimeMillis()
                val before = dao.active(now)
                if (before.any { it.sourceMessageId == source.id }) return
                val shown = MemoryPrompts.select(before, source.content, now).take(20)
                val messages = listOf(
                    ApiMessage("system", JsonPrimitive(MemoryPrompts.EXTRACT)),
                    ApiMessage("user", JsonPrimitive(MemoryPrompts.extractInput(source.content, source.createdAt, shown))),
                )
                status.value = "正在整理记忆…"
                val output = StringBuilder()
                withTimeout(60000) {
                    client.streamChat(account.baseUrl, account.apiKey, account.model, messages, UUID.randomUUID().toString()).collect { event ->
                        when (event) {
                            is StreamEvent.Delta -> { output.append(event.text); require(output.length <= 16000) }
                            is StreamEvent.Failed -> error("整理失败")
                            else -> Unit
                        }
                    }
                }
                val ops = MemoryPrompts.parse(output.toString())
                if (options.first().canExtract()) apply(ops, source, shown)
                status.value = null
            }
        } catch (_: TimeoutCancellationException) {
            status.value = "上次整理超时"
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            status.value = "上次自动整理失败，可手动添加记忆"
        }
    }

    private suspend fun apply(ops: List<MemoryOp>, source: ChatMessageEntity, shown: List<MemoryEntity>) = db.withTransaction {
        if (!dao.sourceExists(source.id, source.conversationId)) return@withTransaction
        val now = System.currentTimeMillis()
        val current = dao.active(now).toMutableList()
        // Ignore stale output if a displayed memory was edited or removed during inference.
        if (!current.containsAll(shown) || current.any { it.sourceMessageId == source.id }) return@withTransaction
        for (op in ops) {
            val old = shown.find { it.id == op.id && !it.userEdited && it in current }
            if (op.op == "delete" && old != null && forget.containsMatchIn(source.content)) {
                dao.delete(old)
                current.remove(old)
                continue
            }
            val row = op.candidate(source, now) ?: continue
            if (current.any { it.duplicates(row) }) continue
            when {
                op.op == "add" && op.id == null -> dao.insert(row)
                op.op == "update" && old != null && old.category == row.category -> {
                    dao.update(row.copy(id = old.id, createdAt = old.createdAt))
                    current.remove(old)
                }
                else -> continue
            }
            current.add(row)
        }
    }

    private val forget = Regex("忘掉|忘记|删除|别再记|不要再记|forget|remove my", RegexOption.IGNORE_CASE)
}
