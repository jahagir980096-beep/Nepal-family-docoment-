package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.NepaliVaultApp
import com.example.data.demo.GuestDemoData
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.ImportantDateEntity
import com.example.data.local.VaultSettingsState
import com.example.notifications.ReminderWorker
import androidx.lifecycle.LifecycleOwner
import com.example.security.BackupResult
import com.example.security.DiscoveredBackup
import com.example.security.IntruderAlertManager
import com.example.security.IntruderAlertRecord
import com.example.security.IntruderCameraHelper
import com.example.security.RestoreResult
import com.example.util.ApkDownloadState
import com.example.util.AppUpdateDownloader
import com.example.util.GitHubReleaseInfo
import com.example.util.GitHubUpdateChecker
import com.example.util.NepaliCalendar
import com.example.util.OpenUpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DocumentStatus { VALID, EXPIRING_SOON, EXPIRED, NO_EXPIRY }
enum class DocFilterMode { ALL, VALID, EXPIRING_SOON, EXPIRED, NO_EXPIRY }

data class DocumentWithStatus(
    val document: DocumentEntity,
    val memberName: String?,
    val categoryKey: String,
    val categoryNameEn: String,
    val categoryNameNe: String,
    val status: DocumentStatus,
    val daysToExpiry: Long?,
    val memberDobAdIso: String? = null,
    val memberDobBsIso: String? = null,
    val memberAddress: String = "",
    val memberGender: String = ""
)

data class UpcomingBirthday(
    val member: FamilyMemberEntity,
    val nextBirthdayAdIso: String,
    val daysUntil: Long,
    val currentAge: Int?
)

data class DashboardSummary(
    val totalMembers: Int = 0,
    val totalDocuments: Int = 0,
    val validCount: Int = 0,
    val expiringCount: Int = 0,
    val expiredCount: Int = 0,
    val upcomingBirthdays: List<UpcomingBirthday> = emptyList(),
    val todayBirthdays: List<UpcomingBirthday> = emptyList(),
    val alertDocs: List<DocumentWithStatus> = emptyList()
)

sealed interface UpdateCheckUiState {
    data object Idle : UpdateCheckUiState
    data object Checking : UpdateCheckUiState
    data class Success(val info: GitHubReleaseInfo) : UpdateCheckUiState
    data class Error(val message: String) : UpdateCheckUiState
}

