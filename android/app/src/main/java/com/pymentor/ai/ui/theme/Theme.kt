package com.pymentor.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PyIndustrialColorScheme = darkColorScheme(
    primary = PySignalOrange,
    onPrimary = PyBackground,
    primaryContainer = PyMutedOrange,
    onPrimaryContainer = PyTextPrimary,
    secondary = PySoftAmber,
    onSecondary = PyBackground,
    secondaryContainer = PyCardElevated,
    onSecondaryContainer = PyTextPrimary,
    tertiary = PyStatusInfo,
    onTertiary = PyBackground,
    background = PyBackground,
    onBackground = PyTextPrimary,
    surface = PyCardBackground,
    onSurface = PyTextPrimary,
    surfaceVariant = PyCardElevated,
    onSurfaceVariant = PyTextSecondary,
    outline = PySurfaceBorder,
    outlineVariant = PySurfaceBorderSubtle,
    error = PyStatusError,
    onError = PyBackground
)

@Composable
fun PyMentorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PyIndustrialColorScheme,
        typography = PyTypography,
        shapes = PyShapes,
        content = content
    )
}
