package com.pymentor.ai.ui.screens.benchmark

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pymentor.ai.benchmark.BenchmarkMode
import com.pymentor.ai.benchmark.BenchmarkResult
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyCard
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
            .padding(16.dp)
    ) {
        Text(
            text = "AI Benchmark Suite",
            style = PyTypography.headlineMedium,
            color = PyTextPrimary
        )
        Text(
            text = "Measure on-device token speed, latency, and thermal stability",
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Active Model Pill
        PyCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Target Model", style = PyTypography.labelSmall, color = PyTextSecondary)
                    Text(text = activeModelName, style = PyTypography.titleMedium, color = PyTextPrimary)
                }
                PyBadge(text = "LOCAL ONLY", color = PyAccentGreen)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Mode Selector Cards
        BenchmarkMode.values().forEach { mode ->
            val isSelected = selectedMode == mode
            PyCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                borderColor = if (isSelected) PyAccentBlue else PyBorderSubtle,
                onClick = { selectedMode = mode }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = mode.title, style = PyTypography.titleMedium, color = PyTextPrimary)
                        Text(text = "Max Tokens: ${mode.maxTokens}", style = PyTypography.labelSmall, color = PyTextSecondary)
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = { selectedMode = mode }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Run Button
        PyButton(
            text = if (isRunning) "Benchmarking In Progress..." else "Start ${selectedMode.title}",
            onClick = { onRunBenchmark(selectedMode) },
            icon = Icons.Default.Speed,
            enabled = !isRunning,
            modifier = Modifier.fillMaxWidth()
        )

        // Results Card
        if (lastResult != null) {
            Spacer(modifier = Modifier.height(16.dp))
            PyCard(modifier = Modifier.fillMaxWidth(), borderColor = PyAccentGreen) {
                Text(text = "Benchmark Results", style = PyTypography.titleMedium, color = PyTextPrimary)
                Divider(modifier = Modifier.padding(vertical = 8.dp), color = PyBorderSubtle)

                ResultRow(label = "Tokens Per Second", value = String.format("%.2f tps", lastResult.tokensPerSecond))
                ResultRow(label = "Time To First Token", value = String.format("%.1f ms", lastResult.timeToFirstTokenMs))
                ResultRow(label = "Model Load Duration", value = String.format("%.1f ms", lastResult.loadDurationMs))
                ResultRow(label = "Total Output Tokens", value = "${lastResult.totalTokens} tokens")
                ResultRow(label = "Thermal Status", value = lastResult.finalThermalState.label)
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = PyTypography.bodyMedium, color = PyTextSecondary)
        Text(text = value, style = PyTypography.titleMedium, color = PyAccentBlue)
    }
}
