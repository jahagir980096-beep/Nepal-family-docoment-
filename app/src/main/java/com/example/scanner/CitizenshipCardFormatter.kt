package com.example.scanner

import com.example.util.NepaliCalendar

/**
 * Optional cross-side / saved-document metadata used to enrich Citizenship & Voter ID card display
 * when one side's scan missed a field (e.g., Citizenship No. on Back filling Front Side, or
 * Polling Center / Citizenship No. enriching Voter ID).
 */
data class CitizenshipFallbackContext(
    val docNumber: String = "",
    val citizenshipNumber: String = "",
    val holderNameEn: String = "",
    val holderNameNe: String = "",
    val dobBsIso: String = "",
    val dobAdIso: String = "",
    val issueDateBsIso: String = "",
    val issueDateAdIso: String = "",
    val expiryDateAdIso: String = "",
    val authority: String = "",
    val address: String = "",
    val birthPlace: String = "",
    val gender: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val spouseName: String = "",
    val pollingCenter: String = "",
    val licenseCategories: String = "",
    val bloodGroup: String = "",
    val phone: String = "",
    val docName: String = "",
    val categoryNameEn: String = "",
    val categoryNameNe: String = "",
    val notes: String = ""
)

/**
 * Formats noisy/column-split OR row-merged Nepali Citizenship Certificate OCR (Front & Back)
 * into a clean, compact, official card-style layout matching the real Nepali Citizenship card:
 * - Single-line compact header ("नेपाल सरकार • गृह मन्त्रालय • जिल्ला प्रशासन कार्यालय ...")
 * - Complete structured fields (ना.प्र.नं. | ना.कि., नाम, थर | लिङ्ग, जन्म मिति, जन्मस्थान,
 *   स्थायी बासस्थान, बाबुको नाम, आमाको नाम, पति/पत्नीको नाम) without bleeding adjacent column labels!
 * - Also delegates Passport, Voter ID, Driving License, and all other document types cleanly.
 */
object CitizenshipCardFormatter {

    fun looksLikeFront(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        if (VoterIdCardFormatter.looksLikeVoterId(t)) return false
        if (DrivingLicenseCardFormatter.looksLikeDrivingLicense(t)) return false
        val hits = listOf(
            "नेपाली नागरिकता", "नागरिकताको प्रमाणपत्र", "ना.प्र.नं", "ना. प्र. नं",
            "जन्मस्थान", "स्थायी बासस्थान", "स्थायी ठेगाना", "बाबुको नाम",
            "नेपाल सरकार", "नाम,थर", "नाम, थर"
        ).count { t.contains(it) }
        return hits >= 3
    }

    fun looksLikeBack(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        if (VoterIdCardFormatter.looksLikeVoterId(t)) return false
        if (DrivingLicenseCardFormatter.looksLikeDrivingLicense(t)) return false
        val lower = t.lowercase()
        val enHits = listOf(
            "citizenship certificate", "citizenship no", "full name", "full nanme",
            "date of birth", "permanent address", "municipality", "province"
        ).count { lower.contains(it) }
        val neHits = listOf(
            "प्रमाणपत्र दिने अधिकारी", "नागरिकता ऐन", "प्रशासकीय अधिकृत", "जारी मिति", "मिति:"
        ).count { t.contains(it) }
        return enHits >= 3 || (enHits >= 2 && neHits >= 1) || neHits >= 2
    }

