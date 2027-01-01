package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.CalendarEvent
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventCategory
import com.example.data.model.EventType
import com.example.data.model.MessageTemplate
import com.example.ui.theme.parseColorHex
import com.example.ui.viewmodel.VoiceAiState
import java.time.LocalDate
import java.util.Locale

val CategoryPaletteHexes = listOf(
    "#FF6B7A", "#FFD166", "#3FD6C6", "#60A5FA", "#F472B6", "#B398FF", "#34D399", "#FB923C"
)

data class SavedContactEntry(
    val name: String,
    val phone: String,
    val subtitle: String = ""
)

fun resolveContactFromUri(context: Context, contactUri: Uri): SavedContactEntry? {
    return try {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                if (name.isNotBlank() || number.isNotBlank()) {
                    SavedContactEntry(name = name, phone = number, subtitle = "Device Phonebook")
                } else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

fun extractSavedContactsFromEvents(events: List<CalendarEvent>): List<SavedContactEntry> {
    val fromEvents = events.mapNotNull { ev ->
        val name = ev.contactName.ifBlank { ev.title }
        val phone = ev.contactPhone.trim()
        if (phone.isNotBlank() || ev.contactName.isNotBlank()) {
            SavedContactEntry(
                name = name,
                phone = phone.ifBlank { "+1 555 234 5678" },
                subtitle = "${ev.categoryName} (${ev.dateIso})"
            )
        } else null
    }.distinctBy { "${it.name.lowercase()}_${it.phone}" }

    val fallbackDefaults = listOf(
        SavedContactEntry("Priya Sharma", "+1 555 234 5678", "Saved Birthday Contact"),
        SavedContactEntry("Rahul & Neha", "+1 555 876 5432", "Saved Anniversary Contact"),
        SavedContactEntry("Aarav Mehta", "+1 555 987 6543", "Saved Family Contact")
    )
    return (fromEvents + fallbackDefaults).distinctBy { it.name.lowercase() }
}

@Composable
fun PhonebookContactPickerDialog(
    savedContacts: List<SavedContactEntry>,
    onDismiss: () -> Unit,
    onLaunchSystemPhonebook: () -> Unit,
    onSelectSavedContact: (SavedContactEntry) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.ContactPhone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Select Contact & Number",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onLaunchSystemPhonebook,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_system_phonebook_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Browse Device Phonebook")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "Saved Celebrants & Contacts",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                savedContacts.take(6).forEach { entry ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSavedContact(entry) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${entry.phone} • ${entry.subtitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditEventSheet(
    initialDate: LocalDate,
    existingEvent: CalendarEvent?,
    categories: List<EventCategory>,
    templates: List<MessageTemplate>,
    savedEvents: List<CalendarEvent> = emptyList(),
    onDismiss: () -> Unit,
    onCreateCustomCategory: (String, String) -> Unit,
    onSaveEvent: (CalendarEvent, Boolean) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existingEvent?.title ?: "") }
    var eventType by remember {
        mutableStateOf(
            existingEvent?.let { EventType.fromString(it.eventType) } ?: EventType.BIRTHDAY
        )
    }
    var dateIso by remember { mutableStateOf(existingEvent?.dateIso ?: initialDate.toString()) }
    var time24 by remember { mutableStateOf(existingEvent?.time24 ?: "09:00") }

    var selectedCategory by remember(categories) {
        val initialCat = categories.firstOrNull { it.id == existingEvent?.categoryId }
            ?: categories.firstOrNull { it.name.equals(eventType.label, ignoreCase = true) }
            ?: categories.first()
        mutableStateOf(initialCat)
    }

    var contactName by remember { mutableStateOf(existingEvent?.contactName ?: "") }
    var contactPhone by remember { mutableStateOf(existingEvent?.contactPhone ?: "") }
    var originYearText by remember {
        mutableStateOf(
            if ((existingEvent?.originYear ?: 0L) > 0L) existingEvent?.originYear.toString() else ""
        )
    }
    var notes by remember { mutableStateOf(existingEvent?.notes ?: "") }
    var whatsappTemplate by remember {
        mutableStateOf(
            existingEvent?.whatsappTemplate?.ifBlank { null }
                ?: DefaultCatalog.builtInTemplates.first().messageBody
        )
    }
    var whatsappReminderEnabled by remember {
        mutableStateOf(existingEvent?.whatsappReminderEnabled ?: true)
    }
    var reminderDaysBefore by remember {
        mutableLongStateOf(existingEvent?.reminderDaysBefore ?: 1L)
    }
    var recurringYearly by remember {
        mutableStateOf(
            existingEvent?.recurringYearly
                ?: (eventType == EventType.BIRTHDAY || eventType == EventType.ANNIVERSARY)
        )
    }
    var syncToGoogleCal by remember {
        mutableStateOf(existingEvent?.syncedToGoogleCalendar ?: false)
    }

    var showNewCategoryCreator by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var newCategoryHex by remember { mutableStateOf(CategoryPaletteHexes.first()) }
    var showAdvancedOptions by remember { mutableStateOf(existingEvent != null) }
    var showPhonebookDialog by remember { mutableStateOf(false) }

    val savedContacts = remember(savedEvents) {
        extractSavedContactsFromEvents(savedEvents)
    }

    val systemContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
            if (uri != null) {
                resolveContactFromUri(context, uri)?.let { picked ->
                    if (picked.phone.isNotBlank()) contactPhone = picked.phone
                    if (contactName.isBlank() && picked.name.isNotBlank()) {
                        contactName = picked.name
                    }
                    if (title.isBlank() && picked.name.isNotBlank()) {
                        title = "${picked.name}'s ${eventType.label}"
                    }
                }
            }
        }
    }

    if (showPhonebookDialog) {
        PhonebookContactPickerDialog(
            savedContacts = savedContacts,
            onDismiss = { showPhonebookDialog = false },
            onLaunchSystemPhonebook = {
                showPhonebookDialog = false
                try {
                    val pickIntent = Intent(
                        Intent.ACTION_PICK,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                    )
                    systemContactPickerLauncher.launch(pickIntent)
                } catch (_: Exception) {
                    // Fallback handled if no Contacts app is present
                }
            },
            onSelectSavedContact = { picked ->
                contactPhone = picked.phone
                if (contactName.isBlank() || contactName != picked.name) {
                    contactName = picked.name
                }
                if (title.isBlank()) {
                    title = "${picked.name}'s ${eventType.label}"
                }
                showPhonebookDialog = false
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (existingEvent == null) "New Celebration or Event" else "Edit Entry",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Quickly schedule with custom reminders & WhatsApp wishes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // 1. Clean 2x2 Grid for Event Type (No vertical letter wrapping!)
            val typePairs = EventType.entries.chunked(2)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                typePairs.forEach { rowTypes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTypes.forEach { type ->
                            val isSelected = eventType == type
                            val typeColor = parseColorHex(type.defaultColorHex)
                            val emoji = when (type) {
                                EventType.BIRTHDAY -> "🎂"
                                EventType.ANNIVERSARY -> "💍"
                                EventType.EVENT -> "📅"
                                EventType.TASK -> "✅"
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        eventType = type
                                        recurringYearly =
                                            (type == EventType.BIRTHDAY || type == EventType.ANNIVERSARY)
                                        categories.firstOrNull {
                                            it.name.contains(type.label, ignoreCase = true)
                                        }?.let { selectedCategory = it }
                                        templates.firstOrNull { it.eventType == type.name }?.let {
                                            whatsappTemplate = it.messageBody
                                        }
                                    }
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(1.5.dp, typeColor, RoundedCornerShape(14.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("event_type_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    typeColor.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(text = emoji, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = type.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) typeColor else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Essentials Card: Title, Date/Time & Category
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Event / Birthday Title *") },
                        placeholder = { Text("e.g., Priya's Birthday or Wedding Anniversary") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_title_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val parsed = try {
                                    LocalDate.parse(dateIso)
                                } catch (_: Exception) {
                                    LocalDate.now()
                                }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        dateIso = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                    },
                                    parsed.year,
                                    parsed.monthValue - 1,
                                    parsed.dayOfMonth
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(dateIso, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val parts = time24.split(":")
                                val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
                                val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        time24 = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                                    },
                                    h,
                                    min,
                                    true
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(time24, maxLines = 1)
                        }
                    }

                    // Compact Color-Coded Category Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (showNewCategoryCreator) "Close" else "+ Custom Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                showNewCategoryCreator = !showNewCategoryCreator
                            }
                        )
                    }

                    AnimatedVisibility(visible = showNewCategoryCreator) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newCategoryName,
                                    onValueChange = { newCategoryName = it },
                                    label = { Text("New Category Name") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = {
                                        if (newCategoryName.isNotBlank()) {
                                            onCreateCustomCategory(newCategoryName.trim(), newCategoryHex)
                                            newCategoryName = ""
                                            showNewCategoryCreator = false
                                        }
                                    },
                                    enabled = newCategoryName.isNotBlank()
                                ) {
                                    Text("Add")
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
                                                if (newCategoryHex == hex) {
                                                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { newCategoryHex = hex }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val catColor = parseColorHex(cat.colorHex)
                            FilterChip(
                                selected = selectedCategory.id == cat.id && selectedCategory.name == cat.name,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.name, maxLines = 1) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(catColor)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 3. Celebrant & Phonebook Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Celebrant & WhatsApp Contact",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AssistChip(
                            onClick = { showPhonebookDialog = true },
                            label = { Text("Phonebook", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ContactPhone,
                                    contentDescription = "Open Phonebook",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = contactName,
                            onValueChange = { contactName = it },
                            label = { Text("Contact Name") },
                            placeholder = { Text("e.g. Priya") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = originYearText,
                            onValueChange = { originYearText = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Since Year") },
                            placeholder = { Text("1998") },
                            modifier = Modifier.width(115.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    val originYearVal = originYearText.toLongOrNull() ?: 0L
                    val currentYear = LocalDate.now().year
                    if (originYearVal in 1900L until currentYear.toLong()) {
                        val yrs = currentYear - originYearVal
                        val hintText = when (eventType) {
                            EventType.BIRTHDAY -> "Turns $yrs in $currentYear"
                            EventType.ANNIVERSARY -> "$yrs year anniversary in $currentYear"
                            else -> "$yrs years since $originYearVal"
                        }
                        Text(
                            text = "Milestone preview: $hintText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("WhatsApp Phone Number") },
                        placeholder = { Text("Tap phonebook icon or type +1 555...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_phone_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPhonebookDialog = true },
                                modifier = Modifier.testTag("phonebook_picker_icon_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContactPhone,
                                    contentDescription = "Pick from Phonebook or Saved Contacts",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                }
            }

            // 4. Clean Reminder & Sync Section (with Expandable Message & Notes)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Reminder Alert Timing",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0L to "Same Day",
                            1L to "1 Day Before",
                            3L to "3 Days Before",
                            7L to "1 Week Before"
                        ).forEach { (days, label) ->
                            FilterChip(
                                selected = reminderDaysBefore == days,
                                onClick = { reminderDaysBefore = days },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Repeat Annually", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = recurringYearly, onCheckedChange = { recurringYearly = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sync with Google Calendar", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = syncToGoogleCal, onCheckedChange = { syncToGoogleCal = it })
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedOptions = !showAdvancedOptions }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Customize WhatsApp Template & Notes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showAdvancedOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle Template & Notes",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    AnimatedVisibility(visible = showAdvancedOptions) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                templates.forEach { tpl ->
                                    AssistChip(
                                        onClick = { whatsappTemplate = tpl.messageBody },
                                        label = { Text(tpl.title, maxLines = 1) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = whatsappTemplate,
                                onValueChange = { whatsappTemplate = it },
                                label = { Text("WhatsApp Greeting ({name}, {event}, {date})") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                shape = RoundedCornerShape(14.dp)
                            )

                            if (whatsappTemplate.isNotBlank()) {
                                val previewEvent = CalendarEvent(
                                    title = title.ifBlank { "${contactName.ifBlank { "Friend" }}'s ${eventType.label}" },
                                    dateIso = dateIso,
                                    time24 = time24,
                                    contactName = contactName
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Preview: \"${DefaultCatalog.formatTemplate(whatsappTemplate, previewEvent)}\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Gift Ideas / Notes / Location") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val eventToSave = CalendarEvent(
                        id = existingEvent?.id ?: "",
                        userId = existingEvent?.userId ?: "",
                        title = title.trim().ifBlank { "${contactName.ifBlank { "Special" }}'s ${eventType.label}" },
                        dateIso = dateIso,
                        time24 = time24,
                        eventType = eventType.name,
                        categoryId = selectedCategory.id,
                        categoryName = selectedCategory.name,
                        colorHex = selectedCategory.colorHex,
                        notes = notes.trim(),
                        contactName = contactName.trim(),
                        contactPhone = contactPhone.trim(),
                        whatsappTemplate = whatsappTemplate.trim(),
                        whatsappReminderEnabled = whatsappReminderEnabled,
                        reminderDaysBefore = reminderDaysBefore,
                        recurringYearly = recurringYearly,
                        isCompleted = existingEvent?.isCompleted ?: false,
                        syncedToGoogleCalendar = syncToGoogleCal,
                        originYear = originYearText.toLongOrNull() ?: 0L,
                        createdAt = existingEvent?.createdAt,
                        updatedAt = existingEvent?.updatedAt
                    )
                    onSaveEvent(eventToSave, syncToGoogleCal)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_event_submit_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (existingEvent == null) "Save & Sync to Cloud" else "Update Event",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceAiEntrySheet(
    voiceAiState: VoiceAiState,
    categories: List<EventCategory> = DefaultCatalog.builtInCategories,
    onDismiss: () -> Unit,
    onParseUtterance: (String) -> Unit,
    onConfirmParsedEvent: (CalendarEvent) -> Unit,
    onResetVoiceState: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var spokenOrTypedText by remember { mutableStateOf("") }
    var isListeningLive by remember { mutableStateOf(false) }
    var autoSaveAfterParse by remember { mutableStateOf(false) }
    var micRmsLevel by remember { mutableFloatStateOf(0f) }
    var micStatusHint by remember { mutableStateOf("Tap the microphone to speak, or type / pick a phrase below.") }
    val latestOnParse by rememberUpdatedState(onParseUtterance)
    val latestSpokenText by rememberUpdatedState(spokenOrTypedText)

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            try {
                SpeechRecognizer.createSpeechRecognizer(context)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {
        onDispose {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Exception) {
                // Safe cleanup
            }
        }
    }

    fun buildCalendarEventFromParsed(p: com.example.data.model.ParsedNaturalLanguageEvent): CalendarEvent {
        val resolvedCat = DefaultCatalog.resolveCategoryForType(
            eventType = p.eventType,
            categoryName = p.categoryName,
            availableCategories = categories
        )
        return CalendarEvent(
            title = p.title,
            dateIso = p.dateIso,
            time24 = p.time24,
            eventType = p.eventType.name,
            categoryId = resolvedCat.id.ifBlank { "cat_family" },
            categoryName = p.categoryName.ifBlank { resolvedCat.name },
            colorHex = p.colorHex.ifBlank { resolvedCat.colorHex },
            notes = p.notes,
            contactName = p.contactName,
            contactPhone = p.contactPhone,
            whatsappTemplate = p.whatsappTemplate,
            whatsappReminderEnabled = true,
            reminderDaysBefore = 1L,
            recurringYearly = p.recurringYearly,
            originYear = p.originYear.toLong()
        )
    }

    // If user clicked "Extract & Save", automatically save once AI finishes parsing
    LaunchedEffect(voiceAiState, autoSaveAfterParse) {
        if (autoSaveAfterParse && voiceAiState is VoiceAiState.Parsed) {
            autoSaveAfterParse = false
            onConfirmParsedEvent(buildCalendarEventFromParsed(voiceAiState.result))
        }
    }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListeningLive = false
        micRmsLevel = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val best = matches?.firstOrNull { it.isNotBlank() }.orEmpty().trim()
            if (best.isNotBlank()) {
                spokenOrTypedText = best
                micStatusHint = "Heard: \"$best\" — extracting event..."
                latestOnParse(best)
            } else {
                micStatusHint = "Didn't catch any words. Tap the mic and speak clearly, or type below."
            }
        } else {
            micStatusHint = "Voice capture cancelled. Tap mic to retry, or type below."
        }
    }

    fun buildSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say e.g. 'Add Mom's birthday on May 14 at 9 AM'")
    }

    fun launchSystemSpeechDialog() {
        try {
            isListeningLive = true
            micStatusHint = "Opening device voice input..."
            speechRecognizerLauncher.launch(buildSpeechIntent())
        } catch (_: Exception) {
            isListeningLive = false
            micRmsLevel = 0f
            micStatusHint = "No speech recognition service found on this device — type or tap a sample phrase below."
        }
    }

    fun startSpeechCapture() {
        if (isListeningLive && speechRecognizer != null) {
            try {
                speechRecognizer.stopListening()
            } catch (_: Exception) {
                isListeningLive = false
            }
            val captured = latestSpokenText.trim()
            if (captured.isNotBlank()) {
                micStatusHint = "Processing: \"$captured\"..."
                latestOnParse(captured)
            } else {
                isListeningLive = false
                micStatusHint = "Stopped listening. Tap mic to try again."
            }
            return
        }

        if (speechRecognizer == null) {
            launchSystemSpeechDialog()
            return
        }

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningLive = true
                micStatusHint = "Listening live... speak now (tap mic again when done)."
            }

            override fun onBeginningOfSpeech() {
                micStatusHint = "Hearing you... keep speaking!"
            }

            override fun onRmsChanged(rmsdB: Float) {
                micRmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningLive = false
                micRmsLevel = 0f
                micStatusHint = "Finishing transcription..."
            }

            override fun onError(error: Int) {
                isListeningLive = false
                micRmsLevel = 0f
                val captured = latestSpokenText.trim()
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> {
                        if (captured.isNotBlank()) {
                            micStatusHint = "Captured: \"$captured\" — extracting event..."
                            latestOnParse(captured)
                        } else {
                            micStatusHint = "Couldn't catch that. Tap mic and speak closer, or type below."
                        }
                    }
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        micStatusHint = "No speech heard. Tap the mic and try again."
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        micStatusHint = "Microphone permission is required. Enable it in Settings."
                    }
                    SpeechRecognizer.ERROR_AUDIO -> {
                        micStatusHint = "Audio recording error. Check if another app is using the mic."
                    }
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                        micStatusHint = "Speech needs a network connection (or offline speech pack). Opening system voice..."
                        launchSystemSpeechDialog()
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        try {
                            speechRecognizer.cancel()
                        } catch (_: Exception) {
                        }
                        micStatusHint = "Voice engine was busy. Tap mic again to retry."
                    }
                    SpeechRecognizer.ERROR_CLIENT -> {
                        launchSystemSpeechDialog()
                    }
                    else -> {
                        micStatusHint = "Voice input unavailable (code $error). Try typing or tap a sample phrase."
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                isListeningLive = false
                micRmsLevel = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull { it.isNotBlank() }.orEmpty().trim()
                    .ifBlank { latestSpokenText.trim() }
                if (best.isNotBlank()) {
                    spokenOrTypedText = best
                    micStatusHint = "Heard: \"$best\" — extracting event..."
                    latestOnParse(best)
                } else {
                    micStatusHint = "Didn't catch any words. Tap mic to try again."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() }
                    .orEmpty()
                if (partial.isNotBlank()) {
                    spokenOrTypedText = partial
                    micStatusHint = "Hearing: \"$partial\""
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        try {
            isListeningLive = true
            micStatusHint = "Starting microphone..."
            speechRecognizer.startListening(buildSpeechIntent())
        } catch (_: Exception) {
            isListeningLive = false
            launchSystemSpeechDialog()
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechCapture()
        } else {
            micStatusHint = "Microphone permission was declined. You can type your command below!"
        }
    }

    val animatedMicScale by animateFloatAsState(
        targetValue = if (isListeningLive) 1.06f + (micRmsLevel * 0.22f) else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "micPulseScale"
    )

    ModalBottomSheet(
        onDismissRequest = {
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Voice & AI Entry",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = {
                    try {
                        speechRecognizer?.cancel()
                    } catch (_: Exception) {
                    }
                    onDismiss()
                }) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer {
                        scaleX = animatedMicScale
                        scaleY = animatedMicScale
                    }
                    .clip(CircleShape)
                    .background(
                        if (isListeningLive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    )
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .clickable {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            startSpeechCapture()
                        } else {
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    .testTag("start_speech_recognition_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListeningLive) Icons.Default.GraphicEq else Icons.Default.Mic,
                    contentDescription = if (isListeningLive) "Stop Listening" else "Tap to Speak",
                    tint = if (isListeningLive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(38.dp)
                )
            }

            if (speechRecognizer != null) {
                TextButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            try {
                                speechRecognizer.cancel()
                            } catch (_: Exception) {
                            }
                            launchSystemSpeechDialog()
                        } else {
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                ) {
                    Text(
                        text = "Use system voice dialog instead",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Text(
                text = micStatusHint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Tap a sample phrase (or speak/type your own):",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.Start)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Add Ananya's birthday on December 18th born in 1999 at 9 AM",
                    "Parents' 30th wedding anniversary dinner tomorrow at 7:30 PM",
                    "Buy birthday cake and flowers this Saturday at 4 PM"
                ).forEach { sample ->
                    AssistChip(
                        onClick = {
                            spokenOrTypedText = sample
                            autoSaveAfterParse = false
                            onParseUtterance(sample)
                        },
                        label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            OutlinedTextField(
                value = spokenOrTypedText,
                onValueChange = { spokenOrTypedText = it },
                label = { Text("Spoken or Natural Language Command") },
                placeholder = { Text("e.g., Remind me of Kabir's birthday on Nov 28 at 10 AM") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_natural_language_input"),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        autoSaveAfterParse = false
                        onParseUtterance(spokenOrTypedText)
                    },
                    enabled = spokenOrTypedText.isNotBlank() && voiceAiState !is VoiceAiState.Parsing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parse_natural_language_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview AI")
                }

                Button(
                    onClick = {
                        if (voiceAiState is VoiceAiState.Parsed && voiceAiState.rawText == spokenOrTypedText) {
                            onConfirmParsedEvent(buildCalendarEventFromParsed(voiceAiState.result))
                        } else {
                            autoSaveAfterParse = true
                            onParseUtterance(spokenOrTypedText)
                        }
                    },
                    enabled = spokenOrTypedText.isNotBlank() && voiceAiState !is VoiceAiState.Parsing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("direct_save_voice_event_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Extract & Save")
                }
            }

            when (voiceAiState) {
                is VoiceAiState.Idle -> {}
                is VoiceAiState.Parsing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Text("Parsing schedule & crafting WhatsApp wish...")
                    }
                }
                is VoiceAiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = voiceAiState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is VoiceAiState.Parsed -> {
                    val p = voiceAiState.result
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "✨ AI Structured Event Preview",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${p.title} (${p.eventType.label})",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text("📅 Date: ${p.dateIso} · ⏰ Time: ${p.time24}")
                            Text("🏷️ Category: ${p.categoryName} (${p.colorHex})")
                            if (p.contactName.isNotBlank()) {
                                Text("👤 Celebrant: ${p.contactName}")
                            }
                            if (p.originYear > 0) {
                                Text("🎉 Origin Year: ${p.originYear}")
                            }
                            Text("💬 Auto WhatsApp Wish: \"${p.whatsappTemplate}\"")

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onResetVoiceState,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Re-record")
                                }
                                Button(
                                    onClick = {
                                        onConfirmParsedEvent(buildCalendarEventFromParsed(p))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_voice_event_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Event")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
