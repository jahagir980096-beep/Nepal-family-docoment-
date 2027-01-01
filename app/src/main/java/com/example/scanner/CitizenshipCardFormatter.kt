package com.example.scanner

import com.example.util.NepaliCalendar

/**
 * Formats noisy/column-split Nepali Citizenship Certificate OCR (both Front and Back sides)
 * into a clean, compact, official card-style text layout matching the real Nepali Citizenship card:
 * - Single-line compact header ("नेपाल सरकार • गृह मन्त्रालय • जिल्ला प्रशासन कार्यालय ...")
 * - Clean paired rows (ना.प्र.नं. | ना.कि., नाम, थर | लिङ्ग, जन्म मिति, जन्मस्थान, स्थायी बासस्थान,
 *   बाबुको नाम, आमाको नाम) — no 40-line messy dump!
 */
object CitizenshipCardFormatter {

    fun looksLikeFront(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        val hits = listOf(
            "नेपाली नागरिकता", "नागरिकताको प्रमाणपत्र", "ना.प्र.नं", "ना. प्र. नं",
            "जन्मस्थान", "स्थायी बासस्थान", "बाबुको नाम", "नेपाल सरकार", "नाम,थर", "नाम, थर"
        ).count { t.contains(it) }
        return hits >= 3
    }

    fun looksLikeBack(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        val lower = t.lowercase()
        val enHits = listOf(
            "citizenship certificate", "citizenship no", "full name", "full nanme",
            "date of birth", "permanent address", "municipality", "province"
        ).count { lower.contains(it) }
        val neHits = listOf(
            "प्रमाणपत्र दिने अधिकारी", "नागरिकता ऐन", "प्रशासकीय अधिकृत", "मिति:"
        ).count { t.contains(it) }
        return enHits >= 3 || (enHits >= 2 && neHits >= 1) || neHits >= 2
    }

    fun formatSectionForDisplay(rawText: String, categoryKey: String, isBackSide: Boolean): String {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return ""
        val isCit = categoryKey.equals("citizenship", ignoreCase = true)
        return when {
            !isBackSide && (isCit || looksLikeFront(trimmed)) -> formatFrontCompact(trimmed)
            isBackSide && (isCit || looksLikeBack(trimmed)) -> formatBackCompact(trimmed)
            looksLikeFront(trimmed) -> formatFrontCompact(trimmed)
            looksLikeBack(trimmed) -> formatBackCompact(trimmed)
            else -> trimmed
        }
    }

