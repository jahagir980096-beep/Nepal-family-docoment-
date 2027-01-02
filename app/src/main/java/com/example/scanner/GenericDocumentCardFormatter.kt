package com.example.scanner

import com.example.util.NepaliCalendar

/**
 * Formats ALL remaining Nepali and general document categories (National ID, PAN Card,
 * Birth/Marriage Certificate, Lalpurja, Visa, Work/Residence Permit, Educational/Mark Sheet,
 * Medical, Insurance, Other/Custom) into clean, authentic card-style structured diagrams
 * matching the official document layout — both from OCR text and from saved document metadata.
 */
object GenericDocumentCardFormatter {

    private data class CardTemplate(
        val topHeader: String,
        val cardTitle: String,
        val backTitle: String,
        val idLabel: String,
        val authorityDefault: String = ""
    )

    private fun templateFor(categoryKey: String, fallback: CitizenshipFallbackContext): CardTemplate {
        return when (categoryKey.lowercase()) {
            "national_id" -> CardTemplate(
                topHeader = "नेपाल सरकार • राष्ट्रिय परिचयपत्र तथा पञ्जीकरण विभाग",
                cardTitle = "NATIONAL IDENTITY CARD • राष्ट्रिय परिचयपत्र",
                backTitle = "National Identity Card (Back • पछाडि)",
                idLabel = "NIN",
                authorityDefault = "Dept. of National ID & Civil Registration"
            )
            "pan_card" -> CardTemplate(
                topHeader = "नेपाल सरकार • अर्थ मन्त्रालय • आन्तरिक राजस्व विभाग",
                cardTitle = "PERMANENT ACCOUNT NUMBER (PAN) • स्थायी लेखा नम्बर",
                backTitle = "PAN Card (Back • पछाडि)",
                idLabel = "PAN No.",
                authorityDefault = "Inland Revenue Department, Nepal"
            )
            "birth_cert" -> CardTemplate(
                topHeader = "नेपाल सरकार • स्थानीय पञ्जिकाधिकारीको कार्यालय",
                cardTitle = "जन्म दर्ता प्रमाणपत्र • BIRTH CERTIFICATE",
                backTitle = "Birth Certificate (Back • पछाडि)",
                idLabel = "दर्ता नं. (Reg. No.)"
            )
            "marriage_cert" -> CardTemplate(
                topHeader = "नेपाल सरकार • स्थानीय पञ्जिकाधिकारीको कार्यालय",
                cardTitle = "विवाह दर्ता प्रमाणपत्र • MARRIAGE CERTIFICATE",
                backTitle = "Marriage Certificate (Back • पछाडि)",
                idLabel = "दर्ता नं. (Reg. No.)"
            )
            "lalpurja" -> CardTemplate(
                topHeader = "नेपाल सरकार • भूमि व्यवस्था / मालपोत कार्यालय",
                cardTitle = "जग्गाधनी दर्ता प्रमाणपुर्जा • LALPURJA",
                backTitle = "लालपुर्जा नक्सा / कित्ता विवरण (Back)",
                idLabel = "पुर्जा नं."
            )
            "visa" -> CardTemplate(
                topHeader = "IMMIGRATION & VISA RECORD",
                cardTitle = "VISA • भिसा विवरण",
                backTitle = "Visa Details (Back)",
                idLabel = "Visa No."
            )
            "work_permit" -> CardTemplate(
                topHeader = "नेपाल सरकार • वैदेशिक रोजगार विभाग",
                cardTitle = "श्रम स्वीकृति • WORK PERMIT",
                backTitle = "Work Permit (Back • पछाडि)",
                idLabel = "Permit No."
            )
            "residence_permit" -> CardTemplate(
                topHeader = "RESIDENCE / ID CARD",
                cardTitle = "RESIDENCE PERMIT • बसोबास अनुमतिपत्र",
                backTitle = "Residence Permit (Back)",
                idLabel = "ID / Permit No."
            )
            "educational" -> CardTemplate(
                topHeader = "ACADEMIC / EDUCATIONAL RECORD",
                cardTitle = "शैक्षिक प्रमाणपत्र • EDUCATIONAL CERTIFICATE",
                backTitle = "Educational Certificate (Back)",
                idLabel = "Symbol / Reg. No."
            )
            "marksheet" -> CardTemplate(
                topHeader = "ACADEMIC TRANSCRIPT / GRADE SHEET",
                cardTitle = "लब्धाङ्कपत्र • ACADEMIC MARK SHEET",
                backTitle = "Academic Mark Sheet (Back)",
                idLabel = "Symbol / Reg. No."
            )
            "medical" -> CardTemplate(
                topHeader = "HEALTH & MEDICAL RECORD",
                cardTitle = "स्वास्थ्य कागजात • MEDICAL DOCUMENT",
                backTitle = "Medical Record (Back)",
                idLabel = "Patient / Ref. No."
            )
            "insurance" -> CardTemplate(
                topHeader = "INSURANCE POLICY CARD",
                cardTitle = "बीमा कागजात • INSURANCE POLICY",
                backTitle = "Insurance Policy (Back)",
                idLabel = "Policy No."
            )
            else -> {
                val title = listOf(fallback.categoryNameEn, fallback.categoryNameNe)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" • ")
                    .ifBlank { fallback.docName.ifBlank { "DOCUMENT CARD • कागजात विवरण" } }
                CardTemplate(
                    topHeader = "NEPAL FAMILY VAULT • OFFICIAL RECORD",
                    cardTitle = title,
                    backTitle = "$title (Back)",
                    idLabel = "Document No."
                )
            }
        }
    }

    fun formatCompact(
        rawText: String,
        categoryKey: String,
        isBackSide: Boolean,
        fallback: CitizenshipFallbackContext = CitizenshipFallbackContext()
    ): String {
        val trimmed = rawText.trim()
        val tpl = templateFor(categoryKey, fallback)
        if (trimmed.startsWith(tpl.topHeader) && fallback == CitizenshipFallbackContext()) {
            return trimmed
        }

        val cleaned = if (trimmed.isNotBlank()) {
            OfflineOcrEngine.cleanOcrOutput(trimmed, allowLatin = true)
        } else ""
        val parsed = if (cleaned.isNotBlank()) {
            OfflineOcrEngine.parseSmartFields(cleaned, categoryKey = categoryKey)
        } else ExtractedFields("")

        val docNo = fallback.docNumber.takeIf { it.isNotBlank() }
            ?: parsed.documentNumber?.takeIf { it.isNotBlank() }
        val citNo = parsed.detectedCitizenshipNumber?.takeIf { it.isNotBlank() && it != docNo }
            ?: fallback.citizenshipNumber.takeIf { it.isNotBlank() && it != docNo }
        val holderName = buildString {
            val en = parsed.detectedName?.takeIf { it.isNotBlank() } ?: fallback.holderNameEn.takeIf { it.isNotBlank() }
            val ne = parsed.detectedNameNe?.takeIf { it.isNotBlank() } ?: fallback.holderNameNe.takeIf { it.isNotBlank() }
            if (!en.isNullOrBlank()) {
                append(en)
                if (!ne.isNullOrBlank() && !en.contains(ne)) append(" ($ne)")
            } else if (!ne.isNullOrBlank()) {
                append(ne)
            }
        }.takeIf { it.isNotBlank() }

        val gender = parsed.detectedGender?.takeIf { it.isNotBlank() }
            ?: fallback.gender.takeIf { it.isNotBlank() }

        val dob = when {
            !parsed.detectedDobBs.isNullOrBlank() && !parsed.detectedDobAd.isNullOrBlank() ->
                "${parsed.detectedDobBs} BS / ${parsed.detectedDobAd} AD"
            !parsed.detectedDobAd.isNullOrBlank() -> parsed.detectedDobAd
            !parsed.detectedDobBs.isNullOrBlank() -> "${parsed.detectedDobBs} BS"
            !parsed.detectedDob.isNullOrBlank() -> parsed.detectedDob
            fallback.dobBsIso.isNotBlank() && fallback.dobAdIso.isNotBlank() ->
                "${fallback.dobBsIso} BS / ${fallback.dobAdIso} AD"
            fallback.dobBsIso.isNotBlank() -> "${fallback.dobBsIso} BS"
            fallback.dobAdIso.isNotBlank() -> fallback.dobAdIso
            else -> null
        }

        val father = parsed.detectedFatherName?.takeIf { it.isNotBlank() } ?: fallback.fatherName.takeIf { it.isNotBlank() }
        val mother = parsed.detectedMotherName?.takeIf { it.isNotBlank() } ?: fallback.motherName.takeIf { it.isNotBlank() }
        val spouse = parsed.detectedSpouseName?.takeIf { it.isNotBlank() } ?: fallback.spouseName.takeIf { it.isNotBlank() }
        val birthPlace = parsed.detectedBirthPlace?.takeIf { it.isNotBlank() } ?: fallback.birthPlace.takeIf { it.isNotBlank() }
        val address = parsed.detectedAddress?.takeIf { it.isNotBlank() } ?: fallback.address.takeIf { it.isNotBlank() }
        val issueDate = fallback.issueDateBsIso.takeIf { it.isNotBlank() }
            ?: fallback.issueDateAdIso.takeIf { it.isNotBlank() }
            ?: parsed.detectedIssueDate?.takeIf { it.isNotBlank() }
        val expiryDate = fallback.expiryDateAdIso.takeIf { it.isNotBlank() }
            ?: parsed.detectedExpiryDate?.takeIf { it.isNotBlank() }
        val authority = fallback.authority.takeIf { it.isNotBlank() }
            ?: parsed.detectedAuthority?.takeIf { it.isNotBlank() }
            ?: tpl.authorityDefault.takeIf { it.isNotBlank() }

        // Extra domain-specific OCR lines (e.g., Kitta No., Area, GPA/Division, Policy/Hospital details)
        val extraPairs = extractExtraUsefulLines(cleaned, categoryKey)

        return buildString {
            appendLine(tpl.topHeader)
            appendLine(if (isBackSide) tpl.backTitle else tpl.cardTitle)

            if (!isBackSide) {
                if (!docNo.isNullOrBlank()) {
                    val line = buildString {
                        append("${tpl.idLabel}: $docNo")
                        if (!gender.isNullOrBlank() && holderName.isNullOrBlank()) append("  |  Gender: $gender")
                    }
                    appendLine(line)
                }
                if (!holderName.isNullOrBlank()) {
                    val line = buildString {
                        append("Name: $holderName")
                        if (!gender.isNullOrBlank()) append("  |  Gender: $gender")
                    }
                    appendLine(line)
                }
                if (!dob.isNullOrBlank()) {
                    appendLine("DOB: $dob")
                }
                if (!citNo.isNullOrBlank()) {
                    appendLine("Citizenship No.: $citNo")
                }
                if (!father.isNullOrBlank()) {
                    appendLine("Father's Name: $father")
                }
                if (!mother.isNullOrBlank()) {
                    appendLine("Mother's Name: $mother")
                }
                if (!spouse.isNullOrBlank()) {
                    appendLine("Spouse's Name: $spouse")
                }
                if (!birthPlace.isNullOrBlank() && !birthPlace.equals(address, ignoreCase = true)) {
                    appendLine("Birth Place: $birthPlace")
                }
                if (!address.isNullOrBlank()) {
                    appendLine("Address: $address")
                }
                if (!issueDate.isNullOrBlank() || !expiryDate.isNullOrBlank()) {
                    val parts = mutableListOf<String>()
                    if (!issueDate.isNullOrBlank()) parts += "Issued: $issueDate"
                    if (!expiryDate.isNullOrBlank()) parts += "Expiry: $expiryDate"
                    appendLine(parts.joinToString("  |  "))
                }
                extraPairs.forEach { appendLine(it) }
                if (!authority.isNullOrBlank()) {
                    appendLine("Authority: $authority")
                }
            } else {
                if (!docNo.isNullOrBlank()) {
                    appendLine("${tpl.idLabel}: $docNo")
                }
                if (!address.isNullOrBlank()) {
                    appendLine("Address: $address")
                }
                extraPairs.forEach { appendLine(it) }
                if (!issueDate.isNullOrBlank() || !expiryDate.isNullOrBlank()) {
                    val parts = mutableListOf<String>()
                    if (!issueDate.isNullOrBlank()) parts += "Issued: $issueDate"
                    if (!expiryDate.isNullOrBlank()) parts += "Expiry: $expiryDate"
                    appendLine(parts.joinToString("  |  "))
                }
                if (!authority.isNullOrBlank()) {
                    appendLine("Authority: $authority")
                }
                if (fallback.notes.isNotBlank() && extraPairs.isEmpty()) {
                    appendLine("Notes: ${fallback.notes}")
                }
            }
        }.trim()
    }

    private fun extractExtraUsefulLines(cleaned: String, categoryKey: String): List<String> {
        if (cleaned.isBlank()) return emptyList()
        val extras = mutableListOf<String>()
        val ascii = NepaliCalendar.toAsciiDigits(cleaned)
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }

        when (categoryKey.lowercase()) {
            "lalpurja" -> {
                Regex("""(?:कित्ता\s*नं\.?|kitta\s*no\.?)\s*[:ः.]?\s*([^\s,;|]{1,18})""", RegexOption.IGNORE_CASE)
                    .find(ascii)?.groupValues?.get(1)?.let { extras.add("कित्ता नं. (Kitta No.): $it") }
                Regex("""(?:क्षेत्रफल|area)\s*[:ः.]?\s*([^\n|]{2,28})""", RegexOption.IGNORE_CASE)
                    .find(cleaned)?.groupValues?.get(1)?.trim()?.let { extras.add("क्षेत्रफल (Area): $it") }
            }
            "educational", "marksheet" -> {
                Regex("""(?i)(?:gpa|cgpa|grade|division|percentage)\s*[:.]?\s*([A-Z0-9.+% ]{1,16})""")
                    .find(ascii)?.let { m ->
                        val v = m.groupValues[1].trim()
                        if (v.isNotBlank()) extras.add("Result / GPA: $v")
                    }
                Regex("""(?i)(?:symbol\s*no\.?|reg(?:istration)?\s*no\.?)\s*[:.]?\s*([A-Z0-9\-/]{4,22})""")
                    .find(ascii)?.groupValues?.get(1)?.let { extras.add("Symbol / Reg. No.: $it") }
            }
            "visa", "work_permit", "residence_permit" -> {
                Regex("""(?i)(?:passport\s*no\.?)\s*[:.]?\s*([A-Z0-9]{6,12})""")
                    .find(ascii)?.groupValues?.get(1)?.let { extras.add("Passport No.: $it") }
                Regex("""(?i)(?:employer|company|sponsor|country)\s*[:.]?\s*([^\n|]{2,36})""")
                    .find(cleaned)?.let { m ->
                        val v = m.groupValues[1].trim()
                        if (v.length >= 2) extras.add("Sponsor / Country: $v")
                    }
            }
        }

        // Preserve up to 4 clean "Key: Value" lines from OCR that aren't already standard headers/keys
        val coveredPrefixes = listOf(
            "name", "full name", "dob", "date of birth", "address", "permanent address",
            "issue", "issued", "expiry", "authority", "father", "mother", "spouse",
            "gender", "sex", "citizenship", "passport no", "pan", "nin", "visa no", "d.l.", "category"
        )
        for (line in lines) {
            if (extras.size >= 5) break
            if (!line.contains(":") || line.contains("|")) continue
            val k = line.substringBefore(":").trim()
            val v = line.substringAfter(":").trim()
            if (k.length in 2..28 && v.length in 2..60 &&
                coveredPrefixes.none { k.lowercase().startsWith(it) } &&
                extras.none { it.startsWith("$k:", ignoreCase = true) }
            ) {
                extras.add("$k: $v")
            }
        }
        return extras
    }
}
