package com.pymentor.ai.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.ide.TerminalEntry
import com.pymentor.ai.feature.ide.TerminalEntryType
import com.pymentor.ai.python.executor.ExecutionLifecycleState
import com.pymentor.ai.ui.theme.*

/**
 * PyMentor Brand Logo Mark: solid #FF4D1A rounded-square with pixel-geometric black "P".
 */
@Composable
fun PyMentorLogoMark(
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 34.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFFFF4D1A)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val grid = listOf(
                "11111100",
                "11111110",
                "11000111",
                "11000011",
                "11000111",
                "11111110",
                "11111100",
                "11000000",
                "11000000",
                "11000000"
            )
            val cols = 8
            val rows = grid.size
            val unit = minOf(this.size.width / cols, this.size.height / rows)
            val startX = (this.size.width - cols * unit) / 2f
            val startY = (this.size.height - rows * unit) / 2f

            grid.forEachIndexed { r, row ->
                row.forEachIndexed { c, ch ->
                    if (ch == '1') {
                        drawRect(
                            color = Color.Black,
                            topLeft = androidx.compose.ui.geometry.Offset(
                                startX + c * unit,
                                startY + r * unit
                            ),
                            size = androidx.compose.ui.geometry.Size(unit + 0.5f, unit + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Industrial Control Panel Card with dark charcoal surface, subtle 3D depth,
 * thin low-contrast border, and optional numbered section header (e.g. "01 / AI ENGINE").
 */
@Composable
fun InstrumentCard(
    modifier: Modifier = Modifier,
    sectionNumber: String? = null,
    sectionTitle: String? = null,
    statusDotColor: Color? = null,
    isStatusPulsing: Boolean = false,
    backgroundColor: Color = PyCardBackground,
    borderColor: Color = PySurfaceBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(PySpacing.cardRadius)
    val surfaceBrush = Brush.verticalGradient(
        colors = listOf(
            backgroundColor.copy(alpha = 1f),
            PyBackgroundSecondary
        )
    )

    Column(
        modifier = modifier
            .shadow(elevation = PySpacing.cardElevation, shape = shape, clip = false)
            .clip(shape)
            .background(surfaceBrush)
            .border(PySpacing.cardBorder, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(PySpacing.cardPadding)
    ) {
        if (sectionTitle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val label = if (sectionNumber != null) {
                    "$sectionNumber / ${sectionTitle.uppercase()}"
                } else {
                    sectionTitle.uppercase()
                }
                Text(
                    text = label,
                    style = PySectionHeaderStyle,
                    color = PyTextSecondary
                )
                if (statusDotColor != null) {
                    PulsingStatusDot(
                        color = statusDotColor,
                        isPulsing = isStatusPulsing,
                        size = 7.dp
                    )
                }
            }
        }
        content()
    }
}

/**
 * Standard Surface Card with industrial developer aesthetic.
 */
@Composable
fun PyCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PyCardBackground,
    borderColor: Color = PySurfaceBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    InstrumentCard(
        modifier = modifier,
        backgroundColor = backgroundColor,
        borderColor = borderColor,
        onClick = onClick,
        content = content
    )
}

/**
 * High-contrast industrial Action Button.
 */
@Composable
fun PyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    isDestructive: Boolean = false
) {
    val containerColor = when {
        isDestructive -> PyStatusError
        isPrimary -> PySignalOrange
        else -> PyCardElevated
    }
    val contentColor = when {
        isDestructive -> Color.White
        isPrimary -> PyOnAccent
        else -> PyTextPrimary
    }
    val borderStroke = when {
        !enabled -> androidx.compose.foundation.BorderStroke(1.dp, PyDisabledBorder)
        !isPrimary && !isDestructive -> androidx.compose.foundation.BorderStroke(1.dp, PySurfaceBorder)
        else -> null
    }

    val effectiveContentColor = if (enabled) contentColor else PyDisabledText

    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        border = borderStroke,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = PyDisabledBackground,
            disabledContentColor = PyDisabledText
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = effectiveContentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            color = effectiveContentColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun pyOutlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = PyTextPrimary,
    unfocusedTextColor = PyTextPrimary,
    disabledTextColor = PyDisabledText,
    focusedContainerColor = PyInputBackground,
    unfocusedContainerColor = PyInputBackground,
    disabledContainerColor = PyDisabledBackground,
    focusedBorderColor = PySignalOrange,
    unfocusedBorderColor = PyInputBorder,
    disabledBorderColor = PyDisabledBorder,
    focusedLabelColor = PyAccentText,
    unfocusedLabelColor = PyTextSecondary,
    focusedPlaceholderColor = PyTextMuted,
    unfocusedPlaceholderColor = PyTextMuted,
    cursorColor = PySignalOrange
)

/**
 * Compact uppercase monospace status badge.
 */
@Composable
fun PyBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PyAccentText,
    backgroundColor: Color = if (color == PyAccentText || color == PySignalOrange) PyAccentContainer else color.copy(alpha = 0.16f)
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .border(1.dp, color.copy(alpha = 0.50f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.7.sp
        )
    }
}

/**
 * Minimal Linear Progress Bar with smooth state animation.
 */
@Composable
fun PyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = PySignalOrange,
    trackColor: Color = PySurfaceBorder
) {
    val animatedProgress by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "prog")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .background(activeColor)
        )
    }
}

