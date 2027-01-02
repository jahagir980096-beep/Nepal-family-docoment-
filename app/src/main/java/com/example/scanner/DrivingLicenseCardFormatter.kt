package com.example.scanner

import com.example.util.NepaliCalendar

/**
 * Formats noisy/multi-column Nepal Driving License (सवारी चालक अनुमतिपत्र — DOTM)
 * OCR (Front & Back) into an authentic, structured card-style layout matching Nepal's
 * official Smart Driving License:
 * - Official header ("GOVERNMENT OF NEPAL • DEPT. OF TRANSPORT MANAGEMENT")
 * - Title ("DRIVING LICENSE • सवारी चालक अनुमतिपत्र")
 * - D.L. No., Categories (A, B, K, C, C1, D, E, F, G, H, I, J1-J5), Name, Blood Group (B.G.),
 *   DOB, Citizenship No., Father/Husband's Name, Address, D.O.I. | D.O.E., Passport No., Contact, Office.
 * - Back side diagram with clear Category legend (e.g., Cat A: Motorcycle/Scooter, Cat B: Car/Jeep/Van).
 */
object DrivingLicenseCardFormatter {

    val NEPAL_CATEGORY_ORDER: List<String> = listOf(
        "A", "K", "B", "C", "C1", "D", "E", "F", "G",
        "H", "H1", "H2", "I", "I1", "I2", "I3",
        "J1", "J2", "J3", "J4", "J5"
    )

    val NEPAL_CATEGORY_DESCRIPTIONS: Map<String, String> = linkedMapOf(
        "A" to "Motorcycle, Scooter, Moped (मोटरसाइकल / स्कुटर)",
        "K" to "Scooter, Moped (स्कुटर / मोपेड)",
        "B" to "Car, Jeep, Delivery Van (कार / जिप / भ्यान)",
        "C" to "Tempo, Auto Rickshaw (टेम्पो / अटो)",
        "C1" to "E-Rickshaw (ई-रिक्सा)",
        "D" to "Power Tiller (पावर टिलर)",
        "E" to "Tractor (ट्रयाक्टर)",
        "F" to "Minibus, Minitruck (मिनिबस / मिनिट्रक)",
        "G" to "Truck, Bus, Lorry (ट्रक / बस)",
        "H" to "Road Roller, Dozer (रोड रोलर / डोजर)",
        "H1" to "Dozer (डोजर)",
        "H2" to "Road Roller (रोड रोलर)",
        "I" to "Crane, Fire Brigade, Loader (क्रेन / लोडर)",
        "I1" to "Crane (क्रेन)",
        "I2" to "Fire Brigade (दमकल)",
        "I3" to "Loader (लोडर)",
        "J1" to "Loader (लोडर)",
        "J2" to "Excavator (एक्स्काभेटर)",
        "J3" to "Backhoe Loader (ब्याकहो लोडर)",
        "J4" to "Grader (ग्रेडर)",
        "J5" to "Forklift (फोर्कलिफ्ट)"
    )

    private val VALID_CODES: Set<String> = NEPAL_CATEGORY_DESCRIPTIONS.keys

    private val NEPALI_TO_CODE: Map<String, String> = mapOf(
        "क" to "A",
        "ख" to "B",
        "ग" to "C",
        "घ" to "D",
        "ङ" to "E",
        "च" to "F",
        "छ" to "G",
        "ज" to "H",
        "झ" to "I",
        "ट" to "K"
    )

    fun looksLikeDrivingLicense(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        val lower = t.lowercase()
        val hits = listOf(
            "driving license", "driving licence", "driver's license",
            "transport management", "d.l. no", "d.l.no", "dl no",
            "d.o.i", "d.o.e", "b.g.", "blood group", "category",
            "सवारी चालक", "अनुमतिपत्र", "यातायात व्यवस्था"
        ).count { lower.contains(it) || t.contains(it) }
        return hits >= 2 || lower.contains("driving license") || lower.contains("driving licence") || t.contains("सवारी चालक")
    }

