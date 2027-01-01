package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PureWhite
import com.example.util.BsDate
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar

/**
 * Dual BS / AD date input field that converts instantaneously between Bikram Sambat
 * and Gregorian dates and displays both together.
 */
@Composable
fun DualDateField(
    label: String,
    adIso: String?,
    bsIso: String?,
    initialMode: String = "BS",
    onDateChanged: (adIso: String?, bsIso: String?, mode: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var textValue by remember(mode, adIso, bsIso) {
        mutableStateOf(
            if (mode == "BS") {
                bsIso ?: adIso?.let { NepaliCalendar.adIsoToBs(it)?.toIsoString() }.orEmpty()
            } else {
                adIso ?: bsIso?.let { BsDate.parseOrNull(it)?.let { b -> NepaliCalendar.bsToAdIso(b) } }.orEmpty()
            }
        )
    }

    val previewText = remember(adIso, bsIso, s.isNepali) {
        NepaliCalendar.formatDualDate(adIso, bsIso, s.isNepali)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = mode == "BS",
                    onClick = {
                        mode = "BS"
                        textValue = bsIso ?: adIso?.let { NepaliCalendar.adIsoToBs(it)?.toIsoString() }.orEmpty()
                    },
                    label = { Text("BS", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonSoft,
                        selectedLabelColor = CrimsonPrimary
                    )
                )
                FilterChip(
                    selected = mode == "AD",
                    onClick = {
                        mode = "AD"
                        textValue = adIso ?: bsIso?.let { BsDate.parseOrNull(it)?.let { b -> NepaliCalendar.bsToAdIso(b) } }.orEmpty()
                    },
                    label = { Text("AD", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonSoft,
                        selectedLabelColor = CrimsonPrimary
                    )
                )
            }
        }

        OutlinedTextField(
            value = textValue,
            onValueChange = { raw ->
                val clean = NepaliCalendar.toAsciiDigits(raw)
                textValue = clean
                if (clean.isBlank()) {
                    onDateChanged(null, null, mode)
                } else if (mode == "BS") {
                    val bs = BsDate.parseOrNull(clean)
                    if (bs != null) {
                        val convertedAd = NepaliCalendar.bsToAdIso(bs)
                        onDateChanged(convertedAd, bs.toIsoString(), mode)
                    }
                } else {
                    val parsed = NepaliCalendar.parseAdIso(clean)
                    if (parsed != null) {
                        val normAd = NepaliCalendar.formatAdIso(parsed.first, parsed.second, parsed.third)
                        val convertedBs = NepaliCalendar.adToBs(parsed.first, parsed.second, parsed.third)?.toIsoString()
                        onDateChanged(normAd, convertedBs, mode)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = {
                Text(
                    text = if (mode == "BS") "YYYY-MM-DD (BS)" else "YYYY-MM-DD (AD)",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                )
            },
            supportingText = {
                if (previewText.isNotBlank()) {
                    Text(
                        text = previewText,
                        color = CrimsonPrimary,
                        fontWeight = FontWeight.Medium
                    )
                } else if (textValue.isNotBlank()) {
                    Text(if (mode == "BS") s.dateInputBs else s.dateInputAd)
                }
            },
            leadingIcon = {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = CrimsonPrimary)
            },
            trailingIcon = {
                if (textValue.isNotBlank()) {
                    IconButton(onClick = {
                        textValue = ""
                        onDateChanged(null, null, mode)
                    }) {
                        Icon(Icons.Outlined.Close, contentDescription = s.clearDate)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = PureWhite.copy(alpha = 0.85f),
                focusedBorderColor = CrimsonPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}