/**
 * Compact, mobile-optimized horizontal programming shortcut toolbar using LazyRow.
 * Maps short labels (TAB, IND, OUT) to IdeViewModel shortcut actions.
 */
@Composable
fun PySymbolKeyboardBar(
    onSymbolClick: (String) -> Unit,
    autoPairEnabled: Boolean = true,
    onToggleAutoPair: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shortcuts = remember {
        listOf(
            "TAB" to "Tab",
            "IND" to "Indent",
            "OUT" to "Dedent",
            ":" to ":",
            "=" to "=",
            "(" to "(",
            ")" to ")",
            "[" to "[",
            "]" to "]",
            "{" to "{",
            "}" to "}",
            "\"" to "\"",
            "'" to "'",
            "+" to "+",
            "-" to "-",
            "*" to "*",
            "/" to "/",
            "%" to "%",
            "_" to "_",
            "," to ",",
            "." to ".",
            "<" to "<",
            ">" to ">",
            "!" to "!",
            "&" to "&",
            "|" to "|",
            "@" to "@",
            "#" to "#"
        )
    }

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .background(PyBackgroundSecondary)
            .border(1.dp, PySurfaceBorderSubtle)
            .padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onToggleAutoPair != null) {
            item(key = "pair_toggle") {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (autoPairEnabled) PyAccentContainer else PyCardElevated)
                        .border(
                            1.dp,
                            if (autoPairEnabled) PySignalOrange else PySurfaceBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onToggleAutoPair() }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PAIR",
                        color = if (autoPairEnabled) PyAccentText else PyTextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        items(shortcuts, key = { it.first }) { (label, action) ->
            val isControl = label in setOf("TAB", "IND", "OUT", ":")
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .defaultMinSize(minWidth = 34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PyCardElevated)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(6.dp))
                    .clickable { onSymbolClick(action) }
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isControl) PyAccentText else PyTextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Code Block with line numbers and monospace styling.
 */
@Composable
fun PyCodeBlock(
    code: String,
    modifier: Modifier = Modifier,
    startLineNumber: Int = 1
) {
    val lines = code.lines()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyBackgroundSecondary)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.padding(end = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            lines.indices.forEach { index ->
                Text(
                    text = "${startLineNumber + index}",
                    color = PyTextMuted,
                    style = PyCodeStyle,
                    fontSize = 12.sp
                )
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(PySurfaceBorder)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            lines.forEach { line ->
                Text(
                    text = if (line.isEmpty()) " " else line,
                    color = PyTextPrimary,
                    style = PyCodeStyle
                )
            }
        }
    }
}

/**
 * Instrument-styled Terminal / Console output buffer.
 */
