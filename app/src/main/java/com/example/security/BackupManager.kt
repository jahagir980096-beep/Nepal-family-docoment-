package com.example.security

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.BuildConfig
import com.example.data.local.AccountBackupSnapshot
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.ImportantDateEntity
import com.example.data.local.SecurityPreferences
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(
    val file: File,
    val sha256Checksum: String,
    val memberCount: Int,
    val documentCount: Int,
    val filesIncluded: Int,
    val displayLocation: String = "",
    val savedUri: Uri? = null
)

data class RestoreResult(
    val memberCount: Int,
    val documentCount: Int,
    val filesRestored: Int,
    val backupCreatedAt: Long,
    val accountRestored: Boolean = false,
    val restoredOwnerName: String = ""
)

data class DiscoveredBackup(
    val displayName: String,
    val uri: Uri,
    val sizeBytes: Long,
    val modifiedAtMs: Long,
    val locationLabel: String
)

/**
 * Creates and restores password-encrypted .nvault archives (ZIP of JSON metadata +
 * all local document images, profile photos, and PDFs wrapped in AES-256-GCM).
 * Also verifies SHA-256 integrity checksums before touching live data.
 */
class BackupManager(
    private val context: Context,
    private val repository: VaultRepository,
    private val preferences: SecurityPreferences
) {

    suspend fun createEncryptedBackup(password: String, destinationFile: File? = null): BackupResult =
        withContext(Dispatchers.IO) {
            require(password.length >= 4) { "Backup password must be at least 4 characters." }

            val members = repository.getAllMembersOnce()
            val categories = repository.getAllCategoriesOnce()
            val documents = repository.getAllDocumentsOnce()
            val dates = repository.getAllImportantDatesOnce()

            val zipBuffer = ByteArrayOutputStream()
            val filesMap = LinkedHashMap<String, File>()
            var fileCounter = 0

            fun registerFile(absPath: String?, prefix: String): String? {
                if (absPath.isNullOrBlank()) return null
                val f = File(absPath)
                if (!f.exists() || !f.isFile) return null
                val ext = f.extension.ifBlank { "bin" }
                val entryName = "files/${prefix}_${fileCounter++}.$ext"
                filesMap[entryName] = f
                return entryName
            }

            val accountSnapshot = preferences.exportAccountSnapshot()

            val rootJson = JSONObject().apply {
                put("version", 2)
                put("appVersion", BuildConfig.VERSION_NAME)
                put("createdAt", System.currentTimeMillis())
                put("account", JSONObject().apply {
                    put("ownerName", accountSnapshot.ownerName)
                    put("ownerContact", accountSnapshot.ownerContact)
                    put("pinHash", accountSnapshot.pinHash)
                    put("pinSalt", accountSnapshot.pinSalt)
                    put("pinLength", accountSnapshot.pinLength)
                    put("recoveryQuestionIndex", accountSnapshot.recoveryQuestionIndex)
                    put("recoveryHash", accountSnapshot.recoveryHash)
                    put("recoverySalt", accountSnapshot.recoverySalt)
                    put("languageCode", accountSnapshot.languageCode)
                    put("backupGmailAddress", accountSnapshot.backupGmailAddress)
                    put("githubRepoSlug", accountSnapshot.githubRepoSlug)
                    put("useBsForBirthdays", accountSnapshot.useBsForBirthdays)
                    put("biometricEnabled", accountSnapshot.biometricEnabled)
                    put("autoLockSeconds", accountSnapshot.autoLockSeconds)
                    put("expiryNotificationsEnabled", accountSnapshot.expiryNotificationsEnabled)
                    put("birthdayNotificationsEnabled", accountSnapshot.birthdayNotificationsEnabled)
                    put("autoBackupEnabled", accountSnapshot.autoBackupEnabled)
                    put("intruderSelfieEnabled", accountSnapshot.intruderSelfieEnabled)
                })

                put("members", JSONArray().apply {
                    members.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("fullName", m.fullName)
                            put("profilePhotoEntry", registerFile(m.profilePhotoPath, "member") ?: JSONObject.NULL)
                            put("relationship", m.relationship)
                            put("dobAdIso", m.dobAdIso ?: JSONObject.NULL)
                            put("dobBsIso", m.dobBsIso ?: JSONObject.NULL)
                            put("dobInputMode", m.dobInputMode)
                            put("gender", m.gender)
                            put("address", m.address)
                            put("phone", m.phone)
                            put("notes", m.notes)
                            put("createdAt", m.createdAt)
                        })
                    }
                })

                put("customCategories", JSONArray().apply {
                    categories.filter { it.isCustom }.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("key", c.key)
                            put("nameEn", c.nameEn)
                            put("nameNe", c.nameNe)
                            put("iconKey", c.iconKey)
                            put("sortOrder", c.sortOrder)
                        })
                    }
                })

                put("documents", JSONArray().apply {
                    documents.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("memberId", d.memberId ?: JSONObject.NULL)
                            put("categoryId", d.categoryId)
                            put("name", d.name)
                            put("documentNumber", d.documentNumber)
                            put("issueDateAdIso", d.issueDateAdIso ?: JSONObject.NULL)
                            put("issueDateBsIso", d.issueDateBsIso ?: JSONObject.NULL)
                            put("expiryDateAdIso", d.expiryDateAdIso ?: JSONObject.NULL)
                            put("expiryDateBsIso", d.expiryDateBsIso ?: JSONObject.NULL)
                            put("issuingAuthority", d.issuingAuthority)
                            put("frontImageEntry", registerFile(d.frontImagePath, "front") ?: JSONObject.NULL)
                            put("backImageEntry", registerFile(d.backImagePath, "back") ?: JSONObject.NULL)
                            put("pdfEntry", registerFile(d.pdfPath, "pdf") ?: JSONObject.NULL)
                            put("ocrText", d.ocrText)
                            put("notes", d.notes)
                            put("createdAt", d.createdAt)
                            put("updatedAt", d.updatedAt)
                        })
                    }
                })

                put("importantDates", JSONArray().apply {
                    dates.forEach { dt ->
                        put(JSONObject().apply {
                            put("id", dt.id)
                            put("title", dt.title)
                            put("dateAdIso", dt.dateAdIso)
                            put("dateBsIso", dt.dateBsIso ?: JSONObject.NULL)
                            put("note", dt.note)
                            put("isYearlyRecurring", dt.isYearlyRecurring)
                            put("createdAt", dt.createdAt)
                        })
                    }
                })
            }

            val jsonBytes = rootJson.toString().toByteArray(Charsets.UTF_8)
            val dataChecksum = CryptoVault.sha256Hex(jsonBytes)

            ZipOutputStream(zipBuffer).use { zos ->
                zos.putNextEntry(ZipEntry("data.json"))
                zos.write(jsonBytes)
                zos.closeEntry()

                val manifest = JSONObject().apply {
                    put("dataSha256", dataChecksum)
                    put("fileCount", filesMap.size)
                }
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                filesMap.forEach { (entryName, file) ->
                    zos.putNextEntry(ZipEntry(entryName))
                    file.inputStream().use { input -> input.copyTo(zos) }
                    zos.closeEntry()
                }
            }

            val encrypted = CryptoVault.encryptWithPassword(zipBuffer.toByteArray(), password)
            val fileName = generateBackupFileName()
            val outDir = File(context.cacheDir, "backups").apply { mkdirs() }
            val outFile = destinationFile ?: File(outDir, fileName)
            outFile.writeBytes(encrypted)
            val archiveSha = CryptoVault.sha256Hex(outFile)
            val location = destinationFile?.absolutePath ?: outFile.name
            preferences.setLastBackupInfo(System.currentTimeMillis(), archiveSha, location)

            BackupResult(
                file = outFile,
                sha256Checksum = archiveSha,
                memberCount = members.size,
                documentCount = documents.size,
                filesIncluded = filesMap.size,
                displayLocation = location
            )
        }

    /**
     * Saves a password-encrypted .nvault backup into the user-visible public folder
     * Downloads/NepaliFamilyDocuments/ (via zero-permission MediaStore on Android 10+)
     * so the backup survives app uninstall, reinstall, and APK updates.
     * Also keeps a shareable copy in cacheDir/backups/ for Gmail / Share Sheet attachments.
     */
    suspend fun saveBackupToDownloads(password: String): BackupResult =
        withContext(Dispatchers.IO) {
            val fileName = generateBackupFileName()
            val base = createEncryptedBackup(password, File(File(context.cacheDir, "backups").apply { mkdirs() }, fileName))
            val encryptedBytes = base.file.readBytes()

            var savedUri: Uri? = null
            var displayLocation = "Downloads/$BACKUP_FOLDER_NAME/$fileName"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$BACKUP_FOLDER_NAME")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull()
                if (uri != null) {
                    val wrote = runCatching {
                        resolver.openOutputStream(uri)?.use { out ->
                            out.write(encryptedBytes)
                            out.flush()
                        } != null
                    }.getOrDefault(false)
                    if (wrote) {
                        val doneValues = ContentValues().apply {
                            put(MediaStore.Downloads.IS_PENDING, 0)
                        }
                        runCatching { resolver.update(uri, doneValues, null, null) }
                        savedUri = uri
                        displayLocation = "Downloads/$BACKUP_FOLDER_NAME/$fileName"
                    } else {
                        runCatching { resolver.delete(uri, null, null) }
                    }
                }
            }

            if (savedUri == null) {
                val fallbackDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                    BACKUP_FOLDER_NAME
                ).apply { mkdirs() }
                val fallbackFile = File(fallbackDir, fileName)
                fallbackFile.writeBytes(encryptedBytes)
                savedUri = Uri.fromFile(fallbackFile)
                displayLocation = if (fallbackFile.absolutePath.contains("Android/data")) {
                    "App Storage/$BACKUP_FOLDER_NAME/$fileName"
                } else {
                    "Downloads/$BACKUP_FOLDER_NAME/$fileName"
                }
            }

            preferences.setLastBackupInfo(System.currentTimeMillis(), base.sha256Checksum, displayLocation)
            pruneOldCacheBackups(keepFileName = base.file.name)
            base.copy(displayLocation = displayLocation, savedUri = savedUri)
        }

    /**
     * Writes an encrypted .nvault backup directly to a user-selected SAF URI
     * (e.g., Google Drive linked to the user's Gmail account, SD card, or any folder).
     */
    suspend fun createEncryptedBackupToUri(uri: Uri, password: String): BackupResult =
        withContext(Dispatchers.IO) {
            val fileName = generateBackupFileName()
            val base = createEncryptedBackup(password, File(File(context.cacheDir, "backups").apply { mkdirs() }, fileName))
            val encryptedBytes = base.file.readBytes()

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encryptedBytes)
                out.flush()
            } ?: error("Unable to write backup to the selected location.")

            val resolvedName = resolveDisplayName(uri) ?: fileName
            val location = "Google Drive / Selected Folder: $resolvedName"
            preferences.setLastBackupInfo(System.currentTimeMillis(), base.sha256Checksum, location)
            pruneOldCacheBackups(keepFileName = base.file.name)
            base.copy(displayLocation = location, savedUri = uri)
        }

    private fun pruneOldCacheBackups(keepFileName: String) {
        runCatching {
            val dir = File(context.cacheDir, "backups")
            if (!dir.exists() || !dir.isDirectory) return
            dir.listFiles { f -> f.isFile && f.name != keepFileName && f.name.endsWith(".nvault", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(1) // keep latest 1 extra fallback copy alongside current keepFileName
                ?.forEach { it.delete() }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    companion object {
        const val BACKUP_FOLDER_NAME = "NepaliFamilyDocuments"

        fun generateBackupFileName(timestampMs: Long = System.currentTimeMillis()): String {
            val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date(timestampMs))
            return "NepaliFamilyDocs_$stamp.nvault"
        }
    }

    /** Creates an automatic local unencrypted-password snapshot inside private app storage protected by Android sandbox + Keystore-wrapped random token */
    suspend fun runAutoLocalBackup(): File? = withContext(Dispatchers.IO) {
        try {
            val members = repository.getAllMembersOnce()
            val documents = repository.getAllDocumentsOnce()
            val dates = repository.getAllImportantDatesOnce()
            val categories = repository.getAllCategoriesOnce().filter { it.isCustom }

            val json = JSONObject().apply {
                put("savedAt", System.currentTimeMillis())
                put("memberCount", members.size)
                put("documentCount", documents.size)
                put("dateCount", dates.size)
                put("customCategoryCount", categories.size)
            }
            val raw = json.toString()
            val sealed = CryptoVault.encryptTextLocal(raw)
            val target = File(repository.autoBackupDir, "latest_snapshot.meta")
            target.writeText(sealed, Charsets.UTF_8)
            preferences.setLastBackupInfo(System.currentTimeMillis(), CryptoVault.sha256Hex(raw.toByteArray()))
            target
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Zero-permission discovery of readable local .nvault backup files so the Login / Setup
     * screen can automatically detect existing backups on the phone.
     */
    suspend fun discoverLocalBackups(): List<DiscoveredBackup> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, DiscoveredBackup>()

        // 1. Public Downloads/NepaliFamilyDocuments via MediaStore (Android 10+, zero permission)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val projection = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE,
                    MediaStore.Downloads.DATE_MODIFIED,
                    MediaStore.Downloads.RELATIVE_PATH
                )
                val selection = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
                val selectionArgs = arrayOf("%.nvault")
                val sortOrder = "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                context.contentResolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)
                    val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.RELATIVE_PATH)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val size = cursor.getLong(sizeCol)
                        if (size <= 0L) continue
                        val modSec = cursor.getLong(modCol)
                        val relPath = cursor.getString(pathCol).orEmpty().trimEnd('/')
                        val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                        // Verify readability before surfacing in auto-restore banner
                        val readable = runCatching {
                            context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } ?: false
                        }.getOrDefault(false)
                        if (readable && !found.containsKey(name)) {
                            found[name] = DiscoveredBackup(
                                displayName = name,
                                uri = uri,
                                sizeBytes = size,
                                modifiedAtMs = if (modSec > 10_000_000_000L) modSec else modSec * 1000L,
                                locationLabel = relPath.ifBlank { "Downloads/$BACKUP_FOLDER_NAME" }
                            )
                        }
                    }
                }
            }
        }

        // 2. App-external Downloads/NepaliFamilyDocuments & cache backups fallback
        val fallbackDirs = listOfNotNull(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, BACKUP_FOLDER_NAME) },
            File(context.cacheDir, "backups")
        )
        fallbackDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles { f -> f.isFile && f.name.endsWith(".nvault", ignoreCase = true) && f.length() > 0L }
                    ?.sortedByDescending { it.lastModified() }
                    ?.forEach { file ->
                        if (!found.containsKey(file.name)) {
                            found[file.name] = DiscoveredBackup(
                                displayName = file.name,
                                uri = Uri.fromFile(file),
                                sizeBytes = file.length(),
                                modifiedAtMs = file.lastModified(),
                                locationLabel = "Phone Backup"
                            )
                        }
                    }
            }
        }

        found.values.sortedByDescending { it.modifiedAtMs }
    }

    private fun decryptWithPasswordFallback(bytes: ByteArray, password: String): ByteArray {
        val candidates = linkedSetOf<String>()
        if (password.isNotEmpty()) candidates.add(password)
        val trimmed = password.trim()
        if (trimmed.isNotEmpty()) candidates.add(trimmed)
        val ascii = com.example.util.NepaliCalendar.toAsciiDigits(password)
        if (ascii.isNotEmpty()) candidates.add(ascii)
        val asciiTrimmed = com.example.util.NepaliCalendar.toAsciiDigits(trimmed)
        if (asciiTrimmed.isNotEmpty()) candidates.add(asciiTrimmed)

        var lastAuthError: javax.crypto.AEADBadTagException? = null
        for (candidate in candidates) {
            try {
                return CryptoVault.decryptWithPassword(bytes, candidate)
            } catch (e: javax.crypto.AEADBadTagException) {
                lastAuthError = e
            }
        }
        throw lastAuthError ?: javax.crypto.AEADBadTagException("Authentication failed")
    }

    suspend fun verifyBackupFile(uri: Uri, password: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (password.isEmpty()) return@withContext false
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext false
            val plainZip = decryptWithPasswordFallback(bytes, password)
            val entries = readZipEntries(plainZip)
            val dataBytes = entries["data.json"] ?: return@withContext false
            val manifestBytes = entries["manifest.json"] ?: return@withContext false
            val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
            val expectedSha = manifest.optString("dataSha256", "")
            CryptoVault.sha256Hex(dataBytes) == expectedSha
        } catch (_: Exception) {
            false
        }
    }

    suspend fun restoreFromBackup(uri: Uri, password: String): RestoreResult = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read backup file.")
        restoreFromEncryptedBytes(bytes, password)
    }

    suspend fun restoreFromEncryptedBytes(bytes: ByteArray, password: String): RestoreResult =
        withContext(Dispatchers.IO) {
            require(password.isNotEmpty()) { "Backup password is required." }
            val plainZip = try {
                decryptWithPasswordFallback(bytes, password)
            } catch (e: javax.crypto.AEADBadTagException) {
                throw SecurityException("Wrong backup password. Please enter the exact password used when creating this backup.", e)
            } catch (e: java.security.GeneralSecurityException) {
                throw SecurityException("Wrong backup password or unreadable backup file.", e)
            }
            val entries = readZipEntries(plainZip)
            val dataBytes = entries["data.json"] ?: error("Corrupt backup: missing data.json")
            val manifestBytes = entries["manifest.json"] ?: error("Corrupt backup: missing manifest.json")
            val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
            val expectedSha = manifest.optString("dataSha256", "")
            require(CryptoVault.sha256Hex(dataBytes) == expectedSha) {
                "Backup verification failed: SHA-256 mismatch."
            }

            var filesRestored = 0
            fun writeEntryToVault(entryName: String?, isPdf: Boolean): String? {
                if (entryName.isNullOrBlank() || entryName == "null") return null
                // Strict path confinement check
                if (!entryName.startsWith("files/") || entryName.contains("..")) return null
                val data = entries[entryName] ?: return null
                val dest = if (isPdf) repository.newVaultPdfFile("restored") else repository.newVaultImageFile("restored")
                dest.writeBytes(data)
                filesRestored++
                return dest.absolutePath
            }

            val root = JSONObject(String(dataBytes, Charsets.UTF_8))
            val createdAt = root.optLong("createdAt", System.currentTimeMillis())

            val membersArr = root.optJSONArray("members") ?: JSONArray()
            val members = buildList {
                for (i in 0 until membersArr.length()) {
                    val o = membersArr.getJSONObject(i)
                    val photoEntry = if (o.isNull("profilePhotoEntry")) null else o.optString("profilePhotoEntry")
                    add(
                        FamilyMemberEntity(
                            id = o.getLong("id"),
                            fullName = o.getString("fullName"),
                            profilePhotoPath = writeEntryToVault(photoEntry, false),
                            relationship = o.optString("relationship", "Other"),
                            dobAdIso = if (o.isNull("dobAdIso")) null else o.optString("dobAdIso"),
                            dobBsIso = if (o.isNull("dobBsIso")) null else o.optString("dobBsIso"),
                            dobInputMode = o.optString("dobInputMode", "BS"),
                            gender = o.optString("gender", "Male"),
                            address = o.optString("address", ""),
                            phone = o.optString("phone", ""),
                            notes = o.optString("notes", ""),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val catArr = root.optJSONArray("customCategories") ?: JSONArray()
            val customCategories = buildList {
                for (i in 0 until catArr.length()) {
                    val o = catArr.getJSONObject(i)
                    add(
                        DocumentCategoryEntity(
                            id = o.getLong("id"),
                            key = o.getString("key"),
                            nameEn = o.getString("nameEn"),
                            nameNe = o.optString("nameNe", o.getString("nameEn")),
                            iconKey = o.optString("iconKey", "folder_special"),
                            isCustom = true,
                            sortOrder = o.optInt("sortOrder", 100)
                        )
                    )
                }
            }

            val docsArr = root.optJSONArray("documents") ?: JSONArray()
            val documents = buildList {
                for (i in 0 until docsArr.length()) {
                    val o = docsArr.getJSONObject(i)
                    val frontEntry = if (o.isNull("frontImageEntry")) null else o.optString("frontImageEntry")
                    val backEntry = if (o.isNull("backImageEntry")) null else o.optString("backImageEntry")
                    val pdfEntry = if (o.isNull("pdfEntry")) null else o.optString("pdfEntry")
                    add(
                        DocumentEntity(
                            id = o.getLong("id"),
                            memberId = if (o.isNull("memberId")) null else o.optLong("memberId"),
                            categoryId = o.getLong("categoryId"),
                            name = o.getString("name"),
                            documentNumber = o.optString("documentNumber", ""),
                            issueDateAdIso = if (o.isNull("issueDateAdIso")) null else o.optString("issueDateAdIso"),
                            issueDateBsIso = if (o.isNull("issueDateBsIso")) null else o.optString("issueDateBsIso"),
                            expiryDateAdIso = if (o.isNull("expiryDateAdIso")) null else o.optString("expiryDateAdIso"),
                            expiryDateBsIso = if (o.isNull("expiryDateBsIso")) null else o.optString("expiryDateBsIso"),
                            issuingAuthority = o.optString("issuingAuthority", ""),
                            frontImagePath = writeEntryToVault(frontEntry, false),
                            backImagePath = writeEntryToVault(backEntry, false),
                            pdfPath = writeEntryToVault(pdfEntry, true),
                            ocrText = o.optString("ocrText", ""),
                            notes = o.optString("notes", ""),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val datesArr = root.optJSONArray("importantDates") ?: JSONArray()
            val dates = buildList {
                for (i in 0 until datesArr.length()) {
                    val o = datesArr.getJSONObject(i)
                    add(
                        ImportantDateEntity(
                            id = o.getLong("id"),
                            title = o.getString("title"),
                            dateAdIso = o.getString("dateAdIso"),
                            dateBsIso = if (o.isNull("dateBsIso")) null else o.optString("dateBsIso"),
                            note = o.optString("note", ""),
                            isYearlyRecurring = o.optBoolean("isYearlyRecurring", true),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            repository.replaceAllFromRestore(members, customCategories, documents, dates)

            var accountRestored = false
            var restoredOwnerName = ""
            val accountObj = root.optJSONObject("account")
            if (accountObj != null) {
                val snapshot = AccountBackupSnapshot(
                    ownerName = accountObj.optString("ownerName", ""),
                    ownerContact = accountObj.optString("ownerContact", ""),
                    pinHash = accountObj.optString("pinHash", ""),
                    pinSalt = accountObj.optString("pinSalt", ""),
                    pinLength = accountObj.optInt("pinLength", 0),
                    recoveryQuestionIndex = accountObj.optInt("recoveryQuestionIndex", 0),
                    recoveryHash = accountObj.optString("recoveryHash", ""),
                    recoverySalt = accountObj.optString("recoverySalt", ""),
                    languageCode = accountObj.optString("languageCode", "en"),
                    backupGmailAddress = accountObj.optString("backupGmailAddress", ""),
                    githubRepoSlug = accountObj.optString("githubRepoSlug", ""),
                    useBsForBirthdays = accountObj.optBoolean("useBsForBirthdays", true),
                    biometricEnabled = accountObj.optBoolean("biometricEnabled", false),
                    autoLockSeconds = accountObj.optInt("autoLockSeconds", 60),
                    expiryNotificationsEnabled = accountObj.optBoolean("expiryNotificationsEnabled", true),
                    birthdayNotificationsEnabled = accountObj.optBoolean("birthdayNotificationsEnabled", true),
                    autoBackupEnabled = accountObj.optBoolean("autoBackupEnabled", true),
                    intruderSelfieEnabled = accountObj.optBoolean("intruderSelfieEnabled", true)
                )
                preferences.restoreAccountSnapshot(snapshot)
                accountRestored = snapshot.hasPin
                restoredOwnerName = snapshot.ownerName
            }

            RestoreResult(
                memberCount = members.size,
                documentCount = documents.size,
                filesRestored = filesRestored,
                backupCreatedAt = createdAt,
                accountRestored = accountRestored,
                restoredOwnerName = restoredOwnerName
            )
        }

    private fun readZipEntries(zipBytes: ByteArray): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            var totalBytes = 0L
            val maxTotal = 150L * 1024 * 1024 // 150 MB zip-bomb safety cap
            while (entry != null) {
                if (!entry.isDirectory && !entry.name.contains("..")) {
                    val bos = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (zis.read(buffer).also { read = it } != -1) {
                        totalBytes += read
                        require(totalBytes <= maxTotal) { "Archive exceeds safe extraction limit." }
                        bos.write(buffer, 0, read)
                    }
                    map[entry.name] = bos.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }
}
