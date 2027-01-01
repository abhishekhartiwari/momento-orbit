package com.example.util

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.data.model.CalendarEvent
import com.example.data.model.EventType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone

object CalendarSyncHelper {

    fun hasCalendarPermissions(context: Context): Boolean {
        val readGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        val writeGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        return readGranted && writeGranted
    }

    suspend fun importDeviceCalendarEvents(context: Context, currentUserId: String): Result<List<CalendarEvent>> =
        withContext(Dispatchers.IO) {
            try {
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CALENDAR
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return@withContext Result.failure(SecurityException("Calendar read permission not granted."))
                }

                val nowMillis = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000) // From 30 days ago
                val oneYearAhead = System.currentTimeMillis() + (365L * 24 * 60 * 60 * 1000)

                val projection = arrayOf(
                    CalendarContract.Events._ID,
                    CalendarContract.Events.TITLE,
                    CalendarContract.Events.DESCRIPTION,
                    CalendarContract.Events.DTSTART,
                    CalendarContract.Events.ALL_DAY,
                    CalendarContract.Events.RRULE
                )

                val selection = "(${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?) AND ${CalendarContract.Events.DELETED} != 1"
                val selectionArgs = arrayOf(nowMillis.toString(), oneYearAhead.toString())

                val imported = mutableListOf<CalendarEvent>()
                val cursor = context.contentResolver.query(
                    CalendarContract.Events.CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    "${CalendarContract.Events.DTSTART} ASC"
                )

                cursor?.use { c ->
                    val titleIdx = c.getColumnIndex(CalendarContract.Events.TITLE)
                    val descIdx = c.getColumnIndex(CalendarContract.Events.DESCRIPTION)
                    val startIdx = c.getColumnIndex(CalendarContract.Events.DTSTART)
                    val rruleIdx = c.getColumnIndex(CalendarContract.Events.RRULE)

                    var count = 0
                    while (c.moveToNext() && count < 40) {
                        val rawTitle = if (titleIdx >= 0) c.getString(titleIdx).orEmpty() else ""
                        if (rawTitle.isBlank()) continue
                        val desc = if (descIdx >= 0) c.getString(descIdx).orEmpty() else ""
                        val dtStart = if (startIdx >= 0) c.getLong(startIdx) else System.currentTimeMillis()
                        val rrule = if (rruleIdx >= 0) c.getString(rruleIdx).orEmpty() else ""

                        val zoned = Instant.ofEpochMilli(dtStart).atZone(ZoneId.systemDefault())
                        val dateIso = zoned.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val time24 = String.format(java.util.Locale.US, "%02d:%02d", zoned.hour, zoned.minute)

                        val lowerTitle = rawTitle.lowercase()
                        val eventType = when {
                            lowerTitle.contains("birthday") || lowerTitle.contains("bday") -> EventType.BIRTHDAY
                            lowerTitle.contains("anniversary") -> EventType.ANNIVERSARY
                            else -> EventType.EVENT
                        }

                        imported.add(
                            CalendarEvent(
                                userId = currentUserId,
                                title = rawTitle.take(200),
                                dateIso = dateIso,
                                time24 = time24,
                                eventType = eventType.name,
                                categoryId = when (eventType) {
                                    EventType.BIRTHDAY -> "cat_birthday"
                                    EventType.ANNIVERSARY -> "cat_anniversary"
                                    else -> "cat_work"
                                },
                                categoryName = eventType.label,
                                colorHex = eventType.defaultColorHex,
                                notes = desc.take(500).ifBlank { "Synced from Google / Device Calendar" },
                                recurringYearly = rrule.contains("YEARLY", ignoreCase = true) ||
                                    eventType == EventType.BIRTHDAY ||
                                    eventType == EventType.ANNIVERSARY,
                                syncedToGoogleCalendar = true
                            )
                        )
                        count++
                    }
                }
                Result.success(imported)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun exportEventToDeviceCalendar(context: Context, event: CalendarEvent): Result<Boolean> =
        withContext(Dispatchers.IO) {
            try {
                if (!hasCalendarPermissions(context)) {
                    return@withContext Result.failure(SecurityException("Calendar permissions required for direct background sync."))
                }

                val calId = findPrimaryCalendarId(context)
                    ?: return@withContext Result.failure(IllegalStateException("No writable Google/Device Calendar account found on this device. Use 'Open in Google Calendar' instead."))

                val startMillis = parseStartMillis(event.dateIso, event.time24)
                val endMillis = startMillis + 60 * 60 * 1000L

                val values = ContentValues().apply {
                    put(CalendarContract.Events.DTSTART, startMillis)
                    put(CalendarContract.Events.DTEND, endMillis)
                    put(CalendarContract.Events.TITLE, event.title)
                    put(
                        CalendarContract.Events.DESCRIPTION,
                        buildString {
                            if (event.notes.isNotBlank()) appendLine(event.notes)
                            if (event.contactName.isNotBlank()) appendLine("Contact: ${event.contactName}")
                            append("Synced via Eventos")
                        }
                    )
                    put(CalendarContract.Events.CALENDAR_ID, calId)
                    put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                    if (event.recurringYearly) {
                        put(CalendarContract.Events.RRULE, "FREQ=YEARLY")
                    }
                }

                val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                if (uri != null) {
                    val eventIdLong = uri.lastPathSegment?.toLongOrNull()
                    if (eventIdLong != null) {
                        val reminderValues = ContentValues().apply {
                            put(CalendarContract.Reminders.MINUTES, (event.reminderDaysBefore * 24 * 60).coerceAtLeast(30))
                            put(CalendarContract.Reminders.EVENT_ID, eventIdLong)
                            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                        }
                        context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
                    }
                    Result.success(true)
                } else {
                    Result.failure(IllegalStateException("Calendar insert returned null URI."))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun launchGoogleCalendarInsertIntent(context: Context, event: CalendarEvent) {
        val startMillis = parseStartMillis(event.dateIso, event.time24)
        val endMillis = startMillis + 60 * 60 * 1000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            putExtra(CalendarContract.Events.TITLE, event.title)
            putExtra(
                CalendarContract.Events.DESCRIPTION,
                buildString {
                    if (event.notes.isNotBlank()) appendLine(event.notes)
                    if (event.contactName.isNotBlank()) appendLine("Celebrant: ${event.contactName}")
                    if (event.whatsappTemplate.isNotBlank()) appendLine("WhatsApp Wish: ${event.whatsappTemplate}")
                }
            )
            if (event.recurringYearly) {
                putExtra(CalendarContract.Events.RRULE, "FREQ=YEARLY")
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Ignore if no calendar app is installed on emulator
        }
    }

    private fun findPrimaryCalendarId(context: Context): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        val cursor = context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            "${CalendarContract.Calendars.VISIBLE} = 1",
            null,
            null
        )
        var fallbackId: Long? = null
        cursor?.use { c ->
            val idIdx = c.getColumnIndex(CalendarContract.Calendars._ID)
            val primaryIdx = c.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)
            while (c.moveToNext()) {
                val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                if (fallbackId == null) fallbackId = id
                val isPrimary = if (primaryIdx >= 0) c.getInt(primaryIdx) == 1 else false
                if (isPrimary) return id
            }
        }
        return fallbackId
    }

    private fun parseStartMillis(dateIso: String, time24: String): Long {
        return try {
            val localDate = LocalDate.parse(dateIso)
            val parts = time24.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            val ldt = LocalDateTime.of(localDate, LocalTime.of(hour, minute))
            ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}
