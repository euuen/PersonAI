package com.euuen.personai.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euuen.personai.data.remote.ChatApiClient
import com.euuen.personai.data.settings.Account
import com.euuen.personai.data.settings.AccountBook
import com.euuen.personai.data.settings.ProviderPreset
import com.euuen.personai.data.settings.SettingsRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)
    private val client = ChatApiClient()
    val book = repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AccountBook())
    var draft by mutableStateOf<Account?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var job: Job? = null

    fun edit(account: Account? = null) {
        error = null
        draft = account ?: Account(UUID.randomUUID().toString(), "")
    }

    fun close() {
        job?.cancel()
        draft = null
        busy = false
        error = null
    }

    fun change(value: Account) {
        error = null
        draft = value
    }

    fun provider(preset: ProviderPreset) {
        val old = draft ?: return
        if (old.provider != preset.id) change(Account(old.id, old.name, preset.id, preset.baseUrl))
    }

    fun endpoint(url: String) {
        val old = draft ?: return
        change(Account(old.id, old.name, old.provider, url))
    }

    fun key(value: String) {
        val old = draft ?: return
        change(Account(old.id, old.name, old.provider, old.baseUrl, apiKey = value))
    }

    private fun runAction(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "无法保存模型账号，请检查名称或重试"
            } finally {
                if (coroutineContext[Job]?.isActive == true) busy = false
            }
        }
    }

    fun remove(id: String) = runAction { repository.update { it.remove(id) } }

    fun submit(fetchOnly: Boolean = false, onModelsReady: () -> Unit = {}) {
        val input = draft ?: return
        val account = input.copy(name = input.name.trim(), baseUrl = input.baseUrl.trim().trimEnd('/'),
            apiKey = input.apiKey.trim(), model = input.model.trim())
        val url = account.baseUrl.toHttpUrlOrNull()
        error = when {
            !fetchOnly && account.name.isEmpty() -> "请填写模型账号名称"
            !fetchOnly && book.value.accounts.any { it.id != account.id && it.name.equals(account.name, true) } -> "模型账号名称已使用，请换一个名称"
            url == null || !url.isHttps || url.query != null || url.fragment != null || url.username.isNotEmpty() || url.password.isNotEmpty() -> "请填写 HTTPS 接口根地址，例如 https://api.deepseek.com/v1"
            account.apiKey.isEmpty() -> "请填写 API Key"
            else -> null
        }
        if (error != null) return
        runAction {
            if (fetchOnly || account.model.isBlank()) {
                if (!fetchOnly && account.choices.isNotEmpty()) {
                    onModelsReady()
                    return@runAction
                }
                try {
                    val models = client.listModels(account.baseUrl, account.apiKey)
                    draft = account.copy(models = models)
                    onModelsReady()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = "获取模型失败，请检查地址和密钥，或手动填写模型 ID 后保存。"
                    return@runAction
                }
            } else {
                val result = if (account.model in account.models) account else account.copy(
                    manualModels = (account.manualModels + account.model).distinct(),
                )
                repository.update { it.save(result) }
                draft = null
            }
        }
    }
}
