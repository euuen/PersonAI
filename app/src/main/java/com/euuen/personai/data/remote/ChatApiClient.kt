package com.euuen.personai.data.remote

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

sealed interface StreamEvent {
    data class Reasoning(val text: String) : StreamEvent
    data object ReasoningEnd : StreamEvent
    data class Usage(val completionTokens: Int) : StreamEvent
    data class Delta(val text: String) : StreamEvent
    data class Failed(val message: String) : StreamEvent
}

@Serializable
data class ApiMessage(val role: String, val content: JsonElement)

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

class ChatApiClient(
    private val client: OkHttpClient = defaultClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    suspend fun listModels(baseUrl: String, apiKey: String): List<String> = withContext(Dispatchers.IO) {
        val url = baseUrl.trimEnd('/').toHttpUrl().newBuilder().addPathSegment("models").build()
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
        if (url.host == "opencode.ai") request.header("x-opencode-session", java.util.UUID.randomUUID().toString())
        val call = client.newCall(request.build())
        call.timeout().timeout(15, TimeUnit.SECONDS)
        call.execute().use { response ->
            if (!response.isSuccessful) throw IOException("获取模型失败（HTTP ${response.code}）")
            parseModels(response.body.string()).ifEmpty { throw IOException("接口未返回可用模型") }
        }
    }

    internal fun parseModels(body: String): List<String> {
        val root = json.parseToJsonElement(body)
        val models = if (root is JsonObject) root["data"] else root
        return (models as? JsonArray).orEmpty().mapNotNull { item ->
            val id = if (item is JsonObject) item["id"] else item
            (id as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
        }.distinct().sorted()
    }

    fun streamChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: List<ApiMessage>,
        sessionId: String,
    ): kotlinx.coroutines.flow.Flow<StreamEvent> = channelFlow {
        val requestBuilder = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "text/event-stream")
            .header("User-Agent", USER_AGENT)
        if (baseUrl.contains("opencode.ai")) {
            requestBuilder.header("x-opencode-session", sessionId)
        }
        fun request(includeUsage: Boolean) = requestBuilder
            .post(
                json.encodeToString(ChatRequest.serializer(), ChatRequest(model, messages,
                    options = if (includeUsage) mapOf("include_usage" to true) else null))
                    .toRequestBody(JSON_MEDIA_TYPE),
            )
            .build()
        val call = java.util.concurrent.atomic.AtomicReference(client.newCall(request(true)))
        val producer = launch(Dispatchers.IO) {
            try {
                var result = call.get().execute()
                if (result.code in listOf(400, 422) && result.peekBody(4096).string().let {
                        it.contains("stream_options", true) || it.contains("include_usage", true)
                    }) {
                    result.close()
                    call.set(client.newCall(request(false)))
                    if (!isActive) return@launch
                    result = call.get().execute()
                }
                result.use { response ->
                    if (!response.isSuccessful) {
                        val bodyText = response.body.string()
                        send(StreamEvent.Failed(describeHttpError(response.code, bodyText)))
                        return@use
                    }
                    val source = response.body.source()
                    val splitter = ThinkingSplitter()
                    while (isActive) {
                        val line = source.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data.isEmpty()) continue
                        if (data == "[DONE]") break
                        val parsed = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull()
                            ?: continue
                        val errorMessage = (parsed["error"] as? JsonObject)?.get("message")
                            ?.let { (it as? JsonPrimitive)?.contentOrNull }
                        if (!errorMessage.isNullOrBlank()) {
                            send(StreamEvent.Failed(errorMessage))
                            return@use
                        }
                        val choice = (parsed["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
                        val delta = choice?.get("delta") as? JsonObject
                        fun text(key: String) = (delta?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
                        val reasoning = text("reasoning_content") ?: text("reasoning") ?: text("thinking")
                        if (reasoning != null) send(StreamEvent.Reasoning(reasoning))
                        text("content")?.let { for (event in splitter.push(it)) send(event) }
                        val usage = parsed["usage"] as? JsonObject
                        val tokens = (usage?.get("completion_tokens") as? JsonPrimitive)?.intOrNull
                        if (tokens != null && tokens > 0) send(StreamEvent.Usage(tokens))
                    }
                    for (event in splitter.finish()) send(event)
                }
            } catch (e: IOException) {
                if (isActive) send(StreamEvent.Failed(describeIoError(e)))
            } finally {
                close()
            }
        }
        awaitClose {
            call.get().cancel()
            producer.cancel()
        }
    }

    private fun describeHttpError(code: Int, bodyText: String): String {
        val apiMessage = runCatching {
            val obj = json.parseToJsonElement(bodyText).jsonObject
            (obj["error"]?.jsonObject?.get("message") as? JsonPrimitive)?.contentOrNull
                ?: (obj["message"] as? JsonPrimitive)?.contentOrNull
        }.getOrNull()
        return when {
            !apiMessage.isNullOrBlank() -> "请求失败（HTTP $code）：$apiMessage"
            code == 401 -> "请求失败（HTTP 401）：API Key 无效"
            code == 404 -> "请求失败（HTTP 404）：接口地址或模型名可能不对"
            code == 429 -> "请求失败（HTTP 429）：请求太频繁或额度不足"
            else -> "请求失败（HTTP $code）"
        }
    }

    private fun describeIoError(e: IOException): String = when (e) {
        is SocketTimeoutException -> "请求超时，请检查网络后重试"
        is UnknownHostException -> "无法连接服务器，请检查网络或接口地址"
        is SSLException -> "网络连接不安全（SSL 证书错误）"
        else -> "网络错误：${e.message ?: e.javaClass.simpleName}"
    }

    companion object {
        private const val USER_AGENT = "PersonAI/1.0"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}

@Serializable
private data class ChatRequest(
    val model: String,
    val messages: List<ApiMessage>,
    val stream: Boolean = true,
    @SerialName("stream_options") val options: Map<String, Boolean>? = null,
)
