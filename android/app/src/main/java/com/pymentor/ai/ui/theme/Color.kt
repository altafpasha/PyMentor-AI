package com.pymentor.ai.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// =============================================================================
// PyMentor AI — Centralized Light / Dark + Accent Color System
// Designed for WCAG AA contrast in both Light and Dark themes.
// =============================================================================

// Backgrounds
var PyBackground by mutableStateOf(Color(0xFF151515))
    private set
var PyBackgroundSecondary by mutableStateOf(Color(0xFF292929))
    private set
var PyCardBackground by mutableStateOf(Color(0xFF202020))
    private set
var PyCardElevated by mutableStateOf(Color(0xFF303030))
    private set
var PySurfaceBorder by mutableStateOf(Color(0xFF3A3A3A))
    private set
var PySurfaceBorderSubtle by mutableStateOf(Color(0xFF303030))
    private set
var PyDivider by mutableStateOf(Color(0xFF303030))
    private set
var PyTerminalSurface by mutableStateOf(Color(0xFF101010))
    private set
var PyInputBackground by mutableStateOf(Color(0xFF242424))
    private set
var PyInputBorder by mutableStateOf(Color(0xFF3A3A3A))
    private set

// Accents (Signal Orange default)
var PySignalOrange by mutableStateOf(Color(0xFFFF633E))
    private set
var PySoftAmber by mutableStateOf(Color(0xFFFF8B69))
    private set
var PyMutedOrange by mutableStateOf(Color(0xFF9D482F))
    private set
var PyAccentText by mutableStateOf(Color(0xFFFF8B69))
    private set
var PyAccentContainer by mutableStateOf(Color(0xFF3B2118))
    private set
var PyOnAccent by mutableStateOf(Color(0xFF151515))
    private set

// Disabled states (explicitly readable, never invisible)
var PyDisabledBackground by mutableStateOf(Color(0xFF2A2A2A))
    private set
var PyDisabledText by mutableStateOf(Color(0xFF9A9A9A))
    private set
var PyDisabledBorder by mutableStateOf(Color(0xFF424242))
    private set

// Text
var PyTextPrimary by mutableStateOf(Color(0xFFF5F5F5))
    private set
var PyTextSecondary by mutableStateOf(Color(0xFFC4C4C4))
    private set
var PyTextMuted by mutableStateOf(Color(0xFFA0A0A0))
    private set

// Status
var PyStatusSuccess by mutableStateOf(Color(0xFFA5C98A))
    private set
var PyStatusWarning by mutableStateOf(Color(0xFFE8A45A))
    private set
var PyStatusError by mutableStateOf(Color(0xFFFF634D))
    private set
var PyStatusInfo by mutableStateOf(Color(0xFF8DA9C4))
    private set

// Dot-matrix visualization colors
var PyDotActive by mutableStateOf(Color(0xFFF5F5F5))
    private set
var PyDotInactive by mutableStateOf(Color(0xFF3A3A3A))
    private set
var PyDotAccent by mutableStateOf(Color(0xFFFF633E))
    private set

// Code Syntax Colors
var PySyntaxKeyword by mutableStateOf(Color(0xFFFF633E))
    private set
var PySyntaxFunction by mutableStateOf(Color(0xFFFFB26B))
    private set
var PySyntaxString by mutableStateOf(Color(0xFFA5C98A))
    private set
var PySyntaxNumber by mutableStateOf(Color(0xFF8DA9C4))
    private set
var PySyntaxComment by mutableStateOf(Color(0xFFA0A0A0))
    private set
var PySyntaxOperator by mutableStateOf(Color(0xFFF5F5F5))
    private set

// Semantic aliases
val PySurfaceDark: Color get() = PyCardBackground
val PySurfaceElevated: Color get() = PyCardElevated
val PyBorderSubtle: Color get() = PySurfaceBorder
val PyBorderFocus: Color get() = PySignalOrange
val PyAccentBlue: Color get() = PySignalOrange
val PyAccentGreen: Color get() = PyStatusSuccess
val PyAccentAmber: Color get() = PyAccentText
val PyAccentRed: Color get() = PyStatusError
val PyAccentPurple: Color get() = PyAccentText

