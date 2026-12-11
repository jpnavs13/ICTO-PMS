package com.example.ictopms.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.ictopms.data.model.PMRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 @ 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    suspend fun generatePmReport(context: Context, record: PMRecord): File =
        withContext(Dispatchers.IO) {
            val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val safeName = record.pmCode.ifBlank { record.id }.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val outputFile = File(pdfDir, "PM_Report_$safeName.pdf")

            val document = PdfDocument()
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(21, 101, 192)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = MARGIN

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > PAGE_HEIGHT - MARGIN) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN
                }
            }

            // Header
            canvas.drawText("WESTERN PHILIPPINES UNIVERSITY - ICTO", MARGIN, y, titlePaint)
            y += 18f
            canvas.drawText("PREVENTIVE MAINTENANCE CHECKLIST REPORT", MARGIN, y, sectionPaint)
            y += 10f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 18f

            // Metadata
            val dateStr = SimpleDateFormat("MMMM dd, yyyy HH:mm", Locale.US).format(Date(record.date))
            canvas.drawText("PM Code: ${record.pmCode}", MARGIN, y, bodyPaint)
            canvas.drawText("Status: ${record.status.uppercase(Locale.US)}", 360f, y, bodyPaint)
            y += 15f
            canvas.drawText("Technician: ${record.technicianName}", MARGIN, y, bodyPaint)
            canvas.drawText("Designation: ${record.designation}", 300f, y, bodyPaint)
            y += 15f
            canvas.drawText("Date: $dateStr", MARGIN, y, bodyPaint)
            y += 12f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
            y += 20f

            // Tasks grouped by category
            var lastCategory = ""
            for (task in record.tasks) {
                if (task.category != lastCategory) {
                    ensureSpace(32f)
                    lastCategory = task.category
                    canvas.drawText(task.category, MARGIN, y, sectionPaint)
                    y += 15f
                }
                ensureSpace(16f)
                canvas.drawText("• ${task.task}", MARGIN + 8f, y, bodyPaint)
                canvas.drawText(task.status.uppercase(Locale.US), PAGE_WIDTH - MARGIN - 55f, y, sectionPaint)
                y += 14f
            }

            // Findings
            if (record.findings.isNotBlank()) {
                ensureSpace(50f)
                y += 10f
                canvas.drawText("Findings & Recommendations:", MARGIN, y, sectionPaint)
                y += 15f
                val maxWidth = PAGE_WIDTH - 2 * MARGIN
                for (line in wrapText(record.findings, bodyPaint, maxWidth)) {
                    ensureSpace(15f)
                    canvas.drawText(line, MARGIN, y, bodyPaint)
                    y += 14f
                }
            }

            // Signature
            if (record.signature.isNotBlank()) {
                ensureSpace(110f)
                y += 14f
                canvas.drawText("Technician Signature:", MARGIN, y, sectionPaint)
                y += 10f
                val sigBmp = SignatureCodec.decodeBase64ToBitmap(record.signature)
                if (sigBmp != null) {
                    val dest = Rect(MARGIN.toInt(), y.toInt(), (MARGIN + 220f).toInt(), (y + 80f).toInt())
                    canvas.drawBitmap(sigBmp, null, dest, null)
                    sigBmp.recycle()
                    y += 90f
                } else {
                    canvas.drawText("[Signed]", MARGIN, y + 14f, bodyPaint)
                    y += 24f
                }
            }

            document.finishPage(page)
            FileOutputStream(outputFile).use { fos ->
                document.writeTo(fos)
            }
            document.close()
            outputFile
        }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        for (paragraph in text.split('\n')) {
            val words = paragraph.split(' ')
            var current = ""
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) lines.add(current)
                    current = word
                }
            }
            lines.add(current)
        }
        return lines
    }
}
