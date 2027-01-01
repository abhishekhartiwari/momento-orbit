package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CalendarEvent
import com.example.data.model.CalendarZoomMode
import com.example.data.model.EventCategory
import com.example.data.model.EventType
import com.example.data.model.computeDaysUntilNextOccurrence
import com.example.data.model.computeMilestoneLabel
import com.example.data.model.computeNextOccurrenceDate
import com.example.data.model.filterUpcomingEvents
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoralBirthday
import com.example.ui.theme.MintEvent
import com.example.ui.theme.VioletTask
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.parseColorHex
import com.example.util.WhatsAppHelper
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pre-indexed event lookup table built once in O(E) time so calendar grids
 * (12M = ~365 cells, 4M = ~120 cells, 1M = ~31 cells) look up events per day
 * in O(1) without repeated filtering or Locale-sensitive String.format calls.
 */
private class CalendarEventIndex(events: List<CalendarEvent>) {
    private val exactByIso = HashMap<String, MutableList<CalendarEvent>>()
    private val recurringByMonthDay = HashMap<String, MutableList<CalendarEvent>>()
    private val exactByYearMonth = HashMap<String, MutableList<CalendarEvent>>()
    private val recurringByMonth = HashMap<Int, MutableList<CalendarEvent>>()

    init {
        for (ev in events) {
            val iso = ev.dateIso
            exactByIso.getOrPut(iso) { mutableListOf() }.add(ev)
            if (iso.length >= 7) {
                exactByYearMonth.getOrPut(iso.substring(0, 7)) { mutableListOf() }.add(ev)
            }
            if (ev.recurringYearly && iso.length == 10) {
                recurringByMonthDay.getOrPut(iso.substring(5, 10)) { mutableListOf() }.add(ev)
                val month = iso.substring(5, 7).toIntOrNull()
                if (month != null) {
                    recurringByMonth.getOrPut(month) { mutableListOf() }.add(ev)
                }
            }
        }
    }

    fun eventsForDate(date: LocalDate): List<CalendarEvent> {
        val iso = date.toString()
        val exact = exactByIso[iso]
        val recurring = recurringByMonthDay[iso.substring(5, 10)]
        if (exact == null && recurring == null) return emptyList()
        if (exact != null && recurring == null) return exact
        if (exact == null && recurring != null) return recurring
        val merged = ArrayList<CalendarEvent>(exact!!.size + recurring!!.size)
        val seenIds = HashSet<String>(exact.size)
        for (ev in exact) {
            merged.add(ev)
            if (ev.id.isNotEmpty()) seenIds.add(ev.id)
        }
        for (ev in recurring) {
            if ((ev.id.isEmpty() || ev.id !in seenIds) && ev.dateIso != iso) {
                merged.add(ev)
            }
        }
        return merged
    }

    fun eventsForYearMonth(yearMonth: YearMonth): List<CalendarEvent> {
        val key = yearMonth.toString() // YYYY-MM
        val exact = exactByYearMonth[key]
        val recurring = recurringByMonth[yearMonth.monthValue]
        if (exact == null && recurring == null) return emptyList()
        if (exact != null && recurring == null) return exact
        if (exact == null && recurring != null) return recurring
        val merged = ArrayList<CalendarEvent>(exact!!.size + recurring!!.size)
        val seen = HashSet<CalendarEvent>(exact.size)
        for (ev in exact) {
            merged.add(ev)
            seen.add(ev)
        }
        for (ev in recurring) {
            if (ev !in seen) merged.add(ev)
        }
        return merged
    }
}

fun eventsMatchingDate(events: List<CalendarEvent>, date: LocalDate): List<CalendarEvent> {
    val iso = date.toString()
    val monthDay = iso.substring(4, 10) // "-MM-dd"
    return events.filter { ev ->
        ev.dateIso == iso || (ev.recurringYearly && ev.dateIso.endsWith(monthDay))
    }
}

