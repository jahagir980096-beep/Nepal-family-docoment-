package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Send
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.DocumentEditorDraft
import com.example.ui.components.DualDateField
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiringBg
import com.example.ui.theme.numberFamilyForContent
import com.example.ui.theme.textFamilyForContent
import com.example.util.BsDate
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar
import com.example.util.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorScreen(
    existingDocument: DocumentEntity?,
    draft: DocumentEditorDraft? = null,
    initialCategoryId: Long? = null,
    members: List<FamilyMemberEntity>,
    categories: List<DocumentCategoryEntity>,
    repository: VaultRepository,
    pendingFrontOrBackPath: String?,
    pendingSide: String,
    pendingOcrText: String?,
    pendingPdfPath: String?,
    onDraftChanged: (DocumentEditorDraft) -> Unit = {},
    onConsumePendingScan: () -> Unit,
    onOpenScannerForSide: (String, DocumentEditorDraft) -> Unit,
    onSave: (DocumentEntity) -> Unit,
    onDelete: (DocumentEntity) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val matchingDraft = draft?.takeIf { it.editingDocId == existingDocument?.id }

    var name by remember(existingDocument?.id) {
        mutableStateOf(matchingDraft?.name ?: existingDocument?.name.orEmpty())
    }
    var docNumber by remember(existingDocument?.id) {
        mutableStateOf(matchingDraft?.docNumber ?: existingDocument?.documentNumber.orEmpty())
    }
    var selectedMemberId by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.memberId else existingDocument?.memberId)
    }
    var selectedCategoryId by remember(existingDocument?.id, initialCategoryId, categories) {
        mutableStateOf(
            matchingDraft?.categoryId
                ?: existingDocument?.categoryId
                ?: initialCategoryId
                ?: categories.firstOrNull()?.id
                ?: 1L
        )
    }
    var issueAd by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.issueAd else existingDocument?.issueDateAdIso)
    }
    var issueBs by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.issueBs else existingDocument?.issueDateBsIso)
    }
    var expiryAd by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.expiryAd else existingDocument?.expiryDateAdIso)
    }
    var expiryBs by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.expiryBs else existingDocument?.expiryDateBsIso)
    }
    var authority by remember(existingDocument?.id) {
        mutableStateOf(matchingDraft?.authority ?: existingDocument?.issuingAuthority.orEmpty())
    }
    var frontPath by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.frontPath else existingDocument?.frontImagePath)
    }
    var backPath by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.backPath else existingDocument?.backImagePath)
    }
    var pdfPath by remember(existingDocument?.id) {
        mutableStateOf(if (matchingDraft != null) matchingDraft.pdfPath else existingDocument?.pdfPath)
    }
    var notes by remember(existingDocument?.id) {
        mutableStateOf(matchingDraft?.notes ?: existingDocument?.notes.orEmpty())
    }
    var ocrField by remember(existingDocument?.id) {
        mutableStateOf(TextFieldValue(matchingDraft?.ocrText ?: existingDocument?.ocrText.orEmpty()))
    }

    var isRunningOcr by remember { mutableStateOf(false) }
    var isProcessingFront by remember { mutableStateOf(false) }
    var isProcessingBack by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var catExpanded by remember { mutableStateOf(false) }
    var memExpanded by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    fun currentDraft(): DocumentEditorDraft = DocumentEditorDraft(
        editingDocId = existingDocument?.id,
        name = name,
        docNumber = docNumber,
        memberId = selectedMemberId,
        categoryId = selectedCategoryId,
        issueAd = issueAd,
        issueBs = issueBs,
        expiryAd = expiryAd,
        expiryBs = expiryBs,
        authority = authority,
        frontPath = frontPath,
        backPath = backPath,
        pdfPath = pdfPath,
        ocrText = ocrField.text,
        notes = notes
    )

    val uniqueCategories = remember(categories) {
        categories.distinctBy { if (it.isCustom) "custom_${it.id}" else it.key }
    }
    val selectedMember = remember(members, selectedMemberId) {
        members.find { it.id == selectedMemberId }
    }
    val selectedMemberName = selectedMember?.fullName ?: s.noHolderAssigned
    val selectedCategory = uniqueCategories.find { it.id == selectedCategoryId }
    val sideSpec = remember(selectedCategory?.key) {
        DocumentSideConfig.specFor(selectedCategory?.key ?: "other")
    }

    // Smart auto-fill helper: populates empty fields from OCR text without overwriting manual edits
    fun applyExtractedFields(parsed: com.example.scanner.ExtractedFields, forceFillNonEmpty: Boolean = false) {
        runCatching {
            if ((docNumber.isBlank() || forceFillNonEmpty) && !parsed.documentNumber.isNullOrBlank()) {
                docNumber = parsed.documentNumber
            }
            if ((authority.isBlank() || forceFillNonEmpty) && !parsed.detectedAuthority.isNullOrBlank()) {
                authority = parsed.detectedAuthority
            }
            val candidateNames = listOfNotNull(parsed.detectedName, parsed.detectedNameNe)
            if (selectedMemberId == null && candidateNames.isNotEmpty()) {
                val matched = members.find { member ->
                    candidateNames.any { cand ->
                        member.fullName.equals(cand, ignoreCase = true) ||
                            member.fullName.contains(cand, ignoreCase = true) ||
                            cand.contains(member.fullName, ignoreCase = true)
                    }
                }
                if (matched != null) selectedMemberId = matched.id
            }
            val isAdPrimaryCategory = selectedCategory?.key.equals("passport", ignoreCase = true) ||
                selectedCategory?.key.equals("driving_license", ignoreCase = true) ||
                selectedCategory?.key.equals("visa", ignoreCase = true)
            if ((issueAd.isNullOrBlank() && issueBs.isNullOrBlank()) || forceFillNonEmpty) {
                val iso = OfflineOcrEngine.normalizeDateIso(parsed.detectedIssueDate)
                if (iso != null) {
                    val yr = iso.substringBefore("-").toIntOrNull() ?: 0
                    if (yr >= 2050 && !isAdPrimaryCategory) {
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
            if (sideSpec.hasExpiryDate && ((expiryAd.isNullOrBlank() && expiryBs.isNullOrBlank()) || forceFillNonEmpty)) {
                val iso = OfflineOcrEngine.normalizeDateIso(parsed.detectedExpiryDate)
                if (iso != null) {
                    val yr = iso.substringBefore("-").toIntOrNull() ?: 0
                    if (yr >= 2050 && !isAdPrimaryCategory) {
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
            // Clean up legacy redundant auto-notes without overwriting manual user notes
            val isAutoOrGarbageNote = notes.isBlank() ||
                notes.equals("Name: XX", ignoreCase = true) ||
                notes.equals("Name: XXX", ignoreCase = true) ||
                notes.startsWith("DOB:")
            if ((isAutoOrGarbageNote || forceFillNonEmpty) && !parsed.detectedPollingCenter.isNullOrBlank()) {
                notes = "Polling Center: ${parsed.detectedPollingCenter}"
            } else if (notes.equals("Name: XX", ignoreCase = true) || notes.equals("Name: XXX", ignoreCase = true)) {
                notes = ""
            }
        }
    }

    LaunchedEffect(pendingFrontOrBackPath, pendingOcrText, pendingPdfPath) {
        var consumed = false
        val cat = categories.find { it.id == selectedCategoryId }
        val catKey = cat?.key.orEmpty()
        val isDouble = DocumentSideConfig.isDoubleSided(catKey)
        if (!pendingFrontOrBackPath.isNullOrBlank()) {
            if (pendingSide == "BACK") backPath = pendingFrontOrBackPath
            else frontPath = pendingFrontOrBackPath
            consumed = true
        }
        if (!pendingOcrText.isNullOrBlank()) {
            runCatching {
                val merged = withContext(Dispatchers.Default) {
                    OfflineOcrEngine.mergeSideOcrText(
                        existingText = ocrField.text,
                        side = pendingSide,
                        newSideText = pendingOcrText,
                        isDoubleSided = isDouble,
                        categoryKey = catKey
                    )
                }
                ocrField = TextFieldValue(merged)
                val parsed = withContext(Dispatchers.Default) {
                    OfflineOcrEngine.parseSmartFields(merged, categoryKey = catKey)
                }
                applyExtractedFields(parsed)
                if (name.isBlank() && cat != null) {
                    name = if (s.isNepali) cat.nameNe else cat.nameEn
                }
            }
            consumed = true
        }
        if (!pendingPdfPath.isNullOrBlank()) {
            pdfPath = pendingPdfPath
            consumed = true
        }
        if (consumed) {
            onDraftChanged(currentDraft())
            onConsumePendingScan()
        }
    }

    val frontGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessingFront = true
                try {
                    val targetFile = repository.newVaultImageFile("front")
                    val saved = try {
                        ImageProcessor.autoScanGalleryToFile(context, uri, targetFile)
                            ?: repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "front")
                    } catch (_: Throwable) {
                        runCatching { repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "front") }.getOrNull()
                    }
                    if (saved != null) {
                        frontPath = saved
                        onDraftChanged(currentDraft())
                        onShowToast(if (s.isNepali) "अगाडिको फोटो स्क्यान गरेर क्लियर गरियो" else "Front photo auto-straightened & enhanced")
                    }
                } finally {
                    isProcessingFront = false
                }
            }
        }
    }

    val backGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isProcessingBack = true
                try {
                    val targetFile = repository.newVaultImageFile("back")
                    val saved = try {
                        ImageProcessor.autoScanGalleryToFile(context, uri, targetFile)
                            ?: repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "back")
                    } catch (_: Throwable) {
                        runCatching { repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "back") }.getOrNull()
                    }
                    if (saved != null) {
                        backPath = saved
                        onDraftChanged(currentDraft())
                        onShowToast(if (s.isNepali) "पछाडिको फोटो स्क्यान गरेर क्लियर गरियो" else "Back photo auto-straightened & enhanced")
                    }
                } finally {
                    isProcessingBack = false
                }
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

    val parsedFields = remember(ocrField.text, selectedCategory?.key) {
        runCatching {
            OfflineOcrEngine.parseSmartFields(ocrField.text, categoryKey = selectedCategory?.key.orEmpty())
        }.getOrElse { com.example.scanner.ExtractedFields(ocrField.text) }
    }
    val oneLinePreview = remember(name, selectedMemberName, docNumber, issueBs, issueAd, expiryBs, expiryAd, authority, notes, sideSpec.hasExpiryDate) {
        listOfNotNull(
            name.trim().takeIf { it.isNotBlank() },
            selectedMemberName.takeIf { selectedMemberId != null && it.isNotBlank() },
            docNumber.trim().takeIf { it.isNotBlank() },
            (issueBs ?: issueAd)?.takeIf { it.isNotBlank() }?.let { "Iss:$it" },
            if (sideSpec.hasExpiryDate) (expiryBs ?: expiryAd)?.takeIf { it.isNotBlank() }?.let { "Exp:$it" } else null,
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
        GlassCard(contentPadding = PaddingValues(14.dp)) {
            if (sideSpec.isDoubleSided) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DocumentImageSlot(
                        label = if (s.isNepali) sideSpec.frontLabelNe else sideSpec.frontLabelEn,
                        imagePath = frontPath,
                        isProcessing = isProcessingFront,
                        modifier = Modifier.weight(1f),
                        onScan = { onOpenScannerForSide("FRONT", currentDraft()) },
                        onGallery = { frontGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                    DocumentImageSlot(
                        label = if (s.isNepali) sideSpec.backLabelNe else sideSpec.backLabelEn,
                        imagePath = backPath,
                        isProcessing = isProcessingBack,
                        modifier = Modifier.weight(1f),
                        onScan = { onOpenScannerForSide("BACK", currentDraft()) },
                        onGallery = { backGalleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                }
            } else {
                DocumentImageSlot(
                    label = if (s.isNepali) sideSpec.frontLabelNe else sideSpec.frontLabelEn,
                    imagePath = frontPath,
                    isProcessing = isProcessingFront,
                    modifier = Modifier.fillMaxWidth(),
                    onScan = { onOpenScannerForSide("FRONT", currentDraft()) },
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
                val safePdfPath = pdfPath?.takeIf { it.isNotBlank() }
                if (safePdfPath != null) {
                    OutlinedButton(
                        onClick = { ShareHelper.openPdfExternal(context, File(safePdfPath)) },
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
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = numberFamilyForContent(docNumber)),
                    modifier = Modifier.fillMaxWidth().testTag("doc_number_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                val preferAdDate = selectedCategory?.key.equals("passport", ignoreCase = true) ||
                    selectedCategory?.key.equals("driving_license", ignoreCase = true) ||
                    selectedCategory?.key.equals("visa", ignoreCase = true) ||
                    selectedCategory?.key.equals("residence_permit", ignoreCase = true)

                DualDateField(
                    label = s.issueDate,
                    adIso = issueAd,
                    bsIso = issueBs,
                    initialMode = if (preferAdDate || (issueBs.isNullOrBlank() && !issueAd.isNullOrBlank())) "AD" else "BS",
                    onDateChanged = { ad, bs, _ -> issueAd = ad; issueBs = bs }
                )

                // Only show Expiry Date for documents that officially expire in Nepal
                // (Passport, Driving License, Visa, Work/Residence Permit, Insurance, Other)
                if (sideSpec.hasExpiryDate) {
                    DualDateField(
                        label = s.expiryDate,
                        adIso = expiryAd,
                        bsIso = expiryBs,
                        initialMode = if (preferAdDate || (expiryBs.isNullOrBlank() && !expiryAd.isNullOrBlank())) "AD" else "BS",
                        onDateChanged = { ad, bs, _ -> expiryAd = ad; expiryBs = bs }
                    )
                }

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
                            try {
                                val catKey = selectedCategory?.key.orEmpty()
                                val isDouble = DocumentSideConfig.isDoubleSided(catKey)
                                var workingOcr = ""
                                val frontOcrMode = when {
                                    catKey.equals("passport", ignoreCase = true) -> OcrScriptMode.LATIN
                                    catKey.equals("citizenship", ignoreCase = true) -> OcrScriptMode.DEVANAGARI
                                    else -> OcrScriptMode.BOTH
                                }
                                val backOcrMode = if (catKey.equals("passport", ignoreCase = true)) OcrScriptMode.LATIN else OcrScriptMode.BOTH
                                frontPath?.let { p ->
                                    ImageProcessor.loadBitmapFromFile(p, maxDimension = 1600)?.let { bmp ->
                                        try {
                                            val res = OfflineOcrEngine.recognizeText(
                                                bitmap = bmp,
                                                mode = frontOcrMode,
                                                categoryKey = catKey,
                                                side = "FRONT"
                                            )
                                            if (res.fullText.isNotBlank()) {
                                                workingOcr = OfflineOcrEngine.mergeSideOcrText(
                                                    existingText = workingOcr,
                                                    side = "FRONT",
                                                    newSideText = res.fullText,
                                                    isDoubleSided = isDouble,
                                                    categoryKey = catKey
                                                )
                                            }
                                        } finally {
                                            if (!bmp.isRecycled) bmp.recycle()
                                        }
                                    }
                                }
                                if (isDouble) {
                                    backPath?.let { p ->
                                        ImageProcessor.loadBitmapFromFile(p, maxDimension = 1600)?.let { bmp ->
                                            try {
                                                val res = OfflineOcrEngine.recognizeText(
                                                    bitmap = bmp,
                                                    mode = backOcrMode,
                                                    categoryKey = catKey,
                                                    side = "BACK"
                                                )
                                                if (res.fullText.isNotBlank()) {
                                                    workingOcr = OfflineOcrEngine.mergeSideOcrText(
                                                        existingText = workingOcr,
                                                        side = "BACK",
                                                        newSideText = res.fullText,
                                                        isDoubleSided = true,
                                                        categoryKey = catKey
                                                    )
                                                }
                                            } finally {
                                                if (!bmp.isRecycled) bmp.recycle()
                                            }
                                        }
                                    }
                                }
                                if (workingOcr.isBlank()) {
                                    onShowToast(s.ocrNoText)
                                } else {
                                    ocrField = TextFieldValue(workingOcr)
                                    val smartParsed = withContext(Dispatchers.Default) {
                                        OfflineOcrEngine.parseSmartFields(workingOcr, categoryKey = catKey)
                                    }
                                    applyExtractedFields(smartParsed)
                                    if (name.isBlank()) {
                                        val cat = uniqueCategories.find { it.id == selectedCategoryId }
                                        if (cat != null) name = if (s.isNepali) cat.nameNe else cat.nameEn
                                    }
                                    onDraftChanged(currentDraft())
                                    onShowToast(
                                        if (isDouble && !frontPath.isNullOrBlank() && !backPath.isNullOrBlank()) {
                                            if (s.isNepali) "अगाडि र पछाडि दुवैको टेक्स्ट निकालियो" else "Both Front & Back text extracted"
                                        } else {
                                            if (s.isNepali) "विवरण स्वतः भरियो — कृपया जाँच गर्नुहोस्" else "Details auto-filled — please review"
                                        }
                                    )
                                }
                            } catch (_: Throwable) {
                                onShowToast(s.ocrNoText)
                            } finally {
                                isRunningOcr = false
                            }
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
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = textFamilyForContent(ocrField.text)),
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
                        applyExtractedFields(
                            OfflineOcrEngine.parseSmartFields(ocrField.text, categoryKey = selectedCategory?.key.orEmpty()),
                            forceFillNonEmpty = false
                        )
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
                val sections = remember(ocrField.text) {
                    OfflineOcrEngine.parseSideOcrSections(ocrField.text)
                }
                if (sections.hasLabeledSections && sections.frontText.isNotBlank()) {
                    CopyActionChip(Icons.Outlined.ContentCopy, if (s.isNepali) "अगाडि कपि" else "Copy Front") {
                        ShareHelper.copyToClipboard(context, "Front Side", sections.frontText)
                        onShowToast(s.copiedToast)
                    }
                }
                if (sections.hasLabeledSections && sections.backText.isNotBlank()) {
                    CopyActionChip(Icons.Outlined.ContentCopy, if (s.isNepali) "पछाडि कपि" else "Copy Back") {
                        ShareHelper.copyToClipboard(context, "Back Side", sections.backText)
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

        // Save Action (with double-tap guard so duplicate/race saves cannot happen)
        Button(
            enabled = !isSaving && !isProcessingFront && !isProcessingBack,
            onClick = {
                if (name.isBlank()) {
                    nameError = true
                } else {
                    isSaving = true
                    onSave(
                        (existingDocument ?: DocumentEntity(categoryId = selectedCategoryId, name = "")).copy(
                            memberId = selectedMemberId,
                            categoryId = selectedCategoryId,
                            name = name.trim(),
                            documentNumber = docNumber.trim(),
                            issueDateAdIso = issueAd,
                            issueDateBsIso = issueBs,
                            expiryDateAdIso = if (sideSpec.hasExpiryDate) expiryAd else null,
                            expiryDateBsIso = if (sideSpec.hasExpiryDate) expiryBs else null,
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
            categoryKey = selectedCategory?.key.orEmpty(),
            issueDateAdIso = issueAd,
            issueDateBsIso = issueBs,
            expiryDateAdIso = if (sideSpec.hasExpiryDate) expiryAd else null,
            expiryDateBsIso = if (sideSpec.hasExpiryDate) expiryBs else null,
            issuingAuthority = authority,
            notes = notes,
            memberDobAdIso = selectedMember?.dobAdIso,
            memberDobBsIso = selectedMember?.dobBsIso,
            memberAddress = selectedMember?.address,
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
    isProcessing: Boolean = false,
    modifier: Modifier = Modifier,
    onScan: () -> Unit,
    onGallery: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val imageFile = remember(imagePath) {
        imagePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.45f)
                .clip(RoundedCornerShape(16.dp))
                .background(if (imageFile != null) PureWhite else CrimsonSoft.copy(alpha = 0.6f))
                .border(1.dp, CrimsonPrimary.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                .clickable(enabled = !isProcessing, onClick = onScan),
            contentAlignment = Alignment.Center
        ) {
            if (isProcessing) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = CrimsonPrimary)
                    Text(
                        text = if (s.isNepali) "स्क्यान हुँदैछ..." else "Enhancing...",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonPrimary
                    )
                }
            } else if (imageFile != null) {
                val previewReq = remember(imageFile.path) {
                    coil.request.ImageRequest.Builder(context)
                        .data(imageFile)
                        .size(640)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = previewReq,
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(4.dp)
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
    categoryKey: String = "",
    issueDateAdIso: String? = null,
    issueDateBsIso: String? = null,
    expiryDateAdIso: String? = null,
    expiryDateBsIso: String? = null,
    issuingAuthority: String = "",
    notes: String = "",
    memberDobAdIso: String? = null,
    memberDobBsIso: String? = null,
    memberAddress: String? = null,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var generatingPdf by remember { mutableStateOf(false) }
    val whatsAppPkg = remember(context) { runCatching { ShareHelper.getInstalledWhatsAppPackage(context) }.getOrNull() }
    val frontFile = remember(frontPath) {
        runCatching {
            frontPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        }.getOrNull()
    }
    val backFile = remember(backPath) {
        runCatching {
            backPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        }.getOrNull()
    }
    val pdfFile = remember(pdfPath) {
        runCatching {
            pdfPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        }.getOrNull()
    }
    val hasExpiry = remember(categoryKey) { DocumentSideConfig.hasExpiryDate(categoryKey) }

    val structuredDetailsText = remember(
        docName, docNumber, holderName, categoryKey, issueDateAdIso, issueDateBsIso,
        expiryDateAdIso, expiryDateBsIso, issuingAuthority, notes, ocrText,
        memberDobAdIso, memberDobBsIso, memberAddress, hasExpiry, s.isNepali
    ) {
        runCatching {
            OfflineOcrEngine.formatDocumentShareText(
                docName = docName,
                categoryKey = categoryKey,
                holderName = holderName,
                docNumber = docNumber,
                issueDateAdIso = issueDateAdIso,
                issueDateBsIso = issueDateBsIso,
                expiryDateAdIso = expiryDateAdIso,
                expiryDateBsIso = expiryDateBsIso,
                issuingAuthority = issuingAuthority,
                notes = notes,
                ocrText = ocrText,
                memberDobAdIso = memberDobAdIso,
                memberDobBsIso = memberDobBsIso,
                memberAddress = memberAddress,
                hasExpiryDate = hasExpiry,
                isNepali = s.isNepali,
                includeRawOcr = false
            )
        }.getOrElse {
            listOf(docName, holderName, docNumber).filter { it.isNotBlank() }.joinToString("\n")
        }
    }

    val fullShareText = remember(structuredDetailsText, ocrText) {
        if (ocrText.isBlank()) structuredDetailsText
        else "$structuredDetailsText\n\n${ocrText.trim()}"
    }

    AlertDialog(
        onDismissRequest = { if (!generatingPdf) onDismiss() },
        containerColor = PureWhite,
        title = {
            Column {
                Text(s.shareOptions, fontWeight = FontWeight.Bold)
                Text(s.shareViaApp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Direct WhatsApp shortcut (sends image + full structured caption, or complete text if no photo)
                if (whatsAppPkg != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("share_direct_whatsapp"),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1F9E55).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF1F9E55).copy(alpha = 0.35f)),
                        onClick = {
                            try {
                                when {
                                    frontFile != null && backFile != null -> {
                                        ShareHelper.shareMultipleFiles(
                                            context,
                                            listOf(frontFile, backFile),
                                            "image/jpeg",
                                            docName,
                                            structuredDetailsText,
                                            targetPackage = whatsAppPkg
                                        )
                                    }
                                    frontFile != null -> {
                                        ShareHelper.shareFile(context, frontFile, "image/jpeg", docName, structuredDetailsText, targetPackage = whatsAppPkg)
                                    }
                                    backFile != null -> {
                                        ShareHelper.shareFile(context, backFile, "image/jpeg", docName, structuredDetailsText, targetPackage = whatsAppPkg)
                                    }
                                    pdfFile != null -> {
                                        ShareHelper.shareFile(context, pdfFile, "application/pdf", docName, structuredDetailsText, targetPackage = whatsAppPkg)
                                    }
                                    else -> {
                                        ShareHelper.shareText(context, docName, fullShareText, targetPackage = whatsAppPkg)
                                    }
                                }
                            } catch (_: Throwable) {
                                // Handled safely by ShareHelper
                            }
                            onDismiss()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.Send, contentDescription = "WhatsApp", tint = Color(0xFF167B42))
                            Text(
                                text = if (s.isNepali) "WhatsApp मा पठाउनुहोस्" else "Send on WhatsApp",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF167B42)
                            )
                        }
                    }
                }
                // Share Complete Details (Name, Citizenship/ID No, DOB, Father/Mother, Address, Issue Date, Authority)
                ShareRowButton(
                    Icons.Outlined.TextSnippet,
                    if (s.isNepali) "पूर्ण विवरण टेक्स्ट पठाउनुहोस् (नाम, नं., जन्म मिति...)" else "Share Complete Details (Text)"
                ) {
                    runCatching { ShareHelper.shareText(context, docName, structuredDetailsText) }
                    onDismiss()
                }
                if (frontFile != null && backFile != null) {
                    ShareRowButton(Icons.Outlined.Image, if (s.isNepali) "अगाडि + पछाडि दुवै फोटो सेयर" else "Share Front + Back Images") {
                        runCatching {
                            ShareHelper.shareMultipleFiles(
                                context,
                                listOf(frontFile, backFile),
                                "image/jpeg",
                                docName,
                                structuredDetailsText
                            )
                        }
                        onDismiss()
                    }
                }
                if (frontFile != null) {
                    ShareRowButton(Icons.Outlined.Image, s.shareFrontImage) {
                        runCatching { ShareHelper.shareFile(context, frontFile, "image/jpeg", docName, structuredDetailsText) }
                        onDismiss()
                    }
                }
                if (backFile != null) {
                    ShareRowButton(Icons.Outlined.Image, s.shareBackImage) {
                        runCatching { ShareHelper.shareFile(context, backFile, "image/jpeg", docName, structuredDetailsText) }
                        onDismiss()
                    }
                }
                ShareRowButton(Icons.Outlined.PictureAsPdf, if (generatingPdf) "Generating PDF..." else s.shareCompletePdf) {
                    if (generatingPdf) return@ShareRowButton
                    if (pdfFile != null) {
                        runCatching { ShareHelper.shareFile(context, pdfFile, "application/pdf", docName, structuredDetailsText) }
                        onDismiss()
                    } else {
                        scope.launch {
                            generatingPdf = true
                            try {
                                val safeName = ShareHelper.sanitizeFileName(docName, "document")
                                val shareDir = File(context.cacheDir, "share_cache").apply { mkdirs() }
                                val outFile = File(shareDir, "$safeName.pdf")
                                val generated = ImageProcessor.generateDocumentPdf(
                                    outputFile = outFile,
                                    docName = docName,
                                    docNumber = docNumber,
                                    holderName = holderName,
                                    frontPath = frontFile?.absolutePath,
                                    backPath = backFile?.absolutePath,
                                    ocrText = fullShareText
                                )
                                if (generated.exists() && generated.length() > 0L) {
                                    ShareHelper.shareFile(context, generated, "application/pdf", docName, structuredDetailsText)
                                } else {
                                    runCatching {
                                        android.widget.Toast.makeText(
                                            context.applicationContext ?: context,
                                            if (s.isNepali) "PDF बनाउन सकिएन, टेक्स्ट सेयर प्रयास गर्नुहोस्" else "Could not generate PDF",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            } catch (_: Throwable) {
                                runCatching {
                                    android.widget.Toast.makeText(
                                        context.applicationContext ?: context,
                                        if (s.isNepali) "PDF सेयर गर्न सकिएन" else "Unable to share PDF",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } finally {
                                generatingPdf = false
                                onDismiss()
                            }
                        }
                    }
                }
                if (ocrText.isNotBlank()) {
                    ShareRowButton(Icons.Outlined.Badge, s.shareExtractedText) {
                        runCatching { ShareHelper.shareText(context, docName, fullShareText) }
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
