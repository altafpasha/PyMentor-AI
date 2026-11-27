package com.pymentor.ai.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemeContrastTest {

    private fun relativeLuminance(c: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun lightAndDarkPalettesMeetWcagContrastForAllAccents() {
        val accents = listOf("ORANGE", "AMBER", "BLUE", "GREEN")
        for (isDark in listOf(false, true)) {
            for (accent in accents) {
                applyPyMentorPalette(isDark = isDark, accentKey = accent)
                val modeLabel = if (isDark) "Dark/$accent" else "Light/$accent"

                assertTrue(
                    "$modeLabel primary text on card",
                    contrastRatio(PyTextPrimary, PyCardBackground) >= 4.5
                )
                assertTrue(
                    "$modeLabel secondary text on card",
                    contrastRatio(PyTextSecondary, PyCardBackground) >= 4.5
                )
                assertTrue(
                    "$modeLabel muted text on background",
                    contrastRatio(PyTextMuted, PyBackground) >= 4.2
                )
                assertTrue(
                    "$modeLabel accent text on card",
                    contrastRatio(PyAccentText, PyCardBackground) >= 4.5
                )
                assertTrue(
                    "$modeLabel accent text on accent container",
                    contrastRatio(PyAccentText, PyAccentContainer) >= 4.5
                )
                assertTrue(
                    "$modeLabel disabled text on disabled bg",
                    contrastRatio(PyDisabledText, PyDisabledBackground) >= 3.5
                )
                assertTrue(
                    "$modeLabel onAccent on primary button",
                    contrastRatio(PyOnAccent, PySignalOrange) >= 4.5
                )
                assertTrue(
                    "$modeLabel terminal text on terminal surface",
                    contrastRatio(PyTextPrimary, PyTerminalSurface) >= 4.5
                )
            }
        }
    }
}
