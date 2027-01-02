package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.security.BackupManager
import com.example.security.BackupResult
import com.example.security.DiscoveredBackup
import com.example.security.RestoreResult
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusValid
import com.example.util.LocalAppStrings
import com.example.util.ShareHelper
import java.text.DateFormat
import java.util.Date

/**
 * Prominent banner shown automatically on the Create Account / Setup screen so users who
 * reinstalled the app can immediately restore ALL saved documents, family members, AND their PIN
 * without creating a dummy new account first.
 */
@Composable
fun SetupAutoRestoreBanner(
    discoveredBackups: List<DiscoveredBackup>,
    onQuickRestoreDetected: (DiscoveredBackup) -> Unit,
    onOpenRestoreDialog: () -> Unit
) {
    val s = LocalAppStrings.current
    val latest = discoveredBackups.firstOrNull()

    Surface(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .testTag("setup_auto_restore_banner"),
        shape = RoundedCornerShape(22.dp),
        color = if (latest != null) StatusValid.copy(alpha = 0.10f) else PureWhite.copy(alpha = 0.92f),
        border = BorderStroke(
            1.2.dp,
            if (latest != null) StatusValid.copy(alpha = 0.45f) else CrimsonPrimary.copy(alpha = 0.25f)
        ),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = null,
                    tint = if (latest != null) StatusValid else CrimsonPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (latest != null) {
                            if (s.isNepali) "पुरानो ब्याकअप भेटियो! डाटा र पिन रिस्टोर गर्नुहोस्"
                            else "Backup Found! Restore Your Data & PIN"
                        } else {
                            if (s.isNepali) "पहिले सेभ गरेको ब्याकअप छ?"
                            else "Already have a Backup? Restore Data & PIN"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (latest != null) StatusValid else CrimsonPrimary
                    )
                    Text(
                        text = if (latest != null) {
                            "${latest.displayName} • ${latest.locationLabel}"
                        } else {
                            if (s.isNepali) "Downloads वा Google Drive (Gmail) बाट कागजात र पिन सिधै फर्काउनुहोस्।"
                            else "Restore all documents, family & PIN directly from Downloads or Google Drive (Gmail)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (latest != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onQuickRestoreDetected(latest) },
                        modifier = Modifier.weight(1f).testTag("setup_quick_restore_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusValid),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (s.isNepali) "तुरुन्त रिस्टोर" else "Restore Now",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenRestoreDialog,
                        modifier = Modifier.weight(1f).testTag("setup_pick_other_backup_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (s.isNepali) "अर्को फाइल" else "Other File",
                            maxLines = 1
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onOpenRestoreDialog,
                    modifier = Modifier.fillMaxWidth().testTag("setup_open_restore_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, CrimsonPrimary.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (s.isNepali) "ब्याकअप रिस्टोर गर्नुहोस् (Phone / Google Drive)"
                        else "Restore Backup (Phone / Google Drive)",
                        color = CrimsonPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Unified Backup & Restore dialog accessible directly from the Login / Create Account screen.
 * - Restore tab (always shown): auto-detected device backups + SAF picker (Downloads / Google Drive)
 *   restoring ALL documents, family members, images, AND account profile + PIN.
 * - Backup tab (shown on PIN Lock screen): verifies current PIN, then saves a full v2 backup
 *   (including PIN + profile + data) to Phone Downloads, Google Drive (Gmail), or Gmail attachment.
 */
@Composable
fun LoginBackupRestoreDialog(
    isPinConfigured: Boolean,
    backupGmailAddress: String,
    discoveredBackups: List<DiscoveredBackup>,
    initialSelectedBackup: DiscoveredBackup? = null,
    onDismiss: () -> Unit,
    onRestoreFromLogin: (uri: Uri, password: String, onResult: (Result<RestoreResult>) -> Unit) -> Unit,
    onBackupFromLogin: (currentPin: String, backupPassword: String, destinationUri: Uri?, onResult: (Result<BackupResult>) -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current

    // 0 = Restore, 1 = Backup (only available if PIN is configured)
    var activeTab by remember { mutableIntStateOf(0) }

    // Restore state
    var selectedUri by remember(initialSelectedBackup) { mutableStateOf(initialSelectedBackup?.uri) }
    var selectedLabel by remember(initialSelectedBackup) { mutableStateOf(initialSelectedBackup?.displayName.orEmpty()) }
    var restorePassword by remember { mutableStateOf("") }
    var showRestorePw by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    // Backup state (PIN Lock screen)
    var currentPin by remember { mutableStateOf("") }
    var backupPassword by remember { mutableStateOf("") }
    var confirmBackupPassword by remember { mutableStateOf("") }
    var showBackupPw by remember { mutableStateOf(false) }
    var isBackingUp by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var backupError by remember { mutableStateOf<String?>(null) }
    var pendingDriveBackup by remember { mutableStateOf(false) }

    val openBackupPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedUri = uri
            selectedLabel = uri.lastPathSegment?.substringAfterLast("/") ?: "Selected .nvault backup"
            restoreError = null
        }
    }

    val createDriveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        pendingDriveBackup = false
        if (uri != null) {
            isBackingUp = true
            backupError = null
            backupStatus = null
            onBackupFromLogin(currentPin, backupPassword, uri) { res ->
                isBackingUp = false
                res.onSuccess { info ->
                    val msg = if (s.isNepali) "Google Drive / फोल्डरमा ब्याकअप सेभ भयो (${info.documentCount} कागजात)!"
                    else "Backup saved to Google Drive / Folder (${info.documentCount} docs)!"
                    backupStatus = msg
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    backupError = err.message ?: if (s.isNepali) "ब्याकअप असफल भयो।" else "Backup failed."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isRestoring && !isBackingUp) onDismiss() },
        containerColor = PureWhite,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Restore, contentDescription = null, tint = CrimsonPrimary)
                    Text(
                        text = if (s.isNepali) "ब्याकअप र रिस्टोर" else "Backup & Restore",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (isPinConfigured) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            label = {
                                Text(
                                    text = if (s.isNepali) "रिस्टोर (Restore)" else "Restore",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = PureWhite
                            ),
                            modifier = Modifier.weight(1f).testTag("login_tab_restore")
                        )
                        FilterChip(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            label = {
                                Text(
                                    text = if (s.isNepali) "ब्याकअप (Backup)" else "Backup Now",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = PureWhite
                            ),
                            modifier = Modifier.weight(1f).testTag("login_tab_backup")
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeTab == 0) {
                    Text(
                        text = if (s.isNepali) "तपाईंको पुरानो .nvault ब्याकअप फाइल छान्नुहोस् — सबै कागजात, परिवार र तपाईंको पिन नम्बरसमेत रिस्टोर हुन्छ।"
                        else "Choose your .nvault backup file from Phone Downloads or Google Drive (Gmail) to restore all documents, family members, AND your PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (discoveredBackups.isNotEmpty()) {
                        Text(
                            text = if (s.isNepali) "फोनमा भेटिएका ब्याकअपहरू:" else "Detected Local Backups:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = StatusValid
                        )
                        discoveredBackups.take(3).forEach { item ->
                            val isSelected = selectedUri == item.uri
                            val dateStr = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                .format(Date(item.modifiedAtMs))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) StatusValid.copy(alpha = 0.14f) else CrimsonSoft.copy(alpha = 0.4f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) StatusValid else CrimsonPrimary.copy(alpha = 0.2f)
                                ),
                                onClick = {
                                    selectedUri = item.uri
                                    selectedLabel = item.displayName
                                    restoreError = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.Backup,
                                        contentDescription = null,
                                        tint = if (isSelected) StatusValid else CrimsonPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.locationLabel} • $dateStr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { openBackupPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("login_pick_backup_file_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (s.isNepali) "फाइल छान्नुहोस् (Downloads / Google Drive)"
                            else "Pick File (Downloads / Google Drive)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (selectedUri != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusValid.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (s.isNepali) "छानिएको फाइल: $selectedLabel" else "Selected: $selectedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusValid,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it; restoreError = null },
                        label = { Text(if (s.isNepali) "ब्याकअप बनाउँदा राखेको पासवर्ड" else "Backup Password (set during backup)") },
                        placeholder = { Text(if (s.isNepali) "तपाईंको ब्याकअप पासवर्ड हाल्नुहोस्" else "Exact backup password") },
                        singleLine = true,
                        isError = restoreError != null,
                        visualTransformation = if (showRestorePw) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showRestorePw = !showRestorePw }) {
                                Icon(
                                    imageVector = if (showRestorePw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showRestorePw) s.hidePin else s.showPin
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("login_restore_password_input")
                    )

                    restoreError?.let { errText ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusExpired.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, StatusExpired.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("login_restore_error_banner")
                        ) {
                            Text(
                                text = errText,
                                color = StatusExpired,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                } else {
                    // BACKUP TAB (PIN Lock Screen)
                    Text(
                        text = if (s.isNepali) "अहिले नै फोन (Downloads), Google Drive वा Gmail मा पूरा ब्याकअप (डाटा + पिन) सेभ गर्नुहोस्।"
                        else "Save a full encrypted backup (documents, family & PIN) right from the Login screen after verifying your PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { currentPin = it.filter(Char::isDigit).take(8); backupError = null },
                        label = { Text(if (s.isNepali) "हालको पिन हाल्नुहोस् *" else "Current Vault PIN *") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = CrimsonPrimary) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("login_backup_pin_input")
                    )

                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it; backupError = null },
                        label = { Text(if (s.isNepali) "नयाँ ब्याकअप पासवर्ड (कम्तिमा ४ अक्षर) *" else "New Backup Password (min 4 chars) *") },
                        singleLine = true,
                        visualTransformation = if (showBackupPw) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showBackupPw = !showBackupPw }) {
                                Icon(
                                    imageVector = if (showBackupPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showBackupPw) s.hidePin else s.showPin
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("login_backup_password_input")
                    )

                    OutlinedTextField(
                        value = confirmBackupPassword,
                        onValueChange = { confirmBackupPassword = it; backupError = null },
                        label = { Text(if (s.isNepali) "ब्याकअप पासवर्ड फेरि हाल्नुहोस् *" else "Confirm Backup Password *") },
                        singleLine = true,
                        isError = confirmBackupPassword.isNotEmpty() && confirmBackupPassword != backupPassword,
                        visualTransformation = if (showBackupPw) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("login_backup_confirm_password_input")
                    )

                    HorizontalDivider(color = CrimsonSoft)

                    val passwordsMatch = backupPassword.length >= 4 && backupPassword == confirmBackupPassword
                    val validInputs = currentPin.length >= 4 && passwordsMatch && !isBackingUp

                    Button(
                        enabled = validInputs,
                        onClick = {
                            isBackingUp = true
                            backupError = null
                            backupStatus = null
                            onBackupFromLogin(currentPin, backupPassword, null) { res ->
                                isBackingUp = false
                                res.onSuccess { info ->
                                    val msg = if (s.isNepali) "सेभ भयो: ${info.displayLocation}"
                                    else "Saved: ${info.displayLocation}"
                                    backupStatus = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }.onFailure { err ->
                                    backupError = err.message ?: "Backup failed"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("login_backup_downloads_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.isNepali) "फोन Downloads मा सेभ गर्नुहोस्" else "Save to Phone Downloads", maxLines = 1)
                    }

                    OutlinedButton(
                        enabled = validInputs,
                        onClick = {
                            pendingDriveBackup = true
                            createDriveBackupLauncher.launch(BackupManager.generateBackupFileName())
                        },
                        modifier = Modifier.fillMaxWidth().testTag("login_backup_drive_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.isNepali) "Google Drive (Gmail) मा सेभ" else "Save to Google Drive (Gmail)", maxLines = 1)
                    }

                    OutlinedButton(
                        enabled = validInputs,
                        onClick = {
                            isBackingUp = true
                            backupError = null
                            backupStatus = null
                            onBackupFromLogin(currentPin, backupPassword, null) { res ->
                                isBackingUp = false
                                res.onSuccess { info ->
                                    backupStatus = if (s.isNepali) "Gmail खुल्दैछ..." else "Opening Gmail..."
                                    ShareHelper.shareFileToGmail(
                                        context = context,
                                        file = info.file,
                                        recipientEmail = backupGmailAddress,
                                        subject = "Nepali Family Documents Encrypted Backup",
                                        body = "Encrypted vault backup (${info.memberCount} members, ${info.documentCount} documents, includes PIN & profile). Restore inside Nepali Family Documents with your backup password.",
                                        chooserTitle = if (s.isNepali) "Gmail मा ब्याकअप पठाउनुहोस्" else "Send Backup to Gmail"
                                    )
                                }.onFailure { err ->
                                    backupError = err.message ?: "Backup failed"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("login_backup_gmail_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.isNepali) "Gmail मा पठाउनुहोस्" else "Send Backup to Gmail", maxLines = 1)
                    }

                    if (isBackingUp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CrimsonPrimary)
                            Text(if (s.isNepali) "ब्याकअप बन्दैछ..." else "Creating backup...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    backupStatus?.let {
                        Text(it, color = StatusValid, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    backupError?.let {
                        Text(it, color = StatusExpired, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            if (activeTab == 0) {
                Button(
                    enabled = selectedUri != null && restorePassword.isNotEmpty() && !isRestoring,
                    onClick = {
                        val targetUri = selectedUri ?: return@Button
                        isRestoring = true
                        restoreError = null
                        onRestoreFromLogin(targetUri, restorePassword) { res ->
                            isRestoring = false
                            res.onSuccess {
                                onDismiss()
                            }.onFailure { err ->
                                val msg = if (s.isNepali) {
                                    "ब्याकअप पासवर्ड गलत छ वा फाइल बिग्रिएको छ। सही पासवर्ड हाल्नुहोस्।"
                                } else {
                                    err.message?.takeIf { it.isNotBlank() }
                                        ?: "Wrong backup password or invalid backup file."
                                }
                                restoreError = msg
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusValid),
                    modifier = Modifier.testTag("login_restore_confirm_button")
                ) {
                    if (isRestoring) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PureWhite)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (s.isNepali) "रिस्टोर गर्नुहोस्" else "Restore Data & PIN")
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isRestoring && !isBackingUp,
                onClick = onDismiss
            ) {
                Text(s.close)
            }
        }
    )
}
