package com.pymentor.ai.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.ui.theme.*

/**
 * Standard Surface Card with developer aesthetic and subtle border.
 */
@Composable
fun PyCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = PySurfaceDark,
    borderColor: Color = PyBorderSubtle,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content
    )
}

/**
 * High-contrast Action Button.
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
        isDestructive -> PyAccentRed
        isPrimary -> PyAccentBlue
        else -> PySurfaceElevated
    }
    val contentColor = when {
        isDestructive -> PyTextPrimary
        isPrimary -> PyBackground
        else -> PyTextPrimary
    }

    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = PySurfaceElevated.copy(alpha = 0.5f),
            disabledContentColor = PyTextMuted
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
    }
}

/**
 * Hardware / Model status badge pill.
 */
@Composable
fun PyBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PyAccentBlue,
    backgroundColor: Color = color.copy(alpha = 0.15f)
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}

/**
 * Animated Progress Bar with percentage and speed tags.
 */
@Composable
fun PyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = PyAccentBlue,
    trackColor: Color = PySurfaceElevated
) {
    val animatedProgress by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "prog")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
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
 * Mobile Coding Keyboard Symbols Bar.
 * Provides quick access to symbols hard to type on mobile virtual keyboards.
 */
@Composable
fun PySymbolKeyboardBar(
    onSymbolClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val symbols = listOf("Tab", ":", "(", ")", "[", "]", "{", "}", "=", "\"", "'", "->", "_", "#", "<", ">", "+", "-", "*", "/")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PySurfaceElevated)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        symbols.forEach { sym ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(PySurfaceDark)
                    .border(1.dp, PyBorderSubtle, RoundedCornerShape(6.dp))
                    .clickable { onSymbolClick(sym) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sym,
                    color = PyTextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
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
            .clip(RoundedCornerShape(8.dp))
            .background(PySurfaceDark)
            .border(1.dp, PyBorderSubtle, RoundedCornerShape(8.dp))
            .padding(12.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        // Line numbers column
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
        // Vertical divider
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(PyBorderSubtle)
        )
        Spacer(modifier = Modifier.width(12.dp))
        // Code lines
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
 * Interactive Terminal / Console output buffer.
 */
@Composable
fun PyTerminalConsole(
    output: String,
    onStopExecution: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isRunning: Boolean = false,
    exitCode: Int? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF010409))
            .border(1.dp, PyBorderSubtle, RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isRunning) PyAccentGreen else if (exitCode == 0) PyAccentBlue else PyTextMuted)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRunning) "RUNNING" else "TERMINAL",
                    style = PyCodeStyle,
                    color = PyTextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                if (exitCode != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    PyBadge(
                        text = "exit: $exitCode",
                        color = if (exitCode == 0) PyAccentGreen else PyAccentRed
                    )
                }
            }

            if (isRunning && onStopExecution != null) {
                PyButton(
                    text = "Kill",
                    onClick = onStopExecution,
                    isDestructive = true,
                    modifier = Modifier.height(30.dp)
                )
            }
        }

        Divider(modifier = Modifier.padding(vertical = 8.dp), color = PyBorderSubtle)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = if (output.isEmpty()) "> Process ready. Output will appear here." else output,
                style = PyCodeStyle,
                color = if (output.isEmpty()) PyTextMuted else PyTextPrimary
            )
        }
    }
}