fun applyPyMentorPalette(isDark: Boolean, accentKey: String) {
    val key = accentKey.uppercase()

    if (isDark) {
        val (accent, accentText, mutedAccent, container) = when (key) {
            "AMBER" -> listOf(Color(0xFFF4A261), Color(0xFFFFC07F), Color(0xFF8F5D34), Color(0xFF3A2B18))
            "BLUE" -> listOf(Color(0xFF4EA8DE), Color(0xFF90D5FF), Color(0xFF285C7A), Color(0xFF172D3B))
            "GREEN" -> listOf(Color(0xFF52B788), Color(0xFF8CE0B8), Color(0xFF2D6A4F), Color(0xFF163327))
            else -> listOf(Color(0xFFFF633E), Color(0xFFFF8B69), Color(0xFF9D482F), Color(0xFF3B2118))
        }
        PySignalOrange = accent
        PySoftAmber = accentText
        PyMutedOrange = mutedAccent
        PyAccentText = accentText
        PyAccentContainer = container
        PyOnAccent = Color(0xFF151515)
        PyDotAccent = accent
        PySyntaxKeyword = accent
        PySyntaxFunction = accentText

        PyBackground = Color(0xFF151515)
        PyBackgroundSecondary = Color(0xFF292929)
        PyCardBackground = Color(0xFF202020)
        PyCardElevated = Color(0xFF303030)
        PySurfaceBorder = Color(0xFF3A3A3A)
        PySurfaceBorderSubtle = Color(0xFF303030)
        PyDivider = Color(0xFF303030)
        PyTerminalSurface = Color(0xFF101010)
        PyInputBackground = Color(0xFF242424)
        PyInputBorder = Color(0xFF424242)
        PyDisabledBackground = Color(0xFF2A2A2A)
        PyDisabledText = Color(0xFF9A9A9A)
        PyDisabledBorder = Color(0xFF424242)
        PyTextPrimary = Color(0xFFF5F5F5)
        PyTextSecondary = Color(0xFFC4C4C4)
        PyTextMuted = Color(0xFFA0A0A0)
        PyStatusSuccess = Color(0xFFA5C98A)
        PyStatusWarning = Color(0xFFE8A45A)
        PyStatusError = Color(0xFFFF634D)
        PyStatusInfo = Color(0xFF8DA9C4)
        PyDotActive = Color(0xFFF5F5F5)
        PyDotInactive = Color(0xFF3A3A3A)
        PySyntaxString = Color(0xFFA5C98A)
        PySyntaxNumber = Color(0xFF8DA9C4)
        PySyntaxComment = Color(0xFFA0A0A0)
        PySyntaxOperator = Color(0xFFF5F5F5)
    } else {
        val (accent, accentText, mutedAccent, container) = when (key) {
            "AMBER" -> listOf(Color(0xFFB45309), Color(0xFF9A4E00), Color(0xFFB45309), Color(0xFFFFF4E5))
            "BLUE" -> listOf(Color(0xFF0369A1), Color(0xFF035E91), Color(0xFF0369A1), Color(0xFFE8F5FE))
            "GREEN" -> listOf(Color(0xFF15803D), Color(0xFF145E2F), Color(0xFF166534), Color(0xFFE9F8EE))
            else -> listOf(Color(0xFFD4401E), Color(0xFFC83F20), Color(0xFFC83F20), Color(0xFFFFF0E9))
        }
        PySignalOrange = accent
        PySoftAmber = accentText // Contrast-safe on light surfaces
        PyMutedOrange = mutedAccent
        PyAccentText = accentText
        PyAccentContainer = container
        PyOnAccent = Color.White
        PyDotAccent = accent
        PySyntaxKeyword = accentText
        PySyntaxFunction = Color(0xFF9A4E00)

        PyBackground = Color(0xFFF5F5F2)
        PyBackgroundSecondary = Color(0xFFECECE8)
        PyCardBackground = Color(0xFFFFFFFF)
        PyCardElevated = Color(0xFFF0F0EC)
        PySurfaceBorder = Color(0xFFDADADA)
        PySurfaceBorderSubtle = Color(0xFFE4E4DF)
        PyDivider = Color(0xFFE4E4DF)
        PyTerminalSurface = Color(0xFFF0F0EC)
        PyInputBackground = Color(0xFFFFFFFF)
        PyInputBorder = Color(0xFFC8C8C8)
        PyDisabledBackground = Color(0xFFE8E8E4)
        PyDisabledText = Color(0xFF757575)
        PyDisabledBorder = Color(0xFFC8C8C8)
        PyTextPrimary = Color(0xFF1C1C1C)
        PyTextSecondary = Color(0xFF5F6368)
        PyTextMuted = Color(0xFF757575)
        PyStatusSuccess = Color(0xFF1E6B28)
        PyStatusWarning = Color(0xFFA65600)
        PyStatusError = Color(0xFFC62828)
        PyStatusInfo = Color(0xFF1D5A8A)
        PyDotActive = Color(0xFF171717)
        PyDotInactive = Color(0xFFD7D7D2)
        PySyntaxString = Color(0xFF1E6B28)
        PySyntaxNumber = Color(0xFF1D5A8A)
        PySyntaxComment = Color(0xFF6E6E6A)
        PySyntaxOperator = Color(0xFF171717)
    }
}
