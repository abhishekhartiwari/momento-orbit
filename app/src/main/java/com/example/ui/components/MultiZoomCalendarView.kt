package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CalendarEvent
import com.example.data.model.CalendarZoomMode
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventCategory
import com.example.data.model.EventType
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoralBirthday
import com.example.ui.theme.MintEvent
import com.example.ui.theme.VioletTask
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.parseColorHex
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

fun eventsMatchingDate(events: List<CalendarEvent>, date: LocalDate): List<CalendarEvent> {
    val iso = date.toString()
    val monthDay = String.format("-%02d-%02d", date.monthValue, date.dayOfMonth)
    return events.filter { ev ->
        ev.dateIso == iso || (ev.recurringYearly && ev.dateIso.endsWith(monthDay))
    }
}

fun eventsMatchingYearMonth(events: List<CalendarEvent>, yearMonth: YearMonth): List<CalendarEvent> {
    val ymPrefix = String.format("%04d-%02d-", yearMonth.year, yearMonth.monthValue)
    val monthToken = String.format("-%02d-", yearMonth.monthValue)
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
        // 1. Google Material 3 Compact Segmented View Switcher (12M • 4M • 1M • Day)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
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
                        .size(32.dp)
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
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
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
                        .size(32.dp)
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

        // 2. Color-Coded Category Filter Strip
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
                label = { Text("All (${events.size})") },
                modifier = Modifier.testTag("filter_chip_all")
            )
            categories.forEach { cat ->
                val catColor = parseColorHex(cat.colorHex)
                val isSelected = selectedCategoryFilter == cat.id || selectedCategoryFilter == cat.name
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategoryFilter(cat.id) },
                    label = { Text(cat.name) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(catColor)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = catColor.copy(alpha = 0.25f)
                    )
                )
            }
        }

        // 3. Period Navigation Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                    CalendarZoomMode.YEAR_12 -> "${currentYearMonth.year} • 12 Months"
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

                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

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
                label = { Text("Today") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Today,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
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
                    events = events,
                    onMonthClick = onSelectMonthAndExpand,
                    onDateClickAndExpand = { date ->
                        onSelectDate(date, false)
                        onSelectMonthAndExpand(YearMonth.from(date))
                    }
                )
                CalendarZoomMode.QUARTER_4 -> Quarter4MonthsGrid(
                    startYearMonth = currentYearMonth,
                    selectedDate = selectedDate,
                    events = events,
                    onMonthClick = onSelectMonthAndExpand,
                    onDateClick = { date ->
                        onSelectDate(date, false)
                        onSelectMonthAndExpand(YearMonth.from(date))
                    }
                )
                CalendarZoomMode.MONTH_1 -> SingleMonthExpandedView(
                    yearMonth = currentYearMonth,
                    selectedDate = selectedDate,
                    events = events,
                    onSelectDate = { date -> onSelectDate(date, false) },
                    onZoomIntoDate = { date -> onSelectDate(date, true) }
                )
                CalendarZoomMode.DAY_DETAIL -> DayZoomDetailedView(
                    date = selectedDate,
                    events = eventsMatchingDate(events, selectedDate),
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
            Spacer(modifier = Modifier.height(12.dp))
            DailyExpandedTasksAndEventsSection(
                selectedDate = selectedDate,
                dayEvents = eventsMatchingDate(events, selectedDate),
                allEventsEmpty = events.isEmpty(),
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
private fun Year12MonthsGrid(
    year: Int,
    events: List<CalendarEvent>,
    onMonthClick: (YearMonth) -> Unit,
    onDateClickAndExpand: (LocalDate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Tap any month or date below to expand its full calendar, daily tasks & scheduled events",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                    val monthEvents = eventsMatchingYearMonth(events, ym)
                    MiniMonthCard(
                        yearMonth = ym,
                        monthEvents = monthEvents,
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
    events: List<CalendarEvent>,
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
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "4-Month Planner • Tap any month or date below to expand to 1M view & daily tasks",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                    val monthEvents = eventsMatchingYearMonth(events, ym)
                    MiniMonthCard(
                        yearMonth = ym,
                        monthEvents = monthEvents,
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
    compact: Boolean,
    modifier: Modifier = Modifier,
    selectedDate: LocalDate? = null,
    onDateClick: ((LocalDate) -> Unit)? = null,
    onClick: () -> Unit
) {
    val isCurrentMonth = yearMonth == YearMonth.now()
    val hasBirthday = monthEvents.any { it.eventType == EventType.BIRTHDAY.name }
    val hasAnniv = monthEvents.any { it.eventType == EventType.ANNIVERSARY.name }

    Card(
        onClick = onClick,
        modifier = modifier
            .then(
                if (isCurrentMonth) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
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
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrentMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )

                if (monthEvents.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasBirthday) Text("🎂", fontSize = if (compact) 10.sp else 12.sp)
                        if (hasAnniv) Text("💍", fontSize = if (compact) 10.sp else 12.sp)
                        Spacer(modifier = Modifier.width(2.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = monthEvents.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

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
                            val dayEvs = eventsMatchingDate(monthEvents, date)
                            val isSelected = selectedDate == date
                            val firstColor = dayEvs.firstOrNull()?.let { parseColorHex(it.colorHex) }

                            Box(
                                modifier = Modifier
                                    .size(if (compact) 14.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            firstColor != null -> firstColor.copy(alpha = 0.28f)
                                            else -> Color.Transparent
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
                                    fontSize = if (compact) 8.sp else 10.sp,
                                    fontWeight = if (dayEvs.isNotEmpty() || isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        firstColor != null -> firstColor
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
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
    events: List<CalendarEvent>,
    onSelectDate: (LocalDate) -> Unit,
    onZoomIntoDate: (LocalDate) -> Unit
) {
    val today = LocalDate.now()
    val daysOfWeek = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                daysOfWeek.forEachIndexed { index, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (index == 0 || index == 6) {
                            CoralBirthday
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val firstDayOffset = yearMonth.atDay(1).dayOfWeek.value % 7
            val daysInMonth = yearMonth.lengthOfMonth()
            val totalCells = firstDayOffset + daysInMonth
            val rows = (totalCells + 6) / 7

            for (row in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIdx = row * 7 + col
                        val dayNum = cellIdx - firstDayOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = yearMonth.atDay(dayNum)
                            val dayEvents = eventsMatchingDate(events, date)
                            val isSelected = date == selectedDate
                            val isToday = date == today

                            MonthDayCell(
                                date = date,
                                dayEvents = dayEvents,
                                isSelected = isSelected,
                                isToday = isToday,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.78f)
                                    .testTag("calendar_day_${date}"),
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
                                    .aspectRatio(0.78f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Legend row for visual cue icons under dates
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem("🎂", "Birthday", CoralBirthday)
                LegendItem("💍", "Anniversary", ChampagneGold)
                LegendItem("📅", "Event", MintEvent)
                LegendItem("✅", "Task", VioletTask)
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
                    dayEvents.isNotEmpty() -> (primaryCategoryColor ?: MintEvent).copy(alpha = 0.12f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                }
            )
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                } else if (isToday) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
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

            // Personalized small icons (🎂, 💍, 📅, ✅) & color-coded category bar under the date!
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
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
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
        Text(text = emoji, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(4.dp))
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ZOOMED DAY TIMELINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(onClick = onBackToMonth) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("1M View")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (events.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("✨", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No birthdays, anniversaries, or tasks scheduled on this date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onAddEventForDate) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Schedule on ${date.format(DateTimeFormatter.ofPattern("MMM d"))}")
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    events.forEach { ev ->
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
            Column {
                Text(
                    text = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (dayEvents.isEmpty()) "No items scheduled" else "${dayEvents.size} scheduled item(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                    onClick = onZoomToDay,
                    label = { Text("Day View") },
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
                    label = { Text("+ Add") }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (dayEvents.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Nothing planned for ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tap + Add or 🎙️ Speak to add a birthday, anniversary, or daily task.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (allEventsEmpty) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onSeedSampleData,
                            modifier = Modifier.testTag("seed_sample_events_button")
                        ) {
                            Text("✨ Load Starter Birthdays & Anniversaries")
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dayEvents.forEach { ev ->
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
    val badgeColor = parseColorHex(event.colorHex)
    val typeEnum = EventType.fromString(event.eventType)
    val typeEmoji = when (typeEnum) {
        EventType.BIRTHDAY -> "🎂"
        EventType.ANNIVERSARY -> "💍"
        EventType.TASK -> "✅"
        EventType.EVENT -> "📅"
    }

    val milestoneBadge = if (event.originYear > 0 && selectedYear > event.originYear) {
        val years = selectedYear - event.originYear
        when (typeEnum) {
            EventType.BIRTHDAY -> "Turns $years"
            EventType.ANNIVERSARY -> "$years Yrs"
            else -> "$years Yrs"
        }
    } else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("event_card_${event.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleCompleted,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (event.isCompleted) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = "Mark Completed",
                        tint = if (event.isCompleted) MintEvent else badgeColor
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = typeEmoji, fontSize = 15.sp)
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (event.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        Surface(
                            color = badgeColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = event.categoryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = event.time24,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (milestoneBadge != null) {
                            Text(
                                text = "• $milestoneBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Primary Google-style pill action right on the row: Send WhatsApp Wish
                Surface(
                    shape = RoundedCornerShape(50),
                    color = WhatsAppGreen.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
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
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Wish",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WhatsAppGreen
                        )
                    }
                }

                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Event",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete Event",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (event.notes.isNotBlank()) {
                Text(
                    text = event.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, start = 40.dp)
                )
            }

            // Compact secondary reminder links
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🔔 Remind on WhatsApp",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onSendWhatsAppReminder() }
                )
                Text(
                    text = "📲 Test Push Alert",
                    style = MaterialTheme.typography.labelSmall,
                    color = CoralBirthday,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onTestPush() }
                )
            }
        }
    }
}
