package com.pymentor.ai.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.ThermalState
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.runtime.InferenceMetrics
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.navigation.Screen
import com.pymentor.ai.ui.theme.*

data class HomeDashboardState(
    val activeModelName: String? = null,
    val inferenceBackend: String = "CPU / NEON",
    val engineState: EngineState = EngineState.Unloaded,
    val lastMetrics: InferenceMetrics? = null,
    val deviceProfile: DeviceProfile? = null,
    val currentLearningLevel: Int = 1,
    val currentLearningPath: String = "Introduction to Python",
    val modulesCompleted: Int = 0,
    val totalModules: Int = 6,
    val lessonsCompleted: Int = 0,
    val totalLessons: Int = 37,
    val tasksCompleted: Int = 0,
    val totalTasks: Int = 20,
    val totalXp: Int = 0,
    val streakDays: Int = 1,
    val activeProjectName: String? = null,
    val activeProjectFile: String = "main.py",
    val activeProjectFileCount: Int = 0,
    val activeProjectLastOpened: String = "Never",
    val pythonRuntimeStatus: String = "READY",
    val pythonVersion: String = "Python 3.11 (Local)",
    val lastPythonExecution: String = "No runs yet",
    val currentTaskTitle: String = "Your First Output",
    val currentTaskDifficulty: String = "EASY",
    val currentTaskCompleted: Boolean = false,
    val lastAiTopic: String = "No conversations yet",
    val recentTpsHistory: List<Float> = emptyList(),
    val recentActivityPoints: List<Float> = emptyList()
)

