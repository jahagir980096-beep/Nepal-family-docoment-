package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.R
import com.example.security.BiometricHelper
import com.example.ui.UpdateCheckUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LiquidGlassBackdrop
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
    ownerName: String,
    biometricEnabled: Boolean,
    hasRecovery: Boolean,
    recoveryQuestionIndex: Int,
    githubRepoSlug: String,
    updateState: UpdateCheckUiState,
    downloadState: ApkDownloadState = ApkDownloadState.Idle,
    onCheckUpdates: (String) -> Unit,
    onDownloadUpdate: (url: String, versionTag: String) -> Unit = { _, _ -> },
    onOpenDownloadedUpdate: (downloadId: Long, fileName: String) -> Unit = { _, _ -> },
    onLanguageChange: (String) -> Unit,
    onCreateAccount: (ownerName: String, ownerContact: String, pin: String, questionIndex: Int, answer: String) -> Unit,
    onContinueAsGuest: () -> Unit,
    onVerifyPin: (pin: String, onResult: (Boolean) -> Unit) -> Unit,
    onBiometricSuccess: () -> Unit,
    onRecoverPin: (answer: String, newPin: String, onResult: (Boolean) -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailable = remember { BiometricHelper.canAuthenticate(context) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isPinConfigured, biometricEnabled) {
        if (isPinConfigured && biometricEnabled && biometricAvailable && activity != null) {
            BiometricHelper.showPrompt(
                activity = activity,
                title = s.biometricPromptTitle,
                subtitle = s.biometricPromptSubtitle,
                negativeButtonText = s.cancel,
                onSuccess = onBiometricSuccess,
                onError = {}
            )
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
            // Top bar: Update button + EN/नेपाली switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdate,
                            contentDescription = s.checkUpdates,
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(18.dp)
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
                LanguageTogglePill(isNepali = s.isNepali, onToggle = onLanguageChange)
            }

            Spacer(Modifier.height(22.dp))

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
                // FIRST-TIME STRAIGHTFORWARD FLOW: CREATE ACCOUNT + SET PIN (with Guest option)
                CreateAccountForm(
                    onCreateAccount = onCreateAccount,
                    onContinueAsGuest = onContinueAsGuest
                )
            } else {
                // RETURNING USER: WELCOME BACK + PIN UNLOCK
                UnlockVaultPanel(
                    ownerName = ownerName,
                    biometricEnabled = biometricEnabled,
                    biometricAvailable = biometricAvailable && activity != null,
                    hasRecovery = hasRecovery,
                    recoveryQuestionIndex = recoveryQuestionIndex,
                    onVerifyPin = onVerifyPin,
                    onTriggerBiometric = {
                        activity?.let { act ->
                            BiometricHelper.showPrompt(
                                activity = act,
                                title = s.biometricPromptTitle,
                                subtitle = s.biometricPromptSubtitle,
                                negativeButtonText = s.cancel,
                                onSuccess = onBiometricSuccess,
                                onError = {}
                            )
                        }
                    },
                    onRecoverPin = onRecoverPin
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateAccountForm(
    onCreateAccount: (ownerName: String, ownerContact: String, pin: String, questionIndex: Int, answer: String) -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val s = LocalAppStrings.current
    var fullName by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPinText by remember { mutableStateOf(true) }
    var selectedQIndex by remember { mutableIntStateOf(0) }
    var questionExpanded by remember { mutableStateOf(false) }
    var recoveryAnswer by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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

            OutlinedTextField(
                value = pin,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(6)
                    pin = digits
                    errorMessage = null
                },
                label = { Text(s.createPinFieldLabel) },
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
                    val digits = raw.filter(Char::isDigit).take(6)
                    confirmPin = digits
                    errorMessage = null
                },
                label = { Text(s.confirmPinFieldLabel) },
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
                onClick = {
                    when {
                        fullName.trim().length < 2 -> errorMessage = "${s.accountNameLabel}: ${s.requiredField}"
                        pin.length !in 4..6 -> errorMessage = s.pinTooShort
                        pin != confirmPin -> errorMessage = s.pinMismatch
                        recoveryAnswer.trim().length < 2 -> errorMessage = "${s.recoveryAnswerLabel}: ${s.requiredField}"
                        else -> onCreateAccount(
                            fullName.trim(),
                            contact.trim(),
                            pin,
                            selectedQIndex,
                            recoveryAnswer.trim()
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("create_account_submit_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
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
        onClick = onContinueAsGuest,
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(50.dp)
            .testTag("continue_as_guest_button"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, CrimsonPrimary.copy(alpha = 0.55f))
    ) {
        Icon(Icons.Outlined.Person, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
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
    ownerName: String,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    hasRecovery: Boolean,
    recoveryQuestionIndex: Int,
    onVerifyPin: (pin: String, onResult: (Boolean) -> Unit) -> Unit,
    onTriggerBiometric: () -> Unit,
    onRecoverPin: (answer: String, newPin: String, onResult: (Boolean) -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutSeconds by remember { mutableIntStateOf(0) }
    var showForgotDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000)
            lockoutSeconds--
            if (lockoutSeconds == 0) errorMessage = null
        }
    }

    fun submitPin() {
        if (lockoutSeconds > 0) return
        if (pinInput.length !in 4..6) {
            errorMessage = s.pinTooShort
            return
        }
        onVerifyPin(pinInput) { ok ->
            if (!ok) {
                failedAttempts++
                pinInput = ""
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

    Text(
        text = if (ownerName.isNotBlank()) String.format(s.welcomeBackName, ownerName) else s.lockTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = s.enterPinSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(Modifier.height(22.dp))

    // PIN Dots
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        val maxDots = maxOf(4, pinInput.length.coerceAtMost(6))
        for (i in 0 until 6) {
            val filled = i < pinInput.length
            val visibleSlot = i < maxDots
            Box(
                modifier = Modifier
                    .size(if (filled) 18.dp else 15.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            filled -> CrimsonPrimary
                            visibleSlot -> CrimsonSoft
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = when {
                            filled -> CrimsonPrimary
                            visibleSlot -> CrimsonPrimary.copy(alpha = 0.45f)
                            else -> CrimsonPrimary.copy(alpha = 0.18f)
                        },
                        shape = CircleShape
                    )
            )
        }
    }

    Spacer(Modifier.height(6.dp))
    Text(
        text = errorMessage ?: s.setPinLengthHint,
        color = if (errorMessage != null) StatusExpired else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (errorMessage != null) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = TextAlign.Center
    )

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
                            onClick = {
                                if (lockoutSeconds == 0 && pinInput.length < 6) {
                                    pinInput += digit
                                    errorMessage = null
                                }
                            }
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
                        onClick = { if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1) }
                    )
                }

                PinKeyButton(
                    label = "0",
                    modifier = Modifier.weight(1f).testTag("pin_key_0"),
                    onClick = {
                        if (lockoutSeconds == 0 && pinInput.length < 6) {
                            pinInput += "0"
                            errorMessage = null
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1.15f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (pinInput.length >= 4 && lockoutSeconds == 0) CrimsonPrimary
                            else CrimsonSoft
                        )
                        .clickable(enabled = pinInput.length >= 4 && lockoutSeconds == 0) { submitPin() }
                        .testTag("pin_submit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = s.confirm,
                        tint = if (pinInput.length >= 4) PureWhite else CrimsonPrimary.copy(alpha = 0.45f),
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

    if (hasRecovery) {
        Spacer(Modifier.height(14.dp))
        TextButton(
            onClick = { showForgotDialog = true },
            modifier = Modifier.testTag("forgot_pin_button")
        ) {
            Text(s.forgotPin, color = CrimsonPrimary, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showForgotDialog) {
        var ans by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var recError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = PureWhite,
            title = { Text(s.recoveryTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text(s.newPin) },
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
                        if (newPin.length !in 4..6) recError = s.pinTooShort
                        else onRecoverPin(ans, newPin) { ok ->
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
    Surface(
        modifier = modifier.aspectRatio(1.15f),
        shape = RoundedCornerShape(20.dp),
        color = PureWhite.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, GlassBorderSubtle),
        shadowElevation = 2.dp,
        onClick = onClick
    ) {
        Box(contentAlignment = Alignment.Center) {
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
    Surface(
        modifier = modifier.aspectRatio(1.15f),
        shape = RoundedCornerShape(20.dp),
        color = CrimsonSoft.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, GlassBorderSubtle),
        onClick = onClick
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(26.dp))
        }
    }
}
