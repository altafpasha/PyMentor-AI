package com.pymentor.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Home : Screen("home", "Home", Icons.Default.Home)
    object Learn : Screen("learn", "Learn", Icons.Default.School)
    object Tasks : Screen("tasks", "Tasks", Icons.Default.Code)
    object IDE : Screen("ide", "IDE", Icons.Default.Terminal)
    object AI : Screen("ai", "AI Tutor", Icons.Default.Psychology)
    
    // Sub-screens
    object Models : Screen("models", "Models", Icons.Default.Download)
    object DeviceProfile : Screen("device_profile", "Device", Icons.Default.Memory)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

val BottomNavItems = listOf(
    Screen.Home,
    Screen.Learn,
    Screen.Tasks,
    Screen.IDE,
    Screen.AI
)
