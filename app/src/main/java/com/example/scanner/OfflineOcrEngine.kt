package com.example.scanner

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.atan2

enum class OcrScriptMode { LATIN, DEVANAGARI, BOTH }

data class ExtractedFields(
    val fullText: String,
    val documentNumber: String? = null,
    val detectedName: String? = null,
    val detectedDob: String? = null,
    val detectedIssueDate: String? = null,
    val detectedExpiryDate: String? = null,
    val detectedAuthority: String? = null,
    val detectedAddress: String? = null
)

data class SideOcrSections(
    val frontText: String = "",
    val backText: String = "",
    val hasLabeledSections: Boolean = false
)

/**
 * Offline on-device OCR powered by Google ML Kit (Latin + Devanagari/Nepali scripts).
 * - Deduplicates lines across script passes.
 * - For Passports: parses TD3 MRZ + essential bio/address fields only (strips watermarks & junk).
 * - For double-sided docs (Citizenship, Passport, License, etc.): keeps Front & Back OCR
 *   in separate labeled sections so scanning one side never wipes the other side's text.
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

    /**
     * Quick Latin pass returning ML Kit Text blocks/lines/cornerPoints for orientation & skew detection.
     */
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

    /**
     * Estimates document text skew angle (in degrees) from Latin OCR line corner points.
     * Returns null if there aren't enough reliable horizontal text lines.
     */
    fun estimateSkewAngleDegrees(textResult: Text): Float? {
        val angles = mutableListOf<Double>()
        for (block in textResult.textBlocks) {
            for (line in block.lines) {
                val pts = line.cornerPoints
                if (pts != null && pts.size >= 2 && line.text.length >= 4) {
                    val dx = (pts[1].x - pts[0].x).toDouble()
                    val dy = (pts[1].y - pts[0].y).toDouble()
                    if (dx * dx + dy * dy > 900.0) { // at least ~30px wide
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
        return if (kotlin.math.abs(median) >= 1.2f) median else null
    }

    /**
     * Scores how likely an OCR pass is right-side-up and readable (used when auto-rotating
     * upside-down or sideways gallery/camera photos).
     */
    fun scoreReadability(textResult: Text?): Int {
        if (textResult == null) return 0
        val raw = textResult.text.orEmpty()
        if (raw.isBlank()) return 0

        val upper = raw.uppercase()
        val alnumCount = raw.count { it.isLetterOrDigit() }
        val wordHits = commonDocKeywords.count { upper.contains(it) } * 40
        val mrzBonus = if (upper.contains("P<NPL") || upper.contains("P<NEP") || upper.contains("<<<")) 180 else 0

        // Prefer wide horizontal lines over tall vertical/rotated line boxes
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
        "MALE", "FEMALE", "NPL", "NEP", "KTM", "KATHMANDU"
    )

    suspend fun recognizeText(
        bitmap: Bitmap,
        mode: OcrScriptMode = OcrScriptMode.BOTH,
        categoryKey: String = "",
        side: String = "FRONT"
    ): ExtractedFields {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val isPassportHint = categoryKey.equals("passport", ignoreCase = true)

        // For Passport: run crisp Latin OCR first (avoids garbled Devanagari from MRZ & English fields)
        if (isPassportHint) {
            val enText = runRecognizer(inputImage, isDevanagari = false).trim()
            val cleanPassport = extractEssentialPassportText(enText, side)
            if (cleanPassport.isNotBlank()) {
                return parseSmartFields(cleanPassport)
            }
            // Fallback for Nepali-only passport back/endorsement page
            val neText = runRecognizer(inputImage, isDevanagari = true).trim()
            val cleanedFallback = filterPassportNoise(mergeWithoutDuplicates(neText, enText))
            return parseSmartFields(cleanedFallback)
        }

        val combined = when (mode) {
            OcrScriptMode.LATIN -> deduplicateLines(runRecognizer(inputImage, isDevanagari = false))
            OcrScriptMode.DEVANAGARI -> deduplicateLines(runRecognizer(inputImage, isDevanagari = true))
            OcrScriptMode.BOTH -> {
                val enText = runRecognizer(inputImage, isDevanagari = false).trim()
                // Auto-detect passport even when user scanned from Home before selecting category!
                if (looksLikePassport(enText)) {
                    val essential = extractEssentialPassportText(enText, side)
                    if (essential.isNotBlank()) {
                        return parseSmartFields(essential)
                    }
                }
                val neText = runRecognizer(inputImage, isDevanagari = true).trim()
                filterGeneralNoise(mergeWithoutDuplicates(neText, enText))
            }
        }
        return parseSmartFields(combined)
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
     * Strips headers, watermarks, rules, legal text, signature labels, and OCR gibberish.
     */
    fun extractEssentialPassportText(rawText: String, side: String = "FRONT"): String {
        val rawLines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (rawLines.isEmpty()) return ""

        val out = LinkedHashMap<String, String>()

        // 1. Parse TD3 MRZ (2 lines of ~44 chars with '<' fillers) — highest accuracy!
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

        // 2. Parse labeled bio/address fields from lines (handles missing/partial MRZ & Back page)
        fun nextValue(idx: Int): String? {
            val cur = rawLines[idx]
            if (cur.contains(":")) {
                val after = cur.substringAfter(":").trim()
                if (after.length >= 2 && !isPassportBoilerplate(after)) return after
            }
            if (cur.contains("/")) {
                // Sometimes OCR puts "Label / Nepali Label Value" or value on next line
                val next = rawLines.getOrNull(idx + 1)?.trim().orEmpty()
                if (next.length >= 2 && !isPassportBoilerplate(next) && !looksLikePassportLabelOnly(next)) {
                    return next
                }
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

            // Passport No
            if (!out.containsKey("Passport No") && (lower.contains("passport no") || lower.contains("passport number"))) {
                val hit = passportNoRegex.find(upper)?.value
                    ?: nextValue(idx)?.uppercase()?.let { passportNoRegex.find(it)?.value }
                if (hit != null) out["Passport No"] = hit
            }
            // Surname / Given Name (only if MRZ didn't already give clean Name)
            if (!out.containsKey("Name")) {
                if (lower.startsWith("surname") || lower.contains("/surname")) {
                    val v = nextValue(idx)?.takeIf { it.all { c -> c.isLetter() || c == ' ' || c == '-' } }
                    if (!v.isNullOrBlank()) out.putIfAbsent("_surname", v.uppercase())
                } else if (lower.startsWith("given name") || lower.contains("given names")) {
                    val v = nextValue(idx)?.takeIf { it.all { c -> c.isLetter() || c == ' ' || c == '-' } }
                    if (!v.isNullOrBlank()) out.putIfAbsent("_given", v.uppercase())
                }
            }
            // Date of Birth
            if (!out.containsKey("Date of Birth") && (lower.contains("date of birth") || lower == "dob")) {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out["Date of Birth"] = normalizeAnyDateToIso(d) ?: d
            }
            // Date of Issue
            if (!out.containsKey("Date of Issue") && (lower.contains("date of issue") || lower.contains("issued on"))) {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out["Date of Issue"] = normalizeAnyDateToIso(d) ?: d
            }
            // Date of Expiry
            if (!out.containsKey("Date of Expiry") && (lower.contains("date of expiry") || lower.contains("expiry date"))) {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out["Date of Expiry"] = normalizeAnyDateToIso(d) ?: d
            }
            // Place of Birth
            if (!out.containsKey("Place of Birth") && lower.contains("place of birth")) {
                val v = nextValue(idx)?.replace(Regex("[^A-Za-z0-9 ,.-]"), "")?.trim()
                if (!v.isNullOrBlank() && v.length >= 2) out["Place of Birth"] = v
            }
            // Nationality
            if (!out.containsKey("Nationality") && lower.contains("nationality")) {
                val v = nextValue(idx)?.uppercase()?.replace(Regex("[^A-Z ]"), "")?.trim()
                if (!v.isNullOrBlank() && v.length in 3..20) out["Nationality"] = v
            }
            // Sex
            if (!out.containsKey("Sex") && (lower.startsWith("sex") || lower.contains("/sex"))) {
                val v = (if (line.contains(":")) line.substringAfter(":") else nextValue(idx).orEmpty()).trim().uppercase()
                when {
                    v.startsWith("M") -> out["Sex"] = "M"
                    v.startsWith("F") -> out["Sex"] = "F"
                }
            }
            // Citizenship / Personal No
            if (!out.containsKey("Citizenship / Personal No") &&
                (lower.contains("personal no") || lower.contains("citizenship no") || lower.contains("cit. no") || lower.contains("national id"))
            ) {
                val num = Regex("""\b(\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{6,14})\b""").find(line)?.value
                    ?: nextValue(idx)?.let { Regex("""\b(\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{6,14})\b""").find(it)?.value }
                if (num != null) out["Citizenship / Personal No"] = num
            }
            // Issuing Authority
            if (!out.containsKey("Authority") && (lower.contains("issuing authority") || lower.contains("authority") || lower.contains("mofa") || lower.contains("dept. of passport") || lower.contains("department of passport"))) {
                val v = when {
                    upper.contains("MOFA") && upper.contains("DOP") -> "MOFA, Dept. of Passports"
                    upper.contains("DEPARTMENT OF PASSPORT") || upper.contains("DEPT. OF PASSPORT") -> "Department of Passports"
                    upper.contains("MOFA") -> "MOFA Nepal"
                    else -> nextValue(idx)?.trim()
                }
                if (!v.isNullOrBlank() && v.length >= 3) out["Authority"] = v
            }
            // Back / Address Page fields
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

        // Combine surname + given name if MRZ didn't provide Name
        if (!out.containsKey("Name")) {
            val sur = out.remove("_surname")
            val giv = out.remove("_given")
            val combinedName = listOfNotNull(giv, sur).joinToString(" ").trim()
            if (combinedName.isNotBlank()) out["Name"] = combinedName
        } else {
            out.remove("_surname")
            out.remove("_given")
        }

        // Fallback regex scan for Nepal passport number if still missing on FRONT/Bio page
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

        // Parse name from line 1: P<NPLSURNAME<<GIVEN<NAMES<<<<<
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
        val prefix = s.take(2)
        val rest = fixDigitsOcr(s.drop(2))
        return prefix + rest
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
            "TYPE/TYPE", "COUNTRY CODE", "PAGE "
        )
        if (junkPhrases.any { u.contains(it) }) return true
        return false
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
            .map { it.trim() }
            .filter { line ->
                if (line.length < 3) return@filter false
                if (isPassportBoilerplate(line)) return@filter false
                val alnum = line.count { it.isLetterOrDigit() }
                if (alnum < 2) return@filter false
                // Drop long decorative watermark/border symbol noise
                if (alnum.toFloat() / line.length < 0.45f) return@filter false
                val key = normalizeKey(line)
                key.isNotEmpty() && seen.add(key)
            }
            .joinToString("\n")
    }

    private fun filterGeneralNoise(rawText: String): String {
        val seen = mutableSetOf<String>()
        return rawText.lines()
            .map { it.trim() }
            .filter { line ->
                if (line.length < 2) return@filter false
                val meaningful = line.count { it.isLetterOrDigit() || it in '\u0900'..'\u097F' }
                if (meaningful < 2) return@filter false
                if (meaningful.toFloat() / line.length < 0.35f) return@filter false
                val key = normalizeKey(line)
                key.isNotEmpty() && seen.add(key)
            }
            .joinToString("\n")
    }

    /**
     * Merges Front & Back OCR text into clear labeled sections so scanning/updating
     * Front side NEVER erases Back side text, and scanning Back side NEVER erases Front side text!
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

    /**
     * Splits stored OCR text back into clean Front Side and Back Side sections.
     */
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

    private fun deduplicateLines(raw: String): String {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<String>()
        raw.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isNotEmpty()) {
                val key = normalizeKey(trimmed)
                if (key.isNotEmpty() && seen.add(key)) {
                    result.add(trimmed)
                }
            }
        }
        return result.joinToString("\n")
    }

    private fun mergeWithoutDuplicates(neText: String, enText: String): String {
        if (neText.isEmpty()) return deduplicateLines(enText)
        if (enText.isEmpty()) return deduplicateLines(neText)

        val seen = mutableSetOf<String>()
        val merged = mutableListOf<String>()

        enText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isNotEmpty()) {
                val key = normalizeKey(line)
                if (key.isNotEmpty() && seen.add(key)) {
                    merged.add(line)
                }
            }
        }

        neText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            val hasDevanagari = line.any { it in '\u0900'..'\u097F' }
            if (line.isNotEmpty() && hasDevanagari) {
                val key = normalizeKey(line)
                if (key.isNotEmpty() && seen.add(key)) {
                    merged.add(line)
                }
            }
        }

        return merged.joinToString("\n")
    }

    private suspend fun runRecognizer(image: InputImage, isDevanagari: Boolean): String =
        suspendCancellableCoroutine { cont ->
            val client = if (isDevanagari) devanagariRecognizer else latinRecognizer
            client.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.orEmpty())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    fun parseSmartFields(rawText: String): ExtractedFields {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("[") }

        val numberRegex = Regex("""(?i)\b([A-Z]{1,3}\d{6,9}|\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{9,12})\b""")
        val docNumber = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("no") || lower.contains("नं") || lower.contains("id") ||
                lower.contains("passport") || lower.contains("pan") ||
                lower.contains("license") || lower.contains("cit") || lower.contains("card")
            ) {
                numberRegex.find(line)?.value
            } else null
        } ?: numberRegex.find(rawText)?.value

        val dateRegex = Regex("""\b(\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4})\b""")

        val dob = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("dob") || lower.contains("birth") || lower.contains("जन्म")) {
                dateRegex.find(line)?.value
            } else null
        }

        val issueDate = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("issue") || lower.contains("जारी") || lower.contains("issued")) {
                dateRegex.find(line)?.value
            } else null
        }

        val expiryDate = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("exp") || lower.contains("valid") || lower.contains("समाप्त") || lower.contains("म्याद")) {
                dateRegex.find(line)?.value
            } else null
        }

        val name = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                lower.contains("full name") && line.contains(":") -> valueAfterColon(line)
                lower.startsWith("name") && line.contains(":") -> valueAfterColon(line)
                (lower.contains("holder") || lower.contains("surname")) && line.contains(":") -> valueAfterColon(line)
                line.contains("नाम") && line.contains(":") -> valueAfterColon(line)
                else -> null
            }
        }

        val authority = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                (lower.contains("authority") || lower.contains("office") || lower.contains("district") ||
                    lower.contains("department") || lower.contains("ministry")) && line.contains(":") -> valueAfterColon(line)
                (line.contains("कार्यालय") || line.contains("जिल्ला") || line.contains("विभाग")) && line.contains(":") -> valueAfterColon(line)
                lower.contains("government of nepal") -> "Government of Nepal"
                else -> null
            }
        }

        val address = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                lower.contains("address") && line.contains(":") -> valueAfterColon(line)
                line.contains("ठेगाना") && line.contains(":") -> valueAfterColon(line)
                lower.contains("permanent") && line.contains(":") -> valueAfterColon(line)
                else -> null
            }
        }

        return ExtractedFields(
            fullText = rawText.trim(),
            documentNumber = docNumber,
            detectedName = name,
            detectedDob = dob,
            detectedIssueDate = issueDate,
            detectedExpiryDate = expiryDate,
            detectedAuthority = authority,
            detectedAddress = address
        )
    }

    private fun valueAfterColon(line: String): String? =
        line.substringAfter(":", "").trim().takeIf { it.isNotBlank() }

    private fun normalizeAnyDateToIso(raw: String): String? {
        normalizeDateIso(raw)?.let { return it }
        // Handle "15 JAN 1995" passport format
        val m = Regex("""(\d{1,2})\s+([A-Z]{3,9})\s+(\d{4})""", RegexOption.IGNORE_CASE).find(raw.trim()) ?: return null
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
        val cleaned = raw.trim().replace('/', '-').replace('.', '-')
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
