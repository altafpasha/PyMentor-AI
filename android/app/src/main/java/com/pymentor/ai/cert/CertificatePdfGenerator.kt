package com.pymentor.ai.cert

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.pymentor.ai.core.model.Certificate
import com.pymentor.ai.core.model.CertificateIdGenerator
import com.pymentor.ai.core.model.CertificationLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CertificateRenderer {

    // A4 Landscape in PDF points (1/72 inch): 842 x 595
    const val PAGE_WIDTH = 842
    const val PAGE_HEIGHT = 595

    fun templateAssetName(level: CertificationLevel): String = when (level) {
        CertificationLevel.PYTHON_BEGINNER -> "certificates/certificate_python_beginner.png"
        CertificationLevel.PYTHON_INTERMEDIATE -> "certificates/certificate_python_intermediate.png"
        CertificationLevel.PYTHON_ADVANCED -> "certificates/certificate_python_advanced.png"
    }

    fun loadTemplateBitmap(context: Context, level: CertificationLevel): Bitmap? {
        return runCatching {
            context.assets.open(templateAssetName(level)).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    fun drawCertificateOnCanvas(
        context: Context,
        canvas: Canvas,
        certificate: Certificate,
        width: Int = PAGE_WIDTH,
        height: Int = PAGE_HEIGHT
    ) {
        val template = loadTemplateBitmap(context, certificate.level)
        if (template != null) {
            canvas.drawBitmap(template, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
            template.recycle()
        } else {
            val bgPaint = Paint().apply {
                color = when (certificate.level) {
                    CertificationLevel.PYTHON_BEGINNER -> Color.parseColor("#FAF6EE")
                    CertificationLevel.PYTHON_INTERMEDIATE -> Color.parseColor("#0D1B35")
                    CertificationLevel.PYTHON_ADVANCED -> Color.parseColor("#131316")
                }
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        }

        val isLight = certificate.level == CertificationLevel.PYTHON_BEGINNER
        val primaryTextCol = if (isLight) Color.parseColor("#171717") else Color.parseColor("#F5F5F5")
        val secondaryTextCol = if (isLight) Color.parseColor("#555555") else Color.parseColor("#CBD5E1")
        val accentCol = when (certificate.level) {
            CertificationLevel.PYTHON_BEGINNER -> Color.parseColor("#FF5A36")
            CertificationLevel.PYTHON_INTERMEDIATE -> Color.parseColor("#38BDF8")
            CertificationLevel.PYTHON_ADVANCED -> Color.parseColor("#D4AF37")
        }

        val scaleX = width / PAGE_WIDTH.toFloat()
        val centerX = width / 2f
        val isIntermediate = certificate.level == CertificationLevel.PYTHON_INTERMEDIATE

        // Subtitle: CERTIFICATE OF ACHIEVEMENT
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentCol
            textSize = 13f * scaleX
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.18f
            textAlign = if (isIntermediate) Paint.Align.LEFT else Paint.Align.CENTER
        }
        val titleX = if (isIntermediate) 95f * scaleX else centerX
        canvas.drawText("CERTIFICATE OF ACHIEVEMENT", titleX, 138f * scaleX, subPaint)

        // Level Title: PYTHON BEGINNER / INTERMEDIATE / ADVANCED
        val levelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryTextCol
            textSize = 30f * scaleX
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.06f
            textAlign = if (isIntermediate) Paint.Align.LEFT else Paint.Align.CENTER
        }
        canvas.drawText(certificate.level.title, titleX, 178f * scaleX, levelPaint)

        // "This certifies that"
        val certStatementPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTextCol
            textSize = 14f * scaleX
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textAlign = if (isIntermediate) Paint.Align.LEFT else Paint.Align.CENTER
        }
        canvas.drawText("This is proudly presented to", titleX, 232f * scaleX, certStatementPaint)

        // Student Name (auto-scaled so long names never clip)
        val maxNameWidth = (width - if (isIntermediate) 190f * scaleX else 160f * scaleX)
        var nameSize = 38f * scaleX
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryTextCol
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = if (isIntermediate) Paint.Align.LEFT else Paint.Align.CENTER
            textSize = nameSize
        }
        while (namePaint.measureText(certificate.studentName) > maxNameWidth && nameSize > 16f * scaleX) {
            nameSize -= 1.5f * scaleX
            namePaint.textSize = nameSize
        }
        canvas.drawText(certificate.studentName, titleX, 286f * scaleX, namePaint)

        // Accent divider line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentCol
            strokeWidth = 2f * scaleX
        }
        if (isIntermediate) {
            canvas.drawLine(titleX, 306f * scaleX, titleX + 340f * scaleX, 306f * scaleX, linePaint)
        } else {
            canvas.drawLine(centerX - 180f * scaleX, 306f * scaleX, centerX + 180f * scaleX, 306f * scaleX, linePaint)
        }

        // Completion statement
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTextCol
            textSize = 13.5f * scaleX
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = if (isIntermediate) Paint.Align.LEFT else Paint.Align.CENTER
        }
        val stmt1 = "for successfully completing the ${certificate.courseName} — ${certificate.level.tierName} curriculum,"
        val stmt2 = "practical coding projects, and passing the final assessment with a score of ${certificate.finalScore}%."
        canvas.drawText(stmt1, titleX, 344f * scaleX, bodyPaint)
        canvas.drawText(stmt2, titleX, 366f * scaleX, bodyPaint)

        // Achievement Stats Pill Text
        val statsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentCol
            textSize = 11.5f * scaleX
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = if (isIntermediate) Paint.Align.LEFT else Paint.Align.CENTER
        }
        val statsLine = "LESSONS: ${certificate.completedLessons}   •   TASKS: ${certificate.completedTasks}   •   PROJECTS: ${certificate.completedProjects}   •   SCORE: ${certificate.finalScore}%"
        canvas.drawText(statsLine, titleX, 412f * scaleX, statsPaint)

        // Footer metadata: Issue Date, Certificate ID, Issuer
        val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale.US).format(Date(certificate.issueDate))
        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTextCol
            textSize = 9.5f * scaleX
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryTextCol
            textSize = 11.5f * scaleX
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }

        val footerYLabel = 486f * scaleX
        val footerYVal = 504f * scaleX

        // Left: Issue Date
        canvas.drawText("ISSUE DATE", 88f * scaleX, footerYLabel, metaLabelPaint)
        canvas.drawText(dateStr, 88f * scaleX, footerYVal, metaValuePaint)

        // Center: Certificate ID
        canvas.drawText("CERTIFICATE ID", 300f * scaleX, footerYLabel, metaLabelPaint)
        canvas.drawText(certificate.certificateCode, 300f * scaleX, footerYVal, metaValuePaint)

        // Right: Founder Signature & Issuer
        val sigAsset = if (isLight) "certificates/founder_signature_dark.png" else "certificates/founder_signature_light.png"
        val sigBmp = runCatching {
            context.assets.open(sigAsset).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (sigBmp != null) {
            val sigW = 92f * scaleX
            val sigH = sigW * (sigBmp.height.toFloat() / sigBmp.width.toFloat().coerceAtLeast(1f))
            val sigLeft = (610f * scaleX).toInt()
            val sigTop = (432f * scaleX).toInt()
            canvas.drawBitmap(
                sigBmp,
                null,
                Rect(sigLeft, sigTop, sigLeft + sigW.toInt(), sigTop + sigH.toInt()),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            sigBmp.recycle()
        }
        canvas.drawLine(606f * scaleX, 492f * scaleX, 756f * scaleX, 492f * scaleX, metaLabelPaint)
        canvas.drawText("FOUNDER • CODESEC", 610f * scaleX, 506f * scaleX, metaLabelPaint)

        // Bottom note
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTextCol
            textSize = 8.5f * scaleX
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Locally issued offline certificate • CodeSec / PyMentor AI",
            centerX,
            544f * scaleX,
            notePaint
        )
    }

    fun renderPreviewBitmap(
        context: Context,
        certificate: Certificate,
        width: Int = 1684,
        height: Int = 1190
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawCertificateOnCanvas(context, canvas, certificate, width, height)
        return bmp
    }
}

class CertificatePdfGenerator(private val context: Context) {

    suspend fun generatePdf(certificate: Certificate): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val certsDir = File(context.filesDir, "certificates").apply {
                if (!exists()) mkdirs()
            }
            val fileName = CertificateIdGenerator.buildPdfFileName(
                level = certificate.level,
                studentName = certificate.studentName
            )
            val outFile = File(certsDir, fileName)
            val tempFile = File(certsDir, "$fileName.tmp")

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(
                CertificateRenderer.PAGE_WIDTH,
                CertificateRenderer.PAGE_HEIGHT,
                1
            ).create()
            val page = doc.startPage(pageInfo)
            CertificateRenderer.drawCertificateOnCanvas(
                context = context,
                canvas = page.canvas,
                certificate = certificate,
                width = CertificateRenderer.PAGE_WIDTH,
                height = CertificateRenderer.PAGE_HEIGHT
            )
            doc.finishPage(page)

            FileOutputStream(tempFile).use { fos ->
                doc.writeTo(fos)
            }
            doc.close()

            if (outFile.exists()) outFile.delete()
            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }
            outFile
        }
    }
}
