package com.pymentor.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PyDarkColorScheme = darkColorScheme(
    primary = PyAccentBlue,
    onPrimary = PyBackground,
    primaryContainer = PySurfaceElevated,
    onPrimaryContainer = PyTextPrimary,
    secondary = PyAccentPurple,
    onSecondary = PyBackground,
    background = PyBackground,
    onBackground = PyTextPrimary,
    surface = PySurfaceDark,
    onSurface = PyTextPrimary,
    surfaceVariant = PySurfaceElevated,
    onSurfaceVariant = PyTextSecondary,
    outline = PyBorderSubtle,
    error = PyAccentRed,
    onError = PyBackground
)

@Composable
fun PyMentorTheme(
    darkTheme: Boolean = true, // Dark-first default
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PyDarkColorScheme,
        typography = PyTypography,
        shapes = PyShapes,
        content = content
    )
}
