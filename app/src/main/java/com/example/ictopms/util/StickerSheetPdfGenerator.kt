package com.example.ictopms.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.ictopms.R
import com.example.ictopms.data.model.Asset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StickerSheetPdfGenerator {

    suspend fun generateStickerSheetPdf(
        context: Context,
        assets: List<Asset>,
        preset: StickerGridPreset = StickerGridPreset.STANDARD_8,
        inspectorName: String = ""
    ): File = withContext(Dispatchers.IO) {
        require(assets.isNotEmpty()) { "At least one asset is required to generate stickers" }

        val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val outputFile = File(pdfDir, "PMS_Stickers_${System.currentTimeMillis()}.pdf")

        val logoOptions = BitmapFactory.Options().apply { inSampleSize = 4 }
        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.icto_logo, logoOptions)

        val slots = StickerSheetLayout.computeSlots(assets.size, preset)
        val totalPages = StickerSheetLayout.pageCount(assets.size, preset)
        val document = PdfDocument()

        try {
            for (pageIdx in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(
                    StickerSheetLayout.A4_WIDTH_PT.toInt(),
                    StickerSheetLayout.A4_HEIGHT_PT.toInt(),
                    pageIdx + 1
                ).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                for (i in assets.indices) {
                    val slot = slots[i]
                    if (slot.pageIndex == pageIdx) {
                        drawSticker(
                            canvas = canvas,
                            asset = assets[i],
                            slot = slot,
                            logoBitmap = logoBitmap,
                            inspectorName = inspectorName
                        )
                    }
                }
                document.finishPage(page)
            }

            FileOutputStream(outputFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
            logoBitmap?.recycle()
        }

        outputFile
    }

    private fun drawSticker(
        canvas: Canvas,
        asset: Asset,
        slot: StickerSlot,
        logoBitmap: Bitmap?,
        inspectorName: String
    ) {
        val scale = (slot.height / 190f).coerceIn(0.68f, 1.25f)
        val outerRect = RectF(slot.left, slot.top, slot.left + slot.width, slot.top + slot.height)
        val innerPad = 3f
        val innerRect = RectF(
            outerRect.left + innerPad,
            outerRect.top + innerPad,
            outerRect.right - innerPad,
            outerRect.bottom - innerPad
        )

        // 1. Dashed scissor cut-guide outer border + crisp solid inner border
        val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(136, 136, 136)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        }
        canvas.drawRect(outerRect, cutPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 34, 34)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        canvas.drawRect(innerRect, borderPaint)

        val padX = innerRect.left + 8f * scale
        val rightEdge = innerRect.right - 8f * scale
        var y = innerRect.top + 8f * scale

        // 2. Header: WPU Logo + University & Office titles + Preventive Maintenance Tag
        val logoSize = (26f * scale).coerceAtLeast(18f)
        if (logoBitmap != null) {
            val logoDest = RectF(padX, y, padX + logoSize, y + logoSize)
            canvas.drawBitmap(logoBitmap, null, logoDest, null)
        }
        val titleStartX = padX + logoSize + 6f * scale

        val uniPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.2f * scale
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val sloganPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 6.2f * scale
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val officePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 6.5f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tagTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(21, 101, 192) // WPU Blue
            textSize = 8.4f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText("Western Philippines University", titleStartX, y + 9f * scale, uniPaint)
        canvas.drawText("A Strong Partner for Sustainable Development", titleStartX, y + 17f * scale, sloganPaint)
        y += logoSize + 4f * scale

        val centerX = innerRect.centerX()
        officePaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Information and Communications Technology Office", centerX, y + 5f * scale, officePaint)
        y += 12f * scale
        canvas.drawText("PREVENTIVE MAINTENANCE TAG", centerX, y + 5f * scale, tagTitlePaint)
        y += 9f * scale

        val dividerPaint = Paint().apply {
            color = Color.rgb(200, 200, 200)
            strokeWidth = 0.6f
        }
        canvas.drawLine(padX, y, rightEdge, y, dividerPaint)
        y += 7f * scale

        // Footer geometry reserved from bottom
        val footerHeight = 11f * scale
        val bannerHeight = 17f * scale
        val bannerBottom = innerRect.bottom - footerHeight - 3f * scale
        val bannerTop = bannerBottom - bannerHeight

        // 3. Middle Body: Left Details + Right Scannable QR Code
        val availableBodyHeight = (bannerTop - y - 4f * scale).coerceAtLeast(36f)
        val qrSize = availableBodyHeight.coerceAtMost(62f * scale)
        val qrLeft = rightEdge - qrSize
        val qrTop = y + (availableBodyHeight - qrSize) / 2f

        val qrPayload = """{"v":2,"id":"${asset.pmsCode}","office":"${asset.office}"}"""
        val qrBmp = QRGenerator.generate(qrPayload, size = 240)
        if (qrBmp != null) {
            val qrDest = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
            canvas.drawBitmap(qrBmp, null, qrDest, null)
            qrBmp.recycle()
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 6.8f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 30, 30)
            textSize = 6.8f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val pmsValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(21, 101, 192)
            textSize = 8.2f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val textMaxWidth = (qrLeft - padX - 6f * scale).coerceAtLeast(60f)
        val lineStep = (availableBodyHeight / 4f).coerceIn(11f * scale, 16f * scale)
        var textY = y + 8f * scale

        val inspectorText = inspectorName.trim().ifBlank { "__________________" }
        canvas.drawText(
            truncateText("BY: $inspectorText", valuePaint, textMaxWidth),
            padX,
            textY,
            valuePaint
        )
        textY += lineStep

        canvas.drawText("PMS: ", padX, textY, labelPaint)
        val pmsLabelWidth = labelPaint.measureText("PMS: ")
        canvas.drawText(
            truncateText(asset.pmsCode, pmsValuePaint, textMaxWidth - pmsLabelWidth),
            padX + pmsLabelWidth,
            textY,
            pmsValuePaint
        )
        textY += lineStep

        val itemDesc = asset.article.ifBlank { asset.equipmentType }.ifBlank { asset.model }
        canvas.drawText(
            truncateText("ITEM: $itemDesc", valuePaint, textMaxWidth),
            padX,
            textY,
            valuePaint
        )
        textY += lineStep

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lastPm = if (asset.lastPmDate > 0L) dateFmt.format(Date(asset.lastPmDate)) else "________"
        val nextPm = if (asset.nextPmDue > 0L) dateFmt.format(Date(asset.nextPmDue)) else "________"
        canvas.drawText(
            truncateText("PM: $lastPm | DUE: $nextPm", valuePaint, textMaxWidth),
            padX,
            textY,
            valuePaint
        )

        // 4. Red Warning Banner
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(229, 57, 53)
            style = Paint.Style.FILL
        }
        canvas.drawRect(innerRect.left + 1f, bannerTop, innerRect.right - 1f, bannerBottom, bannerPaint)

        val warningTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.8f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            textAlign = Paint.Align.CENTER
        }
        val warningBounds = Rect()
        val warningLabel = "*Please DON'T remove this tag!"
        warningTextPaint.getTextBounds(warningLabel, 0, warningLabel.length, warningBounds)
        val warningY = (bannerTop + bannerBottom) / 2f + warningBounds.height() / 2f
        canvas.drawText(warningLabel, innerRect.centerX(), warningY, warningTextPaint)

        // 5. Form Control Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 5.6f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "WPU-QSF-GASS-ICTO-10 Rev. 00 (08.15.25)",
            rightEdge,
            innerRect.bottom - 3f * scale,
            footerPaint
        )
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
