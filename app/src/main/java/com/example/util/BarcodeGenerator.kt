package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

object BarcodeGenerator {

    fun generateQrBitmap(content: String, sizePx: Int = 360): Bitmap? {
        val safeContent = content.ifBlank { "KASIRKU" }
        return generateMatrixBitmap(safeContent, BarcodeFormat.QR_CODE, sizePx, sizePx)
    }

    fun generateCode128Bitmap(content: String, widthPx: Int = 420, heightPx: Int = 140): Bitmap? {
        val safeContent = content.ifBlank { "1234567890" }
        return generateMatrixBitmap(safeContent, BarcodeFormat.CODE_128, widthPx, heightPx)
    }

    private fun generateMatrixBitmap(
        content: String,
        format: BarcodeFormat,
        width: Int,
        height: Int
    ): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix: BitMatrix = MultiFormatWriter().encode(content, format, width, height, hints)
            val pixels = IntArray(matrix.width * matrix.height)
            for (y in 0 until matrix.height) {
                val offset = y * matrix.width
                for (x in 0 until matrix.width) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            }
        } catch (_: Exception) {
            null
        }
    }
}
