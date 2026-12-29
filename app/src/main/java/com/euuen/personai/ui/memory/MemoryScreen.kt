package com.euuen.personai.ui.memory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.euuen.personai.data.local.MemoryEntity
import com.euuen.personai.data.local.MemoryKind
import com.euuen.personai.data.memory.*
import com.euuen.personai.data.settings.MemoryOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun Categories(selected: MemoryKind?, all: Boolean, change: (MemoryKind?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (all) FilterChip(selected == null, { change(null) }, { Text("全部") })
        MemoryKind.entries.forEach { kind ->
            FilterChip(selected == kind, { change(kind) }, { Text(kind.label) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(repository: MemoryRepository, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val rows by repository.entries.collectAsStateWithLifecycle(emptyList())
    val options by repository.options.collectAsStateWithLifecycle(MemoryOptions())
    val status by repository.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<MemoryKind?>(null) }
    var editing by remember { mutableStateOf<MemoryEntity?>(null) }
    var deleting by remember { mutableStateOf<MemoryEntity?>(null) }
    var showExpired by rememberSaveable { mutableStateOf(false) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(60_000); value = System.currentTimeMillis() }
    }
    val groups = remember(rows, category, query, now) {
        rows.filter { (category == null || it.category == category) &&
            "${it.content} ${it.tags} ${memoryDate(it.occurredAt)}".contains(query.trim(), true) }
            .sortedByDescending { it.occurredAt }.groupBy { if (it.expired(now)) "已过期" else memoryDate(it.occurredAt) }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text("我的记忆") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
        }, actions = {
            IconButton(onClick = { editing = MemoryEntity(category = category ?: MemoryKind.FACT, content = "") }) {
                Icon(Icons.Default.Add, "添加记忆")
            }
        })
    }) { padding ->
        LazyColumn(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("对话使用记忆", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Switch(options.enabled, { scope.launch { repository.configure(options.copy(enabled = it)) } })
                        }
                        Text("所有模型账号共享。相关记忆会随对话发送给当前服务商。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("自动整理记忆", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Switch(options.enabled && options.automatic, { scope.launch { repository.configure(options.copy(automatic = it)) } }, enabled = options.enabled)
                        }
                        Text("回复后，使用本轮模型额外分析用户文字和相关记忆，可能产生费用。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (options.enabled && options.automatic) status?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text("搜索内容、标签或日期") })
                Categories(category, true) { category = it }
            }
            if (groups.isEmpty()) item {
                Text(if (rows.isEmpty()) "还没有记忆。点右上角 + 添加，或在对话中点「记住这条」。" else "没有匹配的记忆",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            groups.keys.sortedDescending().sortedBy { it == "已过期" }.forEach { date ->
                val entries = groups.getValue(date)
                val expired = date == "已过期"
                item(key = date) {
                    if (expired) TextButton(onClick = { showExpired = !showExpired }) {
                        Text("已过期 · ${entries.size} 条  ${if (showExpired) "收起" else "展开"}")
                    } else Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (!expired || showExpired) items(entries, key = { it.id }) { row ->
                    Card(onClick = { editing = row }, shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, bottom = 12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val origin = if (row.userEdited) "手动" else "自动"
                                Text("${row.category.label} · $origin" + (row.expiresAt?.let { " · ${memoryDate(it)} 过期" } ?: ""),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(row.content)
                                if (row.tags.isNotBlank()) Text(row.tags, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { deleting = row }) { Icon(Icons.Default.Delete, "删除记忆") }
                        }
                    }
                }
            }
        }
    }
    editing?.let { row -> MemoryEditor(row, repository) { editing = null } }
    deleting?.let { row ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("删除这条记忆？") },
            text = { Text(row.content, maxLines = 4) },
            confirmButton = { TextButton(onClick = { scope.launch { repository.delete(row); deleting = null } }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } })
    }
}

@Composable
fun MemoryEditor(row: MemoryEntity, repository: MemoryRepository, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var kind by remember(row) { mutableStateOf(row.category) }
    var content by remember(row) { mutableStateOf(row.content) }
    var tags by remember(row) { mutableStateOf(row.tags) }
    var date by remember(row) { mutableStateOf(memoryDate(row.occurredAt)) }
    var saving by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    val time = if (date == memoryDate(row.occurredAt)) row.occurredAt else parseMemoryDate(date)
    val error = when {
        time == null -> "日期格式应为 YYYY-MM-DD"
        content.length > 1000 -> "请精简到 1000 字以内"
        MemoryPrompts.sensitive(content + tags) -> "请移除密钥、密码等敏感内容"
        failure -> "保存失败，请重试"
        else -> null
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text(if (row.id == 0L) "添加记忆" else "编辑记忆") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Categories(kind, false) { kind = it ?: kind }
                OutlinedTextField(content, { content = it; failure = false }, label = { Text("记忆内容") }, minLines = 3, maxLines = 7)
                OutlinedTextField(tags, { tags = it.take(100) }, label = { Text("标签（逗号分隔）") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("发生日期") }, singleLine = true)
                Text(error ?: (kind.days?.let { "自发生日起 $it 天内使用，过期后仍可查看。" } ?: "手动保存的记忆不会被自动整理覆盖。"),
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        }, confirmButton = {
            TextButton(enabled = !saving && error == null && content.isNotBlank(), onClick = {
                val occurred = time ?: return@TextButton
                saving = true
                scope.launch {
                    try {
                        repository.save(row.copy(category = kind, content = content.trim(), tags = tags.trim().replace('，', ','),
                            occurredAt = occurred, expiresAt = kind.expiry(occurred)))
                        dismiss()
                    } catch (_: android.database.SQLException) { failure = true; saving = false }
                }
            }) { Text("保存") }
        }, dismissButton = { TextButton(onClick = dismiss) { Text("取消") } })
}
