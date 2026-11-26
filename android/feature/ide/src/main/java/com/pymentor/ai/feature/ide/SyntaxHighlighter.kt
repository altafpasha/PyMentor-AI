package com.pymentor.ai.feature.ide

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

object PythonSyntaxHighlighter {

    private val KEYWORDS = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue",
        "def", "del", "elif", "else", "except", "finally", "for", "from",
        "global", "if", "import", "in", "is", "lambda", "nonlocal", "not",
        "or", "pass", "raise", "return", "try", "while", "with", "yield",
        "True", "False", "None"
    )

    private val BUILTINS = setOf(
        "print", "len", "range", "str", "int", "float", "list", "dict",
        "set", "tuple", "bool", "type", "open", "sum", "min", "max",
        "enumerate", "zip", "map", "filter", "any", "all", "abs", "round"
    )

    val ColorKeyword = Color(0xFFFF7B72)
    val ColorBuiltin = Color(0xFFD2A8FF)
    val ColorString = Color(0xFFA5D6FF)
    val ColorNumber = Color(0xFF79C0FF)
    val ColorComment = Color(0xFF8B949E)
    val ColorDefault = Color(0xFFF0F6FC)

    fun highlight(code: String): AnnotatedString {
        return buildAnnotatedString {
            append(code)

            var i = 0
            val len = code.length

            while (i < len) {
                val c = code[i]

                // Comments
                if (c == '#') {
                    val start = i
                    while (i < len && code[i] != '\n') i++
                    addStyle(SpanStyle(color = ColorComment), start, i)
                    continue
                }

                // Strings (Single, double quote)
                if (c == '"' || c == '\'') {
                    val quote = c
                    val start = i
                    i++
                    var escaped = false
                    while (i < len) {
                        if (code[i] == '\\' && !escaped) {
                            escaped = true
                        } else if (code[i] == quote && !escaped) {
                            i++
                            break
                        } else {
                            escaped = false
                        }
                        if (code[i] == '\n') break
                        i++
                    }
                    addStyle(SpanStyle(color = ColorString), start, i)
                    continue
                }

                // Numbers
                if (c.isDigit()) {
                    val start = i
                    while (i < len && (code[i].isDigit() || code[i] == '.' || code[i] == 'x' || code[i] == 'b')) {
                        i++
                    }
                    addStyle(SpanStyle(color = ColorNumber), start, i)
                    continue
                }

                // Identifiers & Keywords
                if (c.isLetter() || c == '_') {
                    val start = i
                    while (i < len && (code[i].isLetterOrDigit() || code[i] == '_')) {
                        i++
                    }
                    val word = code.substring(start, i)
                    if (KEYWORDS.contains(word)) {
                        addStyle(SpanStyle(color = ColorKeyword, fontWeight = FontWeight.SemiBold), start, i)
                    } else if (BUILTINS.contains(word)) {
                        addStyle(SpanStyle(color = ColorBuiltin), start, i)
                    }
                    continue
                }

                i++
            }
        }
    }
}
