package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DefaultCategories
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.SecurityPreferences
import com.example.data.local.VaultDatabase
import com.example.data.repository.VaultRepository
import com.example.security.BackupManager
import com.example.security.CryptoVault
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Nepali Family Documents", appName)
    }

    @Test
    fun `pin hashing is salted and verifies accurately`() {
        val salt1 = CryptoVault.generateSalt()
        val salt2 = CryptoVault.generateSalt()
        val hash1 = CryptoVault.hashSecret("123456", salt1)
        val hash2 = CryptoVault.hashSecret("123456", salt2)

        assertTrue("Hash should not equal plaintext PIN", hash1 != "123456")
        assertTrue("Salted hashes should differ", hash1 != hash2)
        assertTrue(
            CryptoVault.verifySecret("123456", CryptoVault.encodeBase64(salt1), hash1)
        )
        assertFalse(
            CryptoVault.verifySecret("000000", CryptoVault.encodeBase64(salt1), hash1)
        )
    }

    @Test
    fun `encrypted backup exports verifies and restores room database`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db)
            val prefs = SecurityPreferences(context)
            val backupManager = BackupManager(context, repo, prefs)

            repo.ensureCategoriesSeeded()
            assertEquals(DefaultCategories.seed.size, repo.getAllCategoriesOnce().size)
            assertEquals(0, repo.getAllMembersOnce().size)
            assertEquals(0, repo.getAllDocumentsOnce().size)

            val memberId = repo.saveMember(
                FamilyMemberEntity(
                    fullName = "Aarav Thapa",
                    relationship = "Self",
                    dobAdIso = "1995-05-10",
                    dobBsIso = "2052-01-27"
                )
            )
            val catId = repo.getAllCategoriesOnce().first().id
            repo.saveDocument(
                DocumentEntity(
                    memberId = memberId,
                    categoryId = catId,
                    name = "Nepali Citizenship Certificate",
                    documentNumber = "27-01-72-00112",
                    ocrText = "Aarav Thapa 27-01-72-00112"
                )
            )

            val backup = backupManager.createEncryptedBackup("StrongPass99!")
            assertEquals(1, backup.memberCount)
            assertEquals(1, backup.documentCount)

            // Wipe DB and restore from encrypted archive bytes
            repo.replaceAllFromRestore(emptyList(), emptyList(), emptyList(), emptyList())
            assertEquals(0, repo.getAllDocumentsOnce().size)

            val bytes = backup.file.readBytes()
            val restored = backupManager.restoreFromEncryptedBytes(bytes, "StrongPass99!")
            assertEquals(1, restored.memberCount)
            assertEquals(1, restored.documentCount)
            assertEquals("27-01-72-00112", repo.getAllDocumentsOnce().first().documentNumber)
            backup.file.delete()
        } finally {
            db.close()
        }
    }
}
