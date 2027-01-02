package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BankAccountCodec
import com.example.data.NepalBanks
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.FamilyMemberEntity
import com.example.ui.DocFilterMode
import com.example.ui.DocumentStatus
import com.example.ui.DocumentWithStatus
import com.example.ui.components.BankLogoArtwork
import com.example.ui.components.DocumentCategoryArtwork
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isAsciiIdCode
import com.example.ui.theme.numberFamilyForContent
import com.example.ui.theme.PearlBackground
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiring
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar
import com.example.util.ShareHelper
import java.io.File

@Composable
fun DocumentsScreen(
    documents: List<DocumentWithStatus>,
    members: List<FamilyMemberEntity>,
    categories: List<DocumentCategoryEntity>,
    searchQuery: String,
    activeFilter: DocFilterMode,
    selectedMemberFilterId: Long?,
    selectedCategoryFilterId: Long?,
    onSearchChange: (String) -> Unit,
    onFilterChange: (DocFilterMode) -> Unit,
    onMemberFilterChange: (Long?) -> Unit,
    onCategoryFilterChange: (Long?) -> Unit,
    onBackFromCategory: () -> Unit,
    onAddCategory: (nameEn: String, nameNe: String) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onShareDocument: (DocumentWithStatus) -> Unit,
    onAddDocument: () -> Unit,
    onOpenScanner: () -> Unit,
    onShowToast: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val layoutDir = LocalLayoutDirection.current
    val view = LocalView.current
    var showNewCategoryDialog by remember { mutableStateOf(false) }

    val activeCategory = selectedCategoryFilterId?.let { id -> categories.find { it.id == id } }

    if (activeCategory != null) {
        DisposableEffect(view) {
            val window = (view.context as? Activity)?.window
            val controller = runCatching { window?.let { WindowCompat.getInsetsController(it, view) } }.getOrNull()
            val prev = controller?.isAppearanceLightStatusBars ?: true
            runCatching { controller?.isAppearanceLightStatusBars = false }
            onDispose {
                runCatching { controller?.isAppearanceLightStatusBars = prev }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (activeCategory != null) Modifier.background(PearlBackground)
                else Modifier.padding(contentPadding)
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Focused Crimson Category Holder List Header (when tapping any category tile on Home)
            if (activeCategory != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(CrimsonDeep, CrimsonPrimary, CrimsonBright)))
                        .padding(
                            start = 6.dp + contentPadding.calculateStartPadding(layoutDir),
                            end = 8.dp + contentPadding.calculateEndPadding(layoutDir),
                            top = 10.dp + contentPadding.calculateTopPadding(),
                            bottom = 14.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBackFromCategory) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back, tint = PureWhite)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PureWhite,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                DocumentCategoryArtwork(
                                    categoryKey = activeCategory.key,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (s.isNepali) activeCategory.nameNe else activeCategory.nameEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val countText = if (activeCategory.key == "bank") {
                                if (s.isNepali) "${NepaliCalendar.toNepaliDigits(documents.size.toString())} बैंक खाताहरू"
                                else if (documents.size == 1) "1 account saved" else "${documents.size} accounts saved"
                            } else if (s.isNepali) {
                                "${NepaliCalendar.toNepaliDigits(documents.size.toString())} जना / कागजात"
                            } else {
                                if (documents.size == 1) "1 person saved" else "${documents.size} people saved"
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite.copy(alpha = 0.88f),
                                maxLines = 1
                            )
                        }
                    }
                    Row {
                        if (activeCategory.key != "bank") {
                            IconButton(onClick = onOpenScanner) {
                                Icon(Icons.Outlined.DocumentScanner, contentDescription = s.scanDocument, tint = PureWhite)
                            }
                        }
                        IconButton(onClick = onAddDocument) {
                            Icon(Icons.Outlined.Add, contentDescription = s.addDocument, tint = PureWhite)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp + if (activeCategory != null) contentPadding.calculateStartPadding(layoutDir) else 0.dp,
                    end = 16.dp + if (activeCategory != null) contentPadding.calculateEndPadding(layoutDir) else 0.dp,
                    top = 14.dp,
                    bottom = 104.dp + if (activeCategory != null) contentPadding.calculateBottomPadding() else 0.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeCategory == null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.documentsTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row {
                                IconButton(onClick = { showNewCategoryDialog = true }) {
                                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = s.customCategory, tint = CrimsonPrimary)
                                }
                                IconButton(onClick = onOpenScanner) {
                                    Icon(Icons.Outlined.DocumentScanner, contentDescription = s.scanDocument, tint = CrimsonPrimary)
                                }
                            }
                        }
                    }
                }

                // Search bar (always shown in All Docs, shown in Category mode when > 2 people or searching)
                if (activeCategory == null || documents.size > 2 || searchQuery.isNotBlank()) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            modifier = Modifier.fillMaxWidth().testTag("document_search_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            placeholder = {
                                Text(
                                    text = if (activeCategory != null) {
                                        if (s.isNepali) "नाम वा नम्बर खोज्नुहोस्..." else "Search by name or ID number..."
                                    } else s.searchPlaceholder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = CrimsonPrimary) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = s.close)
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = PureWhite,
                                unfocusedContainerColor = PureWhite.copy(alpha = 0.90f),
                                focusedBorderColor = CrimsonPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                    }
                }

                // Status & Member filter chips only in full All Documents tab
                if (activeCategory == null) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val filters = listOf(
                                DocFilterMode.ALL to s.filterAll,
                                DocFilterMode.VALID to s.filterValid,
                                DocFilterMode.EXPIRING_SOON to s.filterExpiring,
                                DocFilterMode.EXPIRED to s.filterExpired,
                                DocFilterMode.NO_EXPIRY to s.filterNoExpiry
                            )
                            filters.forEach { (mode, label) ->
                                FilterChip(
                                    selected = activeFilter == mode,
                                    onClick = { onFilterChange(mode) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonPrimary,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }

                    if (members.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedMemberFilterId == null,
                                    onClick = { onMemberFilterChange(null) },
                                    label = { Text(s.filterAll) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonSoft,
                                        selectedLabelColor = CrimsonPrimary
                                    )
                                )
                                members.forEach { mem ->
                                    FilterChip(
                                        selected = selectedMemberFilterId == mem.id,
                                        onClick = {
                                            onMemberFilterChange(if (selectedMemberFilterId == mem.id) null else mem.id)
                                        },
                                        label = { Text(mem.fullName) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CrimsonSoft,
                                            selectedLabelColor = CrimsonPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                if (documents.isEmpty()) {
                    item {
                        val emptyPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_vault) else null
                        GlassCard(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            contentPadding = PaddingValues(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (activeCategory != null) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = CrimsonSoft.copy(alpha = 0.65f),
                                        modifier = Modifier.size(110.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            DocumentCategoryArtwork(
                                                categoryKey = activeCategory.key,
                                                modifier = Modifier.size(86.dp)
                                            )
                                        }
                                    }
                                } else {
                                    AsyncImage(
                                        model = R.drawable.img_empty_vault,
                                        contentDescription = s.emptyDocsTitle,
                                        placeholder = emptyPreview,
                                        error = emptyPreview,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(150.dp).clip(RoundedCornerShape(24.dp))
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (activeCategory != null) {
                                        if (s.isNepali) "${activeCategory.nameNe} राखिएको छैन"
                                        else "No ${activeCategory.nameEn} saved yet"
                                    } else s.emptyDocsTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (activeCategory != null) {
                                        if (s.isNepali) "एक वा धेरै परिवार सदस्यको कागजात स्क्यान वा थप्नुहोस्। त्यसपछि नाम अनुसार हेर्न, कपि गर्न र सेयर गर्न सकिन्छ।"
                                        else "Scan or add one or more family members' documents. Open any person to view, copy text, or share."
                                    } else s.emptyDocsDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (activeCategory?.key != "bank") {
                                        Button(
                                            onClick = onOpenScanner,
                                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.scanDocument)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (activeCategory?.key == "bank") CrimsonPrimary else CrimsonSoft,
                                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.25f)),
                                        onClick = onAddDocument
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Outlined.Add,
                                                contentDescription = null,
                                                tint = if (activeCategory?.key == "bank") PureWhite else CrimsonPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (activeCategory?.key == "bank") {
                                                    if (s.isNepali) "बैंक खाता थप्नुहोस्" else "Add Bank Account"
                                                } else s.addDocument,
                                                color = if (activeCategory?.key == "bank") PureWhite else CrimsonPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(documents, key = { it.document.id }) { item ->
                        val doc = item.document
                        val isBankRow = item.categoryKey == "bank"
                        if (isBankRow) {
                            val bankMeta = remember(doc.notes) { BankAccountCodec.decodeNotes(doc.notes) }
                            val bankInfo = remember(bankMeta.bankKey, doc.name) {
                                NepalBanks.findByKeyOrName(bankMeta.bankKey, doc.name)
                            }
                            val holderName = bankMeta.accountHolder.ifBlank { item.memberName ?: s.noHolderAssigned }
                            val shareText = remember(doc, item.memberName, s.isNepali) {
                                BankAccountCodec.formatShareText(doc, item.memberName, s.isNepali)
                            }
                            val oneLine = remember(doc, item.memberName) {
                                BankAccountCodec.formatOneLineSummary(doc, item.memberName)
                            }

                            GlassCard(
                                onClick = { onOpenDocument(doc.id) },
                                borderColor = androidx.compose.ui.graphics.Color(bankInfo.primaryColorHex).copy(alpha = 0.30f),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    BankLogoArtwork(
                                        bank = bankInfo,
                                        customLogoPath = bankMeta.customLogoPath,
                                        size = 52.dp
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = doc.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (bankMeta.accountType.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = androidx.compose.ui.graphics.Color(bankInfo.primaryColorHex).copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = bankMeta.accountType,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = androidx.compose.ui.graphics.Color(bankInfo.primaryColorHex),
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = holderName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = doc.documentNumber.ifBlank { "—" },
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = CrimsonPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                ShareHelper.copyToClipboard(context, doc.name, shareText)
                                                onShowToast("${s.copiedToast}: ${doc.name}")
                                            },
                                            modifier = Modifier.testTag("copy_bank_${doc.id}")
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = s.copyAll, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(
                                            onClick = { ShareHelper.shareText(context, doc.name, shareText) },
                                            modifier = Modifier.testTag("share_bank_${doc.id}")
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = s.share, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                                if (oneLine.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = oneLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            return@items
                        }

                        val borderCol = when (item.status) {
                            DocumentStatus.EXPIRED -> StatusExpired.copy(alpha = 0.55f)
                            DocumentStatus.EXPIRING_SOON -> StatusExpiring.copy(alpha = 0.45f)
                            else -> CrimsonPrimary.copy(alpha = 0.14f)
                        }
                        // Prioritize Holder / Person Name clearly in the list (especially inside a category)
                        val primaryTitle = if (activeCategory != null) {
                            item.memberName?.takeIf { it.isNotBlank() } ?: doc.name
                        } else {
                            doc.name
                        }
                        val secondaryParts = if (activeCategory != null) {
                            listOfNotNull(
                                doc.name.takeIf { !it.equals(primaryTitle, ignoreCase = true) && it.isNotBlank() },
                                doc.issuingAuthority.takeIf { it.isNotBlank() }
                            )
                        } else {
                            listOfNotNull(
                                item.memberName ?: s.noHolderAssigned,
                                if (s.isNepali) item.categoryNameNe else item.categoryNameEn
                            )
                        }

                        val copyableText = remember(doc, item.memberName, item.categoryKey, s.isNepali) {
                            runCatching {
                                com.example.scanner.OfflineOcrEngine.formatDocumentShareText(
                                    docName = doc.name,
                                    categoryName = if (s.isNepali) item.categoryNameNe else item.categoryNameEn,
                                    categoryKey = item.categoryKey,
                                    holderName = item.memberName,
                                    docNumber = doc.documentNumber,
                                    issueDateAdIso = doc.issueDateAdIso,
                                    issueDateBsIso = doc.issueDateBsIso,
                                    expiryDateAdIso = doc.expiryDateAdIso,
                                    expiryDateBsIso = doc.expiryDateBsIso,
                                    issuingAuthority = doc.issuingAuthority,
                                    notes = doc.notes,
                                    ocrText = doc.ocrText,
                                    hasExpiryDate = com.example.data.DocumentSideConfig.hasExpiryDate(item.categoryKey),
                                    isNepali = s.isNepali,
                                    includeRawOcr = false
                                )
                            }.getOrElse { doc.name }
                        }

                        GlassCard(
                            onClick = { onOpenDocument(doc.id) },
                            borderColor = borderCol,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CrimsonSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val frontFile = remember(doc.frontImagePath) {
                                        doc.frontImagePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                                    }
                                    when {
                                        frontFile != null -> {
                                            val thumbRequest = remember(frontFile.path) {
                                                ImageRequest.Builder(context)
                                                    .data(frontFile)
                                                    .size(192)
                                                    .crossfade(false)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = thumbRequest,
                                                contentDescription = primaryTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        !doc.pdfPath.isNullOrBlank() -> {
                                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(28.dp))
                                        }
                                        else -> {
                                            DocumentCategoryArtwork(
                                                categoryKey = item.categoryKey,
                                                modifier = Modifier.size(48.dp)
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = primaryTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (secondaryParts.isNotEmpty()) {
                                        Text(
                                            text = secondaryParts.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (doc.documentNumber.isNotBlank()) {
                                        Text(
                                            text = doc.documentNumber,
                                            fontFamily = numberFamilyForContent(doc.documentNumber),
                                            letterSpacing = if (isAsciiIdCode(doc.documentNumber)) 0.7.sp else 0.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            ShareHelper.copyToClipboard(context, primaryTitle, copyableText)
                                            onShowToast("${s.copiedToast}: $primaryTitle")
                                        },
                                        modifier = Modifier.testTag("copy_doc_${doc.id}")
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = s.copyAll, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { onShareDocument(item) },
                                        modifier = Modifier.testTag("share_doc_${doc.id}")
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = s.share, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val statusLabel = when (item.status) {
                                    DocumentStatus.NO_EXPIRY -> s.noExpiry
                                    DocumentStatus.VALID -> s.validDocs
                                    DocumentStatus.EXPIRING_SOON -> {
                                        val d = item.daysToExpiry ?: 0L
                                        if (d == 0L) s.expiresToday else String.format(s.expiresInDays, d)
                                    }
                                    DocumentStatus.EXPIRED -> String.format(s.expiredDaysAgo, -(item.daysToExpiry ?: 0L))
                                }
                                StatusPill(label = statusLabel, status = item.status)

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!doc.pdfPath.isNullOrBlank()) {
                                        Text("PDF", style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary, fontWeight = FontWeight.Bold)
                                    }
                                    if (doc.ocrText.isNotBlank()) {
                                        Text("TEXT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddDocument,
            containerColor = CrimsonPrimary,
            contentColor = PureWhite,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 20.dp + if (activeCategory != null) contentPadding.calculateEndPadding(layoutDir) else 0.dp,
                    bottom = 20.dp + if (activeCategory != null) contentPadding.calculateBottomPadding() else 0.dp
                )
                .testTag("add_document_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = s.addDocument)
        }
    }

    if (showNewCategoryDialog) {
        var nameEn by remember { mutableStateOf("") }
        var nameNe by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            containerColor = PureWhite,
            title = { Text(s.customCategory, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it },
                        label = { Text(s.categoryNameEn) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nameNe,
                        onValueChange = { nameNe = it },
                        label = { Text(s.categoryNameNe) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameEn.isNotBlank()) {
                            onAddCategory(nameEn.trim(), nameNe.trim().ifBlank { nameEn.trim() })
                            showNewCategoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) { Text(s.cancel) }
            }
        )
    }
}