fun eventsMatchingYearMonth(events: List<CalendarEvent>, yearMonth: YearMonth): List<CalendarEvent> {
    val ymPrefix = "${yearMonth}-"
    val monthToken = ymPrefix.substring(4, 8) // "-MM-"
    return events.filter { ev ->
        ev.dateIso.startsWith(ymPrefix) || (ev.recurringYearly && ev.dateIso.contains(monthToken))
    }
}

@Composable
fun MultiZoomCalendarSection(
    zoomMode: CalendarZoomMode,
    currentYearMonth: YearMonth,
    selectedDate: LocalDate,
    events: List<CalendarEvent>,
    totalEventsCount: Int = events.size,
    categories: List<EventCategory>,
    selectedCategoryFilter: String?,
    onSelectCategoryFilter: (String?) -> Unit,
    onZoomModeChange: (CalendarZoomMode) -> Unit,
    onStepZoom: (Boolean) -> Unit,
    onNavigatePeriod: (Boolean) -> Unit,
    onJumpToToday: () -> Unit,
    onSelectMonthAndExpand: (YearMonth) -> Unit,
    onSelectDate: (LocalDate, Boolean) -> Unit,
    onAddEventForDate: (LocalDate) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToggleTaskCompleted: (CalendarEvent) -> Unit,
    onSendWhatsAppWish: (CalendarEvent) -> Unit,
    onSendWhatsAppReminder: (CalendarEvent) -> Unit,
    onTestPushNotification: (CalendarEvent) -> Unit,
    onSeedSampleData: () -> Unit
) {
    var cumulativeZoom by remember { mutableFloatStateOf(1f) }
    val eventIndex = remember(events) { CalendarEventIndex(events) }
    val selectedDateEvents = remember(eventIndex, selectedDate) {
        eventIndex.eventsForDate(selectedDate)
    }
    val nextCelebration = remember(events) {
        val upcoming = filterUpcomingEvents(events)
        upcoming.firstOrNull {
            it.eventType == EventType.BIRTHDAY.name || it.eventType == EventType.ANNIVERSARY.name
        } ?: upcoming.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(zoomMode) {
                awaitEachGesture {
                    cumulativeZoom = 1f
                    do {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.count { it.pressed }
                        if (pressedPointers >= 2) {
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) {
                                cumulativeZoom *= zoomChange
                                event.changes.forEach { it.consume() }
                                if (cumulativeZoom > 1.32f) {
                                    cumulativeZoom = 1f
                                    onStepZoom(true)
                                } else if (cumulativeZoom < 0.74f) {
                                    cumulativeZoom = 1f
                                    onStepZoom(false)
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        // 0. Hero "Next Up" Celebration Countdown Card
        if (nextCelebration != null && zoomMode != CalendarZoomMode.DAY_DETAIL) {
            NextCelebrationHeroCard(
                event = nextCelebration,
                onSendWish = { onSendWhatsAppWish(nextCelebration) },
                onClick = {
                    val target = computeNextOccurrenceDate(
                        nextCelebration.dateIso,
                        nextCelebration.recurringYearly
                    ) ?: LocalDate.now()
                    onSelectDate(target, true)
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        // 1. Sleek Segmented Zoom Switcher (12M • 4M • 1M • Day)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { onStepZoom(false) },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("zoom_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomOut,
                        contentDescription = "Zoom Out Calendar",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                CalendarZoomMode.entries.forEach { mode ->
                    val isSelected = zoomMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onZoomModeChange(mode) }
                            .testTag("zoom_mode_${mode.name.lowercase()}"),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        shape = RoundedCornerShape(999.dp),
                        shadowElevation = if (isSelected) 3.dp else 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { onStepZoom(true) },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("zoom_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "Zoom In Calendar",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Color-Coded Category Filter Strip (with true totalEventsCount)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedCategoryFilter == null,
                onClick = { onSelectCategoryFilter(null) },
                label = { Text("All ($totalEventsCount)", maxLines = 1) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("filter_chip_all")
            )
            categories.forEach { cat ->
                val catColor = parseColorHex(cat.colorHex)
                val isSelected = selectedCategoryFilter == cat.id || selectedCategoryFilter == cat.name
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategoryFilter(cat.id) },
                    label = { Text(cat.name, maxLines = 1) },
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(catColor)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = catColor.copy(alpha = 0.22f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        // 3. Period Navigation Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onNavigatePeriod(false) },
                    modifier = Modifier.testTag("calendar_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Period"
                    )
                }

                val headerTitle = when (zoomMode) {
                    CalendarZoomMode.YEAR_12 -> "${currentYearMonth.year}"
                    CalendarZoomMode.QUARTER_4 -> {
                        val endYm = currentYearMonth.plusMonths(3)
                        "${currentYearMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} – ${
                            endYm.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        } ${endYm.year}"
                    }
                    CalendarZoomMode.MONTH_1 -> {
                        "${currentYearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${currentYearMonth.year}"
                    }
                    CalendarZoomMode.DAY_DETAIL -> {
                        selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
                    }
                }

                Column {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (zoomMode == CalendarZoomMode.YEAR_12) {
                        Text(
                            text = "12-month overview · pinch to zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = { onNavigatePeriod(true) },
                    modifier = Modifier.testTag("calendar_next_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Period"
                    )
                }
            }

            AssistChip(
                onClick = onJumpToToday,
                label = { Text("Today", fontWeight = FontWeight.SemiBold) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Today,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                shape = RoundedCornerShape(999.dp),
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("jump_today_button")
            )
        }

        // 4. Animated Calendar Canvas based on Zoom Mode
        AnimatedContent(
            targetState = zoomMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "CalendarZoomAnimation"
        ) { mode ->
            when (mode) {
                CalendarZoomMode.YEAR_12 -> Year12MonthsGrid(
                    year = currentYearMonth.year,
                    eventIndex = eventIndex,
                    onMonthClick = onSelectMonthAndExpand,
                    onDateClickAndExpand = { date ->
                        onSelectDate(date, false)
                        onSelectMonthAndExpand(YearMonth.from(date))
                    }
                )
                CalendarZoomMode.QUARTER_4 -> Quarter4MonthsGrid(
                    startYearMonth = currentYearMonth,
                    selectedDate = selectedDate,
                    eventIndex = eventIndex,
                    onMonthClick = onSelectMonthAndExpand,
                    onDateClick = { date ->
                        onSelectDate(date, false)
                        onSelectMonthAndExpand(YearMonth.from(date))
                    }
                )
                CalendarZoomMode.MONTH_1 -> SingleMonthExpandedView(
                    yearMonth = currentYearMonth,
                    selectedDate = selectedDate,
                    eventIndex = eventIndex,
                    onSelectDate = { date -> onSelectDate(date, false) },
                    onZoomIntoDate = { date -> onSelectDate(date, true) }
                )
                CalendarZoomMode.DAY_DETAIL -> DayZoomDetailedView(
                    date = selectedDate,
                    events = selectedDateEvents,
                    onAddEventForDate = { onAddEventForDate(selectedDate) },
                    onEditEvent = onEditEvent,
                    onDeleteEvent = onDeleteEvent,
                    onToggleTaskCompleted = onToggleTaskCompleted,
                    onSendWhatsAppWish = onSendWhatsAppWish,
                    onSendWhatsAppReminder = onSendWhatsAppReminder,
                    onTestPushNotification = onTestPushNotification,
                    onBackToMonth = { onZoomModeChange(CalendarZoomMode.MONTH_1) }
                )
            }
        }

        // 5. Daily Tasks & Scheduled Events Detail Section under 1M / 4M / 12M
        if (zoomMode != CalendarZoomMode.DAY_DETAIL) {
            Spacer(modifier = Modifier.height(14.dp))
            DailyExpandedTasksAndEventsSection(
                selectedDate = selectedDate,
                dayEvents = selectedDateEvents,
                allEventsEmpty = totalEventsCount == 0,
                onZoomToDay = { onSelectDate(selectedDate, true) },
                onAddEventForDate = { onAddEventForDate(selectedDate) },
                onEditEvent = onEditEvent,
                onDeleteEvent = onDeleteEvent,
                onToggleTaskCompleted = onToggleTaskCompleted,
                onSendWhatsAppWish = onSendWhatsAppWish,
                onSendWhatsAppReminder = onSendWhatsAppReminder,
                onTestPushNotification = onTestPushNotification,
                onSeedSampleData = onSeedSampleData
            )
        }
    }
}

@Composable
private fun NextCelebrationHeroCard(
    event: CalendarEvent,
    onSendWish: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseColorHex(event.colorHex)
    val daysUntil = computeDaysUntilNextOccurrence(event.dateIso, event.recurringYearly)
    val nextDate = computeNextOccurrenceDate(event.dateIso, event.recurringYearly)
    val milestone = nextDate?.let { computeMilestoneLabel(event, it.year) }
    val countdownText = when (daysUntil) {
        0L -> "TODAY"
        1L -> "TOMORROW"
        in 2L..3650L -> "IN $daysUntil DAYS"
        else -> event.dateIso
    }
    val emoji = when (EventType.fromString(event.eventType)) {
        EventType.BIRTHDAY -> "🎂"
        EventType.ANNIVERSARY -> "💍"
        EventType.TASK -> "✅"
        EventType.EVENT -> "📅"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.18f),
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 20.sp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (milestone != null) {
                            Text(
                                text = milestone,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = nextDate?.format(DateTimeFormatter.ofPattern("EEE, MMM d"))?.let {
                            "$it · ${event.time24}"
                        } ?: event.dateIso,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = WhatsAppGreen.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSendWish() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send WhatsApp Wish",
                            tint = WhatsAppGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Wish",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = WhatsAppGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Year12MonthsGrid(
    year: Int,
    eventIndex: CalendarEventIndex,
    onMonthClick: (YearMonth) -> Unit,
    onDateClickAndExpand: (LocalDate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Tap any month or date to expand its full calendar & daily schedule",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        for (row in 0 until 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (col in 0 until 3) {
                    val monthNum = row * 3 + col + 1
                    val ym = YearMonth.of(year, monthNum)
                    val monthEvents = eventIndex.eventsForYearMonth(ym)
                    MiniMonthCard(
                        yearMonth = ym,
                        monthEvents = monthEvents,
                        eventIndex = eventIndex,
                        compact = true,
                        onDateClick = { clickedDate -> onDateClickAndExpand(clickedDate) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("month_card_$monthNum"),
                        onClick = { onMonthClick(ym) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Quarter4MonthsGrid(
    startYearMonth: YearMonth,
    selectedDate: LocalDate,
    eventIndex: CalendarEventIndex,
    onMonthClick: (YearMonth) -> Unit,
    onDateClick: (LocalDate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "4-Month Planner · Tap any month or date to jump to 1M view",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        for (row in 0 until 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (col in 0 until 2) {
                    val offset = row * 2 + col
                    val ym = startYearMonth.plusMonths(offset.toLong())
                    val monthEvents = eventIndex.eventsForYearMonth(ym)
                    MiniMonthCard(
                        yearMonth = ym,
                        monthEvents = monthEvents,
                        eventIndex = eventIndex,
                        compact = false,
                        selectedDate = selectedDate,
                        onDateClick = onDateClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quarter_month_card_${ym.monthValue}"),
                        onClick = { onMonthClick(ym) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMonthCard(
    yearMonth: YearMonth,
    monthEvents: List<CalendarEvent>,
    eventIndex: CalendarEventIndex,
    compact: Boolean,
    modifier: Modifier = Modifier,
    selectedDate: LocalDate? = null,
    onDateClick: ((LocalDate) -> Unit)? = null,
    onClick: () -> Unit
) {
    val isCurrentMonth = yearMonth == YearMonth.now()
    val today = LocalDate.now()
    val hasBirthday = monthEvents.any { it.eventType == EventType.BIRTHDAY.name }
    val hasAnniv = monthEvents.any { it.eventType == EventType.ANNIVERSARY.name }

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isCurrentMonth) 1.5.dp else 1.dp,
            color = if (isCurrentMonth) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isCurrentMonth) 4.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(if (compact) 8.dp else 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = yearMonth.month.getDisplayName(
                        if (compact) TextStyle.SHORT else TextStyle.FULL,
                        Locale.getDefault()
                    ),
                    style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrentMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )

                if (monthEvents.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasBirthday) Text("🎂", fontSize = if (compact) 9.sp else 11.sp)
                        if (hasAnniv) Text("💍", fontSize = if (compact) 9.sp else 11.sp)
                        Spacer(modifier = Modifier.width(2.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = monthEvents.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))

            val firstDayOfWeek = yearMonth.atDay(1).dayOfWeek.value % 7 // Sun = 0
            val daysInMonth = yearMonth.lengthOfMonth()
            val totalCells = firstDayOfWeek + daysInMonth
            val rows = (totalCells + 6) / 7

            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val dayNum = cellIndex - firstDayOfWeek + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = yearMonth.atDay(dayNum)
                            val dayEvs = eventIndex.eventsForDate(date)
                            val isSelected = selectedDate == date
                            val isToday = date == today
                            val firstColor = dayEvs.firstOrNull()?.let { parseColorHex(it.colorHex) }

                            Box(
                                modifier = Modifier
                                    .size(if (compact) 14.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            firstColor != null -> firstColor.copy(alpha = 0.25f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(1.dp, MaterialTheme.colorScheme.secondary, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        if (onDateClick != null) {
                                            onDateClick(date)
                                        } else {
                                            onClick()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = if (compact) 7.5.sp else 10.sp,
                                    fontWeight = if (dayEvs.isNotEmpty() || isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        firstColor != null -> firstColor
                                        isToday -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                                    }
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(if (compact) 14.dp else 22.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleMonthExpandedView(
    yearMonth: YearMonth,
    selectedDate: LocalDate,
    eventIndex: CalendarEventIndex,
    onSelectDate: (LocalDate) -> Unit,
    onZoomIntoDate: (LocalDate) -> Unit
) {
    val today = LocalDate.now()
    val daysOfWeek = listOf("S", "M", "T", "W", "T", "F", "S")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                daysOfWeek.forEachIndexed { index, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (index == 0 || index == 6) {
                            CoralBirthday.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val firstDayOffset = yearMonth.atDay(1).dayOfWeek.value % 7
            val daysInMonth = yearMonth.lengthOfMonth()
            val totalCells = firstDayOffset + daysInMonth
            val rows = (totalCells + 6) / 7

            for (row in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIdx = row * 7 + col
                        val dayNum = cellIdx - firstDayOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = yearMonth.atDay(dayNum)
                            val dayEvents = eventIndex.eventsForDate(date)
                            val isSelected = date == selectedDate
                            val isToday = date == today

                            MonthDayCell(
                                date = date,
                                dayEvents = dayEvents,
                                isSelected = isSelected,
                                isToday = isToday,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.05f)
                                    .testTag("calendar_day_$date"),
                                onClick = {
                                    if (isSelected) {
                                        onZoomIntoDate(date)
                                    } else {
                                        onSelectDate(date)
                                    }
                                }
                            )
                        } else {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.05f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Legend row for visual cue icons under dates
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendItem("🎂", "Birthday", CoralBirthday)
                    LegendItem("💍", "Anniv", ChampagneGold)
                    LegendItem("📅", "Event", MintEvent)
                    LegendItem("✅", "Task", VioletTask)
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    date: LocalDate,
    dayEvents: List<CalendarEvent>,
    isSelected: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val primaryCategoryColor = dayEvents.firstOrNull()?.let { parseColorHex(it.colorHex) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    isToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    dayEvents.isNotEmpty() -> (primaryCategoryColor ?: MintEvent).copy(alpha = 0.13f)
                    else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f)
                }
            )
            .then(
                if (isSelected) {
                    Modifier.border(1.8.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                } else if (isToday) {
                    Modifier.border(1.2.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(vertical = 3.dp, horizontal = 2.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxHeight()
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected || isToday || dayEvents.isNotEmpty()) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                    isToday -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )

            if (dayEvents.isNotEmpty()) {
                val iconsText = dayEvents.take(2).joinToString("") { ev ->
                    when (ev.eventType) {
                        EventType.BIRTHDAY.name -> "🎂"
                        EventType.ANNIVERSARY.name -> "💍"
                        EventType.TASK.name -> "✅"
                        else -> "📅"
                    }
                }
                Text(
                    text = iconsText,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dayEvents.take(3).forEach { ev ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(parseColorHex(ev.colorHex))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(emoji: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = emoji, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun DayZoomDetailedView(
    date: LocalDate,
    events: List<CalendarEvent>,
    onAddEventForDate: () -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToggleTaskCompleted: (CalendarEvent) -> Unit,
    onSendWhatsAppWish: (CalendarEvent) -> Unit,
    onSendWhatsAppReminder: (CalendarEvent) -> Unit,
    onTestPushNotification: (CalendarEvent) -> Unit,
    onBackToMonth: () -> Unit
) {
    val isToday = date == LocalDate.now()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "DAY TIMELINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (isToday) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = date.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                OutlinedButton(
                    onClick = onBackToMonth,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("1M")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (events.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✨", fontSize = 26.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Wide open day",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "No birthdays, anniversaries, or tasks scheduled yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onAddEventForDate,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add on ${date.format(DateTimeFormatter.ofPattern("MMM d"))}")
                    }
                }
            } else {
                val sorted = events.sortedBy { it.time24 }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sorted.forEachIndexed { idx, ev ->
                        val dotColor = parseColorHex(ev.colorHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Vertical time rail
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(46.dp)
                            ) {
                                Text(
                                    text = ev.time24,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                if (idx < sorted.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .weight(1f)
                                            .padding(top = 4.dp)
                                            .background(dotColor.copy(alpha = 0.25f))
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                DetailedEventCard(
                                    event = ev,
                                    selectedYear = date.year,
                                    onEdit = { onEditEvent(ev) },
                                    onDelete = { onDeleteEvent(ev.id) },
                                    onToggleCompleted = { onToggleTaskCompleted(ev) },
                                    onSendWhatsAppWish = { onSendWhatsAppWish(ev) },
                                    onSendWhatsAppReminder = { onSendWhatsAppReminder(ev) },
                                    onTestPush = { onTestPushNotification(ev) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onAddEventForDate,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Schedule another item for ${date.format(DateTimeFormatter.ofPattern("MMM d"))}")
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyExpandedTasksAndEventsSection(
    selectedDate: LocalDate,
    dayEvents: List<CalendarEvent>,
    allEventsEmpty: Boolean,
    onZoomToDay: () -> Unit,
    onAddEventForDate: () -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToggleTaskCompleted: (CalendarEvent) -> Unit,
    onSendWhatsAppWish: (CalendarEvent) -> Unit,
    onSendWhatsAppReminder: (CalendarEvent) -> Unit,
    onTestPushNotification: (CalendarEvent) -> Unit,
    onSeedSampleData: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (dayEvents.isEmpty()) "No items scheduled" else "${dayEvents.size} scheduled",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                    onClick = onZoomToDay,
                    label = { Text("Timeline", maxLines = 1) },
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                AssistChip(
                    onClick = onAddEventForDate,
                    label = { Text("+ Add", maxLines = 1) },
                    shape = RoundedCornerShape(999.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (dayEvents.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Nothing planned for ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tap + Add or Speak to schedule a birthday, anniversary, or daily task.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (allEventsEmpty) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onSeedSampleData,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("seed_sample_events_button")
                        ) {
                            Text("✨ Load Starter Birthdays & Anniversaries")
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                dayEvents.sortedBy { it.time24 }.forEach { ev ->
                    DetailedEventCard(
                        event = ev,
                        selectedYear = selectedDate.year,
                        onEdit = { onEditEvent(ev) },
                        onDelete = { onDeleteEvent(ev.id) },
                        onToggleCompleted = { onToggleTaskCompleted(ev) },
                        onSendWhatsAppWish = { onSendWhatsAppWish(ev) },
                        onSendWhatsAppReminder = { onSendWhatsAppReminder(ev) },
                        onTestPush = { onTestPushNotification(ev) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailedEventCard(
    event: CalendarEvent,
    selectedYear: Int = LocalDate.now().year,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleCompleted: () -> Unit,
    onSendWhatsAppWish: () -> Unit,
    onSendWhatsAppReminder: () -> Unit,
    onTestPush: () -> Unit
) {
    val context = LocalContext.current
    val badgeColor = parseColorHex(event.colorHex)
    val typeEnum = EventType.fromString(event.eventType)
    val isCelebration = typeEnum == EventType.BIRTHDAY || typeEnum == EventType.ANNIVERSARY
    val typeEmoji = when (typeEnum) {
        EventType.BIRTHDAY -> "🎂"
        EventType.ANNIVERSARY -> "💍"
        EventType.TASK -> "✅"
        EventType.EVENT -> "📅"
    }
    val milestoneBadge = computeMilestoneLabel(event, selectedYear)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("event_card_${event.id}"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (event.isCompleted) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            } else {
                badgeColor.copy(alpha = 0.28f)
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            // Left color accent rail
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (event.isCompleted) MintEvent.copy(alpha = 0.5f) else badgeColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Celebration medallion vs interactive task checkbox
                    if (isCelebration) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeColor.copy(alpha = 0.16f))
                                .clickable { onToggleCompleted() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = typeEmoji, fontSize = 18.sp)
                            if (event.isCompleted) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(MintEvent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Wished",
                                        tint = Color.Black,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        IconButton(
                            onClick = onToggleCompleted,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (event.isCompleted) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.RadioButtonUnchecked
                                },
                                contentDescription = "Mark Completed",
                                tint = if (event.isCompleted) MintEvent else badgeColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (!isCelebration && event.isCompleted) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                            color = if (!isCelebration && event.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            Surface(
                                color = badgeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = event.categoryName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Text(
                                text = event.time24,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (milestoneBadge != null) {
                                Text(
                                    text = "· $milestoneBadge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (event.recurringYearly) {
                                Icon(
                                    imageVector = Icons.Default.Repeat,
                                    contentDescription = "Repeats yearly",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    // One-tap WhatsApp Wish pill
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = WhatsAppGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSendWhatsAppWish() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send WhatsApp Wish",
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isCelebration && event.isCompleted) "Wished" else "Wish",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WhatsAppGreen
                            )
                        }
                    }
                }

                if (event.notes.isNotBlank()) {
                    Text(
                        text = event.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp, start = 48.dp)
                    )
                }

                // Clean secondary action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSendWhatsAppReminder() }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Remind",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onTestPush() }
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = "Test Push",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralBirthday,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    WhatsAppHelper.shareText(
                                        context = context,
                                        title = event.title,
                                        text = "${event.title} (${event.categoryName})\nDate: ${event.dateIso} at ${event.time24}" +
                                            (if (event.notes.isNotBlank()) "\nNotes: ${event.notes}" else "")
                                    )
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Event",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Event",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Event",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
