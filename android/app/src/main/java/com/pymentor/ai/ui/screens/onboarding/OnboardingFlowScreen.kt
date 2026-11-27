package com.pymentor.ai.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.cert.CertificateRenderer
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.core.model.CertificationLevel
import com.pymentor.ai.core.model.ModelInfo
import com.pymentor.ai.core.model.ModelRecommendation
import com.pymentor.ai.core.storage.UserPreferencesSnapshot
import com.pymentor.ai.modelmanager.DownloadProgress
import com.pymentor.ai.modelmanager.DownloadStatus
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.components.PyMentorLogoMark
import com.pymentor.ai.ui.components.pyOutlinedTextFieldColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pymentor.ai.ui.theme.*
import com.pymentor.ai.voice.api.VoiceModelInstallStatus
import com.pymentor.ai.voice.api.VoiceModelSpec
import com.pymentor.ai.voice.models.VoiceModelCatalog
import com.pymentor.ai.voice.models.VoiceModelDownloadManager
import kotlinx.coroutines.launch

@Composable
fun OnboardingFlowScreen(
    prefs: UserPreferencesSnapshot,
    llmRecommendations: List<ModelRecommendation>,
    llmProgressMap: Map<String, DownloadProgress>,
    installedLlmIds: Set<String>,
    activeLlmId: String?,
    voiceDownloadManager: VoiceModelDownloadManager,
    availableStorageBytes: Long,
    onDownloadLlm: (ModelInfo) -> Unit,
    onPauseLlm: (String) -> Unit,
    onCancelLlm: (String) -> Unit,
    onActivateLlm: (ModelInfo) -> Unit,
    onDownloadVoiceModel: (VoiceModelSpec) -> Unit,
    onPauseVoiceModel: (String) -> Unit,
    onCancelVoiceModel: (String) -> Unit,
    onDeleteVoiceModel: (String) -> Unit,
    onActivateVoiceModel: (VoiceModelSpec) -> Unit,
    onUpdatePrefs: ((UserPreferencesSnapshot) -> UserPreferencesSnapshot) -> Unit,
    onCompleteOnboarding: (studentName: String, skillLevel: String, learningGoal: String, dailyGoalMinutes: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSteps = 6
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalSteps })
    val coroutineScope = rememberCoroutineScope()

    var studentName by remember(prefs.userName) {
        mutableStateOf(prefs.userName)
    }
    var selectedSkill by remember(prefs.skillLevel) {
        mutableStateOf(prefs.skillLevel.ifBlank { "Beginner" })
    }
    var selectedGoal by remember(prefs.learningGoal) {
        mutableStateOf(prefs.learningGoal.ifBlank { "Learn Python from scratch" })
    }
    var selectedDailyMinutes by remember(prefs.dailyGoalMinutes) {
        mutableIntStateOf(if (prefs.dailyGoalMinutes > 0) prefs.dailyGoalMinutes else 15)
    }

    val goToPage: (Int) -> Unit = { target ->
        coroutineScope.launch {
            pagerState.animateScrollToPage(target.coerceIn(0, totalSteps - 1))
        }
    }

    BackHandler(enabled = pagerState.currentPage > 0) {
        goToPage(pagerState.currentPage - 1)
    }

    val isAnyLlmInstalled = installedLlmIds.isNotEmpty() || activeLlmId != null
    val defaultSttSpec = VoiceModelCatalog.sttModels.first()
    val defaultTtsSpec = VoiceModelCatalog.ttsModels.first()
    val sttInstalled = VoiceModelCatalog.sttModels.any { voiceDownloadManager.isModelInstalled(it) }
    val ttsInstalled = VoiceModelCatalog.ttsModels.any { voiceDownloadManager.isModelInstalled(it) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Top Header: Back + Step Dots + Skip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (pagerState.currentPage > 0) {
                IconButton(
                    onClick = { goToPage(pagerState.currentPage - 1) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PyTextPrimary
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(40.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalSteps) { index ->
                    val active = index == pagerState.currentPage
                    val passed = index < pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 22.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active -> PySignalOrange
                                    passed -> PyAccentText
                                    else -> PySurfaceBorder
                                }
                            )
                    )
                }
            }

            if (pagerState.currentPage < 4) {
                TextButton(onClick = { goToPage(4) }) {
                    Text(
                        text = "SKIP",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyTextSecondary
                    )
                }
            } else {
                Text(
                    text = "${pagerState.currentPage + 1}/$totalSteps",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyTextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> WelcomeStep(
                    onGetStarted = { goToPage(1) },
                    onAlreadyKnowPython = {
                        selectedSkill = "Know the basics"
                        onUpdatePrefs { it.copy(skillLevel = "Know the basics") }
                        goToPage(1)
                    }
                )

                1 -> HowItWorksStep(
                    onContinue = { goToPage(2) }
                )

                2 -> OfflineLearningStep(
                    hasLocalAiInstalled = isAnyLlmInstalled,
                    onSetupLearning = { goToPage(3) }
                )

                3 -> ModelDownloadCenterStep(
                    llmRecommendations = llmRecommendations,
                    llmProgressMap = llmProgressMap,
                    installedLlmIds = installedLlmIds,
                    activeLlmId = activeLlmId,
                    voiceDownloadManager = voiceDownloadManager,
                    availableStorageBytes = availableStorageBytes,
                    defaultSttSpec = defaultSttSpec,
                    defaultTtsSpec = defaultTtsSpec,
                    onDownloadLlm = onDownloadLlm,
                    onPauseLlm = onPauseLlm,
                    onCancelLlm = onCancelLlm,
                    onActivateLlm = onActivateLlm,
                    onDownloadVoiceModel = onDownloadVoiceModel,
                    onPauseVoiceModel = onPauseVoiceModel,
                    onCancelVoiceModel = onCancelVoiceModel,
                    onDeleteVoiceModel = onDeleteVoiceModel,
                    onActivateVoiceModel = onActivateVoiceModel,
                    onContinue = { goToPage(4) }
                )

                4 -> PersonalizeLearningStep(
                    studentName = studentName,
                    selectedSkill = selectedSkill,
                    selectedGoal = selectedGoal,
                    selectedDailyMinutes = selectedDailyMinutes,
                    onNameChange = {
                        studentName = it
                        onUpdatePrefs { p -> p.copy(userName = it) }
                    },
                    onSelectSkill = {
                        selectedSkill = it
                        onUpdatePrefs { p -> p.copy(skillLevel = it) }
                    },
                    onSelectGoal = {
                        selectedGoal = it
                        onUpdatePrefs { p -> p.copy(learningGoal = it) }
                    },
                    onSelectDailyMinutes = {
                        selectedDailyMinutes = it
                        onUpdatePrefs { p -> p.copy(dailyGoalMinutes = it) }
                    },
                    onContinue = { goToPage(5) }
                )

                5 -> ReadyToLearnStep(
                    studentName = studentName,
                    skillLevel = selectedSkill,
                    learningGoal = selectedGoal,
                    dailyMinutes = selectedDailyMinutes,
                    isLlmInstalled = isAnyLlmInstalled,
                    isSttInstalled = sttInstalled,
                    isTtsInstalled = ttsInstalled,
                    onStartLearning = {
                        onCompleteOnboarding(studentName.trim(), selectedSkill, selectedGoal, selectedDailyMinutes)
                    }
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    onGetStarted: () -> Unit,
    onAlreadyKnowPython: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            PyMentorLogoMark(size = 64.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Welcome to PyMentor AI",
                style = PyTypography.headlineLarge,
                color = PyTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your personal AI programming mentor.",
                style = PyTypography.titleMedium,
                color = PyAccentText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Learn Python step by step, practice real coding, solve challenges, and ask AI whenever you get stuck.",
                style = PyTypography.bodyMedium,
                color = PyTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureHighlightRow(Icons.Default.School, "Learn Python from the basics.")
                FeatureHighlightRow(Icons.Default.CheckCircleOutline, "Practice with daily challenges.")
                FeatureHighlightRow(Icons.Default.Code, "Code and run Python directly on your phone.")
                FeatureHighlightRow(Icons.Default.Psychology, "Get help from your AI mentor.")
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PyButton(
                text = "GET STARTED",
                onClick = onGetStarted,
                modifier = Modifier.fillMaxWidth()
            )
            PyButton(
                text = "I already know Python",
                onClick = onAlreadyKnowPython,
                isPrimary = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FeatureHighlightRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PyAccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = PyAccentText, modifier = Modifier.size(18.dp))
        }
        Text(text = text, style = PyTypography.bodyLarge, color = PyTextPrimary)
    }
}

@Composable
private fun HowItWorksStep(onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "How PyMentor Works",
                style = PyTypography.headlineMedium,
                color = PyTextPrimary
            )
            // Visual flow bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp))
                    .background(PyAccentContainer)
                    .border(1.dp, PyAccentText.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("LEARN", "PRACTICE", "CODE", "AI", "MASTER").forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyAccentText
                    )
                    if (idx < 4) {
                        Text("→", color = PyTextSecondary, fontSize = 12.sp)
                    }
                }
            }

            WorkflowStepCard("1. LEARN", "Understand one concept at a time.", "Short lessons with beginner-friendly explanations and examples.")
            WorkflowStepCard("2. PRACTICE", "Test what you learned.", "Complete quizzes, exercises, and coding challenges.")
            WorkflowStepCard("3. CODE", "Write real Python.", "Use the built-in Python IDE to write and execute code directly on your phone.")
            WorkflowStepCard("4. AI MENTOR", "Never get stuck alone.", "Ask the AI mentor to explain code, give hints, debug errors, and teach concepts.")
            WorkflowStepCard("5. MASTER", "Build your skills every day.", "Complete missions, pass assessments, and earn CodeSec Python certificates.")

            DemoCertificatesShowcase()
        }

        Spacer(modifier = Modifier.height(16.dp))
        PyButton(
            text = "CONTINUE",
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DemoCertificatesShowcase() {
    val context = LocalContext.current
    val demoCerts = remember {
        listOf(
            Certificate(
                id = "demo_beg",
                certificateCode = "CODESEC-PY-BEG-2026-DEMO01",
                userId = "demo",
                studentName = "Your Name",
                level = CertificationLevel.PYTHON_BEGINNER,
                issueDate = System.currentTimeMillis(),
                finalScore = 92,
                completedLessons = 18,
                completedTasks = 12,
                completedProjects = 1
            ),
            Certificate(
                id = "demo_int",
                certificateCode = "CODESEC-PY-INT-2026-DEMO02",
                userId = "demo",
                studentName = "Your Name",
                level = CertificationLevel.PYTHON_INTERMEDIATE,
                issueDate = System.currentTimeMillis(),
                finalScore = 90,
                completedLessons = 10,
                completedTasks = 10,
                completedProjects = 2
            ),
            Certificate(
                id = "demo_adv",
                certificateCode = "CODESEC-PY-ADV-2026-DEMO03",
                userId = "demo",
                studentName = "Your Name",
                level = CertificationLevel.PYTHON_ADVANCED,
                issueDate = System.currentTimeMillis(),
                finalScore = 95,
                completedLessons = 9,
                completedTasks = 8,
                completedProjects = 3
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "CODESEC CERTIFICATES YOU CAN EARN",
            style = PySectionHeaderStyle,
            color = PyAccentText
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(demoCerts, key = { it.id }) { cert ->
                var bmp by remember(cert.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
                LaunchedEffect(cert.id) {
                    bmp = withContext(Dispatchers.IO) {
                        CertificateRenderer.renderPreviewBitmap(context, cert, width = 842, height = 595)
                    }
                }
                Column(
                    modifier = Modifier
                        .width(230.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PyCardBackground)
                        .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bmp?.let { b ->
                        Image(
                            bitmap = b.asImageBitmap(),
                            contentDescription = "${cert.level.title} sample",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(842f / 595f)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(6.dp))
                        )
                    }
                    Text(
                        text = cert.level.title,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PyTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepCard(title: String, headline: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(text = title, style = PySectionHeaderStyle, color = PyAccentText)
        Text(text = headline, style = PyTypography.titleMedium, color = PyTextPrimary)
        Text(text = body, style = PyTypography.bodyMedium, color = PyTextSecondary)
    }
}

@Composable
private fun OfflineLearningStep(
    hasLocalAiInstalled: Boolean,
    onSetupLearning: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "Learn anywhere. Even offline.",
                style = PyTypography.headlineMedium,
                color = PyTextPrimary
            )
            Text(
                text = "PyMentor includes an offline Python environment and downloadable learning resources, so you can continue learning without an internet connection.",
                style = PyTypography.bodyMedium,
                color = PyTextSecondary
            )

            // WORKS OFFLINE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PyStatusSuccess.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("WORKS OFFLINE", style = PySectionHeaderStyle, color = PyStatusSuccess)
                listOf(
                    "Python lessons downloaded to the device (37 lessons).",
                    "Built-in Python 3.12 runtime.",
                    "Code editor & running Python programs.",
                    "Practice tasks, saved progress & daily missions.",
                    if (hasLocalAiInstalled) "Local AI & voice models (installed and offline-capable)."
                    else "Previously downloaded local AI & voice models."
                ).forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = PyStatusSuccess, modifier = Modifier.size(16.dp))
                        Text(item, style = PyTypography.bodyMedium, color = PyTextPrimary)
                    }
                }
            }

            // REQUIRES INTERNET
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("REQUIRES INTERNET", style = PySectionHeaderStyle, color = PyStatusWarning)
                listOf(
                    "Initial AI & voice model downloads.",
                    "Online updates."
                ).forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, tint = PyStatusWarning, modifier = Modifier.size(16.dp))
                        Text(item, style = PyTypography.bodyMedium, color = PyTextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        PyButton(
            text = "SET UP MY LEARNING",
            onClick = onSetupLearning,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ModelDownloadCenterStep(
    llmRecommendations: List<ModelRecommendation>,
    llmProgressMap: Map<String, DownloadProgress>,
    installedLlmIds: Set<String>,
    activeLlmId: String?,
    voiceDownloadManager: VoiceModelDownloadManager,
    availableStorageBytes: Long,
    defaultSttSpec: VoiceModelSpec,
    defaultTtsSpec: VoiceModelSpec,
    onDownloadLlm: (ModelInfo) -> Unit,
    onPauseLlm: (String) -> Unit,
    onCancelLlm: (String) -> Unit,
    onActivateLlm: (ModelInfo) -> Unit,
    onDownloadVoiceModel: (VoiceModelSpec) -> Unit,
    onPauseVoiceModel: (String) -> Unit,
    onCancelVoiceModel: (String) -> Unit,
    onDeleteVoiceModel: (String) -> Unit,
    onActivateVoiceModel: (VoiceModelSpec) -> Unit,
    onContinue: () -> Unit
) {
    val estimatedVoiceBytes = defaultSttSpec.downloadSizeBytes + defaultTtsSpec.downloadSizeBytes

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "AI Model Download Center",
            style = PyTypography.headlineMedium,
            color = PyTextPrimary
        )
        Text(
            text = "Optional models run 100% locally on your phone. You can skip any download and install later in Settings.",
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )

        // Required Runtime Status (Already Bundled)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PyCardBackground)
                .border(1.dp, PyStatusSuccess.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("REQUIRED (BUNDLED)", style = PySectionHeaderStyle, color = PyStatusSuccess)
            Text("• Python 3.12 Runtime — Already installed", style = PyTypography.bodyMedium, color = PyTextPrimary)
            Text("• Core Curriculum (37 lessons) — Already installed", style = PyTypography.bodyMedium, color = PyTextPrimary)
        }

        // Storage Summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PyCardBackground)
                .border(1.dp, PySurfaceBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("STORAGE SUMMARY", style = PySectionHeaderStyle, color = PyAccentText)
            StorageRow("Voice Recognition (${defaultSttSpec.name})", Formatters.formatBytes(defaultSttSpec.downloadSizeBytes))
            StorageRow("AI Voice (${defaultTtsSpec.name})", Formatters.formatBytes(defaultTtsSpec.downloadSizeBytes))
            StorageRow("Estimated Voice Total", Formatters.formatBytes(estimatedVoiceBytes))
            StorageRow(
                "Available Device Storage",
                Formatters.formatBytes(availableStorageBytes),
                highlight = availableStorageBytes >= estimatedVoiceBytes
            )
        }

        // B. Voice Recognition — Optional
        Text("TALK TO YOUR AI MENTOR (OPTIONAL)", style = PySectionHeaderStyle, color = PyAccentText)
        VoiceModelCatalog.sttModels.take(2).forEach { spec ->
            val progress by voiceDownloadManager.getProgress(spec.id).collectAsState()
            OnboardingVoiceModelCard(
                spec = spec,
                progress = progress,
                hasEnoughStorage = availableStorageBytes >= spec.downloadSizeBytes + spec.estimatedInstalledSizeBytes,
                onDownload = { onDownloadVoiceModel(spec) },
                onPause = { onPauseVoiceModel(spec.id) },
                onCancel = { onCancelVoiceModel(spec.id) },
                onDelete = { onDeleteVoiceModel(spec.id) },
                onActivate = { onActivateVoiceModel(spec) }
            )
        }

        // C. AI Voice — Optional
        Text("LET YOUR AI MENTOR SPEAK (OPTIONAL)", style = PySectionHeaderStyle, color = PyAccentText)
        VoiceModelCatalog.ttsModels.take(2).forEach { spec ->
            val progress by voiceDownloadManager.getProgress(spec.id).collectAsState()
            OnboardingVoiceModelCard(
                spec = spec,
                progress = progress,
                hasEnoughStorage = availableStorageBytes >= spec.downloadSizeBytes + spec.estimatedInstalledSizeBytes,
                onDownload = { onDownloadVoiceModel(spec) },
                onPause = { onPauseVoiceModel(spec.id) },
                onCancel = { onCancelVoiceModel(spec.id) },
                onDelete = { onDeleteVoiceModel(spec.id) },
                onActivate = { onActivateVoiceModel(spec) }
            )
        }

        // D. Local AI Coding Model — Optional
        if (llmRecommendations.isNotEmpty()) {
            Text("LOCAL AI CODING MODEL (OPTIONAL)", style = PySectionHeaderStyle, color = PyAccentText)
            Text(
                text = "Run AI coding assistance locally on your phone.",
                style = PyTypography.bodyMedium,
                color = PyTextSecondary
            )
            llmRecommendations.take(2).forEach { rec ->
                val model = rec.model
                val prog = llmProgressMap[model.id] ?: DownloadProgress(model.id, DownloadStatus.IDLE)
                val isInstalled = installedLlmIds.contains(model.id) || prog.status == DownloadStatus.COMPLETE
                val isActive = activeLlmId == model.id
                OnboardingLlmCard(
                    rec = rec,
                    progress = prog,
                    isInstalled = isInstalled,
                    isActive = isActive,
                    hasEnoughStorage = availableStorageBytes >= model.size_bytes,
                    onDownload = { onDownloadLlm(model) },
                    onPause = { onPauseLlm(model.id) },
                    onCancel = { onCancelLlm(model.id) },
                    onActivate = { onActivateLlm(model) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        PyButton(
            text = "CONTINUE",
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Download later in Settings",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = PyTextSecondary
            )
        }
    }
}

@Composable
private fun StorageRow(label: String, value: String, highlight: Boolean? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = PyTypography.bodyMedium, color = PyTextSecondary, modifier = Modifier.weight(1f))
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = when (highlight) {
                true -> PyStatusSuccess
                false -> PyStatusError
                null -> PyTextPrimary
            }
        )
    }
}

@Composable
private fun OnboardingVoiceModelCard(
    spec: VoiceModelSpec,
    progress: com.pymentor.ai.voice.api.VoiceModelDownloadProgress,
    hasEnoughStorage: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onActivate: () -> Unit
) {
    val isInstalled = progress.status == VoiceModelInstallStatus.INSTALLED
    val isBusy = progress.status == VoiceModelInstallStatus.CONNECTING ||
        progress.status == VoiceModelInstallStatus.DOWNLOADING ||
        progress.status == VoiceModelInstallStatus.EXTRACTING

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, if (isInstalled) PyStatusSuccess.copy(alpha = 0.5f) else PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(spec.name, style = PyTypography.titleMedium, color = PyTextPrimary)
                Text(
                    "${spec.language.uppercase()} • ${Formatters.formatBytes(spec.downloadSizeBytes)} • ${spec.qualityLabel}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyTextSecondary
                )
            }
            if (isInstalled) {
                PyBadge(text = "INSTALLED", color = PyStatusSuccess)
            } else if (spec.isDefaultRecommended) {
                PyBadge(text = "RECOMMENDED", color = PyAccentText, backgroundColor = PyAccentContainer)
            }
        }

        if (isBusy || progress.status == VoiceModelInstallStatus.PAUSED) {
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = PySignalOrange,
                trackColor = PySurfaceBorder
            )
            Text(
                text = when (progress.status) {
                    VoiceModelInstallStatus.CONNECTING -> "Connecting..."
                    VoiceModelInstallStatus.EXTRACTING -> "Verifying & installing..."
                    VoiceModelInstallStatus.PAUSED -> "Paused (${(progress.progressFraction * 100).toInt()}%)"
                    else -> "${Formatters.formatBytes(progress.downloadedBytes)} / ${Formatters.formatBytes(progress.totalBytes)}"
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = PyAccentText
            )
        }

        if (!hasEnoughStorage && !isInstalled) {
            Text(
                text = "Insufficient storage space.",
                style = PyTypography.labelSmall,
                color = PyStatusError
            )
        }

        if (progress.status == VoiceModelInstallStatus.FAILED && !progress.errorMessage.isNullOrBlank()) {
            Text(progress.errorMessage!!, style = PyTypography.labelSmall, color = PyStatusError)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (progress.status) {
                VoiceModelInstallStatus.NOT_INSTALLED -> PyButton(
                    text = "Download",
                    onClick = onDownload,
                    enabled = hasEnoughStorage,
                    isPrimary = true,
                    modifier = Modifier.weight(1f)
                )
                VoiceModelInstallStatus.FAILED -> {
                    PyButton("Retry", onClick = onDownload, enabled = hasEnoughStorage, isPrimary = true, modifier = Modifier.weight(1f))
                    PyButton("Cancel", onClick = onCancel, isPrimary = false, modifier = Modifier.weight(1f))
                }
                VoiceModelInstallStatus.CONNECTING,
                VoiceModelInstallStatus.DOWNLOADING -> {
                    PyButton("Pause", onClick = onPause, isPrimary = false, modifier = Modifier.weight(1f))
                    PyButton("Cancel", onClick = onCancel, isPrimary = false, modifier = Modifier.weight(1f))
                }
                VoiceModelInstallStatus.EXTRACTING -> {
                    PyButton("Installing...", onClick = {}, enabled = false, isPrimary = false, modifier = Modifier.weight(1f))
                }
                VoiceModelInstallStatus.PAUSED -> {
                    PyButton("Resume", onClick = onDownload, isPrimary = true, modifier = Modifier.weight(1f))
                    PyButton("Cancel", onClick = onCancel, isPrimary = false, modifier = Modifier.weight(1f))
                }
                VoiceModelInstallStatus.INSTALLED -> {
                    PyButton("Use Model", onClick = onActivate, isPrimary = false, modifier = Modifier.weight(1f))
                    PyButton("Remove", onClick = onDelete, isPrimary = false, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun OnboardingLlmCard(
    rec: ModelRecommendation,
    progress: DownloadProgress,
    isInstalled: Boolean,
    isActive: Boolean,
    hasEnoughStorage: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onActivate: () -> Unit
) {
    val model = rec.model
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PyCardBackground)
            .border(1.dp, if (isActive) PySignalOrange else PySurfaceBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(model.name, style = PyTypography.titleMedium, color = PyTextPrimary)
                Text(
                    "${model.parameters} • ${model.quantization} • ${Formatters.formatBytes(model.size_bytes)} • RAM: ${Formatters.formatBytes(model.minimum_ram_bytes)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyTextSecondary
                )
            }
            PyBadge(
                text = if (isInstalled) "INSTALLED" else rec.status.label,
                color = if (isInstalled) PyStatusSuccess else PyAccentText,
                backgroundColor = if (isInstalled) PyStatusSuccess.copy(alpha = 0.16f) else PyAccentContainer
            )
        }

        if (progress.status == DownloadStatus.DOWNLOADING || progress.status == DownloadStatus.CONNECTING) {
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = PySignalOrange,
                trackColor = PySurfaceBorder
            )
            Text(
                text = "${Formatters.formatBytes(progress.downloadedBytes)} / ${Formatters.formatBytes(progress.totalBytes)}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = PyAccentText
            )
        }

        if (!isInstalled && !hasEnoughStorage) {
            Text("Insufficient storage space.", style = PyTypography.labelSmall, color = PyStatusError)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                isActive -> PyButton("Active", onClick = {}, enabled = false, isPrimary = false, modifier = Modifier.weight(1f))
                isInstalled -> PyButton("Activate", onClick = onActivate, isPrimary = true, modifier = Modifier.weight(1f))
                progress.status == DownloadStatus.DOWNLOADING || progress.status == DownloadStatus.CONNECTING -> {
                    PyButton("Pause", onClick = onPause, isPrimary = false, modifier = Modifier.weight(1f))
                    PyButton("Cancel", onClick = onCancel, isPrimary = false, modifier = Modifier.weight(1f))
                }
                progress.status == DownloadStatus.FAILED -> {
                    PyButton("Retry", onClick = onDownload, enabled = hasEnoughStorage, isPrimary = true, modifier = Modifier.weight(1f))
                    PyButton("Cancel", onClick = onCancel, isPrimary = false, modifier = Modifier.weight(1f))
                }
                else -> PyButton(
                    text = if (progress.status == DownloadStatus.PAUSED) "Resume" else "Download",
                    onClick = onDownload,
                    enabled = hasEnoughStorage,
                    isPrimary = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PersonalizeLearningStep(
    studentName: String,
    selectedSkill: String,
    selectedGoal: String,
    selectedDailyMinutes: Int,
    onNameChange: (String) -> Unit,
    onSelectSkill: (String) -> Unit,
    onSelectGoal: (String) -> Unit,
    onSelectDailyMinutes: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val skills = listOf("Beginner", "Know the basics", "Intermediate")
    val goals = listOf(
        "Learn Python from scratch",
        "Build projects",
        "Automate tasks",
        "Learn programming for AI",
        "Prepare for interviews"
    )
    val dailyOptions = listOf(10, 15, 30, 45)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Personalize Your Learning", style = PyTypography.headlineMedium, color = PyTextPrimary)
            Text(
                "Add your name for certificates and choose your starting point. You can change these anytime in Settings.",
                style = PyTypography.bodyMedium,
                color = PyTextSecondary
            )

            // Student Name
            Text("YOUR NAME (FOR CERTIFICATES)", style = PySectionHeaderStyle, color = PyAccentText)
            OutlinedTextField(
                value = studentName,
                onValueChange = onNameChange,
                label = { Text("Full Name") },
                placeholder = { Text("Enter your name") },
                colors = pyOutlinedTextFieldColors(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Skill Level
            Text("SKILL LEVEL", style = PySectionHeaderStyle, color = PyAccentText)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                skills.forEach { skill ->
                    SelectionTile(
                        label = if (skill == "Beginner") "Complete beginner" else skill,
                        selected = selectedSkill.equals(skill, ignoreCase = true),
                        onClick = { onSelectSkill(skill) }
                    )
                }
            }

            // Learning Goal
            Text("LEARNING GOAL", style = PySectionHeaderStyle, color = PyAccentText)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                goals.forEach { goal ->
                    SelectionTile(
                        label = goal,
                        selected = selectedGoal.equals(goal, ignoreCase = true),
                        onClick = { onSelectGoal(goal) }
                    )
                }
            }

            // Daily Goal
            Text("DAILY GOAL", style = PySectionHeaderStyle, color = PyAccentText)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dailyOptions.forEach { mins ->
                    val isSel = selectedDailyMinutes == mins
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) PySignalOrange else PyCardBackground)
                            .border(1.dp, if (isSel) PySignalOrange else PySurfaceBorder, RoundedCornerShape(10.dp))
                            .clickable { onSelectDailyMinutes(mins) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${mins}m",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isSel) PyOnAccent else PyTextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        PyButton(
            text = "CONTINUE",
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SelectionTile(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PyAccentContainer else PyCardBackground)
            .border(1.dp, if (selected) PySignalOrange else PySurfaceBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = PyTypography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) PyAccentText else PyTextPrimary
        )
        if (selected) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PyAccentText, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ReadyToLearnStep(
    studentName: String,
    skillLevel: String,
    learningGoal: String,
    dailyMinutes: Int,
    isLlmInstalled: Boolean,
    isSttInstalled: Boolean,
    isTtsInstalled: Boolean,
    onStartLearning: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("You're ready to begin!", style = PyTypography.headlineLarge, color = PyTextPrimary)
            Text(
                "Your learning environment is ready. Let's start building your Python skills.",
                style = PyTypography.bodyMedium,
                color = PyTextSecondary
            )

            // Real Environment Checklist
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ENVIRONMENT CHECKLIST", style = PySectionHeaderStyle, color = PyAccentText)
                ChecklistRow("Python 3.12 runtime", "Ready", isReady = true)
                ChecklistRow("Lessons (37 offline)", "Ready", isReady = true)
                ChecklistRow("Coding environment", "Ready", isReady = true)
                ChecklistRow(
                    "AI mentor (LLM)",
                    if (isLlmInstalled) "Model installed" else "Not installed (Optional)",
                    isReady = isLlmInstalled
                )
                ChecklistRow(
                    "Voice recognition (STT)",
                    if (isSttInstalled) "Installed" else "Not installed (Optional)",
                    isReady = isSttInstalled
                )
                ChecklistRow(
                    "AI voice (TTS)",
                    if (isTtsInstalled) "Installed" else "Not installed (Optional)",
                    isReady = isTtsInstalled
                )
                ChecklistRow("Learning goal", "Configured", isReady = true)
            }

            // Summary Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PyCardBackground)
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("YOUR SETUP", style = PySectionHeaderStyle, color = PyAccentText)
                StorageRow("Student name", studentName.ifBlank { "Not set (add later in Settings)" })
                StorageRow("Skill level", skillLevel)
                StorageRow("Learning goal", learningGoal)
                StorageRow("Daily goal", "$dailyMinutes minutes")
                StorageRow("AI voice", if (isTtsInstalled) "Installed" else "Not installed (System fallback)")
                StorageRow("Offline learning", if (isLlmInstalled) "Full offline Python + AI" else "Offline Python + Lessons")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        PyButton(
            text = "START LEARNING",
            onClick = onStartLearning,
            icon = Icons.Default.PlayArrow,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ChecklistRow(label: String, status: String, isReady: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isReady) PyStatusSuccess else PyTextMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(label, style = PyTypography.bodyMedium, color = PyTextPrimary)
        }
        Text(
            text = status,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = if (isReady) PyStatusSuccess else PyTextSecondary
        )
    }
}
