package com.pymentor.ai.ui.screens.ide

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.ide.IdeUiState
import com.pymentor.ai.feature.ide.PythonSyntaxHighlighter
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyCard
import com.pymentor.ai.ui.components.PySymbolKeyboardBar
import com.pymentor.ai.ui.components.PyTerminalConsole
import com.pymentor.ai.ui.theme.*

@Composable
fun MobileIdeScreen(
    state: IdeUiState,
    onCodeChange: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onRunCode: () -> Unit,
    onStopCode: () -> Unit,
    onApplyAiDiff: () -> Unit,
    onRejectAiDiff: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showTerminalDrawer by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PySurfaceDark)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // File tabs
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.openFiles.forEachIndexed { index, file ->
                    val isSelected = index == state.activeFileIndex
                    Box(
                        modifier = Modifier
                            .background(
                                if (isSelected) PySurfaceElevated else PySurfaceDark,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = file.name + (if (file.isModified) " •" else ""),
                            color = if (isSelected) PyAccentBlue else PyTextSecondary,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Undo / Redo / Run actions
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onUndo, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Undo, contentDescription = "Undo", tint = PyTextPrimary)
                }
                IconButton(onClick = onRedo, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Redo, contentDescription = "Redo", tint = PyTextPrimary)
                }
                if (state.isRunning) {
                    PyButton(
                        text = "Stop",
                        onClick = onStopCode,
                        isDestructive = true,
                        icon = Icons.Default.Stop,
                        modifier = Modifier.height(36.dp)
                    )
                } else {
                    PyButton(
                        text = "Run",
                        onClick = {
                            showTerminalDrawer = true
                            onRunCode()
                        },
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }

        // Code Editor & Line Numbers
        val codeText = state.activeFile?.content ?: ""
        val lines = codeText.lines()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PyBackground)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(8.dp)
            ) {
                // Line numbers
                Column(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    lines.indices.forEach { idx ->
                        Text(
                            text = "${idx + 1}",
                            color = PyTextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }
                }

                // Editor Input
                BasicTextField(
                    value = codeText,
                    onValueChange = onCodeChange,
                    textStyle = PyCodeStyle.copy(color = PyTextPrimary),
                    cursorBrush = SolidColor(PyAccentBlue),
                    modifier = Modifier.widthIn(min = 600.dp),
                    visualTransformation = {
                        androidx.compose.ui.text.input.TransformedText(
                            PythonSyntaxHighlighter.highlight(it.text),
                            androidx.compose.ui.text.input.OffsetMapping.Identity
                        )
                    }
                )
            }
        }

        // Mobile Programming Toolbar (Symbols)
        PySymbolKeyboardBar(
            onSymbolClick = { symbol ->
                val addition = if (symbol == "Tab") "    " else symbol
                onCodeChange(codeText + addition)
            }
        )

        // Collapsible Terminal Console
        if (showTerminalDrawer || state.isRunning) {
            PyTerminalConsole(
                output = state.terminalOutput,
                onStopExecution = onStopCode,
                isRunning = state.isRunning,
                exitCode = state.exitCode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            )
        }

        // AI Diff Review Preview Modal
        val diffProposal = state.activeDiffProposal
        if (diffProposal != null) {
            AlertDialog(
                onDismissRequest = onRejectAiDiff,
                title = { Text("AI Code Suggestion Review") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = diffProposal.explanation,
                            style = PyTypography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PyBadge(text = "PROPOSED CODE", color = PyAccentPurple)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = diffProposal.proposedCode,
                            style = PyCodeStyle,
                            modifier = Modifier
                                .background(PySurfaceDark, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        )
                    }
                },
                confirmButton = {
                    PyButton(text = "Apply Changes", onClick = onApplyAiDiff)
                },
                dismissButton = {
                    PyButton(text = "Reject", onClick = onRejectAiDiff, isPrimary = false)
                }
            )
        }
    }
}
