package com.example.scanner

/**
 * Formats noisy, multi-column, or MRZ-heavy Nepal Passport OCR (Bio Page Front & Address Page Back)
 * into a clean, compact, official e-Passport card layout matching Nepal's Department of Passports:
 * - Single-line official header ("GOVERNMENT OF NEPAL • MINISTRY OF FOREIGN AFFAIRS")
 * - Title ("NEPAL PASSPORT • राहदानी")
 * - Compact paired rows: Passport No. | Type, Full Name | Sex, Date of Birth | Nationality,
 *   Place of Birth, Citizenship / Personal No., Issue Date | Expiry Date, Authority.
 * - Clean Back / Address Page card: Permanent Address, Father/Mother/Spouse, Emergency Contact,
 *   Relation, Phone.
 */
object PassportCardFormatter {

    fun looksLikePassportFront(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        if (t.startsWith("GOVERNMENT OF NEPAL • MINISTRY OF FOREIGN AFFAIRS")) return true
        if (t.startsWith("NEPAL PASSPORT")) return true
        return OfflineOcrEngine.looksLikePassport(t)
    }

    fun looksLikePassportBack(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        if (t.startsWith("Nepal Passport (Address Page)")) return true
        val lower = t.lowercase()
        val hits = listOf(
            "emergency contact", "next of kin", "contact person",
            "permanent address", "relation", "father", "mother", "spouse",
            "in case of emergency", "notify"
        ).count { lower.contains(it) }
        return hits >= 2 && !lower.contains("p<npl") && !lower.contains("date of expiry")
    }

    fun formatFrontCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("GOVERNMENT OF NEPAL • MINISTRY OF FOREIGN AFFAIRS") &&
            trimmed.contains("NEPAL PASSPORT")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        // First run essential MRZ + multi-column field extraction on raw OCR
        val structured = if (alreadyFormatted) {
            trimmed
        } else {
            OfflineOcrEngine.extractEssentialPassportText(trimmed, side = "FRONT")
        }
        val parsed = OfflineOcrEngine.parseSmartFields(structured, categoryKey = "passport")
        val kv = extractKeyValues(structured)

