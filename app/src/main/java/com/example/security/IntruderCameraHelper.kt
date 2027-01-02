package com.example.security

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.max

/**
 * Silent headless CameraX front-camera selfie capture for wrong PIN security alerts.
 * - Never shows a preview or interrupts PIN entry.
 * - Always unbinds the camera immediately after capture so normal scanner usage stays unaffected.
 */
object IntruderCameraHelper {

    private val captureMutex = Mutex()

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun captureFrontSelfieHeadless(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        outputFile: File
    ): File? = captureMutex.withLock {
        if (!hasCameraPermission(context)) return@withLock null
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            return@withLock null
        }

        val tempFile = File(context.cacheDir, "intruder_tmp_${System.currentTimeMillis()}.jpg")
        var provider: ProcessCameraProvider? = null

        try {
            val resolvedProvider: ProcessCameraProvider = withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine<ProcessCameraProvider?> { cont ->
                    val future = ProcessCameraProvider.getInstance(context)
                    future.addListener({
                        runCatching { future.get() }
                            .onSuccess { if (cont.isActive) cont.resume(it) }
                            .onFailure { if (cont.isActive) cont.resume(null) }
                    }, ContextCompat.getMainExecutor(context))
                }
            } ?: return@withLock null

            provider = resolvedProvider

            val captureUseCase: ImageCapture = withContext(Dispatchers.Main.immediate) {
                runCatching {
                    if (!resolvedProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        return@withContext null
                    }
                    if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        return@withContext null
                    }
                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    resolvedProvider.unbindAll()
                    resolvedProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        imageCapture
                    )
                    imageCapture
                }.getOrNull()
            } ?: return@withLock null

            // Allow front-camera AE/AWB sensor frames to settle so photo isn't dark
            delay(380L)

            val captured = withTimeoutOrNull(4500L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val outputOpts = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                    captureUseCase.takePicture(
                        outputOpts,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                if (cont.isActive) cont.resume(true)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                if (cont.isActive) cont.resume(false)
                            }
                        }
                    )
                }
            } ?: false

            if (!captured || !tempFile.exists() || tempFile.length() <= 0L) {
                return@withLock null
            }

            withContext(Dispatchers.IO) {
                saveOrientedCompactJpeg(tempFile, outputFile)
            }
        } catch (_: Exception) {
            null
        } finally {
            withContext(Dispatchers.Main.immediate) {
                runCatching { provider?.unbindAll() }
            }
            runCatching {
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    private fun saveOrientedCompactJpeg(sourceFile: File, destFile: File): File? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            val maxDim = 720
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim * 2) {
                sample *= 2
            }
            val raw = BitmapFactory.decodeFile(
                sourceFile.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null

            val exifOrientation = ExifInterface(sourceFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            val matrix = Matrix()
            when (exifOrientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
            }

            val scale = maxDim.toFloat() / max(raw.width, raw.height).toFloat()
            if (scale < 1f) {
                matrix.postScale(scale, scale)
            }

            val finalBitmap = if (matrix.isIdentity) {
                raw
            } else {
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it !== raw) raw.recycle()
                }
            }

            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            if (finalBitmap !== raw) finalBitmap.recycle() else raw.recycle()
            if (destFile.exists() && destFile.length() > 0L) destFile else null
        } catch (_: Exception) {
            null
        }
    }
}
