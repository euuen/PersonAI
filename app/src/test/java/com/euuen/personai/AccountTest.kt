package com.euuen.personai

import com.euuen.personai.data.remote.ChatApiClient
import com.euuen.personai.data.settings.Account
import com.euuen.personai.data.settings.AccountBook
import com.euuen.personai.ui.chat.search
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class AccountTest {
    @Test fun sameProviderKeepsKeysAndSelectionSeparate() {
        val first = Account("one", "个人", apiKey = "test-a", model = "chat", models = listOf("chat"))
        val second = first.copy(id = "two", name = "工作", apiKey = "test-b", models = listOf("chat", "pro"))
        val book = AccountBook().save(first).save(second)
        assertEquals(first, book.active)
        assertEquals(listOf(second to listOf("pro")), book.search("工作 PRO"))
        val selected = book.select("two", "pro")
        val restored = Json.decodeFromString<AccountBook>(Json.encodeToString(AccountBook.serializer(), selected))
        assertEquals(second.copy(model = "pro"), restored.active)
        assertEquals(first, restored.select("one", "chat").active)
        assertNull(restored.remove("two").active)
    }

    @Test fun modelDiscoveryUsesAccountEndpointAndBearerKey() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("https://example.test/api/v1/models", request.url.toString())
            assertEquals("GET", request.method)
            assertEquals("Bearer test-b", request.header("Authorization"))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"data":[{"id":"pro"},{"id":"chat"},{"id":"pro"},{"id":""},{}]}""".toResponseBody()).build()
        }.build()
        assertEquals(listOf("chat", "pro"), ChatApiClient(client).listModels("https://example.test/api/v1/", "test-b"))
    }
}