data class DocumentEditorDraft(
    val editingDocId: Long? = null,
    val name: String = "",
    val docNumber: String = "",
    val memberId: Long? = null,
    val categoryId: Long? = null,
    val issueAd: String? = null,
    val issueBs: String? = null,
    val expiryAd: String? = null,
    val expiryBs: String? = null,
    val authority: String = "",
    val frontPath: String? = null,
    val backPath: String? = null,
    val pdfPath: String? = null,
    val ocrText: String = "",
    val notes: String = ""
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NepaliVaultApp
    val repository = app.repository
    val preferences = app.preferences
    val backupManager = app.backupManager

    val settings: StateFlow<VaultSettingsState> = preferences.settingsFlow
        .catch { emit(VaultSettingsState()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettingsState())

    // Guest Demo Mode (strictly in-memory — never written to Room SQLite)
    private val _isGuestDemoMode = MutableStateFlow(false)
    val isGuestDemoMode: StateFlow<Boolean> = _isGuestDemoMode.asStateFlow()

    private val _isEnteringGuest = MutableStateFlow(false)
    val isEnteringGuest: StateFlow<Boolean> = _isEnteringGuest.asStateFlow()

    private val _demoMembers = MutableStateFlow<List<FamilyMemberEntity>>(emptyList())
    private val _demoDocuments = MutableStateFlow<List<DocumentEntity>>(emptyList())
    private var nextDemoId = -500L

    val categories: StateFlow<List<DocumentCategoryEntity>> = repository.categoriesFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val members: StateFlow<List<FamilyMemberEntity>> = combine(
        repository.membersFlow.catch { emit(emptyList()) },
        _isGuestDemoMode,
        _demoMembers
    ) { real, isDemo, demo -> if (isDemo) demo else real }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val documents: StateFlow<List<DocumentEntity>> = combine(
        repository.documentsFlow.catch { emit(emptyList()) },
        _isGuestDemoMode,
        _demoDocuments
    ) { real, isDemo, demo -> if (isDemo) demo else real }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val importantDates: StateFlow<List<ImportantDateEntity>> = repository.importantDatesFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    // Lock / Session state
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _hasRecovery = MutableStateFlow(false)
    val hasRecovery: StateFlow<Boolean> = _hasRecovery.asStateFlow()

    private var backgroundTimestampMs: Long = 0L

    // Search & filter state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _docFilter = MutableStateFlow(DocFilterMode.ALL)
    val docFilter: StateFlow<DocFilterMode> = _docFilter.asStateFlow()

    private val _selectedMemberFilterId = MutableStateFlow<Long?>(null)
    val selectedMemberFilterId: StateFlow<Long?> = _selectedMemberFilterId.asStateFlow()

    private val _selectedCategoryFilterId = MutableStateFlow<Long?>(null)
    val selectedCategoryFilterId: StateFlow<Long?> = _selectedCategoryFilterId.asStateFlow()

    // Status message (toast/snackbar)
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Storage size
    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    // Update check & direct download state
    private val _updateState = MutableStateFlow<UpdateCheckUiState>(UpdateCheckUiState.Idle)
    val updateState: StateFlow<UpdateCheckUiState> = _updateState.asStateFlow()

    private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()
    private var downloadJob: Job? = null

    // Auto-discovered local .nvault backups for the Login / Setup screen
    private val _discoveredBackups = MutableStateFlow<List<DiscoveredBackup>>(emptyList())
    val discoveredBackups: StateFlow<List<DiscoveredBackup>> = _discoveredBackups.asStateFlow()
    private var lastBackupScanMs: Long = 0L

    // Intruder wrong-PIN alerts (auto-purged strictly after 12 hours)
    private val _intruderAlerts = MutableStateFlow<List<IntruderAlertRecord>>(emptyList())
    val intruderAlerts: StateFlow<List<IntruderAlertRecord>> = _intruderAlerts.asStateFlow()

    // Calendar mode (BS / AD)
    private val _calendarUseBs = MutableStateFlow(true)
    val calendarUseBs: StateFlow<Boolean> = _calendarUseBs.asStateFlow()

    // Persistent editor draft survives Scanner round-trips so scanning Side 2 never wipes Side 1 or form fields!
    private val _editorDraft = MutableStateFlow<DocumentEditorDraft?>(null)
    val editorDraft: StateFlow<DocumentEditorDraft?> = _editorDraft.asStateFlow()

    var pendingScannedImagePath: String? = null
    var pendingScannedSide: String = "FRONT" // "FRONT" or "BACK"
    var pendingScannedOcrText: String? = null
    var pendingScannedPdfPath: String? = null

    fun setEditorDraft(draft: DocumentEditorDraft?) {
        _editorDraft.value = draft
    }

    fun clearEditorDraft() {
        _editorDraft.value = null
    }

    init {
        viewModelScope.launch {
            runCatching { repository.ensureCategoriesSeeded() }
            runCatching { _hasRecovery.value = preferences.hasRecoveryConfigured() }
            refreshIntruderAlerts()
            refreshStorageUsage()
            refreshDiscoveredBackups()
        }
    }

    fun refreshIntruderAlerts() {
        viewModelScope.launch {
            runCatching { _intruderAlerts.value = IntruderAlertManager.getActiveAlerts(app) }
        }
    }

    fun refreshDiscoveredBackups(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastBackupScanMs < 3_000L) return
        lastBackupScanMs = now
        viewModelScope.launch {
            runCatching { _discoveredBackups.value = backupManager.discoverLocalBackups() }
        }
    }

    val enrichedDocuments: StateFlow<List<DocumentWithStatus>> = combine(
        documents,
        members,
        categories
    ) { docs, mems, cats ->
        val memberMap = mems.associateBy { it.id }
        val catMap = cats.associateBy { it.id }
        docs.map { doc ->
            val cat = catMap[doc.categoryId]
            val days = NepaliCalendar.daysFromToday(doc.expiryDateAdIso)
            val status = when {
                doc.expiryDateAdIso.isNullOrBlank() -> DocumentStatus.NO_EXPIRY
                days == null -> DocumentStatus.NO_EXPIRY
                days < 0 -> DocumentStatus.EXPIRED
                days <= 30 -> DocumentStatus.EXPIRING_SOON
                else -> DocumentStatus.VALID
            }
            val member = doc.memberId?.let { memberMap[it] }
            DocumentWithStatus(
                document = doc,
                memberName = member?.fullName,
                categoryKey = cat?.key ?: "other",
                categoryNameEn = cat?.nameEn ?: "Other Documents",
                categoryNameNe = cat?.nameNe ?: "अन्य कागजात",
                status = status,
                daysToExpiry = days,
                memberDobAdIso = member?.dobAdIso,
                memberDobBsIso = member?.dobBsIso,
                memberAddress = member?.address.orEmpty(),
                memberGender = member?.gender.orEmpty()
            )
        }
    }.flowOn(Dispatchers.Default)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val filteredDocuments: StateFlow<List<DocumentWithStatus>> = combine(
        enrichedDocuments,
        searchQuery,
        docFilter,
        selectedMemberFilterId,
        selectedCategoryFilterId
    ) { docs, query, filter, memberFilter, categoryFilter ->
        val q = query.trim().lowercase()
        docs.filter { item ->
            val matchesFilter = when (filter) {
                DocFilterMode.ALL -> true
                DocFilterMode.VALID -> item.status == DocumentStatus.VALID || item.status == DocumentStatus.NO_EXPIRY
                DocFilterMode.EXPIRING_SOON -> item.status == DocumentStatus.EXPIRING_SOON
                DocFilterMode.EXPIRED -> item.status == DocumentStatus.EXPIRED
                DocFilterMode.NO_EXPIRY -> item.status == DocumentStatus.NO_EXPIRY
            }
            val matchesMember = memberFilter == null || item.document.memberId == memberFilter
            val matchesCategory = categoryFilter == null || item.document.categoryId == categoryFilter
            val matchesQuery = q.isEmpty() ||
                item.document.name.lowercase().contains(q) ||
                item.document.documentNumber.lowercase().contains(q) ||
                (item.memberName?.lowercase()?.contains(q) == true) ||
                item.categoryNameEn.lowercase().contains(q) ||
                item.categoryNameNe.lowercase().contains(q) ||
                item.document.ocrText.lowercase().contains(q) ||
                item.document.issuingAuthority.lowercase().contains(q) ||
                item.document.notes.lowercase().contains(q)
            matchesFilter && matchesMember && matchesCategory && matchesQuery
        }
    }.flowOn(Dispatchers.Default)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        members,
        enrichedDocuments,
        settings
    ) { mems, docs, st ->
        val birthdays = mems.mapNotNull { member ->
            val next = NepaliCalendar.nextBirthdayInfo(
                dobAdIso = member.dobAdIso,
                dobBsIso = member.dobBsIso,
                useBs = st.useBsForBirthdays || member.dobInputMode == "BS"
            ) ?: return@mapNotNull null
            UpcomingBirthday(
                member = member,
                nextBirthdayAdIso = next.first,
                daysUntil = next.second,
                currentAge = NepaliCalendar.calculateAge(member.dobAdIso)
            )
        }.sortedBy { it.daysUntil }

        val valid = docs.count { it.status == DocumentStatus.VALID || it.status == DocumentStatus.NO_EXPIRY }
        val expiring = docs.count { it.status == DocumentStatus.EXPIRING_SOON }
        val expired = docs.count { it.status == DocumentStatus.EXPIRED }
        val alertDocs = docs
            .filter { it.status == DocumentStatus.EXPIRED || it.status == DocumentStatus.EXPIRING_SOON }
            .sortedBy { it.daysToExpiry ?: Long.MAX_VALUE }

        DashboardSummary(
            totalMembers = mems.size,
            totalDocuments = docs.size,
            validCount = valid,
            expiringCount = expiring,
            expiredCount = expired,
            upcomingBirthdays = birthdays.filter { it.daysUntil in 1..60 },
            todayBirthdays = birthdays.filter { it.daysUntil == 0L },
            alertDocs = alertDocs
        )
    }.flowOn(Dispatchers.Default)
        .catch { emit(DashboardSummary()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), DashboardSummary())

    // Toast helpers
    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // Filters
    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun setDocFilter(mode: DocFilterMode) { _docFilter.value = mode }
    fun setMemberFilter(memberId: Long?) { _selectedMemberFilterId.value = memberId }
    fun setCategoryFilter(categoryId: Long?) { _selectedCategoryFilterId.value = categoryId }
    fun setCalendarUseBs(useBs: Boolean) { _calendarUseBs.value = useBs }

    // Language
    fun setLanguage(code: String) {
        viewModelScope.launch { runCatching { preferences.setLanguage(code) } }
    }

    // Auth / Lock
    fun createAccountAndPin(
        ownerName: String,
        ownerContact: String,
        pin: String,
        recoveryQIndex: Int,
        recoveryAnswer: String,
        biometricEnabled: Boolean? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                preferences.saveAccountAndPin(
                    ownerName = ownerName,
                    ownerContact = ownerContact,
                    pin = pin,
                    recoveryQuestionIndex = recoveryQIndex,
                    recoveryAnswer = recoveryAnswer,
                    biometricEnabled = biometricEnabled
                )
            }.onSuccess {
                _isGuestDemoMode.value = false
                _demoMembers.value = emptyList()
                _demoDocuments.value = emptyList()
                _hasRecovery.value = true
                _isUnlocked.value = true
                onDone()
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to create account")
            }
        }
    }

    fun updateAccountProfile(ownerName: String, ownerContact: String) {
        viewModelScope.launch {
            runCatching { preferences.updateAccountProfile(ownerName, ownerContact) }
        }
    }

    fun setupPin(pin: String, recoveryQIndex: Int, recoveryAnswer: String, onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching {
                preferences.savePin(pin, recoveryQIndex, recoveryAnswer)
            }.onSuccess {
                _hasRecovery.value = true
                _isUnlocked.value = true
                onDone()
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to save PIN")
            }
        }
    }

    fun unlockWithPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { preferences.verifyPin(pin) }.getOrDefault(false)
            if (ok) {
                _isUnlocked.value = true
                refreshIntruderAlerts()
            }
            onResult(ok)
        }
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
        refreshIntruderAlerts()
    }

    fun enterGuestMode() {
        // Guest entry is permitted strictly before a PIN/account is set up
        if (settings.value.isPinConfigured || _isEnteringGuest.value || _isGuestDemoMode.value) return
        _isEnteringGuest.value = true
        viewModelScope.launch {
            try {
                val (demoMembers, demoDocuments) = withContext(Dispatchers.Default) {
                    repository.ensureCategoriesSeeded()
                    val cats = repository.getAllCategoriesOnce()
                    val members = GuestDemoData.sampleMembers()
                    val docs = GuestDemoData.sampleDocuments(cats)
                    members to docs
                }
                _searchQuery.value = ""
                _docFilter.value = DocFilterMode.ALL
                _selectedMemberFilterId.value = null
                _selectedCategoryFilterId.value = null
                _demoMembers.value = demoMembers
                _demoDocuments.value = demoDocuments
                _isGuestDemoMode.value = true
                _isUnlocked.value = true
            } catch (t: Throwable) {
                val isNepali = settings.value.languageCode == "ne"
                showToast(
                    if (isNepali) "गेस्ट मोड खोल्न समस्या आयो: ${t.localizedMessage ?: "पुनः प्रयास गर्नुहोस्"}"
                    else "Unable to open Guest mode: ${t.localizedMessage ?: "Please try again"}"
                )
            } finally {
                _isEnteringGuest.value = false
            }
        }
    }

    fun lockVault() {
        _isGuestDemoMode.value = false
        _demoMembers.value = emptyList()
        _demoDocuments.value = emptyList()
        _selectedCategoryFilterId.value = null
        _selectedMemberFilterId.value = null
        backgroundTimestampMs = 0L
        _isUnlocked.value = false
    }

    fun verifyRecoveryAndResetPin(answer: String, newPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val matched = preferences.verifyRecoveryAnswer(answer)
                if (matched) {
                    preferences.savePin(newPin)
                    _isUnlocked.value = true
                }
                matched
            }.getOrDefault(false)
            onResult(ok)
        }
    }

    fun changePin(currentPin: String, newPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val matched = preferences.verifyPin(currentPin)
                if (matched) preferences.savePin(newPin)
                matched
            }.getOrDefault(false)
            onResult(ok)
        }
    }

    fun updateRecoveryQuestion(
        currentPin: String,
        questionIndex: Int,
        answer: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val ok = runCatching {
                val matched = preferences.verifyPin(currentPin)
                if (matched) {
                    preferences.updateRecoveryQuestion(questionIndex, answer)
                    _hasRecovery.value = preferences.hasRecoveryConfigured()
                }
                matched
            }.getOrDefault(false)
            onResult(ok)
        }
    }

    fun onAppPaused() {
        backgroundTimestampMs = System.currentTimeMillis()
    }

    fun onAppResumed() {
        refreshIntruderAlerts()
        val pausedAt = backgroundTimestampMs
        backgroundTimestampMs = 0L
        val currentSettings = settings.value
        if (shouldAutoLock(currentSettings.isPinConfigured, _isUnlocked.value, pausedAt, System.currentTimeMillis(), currentSettings.autoLockSeconds)) {
            _isUnlocked.value = false
        }
    }

    fun setIntruderSelfieEnabled(enabled: Boolean) {
        viewModelScope.launch { runCatching { preferences.setIntruderSelfieEnabled(enabled) } }
    }

    fun onWrongPinThresholdReached(
        attemptedPin: String,
        attemptNumber: Int,
        lifecycleOwner: LifecycleOwner
    ) {
        app.applicationScope.launch {
            runCatching {
                val capturedFile = if (
                    settings.value.intruderSelfieEnabled &&
                    IntruderCameraHelper.hasCameraPermission(app)
                ) {
                    val dest = IntruderAlertManager.newSelfieFile(app)
                    IntruderCameraHelper.captureFrontSelfieHeadless(app, lifecycleOwner, dest)
                } else {
                    null
                }
                IntruderAlertManager.recordAttempt(
                    context = app,
                    attemptedPin = attemptedPin,
                    attemptNumber = attemptNumber,
                    photoPath = capturedFile?.absolutePath
                )
                _intruderAlerts.value = IntruderAlertManager.getActiveAlerts(app)
                refreshStorageUsage()
            }
        }
    }

    fun deleteIntruderAlert(alertId: String) {
        viewModelScope.launch {
            runCatching {
                _intruderAlerts.value = IntruderAlertManager.deleteAlert(app, alertId)
                refreshStorageUsage()
            }
        }
    }

    fun clearAllIntruderAlerts() {
        viewModelScope.launch {
            runCatching {
                IntruderAlertManager.clearAllAlerts(app)
                _intruderAlerts.value = emptyList()
                refreshStorageUsage()
            }
        }
    }

    // Settings mutations
    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { runCatching { preferences.setBiometricEnabled(enabled) } }
    }

    fun setAutoLockSeconds(seconds: Int) {
        viewModelScope.launch { runCatching { preferences.setAutoLockSeconds(seconds) } }
    }

    fun setExpiryNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { runCatching { preferences.setExpiryNotificationsEnabled(enabled) } }
    }

    fun setBirthdayNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { runCatching { preferences.setBirthdayNotificationsEnabled(enabled) } }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                preferences.setAutoBackupEnabled(enabled)
                if (enabled && !_isGuestDemoMode.value && settings.value.isPinConfigured) {
                    backupManager.runAutoLocalBackup()
                    refreshStorageUsage()
                }
            }
        }
    }

    fun setUseBsForBirthdays(useBs: Boolean) {
        viewModelScope.launch { runCatching { preferences.setUseBsForBirthdays(useBs) } }
    }

    fun setGithubRepoSlug(slug: String) {
        viewModelScope.launch { runCatching { preferences.setGithubRepoSlug(slug) } }
    }

    fun triggerRemindersNow(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val count = runCatching { ReminderWorker.runChecks(app, forceAllowToday = true) }.getOrDefault(0)
            onResult(count)
        }
    }

    // CRUD (kept strictly in memory while in Guest Demo Mode)
    fun saveMember(member: FamilyMemberEntity, onSaved: (Long) -> Unit = {}) {
        if (_isGuestDemoMode.value) {
            val id = if (member.id == 0L) nextDemoId-- else member.id
            val updated = member.copy(id = id)
            _demoMembers.value = _demoMembers.value.filterNot { it.id == id } + updated
            onSaved(id)
            return
        }
        viewModelScope.launch {
            runCatching {
                val id = repository.saveMember(member)
                maybeAutoBackup()
                refreshStorageUsage()
                onSaved(id)
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to save member")
            }
        }
    }

    fun deleteMember(member: FamilyMemberEntity) {
        if (_isGuestDemoMode.value) {
            _demoMembers.value = _demoMembers.value.filterNot { it.id == member.id }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.deleteMember(member)
                maybeAutoBackup()
                refreshStorageUsage()
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to delete member")
            }
        }
    }

    fun addCustomCategory(nameEn: String, nameNe: String, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                val id = repository.addCustomCategory(nameEn, nameNe)
                onSaved(id)
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to add category")
            }
        }
    }

    fun saveDocument(doc: DocumentEntity, onSaved: (Long) -> Unit = {}) {
        if (_isGuestDemoMode.value) {
            val id = if (doc.id == 0L) nextDemoId-- else doc.id
            val now = System.currentTimeMillis()
            val updated = doc.copy(id = id, updatedAt = now)
            _demoDocuments.value = listOf(updated) + _demoDocuments.value.filterNot { it.id == id }
            _editorDraft.value = null
            onSaved(id)
            return
        }
        viewModelScope.launch {
            runCatching {
                val safeDoc = if (doc.id < 0L) doc.copy(id = 0L) else doc
                val id = repository.saveDocument(safeDoc)
                _editorDraft.value = null
                maybeAutoBackup()
                refreshStorageUsage()
                onSaved(id)
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to save document")
            }
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        if (_isGuestDemoMode.value) {
            _demoDocuments.value = _demoDocuments.value.filterNot { it.id == doc.id }
            _editorDraft.value = null
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.deleteDocument(doc)
                _editorDraft.value = null
                maybeAutoBackup()
                refreshStorageUsage()
            }.onFailure { t ->
                showToast(t.localizedMessage ?: "Unable to delete document")
            }
        }
    }

    fun addImportantDate(date: ImportantDateEntity) {
        viewModelScope.launch {
            runCatching {
                repository.addImportantDate(date)
                maybeAutoBackup()
            }
        }
    }

    fun deleteImportantDate(date: ImportantDateEntity) {
        viewModelScope.launch {
            runCatching {
                repository.deleteImportantDate(date)
                maybeAutoBackup()
            }
        }
    }

    private suspend fun maybeAutoBackup() {
        if (settings.value.autoBackupEnabled) {
            runCatching { backupManager.runAutoLocalBackup() }
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            runCatching { _storageBytes.value = repository.calculateStorageUsedBytes() }
        }
    }

    // Encrypted Backup & Restore
    fun createBackup(password: String, onResult: (Result<BackupResult>) -> Unit) {
        if (_isGuestDemoMode.value) {
            val isNepali = settings.value.languageCode == "ne"
            onResult(
                Result.failure(
                    IllegalStateException(
                        if (isNepali) "गेस्ट मोडमा ब्याकअप हुँदैन। पहिले खाता र पिन बनाउनुहोस्।"
                        else "Guest demo mode cannot create vault backups. Create an account & PIN first."
                    )
                )
            )
            return
        }
        viewModelScope.launch {
            val res = runCatching { backupManager.saveBackupToDownloads(password) }
            if (res.isSuccess) {
                refreshDiscoveredBackups(force = true)
            }
            refreshStorageUsage()
            onResult(res)
        }
    }

    fun createBackupToUri(uri: Uri, password: String, onResult: (Result<BackupResult>) -> Unit) {
        if (_isGuestDemoMode.value) {
            val isNepali = settings.value.languageCode == "ne"
            onResult(
                Result.failure(
                    IllegalStateException(
                        if (isNepali) "गेस्ट मोडमा ब्याकअप हुँदैन। पहिले खाता र पिन बनाउनुहोस्।"
                        else "Guest demo mode cannot create vault backups. Create an account & PIN first."
                    )
                )
            )
            return
        }
        viewModelScope.launch {
            val res = runCatching { backupManager.createEncryptedBackupToUri(uri, password) }
            if (res.isSuccess) {
                refreshDiscoveredBackups(force = true)
            }
            refreshStorageUsage()
            onResult(res)
        }
    }

    fun setBackupGmailAddress(email: String) {
        viewModelScope.launch {
            runCatching { preferences.setBackupGmailAddress(email) }
        }
    }

    fun verifyBackup(uri: Uri, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val valid = runCatching { backupManager.verifyBackupFile(uri, password) }.getOrDefault(false)
            onResult(valid)
        }
    }

    fun restoreBackup(uri: Uri, password: String, onResult: (Result<RestoreResult>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupManager.restoreFromBackup(uri, password) }
            if (res.isSuccess) {
                _isGuestDemoMode.value = false
                _demoMembers.value = emptyList()
                _demoDocuments.value = emptyList()
                _hasRecovery.value = preferences.hasRecoveryConfigured()
                refreshDiscoveredBackups(force = true)
            }
            refreshStorageUsage()
            onResult(res)
        }
    }

    fun refreshSettingsMetrics() {
        refreshIntruderAlerts()
        refreshStorageUsage()
    }

    companion object {
        fun shouldAutoLock(
            isPinConfigured: Boolean,
            isUnlocked: Boolean,
            pausedAtMs: Long,
            nowMs: Long,
            autoLockSeconds: Int
        ): Boolean {
            if (!isPinConfigured || !isUnlocked || pausedAtMs <= 0L) return false
            val elapsedSeconds = ((nowMs - pausedAtMs).coerceAtLeast(0L)) / 1000L
            return elapsedSeconds >= autoLockSeconds.coerceAtLeast(1)
        }
    }

    /**
     * Restores a complete .nvault backup (family, documents, images, AND account profile + PIN + recovery)
     * directly from the Login / Create Account screen.
     * If the backup includes a saved PIN, keeps the vault locked so the user unlocks with their restored PIN.
     */
    fun restoreBackupFromLogin(uri: Uri, password: String, onResult: (Result<RestoreResult>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupManager.restoreFromBackup(uri, password) }
            res.onSuccess { restored ->
                _isGuestDemoMode.value = false
                _demoMembers.value = emptyList()
                _demoDocuments.value = emptyList()
                _hasRecovery.value = preferences.hasRecoveryConfigured()
                refreshStorageUsage()
                // If backup restored a PIN, keep locked so the user enters their restored PIN on Welcome Back screen!
                _isUnlocked.value = !restored.accountRestored
                val isNepali = settings.value.languageCode == "ne"
                val msg = if (isNepali) {
                    if (restored.accountRestored) {
                        "रिस्टोर सफल: ${restored.memberCount} सदस्य, ${restored.documentCount} कागजात र तपाईंको पिन फर्कियो। अब आफ्नो पिन हालेर खोल्नुहोस्।"
                    } else {
                        "रिस्टोर सफल: ${restored.memberCount} सदस्य, ${restored.documentCount} कागजात फर्कियो।"
                    }
                } else {
                    if (restored.accountRestored) {
                        "Restored ${restored.memberCount} members, ${restored.documentCount} documents & your PIN! Enter your PIN to unlock."
                    } else {
                        "Restored ${restored.memberCount} members & ${restored.documentCount} documents!"
                    }
                }
                showToast(msg)
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(app, msg, Toast.LENGTH_LONG).show()
                }
            }
            onResult(res)
        }
    }

    /**
     * Creates an encrypted .nvault backup (including account profile + PIN + all data)
     * directly from the Login / PIN Lock screen after verifying the user's current PIN.
     */
    fun backupFromLogin(
        currentPin: String,
        backupPassword: String,
        destinationUri: Uri?,
        onResult: (Result<BackupResult>) -> Unit
    ) {
        viewModelScope.launch {
            val pinValid = runCatching { preferences.verifyPin(currentPin) }.getOrDefault(false)
            if (!pinValid) {
                val isNepali = settings.value.languageCode == "ne"
                onResult(
                    Result.failure(
                        IllegalArgumentException(
                            if (isNepali) "हालको पिन मिलेन। सही पिन हाल्नुहोस्।" else "Incorrect current PIN."
                        )
                    )
                )
                return@launch
            }
            val res = runCatching {
                if (destinationUri != null) {
                    backupManager.createEncryptedBackupToUri(destinationUri, backupPassword)
                } else {
                    backupManager.saveBackupToDownloads(backupPassword)
                }
            }
            if (res.isSuccess) {
                refreshStorageUsage()
                refreshDiscoveredBackups(force = true)
            }
            onResult(res)
        }
    }

    // App Update Check
    fun checkForUpdates(repoSlug: String = "") {
        viewModelScope.launch {
            val resolvedSlug = repoSlug.trim()
                .ifBlank { settings.value.githubRepoSlug.trim() }
                .ifBlank { BuildConfig.UPDATE_REPO_SLUG.trim() }

            if (resolvedSlug.isBlank()) {
                _updateState.value = UpdateCheckUiState.Success(
                    GitHubReleaseInfo(
                        currentVersion = BuildConfig.VERSION_NAME,
                        latestTag = "v${BuildConfig.VERSION_NAME}",
                        isUpdateAvailable = false,
                        releaseUrl = "",
                        releaseNotes = ""
                    )
                )
                return@launch
            }

            if (repoSlug.isNotBlank()) {
                runCatching { preferences.setGithubRepoSlug(resolvedSlug) }
            }
            if (_downloadState.value !is ApkDownloadState.Downloading) {
                _downloadState.value = ApkDownloadState.Idle
            }
            _updateState.value = UpdateCheckUiState.Checking
            val result = runCatching {
                GitHubUpdateChecker.checkLatestRelease(resolvedSlug, BuildConfig.VERSION_NAME)
            }.getOrElse { Result.failure(it) }
            _updateState.value = result.fold(
                onSuccess = { UpdateCheckUiState.Success(it) },
                onFailure = { UpdateCheckUiState.Error(it.message ?: "Offline") }
            )
        }
    }

    fun startUpdateDownload(downloadUrl: String, versionTag: String) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            AppUpdateDownloader.enqueueAndTrack(app, downloadUrl, versionTag)
                .catch { e ->
                    emit(ApkDownloadState.Failed(e.message ?: "Download failed"))
                }
                .collect { state ->
                    _downloadState.value = state
                }
        }
    }

    fun openDownloadedUpdate(downloadId: Long, fileName: String) {
        val fallbackUrl = (_updateState.value as? UpdateCheckUiState.Success)?.info?.releaseUrl.orEmpty()
        val result = AppUpdateDownloader.openDownloadedApk(app, downloadId, fileName, fallbackUrl)
        val isNepali = settings.value.languageCode == "ne"
        val message = when (result) {
            OpenUpdateResult.OPENED_INSTALLER -> null
            OpenUpdateResult.OPENED_DOWNLOADS ->
                if (isNepali) "Downloads मा $fileName थिचेर इंस्टॉल गर्नुहोस्"
                else "Tap $fileName in Downloads to install"
            OpenUpdateResult.OPENED_BROWSER ->
                if (isNepali) "ब्राउजरमा अपडेट लिंक खोलियो"
                else "Opened update link in browser"
            OpenUpdateResult.FAILED ->
                if (isNepali) "File Manager → Downloads → $fileName खोलेर इंस्टॉल गर्नुहोस्"
                else "Open File Manager → Downloads → $fileName to install"
        }
        if (message != null) {
            showToast(message)
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(app, message, Toast.LENGTH_LONG).show()
            }
        }
    }
}
