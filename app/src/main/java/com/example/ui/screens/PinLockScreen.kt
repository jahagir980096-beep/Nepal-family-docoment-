package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.security.BackupResult
import com.example.security.BiometricCapabilities
import com.example.security.BiometricHelper
import com.example.security.BiometricStatus
import com.example.security.DiscoveredBackup
import com.example.security.IntruderAlertManager
import com.example.security.RestoreResult
import com.example.ui.UpdateCheckUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.liquidGlassSheen
import com.example.ui.components.liquidPressScale
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusValid
import androidx.compose.material3.LinearProgressIndicator
import com.example.util.ApkDownloadState
import com.example.util.LocalAppStrings
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinLockScreen(
    isPinConfigured: Boolean,
    pinLength: Int = 0,
    ownerName: String,
    biometricEnabled: Boolean,
    hasRecovery: Boolean,
    recoveryQuestionIndex: Int,
    githubRepoSlug: String,
    backupGmailAddress: String = "",
    discoveredBackups: List<DiscoveredBackup> = emptyList(),
    updateState: UpdateCheckUiState,
    downloadState: ApkDownloadState = ApkDownloadState.Idle,
    onRefreshBackups: () -> Unit = {},
    onRestoreFromLogin: (uri: Uri, password: String, onResult: (Result<RestoreResult>) -> Unit) -> Unit = { _, _, cb -> cb(Result.failure(IllegalStateException("Unavailable"))) },
    onBackupFromLogin: (currentPin: String, backupPassword: String, destinationUri: Uri?, onResult: (Result<BackupResult>) -> Unit) -> Unit = { _, _, _, cb -> cb(Result.failure(IllegalStateException("Unavailable"))) },
    onCheckUpdates: (String) -> Unit,
    onDownloadUpdate: (url: String, versionTag: String) -> Unit = { _, _ -> },
    onOpenDownloadedUpdate: (downloadId: Long, fileName: String) -> Unit = { _, _ -> },
    onLanguageChange: (String) -> Unit,
    onCreateAccount: (ownerName: String, ownerContact: String, pin: String, questionIndex: Int, answer: String, enableBiometric: Boolean) -> Unit,
    isEnteringGuest: Boolean = false,
    onContinueAsGuest: () -> Unit,
    onVerifyPin: (pin: String, onResult: (Boolean) -> Unit) -> Unit,
    onBiometricSuccess: () -> Unit,
    onRecoverPin: (answer: String, newPin: String, onResult: (Boolean) -> Unit) -> Unit,
    onIntruderAttempt: (attemptedPin: String, attemptNumber: Int, lifecycleOwner: LifecycleOwner) -> Unit = { _, _, _ -> }
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val activity = remember(context) { BiometricHelper.findFragmentActivity(context) }
    var biometricCaps by remember {
        mutableStateOf(
            BiometricCapabilities(
                status = BiometricStatus.UNSUPPORTED,
                hasFingerprint = false,
                hasFace = false,
                hasIris = false,
                allowedAuthenticators = 0
            )
        )
    }
    val biometricAvailable = biometricCaps.isAvailable
    var biometricErrorText by remember { mutableStateOf<String?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var preselectedBackup by remember { mutableStateOf<DiscoveredBackup?>(null) }

    val screenLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(screenLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricCaps = BiometricHelper.getCapabilities(context)
            }
        }
        screenLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { screenLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        onRefreshBackups()
        biometricCaps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            BiometricHelper.getCapabilities(context)
        }
    }

    LaunchedEffect(isPinConfigured, biometricEnabled, biometricAvailable) {
        if (isPinConfigured && biometricEnabled && biometricAvailable && activity != null) {
            delay(180L)
            if (screenLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                !activity.isFinishing && !activity.isDestroyed
            ) {
                biometricErrorText = null
                BiometricHelper.showPrompt(
                    activity = activity,
                    title = s.biometricPromptTitle,
                    subtitle = s.biometricPromptSubtitle,
                    negativeButtonText = if (s.isNepali) "पिन हाल्नुहोस्" else "Use PIN",
                    onSuccess = onBiometricSuccess,
                    onError = { err -> biometricErrorText = err }
                )
            }
        }
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Update + Backup/Restore + EN/नेपाली switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PureWhite.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.28f)),
                        shadowElevation = 2.dp,
                        onClick = { showUpdateDialog = true },
                        modifier = Modifier.testTag("login_update_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = s.checkUpdates,
                                tint = CrimsonPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = s.updateButtonShort,
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            if (updateState is UpdateCheckUiState.Success && updateState.info.isUpdateAvailable) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(StatusExpired)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PureWhite.copy(alpha = 0.92f),
                        border = BorderStroke(
                            1.dp,
                            if (discoveredBackups.isNotEmpty()) StatusValid.copy(alpha = 0.55f)
                            else CrimsonPrimary.copy(alpha = 0.28f)
                        ),
                        shadowElevation = 2.dp,
                        onClick = {
                            preselectedBackup = discoveredBackups.firstOrNull()
                            onRefreshBackups()
                            showBackupRestoreDialog = true
                        },
                        modifier = Modifier.testTag("login_backup_restore_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Restore,
                                contentDescription = if (s.isNepali) "ब्याकअप र रिस्टोर" else "Backup & Restore",
                                tint = if (discoveredBackups.isNotEmpty()) StatusValid else CrimsonPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = if (isPinConfigured) {
                                    if (s.isNepali) "ब्याकअप" else "Backup"
                                } else {
                                    if (s.isNepali) "रिस्टोर" else "Restore"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (discoveredBackups.isNotEmpty()) StatusValid else CrimsonPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            if (discoveredBackups.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(StatusValid)
                                )
                            }
                        }
                    }
                }
                LanguageTogglePill(isNepali = s.isNepali, onToggle = onLanguageChange)
            }

            Spacer(Modifier.height(10.dp))

            com.example.ui.components.OfflinePrivacyDisclaimerBanner(
                onDarkHeader = false
            )

            Spacer(Modifier.height(14.dp))

            // Official Nepali Family Documents Logo
            Surface(
                modifier = Modifier.size(86.dp),
                shape = RoundedCornerShape(22.dp),
                color = PureWhite,
                shadowElevation = 6.dp,
                border = BorderStroke(2.dp, PureWhite)
            ) {
                Image(
                    painter = painterResource(R.drawable.app_logo),
                    contentDescription = s.appTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp))
                )
            }

            Spacer(Modifier.height(14.dp))

            if (!isPinConfigured) {
                // Auto-detect & 1-tap Restore banner right above Create Account so reinstalling NEVER forces re-creating an account!
                SetupAutoRestoreBanner(
                    discoveredBackups = discoveredBackups,
                    onQuickRestoreDetected = { backup ->
                        preselectedBackup = backup
                        showBackupRestoreDialog = true
                    },
                    onOpenRestoreDialog = {
                        preselectedBackup = discoveredBackups.firstOrNull()
                        showBackupRestoreDialog = true
                    }
                )
                Spacer(Modifier.height(14.dp))

                // FIRST-TIME STRAIGHTFORWARD FLOW: CREATE ACCOUNT + SET PIN (with Guest option)
                CreateAccountForm(
                    biometricCaps = biometricCaps,
                    isEnteringGuest = isEnteringGuest,
                    onOpenBiometricSetup = { BiometricHelper.openBiometricEnrollSettings(context) },
                    onCreateAccount = onCreateAccount,
                    onContinueAsGuest = onContinueAsGuest
                )
            } else {
                // RETURNING USER: WELCOME BACK + PIN + FINGERPRINT / FACE UNLOCK
                UnlockVaultPanel(
                    pinLength = pinLength,
                    ownerName = ownerName,
                    biometricEnabled = biometricEnabled,
                    biometricAvailable = biometricAvailable && activity != null,
                    biometricNotEnrolled = biometricCaps.status == BiometricStatus.NOT_ENROLLED,
                    biometricError = biometricErrorText,
                    hasRecovery = hasRecovery,
                    recoveryQuestionIndex = recoveryQuestionIndex,
                    onVerifyPin = onVerifyPin,
                    onTriggerBiometric = {
                        biometricErrorText = null
                        activity?.let { act ->
                            BiometricHelper.showPrompt(
                                activity = act,
                                title = s.biometricPromptTitle,
                                subtitle = s.biometricPromptSubtitle,
                                negativeButtonText = if (s.isNepali) "पिन हाल्नुहोस्" else "Use PIN",
                                onSuccess = onBiometricSuccess,
                                onError = { err -> biometricErrorText = err }
                            )
                        }
                    },
                    onOpenBiometricSetup = { BiometricHelper.openBiometricEnrollSettings(context) },
                    onRecoverPin = onRecoverPin,
                    onIntruderAttempt = onIntruderAttempt
                )
            }
        }
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            containerColor = PureWhite,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.app_logo),
                        contentDescription = s.appTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                    )
                    Column {
                        Text(s.appInfoSection, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(s.appTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonSoft.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.appVersionLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = CrimsonPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    when (updateState) {
                        is UpdateCheckUiState.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CrimsonPrimary)
                                Text(s.checkingUpdates, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UpdateCheckUiState.Success -> {
                            val info = updateState.info
                            if (info.isUpdateAvailable && info.releaseUrl.isNotBlank()) {
                                Text(
                                    text = String.format(s.updateAvailable, info.latestTag),
                                    color = CrimsonPrimary,
                                    fontWeight = FontWeight.Bold
                                )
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
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = if (s.isNepali) "डाउनलोड भयो: ${downloadState.fileName}\nDownloads खोलेर यो APK फाइल थिच्नुहोस्।"
                                                else "Downloaded: ${downloadState.fileName}\nTap below to open Downloads, then tap the APK file to install.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StatusValid,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Button(
                                                onClick = { onOpenDownloadedUpdate(downloadState.downloadId, downloadState.fileName) },
                                                modifier = Modifier.fillMaxWidth().testTag("open_downloaded_update_button"),
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusValid),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Text(if (s.isNepali) "Downloads खोलेर इंस्टॉल गर्नुहोस्" else "Open Downloads to Install")
                                            }
                                            TextButton(
                                                onClick = {
                                                    com.example.util.AppUpdateDownloader.openReleaseInBrowser(context, info.releaseUrl)
                                                },
                                                modifier = Modifier.fillMaxWidth().testTag("open_update_in_browser_button")
                                            ) {
                                                Text(
                                                    text = if (s.isNepali) "वा ब्राउजरबाट खोल्नुहोस्" else "Or Download via Browser",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = CrimsonPrimary
                                                )
                                            }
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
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
                    Text(
                        text = s.pinSavedNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = updateState !is UpdateCheckUiState.Checking,
                    onClick = { onCheckUpdates(githubRepoSlug) },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                    modifier = Modifier.testTag("login_check_updates_confirm_button")
                ) {
                    Text(s.checkUpdates)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false }) { Text(s.close) }
            }
        )
    }

    if (showBackupRestoreDialog) {
        LoginBackupRestoreDialog(
            isPinConfigured = isPinConfigured,
            backupGmailAddress = backupGmailAddress,
            discoveredBackups = discoveredBackups,
            initialSelectedBackup = preselectedBackup,
            onDismiss = { showBackupRestoreDialog = false },
            onRestoreFromLogin = onRestoreFromLogin,
            onBackupFromLogin = onBackupFromLogin
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateAccountForm(
    biometricCaps: BiometricCapabilities,
    isEnteringGuest: Boolean = false,
    onOpenBiometricSetup: () -> Unit,
    onCreateAccount: (ownerName: String, ownerContact: String, pin: String, questionIndex: Int, answer: String, enableBiometric: Boolean) -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val s = LocalAppStrings.current
    var fullName by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var selectedPinLength by remember { mutableIntStateOf(4) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPinText by remember { mutableStateOf(true) }
    var selectedQIndex by remember { mutableIntStateOf(0) }
    var questionExpanded by remember { mutableStateOf(false) }
    var recoveryAnswer by remember { mutableStateOf("") }
    var enableBiometric by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    Text(
        text = s.createAccountTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = s.createAccountSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 360.dp)
    )

    Spacer(Modifier.height(18.dp))

    GlassCard(
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = PureWhite.copy(alpha = 0.88f),
                focusedBorderColor = CrimsonPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMessage = null },
                label = { Text(s.accountNameLabel) },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = CrimsonPrimary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("create_account_name_input")
            )

            OutlinedTextField(
                value = contact,
                onValueChange = { contact = it },
                label = { Text(s.accountContactLabel) },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null, tint = CrimsonPrimary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("create_account_contact_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (s.isNepali) "पिनको लम्बाइ छान्नुहोस्" else "Choose PIN Length",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 6, 8).forEach { len ->
                        FilterChip(
                            selected = selectedPinLength == len,
                            onClick = {
                                selectedPinLength = len
                                pin = pin.take(len)
                                confirmPin = confirmPin.take(len)
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    text = if (s.isNepali) "$len अंक" else "$len Digits",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = PureWhite
                            ),
                            modifier = Modifier.weight(1f).testTag("pin_length_chip_$len")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = pin,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(selectedPinLength)
                    pin = digits
                    errorMessage = null
                },
                label = {
                    Text(
                        if (s.isNepali) "$selectedPinLength अंकको पिन *"
                        else "Create $selectedPinLength-Digit PIN *"
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = CrimsonPrimary) },
                trailingIcon = {
                    IconButton(onClick = { showPinText = !showPinText }) {
                        Icon(
                            imageVector = if (showPinText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showPinText) s.hidePin else s.showPin,
                            tint = CrimsonPrimary
                        )
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = if (showPinText) VisualTransformation.None else PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("create_account_pin_input")
            )

            OutlinedTextField(
                value = confirmPin,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(selectedPinLength)
                    confirmPin = digits
                    errorMessage = null
                },
                label = {
                    Text(
                        if (s.isNepali) "$selectedPinLength अंकको पिन फेरि हाल्नुहोस् *"
                        else "Confirm $selectedPinLength-Digit PIN *"
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Check, contentDescription = null, tint = CrimsonPrimary) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = if (showPinText) VisualTransformation.None else PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("create_account_confirm_pin_input")
            )

            ExposedDropdownMenuBox(
                expanded = questionExpanded,
                onExpandedChange = { questionExpanded = !questionExpanded }
            ) {
                OutlinedTextField(
                    value = s.recoveryQuestions.getOrElse(selectedQIndex) { s.recoveryQuestions.first() },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(s.recoveryQuestionLabel) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = questionExpanded) },
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = questionExpanded,
                    onDismissRequest = { questionExpanded = false }
                ) {
                    s.recoveryQuestions.forEachIndexed { idx, q ->
                        DropdownMenuItem(
                            text = { Text(q) },
                            onClick = { selectedQIndex = idx; questionExpanded = false }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = recoveryAnswer,
                onValueChange = { recoveryAnswer = it; errorMessage = null },
                label = { Text("${s.recoveryAnswerLabel} *") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("recovery_answer_input")
            )

            if (biometricCaps.isAvailable) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CrimsonSoft.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                            Icon(Icons.Outlined.Face, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = s.biometricLock,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (s.isNepali) "पिनसँगै औँठाछाप र फेस लकबाट पनि खोल्नुहोस्"
                                    else "Unlock alongside PIN with Fingerprint or Face",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = enableBiometric,
                            onCheckedChange = { enableBiometric = it },
                            modifier = Modifier.testTag("setup_biometric_switch")
                        )
                    }
                }
            } else if (biometricCaps.status == BiometricStatus.NOT_ENROLLED) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonSoft.copy(alpha = 0.45f),
                    onClick = onOpenBiometricSetup,
                    modifier = Modifier.fillMaxWidth().testTag("setup_biometric_enroll_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                        Icon(Icons.Outlined.Face, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (s.isNepali) "औँठाछाप / फेस लक फोन सेटिङमा थप्नुहोस्"
                            else "Set up Fingerprint / Face Lock in Phone Settings",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            errorMessage?.let {
                Text(
                    text = it,
                    color = StatusExpired,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                enabled = !isCreating,
                onClick = {
                    when {
                        fullName.trim().length < 2 -> errorMessage = "${s.accountNameLabel}: ${s.requiredField}"
                        pin.length != selectedPinLength -> errorMessage = if (s.isNepali) "कृपया ठीक $selectedPinLength अंकको पिन हाल्नुहोस्।" else "Please enter an exact $selectedPinLength-digit PIN."
                        pin != confirmPin -> errorMessage = s.pinMismatch
                        recoveryAnswer.trim().length < 2 -> errorMessage = "${s.recoveryAnswerLabel}: ${s.requiredField}"
                        else -> {
                            isCreating = true
                            onCreateAccount(
                                fullName.trim(),
                                contact.trim(),
                                pin,
                                selectedQIndex,
                                recoveryAnswer.trim(),
                                enableBiometric
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("create_account_submit_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                if (isCreating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PureWhite)
                } else {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(s.createAccountButton, fontWeight = FontWeight.Bold)
            }

            Text(
                text = s.pinSavedNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Spacer(Modifier.height(14.dp))

    OutlinedButton(
        enabled = !isEnteringGuest && !isCreating,
        onClick = onContinueAsGuest,
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(50.dp)
            .testTag("continue_as_guest_button"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, CrimsonPrimary.copy(alpha = 0.55f))
    ) {
        if (isEnteringGuest) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = CrimsonPrimary
            )
        } else {
            Icon(Icons.Outlined.Person, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = s.continueAsGuest,
            color = CrimsonPrimary,
            fontWeight = FontWeight.Bold
        )
    }
    Spacer(Modifier.height(4.dp))
    Text(
        text = s.guestModeHint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun UnlockVaultPanel(
    pinLength: Int,
    ownerName: String,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    biometricNotEnrolled: Boolean = false,
    biometricError: String? = null,
    hasRecovery: Boolean,
    recoveryQuestionIndex: Int,
    onVerifyPin: (pin: String, onResult: (Boolean) -> Unit) -> Unit,
    onTriggerBiometric: () -> Unit,
    onOpenBiometricSetup: () -> Unit = {},
    onRecoverPin: (answer: String, newPin: String, onResult: (Boolean) -> Unit) -> Unit,
    onIntruderAttempt: (attemptedPin: String, attemptNumber: Int, lifecycleOwner: LifecycleOwner) -> Unit
) {
    val s = LocalAppStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasExactLength = pinLength in 4..8
    val maxInputLength = if (hasExactLength) pinLength else 8

    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutSeconds by remember { mutableIntStateOf(0) }
    var isVerifying by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000)
            lockoutSeconds--
            if (lockoutSeconds == 0) errorMessage = null
        }
    }

    fun submitPin(candidate: String = pinInput) {
        if (lockoutSeconds > 0 || isVerifying) return
        val minRequired = if (hasExactLength) pinLength else 4
        if (candidate.length < minRequired) {
            errorMessage = if (hasExactLength) {
                if (s.isNepali) "कृपया $pinLength अंकको पिन हाल्नुहोस्।" else "Enter your $pinLength-digit PIN."
            } else s.pinTooShort
            return
        }
        isVerifying = true
        onVerifyPin(candidate) { ok ->
            isVerifying = false
            if (!ok) {
                failedAttempts++
                pinInput = ""
                if (failedAttempts >= IntruderAlertManager.TRIGGER_ATTEMPT_THRESHOLD) {
                    onIntruderAttempt(candidate, failedAttempts, lifecycleOwner)
                }
                if (failedAttempts >= 5) {
                    lockoutSeconds = 30
                    errorMessage = String.format(s.pinAttemptsLockout, lockoutSeconds)
                } else {
                    errorMessage = s.wrongPin
                }
            } else {
                failedAttempts = 0
                errorMessage = null
            }
        }
    }

    fun onDigitPressed(digit: String) {
        if (lockoutSeconds > 0 || isVerifying || pinInput.length >= maxInputLength) return
        val updated = pinInput + digit
        pinInput = updated
        errorMessage = null
        if (hasExactLength && updated.length == pinLength) {
            submitPin(updated)
        }
    }

    Text(
        text = if (ownerName.isNotBlank()) String.format(s.welcomeBackName, ownerName) else s.lockTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = if (hasExactLength) {
            if (s.isNepali) "तपाईंको $pinLength अंकको पिन हाल्नुहोस्" else "Enter your $pinLength-digit PIN"
        } else s.enterPinSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(Modifier.height(22.dp))

    // Exact matching PIN dots (4, 6, or 8 slots — zero extra ghost dots!) with smooth spring scale pop
    val displayDotCount = if (hasExactLength) pinLength else maxOf(4, pinInput.length.coerceAtMost(8))
    val dotSpacing = if (displayDotCount >= 8) 9.dp else 13.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(dotSpacing),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp).testTag("pin_dots_row")
    ) {
        for (i in 0 until displayDotCount) {
            val filled = i < pinInput.length
            val dotScale by animateFloatAsState(
                targetValue = if (filled) 1.16f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = 750f
                ),
                label = "pinDotScale_$i"
            )
            Box(
                modifier = Modifier
                    .size(if (displayDotCount >= 8) 14.dp else 16.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(if (filled) CrimsonPrimary else CrimsonSoft)
                    .border(
                        width = 1.5.dp,
                        color = if (filled) CrimsonPrimary else CrimsonPrimary.copy(alpha = 0.48f),
                        shape = CircleShape
                    )
            )
        }
    }

    Spacer(Modifier.height(6.dp))
    if (isVerifying) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = CrimsonPrimary)
            Text(
                text = if (s.isNepali) "जाँच हुँदैछ..." else "Unlocking...",
                style = MaterialTheme.typography.bodySmall,
                color = CrimsonPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    } else {
        val statusText = errorMessage
            ?: biometricError?.takeIf { it.isNotBlank() }
            ?: if (hasExactLength) {
                if (s.isNepali) "$pinLength अंकको पिन सेट गरिएको छ" else "$pinLength-digit PIN enabled"
            } else s.setPinLengthHint
        val isErrorDisplay = errorMessage != null || !biometricError.isNullOrBlank()
        Text(
            text = statusText,
            color = if (isErrorDisplay) StatusExpired else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isErrorDisplay) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }

    Spacer(Modifier.height(20.dp))

    GlassCard(
        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        contentPadding = PaddingValues(18.dp)
    ) {
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { digit ->
                        PinKeyButton(
                            label = digit,
                            modifier = Modifier.weight(1f).testTag("pin_key_$digit"),
                            onClick = { onDigitPressed(digit) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (biometricEnabled && biometricAvailable) {
                    PinIconKeyButton(
                        icon = Icons.Outlined.Fingerprint,
                        contentDescription = s.useBiometric,
                        tint = CrimsonPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onTriggerBiometric
                    )
                } else {
                    PinIconKeyButton(
                        icon = Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = s.back,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        onClick = { if (pinInput.isNotEmpty() && !isVerifying) pinInput = pinInput.dropLast(1) }
                    )
                }

                PinKeyButton(
                    label = "0",
                    modifier = Modifier.weight(1f).testTag("pin_key_0"),
                    onClick = { onDigitPressed("0") }
                )

                val canSubmit = if (hasExactLength) pinInput.length == pinLength else pinInput.length >= 4
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1.15f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (canSubmit && lockoutSeconds == 0 && !isVerifying) CrimsonPrimary
                            else CrimsonSoft
                        )
                        .clickable(enabled = canSubmit && lockoutSeconds == 0 && !isVerifying) { submitPin() }
                        .testTag("pin_submit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = s.confirm,
                        tint = if (canSubmit) PureWhite else CrimsonPrimary.copy(alpha = 0.45f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }

    if (biometricEnabled && biometricAvailable && pinInput.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { pinInput = pinInput.dropLast(1) }) {
            Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(s.back)
        }
    }

    if (biometricEnabled && biometricAvailable) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onTriggerBiometric,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.2.dp, CrimsonPrimary.copy(alpha = 0.55f)),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(48.dp)
                .testTag("unlock_biometric_button")
        ) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.Face, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (s.isNepali) "औँठाछाप वा फेस लकबाट खोल्नुहोस्" else "Unlock with Fingerprint or Face",
                color = CrimsonPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    } else if (biometricEnabled && biometricNotEnrolled) {
        Spacer(Modifier.height(10.dp))
        TextButton(
            onClick = onOpenBiometricSetup,
            modifier = Modifier.testTag("unlock_enroll_biometric_button")
        ) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.Face, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (s.isNepali) "औँठाछाप / फेस सेटअप गर्न यहाँ थिच्नुहोस्" else "Set up Fingerprint / Face in Settings",
                color = CrimsonPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }

    if (hasRecovery) {
        Spacer(Modifier.height(10.dp))
        TextButton(
            onClick = { showForgotDialog = true },
            modifier = Modifier.testTag("forgot_pin_button")
        ) {
            Text(s.forgotPin, color = CrimsonPrimary, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showForgotDialog) {
        var ans by remember { mutableStateOf("") }
        var targetLen by remember { mutableIntStateOf(if (hasExactLength) pinLength else 4) }
        var newPin by remember { mutableStateOf("") }
        var recError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = PureWhite,
            title = { Text(s.recoveryTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = s.recoveryQuestions.getOrElse(recoveryQuestionIndex) { s.recoveryQuestions.first() },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrimsonPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedTextField(
                        value = ans,
                        onValueChange = { ans = it; recError = null },
                        label = { Text(s.recoveryAnswerLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 6, 8).forEach { len ->
                            FilterChip(
                                selected = targetLen == len,
                                onClick = {
                                    targetLen = len
                                    newPin = newPin.take(len)
                                    recError = null
                                },
                                label = { Text("$len", fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= targetLen && it.all(Char::isDigit)) newPin = it; recError = null },
                        label = { Text("${s.newPin} ($targetLen)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    recError?.let {
                        Text(it, color = StatusExpired, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPin.length != targetLen) {
                            recError = if (s.isNepali) "कृपया ठीक $targetLen अंकको पिन हाल्नुहोस्।" else "Enter an exact $targetLen-digit PIN."
                        } else onRecoverPin(ans, newPin) { ok ->
                            if (ok) showForgotDialog = false
                            else recError = s.recoveryFailed
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.recoveryResetPin) }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val keyBorder = remember {
        Brush.linearGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.96f),
                GlassBorderSubtle.copy(alpha = 0.55f),
                PureWhite.copy(alpha = 0.70f)
            )
        )
    }
    Surface(
        modifier = modifier
            .aspectRatio(1.15f)
            .liquidPressScale(interactionSource, pressedScale = 0.92f),
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, keyBorder),
        shadowElevation = 2.dp,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassSheen(tint = PureWhite, cornerRadiusDp = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PinIconKeyButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .aspectRatio(1.15f)
            .liquidPressScale(interactionSource, pressedScale = 0.92f),
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, PureWhite.copy(alpha = 0.82f)),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassSheen(tint = CrimsonSoft, cornerRadiusDp = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(26.dp))
        }
    }
}