    fun formatSectionForDisplay(
        rawText: String,
        categoryKey: String,
        isBackSide: Boolean,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext()
    ): String {
        val trimmed = rawText.trim()
        val hasFallback = fallback != CitizenshipFallbackContext()
        if (trimmed.isBlank() && !hasFallback) return ""

        val isPassport = categoryKey.equals("passport", ignoreCase = true)
        val isVoter = categoryKey.equals("voter_id", ignoreCase = true)
        val isCit = categoryKey.equals("citizenship", ignoreCase = true)
        val isLicense = categoryKey.equals("driving_license", ignoreCase = true)
        return when {
            isPassport && !isBackSide -> PassportCardFormatter.formatFrontCompact(trimmed, fallback, forceFormat = true)
            isPassport && isBackSide -> PassportCardFormatter.formatBackCompact(trimmed, fallback, forceFormat = true)
            isLicense && !isBackSide -> DrivingLicenseCardFormatter.formatFrontCompact(trimmed, fallback, forceFormat = true)
            isLicense && isBackSide -> DrivingLicenseCardFormatter.formatBackCompact(trimmed, fallback, forceFormat = true)
            !isBackSide && PassportCardFormatter.looksLikePassportFront(trimmed) ->
                PassportCardFormatter.formatFrontCompact(trimmed, fallback, forceFormat = true)
            isBackSide && PassportCardFormatter.looksLikePassportBack(trimmed) ->
                PassportCardFormatter.formatBackCompact(trimmed, fallback, forceFormat = true)
            !isBackSide && DrivingLicenseCardFormatter.looksLikeDrivingLicense(trimmed) ->
                DrivingLicenseCardFormatter.formatFrontCompact(trimmed, fallback, forceFormat = true)
            isBackSide && DrivingLicenseCardFormatter.looksLikeDrivingLicenseBack(trimmed) ->
                DrivingLicenseCardFormatter.formatBackCompact(trimmed, fallback, forceFormat = true)
            isVoter && !isBackSide -> VoterIdCardFormatter.formatFrontCompact(trimmed, fallback, forceFormat = true)
            isVoter && isBackSide -> VoterIdCardFormatter.formatBackCompact(trimmed, fallback, forceFormat = true)
            !isBackSide && VoterIdCardFormatter.looksLikeVoterId(trimmed) ->
                VoterIdCardFormatter.formatFrontCompact(trimmed, fallback, forceFormat = true)
            isBackSide && VoterIdCardFormatter.looksLikeVoterIdBack(trimmed) ->
                VoterIdCardFormatter.formatBackCompact(trimmed, fallback, forceFormat = true)
            !isBackSide && (isCit || looksLikeFront(trimmed)) -> formatFrontCompact(trimmed, fallback, forceFormat = isCit)
            isBackSide && (isCit || looksLikeBack(trimmed)) -> formatBackCompact(trimmed, fallback, forceFormat = isCit)
            looksLikeFront(trimmed) -> formatFrontCompact(trimmed, fallback)
            looksLikeBack(trimmed) -> formatBackCompact(trimmed, fallback)
            categoryKey.isNotBlank() -> GenericDocumentCardFormatter.formatCompact(trimmed, categoryKey, isBackSide, fallback)
            else -> trimmed
        }
    }