@Composable
fun HomeDashboardScreen(
    state: HomeDashboardState,
    onNavigate: (String) -> Unit,
    onToggleModelLoad: () -> Unit,
    onRunQuickPython: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        val columns = when {
            maxWidth >= 840.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            DashboardHeader(state = state)

            val cards: List<@Composable () -> Unit> = listOf(
                { AiEngineCard(state = state, onToggleModelLoad = onToggleModelLoad, onSelectModel = { onNavigate(Screen.Models.route) }) },
                { LearningProgressCard(state = state, onContinue = { onNavigate(Screen.Learn.route) }) },
                { TaskSystemCard(state = state, onContinue = { onNavigate(Screen.Tasks.route) }) },
                { ActiveProjectCard(state = state, onOpen = { onNavigate(Screen.IDE.route) }, onBrowse = { onNavigate(Screen.Projects.route) }) },
                { DeviceProfileCard(state = state, onInspect = { onNavigate(Screen.DeviceProfile.route) }) },
                { PythonRuntimeCard(state = state, onRun = onRunQuickPython, onOpenTerminal = { onNavigate(Screen.IDE.route) }) },
                { SystemPerformanceCard(state = state, onBenchmark = { onNavigate(Screen.Benchmark.route) }) },
                { RecentActivityCard(state = state, onOpenAi = { onNavigate(Screen.AI.route) }) }
            )

            // Responsive Adaptive Grid
            if (columns == 1) {
                cards.forEach { card -> card() }
            } else {
                val rows = cards.chunked(columns)
                rows.forEach { rowCards ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowCards.forEach { card ->
                            Box(modifier = Modifier.weight(1f)) {
                                card()
                            }
                        }
                        repeat(columns - rowCards.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(state: HomeDashboardState) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                PyMentorLogoMark(size = 36.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "PYMENTOR AI",
                        style = PyTypography.displayLarge,
                        color = PyTextPrimary
                    )
                    Text(
                        text = "OFFLINE DEVELOPMENT SYSTEM",
                        style = PySectionHeaderStyle,
                        color = PyTextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                PulsingStatusDot(color = PySignalOrange, isPulsing = true, size = 7.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "READY",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = PyTextPrimary,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Compact telemetry status strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PyBadge(
                text = state.activeModelName ?: "NO MODEL",
                color = if (state.engineState == EngineState.Ready) PyStatusSuccess else PyTextSecondary
            )
            PyBadge(
                text = "TIER: ${state.deviceProfile?.performanceTier?.label ?: "SCANNING"}",
                color = PySoftAmber
            )
            PyBadge(
                text = "PY: ${state.pythonRuntimeStatus}",
                color = PyStatusInfo
            )
        }
    }
}

@Composable
private fun AiEngineCard(
    state: HomeDashboardState,
    onToggleModelLoad: () -> Unit,
    onSelectModel: () -> Unit
) {
    val isReady = state.engineState == EngineState.Ready
    val isGenerating = state.engineState == EngineState.Generating
    val statusText = when (state.engineState) {
        EngineState.Unloaded -> "MODEL NOT LOADED"
        EngineState.Loading -> "LOADING WEIGHTS..."
        EngineState.Ready -> "STATUS: READY"
        EngineState.Generating -> "STATUS: GENERATING"
        EngineState.Stopping -> "STATUS: STOPPING"
        is EngineState.Error -> "STATUS: ERROR"
    }

    InstrumentCard(
        sectionNumber = "01",
        sectionTitle = "AI ENGINE",
        statusDotColor = if (isReady || isGenerating) PySignalOrange else PyTextMuted,
        isStatusPulsing = isGenerating || isReady
    ) {
        Text(
            text = (state.activeModelName ?: "MODEL NOT LOADED").uppercase(),
            style = PyTypography.headlineMedium,
            color = if (state.activeModelName != null) PyTextPrimary else PyTextMuted
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${state.inferenceBackend} · $statusText",
            style = PyTypography.labelSmall,
            color = if (isReady) PyStatusSuccess else PyTextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        val tps = state.lastMetrics?.tokensPerSecond
        if (tps != null && tps > 0.0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = String.format("%.1f", tps),
                        style = PyTelemetryNumberStyle,
                        color = PyTextPrimary
                    )
                    Text(
                        text = "TOKENS / SEC",
                        style = PyTypography.labelSmall,
                        color = PyTextSecondary
                    )
                }
                Box(modifier = Modifier.width(140.dp)) {
                    MiniBarChart(values = state.recentTpsHistory)
                }
            }
        } else {
            Text(
                text = "METRICS UNAVAILABLE",
                style = PyTypography.labelSmall,
                color = PyTextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            SignalWave(isActive = isGenerating)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PyButton(
                text = if (isReady) "Unload" else "Models",
                onClick = if (isReady) onToggleModelLoad else onSelectModel,
                isPrimary = !isReady,
                modifier = Modifier.weight(1f)
            )
            if (isReady) {
                PyButton(
                    text = "Catalog",
                    onClick = onSelectModel,
                    isPrimary = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DeviceProfileCard(
    state: HomeDashboardState,
    onInspect: () -> Unit
) {
    val profile = state.deviceProfile
    val totalRam = profile?.totalRamBytes ?: 0L
    val availRam = profile?.availableRamBytes ?: 0L
    val usedFraction = if (totalRam > 0) ((totalRam - availRam).toFloat() / totalRam.toFloat()).coerceIn(0f, 1f) else 0f

    InstrumentCard(
        sectionNumber = "02",
        sectionTitle = "DEVICE PROFILE",
        statusDotColor = if (profile != null) PyStatusSuccess else PyTextMuted,
        onClick = onInspect
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DotRing(
                progress = usedFraction,
                centerValue = if (totalRam > 0) "${(usedFraction * 100).toInt()}%" else "--",
                centerLabel = "RAM USED"
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryLine("RAM", if (totalRam > 0) Formatters.formatBytes(totalRam) else "UNAVAILABLE")
                TelemetryLine("CPU", if (profile != null) "${profile.cpuCores} CORES · ${profile.cpuArchitecture}" else "UNAVAILABLE")
                TelemetryLine("GPU", profile?.gpuName ?: "UNAVAILABLE")
                TelemetryLine("VULKAN", if (profile?.isVulkanSupported == true) "SUPPORTED" else "CPU FALLBACK")
                TelemetryLine("TIER", profile?.performanceTier?.label?.uppercase() ?: "UNKNOWN", highlight = true)
            }
        }
    }
}

@Composable
private fun LearningProgressCard(
    state: HomeDashboardState,
    onContinue: () -> Unit
) {
    InstrumentCard(
        sectionNumber = "03",
        sectionTitle = "LEARNING PROGRESS",
        statusDotColor = PySoftAmber
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LEVEL ${state.currentLearningLevel} · ${state.currentLearningPath.uppercase()}",
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "MODULES: ${state.modulesCompleted}/${state.totalModules} · LESSONS: ${state.lessonsCompleted}/${state.totalLessons}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "TASKS: ${state.tasksCompleted}/${state.totalTasks} · ${state.streakDays}D STREAK",
                    style = PyTypography.labelSmall,
                    color = PyTextMuted
                )
            }
            Text(
                text = "${state.totalXp} XP",
                style = PyTelemetryNumberStyle,
                color = PySignalOrange
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        PyProgressBar(
            progress = if (state.totalLessons > 0) state.lessonsCompleted.toFloat() / state.totalLessons.toFloat() else 0f
        )
        Spacer(modifier = Modifier.height(10.dp))
        ProgressDots(
            totalSteps = state.totalModules.coerceAtLeast(1),
            completedSteps = state.modulesCompleted.coerceIn(0, state.totalModules.coerceAtLeast(1))
        )
        Spacer(modifier = Modifier.height(12.dp))
        PyButton(
            text = "Continue Learning",
            onClick = onContinue,
            icon = Icons.Default.School,
            isPrimary = false,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ActiveProjectCard(
    state: HomeDashboardState,
    onOpen: () -> Unit,
    onBrowse: () -> Unit
) {
    InstrumentCard(
        sectionNumber = "04",
        sectionTitle = "ACTIVE PROJECT",
        statusDotColor = if (state.activeProjectName != null) PyStatusSuccess else PyTextMuted
    ) {
        Text(
            text = (state.activeProjectName ?: "NO ACTIVE PROJECT").uppercase(),
            style = PyTypography.headlineMedium,
            color = PyTextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        TelemetryLine("FILE", state.activeProjectFile)
        TelemetryLine("FILES", "${state.activeProjectFileCount}")
        TelemetryLine("OPENED", state.activeProjectLastOpened)

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PyButton(
                text = "Quick Open",
                onClick = onOpen,
                icon = Icons.Default.Code,
                modifier = Modifier.weight(1f)
            )
            PyButton(
                text = "Projects",
                onClick = onBrowse,
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PythonRuntimeCard(
    state: HomeDashboardState,
    onRun: () -> Unit,
    onOpenTerminal: () -> Unit
) {
    InstrumentCard(
        sectionNumber = "05",
        sectionTitle = "PYTHON RUNTIME",
        statusDotColor = PyStatusSuccess,
        isStatusPulsing = state.pythonRuntimeStatus == "RUNNING"
    ) {
        Text(
            text = state.pythonVersion.uppercase(),
            style = PyTypography.titleMedium,
            color = PyTextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        TelemetryLine("STATUS", state.pythonRuntimeStatus, highlight = true)
        TelemetryLine("LAST RUN", state.lastPythonExecution)

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PyButton(
                text = "Run",
                onClick = onRun,
                icon = Icons.Default.PlayArrow,
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
            PyButton(
                text = "Terminal",
                onClick = onOpenTerminal,
                icon = Icons.Default.Terminal,
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TaskSystemCard(
    state: HomeDashboardState,
    onContinue: () -> Unit
) {
    InstrumentCard(
        sectionNumber = "06",
        sectionTitle = "TASK SYSTEM",
        statusDotColor = if (state.currentTaskCompleted) PyStatusSuccess else PySignalOrange
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.currentTaskTitle.uppercase(),
                style = PyTypography.titleMedium,
                color = PyTextPrimary,
                modifier = Modifier.weight(1f)
            )
            PyBadge(text = state.currentTaskDifficulty, color = PySoftAmber)
        }
        Spacer(modifier = Modifier.height(6.dp))
        TelemetryLine("COMPLETED", "${state.tasksCompleted} / ${state.totalTasks}")
        Spacer(modifier = Modifier.height(8.dp))
        PyProgressBar(
            progress = if (state.totalTasks > 0) state.tasksCompleted.toFloat() / state.totalTasks else 0f
        )
        Spacer(modifier = Modifier.height(12.dp))
        PyButton(
            text = "Continue Challenge",
            onClick = onContinue,
            icon = Icons.Default.Code,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SystemPerformanceCard(
    state: HomeDashboardState,
    onBenchmark: () -> Unit
) {
    val profile = state.deviceProfile
    val ramUsage = if (profile != null && profile.totalRamBytes > 0) {
        ((profile.totalRamBytes - profile.availableRamBytes).toFloat() / profile.totalRamBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val thermal = profile?.thermalState ?: ThermalState.UNKNOWN
    val thermalColor = when (thermal) {
        ThermalState.NOMINAL, ThermalState.FAIR -> PyStatusSuccess
        ThermalState.SERIOUS -> PyStatusWarning
        ThermalState.CRITICAL, ThermalState.EMERGENCY, ThermalState.SHUTDOWN -> PyStatusError
        ThermalState.UNKNOWN -> PyTextMuted
    }

    InstrumentCard(
        sectionNumber = "07",
        sectionTitle = "SYSTEM PERFORMANCE",
        statusDotColor = thermalColor,
        onClick = onBenchmark
    ) {
        DotGrid(fillFraction = ramUsage, columns = 12, rows = 3)
        Spacer(modifier = Modifier.height(10.dp))
        TelemetryLine(
            "MEMORY",
            if (profile != null) "${Formatters.formatBytes(profile.availableRamBytes)} FREE" else "UNAVAILABLE"
        )
        TelemetryLine("THERMAL", thermal.label.uppercase())
        TelemetryLine(
            "MODEL RUNTIME",
            if (state.engineState == EngineState.Ready) "ACTIVE (${state.inferenceBackend})" else "IDLE"
        )
    }
}

@Composable
private fun RecentActivityCard(
    state: HomeDashboardState,
    onOpenAi: () -> Unit
) {
    InstrumentCard(
        sectionNumber = "08",
        sectionTitle = "RECENT ACTIVITY",
        statusDotColor = PyStatusInfo,
        onClick = onOpenAi
    ) {
        ActivityLine(points = state.recentActivityPoints)
        Spacer(modifier = Modifier.height(10.dp))
        TelemetryLine("PROJECT", state.activeProjectName ?: "NONE")
        TelemetryLine("TASK", state.currentTaskTitle)
        TelemetryLine("AI CHAT", state.lastAiTopic)
    }
}

@Composable
private fun TelemetryLine(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            color = PyTextMuted
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            fontSize = 11.sp,
            color = if (highlight) PySignalOrange else PyTextPrimary
        )
    }
}
