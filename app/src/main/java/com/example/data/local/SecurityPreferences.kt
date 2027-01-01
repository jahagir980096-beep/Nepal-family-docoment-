package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.CryptoVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "nepali_vault_prefs")

data class VaultSettingsState(
    val languageCode: String = "en",
    val isPinConfigured: Boolean = false,
    val pinLength: Int = 0,
    val biometricEnabled: Boolean = false,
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
    val ownerContact: String = ""
)

class SecurityPreferences(private val context: Context) {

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
    }

    val settingsFlow: Flow<VaultSettingsState> = context.vaultDataStore.data.map { prefs ->
        VaultSettingsState(
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            isPinConfigured = !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank(),
            pinLength = prefs[Keys.PIN_LENGTH] ?: 0,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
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
            ownerContact = prefs[Keys.OWNER_CONTACT] ?: ""
        )
    }

    suspend fun setLanguage(code: String) {
        context.vaultDataStore.edit { it[Keys.LANGUAGE] = if (code == "ne") "ne" else "en" }
    }

    suspend fun saveAccountAndPin(
        ownerName: String,
        ownerContact: String,
        pin: String,
        recoveryQuestionIndex: Int,
        recoveryAnswer: String
    ) {
        val (pinSalt, pinHash, recSalt, recHash) = withContext(Dispatchers.Default) {
            val ps = CryptoVault.generateSalt()
            val ph = CryptoVault.hashSecret(pin, ps)
            val normalized = recoveryAnswer.trim().lowercase()
            val rs = CryptoVault.generateSalt()
            val rh = CryptoVault.hashSecret(normalized, rs)
            listOf(CryptoVault.encodeBase64(ps), ph, CryptoVault.encodeBase64(rs), rh)
        }
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.OWNER_NAME] = ownerName.trim()
            prefs[Keys.OWNER_CONTACT] = ownerContact.trim()
            prefs[Keys.PIN_SALT] = pinSalt
            prefs[Keys.PIN_HASH] = pinHash
            prefs[Keys.PIN_LENGTH] = pin.length
            prefs[Keys.RECOVERY_Q_INDEX] = recoveryQuestionIndex
            prefs[Keys.RECOVERY_SALT] = recSalt
            prefs[Keys.RECOVERY_HASH] = recHash
        }
    }

    suspend fun updateAccountProfile(ownerName: String, ownerContact: String) {
        context.vaultDataStore.edit { prefs ->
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
        context.vaultDataStore.edit { prefs ->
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
        val prefs = context.vaultDataStore.data.first()
        val salt = prefs[Keys.PIN_SALT] ?: return false
        val hash = prefs[Keys.PIN_HASH] ?: return false
        val ok = withContext(Dispatchers.Default) {
            CryptoVault.verifySecret(pin, salt, hash)
        }
        // Backfill pinLength for legacy accounts that didn't store it yet
        if (ok && (prefs[Keys.PIN_LENGTH] ?: 0) == 0) {
            context.vaultDataStore.edit { it[Keys.PIN_LENGTH] = pin.length }
        }
        return ok
    }

    suspend fun verifyRecoveryAnswer(answer: String): Boolean {
        val prefs = context.vaultDataStore.data.first()
        val salt = prefs[Keys.RECOVERY_SALT] ?: return false
        val hash = prefs[Keys.RECOVERY_HASH] ?: return false
        return withContext(Dispatchers.Default) {
            CryptoVault.verifySecret(answer.trim().lowercase(), salt, hash)
        }
    }

    suspend fun hasRecoveryConfigured(): Boolean {
        val prefs = context.vaultDataStore.data.first()
        return !prefs[Keys.RECOVERY_HASH].isNullOrBlank()
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        context.vaultDataStore.edit { it[Keys.AUTO_LOCK_SECONDS] = seconds }
    }

    suspend fun setExpiryNotificationsEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.EXPIRY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setBirthdayNotificationsEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.BIRTHDAY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setLastBackupInfo(timestamp: Long, checksum: String, path: String? = null) {
        context.vaultDataStore.edit {
            it[Keys.LAST_BACKUP_TS] = timestamp
            it[Keys.LAST_BACKUP_CHECKSUM] = checksum
            if (path != null) {
                it[Keys.LAST_BACKUP_PATH] = path
            }
        }
    }

    suspend fun setBackupGmailAddress(email: String) {
        context.vaultDataStore.edit { it[Keys.BACKUP_GMAIL_ADDRESS] = email.trim() }
    }

    suspend fun setGithubRepoSlug(slug: String) {
        context.vaultDataStore.edit { it[Keys.GITHUB_REPO_SLUG] = slug.trim() }
    }

    suspend fun setUseBsForBirthdays(useBs: Boolean) {
        context.vaultDataStore.edit { it[Keys.USE_BS_FOR_BIRTHDAYS] = useBs }
    }

    suspend fun getSentNotificationKeys(): Set<String> {
        val prefs = context.vaultDataStore.data.first()
        val raw = prefs[Keys.SENT_NOTIF_LOG].orEmpty()
        return if (raw.isBlank()) emptySet() else raw.split("|").toSet()
    }

    suspend fun recordSentNotificationKey(key: String) {
        context.vaultDataStore.edit { prefs ->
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
}
