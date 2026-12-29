package com.euuen.personai.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.euuen.personai.data.settings.Account
import com.euuen.personai.data.settings.PROVIDER_PRESETS
import com.euuen.personai.ui.icons.PersonAiIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val draft = viewModel.draft
    var deleting by remember { mutableStateOf<Account?>(null) }
    val back: () -> Unit = { if (draft == null) onBack() else viewModel.close() }
    BackHandler(onBack = back)
    Scaffold(topBar = {
        TopAppBar(title = {
            Text(when {
                draft == null -> "模型账号"
                book.accounts.any { it.id == draft.id } -> "编辑模型账号"
                else -> "添加模型账号"
            })
        }, navigationIcon = {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
        })
    }) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()
        if (draft != null) {
            AccountEditor(draft, viewModel, modifier)
        } else {
            LazyColumn(modifier, contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("同一服务商可添加多个模型账号，在聊天页左上角切换。所有模型账号共享记忆。",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(book.accounts, key = { it.id }) { account ->
                    Card(onClick = { viewModel.edit(account) }, enabled = !viewModel.busy) {
                        ListItem(
                            headlineContent = { Text(account.name) },
                            overlineContent = { Text(account.providerLabel + if (book.activeId == account.id) " · 当前使用" else "") },
                            supportingContent = { Text("${account.baseUrl}\n${account.choices.size} 个模型 · ${account.model}") },
                            trailingContent = {
                                IconButton(onClick = { deleting = account }) { Icon(Icons.Default.Delete, "删除模型账号") }
                            },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        )
                    }
                }
                item {
                    Button(onClick = { viewModel.edit() }, enabled = !viewModel.busy, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, null)
                        Text("添加模型账号")
                    }
                    viewModel.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    deleting?.let { account ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("删除模型账号「${account.name}」？") },
            text = { Text("将移除密钥和模型列表，保留聊天记录和全局记忆。") },
            confirmButton = { TextButton(onClick = { viewModel.remove(account.id); deleting = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountEditor(account: Account, vm: SettingsViewModel, modifier: Modifier) {
    var visible by remember(account.provider, account.baseUrl) { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val enabled = !vm.busy
    val full = Modifier.fillMaxWidth()
    val colors = MaterialTheme.colorScheme
    val fields = TextFieldDefaults.colors(
        focusedContainerColor = colors.surfaceContainerHigh,
        unfocusedContainerColor = colors.surfaceContainerHigh,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
    )
    val shape = RoundedCornerShape(14.dp)
    val fetch: () -> Unit = {
        focus.clearFocus()
        vm.submit(fetchOnly = true) { picking = true }
    }
    val pick: () -> Unit = {
        focus.clearFocus()
        if (account.choices.isEmpty()) fetch() else picking = true
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(full, shape = RoundedCornerShape(22.dp), color = colors.surfaceContainerLow) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("模型账号与接口", style = MaterialTheme.typography.titleMedium)
                    TextField(account.name, { vm.change(account.copy(name = it)) }, full, enabled = enabled,
                        label = { Text("模型账号名称") }, placeholder = { Text("例如：个人、工作") },
                        singleLine = true, colors = fields, shape = shape)
                    Text("服务商", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    Surface(shape = shape, color = colors.surfaceContainerHigh) {
                        Row(full.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            PROVIDER_PRESETS.forEach { preset ->
                                val selected = account.provider == preset.id
                                Surface(selected = selected, onClick = { focus.clearFocus(); vm.provider(preset) },
                                    enabled = enabled, modifier = Modifier.weight(if (preset.label == "OpenCode Go") 1.35f else 1f),
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) colors.primaryContainer else Color.Transparent,
                                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant) {
                                    Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                                        Text(preset.label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    TextField(account.baseUrl, vm::endpoint, full, enabled = enabled, singleLine = true,
                        label = { Text("接口地址 · Base URL") }, placeholder = { Text("https://example.com/v1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), colors = fields, shape = shape)
                    TextField(account.apiKey, vm::key, full, enabled = enabled, label = { Text("API Key") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = fields, shape = shape, trailingIcon = {
                            IconButton(onClick = { visible = !visible }) {
                                Icon(if (visible) PersonAiIcons.VisibilityOff else PersonAiIcons.Visibility, if (visible) "隐藏密钥" else "显示密钥")
                            }
                        })
                }
            }
            Surface(full, shape = RoundedCornerShape(22.dp), color = colors.surfaceContainerLow) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("默认模型", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = fetch, enabled = enabled && account.apiKey.isNotBlank()) {
                            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (account.models.isEmpty()) "获取模型" else "刷新 · ${account.models.size} 个")
                        }
                    }
                    Surface(onClick = pick, enabled = enabled, color = colors.surfaceContainerHigh, shape = shape) {
                        Row(full.padding(horizontal = 16.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(account.model.ifBlank { "选择模型" }, Modifier.weight(1f), maxLines = 2,
                                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                                color = if (account.model.isBlank()) colors.onSurfaceVariant else colors.onSurface)
                            Icon(Icons.Default.ArrowDropDown, "展开模型列表")
                        }
                    }
                    TextButton(onClick = { focus.clearFocus(); manual = true }, enabled = enabled,
                        modifier = Modifier.align(Alignment.End)) { Text("手动输入模型 ID") }
                }
            }
        }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
            vm.error?.let { Text(it, Modifier.padding(bottom = 8.dp), color = colors.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = { focus.clearFocus(); vm.submit { picking = true } }, enabled = enabled,
                modifier = full.heightIn(min = 52.dp), shape = RoundedCornerShape(16.dp)) {
                if (vm.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text(if (account.model.isBlank()) "下一步：选择模型" else "保存模型账号", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    if (picking) {
        var query by remember { mutableStateOf("") }
        val results = remember(query, account) { account.choices.filter { it.contains(query.trim(), ignoreCase = true) } }
        ModalBottomSheet(onDismissRequest = { picking = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(0.8f).imePadding().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("选择默认模型", style = MaterialTheme.typography.titleLarge)
                TextField(query, { query = it }, full, singleLine = true, shape = shape, colors = fields,
                    leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("搜索 ${account.choices.size} 个模型") })
                LazyColumn(Modifier.weight(1f)) {
                    if (results.isEmpty()) item { Text("没有匹配的模型", Modifier.padding(16.dp)) }
                    items(results, key = { it }) { model ->
                        val selected = account.model == model
                        Surface(onClick = { vm.change(account.copy(model = model)); picking = false }, shape = shape,
                            color = if (selected) colors.secondaryContainer else Color.Transparent) {
                            Row(full.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(model, Modifier.weight(1f))
                                if (selected) Icon(Icons.Default.Check, "已选择", tint = colors.primary)
                            }
                        }
                    }
                }
                TextButton(onClick = { picking = false; manual = true }, modifier = full) { Text("手动输入模型 ID") }
            }
        }
    }
    if (manual) {
        var id by remember { mutableStateOf(account.model) }
        AlertDialog(onDismissRequest = { manual = false }, title = { Text("手动输入模型 ID") },
            text = { OutlinedTextField(id, { id = it }, full, singleLine = true, shape = shape, label = { Text("模型 ID") }) },
            confirmButton = { TextButton(enabled = id.isNotBlank(), onClick = {
                vm.change(account.copy(model = id.trim())); manual = false
            }) { Text("确定") } },
            dismissButton = { TextButton(onClick = { manual = false }) { Text("取消") } })
    }
}
