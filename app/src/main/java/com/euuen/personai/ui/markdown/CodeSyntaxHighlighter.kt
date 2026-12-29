package com.euuen.personai.ui.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

data class CodePalette(
    val plain: Color,
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val type: Color,
    val annotation: Color,
) {
    companion object {
        val Dark = CodePalette(
            plain = Color(0xFFE5E7F0),
            keyword = Color(0xFFC792EA),
            string = Color(0xFFA5D6A7),
            comment = Color(0xFF7F859A),
            number = Color(0xFFF78C6C),
            type = Color(0xFF82AAFF),
            annotation = Color(0xFFFFCB6B),
        )

        val Light = CodePalette(
            plain = Color(0xFF1F2330),
            keyword = Color(0xFF6F38C5),
            string = Color(0xFF1B7F4B),
            comment = Color(0xFF767C8F),
            number = Color(0xFFC25100),
            type = Color(0xFF0F5CC0),
            annotation = Color(0xFF9C6500),
        )
    }
}

private val COMMON_KEYWORDS = setOf(
    // Kotlin / Java / Swift / Rust / Go / C++
    "package", "import", "class", "interface", "object", "fun", "val", "var", "const",
    "let", "def", "fn", "func", "struct", "enum", "trait", "impl", "type", "typealias",
    "if", "else", "when", "switch", "case", "default", "for", "while", "do", "in", "is",
    "as", "return", "break", "continue", "throw", "try", "catch", "finally", "raise",
    "except", "with", "yield", "async", "await", "suspend", "inline", "reified", "data",
    "sealed", "open", "abstract", "override", "private", "protected", "public", "internal",
    "static", "final", "companion", "init", "this", "super", "new", "null", "nil", "None",
    "true", "false", "True", "False", "and", "or", "not", "from", "export", "extends",
    "implements", "where", "mut", "pub", "use", "mod", "match", "defer", "go", "chan",
    // SQL / Shell
    "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
    "CREATE", "TABLE", "ALTER", "DROP", "JOIN", "LEFT", "RIGHT", "INNER", "ON", "GROUP",
    "BY", "ORDER", "LIMIT", "AS", "AND", "OR", "NOT", "NULL", "PRIMARY", "KEY",
    "then", "fi", "elif", "esac", "done", "echo", "local",
)

fun highlightCode(
    code: String,
    language: String,
    palette: CodePalette,
): AnnotatedString = buildAnnotatedString {
    append(code)
    addStyle(SpanStyle(color = palette.plain), 0, code.length)

    val lang = language.lowercase().trim()
    if (lang == "text" || lang == "txt" || lang == "plaintext") {
        return@buildAnnotatedString
    }

    val supportsHashComment = lang in setOf(
        "py", "python", "sh", "bash", "zsh", "shell", "yaml", "yml", "toml", "rb", "ruby", "r", "dockerfile",
    )
    val supportsSlashComment = lang !in setOf("py", "python", "yaml", "yml", "toml", "html", "xml")
    val supportsSqlComment = lang in setOf("sql", "sqlite", "postgres", "mysql")

    val n = code.length
    var i = 0
    while (i < n) {
        val c = code[i]

        // Line comment: // ...
        if (supportsSlashComment && c == '/' && i + 1 < n && code[i + 1] == '/') {
            val start = i
            while (i < n && code[i] != '\n') i++
            addStyle(SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic), start, i)
            continue
        }

        // Block comment: /* ... */
        if (supportsSlashComment && c == '/' && i + 1 < n && code[i + 1] == '*') {
            val start = i
            i += 2
            while (i < n && !(code[i] == '*' && i + 1 < n && code[i + 1] == '/')) i++
            if (i < n) i += 2
            addStyle(SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic), start, i)
            continue
        }

        // Hash comment: # ...
        if (supportsHashComment && c == '#') {
            val start = i
            while (i < n && code[i] != '\n') i++
            addStyle(SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic), start, i)
            continue
        }

        // SQL comment: -- ...
        if (supportsSqlComment && c == '-' && i + 1 < n && code[i + 1] == '-') {
            val start = i
            while (i < n && code[i] != '\n') i++
            addStyle(SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic), start, i)
            continue
        }

        // Triple-quoted strings: """...""" or '''...'''
        if ((c == '"' || c == '\'') && i + 2 < n && code[i + 1] == c && code[i + 2] == c) {
            val start = i
            i += 3
            while (i < n && !(i + 2 < n && code[i] == c && code[i + 1] == c && code[i + 2] == c)) {
                i++
            }
            if (i + 2 < n) i += 3 else i = n
            addStyle(SpanStyle(color = palette.string), start, i)
            continue
        }

        // Single/double/backtick strings
        if (c == '"' || c == '\'' || c == '`') {
            val start = i
            i++
            while (i < n && code[i] != c && (c == '`' || code[i] != '\n')) {
                if (code[i] == '\\' && i + 1 < n) {
                    i += 2
                } else {
                    i++
                }
            }
            if (i < n && code[i] == c) i++
            addStyle(SpanStyle(color = palette.string), start, i)
            continue
        }

        // Annotations / decorators: @Identifier
        if (c == '@' && i + 1 < n && (code[i + 1].isLetter() || code[i + 1] == '_')) {
            val start = i
            i++
            while (i < n && (code[i].isLetterOrDigit() || code[i] == '_' || code[i] == '.')) i++
            addStyle(SpanStyle(color = palette.annotation), start, i)
            continue
        }

        // Numbers
        if (c.isDigit() && (i == 0 || !(code[i - 1].isLetterOrDigit() || code[i - 1] == '_'))) {
            val start = i
            while (i < n && (code[i].isLetterOrDigit() || code[i] == '.' || code[i] == '_')) i++
            addStyle(SpanStyle(color = palette.number), start, i)
            continue
        }

        // Identifiers / Keywords / Types
        if (c.isLetter() || c == '_') {
            val start = i
            while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
            val word = code.substring(start, i)
            when {
                word in COMMON_KEYWORDS -> {
                    addStyle(
                        SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium),
                        start,
                        i,
                    )
                }
                word.first().isUpperCase() && word.any { it.isLowerCase() } -> {
                    addStyle(SpanStyle(color = palette.type), start, i)
                }
            }
            continue
        }

        i++
    }
}
