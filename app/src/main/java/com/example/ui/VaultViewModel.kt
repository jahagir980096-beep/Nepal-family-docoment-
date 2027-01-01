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
import com.example.security.BackupResult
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val daysToExpiry: Long?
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
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettingsState())

    // Guest Demo Mode (strictly in-memory — never written to Room SQLite)
    private val _isGuestDemoMode = MutableStateFlow(false)
    val isGuestDemoMode: StateFlow<Boolean> = _isGuestDemoMode.asStateFlow()

    private val _demoMembers = MutableStateFlow<List<FamilyMemberEntity>>(emptyList())
    private val _demoDocuments = MutableStateFlow<List<DocumentEntity>>(emptyList())
    private var nextDemoId = -500L

    val categories: StateFlow<List<DocumentCategoryEntity>> = repository.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val members: StateFlow<List<FamilyMemberEntity>> = combine(
        repository.membersFlow,
        _isGuestDemoMode,
        _demoMembers
    ) { real, isDemo, demo -> if (isDemo) demo else real }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val documents: StateFlow<List<DocumentEntity>> = combine(
        repository.documentsFlow,
        _isGuestDemoMode,
        _demoDocuments
    ) { real, isDemo, demo -> if (isDemo) demo else real }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val importantDates: StateFlow<List<ImportantDateEntity>> = repository.importantDatesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
            repository.ensureCategoriesSeeded()
            _hasRecovery.value = preferences.hasRecoveryConfigured()
            refreshStorageUsage()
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
            DocumentWithStatus(
                document = doc,
                memberName = doc.memberId?.let { memberMap[it]?.fullName },
                categoryKey = cat?.key ?: "other",
                categoryNameEn = cat?.nameEn ?: "Other Documents",
                categoryNameNe = cat?.nameNe ?: "अन्य कागजात",
                status = status,
                daysToExpiry = days
            )
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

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
        viewModelScope.launch { preferences.setLanguage(code) }
    }

    // Auth / Lock
    fun createAccountAndPin(
        ownerName: String,
        ownerContact: String,
        pin: String,
        recoveryQIndex: Int,
        recoveryAnswer: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            preferences.saveAccountAndPin(ownerName, ownerContact, pin, recoveryQIndex, recoveryAnswer)
            _isGuestDemoMode.value = false
            _demoMembers.value = emptyList()
            _demoDocuments.value = emptyList()
            _hasRecovery.value = true
            _isUnlocked.value = true
            onDone()
        }
    }

    fun updateAccountProfile(ownerName: String, ownerContact: String) {
        viewModelScope.launch {
            preferences.updateAccountProfile(ownerName, ownerContact)
        }
    }

    fun setupPin(pin: String, recoveryQIndex: Int, recoveryAnswer: String, onDone: () -> Unit) {
        viewModelScope.launch {
            preferences.savePin(pin, recoveryQIndex, recoveryAnswer)
            _hasRecovery.value = true
            _isUnlocked.value = true
            onDone()
        }
    }

    fun unlockWithPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = preferences.verifyPin(pin)
            if (ok) _isUnlocked.value = true
            onResult(ok)
        }
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
    }

    fun enterGuestMode() {
        // Guest entry is permitted strictly before a PIN/account is set up
        if (!settings.value.isPinConfigured) {
            viewModelScope.launch {
                repository.ensureCategoriesSeeded()
                val cats = repository.getAllCategoriesOnce()
                _demoMembers.value = GuestDemoData.sampleMembers()
                _demoDocuments.value = GuestDemoData.sampleDocuments(cats)
                _isGuestDemoMode.value = true
                _isUnlocked.value = true
            }
        }
    }

    fun lockVault() {
        _isGuestDemoMode.value = false
        _demoMembers.value = emptyList()
        _demoDocuments.value = emptyList()
        _selectedCategoryFilterId.value = null
        _selectedMemberFilterId.value = null
        _isUnlocked.value = false
    }

    fun verifyRecoveryAndResetPin(answer: String, newPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = preferences.verifyRecoveryAnswer(answer)
            if (ok) {
                preferences.savePin(newPin)
                _isUnlocked.value = true
            }
            onResult(ok)
        }
    }

    fun changePin(currentPin: String, newPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = preferences.verifyPin(currentPin)
            if (ok) preferences.savePin(newPin)
            onResult(ok)
        }
    }

    fun onAppPaused() {
        backgroundTimestampMs = System.currentTimeMillis()
    }

    fun onAppResumed() {
        val currentSettings = settings.value
        if (!currentSettings.isPinConfigured || !_isUnlocked.value) return
        if (backgroundTimestampMs == 0L) return
        val elapsedSeconds = (System.currentTimeMillis() - backgroundTimestampMs) / 1000L
        if (elapsedSeconds >= currentSettings.autoLockSeconds) {
            _isUnlocked.value = false
        }
    }

    // Settings mutations
    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setBiometricEnabled(enabled) }
    }

    fun setAutoLockSeconds(seconds: Int) {
        viewModelScope.launch { preferences.setAutoLockSeconds(seconds) }
    }

    fun setExpiryNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setExpiryNotificationsEnabled(enabled) }
    }

    fun setBirthdayNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setBirthdayNotificationsEnabled(enabled) }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoBackupEnabled(enabled) }
    }

    fun setUseBsForBirthdays(useBs: Boolean) {
        viewModelScope.launch { preferences.setUseBsForBirthdays(useBs) }
    }

    fun setGithubRepoSlug(slug: String) {
        viewModelScope.launch { preferences.setGithubRepoSlug(slug) }
    }

    fun triggerRemindersNow(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val count = ReminderWorker.runChecks(app, forceAllowToday = true)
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
            val id = repository.saveMember(member)
            maybeAutoBackup()
            refreshStorageUsage()
            onSaved(id)
        }
    }

    fun deleteMember(member: FamilyMemberEntity) {
        if (_isGuestDemoMode.value) {
            _demoMembers.value = _demoMembers.value.filterNot { it.id == member.id }
            return
        }
        viewModelScope.launch {
            repository.deleteMember(member)
            maybeAutoBackup()
            refreshStorageUsage()
        }
    }

    fun addCustomCategory(nameEn: String, nameNe: String, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.addCustomCategory(nameEn, nameNe)
            onSaved(id)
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
            val safeDoc = if (doc.id < 0L) doc.copy(id = 0L) else doc
            val id = repository.saveDocument(safeDoc)
            _editorDraft.value = null
            maybeAutoBackup()
            refreshStorageUsage()
            onSaved(id)
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        if (_isGuestDemoMode.value) {
            _demoDocuments.value = _demoDocuments.value.filterNot { it.id == doc.id }
            _editorDraft.value = null
            return
        }
        viewModelScope.launch {
            repository.deleteDocument(doc)
            _editorDraft.value = null
            maybeAutoBackup()
            refreshStorageUsage()
        }
    }

    fun addImportantDate(date: ImportantDateEntity) {
        viewModelScope.launch {
            repository.addImportantDate(date)
            maybeAutoBackup()
        }
    }

    fun deleteImportantDate(date: ImportantDateEntity) {
        viewModelScope.launch {
            repository.deleteImportantDate(date)
            maybeAutoBackup()
        }
    }

    private suspend fun maybeAutoBackup() {
        if (settings.value.autoBackupEnabled) {
            backupManager.runAutoLocalBackup()
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageBytes.value = repository.calculateStorageUsedBytes()
        }
    }

    // Encrypted Backup & Restore
    fun createBackup(password: String, onResult: (Result<BackupResult>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupManager.saveBackupToDownloads(password) }
            refreshStorageUsage()
            onResult(res)
        }
    }

    fun createBackupToUri(uri: Uri, password: String, onResult: (Result<BackupResult>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupManager.createEncryptedBackupToUri(uri, password) }
            refreshStorageUsage()
            onResult(res)
        }
    }

    fun setBackupGmailAddress(email: String) {
        viewModelScope.launch {
            preferences.setBackupGmailAddress(email)
        }
    }

    fun verifyBackup(uri: Uri, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val valid = backupManager.verifyBackupFile(uri, password)
            onResult(valid)
        }
    }

    fun restoreBackup(uri: Uri, password: String, onResult: (Result<RestoreResult>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupManager.restoreFromBackup(uri, password) }
            refreshStorageUsage()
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
                preferences.setGithubRepoSlug(resolvedSlug)
            }
            if (_downloadState.value !is ApkDownloadState.Downloading) {
                _downloadState.value = ApkDownloadState.Idle
            }
            _updateState.value = UpdateCheckUiState.Checking
            val result = GitHubUpdateChecker.checkLatestRelease(resolvedSlug, BuildConfig.VERSION_NAME)
            _updateState.value = result.fold(
                onSuccess = { UpdateCheckUiState.Success(it) },
                onFailure = { UpdateCheckUiState.Error(it.message ?: "Offline") }
            )
        }
    }

    fun startUpdateDownload(downloadUrl: String, versionTag: String) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            AppUpdateDownloader.enqueueAndTrack(app, downloadUrl, versionTag).collect { state ->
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
