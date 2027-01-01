package com.example

import com.example.scanner.OfflineOcrEngine
import com.example.util.BsDate
import com.example.util.GitHubUpdateChecker
import com.example.util.NepaliCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun bsAdAnchorConversionMatches() {
        val bs = NepaliCalendar.adToBs(1943, 4, 14)
        assertEquals(BsDate(2000, 1, 1), bs)
        val backAd = NepaliCalendar.bsToAdIso(BsDate(2000, 1, 1))
        assertEquals("1943-04-14", backAd)
    }

    @Test
    fun bsAdRoundTripModernDate() {
        val bs = NepaliCalendar.adToBs(2027, 1, 1)
        assertNotNull(bs)
        val roundTrip = NepaliCalendar.bsToAdIso(bs!!)
        assertEquals("2027-01-01", roundTrip)
    }

    @Test
    fun nepaliDigitConversionWorks() {
        assertEquals("२०८३-०९-१७", NepaliCalendar.toNepaliDigits("2083-09-17"))
        assertEquals("2083-09-17", NepaliCalendar.toAsciiDigits("२०८३-०९-१७"))
    }

    @Test
    fun githubVersionComparisonWorks() {
        assertTrue(GitHubUpdateChecker.compareVersions("1.2.0", "1.1.9") > 0)
        assertEquals(0, GitHubUpdateChecker.compareVersions("1.0.0", "1.0.0"))
        assertTrue(GitHubUpdateChecker.compareVersions("0.9.5", "1.0.0") < 0)
    }

    @Test
    fun ocrSmartFieldExtractionParsesCitizenshipAndPassport() {
        val sample = """
            GOVERNMENT OF NEPAL
            Full Name: Sita Sharma
            DOB: 1995-04-12
            Citizenship No: 27-01-75-12345
            Address: Kathmandu-10, Bagmati
        """.trimIndent()
        val parsed = OfflineOcrEngine.parseSmartFields(sample)
        assertEquals("27-01-75-12345", parsed.documentNumber)
        assertEquals("Sita Sharma", parsed.detectedName)
        assertEquals("1995-04-12", parsed.detectedDob)
        assertEquals("Kathmandu-10, Bagmati", parsed.detectedAddress)
    }
}