    /**
     * Produces a compact, complete, official-card-style Nepali Citizenship Front Side text block.
     */
    fun formatFrontCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("नेपाल सरकार • गृह मन्त्रालय") &&
            trimmed.contains("नेपाली नागरिकताको प्रमाणपत्र")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        val cleaned = if (alreadyFormatted) trimmed else OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = false)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = "citizenship")
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }
        val joinedNe = lines.joinToString("\n")
        val asciiLines = lines.map { NepaliCalendar.toAsciiDigits(it) }
        val joinedAscii = asciiLines.joinToString("\n")

        val citNoAscii = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() }?.let { NepaliCalendar.toAsciiDigits(it) }
            ?: fallback.docNumber.takeIf { it.isNotBlank() }?.let { NepaliCalendar.toAsciiDigits(it) }
        val citNoNepali = citNoAscii?.let { NepaliCalendar.toNepaliDigits(it) }

        val citType = parsed.detectedCitizenshipType?.takeIf { it.isNotBlank() }

        val district = Regex("""जिल्ला\s*[:ः.]\s*([^\n:]{2,26})""").find(joinedNe)?.groupValues?.get(1)
            ?.let { stripNepaliInline(it) }
            ?.takeIf { it.length >= 2 && !it.contains("प्रशासन") }

        val officeRaw = parsed.detectedAuthority?.takeIf { it.contains("कार्यालय") }
            ?: lines.firstNotNullOfOrNull { l ->
                val idx = l.indexOf("जिल्ला प्रशासन कार्यालय")
                if (idx >= 0) l.substring(idx).substringBefore("|").trim() else null
            }
            ?: fallback.authority.takeIf { it.contains("कार्यालय") }
            ?: district?.let { "जिल्ला प्रशासन कार्यालय $it" }
            ?: fallback.authority.takeIf { it.isNotBlank() }

        val holderName = parsed.detectedNameNe?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameNe.takeIf { it.isNotBlank() }
            ?: parsed.detectedName?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameEn.takeIf { it.isNotBlank() }

        val genderNe = lines.firstNotNullOfOrNull { line ->
            when {
                line.contains("पुरुष") -> "पुरुष"
                line.contains("महिला") -> "महिला"
                line.contains("अन्य") && (line.contains("लिङ्ग") || line.contains("लिंग")) -> "अन्य"
                else -> null
            }
        } ?: when {
            fallback.gender.contains("पुरुष") || fallback.gender.equals("Male", ignoreCase = true) -> "पुरुष"
            fallback.gender.contains("महिला") || fallback.gender.equals("Female", ignoreCase = true) -> "महिला"
            else -> null
        }

        val dobBsAscii = parsed.detectedDobBs?.takeIf { it.isNotBlank() }
            ?: fallback.dobBsIso.takeIf { it.isNotBlank() }
            ?: parsed.detectedDobAd?.takeIf { it.isNotBlank() }?.let { NepaliCalendar.adIsoToBs(it)?.toIsoString() }
            ?: fallback.dobAdIso.takeIf { it.isNotBlank() }?.let { NepaliCalendar.adIsoToBs(it)?.toIsoString() }
        val dobBsNepali = dobBsAscii?.let { NepaliCalendar.toNepaliDigits(it) }
        val dobAdFallback = parsed.detectedDobAd?.takeIf { it.isNotBlank() }
            ?: fallback.dobAdIso.takeIf { it.isNotBlank() }

        // Preserve already-formatted place lines cleanly WITHOUT corrupting "न.पा.-४" via raw regex!
        val existingBirthPlace = if (alreadyFormatted) {
            lines.firstOrNull { it.startsWith("जन्मस्थान:") }
                ?.substringAfter(":")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { cleanNepaliPlaceArtifact(it) }
        } else null
        val existingPermAddr = if (alreadyFormatted) {
            lines.firstOrNull { it.startsWith("स्थायी बासस्थान:") || it.startsWith("स्थायी ठेगाना:") }
                ?.substringAfter(":")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { cleanNepaliPlaceArtifact(it) }
        } else null

        val birthPlace: String?
        val permAddress: String

        if (alreadyFormatted) {
            birthPlace = existingBirthPlace ?: fallback.birthPlace.takeIf { it.isNotBlank() }
            permAddress = existingPermAddr
                ?: fallback.address.takeIf { it.isNotBlank() }
                ?: existingBirthPlace.orEmpty()
        } else {
            // Separate Birth Place slice ("जन्मस्थान") from Permanent Address slice ("स्थायी बासस्थान")
            // so distinct birth & permanent addresses NEVER overwrite each other (single-line OR multi-line)!
            val birthLine = lines.firstOrNull { it.contains("जन्मस्थान") && (it.contains("जिल्ला") || it.contains("न.पा.") || it.contains("गा.पा.") || it.contains("गा.वि.स.")) }
            val permLine = lines.firstOrNull { (it.contains("स्थायी बासस्थान") || it.contains("स्थायी ठेगाना")) && (it.contains("प्रदेश") || it.contains("जिल्ला") || it.contains("न.पा.") || it.contains("गा.पा.") || it.contains("गा.वि.स.")) }

            val birthBlock = birthLine ?: run {
                val bIdx = joinedNe.indexOf("जन्मस्थान")
                val pIdx = joinedNe.indexOf("स्थायी बासस्थान").takeIf { it > bIdx }
                    ?: joinedNe.indexOf("स्थायी ठेगाना").takeIf { it > bIdx } ?: -1
                if (bIdx >= 0 && pIdx > bIdx) {
                    joinedNe.substring(bIdx, pIdx).takeIf { it.contains("जिल्ला") || it.contains("न.पा.") || it.contains("गा.पा.") }
                } else null
            }
            val permBlock = permLine ?: run {
                val pIdx = joinedNe.indexOf("स्थायी बासस्थान").takeIf { it >= 0 }
                    ?: joinedNe.indexOf("स्थायी ठेगाना").takeIf { it >= 0 } ?: -1
                val endIdx = joinedNe.indexOf("जन्म मिति", startIndex = maxOf(0, pIdx)).takeIf { it > pIdx }
                    ?: joinedNe.indexOf("बाबुको नाम", startIndex = maxOf(0, pIdx)).takeIf { it > pIdx }
                    ?: joinedNe.length
                if (pIdx >= 0 && endIdx > pIdx) {
                    joinedNe.substring(pIdx, endIdx).takeIf { it.contains("प्रदेश") || it.contains("जिल्ला") || it.contains("न.पा.") || it.contains("गा.पा.") }
                } else null
            }

            val sliceBirth = birthBlock?.let { OfflineOcrEngine.buildNepaliAddressFromSlice(it, NepaliCalendar.toAsciiDigits(it)) }
            val slicePerm = permBlock?.let { OfflineOcrEngine.buildNepaliAddressFromSlice(it, NepaliCalendar.toAsciiDigits(it)) }

            val province = Regex("""प्रदेश\s*[:ः.]\s*([^\n:]{2,24})""").find(joinedNe)?.groupValues?.get(1)
                ?.let { stripNepaliInline(it) }
                ?.takeIf { it.length >= 2 }

            val (munShort, munUnit) = OfflineOcrEngine.extractNepaliMunicipalityName(joinedNe)
            val wardAscii = Regex("""वडा\s*(?:नं\.?)?\s*[:ः.]?\s*(\d{1,2})""").find(joinedAscii)?.groupValues?.get(1)
            val wardNepali = wardAscii?.let { NepaliCalendar.toNepaliDigits(it) }

            val fullAddrLine = lines.firstOrNull { line ->
                (line.contains("न.पा.-") || line.contains("गा.पा.-")) && !line.contains(":")
            }

            val cleanMunWithWard = buildString {
                if (!munShort.isNullOrBlank()) {
                    append(munShort)
                    if (!munShort.contains("न.पा.") && !munShort.contains("गा.पा.") &&
                        !munShort.contains("नगरपालिका") && !munShort.contains("गाउँपालिका") &&
                        !munShort.contains("म.न.पा.") && !munShort.contains("उ.म.न.पा.")
                    ) {
                        append(" $munUnit")
                    }
                    if (!wardNepali.isNullOrBlank() && !contains("-")) append("-$wardNepali")
                }
            }

            birthPlace = sliceBirth ?: buildString {
                when {
                    cleanMunWithWard.isNotBlank() -> {
                        append(cleanMunWithWard)
                        if (!district.isNullOrBlank() && !contains(district)) append(", $district")
                    }
                    !district.isNullOrBlank() -> append(district)
                    fallback.birthPlace.isNotBlank() -> append(fallback.birthPlace)
                }
            }.takeIf { it.isNotBlank() }

            permAddress = slicePerm?.let { base ->
                if (!province.isNullOrBlank() && !base.contains(province)) "$base ($province प्रदेश)" else base
            } ?: buildString {
                when {
                    !fullAddrLine.isNullOrBlank() -> append(fullAddrLine)
                    cleanMunWithWard.isNotBlank() -> {
                        append(cleanMunWithWard)
                        if (!district.isNullOrBlank() && !contains(district)) append(", $district")
                    }
                    !district.isNullOrBlank() -> append(district)
                    !parsed.detectedAddress.isNullOrBlank() -> append(parsed.detectedAddress)
                    fallback.address.isNotBlank() -> append(fallback.address)
                }
                if (!province.isNullOrBlank() && isNotEmpty() && !contains(province)) {
                    append(" ($province प्रदेश)")
                }
            }
        }

        val (extractedFather, extractedMother) = extractFatherAndMotherNepali(lines, holderName, parsed)
        val fatherName = extractedFather?.takeIf { it.isNotBlank() } ?: fallback.fatherName.takeIf { it.isNotBlank() }
        val motherName = extractedMother?.takeIf { it.isNotBlank() } ?: fallback.motherName.takeIf { it.isNotBlank() }
        val spouseName = parsed.detectedSpouseName?.takeIf { it.isNotBlank() } ?: fallback.spouseName.takeIf { it.isNotBlank() }

        val meaningfulCount = listOfNotNull(
            citNoNepali, holderName, dobBsNepali ?: dobAdFallback,
            permAddress.takeIf { it.isNotBlank() }, fatherName, motherName, birthPlace
        ).size
        if (!forceFormat && meaningfulCount < 2) return cleaned
        if (forceFormat && meaningfulCount == 0 && cleaned.isBlank()) return ""

        return buildString {
            val headerParts = listOfNotNull(
                "नेपाल सरकार",
                "गृह मन्त्रालय",
                officeRaw?.takeIf { it.isNotBlank() }
            )
            appendLine(headerParts.joinToString(" • "))
            appendLine("नेपाली नागरिकताको प्रमाणपत्र")

            if (!citNoNepali.isNullOrBlank()) {
                val idLine = buildString {
                    append("ना.प्र.नं.: $citNoNepali")
                    if (!citType.isNullOrBlank()) append("  |  ना.कि.: $citType")
                }
                appendLine(idLine)
            }
            if (!holderName.isNullOrBlank()) {
                val nameLine = buildString {
                    append("नाम, थर: $holderName")
                    if (!genderNe.isNullOrBlank()) append("  |  लिङ्ग: $genderNe")
                }
                appendLine(nameLine)
            }
            if (!dobBsNepali.isNullOrBlank()) {
                appendLine("जन्म मिति: $dobBsNepali (वि.सं.)")
            } else if (!dobAdFallback.isNullOrBlank()) {
                appendLine("जन्म मिति: $dobAdFallback (AD)")
            }
            if (!birthPlace.isNullOrBlank()) {
                appendLine("जन्मस्थान: $birthPlace")
            }
            if (permAddress.isNotBlank()) {
                appendLine("स्थायी बासस्थान: $permAddress")
            }
            if (!fatherName.isNullOrBlank()) {
                appendLine("बाबुको नाम, थर: $fatherName")
            }
            if (!motherName.isNullOrBlank()) {
                appendLine("आमाको नाम, थर: $motherName")
            }
            if (!spouseName.isNullOrBlank()) {
                appendLine("पति/पत्नीको नाम, थर: $spouseName")
            }
            if (meaningfulCount == 0 && cleaned.isNotBlank()) {
                lines.filterNot {
                    it.contains("नेपाल सरकार") || it.contains("गृह मन्त्रालय") || it.contains("नेपाली नागरिकताको प्रमाणपत्र")
                }.take(6).forEach { appendLine(it) }
            }
        }.trim()
    }

    /**
     * Produces a compact, clean Citizenship Back Side text block matching the official Back layout.
     */
    fun formatBackCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("Nepal Citizenship Certificate (Back)")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) {
            val hasDayMonthBug = Regex("""(?i)\b(Day|Month)\b""").containsMatchIn(trimmed)
            if (!hasDayMonthBug) return trimmed
        }

        val cleaned = if (alreadyFormatted) trimmed else OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = "citizenship")
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }

        // Officer Name + Rank (works for both separate lines and row-merged lines!)
        var officerName: String? = null
        var officerRank: String? = null
        val officerIdx = lines.indexOfFirst {
            it.contains("प्रमाणपत्र दिने अधिकारी") || it.contains("अधिकारीको") ||
                it.contains("दस्तखत") || it.startsWith("अधिकारी:")
        }
        if (officerIdx >= 0) {
            for (i in officerIdx until lines.size) {
                val l = lines[i]
                if (officerName == null && l.startsWith("अधिकारी:")) {
                    val v = l.substringAfter("अधिकारी:").trim()
                    if (v.contains("(")) {
                        officerName = v.substringBefore("(").trim().takeIf { it.length >= 3 }
                        officerRank = v.substringAfter("(").substringBefore(")").trim().takeIf { it.length >= 3 }
                    } else if (v.length >= 3) {
                        officerName = v
                    }
                }
                if (officerName == null && (l.contains("नाम:") || l.contains("नामः"))) {
                    val v = Regex("""नाम\s*[:ः]\s*([^\n:]{3,35})""").find(l)?.groupValues?.get(1)
                        ?.let { stripNepaliInline(it) }
                    if (!v.isNullOrBlank() && v.length >= 3 && !v.contains("XX", ignoreCase = true)) {
                        officerName = v
                    }
                }
                if (officerRank == null && (l.contains("दर्जा:") || l.contains("दर्जाः") || l.startsWith("दर्जा"))) {
                    val v = Regex("""दर्जा\s*[:ः]?\s*([^\n:]{3,35})""").find(l)?.groupValues?.get(1)
                        ?.let { stripNepaliInline(it) }
                    if (!v.isNullOrBlank() && v.length >= 3) officerRank = v
                }
            }
        }

        val citNo = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() }
            ?: fallback.docNumber.takeIf { it.isNotBlank() }
        val fullName = parsed.detectedName?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameEn.takeIf { it.isNotBlank() }
            ?: fallback.holderNameNe.takeIf { it.isNotBlank() }
        val sex = parsed.detectedGender?.takeIf { it.isNotBlank() }
            ?: fallback.gender.takeIf { it.isNotBlank() }
        val dobAd = parsed.detectedDobAd?.takeIf { it.isNotBlank() }
            ?: fallback.dobAdIso.takeIf { it.isNotBlank() }
            ?: parsed.detectedDobBs?.takeIf { it.isNotBlank() }?.let {
                com.example.util.BsDate.parseOrNull(it)?.let { bs -> NepaliCalendar.bsToAdIso(bs) }
            }
            ?: fallback.dobBsIso.takeIf { it.isNotBlank() }?.let {
                com.example.util.BsDate.parseOrNull(it)?.let { bs -> NepaliCalendar.bsToAdIso(bs) }
            }
            ?: parsed.detectedDob?.takeIf { it.isNotBlank() }
        val birthPlace = (parsed.detectedBirthPlace ?: fallback.birthPlace.takeIf { it.isNotBlank() })
            ?.let { cleanEnglishAddressArtifacts(it) }
            ?.takeIf { it.isNotBlank() }
        val rawAddr = parsed.detectedAddress?.takeIf { it.isNotBlank() }
            ?: fallback.address.takeIf { it.isNotBlank() }
        val address = rawAddr?.let { cleanEnglishAddressArtifacts(it) }?.takeIf { it.isNotBlank() }
        val issueDate = parsed.detectedIssueDate?.takeIf { it.isNotBlank() }
            ?: fallback.issueDateBsIso.takeIf { it.isNotBlank() }
            ?: fallback.issueDateAdIso.takeIf { it.isNotBlank() }

        val meaningfulCount = listOfNotNull(citNo, fullName, dobAd, address, issueDate, officerName).size
        if (!forceFormat && meaningfulCount < 2) return cleaned
        if (forceFormat && meaningfulCount == 0 && cleaned.isBlank()) return ""

        return buildString {
            appendLine("Nepal Citizenship Certificate (Back)")
            if (!citNo.isNullOrBlank()) {
                appendLine("Citizenship No.: $citNo")
            }
            if (!fullName.isNullOrBlank()) {
                val nameLine = buildString {
                    append("Full Name: $fullName")
                    if (!sex.isNullOrBlank()) append("  |  Sex: $sex")
                }
                appendLine(nameLine)
            }
            if (!dobAd.isNullOrBlank()) {
                appendLine("Date of Birth (AD): $dobAd")
            }
            if (!birthPlace.isNullOrBlank() && !birthPlace.equals(address, ignoreCase = true)) {
                appendLine("Birth Place: $birthPlace")
            }
            if (!address.isNullOrBlank()) {
                appendLine("Permanent Address: $address")
            }
            if (!issueDate.isNullOrBlank()) {
                val neDate = NepaliCalendar.toNepaliDigits(issueDate)
                val suffix = if (issueDate.substringBefore("-").toIntOrNull()?.let { it >= 2040 } == true) " BS" else ""
                appendLine("जारी मिति (Issue Date): $neDate ($issueDate$suffix)")
            }
            if (!officerName.isNullOrBlank()) {
                val off = if (!officerRank.isNullOrBlank()) "$officerName ($officerRank)" else officerName
                appendLine("अधिकारी: $off")
            }
            if (meaningfulCount == 0 && cleaned.isNotBlank()) {
                lines.filterNot {
                    it.contains("Nepal Citizenship Certificate") || it.contains("नेपाल सरकार")
                }.take(6).forEach { appendLine(it) }
            }
        }.trim()
    }

    internal fun stripNepaliInline(raw: String): String {
        return raw
            .substringBefore("|")
            .replace(
                Regex(
                    """(?:वडा\s*नं\.?|वडा|जिल्ला|प्रदेश|गा\.वि\.स\.|म\.न\.पा\.|उ\.म\.न\.पा\.|न\.पा\.|गा\.पा\.|महानगरपालिका|उपमहानगरपालिका|नगरपालिका|गाउँपालिका|साल|महिना|गते|लिङ्ग|लिंग|दर्जा|मिति|ठेगाना|ना\.\s*प्र\.\s*नं\.?|ना\.\s*कि\.?|मतदाता\s*नं\.?|मतदान\s*केन्द्र)\s*[:ः.;]?.*$"""
                ),
                ""
            )
            .trim(' ', ':', 'ः', ';', ',', '.', '-', '/')
    }

    /**
     * Fixes previously saved cards that had "दुहवी वडा नं:४" -> "दुहवी न.पा.-४"
     */
    internal fun cleanNepaliPlaceArtifact(raw: String): String {
        val m = Regex("""^([^\s:,-]+)\s+वडा\s*(?:नं\.?)?\s*[:ः.]?\s*([०-९0-9]{1,2})$""").find(raw.trim())
        if (m != null) {
            val mun = m.groupValues[1]
            val ward = NepaliCalendar.toNepaliDigits(m.groupValues[2])
            return "$mun न.पा.-$ward"
        }
        return raw.trim()
    }

    /**
     * Cleans any stray "Day"/"Month"/"Year" tokens from previously saved Back-side addresses
     * (e.g., "Duhabi Day, Sunsari Month, Koshi" -> "Duhabi, Sunsari, Koshi").
     */
    internal fun cleanEnglishAddressArtifacts(raw: String): String {
        return raw.split(",")
            .map { part ->
                part.replace(Regex("""(?i)\b(Day|Month|Year|Sex|Birth)\b"""), "")
                    .replace(Regex("""\s+"""), " ")
                    .trim(' ', ',', ':', ';', '-')
            }
            .filter { it.length >= 2 }
            .distinct()
            .joinToString(", ")
    }

    private fun extractFatherAndMotherNepali(
        lines: List<String>,
        holderName: String?,
        parsed: ExtractedFields
    ): Pair<String?, String?> {
        var father = parsed.detectedFatherName
        var mother = parsed.detectedMotherName
        if (!father.isNullOrBlank() && !mother.isNullOrBlank()) return father to mother

        // Column-split ML Kit fallback (where holder, father, mother appear
        // as standalone 2-3 word Devanagari names in order after the DOB/year line!)
        val dobIdx = lines.indexOfFirst { it.contains("साल") || it.contains("महिना") }
        val startIdx = if (dobIdx >= 0) dobIdx + 1 else 0
        val relativeCandidates = mutableListOf<String>()
        for (i in startIdx until lines.size) {
            val cand = lines[i].trim()
            if (cand == holderName) continue
            if (cand.contains(":") || cand.contains("ः") || cand.contains(";") || cand.contains("न.पा.") || cand.contains("गा.पा.")) continue
            if (cand.contains("पति") || cand.contains("पत्नी") || cand.contains("अधिकारीको") || cand.contains("अधिकारी:")) continue
            if (cand.any { it.isDigit() || it in '०'..'९' }) continue
            if (isPureNepaliPersonName(cand)) {
                relativeCandidates.add(cand)
            }
        }
        if (father.isNullOrBlank() && relativeCandidates.isNotEmpty()) {
            father = relativeCandidates[0]
        }
        if (mother.isNullOrBlank() && relativeCandidates.size >= 2) {
            mother = relativeCandidates[1]
        }
        return father to mother
    }

    private fun isPureNepaliPersonName(text: String): Boolean {
        if (text.length !in 4..36) return false
        if (!text.any { it in '\u0900'..'\u097F' }) return false
        val forbidden = listOf(
            "नेपाल", "सरकार", "मन्त्रालय", "जिल्ला", "प्रशासन", "कार्यालय",
            "नागरिकता", "प्रमाणपत्र", "जन्मस्थान", "स्थायी", "बासस्थान", "जन्म",
            "मिति", "बाबुको", "आमाको", "ठेगाना", "प्रदेश", "वडा", "साल",
            "महिना", "गते", "लिङ्ग", "लिंग", "पुरुष", "महिला", "वंशज", "दस्तखत",
            "अधिकारीको", "अधिकारी:", "दर्जा", "प्रशासकीय", "अधिकृत", "निर्वाचन", "आयोग",
            "मतदाता", "परिचयपत्र", "मतदान", "केन्द्र"
        )
        if (forbidden.any { text.contains(it) }) return false
        val words = text.split(Regex("\\s+")).filter { it.length >= 2 }
        return words.size in 2..4
    }
}
