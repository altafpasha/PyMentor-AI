package com.pymentor.ai

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import com.pymentor.ai.cert.CertificatePdfGenerator
import com.pymentor.ai.core.common.NetworkConnectivityMonitor
import com.pymentor.ai.core.database.CertificateRepository
import com.pymentor.ai.core.database.LocalCertificateRepository
import com.pymentor.ai.core.database.ChatMessageEntity
import com.pymentor.ai.core.database.ConversationEntity
import com.pymentor.ai.core.database.DailyActivityEntity
import com.pymentor.ai.core.database.DailyMissionEntity
import com.pymentor.ai.core.database.LocalModelEntity
import com.pymentor.ai.core.database.LocalModelStatus
import com.pymentor.ai.core.database.MissionAndLearningRepository
import com.pymentor.ai.core.database.MissionTypes
import com.pymentor.ai.core.database.ProgressRepository
import com.pymentor.ai.core.database.PyMentorDatabase
import com.pymentor.ai.core.database.TerminalHistoryEntity
import com.pymentor.ai.core.database.TopicMasteryEntity
import com.pymentor.ai.core.device.DefaultDeviceProfileService
import com.pymentor.ai.core.model.*
import com.pymentor.ai.core.storage.StorageManager
import com.pymentor.ai.core.storage.UserPreferencesSnapshot
import com.pymentor.ai.core.storage.UserPreferencesStore
import com.pymentor.ai.feature.ide.IdeViewModel
import com.pymentor.ai.feature.ide.OpenFile
import com.pymentor.ai.feature.projects.ProjectItem
import com.pymentor.ai.feature.projects.ProjectManager
import com.pymentor.ai.feature.tasks.LearningProgressCoordinator
import com.pymentor.ai.feature.tasks.LearningProgressPersistence
import com.pymentor.ai.feature.tasks.LessonCompletionResult
import com.pymentor.ai.feature.tasks.RecommendationTarget
import com.pymentor.ai.feature.tasks.SmartRecommendationEngine
import com.pymentor.ai.feature.tasks.TaskProgressionManager
import com.pymentor.ai.feature.tasks.TaskTestRunner
import com.pymentor.ai.feature.tasks.TaskTutorViewModel
import com.pymentor.ai.feature.tasks.TopicWeakness
import com.pymentor.ai.feature.tutor.ChatMessage
import com.pymentor.ai.feature.tutor.TutorOrchestrator
import com.pymentor.ai.modelmanager.DefaultModelDownloadManager
import com.pymentor.ai.modelmanager.DownloadProgress
import com.pymentor.ai.modelmanager.DownloadStatus
import com.pymentor.ai.modelmanager.RecommendationEngine
import com.pymentor.ai.notifications.LearningReminderScheduler
import com.pymentor.ai.prompts.AiAction
import com.pymentor.ai.prompts.AiTutorContext
import com.pymentor.ai.prompts.TutorMode
import com.pymentor.ai.python.AndroidPythonExecutor
import com.pymentor.ai.runtime.DefaultAiInferenceEngine
import com.pymentor.ai.runtime.EngineState
import com.pymentor.ai.ui.navigation.BottomNavItems
import com.pymentor.ai.ui.navigation.Screen
import com.pymentor.ai.ui.screens.benchmark.BenchmarkScreen
import com.pymentor.ai.ui.screens.certificates.CertificatePreviewScreen
import com.pymentor.ai.ui.screens.certificates.CertificateUnlockDialog
import com.pymentor.ai.ui.screens.certificates.LevelAssessmentDialog
import com.pymentor.ai.ui.screens.certificates.MyCertificatesScreen
import com.pymentor.ai.ui.screens.device.DeviceProfileScreen
import com.pymentor.ai.ui.screens.home.HomeDashboardScreen
import com.pymentor.ai.ui.screens.home.HomeDashboardState
import com.pymentor.ai.ui.screens.ide.MobileIdeScreen
import com.pymentor.ai.ui.screens.learn.CurriculumScreen
import com.pymentor.ai.ui.screens.models.ModelCatalogScreen
import com.pymentor.ai.ui.screens.models.VoiceModelsScreen
import com.pymentor.ai.ui.screens.onboarding.OnboardingFlowScreen
import com.pymentor.ai.ui.screens.projects.ProjectListScreen
import com.pymentor.ai.ui.screens.settings.SettingsScreen
import com.pymentor.ai.ui.screens.tasks.TaskWorkspaceScreen
import com.pymentor.ai.ui.screens.tutor.TutorChatScreen
import com.pymentor.ai.ui.screens.voice.VoiceAssistantScreen
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.VoiceAssistantManager
import com.pymentor.ai.voice.api.SpokenLengthMode
import com.pymentor.ai.voice.api.VoiceConfig
import com.pymentor.ai.voice.engines.SherpaSttEngine
import com.pymentor.ai.voice.engines.SherpaTtsEngine
import com.pymentor.ai.voice.engines.SileroVadEngine
import com.pymentor.ai.voice.models.VoiceModelCatalog
import com.pymentor.ai.voice.models.VoiceModelDownloadManager
import com.pymentor.ai.voice.pipeline.LocalVoiceCommand
import com.pymentor.ai.voice.pipeline.VoiceSessionManager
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
            val context = LocalContext.current
            val prefsStore = remember { UserPreferencesStore(context) }
            val prefs by prefsStore.preferencesFlow.collectAsState(initial = UserPreferencesSnapshot())
            PyMentorTheme(
                themeMode = prefs.themeMode,
                accentColorKey = prefs.accentColorKey,
                textScale = prefs.textScale
            ) {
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
    val missionRepo = remember { MissionAndLearningRepository(database) }
    val prefsStore = remember { UserPreferencesStore(context) }
    val prefs by prefsStore.preferencesFlow.collectAsState(initial = UserPreferencesSnapshot())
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

    // Persistent curriculum & task state (backed by single LearningProgressCoordinator)
    val curriculumLevels = remember { OfflineCurriculum.levels }
    val allTasks = remember { OfflineCurriculum.allTasks }
    val progressCoordinator = remember {
        LearningProgressCoordinator(
            levels = curriculumLevels,
            allTasks = allTasks,
            persistence = object : LearningProgressPersistence {
                override suspend fun saveCurrentLesson(lessonId: String, stepIndex: Int) {
                    prefsStore.setCurrentLessonStep(lessonId, stepIndex)
                }

                override suspend fun saveLessonCompleted(lessonId: String, nextLessonId: String?) {
                    prefsStore.markLessonCompleted(lessonId, nextLessonId)
                }

                override suspend fun saveActiveTask(taskId: String) {
                    prefsStore.setActiveTaskId(taskId)
                }
            }
        )
    }
    val progressState by progressCoordinator.state.collectAsState()
    val completedLessonIds = progressState.completedLessonIds
    val completedTaskIds = progressState.completedTaskIds
    val currentLessonId = progressState.currentLessonId
    val currentLessonStep = progressState.currentLessonStep

    var activeTask by remember { mutableStateOf(allTasks.first()) }
    var requestedLessonId by remember { mutableStateOf<String?>(null) }
    var requestedStepIndex by remember { mutableIntStateOf(0) }
    var activeLesson by remember { mutableStateOf<Lesson?>(null) }
    var activeModule by remember { mutableStateOf<CurriculumLevel?>(null) }
    var learnSelectedLevelId by remember { mutableStateOf<Int?>(null) }
    var learnSelectedLessonId by remember { mutableStateOf<String?>(null) }
    var streakDays by remember { mutableIntStateOf(1) }
    var taskCode by remember { mutableStateOf(activeTask.starterCode) }
    var taskResult by remember { mutableStateOf<TaskEvaluationResult?>(null) }
    var isRunningTask by remember { mutableStateOf(false) }
    var totalXp by remember { mutableIntStateOf(0) }
    var tasksCompletedCount by remember { mutableIntStateOf(0) }
    var dailyMissions by remember { mutableStateOf<List<DailyMissionEntity>>(emptyList()) }
    var todayActivity by remember { mutableStateOf(DailyActivityEntity(dateKey = missionRepo.currentDateKey())) }
    var topicMasteryList by remember { mutableStateOf<List<TopicMasteryEntity>>(emptyList()) }
    var activeTaskHasAttempts by remember { mutableStateOf(false) }
    var proactiveMessage by remember { mutableStateOf<String?>(null) }
    var isStateRestored by remember { mutableStateOf(false) }

    val certRepo: CertificateRepository = remember { LocalCertificateRepository(database) }
    val pdfGenerator = remember { CertificatePdfGenerator(context) }
    val earnedCertificates by certRepo.observeCertificates().collectAsState(initial = emptyList())
    val assessmentScores by certRepo.observeAssessmentScores().collectAsState(initial = emptyMap())
    var previewCertificate by remember { mutableStateOf<Certificate?>(null) }
    var newlyUnlockedCertificate by remember { mutableStateOf<Certificate?>(null) }
    var activeAssessmentLevel by remember { mutableStateOf<CertificationLevel?>(null) }
    var showEmptyNameCertDialog by remember { mutableStateOf(false) }
    var pendingDownloadCert by remember { mutableStateOf<Certificate?>(null) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val cert = pendingDownloadCert ?: return@rememberLauncherForActivityResult
        pendingDownloadCert = null
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val pdfFile = pdfGenerator.generatePdf(cert).getOrNull() ?: return@launch
                certRepo.updatePdfPath(cert.id, pdfFile.absolutePath)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    pdfFile.inputStream().use { it.copyTo(out) }
                }
            }
        }
    }

    val downloadCertificatePdf: (Certificate) -> Unit = { cert ->
        pendingDownloadCert = cert
        createPdfLauncher.launch(CertificateIdGenerator.buildPdfFileName(cert.level, cert.studentName))
    }

    val shareCertificatePdf: (Certificate) -> Unit = { cert ->
        scope.launch {
            val pdfFile = pdfGenerator.generatePdf(cert).getOrNull()
            if (pdfFile != null) {
                certRepo.updatePdfPath(cert.id, pdfFile.absolutePath)
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "CodeSec ${cert.level.title} Certificate")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "I earned the CodeSec ${cert.level.title} certificate on PyMentor AI! ID: ${cert.certificateCode}"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Certificate"))
            }
        }
    }

    val printCertificate: (Certificate) -> Unit = { cert ->
        scope.launch {
            val pdfFile = pdfGenerator.generatePdf(cert).getOrNull() ?: return@launch
            val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
            val adapter = object : android.print.PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: android.print.PrintAttributes?,
                    newAttributes: android.print.PrintAttributes?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = android.print.PrintDocumentInfo.Builder(pdfFile.name)
                        .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out android.print.PageRange>?,
                    destination: android.os.ParcelFileDescriptor?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    try {
                        pdfFile.inputStream().use { input ->
                            java.io.FileOutputStream(destination?.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            }
            printManager.print("CodeSec_${cert.level.codePrefix}", adapter, null)
        }
    }

    val buildJarvisContext: (AiAction) -> AiTutorContext = { action ->
        val lesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
        val mod = activeModule ?: curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == currentLessonId } }
        val liveCode = ideViewModel.getCurrentEditorCode()
        val liveSelected = ideViewModel.getCurrentSelectedCode().takeIf { it.isNotBlank() }
        val liveFileName = ideViewModel.getCurrentFileName()
        val liveCursorLine = ideViewModel.getCurrentCursorLine()
        val liveTerminal = ideViewModel.getCurrentTerminalOutput()
        val liveExitCode = ideViewModel.getCurrentExitCode()
        val hasErrorOutput = liveExitCode != null && liveExitCode != 0
        AiTutorContext(
            lessonId = lesson?.id,
            lessonTitle = lesson?.title,
            moduleTitle = mod?.title,
            lessonDescription = mod?.description,
            theoryContent = lesson?.content,
            lessonExample = lesson?.codeExample,
            expectedOutput = lesson?.expectedOutput,
            currentExercise = lesson?.practicePrompt?.takeIf { it.isNotBlank() } ?: activeTask.instructions,
            selectedCode = liveSelected,
            fullCode = liveCode,
            fileName = liveFileName,
            cursorLine = liveCursorLine,
            language = "Python",
            terminalOutput = liveTerminal.takeIf { it.isNotBlank() },
            compilerErrors = if (hasErrorOutput) liveTerminal else null,
            currentAction = action,
            completedLessons = completedLessonIds.toList(),
            userLevel = prefs.skillLevel,
            userName = prefs.userName.takeIf { it.isNotBlank() },
            currentTaskTitle = activeTask.title,
            currentTaskRequirements = activeTask.instructions,
            weakTopics = topicMasteryList.filter { it.failures >= 2 }.map { it.topic },
            progressSummary = "${completedLessonIds.size}/${OfflineCurriculum.allLessons.size} lessons, ${completedTaskIds.size}/${allTasks.size} tasks, ${streakDays}d streak, $totalXp XP",
            explanationDepth = prefs.explanationDepth,
            responseLength = prefs.responseLength,
            aiPersonalization = prefs.aiPersonalization
        )
    }

    val voiceManager = remember {
        VoiceAssistantManager(
            context = context,
            onFinalTranscript = { spoken ->
                tutorOrchestrator.sendContextualMessage(spoken, buildJarvisContext(AiAction.CHAT))
                scope.launch(Dispatchers.IO) {
                    val (updatedMissions, updatedAct) = missionRepo.onAiQuery()
                    withContext(Dispatchers.Main) {
                        dailyMissions = updatedMissions
                        todayActivity = updatedAct
                    }
                }
            }
        )
    }
    val voiceState by voiceManager.state.collectAsState()

    val voiceDownloadManager = remember { VoiceModelDownloadManager(context, storageManager) }
    val networkMonitor = remember { NetworkConnectivityMonitor(context) }
    val isOffline by networkMonitor.isOnline.collectAsState(initial = true)

    lateinit var voiceSessionManagerRef: VoiceSessionManager
    val voiceSessionManager = remember {
        VoiceSessionManager(
            context = context,
            scope = scope,
            vadEngine = SileroVadEngine(context),
            sttEngine = SherpaSttEngine(),
            ttsEngine = SherpaTtsEngine(),
            downloadManager = voiceDownloadManager,
            onLocalCommand = { cmd ->
                when (cmd) {
                    LocalVoiceCommand.OPEN_LEARN -> {
                        navController.navigate(Screen.Learn.route) { launchSingleTop = true }
                        true
                    }
                    LocalVoiceCommand.OPEN_CODE -> {
                        navController.navigate(Screen.IDE.route) { launchSingleTop = true }
                        true
                    }
                    LocalVoiceCommand.OPEN_TASKS -> {
                        navController.navigate(Screen.Tasks.route) { launchSingleTop = true }
                        true
                    }
                    LocalVoiceCommand.OPEN_HOME -> {
                        navController.navigate(Screen.Home.route) { launchSingleTop = true }
                        true
                    }
                    LocalVoiceCommand.GO_BACK -> {
                        navController.popBackStack()
                        true
                    }
                    LocalVoiceCommand.NEXT_LESSON -> {
                        val allLessons = OfflineCurriculum.allLessons
                        val idx = allLessons.indexOfFirst { it.id == currentLessonId }
                        if (idx in 0 until allLessons.lastIndex) {
                            val next = allLessons[idx + 1]
                            requestedLessonId = next.id
                            requestedStepIndex = 0
                            navController.navigate(Screen.Learn.route) { launchSingleTop = true }
                        }
                        true
                    }
                    LocalVoiceCommand.EXPLAIN_LESSON -> {
                        val ctx = buildJarvisContext(AiAction.TEACH).copy(
                            isVoiceSession = true,
                            maxSpokenSentences = when (prefs.spokenAnswerLength) {
                                "Brief" -> 2
                                "Detailed" -> 7
                                else -> 4
                            }
                        )
                        tutorOrchestrator.runIdeAction(AiAction.TEACH, "Explain this lesson.", ctx)
                        false
                    }
                    else -> false
                }
            },
            onSubmitTranscript = { spoken ->
                val maxSentences = when (prefs.spokenAnswerLength) {
                    "Brief" -> 2
                    "Detailed" -> 7
                    else -> 4
                }
                val ctx = buildJarvisContext(AiAction.CHAT).copy(
                    isVoiceSession = true,
                    maxSpokenSentences = maxSentences
                )
                android.util.Log.d(
                    "PyMentorVoiceAI",
                    "voiceSubmit: model=${activeModelName ?: "none"} engineState=$engineState lesson=${ctx.lessonId} msg='${spoken.take(120)}'"
                )
                tutorOrchestrator.runIdeAction(AiAction.CHAT, spoken, ctx)
                scope.launch(Dispatchers.IO) {
                    val (updatedMissions, updatedAct) = missionRepo.onAiQuery()
                    withContext(Dispatchers.Main) {
                        dailyMissions = updatedMissions
                        todayActivity = updatedAct
                    }
                }
            },
            onCancelAiGeneration = {
                tutorOrchestrator.stopGeneration()
            }
        )
    }.also { voiceSessionManagerRef = it }

    val voiceSessionState by voiceSessionManager.uiState.collectAsState()

    LaunchedEffect(
        prefs.speechSpeed,
        prefs.speechPitch,
        prefs.autoStopAfterSilence,
        prefs.continuousVoiceMode,
        prefs.pushToTalk,
        prefs.interruptAiEnabled,
        prefs.spokenAnswerLength,
        prefs.selectedSttModelId,
        prefs.selectedTtsModelId,
        prefs.useSystemVoiceFallback
    ) {
        val lenMode = when (prefs.spokenAnswerLength) {
            "Brief" -> SpokenLengthMode.BRIEF
            "Detailed" -> SpokenLengthMode.DETAILED
            else -> SpokenLengthMode.CONCISE
        }
        voiceSessionManager.updateConfig(
            VoiceConfig(
                speechRate = prefs.speechSpeed,
                speechPitch = prefs.speechPitch,
                autoStopAfterSilence = prefs.autoStopAfterSilence && !prefs.pushToTalk,
                continuousMode = prefs.continuousVoiceMode,
                pushToTalk = prefs.pushToTalk,
                interruptAiOnSpeak = prefs.interruptAiEnabled,
                spokenLengthMode = lenMode,
                language = prefs.voiceLanguage
            )
        )
        voiceSessionManager.setActiveModels(prefs.selectedSttModelId, prefs.selectedTtsModelId)
        voiceSessionManager.setUseSystemTtsFallback(prefs.useSystemVoiceFallback)
    }

    DisposableEffect(Unit) {
        tutorOrchestrator.setVoiceStreamListener(object : TutorOrchestrator.VoiceStreamListener {
            override fun onToken(token: String) {
                voiceSessionManager.onAiToken(token)
            }

            override fun onCompleted(fullText: String) {
                voiceSessionManager.onAiCompleted(fullText, autoSpeak = prefs.voiceEnabled)
            }

            override fun onError(message: String) {
                voiceSessionManager.onAiError(message)
            }
        })
        onDispose {
            tutorOrchestrator.setVoiceStreamListener(null)
            voiceManager.release()
            voiceSessionManager.release()
        }
    }

    LaunchedEffect(prefs.speechSpeed) {
        voiceManager.setSpeechSpeed(prefs.speechSpeed)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (navController.currentDestination?.route == Screen.Voice.route) {
                voiceSessionManager.startListening()
            } else {
                voiceManager.startListening()
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            LearningReminderScheduler.scheduleDailyReminder(
                context = context,
                enabled = prefs.reminderEnabled,
                hour = prefs.reminderHour,
                minute = prefs.reminderMinute,
                missionReminders = prefs.missionRemindersEnabled,
                streakReminders = prefs.streakRemindersEnabled
            )
        }
    }

    LaunchedEffect(activeModelName) {
        tutorOrchestrator.setActiveModelInfo(
            modelName = activeModelName,
            engineName = if (com.pymentor.ai.runtime.MobileLlmNativeBridge.isNativeLoaded) "MobileLLM-Native" else "JVM-Fallback"
        )
    }

    // Auto-play TTS for finished assistant responses when enabled (text chat only; VoiceSessionManager owns TTS on Screen.Voice)
    val lastAssistantMsg = tutorState.messages.lastOrNull { it.sender == "assistant" && !it.isStreaming }
    var lastSpokenMsgId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lastAssistantMsg?.id, prefs.autoPlaySpeech, prefs.voiceEnabled) {
        val onVoiceScreen = navController.currentDestination?.route == Screen.Voice.route
        if (!onVoiceScreen && prefs.voiceEnabled && prefs.autoPlaySpeech && lastAssistantMsg != null &&
            lastAssistantMsg.id != lastSpokenMsgId && lastAssistantMsg.content.isNotBlank()
        ) {
            lastSpokenMsgId = lastAssistantMsg.id
            voiceManager.speak(lastAssistantMsg.content)
        }
    }

    // Track active learning minutes while app is in foreground
    LaunchedEffect(isStateRestored) {
        if (!isStateRestored) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            val updatedAct = withContext(Dispatchers.IO) { missionRepo.recordStudyMinutes(1) }
            todayActivity = updatedAct
        }
    }

    val switchToTask: (TaskChallenge) -> Unit = { target ->
        val canOpen = TaskProgressionManager.isTaskUnlocked(
            target.id,
            allTasks,
            completedTaskIds,
            curriculumLevels,
            completedLessonIds
        )
        if (canOpen && target.id != activeTask.id) {
            val prevTask = activeTask
            val prevCode = taskCode
            scope.launch {
                withContext(Dispatchers.IO) {
                    progressRepo.saveTaskCodeDraft(prevTask.id, prevTask.title, prevCode)
                    progressCoordinator.selectTask(target.id)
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

            val allTaskProgress = database.taskProgressDao().getAllTaskProgress()
            val restoredCompletedTaskIds = allTaskProgress.filter { it.isCompleted }.map { it.taskId }.toSet()

            progressCoordinator.restore(
                completedLessonIds = prefs.completedLessonIds,
                currentLessonId = prefs.currentLessonId,
                currentLessonStep = prefs.currentLessonStep,
                completedTaskIds = restoredCompletedTaskIds,
                activeTaskId = prefs.activeTaskId,
                accountId = prefs.userName.ifBlank { "default" }
            )
            val restored = progressCoordinator.state.value
            activeLesson = OfflineCurriculum.allLessons.firstOrNull { it.id == restored.currentLessonId }
            activeModule = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == restored.currentLessonId } }
            val restoredTask = allTasks.firstOrNull { it.id == restored.currentTaskId } ?: allTasks.first()
            activeTask = restoredTask

            // Restore Task progress & code
            val savedTask = allTaskProgress.firstOrNull { it.taskId == restoredTask.id }
            activeTaskHasAttempts = (savedTask?.attemptsCount ?: 0) > 0 && savedTask?.isCompleted != true

            // Load daily missions, daily activity & topic mastery
            val curMod = activeModule ?: curriculumLevels.first()
            val curLes = activeLesson ?: OfflineCurriculum.allLessons.first()
            dailyMissions = missionRepo.getOrGenerateTodayMissions(
                completedLessonCount = completedLessonIds.size,
                totalLessonsCount = OfflineCurriculum.allLessons.size,
                completedTaskCount = completedTaskIds.size,
                totalTasksCount = allTasks.size,
                currentModuleTitle = curMod.title,
                currentLessonTitle = curLes.title,
                skillLevel = prefs.skillLevel
            )
            todayActivity = missionRepo.getOrInitTodayActivity()
            topicMasteryList = missionRepo.getAllTopicMastery()

            if (prefs.proactiveSuggestions) {
                val weak = topicMasteryList.firstOrNull { it.failures >= 2 }
                proactiveMessage = when {
                    weak != null -> "You've had a few misses in ${weak.topic}. Want me to break it down with a quick example?"
                    dailyMissions.any { !it.isCompleted } -> "Welcome back! You have ${dailyMissions.count { !it.isCompleted }} daily mission(s) ready for a 5-minute session."
                    else -> null
                }
                tutorOrchestrator.setProactiveSuggestion(proactiveMessage)
            }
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
                voiceSessionManager.onAppBackgrounded()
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
    val currentLessonForDashboard = activeLesson
        ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
        ?: OfflineCurriculum.allLessons.first()

    val hasStartedLearning = completedLessonIds.isNotEmpty() || currentLessonId != "L01" || currentLessonStep > 0
    val firstUnfinishedMission = dailyMissions.firstOrNull { !it.isCompleted }
    val recommendation = remember(
        completedLessonIds,
        completedTaskIds,
        currentLessonId,
        activeTask.id,
        activeTaskHasAttempts,
        topicMasteryList,
        dailyMissions
    ) {
        SmartRecommendationEngine.recommendNext(
            levels = curriculumLevels,
            allTasks = allTasks,
            completedLessonIds = completedLessonIds,
            completedTaskIds = completedTaskIds,
            currentLessonId = currentLessonId,
            activeTaskId = activeTask.id,
            activeTaskHasAttempts = activeTaskHasAttempts,
            weakTopics = topicMasteryList.map { TopicWeakness(it.topic, it.failures, it.attempts) },
            unfinishedMissionTitle = firstUnfinishedMission?.title,
            unfinishedMissionType = firstUnfinishedMission?.type
        )
    }

    val aiMentorAdvice = remember(recommendation, engineState, activeModelName) {
        if (engineState == EngineState.Ready) {
            "Next up: ${recommendation.title}. ${recommendation.reason}"
        } else {
            "Offline Mentor ready. Recommended: ${recommendation.title}."
        }
    }

    val certificationProgressList = remember(
        completedLessonIds,
        completedTaskIds,
        projects.size,
        assessmentScores,
        earnedCertificates
    ) {
        CertificationEngine.evaluateAllLevels(
            levels = curriculumLevels,
            completedLessonIds = completedLessonIds,
            completedTaskIds = completedTaskIds,
            completedProjectCount = projects.size,
            assessmentScores = assessmentScores,
            earnedLevels = earnedCertificates.map { it.level }.toSet()
        )
    }

    // Automatic idempotent certificate issuance when all level requirements are met
    LaunchedEffect(certificationProgressList, prefs.userName, isStateRestored) {
        if (!isStateRestored) return@LaunchedEffect
        val eligible = certificationProgressList.firstOrNull { it.isEligibleToIssue } ?: return@LaunchedEffect
        if (prefs.userName.isBlank()) {
            showEmptyNameCertDialog = true
        } else {
            val issued = certRepo.issueIfEligible(
                level = eligible.level,
                studentName = prefs.userName,
                levels = curriculumLevels,
                completedLessonIds = completedLessonIds,
                completedTaskIds = completedTaskIds,
                completedProjectCount = projects.size
            )
            if (issued != null) {
                val pdfFile = pdfGenerator.generatePdf(issued).getOrNull()
                if (pdfFile != null) {
                    certRepo.updatePdfPath(issued.id, pdfFile.absolutePath)
                }
                newlyUnlockedCertificate = issued
            }
        }
    }

    val dashboardState = HomeDashboardState(
        userName = prefs.userName,
        skillLevel = prefs.skillLevel,
        courseTitle = "Python Mastery",
        currentModuleTitle = currentModuleForDashboard.title,
        currentLessonId = currentLessonForDashboard.id,
        currentLessonTitle = currentLessonForDashboard.title,
        currentLessonStep = currentLessonStep,
        totalLessonSteps = 5,
        hasStartedLearning = hasStartedLearning,
        lessonsCompleted = completedLessonIds.size,
        totalLessons = OfflineCurriculum.allLessons.size,
        dailyXp = todayActivity.dailyXp,
        dailyGoalXp = prefs.dailyGoalXp,
        minutesLearnedToday = todayActivity.minutesLearned,
        dailyGoalMinutes = prefs.dailyGoalMinutes,
        streakDays = streakDays,
        missionsCompletedToday = dailyMissions.count { it.isCompleted },
        dailyMissions = dailyMissions,
        recommendation = recommendation,
        aiMentorAdvice = aiMentorAdvice,
        activeModelName = activeModelName,
        engineState = engineState,
        isVoiceSupported = voiceState.isRecognitionAvailable,
        voiceEnabled = prefs.voiceEnabled,
        showUnlockVoiceCard = !prefs.unlockVoiceBannerDismissed &&
            !VoiceModelCatalog.sttModels.any { voiceDownloadManager.isModelInstalled(it) },
        certificationProgress = certificationProgressList,
        proactiveMessage = if (prefs.proactiveSuggestions) proactiveMessage else null
    )

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            if (route == Screen.Home.route) {
                val popped = navController.popBackStack(Screen.Home.route, inclusive = false)
                if (!popped) {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            } else {
                if (route == Screen.Tasks.route) {
                    val lessonIdToSync = activeLesson?.id ?: currentLessonId
                    if (!LessonSyncHelper.isTaskRelatedToLesson(activeTask, lessonIdToSync, curriculumLevels, allTasks)) {
                        LessonSyncHelper.pickTargetTaskForLesson(
                            lessonId = lessonIdToSync,
                            completedTaskIds = completedTaskIds,
                            levels = curriculumLevels,
                            allTasks = allTasks,
                            isTaskUnlocked = { task ->
                                TaskProgressionManager.isTaskUnlocked(
                                    task.id,
                                    allTasks,
                                    completedTaskIds,
                                    curriculumLevels,
                                    completedLessonIds
                                )
                            }
                        )?.takeIf {
                            TaskProgressionManager.isTaskUnlocked(
                                it.id,
                                allTasks,
                                completedTaskIds,
                                curriculumLevels,
                                completedLessonIds
                            )
                        }?.let { switchToTask(it) }
                    }
                }
                navController.navigate(route) {
                    launchSingleTop = true
                }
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
        val showNavChrome = isStateRestored &&
            currentRoute != Screen.Onboarding.route &&
            currentRoute != Screen.Voice.route &&
            currentRoute != Screen.VoiceModels.route
        val showFloatingBottomNav = showNavChrome && !useRail && !isImeVisible
        val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val floatingBottomClearance = if (showFloatingBottomNav) {
            com.pymentor.ai.ui.components.FloatingBottomNavClearance + navBarBottomInset
        } else if (showNavChrome && !useRail) {
            navBarBottomInset
        } else {
            0.dp
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = PyBackground,
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showNavChrome && useRail) {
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
                                        selectedIconColor = PyAccentText,
                                        selectedTextColor = PyAccentText,
                                        indicatorColor = PyAccentContainer,
                                        unselectedIconColor = PyTextSecondary,
                                        unselectedTextColor = PyTextSecondary
                                    )
                                )
                            }
                        }
                    }

                    CompositionLocalProvider(
                        com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight provides floatingBottomClearance
                    ) {
                        if (!isStateRestored) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(PyBackground),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                com.pymentor.ai.ui.components.PyMentorLogoMark(size = 56.dp)
                            }
                        } else NavHost(
                            navController = navController,
                            startDestination = if (prefs.onboardingCompleted) Screen.Home.route else Screen.Onboarding.route,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(PyBackground)
                        ) {
                    composable(Screen.Home.route) {
                        HomeDashboardScreen(
                            state = dashboardState,
                            onContinueLearning = { lessonId, stepIdx ->
                                requestedLessonId = lessonId
                                requestedStepIndex = stepIdx
                                navigateTo(Screen.Learn.route)
                            },
                            onNavigate = navigateTo,
                            onOpenRecommendation = { rec ->
                                when (rec.target) {
                                    RecommendationTarget.LEARN_LESSON -> {
                                        val targetId = rec.lessonId ?: currentLessonId
                                        requestedLessonId = targetId
                                        requestedStepIndex = if (targetId == currentLessonId) currentLessonStep else 0
                                        navigateTo(Screen.Learn.route)
                                    }
                                    RecommendationTarget.TASKS -> {
                                        val target = rec.taskId?.let { id -> allTasks.firstOrNull { it.id == id } }
                                        if (target != null) switchToTask(target)
                                        navigateTo(Screen.Tasks.route)
                                    }
                                    RecommendationTarget.IDE -> navigateTo(Screen.IDE.route)
                                    RecommendationTarget.AI_MENTOR -> navigateTo(Screen.AI.route)
                                }
                            },
                            onOpenMission = { mission ->
                                when (mission.type) {
                                    MissionTypes.COMPLETE_LESSON, MissionTypes.COMPLETE_QUIZ -> {
                                        requestedLessonId = currentLessonId
                                        requestedStepIndex = currentLessonStep
                                        navigateTo(Screen.Learn.route)
                                    }
                                    MissionTypes.REVIEW_WEAK_TOPIC -> {
                                        val weakLesson = curriculumLevels
                                            .firstOrNull { it.topic.equals(mission.targetTopic, ignoreCase = true) }
                                            ?.lessons?.firstOrNull()
                                        requestedLessonId = weakLesson?.id ?: currentLessonId
                                        requestedStepIndex = 0
                                        navigateTo(Screen.Learn.route)
                                    }
                                    MissionTypes.COMPLETE_TASKS -> navigateTo(Screen.Tasks.route)
                                    MissionTypes.RUN_IDE -> navigateTo(Screen.IDE.route)
                                    else -> navigateTo(Screen.Learn.route)
                                }
                            },
                            onOpenAiVoice = {
                                navigateTo(Screen.Voice.route)
                                if (voiceSessionManager.hasRecordPermission()) {
                                    voiceSessionManager.startListening()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onDismissProactive = { proactiveMessage = null },
                            onOpenVoiceModels = { navigateTo(Screen.VoiceModels.route) },
                            onDismissUnlockVoice = {
                                scope.launch {
                                    prefsStore.updateSettings { it.copy(unlockVoiceBannerDismissed = true) }
                                }
                            },
                            onOpenCertificates = { navigateTo(Screen.Certificates.route) }
                        )
                    }
                    composable(Screen.Certificates.route) {
                        MyCertificatesScreen(
                            studentName = prefs.userName,
                            certificates = earnedCertificates,
                            levelProgressList = certificationProgressList,
                            onBack = { navController.popBackStack() },
                            onViewCertificate = { cert ->
                                previewCertificate = cert
                                navigateTo(Screen.CertificatePreview.route)
                            },
                            onDownloadPdf = downloadCertificatePdf,
                            onShareCertificate = shareCertificatePdf,
                            onTakeAssessment = { lvl -> activeAssessmentLevel = lvl },
                            onContinueLearning = { navigateTo(Screen.Learn.route) }
                        )
                    }
                    composable(Screen.CertificatePreview.route) {
                        val cert = previewCertificate ?: earnedCertificates.lastOrNull()
                        if (cert != null) {
                            CertificatePreviewScreen(
                                certificate = cert,
                                onBack = { navController.popBackStack() },
                                onDownloadPdf = { downloadCertificatePdf(cert) },
                                onShare = { shareCertificatePdf(cert) },
                                onPrint = { _ -> printCertificate(cert) }
                            )
                        }
                    }
                    composable(Screen.Onboarding.route) {
                        val profile = deviceProfile
                        val recs = remember(profile) {
                            if (profile != null) RecommendationEngine.rankRecommendations(profile, catalogModels)
                            else emptyList()
                        }
                        OnboardingFlowScreen(
                            prefs = prefs,
                            llmRecommendations = recs,
                            llmProgressMap = downloadProgressMap,
                            installedLlmIds = installedModelIds,
                            activeLlmId = activeModelId,
                            voiceDownloadManager = voiceDownloadManager,
                            availableStorageBytes = storageManager.getAvailableStorageBytes(),
                            onDownloadLlm = { model -> downloadManager.startDownload(model, scope) },
                            onPauseLlm = { id -> downloadManager.pauseDownload(id) },
                            onCancelLlm = { id -> downloadManager.cancelDownload(id) },
                            onActivateLlm = { model ->
                                scope.launch {
                                    inferenceEngine.initialize()
                                    val modelFile = storageManager.getModelFile("${model.id}.gguf")
                                    val res = inferenceEngine.loadModel(modelFile.absolutePath, model.default_context_length)
                                    if (res.isSuccess) {
                                        activeModelId = model.id
                                        activeModelName = model.name
                                        prefsStore.setSelectedModel(model.id, model.name)
                                    }
                                }
                            },
                            onDownloadVoiceModel = { spec -> voiceDownloadManager.startDownload(spec, scope) },
                            onPauseVoiceModel = { id -> voiceDownloadManager.pauseDownload(id) },
                            onCancelVoiceModel = { id -> voiceDownloadManager.cancelDownload(id) },
                            onDeleteVoiceModel = { id -> voiceDownloadManager.deleteModel(id) },
                            onActivateVoiceModel = { spec ->
                                scope.launch {
                                    prefsStore.updateSettings {
                                        if (spec.type == com.pymentor.ai.voice.api.VoiceModelType.STT) {
                                            it.copy(selectedSttModelId = spec.id)
                                        } else {
                                            it.copy(selectedTtsModelId = spec.id)
                                        }
                                    }
                                }
                            },
                            onUpdatePrefs = { transform ->
                                scope.launch { prefsStore.updateSettings(transform) }
                            },
                            onCompleteOnboarding = { studentName, skill, goal, dailyMins ->
                                scope.launch {
                                    prefsStore.updateSettings {
                                        it.copy(
                                            userName = studentName.ifBlank { it.userName },
                                            skillLevel = skill,
                                            learningGoal = goal,
                                            dailyGoalMinutes = dailyMins,
                                            onboardingCompleted = true
                                        )
                                    }
                                    val curMod = curriculumLevels.firstOrNull { lvl ->
                                        lvl.lessons.any { it.id == currentLessonId }
                                    } ?: curriculumLevels.first()
                                    val curLes = OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                                        ?: OfflineCurriculum.allLessons.first()
                                    dailyMissions = withContext(Dispatchers.IO) {
                                        missionRepo.getOrGenerateTodayMissions(
                                            completedLessonCount = completedLessonIds.size,
                                            totalLessonsCount = OfflineCurriculum.allLessons.size,
                                            completedTaskCount = completedTaskIds.size,
                                            totalTasksCount = allTasks.size,
                                            currentModuleTitle = curMod.title,
                                            currentLessonTitle = curLes.title,
                                            skillLevel = skill
                                        )
                                    }
                                    navController.navigate(Screen.Home.route) {
                                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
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
                            currentLessonStep = currentLessonStep,
                            requestedLessonId = requestedLessonId,
                            requestedStepIndex = requestedStepIndex,
                            onConsumeRequestedLesson = {
                                requestedLessonId = null
                                requestedStepIndex = 0
                            },
                            totalXp = totalXp,
                            streakDays = streakDays,
                            recommendedLesson = recommended,
                            showExamples = prefs.showExamples,
                            selectedLevelId = learnSelectedLevelId,
                            selectedLessonId = learnSelectedLessonId,
                            onSelectLevelId = { learnSelectedLevelId = it },
                            onSelectLessonId = { learnSelectedLessonId = it },
                            onOpenLesson = { lesson ->
                                if (TaskProgressionManager.isLessonUnlocked(lesson.id, curriculumLevels, completedLessonIds)) {
                                    activeLesson = lesson
                                    activeModule = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == lesson.id } }
                                    scope.launch {
                                        progressCoordinator.openLesson(lesson.id)
                                    }
                                }
                            },
                            onStepChanged = { lesson, stepIdx ->
                                scope.launch {
                                    progressCoordinator.setLessonStep(lesson.id, stepIdx)
                                }
                            },
                            onQuizAnswered = { level, isCorrect ->
                                scope.launch {
                                    val (missions, act) = withContext(Dispatchers.IO) {
                                        missionRepo.onQuizAnswered(level.topic, isCorrect)
                                    }
                                    val mastery = withContext(Dispatchers.IO) { missionRepo.getAllTopicMastery() }
                                    dailyMissions = missions
                                    todayActivity = act
                                    topicMasteryList = mastery
                                    if (!isCorrect && prefs.proactiveSuggestions) {
                                        val failures = mastery.firstOrNull { it.topic == level.topic }?.failures ?: 0
                                        if (failures >= 2) {
                                            val tip = "You're having trouble with ${level.topic}. Let's simplify it with a quick example."
                                            proactiveMessage = tip
                                            tutorOrchestrator.setProactiveSuggestion(tip)
                                        }
                                    }
                                }
                            },
                            onCompleteLesson = { lesson, nextLesson ->
                                val parentMod = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == lesson.id } }
                                scope.launch {
                                    val res = progressCoordinator.completeLesson(
                                        lessonId = lesson.id,
                                        quizPassed = true,
                                        practiceCompleted = true
                                    )
                                    if (res is LessonCompletionResult.Completed) {
                                        val updatedCompletedCount = progressCoordinator.state.value.completedLessonIds.size
                                        val updatedStats = withContext(Dispatchers.IO) {
                                            val stats = progressRepo.recordLessonCompleted(updatedCompletedCount)
                                            val (missions, act) = missionRepo.onLessonCompleted(parentMod?.topic ?: "basics")
                                            val mastery = missionRepo.getAllTopicMastery()
                                            withContext(Dispatchers.Main) {
                                                dailyMissions = missions
                                                todayActivity = act
                                                topicMasteryList = mastery
                                            }
                                            stats
                                        }
                                        totalXp = updatedStats.totalXp
                                        streakDays = updatedStats.currentStreak.coerceAtLeast(1)
                                    }
                                }
                            },
                            onTryCodeInIde = { lesson, level ->
                                if (TaskProgressionManager.isLessonUnlocked(lesson.id, curriculumLevels, completedLessonIds)) {
                                    activeLesson = lesson
                                    activeModule = level
                                    scope.launch { progressCoordinator.openLesson(lesson.id) }
                                    if (lesson.codeExample.isNotBlank()) {
                                        ideViewModel.updateCode(LessonSyncHelper.buildIdeStarterForLesson(lesson))
                                    }
                                    navigateTo(Screen.IDE.route)
                                }
                            },
                            onTryTask = { targetTask ->
                                val unlocked = TaskProgressionManager.isTaskUnlocked(
                                    targetTask.id,
                                    allTasks,
                                    completedTaskIds,
                                    curriculumLevels,
                                    completedLessonIds
                                )
                                if (unlocked) {
                                    switchToTask(targetTask)
                                    navigateTo(Screen.Tasks.route)
                                }
                            }
                        )
                    }
                    composable(Screen.Tasks.route) {
                        val progressionItems = remember(allTasks, completedTaskIds, completedLessonIds) {
                            TaskProgressionManager.buildProgressionList(
                                allTasks = allTasks,
                                completedTaskIds = completedTaskIds,
                                levels = curriculumLevels,
                                completedLessonIds = completedLessonIds
                            )
                        }
                        val nextUnlocked = remember(activeTask, completedTaskIds, completedLessonIds) {
                            if (activeTask.id in completedTaskIds) {
                                TaskProgressionManager.getNextTask(activeTask.id, allTasks)?.takeIf { next ->
                                    TaskProgressionManager.isTaskUnlocked(
                                        next.id,
                                        allTasks,
                                        completedTaskIds,
                                        curriculumLevels,
                                        completedLessonIds
                                    )
                                }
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
                                        progressCoordinator.recordTaskCompletion(activeTask.id, true)
                                    }
                                    val prevXp = totalXp
                                    val updatedStats = withContext(Dispatchers.IO) {
                                        val stats = progressRepo.recordTaskEvaluation(
                                            taskId = activeTask.id,
                                            taskTitle = activeTask.title,
                                            userCode = taskCode,
                                            passed = result.isPassed,
                                            expectedOutput = result.expectedOutput,
                                            actualOutput = result.actualOutput,
                                            feedbackMessage = result.feedbackMessage,
                                            taskXp = activeTask.xp
                                        )
                                        val awarded = (stats.totalXp - prevXp).coerceAtLeast(0)
                                        val (missions, act) = missionRepo.onTaskCompleted(activeTask.topic, result.isPassed, awarded)
                                        val mastery = missionRepo.getAllTopicMastery()
                                        withContext(Dispatchers.Main) {
                                            dailyMissions = missions
                                            todayActivity = act
                                            topicMasteryList = mastery
                                            activeTaskHasAttempts = !result.isPassed
                                        }
                                        stats
                                    }
                                    totalXp = updatedStats.totalXp
                                    tasksCompletedCount = updatedStats.completedTasksCount
                                    streakDays = updatedStats.currentStreak.coerceAtLeast(1)
                                    if (!result.isPassed && prefs.proactiveSuggestions) {
                                        val failures = topicMasteryList.firstOrNull { it.topic == activeTask.topic }?.failures ?: 0
                                        if (failures >= 2) {
                                            val tip = "You're having trouble with ${activeTask.topic}. Ask JARVIS for a step-by-step hint!"
                                            proactiveMessage = tip
                                            tutorOrchestrator.setProactiveSuggestion(tip)
                                        }
                                    }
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
                                val curLesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                                val curMod = activeModule ?: curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == currentLessonId } }
                                val lessonCtx = curLesson?.let {
                                    "Lesson ${it.id}: ${it.title} (${curMod?.title ?: "Module"})\n${it.content.take(350)}"
                                }
                                taskTutorViewModel.askAiTutor(
                                    task = activeTask,
                                    userCode = taskCode,
                                    evaluationResult = taskResult,
                                    lessonContext = lessonCtx
                                )
                            },
                            onAskAnotherQuestion = { question ->
                                val curLesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                                val curMod = activeModule ?: curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == currentLessonId } }
                                val lessonCtx = curLesson?.let {
                                    "Lesson ${it.id}: ${it.title} (${curMod?.title ?: "Module"})\n${it.content.take(350)}"
                                }
                                taskTutorViewModel.askAiTutor(
                                    task = activeTask,
                                    userCode = taskCode,
                                    evaluationResult = taskResult,
                                    followUpQuestion = question,
                                    lessonContext = lessonCtx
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
                            onOpenModels = { navigateTo(Screen.Models.route) },
                            activeLessonLabel = (activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId })?.let { "${it.id} · ${it.title}" },
                            onOpenActiveLesson = {
                                val targetId = activeLesson?.id ?: currentLessonId
                                requestedLessonId = targetId
                                requestedStepIndex = if (targetId == currentLessonId) currentLessonStep else 0
                                navigateTo(Screen.Learn.route)
                            },
                            nextLessonLabel = run {
                                val curLesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                                val isRelated = curLesson != null && LessonSyncHelper.isTaskRelatedToLesson(activeTask, curLesson.id, curriculumLevels, allTasks)
                                if (isRelated && curLesson != null) {
                                    val nextLes = TaskProgressionManager.getNextLesson(curLesson.id, curriculumLevels)
                                    if (nextLes != null) "NEXT LESSON: ${nextLes.id}" else "FINISH COURSE"
                                } else null
                            },
                            onContinueToNextLesson = {
                                val curLesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                                if (curLesson != null) {
                                    scope.launch {
                                        progressCoordinator.completeLesson(
                                            lessonId = curLesson.id,
                                            quizPassed = true,
                                            practiceCompleted = true
                                        )
                                        val nextLes = TaskProgressionManager.getNextLesson(curLesson.id, curriculumLevels)
                                        if (nextLes != null) {
                                            progressCoordinator.goToNextLesson(curLesson.id)
                                            activeLesson = nextLes
                                            activeModule = curriculumLevels.firstOrNull { lvl -> lvl.lessons.any { it.id == nextLes.id } }
                                            requestedLessonId = nextLes.id
                                            requestedStepIndex = 0
                                        }
                                        navigateTo(Screen.Learn.route)
                                    }
                                }
                            }
                        )
                    }
                    composable(Screen.IDE.route) {
                        MobileIdeScreen(
                            state = ideState,
                            tutorState = tutorState,
                            isModelReady = engineState == EngineState.Ready,
                            editorFontSizeSp = prefs.editorFontSizeSp,
                            showLineNumbers = prefs.showLineNumbers,
                            syntaxHighlighting = prefs.syntaxHighlighting,
                            wordWrap = prefs.wordWrap,
                            onTextFieldValueChange = { ideViewModel.onTextFieldValueChange(it) },
                            onInsertShortcut = { ideViewModel.insertShortcut(it) },
                            onToggleAutoPair = { ideViewModel.toggleAutoPair() },
                            onUndo = { ideViewModel.undo() },
                            onRedo = { ideViewModel.redo() },
                            onSearchQueryChange = { ideViewModel.updateSearchQuery(it) },
                            onReplaceQueryChange = { ideViewModel.updateReplaceQuery(it) },
                            onReplaceNext = { ideViewModel.replaceNext() },
                            onRunCode = {
                                ideViewModel.runCode(storageManager.projectsDir)
                                scope.launch(Dispatchers.IO) {
                                    val (missions, act) = missionRepo.onIdeRun()
                                    withContext(Dispatchers.Main) {
                                        dailyMissions = missions
                                        todayActivity = act
                                    }
                                }
                            },
                            onStopCode = { ideViewModel.stopCode() },
                            onRestartCode = { ideViewModel.restartCode(storageManager.projectsDir) },
                            onSubmitTerminalInput = { ideViewModel.submitTerminalInput(it) },
                            onSendTerminalEof = { ideViewModel.sendTerminalEof() },
                            onClearTerminal = { ideViewModel.clearTerminal() },
                            onApplyAiDiff = { ideViewModel.applyAiDiff() },
                            onRejectAiDiff = { ideViewModel.rejectAiDiff() },
                            onProposeAiDiff = { orig, prop, exp -> ideViewModel.proposeAiDiff(orig, prop, exp) },
                            onAskAiMentor = { mode, prompt ->
                                ideViewModel.flushPendingSave()
                                tutorOrchestrator.setMode(mode)
                                tutorOrchestrator.sendContextualMessage(prompt, buildJarvisContext(AiAction.CHAT))
                            },
                            onRunAiAction = { action, prompt ->
                                ideViewModel.flushPendingSave()
                                tutorOrchestrator.runIdeAction(action, prompt, buildJarvisContext(action))
                            },
                            onStopAiGeneration = { tutorOrchestrator.stopGeneration() },
                            onExitQuiz = { tutorOrchestrator.exitQuiz() },
                            onOpenFiles = { navigateTo(Screen.Projects.route) },
                            activeLessonLabel = (activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId })?.let { "${it.id} · ${it.title}" },
                            onOpenActiveLesson = {
                                val targetId = activeLesson?.id ?: currentLessonId
                                requestedLessonId = targetId
                                requestedStepIndex = if (targetId == currentLessonId) currentLessonStep else 0
                                navigateTo(Screen.Learn.route)
                            }
                        )
                    }
                    composable(Screen.AI.route) {
                        val curLesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                        val weakSummary = topicMasteryList.filter { it.failures >= 2 }.joinToString(", ") { it.topic }
                        val contextPill = buildString {
                            if (curLesson != null) append("Lesson: ${curLesson.title}")
                            append(" · Task: ${activeTask.title}")
                            if (weakSummary.isNotBlank()) append(" · Focus: $weakSummary")
                        }
                        TutorChatScreen(
                            state = tutorState,
                            activeModelName = activeModelName,
                            isModelReady = engineState == EngineState.Ready,
                            contextSummary = contextPill,
                            voiceState = voiceState,
                            voiceEnabled = prefs.voiceEnabled,
                            onSendMessage = { msg ->
                                tutorOrchestrator.sendContextualMessage(msg, buildJarvisContext(AiAction.CHAT))
                                scope.launch(Dispatchers.IO) {
                                    val (missions, act) = missionRepo.onAiQuery()
                                    withContext(Dispatchers.Main) {
                                        dailyMissions = missions
                                        todayActivity = act
                                    }
                                }
                            },
                            onModeChange = { tutorOrchestrator.setMode(it) },
                            onDraftChange = { tutorOrchestrator.updateDraftInput(it) },
                            onStopGeneration = { tutorOrchestrator.stopGeneration() },
                            onClearChat = { tutorOrchestrator.clearChat() },
                            onRegenerate = { tutorOrchestrator.regenerateLastResponse(buildJarvisContext(AiAction.CHAT)) },
                            onNextHint = { tutorOrchestrator.incrementHintLevel() },
                            onToggleVoiceInput = {
                                if (voiceState.isListening) {
                                    voiceManager.stopListening()
                                } else if (voiceManager.hasRecordAudioPermission()) {
                                    voiceManager.startListening()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onOpenVoiceAssistant = {
                                navigateTo(Screen.Voice.route)
                            },
                            onStopSpeaking = { voiceManager.stopSpeaking() },
                            onSpeakText = { voiceManager.speak(it) },
                            onDismissProactive = {
                                proactiveMessage = null
                                tutorOrchestrator.dismissProactiveSuggestion()
                            },
                            onInsertCodeToIde = { code ->
                                ideViewModel.insertShortcut(code)
                                navigateTo(Screen.IDE.route)
                            }
                        )
                    }
                    composable(Screen.Settings.route) {
                        val cacheSize = remember(currentRoute) {
                            context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                        }
                        SettingsScreen(
                            prefs = prefs,
                            offlineLessonsCount = OfflineCurriculum.allLessons.size,
                            cacheSizeBytes = cacheSize,
                            isVoiceSupported = voiceState.isRecognitionAvailable,
                            hasNotificationPermission = LearningReminderScheduler.hasNotificationPermission(context),
                            onBack = { navController.popBackStack() },
                            onUpdatePrefs = { transform ->
                                scope.launch {
                                    prefsStore.updateSettings(transform)
                                    val updated = prefsStore.getSnapshot()
                                    LearningReminderScheduler.scheduleDailyReminder(
                                        context = context,
                                        enabled = updated.reminderEnabled,
                                        hour = updated.reminderHour,
                                        minute = updated.reminderMinute,
                                        missionReminders = updated.missionRemindersEnabled,
                                        streakReminders = updated.streakRemindersEnabled
                                    )
                                }
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onClearChatHistory = { tutorOrchestrator.clearChat() },
                            onClearCache = { context.cacheDir.deleteRecursively() },
                            onExportProgress = {
                                val summary = buildString {
                                    appendLine("PyMentor AI Learning Progress")
                                    appendLine("Student: ${prefs.userName.ifBlank { "Learner" }} (${prefs.skillLevel})")
                                    appendLine("Lessons Completed: ${completedLessonIds.size}/${OfflineCurriculum.allLessons.size}")
                                    appendLine("Tasks Completed: ${completedTaskIds.size}/${allTasks.size}")
                                    appendLine("Total XP: $totalXp | Streak: $streakDays days")
                                    appendLine("Completed Lesson IDs: ${completedLessonIds.joinToString(", ")}")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "PyMentor AI Progress Export")
                                    putExtra(Intent.EXTRA_TEXT, summary)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Export Learning Progress"))
                            },
                            onResetProgress = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        prefsStore.clearLearningProgress()
                                        missionRepo.resetAllProgress()
                                        database.taskProgressDao().clearAll()
                                    }
                                    progressCoordinator.resetProgress()
                                    activeLesson = OfflineCurriculum.allLessons.firstOrNull()
                                    activeModule = curriculumLevels.firstOrNull()
                                    learnSelectedLevelId = null
                                    learnSelectedLessonId = null
                                    totalXp = 0
                                    tasksCompletedCount = 0
                                    streakDays = 1
                                    activeTask = allTasks.first()
                                    taskCode = activeTask.starterCode
                                    taskResult = null
                                    topicMasteryList = emptyList()
                                    todayActivity = DailyActivityEntity(dateKey = missionRepo.currentDateKey())
                                    dailyMissions = withContext(Dispatchers.IO) {
                                        missionRepo.getOrGenerateTodayMissions(
                                            completedLessonCount = 0,
                                            totalLessonsCount = OfflineCurriculum.allLessons.size,
                                            completedTaskCount = 0,
                                            totalTasksCount = allTasks.size,
                                            currentModuleTitle = curriculumLevels.first().title,
                                            currentLessonTitle = OfflineCurriculum.allLessons.first().title,
                                            skillLevel = prefs.skillLevel
                                        )
                                    }
                                }
                            },
                            onOpenModels = { navigateTo(Screen.Models.route) },
                            onOpenVoiceModels = { navigateTo(Screen.VoiceModels.route) },
                            onDeleteVoiceData = {
                                voiceSessionManager.stopAll()
                                VoiceModelCatalog.allModels.forEach { m ->
                                    voiceDownloadManager.deleteModel(m.id)
                                }
                            },
                            onOpenDeviceProfile = { navigateTo(Screen.DeviceProfile.route) },
                            onOpenCertificates = { navigateTo(Screen.Certificates.route) },
                            onReopenOnboarding = {
                                navController.navigate(Screen.Onboarding.route) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable(Screen.Voice.route) {
                        val curLesson = activeLesson ?: OfflineCurriculum.allLessons.firstOrNull { it.id == currentLessonId }
                        VoiceAssistantScreen(
                            voiceUiState = voiceSessionState,
                            messages = tutorState.messages,
                            activeLessonTitle = curLesson?.title,
                            activeModelName = activeModelName,
                            isOffline = !isOffline,
                            autoSpeakEnabled = prefs.voiceEnabled,
                            continuousModeEnabled = prefs.continuousVoiceMode,
                            speechSpeed = prefs.speechSpeed,
                            onEnterSession = { voiceSessionManager.resetSessionIfEnded() },
                            onBack = {
                                voiceSessionManager.endSession()
                                navController.popBackStack()
                            },
                            onSwitchToTextMode = {
                                voiceSessionManager.endSession()
                                navigateTo(Screen.AI.route)
                            },
                            onStartListening = {
                                if (voiceSessionManager.hasRecordPermission()) {
                                    voiceSessionManager.startListening()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onStopListening = { voiceSessionManager.stopListeningAndProcess() },
                            onInterruptAndListen = {
                                if (voiceSessionManager.hasRecordPermission()) {
                                    voiceSessionManager.interruptAndListen()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onTogglePauseSpeaking = { voiceSessionManager.togglePauseSpeaking() },
                            onStopAll = { voiceSessionManager.stopAll() },
                            onEndSession = { voiceSessionManager.endSession() },
                            onToggleMute = { voiceSessionManager.toggleMute() },
                            onToggleAutoSpeak = {
                                scope.launch {
                                    prefsStore.updateSettings { it.copy(voiceEnabled = !it.voiceEnabled) }
                                }
                            },
                            onToggleContinuousMode = {
                                scope.launch {
                                    prefsStore.updateSettings { it.copy(continuousVoiceMode = !it.continuousVoiceMode) }
                                }
                            },
                            onCycleSpeechSpeed = {
                                val speeds = listOf(0.85f, 1.0f, 1.25f, 1.5f)
                                val idx = speeds.indexOfFirst { kotlin.math.abs(it - prefs.speechSpeed) < 0.05f }
                                val nextSpeed = speeds[(idx + 1) % speeds.size]
                                scope.launch {
                                    prefsStore.updateSettings { it.copy(speechSpeed = nextSpeed) }
                                }
                            },
                            onReplayLast = { voiceSessionManager.replayLastResponse() },
                            onClearHistory = { tutorOrchestrator.startNewConversation() },
                            onNewConversation = {
                                voiceSessionManager.stopAll()
                                tutorOrchestrator.startNewConversation()
                            },
                            onQuickAction = { action, prompt ->
                                val maxSentences = when (prefs.spokenAnswerLength) {
                                    "Brief" -> 2
                                    "Detailed" -> 7
                                    else -> 4
                                }
                                voiceSessionManager.prepareExternalAiTurn(prompt)
                                val ctx = buildJarvisContext(action).copy(
                                    isVoiceSession = true,
                                    maxSpokenSentences = maxSentences
                                )
                                tutorOrchestrator.runIdeAction(action, prompt, ctx)
                            },
                            onOpenVoiceModels = { navigateTo(Screen.VoiceModels.route) },
                            onRetry = {
                                voiceSessionManager.clearError()
                                val preservedQuestion = voiceSessionState.liveTranscript
                                if (preservedQuestion.isNotBlank()) {
                                    voiceSessionManager.prepareExternalAiTurn(preservedQuestion)
                                }
                                if (!tutorOrchestrator.retryLastFailedRequest()) {
                                    if (voiceSessionManager.hasRecordPermission()) {
                                        voiceSessionManager.startListening()
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                        )
                    }
                    composable(Screen.VoiceModels.route) {
                        VoiceModelsScreen(
                            downloadManager = voiceDownloadManager,
                            activeSttModelId = prefs.selectedSttModelId,
                            activeTtsModelId = prefs.selectedTtsModelId,
                            availableStorageBytes = storageManager.getAvailableStorageBytes(),
                            onBack = { navController.popBackStack() },
                            onDownload = { spec -> voiceDownloadManager.startDownload(spec, scope) },
                            onPause = { id -> voiceDownloadManager.pauseDownload(id) },
                            onCancel = { id -> voiceDownloadManager.cancelDownload(id) },
                            onDelete = { id -> voiceDownloadManager.deleteModel(id) },
                            onActivateStt = { spec ->
                                scope.launch {
                                    prefsStore.updateSettings { it.copy(selectedSttModelId = spec.id) }
                                }
                            },
                            onActivateTts = { spec ->
                                scope.launch {
                                    prefsStore.updateSettings { it.copy(selectedTtsModelId = spec.id) }
                                }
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

            if (showFloatingBottomNav) {
                com.pymentor.ai.ui.components.PyGlassBottomNavBar(
                    items = BottomNavItems,
                    currentRoute = currentRoute,
                    onNavigate = navigateTo,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                )
            }
        }

        // Certificate Unlock Celebration
        newlyUnlockedCertificate?.let { unlocked ->
            CertificateUnlockDialog(
                certificate = unlocked,
                onViewCertificate = {
                    newlyUnlockedCertificate = null
                    previewCertificate = unlocked
                    navigateTo(Screen.CertificatePreview.route)
                },
                onDownloadPdf = { downloadCertificatePdf(unlocked) },
                onShare = { shareCertificatePdf(unlocked) },
                onContinueNextLevel = {
                    newlyUnlockedCertificate = null
                    navigateTo(Screen.Learn.route)
                },
                onDismiss = { newlyUnlockedCertificate = null }
            )
        }

        // Level Final Assessment Dialog
        activeAssessmentLevel?.let { lvl ->
            LevelAssessmentDialog(
                level = lvl,
                onSubmitScore = { score ->
                    scope.launch {
                        certRepo.recordAssessmentScore(lvl, score)
                        if (score >= lvl.minimumScore) {
                            activeAssessmentLevel = null
                        }
                    }
                },
                onDismiss = { activeAssessmentLevel = null }
            )
        }

        // Empty Profile Name Guard for Certificate Issuance
        if (showEmptyNameCertDialog) {
            AlertDialog(
                onDismissRequest = { showEmptyNameCertDialog = false },
                title = { Text("Profile Name Required") },
                text = { Text("Add your name before issuing your certificate.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showEmptyNameCertDialog = false
                            navigateTo(Screen.Settings.route)
                        }
                    ) {
                        Text("Update Profile", color = PyAccentText)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEmptyNameCertDialog = false }) {
                        Text("Later")
                    }
                }
            )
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

private fun sampleCatalogModels(): List<ModelInfo> = VerifiedModelRegistry.llmModels
