package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

/**
 * Mukta supports BOTH Nepali Devanagari (full conjuncts, half-letters, matras, Nepali digits ०-९)
 * AND crisp Latin/English in one unified typeface so mixed Nepali + English text never breaks.
 */
val MuktaFamily = FontFamily(
    Font(R.font.mukta, FontWeight.Normal),
    Font(R.font.mukta, FontWeight.Medium),
    Font(R.font.mukta, FontWeight.SemiBold),
    Font(R.font.mukta, FontWeight.Bold),
)

val NotoSansDevanagariFamily = FontFamily(
    Font(R.font.noto_sans_devanagari, FontWeight.Normal),
    Font(R.font.noto_sans_devanagari, FontWeight.Medium),
    Font(R.font.noto_sans_devanagari, FontWeight.SemiBold),
    Font(R.font.noto_sans_devanagari, FontWeight.Bold),
)

val NotoSerifDevanagariFamily = FontFamily(
    Font(R.font.noto_serif_devanagari, FontWeight.Normal),
    Font(R.font.noto_serif_devanagari, FontWeight.Medium),
    Font(R.font.noto_serif_devanagari, FontWeight.SemiBold),
    Font(R.font.noto_serif_devanagari, FontWeight.Bold),
)

val HindDevanagariFamily = FontFamily(
    Font(R.font.hind, FontWeight.Normal),
    Font(R.font.hind, FontWeight.Medium),
    Font(R.font.hind, FontWeight.SemiBold),
    Font(R.font.hind, FontWeight.Bold),
)

val KarmaDevanagariFamily = FontFamily(
    Font(R.font.karma, FontWeight.Normal),
    Font(R.font.karma, FontWeight.Medium),
    Font(R.font.karma, FontWeight.SemiBold),
    Font(R.font.karma, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
)

/**
 * Uses Mukta (bilingual English + Nepali Devanagari) for body text even in English mode so
 * Nepali Citizenship names, addresses, numerals (०-९), and OCR text always render cleanly
 * without broken matras or fallback font misalignment.
 */
fun buildAppTypography(isNepali: Boolean): Typography {
    val bodyFamily = if (isNepali) NotoSansDevanagariFamily else MuktaFamily
    val displayFamily = if (isNepali) NotoSansDevanagariFamily else PlusJakartaSansFamily
    return Typography(
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.3).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.2).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 30.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 26.sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 24.sp
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 22.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 24.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 22.sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            lineHeight = 19.sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 18.sp
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp
        ),
    )
}

fun textFamilyForContent(text: String): FontFamily {
    val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
    return if (hasDevanagari) NotoSansDevanagariFamily else MuktaFamily
}

fun numberFamilyForContent(text: String): FontFamily {
    val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
    return if (hasDevanagari) NotoSansDevanagariFamily else JetBrainsMonoFamily
}

fun isAsciiIdCode(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isBlank()) return false
    val hasDevanagari = trimmed.any { it in '\u0900'..'\u097F' }
    return !hasDevanagari && (trimmed.any { it.isDigit() } || (trimmed.length <= 16 && trimmed.all { it.isUpperCase() || it in "-/(). " }))
}

fun idValueFamilyForContent(text: String): FontFamily {
    return if (isAsciiIdCode(text)) JetBrainsMonoFamily else textFamilyForContent(text)
}
