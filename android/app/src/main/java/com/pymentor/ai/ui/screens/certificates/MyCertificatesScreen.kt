package com.pymentor.ai.ui.screens.certificates

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.cert.CertificateRenderer
import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.core.model.CertificationLevel
import com.pymentor.ai.core.model.LevelCertificationProgress
import com.pymentor.ai.ui.components.PyBadge
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MyCertificatesScreen(
    studentName: String,
    certificates: List<Certificate>,
    levelProgressList: List<LevelCertificationProgress>,
    onBack: () -> Unit,
    onViewCertificate: (Certificate) -> Unit,
    onDownloadPdf: (Certificate) -> Unit,
    onShareCertificate: (Certificate) -> Unit,
    onTakeAssessment: (CertificationLevel) -> Unit,
    onContinueLearning: (CertificationLevel) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onBack() }

    val certByLevel = remember(certificates) { certificates.associateBy { it.level } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PyTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "MY CERTIFICATES", style = PyTypography.headlineMedium, color = PyTextPrimary)
                Text(
                    text = "CodeSec Python Certification • ${certificates.size}/3 Earned",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            PyBadge(
                text = "${certificates.size}/3 EARNED",
                color = if (certificates.isNotEmpty()) PyStatusSuccess else PyAccentText,
                backgroundColor = if (certificates.isNotEmpty()) PyStatusSuccess.copy(alpha = 0.16f) else PyAccentContainer
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 14.dp + com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (studentName.isBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PyAccentContainer)
                            .border(1.dp, PyAccentText.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = PyAccentText, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Add your name in Settings > Profile before issuing a certificate.",
                            style = PyTypography.bodyMedium,
                            color = PyTextPrimary
                        )
                    }
                }
            }

            items(levelProgressList, key = { it.level.name }) { progress ->
                val earned = certByLevel[progress.level]
                if (earned != null) {
                    EarnedCertificateCard(
                        certificate = earned,
                        onView = { onViewCertificate(earned) },
                        onDownload = { onDownloadPdf(earned) },
                        onShare = { onShareCertificate(earned) }
                    )
                } else {
                    LockedOrInProgressCertificateCard(
                        progress = progress,
                        onTakeAssessment = { onTakeAssessment(progress.level) },
                        onContinueLearning = { onContinueLearning(progress.level) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EarnedCertificateCard(
    certificate: Certificate,
    onView: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    var thumbnail by remember(certificate.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(certificate.id) {
        thumbnail = withContext(Dispatchers.IO) {
            CertificateRenderer.renderPreviewBitmap(context, certificate, width = 842, height = 595)
        }
    }

    val dateStr = remember(certificate.issueDate) {
        SimpleDateFormat("dd MMMM yyyy", Locale.US).format(Date(certificate.issueDate))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.5.dp, PyStatusSuccess.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = certificate.level.title, style = PyTypography.titleMedium, color = PyTextPrimary)
                Text(
                    text = "Issued: $dateStr • Score: ${certificate.finalScore}%",
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
                Text(
                    text = "ID: ${certificate.certificateCode}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyAccentText
                )
            }
            PyBadge(text = "EARNED", color = PyStatusSuccess)
        }

        thumbnail?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "${certificate.level.title} preview",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(842f / 595f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, PySurfaceBorder, RoundedCornerShape(8.dp))
                    .clickable(onClick = onView)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PyButton(
                text = "View",
                onClick = onView,
                isPrimary = true,
                modifier = Modifier.weight(1f)
            )
            PyButton(
                text = "Download",
                onClick = onDownload,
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
    }
}

@Composable
private fun LockedOrInProgressCertificateCard(
    progress: LevelCertificationProgress,
    onTakeAssessment: () -> Unit,
    onContinueLearning: () -> Unit
) {
    val isLocked = !progress.prerequisiteMet
    val pct = (progress.progressFraction * 100).toInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PyCardBackground)
            .border(1.dp, PySurfaceBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = if (isLocked) PyTextMuted else PyAccentText,
                    modifier = Modifier.size(20.dp)
                )
                Text(text = progress.level.title, style = PyTypography.titleMedium, color = PyTextPrimary)
            }
            PyBadge(
                text = if (isLocked) "LOCKED" else "IN PROGRESS • $pct%",
                color = if (isLocked) PyTextSecondary else PyAccentText,
                backgroundColor = if (isLocked) PyDisabledBackground else PyAccentContainer
            )
        }

        LinearProgressIndicator(
            progress = { progress.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isLocked) PyTextMuted else PySignalOrange,
            trackColor = PySurfaceBorder
        )

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Lessons: ${progress.completedLessons}/${progress.totalLessons}   •   Tasks: ${progress.completedTasks}/${progress.totalTasks}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = PyTextSecondary
            )
            Text(
                text = "Projects: ${progress.completedProjects}/${progress.requiredProjects}   •   Assessment: ${progress.assessmentScore?.let { "$it% (min 80%)" } ?: "Not completed"}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = PyTextSecondary
            )
        }

        if (progress.missingRequirements.isNotEmpty()) {
            Text(
                text = "Remaining: ${progress.missingRequirements.joinToString(" · ")}",
                style = PyTypography.bodyMedium,
                color = PyTextMuted
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PyButton(
                text = "Continue Learning",
                onClick = onContinueLearning,
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
            PyButton(
                text = "Take Assessment",
                onClick = onTakeAssessment,
                enabled = progress.prerequisiteMet,
                isPrimary = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
