package com.pymentor.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pymentor.ai.benchmark.BenchmarkEngine
import com.pymentor.ai.benchmark.BenchmarkResult
import com.pymentor.ai.core.common.NetworkConnectivityMonitor
import com.pymentor.ai.core.database.ChatMessageEntity
import com.pymentor.ai.core.database.ConversationEntity
import com.pymentor.ai.core.database.LocalModelEntity
import com.pymentor.ai.core.database.LocalModelStatus
import com.pymentor.ai.core.database.ProgressRepository
import com.pymentor.ai.core.database.PyMentorDatabase
import com.pymentor.ai.core.database.TerminalHistoryEntity
import com.pymentor.ai.core.device.DefaultDeviceProfileService
import com.pymentor.ai.core.model.*
import com.pymentor.ai.core.storage.StorageManager
import com.pymentor.ai.core.storage.UserPreferencesStore
import com.pymentor.ai.feature.ide.IdeViewModel
import com.pymentor.ai.feature.ide.OpenFile
import com.pymentor.ai.feature.projects.ProjectItem
import com.pymentor.ai.feature.projects.ProjectManager
import com.pymentor.ai.feature.tasks.TaskProgressionManager
import com.pymentor.ai.feature.tasks.TaskTestRunner
import com.pymentor.ai.feature.tasks.TaskTutorViewModel
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.feature.tutor.TutorOrchestrator
import com.pymentor.ai.modelmanager.DefaultModelDownloadManager
import com.pymentor.ai.modelmanager.DownloadProgress
import com.pymentor.ai.modelmanager.DownloadStatus
import com.pymentor.ai.modelmanager.RecommendationEngine
import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.python.AndroidPythonExecutor
import com.pymentor.ai.runtime.DefaultAiInferenceEngine
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.ui.navigation.BottomNavItems
import com.pymentor.ai.ui.navigation.Screen
import com.pymentor.ai.ui.screens.benchmark.BenchmarkScreen
import com.pymentor.ai.ui.screens.device.DeviceProfileScreen
import com.pymentor.ai.ui.screens.home.HomeDashboardScreen
import com.pymentor.ai.ui.screens.home.HomeDashboardState
import com.pymentor.ai.ui.screens.ide.MobileIdeScreen
import com.pymentor.ai.ui.screens.learn.CurriculumScreen
import com.pymentor.ai.ui.screens.models.ModelCatalogScreen
import com.pymentor.ai.ui.screens.projects.ProjectListScreen
import com.pymentor.ai.ui.screens.tasks.TaskWorkspaceScreen
import com.pymentor.ai.ui.screens.tutor.TutorChatScreen
import com.pymentor.ai.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PyMentorTheme {
                MainAppScaffold()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainAppScaffold() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route

    // Core services initialized locally
    val storageManager = remember { StorageManager(context) }
    val connectivityMonitor = remember { NetworkConnectivityMonitor(context) }
    val database = remember { PyMentorDatabase.getInstance(context) }
    val progressRepo = remember { ProgressRepository(database) }
    val prefsStore = remember { UserPreferencesStore(context) }
    val deviceService = remember { DefaultDeviceProfileService(context) }
    val inferenceEngine = remember { DefaultAiInferenceEngine() }
    val pythonExecutor = remember { AndroidPythonExecutor(context) }

    val defaultConvId = "default_tutor"
    val ideViewModel = remember {
        IdeViewModel(
            pythonExecutor = pythonExecutor,
            scope = scope,
            onPersistFile = { path, content ->
                val targetFile = File(storageManager.getDefaultProjectDir(), path)
                storageManager.writeTextAtomic(targetFile, content)
                prefsStore.setLastOpenedProjectAndFile("default", path)
            },
            onPersistTerminal = { fileName, output, exitCode ->
                database.terminalHistoryDao().insertExecution(
                    TerminalHistoryEntity(
                        projectId = "default",
                        fileName = fileName,
                        command = "python3 $fileName",
                        output = output,
                        exitCode = exitCode ?: 0
                    )
                )
            },
            onPersistAutoPair = { enabled ->
                prefsStore.setAutoPairEnabled(enabled)
            }
        )
    }
    val tutorOrchestrator = remember {
        TutorOrchestrator(
            inferenceEngine = inferenceEngine,
            scope = scope,
            onPersistMessage = { msg ->
                database.chatDao().insertConversation(
                    ConversationEntity(
                        id = defaultConvId,
                        title = "PyMentor Local AI",
                        mode = "LEARN",
                        updatedAt = System.currentTimeMillis()
                    )
                )
                database.chatDao().insertMessage(
                    ChatMessageEntity(
                        id = msg.id,
                        conversationId = defaultConvId,
                        sender = msg.sender,
                        content = msg.content,
                        timestamp = msg.timestamp
                    )
                )
            },
            onClearPersistedChat = {
                database.chatDao().clearMessagesForConversation(defaultConvId)
            },
            onPersistMode = { mode ->
                prefsStore.setPreferredTutorMode(mode.name)
            }
        )
    }
    val taskTutorViewModel = remember { TaskTutorViewModel(inferenceEngine, scope) }
    val taskRunner = remember { TaskTestRunner(pythonExecutor) }
    val projectManager = remember { ProjectManager(storageManager.projectsDir) }
    val benchmarkEngine = remember { BenchmarkEngine(inferenceEngine) }
    val downloadManager = remember { DefaultModelDownloadManager(storageManager) }
    val catalogModels = remember { sampleCatalogModels() }

    // Observed states
    val deviceProfile by deviceService.cachedProfile.collectAsState()
    val engineState by inferenceEngine.state.collectAsState()
    val lastMetrics by inferenceEngine.lastMetrics.collectAsState()
    val ideState by ideViewModel.uiState.collectAsState()
    val tutorState by tutorOrchestrator.uiState.collectAsState()
    val taskTutorState by taskTutorViewModel.uiState.collectAsState()

    var projects by remember { mutableStateOf<List<ProjectItem>>(emptyList()) }
    var activeModelId by remember { mutableStateOf<String?>(null) }
    var activeModelName by remember { mutableStateOf<String?>(null) }
    var installedModelIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastBenchmark by remember { mutableStateOf<BenchmarkResult?>(null) }
    var isBenchmarkRunning by remember { mutableStateOf(false) }

    val downloadProgressMap = remember { mutableStateMapOf<String, DownloadProgress>() }
    LaunchedEffect(catalogModels) {
        installedModelIds = (storageManager.modelsDir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.endsWith(".gguf") }
            .map { it.name.removeSuffix(".gguf") }
            .toSet()

        catalogModels.forEach { model ->
            launch {
                downloadManager.getProgress(model.id).collect { prog ->
                    downloadProgressMap[model.id] = prog
                    if (prog.status == DownloadStatus.COMPLETE && !installedModelIds.contains(model.id)) {
                        installedModelIds = installedModelIds + model.id
                        activeModelId = model.id
                        activeModelName = model.name
                        val modelFile = storageManager.getModelFile("${model.id}.gguf")
                        database.modelDao().insertOrUpdate(
                            LocalModelEntity(
                                id = model.id,
                                name = model.name,
                                fileName = "${model.id}.gguf",
                                filePath = modelFile.absolutePath,
                                totalSizeBytes = modelFile.length(),
                                downloadedBytes = modelFile.length(),
                                sha256 = "",
                                status = LocalModelStatus.INSTALLED,
                                isActive = true,
                                downloadUrl = model.download_url,
                                installedAt = System.currentTimeMillis()
                            )
                        )
                        prefsStore.setSelectedModel(model.id, model.name)
                        inferenceEngine.initialize()
                        inferenceEngine.loadModel(modelFile.absolutePath)
                    }
                }
            }
        }
    }

    // Persistent curriculum & task state
    val curriculumLevels = remember { OfflineCurriculum.levels }
    val allTasks = remember { OfflineCurriculum.allTasks }
    var activeTask by remember { mutableStateOf(allTasks.first()) }
    var completedTaskIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var completedLessonIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentLessonId by remember { mutableStateOf("L01") }
    var activeLesson by remember { mutableStateOf<Lesson?>(null) }
    var activeModule by remember { mutableStateOf<CurriculumLevel?>(null) }
    var returnToLearnOnBack by remember { mutableStateOf(false) }
    var streakDays by remember { mutableIntStateOf(1) }
    var taskCode by remember { mutableStateOf(activeTask.starterCode) }
    var taskResult by remember { mutableStateOf<TaskEvaluationResult?>(null) }
    var isRunningTask by remember { mutableStateOf(false) }
    var totalXp by remember { mutableIntStateOf(0) }
    var tasksCompletedCount by remember { mutableIntStateOf(0) }
    var isStateRestored by remember { mutableStateOf(false) }

    val switchToTask: (TaskChallenge) -> Unit = { target ->
        if (target.id != activeTask.id) {
            val prevTask = activeTask
            val prevCode = taskCode
            scope.launch {
                withContext(Dispatchers.IO) {
                    progressRepo.saveTaskCodeDraft(prevTask.id, prevTask.title, prevCode)
                    prefsStore.setActiveTaskId(target.id)
                    val savedTarget = database.taskProgressDao().getTaskProgress(target.id)
                    withContext(Dispatchers.Main) {
                        activeTask = target
                        taskCode = savedTarget?.userCode?.ifEmpty { target.starterCode } ?: target.starterCode
                        val savedPassed = savedTarget?.lastTestPassed
                        taskResult = if (savedPassed != null) {
                            TaskEvaluationResult(
                                taskId = target.id,
                                isPassed = savedPassed,
                                actualOutput = savedTarget.actualOutput,
                                expectedOutput = savedTarget.expectedOutput,
                                earnedXp = savedTarget.xpAwarded,
                                feedbackMessage = savedTarget.feedbackMessage
                            )
                        } else null
                        taskTutorViewModel.restorePersistedTaskState(
                            taskId = target.id,
                            hintRevealed = savedTarget?.hintRevealed ?: false,
                            hintUsageCount = savedTarget?.hintCount ?: 0,
                            lastTutorResponse = savedTarget?.lastTutorResponse ?: ""
                        )
                    }
                }
            }
        }
    }

    // Startup restoration: load Room + DataStore + internal files BEFORE enabling autosave
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            deviceService.scanDevice()
            projects = projectManager.listProjects()

            val prefs = prefsStore.getSnapshot()
            val stats = progressRepo.getOrInitStats()
            totalXp = stats.totalXp
            tasksCompletedCount = stats.completedTasksCount
            streakDays = stats.currentStreak.coerceAtLeast(1)
            completedLessonIds = prefs.completedLessonIds
            currentLessonId = prefs.currentLessonId
            activeLesson = OfflineCurriculum.allLessons.firstOrNull { it.id == prefs.currentLessonId }
            activeModule = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == prefs.currentLessonId } }

            val allTaskProgress = database.taskProgressDao().getAllTaskProgress()
            completedTaskIds = allTaskProgress.filter { it.isCompleted }.map { it.taskId }.toSet()

            val restoredTask = prefs.activeTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
                ?.takeIf { TaskProgressionManager.isTaskUnlocked(it.id, allTasks, completedTaskIds) }
                ?: allTasks.first()
            activeTask = restoredTask

            // Restore Task progress & code
            val savedTask = allTaskProgress.firstOrNull { it.taskId == restoredTask.id }
            if (savedTask != null) {
                if (savedTask.userCode.isNotEmpty()) {
                    taskCode = savedTask.userCode
                } else {
                    taskCode = restoredTask.starterCode
                }
                val savedPassed = savedTask.lastTestPassed
                if (savedPassed != null) {
                    taskResult = TaskEvaluationResult(
                        taskId = savedTask.taskId,
                        isPassed = savedPassed,
                        actualOutput = savedTask.actualOutput,
                        expectedOutput = savedTask.expectedOutput,
                        earnedXp = savedTask.xpAwarded,
                        feedbackMessage = savedTask.feedbackMessage
                    )
                }
                taskTutorViewModel.restorePersistedTaskState(
                    taskId = savedTask.taskId,
                    hintRevealed = savedTask.hintRevealed,
                    hintUsageCount = savedTask.hintCount,
                    lastTutorResponse = savedTask.lastTutorResponse
                )
            } else {
                taskCode = restoredTask.starterCode
            }

            // Restore IDE code & terminal history
            val ideFile = File(storageManager.getDefaultProjectDir(), prefs.lastOpenedFilePath)
            val savedIdeCode = storageManager.readTextSafe(ideFile)
            val latestTerminal = database.terminalHistoryDao().getLatestExecution()
            if (savedIdeCode != null || latestTerminal != null) {
                val restoredFiles = if (savedIdeCode != null) {
                    listOf(
                        OpenFile(
                            name = ideFile.name,
                            path = prefs.lastOpenedFilePath,
                            textFieldValue = TextFieldValue(savedIdeCode, TextRange(0)),
                            isModified = false
                        )
                    )
                } else {
                    ideViewModel.uiState.value.openFiles
                }
                ideViewModel.restorePersistedState(
                    openFiles = restoredFiles,
                    activeIndex = 0,
                    terminalOutput = latestTerminal?.output ?: "",
                    exitCode = latestTerminal?.exitCode,
                    autoPairEnabled = prefs.autoPairEnabled
                )
            }

            // Restore AI chat history & mode
            val savedMessages = database.chatDao().getMessagesForConversation(defaultConvId).first()
            val savedMode = runCatching { TutorMode.valueOf(prefs.preferredTutorMode) }.getOrDefault(TutorMode.LEARN)
            if (savedMessages.isNotEmpty() || savedMode != TutorMode.LEARN) {
                tutorOrchestrator.restoreHistory(
                    messages = savedMessages.map {
                        ChatMessage(
                            id = it.id,
                            sender = it.sender,
                            content = it.content,
                            isStreaming = false,
                            timestamp = it.timestamp
                        )
                    },
                    mode = savedMode
                )
            }

            // Sync & restore selected local model if valid file exists on disk
            val diskModels = (storageManager.modelsDir.listFiles() ?: emptyArray())
                .filter { it.isFile && it.name.endsWith(".gguf") && it.length() > 0L }
            installedModelIds = diskModels.map { it.name.removeSuffix(".gguf") }.toSet()

            val selectedId = prefs.selectedModelId
            if (selectedId != null && installedModelIds.contains(selectedId)) {
                val modelFile = storageManager.getModelFile("$selectedId.gguf")
                if (modelFile.exists() && modelFile.length() > 0L) {
                    val catalogMatch = catalogModels.firstOrNull { it.id == selectedId }
                    activeModelId = selectedId
                    activeModelName = prefs.selectedModelName ?: catalogMatch?.name ?: selectedId
                    inferenceEngine.initialize()
                    inferenceEngine.loadModel(modelFile.absolutePath, catalogMatch?.default_context_length ?: 2048)
                }
            }
        }
        isStateRestored = true
    }

    // Debounced autosave for Task code
    LaunchedEffect(taskCode, isStateRestored) {
        if (!isStateRestored) return@LaunchedEffect
        delay(400)
        withContext(Dispatchers.IO) {
            progressRepo.saveTaskCodeDraft(activeTask.id, activeTask.title, taskCode)
        }
    }

    // Save Task AI Tutor response when completed
    LaunchedEffect(taskTutorState.responseText, taskTutorState.isLoading, isStateRestored) {
        if (!isStateRestored || taskTutorState.isLoading || taskTutorState.responseText.isBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            progressRepo.saveTaskTutorResponse(activeTask.id, activeTask.title, taskTutorState.responseText)
        }
    }

    // Flush pending saves when app goes to background or stops
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isStateRestored) {
        val observer = LifecycleEventObserver { _, event ->
            if (isStateRestored && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)) {
                ideViewModel.flushPendingSave()
                scope.launch(Dispatchers.IO) {
                    progressRepo.saveTaskCodeDraft(activeTask.id, activeTask.title, taskCode)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentModuleForDashboard = activeModule
        ?: curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == currentLessonId } }
        ?: curriculumLevels.first()
    val completedModulesCount = curriculumLevels.count { lvl ->
        lvl.lessons.isNotEmpty() && lvl.lessons.all { it.id in completedLessonIds }
    }

    val dashboardState = HomeDashboardState(
        activeModelName = activeModelName,
        inferenceBackend = if (deviceProfile?.isVulkanSupported == true) "CPU / NEON" else "CPU / NEON",
        engineState = engineState,
        lastMetrics = lastMetrics,
        deviceProfile = deviceProfile,
        currentLearningLevel = currentModuleForDashboard.level,
        currentLearningPath = currentModuleForDashboard.title,
        modulesCompleted = completedModulesCount,
        totalModules = curriculumLevels.size,
        lessonsCompleted = completedLessonIds.size,
        totalLessons = OfflineCurriculum.allLessons.size,
        tasksCompleted = tasksCompletedCount,
        totalTasks = allTasks.size,
        totalXp = totalXp,
        streakDays = streakDays,
        activeProjectName = projects.firstOrNull()?.metadata?.name,
        activeProjectFile = ideState.activeFile?.name ?: "main.py",
        activeProjectFileCount = projects.firstOrNull()?.fileCount ?: 1,
        activeProjectLastOpened = if (projects.isNotEmpty()) "Today" else "Never",
        pythonRuntimeStatus = if (ideState.isRunning) "RUNNING" else "READY",
        lastPythonExecution = if (ideState.exitCode != null) "EXIT CODE: ${ideState.exitCode}" else "No runs yet",
        currentTaskTitle = activeTask.title,
        currentTaskDifficulty = activeTask.difficulty.uppercase(),
        currentTaskCompleted = taskResult?.isPassed == true,
        lastAiTopic = tutorState.messages.lastOrNull()?.content?.take(28) ?: "No conversations yet",
        recentTpsHistory = lastMetrics?.let { listOf((it.tokensPerSecond * 0.8).toFloat(), it.tokensPerSecond.toFloat()) } ?: emptyList(),
        recentActivityPoints = if (totalXp > 0 || completedLessonIds.isNotEmpty() || tasksCompletedCount > 0) {
            listOf(0.2f, 0.5f, 0.8f, 1.0f)
        } else {
            emptyList()
        }
    )

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(Screen.Home.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PyBackground)
            .imePadding()
    ) {
        val useRail = maxWidth >= 600.dp
        val isImeVisible = WindowInsets.isImeVisible

        Scaffold(
            containerColor = PyBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isImeVisible) {
                    NavigationBar(
                        containerColor = PyBackgroundSecondary,
                        contentColor = PyTextPrimary,
                        tonalElevation = 0.dp,
                        modifier = Modifier.border(1.dp, PySurfaceBorderSubtle)
                    ) {
                        BottomNavItems.forEach { screen ->
                            val selected = currentRoute == screen.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(screen.route) },
                                icon = { Icon(screen.icon, contentDescription = screen.title, modifier = Modifier.size(20.dp)) },
                                label = {
                                    Text(
                                        text = screen.title,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        letterSpacing = 0.6.sp
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PySignalOrange,
                                    selectedTextColor = PySignalOrange,
                                    indicatorColor = PyCardElevated,
                                    unselectedIconColor = PyTextSecondary,
                                    unselectedTextColor = PyTextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = PyBackgroundSecondary,
                        contentColor = PyTextPrimary,
                        modifier = Modifier.border(1.dp, PySurfaceBorderSubtle)
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        BottomNavItems.forEach { screen ->
                            val selected = currentRoute == screen.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(screen.route) },
                                icon = { Icon(screen.icon, contentDescription = screen.title, modifier = Modifier.size(20.dp)) },
                                label = {
                                    Text(
                                        text = screen.title,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PySignalOrange,
                                    selectedTextColor = PySignalOrange,
                                    indicatorColor = PyCardElevated,
                                    unselectedIconColor = PyTextSecondary,
                                    unselectedTextColor = PyTextSecondary
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Screen.Home.route,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(PyBackground)
                ) {
                    composable(Screen.Home.route) {
                        HomeDashboardScreen(
                            state = dashboardState,
                            onNavigate = navigateTo,
                            onToggleModelLoad = {
                                scope.launch {
                                    if (engineState == EngineState.Ready) {
                                        inferenceEngine.unloadModel()
                                        activeModelId = null
                                        activeModelName = null
                                        prefsStore.setSelectedModel(null, null)
                                    }
                                }
                            },
                            onRunQuickPython = {
                                ideViewModel.runCode(storageManager.projectsDir)
                                navigateTo(Screen.IDE.route)
                            }
                        )
                    }
                    composable(Screen.Learn.route) {
                        val recommended = remember(completedLessonIds) {
                            TaskProgressionManager.getRecommendedLesson(curriculumLevels, completedLessonIds)
                        }
                        CurriculumScreen(
                            levels = curriculumLevels,
                            completedLessonIds = completedLessonIds,
                            completedTaskIds = completedTaskIds,
                            currentLessonId = currentLessonId,
                            totalXp = totalXp,
                            streakDays = streakDays,
                            recommendedLesson = recommended,
                            onOpenLesson = { lesson ->
                                currentLessonId = lesson.id
                                activeLesson = lesson
                                activeModule = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == lesson.id } }
                                scope.launch(Dispatchers.IO) { prefsStore.setCurrentLessonId(lesson.id) }
                            },
                            onCompleteLesson = { lesson, nextLesson ->
                                val updatedCompleted = completedLessonIds + lesson.id
                                completedLessonIds = updatedCompleted
                                if (nextLesson != null) {
                                    currentLessonId = nextLesson.id
                                    activeLesson = nextLesson
                                    activeModule = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == nextLesson.id } }
                                }
                                scope.launch {
                                    val updatedStats = withContext(Dispatchers.IO) {
                                        prefsStore.markLessonCompleted(lesson.id, nextLesson?.id)
                                        progressRepo.recordLessonCompleted(updatedCompleted.size)
                                    }
                                    streakDays = updatedStats.currentStreak.coerceAtLeast(1)
                                }
                            },
                            onTryCodeInIde = { lesson, level ->
                                currentLessonId = lesson.id
                                activeLesson = lesson
                                activeModule = level
                                returnToLearnOnBack = true
                                scope.launch(Dispatchers.IO) { prefsStore.setCurrentLessonId(lesson.id) }
                                if (lesson.codeExample.isNotBlank()) {
                                    ideViewModel.updateCode("# Lesson: ${lesson.title}\n${lesson.codeExample}\n")
                                }
                                navigateTo(Screen.IDE.route)
                            },
                            onTryTask = { targetTask ->
                                val unlocked = TaskProgressionManager.isTaskUnlocked(targetTask.id, allTasks, completedTaskIds)
                                val target = if (unlocked) targetTask else allTasks.firstOrNull {
                                    TaskProgressionManager.isTaskUnlocked(it.id, allTasks, completedTaskIds) && it.id !in completedTaskIds
                                } ?: allTasks.first()
                                switchToTask(target)
                                navigateTo(Screen.Tasks.route)
                            }
                        )
                    }
                    composable(Screen.Tasks.route) {
                        val progressionItems = remember(allTasks, completedTaskIds) {
                            TaskProgressionManager.buildProgressionList(allTasks, completedTaskIds)
                        }
                        val nextUnlocked = remember(activeTask, completedTaskIds) {
                            if (activeTask.id in completedTaskIds) {
                                TaskProgressionManager.getNextTask(activeTask.id, allTasks)
                            } else null
                        }
                        TaskWorkspaceScreen(
                            task = activeTask,
                            userCode = taskCode,
                            onCodeChange = { taskCode = it },
                            onRunTests = {
                                scope.launch {
                                    isRunningTask = true
                                    val workspace = File(storageManager.projectsDir, "task_sandbox")
                                    val result = taskRunner.evaluateTask(activeTask, taskCode, workspace)
                                    taskResult = result
                                    if (result.isPassed) {
                                        completedTaskIds = completedTaskIds + activeTask.id
                                    }
                                    val updatedStats = withContext(Dispatchers.IO) {
                                        progressRepo.recordTaskEvaluation(
                                            taskId = activeTask.id,
                                            taskTitle = activeTask.title,
                                            userCode = taskCode,
                                            passed = result.isPassed,
                                            expectedOutput = result.expectedOutput,
                                            actualOutput = result.actualOutput,
                                            feedbackMessage = result.feedbackMessage,
                                            taskXp = activeTask.xp
                                        )
                                    }
                                    totalXp = updatedStats.totalXp
                                    tasksCompletedCount = updatedStats.completedTasksCount
                                    streakDays = updatedStats.currentStreak.coerceAtLeast(1)
                                    isRunningTask = false
                                }
                            },
                            isRunningTests = isRunningTask,
                            evaluationResult = taskResult,
                            progressionItems = progressionItems,
                            nextUnlockedTask = nextUnlocked,
                            onSelectTask = { target -> switchToTask(target) },
                            onNextTask = {
                                if (nextUnlocked != null) switchToTask(nextUnlocked)
                            },
                            tutorState = taskTutorState,
                            onRequestHint = {
                                taskTutorViewModel.askAiTutor(
                                    task = activeTask,
                                    userCode = taskCode,
                                    evaluationResult = taskResult
                                )
                            },
                            onAskAnotherQuestion = { question ->
                                taskTutorViewModel.askAiTutor(
                                    task = activeTask,
                                    userCode = taskCode,
                                    evaluationResult = taskResult,
                                    followUpQuestion = question
                                )
                            },
                            onToggleTutorCollapse = { taskTutorViewModel.toggleCollapse() },
                            onCloseTutor = { taskTutorViewModel.closeCard() },
                            onToggleTaskCollapse = { taskTutorViewModel.toggleTaskCardCollapse() },
                            onHideTask = { taskTutorViewModel.hideTaskCard() },
                            onShowTask = { taskTutorViewModel.showTaskCard() },
                            onShowHint = {
                                taskTutorViewModel.showHint()
                                scope.launch(Dispatchers.IO) {
                                    progressRepo.recordHintRevealed(activeTask.id, activeTask.title)
                                }
                            },
                            onToggleHintCollapse = { taskTutorViewModel.toggleHintCollapse() },
                            onHideHint = { taskTutorViewModel.hideHint() },
                            onEditorFocused = { taskTutorViewModel.enterEditorFocusMode() },
                            onOpenModels = { navigateTo(Screen.Models.route) }
                        )
                    }
                    composable(Screen.IDE.route) {
                        BackHandler(enabled = returnToLearnOnBack) {
                            returnToLearnOnBack = false
                            navigateTo(Screen.Learn.route)
                        }
                        MobileIdeScreen(
                            state = ideState,
                            tutorState = tutorState,
                            isModelReady = engineState == EngineState.Ready,
                            onTextFieldValueChange = { ideViewModel.onTextFieldValueChange(it) },
                            onInsertShortcut = { ideViewModel.insertShortcut(it) },
                            onToggleAutoPair = { ideViewModel.toggleAutoPair() },
                            onUndo = { ideViewModel.undo() },
                            onRedo = { ideViewModel.redo() },
                            onSearchQueryChange = { ideViewModel.updateSearchQuery(it) },
                            onReplaceQueryChange = { ideViewModel.updateReplaceQuery(it) },
                            onReplaceNext = { ideViewModel.replaceNext() },
                            onRunCode = { ideViewModel.runCode(storageManager.projectsDir) },
                            onStopCode = { ideViewModel.stopCode() },
                            onApplyAiDiff = { ideViewModel.applyAiDiff() },
                            onRejectAiDiff = { ideViewModel.rejectAiDiff() },
                            onProposeAiDiff = { orig, prop, exp -> ideViewModel.proposeAiDiff(orig, prop, exp) },
                            onAskAiMentor = { mode, prompt ->
                                tutorOrchestrator.setMode(mode)
                                tutorOrchestrator.sendMessage(
                                    userText = prompt,
                                    contextCode = ideState.activeFile?.content ?: "",
                                    fileName = ideState.activeFile?.name ?: "main.py",
                                    cursorLine = ideState.cursorLineNumber,
                                    selectedCode = ideState.selectedText,
                                    errorOutput = if (ideState.exitCode != null && ideState.exitCode != 0) ideState.terminalOutput else ""
                                )
                            },
                            onRunAiAction = { action, prompt ->
                                val hasErrorOutput = ideState.exitCode != null && ideState.exitCode != 0
                                val lesson = activeLesson
                                val mod = activeModule
                                val ctx = AiTutorContext(
                                    lessonId = lesson?.id,
                                    lessonTitle = lesson?.title,
                                    moduleTitle = mod?.title,
                                    lessonDescription = mod?.description,
                                    theoryContent = lesson?.content,
                                    lessonExample = lesson?.codeExample,
                                    expectedOutput = lesson?.expectedOutput,
                                    currentExercise = lesson?.practicePrompt?.takeIf { it.isNotBlank() } ?: activeTask.instructions,
                                    selectedCode = ideState.selectedText.takeIf { it.isNotBlank() },
                                    fullCode = ideState.activeFile?.content ?: "",
                                    fileName = ideState.activeFile?.name ?: "main.py",
                                    cursorLine = ideState.cursorLineNumber,
                                    language = "Python",
                                    terminalOutput = ideState.terminalOutput.takeIf { it.isNotBlank() },
                                    compilerErrors = if (hasErrorOutput) ideState.terminalOutput else null,
                                    currentAction = action,
                                    completedLessons = completedLessonIds.toList(),
                                    userLevel = mod?.difficultyTier
                                )
                                tutorOrchestrator.runIdeAction(action, prompt, ctx)
                            },
                            onStopAiGeneration = { tutorOrchestrator.stopGeneration() },
                            onExitQuiz = { tutorOrchestrator.exitQuiz() },
                            onOpenFiles = { navigateTo(Screen.Projects.route) }
                        )
                    }
                    composable(Screen.AI.route) {
                        TutorChatScreen(
                            state = tutorState,
                            activeModelName = activeModelName,
                            isModelReady = engineState == EngineState.Ready,
                            onSendMessage = { msg ->
                                tutorOrchestrator.sendMessage(
                                    userText = msg,
                                    contextCode = ideState.activeFile?.content ?: "",
                                    fileName = ideState.activeFile?.name ?: "main.py",
                                    cursorLine = ideState.cursorLineNumber,
                                    selectedCode = ideState.selectedText,
                                    errorOutput = if (ideState.exitCode != null && ideState.exitCode != 0) ideState.terminalOutput else ""
                                )
                            },
                            onModeChange = { tutorOrchestrator.setMode(it) },
                            onDraftChange = { tutorOrchestrator.updateDraftInput(it) },
                            onStopGeneration = { tutorOrchestrator.stopGeneration() },
                            onClearChat = { tutorOrchestrator.clearChat() },
                            onNextHint = { tutorOrchestrator.incrementHintLevel() },
                            onInsertCodeToIde = { code ->
                                ideViewModel.insertShortcut(code)
                                navigateTo(Screen.IDE.route)
                            }
                        )
                    }
                    composable(Screen.Models.route) {
                        val profile = deviceProfile
                        val recs = remember(profile) {
                            if (profile != null) RecommendationEngine.rankRecommendations(profile, catalogModels)
                            else emptyList()
                        }
                        ModelCatalogScreen(
                            recommendations = recs,
                            downloadProgressMap = downloadProgressMap,
                            installedModelIds = installedModelIds,
                            activeModelId = activeModelId,
                            onDownloadClick = { model ->
                                downloadManager.startDownload(model, scope)
                            },
                            onPauseClick = { modelId ->
                                downloadManager.pauseDownload(modelId)
                            },
                            onLoadClick = { model ->
                                scope.launch {
                                    inferenceEngine.initialize()
                                    val res = inferenceEngine.loadModel(
                                        storageManager.getModelFile("${model.id}.gguf").absolutePath,
                                        model.default_context_length
                                    )
                                    if (res.isSuccess) {
                                        activeModelId = model.id
                                        activeModelName = model.name
                                        val modelFile = storageManager.getModelFile("${model.id}.gguf")
                                        database.modelDao().insertOrUpdate(
                                            LocalModelEntity(
                                                id = model.id,
                                                name = model.name,
                                                fileName = "${model.id}.gguf",
                                                filePath = modelFile.absolutePath,
                                                totalSizeBytes = modelFile.length(),
                                                downloadedBytes = modelFile.length(),
                                                sha256 = "",
                                                status = LocalModelStatus.INSTALLED,
                                                isActive = true,
                                                downloadUrl = model.download_url,
                                                installedAt = System.currentTimeMillis()
                                            )
                                        )
                                        prefsStore.setSelectedModel(model.id, model.name)
                                    }
                                }
                            }
                        )
                    }
                    composable(Screen.DeviceProfile.route) {
                        val profile = deviceProfile
                        if (profile != null) {
                            DeviceProfileScreen(profile = profile)
                        }
                    }
                    composable(Screen.Projects.route) {
                        ProjectListScreen(
                            projects = projects,
                            onSelectProject = { navigateTo(Screen.IDE.route) },
                            onCreateProject = { name, tmpl ->
                                scope.launch {
                                    projectManager.createProject(name, tmpl)
                                    projects = projectManager.listProjects()
                                }
                            },
                            onDeleteProject = { id ->
                                scope.launch {
                                    projectManager.deleteProject(id)
                                    projects = projectManager.listProjects()
                                }
                            }
                        )
                    }
                    composable(Screen.Benchmark.route) {
                        BenchmarkScreen(
                            activeModelName = activeModelName ?: "NONE LOADED",
                            onRunBenchmark = { mode ->
                                scope.launch {
                                    isBenchmarkRunning = true
                                    lastBenchmark = benchmarkEngine.runBenchmark(mode, activeModelName ?: "local.gguf")
                                    isBenchmarkRunning = false
                                }
                            },
                            isRunning = isBenchmarkRunning,
                            lastResult = lastBenchmark
                        )
                    }
                }
            }
        }
    }
}

