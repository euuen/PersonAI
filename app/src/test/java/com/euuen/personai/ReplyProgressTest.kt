package com.euuen.personai

import com.euuen.personai.data.remote.ChatApiClient
import com.euuen.personai.data.remote.StreamEvent
import com.euuen.personai.data.remote.ThinkingSplitter
import com.euuen.personai.ui.chat.ReplyProgress
import com.euuen.personai.ui.chat.CompletedThinking
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class ReplyProgressTest {
    @Test fun usageOnlyFrameAndSeparateReasoning() = runBlocking {
        val stream = """
            data: {"choices":[{"delta":{"reasoning_content":"预览"}}]}
            data: {"choices":[{"delta":{"reasoning":"内容","content":"答案"}}]}
            data: {"choices":[],"usage":{"completion_tokens":40}}
            data: [DONE]
        """.trimIndent()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(stream.toResponseBody()).build()
        }.build()
        val events = ChatApiClient(client).streamChat("https://example.test/v1", "test", "model", emptyList(), "session").toList()
        val progress = ReplyProgress()
        events.forEachIndexed { index, event ->
            progress.accept(event, index * 1000L)
            if (index == 1) assertEquals("预览内容", progress.preview)
        }
        assertEquals("", progress.preview)
        assertEquals("答案", progress.answer.toString())
        // The first answer event is at t=2s; the later usage frame must not extend thinking time.
        assertEquals(CompletedThinking("预览内容", 2000), progress.thinking)
        assertEquals("20.0 TPS", progress.speed())
    }

    @Test fun tagsSplitAcrossFramesNeverReachAnswer() {
        val parser = ThinkingSplitter()
        val progress = ReplyProgress()
        listOf(" \n<th", "ink>", "长文本".repeat(300), "</th", "ink>\n", "正文 <think> 示例").forEachIndexed { i, text ->
            parser.push(text).forEach { progress.accept(it, i * 100L) }
            if (i == 3) assertEquals("长文本".repeat(300), progress.preview)
            if (i == 4) assertEquals("", progress.preview)
        }
        assertEquals("正文 <think> 示例", progress.answer.toString())
        assertEquals(CompletedThinking("长文本".repeat(300), 200), progress.thinking)
        assertTrue(progress.speed()!!.startsWith("≈"))
    }

    @Test fun noTimingSampleDoesNotInventSpeed() {
        val progress = ReplyProgress()
        progress.accept(StreamEvent.Delta("一次性返回"), 500)
        assertNull(progress.speed())
        assertNull(progress.thinking)
    }
}
