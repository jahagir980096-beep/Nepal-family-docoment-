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
import com.example.scanner.OfflineOcrEngine
import com.example.security.BackupManager
import com.example.security.CryptoVault
import com.example.util.ShareHelper
import kotlinx.coroutines.flow.first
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

    @Test
    fun `passport ocr extracts essential mrz fields and drops boilerplate`() {
        val noisyRaw = """
            GOVERNMENT OF NEPAL
            MINISTRY OF FOREIGN AFFAIRS
            This passport is the property of the Government of Nepal
            Type / प्रकार P  Country Code NPL
            Signature of bearer
            P<NPLSHRESTHA<<RAMESH<<<<<<<<<<<<<<<<<<<<<<<
            PA12345678NPL9505104M320101827017200112<<<04
        """.trimIndent()

        val cleaned = OfflineOcrEngine.extractEssentialPassportText(noisyRaw, side = "FRONT")
        assertTrue("Expected passport number", cleaned.contains("PA1234567"))
        assertTrue("Expected holder name", cleaned.contains("RAMESH") && cleaned.contains("SHRESTHA"))
        assertTrue("Expected DOB", cleaned.contains("1995-05-10"))
        assertTrue("Expected Expiry", cleaned.contains("2032-01-01"))
        assertFalse("Should strip legal boilerplate", cleaned.lowercase().contains("property of"))
    }

    @Test
    fun `dual side ocr merge keeps front and back separately`() {
        val withFront = OfflineOcrEngine.mergeSideOcrText(
            existingText = "",
            side = "FRONT",
            newSideText = "नागरिकता नं: 27-01-72-00112\nनाम: रमेश श्रेष्ठ",
            isDoubleSided = true,
            categoryKey = "citizenship"
        )
        val withBoth = OfflineOcrEngine.mergeSideOcrText(
            existingText = withFront,
            side = "BACK",
            newSideText = "Permanent Address: Kathmandu-10",
            isDoubleSided = true,
            categoryKey = "citizenship"
        )
        val sections = OfflineOcrEngine.parseSideOcrSections(withBoth)
        assertTrue(sections.hasLabeledSections)
        assertTrue("Front preserved", sections.frontText.contains("27-01-72-00112"))
        assertTrue("Back preserved", sections.backText.contains("Kathmandu-10"))

        val updatedFront = OfflineOcrEngine.mergeSideOcrText(
            existingText = withBoth,
            side = "FRONT",
            newSideText = "नाम: रमेश बहादुर श्रेष्ठ",
            isDoubleSided = true,
            categoryKey = "citizenship"
        )
        val sectionsAfter = OfflineOcrEngine.parseSideOcrSections(updatedFront)
        assertTrue("Front updated", sectionsAfter.frontText.contains("बहादुर"))
        assertTrue("Back still preserved after front rescan", sectionsAfter.backText.contains("Kathmandu-10"))
    }

    @Test
    fun `share filename sanitizer handles slashes and nepali text`() {
        assertEquals("नागरिकता_रमेश", ShareHelper.sanitizeFileName("नागरिकता / रमेश"))
        assertEquals("doc_12_34", ShareHelper.sanitizeFileName("doc:12*34?"))
        assertEquals("document", ShareHelper.sanitizeFileName("   ///   "))
    }

    @Test
    fun `security preferences persists exact 4 6 and 8 digit pin lengths`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPreferences(context)

        for (pin in listOf("1234", "123456", "12345678")) {
            prefs.savePin(pin)
            val state = prefs.settingsFlow.first()
            assertEquals("Expected pinLength ${pin.length}", pin.length, state.pinLength)
            assertTrue("Expected PIN verification to pass for ${pin.length} digits", prefs.verifyPin(pin))
            assertFalse(prefs.verifyPin("0".repeat(pin.length)))
        }
    }

    @Test
    fun `backup saves visible location and gmail preference without overwriting path on auto backup`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db)
            val prefs = SecurityPreferences(context)
            val backupManager = BackupManager(context, repo, prefs)
            repo.ensureCategoriesSeeded()

            prefs.setBackupGmailAddress("family.backup@gmail.com")
            val saved = backupManager.saveBackupToDownloads("VaultPass123!")
            assertTrue("Expected NepaliFamilyDocuments folder in location", saved.displayLocation.contains("NepaliFamilyDocuments"))
            assertTrue("Expected .nvault extension", saved.displayLocation.endsWith(".nvault"))

            // Auto snapshot must not erase the visible backup path
            backupManager.runAutoLocalBackup()
            val state = prefs.settingsFlow.first()
            assertEquals("family.backup@gmail.com", state.backupGmailAddress)
            assertEquals(saved.displayLocation, state.lastBackupPath)
            saved.file.delete()
        } finally {
            db.close()
        }
    }

    @Test
    fun `update downloader validates github urls and handles open safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(
            com.example.util.AppUpdateDownloader.isAllowedDownloadUrl(
                "https://github.com/jahagir980096-beep/Nepal-family-docoment-/releases/download/v1.0.3/NepaliFamilyDocuments-v1.0.3.apk"
            )
        )
        assertFalse(
            com.example.util.AppUpdateDownloader.isAllowedDownloadUrl("http://example.com/malicious.apk")
        )
        assertFalse(
            com.example.util.AppUpdateDownloader.openReleaseInBrowser(context, "http://example.com/bad.apk")
        )
        // Without registered external handlers in Robolectric sandbox, returns FAILED cleanly instead of crashing
        val result = com.example.util.AppUpdateDownloader.openDownloadedApk(
            context = context,
            downloadId = 1L,
            fileName = "NepaliFamilyDocuments-v1.0.3.apk",
            fallbackReleaseUrl = ""
        )
        assertEquals(com.example.util.OpenUpdateResult.FAILED, result)
    }
}
