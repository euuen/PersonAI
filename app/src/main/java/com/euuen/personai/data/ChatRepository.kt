package com.euuen.personai.data

import com.euuen.personai.data.attachment.AttachmentStore
import com.euuen.personai.data.attachment.PendingAttachment
import com.euuen.personai.data.local.AttachmentDao
import com.euuen.personai.data.local.AttachmentEntity
import com.euuen.personai.data.local.ChatMessageDao
import com.euuen.personai.data.local.ChatMessageEntity
import com.euuen.personai.data.local.ConversationDao
import com.euuen.personai.data.local.ConversationEntity
import com.euuen.personai.data.remote.ApiMessage
import com.euuen.personai.data.memory.MemoryRepository
import com.euuen.personai.data.remote.ChatApiClient
import com.euuen.personai.data.remote.StreamEvent
import com.euuen.personai.data.settings.Account
import com.euuen.personai.data.settings.SettingsRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonPrimitive

class ChatRepository(
    private val messageDao: ChatMessageDao,
    private val conversationDao: ConversationDao,
    private val attachmentDao: AttachmentDao,
    private val attachmentStore: AttachmentStore,
    private val settingsRepository: SettingsRepository,
    private val apiClient: ChatApiClient,
    private val memories: MemoryRepository,
) {
    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeAll()
    val settings = settingsRepository.settings

    private val sessionIds = mutableMapOf<Pair<Long, String>, String>()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        messageDao.observeAll(conversationId)

    fun observeAttachments(conversationId: Long): Flow<List<AttachmentEntity>> =
        attachmentDao.observeForConversation(conversationId)

    suspend fun selectModel(id: String, model: String) = settingsRepository.update { it.select(id, model) }

    suspend fun refreshModels(account: Account) {
        val models = apiClient.listModels(account.baseUrl, account.apiKey)
        settingsRepository.update { book ->
            val current = book.accounts.first { it.id == account.id }
            check(current.apiKey == account.apiKey && current.baseUrl == account.baseUrl)
            book.save(current.copy(models = models))
        }
    }

    suspend fun createConversation(title: String): Long =
        conversationDao.insert(ConversationEntity(title = title))

    suspend fun renameConversation(conversationId: Long, title: String) {
        conversationDao.updateTitle(conversationId, title)
    }

    suspend fun deleteConversation(conversationId: Long) {
        val paths = attachmentDao.getForConversation(conversationId).map { it.localPath }
        attachmentDao.deleteForConversation(conversationId)
        messageDao.clear(conversationId)
        conversationDao.delete(conversationId)
        sessionIds.keys.removeAll { it.first == conversationId }
        paths.forEach(attachmentStore::deleteFile)
    }

    suspend fun deleteMessagesAfter(conversationId: Long, afterMessageId: Long) {
        val paths = attachmentDao.getAfter(conversationId, afterMessageId).map { it.localPath }
        attachmentDao.deleteAfter(conversationId, afterMessageId)
        messageDao.deleteAfter(conversationId, afterMessageId)
        paths.forEach(attachmentStore::deleteFile)
        touch(conversationId)
    }

    suspend fun insertUserMessage(
        conversationId: Long,
        text: String,
        attachments: List<PendingAttachment> = emptyList(),
    ): ChatMessageEntity {
        val source = ChatMessageEntity.user(conversationId, text)
        val messageId = messageDao.insert(source)
        if (attachments.isNotEmpty()) {
            attachmentDao.insertAll(
                attachments.map { pending ->
                    AttachmentEntity(
                        messageId = messageId,
                        type = pending.type.key,
                        localPath = pending.localPath,
                        mimeType = pending.mimeType,
                        displayName = pending.name,
                        sizeBytes = pending.sizeBytes,
                        durationMs = pending.durationMs,
                    )
                },
            )
        }
        touch(conversationId)
        return source.copy(id = messageId)
    }

    suspend fun insertAssistantMessage(
        conversationId: Long, text: String, speed: String?, reasoning: String?, reasoningMs: Long?,
    ): Long {
        val id = messageDao.insert(ChatMessageEntity.assistant(conversationId, text).copy(
            speedLabel = speed, reasoning = reasoning, reasoningMs = reasoningMs,
        ))
        touch(conversationId)
        return id
    }

    suspend fun insertErrorMessage(conversationId: Long, message: String) {
        messageDao.insert(ChatMessageEntity.error(conversationId, message))
        touch(conversationId)
    }

    suspend fun buildHistory(conversationId: Long): List<ApiMessage> {
        val messages = mutableListOf<ApiMessage>()
        val attachmentsByMessage = attachmentDao.getForConversation(conversationId)
            .groupBy { it.messageId }
        val recent = messageDao.recent(conversationId, HISTORY_LIMIT)
        val query = recent.lastOrNull { it.role == ChatMessageEntity.ROLE_USER }?.content.orEmpty()
        memories.context(query)?.let { messages += ApiMessage("system", JsonPrimitive(it)) }
        recent
            .filter { message ->
                !message.isError &&
                    (message.content.isNotBlank() || !attachmentsByMessage[message.id].isNullOrEmpty())
            }
            .forEach { message ->
                val attachments = attachmentsByMessage[message.id].orEmpty()
                val content = if (attachments.isEmpty()) {
                    JsonPrimitive(message.content)
                } else {
                    attachmentStore.buildContentParts(message.content, attachments)
                }
                messages += ApiMessage(role = message.role, content = content)
            }
        return messages
    }

    suspend fun cleanupOrphanAttachments() {
        runCatching { attachmentStore.cleanupOrphans(attachmentDao.getAllPaths()) }
    }

    fun streamReply(
        settings: Account,
        history: List<ApiMessage>,
        conversationId: Long,
    ): Flow<StreamEvent> =
        apiClient.streamChat(
            baseUrl = settings.baseUrl,
            apiKey = settings.apiKey,
            model = settings.model,
            messages = history,
            sessionId = sessionIds.getOrPut(conversationId to settings.id) { UUID.randomUUID().toString() },
        )

    private suspend fun touch(conversationId: Long) {
        conversationDao.touch(conversationId, System.currentTimeMillis())
    }

    private companion object {
        const val HISTORY_LIMIT = 40
    }
}
