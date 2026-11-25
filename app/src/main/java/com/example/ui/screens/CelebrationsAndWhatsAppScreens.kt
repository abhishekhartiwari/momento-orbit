package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CalendarEvent
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventCategory
import com.example.data.model.EventType
import com.example.data.model.MessageTemplate
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferencesState
import com.example.ui.components.CategoryPaletteHexes
import com.example.ui.components.DetailedEventCard
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoralBirthday
import com.example.ui.theme.MintEvent
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.parseColorHex
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.viewmodel.WishCraftState
import com.example.util.CalendarSyncHelper
import com.example.util.WhatsAppHelper
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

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
    var selectedTypeFilter by remember { mutableStateOf<EventType?>(null) }
    var newCatName by remember { mutableStateOf("") }
    var newCatHex by remember { mutableStateOf(CategoryPaletteHexes.first()) }

    val filtered = remember(events, selectedTypeFilter) {
        if (selectedTypeFilter == null) {
            events
        } else {
            events.filter { it.eventType == selectedTypeFilter!!.name }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary Stats Row
        val bdayCount = events.count { it.eventType == EventType.BIRTHDAY.name }
        val annivCount = events.count { it.eventType == EventType.ANNIVERSARY.name }
        val eventCount = events.count { it.eventType == EventType.EVENT.name || it.eventType == EventType.TASK.name }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CelebrationStatCard(
                emoji = "🎂",
                count = bdayCount,
                label = "Birthdays",
                tint = CoralBirthday,
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedTypeFilter = if (selectedTypeFilter == EventType.BIRTHDAY) null else EventType.BIRTHDAY
                }
            )
            CelebrationStatCard(
                emoji = "💍",
                count = annivCount,
                label = "Anniversaries",
                tint = ChampagneGold,
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedTypeFilter = if (selectedTypeFilter == EventType.ANNIVERSARY) null else EventType.ANNIVERSARY
                }
            )
            CelebrationStatCard(
                emoji = "📅",
                count = eventCount,
                label = "Events & Tasks",
                tint = MintEvent,
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedTypeFilter = if (selectedTypeFilter == EventType.EVENT) null else EventType.EVENT
                }
            )
        }

        // Custom Color-Coded Categories Organizer Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "🎨 Custom Color-Coded Categories",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val catColor = parseColorHex(cat.colorHex)
                        val isBuiltIn = cat.id.startsWith("cat_")
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = catColor.copy(alpha = 0.18f),
                            modifier = Modifier.border(1.dp, catColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        label = { Text("Add Category (e.g. Gym, VIP)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_category_name_input"),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (newCatName.isNotBlank()) {
                                onCreateCategory(newCatName.trim(), newCatHex)
                                newCatName = ""
                            }
                        },
                        enabled = newCatName.isNotBlank(),
                        modifier = Modifier.testTag("add_custom_category_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryPaletteHexes.forEach { hex ->
                        val col = parseColorHex(hex)
                        Box(
                            modifier = Modifier
                                .size(26.dp)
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

        Text(
            text = "Upcoming Birthdays, Anniversaries & Events (${filtered.size})",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        filtered.forEach { ev ->
            val daysAway = computeDaysUntilNextOccurrence(ev.dateIso, ev.recurringYearly)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = when (daysAway) {
                        0L -> "🔥 Happening Today (${ev.dateIso})"
                        1L -> "⏳ Tomorrow (${ev.dateIso})"
                        in 2L..365L -> "📅 In $daysAway days (${ev.dateIso})"
                        else -> "📅 Date: ${ev.dateIso}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                DetailedEventCard(
                    event = ev,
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

@Composable
private fun CelebrationStatCard(
    emoji: String,
    count: Int,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun computeDaysUntilNextOccurrence(dateIso: String, recurringYearly: Boolean): Long {
    return try {
        val today = LocalDate.now()
        val parsed = LocalDate.parse(dateIso)
        val target = if (recurringYearly) {
            var next = parsed.withYear(today.year)
            if (next.isBefore(today)) next = next.plusYears(1)
            next
        } else {
            parsed
        }
        ChronoUnit.DAYS.between(today, target)
    } catch (_: Exception) {
        0L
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
    onDeleteCustomTemplate: (String) -> Unit
) {
    val context = LocalContext.current
    var recipientName by remember { mutableStateOf("") }
    var recipientPhone by remember { mutableStateOf("") }
    var selectedOccasion by remember { mutableStateOf(EventType.BIRTHDAY) }
    var selectedTone by remember { mutableStateOf("Warm & Heartfelt") }
    var extraContext by remember { mutableStateOf("") }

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
            colors = CardDefaults.cardColors(
                containerColor = WhatsAppGreen.copy(alpha = 0.14f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "💬 Instant WhatsApp Birthday & Anniversary Alerts",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap any upcoming birthday or anniversary below to send a formatted template wish OR send a WhatsApp reminder alert to yourself/family group.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val celebrationEvents = events.filter {
                    it.eventType == EventType.BIRTHDAY.name || it.eventType == EventType.ANNIVERSARY.name
                }.ifEmpty { events.take(3) }

                if (celebrationEvents.isEmpty()) {
                    Text(
                        text = "No birthdays added yet. Add one using + or Mic to send WhatsApp reminders!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    celebrationEvents.take(5).forEach { ev ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface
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
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Date: ${ev.dateIso} • ${ev.contactPhone.ifBlank { "Choose Contact in WhatsApp" }}",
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
                                        label = { Text("Send Wish") }
                                    )
                                    AssistChip(
                                        onClick = {
                                            WhatsAppHelper.sendWhatsAppSelfReminder(context, ev)
                                        },
                                        label = { Text("Alert Me") }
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
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = ChampagneGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI WhatsApp Wish Crafter",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("Recipient Name") },
                        placeholder = { Text("e.g. Rohan") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = recipientPhone,
                        onValueChange = { recipientPhone = it },
                        label = { Text("WhatsApp Phone") },
                        placeholder = { Text("+1555...") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { showHubPhonebookDialog = true }) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Default.ContactPhone,
                                    contentDescription = "Pick from Phonebook",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Warm & Heartfelt", "Funny & Witty", "Poetic & Royal", "Formal & Professional").forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone,
                            onClick = { selectedTone = tone },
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
                    singleLine = true
                )

                Button(
                    onClick = {
                        onCraftAiWish(recipientName, selectedOccasion, selectedTone, extraContext)
                    },
                    enabled = wishCraftState !is WishCraftState.Generating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("craft_ai_whatsapp_wish_button")
                ) {
                    if (wishCraftState is WishCraftState.Generating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Crafting personalized WhatsApp message...")
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Personalized WhatsApp Wish")
                    }
                }

                if (wishCraftState is WishCraftState.Success) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = wishCraftState.message,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        WhatsAppHelper.sendWhatsAppWish(
                                            context = context,
                                            phoneNumber = recipientPhone,
                                            message = wishCraftState.message
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Send on WhatsApp", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSaveCustomTemplate(
                                            "AI Wish for ${recipientName.ifBlank { "Friend" }}",
                                            selectedOccasion,
                                            wishCraftState.message
                                        )
                                    }
                                ) {
                                    Text("Save as Template")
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
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "📋 WhatsApp Template Messages Library",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                templates.forEach { tpl ->
                    val isBuiltIn = tpl.id.startsWith("tpl_")
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tpl.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            val sampleFilled = tpl.messageBody
                                                .replace("{name}", recipientName.ifBlank { "Friend" })
                                                .replace("{event}", tpl.title)
                                                .replace("{date}", LocalDate.now().toString())
                                                .replace("{time}", "09:00")
                                            WhatsAppHelper.sendWhatsAppWish(context, recipientPhone, sampleFilled)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send Template on WhatsApp",
                                            tint = WhatsAppGreen
                                        )
                                    }
                                    if (!isBuiltIn && tpl.id.isNotBlank()) {
                                        IconButton(onClick = { onDeleteCustomTemplate(tpl.id) }) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Template",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = tpl.messageBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                Text(
                    text = "Create New Reusable WhatsApp Template",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = customTemplateTitle,
                    onValueChange = { customTemplateTitle = it },
                    label = { Text("Template Title") },
                    placeholder = { Text("e.g. Belated Birthday Surprise") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = customTemplateBody,
                    onValueChange = { customTemplateBody = it },
                    label = { Text("Template Message (use {name}, {event}, {date})") },
                    placeholder = { Text("Happy Birthday {name}! Hope you have an unforgettable day!") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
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

@Composable
fun SyncCloudAndWidgetScreen(
    events: List<CalendarEvent>,
    categoriesCount: Int,
    templatesCount: Int,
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
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    val calendarPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val readOk = permissions[Manifest.permission.READ_CALENDAR] == true
        if (readOk) {
            onImportGoogleCalendar()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Google Calendar Seamless Integration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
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
                        text = "Google Calendar Two-Way Sync",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Seamlessly import existing schedules, birthdays, and meetings from your device's Google Calendar or export Momento Orbit events with yearly recurrence.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (userPreferences.lastGoogleCalendarSyncEpochMs > 0L) {
                    val formatted = SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault())
                        .format(Date(userPreferences.lastGoogleCalendarSyncEpochMs))
                    Text(
                        text = "✅ Last Google Calendar Sync: $formatted",
                        style = MaterialTheme.typography.labelLarge,
                        color = MintEvent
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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_google_calendar_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Schedules")
                    }

                    OutlinedButton(
                        onClick = onExportAllToGoogleCalendar,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_google_calendar_button")
                    ) {
                        Text("Export to Google Cal")
                    }
                }
            }
        }

        // 2. Cloud Firestore Backup & Restore Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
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
                        text = "Cloud Backup & Real-Time Sync",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                val databaseId = context.getString(com.example.R.string.firestore_database_id)
                val currentUid = com.google.firebase.Firebase.auth.currentUser?.uid ?: "signed-in-user"
                val currentEmail = com.google.firebase.Firebase.auth.currentUser?.email ?: ""
                val consoleUrl =
                    "https://console.firebase.google.com/project/gen-lang-client-0132174660/firestore/databases/$databaseId/data"
                var showDbInspector by remember { mutableStateOf(false) }

                Text(
                    text = "Backed up in Cloud Firestore: ${events.size} events/birthdays, $categoriesCount categories, and $templatesCount WhatsApp templates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Firebase Cloud Firestore Details",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• Project ID: gen-lang-client-0132174660",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Database ID: $databaseId",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• Path: users/$currentUid/events (${if (currentEmail.isNotBlank()) currentEmail else "Google Auth"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onVerifyCloudBackup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("verify_cloud_backup_button")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync & Backup Now")
                    }

                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Firestore Console URL", consoleUrl))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_console_url_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Console URL")
                    }
                }

                OutlinedButton(
                    onClick = { showDbInspector = !showDbInspector },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_db_inspector_button")
                ) {
                    Text(
                        if (showDbInspector) {
                            "Hide Live Firestore Documents (${events.size})"
                        } else {
                            "Inspect Live Firestore Database Documents (${events.size})"
                        }
                    )
                }

                if (showDbInspector) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                RoundedCornerShape(14.dp)
                            )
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
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "docId: ${ev.id.ifBlank { "(pending)" }} • ${ev.eventType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "title: \"${ev.title}\" | dateIso: ${ev.dateIso} ${ev.time24}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "category: ${ev.categoryName} (${ev.colorHex}) | isCompleted: ${ev.isCompleted} | phone: ${ev.contactPhone.ifBlank { "none" }}",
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

        // 3. Quick Access Home Screen Widget Preview & Refresh Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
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
                            text = "Home Screen Quick Widget",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    AssistChip(
                        onClick = onRefreshWidget,
                        label = { Text("Sync Widget") }
                    )
                }

                // Live Interactive Preview of the Home Screen Widget
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E213A), Color(0xFF141629))
                            )
                        )
                        .border(1.dp, Color(0xFF3A3F6B), RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✨ Momento Orbit Widget",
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

                        val upcoming3 = events.take(3)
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
                                    text = "$icon ${ev.dateIso} • ${ev.title} (${ev.time24})",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Dark Mode & Customizable Notification Settings Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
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
                        text = "Dark Mode & Notification Preferences",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = userPreferences.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Push Notifications for Birthdays & Events", style = MaterialTheme.typography.bodyMedium)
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
                    Text("Include WhatsApp Wish Shortcut in Alerts", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = userPreferences.whatsappAutoRemind,
                        onCheckedChange = onWhatsAppRemindToggle
                    )
                }

                OutlinedButton(
                    onClick = onTestPushNotification,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_push_notification_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Test Birthday Push & WhatsApp Alert Now")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out of Google Account")
                }
            }
        }
    }
}
