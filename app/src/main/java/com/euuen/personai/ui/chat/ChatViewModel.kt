package com.euuen.personai.ui.chat

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euuen.personai.data.ChatRepository
import com.euuen.personai.data.memory.MemoryRepository
import com.euuen.personai.data.attachment.AttachmentStore
import com.euuen.personai.data.attachment.AttachmentType
import com.euuen.personai.data.attachment.PendingAttachment
import com.euuen.personai.data.local.AppDatabase
import com.euuen.personai.data.local.AttachmentEntity
import com.euuen.personai.data.local.ChatMessageEntity
import com.euuen.personai.data.local.ConversationEntity
import com.euuen.personai.data.remote.ChatApiClient
import com.euuen.personai.data.remote.StreamEvent
import com.euuen.personai.data.settings.Account
import com.euuen.personai.data.settings.AccountBook
import com.euuen.personai.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val currentConversationId: Long? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val attachmentsByMessage: Map<Long, List<AttachmentEntity>> = emptyMap(),
    val pendingAttachments: List<PendingAttachment> = emptyList(),
    val input: String = "",
    val isStreaming: Boolean = false,
    val streamingText: String? = null,
    val reasoningPreview: String = "",
    val completedThinking: CompletedThinking? = null,
    val book: AccountBook = AccountBook(),
    val refreshingId: String? = null,
    val modelError: String? = null,
    val notice: String? = null,
) {
    val isConfigured get() = book.active?.let { it.apiKey.isNotBlank() && it.model.isNotBlank() } == true
    val currentConversationTitle: String?
        get() = currentConversationId?.let { id ->
            conversations.firstOrNull { it.id == id }?.title
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val attachmentStore = AttachmentStore(application)
    private val settings = SettingsRepository(application)
    private val client = ChatApiClient()
    val memories = MemoryRepository(database, settings, client)
    private val repository = ChatRepository(
        messageDao = database.chatMessageDao(),
        conversationDao = database.conversationDao(),
        attachmentDao = database.attachmentDao(),
        attachmentStore = attachmentStore,
        settingsRepository = settings,
        apiClient = client,
        memories = memories,
    )

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            repository.cleanupOrphanAttachments()
        }
        viewModelScope.launch {
            repository.conversations.collect { conversations ->
                _uiState.update { state ->
                    val current = state.currentConversationId
                    val stillExists = current != null && conversations.any { it.id == current }
                    state.copy(
                        conversations = conversations,
                        currentConversationId = if (stillExists) current else null,
                    )
                }
            }
        }
        viewModelScope.launch {
            _uiState
                .map { it.currentConversationId }
                .distinctUntilChanged()
                .flatMapLatest { id ->
                    if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
                }
                .collect { messages ->
                    _uiState.update { it.copy(messages = messages) }
                }
        }
        viewModelScope.launch {
            _uiState
                .map { it.currentConversationId }
                .distinctUntilChanged()
                .flatMapLatest { id ->
                    if (id == null) flowOf(emptyList()) else repository.observeAttachments(id)
                }
                .collect { attachments ->
                    _uiState.update {
                        it.copy(attachmentsByMessage = attachments.groupBy { att -> att.messageId })
                    }
                }
        }
        viewModelScope.launch {
            repository.settings.collect { book ->
                _uiState.update { it.copy(book = book) }
            }
        }
    }

    fun selectModel(id: String, model: String) {
        viewModelScope.launch {
            try {
                repository.selectModel(id, model)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showNotice("无法切换模型，请重试")
            }
        }
    }

    fun refreshModels(account: Account) {
        if (_uiState.value.refreshingId != null) return
        _uiState.update { it.copy(refreshingId = account.id, modelError = null) }
        viewModelScope.launch {
            try {
                repository.refreshModels(account)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(modelError = "${account.name} 刷新失败，已保留原列表。请检查模型账号或手动填写模型 ID。") }
            } finally {
                _uiState.update { it.copy(refreshingId = null) }
            }
        }
    }

    fun onInputChange(value: String) {
        _uiState.update { it.copy(input = value) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    private fun showNotice(message: String) {
        _uiState.update { it.copy(notice = message) }
    }

    fun addAttachments(uris: List<Uri>, type: AttachmentType): Job = viewModelScope.launch {
            if (uris.isEmpty()) return@launch
            val existing = _uiState.value.pendingAttachments
            val remaining = (AttachmentStore.MAX_ATTACHMENTS - existing.size).coerceAtLeast(0)
            if (remaining == 0) {
                showNotice("最多添加 ${AttachmentStore.MAX_ATTACHMENTS} 个附件")
                return@launch
            }
            if (uris.size > remaining) {
                showNotice("最多添加 ${AttachmentStore.MAX_ATTACHMENTS} 个附件，多余的已忽略")
            }
            val imported = mutableListOf<PendingAttachment>()
            uris.take(remaining).forEach { uri ->
                attachmentStore.import(uri, type)
                    .onSuccess { imported += it }
                    .onFailure { showNotice(it.message ?: "添加附件失败") }
            }
            if (imported.isNotEmpty()) {
                _uiState.update {
                    it.copy(pendingAttachments = it.pendingAttachments + imported)
                }
            }
    }

    fun removePendingAttachment(attachmentId: String) {
        val target = _uiState.value.pendingAttachments.firstOrNull { it.id == attachmentId } ?: return
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == attachmentId })
        }
        attachmentStore.deleteFile(target.localPath)
    }

    private fun discardPendingAttachments() {
        val pending = _uiState.value.pendingAttachments
        if (pending.isEmpty()) return
        _uiState.update { it.copy(pendingAttachments = emptyList()) }
        pending.forEach { attachmentStore.deleteFile(it.localPath) }
    }

    fun send() {
        val state = _uiState.value
        val text = state.input.trim()
        if (state.isStreaming) return
        if (text.isEmpty() && state.pendingAttachments.isEmpty()) return
        if (!state.isConfigured) return showNotice("请先选择模型账号和模型")
        _uiState.update { it.copy(input = "") }
        dispatchUserMessage(text, state.pendingAttachments, state.book.active!!)
    }

    private fun dispatchUserMessage(text: String, attachments: List<PendingAttachment>, account: Account) {
        _uiState.update { it.copy(pendingAttachments = emptyList()) }
        streamJob = viewModelScope.launch {
            val conversationId = _uiState.value.currentConversationId
                ?: repository.createConversation(titleFrom(text, attachments)).also { id ->
                    _uiState.update { it.copy(currentConversationId = id) }
                }
            val source = repository.insertUserMessage(conversationId, text, attachments)
            streamAssistantForConversation(conversationId, account, source)
        }
    }

    fun retryLastResponse() {
        val state = _uiState.value
        if (!state.isConfigured) return showNotice("请先选择模型账号和模型")
        val conversationId = state.currentConversationId ?: return
        if (state.isStreaming) return
        val lastUserMessage = state.messages.lastOrNull {
            it.role == ChatMessageEntity.ROLE_USER
        } ?: return

        streamJob = viewModelScope.launch {
            repository.deleteMessagesAfter(conversationId, lastUserMessage.id)
            streamAssistantForConversation(conversationId, state.book.active!!)
        }
    }

    fun stop() {
        streamJob?.cancel()
    }

    fun newChat() {
        if (_uiState.value.isStreaming) streamJob?.cancel()
        discardPendingAttachments()
        _uiState.update {
            it.copy(currentConversationId = null, input = "", isStreaming = false, streamingText = null, reasoningPreview = "", completedThinking = null)
        }
    }

    fun selectConversation(conversationId: Long) {
        if (_uiState.value.isStreaming) streamJob?.cancel()
        if (_uiState.value.currentConversationId != conversationId) {
            discardPendingAttachments()
            _uiState.update {
                it.copy(
                    currentConversationId = conversationId,
                    isStreaming = false,
                    streamingText = null,
                    reasoningPreview = "",
                    completedThinking = null,
                )
            }
        }
    }

    fun renameConversation(conversationId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renameConversation(conversationId, trimmed.take(40))
        }
    }

    fun deleteConversation(conversationId: Long) {
        if (_uiState.value.currentConversationId == conversationId && _uiState.value.isStreaming) {
            streamJob?.cancel()
        }
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (_uiState.value.currentConversationId == conversationId) {
                _uiState.update { it.copy(currentConversationId = null) }
            }
        }
    }

    private fun titleFrom(text: String, attachments: List<PendingAttachment>): String {
        val fromText = text.lineSequence().firstOrNull()?.trim()?.take(24).orEmpty()
        if (fromText.isNotBlank()) return fromText
        val labels = attachments.map { pending ->
            when (pending.type) {
                AttachmentType.IMAGE -> "图片"
                AttachmentType.VIDEO -> "视频"
                AttachmentType.AUDIO -> "音频"
            }
        }.distinct()
        return if (labels.isEmpty()) "新对话" else "${labels.joinToString("、")}对话"
    }

    private suspend fun streamAssistantForConversation(conversationId: Long, settings: Account, source: ChatMessageEntity? = null) {
        val progress = ReplyProgress()
        val accumulated = progress.answer
        suspend fun saveReply(speed: String? = null) {
            val id = repository.insertAssistantMessage(conversationId, accumulated.toString(), speed,
                progress.thinking?.text, progress.thinking?.durationMs)
            accumulated.clear()
            // Keep the streaming item on screen until Room publishes the replacement.
            if (speed != null && kotlin.coroutines.coroutineContext[Job]?.isActive == true) {
                kotlinx.coroutines.withTimeoutOrNull(1500) {
                    uiState.first { state -> state.currentConversationId != conversationId ||
                        state.messages.lastOrNull()?.id == id }
                }
            }
        }
        val requestJob = kotlin.coroutines.coroutineContext[Job]
        var failed = false
        try {
            if (_uiState.value.currentConversationId == conversationId) {
                _uiState.update { it.copy(isStreaming = true, streamingText = "", reasoningPreview = "", completedThinking = null) }
            }
            val history = repository.buildHistory(conversationId)
            repository.streamReply(settings, history, conversationId).collect { event ->
                progress.accept(event, android.os.SystemClock.elapsedRealtime())
                when (event) {
                    is StreamEvent.Delta, is StreamEvent.Reasoning, StreamEvent.ReasoningEnd -> {
                        if (_uiState.value.currentConversationId == conversationId) {
                            _uiState.update { it.copy(streamingText = accumulated.toString(), reasoningPreview = progress.preview,
                                completedThinking = progress.thinking) }
                        }
                    }
                    is StreamEvent.Failed -> {
                        failed = true
                        if (accumulated.isNotBlank()) {
                            saveReply()
                        }
                        accumulated.setLength(0)
                        repository.insertErrorMessage(conversationId, event.message)
                    }
                    is StreamEvent.Usage -> Unit
                }
            }
            if (accumulated.isNotBlank()) {
                saveReply(progress.speed())
                if (source != null) viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    memories.collectFrom(source, settings)
                }
                accumulated.setLength(0)
            } else if (!failed) {
                repository.insertErrorMessage(conversationId, "模型未返回正文，请重试或切换模型。")
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                if (accumulated.isNotBlank()) {
                    saveReply()
                }
            }
            throw e
        } catch (e: Exception) {
            withContext(NonCancellable) {
                if (accumulated.isNotBlank()) {
                    saveReply()
                }
                repository.insertErrorMessage(conversationId, e.message ?: "发生未知错误")
            }
        } finally {
            if (requestJob == streamJob || streamJob?.isActive != true) {
                _uiState.update { it.copy(isStreaming = false, streamingText = null, reasoningPreview = "", completedThinking = null) }
            }
        }
    }
}
