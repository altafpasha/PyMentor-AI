package com.pymentor.ai.core.model

import java.security.SecureRandom
import java.util.Calendar

object CertificateIdGenerator {

    private val secureRandom = SecureRandom()

    fun generateCode(
        level: CertificationLevel,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val year = cal.get(Calendar.YEAR)
        val suffix = buildString(6) {
            repeat(6) {
                append(Integer.toHexString(secureRandom.nextInt(16)).uppercase())
            }
        }
        return "CODESEC-PY-${level.codePrefix}-$year-$suffix"
    }

    fun sanitizeFileNamePart(name: String): String {
        val cleaned = name.trim()
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
        return cleaned.ifEmpty { "Student" }
    }

    fun buildPdfFileName(level: CertificationLevel, studentName: String): String {
        val levelLabel = when (level) {
            CertificationLevel.PYTHON_BEGINNER -> "Python_Beginner"
            CertificationLevel.PYTHON_INTERMEDIATE -> "Python_Intermediate"
            CertificationLevel.PYTHON_ADVANCED -> "Python_Advanced"
        }
        return "PyMentor_${levelLabel}_${sanitizeFileNamePart(studentName)}.pdf"
    }
}
