package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.CryptoVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nepali_vault_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class VaultSettingsState(
    val languageCode: String = "en",
    val isPinConfigured: Boolean = false,
    val pinLength: Int = 0,
    val biometricEnabled: Boolean = true,
    val autoLockSeconds: Int = 60,
    val expiryNotificationsEnabled: Boolean = true,
    val birthdayNotificationsEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
    val lastBackupChecksum: String = "",
    val lastBackupPath: String = "",
    val backupGmailAddress: String = "",
    val recoveryQuestionIndex: Int = 0,
    val githubRepoSlug: String = "",
    val useBsForBirthdays: Boolean = true,
    val ownerName: String = "",
    val ownerContact: String = "",
    val intruderSelfieEnabled: Boolean = true
)

class SecurityPreferences(context: Context) {

    private val appContext: Context = context.applicationContext ?: context

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val RECOVERY_Q_INDEX = intPreferencesKey("recovery_q_index")
        val RECOVERY_HASH = stringPreferencesKey("recovery_hash")
        val RECOVERY_SALT = stringPreferencesKey("recovery_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
        val EXPIRY_NOTIF_ENABLED = booleanPreferencesKey("expiry_notif_enabled")
        val BIRTHDAY_NOTIF_ENABLED = booleanPreferencesKey("birthday_notif_enabled")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
        val LAST_BACKUP_CHECKSUM = stringPreferencesKey("last_backup_checksum")
        val LAST_BACKUP_PATH = stringPreferencesKey("last_backup_path")
        val BACKUP_GMAIL_ADDRESS = stringPreferencesKey("backup_gmail_address")
        val GITHUB_REPO_SLUG = stringPreferencesKey("github_repo_slug")
        val USE_BS_FOR_BIRTHDAYS = booleanPreferencesKey("use_bs_for_birthdays")
        val SENT_NOTIF_LOG = stringPreferencesKey("sent_notif_log")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val OWNER_CONTACT = stringPreferencesKey("owner_contact")
        val INTRUDER_SELFIE_ENABLED = booleanPreferencesKey("intruder_selfie_enabled")
    }

