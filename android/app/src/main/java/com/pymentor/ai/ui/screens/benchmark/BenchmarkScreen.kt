package com.pymentor.ai.ui.screens.benchmark

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.benchmark.BenchmarkMode
import com.pymentor.ai.benchmark.BenchmarkResult
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun BenchmarkScreen(
    activeModelName: String,
    onRunBenchmark: (BenchmarkMode) -> Unit,
    isRunning: Boolean,
    lastResult: BenchmarkResult?,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(BenchmarkMode.QUICK) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "AI BENCHMARK SUITE",
            style = PyTypography.headlineMedium,
            color = PyTextPrimary
        )
        Text(
            text = "ON-DEVICE INFERENCE LATENCY & THROUGHPUT",
            style = PyTypography.labelSmall,
            color = PyTextSecondary
        )

        InstrumentCard(
            sectionNumber = "01",
            sectionTitle = "TARGET MODEL",
            statusDotColor = PySignalOrange,
            isStatusPulsing = isRunning
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = activeModelName.uppercase(), style = PyTypography.titleMedium, color = PyTextPrimary)
                PyBadge(text = "LOCAL ONLY", color = PyStatusSuccess)
            }
            if (isRunning) {
                Spacer(modifier = Modifier.height(10.dp))
                SignalWave(isActive = true)
            }
        }

        BenchmarkMode.values().forEach { mode ->
            val isSelected = selectedMode == mode
            InstrumentCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (isSelected) PySignalOrange else PySurfaceBorder,
                onClick = { selectedMode = mode }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = mode.title.uppercase(), style = PyTypography.titleMedium, color = PyTextPrimary)
                        Text(text = "MAX TOKENS: ${mode.maxTokens}", style = PyTypography.labelSmall, color = PyTextSecondary)
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = { selectedMode = mode },
                        colors = RadioButtonDefaults.colors(selectedColor = PySignalOrange)
                    )
                }
            }
        }

        PyButton(
            text = if (isRunning) "Benchmarking..." else "Start ${selectedMode.title}",
            onClick = { onRunBenchmark(selectedMode) },
            icon = Icons.Default.Speed,
            enabled = !isRunning,
            modifier = Modifier.fillMaxWidth()
        )

        if (lastResult != null) {
            InstrumentCard(
                sectionNumber = "02",
                sectionTitle = "MEASURED TELEMETRY",
                statusDotColor = PyStatusSuccess,
                borderColor = PyStatusSuccess.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = String.format("%.1f", lastResult.tokensPerSecond),
                            style = PyTelemetryNumberStyle,
                            color = PySignalOrange
                        )
                        Text(
                            text = "TOKENS / SEC",
                            style = PyTypography.labelSmall,
                            color = PyTextSecondary
                        )
                    }
                    Box(modifier = Modifier.width(150.dp)) {
                        MiniBarChart(
                            values = listOf(
                                (lastResult.tokensPerSecond * 0.7f).toFloat(),
                                (lastResult.tokensPerSecond * 0.85f).toFloat(),
                                lastResult.tokensPerSecond.toFloat()
                            )
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = PySurfaceBorderSubtle)
                ResultRow(label = "TIME TO FIRST TOKEN", value = String.format("%.1f ms", lastResult.timeToFirstTokenMs))
                ResultRow(label = "MODEL LOAD DURATION", value = String.format("%.1f ms", lastResult.loadDurationMs))
                ResultRow(label = "OUTPUT TOKENS", value = "${lastResult.totalTokens} tokens")
                ResultRow(label = "THERMAL STATUS", value = lastResult.finalThermalState.label.uppercase())
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = PyTextSecondary
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = PyTextPrimary
        )
    }
}
