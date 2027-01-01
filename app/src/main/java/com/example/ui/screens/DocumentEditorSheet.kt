package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.DocumentSideConfig
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.repository.VaultRepository
import com.example.scanner.ImageProcessor
import com.example.scanner.OcrScriptMode
import com.example.scanner.OfflineOcrEngine
import com.example.ui.components.DualDateField
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiringBg
import com.example.util.BsDate
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar
import com.example.util.ShareHelper
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorScreen(
    existingDocument: DocumentEntity?,
    initialCategoryId: Long? = null,
    members: List<FamilyMemberEntity>,
    categories: List<DocumentCategoryEntity>,
    repository: VaultRepository,
    pendingFrontOrBackPath: String?,
    pendingSide: String,
    pendingOcrText: String?,
    pendingPdfPath: String?,
    onConsumePendingScan: () -> Unit,
    onOpenScannerForSide: (String) -> Unit,
    onSave: (DocumentEntity) -> Unit,
    onDelete: (DocumentEntity) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    var name by remember(existingDocument?.id) { mutableStateOf(existingDocument?.name.orEmpty()) }
    var docNumber by remember(existingDocument?.id) { mutableStateOf(existingDocument?.documentNumber.orEmpty()) }
    var selectedMemberId by remember(existingDocument?.id) { mutableStateOf(existingDocument?.memberId) }
    var selectedCategoryId by remember(existingDocument?.id, initialCategoryId, categories) {
        mutableStateOf(
            existingDocument?.categoryId
                ?: initialCategoryId
                ?: categories.firstOrNull()?.id
                ?: 1L
        )
    }
    var issueAd by remember(existingDocument?.id) { mutableStateOf(existingDocument?.issueDateAdIso) }
    var issueBs by remember(existingDocument?.id) { mutableStateOf(existingDocument?.issueDateBsIso) }
    var expiryAd by remember(existingDocument?.id) { mutableStateOf(existingDocument?.expiryDateAdIso) }
    var expiryBs by remember(existingDocument?.id) { mutableStateOf(existingDocument?.expiryDateBsIso) }
    var authority by remember(existingDocument?.id) { mutableStateOf(existingDocument?.issuingAuthority.orEmpty()) }
    var frontPath by remember(existingDocument?.id) { mutableStateOf(existingDocument?.frontImagePath) }
    var backPath by remember(existingDocument?.id) { mutableStateOf(existingDocument?.backImagePath) }
    var pdfPath by remember(existingDocument?.id) { mutableStateOf(existingDocument?.pdfPath) }
    var notes by remember(existingDocument?.id) { mutableStateOf(existingDocument?.notes.orEmpty()) }
    var ocrField by remember(existingDocument?.id) {
        mutableStateOf(TextFieldValue(existingDocument?.ocrText.orEmpty()))
    }

    var isRunningOcr by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var catExpanded by remember { mutableStateOf(false) }
    var memExpanded by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    // Smart auto-fill helper: populates empty fields from OCR text without overwriting manual edits
    fun applyExtractedFields(parsed: com.example.scanner.ExtractedFields, forceFillNonEmpty: Boolean = false) {
        if ((docNumber.isBlank() || forceFillNonEmpty) && !parsed.documentNumber.isNullOrBlank()) {
            docNumber = parsed.documentNumber
        }
        if ((authority.isBlank() || forceFillNonEmpty) && !parsed.detectedAuthority.isNullOrBlank()) {
            authority = parsed.detectedAuthority
        }
        if (selectedMemberId == null && !parsed.detectedName.isNullOrBlank()) {
            val matched = members.find {
                it.fullName.equals(parsed.detectedName, ignoreCase = true) ||
                    it.fullName.contains(parsed.detectedName, ignoreCase = true) ||
                    parsed.detectedName.contains(it.fullName, ignoreCase = true)
            }
            if (matched != null) selectedMemberId = matched.id
        }
        if ((issueAd.isNullOrBlank() && issueBs.isNullOrBlank()) || forceFillNonEmpty) {
            val iso = OfflineOcrEngine.normalizeDateIso(parsed.detectedIssueDate)
            if (iso != null) {
                val yr = iso.substringBefore("-").toIntOrNull() ?: 0
                if (yr >= 2050) {
                    val bs = BsDate.parseOrNull(iso)
                    if (bs != null) {
                        issueBs = bs.toIsoString()
                        issueAd = NepaliCalendar.bsToAdIso(bs)
                    }
                } else {
                    val ad = NepaliCalendar.parseAdIso(iso)
                    if (ad != null) {
                        issueAd = NepaliCalendar.formatAdIso(ad.first, ad.second, ad.third)
                        issueBs = NepaliCalendar.adToBs(ad.first, ad.second, ad.third)?.toIsoString()
                    }
                }
            }
        }
        if ((expiryAd.isNullOrBlank() && expiryBs.isNullOrBlank()) || forceFillNonEmpty) {
            val iso = OfflineOcrEngine.normalizeDateIso(parsed.detectedExpiryDate)
            if (iso != null) {
                val yr = iso.substringBefore("-").toIntOrNull() ?: 0
                if (yr >= 2050) {
                    val bs = BsDate.parseOrNull(iso)
                    if (bs != null) {
                        expiryBs = bs.toIsoString()
                        expiryAd = NepaliCalendar.bsToAdIso(bs)
                    }
                } else {
                    val ad = NepaliCalendar.parseAdIso(iso)
                    if (ad != null) {
                        expiryAd = NepaliCalendar.formatAdIso(ad.first, ad.second, ad.third)
                        expiryBs = NepaliCalendar.adToBs(ad.first, ad.second, ad.third)?.toIsoString()
                    }
                }
            }
        }
        // Gather extra parsed fields cleanly into one single-line note so nothing gets lost
        val extraParts = listOfNotNull(
            parsed.detectedName?.takeIf { selectedMemberId == null }?.let { "Name: $it" },
            parsed.detectedDob?.let { "DOB: $it" },
            parsed.detectedAddress?.let { "Addr: $it" }
        )
        if ((notes.isBlank() || forceFillNonEmpty) && extraParts.isNotEmpty()) {
            notes = extraParts.joinToString(" | ")
        }
    }

    LaunchedEffect(pendingFrontOrBackPath, pendingOcrText, pendingPdfPath) {
        var consumed = false
        if (!pendingFrontOrBackPath.isNullOrBlank()) {
            if (pendingSide == "BACK") backPath = pendingFrontOrBackPath
            else frontPath = pendingFrontOrBackPath
            consumed = true
        }
        if (!pendingOcrText.isNullOrBlank()) {
            val merged = if (ocrField.text.isBlank()) pendingOcrText else "${ocrField.text}\n${pendingOcrText}"
            ocrField = TextFieldValue(merged)
            val parsed = OfflineOcrEngine.parseSmartFields(pendingOcrText)
            applyExtractedFields(parsed)
            if (name.isBlank()) {
                val cat = categories.find { it.id == selectedCategoryId }
                if (cat != null) name = if (s.isNepali) cat.nameNe else cat.nameEn
            }
            consumed = true
        }
        if (!pendingPdfPath.isNullOrBlank()) {
            pdfPath = pendingPdfPath
            consumed = true
        }
        if (consumed) onConsumePendingScan()
    }

    val frontGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = runCatching {
                    repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "front")
                }.getOrNull()
                if (saved != null) frontPath = saved
            }
        }
    }

    val backGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = runCatching {
                    repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "back")
                }.getOrNull()
                if (saved != null) backPath = saved
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = runCatching {
                    repository.importUriToVault(uri, repository.vaultPdfsDir, "pdf", "docpdf")
                }.getOrNull()
                if (saved != null) pdfPath = saved
            }
        }
    }

    val parsedFields = remember(ocrField.text) { OfflineOcrEngine.parseSmartFields(ocrField.text) }
    val uniqueCategories = remember(categories) {
        categories.distinctBy { if (it.isCustom) "custom_${it.id}" else it.key }
    }
    val selectedMemberName = members.find { it.id == selectedMemberId }?.fullName ?: s.noHolderAssigned
    val selectedCategory = uniqueCategories.find { it.id == selectedCategoryId }
    val oneLinePreview = remember(name, selectedMemberName, docNumber, issueBs, issueAd, expiryBs, expiryAd, authority, notes) {
        listOfNotNull(
            name.trim().takeIf { it.isNotBlank() },
            selectedMemberName.takeIf { selectedMemberId != null && it.isNotBlank() },
            docNumber.trim().takeIf { it.isNotBlank() },
            (issueBs ?: issueAd)?.takeIf { it.isNotBlank() }?.let { "Iss:$it" },
            (expiryBs ?: expiryAd)?.takeIf { it.isNotBlank() }?.let { "Exp:$it" },
            authority.trim().takeIf { it.isNotBlank() },
            notes.trim().takeIf { it.isNotBlank() }
        ).joinToString(" • ")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back, tint = CrimsonPrimary)
                }
                Text(
                    text = if (existingDocument == null) s.addDocument else s.edit,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row {
                IconButton(
                    onClick = { showShareDialog = true },
                    modifier = Modifier.testTag("editor_share_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = s.share, tint = CrimsonPrimary)
                }
                if (existingDocument != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = s.delete, tint = StatusExpired)
                    }
                }
            }
        }

        // Front & Back Scanned Images Card (respects double-sided vs single-sided Nepali docs)
        val sideSpec = remember(selectedCategory?.key) {
            DocumentSideConfig.specFor(selectedCategory?.key ?: "other")
        }
        GlassCard(contentPadding = PaddingValues(14.dp)) {
            if (sideSpec.isDoubleSided) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DocumentImageSlot(
                        label = if (s.isNepali) sideSpec.frontLabelNe else sideSpec.frontLabelEn,
                        imagePath = frontPath,
                        modifier = Modifier.weight(1f),
                        onScan = { onOpenScannerForSide("FRONT") },
                        onGallery = { frontGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                    DocumentImageSlot(
                        label = if (s.isNepali) sideSpec.backLabelNe else sideSpec.backLabelEn,
                        imagePath = backPath,
                        modifier = Modifier.weight(1f),
                        onScan = { onOpenScannerForSide("BACK") },
                        onGallery = { backGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                }
            } else {
                DocumentImageSlot(
                    label = if (s.isNepali) sideSpec.frontLabelNe else sideSpec.frontLabelEn,
                    imagePath = frontPath,
                    modifier = Modifier.fillMaxWidth(),
                    onScan = { onOpenScannerForSide("FRONT") },
                    onGallery = { frontGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (pdfPath != null) s.pdfAttached else s.attachPdf, maxLines = 1)
                }
                if (pdfPath != null) {
                    OutlinedButton(
                        onClick = { ShareHelper.openPdfExternal(context, File(pdfPath!!)) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(s.openPdf)
                    }
                }
            }
        }

        // Metadata Fields
        GlassCard(contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; nameError = false },
                    label = { Text("${s.docName} *") },
                    isError = nameError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("doc_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                // Category Selector
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = selectedCategory?.let { if (s.isNepali) it.nameNe else it.nameEn }.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.docCategory) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        uniqueCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(if (s.isNepali) cat.nameNe else cat.nameEn, maxLines = 1) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    if (name.isBlank()) name = if (s.isNepali) cat.nameNe else cat.nameEn
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                // Holder Selector
                ExposedDropdownMenuBox(expanded = memExpanded, onExpandedChange = { memExpanded = !memExpanded }) {
                    OutlinedTextField(
                        value = selectedMemberName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.docHolder) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(expanded = memExpanded, onDismissRequest = { memExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(s.noHolderAssigned) },
                            onClick = { selectedMemberId = null; memExpanded = false }
                        )
                        members.forEach { mem ->
                            DropdownMenuItem(
                                text = { Text("${mem.fullName} (${mem.relationship})") },
                                onClick = { selectedMemberId = mem.id; memExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = docNumber,
                    onValueChange = { docNumber = it },
                    label = { Text(s.docNumber) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier.fillMaxWidth().testTag("doc_number_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                DualDateField(
                    label = s.issueDate,
                    adIso = issueAd,
                    bsIso = issueBs,
                    onDateChanged = { ad, bs, _ -> issueAd = ad; issueBs = bs }
                )

                DualDateField(
                    label = s.expiryDate,
                    adIso = expiryAd,
                    bsIso = expiryBs,
                    onDateChanged = { ad, bs, _ -> expiryAd = ad; expiryBs = bs }
                )

                OutlinedTextField(
                    value = authority,
                    onValueChange = { authority = it },
                    label = { Text(s.issuingAuthority) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.additionalNotes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                // Single-line combined preview of all entered / auto-filled details
                if (oneLinePreview.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonSoft.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.16f)),
                        onClick = {
                            ShareHelper.copyToClipboard(context, name.ifBlank { s.docName }, oneLinePreview)
                            onShowToast(s.copiedToast)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = oneLinePreview,
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = s.copyAll,
                                tint = CrimsonPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Editable Offline OCR Text Card
        GlassCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.ocrTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    enabled = !isRunningOcr && (frontPath != null || backPath != null),
                    onClick = {
                        scope.launch {
                            isRunningOcr = true
                            val parts = mutableListOf<String>()
                            var firstParsed: com.example.scanner.ExtractedFields? = null
                            frontPath?.let { p ->
                                ImageProcessor.loadBitmapFromFile(p)?.let { bmp ->
                                    val res = OfflineOcrEngine.recognizeText(bmp, OcrScriptMode.BOTH)
                                    if (res.fullText.isNotBlank()) parts.add(res.fullText)
                                    if (firstParsed == null) firstParsed = res
                                    bmp.recycle()
                                }
                            }
                            backPath?.let { p ->
                                ImageProcessor.loadBitmapFromFile(p)?.let { bmp ->
                                    val res = OfflineOcrEngine.recognizeText(bmp, OcrScriptMode.BOTH)
                                    if (res.fullText.isNotBlank()) parts.add(res.fullText)
                                    if (firstParsed == null) firstParsed = res
                                    bmp.recycle()
                                }
                            }
                            val resultText = parts.joinToString("\n")
                            if (resultText.isBlank()) {
                                onShowToast(s.ocrNoText)
                            } else {
                                ocrField = TextFieldValue(resultText)
                                applyExtractedFields(OfflineOcrEngine.parseSmartFields(resultText))
                                if (name.isBlank()) {
                                    val cat = uniqueCategories.find { it.id == selectedCategoryId }
                                    if (cat != null) name = if (s.isNepali) cat.nameNe else cat.nameEn
                                }
                                onShowToast(if (s.isNepali) "विवरण स्वतः भरियो — कृपया जाँच गर्नुहोस्" else "Details auto-filled — please review")
                            }
                            isRunningOcr = false
                        }
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isRunningOcr) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CrimsonPrimary)
                    } else {
                        Icon(Icons.Outlined.TextSnippet, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunningOcr) s.ocrRunning else s.extractOcr, style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.height(6.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = StatusExpiringBg) {
                Text(
                    text = s.ocrDisclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = ocrField,
                onValueChange = { ocrField = it },
                placeholder = { Text(s.ocrHint) },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("ocr_editable_box"),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CopyActionChip(Icons.Outlined.AutoAwesome, if (s.isNepali) "स्वत: भर्नुहोस्" else "Auto-Fill") {
                    if (ocrField.text.isNotBlank()) {
                        applyExtractedFields(OfflineOcrEngine.parseSmartFields(ocrField.text), forceFillNonEmpty = false)
                        onShowToast(if (s.isNepali) "विवरण भरियो" else "Fields auto-filled")
                    }
                }
                CopyActionChip(Icons.Outlined.SelectAll, s.selectAll) {
                    ocrField = ocrField.copy(selection = TextRange(0, ocrField.text.length))
                }
                CopyActionChip(Icons.Outlined.ContentCopy, s.copyAll) {
                    if (ocrField.text.isNotBlank()) {
                        ShareHelper.copyToClipboard(context, s.ocrTitle, ocrField.text)
                        onShowToast(s.copiedToast)
                    }
                }
                CopyActionChip(Icons.Outlined.Badge, s.copyDocNumber) {
                    val v = docNumber.ifBlank { parsedFields.documentNumber.orEmpty() }
                    if (v.isNotBlank()) {
                        ShareHelper.copyToClipboard(context, s.docNumber, v)
                        onShowToast("${s.copiedToast}: $v")
                    }
                }
                CopyActionChip(Icons.Outlined.Person, s.copyName) {
                    val v = parsedFields.detectedName ?: members.find { it.id == selectedMemberId }?.fullName.orEmpty()
                    if (v.isNotBlank()) {
                        ShareHelper.copyToClipboard(context, s.fullName, v)
                        onShowToast("${s.copiedToast}: $v")
                    }
                }
                CopyActionChip(Icons.Outlined.Cake, s.copyDob) {
                    val v = parsedFields.detectedDob ?: members.find { it.id == selectedMemberId }?.dobBsIso ?: members.find { it.id == selectedMemberId }?.dobAdIso.orEmpty()
                    if (v.isNotBlank()) {
                        ShareHelper.copyToClipboard(context, s.dateOfBirth, v)
                        onShowToast("${s.copiedToast}: $v")
                    }
                }
                CopyActionChip(Icons.Outlined.Home, s.copyAddress) {
                    val v = parsedFields.detectedAddress ?: members.find { it.id == selectedMemberId }?.address.orEmpty()
                    if (v.isNotBlank()) {
                        ShareHelper.copyToClipboard(context, s.address, v)
                        onShowToast("${s.copiedToast}: $v")
                    }
                }
            }
        }

        // Save Action
        Button(
            onClick = {
                if (name.isBlank()) {
                    nameError = true
                } else {
                    onSave(
                        (existingDocument ?: DocumentEntity(categoryId = selectedCategoryId, name = "")).copy(
                            memberId = selectedMemberId,
                            categoryId = selectedCategoryId,
                            name = name.trim(),
                            documentNumber = docNumber.trim(),
                            issueDateAdIso = issueAd,
                            issueDateBsIso = issueBs,
                            expiryDateAdIso = expiryAd,
                            expiryDateBsIso = expiryBs,
                            issuingAuthority = authority.trim(),
                            frontImagePath = frontPath,
                            backImagePath = backPath,
                            pdfPath = pdfPath,
                            ocrText = ocrField.text.trim(),
                            notes = notes.trim()
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_document_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
        ) {
            Text(s.save, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showShareDialog) {
        ShareDocumentDialog(
            docName = name.ifBlank { s.docName },
            docNumber = docNumber,
            holderName = selectedMemberName,
            frontPath = frontPath,
            backPath = backPath,
            pdfPath = pdfPath,
            ocrText = ocrField.text,
            repository = repository,
            onDismiss = { showShareDialog = false }
        )
    }

    if (showDeleteConfirm && existingDocument != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = PureWhite,
            title = { Text(s.deleteConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text("${existingDocument.name}\n${s.deleteConfirmDesc}") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(existingDocument)
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusExpired)
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun DocumentImageSlot(
    label: String,
    imagePath: String?,
    modifier: Modifier = Modifier,
    onScan: () -> Unit,
    onGallery: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.45f)
                .clip(RoundedCornerShape(16.dp))
                .background(CrimsonSoft.copy(alpha = 0.6f))
                .clickable(onClick = onScan),
            contentAlignment = Alignment.Center
        ) {
            if (!imagePath.isNullOrBlank() && File(imagePath).exists()) {
                AsyncImage(
                    model = File(imagePath),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = label, tint = CrimsonPrimary, modifier = Modifier.size(28.dp))
                    Text(s.scanDocument, style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = CrimsonSoft,
                onClick = onScan
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Scan", style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                onClick = onGallery
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.importGallery, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CopyActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = CrimsonSoft,
        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.2f)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun ShareDocumentDialog(
    docName: String,
    docNumber: String,
    holderName: String,
    frontPath: String?,
    backPath: String?,
    pdfPath: String?,
    ocrText: String,
    repository: VaultRepository,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var generatingPdf by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Column {
                Text(s.shareOptions, fontWeight = FontWeight.Bold)
                Text(s.shareViaApp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!frontPath.isNullOrBlank() && File(frontPath).exists()) {
                    ShareRowButton(Icons.Outlined.Image, s.shareFrontImage) {
                        ShareHelper.shareFile(context, File(frontPath), "image/jpeg", docName, "$docName ($docNumber)")
                        onDismiss()
                    }
                }
                if (!backPath.isNullOrBlank() && File(backPath).exists()) {
                    ShareRowButton(Icons.Outlined.Image, s.shareBackImage) {
                        ShareHelper.shareFile(context, File(backPath), "image/jpeg", docName, "$docName - ${s.backSide}")
                        onDismiss()
                    }
                }
                ShareRowButton(Icons.Outlined.PictureAsPdf, if (generatingPdf) "Generating PDF..." else s.shareCompletePdf) {
                    if (!pdfPath.isNullOrBlank() && File(pdfPath).exists()) {
                        ShareHelper.shareFile(context, File(pdfPath), "application/pdf", docName, "$docName ($holderName)")
                        onDismiss()
                    } else {
                        scope.launch {
                            generatingPdf = true
                            val outFile = File(File(context.cacheDir, "share_cache").apply { mkdirs() }, "${docName.replace(" ", "_").take(24)}.pdf")
                            ImageProcessor.generateDocumentPdf(
                                outputFile = outFile,
                                docName = docName,
                                docNumber = docNumber,
                                holderName = holderName,
                                frontPath = frontPath,
                                backPath = backPath,
                                ocrText = ocrText
                            )
                            generatingPdf = false
                            ShareHelper.shareFile(context, outFile, "application/pdf", docName, "$docName ($holderName)")
                            onDismiss()
                        }
                    }
                }
                if (ocrText.isNotBlank()) {
                    ShareRowButton(Icons.Outlined.TextSnippet, s.shareExtractedText) {
                        ShareHelper.shareText(context, docName, "$docName\nHolder: $holderName\nID: $docNumber\n\n$ocrText")
                        onDismiss()
                    }
                }
                if (docNumber.isNotBlank()) {
                    ShareRowButton(Icons.Outlined.Badge, s.shareDocNumber) {
                        ShareHelper.shareText(context, docName, "$docName ($holderName): $docNumber")
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
private fun ShareRowButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CrimsonSoft.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.16f)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = CrimsonPrimary)
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = CrimsonPrimary)
        }
    }
}
