package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.BankAccountCodec
import com.example.data.DocumentSideConfig
import com.example.data.NepalBanks
import com.example.data.repository.VaultRepository
import com.example.ui.DocumentStatus
import com.example.ui.DocumentWithStatus
import com.example.ui.components.BankLogoArtwork
import com.example.ui.components.DocumentCategoryArtwork
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.numberFamilyForContent
import com.example.ui.theme.textFamilyForContent
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar
import com.example.util.QrCodeGenerator
import com.example.util.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Digital ID Card + Offline QR Code detail screen inspired by Nepal's Nagarik App.
 * - For double-sided Nepali documents (Citizenship, Passport, License, Lalpurja, etc.):
 *   shows BOTH Front Side AND Back Side cards clearly!
 * - For single-sided documents (National ID, Voter ID, PAN, Birth Cert, Visa, Mark Sheet):
 *   shows ONE clean card only.
 * - For Bank Accounts: shows real Nepal Bank Logo, account details, optional Fonepay QR,
 *   offline QR code, and one-tap Copy / Direct Send actions.
 */
@Composable
fun DocumentCardViewScreen(
    item: DocumentWithStatus,
    repository: VaultRepository,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val doc = item.document
    val isBank = item.categoryKey == "bank"
    val sideSpec = remember(item.categoryKey) { DocumentSideConfig.specFor(item.categoryKey) }
    val bankMeta = remember(isBank, doc.notes) {
        if (isBank) BankAccountCodec.decodeNotes(doc.notes) else null
    }
    val bankInfo = remember(isBank, bankMeta, doc.name) {
        if (isBank) NepalBanks.findByKeyOrName(bankMeta?.bankKey, doc.name) else null
    }

    BackHandler { onBack() }

    var showShareDialog by remember { mutableStateOf(false) }
    var zoomedImage by remember { mutableStateOf<Pair<String, String>?>(null) }

    val qrPayload = remember(doc, item.memberName, item.categoryNameEn, item.categoryKey, sideSpec.hasExpiryDate, isBank, s.isNepali) {
        if (isBank) {
            BankAccountCodec.formatShareText(doc, item.memberName, isNepali = false)
        } else {
            com.example.scanner.OfflineOcrEngine.formatDocumentShareText(
                docName = doc.name,
                categoryName = item.categoryNameEn,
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
                hasExpiryDate = sideSpec.hasExpiryDate,
                isNepali = false,
                includeRawOcr = false
            )
        }
    }

    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = qrPayload) {
        value = withContext(Dispatchers.Default) {
            QrCodeGenerator.generateBitmap(qrPayload, sizePx = 512)
        }
    }

    val layoutDir = LocalLayoutDirection.current
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prev = controller?.isAppearanceLightStatusBars ?: true
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = prev }
    }

    val bankShareText = remember(doc, item.memberName, s.isNepali, isBank) {
        if (isBank) BankAccountCodec.formatShareText(doc, item.memberName, s.isNepali) else ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureWhite)
    ) {
        // Bold Crimson Header Bar extending cleanly behind status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(CrimsonPrimary, CrimsonBright)))
                .padding(
                    start = 8.dp + contentPadding.calculateStartPadding(layoutDir),
                    end = 8.dp + contentPadding.calculateEndPadding(layoutDir),
                    top = 8.dp + contentPadding.calculateTopPadding(),
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back, tint = PureWhite)
                }
                Column {
                    Text(
                        text = doc.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBank) {
                            bankMeta?.accountType?.ifBlank { "Bank Account" } ?: "Bank Account"
                        } else {
                            if (s.isNepali) item.categoryNameNe else item.categoryNameEn
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row {
                IconButton(
                    onClick = {
                        if (isBank) ShareHelper.shareText(context, doc.name, bankShareText)
                        else showShareDialog = true
                    }
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = s.share, tint = PureWhite)
                }
                IconButton(
                    onClick = { onEdit(doc.id) },
                    modifier = Modifier.testTag("card_view_edit_button")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = s.edit, tint = PureWhite)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp + contentPadding.calculateStartPadding(layoutDir),
                    end = 16.dp + contentPadding.calculateEndPadding(layoutDir),
                    top = 14.dp,
                    bottom = 20.dp + contentPadding.calculateBottomPadding()
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isBank && bankInfo != null && bankMeta != null) {
                // === DIGITAL BANK ACCOUNT CARD ===
                val primary = Color(bankInfo.primaryColorHex)
                val secondary = Color(bankInfo.secondaryColorHex)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.62f)
                        .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = primary.copy(alpha = 0.25f))
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(primary, secondary)))
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                BankLogoArtwork(
                                    bank = bankInfo,
                                    customLogoPath = bankMeta.customLogoPath,
                                    size = 44.dp
                                )
                                Column {
                                    Text(
                                        text = doc.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bankMeta.accountType.ifBlank { "Saving" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            if (bankMeta.swiftCode.isNotBlank() || bankInfo.swiftCode.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = PureWhite.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = bankMeta.swiftCode.ifBlank { bankInfo.swiftCode },
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (s.isNepali) "खाता नम्बर" else "ACCOUNT NUMBER",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite.copy(alpha = 0.75f)
                            )
                            Text(
                                text = doc.documentNumber.ifBlank { "—" },
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (s.isNepali) "खातावाला" else "ACCOUNT HOLDER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = bankMeta.accountHolder.ifBlank { item.memberName ?: "—" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (doc.issuingAuthority.isNotBlank()) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (s.isNepali) "शाखा" else "BRANCH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite.copy(alpha = 0.75f)
                                    )
                                    Text(
                                        text = doc.issuingAuthority,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PureWhite,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Attached Fonepay / Bank QR Photo (if saved)
                val bankQrFile = remember(doc.frontImagePath) {
                    doc.frontImagePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                }
                if (bankQrFile != null) {
                    val bankQrReq = remember(bankQrFile.path) {
                        ImageRequest.Builder(context)
                            .data(bankQrFile)
                            .size(960)
                            .crossfade(false)
                            .build()
                    }
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp),
                        onClick = { zoomedImage = (if (s.isNepali) "बैंक QR" else "Bank QR") to bankQrFile.absolutePath }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (s.isNepali) "सेभ गरिएको Fonepay / बैंक QR" else "Saved Fonepay / Bank QR",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CrimsonPrimary
                            )
                            AsyncImage(
                                model = bankQrReq,
                                contentDescription = "Saved Bank QR",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            } else {
                // === SOFT NOTICE BANNER ===
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonSoft.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (sideSpec.isDoubleSided) {
                                if (s.isNepali) "यस कागजातको अगाडि र पछाडि दुवै भाग तल देखाइएको छ।"
                                else "Both Front and Back sides of this document are shown below."
                            } else {
                                if (s.isNepali) "यो एकतर्फी (Single Side) कागजात हो।"
                                else "This is a single-sided document stored securely offline."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // === FRONT SIDE CARD ===
                val frontLabel = if (s.isNepali) sideSpec.frontLabelNe else sideSpec.frontLabelEn
                DocumentSideCard(
                    sideLabel = frontLabel,
                    imagePath = doc.frontImagePath,
                    item = item,
                    isBackSide = false,
                    onClickEdit = { onEdit(doc.id) },
                    onZoomImage = { path -> zoomedImage = frontLabel to path }
                )

                // === BACK SIDE CARD (Shown explicitly for ALL double-sided docs like Citizenship & Passport!) ===
                if (sideSpec.isDoubleSided) {
                    val backLabel = if (s.isNepali) sideSpec.backLabelNe else sideSpec.backLabelEn
                    DocumentSideCard(
                        sideLabel = backLabel,
                        imagePath = doc.backImagePath,
                        item = item,
                        isBackSide = true,
                        onClickEdit = { onEdit(doc.id) },
                        onZoomImage = { path -> zoomedImage = backLabel to path }
                    )
                }
            }

            // Large Scannable Offline QR Code
            qrBitmap?.let { qr ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = PureWhite,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.14f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            bitmap = qr.asImageBitmap(),
                            contentDescription = "Document QR Code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(204.dp)
                        )
                        Text(
                            text = if (isBank) {
                                if (s.isNepali) "बैंक विवरण QR कोड" else "Bank Details QR Code"
                            } else {
                                if (s.isNepali) "अफलाइन QR कोड" else "Offline Verification QR"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Quick Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val copyText = if (isBank) bankShareText else doc.documentNumber.ifBlank { qrPayload }
                        ShareHelper.copyToClipboard(context, doc.name, copyText)
                        onShowToast(s.copiedToast)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBank) (if (s.isNepali) "कपि विवरण" else "Copy Details") else s.copyDocNumber, maxLines = 1)
                }
                Button(
                    onClick = {
                        if (isBank) ShareHelper.shareText(context, doc.name, bankShareText)
                        else showShareDialog = true
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBank) (if (s.isNepali) "पठाउनुहोस्" else "Send / Share") else s.share, maxLines = 1)
                }
            }

            // Clean Single-Line Metadata Table Card
            val parsedOcrMeta = remember(doc.ocrText) {
                if (doc.ocrText.isNotBlank()) com.example.scanner.OfflineOcrEngine.parseSmartFields(doc.ocrText)
                else com.example.scanner.ExtractedFields("")
            }
            val displayHolder = remember(item.memberName, parsedOcrMeta.detectedName, parsedOcrMeta.detectedNameNe, s.noHolderAssigned) {
                item.memberName?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(parsedOcrMeta.detectedName, parsedOcrMeta.detectedNameNe)
                        .distinct()
                        .joinToString(" / ")
                        .ifBlank { s.noHolderAssigned }
            }
            val singleLineSummary = remember(doc, displayHolder, sideSpec.hasExpiryDate, isBank) {
                if (isBank) {
                    BankAccountCodec.formatOneLineSummary(doc, item.memberName)
                } else {
                    listOfNotNull(
                        doc.name.takeIf { it.isNotBlank() },
                        displayHolder.takeIf { it != s.noHolderAssigned && it.isNotBlank() },
                        doc.documentNumber.takeIf { it.isNotBlank() },
                        (doc.issueDateBsIso ?: doc.issueDateAdIso)?.takeIf { it.isNotBlank() }?.let { "Iss: $it" },
                        if (sideSpec.hasExpiryDate) (doc.expiryDateBsIso ?: doc.expiryDateAdIso)?.takeIf { it.isNotBlank() }?.let { "Exp: $it" } else null,
                        doc.issuingAuthority.takeIf { it.isNotBlank() },
                        doc.notes.takeIf { it.isNotBlank() && !it.equals("Name: XX", ignoreCase = true) }
                    ).joinToString(" • ")
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                val detailRows = buildList {
                    if (isBank && bankMeta != null) {
                        add((if (s.isNepali) "बैंक" else "Bank") to doc.name)
                        val holder = bankMeta.accountHolder.ifBlank { item.memberName ?: s.noHolderAssigned }
                        add((if (s.isNepali) "खातावाला" else "Account Holder") to holder)
                        if (doc.documentNumber.isNotBlank()) add((if (s.isNepali) "खाता नं" else "Account No") to doc.documentNumber)
                        if (doc.issuingAuthority.isNotBlank()) add((if (s.isNepali) "शाखा" else "Branch") to doc.issuingAuthority)
                        if (bankMeta.accountType.isNotBlank()) add((if (s.isNepali) "प्रकार" else "Type") to bankMeta.accountType)
                        val sw = bankMeta.swiftCode.ifBlank { bankInfo?.swiftCode.orEmpty() }
                        if (sw.isNotBlank()) add("SWIFT" to sw)
                        if (bankMeta.userNote.isNotBlank()) add(s.additionalNotes to bankMeta.userNote)
                    } else {
                        add(s.docName to doc.name)
                        add(s.docHolder to displayHolder)
                        if (doc.documentNumber.isNotBlank()) add(s.docNumber to doc.documentNumber)
                        val dobRowText = when {
                            !parsedOcrMeta.detectedDobBs.isNullOrBlank() || !parsedOcrMeta.detectedDobAd.isNullOrBlank() ->
                                NepaliCalendar.formatDualDate(parsedOcrMeta.detectedDobAd, parsedOcrMeta.detectedDobBs, s.isNepali)
                            !parsedOcrMeta.detectedDob.isNullOrBlank() -> parsedOcrMeta.detectedDob
                            else -> ""
                        }
                        if (dobRowText.isNotBlank()) {
                            add(s.dateOfBirth to dobRowText)
                        }
                        if (!doc.issueDateAdIso.isNullOrBlank() || !doc.issueDateBsIso.isNullOrBlank()) {
                            add(s.issueDate to NepaliCalendar.formatDualDate(doc.issueDateAdIso, doc.issueDateBsIso, s.isNepali))
                        }
                        if (sideSpec.hasExpiryDate && (!doc.expiryDateAdIso.isNullOrBlank() || !doc.expiryDateBsIso.isNullOrBlank())) {
                            add(s.expiryDate to NepaliCalendar.formatDualDate(doc.expiryDateAdIso, doc.expiryDateBsIso, s.isNepali))
                        }
                        if (doc.issuingAuthority.isNotBlank()) add(s.issuingAuthority to doc.issuingAuthority)
                        if (!parsedOcrMeta.detectedAddress.isNullOrBlank()) {
                            add(s.address to parsedOcrMeta.detectedAddress)
                        }
                        if (doc.notes.isNotBlank() && !doc.notes.equals("Name: XX", ignoreCase = true)) {
                            add(s.additionalNotes to doc.notes)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    detailRows.forEachIndexed { idx, (label, value) ->
                        InfoRow(label = label, value = value)
                        if (idx < detailRows.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = CrimsonSoft,
                                thickness = 1.dp
                            )
                        }
                    }

                    if (singleLineSummary.isNotBlank()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = CrimsonPrimary.copy(alpha = 0.14f),
                            thickness = 1.dp
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonSoft.copy(alpha = 0.55f),
                            onClick = {
                                ShareHelper.copyToClipboard(context, doc.name, if (isBank) bankShareText else singleLineSummary)
                                onShowToast(s.copiedToast)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = singleLineSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Outlined.ContentCopy, contentDescription = s.copyAll, tint = CrimsonPrimary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    if (!isBank && doc.ocrText.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        val sections = remember(doc.ocrText) {
                            com.example.scanner.OfflineOcrEngine.parseSideOcrSections(doc.ocrText)
                        }
                        if (sections.hasLabeledSections) {
                            if (sections.frontText.isNotBlank()) {
                                val displayFront = remember(sections.frontText, item.categoryKey) {
                                    com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
                                        sections.frontText,
                                        item.categoryKey,
                                        isBackSide = false
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (s.isNepali) sideSpec.frontLabelNe else sideSpec.frontLabelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrimsonPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            ShareHelper.copyToClipboard(context, sideSpec.frontLabelEn, displayFront)
                                            onShowToast(s.copiedToast)
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Front", tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                CompactDocumentTextCard(
                                    text = displayFront,
                                    accentColor = CrimsonPrimary,
                                    bgTint = CrimsonSoft.copy(alpha = 0.28f)
                                )
                            }
                            if (sections.backText.isNotBlank()) {
                                val displayBack = remember(sections.backText, item.categoryKey) {
                                    com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
                                        sections.backText,
                                        item.categoryKey,
                                        isBackSide = true
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (s.isNepali) sideSpec.backLabelNe else sideSpec.backLabelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF1E3A8A),
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            ShareHelper.copyToClipboard(context, sideSpec.backLabelEn, displayBack)
                                            onShowToast(s.copiedToast)
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Back", tint = Color(0xFF1E3A8A), modifier = Modifier.size(16.dp))
                                    }
                                }
                                CompactDocumentTextCard(
                                    text = displayBack,
                                    accentColor = Color(0xFF1E3A8A),
                                    bgTint = Color(0xFF1E3A8A).copy(alpha = 0.05f)
                                )
                            }
                        } else {
                            val displaySingle = remember(doc.ocrText, item.categoryKey) {
                                com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
                                    doc.ocrText,
                                    item.categoryKey,
                                    isBackSide = false
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s.ocrTitle, style = MaterialTheme.typography.labelMedium, color = CrimsonPrimary, fontWeight = FontWeight.Bold)
                                IconButton(
                                    onClick = {
                                        ShareHelper.copyToClipboard(context, s.ocrTitle, displaySingle)
                                        onShowToast(s.copiedToast)
                                    }
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = s.copyAll, tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                            CompactDocumentTextCard(
                                text = displaySingle,
                                accentColor = CrimsonPrimary,
                                bgTint = CrimsonSoft.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showShareDialog) {
        ShareDocumentDialog(
            docName = doc.name,
            docNumber = doc.documentNumber,
            holderName = item.memberName ?: s.noHolderAssigned,
            frontPath = doc.frontImagePath,
            backPath = doc.backImagePath,
            pdfPath = doc.pdfPath,
            ocrText = doc.ocrText,
            repository = repository,
            categoryKey = item.categoryKey,
            issueDateAdIso = doc.issueDateAdIso,
            issueDateBsIso = doc.issueDateBsIso,
            expiryDateAdIso = if (sideSpec.hasExpiryDate) doc.expiryDateAdIso else null,
            expiryDateBsIso = if (sideSpec.hasExpiryDate) doc.expiryDateBsIso else null,
            issuingAuthority = doc.issuingAuthority,
            notes = doc.notes,
            onDismiss = { showShareDialog = false }
        )
    }

    zoomedImage?.let { (label, path) ->
        FullScreenDocumentZoomDialog(
            title = label,
            imagePath = path,
            onDismiss = { zoomedImage = null }
        )
    }
}

@Composable
private fun DocumentSideCard(
    sideLabel: String,
    imagePath: String?,
    item: DocumentWithStatus,
    isBackSide: Boolean,
    onClickEdit: () -> Unit,
    onZoomImage: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val doc = item.document
    val imageFile = remember(imagePath) {
        imagePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }
    val hasImage = imageFile != null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isBackSide) Color(0xFF1E3A8A).copy(alpha = 0.12f) else CrimsonSoft
            ) {
                Text(
                    text = sideLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isBackSide) Color(0xFF1E3A8A) else CrimsonPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (!hasImage) {
                Text(
                    text = if (s.isNepali) "फोटो थप्न सम्पादन गर्नुहोस्" else "Tap to add photo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onClickEdit)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable { onZoomImage(imageFile!!.absolutePath) }
                ) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (s.isNepali) "जुम गरेर हेर्नुहोस्" else "Tap to zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (hasImage) {
            val docImageReq = remember(imageFile!!.path) {
                ImageRequest.Builder(context)
                    .data(imageFile)
                    .size(1600)
                    .crossfade(false)
                    .build()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 380.dp)
                    .shadow(6.dp, RoundedCornerShape(18.dp), ambientColor = CrimsonPrimary.copy(alpha = 0.14f))
                    .clip(RoundedCornerShape(18.dp))
                    .background(PureWhite)
                    .border(
                        1.2.dp,
                        if (isBackSide) Color(0xFF1E3A8A).copy(alpha = 0.25f) else CrimsonPrimary.copy(alpha = 0.28f),
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { onZoomImage(imageFile.absolutePath) }
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = docImageReq,
                    contentDescription = sideLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 198.dp, max = 368.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.586f)
                .shadow(6.dp, RoundedCornerShape(18.dp), ambientColor = CrimsonPrimary.copy(alpha = 0.16f))
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isBackSide) Brush.linearGradient(listOf(Color(0xFFF6F8FC), PureWhite, Color(0xFFEEF2FA)))
                    else Brush.linearGradient(listOf(Color(0xFFFFF8F8), PureWhite, Color(0xFFFFECEC)))
                )
                .border(
                    1.2.dp,
                    if (isBackSide) Color(0xFF1E3A8A).copy(alpha = 0.25f) else CrimsonPrimary.copy(alpha = 0.28f),
                    RoundedCornerShape(18.dp)
                )
                .clickable(onClick = onClickEdit)
        ) {
            if (!isBackSide) {
                // Styled Front Card Graphic
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DocumentCategoryArtwork(categoryKey = item.categoryKey, modifier = Modifier.size(46.dp))
                            Column {
                                Text(
                                    text = if (s.isNepali) item.categoryNameNe else item.categoryNameEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = doc.issuingAuthority.ifBlank { s.offlineBadge },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        StatusPill(
                            label = when (item.status) {
                                DocumentStatus.EXPIRED -> s.expiredDocs
                                DocumentStatus.EXPIRING_SOON -> s.expiringDocs
                                else -> s.validDocs
                            },
                            status = item.status
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = item.memberName ?: s.noHolderAssigned,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = doc.documentNumber.ifBlank { "—" },
                            fontFamily = numberFamilyForContent(doc.documentNumber),
                            style = MaterialTheme.typography.titleMedium,
                            color = CrimsonPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(s.issueDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = doc.issueDateBsIso ?: doc.issueDateAdIso ?: "—",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (DocumentSideConfig.hasExpiryDate(item.categoryKey)) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(s.expiryDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = doc.expiryDateBsIso ?: doc.expiryDateAdIso ?: s.noExpiry,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.status == DocumentStatus.EXPIRED) StatusExpired else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else {
                // Styled Back Card Graphic (Authority, Address/Notes, Scan Back prompt)
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sideLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF1E3A8A),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = doc.documentNumber.ifBlank { "BACK" },
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1E3A8A)
                        )
                    }

                    // Simulated back card security stripe
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF1E3A8A).copy(alpha = 0.14f))
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = doc.issuingAuthority.ifBlank { if (s.isNepali) "जारीकर्ता कार्यालय" else "Issuing Authority" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = doc.notes.ifBlank {
                                if (s.isNepali) "पछाडिको फोटो थप्न यहाँ ट्याप गर्नुहोस्"
                                else "Tap here to attach Back side photo"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun FullScreenDocumentZoomDialog(
    title: String,
    imagePath: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val hdRequest = remember(imagePath) {
        ImageRequest.Builder(context)
            .data(File(imagePath))
            .size(2048)
            .crossfade(false)
            .build()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale <= 1.01f) Offset.Zero else offset + pan
                    }
                }
        ) {
            AsyncImage(
                model = hdRequest,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = title,
                        color = PureWhite,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.65f)) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = PureWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Renders extracted document text in a clean, compact, official card-style layout
 * matching real Nepali certificates (compact single-line top header, small clean font,
 * paired Label: Value rows instead of a long messy vertical dump).
 */
@Composable
private fun CompactDocumentTextCard(
    text: String,
    accentColor: Color,
    bgTint: Color
) {
    val lines = remember(text) { text.lines().map { it.trim() }.filter { it.isNotBlank() } }
    val fontFamily = remember(text) { textFamilyForContent(text) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bgTint,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            lines.forEachIndexed { idx, line ->
                val isOfficialHeader = (idx <= 1 && !line.contains(":")) && (
                    line.contains("नेपाल सरकार") ||
                        line.contains("नेपाली नागरिकताको प्रमाणपत्र") ||
                        line.contains("Citizenship Certificate", ignoreCase = true)
                    )

                if (isOfficialHeader) {
                    Text(
                        text = line,
                        fontFamily = fontFamily,
                        fontSize = if (idx == 0) 10.5.sp else 12.sp,
                        lineHeight = if (idx == 0) 14.sp else 16.sp,
                        fontWeight = if (idx == 0) FontWeight.Medium else FontWeight.Bold,
                        color = accentColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (idx == 1 || (idx == 0 && lines.getOrNull(1)?.contains(":") == true)) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 3.dp),
                            color = accentColor.copy(alpha = 0.18f),
                            thickness = 0.8.dp
                        )
                    }
                } else if (line.contains("|") && line.contains(":")) {
                    // Compact 2-column paired row (e.g. "ना.प्र.नं.: ०६-... | ना.कि.: वंशज")
                    val segments = line.split("|").map { it.trim() }.filter { it.isNotBlank() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        segments.forEach { seg ->
                            val k = seg.substringBefore(":").trim()
                            val v = seg.substringAfter(":", "").trim()
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$k:",
                                    fontFamily = fontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = v,
                                    fontFamily = fontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else if (line.contains(":")) {
                    val k = line.substringBefore(":").trim()
                    val v = line.substringAfter(":").trim()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "$k:",
                            fontFamily = fontFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = v,
                            fontFamily = fontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = line,
                        fontFamily = fontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
