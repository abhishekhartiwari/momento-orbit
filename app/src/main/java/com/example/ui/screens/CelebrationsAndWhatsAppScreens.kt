package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CalendarEvent
import com.example.data.model.CelebrationFilter
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventCategory
import com.example.data.model.EventType
import com.example.data.model.MessageTemplate
import com.example.data.model.computeDaysUntilNextOccurrence
import com.example.data.model.computeNextOccurrenceDate
import com.example.data.model.filterUpcomingEvents
import com.example.data.model.sortEventsByUpcoming
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferencesState
import com.example.ui.components.CategoryPaletteHexes
import com.example.ui.components.DetailedEventCard
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoralBirthday
import com.example.ui.theme.MintEvent
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.parseColorHex
import com.example.ui.viewmodel.WishCraftState
import com.example.util.CalendarSyncHelper
import com.example.util.WhatsAppHelper
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CelebrationsAndCategoriesScreen(
    events: List<CalendarEvent>,
    categories: List<EventCategory>,
    onCreateCategory: (String, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToggleCompleted: (CalendarEvent) -> Unit,
    onSendWhatsAppWish: (CalendarEvent) -> Unit,
    onSendWhatsAppReminder: (CalendarEvent) -> Unit,
    onTestPushNotification: (CalendarEvent) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(CelebrationFilter.ALL) }
    var newCatName by remember { mutableStateOf("") }
    var newCatHex by remember { mutableStateOf(CategoryPaletteHexes.first()) }
    var showCategoryEditor by remember { mutableStateOf(false) }

    val filtered = remember(events, selectedFilter) {
        val base = when (selectedFilter) {
            CelebrationFilter.ALL -> events
            CelebrationFilter.BIRTHDAY -> events.filter { it.eventType == EventType.BIRTHDAY.name }
            CelebrationFilter.ANNIVERSARY -> events.filter { it.eventType == EventType.ANNIVERSARY.name }
            CelebrationFilter.EVENTS_AND_TASKS -> events.filter {
                it.eventType == EventType.EVENT.name || it.eventType == EventType.TASK.name
            }
        }
        sortEventsByUpcoming(base)
    }

    val grouped = remember(filtered) {
        val today = LocalDate.now()
        val sections = linkedMapOf<String, MutableList<CalendarEvent>>()
        filtered.forEach { ev ->
            val days = computeDaysUntilNextOccurrence(ev.dateIso, ev.recurringYearly, today)
            val bucket = when {
                days == 0L -> "Happening Today"
                days in 1L..7L -> "Next 7 Days"
                days in 8L..30L -> "This Month"
                days > 30L -> "Later This Year"
                else -> "Past Events"
            }
            sections.getOrPut(bucket) { mutableListOf() }.add(ev)
        }
        sections
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary Stats Row (single-pass remembered calculation)
        val (bdayCount, annivCount, eventTaskCount) = remember(events) {
            var bdays = 0
            var annivs = 0
            var other = 0
            for (ev in events) {
                when (ev.eventType) {
                    EventType.BIRTHDAY.name -> bdays++
                    EventType.ANNIVERSARY.name -> annivs++
                    EventType.EVENT.name, EventType.TASK.name -> other++
                }
            }
            Triple(bdays, annivs, other)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CelebrationStatCard(
                emoji = "🎂",
                count = bdayCount,
                label = "Birthdays",
                tint = CoralBirthday,
                selected = selectedFilter == CelebrationFilter.BIRTHDAY,
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedFilter = if (selectedFilter == CelebrationFilter.BIRTHDAY) {
                        CelebrationFilter.ALL
                    } else {
                        CelebrationFilter.BIRTHDAY
                    }
                }
            )
            CelebrationStatCard(
                emoji = "💍",
                count = annivCount,
                label = "Anniversaries",
                tint = ChampagneGold,
                selected = selectedFilter == CelebrationFilter.ANNIVERSARY,
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedFilter = if (selectedFilter == CelebrationFilter.ANNIVERSARY) {
                        CelebrationFilter.ALL
                    } else {
                        CelebrationFilter.ANNIVERSARY
                    }
                }
            )
            CelebrationStatCard(
                emoji = "📅",
                count = eventTaskCount,
                label = "Events & Tasks",
                tint = MintEvent,
                selected = selectedFilter == CelebrationFilter.EVENTS_AND_TASKS,
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedFilter = if (selectedFilter == CelebrationFilter.EVENTS_AND_TASKS) {
                        CelebrationFilter.ALL
                    } else {
                        CelebrationFilter.EVENTS_AND_TASKS
                    }
                }
            )
        }

        // Custom Color-Coded Categories Organizer Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Categories & Colors",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (showCategoryEditor) "Done" else "+ New",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCategoryEditor = !showCategoryEditor }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val catColor = parseColorHex(cat.colorHex)
                        val isBuiltIn = cat.id.startsWith("cat_")
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = catColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, catColor.copy(alpha = 0.42f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!isBuiltIn && cat.id.isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Category",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteCategory(cat.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showCategoryEditor) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newCatName,
                            onValueChange = { newCatName = it },
                            label = { Text("Category name (e.g. VIP, Gym)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_category_name_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                if (newCatName.isNotBlank()) {
                                    onCreateCategory(newCatName.trim(), newCatHex)
                                    newCatName = ""
                                }
                            },
                            enabled = newCatName.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("add_custom_category_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Category")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryPaletteHexes.forEach { hex ->
                            val col = parseColorHex(hex)
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .then(
                                        if (newCatHex == hex) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { newCatHex = hex }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${selectedFilter.label} (${filtered.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (selectedFilter != CelebrationFilter.ALL) {
                Text(
                    text = "Show All",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { selectedFilter = CelebrationFilter.ALL }
                )
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🎉", fontSize = 28.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No matching entries yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap + Add Event or Speak to add your next celebration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        } else {
            grouped.forEach { (sectionTitle, sectionEvents) ->
                Text(
                    text = sectionTitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )

                sectionEvents.forEach { ev ->
                    val daysAway = computeDaysUntilNextOccurrence(ev.dateIso, ev.recurringYearly)
                    val nextDate = computeNextOccurrenceDate(ev.dateIso, ev.recurringYearly)
                    val selectedYear = nextDate?.year ?: LocalDate.now().year
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = when {
                                daysAway == 0L -> "Today · ${nextDate?.format(DateTimeFormatter.ofPattern("MMM d")) ?: ev.dateIso}"
                                daysAway == 1L -> "Tomorrow · ${nextDate?.format(DateTimeFormatter.ofPattern("MMM d")) ?: ev.dateIso}"
                                daysAway > 1L -> "In $daysAway days · ${nextDate?.format(DateTimeFormatter.ofPattern("EEE, MMM d")) ?: ev.dateIso}"
                                else -> "Date: ${ev.dateIso}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        DetailedEventCard(
                            event = ev,
                            selectedYear = selectedYear,
                            onEdit = { onEditEvent(ev) },
                            onDelete = { onDeleteEvent(ev.id) },
                            onToggleCompleted = { onToggleCompleted(ev) },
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
private fun CelebrationStatCard(
    emoji: String,
    count: Int,
    label: String,
    tint: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) tint else tint.copy(alpha = 0.25f)
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) tint.copy(alpha = 0.22f) else tint.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = emoji, fontSize = 22.sp)
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = tint
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhatsAppTemplatesHubScreen(
    events: List<CalendarEvent>,
    templates: List<MessageTemplate>,
    wishCraftState: WishCraftState,
    onCraftAiWish: (String, EventType, String, String) -> Unit,
    onSaveCustomTemplate: (String, EventType, String) -> Unit,
    onDeleteCustomTemplate: (String) -> Unit,
    onShowBanner: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var recipientName by remember { mutableStateOf("") }
    var recipientPhone by remember { mutableStateOf("") }
    var selectedOccasion by remember { mutableStateOf(EventType.BIRTHDAY) }
    var selectedTone by remember { mutableStateOf("Warm & Heartfelt") }
    var extraContext by remember { mutableStateOf("") }
    var templateFilter by remember { mutableStateOf<EventType?>(null) }

    var customTemplateTitle by remember { mutableStateOf("") }
    var customTemplateBody by remember { mutableStateOf("") }
    var showHubPhonebookDialog by remember { mutableStateOf(false) }

    val savedContacts = remember(events) {
        com.example.ui.components.extractSavedContactsFromEvents(events)
    }

    val hubContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val uri = result.data?.data
            if (uri != null) {
                com.example.ui.components.resolveContactFromUri(context, uri)?.let { picked ->
                    if (picked.phone.isNotBlank()) recipientPhone = picked.phone
                    if (recipientName.isBlank() && picked.name.isNotBlank()) {
                        recipientName = picked.name
                    }
                }
            }
        }
    }

    if (showHubPhonebookDialog) {
        com.example.ui.components.PhonebookContactPickerDialog(
            savedContacts = savedContacts,
            onDismiss = { showHubPhonebookDialog = false },
            onLaunchSystemPhonebook = {
                showHubPhonebookDialog = false
                try {
                    val pickIntent = android.content.Intent(
                        android.content.Intent.ACTION_PICK,
                        android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                    )
                    hubContactPickerLauncher.launch(pickIntent)
                } catch (_: Exception) {
                }
            },
            onSelectSavedContact = { picked ->
                recipientPhone = picked.phone
                recipientName = picked.name
                showHubPhonebookDialog = false
            }
        )
    }

    val filteredTemplates = remember(templates, templateFilter) {
        if (templateFilter == null) templates
        else templates.filter { it.eventType == templateFilter!!.name }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Direct Birthday & Anniversary WhatsApp Reminder Dispatcher
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.35f)),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                WhatsAppGreen.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Quick WhatsApp Wishes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Send formatted birthday or anniversary wishes in one tap, or alert yourself first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val celebrationEvents = remember(events) {
                    val sorted = sortEventsByUpcoming(events)
                    sorted.filter {
                        it.eventType == EventType.BIRTHDAY.name || it.eventType == EventType.ANNIVERSARY.name
                    }.ifEmpty { sorted.take(3) }
                }

                if (celebrationEvents.isEmpty()) {
                    Text(
                        text = "No birthdays added yet. Add one using + or Speak to unlock quick wishes.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    celebrationEvents.take(5).forEach { ev ->
                        val days = computeDaysUntilNextOccurrence(ev.dateIso, ev.recurringYearly)
                        val daysBadge = when (days) {
                            0L -> "Today"
                            1L -> "Tomorrow"
                            in 2L..3650L -> "In ${days}d"
                            else -> ev.dateIso
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${if (ev.eventType == "BIRTHDAY") "🎂" else "💍"} ${ev.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$daysBadge · ${ev.contactPhone.ifBlank { "Pick contact in WhatsApp" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AssistChip(
                                        onClick = {
                                            val formatted = DefaultCatalog.formatTemplate(
                                                ev.whatsappTemplate.ifBlank {
                                                    DefaultCatalog.builtInTemplates.first().messageBody
                                                },
                                                ev
                                            )
                                            WhatsAppHelper.sendWhatsAppWish(context, ev.contactPhone, formatted)
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        label = { Text("Wish", fontWeight = FontWeight.Bold) }
                                    )
                                    AssistChip(
                                        onClick = { WhatsAppHelper.sendWhatsAppSelfReminder(context, ev) },
                                        shape = RoundedCornerShape(999.dp),
                                        label = { Text("Alert") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. AI Personalized WhatsApp Wish Crafter (Firebase AI Logic)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ChampagneGold.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "AI Wish Crafter",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Generate tailored messages powered by Gemini",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Occasion Selector (Fixed: previously hardcoded to BIRTHDAY!)
                Text(
                    text = "Occasion",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EventType.entries.forEach { occasion ->
                        FilterChip(
                            selected = selectedOccasion == occasion,
                            onClick = { selectedOccasion = occasion },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(occasion.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("Recipient") },
                        placeholder = { Text("e.g. Rohan") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = recipientPhone,
                        onValueChange = { recipientPhone = it },
                        label = { Text("WhatsApp Phone") },
                        placeholder = { Text("+91...") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            IconButton(onClick = { showHubPhonebookDialog = true }) {
                                Icon(
                                    imageVector = Icons.Default.ContactPhone,
                                    contentDescription = "Pick from Phonebook",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                }

                Text(
                    text = "Tone",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Warm & Heartfelt", "Funny & Witty", "Poetic & Royal", "Formal & Professional").forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone,
                            onClick = { selectedTone = tone },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(tone) }
                        )
                    }
                }

                OutlinedTextField(
                    value = extraContext,
                    onValueChange = { extraContext = it },
                    label = { Text("Special memory or milestone (optional)") },
                    placeholder = { Text("e.g. Turning 25, loves coffee and travel") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Button(
                    onClick = {
                        onCraftAiWish(recipientName, selectedOccasion, selectedTone, extraContext)
                    },
                    enabled = wishCraftState !is WishCraftState.Generating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("craft_ai_whatsapp_wish_button")
                ) {
                    if (wishCraftState is WishCraftState.Generating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Crafting wish...")
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Personalized Wish", fontWeight = FontWeight.Bold)
                    }
                }

                if (wishCraftState is WishCraftState.Success) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = wishCraftState.message,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        WhatsAppHelper.sendWhatsAppWish(
                                            context = context,
                                            phoneNumber = recipientPhone,
                                            message = wishCraftState.message
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("WhatsApp", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(context, "AI Wish", wishCraftState.message)
                                        onShowBanner("Wish copied to clipboard!")
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSaveCustomTemplate(
                                            "${selectedOccasion.label} Wish for ${recipientName.ifBlank { "Friend" }}",
                                            selectedOccasion,
                                            wishCraftState.message
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text("Save Template")
                                }
                            }
                        }
                    }
                } else if (wishCraftState is WishCraftState.Error) {
                    Text(
                        text = wishCraftState.error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // 3. Saved WhatsApp Template Library + Add Custom Template
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Templates Library (${filteredTemplates.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = templateFilter == null,
                        onClick = { templateFilter = null },
                        shape = RoundedCornerShape(999.dp),
                        label = { Text("All") }
                    )
                    EventType.entries.forEach { t ->
                        FilterChip(
                            selected = templateFilter == t,
                            onClick = { templateFilter = if (templateFilter == t) null else t },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(t.label) }
                        )
                    }
                }

                filteredTemplates.forEach { tpl ->
                    val isBuiltIn = tpl.id.startsWith("tpl_")
                    val typeColor = parseColorHex(EventType.fromString(tpl.eventType).defaultColorHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = typeColor.copy(alpha = 0.16f),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = EventType.fromString(tpl.eventType).label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = typeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            val sampleFilled = tpl.messageBody
                                                .replace("{name}", recipientName.ifBlank { "Friend" })
                                                .replace("{event}", tpl.title)
                                                .replace("{date}", LocalDate.now().toString())
                                                .replace("{time}", "09:00")
                                            copyToClipboard(context, tpl.title, sampleFilled)
                                            onShowBanner("Template copied to clipboard!")
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy Template",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val sampleFilled = tpl.messageBody
                                                .replace("{name}", recipientName.ifBlank { "Friend" })
                                                .replace("{event}", tpl.title)
                                                .replace("{date}", LocalDate.now().toString())
                                                .replace("{time}", "09:00")
                                            WhatsAppHelper.sendWhatsAppWish(context, recipientPhone, sampleFilled)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send Template on WhatsApp",
                                            tint = WhatsAppGreen,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    if (!isBuiltIn && tpl.id.isNotBlank()) {
                                        IconButton(
                                            onClick = { onDeleteCustomTemplate(tpl.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Template",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = tpl.messageBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Text(
                    text = "Create New Template (${selectedOccasion.label})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = customTemplateTitle,
                    onValueChange = { customTemplateTitle = it },
                    label = { Text("Template Title") },
                    placeholder = { Text("e.g. Belated Birthday Surprise") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = customTemplateBody,
                    onValueChange = { customTemplateBody = it },
                    label = { Text("Message ({name}, {event}, {date})") },
                    placeholder = { Text("Happy Birthday {name}! Hope you have an unforgettable day!") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = {
                        if (customTemplateTitle.isNotBlank() && customTemplateBody.isNotBlank()) {
                            onSaveCustomTemplate(
                                customTemplateTitle.trim(),
                                selectedOccasion,
                                customTemplateBody.trim()
                            )
                            customTemplateTitle = ""
                            customTemplateBody = ""
                        }
                    },
                    enabled = customTemplateTitle.isNotBlank() && customTemplateBody.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("save_custom_template_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Template to Cloud")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyncCloudAndWidgetScreen(
    events: List<CalendarEvent>,
    categories: List<EventCategory>,
    templates: List<MessageTemplate>,
    userPreferences: UserPreferencesState,
    onImportGoogleCalendar: () -> Unit,
    onExportAllToGoogleCalendar: () -> Unit,
    onVerifyCloudBackup: () -> Unit,
    onRefreshWidget: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onPushToggle: (Boolean) -> Unit,
    onWhatsAppRemindToggle: (Boolean) -> Unit,
    onTestPushNotification: () -> Unit,
    onOpenAddEvent: () -> Unit,
    onOpenVoiceEntry: () -> Unit,
    onSignOut: () -> Unit,
    onShowBanner: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser = Firebase.auth.currentUser
    val displayName = currentUser?.displayName?.ifBlank { null } ?: "Eventos User"
    val currentEmail = currentUser?.email ?: ""
    val currentUid = currentUser?.uid ?: "signed-in-user"
    val projectId = remember {
        try {
            FirebaseApp.getInstance().options.projectId?.takeIf { it.isNotBlank() }
                ?: "gen-lang-client-0132174660"
        } catch (_: Exception) {
            "gen-lang-client-0132174660"
        }
    }
    val avatarInitial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "E"

    val calendarPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val readOk = permissions[Manifest.permission.READ_CALENDAR] == true
        if (readOk) {
            onImportGoogleCalendar()
        }
    }

    val upcoming3 = remember(events) {
        filterUpcomingEvents(events).take(3).ifEmpty { events.take(3) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Profile & Account Summary Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ChampagneGold, CoralBirthday)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = avatarInitial,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1A1400)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (currentEmail.isNotBlank()) {
                        Text(
                            text = currentEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MintEvent.copy(alpha = 0.16f),
                        modifier = Modifier.padding(top = 5.dp)
                    ) {
                        Text(
                            text = "● Cloud Sync Active · ${events.size} events",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintEvent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 1. Google Calendar Seamless Integration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MintEvent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Google Calendar Sync",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Import existing schedules, birthdays, and meetings from your device calendar or export Eventos events with yearly recurrence.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (userPreferences.lastGoogleCalendarSyncEpochMs > 0L) {
                    val lastSyncMs = userPreferences.lastGoogleCalendarSyncEpochMs
                    val formatted = remember(lastSyncMs) {
                        SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault())
                            .format(Date(lastSyncMs))
                    }
                    Text(
                        text = "Last synced: $formatted",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintEvent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (CalendarSyncHelper.hasCalendarPermissions(context)) {
                                onImportGoogleCalendar()
                            } else {
                                calendarPermissionsLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_google_calendar_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import")
                    }

                    OutlinedButton(
                        onClick = onExportAllToGoogleCalendar,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_google_calendar_button")
                    ) {
                        Text("Export All")
                    }
                }
            }
        }

        // 2. Cloud Firestore Backup & JSON Export Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = ChampagneGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cloud Backup & Export",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                val databaseId = context.getString(com.example.R.string.firestore_database_id)
                val consoleUrl =
                    "https://console.firebase.google.com/project/$projectId/firestore/databases/$databaseId/data"
                var showDbInspector by remember { mutableStateOf(false) }

                Text(
                    text = "${events.size} events · ${categories.size} categories · ${templates.size} templates synced in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Firestore Connection",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Project: $projectId",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Database: $databaseId",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Path: users/$currentUid/events",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onVerifyCloudBackup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("verify_cloud_backup_button")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Cloud")
                    }

                    OutlinedButton(
                        onClick = {
                            val json = DefaultCatalog.buildJsonBackup(events, categories, templates)
                            WhatsAppHelper.shareText(
                                context = context,
                                title = "Eventos Backup JSON",
                                text = json
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Firestore Console URL", consoleUrl)
                            onShowBanner("Firestore Console URL copied!")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_console_url_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Console URL")
                    }

                    OutlinedButton(
                        onClick = { showDbInspector = !showDbInspector },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_db_inspector_button")
                    ) {
                        Text(if (showDbInspector) "Hide Docs" else "Inspect (${events.size})")
                    }
                }

                if (showDbInspector) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (events.isEmpty()) {
                                Text(
                                    text = "No documents in users/$currentUid/events yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                events.forEach { ev ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "${ev.id.ifBlank { "(pending)" }} · ${ev.eventType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "\"${ev.title}\" · ${ev.dateIso} ${ev.time24}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${ev.categoryName} (${ev.colorHex}) · phone: ${ev.contactPhone.ifBlank { "none" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Quick Access Home Screen Widget Preview & Refresh Card (sorted upcoming events!)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Widgets,
                            contentDescription = null,
                            tint = CoralBirthday
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Home Widget",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    AssistChip(
                        onClick = onRefreshWidget,
                        shape = RoundedCornerShape(999.dp),
                        label = { Text("Sync Widget") }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF171C36), Color(0xFF0A0D18))
                            )
                        )
                        .border(1.dp, Color(0xFF2E3860), RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✨ Eventos",
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "🎙️ Voice",
                                    color = MintEvent,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.clickable { onOpenVoiceEntry() }
                                )
                                Text(
                                    text = "＋ Add",
                                    color = CoralBirthday,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.clickable { onOpenAddEvent() }
                                )
                            }
                        }

                        if (upcoming3.isEmpty()) {
                            Text(
                                text = "🎂 No upcoming events — Tap ＋ Add or 🎙️ Voice!",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            upcoming3.forEach { ev ->
                                val icon = when (ev.eventType) {
                                    "BIRTHDAY" -> "🎂"
                                    "ANNIVERSARY" -> "💍"
                                    "TASK" -> "✅"
                                    else -> "📅"
                                }
                                Text(
                                    text = "$icon ${ev.dateIso} · ${ev.title} (${ev.time24})",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Appearance & Notification Preferences Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = ChampagneGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Appearance & Alerts",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = userPreferences.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            shape = RoundedCornerShape(999.dp),
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Push alerts for birthdays & events", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = userPreferences.pushNotificationsEnabled,
                        onCheckedChange = onPushToggle
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("WhatsApp Wish button in notifications", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = userPreferences.whatsappAutoRemind,
                        onCheckedChange = onWhatsAppRemindToggle
                    )
                }

                OutlinedButton(
                    onClick = onTestPushNotification,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_push_notification_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Test Birthday Push Alert")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
