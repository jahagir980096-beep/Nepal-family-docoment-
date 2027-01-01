package com.example.data.demo

import com.example.data.BankAccountCodec
import com.example.data.BankAccountMeta
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.util.NepaliCalendar
import java.util.Calendar
import java.util.Locale

/**
 * In-memory sample data displayed STRICTLY during Guest Demo Mode so visitors can
 * preview how family members, multi-person category lists, digital ID cards, QR codes,
 * single-line OCR summaries, expiry alerts, and birthday reminders work.
 *
 * NEVER written to the real Room SQLite database.
 */
object GuestDemoData {

    private fun isoOffsetFromToday(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun dobYearsAgoWithDayOffset(yearsAgo: Int, daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.YEAR, -yearsAgo)
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun sampleMembers(): List<FamilyMemberEntity> {
        val jahangirDobAd = dobYearsAgoWithDayOffset(yearsAgo = 30, daysOffset = 4) // Birthday in 4 days!
        val rukaiyaDobAd = "1999-03-14"
        val aaravDobAd = dobYearsAgoWithDayOffset(yearsAgo = 6, daysOffset = 0) // Birthday today!

        return listOf(
            FamilyMemberEntity(
                id = -1L,
                fullName = "Ramesh Shrestha",
                relationship = "Self",
                dobAdIso = jahangirDobAd,
                dobBsIso = NepaliCalendar.adIsoToBs(jahangirDobAd)?.toIsoString(),
                dobInputMode = "BS",
                gender = "Male",
                address = "Kathmandu-10, Bagmati",
                phone = "9800001122",
                notes = "DEMO family head"
            ),
            FamilyMemberEntity(
                id = -2L,
                fullName = "Sita Shrestha",
                relationship = "Spouse",
                dobAdIso = rukaiyaDobAd,
                dobBsIso = NepaliCalendar.adIsoToBs(rukaiyaDobAd)?.toIsoString(),
                dobInputMode = "BS",
                gender = "Female",
                address = "Kathmandu-10, Bagmati",
                phone = "9800003344",
                notes = "DEMO profile"
            ),
            FamilyMemberEntity(
                id = -3L,
                fullName = "Aarav Shrestha",
                relationship = "Son",
                dobAdIso = aaravDobAd,
                dobBsIso = NepaliCalendar.adIsoToBs(aaravDobAd)?.toIsoString(),
                dobInputMode = "BS",
                gender = "Male",
                address = "Kathmandu-10, Bagmati",
                phone = "",
                notes = "DEMO child profile"
            )
        )
    }

    fun sampleDocuments(categories: List<DocumentCategoryEntity>): List<DocumentEntity> {
        fun catId(key: String): Long =
            categories.find { !it.isCustom && it.key == key }?.id
                ?: categories.firstOrNull()?.id
                ?: 1L

        val expSoonAd = isoOffsetFromToday(12)       // Expiring soon (12 days)
        val expiredAd = isoOffsetFromToday(-10)      // Expired (10 days ago)
        val validFarAd = isoOffsetFromToday(950)     // Valid long-term
        val validMidAd = isoOffsetFromToday(420)
        val issuedAd = isoOffsetFromToday(-720)
        val issuedBs = NepaliCalendar.adIsoToBs(issuedAd)?.toIsoString()

        return listOf(
            // Citizenship (2 people — shows multi-person list!)
            DocumentEntity(
                id = -101L,
                memberId = -1L,
                categoryId = catId("citizenship"),
                name = "Citizenship Certificate",
                documentNumber = "27-01-74-09821",
                issueDateAdIso = "2017-06-15",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2017-06-15")?.toIsoString(),
                issuingAuthority = "DAO Kathmandu",
                notes = "DEMO • District Administration Office",
                ocrText = "Citizenship No: 27-01-74-09821 | Name: Ramesh Shrestha | Address: Kathmandu-10"
            ),
            DocumentEntity(
                id = -102L,
                memberId = -2L,
                categoryId = catId("citizenship"),
                name = "Citizenship Certificate",
                documentNumber = "27-01-76-04312",
                issueDateAdIso = "2019-09-20",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2019-09-20")?.toIsoString(),
                issuingAuthority = "DAO Kathmandu",
                notes = "DEMO • Permanent Kathmandu",
                ocrText = "Citizenship No: 27-01-76-04312 | Name: Sita Shrestha | Address: Kathmandu-10"
            ),

            // National ID (2 people)
            DocumentEntity(
                id = -103L,
                memberId = -1L,
                categoryId = catId("national_id"),
                name = "National ID Card",
                documentNumber = "NID-884-219-004",
                issueDateAdIso = issuedAd,
                issueDateBsIso = issuedBs,
                issuingAuthority = "Dept. of National ID",
                notes = "DEMO • Biometric Verified",
                ocrText = "NID: 884-219-004 | Holder: Ramesh Shrestha | Government of Nepal"
            ),
            DocumentEntity(
                id = -104L,
                memberId = -2L,
                categoryId = catId("national_id"),
                name = "National ID Card",
                documentNumber = "NID-884-552-119",
                issueDateAdIso = issuedAd,
                issueDateBsIso = issuedBs,
                issuingAuthority = "Dept. of National ID",
                notes = "DEMO • Biometric Verified",
                ocrText = "NID: 884-552-119 | Holder: Sita Shrestha | Government of Nepal"
            ),

            // Passport (2 people — 1 valid, 1 expiring soon!)
            DocumentEntity(
                id = -105L,
                memberId = -1L,
                categoryId = catId("passport"),
                name = "e-Passport",
                documentNumber = "PA1492817",
                issueDateAdIso = "2020-04-12",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2020-04-12")?.toIsoString(),
                expiryDateAdIso = validFarAd,
                expiryDateBsIso = NepaliCalendar.adIsoToBs(validFarAd)?.toIsoString(),
                issuingAuthority = "Dept. of Passports, KTM",
                notes = "DEMO • 34 Pages",
                ocrText = "Passport No: PA1492817 | Name: Ramesh Shrestha | Nationality: NEP"
            ),
            DocumentEntity(
                id = -106L,
                memberId = -2L,
                categoryId = catId("passport"),
                name = "e-Passport",
                documentNumber = "PA1938442",
                issueDateAdIso = "2017-01-10",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2017-01-10")?.toIsoString(),
                expiryDateAdIso = expSoonAd,
                expiryDateBsIso = NepaliCalendar.adIsoToBs(expSoonAd)?.toIsoString(),
                issuingAuthority = "Dept. of Passports, KTM",
                notes = "DEMO • Renew soon!",
                ocrText = "Passport No: PA1938442 | Name: Sita Shrestha | Expiring Soon"
            ),

            // Birth Certificate (2 people)
            DocumentEntity(
                id = -107L,
                memberId = -3L,
                categoryId = catId("birth_cert"),
                name = "Birth Registration",
                documentNumber = "2076-021-00491",
                issueDateAdIso = "2021-02-08",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2021-02-08")?.toIsoString(),
                issuingAuthority = "Ward Office 10, KTM",
                notes = "DEMO • School admission copy",
                ocrText = "Reg No: 2076-021-00491 | Child: Aarav Shrestha | Ward 10 Kathmandu"
            ),
            DocumentEntity(
                id = -108L,
                memberId = -1L,
                categoryId = catId("birth_cert"),
                name = "Birth Registration",
                documentNumber = "2052-014-01822",
                issueDateAdIso = "1998-05-11",
                issueDateBsIso = NepaliCalendar.adIsoToBs("1998-05-11")?.toIsoString(),
                issuingAuthority = "Ward Office 10, KTM",
                notes = "DEMO • Original archived",
                ocrText = "Reg No: 2052-014-01822 | Name: Ramesh Shrestha"
            ),

            // Driving License (Expired alert demo!)
            DocumentEntity(
                id = -109L,
                memberId = -1L,
                categoryId = catId("driving_license"),
                name = "Smart Driving License",
                documentNumber = "01-06-00491827",
                issueDateAdIso = "2021-08-18",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2021-08-18")?.toIsoString(),
                expiryDateAdIso = expiredAd,
                expiryDateBsIso = NepaliCalendar.adIsoToBs(expiredAd)?.toIsoString(),
                issuingAuthority = "DOTM Bagmati",
                notes = "DEMO • Category A, B",
                ocrText = "License No: 01-06-00491827 | Holder: Ramesh Shrestha | Cat: A, B"
            ),

            // PAN Card
            DocumentEntity(
                id = -110L,
                memberId = -1L,
                categoryId = catId("pan_card"),
                name = "Personal PAN Card",
                documentNumber = "609412837",
                issueDateAdIso = "2019-11-04",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2019-11-04")?.toIsoString(),
                issuingAuthority = "Inland Revenue Dept.",
                notes = "DEMO • Tax registration",
                ocrText = "PAN: 609412837 | Name: Ramesh Shrestha | IRD Nepal"
            ),

            // Educational Certificates (2 people!)
            DocumentEntity(
                id = -111L,
                memberId = -1L,
                categoryId = catId("educational"),
                name = "SEE / SLC Certificate",
                documentNumber = "SEE-071-88421",
                issueDateAdIso = "2015-07-02",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2015-07-02")?.toIsoString(),
                issuingAuthority = "NEB Nepal",
                notes = "DEMO • First Division",
                ocrText = "Symbol No: 07188421 | Name: Ramesh Shrestha | NEB"
            ),
            DocumentEntity(
                id = -112L,
                memberId = -2L,
                categoryId = catId("educational"),
                name = "+2 Character Certificate",
                documentNumber = "NEB-074-33109",
                issueDateAdIso = "2018-08-22",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2018-08-22")?.toIsoString(),
                issuingAuthority = "NEB Nepal",
                notes = "DEMO • Management",
                ocrText = "Reg: NEB-074-33109 | Name: Sita Shrestha"
            ),

            // Lalpurja (Land Ownership)
            DocumentEntity(
                id = -113L,
                memberId = -1L,
                categoryId = catId("lalpurja"),
                name = "Lalpurja (Land Deed)",
                documentNumber = "Kitta 42-KA",
                issueDateAdIso = "2022-03-19",
                issueDateBsIso = NepaliCalendar.adIsoToBs("2022-03-19")?.toIsoString(),
                issuingAuthority = "Malpot Office Lalitpur",
                notes = "DEMO • 0-4-2-0 Ropani",
                ocrText = "Malpot Lalitpur | Kitta: 42-KA | Owner: Ramesh Shrestha"
            ),

            // Medical / Insurance
            DocumentEntity(
                id = -114L,
                memberId = -3L,
                categoryId = catId("insurance"),
                name = "Health Insurance Policy",
                documentNumber = "HIB-9921048",
                issueDateAdIso = issuedAd,
                issueDateBsIso = issuedBs,
                expiryDateAdIso = validMidAd,
                expiryDateBsIso = NepaliCalendar.adIsoToBs(validMidAd)?.toIsoString(),
                issuingAuthority = "Health Insurance Board",
                notes = "DEMO • Family coverage",
                ocrText = "Policy: HIB-9921048 | Member: Aarav Shrestha | Active"
            ),

            // === 5 DEMO NEPAL BANK ACCOUNTS (Direct Share + Bank Logos!) ===
            DocumentEntity(
                id = -115L,
                memberId = -1L,
                categoryId = catId("bank"),
                name = "NIC Asia Bank",
                documentNumber = "0415750123456001",
                issuingAuthority = "New Baneshwor, KTM",
                notes = BankAccountCodec.encodeNotes(
                    BankAccountMeta(
                        bankKey = "nic_asia",
                        accountHolder = "Ramesh Shrestha",
                        accountType = "Saving",
                        swiftCode = "NICENPKA",
                        userNote = "DEMO Primary"
                    )
                )
            ),
            DocumentEntity(
                id = -116L,
                memberId = -1L,
                categoryId = catId("bank"),
                name = "Nabil Bank",
                documentNumber = "0101017500891",
                issuingAuthority = "Durbar Marg, KTM",
                notes = BankAccountCodec.encodeNotes(
                    BankAccountMeta(
                        bankKey = "nabil",
                        accountHolder = "Ramesh Shrestha",
                        accountType = "Salary",
                        swiftCode = "NARBNPKA",
                        userNote = "DEMO Salary"
                    )
                )
            ),
            DocumentEntity(
                id = -117L,
                memberId = -2L,
                categoryId = catId("bank"),
                name = "Global IME Bank",
                documentNumber = "11807010023456",
                issuingAuthority = "Lazimpat, KTM",
                notes = BankAccountCodec.encodeNotes(
                    BankAccountMeta(
                        bankKey = "global_ime",
                        accountHolder = "Sita Shrestha",
                        accountType = "Saving",
                        swiftCode = "GLBBNPKA",
                        userNote = "DEMO Family"
                    )
                )
            ),
            DocumentEntity(
                id = -118L,
                memberId = -1L,
                categoryId = catId("bank"),
                name = "Rastriya Banijya Bank",
                documentNumber = "1120004829101",
                issuingAuthority = "Thapathali, KTM",
                notes = BankAccountCodec.encodeNotes(
                    BankAccountMeta(
                        bankKey = "rbb",
                        accountHolder = "Ramesh Shrestha",
                        accountType = "Current",
                        swiftCode = "RBBANPKA",
                        userNote = "DEMO Business"
                    )
                )
            ),
            DocumentEntity(
                id = -119L,
                memberId = -1L,
                categoryId = catId("bank"),
                name = "eSewa",
                documentNumber = "9800001122",
                issuingAuthority = "Digital Wallet",
                notes = BankAccountCodec.encodeNotes(
                    BankAccountMeta(
                        bankKey = "esewa",
                        accountHolder = "Ramesh Shrestha",
                        accountType = "Wallet",
                        userNote = "DEMO Instant Pay"
                    )
                )
            )
        )
    }
}
