package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.DefaultCategories
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.ImportantDateEntity
import com.example.data.local.VaultDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class VaultRepository(
    private val context: Context,
    private val database: VaultDatabase
) {
    private val dao = database.vaultDao()

    val membersFlow: Flow<List<FamilyMemberEntity>> = dao.observeMembers()
    val categoriesFlow: Flow<List<DocumentCategoryEntity>> = dao.observeCategories()
    val documentsFlow: Flow<List<DocumentEntity>> = dao.observeDocuments()
    val importantDatesFlow: Flow<List<ImportantDateEntity>> = dao.observeImportantDates()

    val vaultDocsDir: File by lazy {
        File(context.filesDir, "vault_docs").apply { mkdirs() }
    }
    val vaultPdfsDir: File by lazy {
        File(context.filesDir, "vault_pdfs").apply { mkdirs() }
    }
    val autoBackupDir: File by lazy {
        File(context.filesDir, "auto_backups").apply { mkdirs() }
    }

    private val seedMutex = Mutex()

    @Volatile
    private var categoriesVerified = false

    suspend fun ensureCategoriesSeeded() = withContext(Dispatchers.IO) {
        if (categoriesVerified) return@withContext
        seedMutex.withLock {
            if (categoriesVerified) return@withContext
            val snapshot = dao.getAllCategoriesOnce()
            val defaults = snapshot.filter { !it.isCustom }
            val groupedDefaults = defaults.groupBy { it.key }
            val hasDuplicates = groupedDefaults.values.any { it.size > 1 }
            val existingKeys = groupedDefaults.keys
            val hasMissing = DefaultCategories.seed.any { it.key !in existingKeys }

            if (!hasDuplicates && !hasMissing) {
                categoriesVerified = true
                return@withContext
            }

            database.withTransaction {
                val all = dao.getAllCategoriesOnce()
                // Safely deduplicate any duplicate default categories created by prior race conditions
                val grouped = all.filter { !it.isCustom }.groupBy { it.key }
                grouped.forEach { (_, entries) ->
                    if (entries.size > 1) {
                        val keeper = entries.minBy { it.id }
                        entries.filter { it.id != keeper.id }.forEach { dup ->
                            dao.remapDocumentCategory(oldCategoryId = dup.id, newCategoryId = keeper.id)
                            dao.deleteCategory(dup)
                        }
                    }
                }
                val keysAfter = dao.getAllCategoriesOnce().map { it.key }.toSet()
                val missing = DefaultCategories.seed.filter { it.key !in keysAfter }
                if (missing.isNotEmpty()) {
                    dao.insertCategories(missing)
                }
            }
            categoriesVerified = true
        }
    }

    // Family Members
    suspend fun getAllMembersOnce(): List<FamilyMemberEntity> = dao.getAllMembersOnce()

    suspend fun saveMember(member: FamilyMemberEntity): Long = withContext(Dispatchers.IO) {
        if (member.id == 0L) {
            dao.insertMember(member)
        } else {
            dao.updateMember(member)
            member.id
        }
    }

    suspend fun deleteMember(member: FamilyMemberEntity) = withContext(Dispatchers.IO) {
        member.profilePhotoPath?.let { deleteSafeFile(it) }
        dao.deleteMember(member)
    }

    // Categories
    suspend fun getAllCategoriesOnce(): List<DocumentCategoryEntity> = dao.getAllCategoriesOnce()

    suspend fun addCustomCategory(nameEn: String, nameNe: String): Long = withContext(Dispatchers.IO) {
        val cleanEn = nameEn.trim()
        val cleanNe = nameNe.trim().ifBlank { cleanEn }
        val key = "custom_${System.currentTimeMillis()}"
        dao.insertCategory(
            DocumentCategoryEntity(
                key = key,
                nameEn = cleanEn,
                nameNe = cleanNe,
                iconKey = "folder_special",
                isCustom = true,
                sortOrder = 100
            )
        )
    }

    // Documents
    suspend fun getAllDocumentsOnce(): List<DocumentEntity> = dao.getAllDocumentsOnce()

    suspend fun getDocumentById(id: Long): DocumentEntity? = dao.getDocumentById(id)

    suspend fun saveDocument(doc: DocumentEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (doc.id == 0L) {
            dao.insertDocument(doc.copy(createdAt = now, updatedAt = now))
        } else {
            dao.updateDocument(doc.copy(updatedAt = now))
            doc.id
        }
    }

    suspend fun deleteDocument(doc: DocumentEntity) = withContext(Dispatchers.IO) {
        doc.frontImagePath?.let { deleteSafeFile(it) }
        doc.backImagePath?.let { deleteSafeFile(it) }
        doc.pdfPath?.let { deleteSafeFile(it) }
        dao.deleteDocument(doc)
    }

    // Important Dates
    suspend fun getAllImportantDatesOnce(): List<ImportantDateEntity> = dao.getAllImportantDatesOnce()

    suspend fun addImportantDate(date: ImportantDateEntity): Long = withContext(Dispatchers.IO) {
        dao.insertImportantDate(date)
    }

    suspend fun deleteImportantDate(date: ImportantDateEntity) = withContext(Dispatchers.IO) {
        dao.deleteImportantDate(date)
    }

    // Safe local file import helpers
    suspend fun importUriToVault(uri: Uri, targetDir: File, extension: String, prefix: String): String =
        withContext(Dispatchers.IO) {
            val file = File(targetDir, "${prefix}_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected file")
            file.absolutePath
        }

    fun newVaultImageFile(prefix: String = "doc"): File =
        File(vaultDocsDir, "${prefix}_${UUID.randomUUID()}.jpg")

    fun newVaultPdfFile(prefix: String = "doc"): File =
        File(vaultPdfsDir, "${prefix}_${UUID.randomUUID()}.pdf")

    fun deleteSafeFile(path: String) {
        try {
            val baseDir = context.filesDir.canonicalFile
            val target = File(path).canonicalFile
            if (target.path.startsWith(baseDir.path + File.separator) && target.exists()) {
                target.delete()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun calculateStorageUsedBytes(): Long = withContext(Dispatchers.IO) {
        fun dirSize(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        val dbFile = context.getDatabasePath("nepali_family_vault.db")
        val dbSize = if (dbFile.exists()) dbFile.length() else 0L
        val intruderDir = com.example.security.IntruderAlertManager.intruderDir(context)
        dbSize + dirSize(vaultDocsDir) + dirSize(vaultPdfsDir) + dirSize(autoBackupDir) + dirSize(intruderDir)
    }

    suspend fun replaceAllFromRestore(
        members: List<FamilyMemberEntity>,
        customCategories: List<DocumentCategoryEntity>,
        documents: List<DocumentEntity>,
        importantDates: List<ImportantDateEntity>
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            dao.clearDocuments()
            dao.clearMembers()
            dao.clearImportantDates()
            dao.clearCustomCategories()
            val existingKeys = dao.getAllCategoriesOnce().map { it.key }.toSet()
            val missing = DefaultCategories.seed.filter { it.key !in existingKeys }
            if (missing.isNotEmpty()) {
                dao.insertCategories(missing)
            }
            customCategories.forEach { dao.insertCategory(it) }
            members.forEach { dao.insertMember(it) }
            documents.forEach { dao.insertDocument(it) }
            importantDates.forEach { dao.insertImportantDate(it) }
        }
    }
}
