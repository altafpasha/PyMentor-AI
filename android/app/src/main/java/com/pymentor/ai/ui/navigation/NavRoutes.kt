package com.pymentor.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Home : Screen("home", "HOME", Icons.Default.Home)
    object Learn : Screen("learn", "LEARN", Icons.Default.School)
    object Tasks : Screen("tasks", "TASKS", Icons.Default.CheckCircle)
    object IDE : Screen("ide", "CODE", Icons.Default.Code)
    object AI : Screen("ai", "AI", Icons.Default.Psychology)

    // Sub-screens
    object Models : Screen("models", "MODELS", Icons.Default.Download)
    object DeviceProfile : Screen("device_profile", "DEVICE", Icons.Default.Memory)
    object Projects : Screen("projects", "PROJECTS", Icons.Default.Folder)
    object Benchmark : Screen("benchmark", "BENCHMARK", Icons.Default.Speed)
    object Settings : Screen("settings", "SETTINGS", Icons.Default.Settings)
    object Voice : Screen("voice", "VOICE", Icons.Default.Mic)
    object VoiceModels : Screen("voice_models", "VOICE MODELS", Icons.Default.RecordVoiceOver)
    object Onboarding : Screen("onboarding", "ONBOARDING", Icons.Default.RocketLaunch)
    object Certificates : Screen("certificates", "CERTIFICATES", Icons.Default.WorkspacePremium)
    object CertificatePreview : Screen("certificate_preview", "PREVIEW", Icons.Default.Verified)
}

val BottomNavItems = listOf(
    Screen.Home,
    Screen.Learn,
    Screen.Tasks,
    Screen.IDE,
    Screen.AI
)
