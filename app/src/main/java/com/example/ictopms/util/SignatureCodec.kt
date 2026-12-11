package com.example.ictopms.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import java.io.ByteArrayOutputStream
import java.util.Base64

object SignatureCodec {

    fun encodeBytes(bytes: ByteArray): String =
        Base64.getEncoder().encodeToString(bytes)

    fun decodeBytes(encoded: String): ByteArray? {
        val trimmed = encoded.trim()
        if (trimmed.isEmpty()) return null
        return try {
            Base64.getDecoder().decode(trimmed)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeStrokesToBase64Png(
        strokes: List<List<Pair<Float, Float>>>,
        width: Int,
        height: Int
    ): String {
        val safeWidth = width.coerceIn(100, 1200)
        val safeHeight = height.coerceIn(100, 600)
        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        strokes.forEach { stroke ->
            if (stroke.isEmpty()) return@forEach
            val path = Path()
            path.moveTo(stroke.first().first, stroke.first().second)
            if (stroke.size == 1) {
                path.lineTo(stroke.first().first + 0.5f, stroke.first().second + 0.5f)
            } else {
                for (i in 1 until stroke.size) {
                    path.lineTo(stroke[i].first, stroke[i].second)
                }
            }
            canvas.drawPath(path, paint)
        }

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bitmap.recycle()
        return encodeBytes(baos.toByteArray())
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        val bytes = decodeBytes(base64) ?: return null
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
