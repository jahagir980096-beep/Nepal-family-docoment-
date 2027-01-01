package com.example.scanner

import android.graphics.Bitmap
import com.example.util.BsDate
import com.example.util.NepaliCalendar
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

enum class OcrScriptMode { LATIN, DEVANAGARI, BOTH }

data class ExtractedFields(
    val fullText: String,
    val documentNumber: String? = null,
    val detectedName: String? = null,
    val detectedNameNe: String? = null,
    val detectedDob: String? = null,
    val detectedDobBs: String? = null,
    val detectedDobAd: String? = null,
    val detectedIssueDate: String? = null,
    val detectedExpiryDate: String? = null,
    val detectedAuthority: String? = null,
    val detectedAddress: String? = null,
    val detectedFatherName: String? = null,
    val detectedMotherName: String? = null,
    val detectedGender: String? = null
)

data class SideOcrSections(
    val frontText: String = "",
    val backText: String = "",
    val hasLabeledSections: Boolean = false
)

/**
 * Offline on-device OCR powered by Google ML Kit — strictly English & Nepali (Devanagari) ONLY.
 * - Sorts ML Kit lines spatially row-by-row so two-column Nepali government cards
 *   (Citizenship, Driving License, Birth/Marriage Certificate) keep labels paired with values.
 * - Strips non-English accented European gibberish (e.g., Ä, Å) and Latin hallucinations on
 *   Devanagari-only pages (like Nepali Citizenship Front Side).
 * - Converts Nepali digits (०-९) accurately for Citizenship numbers, DOB, and Issue Date (मिति).
 * - For Passports: parses TD3 MRZ + essential bio/address fields only (strips watermarks & junk).
 * - Keeps Front & Back OCR in separate labeled sections so scanning one side never wipes the other.
 */
object OfflineOcrEngine {

    const val HEADER_FRONT_EN = "[Front Side / अगाडि भाग]"
    const val HEADER_BACK_EN = "[Back Side / पछाडि भाग]"
    const val HEADER_PASSPORT_FRONT = "[Bio Page / मुख्य पृष्ठ]"
    const val HEADER_PASSPORT_BACK = "[Address Page / ठेगाना पृष्ठ]"

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    suspend fun recognizeLatinStructured(bitmap: Bitmap): Text? =
        suspendCancellableCoroutine { cont ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            latinRecognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

    fun estimateSkewAngleDegrees(textResult: Text): Float? {
        val angles = mutableListOf<Double>()
        for (block in textResult.textBlocks) {
            for (line in block.lines) {
                val pts = line.cornerPoints
                if (pts != null && pts.size >= 2 && line.text.length >= 4) {
                    val dx = (pts[1].x - pts[0].x).toDouble()
                    val dy = (pts[1].y - pts[0].y).toDouble()
                    if (dx * dx + dy * dy > 900.0) {
                        val angle = Math.toDegrees(atan2(dy, dx))
                        if (angle in -25.0..25.0) {
                            angles.add(angle)
                        }
                    }
                }
            }
        }
        if (angles.size < 2) return null
        angles.sort()
        val median = angles[angles.size / 2].toFloat()
        return if (abs(median) >= 1.2f) median else null
    }

    fun scoreReadability(textResult: Text?): Int {
        if (textResult == null) return 0
        val raw = textResult.text.orEmpty()
        if (raw.isBlank()) return 0

        val upper = raw.uppercase()
        val alnumCount = raw.count { it.isLetterOrDigit() }
        val wordHits = commonDocKeywords.count { upper.contains(it) } * 40
        val mrzBonus = if (upper.contains("P<NPL") || upper.contains("P<NEP") || upper.contains("<<<")) 180 else 0

        var horizontalLines = 0
        var verticalLines = 0
        for (block in textResult.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                if (box.width() > box.height() * 1.4f) horizontalLines++
                else if (box.height() > box.width() * 1.4f) verticalLines++
            }
        }
        val orientationBonus = (horizontalLines - verticalLines) * 15
        return alnumCount + wordHits + mrzBonus + orientationBonus
    }

    private val commonDocKeywords = listOf(
        "NEPAL", "GOVERNMENT", "CITIZENSHIP", "PASSPORT", "NATIONAL", "IDENTITY",
        "NAME", "SURNAME", "GIVEN", "BIRTH", "ISSUE", "EXPIRY", "SEX", "DATE",
        "ADDRESS", "LICENSE", "CARD", "AUTHORITY", "MINISTRY", "DEPARTMENT",
        "DISTRICT", "WARD", "PERMANENT", "PERSONAL", "FATHER", "MOTHER", "SPOUSE",
        "HOLDER", "NUMBER", "NO.", "PAN", "VOTER", "REGISTRATION", "CERTIFICATE",
        "MALE", "FEMALE", "NPL", "NEP", "KTM", "KATHMANDU", "PROVINCE", "MUNICIPALITY"
    )

    suspend fun recognizeText(
        bitmap: Bitmap,
        mode: OcrScriptMode = OcrScriptMode.BOTH,
        categoryKey: String = "",
        side: String = "FRONT"
    ): ExtractedFields {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val isPassportHint = categoryKey.equals("passport", ignoreCase = true)
        val isCitizenshipFront = categoryKey.equals("citizenship", ignoreCase = true) &&
            side.equals("FRONT", ignoreCase = true)

        // Passport: crisp Latin OCR first (avoids garbled Devanagari on MRZ & English bio fields)
        if (isPassportHint) {
            val enText = runRecognizerSpatially(inputImage, isDevanagari = false).trim()
            val cleanPassport = extractEssentialPassportText(enText, side)
            if (cleanPassport.isNotBlank()) {
                return parseSmartFields(cleanPassport)
            }
            val neText = runRecognizerSpatially(inputImage, isDevanagari = true).trim()
            val cleanedFallback = filterPassportNoise(mergeEnglishAndNepali(neText, enText))
            return parseSmartFields(cleanedFallback)
        }

        // Nepali Citizenship Front Side is 100% Devanagari — running Latin OCR on it produces
        // European/garbled hallucinations like "I. U. 4.: o6-0-c3" and "HI. 9.Ä".
        if (isCitizenshipFront && mode != OcrScriptMode.LATIN) {
            val neText = runRecognizerSpatially(inputImage, isDevanagari = true).trim()
            val compactFront = CitizenshipCardFormatter.formatFrontCompact(neText)
            return parseSmartFields(compactFront)
        }

        val isCitizenshipBack = categoryKey.equals("citizenship", ignoreCase = true) &&
            side.equals("BACK", ignoreCase = true)

        val combined = when (mode) {
            OcrScriptMode.LATIN -> cleanOcrOutput(
                runRecognizerSpatially(inputImage, isDevanagari = false),
                allowLatin = true
            )
            OcrScriptMode.DEVANAGARI -> {
                val neText = runRecognizerSpatially(inputImage, isDevanagari = true)
                val cleaned = cleanOcrOutput(neText, allowLatin = false)
                if (CitizenshipCardFormatter.looksLikeFront(cleaned)) {
                    CitizenshipCardFormatter.formatFrontCompact(cleaned)
                } else cleaned
            }
            OcrScriptMode.BOTH -> {
                val neText = runRecognizerSpatially(inputImage, isDevanagari = true).trim()
                val enText = runRecognizerSpatially(inputImage, isDevanagari = false).trim()

                // Auto-detect passport even when user scanned from Home before selecting category
                if (looksLikePassport(enText)) {
                    val essential = extractEssentialPassportText(enText, side)
                    if (essential.isNotBlank()) {
                        return parseSmartFields(essential)
                    }
                }
                val merged = mergeEnglishAndNepali(neText, enText)
                when {
                    isCitizenshipBack || CitizenshipCardFormatter.looksLikeBack(merged) ->
                        CitizenshipCardFormatter.formatBackCompact(merged)
                    CitizenshipCardFormatter.looksLikeFront(merged) ->
                        CitizenshipCardFormatter.formatFrontCompact(merged)
                    else -> merged
                }
            }
        }
        return parseSmartFields(combined)
    }

