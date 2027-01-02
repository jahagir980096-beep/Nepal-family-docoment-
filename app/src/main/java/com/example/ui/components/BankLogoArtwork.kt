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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders a crisp, recognizable branded vector emblem for every Nepali bank, finance company,
 * microfinance institution, and digital wallet.
 * If the user uploaded a custom logo image, displays that image cleanly instead.
 */
@Composable
fun BankLogoArtwork(
    bank: NepalBankInfo,
    customLogoPath: String? = null,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val customFile = customLogoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    val cornerRadius = (size.value * 0.26f).dp

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (customFile != null) PureWhite else Color(bank.primaryColorHex))
            .border(
                width = 1.dp,
                color = if (customFile != null) CrimsonPrimary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.30f),
                shape = shape
            )
    ) {
        if (customFile != null) {
            AsyncImage(
                model = customFile,
                contentDescription = bank.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val primary = Color(bank.primaryColorHex)
            val secondary = Color(bank.secondaryColorHex)
            val accent = Color(bank.accentColorHex)
            val textColor = if (bank.darkText) Color(0xFF1F2937) else PureWhite
            val cardGradient = remember(bank.primaryColorHex, bank.secondaryColorHex) {
                Brush.linearGradient(listOf(primary, secondary))
            }

            val showMonogramCentered = bank.emblemStyle !in setOf(
                BankEmblemStyle.SBI_KEYHOLE,
                BankEmblemStyle.ESEWA_BADGE,
                BankEmblemStyle.KHALTI_POCKET
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(cardGradient),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val minDim = this.size.minDimension
                    val cx = w / 2f
                    val cy = h / 2f

                    when (bank.emblemStyle) {
                        BankEmblemStyle.SBI_KEYHOLE -> {
                            drawCircle(
                                color = Color(0xFF00B5EF),
                                radius = minDim * 0.34f,
                                center = Offset(cx, cy * 0.90f)
                            )
                            drawCircle(
                                color = primary,
                                radius = minDim * 0.115f,
                                center = Offset(cx, cy * 0.90f)
                            )
                            drawRect(
                                color = primary,
                                topLeft = Offset(cx - minDim * 0.045f, cy * 0.90f),
                                size = Size(minDim * 0.09f, minDim * 0.38f)
                            )
                        }

                        BankEmblemStyle.MOUNTAIN_PEAK -> {
                            val mountain = Path().apply {
                                moveTo(w * 0.06f, h * 0.50f)
                                lineTo(w * 0.34f, h * 0.24f)
                                lineTo(w * 0.44f, h * 0.35f)
                                lineTo(w * 0.58f, h * 0.14f)
                                lineTo(w * 0.94f, h * 0.50f)
                                close()
                            }
                            drawPath(mountain, color = Color.White.copy(alpha = 0.24f))
                            val snowCap = Path().apply {
                                moveTo(w * 0.49f, h * 0.26f)
                                lineTo(w * 0.58f, h * 0.14f)
                                lineTo(w * 0.69f, h * 0.26f)
                                lineTo(w * 0.61f, h * 0.23f)
                                lineTo(w * 0.55f, h * 0.27f)
                                close()
                            }
                            drawPath(snowCap, color = accent.copy(alpha = 0.85f))
                            drawLine(
                                color = accent.copy(alpha = 0.55f),
                                start = Offset(w * 0.12f, h * 0.84f),
                                end = Offset(w * 0.88f, h * 0.84f),
                                strokeWidth = minDim * 0.04f,
                                cap = StrokeCap.Round
                            )
                        }

                        BankEmblemStyle.TWIN_PEAKS -> {
                            val twin = Path().apply {
                                moveTo(w * 0.08f, h * 0.48f)
                                lineTo(w * 0.38f, h * 0.16f)
                                lineTo(w * 0.50f, h * 0.32f)
                                lineTo(w * 0.64f, h * 0.14f)
                                lineTo(w * 0.92f, h * 0.48f)
                                close()
                            }
                            drawPath(twin, color = Color.White.copy(alpha = 0.26f))
                            drawLine(
                                color = accent.copy(alpha = 0.88f),
                                start = Offset(w * 0.14f, h * 0.84f),
                                end = Offset(w * 0.86f, h * 0.84f),
                                strokeWidth = minDim * 0.06f,
                                cap = StrokeCap.Round
                            )
                        }

                        BankEmblemStyle.RISING_SUN -> {
                            val sunCenter = Offset(cx, h * 0.34f)
                            drawCircle(
                                color = accent.copy(alpha = 0.34f),
                                radius = minDim * 0.22f,
                                center = sunCenter
                            )
                            for (i in 0 until 7) {
                                val deg = -165.0 + i * 25.0
                                val rad = Math.toRadians(deg)
                                val r1 = minDim * 0.25f
                                val r2 = minDim * 0.37f
                                drawLine(
                                    color = accent.copy(alpha = 0.70f),
                                    start = Offset(
                                        sunCenter.x + (r1 * cos(rad)).toFloat(),
                                        sunCenter.y + (r1 * sin(rad)).toFloat()
                                    ),
                                    end = Offset(
                                        sunCenter.x + (r2 * cos(rad)).toFloat(),
                                        sunCenter.y + (r2 * sin(rad)).toFloat()
                                    ),
                                    strokeWidth = minDim * 0.036f,
                                    cap = StrokeCap.Round
                                )
                            }
                            drawLine(
                                color = Color.White.copy(alpha = 0.45f),
                                start = Offset(w * 0.12f, h * 0.84f),
                                end = Offset(w * 0.88f, h * 0.84f),
                                strokeWidth = minDim * 0.04f,
                                cap = StrokeCap.Round
                            )
                        }

                        BankEmblemStyle.SC_TWIST -> {
                            drawArc(
                                color = Color(0xFF38D200).copy(alpha = 0.80f),
                                startAngle = -140f,
                                sweepAngle = 170f,
                                useCenter = false,
                                topLeft = Offset(w * 0.14f, h * 0.10f),
                                size = Size(w * 0.72f, h * 0.50f),
                                style = Stroke(width = minDim * 0.08f, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color(0xFF7DD3FC).copy(alpha = 0.85f),
                                startAngle = 40f,
                                sweepAngle = 170f,
                                useCenter = false,
                                topLeft = Offset(w * 0.14f, h * 0.40f),
                                size = Size(w * 0.72f, h * 0.50f),
                                style = Stroke(width = minDim * 0.08f, cap = StrokeCap.Round)
                            )
                        }

                        BankEmblemStyle.GLOBE_ARC -> {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.16f),
                                radius = minDim * 0.38f,
                                center = Offset(cx, cy),
                                style = Stroke(width = minDim * 0.045f)
                            )
                            drawArc(
                                color = accent.copy(alpha = 0.82f),
                                startAngle = -35f,
                                sweepAngle = 115f,
                                useCenter = false,
                                topLeft = Offset(w * 0.10f, h * 0.10f),
                                size = Size(w * 0.80f, h * 0.80f),
                                style = Stroke(width = minDim * 0.075f, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.38f),
                                startAngle = 145f,
                                sweepAngle = 100f,
                                useCenter = false,
                                topLeft = Offset(w * 0.10f, h * 0.10f),
                                size = Size(w * 0.80f, h * 0.80f),
                                style = Stroke(width = minDim * 0.055f, cap = StrokeCap.Round)
                            )
                        }

                        BankEmblemStyle.NABIL_CREST -> {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.16f),
                                radius = minDim * 0.42f,
                                center = Offset(cx, cy)
                            )
                            val swoosh = Path().apply {
                                moveTo(w * 0.12f, h * 0.22f)
                                lineTo(w * 0.88f, h * 0.22f)
                                lineTo(w * 0.80f, h * 0.32f)
                                lineTo(w * 0.12f, h * 0.32f)
                                close()
                            }
                            drawPath(swoosh, color = accent.copy(alpha = 0.55f))
                            drawLine(
                                color = Color.White.copy(alpha = 0.80f),
                                start = Offset(w * 0.18f, h * 0.80f),
                                end = Offset(w * 0.82f, h * 0.80f),
                                strokeWidth = minDim * 0.055f,
                                cap = StrokeCap.Round
                            )
                        }

                        BankEmblemStyle.CROWN_FLAME -> {
                            val crown = Path().apply {
                                moveTo(w * 0.24f, h * 0.34f)
                                lineTo(w * 0.34f, h * 0.18f)
                                lineTo(w * 0.50f, h * 0.28f)
                                lineTo(w * 0.66f, h * 0.18f)
                                lineTo(w * 0.76f, h * 0.34f)
                                close()
                            }
                            drawPath(crown, color = accent.copy(alpha = 0.85f))
                            drawRect(
                                color = accent.copy(alpha = 0.55f),
                                topLeft = Offset(w * 0.18f, h * 0.82f),
                                size = Size(w * 0.64f, h * 0.06f)
                            )
                        }

                        BankEmblemStyle.LEAF_GRAIN -> {
                            val leftLeaf = Path().apply {
                                moveTo(cx, h * 0.34f)
                                cubicTo(w * 0.22f, h * 0.32f, w * 0.20f, h * 0.14f, cx, h * 0.14f)
                                close()
                            }
                            val rightLeaf = Path().apply {
                                moveTo(cx, h * 0.34f)
                                cubicTo(w * 0.78f, h * 0.32f, w * 0.80f, h * 0.14f, cx, h * 0.14f)
                                close()
                            }
                            drawPath(leftLeaf, color = accent.copy(alpha = 0.65f))
                            drawPath(rightLeaf, color = Color.White.copy(alpha = 0.45f))
                            drawLine(
                                color = accent.copy(alpha = 0.75f),
                                start = Offset(w * 0.20f, h * 0.84f),
                                end = Offset(w * 0.80f, h * 0.84f),
                                strokeWidth = minDim * 0.045f,
                                cap = StrokeCap.Round
                            )
                        }

                        BankEmblemStyle.HERITAGE_PILLAR -> {
                            val roof = Path().apply {
                                moveTo(w * 0.16f, h * 0.28f)
                                lineTo(cx, h * 0.12f)
                                lineTo(w * 0.84f, h * 0.28f)
                                close()
                            }
                            drawPath(roof, color = accent.copy(alpha = 0.75f))
                            drawRect(
                                color = accent.copy(alpha = 0.60f),
                                topLeft = Offset(w * 0.14f, h * 0.80f),
                                size = Size(w * 0.72f, h * 0.07f)
                            )
                        }

                        BankEmblemStyle.SIDDHARTHA_GEM -> {
                            val gem = Path().apply {
                                moveTo(cx, h * 0.08f)
                                lineTo(w * 0.90f, cy)
                                lineTo(cx, h * 0.92f)
                                lineTo(w * 0.10f, cy)
                                close()
                            }
                            drawPath(gem, color = accent.copy(alpha = 0.25f))
                            drawPath(gem, color = accent.copy(alpha = 0.80f), style = Stroke(width = minDim * 0.05f))
                        }

                        BankEmblemStyle.CREST_SHIELD -> {
                            val shield = Path().apply {
                                moveTo(cx, h * 0.10f)
                                lineTo(w * 0.88f, h * 0.24f)
                                lineTo(w * 0.80f, h * 0.72f)
                                lineTo(cx, h * 0.92f)
                                lineTo(w * 0.20f, h * 0.72f)
                                lineTo(w * 0.12f, h * 0.24f)
                                close()
                            }
                            drawPath(shield, color = Color.White.copy(alpha = 0.12f))
                            drawPath(shield, color = accent.copy(alpha = 0.55f), style = Stroke(width = minDim * 0.042f))
                        }

                        BankEmblemStyle.ESEWA_BADGE -> {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.24f),
                                radius = minDim * 0.40f,
                                center = Offset(cx, cy),
                                style = Stroke(width = minDim * 0.075f)
                            )
                            drawArc(
                                color = Color.White.copy(alpha = 0.88f),
                                startAngle = -60f,
                                sweepAngle = 220f,
                                useCenter = false,
                                topLeft = Offset(w * 0.11f, h * 0.11f),
                                size = Size(w * 0.78f, h * 0.78f),
                                style = Stroke(width = minDim * 0.075f, cap = StrokeCap.Round)
                            )
                        }

                        BankEmblemStyle.KHALTI_POCKET -> {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(w * 0.14f, h * 0.18f),
                                size = Size(w * 0.72f, h * 0.64f),
                                cornerRadius = CornerRadius(minDim * 0.16f, minDim * 0.16f)
                            )
                            drawCircle(
                                color = accent.copy(alpha = 0.92f),
                                radius = minDim * 0.08f,
                                center = Offset(w * 0.74f, h * 0.30f)
                            )
                        }

                        BankEmblemStyle.QR_PAY -> {
                            val sLen = minDim * 0.18f
                            val pad = minDim * 0.12f
                            val strokeW = minDim * 0.055f
                            val qrColor = Color.White.copy(alpha = 0.72f)
                            drawLine(qrColor, Offset(pad, pad), Offset(pad + sLen, pad), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(pad, pad), Offset(pad, pad + sLen), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(w - pad, pad), Offset(w - pad - sLen, pad), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(w - pad, pad), Offset(w - pad, pad + sLen), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(pad, h - pad), Offset(pad + sLen, h - pad), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(pad, h - pad), Offset(pad, h - pad - sLen), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(w - pad, h - pad), Offset(w - pad - sLen, h - pad), strokeW, StrokeCap.Round)
                            drawLine(qrColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - sLen), strokeW, StrokeCap.Round)
                        }

                        BankEmblemStyle.LINK_IPS -> {
                            drawLine(
                                color = accent.copy(alpha = 0.85f),
                                start = Offset(w * 0.16f, h * 0.22f),
                                end = Offset(w * 0.84f, h * 0.22f),
                                strokeWidth = minDim * 0.06f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.75f),
                                start = Offset(w * 0.16f, h * 0.78f),
                                end = Offset(w * 0.84f, h * 0.78f),
                                strokeWidth = minDim * 0.06f,
                                cap = StrokeCap.Round
                            )
                        }

                        BankEmblemStyle.WALLET_BADGE -> {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(w * 0.12f, h * 0.18f),
                                size = Size(w * 0.76f, h * 0.64f),
                                cornerRadius = CornerRadius(minDim * 0.14f, minDim * 0.14f),
                                style = Stroke(width = minDim * 0.045f)
                            )
                            drawCircle(
                                color = accent.copy(alpha = 0.35f),
                                radius = minDim * 0.24f,
                                center = Offset(w * 0.84f, h * 0.20f)
                            )
                        }

                        BankEmblemStyle.FINANCE_HEX -> {
                            val r = minDim * 0.42f
                            val hex = Path().apply {
                                for (i in 0 until 6) {
                                    val ang = Math.toRadians((60 * i - 30).toDouble())
                                    val x = cx + (r * cos(ang)).toFloat()
                                    val y = cy + (r * sin(ang)).toFloat()
                                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                                }
                                close()
                            }
                            drawPath(hex, color = Color.White.copy(alpha = 0.12f))
                            drawPath(hex, color = accent.copy(alpha = 0.55f), style = Stroke(width = minDim * 0.04f))
                        }

                        BankEmblemStyle.MICRO_RING -> {
                            drawCircle(
                                color = accent.copy(alpha = 0.50f),
                                radius = minDim * 0.41f,
                                center = Offset(cx, cy),
                                style = Stroke(width = minDim * 0.042f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.22f),
                                radius = minDim * 0.33f,
                                center = Offset(cx, cy),
                                style = Stroke(width = minDim * 0.025f)
                            )
                        }
                    }
                }

                when (bank.emblemStyle) {
                    BankEmblemStyle.SBI_KEYHOLE -> {
                        Text(
                            text = "SBI",
                            color = PureWhite,
                            fontSize = (size.value * 0.19f).sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (size.value * 0.05f).dp)
                        )
                    }
                    BankEmblemStyle.ESEWA_BADGE -> {
                        Text(
                            text = "e",
                            color = PureWhite,
                            fontSize = (size.value * 0.54f).sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                    BankEmblemStyle.KHALTI_POCKET -> {
                        Text(
                            text = "K",
                            color = PureWhite,
                            fontSize = (size.value * 0.46f).sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                    else -> {
                        if (showMonogramCentered) {
                            val fontSize = when {
                                bank.monogram.length >= 6 -> (size.value * 0.18f).sp
                                bank.monogram.length == 5 -> (size.value * 0.21f).sp
                                bank.monogram.length == 4 -> (size.value * 0.24f).sp
                                bank.monogram.length == 3 -> (size.value * 0.28f).sp
                                else -> (size.value * 0.34f).sp
                            }
                            val topOffset = when (bank.emblemStyle) {
                                BankEmblemStyle.MOUNTAIN_PEAK,
                                BankEmblemStyle.TWIN_PEAKS,
                                BankEmblemStyle.RISING_SUN,
                                BankEmblemStyle.CROWN_FLAME,
                                BankEmblemStyle.LEAF_GRAIN,
                                BankEmblemStyle.HERITAGE_PILLAR -> (size.value * 0.12f).dp
                                else -> 0.dp
                            }
                            Text(
                                text = bank.monogram,
                                color = textColor,
                                fontSize = fontSize,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = topOffset)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Searchable dialog listing ALL Nepal Commercial Banks (20), Development Banks (17),
 * Finance Companies (17), Microfinance (12), Digital Wallets (12), NRB & Cooperatives,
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
                bank.swiftCode.lowercase().contains(q) ||
                bank.aliases.any { it.lowercase().contains(q) }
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
                .heightIn(max = 660.dp),
            shape = RoundedCornerShape(24.dp),
            color = PureWhite,
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                            text = if (s.isNepali) "${NepalBanks.all.size} बैंक, फाइनान्स, लघुवित्त र वालेट"
                            else "${NepalBanks.all.size} Nepal banks, finance, microfinance & wallets",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.88f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = s.close, tint = PureWhite)
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                if (s.isNepali) "बैंक खोज्नुहोस् (Nabil, Mega, Excel, eSewa...)"
                                else "Search bank (Nabil, Mega, Excel, eSewa...)"
                            )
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
                            label = { Text("${s.filterAll} (${NepalBanks.all.size})") },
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
                                BankLogoArtwork(bank = bank, size = 44.dp)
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
