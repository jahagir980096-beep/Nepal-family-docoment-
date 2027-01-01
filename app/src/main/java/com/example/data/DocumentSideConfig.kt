package com.example.data

/**
 * Single source of truth defining which Nepali documents are double-sided (Front + Back)
 * versus single-sided (Front only).
 *
 * Double-sided: Citizenship, Passport (Bio + Address/Back), Driving License, Lalpurja,
 * Marriage Certificate, Work/Residence Permit, Educational Certificates, Medical, Insurance, Other.
 *
 * Single-sided: National ID, Voter ID, PAN Card, Birth Certificate, Visa, Mark Sheet.
 */
data class DocumentSideSpec(
    val isDoubleSided: Boolean,
    val frontLabelEn: String,
    val frontLabelNe: String,
    val backLabelEn: String = "",
    val backLabelNe: String = ""
)

object DocumentSideConfig {

    private val singleSidedKeys = setOf(
        "national_id",
        "voter_id",
        "pan_card",
        "birth_cert",
        "visa",
        "marksheet"
    )

    fun specFor(categoryKey: String): DocumentSideSpec {
        return when (categoryKey) {
            "citizenship" -> DocumentSideSpec(
                isDoubleSided = true,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
            "passport" -> DocumentSideSpec(
                isDoubleSided = true,
                frontLabelEn = "Bio Page (Front)",
                frontLabelNe = "मुख्य पृष्ठ (Bio Page)",
                backLabelEn = "Address Page (Back)",
                backLabelNe = "ठेगाना पृष्ठ (Back)"
            )
            "driving_license" -> DocumentSideSpec(
                isDoubleSided = true,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
            "lalpurja" -> DocumentSideSpec(
                isDoubleSided = true,
                frontLabelEn = "Front Page",
                frontLabelNe = "अगाडि पृष्ठ",
                backLabelEn = "Plot / Back Page",
                backLabelNe = "नक्सा / पछाडि पृष्ठ"
            )
            in singleSidedKeys -> DocumentSideSpec(
                isDoubleSided = false,
                frontLabelEn = "Front Side (Single)",
                frontLabelNe = "एक मात्र भाग (Single)"
            )
            else -> DocumentSideSpec(
                isDoubleSided = true,
                frontLabelEn = "Front Side",
                frontLabelNe = "अगाडि भाग (Front)",
                backLabelEn = "Back Side",
                backLabelNe = "पछाडि भाग (Back)"
            )
        }
    }

    fun isDoubleSided(categoryKey: String): Boolean = specFor(categoryKey).isDoubleSided
}