    /**
     * Publicly testable merger that keeps ONLY clean English (ASCII) & Nepali (Devanagari) lines.
     * Drops European diacritic hallucinations (Ä, Å, etc.), symbol soup (o6-0-c3-02\9&l9),
     * and Latin noise whenever Devanagari dominates a Nepali-only document page.
     */
    fun mergeEnglishAndNepali(neText: String, enText: String): String {
        val cleanNeLines = cleanLines(neText, keepDevanagari = true, keepLatin = false)
        val cleanEnLines = cleanLines(enText, keepDevanagari = false, keepLatin = true)

        val strongDevanagariPage = cleanNeLines.size >= 4 &&
            cleanNeLines.any { isNepaliDocumentHeader(it) }
        val hasRealEnglishDocumentContent = cleanEnLines.count { isMeaningfulEnglishDocLine(it) } >= 2

        val finalLines = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        fun addUnique(line: String) {
            val key = normalizeKey(line)
            if (key.isNotEmpty() && seen.add(key)) {
                finalLines.add(line)
            }
        }

        if (strongDevanagariPage && !hasRealEnglishDocumentContent) {
            // Pure Nepali page (e.g., Citizenship Front, Birth Cert, Marriage Cert):
            // Never prepend Latin hallucinations!
            cleanNeLines.forEach(::addUnique)
        } else {
            // Bilingual or English page (e.g., Citizenship Back, Driving License, NID):
            // Keep valid English lines + valid Nepali lines cleanly deduplicated.
            cleanEnLines.forEach(::addUnique)
            cleanNeLines.forEach(::addUnique)
        }

        return finalLines.joinToString("\n")
    }

    fun cleanOcrOutput(rawText: String, allowLatin: Boolean = true): String {
        val lines = cleanLines(rawText, keepDevanagari = true, keepLatin = allowLatin)
        val seen = mutableSetOf<String>()
        return lines.filter { line ->
            val key = normalizeKey(line)
            key.isNotEmpty() && seen.add(key)
        }.joinToString("\n")
    }

    private fun cleanLines(rawText: String, keepDevanagari: Boolean, keepLatin: Boolean): List<String> {
        return rawText.lines()
            .map { normalizeOcrLine(it) }
            .filter { line ->
                if (line.length < 2) return@filter false
                val hasDevanagari = line.any { isDevanagariChar(it) }
                if (hasDevanagari) {
                    keepDevanagari && !isGarbageDevanagariLine(line)
                } else {
                    keepLatin && !isGarbageLatinLine(line)
                }
            }
    }

    /**
     * Enforces strictly English (ASCII) + Nepali (Devanagari) characters only,
     * fixes frequent ML Kit typos on Nepali government forms, and strips stray
     * broken halants/punctuation artifacts.
     */
    private fun normalizeOcrLine(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return ""

        // If a non-Devanagari line contains foreign European accented characters (Ä, Å, Ö, Ü, é, etc.),
        // it is an ML Kit Latin hallucination on Devanagari text — drop immediately!
        val hasDevanagari = s.any { isDevanagariChar(it) }
        val hasForeignNonEnglishLetter = s.any { c ->
            c.code > 0x7E && !isDevanagariChar(c) && c != '\u200C' && c != '\u200D' &&
                c != '•' && c != '–' && c != '—' && c != '‘' && c != '’' && c != '“' && c != '”'
        }
        if (!hasDevanagari && hasForeignNonEnglishLetter) {
            return ""
        }

        // Keep strictly English ASCII + Nepali Devanagari + ZWJ/ZWNJ
        s = buildString(s.length) {
            for (c in s) {
                when {
                    c in '\u0020'..'\u007E' -> append(c)
                    isDevanagariChar(c) || c == '\u200C' || c == '\u200D' -> append(c)
                    c == '•' -> append('•')
                    c == '–' || c == '—' -> append('-')
                }
            }
        }

        // Collapse broken spaces around halant (e.g., "जिल् ा" -> "जिल्ला" watermark junk handled later)
        s = s.replace(Regex("\\s+"), " ").trim()

        // Normalize well-known ML Kit OCR typos on Nepali Citizenship certificates
        if (hasDevanagari) {
            s = s
                .replace(Regex("ना\\.\\s*प्र\\.\\s*नं\\.?"), "ना.प्र.नं.")
                .replace(Regex("ना\\.\\s*कि\\.?"), "ना.कि.")
                .replace("जिल्ला प्रशासन कायालय", "जिल्ला प्रशासन कार्यालय")
                .replace("गह मन्त्रालय", "गृह मन्त्रालय")
                .replace("ठेगुना", "ठेगाना")
                .replace("कस्कनम,थर", "आमाको नाम,थर")
                .replace("कस्कनाम,थर", "आमाको नाम,थर")
                .replace("जन्मस्थान:;", "जन्मस्थान:")
                .replace("ठेगाना;", "ठेगाना:")
        } else {
            s = s
                .replace("Full Nanme", "Full Name", ignoreCase = true)
                .replace("Full Narne", "Full Name", ignoreCase = true)
                .replace("Citizenahip", "Citizenship", ignoreCase = true)
                .replace("details has boi", "details has been issued", ignoreCase = true)
        }
        return s.trim()
    }

    private fun isDevanagariChar(c: Char): Boolean = c in '\u0900'..'\u097F'

    private fun isNepaliDocumentHeader(line: String): Boolean {
        val markers = listOf(
            "नागरिकता", "नेपाल सरकार", "जिल्ला प्रशासन", "गृह मन्त्रालय",
            "जन्मस्थान", "स्थायी बासस्थान", "जन्म मिति", "ना.प्र.नं", "ना. प्र. नं",
            "जन्म दर्ता", "विवाह दर्ता", "प्रमाणपत्र", "गाउँपालिका", "नगरपालिका"
        )
        return markers.any { line.contains(it) }
    }

    private fun isMeaningfulEnglishDocLine(line: String): Boolean {
        val upper = line.uppercase()
        if (commonDocKeywords.any { upper.contains(it) }) return true
        // Valid ALL-CAPS or Title-Case English name with 2+ real words (e.g., "SAMIR AHAMAD")
        val words = line.split(Regex("\\s+")).filter { it.length >= 2 && it.all(Char::isLetter) }
        if (words.size >= 2 && words.all { hasEnglishVowel(it) }) return true
        return false
    }

    private fun hasEnglishVowel(word: String): Boolean =
        word.any { it in "AEIOUYaeiouy" }

