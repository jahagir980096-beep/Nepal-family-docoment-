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
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class ScanFilterMode { MAGIC_COLOR, BLACK_AND_WHITE, ORIGINAL }

data class CropBounds(
    val leftFraction: Float = 0f,
    val topFraction: Float = 0f,
    val rightFraction: Float = 1f,
    val bottomFraction: Float = 1f
)

data class AutoScanResult(
    val bitmap: Bitmap,
    val rotatedDegrees: Float,
    val perspectiveWarped: Boolean
)

/**
 * Offline CamScanner-style image processing:
 * - EXIF rotation fix
 * - ML Kit-guided auto-orientation (0° / 90° / 180° / 270°) + median line-angle deskew
 * - 4-corner document quad perspective warp (Matrix.setPolyToPoly) with safe crop fallback
 * - Local shadow removal / white-balance "Magic Color" & crisp B&W photocopy filters
 * - HD JPEG & A4 PDF generation
 */
object ImageProcessor {

    suspend fun loadCorrectedBitmap(context: Context, uri: Uri, maxDimension: Int = 1800): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null
                var sampleSize = 1
                while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sampleSize > maxDimension) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@withContext null

                val orientation = runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        ExifInterface(it).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    }
                }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

                val degrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (degrees == 0f) raw else rotateBitmap(raw, degrees)
            } catch (_: Throwable) {
                null
            }
        }

    suspend fun loadBitmapFromFile(path: String, maxDimension: Int = 1800): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val file = File(path)
                if (!file.exists() || !file.isFile || file.length() <= 0L) return@withContext null
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, boundsOpts)
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null
                var sampleSize = 1
                while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sampleSize > maxDimension) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                try {
                    BitmapFactory.decodeFile(path, decodeOpts)
                } catch (_: OutOfMemoryError) {
                    // Retry with half resolution and RGB_565 on low-memory devices
                    val retryOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize * 2
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeFile(path, retryOpts)
                }
            } catch (_: Throwable) {
                null
            }
        }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f || source.isRecycled) return source
        return try {
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } catch (_: Throwable) {
            source
        }
    }

    fun scaleDownForPreview(source: Bitmap, maxDimension: Int = 960): Bitmap {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return source
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        return try {
            val scale = maxDimension.toFloat() / longest
            Bitmap.createScaledBitmap(
                source,
                max(1, (source.width * scale).toInt()),
                max(1, (source.height * scale).toInt()),
                true
            )
        } catch (_: Throwable) {
            source
        }
    }

    /**
     * Automatically fixes upside-down / sideways photos (0/90/180/270) and deskews slight tilts
     * using offline ML Kit text line geometry and keyword readability scoring.
     * Optimized with a compact 640px probe and early-exit when upright text is already clear.
     */
    suspend fun autoOrientAndDeskew(source: Bitmap): Pair<Bitmap, Float> = withContext(Dispatchers.Default) {
        if (source.isRecycled || source.width < 32 || source.height < 32) return@withContext source to 0f
        var probe: Bitmap? = null
        try {
            probe = scaleDownForPreview(source, maxDimension = 640)

            var bestDeg = 0f
            var bestText = OfflineOcrEngine.recognizeLatinStructured(probe)
            var bestScore = OfflineOcrEngine.scoreReadability(bestText)

            // Fast path: if 0° is already clearly upright, skip extra ML Kit rotations completely!
            if (bestScore < 120) {
                val candidates = listOf(90f, 180f, 270f)
                for (deg in candidates) {
                    val rotatedProbe = rotateBitmap(probe, deg)
                    val res = OfflineOcrEngine.recognizeLatinStructured(rotatedProbe)
                    val score = OfflineOcrEngine.scoreReadability(res)
                    if (score > bestScore + 25) {
                        bestScore = score
                        bestDeg = deg
                        bestText = res
                    }
                    if (rotatedProbe !== probe && !rotatedProbe.isRecycled) rotatedProbe.recycle()
                    if (bestScore >= 160) break
                }
            }

            var working = if (bestDeg != 0f) rotateBitmap(source, bestDeg) else source

            // Fine skew straightening (e.g., phone held at 5°–15° tilt)
            val skew = bestText?.let { OfflineOcrEngine.estimateSkewAngleDegrees(it) }
            if (skew != null && abs(skew) in 1.2f..20f) {
                val deskewed = deskewBitmap(working, -skew)
                if (working !== source && deskewed !== working && !working.isRecycled) working.recycle()
                working = deskewed
            }

            working to bestDeg
        } catch (_: Throwable) {
            source to 0f
        } finally {
            if (probe != null && probe !== source && !probe.isRecycled) probe.recycle()
        }
    }

    private fun deskewBitmap(source: Bitmap, angleDegrees: Float): Bitmap {
        if (source.isRecycled || source.width < 20 || source.height < 20) return source
        return try {
            val matrix = Matrix().apply { postRotate(angleDegrees) }
            val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            // Crop tiny dark triangle borders left by mild rotation
            val rad = Math.toRadians(abs(angleDegrees).toDouble())
            val insetFrac = (kotlin.math.sin(rad) * 0.42).toFloat().coerceIn(0.01f, 0.08f)
            val x = (rotated.width * insetFrac).toInt().coerceIn(0, max(0, rotated.width - 10))
            val y = (rotated.height * insetFrac).toInt().coerceIn(0, max(0, rotated.height - 10))
            val w = (rotated.width - x * 2).coerceIn(10, rotated.width - x)
            val h = (rotated.height - y * 2).coerceIn(10, rotated.height - y)
            val out = Bitmap.createBitmap(rotated, x, y, w, h)
            if (out !== rotated && !rotated.isRecycled) rotated.recycle()
            out
        } catch (_: Throwable) {
            source
        }
    }

    /**
     * Full CamScanner-style pipeline used for both Gallery imports and Camera captures:
     * 1. Detect & warp 4-corner document perspective if visible on contrasting background.
     * 2. Auto-orient (0/90/180/270) & straighten tilted text lines.
     * 3. Apply Magic Color shadow-removal & crisp readability enhancement.
     */
    suspend fun runAutoScan(
        source: Bitmap,
        filterMode: ScanFilterMode = ScanFilterMode.MAGIC_COLOR
    ): AutoScanResult = withContext(Dispatchers.Default) {
        if (source.isRecycled || source.width < 20 || source.height < 20) {
            return@withContext AutoScanResult(bitmap = source, rotatedDegrees = 0f, perspectiveWarped = false)
        }
        try {
            // Step 1: Try perspective quad crop first while dark background borders are visible
            val quad = detectDocumentQuad(source)
            val warped = if (quad != null) warpPerspective(source, quad) else null
            val base = warped ?: source

            // Step 2: Auto-orient upright & straighten text skew
            val (oriented, deg) = autoOrientAndDeskew(base)
            if (warped != null && warped !== oriented && warped !== source && !warped.isRecycled) warped.recycle()

            // Step 3: If quad warp wasn't confident, apply gentle safe bounds crop
            val finalCropped = if (warped == null && oriented.width >= 20 && oriented.height >= 20) {
                val bounds = detectDocumentBounds(oriented)
                val x = (bounds.leftFraction * oriented.width).toInt().coerceIn(0, max(0, oriented.width - 10))
                val y = (bounds.topFraction * oriented.height).toInt().coerceIn(0, max(0, oriented.height - 10))
                val w = ((bounds.rightFraction - bounds.leftFraction) * oriented.width).toInt().coerceIn(10, oriented.width - x)
                val h = ((bounds.bottomFraction - bounds.topFraction) * oriented.height).toInt().coerceIn(10, oriented.height - y)
                if (x > 0 || y > 0 || w < oriented.width || h < oriented.height) {
                    runCatching { Bitmap.createBitmap(oriented, x, y, w, h) }.getOrDefault(oriented)
                } else oriented
            } else oriented

            val enhanced = applyFilter(finalCropped, brightness = 0f, contrast = 1.05f, filterMode = filterMode)
            if (finalCropped !== oriented && finalCropped !== enhanced && finalCropped !== source && !finalCropped.isRecycled) finalCropped.recycle()
            if (oriented !== enhanced && oriented !== source && !oriented.isRecycled) oriented.recycle()

            AutoScanResult(
                bitmap = enhanced,
                rotatedDegrees = deg,
                perspectiveWarped = warped != null
            )
        } catch (_: Throwable) {
            AutoScanResult(bitmap = source, rotatedDegrees = 0f, perspectiveWarped = false)
        }
    }

    /**
     * Convenience wrapper for importing a Gallery photo directly into DocumentEditorScreen:
     * loads EXIF-corrected image, runs CamScanner auto-scan & clarity enhance, and saves HD JPEG.
     */
    suspend fun autoScanGalleryToFile(
        context: Context,
        uri: Uri,
        targetFile: File,
        filterMode: ScanFilterMode = ScanFilterMode.MAGIC_COLOR
    ): String? = withContext(Dispatchers.IO) {
        val loaded = loadCorrectedBitmap(context, uri, maxDimension = 1800) ?: return@withContext null
        try {
            val scanned = runAutoScan(loaded, filterMode = filterMode)
            try {
                saveBitmapHdJpeg(scanned.bitmap, targetFile, quality = 94)
            } finally {
                if (scanned.bitmap !== loaded && !scanned.bitmap.isRecycled) scanned.bitmap.recycle()
            }
        } catch (_: Throwable) {
            null
        } finally {
            if (!loaded.isRecycled) loaded.recycle()
        }
    }

    /**
     * Detects a bright rectangular/trapezoidal document resting on a darker background
     * and returns its 4 corners in [TL, TR, BR, BL] normalized image coordinates.
     */
    fun detectDocumentQuad(source: Bitmap): Array<PointF>? {
        if (source.isRecycled || source.width < 20 || source.height < 20) return null
        val w = 160
        val h = max(8, (source.height.toFloat() / source.width * w).toInt())
        val small = try {
            Bitmap.createScaledBitmap(source, w, h, true)
        } catch (_: Throwable) {
            return null
        }
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== source && !small.isRecycled) small.recycle()

        fun luma(x: Int, y: Int): Int {
            val c = pixels[y * w + x]
            return (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }

        // Measure border background brightness vs center document brightness
        var borderSum = 0L
        var borderCount = 0
        for (x in 0 until w step 2) {
            borderSum += luma(x, 1) + luma(x, h - 2)
            borderCount += 2
        }
        for (y in 0 until h step 2) {
            borderSum += luma(1, y) + luma(w - 2, y)
            borderCount += 2
        }
        val borderMean = (borderSum / max(1, borderCount)).toInt()

        var centerSum = 0L
        var centerCount = 0
        for (y in h / 3 until (h * 2) / 3 step 2) {
            for (x in w / 3 until (w * 2) / 3 step 2) {
                centerSum += luma(x, y)
                centerCount++
            }
        }
        val centerMean = (centerSum / max(1, centerCount)).toInt()

        // Only run quad warp when there is a meaningful contrast separating paper from background
        if (centerMean - borderMean < 22) return null
        val threshold = borderMean + ((centerMean - borderMean) * 0.45f).toInt()

        // Find extreme corners using (x+y) and (x-y) projections of bright document pixels
        var minSum = Int.MAX_VALUE
        var maxSum = Int.MIN_VALUE
        var minDiff = Int.MAX_VALUE
        var maxDiff = Int.MIN_VALUE
        var tl: PointF? = null
        var br: PointF? = null
        var tr: PointF? = null
        var bl: PointF? = null
        var brightPixels = 0

        for (y in 2 until h - 2) {
            for (x in 2 until w - 2) {
                if (luma(x, y) >= threshold) {
                    // Require at least one bright neighbor to ignore isolated specular specks
                    val n = (if (luma(x + 1, y) >= threshold) 1 else 0) +
                        (if (luma(x - 1, y) >= threshold) 1 else 0) +
                        (if (luma(x, y + 1) >= threshold) 1 else 0) +
                        (if (luma(x, y - 1) >= threshold) 1 else 0)
                    if (n >= 2) {
                        brightPixels++
                        val s = x + y
                        val d = x - y
                        if (s < minSum) { minSum = s; tl = PointF(x.toFloat(), y.toFloat()) }
                        if (s > maxSum) { maxSum = s; br = PointF(x.toFloat(), y.toFloat()) }
                        if (d > maxDiff) { maxDiff = d; tr = PointF(x.toFloat(), y.toFloat()) }
                        if (d < minDiff) { minDiff = d; bl = PointF(x.toFloat(), y.toFloat()) }
                    }
                }
            }
        }

        val coverage = brightPixels.toFloat() / (w * h)
        if (coverage !in 0.22f..0.95f) return null
        if (tl == null || tr == null || br == null || bl == null) return null

        val sx = source.width.toFloat() / w
        val sy = source.height.toFloat() / h
        return arrayOf(
            PointF(tl.x * sx, tl.y * sy),
            PointF(tr.x * sx, tr.y * sy),
            PointF(br.x * sx, br.y * sy),
            PointF(bl.x * sx, bl.y * sy)
        )
    }

    private fun warpPerspective(source: Bitmap, quad: Array<PointF>): Bitmap? {
        return try {
            val tl = quad[0]; val tr = quad[1]; val br = quad[2]; val bl = quad[3]
            val topW = hypot(tr.x - tl.x, tr.y - tl.y)
            val botW = hypot(br.x - bl.x, br.y - bl.y)
            val leftH = hypot(bl.x - tl.x, bl.y - tl.y)
            val rightH = hypot(br.x - tr.x, br.y - tr.y)
            val dstW = max(topW, botW).toInt().coerceIn(200, source.width)
            val dstH = max(leftH, rightH).toInt().coerceIn(200, source.height)

            // Reject wildly distorted degenerate quads
            if (dstW < source.width * 0.35f || dstH < source.height * 0.35f) return null

            val srcPts = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
            val dstPts = floatArrayOf(0f, 0f, dstW.toFloat(), 0f, dstW.toFloat(), dstH.toFloat(), 0f, dstH.toFloat())
            val matrix = Matrix()
            if (!matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) return null

            val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            out
        } catch (_: Throwable) {
            null
        }
    }

    fun detectDocumentBounds(source: Bitmap): CropBounds {
        if (source.isRecycled || source.width < 20 || source.height < 20) return CropBounds()
        return try {
            val w = 160
            val h = max(8, (source.height.toFloat() / source.width * w).toInt())
            val small = Bitmap.createScaledBitmap(source, w, h, true)
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)

            fun luma(x: Int, y: Int): Int {
                val c = pixels[y * w + x]
                return (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
            }

            val rowEnergy = IntArray(h)
            val colEnergy = IntArray(w)
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val gx = abs(luma(x + 1, y) - luma(x - 1, y))
                    val gy = abs(luma(x, y + 1) - luma(x, y - 1))
                    if (gx + gy > 36) {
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

            if (small !== source && !small.isRecycled) small.recycle()

            val l = (left.toFloat() / w).coerceIn(0f, 0.25f)
            val t = (top.toFloat() / h).coerceIn(0f, 0.25f)
            val r = ((right + 1).toFloat() / w).coerceIn(0.75f, 1f)
            val b = ((bottom + 1).toFloat() / h).coerceIn(0.75f, 1f)
            if ((r - l) > 0.55f && (b - t) > 0.55f) CropBounds(l, t, r, b) else CropBounds()
        } catch (_: Throwable) {
            CropBounds()
        }
    }

    suspend fun applyEditsAsync(
        source: Bitmap,
        crop: CropBounds,
        brightness: Float,
        contrast: Float,
        autoEnhance: Boolean,
        filterMode: ScanFilterMode = if (autoEnhance) ScanFilterMode.MAGIC_COLOR else ScanFilterMode.ORIGINAL
    ): Bitmap = withContext(Dispatchers.Default) {
        applyEdits(source, crop, brightness, contrast, autoEnhance, filterMode)
    }

    fun applyEdits(
        source: Bitmap,
        crop: CropBounds,
        brightness: Float,
        contrast: Float,
        autoEnhance: Boolean,
        filterMode: ScanFilterMode = if (autoEnhance) ScanFilterMode.MAGIC_COLOR else ScanFilterMode.ORIGINAL
    ): Bitmap {
        if (source.isRecycled || source.width < 12 || source.height < 12) return source
        return try {
            val x = (crop.leftFraction * source.width).toInt().coerceIn(0, max(0, source.width - 10))
            val y = (crop.topFraction * source.height).toInt().coerceIn(0, max(0, source.height - 10))
            val w = ((crop.rightFraction - crop.leftFraction) * source.width).toInt().coerceIn(10, source.width - x)
            val h = ((crop.bottomFraction - crop.topFraction) * source.height).toInt().coerceIn(10, source.height - y)
            val cropped = Bitmap.createBitmap(source, x, y, w, h)
            val result = applyFilter(cropped, brightness, contrast, filterMode)
            if (cropped !== result && cropped !== source && !cropped.isRecycled) cropped.recycle()
            result
        } catch (_: Throwable) {
            source
        }
    }

    /**
     * CamScanner-grade enhancement:
     * - MAGIC_COLOR: normalizes uneven lighting/shadows against a smooth background map,
     *   whitening paper while preserving sharp ink, colored seals, and ID photos.
     * - BLACK_AND_WHITE: crisp high-contrast photocopy mode for text documents.
     * - ORIGINAL: respects user brightness/contrast sliders only.
     */
    private fun applyFilter(
        source: Bitmap,
        brightness: Float,
        contrast: Float,
        filterMode: ScanFilterMode
    ): Bitmap {
        return try {
            when (filterMode) {
                ScanFilterMode.ORIGINAL -> applyColorMatrix(source, brightness, contrast, saturation = 1f)
                ScanFilterMode.MAGIC_COLOR -> {
                    val flattened = removeShadowsMagicColor(source)
                    val out = applyColorMatrix(flattened, brightness + 6f, (contrast * 1.16f).coerceIn(0.6f, 2.2f), saturation = 1.06f)
                    if (flattened !== out && flattened !== source && !flattened.isRecycled) flattened.recycle()
                    out
                }
                ScanFilterMode.BLACK_AND_WHITE -> {
                    val flattened = removeShadowsMagicColor(source)
                    val out = applyColorMatrix(flattened, brightness + 16f, (contrast * 1.75f).coerceIn(1.2f, 2.6f), saturation = 0f)
                    if (flattened !== out && flattened !== source && !flattened.isRecycled) flattened.recycle()
                    out
                }
            }
        } catch (_: Throwable) {
            source
        }
    }

    private fun applyColorMatrix(
        source: Bitmap,
        brightness: Float,
        contrast: Float,
        saturation: Float
    ): Bitmap {
        return try {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val translate = (-.5f * contrast + .5f) * 255f + brightness
            val cm = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            if (saturation != 1f) {
                val sat = ColorMatrix().apply { setSaturation(saturation) }
                cm.postConcat(sat)
            }
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
            canvas.drawBitmap(source, 0f, 0f, paint)
            out
        } catch (_: Throwable) {
            source
        }
    }

    /**
     * Fast local illumination normalization: estimates paper brightness on a coarse grid
     * and scales pixels gently toward crisp white paper without blowing out stamps or photos.
     */
    private fun removeShadowsMagicColor(source: Bitmap): Bitmap {
        return try {
            val w = source.width
            val h = source.height
            val bgW = 16
            val bgH = 16
            val tiny = Bitmap.createScaledBitmap(source, bgW, bgH, true)
            val bgPixels = IntArray(bgW * bgH)
            tiny.getPixels(bgPixels, 0, bgW, 0, 0, bgW, bgH)
            tiny.recycle()

            // Precompute inverse background gain factors (target / bg) using integer fixed-point math (scale 256)
            val gainR = IntArray(bgW * bgH)
            val gainG = IntArray(bgW * bgH)
            val gainB = IntArray(bgW * bgH)
            val targetFixed = 248 * 256
            for (i in bgPixels.indices) {
                val c = bgPixels[i]
                val r = max(135, (c ushr 16) and 0xFF)
                val g = max(135, (c ushr 8) and 0xFF)
                val b = max(135, c and 0xFF)
                gainR[i] = targetFixed / r
                gainG[i] = targetFixed / g
                gainB[i] = targetFixed / b
            }

            // Precompute horizontal interpolation indices once (avoids per-pixel float division)
            val x0Arr = IntArray(w)
            val x1Arr = IntArray(w)
            val wxArr = IntArray(w)
            val maxW = max(1, w - 1)
            val maxH = max(1, h - 1)
            for (x in 0 until w) {
                val fx = (x * (bgW - 1) * 256) / maxW
                val i0 = (fx ushr 8).coerceIn(0, bgW - 1)
                x0Arr[x] = i0
                x1Arr[x] = min(bgW - 1, i0 + 1)
                wxArr[x] = fx and 0xFF
            }

            val rowR = IntArray(w)
            val rowG = IntArray(w)
            val rowB = IntArray(w)
            val allPixels = IntArray(w * h)
            source.getPixels(allPixels, 0, w, 0, 0, w, h)

            for (y in 0 until h) {
                val fy = (y * (bgH - 1) * 256) / maxH
                val y0 = (fy ushr 8).coerceIn(0, bgH - 1)
                val y1 = min(bgH - 1, y0 + 1)
                val wy = fy and 0xFF
                val invWy = 256 - wy
                val rowOff0 = y0 * bgW
                val rowOff1 = y1 * bgW

                // Compute smooth gain row once per scanline using integer bilinear interpolation
                for (x in 0 until w) {
                    val x0 = x0Arr[x]
                    val x1 = x1Arr[x]
                    val wx = wxArr[x]
                    val invWx = 256 - wx

                    val i00 = rowOff0 + x0
                    val i10 = rowOff0 + x1
                    val i01 = rowOff1 + x0
                    val i11 = rowOff1 + x1

                    val topR = (gainR[i00] * invWx + gainR[i10] * wx) ushr 8
                    val botR = (gainR[i01] * invWx + gainR[i11] * wx) ushr 8
                    rowR[x] = (topR * invWy + botR * wy) ushr 8

                    val topG = (gainG[i00] * invWx + gainG[i10] * wx) ushr 8
                    val botG = (gainG[i01] * invWx + gainG[i11] * wx) ushr 8
                    rowG[x] = (topG * invWy + botG * wy) ushr 8

                    val topB = (gainB[i00] * invWx + gainB[i10] * wx) ushr 8
                    val botB = (gainB[i01] * invWx + gainB[i11] * wx) ushr 8
                    rowB[x] = (topB * invWy + botB * wy) ushr 8
                }

                val base = y * w
                for (x in 0 until w) {
                    val idx = base + x
                    val c = allPixels[idx]
                    val nr = (((c ushr 16) and 0xFF) * rowR[x]) ushr 8
                    val ng = (((c ushr 8) and 0xFF) * rowG[x]) ushr 8
                    val nb = ((c and 0xFF) * rowB[x]) ushr 8
                    val cr = if (nr > 255) 255 else nr
                    val cg = if (ng > 255) 255 else ng
                    val cb = if (nb > 255) 255 else nb
                    allPixels[idx] = (0xFF shl 24) or (cr shl 16) or (cg shl 8) or cb
                }
            }

            Bitmap.createBitmap(allPixels, w, h, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) {
            source
        }
    }

    suspend fun saveBitmapHdJpeg(bitmap: Bitmap, targetFile: File, quality: Int = 94): String =
        withContext(Dispatchers.IO) {
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            targetFile.absolutePath
        }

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
        try {
            val pageWidth = 595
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
                frontPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { "Front Side" to it },
                backPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { "Back Side" to it }
            )

            if (imagePaths.isEmpty()) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawText(docName.take(60), margin.toFloat(), 58f, titlePaint)
                canvas.drawText("Holder: ${holderName.take(36)}   |   ID: ${docNumber.take(32)}", margin.toFloat(), 80f, subPaint)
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
                    canvas.drawText(docName.take(60), margin.toFloat(), 48f, titlePaint)
                    canvas.drawText("$label • Holder: ${holderName.take(32)} • ID: ${docNumber.take(28)}", margin.toFloat(), 66f, subPaint)

                    val bmp = loadBitmapFromFile(path, maxDimension = 1400)
                    if (bmp != null) {
                        try {
                            if (!bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                                val availW = pageWidth - margin * 2
                                val availH = pageHeight - 130
                                val scale = min(availW.toFloat() / bmp.width, availH.toFloat() / bmp.height)
                                val drawW = max(1, (bmp.width * scale).toInt())
                                val drawH = max(1, (bmp.height * scale).toInt())
                                val left = (pageWidth - drawW) / 2
                                val top = 88
                                canvas.drawBitmap(bmp, null, Rect(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                            }
                        } finally {
                            if (!bmp.isRecycled) bmp.recycle()
                        }
                    }
                    pdf.finishPage(page)
                }

                if (ocrText.isNotBlank()) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, imagePaths.size + 1).create()
                    val page = pdf.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawText("${docName.take(48)} — Extracted Text", margin.toFloat(), 48f, titlePaint)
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
            outputFile
        } finally {
            runCatching { pdf.close() }
        }
    }
}