private fun defaultOfflineCurriculum(): List<CurriculumLevel> = listOf(
    CurriculumLevel(
        level = 1,
        title = "Introduction to Python",
        topic = "basics",
        description = "Learn print(), comments, and running your first Python script.",
        lessons = listOf(
            Lesson(
                id = "lesson-1-1",
                title = "Hello, Python!",
                content = "Display output using print(). Comments start with # and are ignored by Python.",
                codeExample = "print('Hello, PyMentor!')\n# Local execution"
            )
        ),
        tasks = listOf(
            TaskChallenge(
                id = "TASK 001",
                title = "Your First Output",
                topic = "basics",
                difficulty = "Easy",
                instructions = "Write a Python program that prints exactly `Hello, PyMentor!`.",
                starterCode = "# Print Hello, PyMentor! below\n",
                expectedOutput = "Hello, PyMentor!",
                hints = listOf("Use print('Hello, PyMentor!')"),
                xp = 10
            )
        )
    ),
    CurriculumLevel(
        level = 2,
        title = "Variables & Types",
        topic = "variables",
        description = "Store numbers, strings, and booleans in variables."
    ),
    CurriculumLevel(
        level = 3,
        title = "Operators & Expressions",
        topic = "operators",
        description = "Arithmetic, comparison, and logical operators."
    ),
    CurriculumLevel(
        level = 4,
        title = "Conditional Statements",
        topic = "conditions",
        description = "Control program flow using if, elif, and else."
    ),
    CurriculumLevel(
        level = 5,
        title = "Loops & Iteration",
        topic = "loops",
        description = "Repeat operations with for loops, while loops, and range()."
    )
)