    fun looksLikeDrivingLicenseBack(text: String): Boolean {
        val t = text.trim()
        if (t.isBlank()) return false
        val lower = t.lowercase()
        return t.startsWith("Driving License (Back") ||
            (lower.contains("motorcycle") && lower.contains("scooter") && !lower.contains("d.l. no"))
    }

    /**
     * Extracts Nepal Driving License categories (e.g., A, B, K, C, F, G) from OCR text.
     * Supports labeled lines ("Category: A, B", "Cat: A B K", "वर्ग: A, B", "वर्ग: क, ख"),
     * multi-line label + value pairs, and smart-card bottom category rows.
     */
    fun extractLicenseCategories(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val found = linkedSetOf<String>()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }

        fun parseTokensInto(segment: String) {
            val cleaned = NepaliCalendar.toAsciiDigits(segment)
                .replace("|", " ")
                .replace("(", " ")
                .replace(")", " ")
                .trim()
            if (cleaned.isBlank()) return

            // Split by comma, slash, whitespace, ampersand, hyphen, plus
            val tokens = cleaned.split(Regex("""[\s,;/&+]+""")).filter { it.isNotBlank() }
            for (rawTok in tokens) {
                val tok = rawTok.trim('.', ':', 'ः', '-', '_')
                if (tok.isEmpty()) continue
                val upper = tok.uppercase()
                // Stop if we hit the next field label on the same line
                if (upper in setOf("D.O.I", "DOI", "D.O.E", "DOE", "DOB", "D.O.B", "B.G", "BG", "BLOOD", "NAME", "ADDRESS", "OFFICE", "CONTACT", "PHONE", "CITIZENSHIP", "PASSPORT", "ISSUED", "EXPIRY")) {
                    break
                }
                if (upper in VALID_CODES) {
                    found.add(upper)
                } else if (tok in NEPALI_TO_CODE) {
                    NEPALI_TO_CODE[tok]?.let { found.add(it) }
                } else if (upper.length in 2..4 && upper.all { it in "ABKDEFGH" } && upper !in setOf("BAG", "BAD", "BED", "CAB", "DAD", "FED", "AGE", "ADD", "FEE", "BEE", "HEAD", "DEAD", "FACE", "CAFE", "FADE", "FEED", "DEAF")) {
                    // Handle merged OCR like "AB" or "ABK" directly after "Category:"
                    upper.forEach { ch ->
                        val s = ch.toString()
                        if (s in VALID_CODES) found.add(s)
                    }
                }
            }
        }

        val labelRegex = Regex("""(?i)(?:categories|category|cat\.?|vehicle\s*class|class|वर्ग|श्रेणी)\s*[:ः.\-]?\s*(.*)$""")
        for (i in lines.indices) {
            val line = lines[i]
            for (seg in line.split("|")) {
                val m = labelRegex.find(seg.trim())
                if (m != null) {
                    val after = m.groupValues[1].trim()
                    if (after.isNotBlank()) {
                        parseTokensInto(after)
                    }
                    if (found.isEmpty()) {
                        // Look at the immediate next line if value wrapped below label
                        val next = lines.getOrNull(i + 1)?.trim().orEmpty()
                        if (next.isNotBlank() && !next.contains(":") && next.length <= 24) {
                            parseTokensInto(next)
                        }
                    }
                }
            }
            // Also catch formatted Back card legend lines like "Cat A: Motorcycle..."
            val catDetailMatch = Regex("""(?i)^Cat(?:egory)?\s+([A-K][1-5]?)\s*[:\-]""").find(line)
            if (catDetailMatch != null) {
                val code = catDetailMatch.groupValues[1].uppercase()
                if (code in VALID_CODES) found.add(code)
            }
        }

        // Fallback for Nepal Smart License cards where OCR reads the bottom box simply as "A  B" or "A, B"
        if (found.isEmpty() && looksLikeDrivingLicense(rawText)) {
            for (line in lines) {
                if (line.contains(":") || line.length > 18) continue
                val toks = line.trim().split(Regex("""[\s,/]+""")).filter { it.isNotBlank() }
                if (toks.isNotEmpty() && toks.size <= 5 && toks.all { it.uppercase() in VALID_CODES || it in NEPALI_TO_CODE }) {
                    toks.forEach { t ->
                        val u = t.uppercase()
                        if (u in VALID_CODES) found.add(u)
                        else NEPALI_TO_CODE[t]?.let { found.add(it) }
                    }
                }
            }
        }

