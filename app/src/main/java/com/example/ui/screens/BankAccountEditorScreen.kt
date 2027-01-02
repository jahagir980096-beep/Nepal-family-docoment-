package com.example.ui.screens

import android.app.Activity
import android.net.Uri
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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.example.data.BankAccountCodec
import com.example.data.BankAccountMeta
import com.example.data.NepalBanks
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.repository.VaultRepository
import com.example.ui.components.BankLogoArtwork
import com.example.ui.components.GlassCard
import com.example.ui.components.NepalBankPickerDialog
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PearlBackground
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.util.LocalAppStrings
import com.example.util.ShareHelper
import kotlinx.coroutines.launch
import java.io.File

private val AccountTypes = listOf("Saving", "Current", "Salary", "Fixed", "Wallet")

@Composable
fun BankAccountEditorScreen(
    existingDocument: DocumentEntity?,
    bankCategoryId: Long,
    members: List<FamilyMemberEntity>,
    repository: VaultRepository,
    onSave: (DocumentEntity) -> Unit,
    onDelete: (DocumentEntity) -> Unit,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layoutDir = LocalLayoutDirection.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = runCatching { window?.let { WindowCompat.getInsetsController(it, view) } }.getOrNull()
        val prev = controller?.isAppearanceLightStatusBars ?: true
        runCatching { controller?.isAppearanceLightStatusBars = false }
        onDispose { runCatching { controller?.isAppearanceLightStatusBars = prev } }
    }

    val initialMeta = remember(existingDocument?.id) {
        existingDocument?.let { BankAccountCodec.decodeNotes(it.notes) } ?: BankAccountMeta(bankKey = "nabil")
    }
    val initialBank = remember(existingDocument?.id) {
        NepalBanks.findByKeyOrName(initialMeta.bankKey, existingDocument?.name)
    }

    var selectedBankKey by remember(existingDocument?.id) { mutableStateOf(initialBank.key) }
    var bankName by remember(existingDocument?.id) {
        mutableStateOf(existingDocument?.name.orEmpty().ifBlank { initialBank.name })
    }
    var accountHolder by remember(existingDocument?.id) {
        val fallbackMember = existingDocument?.memberId?.let { id -> members.find { it.id == id }?.fullName }.orEmpty()
        mutableStateOf(initialMeta.accountHolder.ifBlank { fallbackMember })
    }
    var selectedMemberId by remember(existingDocument?.id) { mutableStateOf(existingDocument?.memberId) }
    var accountNumber by remember(existingDocument?.id) { mutableStateOf(existingDocument?.documentNumber.orEmpty()) }
    var branchName by remember(existingDocument?.id) { mutableStateOf(existingDocument?.issuingAuthority.orEmpty()) }
    var accountType by remember(existingDocument?.id) { mutableStateOf(initialMeta.accountType.ifBlank { "Saving" }) }
    var swiftCode by remember(existingDocument?.id) {
        mutableStateOf(initialMeta.swiftCode.ifBlank { initialBank.swiftCode })
    }
    var customLogoPath by remember(existingDocument?.id) { mutableStateOf(initialMeta.customLogoPath) }
    var qrImagePath by remember(existingDocument?.id) { mutableStateOf(existingDocument?.frontImagePath) }
    var userNote by remember(existingDocument?.id) { mutableStateOf(initialMeta.userNote) }

    var showBankPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var accountNumberError by remember { mutableStateOf(false) }
    var bankNameError by remember { mutableStateOf(false) }

    val activeBank = remember(selectedBankKey, bankName) {
        NepalBanks.findByKeyOrName(selectedBankKey, bankName)
    }
    val popularBanks = remember { NepalBanks.popularBanks() }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = runCatching {
                    repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "banklogo")
                }.getOrNull()
                if (saved != null) {
                    customLogoPath = saved
                    onShowToast(if (s.isNepali) "बैंक लोगो सेट भयो" else "Bank logo updated")
                }
            }
        }
    }

    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = runCatching {
                    repository.importUriToVault(uri, repository.vaultDocsDir, "jpg", "bankqr")
                }.getOrNull()
                if (saved != null) qrImagePath = saved
            }
        }
    }

    fun buildPreviewDoc(): DocumentEntity {
        val meta = BankAccountMeta(
            bankKey = selectedBankKey,
            accountHolder = accountHolder.trim(),
            accountType = accountType,
            swiftCode = swiftCode.trim().uppercase(),
            customLogoPath = customLogoPath,
            userNote = userNote.trim()
        )
        return (existingDocument ?: DocumentEntity(categoryId = bankCategoryId, name = "")).copy(
            memberId = selectedMemberId,
            categoryId = bankCategoryId,
            name = bankName.trim(),
            documentNumber = accountNumber.trim(),
            issuingAuthority = branchName.trim(),
            frontImagePath = qrImagePath,
            notes = BankAccountCodec.encodeNotes(meta),
            ocrText = ""
        )
    }

    val previewDoc = buildPreviewDoc()
    val oneLinePreview = BankAccountCodec.formatOneLineSummary(previewDoc, accountHolder)
    val sharePreview = BankAccountCodec.formatShareText(previewDoc, accountHolder, s.isNepali)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PearlBackground)
    ) {
        // Bold Crimson Header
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = s.back, tint = PureWhite)
                }
                Text(
                    text = if (existingDocument == null) {
                        if (s.isNepali) "नयाँ बैंक खाता थप्नुहोस्" else "Add Bank Account"
                    } else {
                        if (s.isNepali) "बैंक खाता सम्पादन" else "Edit Bank Account"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row {
                IconButton(
                    onClick = {
                        if (accountNumber.isNotBlank() || bankName.isNotBlank()) {
                            ShareHelper.shareText(context, bankName.ifBlank { "Bank Account" }, sharePreview)
                        }
                    },
                    modifier = Modifier.testTag("bank_editor_share_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = s.share, tint = PureWhite)
                }
                if (existingDocument != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = s.delete, tint = PureWhite)
                    }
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
                    bottom = 28.dp + contentPadding.calculateBottomPadding()
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Bank Logo + Bank Selector Card
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (s.isNepali) "बैंक र लोगो छान्नुहोस्" else "Bank & Logo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(activeBank.primaryColorHex).copy(alpha = 0.08f),
                        border = BorderStroke(1.2.dp, Color(activeBank.primaryColorHex).copy(alpha = 0.35f)),
                        onClick = { showBankPicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("select_nepal_bank_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BankLogoArtwork(bank = activeBank, customLogoPath = customLogoPath, size = 54.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bankName.ifBlank { activeBank.name },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (s.isNepali) "नेपालका ${NepalBanks.all.size} बैंकबाट छान्न ट्याप गर्नुहोस्"
                                    else "Tap to pick from ${NepalBanks.all.size} Nepal banks & wallets",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = CrimsonPrimary)
                        }
                    }

                    // Quick-select popular Nepal banks & wallets strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        popularBanks.forEach { bank ->
                            val isSelected = selectedBankKey == bank.key
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) Color(bank.primaryColorHex).copy(alpha = 0.14f) else PureWhite,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) Color(bank.primaryColorHex) else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
                                ),
                                onClick = {
                                    selectedBankKey = bank.key
                                    bankName = bank.name
                                    bankNameError = false
                                    swiftCode = bank.swiftCode
                                    customLogoPath = null
                                    if (bank.group == com.example.data.BankGroup.WALLET) {
                                        accountType = "Wallet"
                                    } else if (accountType == "Wallet") {
                                        accountType = "Saving"
                                    }
                                },
                                modifier = Modifier.testTag("quick_bank_${bank.key}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BankLogoArtwork(bank = bank, size = 28.dp)
                                    Text(
                                        text = bank.shortName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color(bank.primaryColorHex) else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (s.isNepali) "आफ्नै लोगो" else "Set Custom Logo", maxLines = 1)
                        }
                        if (!customLogoPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { customLogoPath = null },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (s.isNepali) "हटाउनुहोस्" else "Reset")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { typed ->
                            bankName = typed
                            bankNameError = false
                            val matched = NepalBanks.matchByName(typed)
                            if (matched != null) {
                                val prevBank = NepalBanks.findByKey(selectedBankKey)
                                selectedBankKey = matched.key
                                if (swiftCode.isBlank() || swiftCode == prevBank?.swiftCode) {
                                    swiftCode = matched.swiftCode
                                }
                            } else {
                                // Clear stale bank key so the wrong bank logo is never displayed
                                selectedBankKey = "custom"
                            }
                        },
                        label = { Text(if (s.isNepali) "बैंकको नाम *" else "Bank Name *") },
                        isError = bankNameError,
                        leadingIcon = { Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = CrimsonPrimary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("bank_name_input")
                    )
                }
            }

            // Account Details Card
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (s.isNepali) "खाता विवरण" else "Account Details",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonPrimary
                    )

                    OutlinedTextField(
                        value = accountHolder,
                        onValueChange = { accountHolder = it },
                        label = { Text(if (s.isNepali) "खातावालाको नाम" else "Account Holder Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("bank_holder_input")
                    )

                    if (members.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            members.forEach { mem ->
                                FilterChip(
                                    selected = selectedMemberId == mem.id,
                                    onClick = {
                                        selectedMemberId = mem.id
                                        accountHolder = mem.fullName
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

                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it; accountNumberError = false },
                        label = { Text(if (s.isNepali) "खाता नम्बर / मोबाइल नं *" else "Account Number / Wallet ID *") },
                        isError = accountNumberError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("bank_account_number_input")
                    )

                    OutlinedTextField(
                        value = branchName,
                        onValueChange = { branchName = it },
                        label = { Text(if (s.isNepali) "शाखा (Branch)" else "Branch Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AccountTypes.forEach { type ->
                            FilterChip(
                                selected = accountType == type,
                                onClick = { accountType = type },
                                label = { Text(type) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = swiftCode,
                        onValueChange = { swiftCode = it.uppercase() },
                        label = { Text("SWIFT Code (${if (s.isNepali) "ऐच्छिक" else "Optional"})") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = userNote,
                        onValueChange = { userNote = it },
                        label = { Text(s.additionalNotes) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (oneLinePreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonSoft.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.16f)),
                            onClick = {
                                ShareHelper.copyToClipboard(context, bankName.ifBlank { "Bank" }, sharePreview)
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
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Outlined.ContentCopy, contentDescription = s.copyAll, tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Optional Fonepay / Bank QR Photo Card
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CrimsonSoft)
                            .clickable { qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentAlignment = Alignment.Center
                    ) {
                        val qrFile = qrImagePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.isFile }
                        if (qrFile != null) {
                            AsyncImage(
                                model = qrFile,
                                contentDescription = "Bank QR",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Outlined.QrCode2, contentDescription = "Attach QR", tint = CrimsonPrimary, modifier = Modifier.size(32.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (s.isNepali) "Fonepay / बैंक QR फोटो" else "Fonepay / Bank QR Photo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (s.isNepali) "ऐच्छिक — स्क्यान गरेर पठाउन सेभ गर्नुहोस्" else "Optional — save your bank QR for instant sharing",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (qrImagePath == null) "QR" else "Change")
                    }
                }
            }

            Button(
                onClick = {
                    if (bankName.isBlank()) bankNameError = true
                    if (accountNumber.isBlank()) accountNumberError = true
                    if (!bankNameError && !accountNumberError) {
                        onSave(buildPreviewDoc())
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_bank_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Text(s.save, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showBankPicker) {
        NepalBankPickerDialog(
            selectedBankKey = selectedBankKey,
            customLogoPath = customLogoPath,
            onSelectBank = { bank ->
                selectedBankKey = bank.key
                customLogoPath = null
                if (bank.key != "custom") {
                    bankName = bank.name
                    bankNameError = false
                    swiftCode = bank.swiftCode
                    if (bank.group == com.example.data.BankGroup.WALLET) {
                        accountType = "Wallet"
                    } else if (accountType == "Wallet") {
                        accountType = "Saving"
                    }
                } else {
                    swiftCode = ""
                }
                showBankPicker = false
            },
            onPickCustomLogo = {
                showBankPicker = false
                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showBankPicker = false }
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
