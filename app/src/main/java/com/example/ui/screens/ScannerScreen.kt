package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.repository.VaultRepository
import com.example.scanner.CropBounds
import com.example.scanner.ImageProcessor
import com.example.scanner.OcrScriptMode
import com.example.scanner.OfflineOcrEngine
import com.example.scanner.ScanFilterMode
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ScannerBackdrop
import com.example.util.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full CameraX document scanner with glass frame overlay, runtime camera permission,
 * gallery Photo Picker, PDF import, automatic edge detection crop, rotation,
 * brightness/contrast enhancement, HD save, and offline ML Kit OCR (EN + Nepali Devanagari).
 */
@Composable
fun ScannerScreen(
    scanSide: String,
    categoryKey: String = "",
    repository: VaultRepository,
    onResultSaved: (imagePath: String?, side: String, ocrText: String?, pdfPath: String?) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewSourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropBounds by remember { mutableStateOf(CropBounds()) }
    var cropMargin by remember { mutableFloatStateOf(0f) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1.05f) }
    var filterMode by remember { mutableStateOf(ScanFilterMode.MAGIC_COLOR) }

    var ocrMode by remember {
        mutableStateOf(
            when {
                categoryKey.equals("passport", ignoreCase = true) -> OcrScriptMode.LATIN
                categoryKey.equals("citizenship", ignoreCase = true) && scanSide.equals("FRONT", ignoreCase = true) -> OcrScriptMode.DEVANAGARI
                else -> OcrScriptMode.BOTH
            }
        )
    }
    var ocrText by remember { mutableStateOf("") }
    var isOcrBusy by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var isAutoScanning by remember { mutableStateOf(false) }
    var scanStatusHint by remember { mutableStateOf<String?>(null) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    LaunchedEffect(previewSourceBitmap, cropBounds, cropMargin, brightness, contrast, filterMode) {
        val src = previewSourceBitmap ?: return@LaunchedEffect
        if (src.isRecycled) return@LaunchedEffect
        if (editedBitmap != null) delay(30)
        val inset = cropMargin.coerceIn(0f, 0.2f)
        val effectiveCrop = CropBounds(
            leftFraction = (cropBounds.leftFraction + inset).coerceAtMost(0.4f),
            topFraction = (cropBounds.topFraction + inset).coerceAtMost(0.4f),
            rightFraction = (cropBounds.rightFraction - inset).coerceAtLeast(0.6f),
            bottomFraction = (cropBounds.bottomFraction - inset).coerceAtLeast(0.6f)
        )
        editedBitmap = runCatching {
            ImageProcessor.applyEditsAsync(
                source = src,
                crop = effectiveCrop,
                brightness = brightness,
                contrast = contrast,
                autoEnhance = filterMode != ScanFilterMode.ORIGINAL,
                filterMode = filterMode
            )
        }.getOrDefault(src)
    }

    suspend fun ingestScannedBitmap(loaded: Bitmap) {
        isAutoScanning = true
        try {
            val auto = ImageProcessor.runAutoScan(loaded, filterMode = ScanFilterMode.ORIGINAL)
            val fastPreview = withContext(Dispatchers.Default) {
                ImageProcessor.scaleDownForPreview(auto.bitmap, maxDimension = 960)
            }
            rawBitmap = auto.bitmap
            previewSourceBitmap = fastPreview
            cropBounds = CropBounds()
            cropMargin = 0f
            brightness = 0f
            contrast = 1.05f
            filterMode = ScanFilterMode.MAGIC_COLOR
            ocrText = ""
            scanStatusHint = buildString {
                if (auto.rotatedDegrees != 0f) {
                    append(if (s.isNepali) "फोटो सीधा गरियो (${auto.rotatedDegrees.toInt()}°)" else "Auto-rotated ${auto.rotatedDegrees.toInt()}°")
                }
                if (auto.perspectiveWarped) {
                    if (isNotEmpty()) append(" • ")
                    append(if (s.isNepali) "किनारा स्वतः मिलाइयो" else "Edges straightened")
                }
                if (isEmpty()) {
                    append(if (s.isNepali) "क्लियर स्क्यान तयार छ" else "Clear scan ready")
                }
            }
        } catch (_: Throwable) {
            rawBitmap = loaded
            previewSourceBitmap = loaded
            ocrText = ""
            scanStatusHint = if (s.isNepali) "फोटो लोड भयो" else "Photo loaded"
        } finally {
            isAutoScanning = false
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isAutoScanning = true
                try {
                    val bmp = ImageProcessor.loadCorrectedBitmap(context, uri)
                    if (bmp != null) {
                        ingestScannedBitmap(bmp)
                    }
                } catch (_: Throwable) {
                    // Handled safely in finally
                } finally {
                    isAutoScanning = false
                }
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPdf = runCatching {
                    repository.importUriToVault(uri, repository.vaultPdfsDir, "pdf", "imported")
                }.getOrNull()
                if (savedPdf != null) {
                    onResultSaved(null, scanSide, null, savedPdf)
                }
            }
        }
    }

    if (rawBitmap == null) {
        // LIVE CAMERA VIEWFINDER
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ScannerBackdrop)
                .padding(contentPadding)
        ) {
            if (hasCameraPermission) {
                key(useFrontCamera) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).also { previewView ->
                                previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val preferred = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                                        else CameraSelector.DEFAULT_BACK_CAMERA
                                        val fallback = if (useFrontCamera) CameraSelector.DEFAULT_BACK_CAMERA
                                        else CameraSelector.DEFAULT_FRONT_CAMERA
                                        val selector = when {
                                            provider.hasCamera(preferred) -> preferred
                                            provider.hasCamera(fallback) -> fallback
                                            else -> null
                                        }
                                        if (selector == null) {
                                            cameraError = if (s.isNepali) "क्यामेरा उपलब्ध छैन। ग्यालरी वा PDF प्रयोग गर्नुहोस्।"
                                            else "No camera available. Use Gallery or PDF below."
                                        } else {
                                            cameraError = null
                                            provider.unbindAll()
                                            provider.bindToLifecycle(
                                                lifecycleOwner,
                                                selector,
                                                preview,
                                                imageCapture
                                            )
                                        }
                                    } catch (e: Exception) {
                                        cameraError = if (s.isNepali) "क्यामेरा सुरु हुन सकेन। ग्यालरी वा PDF प्रयोग गर्नुहोस्।"
                                        else "Camera failed to start: ${e.localizedMessage ?: "Use Gallery or PDF"}"
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Document Alignment Glass Frame Overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 110.dp)
                        .border(2.dp, PureWhite.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                ) {
                    Text(
                        text = s.alignDocHint,
                        color = PureWhite,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            } else {
                // Camera Permission Rationale Card
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    contentPadding = PaddingValues(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(44.dp))
                        Text(s.cameraPermissionTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            s.cameraPermissionDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(s.grantPermission)
                        }
                    }
                }
            }

            // Subtle top scrim keeps back arrow & label readable over white walls/documents
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.52f), Color.Transparent)
                        )
                    )
            )

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.65f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back, tint = PureWhite)
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = CrimsonPrimary.copy(alpha = 0.92f)) {
                    Text(
                        text = if (scanSide == "BACK") s.scanBack else s.scanFront,
                        color = PureWhite,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                if (hasCameraPermission) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.65f)) {
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            modifier = Modifier.testTag("switch_camera_button")
                        ) {
                            Icon(
                                Icons.Outlined.FlipCameraAndroid,
                                contentDescription = if (s.isNepali) "क्यामेरा बदल्नुहोस्" else "Switch camera",
                                tint = PureWhite
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            // Camera Error Banner (if camera binding or capture fails)
            cameraError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonPrimary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 20.dp, end = 20.dp, bottom = 128.dp)
                ) {
                    Text(
                        text = err,
                        color = PureWhite,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Bottom Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.24f),
                        onClick = {
                            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Image, contentDescription = s.importGallery, tint = PureWhite)
                        }
                    }
                    Text(s.importGallery, color = PureWhite, style = MaterialTheme.typography.labelSmall)
                }

                // Shutter button
                Surface(
                    shape = CircleShape,
                    color = CrimsonPrimary,
                    border = BorderStroke(4.dp, PureWhite),
                    enabled = !isCapturing,
                    onClick = {
                        if (!hasCameraPermission) {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                            return@Surface
                        }
                        isCapturing = true
                        cameraError = null
                        val tempFile = File(File(context.cacheDir, "camera_tmp").apply { mkdirs() }, "scan_${System.currentTimeMillis()}.jpg")
                        val opts = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                        try {
                            imageCapture.takePicture(
                                opts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            try {
                                                val bmp = ImageProcessor.loadCorrectedBitmap(context, Uri.fromFile(tempFile))
                                                if (bmp != null) {
                                                    ingestScannedBitmap(bmp)
                                                } else {
                                                    cameraError = if (s.isNepali) "फोटो पढ्न सकिएन। ग्यालरीबाट छान्नुहोस्।"
                                                    else "Could not read photo. Please try again or pick from Gallery."
                                                }
                                            } catch (_: Throwable) {
                                                cameraError = if (s.isNepali) "फोटो प्रशोधन गर्न सकिएन। ग्यालरीबाट छान्नुहोस्।"
                                                else "Could not process photo. Try picking from Gallery."
                                            } finally {
                                                isCapturing = false
                                                runCatching { tempFile.delete() }
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        runCatching { tempFile.delete() }
                                        cameraError = if (s.isNepali) "फोटो खिच्न सकिएन। ग्यालरी वा PDF प्रयोग गर्नुहोस्।"
                                        else "Capture failed. Try Gallery or PDF below."
                                    }
                                }
                            )
                        } catch (_: Throwable) {
                            isCapturing = false
                            runCatching { tempFile.delete() }
                            cameraError = if (s.isNepali) "क्यामेरा तयार छैन। ग्यालरी वा PDF प्रयोग गर्नुहोस्।"
                            else "Camera is not ready. Try Gallery or PDF below."
                        }
                    },
                    modifier = Modifier.size(74.dp).testTag("camera_shutter_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCapturing) {
                            CircularProgressIndicator(color = PureWhite, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                        } else {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = s.capturePhoto, tint = PureWhite, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.24f),
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) }
                    ) {
                        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = s.importPdf, tint = PureWhite)
                        }
                    }
                    Text(s.importPdf, color = PureWhite, style = MaterialTheme.typography.labelSmall)
                }
            }

            if (isAutoScanning) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(shape = RoundedCornerShape(18.dp), color = PureWhite, shadowElevation = 6.dp) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = CrimsonPrimary)
                            Text(
                                text = if (s.isNepali) "स्क्यान मिलाएर क्लियर गरिँदैछ..." else "Auto-straightening & enhancing...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    } else {
        // CROP, ENHANCE & OFFLINE OCR REVIEW
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { rawBitmap = null; previewSourceBitmap = null; editedBitmap = null }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back, tint = CrimsonPrimary)
                    }
                    Text(s.cropAndEnhance, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Row {
                    IconButton(onClick = {
                        val curRaw = rawBitmap ?: return@IconButton
                        if (curRaw.isRecycled) return@IconButton
                        scope.launch {
                            runCatching {
                                val (rotRaw, rotPrev) = withContext(Dispatchers.Default) {
                                    val r = ImageProcessor.rotateBitmap(curRaw, -90f)
                                    r to ImageProcessor.scaleDownForPreview(r, maxDimension = 960)
                                }
                                rawBitmap = rotRaw
                                previewSourceBitmap = rotPrev
                            }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.RotateLeft, contentDescription = s.rotateLeft, tint = CrimsonPrimary)
                    }
                    IconButton(onClick = {
                        val curRaw = rawBitmap ?: return@IconButton
                        if (curRaw.isRecycled) return@IconButton
                        scope.launch {
                            runCatching {
                                val (rotRaw, rotPrev) = withContext(Dispatchers.Default) {
                                    val r = ImageProcessor.rotateBitmap(curRaw, 90f)
                                    r to ImageProcessor.scaleDownForPreview(r, maxDimension = 960)
                                }
                                rawBitmap = rotRaw
                                previewSourceBitmap = rotPrev
                            }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = s.rotateRight, tint = CrimsonPrimary)
                    }
                }
            }

            // Enhanced HD Preview
            GlassCard(contentPadding = PaddingValues(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    editedBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = s.scannerTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    scanStatusHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }

            // Adjustment Sliders + CamScanner Filter Mode Chips
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ScanFilterMode.MAGIC_COLOR to if (s.isNepali) "क्लियर कलर" else "Magic Color",
                            ScanFilterMode.BLACK_AND_WHITE to if (s.isNepali) "B&W क्लियर" else "B&W Doc",
                            ScanFilterMode.ORIGINAL to if (s.isNepali) "ओरिजिनल" else "Original"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Crop, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                        Text(s.cropMargin, style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = cropMargin,
                        onValueChange = { cropMargin = it },
                        valueRange = 0f..0.18f,
                        colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                    )

                    Text("${s.brightness}: ${brightness.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it },
                        valueRange = -50f..50f,
                        colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                    )

                    Text("${s.contrast}: ${String.format("%.2f", contrast)}x", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = contrast,
                        onValueChange = { contrast = it },
                        valueRange = 0.7f..1.8f,
                        colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                    )
                }
            }

            // Offline ML Kit OCR Panel
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.ocrTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            OcrScriptMode.BOTH to s.ocrLanguageBoth,
                            OcrScriptMode.DEVANAGARI to s.ocrLanguageDevanagari,
                            OcrScriptMode.LATIN to s.ocrLanguageLatin
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = ocrMode == mode,
                                onClick = { ocrMode = mode },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonSoft,
                                    selectedLabelColor = CrimsonPrimary
                                )
                            )
                        }
                    }

                    OutlinedButton(
                        enabled = !isOcrBusy && editedBitmap != null,
                        onClick = {
                            val bmp = editedBitmap ?: return@OutlinedButton
                            if (bmp.isRecycled) return@OutlinedButton
                            scope.launch {
                                isOcrBusy = true
                                try {
                                    val res = OfflineOcrEngine.recognizeText(
                                        bitmap = bmp,
                                        mode = ocrMode,
                                        categoryKey = categoryKey,
                                        side = scanSide
                                    )
                                    ocrText = res.fullText.ifBlank { s.ocrNoText }
                                } catch (_: Throwable) {
                                    ocrText = s.ocrNoText
                                } finally {
                                    isOcrBusy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("run_ocr_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isOcrBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CrimsonPrimary)
                        } else {
                            Icon(Icons.Outlined.TextSnippet, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(if (isOcrBusy) s.ocrRunning else s.extractOcr)
                    }

                    OutlinedTextField(
                        value = ocrText,
                        onValueChange = { ocrText = it },
                        placeholder = { Text(s.ocrHint) },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Text(s.ocrDisclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Button(
                enabled = !isSaving && rawBitmap != null,
                onClick = {
                    val fullRaw = rawBitmap ?: return@Button
                    if (fullRaw.isRecycled) return@Button
                    scope.launch {
                        isSaving = true
                        try {
                            val inset = cropMargin.coerceIn(0f, 0.2f)
                            val effectiveCrop = CropBounds(
                                leftFraction = (cropBounds.leftFraction + inset).coerceAtMost(0.4f),
                                topFraction = (cropBounds.topFraction + inset).coerceAtMost(0.4f),
                                rightFraction = (cropBounds.rightFraction - inset).coerceAtLeast(0.6f),
                                bottomFraction = (cropBounds.bottomFraction - inset).coerceAtLeast(0.6f)
                            )
                            val hdBitmap = ImageProcessor.applyEditsAsync(
                                source = fullRaw,
                                crop = effectiveCrop,
                                brightness = brightness,
                                contrast = contrast,
                                autoEnhance = filterMode != ScanFilterMode.ORIGINAL,
                                filterMode = filterMode
                            )
                            val file = repository.newVaultImageFile(if (scanSide == "BACK") "back" else "front")
                            val path = ImageProcessor.saveBitmapHdJpeg(hdBitmap, file, quality = 94)
                            if (hdBitmap !== fullRaw && !hdBitmap.isRecycled) hdBitmap.recycle()
                            val cleanOcr = ocrText.takeIf { it.isNotBlank() && it != s.ocrNoText }
                            isSaving = false
                            onResultSaved(path, scanSide, cleanOcr, null)
                        } catch (_: Throwable) {
                            isSaving = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_scan_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PureWhite)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Outlined.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                }
                Text(s.saveImage, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
