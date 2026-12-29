package com.euuen.personai.ui.markdown

data class MathFormula(
    val latex: String,
    val display: Boolean,
)

data class PreprocessedMarkdown(
    val text: String,
    val formulas: List<MathFormula>,
)

object MathPreprocessor {
    private const val PLACEHOLDER_START = '\uE000'
    private const val PLACEHOLDER_END = '\uE001'

    val PLACEHOLDER_REGEX = Regex("\uE000(\\d+)\uE001")

    fun placeholder(index: Int): String = "$PLACEHOLDER_START$index$PLACEHOLDER_END"

    fun singlePlaceholderIndex(text: String): Int? {
        val trimmed = text.trim()
        val match = PLACEHOLDER_REGEX.matchEntire(trimmed) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    fun preprocess(markdown: String): PreprocessedMarkdown {
        val formulas = mutableListOf<MathFormula>()
        val out = StringBuilder(markdown.length + 16)
        val n = markdown.length
        var i = 0
        var atLineStart = true
        var inFence = false
        var fenceChar = '\u0000'
        var fenceLen = 0

        fun appendFormula(latex: String, display: Boolean) {
            val cleaned = latex.trim()
            if (cleaned.isEmpty()) return
            val index = formulas.size
            formulas += MathFormula(cleaned, display)
            if (display) {
                if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                    if (out.endsWith("\n")) out.append('\n') else out.append("\n\n")
                }
                out.append(placeholder(index))
                out.append("\n\n")
                atLineStart = true
            } else {
                out.append(placeholder(index))
                atLineStart = false
            }
        }

        while (i < n) {
            val c = markdown[i]

            // Fenced code block handling at line starts
            if (atLineStart) {
                var j = i
                var spaces = 0
                while (j < n && markdown[j] == ' ' && spaces < 3) {
                    j++
                    spaces++
                }
                if (j < n && (markdown[j] == '`' || markdown[j] == '~')) {
                    val ch = markdown[j]
                    var k = j
                    while (k < n && markdown[k] == ch) k++
                    val runLen = k - j
                    if (runLen >= 3) {
                        if (!inFence) {
                            inFence = true
                            fenceChar = ch
                            fenceLen = runLen
                        } else if (ch == fenceChar && runLen >= fenceLen) {
                            val afterRun = markdown.substring(k, markdown.indexOf('\n', k).let { if (it == -1) n else it })
                            if (afterRun.isBlank()) inFence = false
                        }
                        val lineEnd = markdown.indexOf('\n', j).let { if (it == -1) n else it + 1 }
                        out.append(markdown, i, lineEnd)
                        i = lineEnd
                        atLineStart = true
                        continue
                    }
                }
            }

            if (inFence) {
                out.append(c)
                i++
                atLineStart = c == '\n'
                continue
            }

            // Inline code span — copy verbatim so `$` or `\[` inside code stays untouched
            if (c == '`') {
                var k = i
                while (k < n && markdown[k] == '`') k++
                val ticks = k - i
                var found = -1
                var search = k
                while (search < n) {
                    val pos = markdown.indexOf('`', search)
                    if (pos == -1) break
                    var e = pos
                    while (e < n && markdown[e] == '`') e++
                    if (e - pos == ticks) {
                        found = e
                        break
                    }
                    search = e
                }
                if (found != -1) {
                    out.append(markdown, i, found)
                    i = found
                } else {
                    out.append(markdown, i, k)
                    i = k
                }
                atLineStart = false
                continue
            }

            // Display math: $$ ... $$
            if (c == '$' && i + 1 < n && markdown[i + 1] == '$') {
                val close = findUnescaped(markdown, i + 2, "$$")
                if (close != -1) {
                    appendFormula(markdown.substring(i + 2, close), display = true)
                    i = close + 2
                    continue
                }
            }

            // Display math: \[ ... \]
            if (c == '\\' && i + 1 < n && markdown[i + 1] == '[') {
                val close = findUnescaped(markdown, i + 2, "\\]")
                if (close != -1) {
                    appendFormula(markdown.substring(i + 2, close), display = true)
                    i = close + 2
                    continue
                }
            }

            // Inline math: \( ... \)
            if (c == '\\' && i + 1 < n && markdown[i + 1] == '(') {
                val close = findUnescaped(markdown, i + 2, "\\)")
                if (close != -1) {
                    appendFormula(markdown.substring(i + 2, close), display = false)
                    i = close + 2
                    continue
                }
            }

            // Math environments: \begin{aligned} ... \end{aligned}
            if (c == '\\' && markdown.startsWith("\\begin{", i)) {
                val nameStart = i + 7
                val nameEnd = markdown.indexOf('}', nameStart)
                if (nameEnd != -1) {
                    val env = markdown.substring(nameStart, nameEnd).trim()
                    if (env.isNotEmpty() && env.all { it.isLetterOrDigit() || it == '*' }) {
                        val endTag = "\\end{$env}"
                        val close = findMatchingEnvEnd(markdown, nameEnd + 1, env)
                        if (close != -1) {
                            val endIndex = close + endTag.length
                            appendFormula(markdown.substring(i, endIndex), display = true)
                            i = endIndex
                            continue
                        }
                    }
                }
            }

            // Inline math: $ ... $ (single line, no surrounding spaces)
            if (c == '$' && !(i > 0 && markdown[i - 1] == '\\')) {
                if (i + 1 < n && !markdown[i + 1].isWhitespace() && markdown[i + 1] != '$') {
                    val lineEnd = markdown.indexOf('\n', i + 1).let { if (it == -1) n else it }
                    var j = i + 1
                    var close = -1
                    while (j < lineEnd) {
                        if (markdown[j] == '$' && markdown[j - 1] != '\\' && !markdown[j - 1].isWhitespace()) {
                            close = j
                            break
                        }
                        j++
                    }
                    if (close != -1 && close > i + 1) {
                        appendFormula(markdown.substring(i + 1, close), display = false)
                        i = close + 1
                        continue
                    }
                }
            }

            // Keep escaped sequences (\$, \\, \*, ...) intact for CommonMark
            if (c == '\\' && i + 1 < n) {
                out.append(markdown, i, i + 2)
                i += 2
                atLineStart = false
                continue
            }

            out.append(c)
            i++
            atLineStart = c == '\n'
        }

        return PreprocessedMarkdown(out.toString(), formulas)
    }

    private fun findUnescaped(text: String, from: Int, token: String): Int {
        var idx = text.indexOf(token, from)
        while (idx != -1) {
            var backslashes = 0
            var p = idx - 1
            while (p >= 0 && text[p] == '\\') {
                backslashes++
                p--
            }
            if (backslashes % 2 == 0) return idx
            idx = text.indexOf(token, idx + 1)
        }
        return -1
    }

    private fun findMatchingEnvEnd(text: String, from: Int, env: String): Int {
        val beginTag = "\\begin{$env}"
        val endTag = "\\end{$env}"
        var depth = 1
        var pos = from
        while (pos < text.length) {
            val nextBegin = text.indexOf(beginTag, pos)
            val nextEnd = text.indexOf(endTag, pos)
            if (nextEnd == -1) return -1
            if (nextBegin != -1 && nextBegin < nextEnd) {
                depth++
                pos = nextBegin + beginTag.length
            } else {
                depth--
                if (depth == 0) return nextEnd
                pos = nextEnd + endTag.length
            }
        }
        return -1
    }
}