private fun sampleCatalogModels(): List<ModelInfo> = listOf(
    ModelInfo(
        id = "smollm2-135m-instruct-q4",
        name = "SmolLM2 135M Instruct",
        family = "smollm2",
        publisher = "HuggingFaceTB",
        description = "Compact 105 MB local model ideal for quick offline testing and low-RAM devices.",
        parameters = "135M",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 105_000_000L,
        estimated_ram_bytes = 280_000_000L,
        minimum_ram_bytes = 1_500_000_000L,
        recommended_ram_bytes = 2_000_000_000L,
        default_context_length = 2048,
        max_context_length = 8192,
        coding_capability_score = 7,
        speed_expectation = "40-65 tps",
        supported_backends = listOf("cpu_neon"),
        capabilities = listOf("python", "quick_chat"),
        license = "Apache-2.0",
        download_url = "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf",
        sha256 = ""
    ),
    ModelInfo(
        id = "qwen3-0.6b-reasoning-q4",
        name = "Qwen3 0.6B (Reasoning)",
        family = "qwen3",
        publisher = "Alibaba Cloud / Qwen",
        description = "Compact mobile reasoning model with step-by-step <think> traces for Python logic & debugging.",
        parameters = "0.6B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 415_000_000L,
        estimated_ram_bytes = 720_000_000L,
        minimum_ram_bytes = 2_500_000_000L,
        recommended_ram_bytes = 3_500_000_000L,
        default_context_length = 4096,
        max_context_length = 16384,
        coding_capability_score = 8,
        speed_expectation = "22-38 tps",
        supported_backends = listOf("cpu_neon", "vulkan"),
        capabilities = listOf("reasoning", "chain_of_thought", "python"),
        license = "Apache-2.0",
        download_url = "https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf",
        sha256 = ""
    ),
    ModelInfo(
        id = "deepseek-r1-distill-1.5b-q4",
        name = "DeepSeek R1 Distill 1.5B",
        family = "deepseek-r1",
        publisher = "DeepSeek",
        description = "Chain-of-thought reasoning model specialized in decomposing algorithmic challenges and complex bugs.",
        parameters = "1.5B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 1_120_000_000L,
        estimated_ram_bytes = 1_800_000_000L,
        minimum_ram_bytes = 4_500_000_000L,
        recommended_ram_bytes = 6_000_000_000L,
        default_context_length = 4096,
        max_context_length = 8192,
        coding_capability_score = 9,
        speed_expectation = "10-18 tps",
        supported_backends = listOf("cpu_neon"),
        capabilities = listOf("reasoning", "chain_of_thought", "debugging"),
        license = "MIT",
        download_url = "https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
        sha256 = ""
    ),
    ModelInfo(
        id = "qwen2.5-coder-0.5b-q4",
        name = "Qwen 2.5 Coder 0.5B",
        family = "qwen2.5-coder",
        publisher = "Qwen",
        description = "Ultra-lightweight Python coding model for fast local responses.",
        parameters = "0.5B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 395_000_000L,
        estimated_ram_bytes = 700_000_000L,
        minimum_ram_bytes = 2_500_000_000L,
        recommended_ram_bytes = 3_500_000_000L,
        default_context_length = 2048,
        max_context_length = 8192,
        coding_capability_score = 7,
        speed_expectation = "25-45 tps",
        supported_backends = listOf("cpu_neon", "vulkan"),
        capabilities = listOf("python", "syntax_help"),
        license = "Apache-2.0",
        download_url = "https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
        sha256 = ""
    ),
    ModelInfo(
        id = "qwen2.5-coder-1.5b-q4",
        name = "Qwen 2.5 Coder 1.5B",
        family = "qwen2.5-coder",
        publisher = "Qwen",
        description = "Balanced mobile Python tutor for debugging, explanations, and code generation.",
        parameters = "1.5B",
        quantization = "Q4_K_M",
        format = "GGUF",
        size_bytes = 986_000_000L,
        estimated_ram_bytes = 1_600_000_000L,
        minimum_ram_bytes = 4_500_000_000L,
        recommended_ram_bytes = 6_000_000_000L,
        default_context_length = 4096,
        max_context_length = 16384,
        coding_capability_score = 9,
        speed_expectation = "14-24 tps",
        supported_backends = listOf("cpu_neon", "vulkan"),
        capabilities = listOf("python", "debugging", "unit_tests"),
        license = "Apache-2.0",
        download_url = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
        sha256 = ""
    )
)
