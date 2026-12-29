package com.euuen.personai.data.remote

/** Some compatible endpoints wrap the first part of content in <think>, split across SSE frames. */
internal class ThinkingSplitter {
    private var pending = ""
    private var thinking = false
    private var answering = false

    fun push(text: String): List<StreamEvent> = buildList {
        if (answering) {
            add(StreamEvent.Delta(text))
            return@buildList
        }
        pending += text
        if (!thinking) {
            val prefix = pending.trimStart()
            if (prefix.length < OPEN.length && OPEN.startsWith(prefix)) return@buildList
            if (!prefix.startsWith(OPEN)) {
                answering = true
                add(StreamEvent.Delta(pending))
                pending = ""
                return@buildList
            }
            thinking = true
            pending = prefix.removePrefix(OPEN)
        }
        val end = pending.indexOf(CLOSE)
        if (end >= 0) {
            if (end > 0) add(StreamEvent.Reasoning(pending.take(end)))
            add(StreamEvent.ReasoningEnd)
            val answer = pending.substring(end + CLOSE.length).trimStart()
            if (answer.isNotEmpty()) add(StreamEvent.Delta(answer))
            pending = ""
            answering = true
        } else {
            val keep = (CLOSE.length - 1 downTo 0).first { pending.endsWith(CLOSE.take(it)) }
            if (pending.length > keep) add(StreamEvent.Reasoning(pending.dropLast(keep)))
            pending = pending.takeLast(keep)
        }
    }

    fun finish() = if (!thinking && pending.isNotEmpty()) listOf(StreamEvent.Delta(pending)) else emptyList()

    private companion object {
        const val OPEN = "<think>"
        const val CLOSE = "</think>"
    }
}
