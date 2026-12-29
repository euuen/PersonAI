package com.euuen.personai.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val PROVIDER_OPENCODE_GO = "opencode_go"
const val PROVIDER_DEEPSEEK = "deepseek"
const val PROVIDER_CUSTOM = "custom"

data class ProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
)

val PROVIDER_PRESETS = listOf(
    ProviderPreset(
        id = PROVIDER_OPENCODE_GO,
        label = "OpenCode Go",
        baseUrl = "https://opencode.ai/inference/go/openai/v1",
        defaultModel = "deepseek-v4.1-flash",
    ),
    ProviderPreset(
        id = PROVIDER_DEEPSEEK,
        label = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
    ),
    ProviderPreset(
        id = PROVIDER_CUSTOM,
        label = "自定义",
        baseUrl = "",
        defaultModel = "",
    ),
)

val DEFAULT_PROVIDER = PROVIDER_OPENCODE_GO
val DEFAULT_BASE_URL = PROVIDER_PRESETS.first { it.id == DEFAULT_PROVIDER }.baseUrl

@Serializable
data class Account(
    val id: String,
    val name: String,
    val provider: String = DEFAULT_PROVIDER,
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val model: String = "",
    val models: List<String> = emptyList(),
    val manualModels: List<String> = emptyList(),
) {
    val providerLabel get() = PROVIDER_PRESETS.firstOrNull { it.id == provider }?.label ?: "自定义"
    val choices get() = (listOf(model) + manualModels + models).filter { it.isNotBlank() }.distinct()
    override fun toString() = "Account(id=$id)"
}

@Serializable
data class AccountBook(val accounts: List<Account> = emptyList(), val activeId: String? = null) {
    val active get() = accounts.find { it.id == activeId }

    fun save(account: Account): AccountBook {
        require(accounts.none { it.id != account.id && it.name.equals(account.name, true) })
        val updated = if (accounts.any { it.id == account.id }) {
            accounts.map { if (it.id == account.id) account else it }
        } else accounts + account
        return AccountBook(updated, activeId ?: account.id)
    }

    fun select(id: String, model: String): AccountBook {
        val target = accounts.first { it.id == id }
        require(model in target.choices)
        return save(target.copy(model = model)).copy(activeId = id)
    }

    fun remove(id: String): AccountBook = copy(
        accounts = accounts.filterNot { it.id == id },
        activeId = activeId?.takeUnless { it == id },
    )
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class MemoryOptions(val enabled: Boolean = true, val automatic: Boolean = true)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BOOK = stringPreferencesKey("account_book_v1")
        val PROVIDER = stringPreferencesKey("provider")
        val BASE_URL = stringPreferencesKey("base_url")
        val API_KEY = stringPreferencesKey("api_key")
        val MODEL = stringPreferencesKey("model")
        val MEMORY = booleanPreferencesKey("memory_enabled")
        val AUTO = booleanPreferencesKey("automatic_memory")
    }

    private fun read(prefs: Preferences): AccountBook {
        prefs[Keys.BOOK]?.let { return Json.decodeFromString<AccountBook>(it) }
        val key = prefs[Keys.API_KEY]?.takeIf { it.isNotBlank() } ?: return AccountBook()
        val provider = prefs[Keys.PROVIDER] ?: DEFAULT_PROVIDER
        val preset = PROVIDER_PRESETS.firstOrNull { it.id == provider }
        val model = prefs[Keys.MODEL] ?: preset?.defaultModel.orEmpty()
        val account = Account(
            id = "legacy", name = preset?.label ?: "原账号", provider = provider,
            baseUrl = prefs[Keys.BASE_URL] ?: preset?.baseUrl.orEmpty(), apiKey = key,
            model = model, models = listOf(model),
        )
        return AccountBook(listOf(account), account.id)
    }

    val settings: Flow<AccountBook> = context.dataStore.data.map(::read)

    val memoryOptions = context.dataStore.data.map {
        MemoryOptions(it[Keys.MEMORY] ?: true, it[Keys.AUTO] ?: true)
    }

    suspend fun setMemoryOptions(options: MemoryOptions) {
        context.dataStore.edit {
            it[Keys.MEMORY] = options.enabled
            it[Keys.AUTO] = options.automatic
        }
    }

    suspend fun update(change: (AccountBook) -> AccountBook) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BOOK] = Json.encodeToString(AccountBook.serializer(), change(read(prefs)))
            prefs.remove(Keys.PROVIDER)
            prefs.remove(Keys.BASE_URL)
            prefs.remove(Keys.API_KEY)
            prefs.remove(Keys.MODEL)
        }
    }
}
