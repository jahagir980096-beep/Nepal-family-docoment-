package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.HowToVote
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DocumentCategoryEntity
import com.example.data.local.DocumentEntity
import com.example.security.IntruderAlertManager
import com.example.security.IntruderAlertRecord
import com.example.ui.DashboardSummary
import com.example.ui.DocFilterMode
import com.example.ui.DocumentStatus
import com.example.ui.components.BirthdayPill
import com.example.ui.components.DocumentCategoryArtwork
import com.example.ui.components.GlassCard
import com.example.ui.components.IntruderAlertsDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.liquidGlassSheen
import com.example.ui.components.liquidPressScale
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonMist
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PearlBackground
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusBirthday
import com.example.ui.theme.StatusBirthdayBg
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiredBg
import com.example.ui.theme.StatusExpiring
import com.example.ui.theme.StatusExpiringBg
import com.example.ui.theme.StatusValid
import com.example.ui.theme.StatusValidBg
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar

private val HeroHeaderBrush = Brush.verticalGradient(
    colors = listOf(CrimsonDeep, CrimsonPrimary, CrimsonBright)
)

/**
 * Nagarik App-inspired Dashboard redesigned in Nepal Crimson + White Liquid Glass branding.
 * Features a bold crimson curved header, floating white vault summary card, rounded-top
 * pearl sheet with a 3-column document category icon grid (with live counts), quick actions,
 * birthday spotlights, and expiry alerts.
 */
