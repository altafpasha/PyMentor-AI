package com.pymentor.ai.ui.screens.certificates

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.cert.CertificateRenderer
import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.ui.components.PyButton
import com.pymentor.ai.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CertificatePreviewScreen(
    certificate: Certificate,
    onBack: () -> Unit,
    onDownloadPdf: () -> Unit,
    onShare: () -> Unit,
    onPrint: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onBack() }

    val context = LocalContext.current
    var bitmap by remember(certificate.id) { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(certificate.id) {
        bitmap = withContext(Dispatchers.IO) {
            CertificateRenderer.renderPreviewBitmap(context, certificate, width = 1684, height = 1190)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
    ) {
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
                Text(text = certificate.level.title, style = PyTypography.titleMedium, color = PyTextPrimary)
                Text(
                    text = certificate.certificateCode,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = PyAccentText
                )
            }
            bitmap?.let { bmp ->
                IconButton(onClick = { onPrint(bmp) }) {
                    Icon(Icons.Default.Print, contentDescription = "Print", tint = PyTextPrimary)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PyBackgroundSecondary)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 3f)
                        if (scale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Certificate Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(842f / 595f)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PyBackgroundSecondary)
                .border(1.dp, PySurfaceBorderSubtle)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PyButton(
                text = "Download PDF",
                onClick = onDownloadPdf,
                icon = Icons.Default.Download,
                isPrimary = true,
                modifier = Modifier.weight(1f)
            )
            PyButton(
                text = "Share",
                onClick = onShare,
                icon = Icons.Default.Share,
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
