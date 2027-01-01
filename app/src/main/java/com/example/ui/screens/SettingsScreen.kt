package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.VaultSettingsState
import com.example.security.BackupResult
import com.example.security.BiometricHelper
import com.example.security.RestoreResult
import com.example.ui.UpdateCheckUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusValid
import com.example.util.ApkDownloadState
import com.example.util.LocalAppStrings
import com.example.util.ShareHelper
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    settings: VaultSettingsState,
    storageBytes: Long,
    updateState: UpdateCheckUiState,
    downloadState: ApkDownloadState = ApkDownloadState.Idle,
    onLanguageChange: (String) -> Unit,
    onUpdateProfile: (name: String, contact: String) -> Unit,
    onChangePin: (current: String, newPin: String, onResult: (Boolean) -> Unit) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onAutoLockChange: (Int) -> Unit,
    onLockNow: () -> Unit,
    onExpiryNotifToggle: (Boolean) -> Unit,
    onBirthdayNotifToggle: (Boolean) -> Unit,
    onUseBsBirthdaysToggle: (Boolean) -> Unit,
    onCheckAlertsNow: () -> Unit,
    onAutoBackupToggle: (Boolean) -> Unit,
    onCreateBackup: (password: String, onResult: (Result<BackupResult>) -> Unit) -> Unit,
    onVerifyBackup: (uri: Uri, password: String, onResult: (Boolean) -> Unit) -> Unit,
    onRestoreBackup: (uri: Uri, password: String, onResult: (Result<RestoreResult>) -> Unit) -> Unit,
    onCheckUpdates: (String) -> Unit,
    onDownloadUpdate: (url: String, versionTag: String) -> Unit = { _, _ -> },
    onOpenDownloadedUpdate: (downloadId: Long, fileName: String) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val biometricAvailable = remember { BiometricHelper.canAuthenticate(context) }

    var showChangePinDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var repoSlug by remember(settings.githubRepoSlug) { mutableStateOf(settings.githubRepoSlug) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onCheckAlertsNow()
    }

    val restoreFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showRestoreDialog = true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(s.settingsTitle, style = MaterialTheme.typography.headlineMedium)
        }

        // Account Profile
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.accountProfileSection, style = MaterialTheme.typography.labelSmall, color = CrimsonPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            text = settings.ownerName.ifBlank { s.noHolderAssigned },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (settings.ownerContact.isNotBlank()) {
                            Text(settings.ownerContact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(
                        onClick = { showEditProfileDialog = true },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(s.edit)
                    }
                }
            }
        }

        // Language
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.languageSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LanguageTogglePill(isNepali = s.isNepali, onToggle = onLanguageChange)
                }
            }
        }

        // Security & PIN
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = CrimsonPrimary)
                        Text(s.securitySection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.biometricLock, style = MaterialTheme.typography.bodyMedium)
                            if (!biometricAvailable) {
                                Text("Unavailable on this device", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = settings.biometricEnabled && biometricAvailable,
                            enabled = biometricAvailable,
                            onCheckedChange = onBiometricToggle
                        )
                    }

                    Text(s.autoLockTimeout, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "30s", 60 to "1m", 300 to "5m").forEach { (sec, label) ->
                            FilterChip(
                                selected = settings.autoLockSeconds == sec,
                                onClick = { onAutoLockChange(sec) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showChangePinDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Password, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.changePin)
                        }
                        Button(
                            onClick = onLockNow,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(s.lockNow)
                        }
                    }
                }
            }
        }

        // Local Notifications
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = CrimsonPrimary)
                        Text(s.notificationsSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.expiryNotifications, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = settings.expiryNotificationsEnabled, onCheckedChange = onExpiryNotifToggle)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.birthdayNotifications, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = settings.birthdayNotificationsEnabled, onCheckedChange = onBirthdayNotifToggle)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.modeBs, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = settings.useBsForBirthdays, onCheckedChange = onUseBsBirthdaysToggle)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(s.requestNotifPermission, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onCheckAlertsNow,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(s.checkAlertsNow, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Encrypted Backup & Restore
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, tint = CrimsonPrimary)
                        Text(s.backupSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.autoLocalBackup, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.autoBackupEnabled, onCheckedChange = onAutoBackupToggle)
                    }
                    if (settings.lastBackupTimestamp > 0L) {
                        val formatted = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(settings.lastBackupTimestamp))
                        Text("${s.lastBackupLabel} $formatted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showBackupDialog = true },
                            modifier = Modifier.weight(1f).testTag("export_backup_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.createEncryptedBackup, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { restoreFilePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f).testTag("restore_backup_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.restoreBackup, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Storage Info
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, tint = CrimsonPrimary)
                        Column {
                            Text(s.storageSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(s.storageUsed, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val sizeMb = storageBytes / (1024.0 * 1024.0)
                    Text(
                        text = if (sizeMb < 0.1) "${storageBytes / 1024} KB" else String.format("%.2f MB", sizeMb),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonPrimary
                    )
                }
            }
        }

        // Clean App Update Card (no GitHub repo input exposed to end users)
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = CrimsonPrimary)
                            Text(s.appInfoSection, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CrimsonSoft
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Button(
                        enabled = updateState !is UpdateCheckUiState.Checking,
                        onClick = { onCheckUpdates(repoSlug) },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_check_update_button")
                    ) {
                        if (updateState is UpdateCheckUiState.Checking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = PureWhite)
                            Spacer(Modifier.width(8.dp))
                            Text(s.checkingUpdates)
                        } else {
                            Text(s.checkUpdates)
                        }
                    }

                    when (updateState) {
                        is UpdateCheckUiState.Success -> {
                            val info = updateState.info
                            if (info.isUpdateAvailable && info.releaseUrl.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = CrimsonPrimary)
                                    Text(String.format(s.updateAvailable, info.latestTag), fontWeight = FontWeight.Bold, color = CrimsonPrimary)
                                }
                                when (downloadState) {
                                    is ApkDownloadState.Downloading -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            LinearProgressIndicator(
                                                progress = { downloadState.progressPercent / 100f },
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                                                color = CrimsonPrimary,
                                                trackColor = CrimsonSoft
                                            )
                                            Text(
                                                text = if (s.isNepali) "डाउनलोड हुँदैछ: ${downloadState.progressPercent}%"
                                                else "Downloading update: ${downloadState.progressPercent}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrimsonPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    is ApkDownloadState.Completed -> {
                                        Button(
                                            onClick = { onOpenDownloadedUpdate(downloadState.downloadId, downloadState.fileName) },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = StatusValid),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(if (s.isNepali) "इंस्टॉल / APK खोल्नुहोस्" else "Install Update (Open APK)")
                                        }
                                    }
                                    is ApkDownloadState.Failed -> {
                                        Text(downloadState.message, color = StatusExpired, style = MaterialTheme.typography.bodySmall)
                                        OutlinedButton(
                                            onClick = { onDownloadUpdate(info.releaseUrl, info.latestTag) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp)
                                        ) { Text(s.downloadUpdate) }
                                    }
                                    ApkDownloadState.Idle -> {
                                        OutlinedButton(
                                            onClick = { onDownloadUpdate(info.releaseUrl, info.latestTag) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp)
                                        ) { Text(s.downloadUpdate) }
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusValid, modifier = Modifier.size(18.dp))
                                    Text(s.upToDate, color = StatusValid, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        is UpdateCheckUiState.Error -> {
                            Text(s.updateCheckFailed, color = StatusExpired, style = MaterialTheme.typography.bodySmall)
                        }
                        else -> {}
                    }
                }
            }
        }

        // About Section (Logo, App Name, Version, Created by Jahagir, Phone Number)
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = CrimsonPrimary)
                        Text(if (s.isNepali) "एपको बारेमा" else "About", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.app_logo),
                            contentDescription = s.appTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(15.dp))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = s.appTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${s.appVersionLabel} v${BuildConfig.VERSION_NAME}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Created by Jahagir",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CrimsonPrimary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CrimsonSoft.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.16f)),
                        onClick = {
                            runCatching {
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+9779800961009"))
                                context.startActivity(dialIntent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("about_phone_row")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.Phone, contentDescription = "Contact Number", tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "+9779800961009",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    ShareHelper.copyToClipboard(context, "Contact", "+9779800961009")
                                    onShowToast("${s.copiedToast}: +9779800961009")
                                }
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Phone Number", tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Privacy Safeguard Notice
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = StatusValid)
                    Text(s.privacyNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { Spacer(Modifier.height(18.dp)) }
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(settings.ownerName) }
        var contact by remember { mutableStateOf(settings.ownerContact) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = PureWhite,
            title = { Text(s.editProfile, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(s.accountNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it },
                        label = { Text(s.accountContactLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().length >= 2) {
                            onUpdateProfile(name.trim(), contact.trim())
                            onShowToast(s.profileUpdated)
                            showEditProfileDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showEditProfileDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showChangePinDialog) {
        var current by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = PureWhite,
            title = { Text(s.changePin, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = current,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) current = it; error = null },
                        label = { Text(s.currentPin) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it; error = null },
                        label = { Text(s.newPin) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let { Text(it, color = StatusExpired, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPin.length !in 4..6) error = s.pinTooShort
                        else onChangePin(current, newPin) { ok ->
                            if (ok) {
                                onShowToast(s.pinUpdated)
                                showChangePinDialog = false
                            } else error = s.wrongPin
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.savePin) }
            },
            dismissButton = { TextButton(onClick = { showChangePinDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showBackupDialog) {
        var password by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) showBackupDialog = false },
            containerColor = PureWhite,
            title = { Text(s.createEncryptedBackup, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(s.backupPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = password.length >= 6 && !busy,
                    onClick = {
                        busy = true
                        onCreateBackup(password) { res ->
                            busy = false
                            res.onSuccess { b ->
                                onShowToast("${s.backupSuccess} (${b.documentCount} docs)")
                                ShareHelper.shareFile(
                                    context,
                                    b.file,
                                    "application/octet-stream",
                                    s.createEncryptedBackup,
                                    "SHA-256: ${b.sha256Checksum}"
                                )
                                showBackupDialog = false
                            }.onFailure {
                                onShowToast(it.message ?: s.restoreFailed)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(if (busy) "..." else s.confirm) }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showRestoreDialog && pendingRestoreUri != null) {
        var password by remember { mutableStateOf("") }
        var statusMsg by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) showRestoreDialog = false },
            containerColor = PureWhite,
            title = { Text(s.restoreBackup, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(s.backupPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        enabled = password.length >= 6 && !busy,
                        onClick = {
                            busy = true
                            onVerifyBackup(pendingRestoreUri!!, password) { ok ->
                                busy = false
                                statusMsg = if (ok) s.backupValid else s.restoreFailed
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.verifyBackup)
                    }
                    statusMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it == s.backupValid) StatusValid else StatusExpired) }
                }
            },
            confirmButton = {
                Button(
                    enabled = password.length >= 6 && !busy,
                    onClick = {
                        busy = true
                        onRestoreBackup(pendingRestoreUri!!, password) { res ->
                            busy = false
                            res.onSuccess {
                                onShowToast("${s.restoreSuccess} (${it.memberCount} / ${it.documentCount})")
                                showRestoreDialog = false
                            }.onFailure {
                                statusMsg = s.restoreFailed
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.restoreBackup) }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text(s.cancel) } }
        )
    }
}
