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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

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

    @Test
    fun `nepali citizenship ocr strips latin gibberish and extracts real name dob issue date and share details`() {
        val rawLatinGarbage = """
            I. U. 4. : o6-0-c3-02\9&l9
            GHRTT:
            XXX
            ferf: y
            HI. 9.Ä: 8CER9/406RG
            HL. 4. Å.: XXX
            HI. fo.: XXX
        """.trimIndent()

        val rawNepaliFront = """
            ना. प्र.नं. : ०६-०१-८३-०१७६७
            जिल्ला प्रशासन कायालय सुनसरी
            नेपाली नागरिकताको प्रमाणपत्र
            नाम,थर:
            जन्मस्थान:;
            नेपाल सरकार
            गह मन्त्रालय
            स्थायी बासस्थान:
            जन्म मिति
            बाबुको नाम,थर:
            ठेगुना
            कस्कनम,थर:
            समिर अहमद
            जिल्ला: सुनसरी
            न.पा.: दुहवी
            प्रदेश: कोशी जिल्ला: सुनसरी
            साल: २०६४ महिना: ०६
            मिकाइल मिया
            दुहवी न.पा., सुनसरी
            मैहरुन खातुन
            दुहवी न.पा.-४ सुनसरी
            पति पत्नीको नाम,थर: XX४
            ठेगाना;
            गते ११
            धस्न सरका
            गहन् ा
            पशाषद
            तसरी हुनर
            जिल् ा
            लिङ्ग: पुरुष
            वडा नं.: ४
            का
            ना. प्र. नं.: ४८६९७/१०६९७
            ना. कि.: वंशज
            ना. प्र. नं. : ०६-०१-७०-०५७८३
            ना. प्र. नं.: XXX
        """.trimIndent()

        val cleanedFront = OfflineOcrEngine.mergeEnglishAndNepali(rawNepaliFront, rawLatinGarbage)
        assertFalse("Must drop Latin gibberish I. U. 4.", cleanedFront.contains("I. U. 4."))
        assertFalse("Must drop European diacritics Ä/Å", cleanedFront.contains("Ä") || cleanedFront.contains("Å"))
        assertFalse("Must drop GHRTT gibberish", cleanedFront.contains("GHRTT"))
        assertFalse("Must drop stamp noise धस्न सरका", cleanedFront.contains("धस्न सरका"))
        assertFalse("Must drop crossed-out XX४", cleanedFront.contains("XX४"))
        assertTrue("Must keep real Nepali name समिर अहमद", cleanedFront.contains("समिर अहमद"))
        assertTrue("Must normalize कार्यालय", cleanedFront.contains("जिल्ला प्रशासन कार्यालय सुनसरी"))

        val rawBack = """
            Citizenship Certificate No.: 06-01-83-01767
            Full Nanme:
            Date of Birth(AD):
            Place of Birth:
            Permanent Address:
            SAMIR AHAMAD
            Year: 2007
            Month: 09
            Day: 28
            District: Sunsari
            Municipality Duhabi
            Province:Koshi District: Sunsari
            Sex: Male
            Ward No.: 4
            प्रमाणपत्र दिने अधिकारीको
            दस्तखतः
            नामः सन्तोष पोखरेल
            दर्जा: प्रशासकीय अधिकृत
            मिति: २०८३-०२-०६
        """.trimIndent()

        val mergedBoth = OfflineOcrEngine.mergeSideOcrText(
            existingText = OfflineOcrEngine.mergeSideOcrText("", "FRONT", cleanedFront, true, "citizenship"),
            side = "BACK",
            newSideText = OfflineOcrEngine.cleanOcrOutput(rawBack, allowLatin = true),
            isDoubleSided = true,
            categoryKey = "citizenship"
        )

        val fields = OfflineOcrEngine.parseSmartFields(mergedBoth)
        assertEquals("06-01-83-01767", fields.documentNumber)
        assertEquals("SAMIR AHAMAD", fields.detectedName)
        assertEquals("समिर अहमद", fields.detectedNameNe)
        assertEquals("2007-09-28", fields.detectedDobAd)
        assertEquals("2064-06-11", fields.detectedDobBs)
        assertEquals("2083-02-06", fields.detectedIssueDate)
        assertEquals("जिल्ला प्रशासन कार्यालय सुनसरी", fields.detectedAuthority)
        assertTrue("Address should contain Duhabi and Sunsari", fields.detectedAddress.orEmpty().contains("Duhabi") && fields.detectedAddress.orEmpty().contains("Sunsari"))

        // Expiry date rules for Nepal documents
        assertFalse("Citizenship never expires", com.example.data.DocumentSideConfig.hasExpiryDate("citizenship"))
        assertFalse("National ID never expires", com.example.data.DocumentSideConfig.hasExpiryDate("national_id"))
        assertFalse("PAN Card never expires", com.example.data.DocumentSideConfig.hasExpiryDate("pan_card"))
        assertFalse("Birth Certificate never expires", com.example.data.DocumentSideConfig.hasExpiryDate("birth_cert"))
        assertFalse("Marriage Certificate never expires", com.example.data.DocumentSideConfig.hasExpiryDate("marriage_cert"))
        assertFalse("Voter ID never expires", com.example.data.DocumentSideConfig.hasExpiryDate("voter_id"))
        assertTrue("Passport expires", com.example.data.DocumentSideConfig.hasExpiryDate("passport"))
        assertTrue("Driving License expires", com.example.data.DocumentSideConfig.hasExpiryDate("driving_license"))
        assertTrue("Visa expires", com.example.data.DocumentSideConfig.hasExpiryDate("visa"))

        // Full details share text must contain Full Name, Citizenship No, DOB, Address, Issue Date, Authority (and NO expiry!)
        val shareText = OfflineOcrEngine.formatDocumentShareText(
            docName = "Nepali Citizenship Certificate",
            categoryKey = "citizenship",
            holderName = null,
            docNumber = fields.documentNumber.orEmpty(),
            issuingAuthority = fields.detectedAuthority.orEmpty(),
            ocrText = mergedBoth,
            hasExpiryDate = false,
            isNepali = false
        )
        assertTrue("Share text must include English name", shareText.contains("SAMIR AHAMAD"))
        assertTrue("Share text must include Nepali name", shareText.contains("समिर अहमद"))
        assertTrue("Share text must include Citizenship No", shareText.contains("06-01-83-01767"))
        assertTrue("Share text must include DOB", shareText.contains("2007") || shareText.contains("2064"))
        assertTrue("Share text must include Issue Date", shareText.contains("2083"))
        assertTrue("Share text must include Authority", shareText.contains("जिल्ला प्रशासन कार्यालय सुनसरी"))
        assertFalse("Share text for Citizenship must NOT contain Expiry", shareText.contains("Expiry Date"))

        // Compact official certificate card layout checks (single-line header, <= 10 compact lines)
        val compactFront = com.example.scanner.CitizenshipCardFormatter.formatFrontCompact(rawNepaliFront)
        val frontLines = compactFront.lines()
        assertTrue("Compact front must start with single-line Nepal Sarkar header", frontLines.first().startsWith("नेपाल सरकार • गृह मन्त्रालय"))
        assertTrue("Compact front should be short and neat (<= 10 lines)", frontLines.size <= 10)
        assertTrue("Compact front keeps holder name", compactFront.contains("समिर अहमद"))
        assertTrue("Compact front keeps father name", compactFront.contains("मिकाइल मिया"))
        assertTrue("Compact front keeps mother name", compactFront.contains("मैहरुन खातुन"))
        assertTrue("Compact front keeps Nepali citizenship number", compactFront.contains("०६-०१-८३-०१७६७"))

        val compactBack = com.example.scanner.CitizenshipCardFormatter.formatBackCompact(rawBack)
        assertTrue("Compact back keeps English name", compactBack.contains("SAMIR AHAMAD"))
        assertTrue("Compact back keeps issue date", compactBack.contains("२०८३-०२-०६"))
        assertTrue("Compact back keeps officer", compactBack.contains("सन्तोष पोखरेल"))
        assertTrue("Compact back is compact (<= 8 lines)", compactBack.lines().size <= 8)

        // Idempotent formatting + round-trip field parsing on compact saved output
        assertEquals(compactFront, com.example.scanner.CitizenshipCardFormatter.formatFrontCompact(compactFront))
        assertEquals(compactBack, com.example.scanner.CitizenshipCardFormatter.formatBackCompact(compactBack))
        val roundTrip = OfflineOcrEngine.parseSmartFields("$compactFront\n\n$compactBack")
        assertEquals("06-01-83-01767", roundTrip.documentNumber)
        assertEquals("SAMIR AHAMAD", roundTrip.detectedName)
        assertEquals("समिर अहमद", roundTrip.detectedNameNe)
        assertTrue("Round-trip gender should include Male", roundTrip.detectedGender.orEmpty().contains("Male"))
        assertEquals("2083-02-06", roundTrip.detectedIssueDate)
        assertEquals("जिल्ला प्रशासन कार्यालय सुनसरी", roundTrip.detectedAuthority)
    }

    @Test
    fun `row merged spatial citizenship ocr never bleeds Day Month or Ward into name or address`() {
        val tiltedBack = """
            Citizenship Certificate No.: 06-01-83-01767 Sex: Male
            Full Name: SAMIR AHAMAD Date of Birth(AD): Year: 2007
            District: Sunsari Month: 09
            Municipality: Duhabi Day: 28
            Province: Koshi Ward No.: 4
            प्रमाणपत्र दिने अधिकारीको विवरण
            नाम: सन्तोष पोखरेल दर्जा: प्रशासकीय अधिकृत मिति: २०८३-०२-०६
        """.trimIndent()

        val tiltedFront = """
            नेपाल सरकार गृह मन्त्रालय जिल्ला प्रशासन कार्यालय सुनसरी
            नेपाली नागरिकताको प्रमाणपत्र
            ना.प्र.नं.: ०६-०१-८३-०१७६७ ना.कि.: वंशज
            नाम, थर: समिर अहमद लिङ्ग: पुरुष
            जन्मस्थान: जिल्ला: सुनसरी न.पा.: दुहवी वडा नं.: ४
            स्थायी बासस्थान: प्रदेश: कोशी जिल्ला: सुनसरी न.पा.: दुहवी वडा नं.: ४
            जन्म मिति: साल: २०६४ महिना: ०६ गते: ११
            बाबुको नाम, थर: मिकाइल मिया ठेगाना: दुहवी न.पा., सुनसरी
            आमाको नाम, थर: मैहरुन खातुन ठेगाना: दुहवी न.पा.-४ सुनसरी
        """.trimIndent()

        val parsedBack = OfflineOcrEngine.parseSmartFields(tiltedBack)
        assertEquals("SAMIR AHAMAD", parsedBack.detectedName)
        assertEquals("Male", parsedBack.detectedGender)
        assertEquals("2007-09-28", parsedBack.detectedDobAd)
        assertEquals("Duhabi-4, Sunsari, Koshi", parsedBack.detectedAddress)
        assertFalse("Must not contain Day in address", parsedBack.detectedAddress.orEmpty().contains("Day"))
        assertFalse("Must not contain Month in address", parsedBack.detectedAddress.orEmpty().contains("Month"))

        val compactBack = com.example.scanner.CitizenshipCardFormatter.formatBackCompact(tiltedBack)
        assertTrue("Compact back has full name", compactBack.contains("Full Name: SAMIR AHAMAD"))
        assertTrue("Compact back has clean address", compactBack.contains("Permanent Address: Duhabi-4, Sunsari, Koshi"))
        assertTrue("Compact back has officer name & rank", compactBack.contains("अधिकारी: सन्तोष पोखरेल (प्रशासकीय अधिकृत)"))

        val compactFront = com.example.scanner.CitizenshipCardFormatter.formatFrontCompact(tiltedFront)
        assertTrue("Compact front has single-line header with office", compactFront.lines().first() == "नेपाल सरकार • गृह मन्त्रालय • जिल्ला प्रशासन कार्यालय सुनसरी")
        assertTrue("Compact front has holder name & gender", compactFront.contains("नाम, थर: समिर अहमद  |  लिङ्ग: पुरुष"))
        assertTrue("Compact front has clean municipality & district", compactFront.contains("दुहवी न.पा.-४, सुनसरी"))
        assertTrue("Compact front has father & mother", compactFront.contains("मिकाइल मिया") && compactFront.contains("मैहरुन खातुन"))
    }

    @Test
    fun `encrypted v2 backup restores full account pin profile recovery and documents after reinstall`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = VaultRepository(context, db)
        repo.ensureCategoriesSeeded()
        val prefs = com.example.data.local.SecurityPreferences(context)
        val backupMgr = com.example.security.BackupManager(context, repo, prefs)

        // 1. Set up real account + PIN + recovery + family member + document
        prefs.saveAccountAndPin(
            ownerName = "Samir Ahamad",
            ownerContact = "samir@gmail.com",
            pin = "2580",
            recoveryQuestionIndex = 1,
            recoveryAnswer = "Sunsari"
        )
        val memberId = repo.saveMember(
            FamilyMemberEntity(fullName = "Samir Ahamad", relationship = "Self", address = "Duhabi-4, Sunsari")
        )
        val citCatId = repo.getAllCategoriesOnce().first { it.key == "citizenship" }.id
        repo.saveDocument(
            DocumentEntity(
                memberId = memberId,
                categoryId = citCatId,
                name = "Nepali Citizenship Certificate",
                documentNumber = "06-01-83-01767",
                issuingAuthority = "जिल्ला प्रशासन कार्यालय सुनसरी"
            )
        )

        // 2. Create encrypted v2 .nvault backup
        val backupFile = java.io.File(context.cacheDir, "test_pin_restore.nvault")
        val created = backupMgr.createEncryptedBackup("StrongPass99", backupFile)
        assertTrue(created.file.exists())

        // 3. Simulate full uninstall & fresh reinstall (wipe DB + clear all DataStore prefs)
        repo.replaceAllFromRestore(emptyList(), emptyList(), emptyList(), emptyList())
        prefs.clearAllPreferences()
        assertFalse("Fresh install has no PIN before restore", prefs.verifyPin("2580"))
        assertEquals(0, repo.getAllDocumentsOnce().size)

        // 3b. Wrong backup password MUST ALWAYS fail and leave DB & PIN untouched!
        val wrongRestore = runCatching {
            backupMgr.restoreFromEncryptedBytes(backupFile.readBytes(), "WrongPassword99")
        }
        assertTrue("Wrong backup password must strictly fail", wrongRestore.isFailure)
        assertFalse("Wrong password must never restore PIN", prefs.verifyPin("2580"))
        assertEquals("Wrong password must never modify DB", 0, repo.getAllDocumentsOnce().size)

        // 4. Restore from .nvault backup with exact password
        val restored = backupMgr.restoreFromEncryptedBytes(backupFile.readBytes(), "StrongPass99")
        assertTrue("Account + PIN must be restored", restored.accountRestored)
        assertEquals("Samir Ahamad", restored.restoredOwnerName)
        assertEquals(1, restored.memberCount)
        assertEquals(1, restored.documentCount)

        // 5. Verify exact PIN, recovery answer, owner name, and documents are all back!
        assertTrue("Restored PIN 2580 must unlock vault", prefs.verifyPin("2580"))
        assertFalse("Wrong PIN must still be rejected", prefs.verifyPin("1111"))
        assertTrue("Restored recovery answer must verify", prefs.verifyRecoveryAnswer("Sunsari"))
        assertFalse("Wrong recovery answer must be rejected", prefs.verifyRecoveryAnswer("Kathmandu"))
        assertEquals("Samir Ahamad", prefs.exportAccountSnapshot().ownerName)
        assertEquals("06-01-83-01767", repo.getAllDocumentsOnce().first().documentNumber)

        db.close()
        backupFile.delete()
        Unit
    }

    @Test
    fun `citizenship handles slash compound municipalities distinct birth place month names spouse and fallback without corruption`() {
        val frontWithCompoundAndSpouse = """
            नेपाल सरकार गृह मन्त्रालय जिल्ला प्रशासन कार्यालय मोरङ
            नेपाली नागरिकताको प्रमाणपत्र
            ना.प्र.नं.: ०५-०१-७८-१२३४५ ना.कि.: वंशज
            नाम थर: सीता कुमारी थापा लिङ्ग: महिला
            जन्मस्थान: जिल्ला: झापा गा.वि.स./न.पा.: दमक वडा नं.: ३
            स्थायी बासस्थान: प्रदेश: कोशी जिल्ला: मोरङ गा. पा./न. पा.: विराटनगर वडा नं.: ७
            जन्म मिति: साल: २०५८ महिना: असोज गते: १९
            बाबुको नाम, थर: राम बहादुर थापा
            आमाको नाम, थर: माया देवी थापा
            पति/पत्नीको नाम, थर: हरि प्रसाद अधिकारी
        """.trimIndent()

        val backWithMonthName = """
            Citizenship Certificate No.: 05-01-78-12345
            Full Name: SITA KUMARI THAPA Sex: Female
            Date of Birth(AD): Year: 2001 Month: OCT Day: 5
            Place of Birth: District: Jhapa Municipality: Damak Ward No.: 3
            Permanent Address: Province: Koshi District: Morang Municipality: Biratnagar Ward No.: 7
            प्रमाणपत्र दिने अधिकारीको
            नाम: रमेश घिमिरे दर्जा: प्रशासकीय अधिकृत मिति: २०७८-०५-१२
        """.trimIndent()

        val parsedFront = OfflineOcrEngine.parseSmartFields(frontWithCompoundAndSpouse, categoryKey = "citizenship")
        assertEquals("05-01-78-12345", parsedFront.detectedCitizenshipNumber)
        assertEquals("वंशज", parsedFront.detectedCitizenshipType)
        assertEquals("सीता कुमारी थापा", parsedFront.detectedNameNe)
        assertEquals("2058-06-19", parsedFront.detectedDobBs)
        assertEquals("राम बहादुर थापा", parsedFront.detectedFatherName)
        assertEquals("माया देवी थापा", parsedFront.detectedMotherName)
        assertEquals("हरि प्रसाद अधिकारी", parsedFront.detectedSpouseName)
        assertTrue("Birth place must keep Damak", parsedFront.detectedBirthPlace.orEmpty().contains("दमक"))
        assertTrue("Permanent address must keep Biratnagar", parsedFront.detectedAddress.orEmpty().contains("विराटनगर"))

        val parsedBack = OfflineOcrEngine.parseSmartFields(backWithMonthName, categoryKey = "citizenship")
        assertEquals("SITA KUMARI THAPA", parsedBack.detectedName)
        assertEquals("2001-10-05", parsedBack.detectedDobAd)
        assertTrue("Back birth place has Damak", parsedBack.detectedBirthPlace.orEmpty().contains("Damak"))
        assertTrue("Back address has Biratnagar", parsedBack.detectedAddress.orEmpty().contains("Biratnagar"))

        // Format compact front & verify passing non-empty fallback NEVER corrupts already-formatted "न.पा.-७"
        val compactFront = com.example.scanner.CitizenshipCardFormatter.formatFrontCompact(frontWithCompoundAndSpouse)
        assertTrue("Compact front keeps separate birth place दमक", compactFront.contains("जन्मस्थान: दमक"))
        assertTrue("Compact front keeps permanent address विराटनगर", compactFront.contains("स्थायी बासस्थान: विराटनगर"))
        assertTrue("Compact front keeps spouse", compactFront.contains("पति/पत्नीको नाम, थर: हरि प्रसाद अधिकारी"))

        val fallbackCtx = com.example.scanner.CitizenshipFallbackContext(
            docNumber = "05-01-78-12345",
            citizenshipNumber = "05-01-78-12345",
            holderNameEn = "SITA KUMARI THAPA",
            holderNameNe = "सीता कुमारी थापा",
            dobBsIso = "2058-06-19",
            address = "Biratnagar-7, Morang, Koshi",
            fatherName = "राम बहादुर थापा",
            motherName = "माया देवी थापा",
            spouseName = "हरि प्रसाद अधिकारी"
        )
        val reFormattedWithFallback = com.example.scanner.CitizenshipCardFormatter.formatFrontCompact(compactFront, fallbackCtx)
        assertEquals("Re-formatting already formatted front with fallback must not corrupt address", compactFront, reFormattedWithFallback)

        // Verify legacy broken Back card with "Day"/"Month" artifacts gets auto-healed
        val legacyBrokenBack = """
            Nepal Citizenship Certificate (Back)
            Citizenship No.: 06-01-83-01767
            Permanent Address: Duhabi Day, Sunsari Month, Koshi
            जारी मिति (Issue Date): २०८३-०१-०६ (2083-01-06 BS)
        """.trimIndent()
        val healedBack = com.example.scanner.CitizenshipCardFormatter.formatBackCompact(legacyBrokenBack)
        assertTrue("Healed back keeps clean address", healedBack.contains("Permanent Address: Duhabi, Sunsari, Koshi"))
        assertFalse("Healed back must strip stray Day/Month", healedBack.contains("Day") || healedBack.contains("Month"))
    }

    @Test
    fun `nepal voter id ocr formatting metadata and share text work end to end`() {
        val voterSpec = com.example.data.DocumentSideConfig.specFor("voter_id")
        assertTrue("Voter ID supports Front & Back scanning", voterSpec.isDoubleSided)
        assertFalse("Nepal Voter ID never expires", com.example.data.DocumentSideConfig.hasExpiryDate("voter_id"))

        val rawVoterFront = """
            I. U. 4. : o6-0-c3
            निर्वाचन आयोग, नेपाल
            मतदाता परिचयपत्र
            मतदाता नं.: १८४५६७८९ लिङ्ग: पुरुष
            मतदाताको नाम: समिर अहमद
            जन्म मिति: २०६४-०६-११
            ना.प्र.नं.: ०६-०१-८३-०१७६७
            बाबु / आमाको नाम: मिकाइल मिया / मैहरुन खातुन
            पति/पत्नीको नाम: रुबिना खातुन
            प्रदेश: कोशी जिल्ला: सुनसरी गा.पा./न.पा.: दुहवी वडा नं.: ४
            मतदान केन्द्र: श्री सरस्वती माध्यमिक विद्यालय, दुहवी-४
        """.trimIndent()

        val rawVoterBack = """
            मतदाता परिचयपत्र (पछाडि)
            मतदान केन्द्र: श्री सरस्वती माध्यमिक विद्यालय, दुहवी-४
            जारी मिति: २०८२-०४-१५
        """.trimIndent()

        val merged = OfflineOcrEngine.mergeSideOcrText(
            existingText = OfflineOcrEngine.mergeSideOcrText("", "FRONT", rawVoterFront, true, "voter_id"),
            side = "BACK",
            newSideText = rawVoterBack,
            isDoubleSided = true,
            categoryKey = "voter_id"
        )

        val parsed = OfflineOcrEngine.parseSmartFields(merged, categoryKey = "voter_id")
        assertEquals("18456789", parsed.documentNumber)
        assertEquals("18456789", parsed.detectedVoterIdNumber)
        assertEquals("06-01-83-01767", parsed.detectedCitizenshipNumber)
        assertEquals("समिर अहमद", parsed.detectedNameNe)
        assertEquals("2064-06-11", parsed.detectedDobBs)
        assertEquals("मिकाइल मिया", parsed.detectedFatherName)
        assertEquals("मैहरुन खातुन", parsed.detectedMotherName)
        assertEquals("रुबिना खातुन", parsed.detectedSpouseName)
        assertTrue("Address has Duhabi & Sunsari", parsed.detectedAddress.orEmpty().contains("दुहवी") && parsed.detectedAddress.orEmpty().contains("सुनसरी"))
        assertEquals("श्री सरस्वती माध्यमिक विद्यालय, दुहवी-४", parsed.detectedPollingCenter)
        assertEquals("निर्वाचन आयोग, नेपाल", parsed.detectedAuthority)
        assertEquals("2082-04-15", parsed.detectedIssueDate)

        // Column-split Voter ID OCR where 8-digit Voter ID No. lands on its own standalone line
        val columnSplitVoter = """
            निर्वाचन आयोग, नेपाल
            मतदाता परिचयपत्र
            मतदाता नं.:
            मतदाताको नाम:
            १८४५६७८९
            समिर अहमद
            ना.प्र.नं.: ०६-०१-८३-०१७६७
            बाबु/आमाको नाम: मिकाइल मिया / मैहरुन
        """.trimIndent()
        val parsedSplit = OfflineOcrEngine.parseSmartFields(columnSplitVoter, categoryKey = "voter_id")
        assertEquals("18456789", parsedSplit.detectedVoterIdNumber)
        assertEquals("समिर अहमद", parsedSplit.detectedNameNe)
        assertEquals("मिकाइल मिया", parsedSplit.detectedFatherName)
        assertEquals("मैहरुन", parsedSplit.detectedMotherName)

        // Official compact card formatting (Front & Back) + idempotency
        val compactFront = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = rawVoterFront,
            categoryKey = "voter_id",
            isBackSide = false
        )
        assertTrue("Starts with Election Commission header", compactFront.lines().first().startsWith("निर्वाचन आयोग, नेपाल"))
        assertTrue("Includes Voter ID title", compactFront.contains("मतदाता परिचयपत्र"))
        assertTrue("Includes Nepali Voter No", compactFront.contains("मतदाता नं.: १८४५६७८९"))
        assertTrue("Includes Nepali Citizenship No", compactFront.contains("ना.प्र.नं.: ०६-०१-८३-०१७६७"))
        assertTrue("Includes Father & Mother", compactFront.contains("बाबुको नाम: मिकाइल मिया") && compactFront.contains("आमाको नाम: मैहरुन खातुन"))
        assertTrue("Includes Polling Center", compactFront.contains("मतदान केन्द्र: श्री सरस्वती माध्यमिक विद्यालय, दुहवी-४"))
        assertFalse("Must drop Latin garbage", compactFront.contains("I. U. 4."))
        assertEquals("Voter ID front formatter must be idempotent", compactFront, com.example.scanner.VoterIdCardFormatter.formatFrontCompact(compactFront))

        val compactBack = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = rawVoterBack,
            categoryKey = "voter_id",
            isBackSide = true,
            fallback = com.example.scanner.CitizenshipFallbackContext(
                docNumber = "18456789",
                citizenshipNumber = "06-01-83-01767"
            )
        )
        assertTrue("Back starts with Voter ID Back header", compactBack.startsWith("मतदाता परिचयपत्र (पछाडि)"))
        assertTrue("Back includes Polling Center", compactBack.contains("श्री सरस्वती माध्यमिक विद्यालय, दुहवी-४"))
        assertTrue("Back includes Issue Date", compactBack.contains("२०८२-०४-१५"))

        // Complete share text verification (English & Nepali)
        val shareEn = OfflineOcrEngine.formatDocumentShareText(
            docName = "Nepal Voter ID Card",
            categoryKey = "voter_id",
            holderName = null,
            docNumber = parsed.documentNumber.orEmpty(),
            issuingAuthority = parsed.detectedAuthority.orEmpty(),
            ocrText = merged,
            hasExpiryDate = false,
            isNepali = false
        )
        assertTrue("Share includes Voter ID No label", shareEn.contains("Voter ID No: 18456789"))
        assertTrue("Share includes Citizenship No", shareEn.contains("Citizenship No: 06-01-83-01767"))
        assertTrue("Share includes Holder Name", shareEn.contains("समिर अहमद"))
        assertTrue("Share includes Father & Mother", shareEn.contains("मिकाइल मिया") && shareEn.contains("मैहरुन खातुन"))
        assertTrue("Share includes Spouse", shareEn.contains("रुबिना खातुन"))
        assertTrue("Share includes Polling Center", shareEn.contains("Polling Center: श्री सरस्वती माध्यमिक विद्यालय, दुहवी-४"))
        assertTrue("Share includes Election Commission", shareEn.contains("निर्वाचन आयोग, नेपाल"))
        assertFalse("Voter ID share must NEVER include Expiry Date", shareEn.contains("Expiry Date"))
    }

    @Test
    fun `nepal passport ocr mrz multi column bio back card and share work end to end`() {
        // Real-world multi-column Nepal e-Passport Bio Page where ML Kit merges left+right columns on same line
        val rawBioPage = """
            GOVERNMENT OF NEPAL
            MINISTRY OF FOREIGN AFFAIRS
            PASSPORT
            Type  Country Code  Passport No.
            P  NPL  PA1234567
            Surname
            AHMAD
            Given Names
            SAMIR
            Nationality  Date of Birth
            NEPALESE  10 MAY 1995
            Place of Birth  Sex
            SUNSARI  M
            Date of Issue  Date of Expiry
            15 JAN 2025  14 JAN 2035
            Personal No.  Issuing Authority
            06-01-83-01767  MOFA, DOP
            P<NPLAHMAD<<SAMIR<<<<<<<<<<<<<<<<<<<<<<<<<<<
            PA12345671NPL9505102M3501146<<<<<<<<<<<<<<04
        """.trimIndent()

        val rawBackPage = """
            NEPAL PASSPORT
            Permanent Address: Duhabi-4, Sunsari, Koshi
            Father's Name: MIKAIL MIYA
            Mother's Name: MAIHARUN KHATUN
            Emergency Contact: MIKAIL MIYA
            Relation: FATHER
            Phone: 9842012345
        """.trimIndent()

        val frontCompact = com.example.scanner.PassportCardFormatter.formatFrontCompact(rawBioPage)
        val backCompact = com.example.scanner.PassportCardFormatter.formatBackCompact(rawBackPage)

        // Verify compact card headers & clean paired fields
        assertTrue("Starts with official Nepal MOFA header", frontCompact.lines().first().startsWith("GOVERNMENT OF NEPAL"))
        assertTrue("Includes NEPAL PASSPORT title", frontCompact.contains("NEPAL PASSPORT"))
        assertTrue("Includes Passport No PA1234567", frontCompact.contains("Passport No.: PA1234567"))
        assertTrue("Includes Full Name SAMIR AHMAD", frontCompact.contains("Full Name: SAMIR AHMAD"))
        assertTrue("Includes Sex Male without leaking into Place of Birth", frontCompact.contains("Sex: Male"))
        assertTrue("Includes clean Place of Birth SUNSARI", frontCompact.contains("Place of Birth: SUNSARI") && !frontCompact.contains("Place of Birth: SUNSARI M"))
        assertTrue("Includes Citizenship / Personal No", frontCompact.contains("Citizenship / Personal No.: 06-01-83-01767"))
        assertTrue("Includes separate Issue and Expiry dates", frontCompact.contains("Issued: 2025-01-15") && frontCompact.contains("Expiry: 2035-01-14"))
        assertTrue("Includes Authority MOFA, Dept. of Passports", frontCompact.contains("Authority: MOFA, Dept. of Passports"))
        assertEquals("Passport front formatter must be idempotent", frontCompact, com.example.scanner.PassportCardFormatter.formatFrontCompact(frontCompact))

        assertTrue("Back header is Nepal Passport (Address Page)", backCompact.startsWith("Nepal Passport (Address Page)"))
        assertTrue("Back includes Address", backCompact.contains("Duhabi-4, Sunsari, Koshi"))
        assertTrue("Back includes Emergency Contact", backCompact.contains("MIKAIL MIYA"))
        assertTrue("Back includes Phone", backCompact.contains("9842012345"))

        val merged = OfflineOcrEngine.mergeSideOcrText(
            existingText = OfflineOcrEngine.mergeSideOcrText("", "FRONT", frontCompact, true, "passport"),
            side = "BACK",
            newSideText = backCompact,
            isDoubleSided = true,
            categoryKey = "passport"
        )
        val parsed = OfflineOcrEngine.parseSmartFields(merged, categoryKey = "passport")
        // Passport No MUST NOT be overwritten by Citizenship / Personal No!
        assertEquals("PA1234567", parsed.documentNumber)
        assertEquals("PA1234567", parsed.detectedPassportNumber)
        assertEquals("06-01-83-01767", parsed.detectedCitizenshipNumber)
        assertEquals("SAMIR AHMAD", parsed.detectedName)
        assertEquals("NEPALESE", parsed.detectedNationality)
        assertEquals("1995-05-10", parsed.detectedDobAd)
        assertEquals("Male", parsed.detectedGender)
        assertEquals("SUNSARI", parsed.detectedBirthPlace)
        assertEquals("2025-01-15", parsed.detectedIssueDate)
        assertEquals("2035-01-14", parsed.detectedExpiryDate)
        assertEquals("MOFA, Dept. of Passports", parsed.detectedAuthority)
        assertTrue("Emergency contact extracted", parsed.detectedEmergencyContact.orEmpty().contains("MIKAIL MIYA"))

        // Also test 8-digit Nepali MRP Passport with OCR O->0 confusion ("O9876543" -> "09876543")
        val rawMrp = """
            PASSPORT
            Passport No.: O9876543
            Surname: SHARMA
            Given Names: RAM BAHADUR
            Date of Issue: 12 MAR 2019
            Date of Expiry: 11 MAR 2029
            P<NPLSHARMA<<RAM<BAHADUR<<<<<<<<<<<<<<<<<<<<
            09876543<5NPL8804151M2903114<<<<<<<<<<<<<<02
        """.trimIndent()
        val mrpCompact = com.example.scanner.PassportCardFormatter.formatFrontCompact(rawMrp)
        val mrpParsed = OfflineOcrEngine.parseSmartFields(mrpCompact, categoryKey = "passport")
        assertEquals("09876543", mrpParsed.documentNumber)
        assertEquals("2019-03-12", mrpParsed.detectedIssueDate)
        assertEquals("2029-03-11", mrpParsed.detectedExpiryDate)

        // Verify named-month normalization in normalizeDateIso
        assertEquals("2025-01-15", OfflineOcrEngine.normalizeDateIso("15 JAN 2025"))
        assertEquals("2035-01-14", OfflineOcrEngine.normalizeDateIso("14-JAN-2035"))

        // Verify complete Passport Share text (English & Nepali)
        val shareEn = OfflineOcrEngine.formatDocumentShareText(
            docName = "Nepal Passport",
            categoryKey = "passport",
            holderName = null,
            docNumber = parsed.documentNumber.orEmpty(),
            issuingAuthority = parsed.detectedAuthority.orEmpty(),
            ocrText = merged,
            hasExpiryDate = true,
            isNepali = false
        )
        assertTrue("Share uses Passport No label", shareEn.contains("Passport No: PA1234567"))
        assertTrue("Share includes Citizenship / Personal No", shareEn.contains("Citizenship / Personal No: 06-01-83-01767"))
        assertTrue("Share includes Nationality", shareEn.contains("Nationality: NEPALESE"))
        assertTrue("Share includes Issue Date", shareEn.contains("2025-01-15"))
        assertTrue("Share includes Expiry Date", shareEn.contains("2035-01-14"))
        assertTrue("Share includes Emergency Contact", shareEn.contains("Emergency Contact:"))
    }

    @Test
    fun `nepal banks catalog covers all classes merged aliases and name matching without wrong logo`() {
        val allBanks = com.example.data.NepalBanks.all
        assertEquals("All bank keys must be unique", allBanks.size, allBanks.map { it.key }.toSet().size)

        // Verify complete NRB banking coverage across all classes
        assertEquals(20, allBanks.count { it.group == com.example.data.BankGroup.COMMERCIAL })
        assertEquals(17, allBanks.count { it.group == com.example.data.BankGroup.DEVELOPMENT })
        assertEquals(17, allBanks.count { it.group == com.example.data.BankGroup.FINANCE })
        assertTrue("Includes major Class D microfinance institutions", allBanks.count { it.group == com.example.data.BankGroup.MICROFINANCE } >= 10)
        assertTrue("Includes Nepal digital wallets & QR networks", allBanks.count { it.group == com.example.data.BankGroup.WALLET } >= 10)

        // Verify previously missing Nepal banks & wallets are now present
        assertNotNull(com.example.data.NepalBanks.findByKey("excel_dev"))
        assertNotNull(com.example.data.NepalBanks.findByKey("miteri"))
        assertNotNull(com.example.data.NepalBanks.findByKey("saptakoshi"))
        assertNotNull(com.example.data.NepalBanks.findByKey("goodwill_finance"))
        assertNotNull(com.example.data.NepalBanks.findByKey("forward_microfinance"))
        assertNotNull(com.example.data.NepalBanks.findByKey("jeevan_bikas"))
        assertNotNull(com.example.data.NepalBanks.findByKey("namaste_pay"))
        assertNotNull(com.example.data.NepalBanks.findByKey("cellpay"))
        assertNotNull(com.example.data.NepalBanks.findByKey("nrb"))

        // Verify legacy merged bank aliases resolve to the current merged bank
        assertEquals("nepal_investment_mega", com.example.data.NepalBanks.matchByName("Mega Bank")?.key)
        assertEquals("laxmi_sunrise", com.example.data.NepalBanks.matchByName("Sunrise Bank")?.key)
        assertEquals("prabhu", com.example.data.NepalBanks.matchByName("Century Bank")?.key)
        assertEquals("himalayan", com.example.data.NepalBanks.matchByName("Civil Bank")?.key)
        assertEquals("global_ime", com.example.data.NepalBanks.matchByName("Bank of Kathmandu")?.key)
        assertEquals("nabil", com.example.data.NepalBanks.matchByName("Nepal Bangladesh Bank")?.key)

        // Verify "custom" key does NOT block matching a typed bank name, and unknown banks stay "custom" (not NIC Asia!)
        assertEquals("nabil", com.example.data.NepalBanks.findByKeyOrName("custom", "Nabil Bank").key)
        assertEquals("excel_dev", com.example.data.NepalBanks.findByKeyOrName("custom", "Excel Development Bank").key)
        assertEquals("custom", com.example.data.NepalBanks.findByKeyOrName("custom", "Sunsari Sahakari Sanstha").key)
        assertNull(com.example.data.NepalBanks.matchByName("Unknown Local Cooperative"))
    }

    @Test
    fun `intruder alerts record wrong pin and selfie and auto delete after 12 hours`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.security.IntruderAlertManager.clearAllAlerts(context)
        val t0 = System.currentTimeMillis()
        val selfieFile = com.example.security.IntruderAlertManager.newSelfieFile(context).apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
            setLastModified(t0)
        }
        assertTrue(selfieFile.exists())

        val recorded = com.example.security.IntruderAlertManager.recordAttempt(
            context = context,
            attemptedPin = "8877",
            attemptNumber = 3,
            photoPath = selfieFile.absolutePath,
            nowMillis = t0
        )
        assertEquals("8877", recorded.attemptedPin)
        assertEquals(3, recorded.attemptNumber)
        assertEquals(selfieFile.absolutePath, recorded.photoPath)

        // At 11h 59m, log and selfie MUST still be active
        val beforeExpiry = t0 + (12L * 60L * 60L * 1000L) - 60_000L
        val activeBefore = com.example.security.IntruderAlertManager.getActiveAlerts(context, beforeExpiry)
        assertEquals(1, activeBefore.size)
        assertEquals("8877", activeBefore.first().attemptedPin)
        assertTrue("Selfie photo still exists before 12h", selfieFile.exists())

        // At 12h 00m, both the record AND the photo file on disk MUST auto-delete
        val at12Hours = t0 + (12L * 60L * 60L * 1000L)
        val activeAfter = com.example.security.IntruderAlertManager.getActiveAlerts(context, at12Hours)
        assertTrue("Intruder log must be empty after 12 hours", activeAfter.isEmpty())
        assertFalse("Selfie photo must be deleted automatically after 12 hours", selfieFile.exists())
    }

    @Test
    fun `settings backup round trip preserves intruder selfie flag and sanitizes auto lock timeout`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db)
            val prefs = SecurityPreferences(context)
            val backupManager = BackupManager(context, repo, prefs)
            repo.ensureCategoriesSeeded()

            prefs.saveAccountAndPin(
                ownerName = "Sita Thapa",
                ownerContact = "sita@gmail.com",
                pin = "2468",
                recoveryQuestionIndex = 1,
                recoveryAnswer = "Biratnagar"
            )
            // Invalid timeout like 0 or -1 must sanitize to 60 seconds
            prefs.setAutoLockSeconds(0)
            assertEquals(60, prefs.settingsFlow.first().autoLockSeconds)

            prefs.setAutoLockSeconds(300)
            prefs.setIntruderSelfieEnabled(false)
            prefs.setUseBsForBirthdays(false)
            prefs.setBiometricEnabled(true)

            val backup = backupManager.createEncryptedBackup("SecurePass#9")
            val bytes = backup.file.readBytes()
            backup.file.delete()

            prefs.clearAllPreferences()
            backupManager.restoreFromEncryptedBytes(bytes, "SecurePass#9")

            val restored = prefs.settingsFlow.first()
            assertFalse("intruderSelfieEnabled=false must survive backup restore", restored.intruderSelfieEnabled)
            assertFalse("useBsForBirthdays=false must survive backup restore", restored.useBsForBirthdays)
            assertTrue("biometricEnabled=true must survive backup restore", restored.biometricEnabled)
            assertEquals(300, restored.autoLockSeconds)
        } finally {
            db.close()
        }
    }

    @Test
    fun `recovery question update replaces old question and hashes new answer safely`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPreferences(context)
        prefs.clearAllPreferences()
        prefs.saveAccountAndPin(
            ownerName = "Ram Sharma",
            ownerContact = "ram@gmail.com",
            pin = "1357",
            recoveryQuestionIndex = 0,
            recoveryAnswer = "Sunsari"
        )
        assertTrue(prefs.verifyRecoveryAnswer("sunsari"))

        prefs.updateRecoveryQuestion(recoveryQuestionIndex = 2, recoveryAnswer = "Morang")
        val updated = prefs.settingsFlow.first()
        assertEquals(2, updated.recoveryQuestionIndex)
        assertFalse("Old recovery answer must be rejected", prefs.verifyRecoveryAnswer("Sunsari"))
        assertTrue("New recovery answer must verify case-insensitively", prefs.verifyRecoveryAnswer("  morang "))
    }

    @Test
    fun `vault auto lock edge cases handle elapsed threshold and stale zero timestamps`() {
        val base = 1_700_000_000_000L
        assertFalse(com.example.ui.VaultViewModel.shouldAutoLock(true, true, 0L, base, 60))
        assertFalse(com.example.ui.VaultViewModel.shouldAutoLock(false, true, base, base + 120_000L, 60))
        assertFalse(com.example.ui.VaultViewModel.shouldAutoLock(true, false, base, base + 120_000L, 60))
        assertFalse(com.example.ui.VaultViewModel.shouldAutoLock(true, true, base, base + 59_000L, 60))
        assertTrue(com.example.ui.VaultViewModel.shouldAutoLock(true, true, base, base + 60_000L, 60))
        assertFalse(com.example.ui.VaultViewModel.shouldAutoLock(true, true, base, base - 5_000L, 60))
    }

    @Test
    fun `zebra code 128 barcode generator normalizes nepali and ascii ids offline`() {
        assertEquals(
            "06-01-83-01767",
            com.example.util.QrCodeGenerator.normalizeBarcodeContent("०६-०१-८३-०१७६७")
        )
        assertNull(com.example.util.QrCodeGenerator.generateBarcodeBitmap("   "))
        assertNull(com.example.util.QrCodeGenerator.generateBarcodeBitmap("1"))

        val nepaliCitBarcode = com.example.util.QrCodeGenerator.generateBarcodeBitmap("०६-०१-८३-०१७६७")
        assertNotNull("Expected Code-128 zebra barcode bitmap for Citizenship No", nepaliCitBarcode)
        val bmp = nepaliCitBarcode!!
        val rowPixels = IntArray(bmp.width)
        bmp.getPixels(rowPixels, 0, bmp.width, 0, bmp.height / 2, bmp.width, 1)
        assertTrue("Barcode must contain black stripes", rowPixels.any { it == android.graphics.Color.BLACK })
        assertTrue("Barcode must contain white spaces", rowPixels.any { it == android.graphics.Color.WHITE })

        val passportBarcode = com.example.util.QrCodeGenerator.generateBarcodeBitmap("PA1234567")
        assertNotNull("Expected Code-128 zebra barcode bitmap for Passport No", passportBarcode)
    }

    @Test
    fun `fingerprint and face lock preference defaults enabled alongside PIN and toggles cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPreferences(context)
        prefs.clearAllPreferences()

        // Default account creation enables Fingerprint & Face Lock alongside PIN unless user turns it off
        prefs.saveAccountAndPin(
            ownerName = "Nabin Thapa",
            ownerContact = "9811112222",
            pin = "4321",
            recoveryQuestionIndex = 1,
            recoveryAnswer = "Pokhara"
        )
        assertTrue("Biometric unlock should default enabled alongside PIN", prefs.settingsFlow.first().biometricEnabled)

        prefs.setBiometricEnabled(false)
        assertFalse("Explicitly disabling biometric unlock must persist", prefs.settingsFlow.first().biometricEnabled)

        prefs.saveAccountAndPin(
            ownerName = "Nabin Thapa",
            ownerContact = "9811112222",
            pin = "4321",
            recoveryQuestionIndex = 1,
            recoveryAnswer = "Pokhara",
            biometricEnabled = true
        )
        assertTrue(prefs.settingsFlow.first().biometricEnabled)

        val caps = com.example.security.BiometricHelper.getCapabilities(context)
        assertNotNull(caps.status)
    }

    @Test
    fun `nepali calendar fast conversions match reference dates across leap years and weekdays`() {
        // Anchor date: AD 1943-04-14 == BS 2000-01-01 (Wednesday -> weekday 3)
        val anchorBs = com.example.util.NepaliCalendar.adIsoToBs("1943-04-14")
        assertEquals(com.example.util.BsDate(2000, 1, 1), anchorBs)
        assertEquals("1943-04-14", com.example.util.NepaliCalendar.bsToAdIso(com.example.util.BsDate(2000, 1, 1)))
        assertEquals(3, com.example.util.NepaliCalendar.firstDayWeekdayOfBsMonth(2000, 1))

        // Well-known historical round-trip: AD 1995-05-10 == BS 2052-01-27
        val dobBs = com.example.util.NepaliCalendar.adIsoToBs("1995-05-10")
        assertEquals(com.example.util.BsDate(2052, 1, 27), dobBs)
        assertEquals("1995-05-10", com.example.util.NepaliCalendar.bsToAdIso(com.example.util.BsDate(2052, 1, 27)))

        // Leap year AD validation & round-trip
        val leapBs = com.example.util.NepaliCalendar.adIsoToBs("2024-02-29")
        assertNotNull(leapBs)
        assertEquals("2024-02-29", com.example.util.NepaliCalendar.bsToAdIso(leapBs!!))
        assertNull("2025 is not a leap year", com.example.util.NepaliCalendar.adIsoToBs("2025-02-29"))
        assertNull("2025-04-31 is invalid", com.example.util.NepaliCalendar.parseAdIso("2025-04-31"))

        // Round-trip consistency across all years 2000..2090 and benchmark
        val startNs = System.nanoTime()
        for (yr in 2000..2090) {
            val midBs = com.example.util.BsDate(yr, 6, 15)
            val adIso = com.example.util.NepaliCalendar.bsToAdIso(midBs)
            assertNotNull("Year $yr should convert to AD", adIso)
            assertEquals(midBs, com.example.util.NepaliCalendar.adIsoToBs(adIso))
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("Expected fast O(1)/O(log N) BS/AD conversions, took ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun `ensureCategoriesSeeded is idempotent and preserves default categories`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db)
            repo.ensureCategoriesSeeded()
            val firstCount = repo.getAllCategoriesOnce().size
            assertEquals(DefaultCategories.seed.size, firstCount)

            // Repeated calls should fast-path without duplicating categories
            repo.ensureCategoriesSeeded()
            repo.ensureCategoriesSeeded()
            assertEquals(firstCount, repo.getAllCategoriesOnce().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `application image loader disables hardware bitmaps and preferences recover cleanly`() {
        val app = ApplicationProvider.getApplicationContext<NepaliVaultApp>()
        val loader = app.newImageLoader()
        assertNotNull(loader)

        kotlinx.coroutines.runBlocking {
            val prefs = SecurityPreferences(app)
            prefs.clearAllPreferences()
            assertFalse(prefs.verifyPin("1234"))
            assertFalse(prefs.verifyRecoveryAnswer("anything"))
            assertFalse(prefs.hasRecoveryConfigured())
            assertTrue(prefs.getSentNotificationKeys().isEmpty())

            val snapshot = prefs.exportAccountSnapshot()
            assertFalse(snapshot.hasPin)
            assertEquals("en", snapshot.languageCode)

            val vm = com.example.ui.VaultViewModel(app)
            vm.enterGuestMode()
            val mainLooper = android.os.Looper.getMainLooper()
            val deadline = System.currentTimeMillis() + 5_000L
            while (!vm.isGuestDemoMode.value && System.currentTimeMillis() < deadline) {
                org.robolectric.Shadows.shadowOf(mainLooper).idle()
                Thread.sleep(50L)
            }
            org.robolectric.Shadows.shadowOf(mainLooper).idle()
            assertTrue("Guest demo mode should activate cleanly", vm.isGuestDemoMode.value)
            assertTrue("Guest mode should unlock dashboard", vm.isUnlocked.value)
            vm.lockVault()
            assertFalse(vm.isGuestDemoMode.value)
            assertFalse(vm.isUnlocked.value)
        }
    }

    @Test
    fun `four digit backup password creates and restores cleanly including nepali digit fallback`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db)
            val prefs = SecurityPreferences(context)
            prefs.clearAllPreferences()
            val backupManager = BackupManager(context, repo, prefs)
            repo.ensureCategoriesSeeded()

            prefs.saveAccountAndPin(
                ownerName = "Jahagir",
                ownerContact = "9800000000",
                pin = "1234",
                recoveryQuestionIndex = 0,
                recoveryAnswer = "Kathmandu"
            )

            // 4-digit password must work for creating encrypted backup
            val backup = backupManager.createEncryptedBackup("1234")
            val bytes = backup.file.readBytes()
            backup.file.delete()

            // Restore with exact 4-digit ASCII password
            prefs.clearAllPreferences()
            val resAscii = backupManager.restoreFromEncryptedBytes(bytes, "1234")
            assertTrue(resAscii.accountRestored)
            assertTrue(prefs.verifyPin("1234"))
            assertEquals(4, prefs.settingsFlow.first().pinLength)

            // Restore with Nepali numerals ("१२३४") and surrounding spaces must also succeed
            prefs.clearAllPreferences()
            val resNepali = backupManager.restoreFromEncryptedBytes(bytes, " १२३४ ")
            assertTrue(resNepali.accountRestored)
            assertTrue(prefs.verifyPin("1234"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `passport malformed long mrz lines never crash ocr parser`() {
        // Long / shifted MRZ line2 where 'NPL' occurs near index 40+ previously threw StringIndexOutOfBoundsException
        val weirdMrz = """
            NEPAL PASSPORT
            P<NPLTHAPA<<HARI<BAHADUR<<<<<<<<<<<<<<<<<<<<
            XXXXXXXXXXXXXXX123456789012345678901234567890NPL9505101M3501142<<<<<<
            PA9988776
        """.trimIndent()

        val front = com.example.scanner.PassportCardFormatter.formatFrontCompact(weirdMrz, forceFormat = true)
        assertTrue("Passport front diagram must still format without crashing", front.contains("GOVERNMENT OF NEPAL"))
        assertTrue("Passport number extracted safely", front.contains("PA9988776"))

        val parsed = OfflineOcrEngine.parseSmartFields(weirdMrz, categoryKey = "passport")
        assertEquals("PA9988776", parsed.documentNumber)
        assertNotNull(parsed.detectedName)
    }

    @Test
    fun `driving license ocr and card formatter extracts categories blood group and builds front and back diagrams`() {
        val rawLicense = """
            GOVERNMENT OF NEPAL
            MINISTRY OF PHYSICAL INFRASTRUCTURE AND TRANSPORT
            DEPARTMENT OF TRANSPORT MANAGEMENT
            DRIVING LICENSE
            D.L. No.: 01-06-00123456
            B.G.: O+
            Name: RAM BAHADUR THAPA
            Address: Duhabi-4, Sunsari, Koshi
            D.O.B.: 1995-05-10
            F/H Name: HARI BAHADUR THAPA
            Citizenship No.: 06-01-83-01767
            D.O.I.: 2022-03-15
            D.O.E.: 2027-03-14
            Contact: 9842012345
            Category: A, B, K
        """.trimIndent()

        // Both English and Nepali category labels must normalize cleanly
        assertEquals(listOf("A", "K", "B"), com.example.scanner.DrivingLicenseCardFormatter.extractLicenseCategories("Category: A, B, K"))
        assertEquals(listOf("A", "K", "B"), com.example.scanner.DrivingLicenseCardFormatter.extractLicenseCategories("वर्ग: क, ख, ट"))
        assertEquals("O+", com.example.scanner.DrivingLicenseCardFormatter.extractBloodGroup(rawLicense))
        assertEquals("01-06-00123456", com.example.scanner.DrivingLicenseCardFormatter.extractLicenseNumber(rawLicense))

        val front = com.example.scanner.DrivingLicenseCardFormatter.formatFrontCompact(rawLicense, forceFormat = true)
        assertTrue("License front starts with DOTM header", front.startsWith("GOVERNMENT OF NEPAL • DEPT. OF TRANSPORT MANAGEMENT"))
        assertTrue("License front includes D.L. No.", front.contains("D.L. No.: 01-06-00123456"))
        assertTrue("License front includes Category A, K, B", front.contains("Category: A, K, B"))
        assertTrue("License front includes Blood Group", front.contains("B.G.: O+"))
        assertTrue("License front includes Holder Name", front.contains("Name: RAM BAHADUR THAPA"))
        assertTrue("License front includes D.O.I. and D.O.E.", front.contains("D.O.I.: 2022-03-15") && front.contains("D.O.E.: 2027-03-14"))

        val back = com.example.scanner.DrivingLicenseCardFormatter.formatBackCompact("", com.example.scanner.CitizenshipFallbackContext(
            docNumber = "01-06-00123456",
            licenseCategories = "A, B, K"
        ), forceFormat = true)
        assertTrue("License back explains Category A", back.contains("Cat A:") && back.contains("Motorcycle"))
        assertTrue("License back explains Category B", back.contains("Cat B:") && back.contains("Car"))
        assertTrue("License back explains Category K", back.contains("Cat K:") && back.contains("Scooter"))

        val parsed = OfflineOcrEngine.parseSmartFields(rawLicense, categoryKey = "driving_license")
        assertEquals("01-06-00123456", parsed.documentNumber)
        assertEquals("A, K, B", parsed.detectedLicenseCategories)
        assertEquals("O+", parsed.detectedBloodGroup)
        assertEquals("9842012345", parsed.detectedPhone)
        assertEquals("2022-03-15", parsed.detectedIssueDate)
        assertEquals("2027-03-14", parsed.detectedExpiryDate)

        val share = OfflineOcrEngine.formatDocumentShareText(
            docName = "Smart Driving License",
            categoryKey = "driving_license",
            docNumber = parsed.documentNumber.orEmpty(),
            ocrText = rawLicense,
            isNepali = false
        )
        assertTrue("Share text includes D.L. No", share.contains("D.L. No: 01-06-00123456"))
        assertTrue("Share text includes Category", share.contains("Category: A, K, B"))
        assertTrue("Share text includes Blood Group", share.contains("Blood Group: O+"))
    }

    @Test
    fun `citizenship voter id and generic categories render structured front and back card diagrams even with partial or empty ocr`() {
        // Citizenship Front & Back with only saved fallback metadata (e.g. before OCR or partial OCR)
        val citFallback = com.example.scanner.CitizenshipFallbackContext(
            docNumber = "06-01-83-01767",
            citizenshipNumber = "06-01-83-01767",
            holderNameEn = "SAMIR AHMAD",
            dobAdIso = "1995-05-10",
            address = "Duhabi-4, Sunsari, Koshi",
            authority = "जिल्ला प्रशासन कार्यालय सुनसरी"
        )
        val citFront = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "",
            categoryKey = "citizenship",
            isBackSide = false,
            fallback = citFallback
        )
        assertTrue("Citizenship front must show Nepal Government header", citFront.contains("नेपाल सरकार • गृह मन्त्रालय"))
        assertTrue("Citizenship front must show Nepali Citizenship title", citFront.contains("नेपाली नागरिकताको प्रमाणपत्र"))
        assertTrue("Citizenship front must include number", citFront.contains("०६-०१-८३-०१७६७"))
        assertTrue("Citizenship front must include holder name", citFront.contains("SAMIR AHMAD"))
        assertTrue("Citizenship front must auto-convert AD DOB to BS", citFront.contains("२०५२-०१-२७"))

        val citBack = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "",
            categoryKey = "citizenship",
            isBackSide = true,
            fallback = citFallback
        )
        assertTrue("Citizenship back must start with official back title", citBack.startsWith("Nepal Citizenship Certificate (Back)"))
        assertTrue("Citizenship back must include AD DOB", citBack.contains("1995-05-10"))
        assertTrue("Citizenship back must include address", citBack.contains("Duhabi-4, Sunsari, Koshi"))

        // Voter ID Front & Back with fallback
        val voterFallback = com.example.scanner.CitizenshipFallbackContext(
            docNumber = "20451234",
            citizenshipNumber = "06-01-83-01767",
            holderNameNe = "समिर अहमद",
            dobAdIso = "1995-05-10",
            address = "दुहबी-४, सुनसरी"
        )
        val voterFront = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "",
            categoryKey = "voter_id",
            isBackSide = false,
            fallback = voterFallback
        )
        assertTrue("Voter front includes Election Commission header", voterFront.contains("निर्वाचन आयोग, नेपाल"))
        assertTrue("Voter front includes Voter ID No.", voterFront.contains("२०४५१२३४"))

        val voterBack = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "",
            categoryKey = "voter_id",
            isBackSide = true,
            fallback = voterFallback
        )
        assertTrue("Voter back starts with official back header", voterBack.startsWith("मतदाता परिचयपत्र (पछाडि)"))

        // Generic categories (PAN, National ID, Lalpurja) render authentic card diagrams
        val panCard = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "",
            categoryKey = "pan_card",
            isBackSide = false,
            fallback = com.example.scanner.CitizenshipFallbackContext(
                docNumber = "601234567",
                holderNameEn = "SAMIR AHMAD",
                address = "Sunsari"
            )
        )
        assertTrue("PAN card includes IRD header", panCard.contains("आन्तरिक राजस्व विभाग"))
        assertTrue("PAN card includes PAN No.", panCard.contains("PAN No.: 601234567"))

        val nidCard = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "",
            categoryKey = "national_id",
            isBackSide = false,
            fallback = com.example.scanner.CitizenshipFallbackContext(
                docNumber = "123-456-789-0",
                holderNameEn = "SAMIR AHMAD"
            )
        )
        assertTrue("National ID includes NID header", nidCard.contains("राष्ट्रिय परिचयपत्र"))
        assertTrue("National ID includes NIN", nidCard.contains("NIN: 123-456-789-0"))

        val lalpurjaCard = com.example.scanner.CitizenshipCardFormatter.formatSectionForDisplay(
            rawText = "कित्ता नं.: 412\nक्षेत्रफल: 0-5-0",
            categoryKey = "lalpurja",
            isBackSide = false,
            fallback = com.example.scanner.CitizenshipFallbackContext(
                docNumber = "LP-8891",
                holderNameEn = "SAMIR AHMAD"
            )
        )
        assertTrue("Lalpurja includes Land Revenue header", lalpurjaCard.contains("मालपोत कार्यालय"))
        assertTrue("Lalpurja preserves Kitta No.", lalpurjaCard.contains("412"))
    }

    @Test
    fun `share helper safely handles missing files empty lists clipboard and filename sanitization`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Never throws on clipboard copy (even huge text)
        com.example.util.ShareHelper.copyToClipboard(context, "Test", "A".repeat(60_000))

        // Never throws on nonexistent single/multiple files or PDF
        val missing = File(context.cacheDir, "does_not_exist_${System.currentTimeMillis()}.jpg")
        com.example.util.ShareHelper.shareFile(context, missing, "image/jpeg", "Missing")
        com.example.util.ShareHelper.shareMultipleFiles(context, emptyList(), "image/jpeg", "Empty")
        com.example.util.ShareHelper.shareMultipleFiles(context, listOf(missing), "image/jpeg", "MissingList")
        com.example.util.ShareHelper.shareFileToGmail(context, missing, "user@example.com", "Sub", "Body", "Title")
        com.example.util.ShareHelper.openPdfExternal(context, missing)

        // Filename sanitization strips illegal path characters cleanly
        assertEquals("Nepal_Citizenship_01", com.example.util.ShareHelper.sanitizeFileName("Nepal/Citizenship: 01"))
        assertEquals("document", com.example.util.ShareHelper.sanitizeFileName("///..."))
    }
}
