package com.pymentor.ai.ui.screens.ide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.feature.ide.IdeUiState
import com.pymentor.ai.feature.ide.PythonSyntaxHighlighter
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

private enum class IdeBottomTab(val label: String) {
    OUTPUT("OUTPUT"),
    TERMINAL("TERMINAL"),
    ERRORS("ERRORS"),
    AI("AI")
}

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
    onOpenFiles: (() -> Unit)? = null,
    onOpenAi: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showBottomPanel by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(IdeBottomTab.TERMINAL) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Compact Industrial IDE Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // File tabs
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.openFiles.forEachIndexed { index, file ->
                    val isSelected = index == state.activeFileIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) PyCardElevated else PyCardBackground)
                            .border(
                                1.dp,
                                if (isSelected) PySignalOrange else PySurfaceBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = file.name.uppercase() + (if (file.isModified) " *" else ""),
                            fontFamily = FontFamily.Monospace,
                            color = if (isSelected) PyTextPrimary else PyTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Compact controls: Undo, Redo, Files, Terminal toggle, Run/Stop
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onUndo, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = PyTextSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRedo, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = PyTextSecondary, modifier = Modifier.size(18.dp))
                }
                if (onOpenFiles != null) {
                    IconButton(onClick = onOpenFiles, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Files", tint = PyTextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(
                    onClick = { showBottomPanel = !showBottomPanel },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = "Terminal",
                        tint = if (showBottomPanel) PySignalOrange else PyTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (state.isRunning) {
                    PyButton(
                        text = "Stop",
                        onClick = onStopCode,
                        isDestructive = true,
                        icon = Icons.Default.Stop,
                        modifier = Modifier.height(34.dp)
                    )
                } else {
                    PyButton(
                        text = "Run",
                        onClick = {
                            showBottomPanel = true
                            activeTab = IdeBottomTab.TERMINAL
                            onRunCode()
                        },
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.height(34.dp)
                    )
                }
            }
        }

        // Code Editor & Minimal Gutter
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
                    .padding(10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    lines.indices.forEach { idx ->
                        Text(
                            text = "${idx + 1}",
                            color = PyTextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 19.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(PySurfaceBorderSubtle)
                )
                Spacer(modifier = Modifier.width(12.dp))

                BasicTextField(
                    value = codeText,
                    onValueChange = onCodeChange,
                    textStyle = PyCodeStyle.copy(color = PyTextPrimary),
                    cursorBrush = SolidColor(PySignalOrange),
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

        // Programming Symbol Bar
        PySymbolKeyboardBar(
            onSymbolClick = { symbol ->
                val addition = if (symbol == "Tab") "    " else symbol
                onCodeChange(codeText + addition)
            }
        )

        // Collapsible Bottom Panel with Tabs (OUTPUT, TERMINAL, ERRORS, AI)
        if (showBottomPanel || state.isRunning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PyBackgroundSecondary)
                    .border(1.dp, PySurfaceBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IdeBottomTab.values().forEach { tab ->
                            val selected = activeTab == tab
                            Column(
                                modifier = Modifier
                                    .clickable {
                                        if (tab == IdeBottomTab.AI && onOpenAi != null) {
                                            onOpenAi()
                                        } else {
                                            activeTab = tab
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tab.label,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) PySignalOrange else PyTextSecondary,
                                    letterSpacing = 0.8.sp
                                )
                                if (selected) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(2.dp)
                                            .background(PySignalOrange)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { showBottomPanel = false },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse", tint = PyTextSecondary)
                    }
                }

                val filteredOutput = when (activeTab) {
                    IdeBottomTab.ERRORS -> state.terminalOutput.lines()
                        .filter { it.contains("stderr:") || it.contains("Error") || it.contains("[ERROR]") }
                        .joinToString("\n")
                        .ifBlank { "No errors recorded." }
                    else -> state.terminalOutput
                }

                PyTerminalConsole(
                    output = filteredOutput,
                    onStopExecution = onStopCode,
                    isRunning = state.isRunning,
                    exitCode = state.exitCode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // AI Diff Review Preview Modal
        val diffProposal = state.activeDiffProposal
        if (diffProposal != null) {
            AlertDialog(
                containerColor = PyCardBackground,
                onDismissRequest = onRejectAiDiff,
                title = { Text("AI CODE SUGGESTION REVIEW", style = PyTypography.headlineMedium) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = diffProposal.explanation,
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PyBadge(text = "PROPOSED CODE", color = PySignalOrange)
                        Spacer(modifier = Modifier.height(6.dp))
                        PyCodeBlock(code = diffProposal.proposedCode)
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
