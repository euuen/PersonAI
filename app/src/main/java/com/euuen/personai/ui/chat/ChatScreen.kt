package com.euuen.personai.ui.chat

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.euuen.personai.data.attachment.AttachmentStore
import com.euuen.personai.data.attachment.AttachmentType
import com.euuen.personai.data.attachment.PendingAttachment
import com.euuen.personai.data.local.AttachmentEntity
import com.euuen.personai.data.local.ChatMessageEntity
import com.euuen.personai.data.local.ConversationEntity
import com.euuen.personai.ui.icons.PersonAiIcons
import com.euuen.personai.ui.markdown.MarkdownCache
import com.euuen.personai.data.local.MemoryEntity
import com.euuen.personai.data.local.MemoryKind
import com.euuen.personai.ui.memory.MemoryEditor
import com.euuen.personai.ui.memory.MemoryScreen
import com.euuen.personai.ui.markdown.MarkdownContent
import com.euuen.personai.ui.markdown.copyTextToClipboard
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var pendingDeleteConversation by remember { mutableStateOf<ConversationEntity?>(null) }
    var pendingRenameConversation by remember { mutableStateOf<ConversationEntity?>(null) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var showMemories by rememberSaveable { mutableStateOf(false) }
    var pendingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    if (showMemories) {
        MemoryScreen(viewModel.memories) { showMemories = false }
        return
    }
    pendingMemory?.let { row -> MemoryEditor(row, viewModel.memories) { pendingMemory = null } }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AttachmentStore.MAX_ATTACHMENTS),
    ) { uris: List<Uri> -> viewModel.addAttachments(uris, AttachmentType.IMAGE) }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AttachmentStore.MAX_ATTACHMENTS),
    ) { uris: List<Uri> -> viewModel.addAttachments(uris, AttachmentType.VIDEO) }

    var recordingPath by rememberSaveable { mutableStateOf<String?>(null) }
    val recorder = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val file = recordingPath?.let(::File) ?: return@rememberLauncherForActivityResult
        recordingPath = null
        if (result.resultCode != android.app.Activity.RESULT_OK) {
            file.delete()
            return@rememberLauncherForActivityResult
        }
        val uri = if (file.length() > 0) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else result.data?.data?.takeIf { it.scheme == "content" }
        if (uri == null || file.length() > AttachmentStore.MAX_VIDEO_BYTES) {
            file.delete()
            Toast.makeText(context, if (uri == null) "未收到录制的视频" else "视频超过 20 MB，请缩短录制时间", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.addAttachments(listOf(uri), AttachmentType.VIDEO).invokeOnCompletion { file.delete() }
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> -> viewModel.addAttachments(uris, AttachmentType.AUDIO) }

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearNotice()
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .widthIn(max = 316.dp)
                    .fillMaxWidth(0.84f),
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                HistoryDrawer(
                    onMemories = { scope.launch { drawerState.close(); showMemories = true } },
                    conversations = state.conversations,
                    currentConversationId = state.currentConversationId,
                    onSelect = { id ->
                        viewModel.selectConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onRequestRename = { conv -> pendingRenameConversation = conv },
                    onRequestDelete = { conv -> pendingDeleteConversation = conv },
                    onNewChat = {
                        viewModel.newChat()
                        scope.launch { drawerState.close() }
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                )
            }
        },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = "历史对话",
                                )
                            }
                        },
                        title = {
                            ModelPicker(state, viewModel, onOpenSettings)
                        },
                        actions = {
                            IconButton(
                                onClick = viewModel::newChat,
                                enabled = state.currentConversationId != null || state.input.isNotEmpty(),
                            ) {
                                Icon(
                                    imageVector = PersonAiIcons.NewChat,
                                    contentDescription = "新建对话",
                                )
                            }
                        },
                    )
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (state.messages.isEmpty() && !state.isStreaming) {
                        EmptyState(
                            state = state,
                            onOpenSettings = onOpenSettings,
                        )
                    } else {
                        MessageList(
                            onRemember = { message ->
                                pendingMemory = MemoryEntity(category = MemoryKind.FACT, content = message.content,
                                    sourceConversationId = message.conversationId, sourceMessageId = message.id,
                                    occurredAt = message.createdAt)
                            },
                            state = state,
                            onRetryLast = viewModel::retryLastResponse,
                            onOpenSettings = onOpenSettings,
                            onPreviewImage = { path -> previewImagePath = path },
                        )
                    }
                }
                InputBar(
                    state = state,
                    onInputChange = viewModel::onInputChange,
                    onSend = viewModel::send,
                    onStop = viewModel::stop,
                    onAttachClick = { showAttachmentSheet = true },
                    onRemoveAttachment = viewModel::removePendingAttachment,
                    onPreviewImage = { path -> previewImagePath = path },
                )
            }
        }
    }

    if (showAttachmentSheet) {
        AttachmentPickerSheet(
            onDismiss = { showAttachmentSheet = false },
            onRecordVideo = {
                showAttachmentSheet = false
                if (state.pendingAttachments.size >= AttachmentStore.MAX_ATTACHMENTS) {
                    Toast.makeText(context, "最多添加 ${AttachmentStore.MAX_ATTACHMENTS} 个附件", Toast.LENGTH_SHORT).show()
                } else try {
                    val folder = File(context.cacheDir, "video_capture").apply { mkdirs() }
                    val file = File.createTempFile("video_", ".mp4", folder)
                    recordingPath = file.absolutePath
                    val output = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    recorder.launch(Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
                        putExtra(MediaStore.EXTRA_OUTPUT, output)
                        putExtra(MediaStore.EXTRA_SIZE_LIMIT, AttachmentStore.MAX_VIDEO_BYTES)
                        clipData = android.content.ClipData.newRawUri("video", output)
                        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                } catch (_: Exception) {
                    recordingPath?.let { File(it).delete() }
                    recordingPath = null
                    Toast.makeText(context, "无法启动系统相机录像", Toast.LENGTH_SHORT).show()
                }
            },
            onPickImage = {
                showAttachmentSheet = false
                imagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onPickVideo = {
                showAttachmentSheet = false
                videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                )
            },
            onPickAudio = {
                showAttachmentSheet = false
                audioPicker.launch(arrayOf("audio/*"))
            },
        )
    }

    previewImagePath?.let { path ->
        ImagePreviewDialog(path = path, onDismiss = { previewImagePath = null })
    }

    pendingDeleteConversation?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConversation = null },
            title = { Text("删除对话") },
            text = {
                Text("确定要删除「${target.title}」吗？删除后该对话内的消息将无法恢复。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteConversation(target.id)
                        pendingDeleteConversation = null
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConversation = null }) {
                    Text("取消")
                }
            },
        )
    }

    pendingRenameConversation?.let { target ->
        var draftTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { pendingRenameConversation = null },
            title = { Text("重命名对话") },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    label = { Text("对话标题") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameConversation(target.id, draftTitle)
                        pendingRenameConversation = null
                    },
                    enabled = draftTitle.isNotBlank(),
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRenameConversation = null }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun HistoryDrawer(
    onMemories: () -> Unit,
    conversations: List<ConversationEntity>,
    currentConversationId: Long?,
    onSelect: (Long) -> Unit,
    onRequestRename: (ConversationEntity) -> Unit,
    onRequestDelete: (ConversationEntity) -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filtered = remember(conversations, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) conversations else conversations.filter { it.title.contains(q, ignoreCase = true) }
    }

    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val weekAgo = startOfToday - 6L * 24 * 60 * 60 * 1000

    val todayList = filtered.filter { it.updatedAt >= startOfToday }
    val weekList = filtered.filter { it.updatedAt in weekAgo until startOfToday }
    val earlierList = filtered.filter { it.updatedAt < weekAgo }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandEmblem(size = 38)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PersonAI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (conversations.isEmpty()) "智能对话助手" else "共 ${conversations.size} 条对话",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onMemories) { Text("记忆") }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "模型账号",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Search input
        if (conversations.size >= 3 || searchQuery.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索历史对话…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "清除搜索",
                            modifier = Modifier
                                .size(17.dp)
                                .clickable { searchQuery = "" },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = PersonAiIcons.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "未找到匹配的对话" else "暂无历史对话",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (todayList.isNotEmpty()) {
                item(key = "header_today") { DrawerSectionLabel("今天") }
                itemsIndexed(items = todayList, key = { _, it -> it.id }) { _, conversation ->
                    ConversationRow(
                        conversation = conversation,
                        selected = conversation.id == currentConversationId,
                        onClick = { onSelect(conversation.id) },
                        onRename = { onRequestRename(conversation) },
                        onDelete = { onRequestDelete(conversation) },
                    )
                }
            }
            if (weekList.isNotEmpty()) {
                item(key = "header_week") { DrawerSectionLabel("最近一周") }
                itemsIndexed(items = weekList, key = { _, it -> it.id }) { _, conversation ->
                    ConversationRow(
                        conversation = conversation,
                        selected = conversation.id == currentConversationId,
                        onClick = { onSelect(conversation.id) },
                        onRename = { onRequestRename(conversation) },
                        onDelete = { onRequestDelete(conversation) },
                    )
                }
            }
            if (earlierList.isNotEmpty()) {
                item(key = "header_earlier") { DrawerSectionLabel("更早") }
                itemsIndexed(items = earlierList, key = { _, it -> it.id }) { _, conversation ->
                    ConversationRow(
                        conversation = conversation,
                        selected = conversation.id == currentConversationId,
                        onClick = { onSelect(conversation.id) },
                        onRename = { onRequestRename(conversation) },
                        onDelete = { onRequestDelete(conversation) },
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )

        Button(
            onClick = onNewChat,
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(vertical = 13.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = PersonAiIcons.NewChat,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "新建对话",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 10.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun ConversationRow(
    conversation: ConversationEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = PersonAiIcons.ChatBubbleOutline,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 9.dp),
            ) {
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatRelativeTime(conversation.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "更多操作",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名") },
                        leadingIcon = {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除对话", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageList(
    onRemember: (ChatMessageEntity) -> Unit,
    state: ChatUiState,
    onRetryLast: () -> Unit,
    onOpenSettings: () -> Unit,
    onPreviewImage: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Follow only until the reader scrolls away. Content growth alone is not a user scroll.
    var follow by rememberSaveable(state.currentConversationId) { mutableStateOf(true) }
    var readingThinking by rememberSaveable(state.currentConversationId) { mutableStateOf(false) }
    var expandedReplyId by rememberSaveable(state.currentConversationId) { mutableStateOf<Long?>(null) }
    val scrollObserver = remember(listState, state.currentConversationId) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) follow = !listState.canScrollForward
                return Offset.Zero
            }
        }
    }
    // Keep small text conversations measured across flings. Cap both node count and text
    // volume; media-heavy and longer histories still use per-message lazy disposal.
    val groupHistory = remember(state.messages, state.attachmentsByMessage) {
        state.messages.size in 2..12 && state.attachmentsByMessage.values.sumOf { it.size } <= 3 &&
            state.messages.sumOf { it.content.length } <= 12000
    }
    // Keep the same item boundaries when a streaming reply becomes a database row.
    var groupedCount by rememberSaveable(state.currentConversationId) { mutableStateOf(0) }
    val prefix = if (follow) {
        if (groupHistory) state.messages.size else 0
    } else groupedCount.coerceAtMost(state.messages.size)
    androidx.compose.runtime.SideEffect { groupedCount = prefix }
    val historyCount = state.messages.size - prefix + (if (prefix > 0) 1 else 0)
    val bottomAnchorIndex = historyCount + (if (state.isStreaming) 1 else 0)
    val hasUserBefore = remember(state.messages) { state.messages.any { it.role == ChatMessageEntity.ROLE_USER } }

    // Warm nearby replies without evicting them by scanning the entire conversation.
    val prewarmColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val prewarmDensity = LocalDensity.current
    LaunchedEffect(state.messages, prefix, prewarmColorArgb, prewarmDensity) {
        val inlinePx = with(prewarmDensity) { 16.sp.toPx() }
        val blockPx = with(prewarmDensity) { 18.sp.toPx() }
        snapshotFlow { listState.firstVisibleItemIndex }.collectLatest { first ->
            withContext(Dispatchers.Default) {
                val start = if (prefix > 0 && first > 0) first + prefix - 1 else first
                val indices = if (prefix > 0 && first == 0) 0..prefix else listOf(0, -1, 1, -2, 2, -3, 3, -4, 4).map { start + it }
                for (index in indices) {
                    ensureActive()
                    val message = state.messages.getOrNull(index) ?: continue
                    if (message.role == ChatMessageEntity.ROLE_USER || message.isError || message.content.isBlank()) continue
                    val doc = MarkdownCache.document(message.content)
                    doc.formulas.forEach { formula ->
                        ensureActive()
                        MarkdownCache.mathBitmap(
                            latex = formula.latex,
                            display = formula.display,
                            colorArgb = prewarmColorArgb,
                            textSizePx = if (formula.display) blockPx else inlinePx,
                        )
                    }
                }
            }
        }
    }

    val isAtBottom by remember {
        derivedStateOf {
            !listState.canScrollForward
        }
    }

    LaunchedEffect(state.completedThinking, state.isStreaming) {
        if (!state.isStreaming) {
            if (readingThinking) expandedReplyId = state.messages.lastOrNull()?.id
            readingThinking = false
        } else if (state.completedThinking != null && follow) readingThinking = false
    }
    val scrolling by remember { derivedStateOf { listState.isScrollInProgress } }
    // Observe the measured bottom, not token count: a new token often changes no layout at all.
    LaunchedEffect(state.currentConversationId, bottomAnchorIndex, isAtBottom, follow, scrolling) {
        if (follow && !scrolling && !isAtBottom && bottomAnchorIndex > 0) {
            listState.scrollToItem(bottomAnchorIndex)
        }
    }

    val messageRow: @Composable (Int, ChatMessageEntity) -> Unit = { index, message ->
                val isLastMessage = index == state.messages.lastIndex && !state.isStreaming
                when {
                    message.role == ChatMessageEntity.ROLE_USER -> {
                        UserMessageBubble(
                            onRemember = { onRemember(message) },
                            message = message,
                            attachments = state.attachmentsByMessage[message.id].orEmpty(),
                            onPreviewImage = onPreviewImage,
                        )
                    }
                    message.isError -> {
                        ErrorMessageCard(
                            message = message,
                            canRetry = hasUserBefore && !state.isStreaming,
                            onRetry = onRetryLast,
                            onOpenSettings = onOpenSettings,
                        )
                    }
                    else -> {
                        AssistantMessageCard(
                            onRemember = { onRemember(message) },
                            message = message,
                            initiallyExpanded = expandedReplyId == message.id || (readingThinking && index == state.messages.lastIndex),
                            onReadThinking = { follow = false },
                            showRegenerate = isLastMessage && hasUserBefore,
                            onRegenerate = onRetryLast,
                        )
                    }
                }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().nestedScroll(scrollObserver),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (prefix > 0) {
                item(key = "history_${state.currentConversationId}") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        repeat(prefix) { index ->
                            val message = state.messages[index]
                            key(message.id) { messageRow(index, message) }
                        }
                    }
                }
            }
            itemsIndexed(
                items = state.messages.subList(prefix, state.messages.size),
                key = { _, msg -> msg.id },
                contentType = { _, msg -> if (msg.isError) "error" else msg.role },
            ) { index, message -> messageRow(prefix + index, message) }
            if (state.isStreaming) {
                item(key = "streaming") {
                    StreamingAssistantCard(state.streamingText.orEmpty(), state.reasoningPreview,
                        state.completedThinking, readingThinking) { expanded ->
                        readingThinking = expanded
                        if (expanded) follow = false
                        else {
                            scope.launch {
                                androidx.compose.runtime.withFrameNanos { }
                                if (!listState.canScrollForward) follow = true
                            }
                        }
                    }
                }
            }
            item(key = "bottom_anchor") {
                Spacer(Modifier.height(2.dp))
            }
        }

        AnimatedVisibility(
            visible = !isAtBottom && (state.messages.isNotEmpty() || state.isStreaming),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = {
                    scope.launch {
                        listState.animateScrollToItem(bottomAnchorIndex)
                        follow = true
                    }
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "回到底部",
                )
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    onRemember: () -> Unit,
    message: ChatMessageEntity,
    attachments: List<AttachmentEntity>,
    onPreviewImage: (String) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bubbleBg = if (isDark) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val bubbleFg = if (isDark) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 44.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (attachments.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                attachments.forEach { attachment ->
                    MessageAttachmentCard(attachment = attachment, onPreviewImage = onPreviewImage)
                }
            }
        }
        if (message.content.isNotBlank()) {
            Surface(
                color = bubbleBg,
                contentColor = bubbleFg,
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 5.dp,
                ),
                shadowElevation = 0.5.dp,
            ) {
                SelectionContainer {
                    Text(
                        text = message.content,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyLarge.copy(color = bubbleFg),
                    )
                }
            }
            MessageActionChip(Icons.Filled.Add, "记住这条", onClick = onRemember)
        }
    }
}

