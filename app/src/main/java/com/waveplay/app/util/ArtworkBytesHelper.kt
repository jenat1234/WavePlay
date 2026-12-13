package com.waveplay.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.ByteArrayOutputStream

object ArtworkBytesHelper {

    @Volatile
    private var cachedFallbackBytes: ByteArray? = null

    fun loadNotificationArtworkBytes(context: Context, contentUri: Uri?): ByteArray {
        val embedded = extractEmbeddedBytes(context, contentUri)
        if (embedded != null) return embedded
        return getWavePlayFallbackBytes()
    }

    private fun extractEmbeddedBytes(context: Context, contentUri: Uri?): ByteArray? {
        if (contentUri == null) return null
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(context, contentUri)
            val raw = retriever.embeddedPicture ?: return null
            val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
            val scaled = scaleSquareOrFit(decoded, 192)
            if (scaled != decoded) decoded.recycle()
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            scaled.recycle()
            out.toByteArray()
        }.getOrNull().also {
            runCatching { retriever.release() }
        }
    }

    private fun getWavePlayFallbackBytes(): ByteArray {
        cachedFallbackBytes?.let { return it }
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(0xFF2196F3.toInt(), 0xFF1565C0.toInt(), 0xFF0D1B2A.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 24f, 24f, bgPaint)

        // Draw clean white waveform bars in center
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        val heights = floatArrayOf(0.24f, 0.48f, 0.68f, 0.42f, 0.56f)
        val barWidth = 12f
        val gap = 10f
        val totalW = heights.size * barWidth + (heights.size - 1) * gap
        var startX = (size - totalW) / 2f
        val centerY = size / 2f
        for (hRatio in heights) {
            val h = size * hRatio
            val rect = RectF(startX, centerY - h / 2f, startX + barWidth, centerY + h / 2f)
            canvas.drawRoundRect(rect, 6f, 6f, barPaint)
            startX += barWidth + gap
        }

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        bitmap.recycle()
        val bytes = out.toByteArray()
        cachedFallbackBytes = bytes
        return bytes
    }

    private fun scaleSquareOrFit(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
