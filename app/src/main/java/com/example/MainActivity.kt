package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DocFilterMode
import com.example.ui.DocumentWithStatus
import com.example.ui.VaultViewModel
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.liquidGlassSheen
import com.example.ui.components.liquidPressScale
import com.example.ui.screens.BankAccountEditorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentCardViewScreen
import com.example.ui.screens.DocumentEditorScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.FamilyScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.ShareDocumentDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NepaliFamilyDocsTheme
import com.example.ui.theme.PureWhite
import com.example.util.EnglishStrings
import com.example.util.LocalAppStrings
import com.example.util.NepaliStrings

enum class AppScreen {
    HOME, FAMILY, DOCUMENTS, SETTINGS, DOC_CARD_VIEW, DOC_EDITOR, SCANNER
}

private fun AppScreen.isDetailScreen(): Boolean =
    this == AppScreen.DOC_CARD_VIEW || this == AppScreen.DOC_EDITOR || this == AppScreen.SCANNER

private data class NavTab(
    val screen: AppScreen,
    val label: String,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector
)

class MainActivity : AppCompatActivity() {

    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
            val hasRecovery by viewModel.hasRecovery.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
            val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
            val discoveredBackups by viewModel.discoveredBackups.collectAsStateWithLifecycle()
            val isEnteringGuest by viewModel.isEnteringGuest.collectAsStateWithLifecycle()
            val isNepali = settings.languageCode == "ne"
            val strings = if (isNepali) NepaliStrings else EnglishStrings

