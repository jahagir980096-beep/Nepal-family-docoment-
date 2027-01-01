package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.DocumentEntity
import com.example.data.local.FamilyMemberEntity
import com.example.data.local.ImportantDateEntity
import com.example.ui.components.DualDateField
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusBirthday
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiring
import com.example.util.BsDate
import com.example.util.LocalAppStrings
import com.example.util.NepaliCalendar
import java.util.Calendar

private enum class CalEventType { EXPIRY, BIRTHDAY, PERSONAL }

private data class CalEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: CalEventType,
    val dateAdIso: String,
    val personalEntity: ImportantDateEntity? = null
)

@Composable
fun CalendarScreen(
    useBs: Boolean,
    members: List<FamilyMemberEntity>,
    documents: List<DocumentEntity>,
    importantDates: List<ImportantDateEntity>,
    onToggleUseBs: (Boolean) -> Unit,
    onAddImportantDate: (ImportantDateEntity) -> Unit,
    onDeleteImportantDate: (ImportantDateEntity) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val todayAdIso = remember { NepaliCalendar.todayAdIso() }
    val todayAdParts = remember { NepaliCalendar.parseAdIso(todayAdIso) ?: Triple(2027, 1, 1) }
    val todayBs = remember { NepaliCalendar.adIsoToBs(todayAdIso) ?: BsDate(2083, 9, 17) }

    var bsYear by remember { mutableIntStateOf(todayBs.year) }
    var bsMonth by remember { mutableIntStateOf(todayBs.month) }
    var adYear by remember { mutableIntStateOf(todayAdParts.first) }
    var adMonth by remember { mutableIntStateOf(todayAdParts.second) }

    var selectedAdIso by remember { mutableStateOf(todayAdIso) }
    var showAddDialog by remember { mutableStateOf(false) }

    // Map dayAdIso -> List<CalEvent> for the visible month
    val monthCells = remember(useBs, bsYear, bsMonth, adYear, adMonth) {
        if (useBs) {
            val days = NepaliCalendar.daysInBsMonth(bsYear, bsMonth)
            val startOffset = NepaliCalendar.firstDayWeekdayOfBsMonth(bsYear, bsMonth)
            val list = MutableList<Pair<Int, String>?>(startOffset) { null }
            for (d in 1..days) {
                val ad = NepaliCalendar.bsToAdIso(BsDate(bsYear, bsMonth, d)).orEmpty()
                list.add(d to ad)
            }
            list
        } else {
            val cal = Calendar.getInstance().apply {
                clear()
                set(adYear, adMonth - 1, 1)
            }
            val startOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
            val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val list = MutableList<Pair<Int, String>?>(startOffset) { null }
            for (d in 1..days) {
                list.add(d to NepaliCalendar.formatAdIso(adYear, adMonth, d))
            }
            list
        }
    }

    val eventsByAdDate = remember(monthCells, members, documents, importantDates, useBs) {
        val map = mutableMapOf<String, MutableList<CalEvent>>()
        monthCells.filterNotNull().forEach { (_, adIso) ->
            val adParts = NepaliCalendar.parseAdIso(adIso) ?: return@forEach
            val bs = NepaliCalendar.adToBs(adParts.first, adParts.second, adParts.third)
            val dayEvents = mutableListOf<CalEvent>()

            documents.forEach { doc ->
                if (doc.expiryDateAdIso == adIso) {
                    dayEvents.add(
                        CalEvent(
                            id = "exp_${doc.id}",
                            title = doc.name,
                            subtitle = "${s.eventTypeExpiry} • ${doc.documentNumber}",
                            type = CalEventType.EXPIRY,
                            dateAdIso = adIso
                        )
                    )
                }
            }

            members.forEach { mem ->
                val memBs = BsDate.parseOrNull(mem.dobBsIso) ?: NepaliCalendar.adIsoToBs(mem.dobAdIso)
                val memAd = NepaliCalendar.parseAdIso(mem.dobAdIso)
                val matches = if (useBs && memBs != null && bs != null) {
                    memBs.month == bs.month && memBs.day == bs.day
                } else if (memAd != null) {
                    memAd.second == adParts.second && memAd.third == adParts.third
                } else false

                if (matches) {
                    val age = NepaliCalendar.calculateAge(mem.dobAdIso)
                    dayEvents.add(
                        CalEvent(
                            id = "bd_${mem.id}",
                            title = mem.fullName,
                            subtitle = "${s.eventTypeBirthday}${age?.let { " • $it ${s.yearsOld}" }.orEmpty()}",
                            type = CalEventType.BIRTHDAY,
                            dateAdIso = adIso
                        )
                    )
                }
            }

            importantDates.forEach { dt ->
                val dAd = NepaliCalendar.parseAdIso(dt.dateAdIso)
                val matches = if (dt.isYearlyRecurring && dAd != null) {
                    dAd.second == adParts.second && dAd.third == adParts.third
                } else dt.dateAdIso == adIso

                if (matches) {
                    dayEvents.add(
                        CalEvent(
                            id = "pers_${dt.id}",
                            title = dt.title,
                            subtitle = dt.note.ifBlank { s.eventTypePersonal },
                            type = CalEventType.PERSONAL,
                            dateAdIso = adIso,
                            personalEntity = dt
                        )
                    )
                }
            }

            if (dayEvents.isNotEmpty()) map[adIso] = dayEvents
        }
        map
    }

    val selectedEvents = eventsByAdDate[selectedAdIso].orEmpty()

    Box(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.calendarTitle, style = MaterialTheme.typography.headlineMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = useBs,
                            onClick = { onToggleUseBs(true) },
                            label = { Text(s.modeBs, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = PureWhite
                            )
                        )
                        FilterChip(
                            selected = !useBs,
                            onClick = { onToggleUseBs(false) },
                            label = { Text(s.modeAd, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CrimsonPrimary,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }
            }

            item {
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    // Month navigation header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (useBs) {
                                if (bsMonth == 1) { bsMonth = 12; bsYear = (bsYear - 1).coerceAtLeast(NepaliCalendar.MIN_BS_YEAR) }
                                else bsMonth--
                            } else {
                                if (adMonth == 1) { adMonth = 12; adYear-- } else adMonth--
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = s.back, tint = CrimsonPrimary)
                        }

                        val headerText = if (useBs) {
                            val mName = if (s.isNepali) NepaliCalendar.monthsNe[bsMonth - 1] else NepaliCalendar.monthsEn[bsMonth - 1]
                            val yText = if (s.isNepali) NepaliCalendar.toNepaliDigits(bsYear.toString()) else "$bsYear BS"
                            "$mName $yText"
                        } else {
                            val mName = NepaliCalendar.adMonthName(adMonth, s.isNepali)
                            val yText = if (s.isNepali) NepaliCalendar.toNepaliDigits(adYear.toString()) else "$adYear AD"
                            "$mName $yText"
                        }
                        Text(headerText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = CrimsonPrimary)

                        IconButton(onClick = {
                            if (useBs) {
                                if (bsMonth == 12) { bsMonth = 1; bsYear = (bsYear + 1).coerceAtMost(NepaliCalendar.MAX_BS_YEAR) }
                                else bsMonth++
                            } else {
                                if (adMonth == 12) { adMonth = 1; adYear++ } else adMonth++
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = s.next, tint = CrimsonPrimary)
                        }
                    }

                    // Weekday row
                    Row(modifier = Modifier.fillMaxWidth()) {
                        s.weekdays.forEach { wd ->
                            Text(
                                text = wd,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (wd == s.weekdays.last()) StatusExpired else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                            )
                        }
                    }

                    // Calendar cells (7 columns)
                    val rows = monthCells.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (i in 0 until 7) {
                                    val cell = week.getOrNull(i)
                                    if (cell == null) {
                                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val (dayNum, adIso) = cell
                                        val isToday = adIso == todayAdIso
                                        val isSelected = adIso == selectedAdIso
                                        val events = eventsByAdDate[adIso].orEmpty()
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    when {
                                                        isSelected -> CrimsonPrimary
                                                        isToday -> CrimsonSoft
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .border(
                                                    width = if (isToday && !isSelected) 1.dp else 0.dp,
                                                    color = if (isToday) CrimsonPrimary else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedAdIso = adIso },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = if (s.isNepali) NepaliCalendar.toNepaliDigits(dayNum.toString()) else dayNum.toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = when {
                                                        isSelected -> PureWhite
                                                        i == 6 -> StatusExpired
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    },
                                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                                if (events.isNotEmpty()) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        events.take(3).forEach { ev ->
                                                            val dotColor = when {
                                                                isSelected -> PureWhite
                                                                ev.type == CalEventType.EXPIRY -> StatusExpired
                                                                ev.type == CalEventType.BIRTHDAY -> StatusBirthday
                                                                else -> StatusExpiring
                                                            }
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(dotColor)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    // Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LegendDot(StatusExpired, s.eventTypeExpiry)
                        LegendDot(StatusBirthday, s.eventTypeBirthday)
                        LegendDot(StatusExpiring, s.eventTypePersonal)
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.eventsOnDate, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        NepaliCalendar.formatDualDate(selectedAdIso, null, s.isNepali),
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonPrimary
                    )
                }
            }

            if (selectedEvents.isEmpty()) {
                item {
                    GlassCard(contentPadding = PaddingValues(18.dp)) {
                        Text(s.noEventsOnDate, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(selectedEvents, key = { it.id }) { ev ->
                    val icon = when (ev.type) {
                        CalEventType.EXPIRY -> Icons.Outlined.Description
                        CalEventType.BIRTHDAY -> Icons.Outlined.Cake
                        CalEventType.PERSONAL -> Icons.Outlined.Event
                    }
                    val color = when (ev.type) {
                        CalEventType.EXPIRY -> StatusExpired
                        CalEventType.BIRTHDAY -> StatusBirthday
                        CalEventType.PERSONAL -> StatusExpiring
                    }
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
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
                                    modifier = Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = color)
                                }
                                Column {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            ev.personalEntity?.let { pe ->
                                IconButton(onClick = { onDeleteImportantDate(pe) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = s.delete, tint = StatusExpired)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = CrimsonPrimary,
            contentColor = PureWhite,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = s.addImportantDate)
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var adIso by remember { mutableStateOf<String?>(selectedAdIso) }
        var bsIso by remember { mutableStateOf(NepaliCalendar.adIsoToBs(selectedAdIso)?.toIsoString()) }
        var recurring by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PureWhite,
            title = { Text(s.addImportantDate, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(s.dateTitle) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DualDateField(
                        label = s.calendarTitle,
                        adIso = adIso,
                        bsIso = bsIso,
                        onDateChanged = { a, b, _ -> adIso = a; bsIso = b }
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(s.personalNotes) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = recurring, onCheckedChange = { recurring = it })
                        Text(s.yearlyRecurring, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalAd = adIso ?: return@Button
                        if (title.isNotBlank()) {
                            onAddImportantDate(
                                ImportantDateEntity(
                                    title = title.trim(),
                                    dateAdIso = finalAd,
                                    dateBsIso = bsIso,
                                    note = note.trim(),
                                    isYearlyRecurring = recurring
                                )
                            )
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