@Composable
fun PyTerminalConsole(
    output: String,
    onStopExecution: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isRunning: Boolean = false,
    exitCode: Int? = null,
    entries: List<TerminalEntry> = emptyList(),
    executionState: ExecutionLifecycleState = if (isRunning) ExecutionLifecycleState.RUNNING else ExecutionLifecycleState.IDLE,
    inputPrompt: String = "",
    interactive: Boolean = false,
    onSubmitInput: ((String) -> Unit)? = null,
    onSendEof: (() -> Unit)? = null,
    onClearTerminal: (() -> Unit)? = null,
    onRestartExecution: (() -> Unit)? = null,
    onInputFocusChanged: ((Boolean) -> Unit)? = null
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val effectiveState = if (isRunning && executionState == ExecutionLifecycleState.IDLE) {
        ExecutionLifecycleState.RUNNING
    } else {
        executionState
    }
    val isWaitingForInput = effectiveState == ExecutionLifecycleState.WAITING_FOR_INPUT
    val canAcceptInput = effectiveState == ExecutionLifecycleState.RUNNING || isWaitingForInput

    LaunchedEffect(entries.size, entries.lastOrNull()?.text, output.length, effectiveState) {
        if (entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.lastIndex)
        }
    }

    val statusLabel = when (effectiveState) {
        ExecutionLifecycleState.IDLE -> "IDLE"
        ExecutionLifecycleState.RUNNING -> "RUNNING"
        ExecutionLifecycleState.WAITING_FOR_INPUT -> "WAITING FOR INPUT"
        ExecutionLifecycleState.COMPLETED -> "COMPLETED"
        ExecutionLifecycleState.ERROR -> "ERROR"
        ExecutionLifecycleState.STOPPED -> "STOPPED"
    }

    val statusColor = when (effectiveState) {
        ExecutionLifecycleState.RUNNING -> PySignalOrange
        ExecutionLifecycleState.WAITING_FOR_INPUT -> PySoftAmber
        ExecutionLifecycleState.COMPLETED -> PyStatusSuccess
        ExecutionLifecycleState.ERROR -> PyStatusError
        ExecutionLifecycleState.STOPPED -> PyTextMuted
        ExecutionLifecycleState.IDLE -> PyTextMuted
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PyTerminalSurface)
            .border(1.dp, if (isWaitingForInput) PySoftAmber.copy(alpha = 0.7f) else PySurfaceBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                PulsingStatusDot(
                    color = statusColor,
                    isPulsing = effectiveState == ExecutionLifecycleState.RUNNING || isWaitingForInput,
                    size = 7.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "TERMINAL · $statusLabel",
                        style = PySectionHeaderStyle,
                        color = if (isWaitingForInput) PySoftAmber else PyTextPrimary
                    )
                    if (exitCode != null) {
                        Text(
                            text = "EXIT CODE: $exitCode",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = if (exitCode == 0) PyStatusSuccess else PyStatusError
                        )
                    } else {
                        Text(
                            text = "INTERACTIVE PYTHON CONSOLE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = PyTextMuted
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onClearTerminal != null) {
                    IconButton(
                        onClick = onClearTerminal,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Clear Terminal",
                            tint = PyTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (onRestartExecution != null) {
                    IconButton(
                        onClick = onRestartExecution,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Restart Execution",
                            tint = PyTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (canAcceptInput && onStopExecution != null) {
                    IconButton(
                        onClick = onStopExecution,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PyStatusError.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            Icons.Default.Stop,
                            contentDescription = "Stop Execution",
                            tint = PyStatusError,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = PySurfaceBorder)

        if (entries.isNotEmpty()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    val (displayText, entryColor, fontWeight) = when (entry.type) {
                        TerminalEntryType.STDIN -> Triple(
                            "» ${entry.text}",
                            PySoftAmber,
                            FontWeight.SemiBold
                        )
                        TerminalEntryType.STDERR -> Triple(
                            entry.text.trimEnd('\n'),
                            PyStatusError,
                            FontWeight.Normal
                        )
                        TerminalEntryType.SYSTEM -> Triple(
                            entry.text.trim('\n'),
                            PyTextMuted,
                            FontWeight.Normal
                        )
                        TerminalEntryType.STDOUT -> Triple(
                            entry.text.trimEnd('\n'),
                            PyTextPrimary,
                            FontWeight.Normal
                        )
                    }
                    if (displayText.isNotEmpty() || entry.type == TerminalEntryType.STDIN) {
                        Text(
                            text = displayText,
                            style = PyCodeStyle,
                            fontWeight = fontWeight,
                            color = entryColor
                        )
                    }
                }
            }
        } else {
            val scrollState = rememberScrollState()
            LaunchedEffect(output.length) {
                scrollState.animateScrollTo(scrollState.maxValue)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .verticalScroll(scrollState)
            ) {
                val displayText = if (output.isEmpty()) {
                    "$ python main.py\n_ Ready for interactive execution."
                } else {
                    output
                }
                val textColor = when {
                    output.contains("stderr:") || output.contains("Traceback") || output.contains("[ERROR]") || (exitCode != null && exitCode != 0) -> PyStatusError
                    output.isEmpty() -> PyTextMuted
                    else -> PyTextPrimary
                }
                Text(
                    text = displayText,
                    style = PyCodeStyle,
                    color = textColor
                )
            }
        }

        if (interactive && onSubmitInput != null) {
            if (isWaitingForInput) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(PySoftAmber.copy(alpha = 0.14f))
                        .border(1.dp, PySoftAmber.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (inputPrompt.isNotBlank()) "Waiting for your input... (${inputPrompt.trim()})" else "Waiting for your input...",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PySoftAmber,
                        modifier = Modifier.weight(1f)
                    )
                    if (onSendEof != null) {
                        Text(
                            text = "EOF",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PyTextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onSendEof() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PyBackgroundSecondary)
                    .border(
                        1.dp,
                        if (isWaitingForInput) PySoftAmber else PySurfaceBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "»",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (canAcceptInput) PySoftAmber else PyTextMuted
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    enabled = canAcceptInput,
                    singleLine = true,
                    textStyle = PyCodeStyle.copy(color = PyTextPrimary),
                    cursorBrush = SolidColor(PySoftAmber),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (canAcceptInput) {
                                onSubmitInput(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    decorationBox = { inner ->
                        if (inputText.isEmpty()) {
                            Text(
                                text = when {
                                    isWaitingForInput -> "Enter input (press Send/Enter)..."
                                    canAcceptInput -> "Send stdin to running process..."
                                    else -> "Run code to send input..."
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = PyTextMuted
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            onInputFocusChanged?.invoke(focusState.isFocused)
                        }
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        if (canAcceptInput) {
                            onSubmitInput(inputText)
                            inputText = ""
                        }
                    },
                    enabled = canAcceptInput,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (canAcceptInput) PySignalOrange else PySurfaceBorderSubtle
                        )
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Input",
                        tint = if (canAcceptInput) Color.White else PyTextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
