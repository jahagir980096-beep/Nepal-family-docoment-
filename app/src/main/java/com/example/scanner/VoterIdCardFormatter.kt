package com.example.scanner

import com.example.util.NepaliCalendar

/**
 * Formats noisy/column-split OR row-merged Nepal Voter ID Card (मतदाता परिचयपत्र — निर्वाचन आयोग, नेपाल)
 * OCR (Front & Back) into a clean, compact, official card-style layout matching the real Nepal Voter ID card:
 * - Single-line compact header ("निर्वाचन आयोग, नेपाल")
 * - Official title ("मतदाता परिचयपत्र")
 * - Complete structured fields: मतदाता नं. | लिङ्ग, नाम, थर, जन्म मिति / उमेर, ना.प्र.नं.,
 *   बाबुको नाम, आमाको नाम, पति/पत्नीको नाम, ठेगाना (न.पा./गा.पा., वडा, जिल्ला, प्रदेश), मतदान केन्द्र!
 */
object VoterIdCardFormatter {

    fun looksLikeVoterId(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        val lower = t.lowercase()
        val neHits = listOf(
            "निर्वाचन आयोग", "मतदाता परिचयपत्र", "मतदाता नं", "मतदान केन्द्र", "बाबु/आमा", "बाबु / आमा"
        ).count { t.contains(it) }
        val enHits = listOf(
            "election commission", "voter identity", "voter id", "voter no", "polling center", "polling centre"
        ).count { lower.contains(it) }
        return neHits >= 1 || enHits >= 1
    }

    fun looksLikeVoterIdBack(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        val lower = t.lowercase()
        return t.startsWith("मतदाता परिचयपत्र (पछाडि)") ||
            t.startsWith("Nepal Voter ID Card (Back)") ||
            (t.contains("मतदान केन्द्र") && !t.contains("मतदाता नं")) ||
            (lower.contains("polling center") && !lower.contains("voter id"))
    }