        return found.sortedBy { code ->
            val idx = NEPAL_CATEGORY_ORDER.indexOf(code)
            if (idx >= 0) idx else 999
        }
    }

    fun extractBloodGroup(rawText: String): String? {
        if (rawText.isBlank()) return null
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val bgRegex = Regex("""(?i)\b(AB|A|B|O|0)\s*([+-]|ve|pos|neg)\b""")
        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()
            if (lower.contains("b.g") || lower.contains("blood") || lower.contains("bg:") || lower.contains("bg ") || line.contains("रक्त")) {
                val seg = line.split("|").firstOrNull { s ->
                    val sl = s.lowercase()
                    sl.contains("b.g") || sl.contains("blood") || sl.contains("bg") || s.contains("रक्त")
                } ?: line
                val after = if (seg.contains(":")) seg.substringAfter(":") else seg
                val hit = bgRegex.find(after) ?: lines.getOrNull(i + 1)?.let { bgRegex.find(it) }
                if (hit != null) {
                    val grp = hit.groupValues[1].uppercase().replace('0', 'O')
                    val sign = when (hit.groupValues[2].lowercase()) {
                        "+", "pos", "ve" -> "+"
                        "-", "neg" -> "-"
                        else -> hit.groupValues[2]
                    }
                    return "$grp$sign"
                }
            }
        }
        return null
    }

    fun extractLicenseNumber(rawText: String): String? {
        if (rawText.isBlank()) return null
        val ascii = NepaliCalendar.toAsciiDigits(rawText)
        val lines = ascii.lines().map { it.trim() }.filter { it.isNotBlank() }
        val smartDlRegex = Regex("""\b(\d{2}\s*-\s*\d{2}\s*-\s*\d{6,9})\b""")
        val labeledDlRegex = Regex("""(?i)(?:d\.?\s*l\.?\s*no\.?|driving\s*licen[cs]e\s*no\.?|licen[cs]e\s*no\.?|लाइसेन्स\s*नं\.?|अनुमतिपत्र\s*नं\.?)\s*[:ः.]?\s*([A-Z0-9\-/]{5,22})""")

        for (line in lines) {
            val m = labeledDlRegex.find(line)
            if (m != null) {
                val v = m.groupValues[1].replace(Regex("\\s*([-/.])\\s*"), "$1").trim()
                if (v.count(Char::isDigit) >= 5) return v
            }
        }
        return smartDlRegex.find(ascii)?.groupValues?.get(1)?.replace(Regex("\\s*-\\s*"), "-")
    }

    fun formatFrontCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("GOVERNMENT OF NEPAL • DEPT. OF TRANSPORT MANAGEMENT") &&
            trimmed.contains("DRIVING LICENSE")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        val cleaned = if (alreadyFormatted) trimmed else OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = "driving_license")
        val kv = extractKeyValues(cleaned)

        val dlNo = extractLicenseNumber(cleaned)
            ?: kv["D.L. No."]
            ?: kv["D.L. No"]
            ?: fallback.docNumber.takeIf { it.isNotBlank() }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() }

        val categoriesList = extractLicenseCategories(cleaned).ifEmpty {
            extractLicenseCategories("Category: ${fallback.licenseCategories}")
        }.ifEmpty {
            extractLicenseCategories(fallback.notes)
        }
        val categoriesStr = categoriesList.joinToString(", ").takeIf { it.isNotBlank() }
            ?: parsed.detectedLicenseCategories?.takeIf { it.isNotBlank() }
            ?: fallback.licenseCategories.takeIf { it.isNotBlank() }

        val holderName = parsed.detectedName?.takeIf { it.isNotBlank() }
            ?: kv["Name"]?.takeIf { it.isNotBlank() }
            ?: kv["Full Name"]?.takeIf { it.isNotBlank() }
            ?: fallback.holderNameEn.takeIf { it.isNotBlank() }
            ?: fallback.holderNameNe.takeIf { it.isNotBlank() }

        val bloodGroup = extractBloodGroup(cleaned)
            ?: parsed.detectedBloodGroup?.takeIf { it.isNotBlank() }
            ?: kv["B.G."]?.takeIf { it.isNotBlank() }
            ?: kv["Blood Group"]?.takeIf { it.isNotBlank() }
            ?: fallback.bloodGroup.takeIf { it.isNotBlank() }

        val dob = parsed.detectedDobAd?.takeIf { it.isNotBlank() }
            ?: parsed.detectedDob?.takeIf { it.isNotBlank() }
            ?: kv["DOB"]?.takeIf { it.isNotBlank() }
            ?: kv["D.O.B."]?.takeIf { it.isNotBlank() }
            ?: fallback.dobAdIso.takeIf { it.isNotBlank() }
            ?: fallback.dobBsIso.takeIf { it.isNotBlank() }

        val citNo = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() && it != dlNo }
            ?: kv["Citizenship No."]?.takeIf { it.isNotBlank() && it != dlNo }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() && it != dlNo }

        val father = parsed.detectedFatherName?.takeIf { it.isNotBlank() }
            ?: kv["Father/Husband"]?.takeIf { it.isNotBlank() }
            ?: kv["F/H Name"]?.takeIf { it.isNotBlank() }
            ?: fallback.fatherName.takeIf { it.isNotBlank() }

        val address = parsed.detectedAddress?.takeIf { it.isNotBlank() }
            ?: kv["Address"]?.takeIf { it.isNotBlank() }
            ?: fallback.address.takeIf { it.isNotBlank() }

        val issueDate = parsed.detectedIssueDate?.takeIf { it.isNotBlank() }
            ?: kv["D.O.I."]?.takeIf { it.isNotBlank() }
            ?: fallback.issueDateAdIso.takeIf { it.isNotBlank() }
            ?: fallback.issueDateBsIso.takeIf { it.isNotBlank() }

        val expiryDate = parsed.detectedExpiryDate?.takeIf { it.isNotBlank() }
            ?: kv["D.O.E."]?.takeIf { it.isNotBlank() }
            ?: fallback.expiryDateAdIso.takeIf { it.isNotBlank() }

        val passportNo = parsed.detectedPassportNumber?.takeIf { it.isNotBlank() && it != dlNo }
            ?: kv["Passport No."]?.takeIf { it.isNotBlank() && it != dlNo }

        val phone = parsed.detectedPhone?.takeIf { it.isNotBlank() }
            ?: kv["Contact"]?.takeIf { it.isNotBlank() }
            ?: kv["Phone"]?.takeIf { it.isNotBlank() }
            ?: fallback.phone.takeIf { it.isNotBlank() }

        val authority = parsed.detectedAuthority?.takeIf { it.isNotBlank() }
            ?: kv["Issuing Office"]?.takeIf { it.isNotBlank() }
            ?: fallback.authority.takeIf { it.isNotBlank() }

        val meaningfulCount = listOfNotNull(
            dlNo, categoriesStr, holderName, dob, address, issueDate, expiryDate, bloodGroup, citNo
        ).size
        if (!forceFormat && meaningfulCount < 2) return cleaned
        if (forceFormat && meaningfulCount < 1 && cleaned.isBlank()) return ""

        return buildString {
            appendLine("GOVERNMENT OF NEPAL • DEPT. OF TRANSPORT MANAGEMENT")
            appendLine("DRIVING LICENSE • सवारी चालक अनुमतिपत्र")

            if (!dlNo.isNullOrBlank() || !categoriesStr.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!dlNo.isNullOrBlank()) parts += "D.L. No.: $dlNo"
                if (!categoriesStr.isNullOrBlank()) parts += "Category: $categoriesStr"
                appendLine(parts.joinToString("  |  "))
            }
            if (!holderName.isNullOrBlank() || !bloodGroup.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!holderName.isNullOrBlank()) parts += "Name: $holderName"
                if (!bloodGroup.isNullOrBlank()) parts += "B.G.: $bloodGroup"
                appendLine(parts.joinToString("  |  "))
            }
            if (!dob.isNullOrBlank() || !citNo.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!dob.isNullOrBlank()) parts += "D.O.B.: $dob"
                if (!citNo.isNullOrBlank()) parts += "Citizenship No.: $citNo"
                appendLine(parts.joinToString("  |  "))
            }
            if (!father.isNullOrBlank()) {
                appendLine("Father/Husband: $father")
            }
            if (!address.isNullOrBlank()) {
                appendLine("Address: $address")
            }
            if (!issueDate.isNullOrBlank() || !expiryDate.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!issueDate.isNullOrBlank()) parts += "D.O.I.: $issueDate"
                if (!expiryDate.isNullOrBlank()) parts += "D.O.E.: $expiryDate"
                appendLine(parts.joinToString("  |  "))
            }
            if (!passportNo.isNullOrBlank() || !phone.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!passportNo.isNullOrBlank()) parts += "Passport No.: $passportNo"
                if (!phone.isNullOrBlank()) parts += "Contact: $phone"
                appendLine(parts.joinToString("  |  "))
            }
            if (!authority.isNullOrBlank()) {
                appendLine("Issuing Office: $authority")
            }
        }.trim()
    }

    fun formatBackCompact(
        rawText: String,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext(),
        forceFormat: Boolean = false
    ): String {
        val trimmed = rawText.trim()
        val alreadyFormatted = trimmed.startsWith("GOVERNMENT OF NEPAL • DEPT. OF TRANSPORT MANAGEMENT") &&
            trimmed.contains("Driving License (Back")
        if (alreadyFormatted && fallback == CitizenshipFallbackContext()) return trimmed

        val cleaned = if (alreadyFormatted) trimmed else OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        val parsed = OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = "driving_license")

        val categories = extractLicenseCategories(cleaned).ifEmpty {
            extractLicenseCategories("Category: ${fallback.licenseCategories}")
        }.ifEmpty {
            extractLicenseCategories(fallback.notes)
        }
        val dlNo = extractLicenseNumber(cleaned)
            ?: fallback.docNumber.takeIf { it.isNotBlank() }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() }
        val authority = parsed.detectedAuthority?.takeIf { it.isNotBlank() }
            ?: fallback.authority.takeIf { it.isNotBlank() }
            ?: "Department of Transport Management, Nepal"
        val issueDate = parsed.detectedIssueDate?.takeIf { it.isNotBlank() }
            ?: fallback.issueDateAdIso.takeIf { it.isNotBlank() }
            ?: fallback.issueDateBsIso.takeIf { it.isNotBlank() }
        val expiryDate = parsed.detectedExpiryDate?.takeIf { it.isNotBlank() }
            ?: fallback.expiryDateAdIso.takeIf { it.isNotBlank() }

        val meaningfulCount = listOfNotNull(
            categories.takeIf { it.isNotEmpty() },
            dlNo,
            issueDate,
            expiryDate
        ).size
        if (!forceFormat && meaningfulCount < 1) return cleaned

        return buildString {
            appendLine("GOVERNMENT OF NEPAL • DEPT. OF TRANSPORT MANAGEMENT")
            appendLine("Driving License (Back • वर्ग विवरण)")
            if (!dlNo.isNullOrBlank()) {
                appendLine("D.L. No.: $dlNo")
            }
            if (categories.isNotEmpty()) {
                appendLine("Category: ${categories.joinToString(", ")}")
                categories.forEach { code ->
                    val desc = NEPAL_CATEGORY_DESCRIPTIONS[code]
                    if (!desc.isNullOrBlank()) {
                        appendLine("Cat $code: $desc")
                    }
                }
            }
            if (!issueDate.isNullOrBlank() || !expiryDate.isNullOrBlank()) {
                val parts = mutableListOf<String>()
                if (!issueDate.isNullOrBlank()) parts += "D.O.I.: $issueDate"
                if (!expiryDate.isNullOrBlank()) parts += "D.O.E.: $expiryDate"
                appendLine(parts.joinToString("  |  "))
            }
            if (!authority.isNullOrBlank()) {
                appendLine("Issuing Office: $authority")
            }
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
}
