package com.pymentor.ai.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// PyMentor AI — Industrial Developer Workstation Color System
// =============================================================================

// Backgrounds
val PyBackground = Color(0xFF171717)
val PyBackgroundSecondary = Color(0xFF1B1B1B)
val PyCardBackground = Color(0xFF202020)
val PyCardElevated = Color(0xFF252525)
val PySurfaceBorder = Color(0xFF333333)
val PySurfaceBorderSubtle = Color(0xFF2A2A2A)
val PyTerminalSurface = Color(0xFF101010)

// Accents (Use Signal Orange sparingly for meaningful emphasis)
val PySignalOrange = Color(0xFFFF5A36)
val PySoftAmber = Color(0xFFF4A261)
val PyMutedOrange = Color(0xFF9D482F)

// Text
val PyTextPrimary = Color(0xFFE8E6E0)
val PyTextSecondary = Color(0xFFA4A29B)
val PyTextMuted = Color(0xFF6D6D6D)

// Status
val PyStatusSuccess = Color(0xFFA5C98A)
val PyStatusWarning = Color(0xFFE8A45A)
val PyStatusError = Color(0xFFFF634D)
val PyStatusInfo = Color(0xFF8DA9C4)

// Dot-matrix visualization colors
val PyDotActive = Color(0xFFE8E6E0)
val PyDotInactive = Color(0xFF333333)
val PyDotAccent = Color(0xFFFF5A36)

// Code Syntax Colors (warm industrial high-contrast)
val PySyntaxKeyword = Color(0xFFFF5A36)
val PySyntaxFunction = Color(0xFFF4A261)
val PySyntaxString = Color(0xFFA5C98A)
val PySyntaxNumber = Color(0xFF8DA9C4)
val PySyntaxComment = Color(0xFF6D6D6D)
val PySyntaxOperator = Color(0xFFE8E6E0)

// Semantic aliases for backward compatibility with existing components
val PySurfaceDark = PyCardBackground
val PySurfaceElevated = PyCardElevated
val PyBorderSubtle = PySurfaceBorder
val PyBorderFocus = PySignalOrange
val PyAccentBlue = PySignalOrange
val PyAccentGreen = PyStatusSuccess
val PyAccentAmber = PyStatusWarning
val PyAccentRed = PyStatusError
val PyAccentPurple = PySoftAmber