    fun formatFrontCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("निर्वाचन आयोग, नेपाल") &&
            trimmed.contains("मतदाता परिचयपत्र") && !trimmed.contains("(पछाडि)")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        val cleaned = if (alreadyFormatted) trimmed else OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = "voter_id")
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }
        val joinedNe = lines.joinToString("\n")
        val asciiLines = lines.map { NepaliCalendar.toAsciiDigits(it) }
        val joinedAscii = asciiLines.joinToString("\n")

        val voterNoAscii = parsed.detectedVoterIdNumber?.takeIf { it.isNotBlank() }
            ?: fallback.docNumber.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() && !it.contains("-") && !it.contains("/") }
            ?: fallback.docNumber.takeIf { it.isNotBlank() }
        val voterNoNepali = voterNoAscii?.let { NepaliCalendar.toNepaliDigits(it) }

        val citNoAscii = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() && it != voterNoAscii }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() && it != voterNoAscii }?.let { NepaliCalendar.toAsciiDigits(it) }
        val citNoNepali = citNoAscii?.let { NepaliCalendar.toNepaliDigits(it) }

        val holderName = parsed.detectedNameNe?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameNe.takeIf { it.isNotBlank() }
            ?: parsed.detectedName?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameEn.takeIf { it.isNotBlank() }

        val genderNe = lines.firstNotNullOfOrNull { line ->
            when {
                line.contains("पुरुष") || line.contains("Male", ignoreCase = true) -> "पुरुष"
                line.contains("महिला") || line.contains("Female", ignoreCase = true) -> "महिला"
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

        val ageNepali = if (dobBsNepali == null) {
            Regex("""उमेर\s*[:ः.]?\s*(\d{1,3})""").find(joinedAscii)?.groupValues?.get(1)
                ?.let { "${NepaliCalendar.toNepaliDigits(it)} वर्ष" }
        } else null

        val fatherName = parsed.detectedFatherName?.takeIf { it.isNotBlank() }
            ?: fallback.fatherName.takeIf { it.isNotBlank() }
        val motherName = parsed.detectedMotherName?.takeIf { it.isNotBlank() }
            ?: fallback.motherName.takeIf { it.isNotBlank() }
        val spouseName = parsed.detectedSpouseName?.takeIf { it.isNotBlank() }
            ?: fallback.spouseName.takeIf { it.isNotBlank() }

        val existingAddress = if (alreadyFormatted) {
            lines.firstOrNull { it.startsWith("ठेगाना:") || it.startsWith("स्थायी ठेगाना:") }
                ?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
        } else null

        val address = existingAddress ?: buildString {
            val built = OfflineOcrEngine.buildNepaliAddressFromSlice(joinedNe, joinedAscii)
            when {
                !built.isNullOrBlank() -> append(built)
                !parsed.detectedAddress.isNullOrBlank() -> append(parsed.detectedAddress)
                fallback.address.isNotBlank() -> append(fallback.address)
            }
        }.takeIf { it.isNotBlank() }

        val existingPolling = if (alreadyFormatted) {
            lines.firstOrNull { it.startsWith("मतदान केन्द्र:") }
                ?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
        } else null
        val pollingCenter = existingPolling
            ?: parsed.detectedPollingCenter?.takeIf { it.isNotBlank() }
            ?: fallback.pollingCenter.takeIf { it.isNotBlank() }

        val officeSub = lines.firstNotNullOfOrNull { l ->
            val idx = l.indexOf("जिल्ला निर्वाचन कार्यालय")
            if (idx >= 0) l.substring(idx).substringBefore("|").trim() else null
        }

        val meaningfulCount = listOfNotNull(
            voterNoNepali, holderName, dobBsNepali ?: dobAdFallback ?: ageNepali,
            citNoNepali, address, pollingCenter, fatherName
        ).size
        if (!forceFormat && meaningfulCount < 2) return cleaned
        if (forceFormat && meaningfulCount == 0 && cleaned.isBlank()) return ""

        return buildString {
            val headerParts = listOfNotNull(
                "निर्वाचन आयोग, नेपाल",
                officeSub?.takeIf { it.isNotBlank() }
            )
            appendLine(headerParts.joinToString(" • "))
            appendLine("मतदाता परिचयपत्र")

            if (!voterNoNepali.isNullOrBlank()) {
                val idLine = buildString {
                    append("मतदाता नं.: $voterNoNepali")
                    if (!genderNe.isNullOrBlank()) append("  |  लिङ्ग: $genderNe")
                }
                appendLine(idLine)
            }
            if (!holderName.isNullOrBlank()) {
                val nameLine = buildString {
                    append("नाम, थर: $holderName")
                    if (voterNoNepali.isNullOrBlank() && !genderNe.isNullOrBlank()) {
                        append("  |  लिङ्ग: $genderNe")
                    }
                }
                appendLine(nameLine)
            }
            if (!dobBsNepali.isNullOrBlank()) {
                appendLine("जन्म मिति: $dobBsNepali (वि.सं.)")
            } else if (!dobAdFallback.isNullOrBlank()) {
                appendLine("जन्म मिति: $dobAdFallback (AD)")
            } else if (!ageNepali.isNullOrBlank()) {
                appendLine("उमेर: $ageNepali")
            }
            if (!citNoNepali.isNullOrBlank()) {
                appendLine("ना.प्र.नं.: $citNoNepali")
            }
            if (!fatherName.isNullOrBlank() && !motherName.isNullOrBlank()) {
                appendLine("बाबुको नाम: $fatherName")
                appendLine("आमाको नाम: $motherName")
            } else if (!fatherName.isNullOrBlank()) {
                appendLine("बाबुको नाम: $fatherName")
            } else if (!motherName.isNullOrBlank()) {
                appendLine("आमाको नाम: $motherName")
            }
            if (!spouseName.isNullOrBlank()) {
                appendLine("पति/पत्नीको नाम: $spouseName")
            }
            if (!address.isNullOrBlank()) {
                appendLine("ठेगाना: $address")
            }
            if (!pollingCenter.isNullOrBlank()) {
                appendLine("मतदान केन्द्र: $pollingCenter")
            }
            if (meaningfulCount == 0 && cleaned.isNotBlank()) {
                lines.filterNot { it.contains("निर्वाचन आयोग") || it == "मतदाता परिचयपत्र" }.take(6).forEach {
                    appendLine(it)
                }
            }
        }.trim()
    }

    fun formatBackCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("मतदाता परिचयपत्र (पछाडि)") ||
            trimmed.startsWith("Nepal Voter ID Card (Back)")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        val cleaned = if (alreadyFormatted) trimmed else OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = "voter_id")
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }

        val voterNo = parsed.detectedVoterIdNumber?.takeIf { it.isNotBlank() }
            ?: fallback.docNumber.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            ?: fallback.docNumber.takeIf { it.isNotBlank() }
        val citNo = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() && it != voterNo }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() && it != voterNo }
        val pollingCenter = parsed.detectedPollingCenter?.takeIf { it.isNotBlank() }
            ?: fallback.pollingCenter.takeIf { it.isNotBlank() }
        val address = parsed.detectedAddress?.takeIf { it.isNotBlank() }
            ?: fallback.address.takeIf { it.isNotBlank() }
        val issueDate = parsed.detectedIssueDate?.takeIf { it.isNotBlank() }
            ?: fallback.issueDateBsIso.takeIf { it.isNotBlank() }
            ?: fallback.issueDateAdIso.takeIf { it.isNotBlank() }

        val meaningfulCount = listOfNotNull(voterNo, citNo, pollingCenter, address, issueDate).size
        if (!forceFormat && meaningfulCount < 1) return cleaned
        if (forceFormat && meaningfulCount == 0 && cleaned.isBlank()) return ""

        return buildString {
            appendLine("मतदाता परिचयपत्र (पछाडि)")
            if (!voterNo.isNullOrBlank()) {
                appendLine("मतदाता नं.: ${NepaliCalendar.toNepaliDigits(voterNo)} ($voterNo)")
            }
            if (!citNo.isNullOrBlank()) {
                appendLine("ना.प्र.नं.: ${NepaliCalendar.toNepaliDigits(citNo)} ($citNo)")
            }
            if (!pollingCenter.isNullOrBlank()) {
                appendLine("मतदान केन्द्र: $pollingCenter")
            }
            if (!address.isNullOrBlank()) {
                appendLine("ठेगाना: $address")
            }
            if (!issueDate.isNullOrBlank()) {
                appendLine("जारी मिति: ${NepaliCalendar.toNepaliDigits(issueDate)} ($issueDate)")
            }
            if (meaningfulCount == 0 && cleaned.isNotBlank()) {
                lines.filterNot { it.contains("निर्वाचन आयोग") || it.contains("मतदाता परिचयपत्र") }.take(6).forEach {
                    appendLine(it)
                }
            }
        }.trim()
    }
}