        val passportNo = parsed.detectedPassportNumber?.takeIf { it.isNotBlank() }
            ?: kv["Passport No"]?.takeIf { it.isNotBlank() }
            ?: kv["Passport No."]?.takeIf { it.isNotBlank() }
            ?: fallback.docNumber.takeIf { it.isNotBlank() && !it.contains("-") }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() }
            ?: fallback.docNumber.takeIf { it.isNotBlank() }

        val fullName = parsed.detectedName?.takeIf { it.isNotBlank() }
            ?: kv["Name"]?.takeIf { it.isNotBlank() }
            ?: kv["Full Name"]?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameEn.takeIf { it.isNotBlank() }
            ?: fallback.holderNameNe.takeIf { it.isNotBlank() }

        val sex = normalizeSexLabel(parsed.detectedGender ?: kv["Sex"] ?: fallback.gender)
        val nationality = (parsed.detectedNationality ?: kv["Nationality"])
            ?.uppercase()
            ?.let { if (it == "NPL" || it == "NEP") "NEPALESE (NPL)" else it }
        val dob = parsed.detectedDobAd?.takeIf { it.isNotBlank() }
            ?: kv["Date of Birth"]?.takeIf { it.isNotBlank() }
            ?: kv["DOB (AD)"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedDob?.takeIf { it.isNotBlank() }
            ?: fallback.dobAdIso.takeIf { it.isNotBlank() }
            ?: fallback.dobBsIso.takeIf { it.isNotBlank() }?.let {
                com.example.util.BsDate.parseOrNull(it)?.let { bs -> com.example.util.NepaliCalendar.bsToAdIso(bs) }
            }
        val birthPlace = parsed.detectedBirthPlace?.takeIf { it.isNotBlank() }
            ?: kv["Place of Birth"]?.takeIf { it.isNotBlank() }
            ?: fallback.birthPlace.takeIf { it.isNotBlank() }
        val personalNo = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() && it != passportNo }
            ?: kv["Citizenship / Personal No"]?.takeIf { it.isNotBlank() && it != passportNo }
            ?: kv["Citizenship / Personal No."]?.takeIf { it.isNotBlank() && it != passportNo }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() && it != passportNo }
        val issueDate = parsed.detectedIssueDate?.takeIf { it.isNotBlank() }
            ?: kv["Date of Issue"]?.takeIf { it.isNotBlank() }
            ?: kv["Issued"]?.takeIf { it.isNotBlank() }
            ?: fallback.issueDateAdIso.takeIf { it.isNotBlank() }
        val expiryDate = parsed.detectedExpiryDate?.takeIf { it.isNotBlank() }
            ?: kv["Date of Expiry"]?.takeIf { it.isNotBlank() }
            ?: kv["Expiry"]?.takeIf { it.isNotBlank() }
            ?: fallback.expiryDateAdIso.takeIf { it.isNotBlank() }
        val authority = parsed.detectedAuthority?.takeIf { it.isNotBlank() }
            ?: kv["Authority"]?.takeIf { it.isNotBlank() }
            ?: fallback.authority.takeIf { it.isNotBlank() }
            ?: if (passportNo != null) "MOFA, Dept. of Passports" else null

        val meaningfulCount = listOfNotNull(passportNo, fullName, dob, expiryDate, personalNo, issueDate).size
        if (!forceFormat && meaningfulCount < 2) return structured.ifBlank { trimmed }
        if (forceFormat && meaningfulCount == 0 && structured.isBlank() && trimmed.isBlank()) return ""

        return buildString {
            appendLine("GOVERNMENT OF NEPAL • MINISTRY OF FOREIGN AFFAIRS")
            appendLine("NEPAL PASSPORT • राहदानी")

            if (!passportNo.isNullOrBlank()) {
                appendLine("Passport No.: $passportNo  |  Type: P (NPL)")
            }
            if (!fullName.isNullOrBlank()) {
                val line = buildString {
                    append("Full Name: $fullName")
                    if (!sex.isNullOrBlank()) append("  |  Sex: $sex")
                }
                appendLine(line)
            }
            if (!dob.isNullOrBlank() || !nationality.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!dob.isNullOrBlank()) parts += "DOB (AD): $dob"
                if (!nationality.isNullOrBlank()) parts += "Nationality: $nationality"
                appendLine(parts.joinToString("  |  "))
            }
            if (!birthPlace.isNullOrBlank()) {
                appendLine("Place of Birth: $birthPlace")
            }
            if (!personalNo.isNullOrBlank()) {
                appendLine("Citizenship / Personal No.: $personalNo")
            }
            if (!issueDate.isNullOrBlank() || !expiryDate.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!issueDate.isNullOrBlank()) parts += "Issued: $issueDate"
                if (!expiryDate.isNullOrBlank()) parts += "Expiry: $expiryDate"
                appendLine(parts.joinToString("  |  "))
            }
            if (!authority.isNullOrBlank()) {
                appendLine("Authority: $authority")
            }
            if (meaningfulCount == 0 && structured.isNotBlank()) {
                structured.lines().map { it.trim() }.filter { it.isNotBlank() }.take(6).forEach { appendLine(it) }
            }
        }.trim()
    }

    fun formatBackCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("Nepal Passport (Address Page)")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        val structured = if (alreadyFormatted) {
            trimmed
        } else {
            OfflineOcrEngine.extractEssentialPassportText(trimmed, side = "BACK")
        }
        val parsed = OfflineOcrEngine.parseSmartFields(structured, categoryKey = "passport")
        val kv = extractKeyValues(structured)

        val address = kv["Address"]?.takeIf { it.isNotBlank() }
            ?: kv["Permanent Address"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedAddress?.takeIf { it.isNotBlank() }
            ?: fallback.address.takeIf { it.isNotBlank() }
        val father = kv["Father's Name"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedFatherName?.takeIf { it.isNotBlank() }
            ?: fallback.fatherName.takeIf { it.isNotBlank() }
        val mother = kv["Mother's Name"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedMotherName?.takeIf { it.isNotBlank() }
            ?: fallback.motherName.takeIf { it.isNotBlank() }
        val spouse = kv["Spouse's Name"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedSpouseName?.takeIf { it.isNotBlank() }
            ?: fallback.spouseName.takeIf { it.isNotBlank() }
        val emergencyContact = kv["Emergency Contact"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedEmergencyContact?.takeIf { it.isNotBlank() }
        val relation = kv["Relation"]?.takeIf { it.isNotBlank() }
        val phone = kv["Phone"]?.takeIf { it.isNotBlank() }
            ?: parsed.detectedPhone?.takeIf { it.isNotBlank() }
            ?: fallback.phone.takeIf { it.isNotBlank() }

        val meaningfulCount = listOfNotNull(address, father, mother, spouse, emergencyContact, phone).size
        if (!forceFormat && meaningfulCount < 1) return structured.ifBlank { trimmed }
        if (forceFormat && meaningfulCount == 0 && structured.isBlank() && trimmed.isBlank()) return ""

        return buildString {
            appendLine("Nepal Passport (Address Page)")
            if (!address.isNullOrBlank()) appendLine("Permanent Address: $address")
            if (!father.isNullOrBlank()) appendLine("Father's Name: $father")
            if (!mother.isNullOrBlank()) appendLine("Mother's Name: $mother")
            if (!spouse.isNullOrBlank()) appendLine("Spouse's Name: $spouse")
            if (!emergencyContact.isNullOrBlank()) {
                val emLine = buildString {
                    append("Emergency Contact: $emergencyContact")
                    if (!relation.isNullOrBlank()) append(" ($relation)")
                }
                appendLine(emLine)
            } else if (!relation.isNullOrBlank()) {
                appendLine("Relation: $relation")
            }
            if (!phone.isNullOrBlank()) appendLine("Phone: $phone")
        }.trim()
    }

    private fun extractKeyValues(text: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        text.lines().forEach { rawLine ->
            rawLine.split("|").forEach { seg ->
                val idx = seg.indexOf(':')
                if (idx > 0) {
                    val k = seg.substring(0, idx).trim()
                    val v = seg.substring(idx + 1).trim()
                    if (k.isNotBlank() && v.isNotBlank()) {
                        map.putIfAbsent(k, v)
                    }
                }
            }
        }
        return map
    }

    private fun normalizeSexLabel(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val t = raw.trim().uppercase()
        return when {
            t == "M" || t.startsWith("MALE") || raw.contains("पुरुष") -> "Male (M)"
            t == "F" || t.startsWith("FEMALE") || raw.contains("महिला") -> "Female (F)"
            t == "X" || t.startsWith("OTHER") || raw.contains("अन्य") -> "Other"
            else -> null
        }
    }
}