    private val safePrefsFlow: Flow<Preferences> = appContext.vaultDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }

    private suspend fun readPrefsSafely(): Preferences {
        return try {
            safePrefsFlow.first()
        } catch (_: Throwable) {
            emptyPreferences()
        }
    }

    val settingsFlow: Flow<VaultSettingsState> = safePrefsFlow.map { prefs ->
        VaultSettingsState(
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            isPinConfigured = !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank(),
            pinLength = prefs[Keys.PIN_LENGTH] ?: 0,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SECONDS] ?: 60,
            expiryNotificationsEnabled = prefs[Keys.EXPIRY_NOTIF_ENABLED] ?: true,
            birthdayNotificationsEnabled = prefs[Keys.BIRTHDAY_NOTIF_ENABLED] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
            lastBackupChecksum = prefs[Keys.LAST_BACKUP_CHECKSUM] ?: "",
            lastBackupPath = prefs[Keys.LAST_BACKUP_PATH] ?: "",
            backupGmailAddress = prefs[Keys.BACKUP_GMAIL_ADDRESS] ?: "",
            recoveryQuestionIndex = prefs[Keys.RECOVERY_Q_INDEX] ?: 0,
            githubRepoSlug = prefs[Keys.GITHUB_REPO_SLUG] ?: "",
            useBsForBirthdays = prefs[Keys.USE_BS_FOR_BIRTHDAYS] ?: true,
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            ownerContact = prefs[Keys.OWNER_CONTACT] ?: "",
            intruderSelfieEnabled = prefs[Keys.INTRUDER_SELFIE_ENABLED] ?: true
        )
    }

    suspend fun setLanguage(code: String) {
        appContext.vaultDataStore.edit { it[Keys.LANGUAGE] = if (code == "ne") "ne" else "en" }
    }

    suspend fun saveAccountAndPin(
        ownerName: String,
        ownerContact: String,
        pin: String,
        recoveryQuestionIndex: Int,
        recoveryAnswer: String,
        biometricEnabled: Boolean? = null
    ) {
        val (pinSalt, pinHash, recSalt, recHash) = withContext(Dispatchers.Default) {
            val ps = CryptoVault.generateSalt()
            val ph = CryptoVault.hashSecret(pin, ps)
            val normalized = recoveryAnswer.trim().lowercase()
            val rs = CryptoVault.generateSalt()
            val rh = CryptoVault.hashSecret(normalized, rs)
            listOf(CryptoVault.encodeBase64(ps), ph, CryptoVault.encodeBase64(rs), rh)
        }
        appContext.vaultDataStore.edit { prefs ->
            prefs[Keys.OWNER_NAME] = ownerName.trim()
            prefs[Keys.OWNER_CONTACT] = ownerContact.trim()
            prefs[Keys.PIN_SALT] = pinSalt
            prefs[Keys.PIN_HASH] = pinHash
            prefs[Keys.PIN_LENGTH] = pin.length
            prefs[Keys.RECOVERY_Q_INDEX] = recoveryQuestionIndex
            prefs[Keys.RECOVERY_SALT] = recSalt
            prefs[Keys.RECOVERY_HASH] = recHash
            if (biometricEnabled != null) {
                prefs[Keys.BIOMETRIC_ENABLED] = biometricEnabled
            }
        }
    }

    suspend fun updateAccountProfile(ownerName: String, ownerContact: String) {
        appContext.vaultDataStore.edit { prefs ->
            prefs[Keys.OWNER_NAME] = ownerName.trim()
            prefs[Keys.OWNER_CONTACT] = ownerContact.trim()
        }
    }

    suspend fun savePin(pin: String, recoveryQuestionIndex: Int? = null, recoveryAnswer: String? = null) {
        val (pinSaltEncoded, pinHash, recData) = withContext(Dispatchers.Default) {
            val ps = CryptoVault.generateSalt()
            val ph = CryptoVault.hashSecret(pin, ps)
            val rec = if (recoveryQuestionIndex != null && !recoveryAnswer.isNullOrBlank()) {
                val normalized = recoveryAnswer.trim().lowercase()
                val rs = CryptoVault.generateSalt()
                val rh = CryptoVault.hashSecret(normalized, rs)
                Triple(recoveryQuestionIndex, CryptoVault.encodeBase64(rs), rh)
            } else null
            Triple(CryptoVault.encodeBase64(ps), ph, rec)
        }
        appContext.vaultDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = pinSaltEncoded
            prefs[Keys.PIN_HASH] = pinHash
            prefs[Keys.PIN_LENGTH] = pin.length
            recData?.let { (qIdx, rSalt, rHash) ->
                prefs[Keys.RECOVERY_Q_INDEX] = qIdx
                prefs[Keys.RECOVERY_SALT] = rSalt
                prefs[Keys.RECOVERY_HASH] = rHash
            }
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = readPrefsSafely()
        val salt = prefs[Keys.PIN_SALT] ?: return false
        val hash = prefs[Keys.PIN_HASH] ?: return false
        val ok = withContext(Dispatchers.Default) {
            CryptoVault.verifySecret(pin, salt, hash)
        }
        // Backfill or heal pinLength if missing or out of sync (e.g. after legacy backup restore)
        if (ok && (prefs[Keys.PIN_LENGTH] ?: 0) != pin.length) {
            runCatching { appContext.vaultDataStore.edit { it[Keys.PIN_LENGTH] = pin.length } }
        }
        return ok
    }

    suspend fun verifyRecoveryAnswer(answer: String): Boolean {
        val prefs = readPrefsSafely()
        val salt = prefs[Keys.RECOVERY_SALT] ?: return false
        val hash = prefs[Keys.RECOVERY_HASH] ?: return false
        return withContext(Dispatchers.Default) {
            CryptoVault.verifySecret(answer.trim().lowercase(), salt, hash)
        }
    }

    suspend fun updateRecoveryQuestion(recoveryQuestionIndex: Int, recoveryAnswer: String) {
        val normalized = recoveryAnswer.trim().lowercase()
        require(normalized.length >= 2) { "Recovery answer must be at least 2 characters." }
        val (recSalt, recHash) = withContext(Dispatchers.Default) {
            val rs = CryptoVault.generateSalt()
            val rh = CryptoVault.hashSecret(normalized, rs)
            CryptoVault.encodeBase64(rs) to rh
        }
        appContext.vaultDataStore.edit { prefs ->
            prefs[Keys.RECOVERY_Q_INDEX] = recoveryQuestionIndex.coerceIn(0, 3)
            prefs[Keys.RECOVERY_SALT] = recSalt
            prefs[Keys.RECOVERY_HASH] = recHash
        }
    }

    suspend fun hasRecoveryConfigured(): Boolean {
        val prefs = readPrefsSafely()
        return !prefs[Keys.RECOVERY_HASH].isNullOrBlank()
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        appContext.vaultDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        val safeSeconds = if (seconds in ALLOWED_AUTO_LOCK_SECONDS) seconds else 60
        appContext.vaultDataStore.edit { it[Keys.AUTO_LOCK_SECONDS] = safeSeconds }
    }

    suspend fun setExpiryNotificationsEnabled(enabled: Boolean) {
        appContext.vaultDataStore.edit { it[Keys.EXPIRY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setBirthdayNotificationsEnabled(enabled: Boolean) {
        appContext.vaultDataStore.edit { it[Keys.BIRTHDAY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        appContext.vaultDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setLastBackupInfo(timestamp: Long, checksum: String, path: String? = null) {
        appContext.vaultDataStore.edit {
            it[Keys.LAST_BACKUP_TS] = timestamp
            it[Keys.LAST_BACKUP_CHECKSUM] = checksum
            if (path != null) {
                it[Keys.LAST_BACKUP_PATH] = path
            }
        }
    }

    suspend fun setBackupGmailAddress(email: String) {
        appContext.vaultDataStore.edit { it[Keys.BACKUP_GMAIL_ADDRESS] = email.trim() }
    }

    suspend fun setGithubRepoSlug(slug: String) {
        appContext.vaultDataStore.edit { it[Keys.GITHUB_REPO_SLUG] = slug.trim() }
    }

    suspend fun setUseBsForBirthdays(useBs: Boolean) {
        appContext.vaultDataStore.edit { it[Keys.USE_BS_FOR_BIRTHDAYS] = useBs }
    }

    suspend fun setIntruderSelfieEnabled(enabled: Boolean) {
        appContext.vaultDataStore.edit { it[Keys.INTRUDER_SELFIE_ENABLED] = enabled }
    }

    suspend fun getSentNotificationKeys(): Set<String> {
        val prefs = readPrefsSafely()
        val raw = prefs[Keys.SENT_NOTIF_LOG].orEmpty()
        return if (raw.isBlank()) emptySet() else raw.split("|").toSet()
    }

    suspend fun recordSentNotificationKey(key: String) {
        appContext.vaultDataStore.edit { prefs ->
            val current = prefs[Keys.SENT_NOTIF_LOG].orEmpty()
                .split("|")
                .filter { it.isNotBlank() }
                .toMutableList()
            if (!current.contains(key)) {
                current.add(key)
                // Keep log bounded
                val trimmed = if (current.size > 300) current.takeLast(300) else current
                prefs[Keys.SENT_NOTIF_LOG] = trimmed.joinToString("|")
            }
        }
    }

    suspend fun exportAccountSnapshot(): AccountBackupSnapshot {
        val prefs = readPrefsSafely()
        return AccountBackupSnapshot(
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            ownerContact = prefs[Keys.OWNER_CONTACT] ?: "",
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            pinLength = prefs[Keys.PIN_LENGTH] ?: 0,
            recoveryQuestionIndex = prefs[Keys.RECOVERY_Q_INDEX] ?: 0,
            recoveryHash = prefs[Keys.RECOVERY_HASH] ?: "",
            recoverySalt = prefs[Keys.RECOVERY_SALT] ?: "",
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            backupGmailAddress = prefs[Keys.BACKUP_GMAIL_ADDRESS] ?: "",
            githubRepoSlug = prefs[Keys.GITHUB_REPO_SLUG] ?: "",
            useBsForBirthdays = prefs[Keys.USE_BS_FOR_BIRTHDAYS] ?: true,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SECONDS] ?: 60,
            expiryNotificationsEnabled = prefs[Keys.EXPIRY_NOTIF_ENABLED] ?: true,
            birthdayNotificationsEnabled = prefs[Keys.BIRTHDAY_NOTIF_ENABLED] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            intruderSelfieEnabled = prefs[Keys.INTRUDER_SELFIE_ENABLED] ?: true
        )
    }

    suspend fun restoreAccountSnapshot(snapshot: AccountBackupSnapshot) {
        appContext.vaultDataStore.edit { prefs ->
            if (snapshot.ownerName.isNotBlank()) prefs[Keys.OWNER_NAME] = snapshot.ownerName.trim()
            if (snapshot.ownerContact.isNotBlank()) prefs[Keys.OWNER_CONTACT] = snapshot.ownerContact.trim()
            if (snapshot.pinHash.isNotBlank() && snapshot.pinSalt.isNotBlank()) {
                prefs[Keys.PIN_HASH] = snapshot.pinHash
                prefs[Keys.PIN_SALT] = snapshot.pinSalt
                prefs[Keys.PIN_LENGTH] = if (snapshot.pinLength in 4..8) snapshot.pinLength else 0
            }
            if (snapshot.recoveryHash.isNotBlank() && snapshot.recoverySalt.isNotBlank()) {
                prefs[Keys.RECOVERY_Q_INDEX] = snapshot.recoveryQuestionIndex.coerceIn(0, 3)
                prefs[Keys.RECOVERY_HASH] = snapshot.recoveryHash
                prefs[Keys.RECOVERY_SALT] = snapshot.recoverySalt
            }
            prefs[Keys.LANGUAGE] = if (snapshot.languageCode == "ne") "ne" else "en"
            if (snapshot.backupGmailAddress.isNotBlank()) {
                prefs[Keys.BACKUP_GMAIL_ADDRESS] = snapshot.backupGmailAddress.trim()
            }
            if (snapshot.githubRepoSlug.isNotBlank()) {
                prefs[Keys.GITHUB_REPO_SLUG] = snapshot.githubRepoSlug.trim()
            }
            prefs[Keys.USE_BS_FOR_BIRTHDAYS] = snapshot.useBsForBirthdays
            prefs[Keys.BIOMETRIC_ENABLED] = snapshot.biometricEnabled
            prefs[Keys.AUTO_LOCK_SECONDS] =
                if (snapshot.autoLockSeconds in ALLOWED_AUTO_LOCK_SECONDS) snapshot.autoLockSeconds else 60
            prefs[Keys.EXPIRY_NOTIF_ENABLED] = snapshot.expiryNotificationsEnabled
            prefs[Keys.BIRTHDAY_NOTIF_ENABLED] = snapshot.birthdayNotificationsEnabled
            prefs[Keys.AUTO_BACKUP_ENABLED] = snapshot.autoBackupEnabled
            prefs[Keys.INTRUDER_SELFIE_ENABLED] = snapshot.intruderSelfieEnabled
        }
    }

    companion object {
        val ALLOWED_AUTO_LOCK_SECONDS = setOf(30, 60, 300)
    }

    suspend fun clearAllPreferences() {
        appContext.vaultDataStore.edit { it.clear() }
    }
}

data class AccountBackupSnapshot(
    val ownerName: String = "",
    val ownerContact: String = "",
    val pinHash: String = "",
    val pinSalt: String = "",
    val pinLength: Int = 0,
    val recoveryQuestionIndex: Int = 0,
    val recoveryHash: String = "",
    val recoverySalt: String = "",
    val languageCode: String = "en",
    val backupGmailAddress: String = "",
    val githubRepoSlug: String = "",
    val useBsForBirthdays: Boolean = true,
    val biometricEnabled: Boolean = true,
    val autoLockSeconds: Int = 60,
    val expiryNotificationsEnabled: Boolean = true,
    val birthdayNotificationsEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = true,
    val intruderSelfieEnabled: Boolean = true
) {
    val hasPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
}