    private fun isGarbageLatinLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 2) return true

        // Reject crossed-out placeholder lines like "XXX", "XX", "HL. 4. A.: XXX"
        val strippedAlpha = trimmed.replace(Regex("[^A-Za-z0-9]"), "").uppercase()
        if (strippedAlpha.isEmpty() || strippedAlpha.all { it == 'X' }) return true
        if (trimmed.endsWith("XXX", ignoreCase = true) && !trimmed.contains("No", ignoreCase = true)) {
            return true
        }

        // Reject backslash / ampersand / weird symbol soup from Latin misreading Devanagari
        if (trimmed.contains('\\') || trimmed.contains('&') || trimmed.contains('~') || trimmed.contains('^')) {
            return true
        }

        // Allow clean numeric IDs / dates (e.g., 06-01-83-01767, 2007-09-28)
        if (Regex("""^\d{2,4}[-/.]\d{1,2}[-/.]\d{2,4}(?:[-/.]\d{2,6})?$""").matches(trimmed)) {
            return false
        }

        // Reject mixed digit+letter gibberish tokens like "o6-0-c3-02", "8CER9/406RG", "yati4,4R"
        val tokens = trimmed.split(Regex("\\s+"))
        val gibberishTokens = tokens.count { tok ->
            val clean = tok.trim(':', ';', ',', '.', '(', ')')
            val hasLower = clean.any { it in 'a'..'z' }
            val hasUpper = clean.any { it in 'A'..'Z' }
            val hasDigit = clean.any { it.isDigit() }
            // Valid passport no is uppercase prefix + 6-8 digits (e.g. PA1234567), not random lowercase+digit soup
            val isPassportLike = Regex("""^[A-Z]{1,2}\d{6,8}$""").matches(clean)
            !isPassportLike && ((hasLower && hasDigit) || (hasUpper && hasDigit && clean.count(Char::isLetter) >= 2 && clean.count(Char::isDigit) >= 2))
        }
        if (gibberishTokens > 0 && !commonDocKeywords.any { trimmed.uppercase().contains(it) }) {
            return true
        }

        // Reject dotted single-letter fragments like "I. U. 4.", "HI. 9.", "HL. 4.", "HI. fo.:"
        if (Regex("""^([A-Za-z0-9]{1,2}\.\s*){2,}""").containsMatchIn(trimmed)) {
            return true
        }

        // Reject short consonant-only acronyms/garbage like "GHRTT:", "HTH,R:", "HRIH:", "ferf: y"
        val alphaWords = trimmed.split(Regex("[^A-Za-z]+")).filter { it.isNotEmpty() }
        if (alphaWords.isNotEmpty() && !commonDocKeywords.any { trimmed.uppercase().contains(it) }) {
            val allNoVowel = alphaWords.all { !hasEnglishVowel(it) }
            if (allNoVowel && trimmed.none { it.isDigit() }) return true
            if (alphaWords.all { it.length <= 2 } && trimmed.none { it.isDigit() }) return true
            // Single weird lowercase gibberish like "ferf: y"
            if (trimmed.length <= 10 && trimmed.contains(":") && alphaWords.none { it.length >= 4 && hasEnglishVowel(it) && it[0].isUpperCase() }) {
                return true
            }
        }

        val alnum = trimmed.count { it.isLetterOrDigit() }
        if (alnum < 2) return true
        if (alnum.toFloat() / trimmed.length < 0.45f) return true
        return false
    }

    private fun isGarbageDevanagariLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 2) return true
        // Reject lone 1-2 char Devanagari watermark fragments like "का", "ग", "ना"
        val devChars = trimmed.count { isDevanagariChar(it) }
        val digits = trimmed.count { it.isDigit() || it in '०'..'९' }
        if (devChars + digits < 2) return true
        // Reject broken halant followed by space (watermark bleed-through like "गहन् ा", "जिल् ा")
        if (trimmed.contains("\u094D ")) return true
        // Reject known Nepali Citizenship watermark/stamp OCR bleed-through noise
        val stampNoise = listOf("धस्न सरका", "पशाषद", "तसरी हुनर", "पसासकीब जद्र", "पसासकीब")
        if (stampNoise.any { trimmed.contains(it) }) return true
        // Reject crossed-out placeholder rows like "ना.प्र.नं.: XXX", "ना.कि.: XXX"
        if (trimmed.contains("XXX", ignoreCase = true) || trimmed.endsWith(": XX", ignoreCase = true) || trimmed.contains(": XX४")) {
            return true
        }
        return false
    }

    fun looksLikePassport(text: String): Boolean {
        val upper = text.uppercase()
        if (upper.contains("P<NPL") || upper.contains("P<NEP") || upper.contains("P<IND")) return true
        val passportHits = listOf(
            "PASSPORT", "SURNAME", "GIVEN NAME", "NATIONALITY",
            "DATE OF EXPIRY", "ISSUING AUTHORITY", "PLACE OF BIRTH", "PERSONAL NO"
        ).count { upper.contains(it) }
        return passportHits >= 2
    }

    /**
     * Extracts ONLY essential fields from a Nepali/international Passport (Bio page or Address page).
     */
    fun extractEssentialPassportText(rawText: String, side: String = "FRONT"): String {
        val rawLines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (rawLines.isEmpty()) return ""

        val out = LinkedHashMap<String, String>()

        val mrz = parseTd3Mrz(rawLines)
        if (mrz != null) {
            mrz.passportNumber?.let { out["Passport No"] = it }
            mrz.fullName?.let { out["Name"] = it }
            mrz.nationality?.let { out["Nationality"] = it }
            mrz.dobIso?.let { out["Date of Birth"] = it }
            mrz.sex?.let { out["Sex"] = it }
            mrz.expiryIso?.let { out["Date of Expiry"] = it }
            mrz.personalNumber?.let { out["Citizenship / Personal No"] = it }
        }

        fun nextValue(idx: Int): String? {
            val cur = rawLines[idx]
            if (cur.contains(":")) {
                val after = cur.substringAfter(":").trim()
                if (after.length >= 2 && !isPassportBoilerplate(after)) return after
            }
            val next = rawLines.getOrNull(idx + 1)?.trim().orEmpty()
            if (next.length >= 2 && !isPassportBoilerplate(next) && !looksLikePassportLabelOnly(next)) {
                return next
            }
            return null
        }

        val passportNoRegex = Regex("""\b([A-Z]{1,2}\d{6,8})\b""")
        val dateRegex = Regex("""\b(\d{1,2}\s+(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*\s+\d{4}|\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4})\b""", RegexOption.IGNORE_CASE)

        rawLines.forEachIndexed { idx, line ->
            val lower = line.lowercase()
            val upper = line.uppercase()

            if (!out.containsKey("Passport No") && (lower.contains("passport no") || lower.contains("passport number"))) {
                val hit = passportNoRegex.find(upper)?.value
                    ?: nextValue(idx)?.uppercase()?.let { passportNoRegex.find(it)?.value }
                if (hit != null) out["Passport No"] = hit
            }
            if (!out.containsKey("Name")) {
                if (lower.startsWith("surname") || lower.contains("/surname")) {
                    val v = nextValue(idx)?.takeIf { it.all { c -> c.isLetter() || c == ' ' || c == '-' } }
                    if (!v.isNullOrBlank()) out.putIfAbsent("_surname", v.uppercase())
                } else if (lower.startsWith("given name") || lower.contains("given names")) {
                    val v = nextValue(idx)?.takeIf { it.all { c -> c.isLetter() || c == ' ' || c == '-' } }
                    if (!v.isNullOrBlank()) out.putIfAbsent("_given", v.uppercase())
                }
            }
            if (!out.containsKey("Date of Birth") && (lower.contains("date of birth") || lower == "dob")) {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out["Date of Birth"] = normalizeAnyDateToIso(d) ?: d
            }
            if (!out.containsKey("Date of Issue") && (lower.contains("date of issue") || lower.contains("issued on"))) {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out["Date of Issue"] = normalizeAnyDateToIso(d) ?: d
            }
            if (!out.containsKey("Date of Expiry") && (lower.contains("date of expiry") || lower.contains("expiry date"))) {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out["Date of Expiry"] = normalizeAnyDateToIso(d) ?: d
            }
            if (!out.containsKey("Place of Birth") && lower.contains("place of birth")) {
                val v = nextValue(idx)?.replace(Regex("[^A-Za-z0-9 ,.-]"), "")?.trim()
                if (!v.isNullOrBlank() && v.length >= 2) out["Place of Birth"] = v
            }
            if (!out.containsKey("Nationality") && lower.contains("nationality")) {
                val v = nextValue(idx)?.uppercase()?.replace(Regex("[^A-Z ]"), "")?.trim()
                if (!v.isNullOrBlank() && v.length in 3..20) out["Nationality"] = v
            }
            if (!out.containsKey("Sex") && (lower.startsWith("sex") || lower.contains("/sex"))) {
                val v = (if (line.contains(":")) line.substringAfter(":") else nextValue(idx).orEmpty()).trim().uppercase()
                when {
                    v.startsWith("M") -> out["Sex"] = "M"
                    v.startsWith("F") -> out["Sex"] = "F"
                }
            }
            if (!out.containsKey("Citizenship / Personal No") &&
                (lower.contains("personal no") || lower.contains("citizenship no") || lower.contains("cit. no") || lower.contains("national id"))
            ) {
                val num = Regex("""\b(\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{6,14})\b""").find(line)?.value
                    ?: nextValue(idx)?.let { Regex("""\b(\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{6,14})\b""").find(it)?.value }
                if (num != null) out["Citizenship / Personal No"] = num
            }
            if (!out.containsKey("Authority") && (lower.contains("issuing authority") || lower.contains("authority") || lower.contains("mofa") || lower.contains("dept. of passport") || lower.contains("department of passport"))) {
                val v = when {
                    upper.contains("MOFA") && upper.contains("DOP") -> "MOFA, Dept. of Passports"
                    upper.contains("DEPARTMENT OF PASSPORT") || upper.contains("DEPT. OF PASSPORT") -> "Department of Passports"
                    upper.contains("MOFA") -> "MOFA Nepal"
                    else -> nextValue(idx)?.trim()
                }
                if (!v.isNullOrBlank() && v.length >= 3) out["Authority"] = v
            }
            if (lower.contains("permanent address") || lower.contains("address")) {
                val v = nextValue(idx)?.trim()
                if (!v.isNullOrBlank() && v.length >= 3 && !isPassportBoilerplate(v)) {
                    out.putIfAbsent("Address", v)
                }
            }
            if (lower.contains("next of kin") || lower.contains("emergency contact") || lower.contains("contact person")) {
                val v = nextValue(idx)?.trim()
                if (!v.isNullOrBlank() && v.length >= 3) {
                    out.putIfAbsent("Emergency Contact", v)
                }
            }
            if (lower.contains("relation")) {
                val v = nextValue(idx)?.trim()
                if (!v.isNullOrBlank() && v.length in 2..30) {
                    out.putIfAbsent("Relation", v)
                }
            }
            if (lower.contains("phone") || lower.contains("mobile") || lower.contains("tel")) {
                val phone = Regex("""(\+?\d[\d\s-]{6,14}\d)""").find(line)?.value
                    ?: nextValue(idx)?.let { Regex("""(\+?\d[\d\s-]{6,14}\d)""").find(it)?.value }
                if (phone != null) out.putIfAbsent("Phone", phone.trim())
            }
        }

        if (!out.containsKey("Name")) {
            val sur = out.remove("_surname")
            val giv = out.remove("_given")
            val combinedName = listOfNotNull(giv, sur).joinToString(" ").trim()
            if (combinedName.isNotBlank()) out["Name"] = combinedName
        } else {
            out.remove("_surname")
            out.remove("_given")
        }

        if (side.equals("FRONT", ignoreCase = true) && !out.containsKey("Passport No")) {
            val hit = Regex("""\b(PA|PB|PS|PD|PC|PN|\d{2})\d{7}\b""").find(rawText.uppercase())?.value
            if (hit != null) out["Passport No"] = hit
        }

        if (out.isEmpty()) {
            return filterPassportNoise(rawText)
        }

        val orderedKeys = listOf(
            "Passport No", "Name", "Nationality", "Date of Birth", "Sex",
            "Place of Birth", "Date of Issue", "Date of Expiry",
            "Citizenship / Personal No", "Authority",
            "Address", "Emergency Contact", "Relation", "Phone"
        )
        val resultLines = mutableListOf<String>()
        orderedKeys.forEach { key ->
            val v = out[key]?.trim()
            if (!v.isNullOrBlank()) resultLines.add("$key: $v")
        }
        return resultLines.joinToString("\n")
    }

    private data class MrzParsed(
        val passportNumber: String? = null,
        val fullName: String? = null,
        val nationality: String? = null,
        val dobIso: String? = null,
        val sex: String? = null,
        val expiryIso: String? = null,
        val personalNumber: String? = null
    )

    private fun parseTd3Mrz(rawLines: List<String>): MrzParsed? {
        val candidates = rawLines
            .map { it.uppercase().replace(" ", "").replace("«", "<").replace("‹", "<") }
            .filter { it.length >= 30 && (it.contains("<<") || it.count { c -> c == '<' } >= 2) }

        val line1 = candidates.firstOrNull { it.startsWith("P<") || (it.startsWith("P") && it.contains("<<") && it.indexOf('<') <= 2) }
            ?: return null
        val line1Idx = candidates.indexOf(line1)
        val line2 = candidates.getOrNull(line1Idx + 1)
            ?: candidates.firstOrNull { it != line1 && it.count { c -> c.isDigit() } >= 8 }

        val nameBlock = if (line1.length > 5) line1.substring(5) else ""
        val parts = nameBlock.split("<<", limit = 2)
        val surname = parts.getOrNull(0)?.replace('<', ' ')?.replace(Regex("[^A-Z ]"), "")?.trim().orEmpty()
        val given = parts.getOrNull(1)?.replace('<', ' ')?.replace(Regex("[^A-Z ]"), "")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val fullName = listOf(given, surname).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() }

        if (line2 == null || line2.length < 28) {
            return MrzParsed(fullName = fullName)
        }

        val padded = line2.padEnd(44, '<')
        val docNoRaw = padded.substring(0, 9).replace("<", "").trim()
        val docNo = docNoRaw.takeIf { it.length >= 6 }?.let { fixPassportNoOcr(it) }
        val nat = padded.substring(10, 13).replace("<", "").replace('0', 'O').takeIf { it.length == 3 && it.all(Char::isLetter) }
        val dobRaw = fixDigitsOcr(padded.substring(13, 19))
        val dobIso = parseMrzDate(dobRaw, isExpiry = false)
        val sexChar = padded[20].let { if (it == 'M' || it == 'F') it.toString() else null }
        val expRaw = fixDigitsOcr(padded.substring(21, 27))
        val expIso = parseMrzDate(expRaw, isExpiry = true)
        val personalRaw = if (padded.length >= 42) {
            fixDigitsOcr(padded.substring(28, 42).replace("<", "").trim())
        } else ""
        val personalNo = personalRaw.takeIf { it.length >= 6 && it.count(Char::isDigit) >= 5 }

        return MrzParsed(
            passportNumber = docNo,
            fullName = fullName,
            nationality = nat,
            dobIso = dobIso,
            sex = sexChar,
            expiryIso = expIso,
            personalNumber = personalNo
        )
    }

    private fun fixDigitsOcr(s: String): String = s
        .replace('O', '0')
        .replace('Q', '0')
        .replace('I', '1')
        .replace('L', '1')
        .replace('S', '5')
        .replace('B', '8')
        .replace('Z', '2')

    private fun fixPassportNoOcr(s: String): String {
        if (s.length < 6) return s
        return s.take(2) + fixDigitsOcr(s.drop(2))
    }

    private fun parseMrzDate(yymmdd: String, isExpiry: Boolean): String? {
        if (yymmdd.length != 6 || !yymmdd.all(Char::isDigit)) return null
        val yy = yymmdd.substring(0, 2).toIntOrNull() ?: return null
        val mm = yymmdd.substring(2, 4).toIntOrNull() ?: return null
        val dd = yymmdd.substring(4, 6).toIntOrNull() ?: return null
        if (mm !in 1..12 || dd !in 1..31) return null
        val fullYear = if (isExpiry) {
            2000 + yy
        } else {
            val currentYear2 = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) % 100
            if (yy <= currentYear2) 2000 + yy else 1900 + yy
        }
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", fullYear, mm, dd)
    }

    private fun isPassportBoilerplate(line: String): Boolean {
        val u = line.uppercase()
        val junkPhrases = listOf(
            "THIS PASSPORT CONTAINS", "MINISTRY OF FOREIGN AFFAIRS",
            "REQUESTS AND REQUIRES", "ALL WHOM IT MAY CONCERN",
            "BEARER TO PASS FREELY", "WITHOUT LET OR HINDRANCE",
            "KEEP THIS PASSPORT", "SAFE PLACE", "SIGNATURE OF BEARER",
            "SIGNATURE OF HOLDER", "FEDERAL DEMOCRATIC REPUBLIC",
            "VALID FOR ALL COUNTRIES", "IMPORTANT", "NOTICE", "OBSERVATIONS",
            "VISA", "ENDORSEMENT", "REPUBLIC OF NEPAL", "PASSEPORT",
            "TYPE/TYPE", "COUNTRY CODE", "PAGE ", "PROPERTY OF"
        )
        return junkPhrases.any { u.contains(it) }
    }

    private fun looksLikePassportLabelOnly(line: String): Boolean {
        val l = line.lowercase().trim()
        val exactLabels = setOf(
            "type", "code", "country code", "passport no", "passport no.",
            "surname", "given names", "given name", "nationality",
            "date of birth", "place of birth", "sex", "date of issue",
            "date of expiry", "authority", "issuing authority", "personal no",
            "personal no.", "holder's signature", "signature"
        )
        return l in exactLabels
    }

    private fun filterPassportNoise(rawText: String): String {
        val seen = mutableSetOf<String>()
        return rawText.lines()
            .map { normalizeOcrLine(it) }
            .filter { line ->
                if (line.length < 3) return@filter false
                if (isPassportBoilerplate(line)) return@filter false
                val alnum = line.count { it.isLetterOrDigit() }
                if (alnum < 2) return@filter false
                if (alnum.toFloat() / line.length < 0.45f) return@filter false
                val key = normalizeKey(line)
                key.isNotEmpty() && seen.add(key)
            }
            .joinToString("\n")
    }

    /**
     * Merges Front & Back OCR text into clear labeled sections so scanning/updating
     * Front side NEVER erases Back side text, and scanning Back side NEVER erases Front side text.
     */
    fun mergeSideOcrText(
        existingText: String,
        side: String,
        newSideText: String,
        isDoubleSided: Boolean,
        categoryKey: String = ""
    ): String {
        val cleanNew = newSideText.trim()
        if (cleanNew.isBlank()) return existingText.trim()
        if (!isDoubleSided) return cleanNew

        val isPassport = categoryKey.equals("passport", ignoreCase = true)
        val frontHeader = if (isPassport) HEADER_PASSPORT_FRONT else HEADER_FRONT_EN
        val backHeader = if (isPassport) HEADER_PASSPORT_BACK else HEADER_BACK_EN

        val parsed = parseSideOcrSections(existingText)
        val updatedFront = if (side.equals("BACK", ignoreCase = true)) parsed.frontText else cleanNew
        val updatedBack = if (side.equals("BACK", ignoreCase = true)) cleanNew else parsed.backText

        return buildString {
            if (updatedFront.isNotBlank()) {
                appendLine(frontHeader)
                append(updatedFront)
            }
            if (updatedBack.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                appendLine(backHeader)
                append(updatedBack)
            }
        }.trim()
    }

    fun parseSideOcrSections(text: String): SideOcrSections {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return SideOcrSections()

        val frontMarkers = listOf(HEADER_FRONT_EN, HEADER_PASSPORT_FRONT, "[Front Side]", "[अगाडि भाग]", "[पहिलो भाग]")
        val backMarkers = listOf(HEADER_BACK_EN, HEADER_PASSPORT_BACK, "[Back Side]", "[पछाडि भाग]", "[तल्लो भाग]")

        val frontIdx = frontMarkers.map { trimmed.indexOf(it) }.filter { it >= 0 }.minOrNull()
        val backIdx = backMarkers.map { trimmed.indexOf(it) }.filter { it >= 0 }.minOrNull()

        if (frontIdx == null && backIdx == null) {
            return SideOcrSections(frontText = trimmed, backText = "", hasLabeledSections = false)
        }

        fun stripHeader(chunk: String, markers: List<String>): String {
            var res = chunk.trim()
            markers.forEach { m ->
                if (res.startsWith(m)) res = res.removePrefix(m).trim()
            }
            return res
        }

        val frontText = when {
            frontIdx != null && backIdx != null && frontIdx < backIdx ->
                stripHeader(trimmed.substring(frontIdx, backIdx), frontMarkers)
            frontIdx != null && backIdx != null && backIdx < frontIdx ->
                stripHeader(trimmed.substring(frontIdx), frontMarkers)
            frontIdx != null ->
                stripHeader(trimmed.substring(frontIdx), frontMarkers)
            else -> ""
        }

        val backText = when {
            backIdx != null && frontIdx != null && backIdx < frontIdx ->
                stripHeader(trimmed.substring(backIdx, frontIdx), backMarkers)
            backIdx != null ->
                stripHeader(trimmed.substring(backIdx), backMarkers)
            else -> ""
        }

        return SideOcrSections(
            frontText = frontText,
            backText = backText,
            hasLabeledSections = true
        )
    }

    private fun normalizeKey(line: String): String =
        line.lowercase().replace(Regex("[\\s:.,;\\-/|]+"), "")

    /**
     * Runs ML Kit recognizer and reconstructs text row-by-row using boundingBox geometry
     * so two-column Nepali government certificates pair left-column labels with right-column values.
     */
    private suspend fun runRecognizerSpatially(image: InputImage, isDevanagari: Boolean): String =
        suspendCancellableCoroutine { cont ->
            val client = if (isDevanagari) devanagariRecognizer else latinRecognizer
            client.process(image)
                .addOnSuccessListener { result ->
                    val formatted = formatSpatialText(result)
                    if (cont.isActive) cont.resume(formatted)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    private fun formatSpatialText(result: Text): String {
        data class LineItem(val text: String, val left: Int, val top: Int, val bottom: Int, val centerY: Int)

        val items = mutableListOf<LineItem>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                val t = line.text.trim()
                val box = line.boundingBox
                if (t.isNotEmpty() && box != null) {
                    items.add(LineItem(t, box.left, box.top, box.bottom, box.centerY()))
                }
            }
        }
        if (items.isEmpty()) return result.text.orEmpty()

        items.sortBy { it.centerY }
        val rows = mutableListOf<MutableList<LineItem>>()
        for (item in items) {
            val row = rows.lastOrNull()
            if (row == null) {
                rows.add(mutableListOf(item))
            } else {
                val avgY = row.map { it.centerY }.average().toInt()
                val avgH = row.map { max(12, it.bottom - it.top) }.average().toInt()
                val tolerance = max(12, (avgH * 0.55).toInt())
                if (abs(item.centerY - avgY) <= tolerance) {
                    row.add(item)
                } else {
                    rows.add(mutableListOf(item))
                }
            }
        }

        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString(" ") { it.text }
        }
    }

    /**
     * Accurately parses structured fields from Nepali & English documents (including
     * Citizenship Front + Back, Passport, Driving License, National ID, PAN, Birth/Marriage Certs).
     * Handles BOTH Nepali Devanagari numerals (०-९) and ASCII numerals (0-9).
     */
    fun parseSmartFields(rawText: String): ExtractedFields {
        val cleanedRaw = rawText.trim()
        val lines = cleanedRaw.lines()
            .map { normalizeOcrLine(it) }
            .filter { it.isNotBlank() && !it.startsWith("[") }

        val asciiLines = lines.map { NepaliCalendar.toAsciiDigits(it) }
        val allAscii = asciiLines.joinToString("\n")

        // 1. Document / Citizenship Number (prioritize Citizenship Certificate No / ना.प्र.नं. FIRST,
        //    never father/mother numbers or XXX placeholders!)
        val citNoRegex = Regex("""\b(\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6})\b""")
        val generalNumberRegex = Regex("""(?i)\b([A-Z]{1,3}\d{6,9}|\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{9,12})\b""")

        val primaryCitNo = asciiLines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("citizenship certificate no") || lower.contains("citizenship no")) {
                citNoRegex.find(line)?.value ?: generalNumberRegex.find(line)?.value
            } else null
        } ?: asciiLines.firstNotNullOfOrNull { line ->
            if (Regex("ना\\.\\s*प्र\\.\\s*नं").containsMatchIn(line) && !line.contains("XXX", ignoreCase = true)) {
                citNoRegex.find(line)?.value
            } else null
        }

        val docNumber = primaryCitNo ?: asciiLines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("no") || lower.contains("नं") || lower.contains("id") ||
                lower.contains("passport") || lower.contains("pan") ||
                lower.contains("license") || lower.contains("cit") || lower.contains("card")
            ) {
                generalNumberRegex.find(line)?.value
            } else null
        } ?: generalNumberRegex.find(allAscii)?.value

        // 2. Date of Birth (supports standard dates + split English Year/Month/Day + split Nepali साल/महिना/गते)
        val dateRegex = Regex("""\b(\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4})\b""")

        var dobAdIso: String? = null
        var dobBsIso: String? = null

        // Split English DOB on Citizenship Back: Year: 2007  Month: 09  Day: 28
        val engYear = Regex("""(?i)\bYear\s*[:.]?\s*(\d{4})\b""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        val engMonth = Regex("""(?i)\bMonth\s*[:.]?\s*(\d{1,2})\b""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        val engDay = Regex("""(?i)\bDay\s*[:.]?\s*(\d{1,2})\b""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        if (engYear != null && engMonth != null && engDay != null && engYear in 1900..2035 && engMonth in 1..12 && engDay in 1..31) {
            dobAdIso = NepaliCalendar.formatAdIso(engYear, engMonth, engDay)
            dobBsIso = NepaliCalendar.adToBs(engYear, engMonth, engDay)?.toIsoString()
        }

        // Split Nepali DOB on Citizenship Front: साल: २०६४ महिना: ०६  गते ११
        val nepYear = Regex("""साल\s*[:.]?\s*(\d{4})""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        val nepMonth = Regex("""महिना\s*[:.]?\s*(\d{1,2})""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        val nepDay = Regex("""गते\s*[:.]?\s*(\d{1,2})""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        if (nepYear != null && nepMonth != null && nepDay != null && NepaliCalendar.isValidBsDate(nepYear, nepMonth, nepDay)) {
            val bs = BsDate(nepYear, nepMonth, nepDay)
            if (dobBsIso == null) dobBsIso = bs.toIsoString()
            if (dobAdIso == null) dobAdIso = NepaliCalendar.bsToAdIso(bs)
        }

        // Standard single-line DOB
        val directDobRaw = asciiLines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("dob") || lower.contains("birth") || lower.contains("जन्म")) {
                dateRegex.find(line)?.value
            } else null
        }
        if (directDobRaw != null && dobAdIso == null && dobBsIso == null) {
            val norm = normalizeDateIso(directDobRaw)
            if (norm != null) {
                val yr = norm.substringBefore("-").toIntOrNull() ?: 0
                if (yr >= 2040) {
                    BsDate.parseOrNull(norm)?.let {
                        dobBsIso = it.toIsoString()
                        dobAdIso = NepaliCalendar.bsToAdIso(it)
                    }
                } else {
                    NepaliCalendar.parseAdIso(norm)?.let { (y, m, d) ->
                        dobAdIso = NepaliCalendar.formatAdIso(y, m, d)
                        dobBsIso = NepaliCalendar.adToBs(y, m, d)?.toIsoString()
                    }
                }
            }
        }
        val dobDisplay = directDobRaw ?: dobAdIso ?: dobBsIso

        // 3. Issue Date (supports "Date of Issue", "Issued", "जारी मिति", AND Nepali Citizenship Back "मिति: २०८३-०२-०६")
        var issueDate: String? = null
        for (i in asciiLines.indices) {
            val line = asciiLines[i]
            val lower = line.lowercase()
            val isExplicitIssue = lower.contains("issue") || lower.contains("issued") || lower.contains("जारी")
            val isCitizenshipMiti = line.contains("मिति") &&
                !line.contains("जन्म") && !line.contains("म्याद") && !line.contains("समाप्त")
            if (isExplicitIssue || isCitizenshipMiti) {
                val hit = dateRegex.find(line)?.value
                    ?: asciiLines.getOrNull(i + 1)?.let { dateRegex.find(it)?.value }
                if (hit != null) {
                    issueDate = normalizeDateIso(hit) ?: hit
                    break
                }
            }
        }

        // 4. Expiry Date (only when explicitly labeled Expiry / Valid Until / म्याद)
        val expiryDate = asciiLines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("exp") || lower.contains("valid until") || lower.contains("valid upto") ||
                lower.contains("समाप्त") || lower.contains("म्याद")
            ) {
                dateRegex.find(line)?.value?.let { normalizeDateIso(it) ?: it }
            } else null
        }

        // 5. Holder Full Name (English + Nepali) — strictly ignores Father, Mother, Spouse, Officer, and "XX/XXX"!
        val officerStartIdx = lines.indexOfFirst {
            it.contains("प्रमाणपत्र दिने अधिकारी") || it.contains("अधिकारीको") || it.contains("दस्तखत")
        }.let { if (it < 0) lines.size else it }

        val englishHolderName = extractEnglishHolderName(lines, officerStartIdx)
        val nepaliHolderName = extractNepaliHolderName(lines, officerStartIdx)
        val primaryName = englishHolderName ?: nepaliHolderName

        // 6. Father's Name & Mother's Name
        val fatherName = extractRelativeName(lines, officerStartIdx, isFather = true)
        val motherName = extractRelativeName(lines, officerStartIdx, isFather = false)

        // 7. Gender / Sex
        val gender = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                lower.contains("sex") && line.contains(":") -> {
                    val v = Regex("""(?i)\bsex\s*[:.]?\s*([A-Za-z]+)""")
                        .find(line)?.groupValues?.get(1)?.uppercase().orEmpty()
                    when {
                        v.startsWith("M") -> "Male"
                        v.startsWith("F") -> "Female"
                        else -> v.takeIf { it.isNotBlank() }
                    }
                }
                line.contains("लिङ्ग") -> {
                    when {
                        line.contains("पुरुष") -> "पुरुष (Male)"
                        line.contains("महिला") -> "महिला (Female)"
                        line.contains("अन्य") -> "अन्य (Other)"
                        else -> valueAfterColon(line)?.substringBefore("|")?.trim()
                    }
                }
                else -> null
            }
        }

        // 8. Issuing Authority (full "जिल्ला प्रशासन कार्यालय सुनसरी" preferred over bare district word)
        val authority = lines.firstNotNullOfOrNull { line ->
            if (line.contains("जिल्ला प्रशासन कार्यालय")) {
                line.substring(line.indexOf("जिल्ला प्रशासन कार्यालय")).trim()
            } else null
        } ?: lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                (lower.contains("issuing authority") || lower.startsWith("authority")) && line.contains(":") ->
                    valueAfterColon(line)?.takeIf { isValidLabelValue(it) }
                (lower.contains("department of passport") || lower.contains("mofa")) -> line.trim()
                (line.contains("कार्यालय") || line.contains("विभाग")) && line.contains(":") ->
                    valueAfterColon(line)?.takeIf { isValidLabelValue(it) }
                (line.contains("जिल्ला") || lower.contains("district")) && line.contains(":") ->
                    valueAfterColon(line)?.takeIf { isValidLabelValue(it) }?.let { "जिल्ला प्रशासन कार्यालय $it" }
                lower.contains("government of nepal") -> "Government of Nepal"
                else -> null
            }
        }

        // 9. Permanent Address (combines Province + District + Municipality + Ward cleanly)
        val address = extractBestAddress(lines, asciiLines)

        return ExtractedFields(
            fullText = cleanedRaw,
            documentNumber = docNumber,
            detectedName = primaryName,
            detectedNameNe = nepaliHolderName,
            detectedDob = dobDisplay,
            detectedDobBs = dobBsIso,
            detectedDobAd = dobAdIso,
            detectedIssueDate = issueDate,
            detectedExpiryDate = expiryDate,
            detectedAuthority = authority,
            detectedAddress = address,
            detectedFatherName = fatherName,
            detectedMotherName = motherName,
            detectedGender = gender
        )
    }

    private fun extractEnglishHolderName(lines: List<String>, officerStartIdx: Int): String? {
        for (i in lines.indices) {
            if (i >= officerStartIdx) break
            val line = lines[i]
            val lower = line.lowercase()
            if (lower.contains("father") || lower.contains("mother") || lower.contains("spouse") || lower.contains("officer")) {
                continue
            }
            val isNameLabel = lower.contains("full name") || lower.startsWith("name:") ||
                lower.startsWith("name :") || lower.contains("holder name")
            if (isNameLabel) {
                val inline = if (line.contains(":")) valueAfterColon(line)?.substringBefore("|")?.trim() else null
                if (inline != null && isValidPersonName(inline)) return inline

                // Column-split OCR (like Citizenship Back where "Full Name:" is followed by labels then "SAMIR AHAMAD")
                for (j in (i + 1)..minOf(i + 7, officerStartIdx - 1)) {
                    val cand = lines[j].trim()
                    if (cand.contains(":")) continue
                    if (isValidEnglishPersonName(cand)) return cand
                }
            }
        }
        return null
    }

    private fun extractNepaliHolderName(lines: List<String>, officerStartIdx: Int): String? {
        var holderLabelIdx = -1
        for (i in 0 until officerStartIdx) {
            val line = lines[i]
            if (line.contains("बाबु") || line.contains("आमा") || line.contains("पति") ||
                line.contains("पत्नी") || line.contains("अधिकारी")
            ) continue
            if (line.contains("नाम,थर") || line.contains("नाम, थर") || line.startsWith("नाम:")) {
                holderLabelIdx = i
                val inline = if (line.contains(":")) {
                    // Strip trailing right-column label if row-merged (e.g., "नाम,थर: समिर अहमद | लिङ्ग: पुरुष")
                    val after = line.substringAfter(":").trim()
                    after.substringBefore("|").substringBefore("लिङ्ग").substringBefore("वडा").trim()
                } else null
                if (!inline.isNullOrBlank() && isValidPersonName(inline)) return inline
                break
            }
        }

        // Column-split Citizenship Front fallback (Screenshot 1):
        // After the label block ("नाम,थर:", "जन्मस्थान:", ..., "आमाको नाम,थर:"),
        // the VERY FIRST pure Nepali person name before "जिल्ला:" / "प्रदेश:" / "साल:" is the holder's name!
        if (holderLabelIdx >= 0) {
            for (j in (holderLabelIdx + 1) until minOf(holderLabelIdx + 16, officerStartIdx)) {
                val cand = lines[j].trim()
                if (cand.contains(":")) continue
                if (isNepaliFormLabelOrPlace(cand)) continue
                if (isValidDevanagariPersonName(cand)) return cand
            }
        }
        return null
    }

    private fun extractRelativeName(lines: List<String>, officerStartIdx: Int, isFather: Boolean): String? {
        for (i in 0 until officerStartIdx) {
            val line = lines[i]
            val lower = line.lowercase()
            val matches = if (isFather) {
                line.contains("बाबुको नाम") || lower.contains("father")
            } else {
                line.contains("आमाको नाम") || lower.contains("mother")
            }
            if (matches && line.contains(":")) {
                val after = line.substringAfter(":").trim()
                    .substringBefore("|").substringBefore("ठेगाना").substringBefore("ना.प्र.नं").trim()
                if (isValidPersonName(after)) return after
            }
        }
        return null
    }

    private fun extractBestAddress(lines: List<String>, asciiLines: List<String>): String? {
        // 1. Direct labeled Address line (Passport / NID / License)
        val direct = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if ((lower.contains("permanent address") || lower.startsWith("address")) && line.contains(":")) {
                valueAfterColon(line)?.takeIf { isValidLabelValue(it) && it.length >= 4 }
            } else null
        }
        if (direct != null) return direct

        // 2. Structured English Citizenship Back address (Province, District, Municipality, Ward)
        val enParts = mutableListOf<String>()
        val mun = Regex("""(?i)Municipality\s*[:.]?\s*([A-Za-z][A-Za-z\s-]{1,25})""").find(asciiLines.joinToString("\n"))?.groupValues?.get(1)?.trim()
        val ward = Regex("""(?i)Ward\s*No\.?\s*[:.]?\s*(\d{1,2})""").find(asciiLines.joinToString("\n"))?.groupValues?.get(1)?.trim()
        val dist = Regex("""(?i)District\s*[:.]?\s*([A-Za-z][A-Za-z\s-]{1,25})""").find(asciiLines.joinToString("\n"))?.groupValues?.get(1)?.trim()
        val prov = Regex("""(?i)Province\s*[:.]?\s*([A-Za-z0-9\s-]{1,20})""").find(asciiLines.joinToString("\n"))?.groupValues?.get(1)?.trim()
            ?.substringBefore("District")?.trim()

        if (!mun.isNullOrBlank()) {
            enParts.add(if (!ward.isNullOrBlank()) "$mun-$ward" else mun)
        }
        if (!dist.isNullOrBlank()) enParts.add(dist)
        if (!prov.isNullOrBlank()) enParts.add(prov)
        if (enParts.size >= 2) return enParts.joinToString(", ")

        // 3. Structured Nepali Citizenship Front address
        val neParts = mutableListOf<String>()
        val neMun = lines.firstNotNullOfOrNull { line ->
            if (line.contains("न.पा.") || line.contains("गा.पा.") || line.contains("नगरपालिका") || line.contains("गाउँपालिका")) {
                if (line.contains(":")) valueAfterColon(line) else line.trim()
            } else null
        }
        val neWard = asciiLines.firstNotNullOfOrNull { line ->
            if (line.contains("वडा")) Regex("""(\d{1,2})""").find(line)?.value else null
        }
        val neDist = lines.firstNotNullOfOrNull { line ->
            if (line.startsWith("जिल्ला") && line.contains(":")) valueAfterColon(line) else null
        }
        if (!neMun.isNullOrBlank()) {
            neParts.add(if (!neWard.isNullOrBlank() && !neMun.contains("-")) "$neMun-$neWard" else neMun)
        }
        if (!neDist.isNullOrBlank() && neParts.none { it.contains(neDist) }) neParts.add(neDist)
        if (neParts.isNotEmpty()) return neParts.joinToString(", ")

        return null
    }

    private fun isValidLabelValue(v: String): Boolean {
        val t = v.trim()
        if (t.length < 2) return false
        val stripped = t.replace(Regex("[^A-Za-z0-9\u0900-\u097F]"), "").uppercase()
        if (stripped.isEmpty() || stripped.all { it == 'X' }) return false
        if (stripped.startsWith("XX")) return false
        return true
    }

    private fun isValidPersonName(candidate: String): Boolean {
        val t = candidate.trim()
        if (!isValidLabelValue(t) || t.length < 3) return false
        if (t.any { it.isDigit() || it in '०'..'९' }) return false
        if (t.contains("XX", ignoreCase = true)) return false
        return isValidEnglishPersonName(t) || isValidDevanagariPersonName(t)
    }

    private fun isValidEnglishPersonName(candidate: String): Boolean {
        val t = candidate.trim()
        if (t.length !in 4..45) return false
        if (t.any { !it.isLetter() && it != ' ' && it != '.' && it != '-' }) return false
        if (t.any { isDevanagariChar(it) }) return false
        val upper = t.uppercase()
        if (upper.contains("XX")) return false
        val forbidden = listOf(
            "NEPAL", "CITIZENSHIP", "CERTIFICATE", "GOVERNMENT", "MINISTRY",
            "DATE OF", "PLACE OF", "PERMANENT", "ADDRESS", "PROVINCE", "DISTRICT",
            "MUNICIPALITY", "WARD", "MALE", "FEMALE", "DESCENT", "FOLLOWING",
            "DETAILS", "PASSPORT", "LICENSE", "NATIONAL", "IDENTITY", "FULL NAME",
            "BIRTH", "YEAR", "MONTH", "DAY", "SEX", "ACT"
        )
        if (forbidden.any { upper.contains(it) }) return false
        val words = t.split(Regex("\\s+")).filter { it.length >= 2 }
        if (words.isEmpty()) return false
        // Must have vowels in words (rejects consonant gibberish like "GHRTT")
        return words.all { hasEnglishVowel(it) } && (words.size >= 2 || (t == upper && t.length >= 5))
    }

    private fun isValidDevanagariPersonName(candidate: String): Boolean {
        val t = candidate.trim()
        if (t.length !in 4..40) return false
        if (!t.any { isDevanagariChar(it) }) return false
        if (t.any { it.isDigit() || it in '०'..'९' || it == ':' }) return false
        if (isNepaliFormLabelOrPlace(t)) return false
        val words = t.split(Regex("\\s+")).filter { it.length >= 2 }
        return words.size in 2..4
    }

    private fun isNepaliFormLabelOrPlace(line: String): Boolean {
        val labels = listOf(
            "नेपाल", "सरकार", "मन्त्रालय", "जिल्ला", "प्रशासन", "कार्यालय",
            "नागरिकता", "प्रमाणपत्र", "जन्मस्थान", "स्थायी", "बासस्थान", "जन्म",
            "मिति", "बाबुको", "आमाको", "पति", "पत्नी", "ठेगाना", "प्रदेश",
            "न.पा.", "गा.पा.", "नगरपालिका", "गाउँपालिका", "वडा", "साल",
            "महिना", "गते", "लिङ्ग", "पुरुष", "महिला", "वंशज", "अंगीकृत",
            "दस्तखत", "अधिकारी", "दर्जा", "प्रशासकीय", "अधिकृत", "औँठा", "छाप",
            "बुझाइदिनुहोला", "पर्नु", "प्रहरी", "नाम,थर", "नाम, थर"
        )
        return labels.any { line.contains(it) }
    }

    private fun valueAfterColon(line: String): String? =
        line.substringAfter(":", "").trim().takeIf { it.isNotBlank() }

    /**
     * Formats complete, clean, ready-to-send document details for WhatsApp, SMS, Copy, and QR Code.
     * Automatically pulls holder name, document number, DOB (BS & AD), Father/Mother, Address,
     * Issue Date, Expiry Date (ONLY for expiring documents!), and Authority.
     */
    fun formatDocumentShareText(
        docName: String,
        categoryName: String = "",
        categoryKey: String = "",
        holderName: String? = null,
        docNumber: String = "",
        issueDateAdIso: String? = null,
        issueDateBsIso: String? = null,
        expiryDateAdIso: String? = null,
        expiryDateBsIso: String? = null,
        issuingAuthority: String = "",
        notes: String = "",
        ocrText: String = "",
        memberDobAdIso: String? = null,
        memberDobBsIso: String? = null,
        memberAddress: String? = null,
        hasExpiryDate: Boolean = true,
        isNepali: Boolean = false,
        includeRawOcr: Boolean = false
    ): String {
        val parsed = if (ocrText.isNotBlank()) parseSmartFields(ocrText) else ExtractedFields("")
        val cleanHolder = holderName?.takeIf {
            it.isNotBlank() &&
                !it.equals("Unassigned", ignoreCase = true) &&
                !it.equals("नतोकिएको", ignoreCase = true)
        }
        val resolvedName = buildString {
            val primary = cleanHolder ?: parsed.detectedName
            val secondaryNe = parsed.detectedNameNe
            if (!primary.isNullOrBlank()) {
                append(primary)
                if (!secondaryNe.isNullOrBlank() && !primary.contains(secondaryNe)) {
                    append(" ($secondaryNe)")
                }
            } else if (!secondaryNe.isNullOrBlank()) {
                append(secondaryNe)
            }
        }
        val resolvedNumber = docNumber.ifBlank { parsed.documentNumber.orEmpty() }
        val resolvedDob = when {
            !memberDobBsIso.isNullOrBlank() || !memberDobAdIso.isNullOrBlank() ->
                NepaliCalendar.formatDualDate(memberDobAdIso, memberDobBsIso, isNepali)
            !parsed.detectedDobBs.isNullOrBlank() || !parsed.detectedDobAd.isNullOrBlank() ->
                NepaliCalendar.formatDualDate(parsed.detectedDobAd, parsed.detectedDobBs, isNepali)
            !parsed.detectedDob.isNullOrBlank() -> parsed.detectedDob
            else -> ""
        }
        val resolvedIssue = when {
            !issueDateBsIso.isNullOrBlank() || !issueDateAdIso.isNullOrBlank() ->
                NepaliCalendar.formatDualDate(issueDateAdIso, issueDateBsIso, isNepali)
            !parsed.detectedIssueDate.isNullOrBlank() -> {
                val iso = normalizeDateIso(parsed.detectedIssueDate)
                val yr = iso?.substringBefore("-")?.toIntOrNull() ?: 0
                if (iso != null && yr >= 2040) {
                    val bs = BsDate.parseOrNull(iso)
                    if (bs != null) NepaliCalendar.formatDualDate(NepaliCalendar.bsToAdIso(bs), bs.toIsoString(), isNepali)
                    else parsed.detectedIssueDate
                } else parsed.detectedIssueDate
            }
            else -> ""
        }
        val resolvedExpiry = if (hasExpiryDate && (!expiryDateBsIso.isNullOrBlank() || !expiryDateAdIso.isNullOrBlank())) {
            NepaliCalendar.formatDualDate(expiryDateAdIso, expiryDateBsIso, isNepali)
        } else ""

        val resolvedAuthority = issuingAuthority.ifBlank { parsed.detectedAuthority.orEmpty() }
        val resolvedAddress = memberAddress?.takeIf { it.isNotBlank() } ?: parsed.detectedAddress.orEmpty()
        val cleanNotes = notes.trim().takeIf {
            it.isNotBlank() && !it.equals("Name: XX", ignoreCase = true) && !it.equals("Name: XXX", ignoreCase = true)
        }.orEmpty()

        return buildString {
            appendLine(docName.ifBlank { categoryName })
            if (resolvedName.isNotBlank()) {
                appendLine("${if (isNepali) "नाम, थर" else "Full Name"}: $resolvedName")
            }
            if (resolvedNumber.isNotBlank()) {
                val numLabel = if (categoryKey == "citizenship") {
                    if (isNepali) "नागरिकता नं." else "Citizenship No"
                } else {
                    if (isNepali) "कागजात नं." else "Document No"
                }
                appendLine("$numLabel: $resolvedNumber")
            }
            if (resolvedDob.isNotBlank()) {
                appendLine("${if (isNepali) "जन्म मिति" else "Date of Birth"}: $resolvedDob")
            }
            if (!parsed.detectedGender.isNullOrBlank()) {
                appendLine("${if (isNepali) "लिङ्ग" else "Gender"}: ${parsed.detectedGender}")
            }
            if (!parsed.detectedFatherName.isNullOrBlank()) {
                appendLine("${if (isNepali) "बाबुको नाम" else "Father's Name"}: ${parsed.detectedFatherName}")
            }
            if (!parsed.detectedMotherName.isNullOrBlank()) {
                appendLine("${if (isNepali) "आमाको नाम" else "Mother's Name"}: ${parsed.detectedMotherName}")
            }
            if (resolvedAddress.isNotBlank()) {
                appendLine("${if (isNepali) "ठेगाना" else "Address"}: $resolvedAddress")
            }
            if (resolvedIssue.isNotBlank()) {
                appendLine("${if (isNepali) "जारी मिति" else "Issue Date"}: $resolvedIssue")
            }
            if (resolvedExpiry.isNotBlank()) {
                appendLine("${if (isNepali) "म्याद सकिने मिति" else "Expiry Date"}: $resolvedExpiry")
            }
            if (resolvedAuthority.isNotBlank()) {
                appendLine("${if (isNepali) "जारीकर्ता" else "Issuing Authority"}: $resolvedAuthority")
            }
            if (cleanNotes.isNotBlank() && !resolvedName.contains(cleanNotes, ignoreCase = true)) {
                appendLine("${if (isNepali) "नोट" else "Notes"}: $cleanNotes")
            }
            if (includeRawOcr && ocrText.isNotBlank()) {
                appendLine()
                append(ocrText.trim())
            }
        }.trim()
    }

    private fun normalizeAnyDateToIso(raw: String): String? {
        normalizeDateIso(raw)?.let { return it }
        val ascii = NepaliCalendar.toAsciiDigits(raw)
        val m = Regex("""(\d{1,2})\s+([A-Z]{3,9})\s+(\d{4})""", RegexOption.IGNORE_CASE).find(ascii.trim()) ?: return null
        val d = m.groupValues[1].padStart(2, '0')
        val mon = when (m.groupValues[2].uppercase().take(3)) {
            "JAN" -> "01"
            "FEB" -> "02"
            "MAR" -> "03"
            "APR" -> "04"
            "MAY" -> "05"
            "JUN" -> "06"
            "JUL" -> "07"
            "AUG" -> "08"
            "SEP" -> "09"
            "OCT" -> "10"
            "NOV" -> "11"
            "DEC" -> "12"
            else -> return null
        }
        val y = m.groupValues[3]
        return "$y-$mon-$d"
    }

    fun normalizeDateIso(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = NepaliCalendar.toAsciiDigits(raw.trim()).replace('/', '-').replace('.', '-')
        val parts = cleaned.split('-')
        if (parts.size != 3) return null
        return when {
            parts[0].length == 4 -> {
                val y = parts[0]
                val m = parts[1].padStart(2, '0')
                val d = parts[2].padStart(2, '0')
                "$y-$m-$d"
            }
            parts[2].length == 4 -> {
                val d = parts[0].padStart(2, '0')
                val m = parts[1].padStart(2, '0')
                val y = parts[2]
                "$y-$m-$d"
            }
            else -> null
        }
    }
}
