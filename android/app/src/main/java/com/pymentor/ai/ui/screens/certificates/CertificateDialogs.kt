package com.pymentor.ai.ui.screens.certificates

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.core.model.CertificationLevel
import com.pymentor.ai.core.model.LevelAssessmentCatalog
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.theme.*
import kotlin.math.sin

@Composable
fun CertificateUnlockDialog(
    certificate: Certificate,
    onViewCertificate: () -> Unit,
    onDownloadPdf: () -> Unit,
    onShare: () -> Unit,
    onContinueNextLevel: () -> Unit,
    onDismiss: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "confetti")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PyCardBackground)
                .border(1.5.dp, PySignalOrange, RoundedCornerShape(16.dp))
        ) {
            // Subtle celebratory particles
            Canvas(modifier = Modifier.matchParentSize()) {
                val colors = listOf(PySignalOrange, PyStatusSuccess, PyStatusInfo, PySoftAmber)
                for (i in 0 until 14) {
                    val x = (size.width / 15f) * (i + 1)
                    val y = ((size.height * 0.15f) + (i * 29f + phase * 35f)) % (size.height * 0.45f)
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = 0.28f),
                        radius = 4f + (i % 3) * 2f,
                        center = Offset(x + sin(phase + i) * 8f, y)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = PyTextSecondary)
                    }
                }

                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = PySignalOrange,
                    modifier = Modifier.size(52.dp)
                )

                Text(
                    text = "Certificate Unlocked!",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = certificate.studentName,
                    style = PyTypography.titleMedium,
                    color = PyAccentText,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${certificate.level.title} • Score: ${certificate.finalScore}%",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PyStatusSuccess,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Issued by CodeSec • ${certificate.certificateCode}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = PyTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                PyButton(
                    text = "View Certificate",
                    onClick = onViewCertificate,
                    isPrimary = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PyButton(
                        text = "Download PDF",
                        onClick = onDownloadPdf,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                    PyButton(
                        text = "Share",
                        onClick = onShare,
                        isPrimary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (certificate.level != CertificationLevel.PYTHON_ADVANCED) {
                    PyButton(
                        text = "Continue to Next Level",
                        onClick = onContinueNextLevel,
                        isPrimary = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun LevelAssessmentDialog(
    level: CertificationLevel,
    onSubmitScore: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val questions = remember(level) { LevelAssessmentCatalog.getQuestions(level) }
    val answers = remember(level) { mutableStateMapOf<String, Int>() }
    var submittedScore by remember(level) { mutableStateOf<Int?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PyCardBackground)
                .border(1.dp, PySurfaceBorder, RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${level.title} ASSESSMENT", style = PySectionHeaderStyle, color = PyAccentText)
                    Text("Minimum passing score: ${level.minimumScore}%", style = PyTypography.bodyMedium, color = PyTextSecondary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = PyTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                questions.forEachIndexed { idx, q ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PyBackgroundSecondary)
                            .border(1.dp, PySurfaceBorderSubtle, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${idx + 1}. ${q.prompt}",
                            style = PyTypography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PyTextPrimary
                        )
                        if (!q.codeSnippet.isNullOrBlank()) {
                            Text(
                                text = q.codeSnippet!!,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = PyTextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PyCardBackground)
                                    .padding(8.dp)
                            )
                        }
                        q.options.forEachIndexed { optIdx, optText ->
                            val selected = answers[q.id] == optIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) PyAccentContainer else PyCardBackground)
                                    .border(1.dp, if (selected) PySignalOrange else PySurfaceBorder, RoundedCornerShape(8.dp))
                                    .clickable { answers[q.id] = optIdx }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PyAccentText, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = optText,
                                    style = PyTypography.bodyMedium,
                                    color = if (selected) PyAccentText else PyTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (submittedScore != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val passed = submittedScore!! >= level.minimumScore
                Text(
                    text = if (passed) "Passed! Score: $submittedScore%" else "Score: $submittedScore% (Need ${level.minimumScore}% — try again)",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (passed) PyStatusSuccess else PyStatusError
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            PyButton(
                text = "Submit Assessment",
                enabled = answers.size == questions.size,
                onClick = {
                    val score = LevelAssessmentCatalog.scoreAssessment(level, answers)
                    submittedScore = score
                    onSubmitScore(score)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