@Composable
private fun MessageAttachmentCard(
    attachment: AttachmentEntity,
    onPreviewImage: (String) -> Unit,
) {
    val context = LocalContext.current
    val type = AttachmentType.fromKey(attachment.type)
    when (type) {
        AttachmentType.IMAGE, AttachmentType.VIDEO -> {
            val bitmap = rememberMediaThumbnail(attachment.localPath, type, maxPx = 640)
            val shape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .width(212.dp)
                    .heightIn(min = 90.dp, max = 250.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable {
                        if (type == AttachmentType.IMAGE) {
                            onPreviewImage(attachment.localPath)
                        } else {
                            openAttachment(context, attachment)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = attachment.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp, max = 250.dp)
                            .then(
                                if (type == AttachmentType.VIDEO) Modifier.height(148.dp) else Modifier,
                            ),
                    )
                } else {
                    Icon(
                        imageVector = if (type == AttachmentType.VIDEO) {
                            PersonAiIcons.VideoCam
                        } else {
                            PersonAiIcons.ImageIcon
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .padding(28.dp)
                            .size(32.dp),
                    )
                }
                if (type == AttachmentType.VIDEO) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "播放视频",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    if (attachment.durationMs > 0) {
                        Text(
                            text = formatDuration(attachment.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        AttachmentType.AUDIO -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .widthIn(max = 250.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { openAttachment(context, attachment) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = PersonAiIcons.AudioNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(formatFileSize(attachment.sizeBytes))
                                if (attachment.durationMs > 0) {
                                    append(" · ")
                                    append(formatDuration(attachment.durationMs))
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "播放音频",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberMediaThumbnail(
    path: String,
    type: AttachmentType,
    maxPx: Int,
): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, type, maxPx) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (type == AttachmentType.VIDEO) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(path)
                        val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        frame?.let { scaleBitmap(it, maxPx).asImageBitmap() }
                    } finally {
                        runCatching { retriever.release() }
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) {
                        sample *= 2
                    }
                    val decoded = BitmapFactory.decodeFile(
                        path,
                        BitmapFactory.Options().apply { inSampleSize = sample },
                    ) ?: return@runCatching null
                    scaleBitmap(decoded, maxPx).asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return bitmap
}

private fun scaleBitmap(source: Bitmap, maxPx: Int): Bitmap {
    val longest = max(source.width, source.height)
    if (longest <= maxPx) return source
    val ratio = maxPx.toFloat() / longest
    return Bitmap.createScaledBitmap(
        source,
        (source.width * ratio).toInt().coerceAtLeast(1),
        (source.height * ratio).toInt().coerceAtLeast(1),
        true,
    )
}

private fun openAttachment(context: Context, attachment: AttachmentEntity) {
    try {
        val file = File(attachment.localPath)
        if (!file.exists()) {
            Toast.makeText(context, "附件文件已不存在", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "打开附件").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, "没有可打开此附件的应用", Toast.LENGTH_SHORT).show()
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return ""
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format(Locale.getDefault(), "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun AssistantMessageCard(
    onRemember: () -> Unit,
    message: ChatMessageEntity,
    initiallyExpanded: Boolean,
    onReadThinking: () -> Unit,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Header: Avatar + Name + Time
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistantAvatar()
            Text(
                text = "PersonAI",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = formatTimeOfDay(message.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        }

        message.reasoning?.let { reasoning ->
            var expanded by rememberSaveable(message.id) { mutableStateOf(initiallyExpanded) }
            ThinkingSection(reasoning, message.reasoningMs, expanded) {
                expanded = it
                if (it) onReadThinking()
            }
        }

        MarkdownContent(markdown = message.content, modifier = Modifier.fillMaxWidth())

        // Action Bar: Copy + Regenerate
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MessageActionChip(
                icon = if (copied) Icons.Filled.Check else PersonAiIcons.ContentCopy,
                label = if (copied) "已复制" else "复制",
                highlighted = copied,
                onClick = {
                    copyTextToClipboard(context, "PersonAI Reply", message.content)
                    copied = true
                },
            )
            MessageActionChip(Icons.Filled.Add, "记住这条", onClick = onRemember)
            if (showRegenerate) {
                MessageActionChip(
                    icon = Icons.Filled.Refresh,
                    label = "重新生成",
                    highlighted = false,
                    onClick = onRegenerate,
                )
            }
            message.speedLabel?.let { speed ->
                Spacer(Modifier.weight(1f))
                Text(speed, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MessageActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(14.dp),
            tint = tint,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
private fun ThinkingSection(text: String, durationMs: Long?, expanded: Boolean, live: Boolean = false, onExpand: (Boolean) -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val duration = when {
        durationMs == null -> ""
        durationMs < 1000 -> "（用时不足 1 秒）"
        else -> "（用时 ${durationMs / 1000} 秒）"
    }
    Row(
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .semantics { stateDescription = if (expanded) "已展开" else "已折叠" }
            .clickable(onClickLabel = if (expanded) "收起思考内容" else "展开思考内容") { onExpand(!expanded) }
            .heightIn(min = 44.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (live) "思考过程" else "已思考$duration", color = tint, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(8.dp))
        androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
            val points = if (expanded) listOf(Offset(.2f,.35f), Offset(.5f,.65f), Offset(.8f,.35f))
                else listOf(Offset(.35f,.2f), Offset(.65f,.5f), Offset(.35f,.8f))
            points.zipWithNext { a, b -> drawLine(tint, a * size.width, b * size.width, 1.6.dp.toPx()) }
        }
    }
    if (live || expanded) {
        val viewport = if (expanded) Modifier else {
            val height = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() * 3 }
            Modifier.heightIn(max = height).verticalScroll(rememberScrollState(), enabled = false, reverseScrolling = true)
        }
        MarkdownContent(
            markdown = text, textColor = tint,
            isStreaming = live, enableSelection = !live,
            modifier = Modifier.fillMaxWidth().drawBehind {
                val x = 10.dp.toPx()
                drawCircle(tint.copy(alpha = .65f), 3.dp.toPx(), Offset(x, x))
                if (size.height > 2 * x) drawLine(tint.copy(alpha = .35f), Offset(x, 2 * x),
                    Offset(x, size.height), 1.dp.toPx())
            }.padding(start = 26.dp, end = 6.dp, bottom = 8.dp).then(viewport),
        )
    }
}

@Composable
internal fun StreamingAssistantCard(
    text: String, preview: String, thinking: CompletedThinking?, expanded: Boolean, onExpand: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistantAvatar()
            Text(
                text = "PersonAI",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (text.isNotEmpty()) {
                Text("正在回复…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            } else if (preview.isBlank()) {
                ThinkingDotsIndicator()
            }
        }

        if (thinking != null) {
            ThinkingSection(thinking.text, thinking.durationMs, expanded, onExpand = onExpand)
        } else if (text.isEmpty() && preview.isNotBlank()) {
            ThinkingSection(preview, null, expanded, live = true, onExpand = onExpand)
        }
        if (text.isNotEmpty()) {
            MarkdownContent(
                markdown = text,
                isStreaming = true,
                enableSelection = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ThinkingDotsIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "thinking_dots")
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1050
                        0.3f at 0
                        1.0f at 300
                        0.3f at 700
                        0.3f at 1050
                    },
                    repeatMode = RepeatMode.Restart,
                    initialStartOffset = androidx.compose.animation.core.StartOffset(index * 180),
                ),
                label = "dot_$index",
            )
            Box(
                modifier = Modifier
                    .size(7.5.dp)
                    .graphicsLayer { this.alpha = alpha }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun ErrorMessageCard(
    message: ChatMessageEntity,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val needsSettings = message.content.contains("API Key", ignoreCase = true) ||
        message.content.contains("401") ||
        message.content.contains("404")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 0.8.dp,
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            if (canRetry || needsSettings) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canRetry) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onRetry),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "重试",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    if (needsSettings) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenSettings),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "检查设置",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantAvatar() {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF6750A4), Color(0xFF4F46E5)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = PersonAiIcons.Sparkles,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun BrandEmblem(size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.3f).dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF6750A4), Color(0xFF4338CA)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = "P",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size * 0.48f).sp,
                lineHeight = (size * 0.5f).sp,
            )
            Icon(
                imageVector = PersonAiIcons.Sparkles,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size((size * 0.28f).dp),
            )
        }
    }
}

@Composable
private fun EmptyState(
    state: ChatUiState,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BrandEmblem(size = 64)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "你好，有什么可以帮你？",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )

        if (state.book.accounts.isEmpty()) {
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "尚未添加模型账号",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "添加服务商和 API Key 后即可开始对话",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    FilledTonalButton(onClick = onOpenSettings) {
                        Text("模型账号")
                    }
                }
            }
        }

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentPickerSheet(
    onDismiss: () -> Unit,
    onRecordVideo: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "添加附件",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 20.dp, bottom = 6.dp),
            )
            AttachmentOption(
                icon = PersonAiIcons.ImageIcon,
                title = "图片",
                subtitle = "从相册选择图片，最多 ${AttachmentStore.MAX_ATTACHMENTS} 张",
                onClick = onPickImage,
            )
            AttachmentOption(
                icon = PersonAiIcons.VideoCam,
                title = "录制视频",
                subtitle = "打开系统相机录像，最大 20 MB",
                onClick = onRecordVideo,
            )
            AttachmentOption(
                icon = Icons.Filled.PlayArrow,
                title = "选择视频",
                subtitle = "选择视频文件，单个最大 20 MB",
                onClick = onPickVideo,
            )
            AttachmentOption(
                icon = PersonAiIcons.AudioNote,
                title = "音频",
                subtitle = "选择音频文件，单个最大 10 MB",
                onClick = onPickAudio,
            )
        }
    }
}