            NepaliFamilyDocsTheme(isNepali = isNepali) {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    AnimatedContent(
                        targetState = isUnlocked,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                scaleIn(
                                    initialScale = 0.97f,
                                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                                )) togetherWith
                                fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                        },
                        label = "vaultLockTransition"
                    ) { unlocked ->
                        if (!unlocked) {
                            PinLockScreen(
                                isPinConfigured = settings.isPinConfigured,
                                pinLength = settings.pinLength,
                                ownerName = settings.ownerName,
                                biometricEnabled = settings.biometricEnabled,
                                hasRecovery = hasRecovery,
                                recoveryQuestionIndex = settings.recoveryQuestionIndex,
                                githubRepoSlug = settings.githubRepoSlug,
                                backupGmailAddress = settings.backupGmailAddress,
                                discoveredBackups = discoveredBackups,
                                updateState = updateState,
                                downloadState = downloadState,
                                onRefreshBackups = { viewModel.refreshDiscoveredBackups() },
                                onRestoreFromLogin = { uri, pw, cb -> viewModel.restoreBackupFromLogin(uri, pw, cb) },
                                onBackupFromLogin = { pin, pw, uri, cb -> viewModel.backupFromLogin(pin, pw, uri, cb) },
                                onCheckUpdates = { viewModel.checkForUpdates(it) },
                                onDownloadUpdate = { url, tag -> viewModel.startUpdateDownload(url, tag) },
                                onOpenDownloadedUpdate = { id, name -> viewModel.openDownloadedUpdate(id, name) },
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onCreateAccount = { name, contact, pin, qIdx, ans, enableBiometric ->
                                    viewModel.createAccountAndPin(name, contact, pin, qIdx, ans, enableBiometric) {}
                                },
                                isEnteringGuest = isEnteringGuest,
                                onContinueAsGuest = {
                                    viewModel.enterGuestMode()
                                },
                                onVerifyPin = { pin, cb ->
                                    viewModel.unlockWithPin(pin, cb)
                                },
                                onBiometricSuccess = {
                                    viewModel.unlockWithBiometric()
                                },
                                onRecoverPin = { ans, newPin, cb ->
                                    viewModel.verifyRecoveryAndResetPin(ans, newPin, cb)
                                },
                                onIntruderAttempt = { attemptedPin, attemptNumber, owner ->
                                    viewModel.onWrongPinThresholdReached(attemptedPin, attemptNumber, owner)
                                }
                            )
                        } else {
                            VaultMainShell(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

@Composable
private fun VaultMainShell(viewModel: VaultViewModel) {
    val s = LocalAppStrings.current
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    var currentScreen by remember { mutableStateOf(AppScreen.HOME) }
    var previousScreenBeforeScanner by remember { mutableStateOf(AppScreen.DOC_EDITOR) }
    var previousScreenBeforeCardView by remember { mutableStateOf(AppScreen.DOCUMENTS) }
    var viewingDocumentId by remember { mutableStateOf<Long?>(null) }
    var lastViewedCardItem by remember { mutableStateOf<DocumentWithStatus?>(null) }
    var editingDocumentId by remember { mutableStateOf<Long?>(null) }
    var preselectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var shareTarget by remember { mutableStateOf<DocumentWithStatus?>(null) }

    var pendingScanPath by remember { mutableStateOf<String?>(null) }
    var pendingScanSide by remember { mutableStateOf("FRONT") }
    var pendingScanOcr by remember { mutableStateOf<String?>(null) }
    var pendingScanPdf by remember { mutableStateOf<String?>(null) }

    fun navigateBackFromCardView() {
        currentScreen = previousScreenBeforeCardView
    }

    fun navigateBackFromEditor() {
        val backToCard = editingDocumentId != null && viewingDocumentId == editingDocumentId
        editingDocumentId = null
        preselectedCategoryId = null
        viewModel.clearEditorDraft()
        pendingScanPath = null
        pendingScanOcr = null
        pendingScanPdf = null
        currentScreen = if (backToCard) AppScreen.DOC_CARD_VIEW else AppScreen.DOCUMENTS
    }

    fun navigateBackFromScanner() {
        currentScreen = if (previousScreenBeforeScanner == AppScreen.DOC_EDITOR && viewModel.editorDraft.value != null) {
            AppScreen.DOC_EDITOR
        } else {
            AppScreen.DOCUMENTS
        }
    }

    fun navigateBackToHome() {
        if (currentScreen == AppScreen.DOCUMENTS) {
            viewModel.setCategoryFilter(null)
            viewModel.setMemberFilter(null)
            viewModel.updateSearchQuery("")
        }
        currentScreen = AppScreen.HOME
    }

    val navTabs = remember(s) {
        listOf(
            NavTab(AppScreen.HOME, s.navHome, Icons.Outlined.Home, Icons.Filled.Home),
            NavTab(AppScreen.FAMILY, s.navFamily, Icons.Outlined.Group, Icons.Filled.Group),
            NavTab(AppScreen.DOCUMENTS, s.navDocuments, Icons.Outlined.Description, Icons.Filled.Description),
            NavTab(AppScreen.SETTINGS, s.navSettings, Icons.Outlined.Settings, Icons.Filled.Settings)
        )
    }

    val showChrome = currentScreen != AppScreen.DOC_EDITOR &&
        currentScreen != AppScreen.SCANNER &&
        currentScreen != AppScreen.DOC_CARD_VIEW

    // Render unified Liquid Glass ambient orbs behind all main app screens except full-screen camera/card viewer
    val needsBackdrop = currentScreen != AppScreen.SCANNER && currentScreen != AppScreen.DOC_CARD_VIEW

    // Single authoritative BackHandler outside AnimatedContent & backdrop toggles so pressing Back
    // on Citizenship/any document or sub-screen ALWAYS returns cleanly instead of closing the app.
    BackHandler(enabled = shareTarget != null || currentScreen != AppScreen.HOME) {
        when {
            shareTarget != null -> shareTarget = null
            currentScreen == AppScreen.SCANNER -> navigateBackFromScanner()
            currentScreen == AppScreen.DOC_EDITOR -> navigateBackFromEditor()
            currentScreen == AppScreen.DOC_CARD_VIEW -> navigateBackFromCardView()
            else -> navigateBackToHome()
        }
    }

    val shellContent: @Composable () -> Unit = {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && showChrome) {
                    NavigationRail(
                        containerColor = PureWhite.copy(alpha = 0.84f),
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentScreen == tab.screen
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab.screen == AppScreen.DOCUMENTS) {
                                        viewModel.setCategoryFilter(null)
                                    }
                                    currentScreen = tab.screen
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.screen.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.iconFilled else tab.iconOutlined,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CrimsonPrimary,
                                    selectedTextColor = CrimsonPrimary,
                                    indicatorColor = CrimsonSoft
                                )
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail && showChrome) {
                            LiquidGlassBottomBar(
                                tabs = navTabs,
                                currentScreen = currentScreen,
                                onSelectTab = { screen ->
                                    if (screen == AppScreen.DOCUMENTS) {
                                        viewModel.setCategoryFilter(null)
                                    }
                                    currentScreen = screen
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            val enteringDetail = targetState.isDetailScreen() && !initialState.isDetailScreen()
                            val exitingDetail = !targetState.isDetailScreen() && initialState.isDetailScreen()
                            when {
                                enteringDetail -> {
                                    (slideInHorizontally(
                                        animationSpec = tween(190, easing = FastOutSlowInEasing),
                                        initialOffsetX = { it / 6 }
                                    ) + fadeIn(tween(180))) togetherWith
                                        fadeOut(tween(120))
                                }
                                exitingDetail -> {
                                    fadeIn(tween(160)) togetherWith
                                        (slideOutHorizontally(
                                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                                            targetOffsetX = { it / 6 }
                                        ) + fadeOut(tween(140)))
                                }
                                else -> {
                                    fadeIn(tween(145, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(105, easing = FastOutSlowInEasing))
                                }
                            }
                        },
                        label = "vaultScreenTransition"
                    ) { targetScreen ->
                    when (targetScreen) {
                        AppScreen.HOME -> {
                            val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
                            val categories by viewModel.categories.collectAsStateWithLifecycle()
                            val documents by viewModel.documents.collectAsStateWithLifecycle()
                            val settings by viewModel.settings.collectAsStateWithLifecycle()
                            val isGuestDemoMode by viewModel.isGuestDemoMode.collectAsStateWithLifecycle()
                            val intruderAlerts by viewModel.intruderAlerts.collectAsStateWithLifecycle()
                            DashboardScreen(
                                summary = summary,
                                categories = categories,
                                documents = documents,
                                ownerName = settings.ownerName,
                                isNepali = s.isNepali,
                                isGuestDemoMode = isGuestDemoMode,
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onLockNow = { viewModel.lockVault() },
                                onNavigateFamily = { currentScreen = AppScreen.FAMILY },
                                onNavigateDocuments = { mode ->
                                    viewModel.setDocFilter(mode)
                                    viewModel.setMemberFilter(null)
                                    viewModel.setCategoryFilter(null)
                                    currentScreen = AppScreen.DOCUMENTS
                                },
                                onSelectCategory = { catId ->
                                    viewModel.setCategoryFilter(catId)
                                    viewModel.setMemberFilter(null)
                                    viewModel.setDocFilter(DocFilterMode.ALL)
                                    currentScreen = AppScreen.DOCUMENTS
                                },
                                onAddCategory = { en, ne -> viewModel.addCustomCategory(en, ne) },
                                onNavigateScanner = {
                                    editingDocumentId = null
                                    preselectedCategoryId = null
                                    pendingScanPath = null
                                    pendingScanOcr = null
                                    pendingScanPdf = null
                                    viewModel.clearEditorDraft()
                                    pendingScanSide = "FRONT"
                                    previousScreenBeforeScanner = AppScreen.DOC_EDITOR
                                    currentScreen = AppScreen.SCANNER
                                },
                                onNavigateAddDoc = {
                                    editingDocumentId = null
                                    preselectedCategoryId = null
                                    pendingScanPath = null
                                    pendingScanOcr = null
                                    pendingScanPdf = null
                                    viewModel.clearEditorDraft()
                                    currentScreen = AppScreen.DOC_EDITOR
                                },
                                onOpenDocument = { id ->
                                    viewingDocumentId = id
                                    previousScreenBeforeCardView = AppScreen.HOME
                                    currentScreen = AppScreen.DOC_CARD_VIEW
                                },
                                intruderAlerts = intruderAlerts,
                                onDeleteIntruderAlert = { viewModel.deleteIntruderAlert(it) },
                                onClearAllIntruderAlerts = { viewModel.clearAllIntruderAlerts() },
                                contentPadding = innerPadding
                            )
                        }

                        AppScreen.FAMILY -> {
                            val members by viewModel.members.collectAsStateWithLifecycle()
                            val documents by viewModel.documents.collectAsStateWithLifecycle()
                            val settings by viewModel.settings.collectAsStateWithLifecycle()
                            FamilyScreen(
                                members = members,
                                documents = documents,
                                repository = viewModel.repository,
                                useBsForBirthdays = settings.useBsForBirthdays,
                                onSaveMember = { viewModel.saveMember(it) },
                                onDeleteMember = { viewModel.deleteMember(it) },
                                onOpenMemberDocuments = { memberId ->
                                    viewModel.setMemberFilter(memberId)
                                    viewModel.setCategoryFilter(null)
                                    viewModel.setDocFilter(DocFilterMode.ALL)
                                    currentScreen = AppScreen.DOCUMENTS
                                },
                                contentPadding = innerPadding
                            )
                        }

                        AppScreen.DOCUMENTS -> {
                            val filteredDocuments by viewModel.filteredDocuments.collectAsStateWithLifecycle()
                            val members by viewModel.members.collectAsStateWithLifecycle()
                            val categories by viewModel.categories.collectAsStateWithLifecycle()
                            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                            val docFilter by viewModel.docFilter.collectAsStateWithLifecycle()
                            val memberFilterId by viewModel.selectedMemberFilterId.collectAsStateWithLifecycle()
                            val categoryFilterId by viewModel.selectedCategoryFilterId.collectAsStateWithLifecycle()
                            DocumentsScreen(
                                documents = filteredDocuments,
                                members = members,
                                categories = categories,
                                searchQuery = searchQuery,
                                activeFilter = docFilter,
                                selectedMemberFilterId = memberFilterId,
                                selectedCategoryFilterId = categoryFilterId,
                                onSearchChange = { viewModel.updateSearchQuery(it) },
                                onFilterChange = { viewModel.setDocFilter(it) },
                                onMemberFilterChange = { viewModel.setMemberFilter(it) },
                                onCategoryFilterChange = { viewModel.setCategoryFilter(it) },
                                onBackFromCategory = {
                                    viewModel.setCategoryFilter(null)
                                    viewModel.updateSearchQuery("")
                                    currentScreen = AppScreen.HOME
                                },
                                onAddCategory = { en, ne -> viewModel.addCustomCategory(en, ne) },
                                onOpenDocument = { id ->
                                    viewingDocumentId = id
                                    previousScreenBeforeCardView = AppScreen.DOCUMENTS
                                    currentScreen = AppScreen.DOC_CARD_VIEW
                                },
                                onShareDocument = { shareTarget = it },
                                onAddDocument = {
                                    editingDocumentId = null
                                    preselectedCategoryId = categoryFilterId
                                    pendingScanPath = null
                                    pendingScanOcr = null
                                    pendingScanPdf = null
                                    viewModel.clearEditorDraft()
                                    currentScreen = AppScreen.DOC_EDITOR
                                },
                                onOpenScanner = {
                                    editingDocumentId = null
                                    preselectedCategoryId = categoryFilterId
                                    pendingScanPath = null
                                    pendingScanOcr = null
                                    pendingScanPdf = null
                                    viewModel.clearEditorDraft()
                                    pendingScanSide = "FRONT"
                                    previousScreenBeforeScanner = AppScreen.DOC_EDITOR
                                    currentScreen = AppScreen.SCANNER
                                },
                                onShowToast = { viewModel.showToast(it) },
                                contentPadding = innerPadding
                            )
                        }

                        AppScreen.SETTINGS -> {
                            val settings by viewModel.settings.collectAsStateWithLifecycle()
                            val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
                            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
                            val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
                            val intruderAlerts by viewModel.intruderAlerts.collectAsStateWithLifecycle()
                            val isGuestDemoMode by viewModel.isGuestDemoMode.collectAsStateWithLifecycle()
                            SettingsScreen(
                                settings = settings,
                                storageBytes = storageBytes,
                                updateState = updateState,
                                downloadState = downloadState,
                                isGuestDemoMode = isGuestDemoMode,
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onUpdateProfile = { name, contact -> viewModel.updateAccountProfile(name, contact) },
                                onChangePin = { cur, newPin, cb -> viewModel.changePin(cur, newPin, cb) },
                                onUpdateRecoveryQuestion = { curPin, qIdx, ans, cb ->
                                    viewModel.updateRecoveryQuestion(curPin, qIdx, ans, cb)
                                },
                                onBiometricToggle = { viewModel.setBiometricEnabled(it) },
                                onAutoLockChange = { viewModel.setAutoLockSeconds(it) },
                                onLockNow = { viewModel.lockVault() },
                                onExpiryNotifToggle = { viewModel.setExpiryNotificationsEnabled(it) },
                                onBirthdayNotifToggle = { viewModel.setBirthdayNotificationsEnabled(it) },
                                onUseBsBirthdaysToggle = { viewModel.setUseBsForBirthdays(it) },
                                onCheckAlertsNow = {
                                    viewModel.triggerRemindersNow { count ->
                                        viewModel.showToast(
                                            if (s.isNepali) "सूचना जाँच पूरा भयो ($count)"
                                            else "Reminder check complete ($count sent)"
                                        )
                                    }
                                },
                                onAutoBackupToggle = { viewModel.setAutoBackupEnabled(it) },
                                onCreateBackup = { pw, cb -> viewModel.createBackup(pw, cb) },
                                onCreateBackupToUri = { uri, pw, cb -> viewModel.createBackupToUri(uri, pw, cb) },
                                onSaveBackupGmail = { email -> viewModel.setBackupGmailAddress(email) },
                                onVerifyBackup = { uri, pw, cb -> viewModel.verifyBackup(uri, pw, cb) },
                                onRestoreBackup = { uri, pw, cb -> viewModel.restoreBackup(uri, pw, cb) },
                                onCheckUpdates = { viewModel.checkForUpdates(it) },
                                onDownloadUpdate = { url, tag -> viewModel.startUpdateDownload(url, tag) },
                                onOpenDownloadedUpdate = { id, name -> viewModel.openDownloadedUpdate(id, name) },
                                intruderAlerts = intruderAlerts,
                                onIntruderSelfieToggle = { viewModel.setIntruderSelfieEnabled(it) },
                                onDeleteIntruderAlert = { viewModel.deleteIntruderAlert(it) },
                                onClearAllIntruderAlerts = { viewModel.clearAllIntruderAlerts() },
                                onRefreshMetrics = { viewModel.refreshSettingsMetrics() },
                                onShowToast = { viewModel.showToast(it) },
                                contentPadding = innerPadding
                            )
                        }

                        AppScreen.DOC_CARD_VIEW -> {
                            val enrichedDocuments by viewModel.enrichedDocuments.collectAsStateWithLifecycle()
                            val liveItem = viewingDocumentId?.let { id ->
                                enrichedDocuments.find { it.document.id == id }
                            }
                            if (liveItem != null) {
                                lastViewedCardItem = liveItem
                            }
                            val targetItem = liveItem ?: lastViewedCardItem?.takeIf { it.document.id == viewingDocumentId }
                            if (targetItem != null) {
                                DocumentCardViewScreen(
                                    item = targetItem,
                                    repository = viewModel.repository,
                                    onEdit = { id ->
                                        editingDocumentId = id
                                        preselectedCategoryId = null
                                        pendingScanPath = null
                                        pendingScanOcr = null
                                        pendingScanPdf = null
                                        viewModel.clearEditorDraft()
                                        currentScreen = AppScreen.DOC_EDITOR
                                    },
                                    onBack = { navigateBackFromCardView() },
                                    onShowToast = { viewModel.showToast(it) },
                                    contentPadding = innerPadding
                                )
                            } else if (enrichedDocuments.isNotEmpty() || viewingDocumentId == null) {
                                LaunchedEffect(viewingDocumentId, enrichedDocuments.size) {
                                    navigateBackFromCardView()
                                }
                            }
                        }

                        AppScreen.DOC_EDITOR -> {
                            val documents by viewModel.documents.collectAsStateWithLifecycle()
                            val members by viewModel.members.collectAsStateWithLifecycle()
                            val categories by viewModel.categories.collectAsStateWithLifecycle()
                            val editorDraft by viewModel.editorDraft.collectAsStateWithLifecycle()
                            val categoryFilterId by viewModel.selectedCategoryFilterId.collectAsStateWithLifecycle()

                            val editingDoc = editingDocumentId?.let { id -> documents.find { it.id == id } }
                            val targetCatId = editorDraft?.categoryId ?: editingDoc?.categoryId ?: preselectedCategoryId
                            val targetCatKey = categories.find { it.id == targetCatId }?.key
                            val bankCatId = categories.find { !it.isCustom && it.key == "bank" }?.id ?: targetCatId ?: 1L

                            if (targetCatKey == "bank" && editorDraft == null) {
                                BankAccountEditorScreen(
                                    existingDocument = editingDoc,
                                    bankCategoryId = bankCatId,
                                    members = members,
                                    repository = viewModel.repository,
                                    onSave = { doc ->
                                        val wasEditing = editingDocumentId != null
                                        viewModel.saveDocument(doc) { savedId ->
                                            viewingDocumentId = savedId
                                            editingDocumentId = null
                                            preselectedCategoryId = null
                                            viewModel.setDocFilter(DocFilterMode.ALL)
                                            viewModel.setMemberFilter(null)
                                            viewModel.updateSearchQuery("")
                                            if (categoryFilterId != null && categoryFilterId != doc.categoryId) {
                                                viewModel.setCategoryFilter(doc.categoryId)
                                            }
                                            currentScreen = if (wasEditing) AppScreen.DOC_CARD_VIEW else AppScreen.DOCUMENTS
                                        }
                                    },
                                    onDelete = { doc ->
                                        viewModel.deleteDocument(doc)
                                        viewingDocumentId = null
                                        lastViewedCardItem = null
                                        editingDocumentId = null
                                        preselectedCategoryId = null
                                        currentScreen = AppScreen.DOCUMENTS
                                    },
                                    onBack = { navigateBackFromEditor() },
                                    onShowToast = { viewModel.showToast(it) },
                                    contentPadding = innerPadding
                                )
                            } else {
                                DocumentEditorScreen(
                                    existingDocument = editingDoc,
                                    draft = editorDraft,
                                    initialCategoryId = preselectedCategoryId,
                                    members = members,
                                    categories = categories,
                                    repository = viewModel.repository,
                                    pendingFrontOrBackPath = pendingScanPath,
                                    pendingSide = pendingScanSide,
                                    pendingOcrText = pendingScanOcr,
                                    pendingPdfPath = pendingScanPdf,
                                    onDraftChanged = { viewModel.setEditorDraft(it) },
                                    onConsumePendingScan = {
                                        pendingScanPath = null
                                        pendingScanOcr = null
                                        pendingScanPdf = null
                                    },
                                    onOpenScannerForSide = { side, currentDraft ->
                                        viewModel.setEditorDraft(currentDraft)
                                        pendingScanSide = side
                                        previousScreenBeforeScanner = AppScreen.DOC_EDITOR
                                        currentScreen = AppScreen.SCANNER
                                    },
                                    onSave = { doc ->
                                        val wasEditing = editingDocumentId != null
                                        viewModel.saveDocument(doc) { savedId ->
                                            viewingDocumentId = savedId
                                            editingDocumentId = null
                                            preselectedCategoryId = null
                                            pendingScanPath = null
                                            pendingScanOcr = null
                                            pendingScanPdf = null
                                            viewModel.setDocFilter(DocFilterMode.ALL)
                                            viewModel.setMemberFilter(null)
                                            viewModel.updateSearchQuery("")
                                            if (categoryFilterId != null && categoryFilterId != doc.categoryId) {
                                                viewModel.setCategoryFilter(doc.categoryId)
                                            }
                                            currentScreen = if (wasEditing) AppScreen.DOC_CARD_VIEW else AppScreen.DOCUMENTS
                                        }
                                    },
                                    onDelete = { doc ->
                                        viewModel.deleteDocument(doc)
                                        viewingDocumentId = null
                                        lastViewedCardItem = null
                                        editingDocumentId = null
                                        preselectedCategoryId = null
                                        currentScreen = AppScreen.DOCUMENTS
                                    },
                                    onBack = { navigateBackFromEditor() },
                                    onShowToast = { viewModel.showToast(it) },
                                    contentPadding = innerPadding
                                )
                            }
                        }

                        AppScreen.SCANNER -> {
                            val documents by viewModel.documents.collectAsStateWithLifecycle()
                            val categories by viewModel.categories.collectAsStateWithLifecycle()
                            val editorDraft by viewModel.editorDraft.collectAsStateWithLifecycle()
                            val scanCatId = editorDraft?.categoryId ?: editingDocumentId?.let { id -> documents.find { it.id == id }?.categoryId } ?: preselectedCategoryId
                            val scanCatKey = categories.find { it.id == scanCatId }?.key.orEmpty()
                            ScannerScreen(
                                scanSide = pendingScanSide,
                                categoryKey = scanCatKey,
                                repository = viewModel.repository,
                                onResultSaved = { imgPath, side, ocr, pdf ->
                                    pendingScanPath = imgPath
                                    pendingScanSide = side
                                    pendingScanOcr = ocr
                                    pendingScanPdf = pdf
                                    currentScreen = previousScreenBeforeScanner
                                },
                                onBack = { navigateBackFromScanner() },
                                contentPadding = innerPadding
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    // Keep shellContent mounted inside a single stable Box so entering/exiting DOC_CARD_VIEW
    // or SCANNER never disposes and recreates Scaffold, AnimatedContent, or BackHandler.
    Box(modifier = Modifier.fillMaxSize()) {
        if (needsBackdrop) {
            LiquidGlassBackdrop(modifier = Modifier.fillMaxSize()) {}
        }
        shellContent()
    }

    shareTarget?.let { target ->
        val targetHasExpiry = com.example.data.DocumentSideConfig.hasExpiryDate(target.categoryKey)
        ShareDocumentDialog(
            docName = target.document.name,
            docNumber = target.document.documentNumber,
            holderName = target.memberName ?: s.noHolderAssigned,
            frontPath = target.document.frontImagePath,
            backPath = target.document.backImagePath,
            pdfPath = target.document.pdfPath,
            ocrText = target.document.ocrText,
            repository = viewModel.repository,
            categoryKey = target.categoryKey,
            issueDateAdIso = target.document.issueDateAdIso,
            issueDateBsIso = target.document.issueDateBsIso,
            expiryDateAdIso = if (targetHasExpiry) target.document.expiryDateAdIso else null,
            expiryDateBsIso = if (targetHasExpiry) target.document.expiryDateBsIso else null,
            issuingAuthority = target.document.issuingAuthority,
            notes = target.document.notes,
            memberDobAdIso = target.memberDobAdIso,
            memberDobBsIso = target.memberDobBsIso,
            memberAddress = target.memberAddress.takeIf { it.isNotBlank() },
            onDismiss = { shareTarget = null }
        )
    }
}

@Composable
private fun LiquidGlassBottomBar(
    tabs: List<NavTab>,
    currentScreen: AppScreen,
    onSelectTab: (AppScreen) -> Unit
) {
    val barBorder = remember {
        Brush.linearGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.96f),
                GlassBorderSubtle.copy(alpha = 0.65f),
                PureWhite.copy(alpha = 0.72f)
            )
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            shadowElevation = 6.dp,
            border = BorderStroke(1.2.dp, barBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSheen(tint = PureWhite, cornerRadiusDp = 28.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentScreen == tab.screen
                    val interactionSource = remember { MutableInteractionSource() }
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) CrimsonSoft.copy(alpha = 0.92f) else Color.Transparent,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 650f
                        ),
                        label = "navPillBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) CrimsonPrimary else InkSecondary,
                        animationSpec = spring(stiffness = 650f),
                        label = "navContentColor"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidPressScale(interactionSource, pressedScale = 0.93f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillBg)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectTab(tab.screen) }
                            )
                            .padding(vertical = 7.dp, horizontal = 4.dp)
                            .testTag("nav_tab_${tab.screen.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.iconFilled else tab.iconOutlined,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
