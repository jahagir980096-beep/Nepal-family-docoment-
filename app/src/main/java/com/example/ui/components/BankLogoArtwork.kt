package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.BankEmblemStyle
import com.example.data.BankGroup
import com.example.data.NepalBankInfo
import com.example.data.NepalBanks
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PureWhite
import com.example.util.LocalAppStrings
import java.io.File

/**
 * Renders a crisp branded emblem logo for any Nepali bank or digital wallet.
 * If the user uploaded a custom logo image, displays that image cleanly instead.
 */
@Composable
fun BankLogoArtwork(
    bank: NepalBankInfo,
    customLogoPath: String? = null,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val hasCustomFile = !customLogoPath.isNullOrBlank() && File(customLogoPath).exists()
    val cornerRadius = (size.value * 0.28f).dp

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = if (hasCustomFile) PureWhite else Color(bank.primaryColorHex),
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasCustomFile) CrimsonPrimary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.28f)
        )
    ) {
        if (hasCustomFile) {
            AsyncImage(
                model = File(customLogoPath!!),
                contentDescription = bank.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(cornerRadius))
            )
        } else {
            val primary = Color(bank.primaryColorHex)
            val secondary = Color(bank.secondaryColorHex)
            val accent = Color(bank.accentColorHex)
            val fontSize = when {
                bank.monogram.length >= 4 -> (size.value * 0.24f).sp
                bank.monogram.length == 3 -> (size.value * 0.28f).sp
                else -> (size.value * 0.34f).sp
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(primary, secondary))),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when (bank.emblemStyle) {
                        BankEmblemStyle.CIRCLE_RING -> {
                            drawCircle(
                                color = accent.copy(alpha = 0.36f),
                                radius = this.size.minDimension * 0.42f,
                                style = Stroke(width = 2.2f)
                            )
                        }
                        BankEmblemStyle.SHIELD -> {
                            val p = Path().apply {
                                moveTo(this@Canvas.size.width * 0.5f, this@Canvas.size.height * 0.1f)
                                lineTo(this@Canvas.size.width * 0.9f, this@Canvas.size.height * 0.24f)
                                lineTo(this@Canvas.size.width * 0.82f, this@Canvas.size.height * 0.72f)
                                lineTo(this@Canvas.size.width * 0.5f, this@Canvas.size.height * 0.92f)
                                lineTo(this@Canvas.size.width * 0.18f, this@Canvas.size.height * 0.72f)
                                lineTo(this@Canvas.size.width * 0.1f, this@Canvas.size.height * 0.24f)
                                close()
                            }
                            drawPath(p, color = accent.copy(alpha = 0.28f), style = Stroke(width = 2f))
                        }
                        BankEmblemStyle.WAVE -> {
                            drawLine(
                                color = accent.copy(alpha = 0.35f),
                                start = Offset(0f, this.size.height * 0.82f),
                                end = Offset(this.size.width, this.size.height * 0.65f),
                                strokeWidth = 6f
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.22f),
                                start = Offset(0f, this.size.height * 0.18f),
                                end = Offset(this.size.width, this.size.height * 0.35f),
                                strokeWidth = 4f
                            )
                        }
                        BankEmblemStyle.DIAMOND -> {
                            val p = Path().apply {
                                moveTo(this@Canvas.size.width * 0.5f, this@Canvas.size.height * 0.08f)
                                lineTo(this@Canvas.size.width * 0.92f, this@Canvas.size.height * 0.5f)
                                lineTo(this@Canvas.size.width * 0.5f, this@Canvas.size.height * 0.92f)
                                lineTo(this@Canvas.size.width * 0.08f, this@Canvas.size.height * 0.5f)
                                close()
                            }
                            drawPath(p, color = accent.copy(alpha = 0.26f), style = Stroke(width = 2f))
                        }
                        BankEmblemStyle.PILLAR -> {
                            drawRect(
                                color = accent.copy(alpha = 0.22f),
                                topLeft = Offset(0f, this.size.height * 0.82f),
                                size = androidx.compose.ui.geometry.Size(this.size.width, this.size.height * 0.18f)
                            )
                            drawRect(
                                color = Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(0f, 0f),
                                size = androidx.compose.ui.geometry.Size(this.size.width, this.size.height * 0.14f)
                            )
                        }
                        BankEmblemStyle.HEX -> {
                            val r = this.size.minDimension * 0.43f
                            val cx = this.size.width / 2f
                            val cy = this.size.height / 2f
                            val p = Path().apply {
                                for (i in 0 until 6) {
                                    val ang = Math.toRadians((60 * i - 30).toDouble())
                                    val x = cx + (r * Math.cos(ang)).toFloat()
                                    val y = cy + (r * Math.sin(ang)).toFloat()
                                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                                }
                                close()
                            }
                            drawPath(p, color = accent.copy(alpha = 0.30f), style = Stroke(width = 2f))
                        }
                        BankEmblemStyle.RIBBON -> {
                            val p = Path().apply {
                                moveTo(0f, this@Canvas.size.height * 0.65f)
                                lineTo(this@Canvas.size.width * 0.65f, 0f)
                                lineTo(this@Canvas.size.width, 0f)
                                lineTo(0f, this@Canvas.size.height)
                                close()
                            }
                            drawPath(p, color = Color.White.copy(alpha = 0.16f))
                        }
                        BankEmblemStyle.WALLET -> {
                            drawCircle(
                                color = accent.copy(alpha = 0.25f),
                                radius = this.size.minDimension * 0.38f,
                                center = Offset(this.size.width * 0.82f, this.size.height * 0.22f)
                            )
                        }
                    }
                }
                Text(
                    text = bank.monogram,
                    color = if (bank.primaryColorHex == 0xFFF59E0B) Color(0xFF1F2937) else PureWhite,
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Searchable dialog listing all Nepali commercial banks, development banks, digital wallets,
 * plus an option to upload a custom bank logo image from the gallery.
 */
@Composable
fun NepalBankPickerDialog(
    selectedBankKey: String,
    customLogoPath: String?,
    onSelectBank: (NepalBankInfo) -> Unit,
    onPickCustomLogo: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<BankGroup?>(null) }

    val filteredBanks = remember(query, selectedGroup) {
        val q = query.trim().lowercase()
        NepalBanks.all.filter { bank ->
            val groupMatch = selectedGroup == null || bank.group == selectedGroup
            val queryMatch = q.isEmpty() ||
                bank.name.lowercase().contains(q) ||
                bank.shortName.lowercase().contains(q) ||
                bank.monogram.lowercase().contains(q) ||
                bank.swiftCode.lowercase().contains(q)
            groupMatch && queryMatch
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = PureWhite,
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CrimsonPrimary)
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (s.isNepali) "नेपालको बैंक छान्नुहोस्" else "Select Nepal Bank & Logo",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (s.isNepali) "${NepalBanks.all.size} बैंक र डिजिटल वालेट" else "${NepalBanks.all.size} banks & digital wallets",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = s.close, tint = PureWhite)
                    }
                }

                // Search + Upload Custom Logo Row
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(if (s.isNepali) "बैंक खोज्नुहोस् (Nabil, NIC, eSewa...)" else "Search bank (Nabil, NIC, eSewa...)")
                        },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = CrimsonPrimary) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = s.close)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CrimsonPrimary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("bank_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { selectedGroup = null },
                            label = { Text(s.filterAll) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = PureWhite
                            )
                        )
                        BankGroup.entries.forEach { group ->
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = { selectedGroup = if (selectedGroup == group) null else group },
                                label = { Text(if (s.isNepali) group.labelNe else group.labelEn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    // Set Custom Logo Image Button
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonSoft.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.2f)),
                        onClick = onPickCustomLogo,
                        modifier = Modifier.fillMaxWidth().testTag("pick_custom_bank_logo_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (s.isNepali) "आफ्नै बैंक लोगो फोटो सेट गर्नुहोस्" else "Set Custom Bank Logo from Gallery",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (!customLogoPath.isNullOrBlank()) {
                                        if (s.isNepali) "कस्टम लोगो सेट छ — बदल्न ट्याप गर्नुहोस्" else "Custom logo attached — tap to change"
                                    } else {
                                        if (s.isNepali) "कुनै पनि बैंकको असली लोगो छान्नुहोस्" else "Pick any real bank logo image"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredBanks, key = { it.key }) { bank ->
                        val isSelected = bank.key == selectedBankKey
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectBank(bank) }
                                .testTag("bank_option_${bank.key}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) CrimsonSoft.copy(alpha = 0.65f) else PureWhite,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) CrimsonPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BankLogoArtwork(bank = bank, size = 42.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bank.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOfNotNull(
                                        if (s.isNepali) bank.group.labelNe else bank.group.labelEn,
                                        bank.swiftCode.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = CrimsonPrimary, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(s.close) }
                }
            }
        }
    }
}
