package com.example.scanner

import android.graphics.Bitmap
import android.os.Build
import com.example.util.BsDate
import com.example.util.NepaliCalendar
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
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
    val detectedBirthPlace: String? = null,
    val detectedFatherName: String? = null,
    val detectedMotherName: String? = null,
    val detectedSpouseName: String? = null,
    val detectedGender: String? = null,
    val detectedVoterIdNumber: String? = null,
    val detectedPassportNumber: String? = null,
    val detectedCitizenshipNumber: String? = null,
    val detectedCitizenshipType: String? = null,
    val detectedPollingCenter: String? = null,
    val detectedNationality: String? = null,
    val detectedEmergencyContact: String? = null,
    val detectedLicenseCategories: String? = null,
    val detectedBloodGroup: String? = null,
    val detectedPhone: String? = null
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

    /**
     * Ensures a bitmap is safe for ML Kit InputImage.fromBitmap (non-recycled, >= 32x32,
     * and software-backed rather than HARDWARE config). Returns (safeBitmap, shouldRecycle).
     */
    private fun prepareBitmapForMlKit(bitmap: Bitmap): Pair<Bitmap, Boolean>? {
        if (bitmap.isRecycled || bitmap.width < 32 || bitmap.height < 32) return null
        return try {
            val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                bitmap.config == Bitmap.Config.HARDWARE
            if (isHardware) {
                val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
                copy to true
            } else {
                bitmap to false
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun recognizeLatinStructured(bitmap: Bitmap): Text? {
        val prepared = prepareBitmapForMlKit(bitmap) ?: return null
        val (safeBmp, shouldRecycle) = prepared
        return try {
            suspendCancellableCoroutine { cont ->
                try {
                    val inputImage = InputImage.fromBitmap(safeBmp, 0)
                    latinRecognizer.process(inputImage)
                        .addOnSuccessListener { result ->
                            if (cont.isActive) cont.resume(result)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                        .addOnCanceledListener {
                            if (cont.isActive) cont.resume(null)
                        }
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } catch (_: Throwable) {
            null
        } finally {
            if (shouldRecycle && !safeBmp.isRecycled) safeBmp.recycle()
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
        "ADDRESS", "LICENSE", "LICENCE", "CARD", "AUTHORITY", "MINISTRY", "DEPARTMENT",
        "DISTRICT", "WARD", "PERMANENT", "PERSONAL", "FATHER", "MOTHER", "SPOUSE",
        "HOLDER", "NUMBER", "NO.", "PAN", "VOTER", "REGISTRATION", "CERTIFICATE",
        "MALE", "FEMALE", "NPL", "NEP", "KTM", "KATHMANDU", "PROVINCE", "MUNICIPALITY",
        "CATEGORY", "TRANSPORT", "BLOOD", "D.L.", "D.O.I", "D.O.E"
    )

    suspend fun recognizeText(
        bitmap: Bitmap,
        mode: OcrScriptMode = OcrScriptMode.BOTH,
        categoryKey: String = "",
        side: String = "FRONT"
    ): ExtractedFields = withContext(Dispatchers.Default) {
        val prepared = prepareBitmapForMlKit(bitmap) ?: return@withContext ExtractedFields("")
        val (safeBmp, shouldRecycle) = prepared
        try {
            val inputImage = try {
                InputImage.fromBitmap(safeBmp, 0)
            } catch (_: Throwable) {
                return@withContext ExtractedFields("")
            }
            val isPassportHint = categoryKey.equals("passport", ignoreCase = true)
            val isCitizenshipHint = categoryKey.equals("citizenship", ignoreCase = true)
            val isCitizenshipFront = isCitizenshipHint && side.equals("FRONT", ignoreCase = true)
            val isCitizenshipBack = isCitizenshipHint && side.equals("BACK", ignoreCase = true)
            val isVoterId = categoryKey.equals("voter_id", ignoreCase = true)
            val isVoterFront = isVoterId && side.equals("FRONT", ignoreCase = true)
            val isVoterBack = isVoterId && side.equals("BACK", ignoreCase = true)
            val isLicense = categoryKey.equals("driving_license", ignoreCase = true)
            val isLicenseFront = isLicense && side.equals("FRONT", ignoreCase = true)
            val isLicenseBack = isLicense && side.equals("BACK", ignoreCase = true)

            // Passport: crisp Latin OCR first (avoids garbled Devanagari on MRZ & English bio fields)
            if (isPassportHint) {
                val enText = runRecognizerSpatially(inputImage, isDevanagari = false).trim()
                val cleanPassport = runCatching { extractEssentialPassportText(enText, side) }.getOrDefault(enText)
                if (cleanPassport.isNotBlank()) {
                    val formatted = runCatching {
                        if (side.equals("BACK", ignoreCase = true) || PassportCardFormatter.looksLikePassportBack(cleanPassport)) {
                            PassportCardFormatter.formatBackCompact(cleanPassport, forceFormat = true)
                        } else {
                            PassportCardFormatter.formatFrontCompact(cleanPassport, forceFormat = true)
                        }
                    }.getOrDefault(cleanPassport)
                    return@withContext runCatching { parseSmartFields(formatted, categoryKey = "passport") }
                        .getOrElse { ExtractedFields(formatted) }
                }
                val neText = runRecognizerSpatially(inputImage, isDevanagari = true).trim()
                val cleanedFallback = runCatching { filterPassportNoise(mergeEnglishAndNepali(neText, enText)) }.getOrDefault(enText)
                return@withContext runCatching { parseSmartFields(cleanedFallback, categoryKey = "passport") }
                    .getOrElse { ExtractedFields(cleanedFallback) }
            }

            // Nepali Citizenship Front Side is 100% Devanagari — running Latin OCR on it produces
            // European/garbled hallucinations like "I. U. 4.: o6-0-c3" and "HI. 9.Ä".
            if (isCitizenshipFront && mode != OcrScriptMode.LATIN) {
                val neText = runRecognizerSpatially(inputImage, isDevanagari = true).trim()
                val compactFront = runCatching {
                    CitizenshipCardFormatter.formatFrontCompact(neText, forceFormat = true)
                }.getOrDefault(neText)
                return@withContext runCatching { parseSmartFields(compactFront, categoryKey = "citizenship") }
                    .getOrElse { ExtractedFields(compactFront) }
            }

            val combined = when (mode) {
                OcrScriptMode.LATIN -> {
                    val cleaned = cleanOcrOutput(
                        runRecognizerSpatially(inputImage, isDevanagari = false),
                        allowLatin = true
                    )
                    when {
                        isLicenseBack || DrivingLicenseCardFormatter.looksLikeDrivingLicenseBack(cleaned) ->
                            DrivingLicenseCardFormatter.formatBackCompact(cleaned, forceFormat = isLicense)
                        isLicenseFront || DrivingLicenseCardFormatter.looksLikeDrivingLicense(cleaned) ->
                            DrivingLicenseCardFormatter.formatFrontCompact(cleaned, forceFormat = isLicense)
                        isVoterBack || VoterIdCardFormatter.looksLikeVoterIdBack(cleaned) ->
                            VoterIdCardFormatter.formatBackCompact(cleaned, forceFormat = isVoterId)
                        isVoterFront || VoterIdCardFormatter.looksLikeVoterId(cleaned) ->
                            VoterIdCardFormatter.formatFrontCompact(cleaned, forceFormat = isVoterId)
                        else -> cleaned
                    }
                }
                OcrScriptMode.DEVANAGARI -> {
                    val neText = runRecognizerSpatially(inputImage, isDevanagari = true)
                    val cleaned = cleanOcrOutput(neText, allowLatin = false)
                    when {
                        isVoterBack || VoterIdCardFormatter.looksLikeVoterIdBack(cleaned) ->
                            VoterIdCardFormatter.formatBackCompact(cleaned, forceFormat = isVoterId)
                        isVoterFront || VoterIdCardFormatter.looksLikeVoterId(cleaned) ->
                            VoterIdCardFormatter.formatFrontCompact(cleaned, forceFormat = isVoterId)
                        isCitizenshipFront || CitizenshipCardFormatter.looksLikeFront(cleaned) ->
                            CitizenshipCardFormatter.formatFrontCompact(cleaned, forceFormat = isCitizenshipHint)
                        else -> cleaned
                    }
                }
                OcrScriptMode.BOTH -> {
                    val neText = runRecognizerSpatially(inputImage, isDevanagari = true).trim()
                    val enText = runRecognizerSpatially(inputImage, isDevanagari = false).trim()

                    // Auto-detect passport even when user scanned from Home before selecting category
                    if (looksLikePassport(enText)) {
                        val essential = runCatching { extractEssentialPassportText(enText, side) }.getOrDefault(enText)
                        if (essential.isNotBlank()) {
                            val formatted = runCatching {
                                if (side.equals("BACK", ignoreCase = true) || PassportCardFormatter.looksLikePassportBack(essential)) {
                                    PassportCardFormatter.formatBackCompact(essential, forceFormat = true)
                                } else {
                                    PassportCardFormatter.formatFrontCompact(essential, forceFormat = true)
                                }
                            }.getOrDefault(essential)
                            return@withContext runCatching { parseSmartFields(formatted, categoryKey = "passport") }
                                .getOrElse { ExtractedFields(formatted) }
                        }
                    }
                    val merged = mergeEnglishAndNepali(neText, enText)
                    when {
                        isLicenseBack || (isLicense && DrivingLicenseCardFormatter.looksLikeDrivingLicenseBack(merged)) ->
                            DrivingLicenseCardFormatter.formatBackCompact(merged, forceFormat = isLicense)
                        isLicenseFront || DrivingLicenseCardFormatter.looksLikeDrivingLicense(merged) ->
                            DrivingLicenseCardFormatter.formatFrontCompact(merged, forceFormat = isLicense)
                        isVoterBack || (isVoterId && VoterIdCardFormatter.looksLikeVoterIdBack(merged)) ->
                            VoterIdCardFormatter.formatBackCompact(merged, forceFormat = isVoterId)
                        isVoterFront || VoterIdCardFormatter.looksLikeVoterId(merged) ->
                            VoterIdCardFormatter.formatFrontCompact(merged, forceFormat = isVoterId)
                        isCitizenshipBack || CitizenshipCardFormatter.looksLikeBack(merged) ->
                            CitizenshipCardFormatter.formatBackCompact(merged, forceFormat = isCitizenshipHint)
                        CitizenshipCardFormatter.looksLikeFront(merged) ->
                            CitizenshipCardFormatter.formatFrontCompact(merged, forceFormat = isCitizenshipHint)
                        else -> merged
                    }
                }
            }
            runCatching { parseSmartFields(combined, categoryKey = categoryKey) }
                .getOrElse { ExtractedFields(combined) }
        } catch (_: Throwable) {
            ExtractedFields("")
        } finally {
            if (shouldRecycle && !safeBmp.isRecycled) safeBmp.recycle()
        }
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

        // Normalize well-known ML Kit OCR typos on Nepali Citizenship & Voter ID cards
        if (hasDevanagari) {
            s = s
                .replace(Regex("ना\\.\\s*प्र\\.\\s*नं\\.?"), "ना.प्र.नं.")
                .replace(Regex("ना\\.\\s*कि\\.?"), "ना.कि.")
                .replace(Regex("मतदाता\\s*परिचय\\s*पत्र"), "मतदाता परिचयपत्र")
                .replace(Regex("मतदाता\\s*नं\\.?"), "मतदाता नं.")
                .replace(Regex("मतदान\\s*केन्द्र"), "मतदान केन्द्र")
                .replace(Regex("निवाचन\\s*आयोग"), "निर्वाचन आयोग")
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
                .replace("Polling Centrc", "Polling Center", ignoreCase = true)
        }
        return s.trim()
    }

    private fun isDevanagariChar(c: Char): Boolean = c in '\u0900'..'\u097F'

    private fun isNepaliDocumentHeader(line: String): Boolean {
        val markers = listOf(
            "नागरिकता", "नेपाल सरकार", "जिल्ला प्रशासन", "गृह मन्त्रालय",
            "जन्मस्थान", "स्थायी बासस्थान", "जन्म मिति", "ना.प्र.नं", "ना. प्र. नं",
            "जन्म दर्ता", "विवाह दर्ता", "प्रमाणपत्र", "गाउँपालिका", "नगरपालिका",
            "निर्वाचन आयोग", "मतदाता परिचयपत्र", "मतदाता नं", "मतदान केन्द्र", "बाबु/आमा"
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
     * Handles both 9-char e-Passports (PA1234567) and 8-digit Nepali MRP passports (09876543),
     * plus multi-column row-merged Bio Pages where two fields share one visual row.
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

        // Supports both e-Passport (PA1234567) and older 8-digit Nepali MRP (09876543 or O9876543)
        val passportNoRegex = Regex("""\b([A-Z]{1,2}\d{6,8}|[0-9O]\d{7})\b""")
        val dateRegex = Regex(
            """\b(\d{1,2}[\s/-]+(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*[\s/-]+\d{4}|\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4})\b""",
            RegexOption.IGNORE_CASE
        )

        rawLines.forEachIndexed { idx, line ->
            val lower = line.lowercase()
            val upper = line.uppercase()

            if (!out.containsKey("Passport No") && (lower.contains("passport no") || lower.contains("passport number"))) {
                val afterColon = if (line.contains(":")) line.substringAfter(":").uppercase() else upper
                val hit = passportNoRegex.find(afterColon)?.value
                    ?: nextValue(idx)?.uppercase()?.let { nxt ->
                        passportNoRegex.findAll(nxt).lastOrNull()?.value
                    }
                if (hit != null) out["Passport No"] = fixPassportNoOcr(hit)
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
            // Handle paired header row ("Nationality  Date of Birth" -> "NEPALESE  10 MAY 1995")
            if (lower.contains("nationality")) {
                val natSource = if (line.contains(":")) {
                    line.substringAfter(":")
                } else if (line.uppercase().let { it.contains("NEPALESE") || it.contains("NEPALI") }) {
                    line
                } else {
                    nextValue(idx).orEmpty()
                }
                val cleanNat = Regex("""(?i)\b(NEPALESE|NEPALI|[A-Z]{4,18})\b""")
                    .findAll(natSource.uppercase())
                    .map { it.value }
                    .firstOrNull { w ->
                        w !in setOf(
                            "NATIONALITY", "DATE", "BIRTH", "PLACE", "ISSUE", "EXPIRY",
                            "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "SEPT", "OCT", "NOV", "DEC"
                        )
                    }
                val existingNat = out["Nationality"]
                if (!cleanNat.isNullOrBlank() && (existingNat.isNullOrBlank() || existingNat.length <= 3)) {
                    out["Nationality"] = cleanNat
                }
            }

            if (lower.contains("date of birth") || lower == "dob") {
                val d = dateRegex.find(line)?.value ?: nextValue(idx)?.let { dateRegex.find(it)?.value }
                if (d != null) out.putIfAbsent("Date of Birth", normalizeAnyDateToIso(d) ?: d)
            }
            if (lower.contains("date of issue") || lower.contains("issued on")) {
                val candidate = if (dateRegex.containsMatchIn(line)) line else nextValue(idx).orEmpty()
                val dates = dateRegex.findAll(candidate).map { it.value }.toList()
                val d = dates.firstOrNull()
                if (d != null) out.putIfAbsent("Date of Issue", normalizeAnyDateToIso(d) ?: d)
                // If same row has BOTH Date of Issue & Date of Expiry, grab the 2nd date as Expiry!
                if (lower.contains("expiry") && dates.size >= 2) {
                    val exp = dates.last()
                    out.putIfAbsent("Date of Expiry", normalizeAnyDateToIso(exp) ?: exp)
                }
            }
            if (lower.contains("date of expiry") || lower.contains("expiry date")) {
                val candidate = if (dateRegex.containsMatchIn(line)) line else nextValue(idx).orEmpty()
                val dates = dateRegex.findAll(candidate).map { it.value }.toList()
                val d = if (lower.contains("issue") && dates.size >= 2) dates.last() else dates.firstOrNull()
                if (d != null) out.putIfAbsent("Date of Expiry", normalizeAnyDateToIso(d) ?: d)
            }
            if (lower.contains("place of birth")) {
                val rawPob = if (line.contains(":")) line.substringAfter(":") else nextValue(idx).orEmpty()
                // Strip trailing " M" or " F" when "Place of Birth  Sex" -> "SUNSARI  M" merges on one row
                val cleanedPob = rawPob
                    .let { if (lower.contains("sex")) it.replace(Regex("""\s+[MFX]\b\s*$""", RegexOption.IGNORE_CASE), "") else it }
                    .replace(Regex("[^A-Za-z0-9 ,.-]"), "")
                    .trim()
                if (cleanedPob.length >= 2 && !isPassportBoilerplate(cleanedPob)) {
                    out.putIfAbsent("Place of Birth", cleanedPob)
                }
                if (lower.contains("sex") && !out.containsKey("Sex")) {
                    Regex("""\b([MF])\b\s*$""", RegexOption.IGNORE_CASE).find(rawPob.trim())?.groupValues?.get(1)?.uppercase()?.let {
                        out["Sex"] = it
                    }
                }
            }
            if (!out.containsKey("Sex") && (lower.startsWith("sex") || lower.contains("/sex"))) {
                val v = (if (line.contains(":")) line.substringAfter(":") else nextValue(idx).orEmpty()).trim().uppercase()
                when {
                    v.startsWith("M") -> out["Sex"] = "M"
                    v.startsWith("F") -> out["Sex"] = "F"
                }
            }
            if (lower.contains("personal no") || lower.contains("citizenship no") || lower.contains("cit. no") || lower.contains("national id")) {
                val citRegex = Regex("""\b(\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{6,14})\b""")
                val candidate = if (citRegex.containsMatchIn(line)) line else nextValue(idx).orEmpty()
                val num = citRegex.find(candidate)?.value
                if (num != null) out.putIfAbsent("Citizenship / Personal No", num)
                // Handle paired "Personal No.  Issuing Authority" -> "06-01-83-01767  MOFA, DOP"
                if ((lower.contains("authority") || candidate.uppercase().contains("MOFA") || candidate.uppercase().contains("DOP")) &&
                    !out.containsKey("Authority")
                ) {
                    val authTail = if (num != null) candidate.substringAfter(num).trim(' ', '|', ',', '-') else candidate
                    val resolved = when {
                        authTail.uppercase().contains("MOFA") && (authTail.uppercase().contains("DOP") || authTail.uppercase().contains("DEPT")) ->
                            "MOFA, Dept. of Passports"
                        authTail.uppercase().contains("DEPARTMENT OF PASSPORT") || authTail.uppercase().contains("DEPT. OF PASSPORT") ->
                            "Department of Passports"
                        authTail.uppercase().contains("MOFA") -> "MOFA Nepal"
                        authTail.length >= 3 -> authTail
                        else -> null
                    }
                    if (!resolved.isNullOrBlank()) out["Authority"] = resolved
                }
            }
            if (!out.containsKey("Authority") && (lower.contains("issuing authority") || lower.contains("authority") || lower.contains("mofa") || lower.contains("dept. of passport") || lower.contains("department of passport"))) {
                val candidateLine = if (upper.contains("MOFA") || upper.contains("DEPARTMENT OF PASSPORT") || upper.contains("DEPT. OF PASSPORT")) {
                    upper
                } else {
                    nextValue(idx).orEmpty().uppercase()
                }
                val v = when {
                    candidateLine.contains("MOFA") && (candidateLine.contains("DOP") || candidateLine.contains("DEPT")) -> "MOFA, Dept. of Passports"
                    candidateLine.contains("DEPARTMENT OF PASSPORT") || candidateLine.contains("DEPT. OF PASSPORT") -> "Department of Passports"
                    candidateLine.contains("MOFA") -> "MOFA Nepal"
                    else -> nextValue(idx)?.trim()
                }
                if (!v.isNullOrBlank() && v.length >= 3 && !Regex("""^\d{2,4}[-/]\d{2}""").containsMatchIn(v)) {
                    out["Authority"] = v
                }
            }
            // Address Page (Back of Nepal Passport)
            if (lower.contains("father")) {
                val v = nextValue(idx)?.trim()
                if (!v.isNullOrBlank() && v.length >= 3 && !isPassportBoilerplate(v)) {
                    out.putIfAbsent("Father's Name", v)
                }
            }
            if (lower.contains("mother")) {
                val v = nextValue(idx)?.trim()
                if (!v.isNullOrBlank() && v.length >= 3 && !isPassportBoilerplate(v)) {
                    out.putIfAbsent("Mother's Name", v)
                }
            }
            if (lower.contains("spouse")) {
                val v = nextValue(idx)?.trim()
                if (!v.isNullOrBlank() && v.length >= 3 && !isPassportBoilerplate(v)) {
                    out.putIfAbsent("Spouse's Name", v)
                }
            }
            if (lower.contains("permanent address") || lower.startsWith("address")) {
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
            val hit = Regex("""\b(PA|PB|PS|PD|PC|PN)\d{6,8}\b""").find(rawText.uppercase())?.value
                ?: Regex("""\b[0-9]\d{7}\b""").find(rawText)?.value
            if (hit != null) out["Passport No"] = hit
        }

        if (out.isEmpty()) {
            return filterPassportNoise(rawText)
        }

        val orderedKeys = listOf(
            "Passport No", "Name", "Nationality", "Date of Birth", "Sex",
            "Place of Birth", "Date of Issue", "Date of Expiry",
            "Citizenship / Personal No", "Authority",
            "Address", "Father's Name", "Mother's Name", "Spouse's Name",
            "Emergency Contact", "Relation", "Phone"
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

    private fun parseTd3Mrz(rawLines: List<String>): MrzParsed? = runCatching {
        val candidates = rawLines
            .map { it.uppercase().replace(" ", "").replace("«", "<").replace("‹", "<") }
            .filter { it.length >= 28 && (it.contains("<<") || it.count { c -> c == '<' } >= 2 || Regex("""\d{6}[MFX<]\d{6}""").containsMatchIn(it)) }

        val line1 = candidates.firstOrNull {
            it.startsWith("P<") || (it.startsWith("P") && it.contains("<<") && it.indexOf('<') in 0..2)
        } ?: return@runCatching null
        val line1Idx = candidates.indexOf(line1)
        val line2 = candidates.drop(line1Idx + 1).firstOrNull { line ->
            Regex("""[A-Z0-9<]{6,9}\d?[A-Z<]{3}\d{6}""").containsMatchIn(line) || line.count { it.isDigit() } >= 8
        }

        val nameBlock = if (line1.length > 5) line1.substring(5) else ""
        val parts = nameBlock.split("<<", limit = 2)
        val surname = parts.getOrNull(0)?.replace('<', ' ')?.replace(Regex("[^A-Z ]"), "")?.trim().orEmpty()
        val given = parts.getOrNull(1)?.replace('<', ' ')?.replace(Regex("[^A-Z ]"), "")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val fullName = listOf(given, surname).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() }

        if (line2 == null || line2.length < 24) {
            return@runCatching MrzParsed(fullName = fullName)
        }

        val padded = line2.padEnd(44, '<')
        // Anchor on the NPL/3-letter country code + DOB(6)+chk+Sex+Expiry(6) pattern so 1-2 char shifts never misalign!
        val anchored = Regex("""^([A-Z0-9<]{6,10})(\d)(NPL|NEP|[A-Z]{3})([0-9OQLSBZ]{6})\d([MFX<])([0-9OQLSBZ]{6})""").find(padded)
        val docNoRaw: String
        val nat: String?
        val dobRaw: String
        val sexChar: String?
        val expRaw: String
        val personalStart: Int
        if (anchored != null) {
            docNoRaw = anchored.groupValues[1].replace("<", "").trim()
            nat = anchored.groupValues[3].replace('0', 'O')
            dobRaw = fixDigitsOcr(anchored.groupValues[4])
            sexChar = anchored.groupValues[5].let { if (it == "M" || it == "F") it else null }
            expRaw = fixDigitsOcr(anchored.groupValues[6])
            personalStart = anchored.range.last + 2 // skip expiry check digit
        } else {
            docNoRaw = padded.substring(0, 9).replace("<", "").trim()
            nat = padded.substring(10, 13).replace("<", "").replace('0', 'O').takeIf { it.length == 3 && it.all(Char::isLetter) }
            dobRaw = fixDigitsOcr(padded.substring(13, 19))
            sexChar = padded[20].let { if (it == 'M' || it == 'F') it.toString() else null }
            expRaw = fixDigitsOcr(padded.substring(21, 27))
            personalStart = 28
        }

        val docNo = docNoRaw.takeIf { it.length >= 6 }?.let { fixPassportNoOcr(it) }
        val dobIso = parseMrzDate(dobRaw, isExpiry = false)
        val expIso = parseMrzDate(expRaw, isExpiry = true)
        val personalEnd = minOf(42, padded.length)
        val personalRaw = if (personalStart in 0 until personalEnd) {
            fixDigitsOcr(padded.substring(personalStart, personalEnd).replace("<", "").trim())
        } else ""
        val personalNo = personalRaw.takeIf { it.length >= 6 && it.count(Char::isDigit) >= 5 }

        MrzParsed(
            passportNumber = docNo,
            fullName = fullName,
            nationality = nat,
            dobIso = dobIso,
            sex = sexChar,
            expiryIso = expIso,
            personalNumber = personalNo
        )
    }.getOrNull()

    private fun fixDigitsOcr(s: String): String = s
        .replace('O', '0')
        .replace('Q', '0')
        .replace('I', '1')
        .replace('L', '1')
        .replace('S', '5')
        .replace('B', '8')
        .replace('Z', '2')

    private fun fixPassportNoOcr(s: String): String {
        val clean = s.uppercase().replace("<", "").trim()
        if (clean.length < 6) return clean
        // 8-char MRP Passport No. is all digits (fix leading 'O' misread as letter O -> '0')
        if (clean.length == 8 && clean.drop(1).count { it.isDigit() || it in "OQILSBZ" } == 7 &&
            clean[0] in setOf('0', 'O', '1', '2', '3', '4', '5', '6', '7', '8', '9')
        ) {
            return fixDigitsOcr(clean)
        }
        // 9-char e-Passport No. starts with 2 letters (PA, PB, PS...) + 7 digits
        return clean.take(2) + fixDigitsOcr(clean.drop(2))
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
            try {
                val client = if (isDevanagari) devanagariRecognizer else latinRecognizer
                client.process(image)
                    .addOnSuccessListener { result ->
                        val formatted = runCatching { formatSpatialText(result) }.getOrDefault("")
                        if (cont.isActive) cont.resume(formatted)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume("")
                    }
                    .addOnCanceledListener {
                        if (cont.isActive) cont.resume("")
                    }
            } catch (_: Throwable) {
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
     * Citizenship Front + Back, Voter ID Front + Back, Passport, Driving License,
     * National ID, PAN, Birth/Marriage Certs).
     * Handles BOTH Nepali Devanagari numerals (०-९) and ASCII numerals (0-9),
     * plus Nepali & English month names.
     */
    fun parseSmartFields(rawText: String, categoryKey: String = ""): ExtractedFields {
        val cleanedRaw = rawText.trim()
        val lines = cleanedRaw.lines()
            .map { normalizeOcrLine(it) }
            .filter { it.isNotBlank() && !it.startsWith("[") }

        val asciiLines = lines.map { NepaliCalendar.toAsciiDigits(it) }
        val allAscii = asciiLines.joinToString("\n")
        val isPassportContext = categoryKey.equals("passport", ignoreCase = true) ||
            lines.any {
                it.contains("NEPAL PASSPORT", ignoreCase = true) ||
                    it.contains("Passport No", ignoreCase = true) ||
                    it.contains("P<NPL", ignoreCase = true) ||
                    it.contains("MINISTRY OF FOREIGN AFFAIRS", ignoreCase = true)
            }
        val isVoterContext = categoryKey.equals("voter_id", ignoreCase = true) ||
            lines.any { it.contains("मतदाता") || it.contains("निर्वाचन आयोग") || it.contains("Voter ID", ignoreCase = true) }
        val isLicenseContext = categoryKey.equals("driving_license", ignoreCase = true) ||
            DrivingLicenseCardFormatter.looksLikeDrivingLicense(cleanedRaw)

        // 1. Document Numbers: distinguish License No. vs Passport No. vs Voter ID No. vs Citizenship No.
        val citNo4SegRegex = Regex("""\b(\d{2,4}\s*[-/]\s*\d{2}\s*[-/]\s*\d{2}\s*[-/]\s*\d{3,6})\b""")
        val citNoFlexRegex = Regex("""\b(\d{2,6}\s*[-/]\s*\d{2,6}(?:\s*[-/]\s*\d{2,6}){0,2})\b""")
        val voterNoRegex = Regex("""\b(\d{7,12})\b""")
        val passportNoRegex = Regex("""\b([A-Z]{1,2}\d{6,8}|[0-9]\d{7})\b""")
        val generalNumberRegex = Regex("""(?i)\b([A-Z]{1,3}\d{6,9}|\d{2,4}[-/]\d{2}[-/]\d{2}[-/]\d{3,6}|\d{2}-\d{2}-\d{6,9}|\d{8,12})\b""")

        val licenseNumber = if (isLicenseContext) DrivingLicenseCardFormatter.extractLicenseNumber(cleanedRaw) else null

        fun cleanNoSpaces(s: String): String = s.replace(Regex("\\s*([-/.])\\s*"), "$1").trim()

        // Find index where Father/Mother section starts so parent Citizenship Nos. never hijack holder's!
        val parentsSectionIdx = lines.indexOfFirst {
            it.contains("बाबुको नाम") || it.contains("आमाको नाम") || it.contains("बाबु/आमा") || it.contains("बाबु / आमा")
        }.let { if (it < 0) asciiLines.size else it }

        var voterIdNumber: String? = null
        for (i in asciiLines.indices) {
            val line = asciiLines[i]
            val lower = line.lowercase()
            val isVoterNoLabel = Regex("""मतदाता\s*(?:परिचय\s*पत्र\s*)?नं?\.?""").containsMatchIn(line) ||
                lower.contains("voter id") || lower.contains("voter no") || lower.contains("voter number")
            if (isVoterNoLabel) {
                val afterLabel = Regex("""(?i)(?:मतदाता\s*(?:परिचय\s*पत्र\s*)?नं?\.?|voter\s*(?:id\s*)?(?:no\.?|number))\s*[:ः.]?\s*(.*)$""")
                    .find(line)?.groupValues?.get(1).orEmpty()
                val hit = voterNoRegex.find(afterLabel)?.value
                    ?: voterNoRegex.find(line)?.value
                    ?: asciiLines.getOrNull(i + 1)?.let { next ->
                        if (!next.contains("ना.प्र.नं") && !next.contains("जन्म")) voterNoRegex.find(next)?.value else null
                    }
                if (hit != null) {
                    voterIdNumber = hit
                    break
                }
            }
        }
        // Column-split Voter ID fallback: standalone 7-12 digit number on its own line in Voter ID context
        if (voterIdNumber == null && isVoterContext) {
            voterIdNumber = asciiLines.firstNotNullOfOrNull { line ->
                val trimmed = line.trim()
                if (Regex("""^\d{7,12}$""").matches(trimmed)) trimmed else null
            }
        }

        var passportNumber: String? = null
        for (i in asciiLines.indices) {
            val line = asciiLines[i]
            val lower = line.lowercase()
            if (lower.contains("passport no") || lower.contains("passport number") || lower.contains("राहदानी नं")) {
                val seg = line.split("|").firstOrNull {
                    it.contains("passport", ignoreCase = true) || it.contains("राहदानी")
                } ?: line
                val afterColon = if (seg.contains(":")) seg.substringAfter(":").uppercase() else seg.uppercase()
                val hit = passportNoRegex.find(afterColon)?.value
                    ?: asciiLines.getOrNull(i + 1)?.uppercase()?.let { passportNoRegex.find(it)?.value }
                if (hit != null) {
                    passportNumber = fixPassportNoOcr(hit)
                    break
                }
            }
        }
        if (passportNumber == null && isPassportContext) {
            passportNumber = asciiLines.firstNotNullOfOrNull { line ->
                Regex("""\b([A-Z]{2}\d{7})\b""").find(line.uppercase())?.value
            }
        }

        // Primary Citizenship / Personal No. (for Citizenship, Voter ID, Driving License, AND Passport Personal No.)
        var citizenshipNumber: String? = null
        for (i in asciiLines.indices) {
            val line = asciiLines[i]
            val lower = line.lowercase()
            if (lower.contains("citizenship certificate no") || lower.contains("citizenship no") ||
                lower.contains("citizenship / personal no") || lower.contains("personal no")
            ) {
                val seg = line.split("|").firstOrNull {
                    it.contains("citizenship", ignoreCase = true) || it.contains("personal", ignoreCase = true)
                } ?: line
                val hit = citNo4SegRegex.find(seg)?.value
                    ?: citNoFlexRegex.find(seg)?.value
                    ?: Regex("""\b(\d{7,14})\b""").find(seg.substringAfter(":", ""))?.value
                    ?: asciiLines.getOrNull(i + 1)?.let { citNo4SegRegex.find(it)?.value ?: citNoFlexRegex.find(it)?.value }
                if (hit != null && !isLikelyDateToken(cleanNoSpaces(hit))) {
                    citizenshipNumber = cleanNoSpaces(hit)
                    break
                }
            }
        }
        if (citizenshipNumber == null) {
            // Search before parents section first (on Citizenship Front, holder's ना.प्र.नं. is always at top!)
            val searchOrder = (0 until parentsSectionIdx).toList() + (parentsSectionIdx until asciiLines.size).toList()
            for (i in searchOrder) {
                val line = asciiLines[i]
                if ((Regex("ना\\.\\s*प्र\\.\\s*नं").containsMatchIn(line) || line.contains("नागरिकता नं")) &&
                    !line.contains("XXX", ignoreCase = true)
                ) {
                    // On Citizenship Front, skip parent lines when searching holder's number unless no other exists
                    if (i >= parentsSectionIdx && !isVoterContext && citizenshipNumber == null &&
                        (line.contains("बाबु") || line.contains("आमा"))
                    ) continue
                    val afterLabel = Regex("""(?:ना\.\s*प्र\.\s*नं\.?|नागरिकता\s*नं\.?)\s*[:ः.]?\s*(.*)$""")
                        .find(line)?.groupValues?.get(1).orEmpty()
                    val hit = citNo4SegRegex.find(afterLabel)?.value
                        ?: citNoFlexRegex.find(afterLabel)?.value
                        ?: citNo4SegRegex.find(line)?.value
                        ?: asciiLines.getOrNull(i + 1)?.let { citNo4SegRegex.find(it)?.value }
                    if (hit != null && !isLikelyDateToken(cleanNoSpaces(hit))) {
                        citizenshipNumber = cleanNoSpaces(hit)
                        break
                    }
                }
            }
        }

        val docNumber = when {
            isLicenseContext -> licenseNumber ?: citizenshipNumber
            isPassportContext -> passportNumber ?: citizenshipNumber ?: voterIdNumber
            isVoterContext -> voterIdNumber ?: citizenshipNumber
            else -> citizenshipNumber ?: voterIdNumber ?: passportNumber ?: licenseNumber
        } ?: asciiLines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("no") || lower.contains("नं") || lower.contains("id") ||
                lower.contains("passport") || lower.contains("pan") ||
                lower.contains("license") || lower.contains("cit") || lower.contains("card")
            ) {
                generalNumberRegex.find(line)?.value?.takeIf { !isLikelyDateToken(it) }
            } else null
        } ?: generalNumberRegex.find(allAscii)?.value?.takeIf { !isLikelyDateToken(it) }

        // 1b. Citizenship Type (ना.कि.: वंशज / अंगीकृत / जन्मसिद्ध)
        val citizenshipType = lines.firstNotNullOfOrNull { line ->
            when {
                Regex("""ना\.\s*कि\.?\s*[:ः.]?\s*([^\s|:]{2,15})""").containsMatchIn(line) ->
                    Regex("""ना\.\s*कि\.?\s*[:ः.]?\s*([^\s|:]{2,15})""").find(line)?.groupValues?.get(1)
                        ?.takeIf { !it.contains("XX", ignoreCase = true) }
                line.contains("वंशज") -> "वंशज"
                line.contains("अंगीकृत") -> "अंगीकृत"
                line.contains("जन्मसिद्ध") -> "जन्मसिद्ध"
                line.contains("गैर आवासीय") -> "गैर आवासीय"
                else -> null
            }
        }

        // 2. Date of Birth (supports numeric dates + English month names + split English/Nepali formats)
        val dateRegex = Regex(
            """\b(\d{4}[-/.]\d{1,2}[-/.]\d{1,2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{4}|\d{1,2}[\s/-]+(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*[\s/-]+\d{4})\b""",
            RegexOption.IGNORE_CASE
        )

        var dobAdIso: String? = null
        var dobBsIso: String? = null

        // Split English DOB on Citizenship Back: Year: 2007  Month: 09 (or SEP)  Day: 28
        val engYear = Regex("""(?i)\bYear\s*[:.]?\s*(\d{4})\b""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        val engMonthRaw = Regex("""(?i)\bMonth\s*[:.]?\s*([A-Za-z]{3,9}|\d{1,2})\b""").find(allAscii)?.groupValues?.get(1)
        val engMonth = engMonthRaw?.toIntOrNull() ?: parseEnglishMonthNumber(engMonthRaw)
        val engDay = Regex("""(?i)\bDay\s*[:.]?\s*(\d{1,2})\b""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        if (engYear != null && engMonth != null && engDay != null && engYear in 1900..2035 && engMonth in 1..12 && engDay in 1..31) {
            dobAdIso = NepaliCalendar.formatAdIso(engYear, engMonth, engDay)
            dobBsIso = NepaliCalendar.adToBs(engYear, engMonth, engDay)?.toIsoString()
        }

        // Split Nepali DOB on Citizenship Front: साल: २०६४ महिना: ०६ (or असोज) गते: ११
        val nepYear = Regex("""साल\s*[:ः.]?\s*(\d{4})""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        val nepMonthRaw = Regex("""महिना\s*[:ः.]?\s*([^\s:ः|,]{1,14})""").find(allAscii)?.groupValues?.get(1)
        val nepMonth = nepMonthRaw?.toIntOrNull() ?: parseNepaliMonthNumber(nepMonthRaw)
        val nepDay = Regex("""गते\s*[:ः.]?\s*(\d{1,2})""").find(allAscii)?.groupValues?.get(1)?.toIntOrNull()
        if (nepYear != null && nepMonth != null && nepDay != null && NepaliCalendar.isValidBsDate(nepYear, nepMonth, nepDay)) {
            val bs = BsDate(nepYear, nepMonth, nepDay)
            if (dobBsIso == null) dobBsIso = bs.toIsoString()
            if (dobAdIso == null) dobAdIso = NepaliCalendar.bsToAdIso(bs)
        }

        // Inline Nepali month-name DOB (e.g. "जन्म मिति: २०६४ असोज १९" or "२०६४ आश्विन १९")
        if (dobBsIso == null) {
            for (line in asciiLines) {
                if (line.contains("जन्म") || line.contains("dob", ignoreCase = true) || line.contains("birth", ignoreCase = true)) {
                    val m = Regex("""(\d{4})\s+([\u0900-\u097F]{2,12})\s+(\d{1,2})""").find(line)
                    if (m != null) {
                        val y = m.groupValues[1].toIntOrNull()
                        val mon = parseNepaliMonthNumber(m.groupValues[2])
                        val d = m.groupValues[3].toIntOrNull()
                        if (y != null && mon != null && d != null && NepaliCalendar.isValidBsDate(y, mon, d)) {
                            val bs = BsDate(y, mon, d)
                            dobBsIso = bs.toIsoString()
                            if (dobAdIso == null) dobAdIso = NepaliCalendar.bsToAdIso(bs)
                            break
                        }
                    }
                }
            }
        }

        // Standard single-line, paired-segment ("DOB (AD): 1995-05-10 | Nationality: ..."), or next-line DOB
        var directDobRaw: String? = null
        for (i in asciiLines.indices) {
            val line = asciiLines[i]
            val seg = line.split("|").firstOrNull { s ->
                val sl = s.lowercase()
                (sl.contains("dob") || sl.contains("d.o.b") || sl.contains("date of birth") || sl.contains("जन्म")) && !sl.contains("place")
            } ?: line
            val lower = seg.lowercase()
            if (lower.contains("dob") || lower.contains("d.o.b") || lower.contains("birth") || lower.contains("जन्म")) {
                val hit = dateRegex.find(seg)?.value
                    ?: asciiLines.getOrNull(i + 1)?.let { next ->
                        if (!next.contains("जारी") && !next.contains("issue", ignoreCase = true) && !next.contains("d.o.i", ignoreCase = true)) {
                            dateRegex.find(next)?.value
                        } else null
                    }
                if (hit != null) {
                    directDobRaw = hit
                    break
                }
            }
        }
        if (directDobRaw != null && (dobAdIso == null || dobBsIso == null)) {
            val norm = normalizeDateIso(directDobRaw)
            if (norm != null) {
                val yr = norm.substringBefore("-").toIntOrNull() ?: 0
                if (yr >= 2040 && !isPassportContext) {
                    BsDate.parseOrNull(norm)?.let {
                        if (dobBsIso == null) dobBsIso = it.toIsoString()
                        if (dobAdIso == null) dobAdIso = NepaliCalendar.bsToAdIso(it)
                    }
                } else {
                    NepaliCalendar.parseAdIso(norm)?.let { (y, m, d) ->
                        if (dobAdIso == null) dobAdIso = NepaliCalendar.formatAdIso(y, m, d)
                        if (dobBsIso == null) dobBsIso = NepaliCalendar.adToBs(y, m, d)?.toIsoString()
                    }
                }
            }
        }
        val dobDisplay = directDobRaw ?: dobAdIso ?: dobBsIso

        // 3. Issue Date (segment-aware so "Issued: 2025-01-15 | Expiry: 2035-01-14" & "D.O.I. | D.O.E." stay distinct!)
        var issueDate: String? = null
        for (i in asciiLines.indices) {
            val line = asciiLines[i]
            for (seg in line.split("|")) {
                val lower = seg.lowercase()
                val isExplicitIssue = lower.contains("issue") || lower.contains("issued") ||
                    lower.contains("d.o.i") || lower.contains("doi:") || lower.contains("जारी")
                val isCitizenshipMiti = seg.contains("मिति") &&
                    !seg.contains("जन्म") && !seg.contains("म्याद") && !seg.contains("समाप्त")
                if (isExplicitIssue || isCitizenshipMiti) {
                    val hit = dateRegex.find(seg)?.value
                        ?: if (!line.contains("|")) asciiLines.getOrNull(i + 1)?.let { dateRegex.find(it)?.value } else null
                    if (hit != null) {
                        issueDate = normalizeDateIso(hit) ?: hit
                        break
                    }
                }
            }
            if (issueDate != null) break
        }

        // 4. Expiry Date (segment-aware so "Issued | Expiry" & "D.O.I. | D.O.E." never read the Issue Date!)
        val expiryDate = asciiLines.firstNotNullOfOrNull { line ->
            line.split("|").firstNotNullOfOrNull { seg ->
                val lower = seg.lowercase()
                if (lower.contains("exp") || lower.contains("d.o.e") || lower.contains("doe:") ||
                    lower.contains("valid until") || lower.contains("valid upto") ||
                    lower.contains("समाप्त") || lower.contains("म्याद")
                ) {
                    dateRegex.find(seg)?.value?.let { normalizeDateIso(it) ?: it }
                } else null
            } ?: if (!line.contains("|") && (line.lowercase().contains("exp") || line.lowercase().contains("d.o.e") || line.lowercase().contains("valid"))) {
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

        // 6. Father's Name, Mother's Name (including combined Voter ID "बाबु/आमाको नाम"), & Spouse's Name
        val holderNamesSet = setOfNotNull(nepaliHolderName, englishHolderName)
        val (combinedFather, combinedMother) = extractCombinedParentsName(lines, officerStartIdx)
        val fatherName = extractRelativeName(lines, officerStartIdx, RelativeKind.FATHER, holderNamesSet) ?: combinedFather
        val motherName = extractRelativeName(lines, officerStartIdx, RelativeKind.MOTHER, holderNamesSet) ?: combinedMother
        val spouseName = extractRelativeName(lines, officerStartIdx, RelativeKind.SPOUSE, holderNamesSet)

        // 7. Gender / Sex (segment-aware for paired lines like "Full Name: ... | Sex: Male (M)")
        val gender = lines.firstNotNullOfOrNull { line ->
            line.split("|").firstNotNullOfOrNull { seg ->
                val lower = seg.lowercase()
                when {
                    lower.contains("sex") || lower.contains("gender") -> {
                        val v = Regex("""(?i)\b(?:sex|gender)\s*[:.]?\s*([A-Za-z]+)""")
                            .find(seg)?.groupValues?.get(1)?.uppercase().orEmpty()
                        when {
                            v.startsWith("M") -> "Male"
                            v.startsWith("F") -> "Female"
                            v.startsWith("O") -> "Other"
                            else -> null
                        }
                    }
                    seg.contains("लिङ्ग") || seg.contains("लिंग") -> {
                        when {
                            seg.contains("पुरुष") -> "पुरुष (Male)"
                            seg.contains("महिला") -> "महिला (Female)"
                            seg.contains("अन्य") -> "अन्य (Other)"
                            else -> valueAfterColon(seg)?.trim()
                        }
                    }
                    else -> null
                }
            }
        }

        // 8. Polling Center (मतदान केन्द्र — Nepal Voter ID)
        val pollingCenter = extractPollingCenter(lines)

        // 9. Issuing Authority (Citizenship, Voter ID / Election Commission, Passport, Driving License DOTM, etc.)
        val authority = lines.firstNotNullOfOrNull { line ->
            when {
                line.contains("जिल्ला प्रशासन कार्यालय") ->
                    line.substring(line.indexOf("जिल्ला प्रशासन कार्यालय")).substringBefore("|").trim()
                line.contains("जिल्ला निर्वाचन कार्यालय") ->
                    line.substring(line.indexOf("जिल्ला निर्वाचन कार्यालय")).substringBefore("|").trim()
                line.contains("निर्वाचन आयोग") -> "निर्वाचन आयोग, नेपाल"
                line.contains("Election Commission", ignoreCase = true) -> "Election Commission, Nepal"
                line.contains("यातायात व्यवस्था कार्यालय") ->
                    line.substring(line.indexOf("यातायात व्यवस्था कार्यालय")).substringBefore("|").trim()
                line.contains("Transport Management Office", ignoreCase = true) ->
                    line.substring(line.indexOf("Transport Management Office", ignoreCase = true)).substringBefore("|").trim()
                else -> null
            }
        } ?: lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                (lower.contains("issuing authority") || lower.contains("issuing office") || lower.startsWith("authority")) && line.contains(":") ->
                    valueAfterColon(line)?.substringBefore("|")?.trim()?.takeIf { isValidLabelValue(it) }
                (lower.contains("department of passport") || lower.contains("dept. of passport") || lower.contains("mofa")) ->
                    if (line.contains(":")) valueAfterColon(line)?.substringBefore("|")?.trim() else line.trim()
                lower.contains("dept. of transport") || lower.contains("department of transport") ->
                    "Department of Transport Management, Nepal"
                else -> null
            }
        } ?: lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            when {
                (line.contains("कार्यालय") || line.contains("विभाग")) && line.contains(":") ->
                    valueAfterColon(line)?.takeIf { isValidLabelValue(it) }
                !isVoterContext && !isLicenseContext && (line.contains("जिल्ला") || lower.contains("district")) && line.contains(":") ->
                    valueAfterColon(line)?.let { stripInlineNepaliLabels(stripInlineEnglishLabels(it)) }
                        ?.takeIf { isValidLabelValue(it) }
                        ?.let { "जिल्ला प्रशासन कार्यालय $it" }
                lower.contains("government of nepal") -> "Government of Nepal"
                else -> null
            }
        }

        // 10. Birth Place, Permanent Address, Nationality, Emergency Contact & Driving License details
        val birthPlace = extractBirthPlace(lines, asciiLines)
        val address = extractBestAddress(lines, asciiLines)
        val nationality = lines.firstNotNullOfOrNull { line ->
            if (line.contains("Nationality", ignoreCase = true)) {
                val seg = line.split("|").firstOrNull { it.contains("Nationality", ignoreCase = true) } ?: line
                Regex("""(?i)Nationality\s*[:.]?\s*([A-Za-z ()]+)""").find(seg)?.groupValues?.get(1)
                    ?.trim()?.takeIf { it.length >= 3 }
            } else null
        }
        val emergencyContact = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if ((lower.contains("emergency contact") || lower.contains("next of kin")) && line.contains(":")) {
                valueAfterColon(line)?.substringBefore("|")?.trim()?.takeIf { isValidLabelValue(it) }
            } else null
        }
        val licenseCategories = if (isLicenseContext) {
            DrivingLicenseCardFormatter.extractLicenseCategories(cleanedRaw).joinToString(", ").takeIf { it.isNotBlank() }
        } else null
        val bloodGroup = DrivingLicenseCardFormatter.extractBloodGroup(cleanedRaw)
        val phone = asciiLines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            if (lower.contains("contact") || lower.contains("phone") || lower.contains("mobile") || lower.contains("tel") || line.contains("सम्पर्क")) {
                val seg = line.split("|").firstOrNull { s ->
                    val sl = s.lowercase()
                    sl.contains("contact") || sl.contains("phone") || sl.contains("mobile") || sl.contains("tel") || s.contains("सम्पर्क")
                } ?: line
                Regex("""(\+?\d[\d\s-]{6,14}\d)""").find(seg)?.value?.trim()
            } else null
        }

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
            detectedBirthPlace = birthPlace,
            detectedFatherName = fatherName,
            detectedMotherName = motherName,
            detectedSpouseName = spouseName,
            detectedGender = gender,
            detectedVoterIdNumber = voterIdNumber,
            detectedPassportNumber = passportNumber,
            detectedCitizenshipNumber = citizenshipNumber,
            detectedCitizenshipType = citizenshipType,
            detectedPollingCenter = pollingCenter,
            detectedNationality = nationality,
            detectedEmergencyContact = emergencyContact,
            detectedLicenseCategories = licenseCategories,
            detectedBloodGroup = bloodGroup,
            detectedPhone = phone
        )
    }

    private enum class RelativeKind { FATHER, MOTHER, SPOUSE }

    private fun isLikelyDateToken(token: String): Boolean {
        val norm = normalizeDateIso(token) ?: return false
        val parts = norm.split("-")
        if (parts.size != 3) return false
        val y = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val d = parts[2].toIntOrNull() ?: return false
        return y in 1900..2150 && m in 1..12 && d in 1..32
    }

    private fun parseEnglishMonthNumber(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        return when (raw.trim().uppercase().take(3)) {
            "JAN" -> 1
            "FEB" -> 2
            "MAR" -> 3
            "APR" -> 4
            "MAY" -> 5
            "JUN" -> 6
            "JUL" -> 7
            "AUG" -> 8
            "SEP" -> 9
            "OCT" -> 10
            "NOV" -> 11
            "DEC" -> 12
            else -> null
        }
    }

    private fun parseNepaliMonthNumber(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val t = raw.trim()
        return when {
            t.startsWith("वैशा") || t.startsWith("बैशा") -> 1
            t.startsWith("जेठ") || t.startsWith("ज्येष्ठ") -> 2
            t.startsWith("असा") || t.startsWith("आषा") -> 3
            t.startsWith("साउ") || t.startsWith("श्राव") -> 4
            t.startsWith("भद") || t.startsWith("भाद्र") -> 5
            t.startsWith("असो") || t.startsWith("आश्वि") || t.startsWith("अश्वि") -> 6
            t.startsWith("कार्ति") || t.startsWith("कात्ति") -> 7
            t.startsWith("मंसि") || t.startsWith("मङ्सि") || t.startsWith("मार्ग") -> 8
            t.startsWith("पुष") || t.startsWith("पुस") || t.startsWith("पौष") -> 9
            t.startsWith("माघ") -> 10
            t.startsWith("फागु") || t.startsWith("फाल्गु") -> 11
            t.startsWith("चैत") || t.startsWith("चैत्र") -> 12
            else -> null
        }
    }

    private fun stripInlineEnglishLabels(raw: String): String {
        return raw
            .substringBefore("|")
            .replace(
                Regex(
                    """(?i)\b(?:sex|gender|date\s*of\s*birth|dob|d\.o\.b|d\.o\.i|d\.o\.e|b\.g|blood\s*group|category|year|month|day|place\s*of\s*birth|birth\s*place|permanent\s*address|address|province|district|rural\s*municipality|sub[-\s]*metropolitan|metropolitan|municipality|vdc|ward\s*no\.?|ward|citizenship\s*(?:certificate\s*)?no\.?|voter\s*(?:id\s*)?no\.?|polling\s*(?:center|centre|station)|full\s*name|issue\s*date)\b.*$"""
                ),
                ""
            )
            .trim(' ', ':', ';', ',', '.', '-', '/')
    }

    private fun stripInlineNepaliLabels(raw: String): String {
        return raw
            .substringBefore("|")
            .replace(
                Regex(
                    """(?:लिङ्ग|लिंग|वडा\s*नं\.?|वडा|जिल्ला|प्रदेश|गा\.वि\.स\.|म\.न\.पा\.|उ\.म\.न\.पा\.|न\.पा\.|गा\.पा\.|महानगरपालिका|उपमहानगरपालिका|नगरपालिका|गाउँपालिका|जन्मस्थान|स्थायी|बासस्थान|जन्म\s*मिति|साल|महिना|गते|ठेगाना|ना\.\s*प्र\.\s*नं\.?|नागरिकता\s*नं\.?|ना\.\s*कि\.?|मतदाता\s*नं\.?|मतदान\s*केन्द्र|बाबुको|आमाको|बाबु/आमा|बाबु\s*/\s*आमा|पति|पत्नी|दर्जा|मिति|उमेर)\s*[:ः.;]?.*$"""
                ),
                ""
            )
            .trim(' ', ':', 'ः', ';', ',', '.', '-', '/')
    }

    private fun extractEnglishHolderName(lines: List<String>, officerStartIdx: Int): String? {
        for (i in lines.indices) {
            if (i >= officerStartIdx) break
            val line = lines[i]
            val lower = line.lowercase()
            if (lower.contains("father") || lower.contains("mother") || lower.contains("spouse") ||
                lower.contains("officer") || lower.contains("husband") || lower.contains("wife") ||
                lower.startsWith("f/h")
            ) {
                continue
            }
            val isNameLabel = lower.contains("full name") || lower.contains("voter name") ||
                lower.startsWith("name:") || lower.startsWith("name :") || lower.contains("holder name")
            if (isNameLabel) {
                val afterLabel = Regex("""(?i)(?:full\s*name|voter\s*name|holder\s*name|name)\s*[:.]?\s*(.*)$""")
                    .find(line)?.groupValues?.get(1)?.let { stripInlineEnglishLabels(it) }
                if (!afterLabel.isNullOrBlank() && isValidPersonName(afterLabel)) return afterLabel

                // Column-split OCR (like Citizenship Back where "Full Name:" is followed by labels then "SAMIR AHAMAD")
                for (j in (i + 1)..minOf(i + 7, officerStartIdx - 1)) {
                    val cand = stripInlineEnglishLabels(lines[j].trim())
                    if (cand.contains(":")) continue
                    if (isValidEnglishPersonName(cand)) return cand
                }
            }
        }
        return null
    }

    private fun extractNepaliHolderName(lines: List<String>, officerStartIdx: Int): String? {
        var holderLabelIdx = -1
        val nameLabelRegex = Regex("""(?:मतदाताको\s*नाम(?:\s*[,./]?\s*थर)?|नाम\s*[,./;]\s*थर|नाम\s+थर|नाम(?=\s*[:ः.\-]))\s*[:ः.\-]?\s*(.*)$""")
        for (i in 0 until officerStartIdx) {
            val line = lines[i]
            if (line.contains("बाबु") || line.contains("आमा") || line.contains("पिता") ||
                line.contains("माता") || line.contains("पति") || line.contains("पत्नी") ||
                line.contains("अधिकारी")
            ) continue
            val match = nameLabelRegex.find(line)
            if (match != null) {
                holderLabelIdx = i
                val afterLabel = stripInlineNepaliLabels(match.groupValues[1])
                if (afterLabel.isNotBlank() && isValidPersonName(afterLabel)) return afterLabel
                break
            }
        }

        // Column-split Citizenship / Voter ID fallback:
        // After the label block ("नाम,थर:", ...), the FIRST pure Nepali person name before place/DOB is the holder!
        if (holderLabelIdx >= 0) {
            for (j in (holderLabelIdx + 1) until minOf(holderLabelIdx + 16, officerStartIdx)) {
                val cand = stripInlineNepaliLabels(lines[j].trim())
                if (cand.contains(":")) continue
                if (isNepaliFormLabelOrPlace(cand)) continue
                if (isValidDevanagariPersonName(cand)) return cand
            }
        }
        return null
    }

    /**
     * Parses Nepal Voter ID combined parents line: "बाबु / आमाको नाम: मिकाइल मिया / मैहरुन खातुन"
     * or "पिता/माताको नाम: ..." into (fatherName, motherName).
     */
    private fun extractCombinedParentsName(lines: List<String>, officerStartIdx: Int): Pair<String?, String?> {
        val combinedRegex = Regex("""(?:बाबु\s*[/,]\s*आमाको\s*नाम(?:\s*,?\s*थर)?|पिता\s*[/,]\s*माताको\s*नाम(?:\s*,?\s*थर)?|father\s*/\s*mother(?:'s)?\s*name)\s*[:ः.]?\s*(.*)$""", RegexOption.IGNORE_CASE)
        for (i in 0 until officerStartIdx) {
            val line = lines[i]
            val m = combinedRegex.find(line) ?: continue
            var payload = stripInlineNepaliLabels(stripInlineEnglishLabels(m.groupValues[1]))
            if (payload.isBlank()) {
                val next = lines.getOrNull(i + 1)?.trim().orEmpty()
                if (!next.contains(":") && !next.contains("ः")) {
                    payload = stripInlineNepaliLabels(stripInlineEnglishLabels(next))
                }
            }
            if (payload.isBlank()) continue
            val parts = payload.split("/", " / ", " र ", ",").map { it.trim() }.filter { cand ->
                isValidPersonName(cand) || (
                    cand.length in 3..32 &&
                        cand.any { isDevanagariChar(it) } &&
                        !cand.any { it.isDigit() || it in '०'..'९' } &&
                        !isNepaliFormLabelOrPlace(cand) &&
                        isValidLabelValue(cand)
                    )
            }
            if (parts.size >= 2) return parts[0] to parts[1]
            if (parts.size == 1) return parts[0] to null
        }
        return null to null
    }

    private fun extractRelativeName(
        lines: List<String>,
        officerStartIdx: Int,
        kind: RelativeKind,
        excludeNames: Set<String> = emptySet()
    ): String? {
        val regex = when (kind) {
            RelativeKind.FATHER -> Regex("""(?i)(?:बाबुको\s*नाम(?:\s*[,./]?\s*थर)?|पिताको\s*नाम(?:\s*[,./]?\s*थर)?|father\s*/\s*husband(?:'s)?(?:\s*name)?|f\s*/\s*h\s*name|father(?:'s)?\s*name)\s*[:ः.]?\s*(.*)$""")
            RelativeKind.MOTHER -> Regex("""(?i)(?:आमाको\s*नाम(?:\s*[,./]?\s*थर)?|माताको\s*नाम(?:\s*[,./]?\s*थर)?|mother(?:'s)?\s*name)\s*[:ः.]?\s*(.*)$""")
            RelativeKind.SPOUSE -> Regex("""(?i)(?:पति\s*[/,]?\s*पत्नीको\s*नाम(?:\s*[,./]?\s*थर)?|पति(?:को)?\s*नाम|पत्नी(?:को)?\s*नाम|spouse(?:'s)?\s*name|husband(?:'s)?\s*name|wife(?:'s)?\s*name)\s*[:ः.]?\s*(.*)$""")
        }
        for (i in 0 until officerStartIdx) {
            val line = lines[i]
            // Avoid matching combined "बाबु/आमाको नाम" as single mother/father
            if (line.contains("बाबु/आमा") || line.contains("बाबु / आमा") || line.contains("पिता/माता")) continue
            val m = regex.find(line) ?: continue
            val afterRaw = m.groupValues[1]
            val after = stripInlineNepaliLabels(stripInlineEnglishLabels(afterRaw))
            if (isValidPersonName(after) && after !in excludeNames) return after

            // Check immediate next line ONLY if it's a clean person name (not the holder's own name in column-split OCR!)
            val next = lines.getOrNull(i + 1)?.trim().orEmpty()
            if (next.isNotBlank() && !next.contains(":") && !next.contains("ः") && !isNepaliFormLabelOrPlace(next)) {
                val cleanNext = stripInlineNepaliLabels(stripInlineEnglishLabels(next))
                if (isValidPersonName(cleanNext) && cleanNext !in excludeNames) return cleanNext
            }
        }
        return null
    }

    private fun extractPollingCenter(lines: List<String>): String? {
        val regex = Regex("""(?i)(?:मतदान\s*केन्द्र|polling\s*(?:center|centre|station))\s*[:ः.]?\s*(.*)$""")
        for (i in lines.indices) {
            val m = regex.find(lines[i]) ?: continue
            val inline = m.groupValues[1].substringBefore("|").trim(' ', ':', 'ः', ';', '-')
            if (inline.length >= 3 && isValidLabelValue(inline)) return inline
            val next = lines.getOrNull(i + 1)?.trim().orEmpty()
            if (next.length >= 3 && !next.contains(":") && !next.contains("ः") && isValidLabelValue(next)) {
                return next
            }
        }
        return null
    }

    private fun extractBirthPlace(lines: List<String>, asciiLines: List<String>): String? {
        // 1. Direct English "Place of Birth:" / "Birth Place:" (excluding multi-label sub-structured header)
        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase()
            if ((lower.contains("place of birth") || lower.contains("birth place")) && line.contains(":")) {
                val after = Regex("""(?i)(?:place\s*of\s*birth|birth\s*place)\s*[:.]?\s*(.*)$""")
                    .find(line)?.groupValues?.get(1)?.trim().orEmpty()
                if (after.contains("District", ignoreCase = true) || after.contains("Municipality", ignoreCase = true) || after.contains("Province", ignoreCase = true)) {
                    val structured = buildEnglishAddressFromSlice(after)
                    if (!structured.isNullOrBlank()) return structured
                } else if (isValidLabelValue(after) && after.length >= 3) {
                    return stripInlineEnglishLabels(after).takeIf { it.length >= 3 }
                }
            }
            if (line.contains("जन्मस्थान") && (line.contains(":") || line.contains("ः"))) {
                val after = line.substringAfter(":").substringAfter("ः").trim()
                if (after.contains("जिल्ला") || after.contains("न.पा.") || after.contains("गा.पा.") || after.contains("वडा")) {
                    val structured = buildNepaliAddressFromSlice(after, NepaliCalendar.toAsciiDigits(after))
                    if (!structured.isNullOrBlank()) return structured
                } else if (isValidLabelValue(after) && after.length >= 3) {
                    return after
                }
            }
        }
        return null
    }

    private fun buildEnglishAddressFromSlice(sliceAscii: String): String? {
        val enParts = mutableListOf<String>()
        val mun = Regex("""(?i)(?:Rural\s+Municipality|Sub[-\s]*Metropolitan(?:\s+City)?|Metropolitan(?:\s+City)?|Municipality|Nagarpalika|Gaupalika|R\.M\.|M\.C\.|VDC)\s*[:.]?\s*([^\n:]{2,32})""")
            .find(sliceAscii)?.groupValues?.get(1)
            ?.let { stripInlineEnglishLabels(it) }?.takeIf { it.length >= 2 }
        val ward = Regex("""(?i)Ward\s*(?:No\.?)?\s*[:.]?\s*(\d{1,2})""").find(sliceAscii)?.groupValues?.get(1)?.trim()
        val dist = Regex("""(?i)District\s*[:.]?\s*([^\n:]{2,32})""").find(sliceAscii)?.groupValues?.get(1)
            ?.let { stripInlineEnglishLabels(it) }?.takeIf { it.length >= 2 }
        val prov = Regex("""(?i)Province\s*[:.]?\s*([^\n:]{2,28})""").find(sliceAscii)?.groupValues?.get(1)
            ?.let { stripInlineEnglishLabels(it) }?.takeIf { it.length >= 2 }

        if (!mun.isNullOrBlank()) enParts.add(if (!ward.isNullOrBlank()) "$mun-$ward" else mun)
        if (!dist.isNullOrBlank()) enParts.add(dist)
        if (!prov.isNullOrBlank()) enParts.add(prov)
        return enParts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    /**
     * Extracts Nepali Municipality/Gaupalika/VDC name safely even when the printed label is
     * a slash-compound like "गा.वि.स./न.पा.: दुहवी" or "गा.पा./न.पा.: दुहवी" or "महानगरपालिका: विराटनगर".
     */
    internal fun extractNepaliMunicipalityName(text: String): Pair<String?, String> {
        val unitToken = """(?:गा\.\s*वि\.\s*स\.|गा\.\s*पा\.|न\.\s*पा\.|म\.\s*न\.\s*पा\.|उ\.\s*म\.\s*न\.\s*पा\.|महानगरपालिका|उपमहानगरपालिका|नगरपालिका|गाउँपालिका)"""
        val compoundRegex = Regex("""$unitToken(?:\s*/\s*$unitToken)*\s*[:ः]\s*([^\n:]{2,32})""")
        val labelNoColonRegex = Regex("""(?:गा\.\s*वि\.\s*स\.\s*/\s*न\.\s*पा\.|गा\.\s*पा\.\s*/\s*न\.\s*पा\.|न\.\s*पा\.\s*/\s*गा\.\s*पा\.|महानगरपालिका|उपमहानगरपालिका|नगरपालिका|गाउँपालिका|न\.\s*पा\.|गा\.\s*पा\.)\s+([^\n:0-9०-९/-]{2,28})""")
        val match = compoundRegex.find(text) ?: labelNoColonRegex.find(text)
        if (match != null) {
            val rawName = stripInlineNepaliLabels(match.groupValues[1])
            val clean = rawName.takeIf { it.length >= 2 && !it.startsWith("-") && !it.startsWith("/") }
            val matchedPrefix = match.value.substringBefore(match.groupValues[1]).replace(" ", "")
            val unit = when {
                matchedPrefix.contains("महानगर") || matchedPrefix.contains("म.न.पा.") -> "म.न.पा."
                matchedPrefix.contains("उपमहानगर") || matchedPrefix.contains("उ.म.न.पा.") -> "उ.म.न.पा."
                matchedPrefix.contains("गाउँपालिका") && !matchedPrefix.contains("न.पा.") -> "गा.पा."
                matchedPrefix.contains("गा.पा.") && !matchedPrefix.contains("न.पा.") -> "गा.पा."
                else -> "न.पा."
            }
            if (clean != null) return clean to unit
        }
        return null to "न.पा."
    }

    internal fun buildNepaliAddressFromSlice(sliceNe: String, sliceAscii: String): String? {
        val neParts = mutableListOf<String>()
        val (neMun, unit) = extractNepaliMunicipalityName(sliceNe)
        val neWard = Regex("""वडा\s*(?:नं\.?)?\s*[:ः.]?\s*(\d{1,2})""").find(sliceAscii)?.groupValues?.get(1)
        val neDist = Regex("""जिल्ला\s*[:ः.]\s*([^\n:]{2,26})""").find(sliceNe)?.groupValues?.get(1)
            ?.let { stripInlineNepaliLabels(it) }
            ?.takeIf { it.length >= 2 && !it.contains("प्रशासन") && !it.contains("निर्वाचन") }
        val neProv = Regex("""प्रदेश\s*[:ः.]\s*([^\n:]{2,24})""").find(sliceNe)?.groupValues?.get(1)
            ?.let { stripInlineNepaliLabels(it) }
            ?.takeIf { it.length >= 2 }

        if (!neMun.isNullOrBlank()) {
            val munWithUnit = if (neMun.contains("न.पा.") || neMun.contains("गा.पा.") || neMun.contains("पालिका")) {
                neMun
            } else "$neMun $unit"
            val wardNe = neWard?.let { NepaliCalendar.toNepaliDigits(it) }
            neParts.add(if (!wardNe.isNullOrBlank() && !munWithUnit.contains("-")) "$munWithUnit-$wardNe" else munWithUnit)
        }
        if (!neDist.isNullOrBlank() && neParts.none { it.contains(neDist) }) neParts.add(neDist)
        if (!neProv.isNullOrBlank() && neParts.none { it.contains(neProv) }) neParts.add("$neProv प्रदेश")
        return neParts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    private fun extractBestAddress(lines: List<String>, asciiLines: List<String>): String? {
        // 1. Direct labeled Address line (Passport / NID / License / already-formatted card)
        val direct = lines.firstNotNullOfOrNull { line ->
            val lower = line.lowercase()
            val isDirectEn = (lower.contains("permanent address") || lower.startsWith("address")) && line.contains(":")
            val isDirectNe = (line.startsWith("स्थायी बासस्थान:") || line.startsWith("स्थायी ठेगाना:") || line.startsWith("ठेगाना:"))
            if (isDirectEn || isDirectNe) {
                val after = valueAfterColon(line)?.trim().orEmpty()
                val isSubStructured = after.contains("Province", ignoreCase = true) ||
                    after.contains("District", ignoreCase = true) ||
                    after.contains("Municipality", ignoreCase = true) ||
                    after.contains("प्रदेश:") || after.contains("जिल्ला:") ||
                    after.contains("न.पा.:") || after.contains("गा.पा.:")
                if (!isSubStructured && isValidLabelValue(after) && after.length >= 4) {
                    if (isDirectNe) {
                        after
                    } else {
                        val healedLegacy = after
                            .replace(Regex("""(?i)\b(?:Day|Month|Year)\b(?=\s*,|\s*$)"""), "")
                            .replace(Regex("""\s+,"""), ",")
                            .replace(Regex("""\s{2,}"""), " ")
                            .trim(' ', ',', ':', ';', '-')
                        stripInlineEnglishLabels(healedLegacy).takeIf { it.length >= 4 }
                    }
                } else null
            } else null
        }
        if (direct != null) return direct

        // 2. Structured English Citizenship Back address (prefer Permanent Address slice if both Birth Place & Permanent Address exist)
        val joinedAscii = asciiLines.joinToString("\n")
        val permEnIdx = joinedAscii.indexOf("Permanent Address", ignoreCase = true)
        val permEnSlice = if (permEnIdx >= 0) joinedAscii.substring(permEnIdx) else joinedAscii
        val enFromPerm = buildEnglishAddressFromSlice(permEnSlice)
        if (!enFromPerm.isNullOrBlank() && enFromPerm.contains(",")) return enFromPerm
        val enFromAll = buildEnglishAddressFromSlice(joinedAscii)
        if (!enFromAll.isNullOrBlank() && enFromAll.contains(",")) return enFromAll

        // 3. Structured Nepali address (Citizenship Front / Voter ID)
        val joinedNe = lines.joinToString("\n")
        val permNeIdx = joinedNe.indexOf("स्थायी बासस्थान").takeIf { it >= 0 }
            ?: joinedNe.indexOf("स्थायी ठेगाना").takeIf { it >= 0 }
            ?: joinedNe.indexOf("ठेगाना").takeIf { it >= 0 }
            ?: -1
        if (permNeIdx >= 0) {
            val sliceNe = joinedNe.substring(permNeIdx)
            val fromPerm = buildNepaliAddressFromSlice(sliceNe, NepaliCalendar.toAsciiDigits(sliceNe))
            if (!fromPerm.isNullOrBlank()) return fromPerm
        }
        val fromAllNe = buildNepaliAddressFromSlice(joinedNe, joinedAscii)
        if (!fromAllNe.isNullOrBlank()) return fromAllNe

        // Fallback standalone Nepali municipality-ward line (e.g. "दुहवी न.पा.-४ सुनसरी")
        return lines.firstOrNull { (it.contains("न.पा.-") || it.contains("गा.पा.-")) && !it.contains(":") }
    }

    private fun isValidLabelValue(v: String): Boolean {
        val t = v.trim()
        if (t.length < 2) return false
        val stripped = t.replace(Regex("[^A-Za-z0-9\u0900-\u097F]"), "").uppercase()
        if (stripped.isEmpty() || stripped.all { it == 'X' }) return false
        if (stripped.startsWith("XX")) return false
        if (t == "छैन" || t == "-" || t == "--" || t == "---") return false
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
            "BIRTH", "YEAR", "MONTH", "DAY", "SEX", "ACT", "ELECTION", "COMMISSION",
            "VOTER", "POLLING", "CENTER", "CENTRE"
        )
        if (forbidden.any { upper.contains(it) }) return false
        val words = t.split(Regex("\\s+")).filter { it.length >= 2 }
        if (words.isEmpty()) return false
        return words.all { hasEnglishVowel(it) } && (words.size >= 2 || (t == upper && t.length >= 5))
    }

    private fun isValidDevanagariPersonName(candidate: String): Boolean {
        val t = candidate.trim()
        if (t.length !in 4..40) return false
        if (!t.any { isDevanagariChar(it) }) return false
        if (t.any { it.isDigit() || it in '०'..'९' || it == ':' || it == 'ः' }) return false
        if (isNepaliFormLabelOrPlace(t)) return false
        val words = t.split(Regex("\\s+")).filter { it.length >= 2 }
        return words.size in 2..4
    }

    private fun isNepaliFormLabelOrPlace(line: String): Boolean {
        val labels = listOf(
            "नेपाल", "सरकार", "मन्त्रालय", "जिल्ला", "प्रशासन", "कार्यालय",
            "नागरिकता", "प्रमाणपत्र", "जन्मस्थान", "स्थायी", "बासस्थान", "जन्म",
            "मिति", "बाबुको", "आमाको", "बाबु/आमा", "पिता", "माता", "पति", "पत्नी",
            "ठेगाना", "प्रदेश", "न.पा.", "गा.पा.", "गा.वि.स.", "म.न.पा.", "उ.म.न.पा.",
            "नगरपालिका", "गाउँपालिका", "महानगरपालिका", "उपमहानगरपालिका", "वडा", "साल",
            "महिना", "गते", "लिङ्ग", "लिंग", "पुरुष", "महिला", "वंशज", "अंगीकृत",
            "दस्तखत", "अधिकारीको", "अधिकारी:", "प्रमाणपत्र दिने", "दर्जा", "प्रशासकीय", "अधिकृत", "औँठा", "औंठा", "छाप",
            "बुझाइदिनुहोला", "पर्नु", "प्रहरी", "नाम,थर", "नाम, थर", "नाम थर",
            "निर्वाचन", "आयोग", "मतदाता", "परिचयपत्र", "मतदान", "केन्द्र", "उमेर", "विद्यालय"
        )
        return labels.any { line.contains(it) }
    }

    private fun valueAfterColon(line: String): String? =
        line.substringAfter(":", "").trim().takeIf { it.isNotBlank() }

    /**
     * Formats complete, clean, ready-to-send document details for WhatsApp, SMS, Copy, and QR Code.
     * Automatically pulls holder name, document number, Voter ID / Citizenship No., Citizenship Type,
     * DOB (BS & AD), Gender, Father/Mother/Spouse, Birth Place, Address, Polling Center,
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
        val parsed = if (ocrText.isNotBlank()) parseSmartFields(ocrText, categoryKey = categoryKey) else ExtractedFields("")
        val cleanHolder = holderName?.takeIf {
            it.isNotBlank() &&
                !it.equals("Unassigned", ignoreCase = true) &&
                !it.equals("नतोकिएको", ignoreCase = true) &&
                !it.equals("Family Shared", ignoreCase = true)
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
        val isPassport = categoryKey.equals("passport", ignoreCase = true)
        val resolvedIssue = when {
            !issueDateBsIso.isNullOrBlank() || !issueDateAdIso.isNullOrBlank() ->
                NepaliCalendar.formatDualDate(issueDateAdIso, issueDateBsIso, isNepali)
            !parsed.detectedIssueDate.isNullOrBlank() -> {
                val iso = normalizeDateIso(parsed.detectedIssueDate)
                val yr = iso?.substringBefore("-")?.toIntOrNull() ?: 0
                if (iso != null && yr >= 2040 && !isPassport) {
                    val bs = BsDate.parseOrNull(iso)
                    if (bs != null) NepaliCalendar.formatDualDate(NepaliCalendar.bsToAdIso(bs), bs.toIsoString(), isNepali)
                    else parsed.detectedIssueDate
                } else parsed.detectedIssueDate
            }
            else -> ""
        }
        val resolvedExpiry = when {
            !hasExpiryDate -> ""
            !expiryDateBsIso.isNullOrBlank() || !expiryDateAdIso.isNullOrBlank() ->
                NepaliCalendar.formatDualDate(expiryDateAdIso, expiryDateBsIso, isNepali)
            !parsed.detectedExpiryDate.isNullOrBlank() -> parsed.detectedExpiryDate
            else -> ""
        }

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
                val numLabel = when (categoryKey) {
                    "passport" -> if (isNepali) "राहदानी नं." else "Passport No"
                    "citizenship" -> if (isNepali) "नागरिकता नं." else "Citizenship No"
                    "voter_id" -> if (isNepali) "मतदाता नं." else "Voter ID No"
                    "driving_license" -> if (isNepali) "लाइसेन्स नं. (D.L. No.)" else "D.L. No"
                    "national_id" -> if (isNepali) "राष्ट्रिय परिचय नं. (NIN)" else "NIN"
                    "pan_card" -> if (isNepali) "पान नं. (PAN)" else "PAN No"
                    else -> if (isNepali) "कागजात नं." else "Document No"
                }
                appendLine("$numLabel: $resolvedNumber")
            }
            if (!parsed.detectedLicenseCategories.isNullOrBlank()) {
                appendLine("${if (isNepali) "वर्ग (Category)" else "Category"}: ${parsed.detectedLicenseCategories}")
            }
            if (!parsed.detectedBloodGroup.isNullOrBlank()) {
                appendLine("${if (isNepali) "रक्त समूह (B.G.)" else "Blood Group"}: ${parsed.detectedBloodGroup}")
            }
            if ((categoryKey == "voter_id" || categoryKey == "driving_license" || isPassport) && !parsed.detectedCitizenshipNumber.isNullOrBlank() &&
                parsed.detectedCitizenshipNumber != resolvedNumber
            ) {
                val citLabel = if (isPassport) {
                    if (isNepali) "नागरिकता / व्यक्तिगत नं." else "Citizenship / Personal No"
                } else {
                    if (isNepali) "नागरिकता नं." else "Citizenship No"
                }
                appendLine("$citLabel: ${parsed.detectedCitizenshipNumber}")
            }
            if (isPassport && !parsed.detectedNationality.isNullOrBlank()) {
                appendLine("${if (isNepali) "राष्ट्रियता" else "Nationality"}: ${parsed.detectedNationality}")
            }
            if (categoryKey == "citizenship" && !parsed.detectedCitizenshipType.isNullOrBlank()) {
                appendLine("${if (isNepali) "नागरिकताको किसिम" else "Citizenship Type"}: ${parsed.detectedCitizenshipType}")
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
            if (!parsed.detectedSpouseName.isNullOrBlank()) {
                appendLine("${if (isNepali) "पति/पत्नीको नाम" else "Spouse's Name"}: ${parsed.detectedSpouseName}")
            }
            if (!parsed.detectedBirthPlace.isNullOrBlank() && !parsed.detectedBirthPlace.equals(resolvedAddress, ignoreCase = true)) {
                appendLine("${if (isNepali) "जन्मस्थान" else "Birth Place"}: ${parsed.detectedBirthPlace}")
            }
            if (resolvedAddress.isNotBlank()) {
                appendLine("${if (isNepali) "स्थायी ठेगाना" else "Address"}: $resolvedAddress")
            }
            if (!parsed.detectedPhone.isNullOrBlank()) {
                appendLine("${if (isNepali) "सम्पर्क नं." else "Contact"}: ${parsed.detectedPhone}")
            }
            if (isPassport && !parsed.detectedEmergencyContact.isNullOrBlank()) {
                appendLine("${if (isNepali) "आपतकालीन सम्पर्क" else "Emergency Contact"}: ${parsed.detectedEmergencyContact}")
            }
            if (!parsed.detectedPollingCenter.isNullOrBlank()) {
                appendLine("${if (isNepali) "मतदान केन्द्र" else "Polling Center"}: ${parsed.detectedPollingCenter}")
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
            if (cleanNotes.isNotBlank() && !resolvedName.contains(cleanNotes, ignoreCase = true) && !cleanNotes.startsWith("DOB:")) {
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
        val trimmed = NepaliCalendar.toAsciiDigits(raw.trim())
        // Support English month-name dates ("15 JAN 2025", "14-JAN-2035", "JAN 15 2025")
        val namedDayFirst = Regex(
            """\b(\d{1,2})[\s/\-.]+(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*[\s,/\-.]+(\d{4})\b""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (namedDayFirst != null) {
            val d = namedDayFirst.groupValues[1].padStart(2, '0')
            val m = monthAbbrevToNum(namedDayFirst.groupValues[2])
            val y = namedDayFirst.groupValues[3]
            if (m != null) return "$y-$m-$d"
        }
        val namedMonthFirst = Regex(
            """\b(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*[\s/\-.]+(\d{1,2})[\s,/\-.]+(\d{4})\b""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (namedMonthFirst != null) {
            val m = monthAbbrevToNum(namedMonthFirst.groupValues[1])
            val d = namedMonthFirst.groupValues[2].padStart(2, '0')
            val y = namedMonthFirst.groupValues[3]
            if (m != null) return "$y-$m-$d"
        }

        val cleaned = trimmed.replace('/', '-').replace('.', '-')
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

    private fun monthAbbrevToNum(mon: String): String? = when (mon.uppercase().take(3)) {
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
        else -> null
    }
}