@Composable
private fun AttachmentOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PendingAttachmentTile(
    pending: PendingAttachment,
    onRemove: () -> Unit,
    onPreviewImage: (String) -> Unit,
) {
    Box(modifier = Modifier.size(74.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = pending.type == AttachmentType.IMAGE) {
                    if (pending.type == AttachmentType.IMAGE) {
                        onPreviewImage(pending.localPath)
                    }
                },
        ) {
            when (pending.type) {
                AttachmentType.IMAGE, AttachmentType.VIDEO -> {
                    val bitmap = rememberMediaThumbnail(pending.localPath, pending.type, maxPx = 240)
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = pending.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = if (pending.type == AttachmentType.VIDEO) {
                                    PersonAiIcons.VideoCam
                                } else {
                                    PersonAiIcons.ImageIcon
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        if (pending.type == AttachmentType.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }

                AttachmentType.AUDIO -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = PersonAiIcons.AudioNote,
                            contentDescription = pending.name,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        if (pending.durationMs > 0) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = formatDuration(pending.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "移除附件",
                tint = Color.White,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun InputBar(
    state: ChatUiState,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttachClick: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onPreviewImage: (String) -> Unit,
) {
    val canSend = state.input.isNotBlank() || state.pendingAttachments.isNotEmpty()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = 0.9.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.pendingAttachments.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(items = state.pendingAttachments, key = { it.id }) { pending ->
                                PendingAttachmentTile(
                                    pending = pending,
                                    onRemove = { onRemoveAttachment(pending.id) },
                                    onPreviewImage = onPreviewImage,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onAttachClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "添加附件",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(23.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (state.input.isEmpty()) {
                                Text(
                                    text = if (state.pendingAttachments.isEmpty()) {
                                        "发消息给 PersonAI…"
                                    } else {
                                        "补充说明（可选）…"
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            }
                            BasicTextField(
                                value = state.input,
                                onValueChange = onInputChange,
                                maxLines = 5,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        val active = state.isStreaming || canSend
                        val buttonBg = when {
                            state.isStreaming -> MaterialTheme.colorScheme.errorContainer
                            canSend -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                        val buttonFg = when {
                            state.isStreaming -> MaterialTheme.colorScheme.onErrorContainer
                            canSend -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(buttonBg)
                                .clickable(enabled = active) {
                                    if (state.isStreaming) {
                                        onStop()
                                    } else {
                                        if (state.isConfigured && canSend) {
                                            keyboard?.hide()
                                            focusManager.clearFocus()
                                        }
                                        onSend()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isStreaming) {
                                    PersonAiIcons.StopRounded
                                } else {
                                    PersonAiIcons.ArrowUp
                                },
                                contentDescription = if (state.isStreaming) "停止生成" else "发送",
                                tint = buttonFg,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImagePreviewDialog(
    path: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val bitmap = rememberMediaThumbnail(path, AttachmentType.IMAGE, maxPx = 1800)
        var scale by remember(path) { mutableFloatStateOf(1f) }
        var offset by remember(path) { mutableStateOf(Offset.Zero) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .pointerInput(path) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                }
                .pointerInput(path) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        offset = if (newScale <= 1f) {
                            Offset.Zero
                        } else {
                            val maxX = this.size.width * (newScale - 1f) / 2f
                            val maxY = this.size.height * (newScale - 1f) / 2f
                            Offset(
                                (offset.x + pan.x).coerceIn(-maxX, maxX),
                                (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    }
                },
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "图片预览",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "关闭预览",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }

            Text(
                text = "双指缩放 · 双击放大 · 点击右上角关闭",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
            )
        }
    }
}

private fun formatTimeOfDay(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun formatRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 24 * 3_600_000L -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        diff < 7 * 24 * 3_600_000L -> "${diff / (24 * 3_600_000L)} 天前"
        else -> SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(timestamp))
    }
}
