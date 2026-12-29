package com.euuen.personai.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euuen.personai.data.settings.AccountBook

internal fun AccountBook.search(query: String) = accounts.mapNotNull { account ->
    val terms = query.trim().split(Regex("\\s+"))
    val models = account.choices.filter { model ->
        val label = "${account.name} ${account.providerLabel} $model"
        terms.all { label.contains(it, ignoreCase = true) }
    }
    if (models.isEmpty() && query.isNotBlank()) null else account to models
}

@Composable
internal fun ModelPicker(state: ChatUiState, vm: ChatViewModel, openSettings: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val active = state.book.active
    Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable { open = true }.padding(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f, fill = false)) {
            Text(active?.model ?: "选择模型", style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(active?.name, state.currentConversationTitle).joinToString(" · ").ifEmpty { "PersonAI" },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ArrowDropDown, "切换模型")
    }
    if (!open) return
    var query by remember { mutableStateOf("") }
    val matches = remember(state.book, query) { state.book.search(query) }
    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth().heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("选择模型", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { open = false; openSettings() }) { Text("模型账号") }
                    IconButton(onClick = { open = false }) { Icon(Icons.Default.Close, "关闭") }
                }
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(16.dp), placeholder = { Text("搜索模型、模型账号或服务商") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "清空") } })
                if (state.currentConversationId != null) {
                    Text("继续对话时，历史消息、附件和启用的相关记忆会发送给所选服务商。", Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.modelError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    if (matches.isEmpty()) item {
                        Text(if (state.book.accounts.isEmpty()) "请先添加模型账号" else "没有匹配的模型", Modifier.padding(vertical = 24.dp))
                    }
                    matches.forEach { (account, models) ->
                        item(key = account.id) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(listOf(account.name, account.providerLabel).distinct().joinToString(" · "),
                                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { vm.refreshModels(account) }, enabled = state.refreshingId == null) {
                                    Text(if (state.refreshingId == account.id) "获取中…" else "刷新模型")
                                }
                            }
                        }
                        items(models, key = { "${account.id}:$it" }) { model ->
                            val selected = active?.id == account.id && active.model == model
                            Surface(onClick = { vm.selectModel(account.id, model); open = false },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(model, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                    if (selected) Icon(Icons.Default.Check, "已选择", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