@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    categories: List<DocumentCategoryEntity>,
    documents: List<DocumentEntity>,
    ownerName: String,
    isNepali: Boolean,
    isGuestDemoMode: Boolean = false,
    onLanguageChange: (String) -> Unit,
    onLockNow: () -> Unit,
    onNavigateFamily: () -> Unit,
    onNavigateDocuments: (DocFilterMode) -> Unit,
    onSelectCategory: (Long) -> Unit,
    onAddCategory: (nameEn: String, nameNe: String) -> Unit,
    onNavigateScanner: () -> Unit,
    onNavigateAddDoc: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    intruderAlerts: List<IntruderAlertRecord> = emptyList(),
    onDeleteIntruderAlert: (String) -> Unit = {},
    onClearAllIntruderAlerts: () -> Unit = {},
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val layoutDir = LocalLayoutDirection.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = runCatching { window?.let { WindowCompat.getInsetsController(it, view) } }.getOrNull()
        val prev = controller?.isAppearanceLightStatusBars ?: true
        runCatching { controller?.isAppearanceLightStatusBars = false }
        onDispose {
            runCatching { controller?.isAppearanceLightStatusBars = prev }
        }
    }

    val todayBs = remember { NepaliCalendar.adIsoToBs(NepaliCalendar.todayAdIso()) }
    val todayDateStr = remember(todayBs, isNepali) {
        todayBs?.format(isNepali) ?: NepaliCalendar.formatAdDisplay(NepaliCalendar.todayAdIso(), isNepali)
    }
    val docCountsByCategory = remember(documents) {
        documents.groupingBy { it.categoryId }.eachCount()
    }

    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showIntruderDialog by remember { mutableStateOf(false) }

    // Build grid items: unique categories + final "+ New" tile
    val gridRows = remember(categories) {
        val uniqueCats = categories.distinctBy { if (it.isCustom) "custom_${it.id}" else it.key }
        val items = uniqueCats.map { CategoryGridEntry.Category(it) } + CategoryGridEntry.AddNew
        items.chunked(3)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDir),
            end = contentPadding.calculateEndPadding(layoutDir),
            bottom = 24.dp + contentPadding.calculateBottomPadding()
        )
    ) {
        // Bold Crimson Header + Overlapping White Summary Card + Rounded-Top Sheet transition
        item(key = "hero_header", contentType = "hero_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeroHeaderBrush)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(
                                start = 16.dp,
                                end = 12.dp,
                                top = 12.dp + contentPadding.calculateTopPadding(),
                                bottom = 14.dp
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(13.dp),
                                    color = PureWhite,
                                    shadowElevation = 4.dp,
                                    border = BorderStroke(1.5.dp, PureWhite),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.app_logo),
                                        contentDescription = s.appTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.appTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitleText = if (ownerName.isNotBlank()) {
                                        String.format(s.helloGreeting, ownerName)
                                    } else {
                                        s.appSubtitle
                                    }
                                    Text(
                                        text = subtitleText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PureWhite.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onNavigateScanner,
                                    modifier = Modifier.testTag("header_scan_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.QrCodeScanner,
                                        contentDescription = s.scanDocument,
                                        tint = PureWhite,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onLockNow,
                                    modifier = Modifier.testTag("lock_vault_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.Lock,
                                        contentDescription = s.lockNow,
                                        tint = PureWhite,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Subtle date & compact language switcher row inside crimson header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = PureWhite.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.34f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${s.offlineBadge} • $todayDateStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            CompactWhiteLanguagePill(
                                isNepali = isNepali,
                                onToggle = onLanguageChange
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        com.example.ui.components.OfflinePrivacyDisclaimerBanner(
                            onDarkHeader = true
                        )
                    }

                    // Overlapping Liquid Glass Hero Card spanning Crimson -> Rounded Pearl Sheet
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Bottom rounded-top pearl glass sheet sits behind lower half of card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .matchParentSize()
                                .padding(top = 74.dp)
                                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                .background(PearlBackground.copy(alpha = 0.86f))
                        )

                        // Floating Frosted Liquid Glass Summary Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 840.dp)
                                .align(Alignment.Center)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Transparent,
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.88f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .liquidGlassSheen(tint = PureWhite, cornerRadiusDp = 24.dp)
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isNepali) "सबै पारिवारिक कागजात" else "All Family Documents",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = CrimsonPrimary
                                        )
                                        Text(
                                            text = if (isNepali) "एउटै सुरक्षित अफलाइन भल्टमा" else "In one secure offline vault",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CrimsonSoft,
                                        onClick = onNavigateAddDoc,
                                        modifier = Modifier.testTag("hero_add_doc_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = if (isNepali) "थप्नुहोस्" else "Add",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = CrimsonPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = CrimsonSoft, thickness = 1.dp)

                                // Compact clickable metrics row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    HeroStatItem(
                                        value = summary.totalMembers,
                                        label = s.navFamily,
                                        accent = CrimsonPrimary,
                                        isNepali = isNepali,
                                        modifier = Modifier.weight(1f),
                                        onClick = onNavigateFamily
                                    )
                                    HeroStatItem(
                                        value = summary.totalDocuments,
                                        label = s.navDocuments,
                                        accent = CrimsonPrimary,
                                        isNepali = isNepali,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigateDocuments(DocFilterMode.ALL) }
                                    )
                                    HeroStatItem(
                                        value = summary.validCount,
                                        label = s.filterValid,
                                        accent = StatusValid,
                                        isNepali = isNepali,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigateDocuments(DocFilterMode.VALID) }
                                    )
                                    HeroStatItem(
                                        value = summary.expiringCount + summary.expiredCount,
                                        label = if (isNepali) "सूचना" else "Alerts",
                                        accent = if (summary.expiredCount > 0) StatusExpired else StatusExpiring,
                                        isNepali = isNepali,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            onNavigateDocuments(
                                                if (summary.expiredCount > 0) DocFilterMode.EXPIRED
                                                else DocFilterMode.EXPIRING_SOON
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Demo Mode Banner (only shown in Guest preview)
        if (isGuestDemoMode) {
            item(key = "guest_demo_banner", contentType = "banner") {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusExpiringBg.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, StatusExpiring.copy(alpha = 0.42f)),
                    onClick = onLockNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("guest_demo_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNepali) "डेमो मोड (नमुना कागजात)" else "Demo Mode (Sample Data)",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusExpiring,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isNepali) "नागरिकता/पासपोर्टमा २–२ जनाको उदाहरण राखिएको छ। खाता बनाउन ट्याप गर्नुहोस्।"
                                else "Tap any category to see sample cards & QR. Tap here to create account.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(10.dp), color = CrimsonPrimary) {
                            Text(
                                text = if (isNepali) "खाता" else "Sign Up",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (intruderAlerts.isNotEmpty()) {
            val latest = intruderAlerts.first()
            item(key = "intruder_alert_${latest.id}", contentType = "banner") {
                val photoFile = remember(latest.photoPath) {
                    latest.photoPath?.let { java.io.File(it) }?.takeIf { it.exists() }
                }
                val remaining = remember(latest.expiresAtMillis, isNepali) {
                    IntruderAlertManager.formatRemainingTime(
                        expiresAtMillis = latest.expiresAtMillis,
                        nowMillis = System.currentTimeMillis(),
                        isNepali = isNepali
                    )
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusExpiredBg,
                    border = BorderStroke(1.2.dp, StatusExpired.copy(alpha = 0.45f)),
                    onClick = { showIntruderDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("dashboard_intruder_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (photoFile != null) {
                            AsyncImage(
                                model = photoFile,
                                contentDescription = if (isNepali) "घुसपैठ फोटो" else "Intruder selfie",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusExpired.copy(alpha = 0.14f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = StatusExpired,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isNepali) "गलत पिन प्रयास अलर्ट (${intruderAlerts.size})"
                                else "Wrong PIN Intruder Alert (${intruderAlerts.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusExpired,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isNepali) "टाइप गरिएको गलत पिन: ${latest.attemptedPin} • $remaining"
                                else "Wrong PIN typed: ${latest.attemptedPin} • $remaining",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2
                            )
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = StatusExpired) {
                            Text(
                                text = if (isNepali) "हेर्नुहोस्" else "View",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Row inside Pearl Sheet
        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactQuickChip(
                    icon = Icons.Outlined.DocumentScanner,
                    label = if (isNepali) "स्क्यान" else "Scan",
                    accent = CrimsonPrimary,
                    bg = CrimsonSoft,
                    modifier = Modifier.weight(1f).testTag("quick_scan_button"),
                    onClick = onNavigateScanner
                )
                CompactQuickChip(
                    icon = Icons.Outlined.Add,
                    label = if (isNepali) "नयाँ" else "Add Doc",
                    accent = StatusValid,
                    bg = StatusValidBg,
                    modifier = Modifier.weight(1f).testTag("quick_add_doc_button"),
                    onClick = onNavigateAddDoc
                )
                CompactQuickChip(
                    icon = Icons.Outlined.Group,
                    label = s.navFamily,
                    accent = Color(0xFF1565C0),
                    bg = Color(0xFFE8F1FC),
                    modifier = Modifier.weight(1f).testTag("quick_family_button"),
                    onClick = onNavigateFamily
                )
            }
        }

        // Document Categories 3-Column Grid Header
        item {
            Spacer(Modifier.height(18.dp))
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    title = if (isNepali) "कागजात प्रकारहरू" else "Document Categories",
                    trailingText = if (isNepali) "सबै हेर्नुहोस्" else "View All",
                    onTrailingClick = { onNavigateDocuments(DocFilterMode.ALL) }
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        // 3-Column Nagarik-style Square Icon Tile Grid
        items(
            items = gridRows,
            key = { row ->
                row.joinToString("_") { entry ->
                    when (entry) {
                        is CategoryGridEntry.Category -> "cat_${entry.category.id}"
                        CategoryGridEntry.AddNew -> "cat_add_new"
                    }
                }
            },
            contentType = { "category_row" }
        ) { rowEntries ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowEntries.forEachIndexed { idx, entry ->
                    when (entry) {
                        is CategoryGridEntry.Category -> {
                            val cat = entry.category
                            val count = docCountsByCategory[cat.id] ?: 0
                            CategoryTile(
                                label = shortCategoryLabel(cat, isNepali),
                                categoryKey = cat.key,
                                tint = tintForCategory(cat.key, idx),
                                bgTint = bgForCategory(cat.key, idx),
                                count = count,
                                isNepali = isNepali,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("category_tile_${cat.key}"),
                                onClick = { onSelectCategory(cat.id) }
                            )
                        }
                        CategoryGridEntry.AddNew -> {
                            CategoryTile(
                                label = if (isNepali) "नयाँ थप्नुहोस्" else "Add Custom",
                                categoryKey = "add_new",
                                tint = CrimsonPrimary,
                                bgTint = CrimsonSoft.copy(alpha = 0.65f),
                                count = 0,
                                isNepali = isNepali,
                                isDashed = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("category_tile_add_new"),
                                onClick = { showNewCategoryDialog = true }
                            )
                        }
                    }
                }
                // Fill remaining columns to keep tile width uniform
                repeat(3 - rowEntries.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Today's & Upcoming Birthdays Spotlight
        if (summary.todayBirthdays.isNotEmpty() || summary.upcomingBirthdays.isNotEmpty()) {
            item {
                Spacer(Modifier.height(18.dp))
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(
                        title = if (summary.todayBirthdays.isNotEmpty()) s.todayBirthdays else s.upcomingBirthdays,
                        trailingText = s.navFamily,
                        onTrailingClick = onNavigateFamily
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            items(
                items = (summary.todayBirthdays + summary.upcomingBirthdays).distinctBy { it.member.id }.take(4),
                key = { "bd_${it.member.id}" },
                contentType = { "birthday_card" }
            ) { bd ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                    GlassCard(
                        onClick = onNavigateFamily,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(StatusBirthdayBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Cake, contentDescription = null, tint = StatusBirthday)
                                }
                                Column {
                                    Text(
                                        text = bd.member.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val ageStr = bd.currentAge?.let { "$it ${s.yearsOld}" }.orEmpty()
                                    Text(
                                        text = "${NepaliCalendar.formatDualDate(bd.nextBirthdayAdIso, null, isNepali)}${if (ageStr.isNotEmpty()) " • $ageStr" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            BirthdayPill(
                                label = if (bd.daysUntil == 0L) s.birthdayToday
                                else String.format(s.birthdayInDays, bd.daysUntil)
                            )
                        }
                    }
                }
            }
        }

        // Expiry Alerts Section
        item {
            Spacer(Modifier.height(18.dp))
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    title = s.recentAlerts,
                    trailingText = s.navDocuments,
                    onTrailingClick = { onNavigateDocuments(DocFilterMode.EXPIRING_SOON) }
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (summary.alertDocs.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    GlassCard(contentPadding = PaddingValues(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StatusValidBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = StatusValid, modifier = Modifier.size(22.dp))
                            }
                            Text(
                                text = s.noAlertsYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = summary.alertDocs.distinctBy { it.document.id }.take(6),
                key = { "alert_${it.document.id}" },
                contentType = { "alert_card" }
            ) { item ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                    GlassCard(
                        onClick = { onOpenDocument(item.document.id) },
                        borderColor = if (item.status == DocumentStatus.EXPIRED) StatusExpired.copy(alpha = 0.45f)
                        else StatusExpiring.copy(alpha = 0.4f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (item.status == DocumentStatus.EXPIRED) StatusExpiredBg else StatusExpiringBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (item.status == DocumentStatus.EXPIRED) Icons.Outlined.ErrorOutline else Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = if (item.status == DocumentStatus.EXPIRED) StatusExpired else StatusExpiring,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = item.document.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            item.memberName,
                                            item.document.documentNumber.takeIf { it.isNotBlank() }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            val days = item.daysToExpiry ?: 0L
                            val badgeLabel = when {
                                days < 0 -> String.format(s.expiredDaysAgo, -days)
                                days == 0L -> s.expiresToday
                                else -> String.format(s.expiresInDays, days)
                            }
                            StatusPill(label = badgeLabel, status = item.status)
                        }
                    }
                }
            }
        }
    }

    if (showNewCategoryDialog) {
        var nameEn by remember { mutableStateOf("") }
        var nameNe by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            containerColor = PureWhite,
            title = { Text(s.customCategory, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it },
                        label = { Text(s.categoryNameEn) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nameNe,
                        onValueChange = { nameNe = it },
                        label = { Text(s.categoryNameNe) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameEn.isNotBlank()) {
                            onAddCategory(nameEn.trim(), nameNe.trim().ifBlank { nameEn.trim() })
                            showNewCategoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) { Text(s.cancel) }
            }
        )
    }

    if (showIntruderDialog) {
        IntruderAlertsDialog(
            alerts = intruderAlerts,
            isNepali = isNepali,
            onDeleteAlert = onDeleteIntruderAlert,
            onClearAll = onClearAllIntruderAlerts,
            onDismiss = { showIntruderDialog = false }
        )
    }
}

private sealed interface CategoryGridEntry {
    data class Category(val category: DocumentCategoryEntity) : CategoryGridEntry
    data object AddNew : CategoryGridEntry
}

@Composable
private fun CompactWhiteLanguagePill(
    isNepali: Boolean,
    onToggle: (String) -> Unit
) {
    val enBg by animateColorAsState(
        targetValue = if (!isNepali) PureWhite else Color.Transparent,
        animationSpec = spring(stiffness = 650f),
        label = "dashEnBg"
    )
    val enFg by animateColorAsState(
        targetValue = if (!isNepali) CrimsonPrimary else PureWhite,
        animationSpec = spring(stiffness = 650f),
        label = "dashEnFg"
    )
    val neBg by animateColorAsState(
        targetValue = if (isNepali) PureWhite else Color.Transparent,
        animationSpec = spring(stiffness = 650f),
        label = "dashNeBg"
    )
    val neFg by animateColorAsState(
        targetValue = if (isNepali) CrimsonPrimary else PureWhite,
        animationSpec = spring(stiffness = 650f),
        label = "dashNeFg"
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = PureWhite.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(enBg)
                    .clickable { onToggle("en") }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "EN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = enFg
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(neBg)
                    .clickable { onToggle("ne") }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ने",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = neFg
                )
            }
        }
    }
}

@Composable
private fun HeroStatItem(
    value: Int,
    label: String,
    accent: Color,
    isNepali: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .liquidPressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isNepali) NepaliCalendar.toNepaliDigits(value.toString()) else value.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactQuickChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val chipBorder = remember(accent) {
        Brush.linearGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.94f),
                accent.copy(alpha = 0.24f),
                PureWhite.copy(alpha = 0.72f)
            )
        )
    }
    Surface(
        modifier = modifier.liquidPressScale(interactionSource, pressedScale = 0.95f),
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        shadowElevation = 2.dp,
        border = BorderStroke(1.1.dp, chipBorder),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .liquidGlassSheen(tint = PureWhite, cornerRadiusDp = 18.dp)
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryTile(
    label: String,
    categoryKey: String,
    tint: Color,
    bgTint: Color,
    count: Int,
    isNepali: Boolean,
    modifier: Modifier = Modifier,
    isDashed: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val tileBorder = remember(tint, isDashed) {
        Brush.linearGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.95f),
                if (isDashed) CrimsonPrimary.copy(alpha = 0.42f) else tint.copy(alpha = 0.24f),
                PureWhite.copy(alpha = 0.65f)
            )
        )
    }
    Column(
        modifier = modifier
            .liquidPressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .liquidGlassSheen(tint = bgTint, cornerRadiusDp = 18.dp)
                    .border(
                        width = 1.1.dp,
                        brush = tileBorder,
                        shape = RoundedCornerShape(18.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                DocumentCategoryArtwork(
                    categoryKey = categoryKey,
                    modifier = Modifier.size(56.dp)
                )
            }

            if (count > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .clip(CircleShape)
                        .background(CrimsonPrimary)
                        .border(1.5.dp, PureWhite, CircleShape)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isNepali) NepaliCalendar.toNepaliDigits(count.toString()) else count.toString(),
                        color = PureWhite,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun iconForCategory(iconKey: String): ImageVector = when (iconKey) {
    "badge" -> Icons.Outlined.Badge
    "fingerprint" -> Icons.Outlined.Fingerprint
    "flight" -> Icons.Outlined.Flight
    "child_care" -> Icons.Outlined.ChildCare
    "favorite" -> Icons.Outlined.FavoriteBorder
    "directions_car" -> Icons.Outlined.DirectionsCar
    "credit_card" -> Icons.Outlined.CreditCard
    "how_to_vote" -> Icons.Outlined.HowToVote
    "public" -> Icons.Outlined.Public
    "work" -> Icons.Outlined.WorkOutline
    "home_work" -> Icons.Outlined.HomeWork
    "school" -> Icons.Outlined.School
    "grading" -> Icons.Outlined.Grading
    "medical_services" -> Icons.Outlined.MedicalServices
    "verified_user" -> Icons.Outlined.VerifiedUser
    "landscape" -> Icons.Outlined.Landscape
    "account_balance" -> Icons.Outlined.AccountBalance
    "folder_special" -> Icons.Outlined.FolderSpecial
    else -> Icons.Outlined.Folder
}

private fun tintForCategory(key: String, idx: Int): Color = when (key) {
    "citizenship", "passport", "national_id" -> CrimsonPrimary
    "pan_card", "bank" -> Color(0xFF0F766E)
    "driving_license", "work_permit" -> Color(0xFF1565C0)
    "lalpurja", "residence_permit" -> Color(0xFF2E7D32)
    "educational", "marksheet" -> Color(0xFF4527A0)
    "medical", "insurance" -> Color(0xFFC2185B)
    "birth_cert", "marriage_cert" -> Color(0xFFE65100)
    "voter_id", "visa" -> Color(0xFF37474F)
    else -> when (idx % 3) {
        0 -> CrimsonPrimary
        1 -> Color(0xFF1565C0)
        else -> Color(0xFF0F766E)
    }
}

private fun bgForCategory(key: String, idx: Int): Color = when (key) {
    "citizenship", "passport", "national_id" -> CrimsonSoft
    "pan_card", "bank" -> Color(0xFFE0F2F1)
    "driving_license", "work_permit" -> Color(0xFFE3F2FD)
    "lalpurja", "residence_permit" -> Color(0xFFE8F5E9)
    "educational", "marksheet" -> Color(0xFFEDE7F6)
    "medical", "insurance" -> CrimsonMist
    "birth_cert", "marriage_cert" -> Color(0xFFFFF3E0)
    "voter_id", "visa" -> Color(0xFFECEFF1)
    else -> when (idx % 3) {
        0 -> CrimsonSoft
        1 -> Color(0xFFE3F2FD)
        else -> Color(0xFFE0F2F1)
    }
}

private fun shortCategoryLabel(cat: DocumentCategoryEntity, isNepali: Boolean): String {
    if (isNepali) {
        return when (cat.key) {
            "citizenship" -> "नागरिकता"
            "national_id" -> "राष्ट्रिय परिचयपत्र"
            "passport" -> "राहदानी"
            "birth_cert" -> "जन्म दर्ता"
            "marriage_cert" -> "विवाह दर्ता"
            "driving_license" -> "लाइसेन्स"
            "pan_card" -> "पान कार्ड"
            "voter_id" -> "मतदाता कार्ड"
            "visa" -> "भिसा"
            "work_permit" -> "श्रम स्वीकृति"
            "residence_permit" -> "बसोबास अनुमति"
            "educational" -> "शैक्षिक प्रमाणपत्र"
            "marksheet" -> "लब्धाङ्कपत्र"
            "medical" -> "स्वास्थ्य कागजात"
            "insurance" -> "बीमा कागजात"
            "lalpurja" -> "लालपुर्जा"
            "bank" -> "बैंक कागजात"
            "other" -> "अन्य कागजात"
            else -> cat.nameNe
        }
    }
    return when (cat.key) {
        "citizenship" -> "Citizenship"
        "national_id" -> "National ID"
        "passport" -> "Passport"
        "birth_cert" -> "Birth Cert"
        "marriage_cert" -> "Marriage Cert"
        "driving_license" -> "Driving License"
        "pan_card" -> "PAN Card"
        "voter_id" -> "Voter ID"
        "visa" -> "Visa"
        "work_permit" -> "Work Permit"
        "residence_permit" -> "Residence"
        "educational" -> "Education"
        "marksheet" -> "Mark Sheets"
        "medical" -> "Medical"
        "insurance" -> "Insurance"
        "lalpurja" -> "Lalpurja"
        "bank" -> "Bank"
        "other" -> "Other"
        else -> cat.nameEn
    }
}
