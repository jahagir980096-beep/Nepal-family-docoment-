package com.example.scanner

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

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

/**
 * Offline on-device OCR powered by Google ML Kit (Latin + Devanagari/Nepali scripts).
 * Smartly deduplicates lines across script passes and extracts key document fields so
 * users can auto-fill cleanly or edit manually.
 */
object OfflineOcrEngine {

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    suspend fun recognizeText(bitmap: Bitmap, mode: OcrScriptMode = OcrScriptMode.BOTH): ExtractedFields {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val combined = when (mode) {
            OcrScriptMode.LATIN -> deduplicateLines(runRecognizer(inputImage, isDevanagari = false))
            OcrScriptMode.DEVANAGARI -> deduplicateLines(runRecognizer(inputImage, isDevanagari = true))
            OcrScriptMode.BOTH -> {
                val enText = runRecognizer(inputImage, isDevanagari = false).trim()
                val neText = runRecognizer(inputImage, isDevanagari = true).trim()
                mergeWithoutDuplicates(neText, enText)
            }
        }
        return parseSmartFields(combined)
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

    /**
     * Merges Devanagari and Latin OCR outputs into a clean single list of unique lines
     * without repeating the same English/number lines twice.
     */
    private fun mergeWithoutDuplicates(neText: String, enText: String): String {
        if (neText.isEmpty()) return deduplicateLines(enText)
        if (enText.isEmpty()) return deduplicateLines(neText)

        val seen = mutableSetOf<String>()
        val merged = mutableListOf<String>()

        // Keep Latin pass lines first for crisp numbers & English fields
        enText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isNotEmpty()) {
                val key = normalizeKey(line)
                if (key.isNotEmpty() && seen.add(key)) {
                    merged.add(line)
                }
            }
        }

        // Append only unique Devanagari lines that contain Nepali characters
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
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        // Document number heuristic (Citizenship 27-01-75-12345, Passport P/PA1234567, PAN 9 digits, License)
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

        // Name heuristic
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

        // Issuing Authority heuristic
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

        // Address heuristic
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

    /**
     * Converts any recognized date string (YYYY-MM-DD, YYYY/MM/DD, DD/MM/YYYY) into ISO YYYY-MM-DD.
     */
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