    /**
     * Produces a compact, official-card-style Nepali Citizenship Front Side text block.
     */
    fun formatFrontCompact(rawText: String): String {
        val trimmed = rawText.trim()
        if (trimmed.startsWith("नेपाल सरकार • गृह मन्त्रालय")) return trimmed
        val cleaned = OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = false)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned)
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }
        val asciiLines = lines.map { NepaliCalendar.toAsciiDigits(it) }

        val citNoAscii = parsed.documentNumber
        val citNoNepali = citNoAscii?.let { NepaliCalendar.toNepaliDigits(it) }
        val citType = lines.firstNotNullOfOrNull { line ->
            if (line.contains("ना.कि.") || line.contains("ना. कि.")) {
                line.substringAfter(":", "").trim().takeIf { it.isNotBlank() && !it.contains("XX", ignoreCase = true) }
            } else if (line.contains("वंशज")) "वंशज"
            else if (line.contains("अंगीकृत")) "अंगीकृत"
            else if (line.contains("जन्मसिद्ध")) "जन्मसिद्ध"
            else null
        }

        val office = parsed.detectedAuthority?.takeIf { it.contains("कार्यालय") }
            ?: lines.firstOrNull { it.contains("जिल्ला प्रशासन कार्यालय") }
            ?: lines.firstNotNullOfOrNull { line ->
                if (line.startsWith("जिल्ला") && line.contains(":")) {
                    val d = line.substringAfter(":").trim()
                    if (d.isNotBlank()) "जिल्ला प्रशासन कार्यालय $d" else null
                } else null
            }

        val holderName = parsed.detectedNameNe ?: parsed.detectedName
        val genderNe = lines.firstNotNullOfOrNull { line ->
            when {
                line.contains("पुरुष") -> "पुरुष"
                line.contains("महिला") -> "महिला"
                line.contains("अन्य") && line.contains("लिङ्ग") -> "अन्य"
                else -> null
            }
        }

        val dobBsNepali = parsed.detectedDobBs?.let { NepaliCalendar.toNepaliDigits(it) }

        // Extract Province, District, Municipality, Ward cleanly
        val province = lines.firstNotNullOfOrNull { line ->
            if (line.contains("प्रदेश") && line.contains(":")) {
                line.substringAfter("प्रदेश").substringAfter(":").substringBefore("जिल्ला").trim()
                    .takeIf { it.isNotBlank() }
            } else null
        }
        val district = lines.firstNotNullOfOrNull { line ->
            if (line.contains("जिल्ला") && line.contains(":")) {
                line.substringAfter("जिल्ला").substringAfter(":").trim()
                    .substringBefore("न.पा.").substringBefore("गा.पा.").trim()
                    .takeIf { it.isNotBlank() && !it.contains("प्रशासन") }
            } else null
        }
        val munShort = lines.firstNotNullOfOrNull { line ->
            if ((line.startsWith("न.पा.") || line.startsWith("गा.पा.") || line.startsWith("नगरपालिका") || line.startsWith("गाउँपालिका")) && line.contains(":")) {
                line.substringAfter(":").trim().takeIf { it.isNotBlank() }
            } else null
        }
        val ward = asciiLines.firstNotNullOfOrNull { line ->
            if (line.contains("वडा")) Regex("""(\d{1,2})""").find(line)?.value else null
        }?.let { NepaliCalendar.toNepaliDigits(it) }

        val fullAddrLine = lines.firstOrNull { line ->
            (line.contains("न.पा.-") || line.contains("गा.पा.-")) && !line.contains(":")
        }

        val birthPlace = listOfNotNull(munShort, district).distinct().joinToString(", ").takeIf { it.isNotBlank() }
        val permAddress = buildString {
            when {
                !fullAddrLine.isNullOrBlank() -> append(fullAddrLine)
                !munShort.isNullOrBlank() -> {
                    append(munShort)
                    if (!ward.isNullOrBlank()) append("-$ward")
                    if (!district.isNullOrBlank()) append(", $district")
                }
                !district.isNullOrBlank() -> append(district)
            }
            if (!province.isNullOrBlank() && isNotEmpty() && !contains(province)) {
                append(" ($province प्रदेश)")
            }
        }.ifBlank { parsed.detectedAddress.orEmpty() }

        // Father & Mother names (handles both row-aligned AND column-split ML Kit output)
        val (fatherName, motherName) = extractFatherAndMotherNepali(lines, holderName, parsed)

        // If we couldn't extract at least 2 real fields, return cleaned text directly
        val meaningfulCount = listOfNotNull(citNoNepali, holderName, dobBsNepali, permAddress.takeIf { it.isNotBlank() }, fatherName).size
        if (meaningfulCount < 2) return cleaned

        return buildString {
            // Compact single-line official header just like top of Citizenship Card
            val headerParts = listOfNotNull(
                "नेपाल सरकार",
                "गृह मन्त्रालय",
                office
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
            }
            if (!birthPlace.isNullOrBlank()) {
                appendLine("जन्मस्थान: $birthPlace")
            }
            if (permAddress.isNotBlank()) {
                appendLine("स्थायी ठेगाना: $permAddress")
            }
            if (!fatherName.isNullOrBlank()) {
                appendLine("बाबुको नाम, थर: $fatherName")
            }
            if (!motherName.isNullOrBlank()) {
                appendLine("आमाको नाम, थर: $motherName")
            }
        }.trim()
    }

    /**
     * Produces a compact, clean Citizenship Back Side text block matching the official Back layout.
     */
    fun formatBackCompact(rawText: String): String {
        val trimmed = rawText.trim()
        if (trimmed.startsWith("Nepal Citizenship Certificate (Back)")) return trimmed
        val cleaned = OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned)
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }

        val officerIdx = lines.indexOfFirst {
            it.contains("प्रमाणपत्र दिने अधिकारी") || it.contains("अधिकारीको") || it.contains("दस्तखत")
        }
        var officerName: String? = null
        var officerRank: String? = null
        if (officerIdx >= 0) {
            for (i in officerIdx until lines.size) {
                val l = lines[i]
                if (officerName == null && (l.startsWith("नाम:") || l.startsWith("नामः") || l.contains("नाम:") || l.contains("नामः"))) {
                    val v = l.substringAfter("नाम").trimStart(':', 'ः', ' ').trim()
                    if (v.length >= 3 && !v.contains("XX", ignoreCase = true)) officerName = v
                }
                if (officerRank == null && (l.startsWith("दर्जा") || l.contains("दर्जा:"))) {
                    val v = l.substringAfter("दर्जा").trimStart(':', 'ः', ' ').trim()
                    if (v.length >= 3) officerRank = v
                }
            }
        }

        val citNo = parsed.documentNumber
        val fullName = parsed.detectedName
        val sex = parsed.detectedGender
        val dobAd = parsed.detectedDobAd ?: parsed.detectedDob
        val address = parsed.detectedAddress
        val issueDate = parsed.detectedIssueDate

        val meaningfulCount = listOfNotNull(citNo, fullName, dobAd, address, issueDate).size
        if (meaningfulCount < 2) return cleaned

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
            if (!address.isNullOrBlank()) {
                appendLine("Permanent Address: $address")
            }
            if (!issueDate.isNullOrBlank()) {
                val neDate = NepaliCalendar.toNepaliDigits(issueDate)
                appendLine("जारी मिति (Issue Date): $neDate ($issueDate BS)")
            }
            if (!officerName.isNullOrBlank()) {
                val off = if (!officerRank.isNullOrBlank()) "$officerName ($officerRank)" else officerName
                appendLine("अधिकारी: $off")
            }
        }.trim()
    }

    private fun extractFatherAndMotherNepali(
        lines: List<String>,
        holderName: String?,
        parsed: ExtractedFields
    ): Pair<String?, String?> {
        var father = parsed.detectedFatherName
        var mother = parsed.detectedMotherName
        if (!father.isNullOrBlank() && !mother.isNullOrBlank()) return father to mother

        // Column-split ML Kit fallback (e.g. Screenshot 1 where holder, father, mother appear
        // as standalone 2-3 word Devanagari names in order after the DOB/year line!)
        val dobIdx = lines.indexOfFirst { it.contains("साल:") || it.contains("महिना:") }
        val startIdx = if (dobIdx >= 0) dobIdx + 1 else 0
        val relativeCandidates = mutableListOf<String>()
        for (i in startIdx until lines.size) {
            val cand = lines[i].trim()
            if (cand == holderName) continue
            if (cand.contains(":") || cand.contains(";") || cand.contains("न.पा.") || cand.contains("गा.पा.")) continue
            if (cand.contains("पति") || cand.contains("पत्नी") || cand.contains("अधिकारी")) continue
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
            "महिना", "गते", "लिङ्ग", "पुरुष", "महिला", "वंशज", "दस्तखत",
            "अधिकारी", "दर्जा", "प्रशासकीय", "अधिकृत", "सुनसरी", "दुहवी"
        )
        if (forbidden.any { text.contains(it) }) return false
        val words = text.split(Regex("\\s+")).filter { it.length >= 2 }
        return words.size in 2..4
    }
}
