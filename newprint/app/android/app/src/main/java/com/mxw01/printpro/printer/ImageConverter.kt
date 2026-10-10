package com.mxw01.printpro.printer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log

object ImageConverter {

    private const val TAG = "ImageConverter"
    private const val PRINTER_WIDTH_PX = 384  // 58mm yazıcı için 384px

    fun toBitmapEscPos(imageBytes: ByteArray, format: String): ByteArray {
        Log.d(TAG, "Görüntü dönüştürülüyor: ${imageBytes.size} byte, format: $format")

        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: throw IllegalArgumentException("Görüntü decode edilemedi")

        return try {
            val processedBitmap = processBitmap(bitmap)
            val escPosData = bitmapToEscPos(processedBitmap)
            Log.d(TAG, "Dönüştürme tamamlandı: ${escPosData.size} byte ESC/POS")
            escPosData
        } finally {
            bitmap.recycle()
        }
    }

    private fun processBitmap(original: Bitmap): Bitmap {
        val aspectRatio = original.height.toFloat() / original.width.toFloat()
        val newHeight   = (PRINTER_WIDTH_PX * aspectRatio).toInt()

        val scaled = Bitmap.createScaledBitmap(original, PRINTER_WIDTH_PX, newHeight, true)
        val output = Bitmap.createBitmap(PRINTER_WIDTH_PX, newHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        val paint = Paint()
        val matrix = ColorMatrix()
        matrix.setSaturation(0f)
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(scaled, 0f, 0f, paint)

        scaled.recycle()
        return applyDithering(output)
    }

    private fun applyDithering(bitmap: Bitmap): Bitmap {
        val width  = bitmap.width
        val height = bitmap.height
        val errors = Array(height) { FloatArray(width) }
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val px       = pixels[y * width + x]
                val gray     = (Color.red(px) * 0.299 + Color.green(px) * 0.587 + Color.blue(px) * 0.114).toFloat()
                val adjusted = (gray + errors[y][x]).coerceIn(0f, 255f)
                val newColor  = if (adjusted < 128) 0f else 255f
                val quantError = adjusted - newColor

                pixels[y * width + x] = if (newColor == 0f) Color.BLACK else Color.WHITE

                if (x + 1 < width)            errors[y][x + 1]     += quantError * 7f / 16f
                if (y + 1 < height) {
                    if (x > 0)                errors[y + 1][x - 1] += quantError * 3f / 16f
                                              errors[y + 1][x]     += quantError * 5f / 16f
                    if (x + 1 < width)        errors[y + 1][x + 1] += quantError * 1f / 16f
                }
            }
        }

        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    private fun bitmapToEscPos(bitmap: Bitmap): ByteArray {
        val width    = bitmap.width
        val height   = bitmap.height
        val bytesPerRow = Math.ceil(width / 8.0).toInt()
        val result = mutableListOf<Byte>()

        result.addAll(byteArrayOf(0x1B, 0x40).toList())
        result.addAll(byteArrayOf(
            0x1D, 0x76, 0x30, 0x00,
            (bytesPerRow and 0xFF).toByte(),
            ((bytesPerRow shr 8) and 0xFF).toByte(),
            (height and 0xFF).toByte(),
            ((height shr 8) and 0xFF).toByte()
        ).toList())

        for (y in 0 until height) {
            for (byteIndex in 0 until bytesPerRow) {
                var byte = 0
                for (bit in 0 until 8) {
                    val x = byteIndex * 8 + bit
                    if (x < width) {
                        val pixel = bitmap.getPixel(x, y)
                        if (Color.red(pixel) < 128) {
                            byte = byte or (0x80 ushr bit)
                        }
                    }
                }
                result.add(byte.toByte())
            }
        }

        result.addAll(byteArrayOf(
            0x0A, 0x0A, 0x0A,
            0x1D, 0x56, 0x41, 0x05
        ).toList())

        bitmap.recycle()
        return result.toByteArray()
    }
}
