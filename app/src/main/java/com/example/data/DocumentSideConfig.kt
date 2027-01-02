package com.example.data

/**
 * Single source of truth defining for each Nepali document category:
 * 1. Whether it is double-sided (Front + Back) versus single-sided (Front only).
 * 2. Whether it officially has an Expiry Date in Nepal (e.g., Passport, Driving License,
 *    Visa, Work/Residence Permit, Insurance) versus Lifetime Validity (NO expiry date:
 *    Citizenship, National ID, Birth/Marriage Certificate, PAN, Voter ID, Educational,
 *    Mark Sheet, Lalpurja, Bank, Medical).
 */
data class DocumentSideSpec(
    val isDoubleSided: Boolean,
    val hasExpiryDate: Boolean,
    val frontLabelEn: String,
    val frontLabelNe: String,
    val backLabelEn: String = "",
    val backLabelNe: String = ""
)

object DocumentSideConfig {

    private val singleSidedKeys = setOf(
        "national_id",
        "pan_card",
        "birth_cert",
        "visa",
        "marksheet"
    )

    /**
     * Only Nepal documents that genuinely expire / require renewal show the Expiry Date field.
     * Lifetime Nepali documents (Citizenship, NID, PAN, Voter ID, Birth/Marriage Cert,
     * Lalpurja, Educational, Mark Sheet) NEVER expire and hide the Expiry Date field.
     */
    private val expiringCategoryKeys = setOf(
        "passport",
        "driving_license",
        "visa",
        "work_permit",
        "residence_permit",
        "insurance",
        "other"
    )

    fun hasExpiryDate(categoryKey: String): Boolean {
        if (categoryKey.isBlank()) return true
        // Custom user-created categories can optionally have expiry (e.g., Bluebook renewal)
        if (categoryKey.startsWith("custom_")) return true
        return categoryKey in expiringCategoryKeys
    }

    fun specFor(categoryKey: String): DocumentSideSpec {
        val expires = hasExpiryDate(categoryKey)
        return when (categoryKey) {
            "citizenship" -> DocumentSideSpec(
                isDoubleSided = true,
                hasExpiryDate = false,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
            "voter_id" -> DocumentSideSpec(
                isDoubleSided = true,
                hasExpiryDate = false,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
            "passport" -> DocumentSideSpec(
                isDoubleSided = true,
                hasExpiryDate = true,
                frontLabelEn = "Bio Page (Front)",
                frontLabelNe = "मुख्य पृष्ठ (Bio Page)",
                backLabelEn = "Address Page (Back)",
                backLabelNe = "ठेगाना पृष्ठ (Back)"
            )
            "driving_license" -> DocumentSideSpec(
                isDoubleSided = true,
                hasExpiryDate = true,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
            "lalpurja" -> DocumentSideSpec(
                isDoubleSided = true,
                hasExpiryDate = false,
                frontLabelEn = "Front Page",
                frontLabelNe = "अगाडि पृष्ठ",
                backLabelEn = "Plot / Back Page",
                backLabelNe = "नक्सा / पछाडि पृष्ठ"
            )
            in singleSidedKeys -> DocumentSideSpec(
                isDoubleSided = false,
                hasExpiryDate = expires,
                frontLabelEn = "Front Side (Single)",
                frontLabelNe = "एक मात्र भाग (Single)"
            )
            else -> DocumentSideSpec(
                isDoubleSided = true,
                hasExpiryDate = expires,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
        }
    }

    fun isDoubleSided(categoryKey: String): Boolean = specFor(categoryKey).isDoubleSided
}
