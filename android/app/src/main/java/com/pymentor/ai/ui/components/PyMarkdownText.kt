package com.pymentor.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.ui.theme.*
import kotlinx.coroutines.delay

private sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
    data class BulletItem(val text: String) : MarkdownBlock()
    data class NumberedItem(val number: String, val text: String) : MarkdownBlock()
    data class Blockquote(val text: String) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock()
}

@Composable
fun PyMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val fontSize = when (block.level) {
                        1 -> 18.sp
                        2 -> 16.sp
                        3 -> 15.sp
                        else -> 14.sp
                    }
                    Text(
                        text = formatInlineMarkdown(block.text),
                        style = PyTypography.titleMedium.copy(
                            fontSize = fontSize,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PyTextPrimary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = formatInlineMarkdown(block.text),
                        style = PyTypography.bodyMedium,
                        color = PyTextPrimary
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            style = PyTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = PySignalOrange
                        )
                        Text(
                            text = formatInlineMarkdown(block.text),
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = PyTypography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PyAccentText
                        )
                        Text(
                            text = formatInlineMarkdown(block.text),
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Blockquote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(PyBackgroundSecondary)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .heightIn(min = 18.dp)
                                .background(PySignalOrange, RoundedCornerShape(2.dp))
                        )
                        Text(
                            text = formatInlineMarkdown(block.text),
                            style = PyTypography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = PyTextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    MarkdownCodeBlock(
                        language = block.language,
                        code = block.code
                    )
                }

                is MarkdownBlock.Table -> {
                    MarkdownTable(headers = block.headers, rows = block.rows)
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeBlock(
    language: String,
    code: String
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    val highlighted = remember(code, language) {
        highlightPythonCode(code)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyBackgroundSecondary)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyCardElevated)
                .border(0.5.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = language.ifBlank { "python" }.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = PyAccentText
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = "Copy Code",
                    tint = if (copied) PyStatusSuccess else PyTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (copied) "Copied" else "Copy",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = if (copied) PyStatusSuccess else PyTextSecondary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                text = highlighted,
                style = PyCodeStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                softWrap = false
            )
        }
    }
}

@Composable
private fun MarkdownTable(
    headers: List<String>,
    rows: List<List<String>>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(8.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .background(PyCardElevated)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            headers.forEach { header ->
                Text(
                    text = formatInlineMarkdown(header),
                    style = PyTypography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PyTextPrimary,
                    modifier = Modifier.widthIn(min = 72.dp, max = 180.dp)
                )
            }
        }
        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .background(PyBackgroundSecondary)
                    .border(0.5.dp, PySurfaceBorderSubtle)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                headers.indices.forEach { idx ->
                    val cell = row.getOrElse(idx) { "" }
                    Text(
                        text = formatInlineMarkdown(cell),
                        style = PyTypography.bodySmall,
                        color = PyTextSecondary,
                        modifier = Modifier.widthIn(min = 72.dp, max = 180.dp)
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = raw.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(paragraphBuffer.joinToString("\n")))
            paragraphBuffer.clear()
        }
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // Fenced code block (supports unclosed fence while streaming)
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            blocks.add(MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // Heading
        val headingMatch = Regex("^(#{1,6})\\s+(.+)$").matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            blocks.add(
                MarkdownBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2].trim()
                )
            )
            i++
            continue
        }

        // Table detection
        if (trimmed.startsWith("|") && i + 1 < lines.size &&
            Regex("^\\s*\\|?(?:\\s*:?-{3,}:?\\s*\\|)+\\s*:?-{0,}:?\\s*\\|?\\s*$").matches(lines[i + 1])
        ) {
            flushParagraph()
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(splitTableRow(lines[i]))
                i++
            }
            blocks.add(MarkdownBlock.Table(headers, rows))
            continue
        }

        // Blockquote
        if (trimmed.startsWith(">")) {
            flushParagraph()
            blocks.add(MarkdownBlock.Blockquote(trimmed.removePrefix(">").trim()))
            i++
            continue
        }

        // Bullet list
        val bulletMatch = Regex("^\\s*[-*+]\\s+(.+)$").matchEntire(line)
        if (bulletMatch != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.BulletItem(bulletMatch.groupValues[1].trim()))
            i++
            continue
        }

        // Numbered list
        val numMatch = Regex("^\\s*(\\d+)\\.\\s+(.+)$").matchEntire(line)
        if (numMatch != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.NumberedItem(numMatch.groupValues[1], numMatch.groupValues[2].trim()))
            i++
            continue
        }

        paragraphBuffer.add(line)
        i++
    }
    flushParagraph()
    return blocks
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

