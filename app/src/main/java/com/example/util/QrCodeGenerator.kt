package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Pure offline QR & 1D Zebra Barcode (Code-128) generator powered by ZXing Core.
 * Zero network calls required.
 */
object QrCodeGenerator {

    fun generateBitmap(content: String, sizePx: Int = 640): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        val safeContent = if (content.length > 1500) content.take(1500) else content
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
            val matrix = QRCodeWriter().encode(safeContent, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            renderMatrixToBitmap(matrix)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Converts Nepali digits (०-९) and Unicode dashes into printable ASCII suitable for Code-128 barcodes.
     */
    fun normalizeBarcodeContent(content: String): String {
        if (content.isBlank()) return ""
        val asciiDigits = NepaliCalendar.toAsciiDigits(content)
            .replace('\u2013', '-')
            .replace('\u2014', '-')
            .replace('\u2212', '-')
        val filtered = buildString(asciiDigits.length) {
            for (ch in asciiDigits) {
                if (ch.code in 0x20..0x7E) append(ch)
            }
        }
        return filtered.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Generates a scannable black-on-white 1D Code-128 zebra barcode bitmap for ID numbers.
     */
    fun generateBarcodeBitmap(
        content: String,
        widthPx: Int = 720,
        heightPx: Int = 140
    ): Bitmap? {
        val normalized = normalizeBarcodeContent(content)
        if (normalized.length < 2 || normalized.length > 80 || widthPx <= 0 || heightPx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 4
            )
            val matrix = MultiFormatWriter().encode(
                normalized,
                BarcodeFormat.CODE_128,
                widthPx,
                heightPx,
                hints
            )
            renderMatrixToBitmap(matrix)
        } catch (_: Throwable) {
            null
        }
    }

    private fun renderMatrixToBitmap(matrix: com.google.zxing.common.BitMatrix): Bitmap {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
