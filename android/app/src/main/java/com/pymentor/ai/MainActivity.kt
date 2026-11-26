package com.pymentor.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pymentor.ai.ui.navigation.BottomNavItems
import com.pymentor.ai.ui.navigation.Screen
import com.pymentor.ai.ui.theme.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PyMentorTheme {
                MainAppScaffold()
            }
        }
    }
}

@Composable
fun MainAppScaffold() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = PySurfaceDark,
                contentColor = PyTextPrimary,
                tonalElevation = 8.dp
            ) {
                BottomNavItems.forEach { screen ->
                    val selected = currentRoute == screen.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(Screen.Home.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PyAccentBlue,
                            selectedTextColor = PyAccentBlue,
                            indicatorColor = PySurfaceElevated,
                            unselectedIconColor = PyTextSecondary,
                            unselectedTextColor = PyTextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .background(PyBackground)
                .padding(innerPadding)
        ) {
            composable(Screen.Home.route) {
                HomeScreen(onNavigate = { navController.navigate(it) })
            }
            composable(Screen.Learn.route) {
                PlaceholderScreen(title = "Python Curriculum", subtitle = "15 levels of offline interactive learning.")
            }
            composable(Screen.Tasks.route) {
                PlaceholderScreen(title = "Coding Challenges", subtitle = "Hands-on coding exercises with instant verification.")
            }
            composable(Screen.IDE.route) {
                PlaceholderScreen(title = "Mobile IDE & Terminal", subtitle = "Offline Python workspace with syntax highlighting.")
            }
            composable(Screen.AI.route) {
                PlaceholderScreen(title = "AI Tutor & Chat", subtitle = "On-device private mentor powered by local LLM.")
            }
            composable(Screen.Models.route) {
                PlaceholderScreen(title = "Local Models Catalog", subtitle = "Download and manage GGUF models for your device.")
            }
            composable(Screen.DeviceProfile.route) {
                PlaceholderScreen(title = "Hardware Profiler", subtitle = "Inspect SoC, RAM, Vulkan, and thermal status.")
            }
            composable(Screen.Settings.route) {
                PlaceholderScreen(title = "Settings & Privacy", subtitle = "100% offline configuration.")
            }
        }
    }
}

@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "PyMentor AI",
            style = PyTypography.displayLarge,
            color = PyTextPrimary
        )
        Text(
            text = "Offline Python IDE & AI Tutor",
            style = PyTypography.bodyMedium,
            color = PyTextSecondary
        )
        Spacer(modifier = Modifier.height(24.dp))
        // Placeholder preview cards
        com.pymentor.ai.ui.components.PyCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Welcome to PyMentor",
                style = PyTypography.titleMedium,
                color = PyTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Local LLM inference, Python runtime, and curriculum ready without cloud dependency.",
                style = PyTypography.bodyMedium
            )
        }
    }
}

@Composable
fun PlaceholderScreen(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(text = title, style = PyTypography.headlineMedium, color = PyTextPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = subtitle, style = PyTypography.bodyMedium, color = PyTextSecondary)
    }
}