private fun formatInlineMarkdown(text: String): AnnotatedString {
    val tokenRegex = Regex("(\\*\\*\\*[^*]+\\*\\*\\*|\\*\\*[^*]+\\*\\*|__[^_]+__|\\*[^*\\n]+\\*|_[^_\\n]+_|~~[^~]+~~|`[^`]+`)")
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(text)) {
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("***") && token.endsWith("***") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                        append(token.substring(3, token.length - 3))
                    }
                }
                (token.startsWith("**") && token.endsWith("**")) ||
                    (token.startsWith("__") && token.endsWith("__")) -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = PyTextPrimary)) {
                        append(token.substring(2, token.length - 2))
                    }
                }
                (token.startsWith("*") && token.endsWith("*")) ||
                    (token.startsWith("_") && token.endsWith("_")) -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(token.substring(1, token.length - 1))
                    }
                }
                token.startsWith("~~") && token.endsWith("~~") -> {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = PyTextMuted)) {
                        append(token.substring(2, token.length - 2))
                    }
                }
                token.startsWith("`") && token.endsWith("`") -> {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = PyAccentText,
                            background = PyCardElevated
                        )
                    ) {
                        append(" ${token.substring(1, token.length - 1)} ")
                    }
                }
                else -> append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}

private val pythonKeywords = setOf(
    "False", "None", "True", "and", "as", "assert", "async", "await", "break",
    "class", "continue", "def", "del", "elif", "else", "except", "finally",
    "for", "from", "global", "if", "import", "in", "is", "lambda", "nonlocal",
    "not", "or", "pass", "raise", "return", "try", "while", "with", "yield"
)

private val pythonBuiltins = setOf(
    "print", "len", "range", "input", "int", "float", "str", "list", "dict",
    "set", "tuple", "bool", "sum", "min", "max", "abs", "round", "sorted",
    "enumerate", "zip", "type", "isinstance", "open"
)

private fun highlightPythonCode(code: String): AnnotatedString {
    val tokenRegex = Regex("(#[^\\n]*|\"\"\"[\\s\\S]*?\"\"\"|'''[\\s\\S]*?'''|\"[^\"\\n]*\"|'[^'\\n]*'|\\b\\d+(?:\\.\\d+)?\\b|\\b[A-Za-z_][A-Za-z0-9_]*\\b)")
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(code)) {
            if (match.range.first > cursor) {
                withStyle(SpanStyle(color = PyTextPrimary)) {
                    append(code.substring(cursor, match.range.first))
                }
            }
            val token = match.value
            val color: Color = when {
                token.startsWith("#") -> PyTextMuted
                token.startsWith("\"") || token.startsWith("'") -> PyStatusSuccess
                token[0].isDigit() -> PySoftAmber
                token in pythonKeywords -> PySignalOrange
                token in pythonBuiltins -> PyStatusInfo
                else -> PyTextPrimary
            }
            val weight = if (token in pythonKeywords) FontWeight.SemiBold else FontWeight.Normal
            withStyle(SpanStyle(color = color, fontWeight = weight)) {
                append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < code.length) {
            withStyle(SpanStyle(color = PyTextPrimary)) {
                append(code.substring(cursor))
            }
        }
    }
}
