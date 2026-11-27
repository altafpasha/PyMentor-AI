package com.pymentor.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

@Composable
fun PyMentorTheme(
    themeMode: String = "DARK",
    accentColorKey: String = "ORANGE",
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    applyPyMentorPalette(isDark = isDark, accentKey = accentColorKey)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = PySignalOrange,
            onPrimary = PyOnAccent,
            primaryContainer = PyAccentContainer,
            onPrimaryContainer = PyTextPrimary,
            secondary = PyAccentText,
            onSecondary = PyOnAccent,
            secondaryContainer = PyCardElevated,
            onSecondaryContainer = PyTextPrimary,
            tertiary = PyStatusInfo,
            onTertiary = PyOnAccent,
            background = PyBackground,
            onBackground = PyTextPrimary,
            surface = PyCardBackground,
            onSurface = PyTextPrimary,
            surfaceVariant = PyCardElevated,
            onSurfaceVariant = PyTextSecondary,
            outline = PySurfaceBorder,
            outlineVariant = PySurfaceBorderSubtle,
            error = PyStatusError,
            onError = PyOnAccent
        )
    } else {
        lightColorScheme(
            primary = PySignalOrange,
            onPrimary = PyOnAccent,
            primaryContainer = PyAccentContainer,
            onPrimaryContainer = PyAccentText,
            secondary = PyAccentText,
            onSecondary = Color.White,
            secondaryContainer = PyBackgroundSecondary,
            onSecondaryContainer = PyTextPrimary,
            tertiary = PyStatusInfo,
            onTertiary = Color.White,
            background = PyBackground,
            onBackground = PyTextPrimary,
            surface = PyCardBackground,
            onSurface = PyTextPrimary,
            surfaceVariant = PyBackgroundSecondary,
            onSurfaceVariant = PyTextSecondary,
            outline = PySurfaceBorder,
            outlineVariant = PySurfaceBorderSubtle,
            error = PyStatusError,
            onError = Color.White
        )
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * textScale.coerceIn(0.85f, 1.25f)
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PyTypography,
            shapes = PyShapes,
            content = content
        )
    }
}
