package com.example.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class CropBounds(
    val leftFraction: Float = 0f,
    val topFraction: Float = 0f,
    val rightFraction: Float = 1f,
    val bottomFraction: Float = 1f
)

/**
 * Offline HD image processing: EXIF correction, luminance edge-bounds detection,
 * cropping, rotation, brightness/contrast enhancement, auto-enhance, and PDF generation.
 */
object ImageProcessor {

    suspend fun loadCorrectedBitmap(context: Context, uri: Uri, maxDimension: Int = 2200): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                var sampleSize = 1
                while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sampleSize > maxDimension) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@withContext null

                val orientation = context.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val degrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (degrees == 0f) raw else rotateBitmap(raw, degrees)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun loadBitmapFromFile(path: String, maxDimension: Int = 2200): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val file = File(path)
                if (!file.exists()) return@withContext null
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, boundsOpts)
                var sampleSize = 1
                while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sampleSize > maxDimension) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeFile(path, decodeOpts)
            } catch (_: Exception) {
                null
            }
        }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * Lightweight offline edge detection: scans luminance gradients on a downscaled copy
     * to find the likely bounding box of a bright document resting on a darker surface.
     */
    fun detectDocumentBounds(source: Bitmap): CropBounds {
        val w = 160
        val h = max(1, (source.height.toFloat() / source.width * w).toInt())
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)

        fun luma(x: Int, y: Int): Int {
            val c = pixels[y * w + x]
            return (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }

        // Compute average luminance along edges to detect background vs document contrast
        val rowEnergy = IntArray(h)
        val colEnergy = IntArray(w)
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val gx = abs(luma(x + 1, y) - luma(x - 1, y))
                val gy = abs(luma(x, y + 1) - luma(x, y - 1))
                val g = gx + gy
                if (g > 38) {
                    rowEnergy[y]++
                    colEnergy[x]++
                }
            }
        }

        val rowThreshold = max(6, w / 14)
        val colThreshold = max(6, h / 14)

        var top = 0
        while (top < h / 3 && rowEnergy[top] < rowThreshold) top++
        var bottom = h - 1
        while (bottom > h * 2 / 3 && rowEnergy[bottom] < rowThreshold) bottom--
        var left = 0
        while (left < w / 3 && colEnergy[left] < colThreshold) left++
        var right = w - 1
        while (right > w * 2 / 3 && colEnergy[right] < colThreshold) right--

        small.recycle()

        // Sanity bounds so we never crop too aggressively
        val l = (left.toFloat() / w).coerceIn(0f, 0.25f)
        val t = (top.toFloat() / h).coerceIn(0f, 0.25f)
        val r = ((right + 1).toFloat() / w).coerceIn(0.75f, 1f)
        val b = ((bottom + 1).toFloat() / h).coerceIn(0.75f, 1f)
        return if ((r - l) > 0.55f && (b - t) > 0.55f) {
            CropBounds(l, t, r, b)
        } else {
            CropBounds()
        }
    }

    fun applyEdits(
        source: Bitmap,
        crop: CropBounds,
        brightness: Float, // -100f..100f
        contrast: Float,   // 0.5f..2.0f
        autoEnhance: Boolean
    ): Bitmap {
        val x = (crop.leftFraction * source.width).toInt().coerceIn(0, source.width - 10)
        val y = (crop.topFraction * source.height).toInt().coerceIn(0, source.height - 10)
        val w = ((crop.rightFraction - crop.leftFraction) * source.width).toInt()
            .coerceIn(10, source.width - x)
        val h = ((crop.bottomFraction - crop.topFraction) * source.height).toInt()
            .coerceIn(10, source.height - y)

        val cropped = Bitmap.createBitmap(source, x, y, w, h)
        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val effContrast = if (autoEnhance) (contrast * 1.24f).coerceIn(0.5f, 2.2f) else contrast
        val effBrightness = if (autoEnhance) (brightness + 12f).coerceIn(-100f, 100f) else brightness
        val translate = (-.5f * effContrast + .5f) * 255f + effBrightness

        val cm = ColorMatrix(
            floatArrayOf(
                effContrast, 0f, 0f, 0f, translate,
                0f, effContrast, 0f, 0f, translate,
                0f, 0f, effContrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        if (autoEnhance) {
            val sat = ColorMatrix().apply { setSaturation(1.08f) }
            cm.postConcat(sat)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        return out
    }

    suspend fun saveBitmapHdJpeg(bitmap: Bitmap, targetFile: File, quality: Int = 94): String =
        withContext(Dispatchers.IO) {
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            targetFile.absolutePath
        }

    /**
     * Generates a complete A4 PDF packet containing front/back images and metadata footer
     * for clean printing or native sharing (WhatsApp, Email, Bluetooth).
     */
    suspend fun generateDocumentPdf(
        outputFile: File,
        docName: String,
        docNumber: String,
        holderName: String,
        frontPath: String?,
        backPath: String?,
        ocrText: String
    ): File = withContext(Dispatchers.IO) {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points @72dpi
        val pageHeight = 842
        val margin = 36

        val titlePaint = Paint().apply {
            color = Color.parseColor("#B71C1C")
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#424242")
            textSize = 11f
            isAntiAlias = true
        }

        val imagePaths = listOfNotNull(
            frontPath?.let { "Front Side" to it },
            backPath?.let { "Back Side" to it }
        )

        if (imagePaths.isEmpty()) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawText(docName, margin.toFloat(), 58f, titlePaint)
            canvas.drawText("Holder: $holderName   |   ID: $docNumber", margin.toFloat(), 80f, subPaint)
            var yPos = 120f
            ocrText.lines().take(42).forEach { line ->
                canvas.drawText(line.take(92), margin.toFloat(), yPos, subPaint)
                yPos += 16f
            }
            pdf.finishPage(page)
        } else {
            imagePaths.forEachIndexed { idx, (label, path) ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawText(docName, margin.toFloat(), 48f, titlePaint)
                canvas.drawText("$label • Holder: $holderName • ID: $docNumber", margin.toFloat(), 66f, subPaint)

                val bmp = loadBitmapFromFile(path, maxDimension = 1800)
                if (bmp != null) {
                    val availW = pageWidth - margin * 2
                    val availH = pageHeight - 130
                    val scale = min(availW.toFloat() / bmp.width, availH.toFloat() / bmp.height)
                    val drawW = (bmp.width * scale).toInt()
                    val drawH = (bmp.height * scale).toInt()
                    val left = (pageWidth - drawW) / 2
                    val top = 88
                    canvas.drawBitmap(bmp, null, Rect(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                    bmp.recycle()
                }
                pdf.finishPage(page)
            }

            if (ocrText.isNotBlank()) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, imagePaths.size + 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawText("$docName — Extracted Text", margin.toFloat(), 48f, titlePaint)
                var yPos = 78f
                ocrText.lines().take(44).forEach { line ->
                    canvas.drawText(line.take(92), margin.toFloat(), yPos, subPaint)
                    yPos += 16f
                }
                pdf.finishPage(page)
            }
        }

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        outputFile
    }
}
