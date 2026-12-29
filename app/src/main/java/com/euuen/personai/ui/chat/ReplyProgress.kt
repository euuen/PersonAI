package com.euuen.personai.ui.chat

import com.euuen.personai.data.remote.StreamEvent
import java.util.Locale

data class CompletedThinking(val text: String, val durationMs: Long)

/** Keep Markdown delimiters intact even when the collapsed viewport shows only three lines. */
internal class ReplyProgress {
    val answer = StringBuilder()
    private val reasoning = StringBuilder()
    private var startedAt: Long? = null
    var thinking: CompletedThinking? = null
        private set
    val preview get() = reasoning.toString()
    private var reportedTokens: Int? = null
    private var tokenQuarters = 0L
    private var firstOutput: Long? = null
    private var lastOutput = 0L

    fun accept(event: StreamEvent, nowMs: Long) {
        when (event) {
            is StreamEvent.Reasoning -> {
                record(event.text, nowMs)
                if (answer.isEmpty() && thinking == null) {
                    if (startedAt == null) startedAt = nowMs
                    reasoning.append(event.text)
                }
            }
            StreamEvent.ReasoningEnd -> finishThinking(nowMs)
            is StreamEvent.Delta -> {
                record(event.text, nowMs)
                if (answer.isEmpty() && event.text.isBlank()) return
                finishThinking(nowMs)
                answer.append(event.text)
            }
            is StreamEvent.Usage -> reportedTokens = event.completionTokens
            is StreamEvent.Failed -> reasoning.clear()
        }
    }

    private fun finishThinking(nowMs: Long) {
        val start = startedAt ?: return
        if (reasoning.isNotBlank()) thinking = CompletedThinking(reasoning.toString(), nowMs - start)
        reasoning.clear()
        startedAt = null
    }

    private fun record(text: String, nowMs: Long) {
        if (firstOutput == null) firstOutput = nowMs
        lastOutput = nowMs
        // Rough fallback: four ASCII characters or one CJK character per token.
        for (char in text) tokenQuarters += if (char.code < 128) 1L else 4L
    }

    fun speed(): String? {
        val duration = lastOutput - (firstOutput ?: return null)
        if (duration <= 0) return null
        val tokens = reportedTokens?.toDouble() ?: (tokenQuarters / 4.0).coerceAtLeast(1.0)
        val prefix = if (reportedTokens == null) "≈" else ""
        return prefix + String.format(Locale.ROOT, "%.1f TPS", tokens * 1000 / duration)
    }
}
