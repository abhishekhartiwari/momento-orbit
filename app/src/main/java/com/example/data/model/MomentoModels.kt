package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val DATE_ISO_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
private val TIME_24_REGEX = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")

fun todayIso(): String = LocalDate.now().toString()

fun normalizeDateIso(raw: String, fallback: String = todayIso()): String {
    val trimmed = raw.trim()
    return if (DATE_ISO_REGEX.matches(trimmed)) {
        try {
            LocalDate.parse(trimmed).toString()
        } catch (_: Exception) {
            fallback
        }
    } else {
        fallback
    }
}

fun normalizeTime24(raw: String, fallback: String = "09:00"): String {
    val trimmed = raw.trim().take(5)
    return if (TIME_24_REGEX.matches(trimmed)) trimmed else fallback
}

fun computeDaysUntilNextOccurrence(
    dateIso: String,
    recurringYearly: Boolean,
    today: LocalDate = LocalDate.now()
): Long {
    return try {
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
        Long.MAX_VALUE
    }
}

fun computeNextOccurrenceDate(
    dateIso: String,
    recurringYearly: Boolean,
    today: LocalDate = LocalDate.now()
): LocalDate? {
    return try {
        val parsed = LocalDate.parse(dateIso)
        if (recurringYearly) {
            var next = parsed.withYear(today.year)
            if (next.isBefore(today)) next = next.plusYears(1)
            next
        } else {
            parsed
        }
    } catch (_: Exception) {
        null
    }
}

fun sortEventsByUpcoming(
    events: List<CalendarEvent>,
    today: LocalDate = LocalDate.now()
): List<CalendarEvent> {
    return events.sortedWith(
        compareBy<CalendarEvent>(
            {
                val d = computeDaysUntilNextOccurrence(it.dateIso, it.recurringYearly, today)
                if (d < 0L) 1 else 0 // upcoming & today first, past non-recurring after
            },
            {
                val d = computeDaysUntilNextOccurrence(it.dateIso, it.recurringYearly, today)
                if (d >= 0L) d else -d
            },
            { it.time24 }
        )
    )
}

fun filterUpcomingEvents(
    events: List<CalendarEvent>,
    today: LocalDate = LocalDate.now()
): List<CalendarEvent> {
    return sortEventsByUpcoming(events, today).filter { ev ->
        val d = computeDaysUntilNextOccurrence(ev.dateIso, ev.recurringYearly, today)
        d in 0L..Long.MAX_VALUE
    }
}

fun computeMilestoneLabel(
    event: CalendarEvent,
    referenceYear: Int = LocalDate.now().year
): String? {
    if (event.originYear <= 0L || referenceYear <= event.originYear) return null
    val years = referenceYear - event.originYear
    return when (EventType.fromString(event.eventType)) {
        EventType.BIRTHDAY -> "Turns $years"
        EventType.ANNIVERSARY -> "$years Yrs"
        else -> "$years Yrs"
    }
}

enum class CelebrationFilter(val label: String) {
    ALL("All"),
    BIRTHDAY("Birthdays"),
    ANNIVERSARY("Anniversaries"),
    EVENTS_AND_TASKS("Events & Tasks")
}

enum class EventType(val label: String, val defaultColorHex: String) {
    BIRTHDAY("Birthday", "#FF6B6B"),
    ANNIVERSARY("Anniversary", "#FFD166"),
    EVENT("Event", "#4ECDC4"),
    TASK("Daily Task", "#A78BFA");

    companion object {
        fun fromString(value: String): EventType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EVENT
        }
    }
}

enum class CalendarZoomMode(val label: String, val shortLabel: String) {
    YEAR_12("12 Months", "12M"),
    QUARTER_4("4 Months", "4M"),
    MONTH_1("1 Month", "1M"),
    DAY_DETAIL("Day Zoom", "Day")
}

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateIso: String = todayIso(), // YYYY-MM-DD
    val time24: String = "09:00", // HH:mm
    val eventType: String = EventType.EVENT.name,
    val categoryId: String = "cat_family",
    val categoryName: String = "Event",
    val colorHex: String = "#4ECDC4",
    val notes: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val whatsappTemplate: String = "",
    val whatsappReminderEnabled: Boolean = true,
    val reminderDaysBefore: Long = 1L,
    val recurringYearly: Boolean = false,
    @get:PropertyName("isCompleted")
    @PropertyName("isCompleted")
    val isCompleted: Boolean = false,
    val syncedToGoogleCalendar: Boolean = false,
    val originYear: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EventCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: String = "#4ECDC4",
    val iconName: String = "event",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val eventType: String = EventType.BIRTHDAY.name,
    val messageBody: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ParsedNaturalLanguageEvent(
    val title: String,
    val eventType: EventType,
    val dateIso: String,
    val time24: String,
    val contactName: String,
    val contactPhone: String,
    val categoryName: String,
    val colorHex: String,
    val notes: String,
    val whatsappTemplate: String,
    val recurringYearly: Boolean,
    val originYear: Int
)

object DefaultCatalog {
    val builtInCategories = listOf(
        EventCategory(id = "cat_birthday", name = "Birthday", colorHex = "#FF6B6B", iconName = "cake"),
        EventCategory(id = "cat_anniversary", name = "Anniversary", colorHex = "#FFD166", iconName = "favorite"),
        EventCategory(id = "cat_family", name = "Family & Friends", colorHex = "#4ECDC4", iconName = "groups"),
        EventCategory(id = "cat_work", name = "Work & Milestone", colorHex = "#60A5FA", iconName = "work"),
        EventCategory(id = "cat_festival", name = "Festival & Holiday", colorHex = "#F472B6", iconName = "celebration"),
        EventCategory(id = "cat_task", name = "Daily Task", colorHex = "#A78BFA", iconName = "task_alt")
    )

    val builtInTemplates = listOf(
        MessageTemplate(
            id = "tpl_bday_warm",
            title = "Heartfelt Birthday Wish",
            eventType = EventType.BIRTHDAY.name,
            messageBody = "Happy Birthday, {name}! 🎂✨ Wishing you a year filled with joy, good health, and unforgettable moments! Have a fantastic celebration today!"
        ),
        MessageTemplate(
            id = "tpl_bday_fun",
            title = "Fun & Playful Birthday",
            eventType = EventType.BIRTHDAY.name,
            messageBody = "Hey {name}! 🎉 Another orbit around the sun complete! Hope your birthday is packed with cake, laughter, and zero stress!"
        ),
        MessageTemplate(
            id = "tpl_anniv_classic",
            title = "Golden Anniversary Wish",
            eventType = EventType.ANNIVERSARY.name,
            messageBody = "Happy Anniversary, {name}! 💍🥂 Wishing you endless love, warmth, and many more wonderful years of togetherness!"
        ),
        MessageTemplate(
            id = "tpl_event_reminder",
            title = "Event & Gathering Reminder",
            eventType = EventType.EVENT.name,
            messageBody = "Hi {name}! 📅 Just a quick reminder about \"{event}\" scheduled for {date} at {time}. Looking forward to catching up!"
        ),
        MessageTemplate(
            id = "tpl_self_bday_alert",
            title = "WhatsApp Birthday Reminder Alert",
            eventType = EventType.BIRTHDAY.name,
            messageBody = "🔔 *WishDay Calendar Reminder*: Today is *{name}*'s Birthday ({date})! Don't forget to send your wishes or call them!"
        )
    )

    fun resolveCategoryForType(
        eventType: EventType,
        categoryName: String,
        availableCategories: List<EventCategory> = builtInCategories
    ): EventCategory {
        return availableCategories.firstOrNull {
            it.name.equals(categoryName, ignoreCase = true)
        } ?: availableCategories.firstOrNull {
            it.name.contains(eventType.label, ignoreCase = true)
        } ?: when (eventType) {
            EventType.BIRTHDAY -> builtInCategories[0]
            EventType.ANNIVERSARY -> builtInCategories[1]
            EventType.EVENT -> builtInCategories[2]
            EventType.TASK -> builtInCategories[5]
        }
    }

    fun formatTemplate(templateBody: String, event: CalendarEvent): String {
        val targetName = event.contactName.ifBlank {
            event.title.replace("'s Birthday", "", ignoreCase = true)
                .replace("Birthday", "", ignoreCase = true)
                .replace("Anniversary", "", ignoreCase = true)
                .trim()
                .ifBlank { "Friend" }
        }
        return templateBody
            .replace("{name}", targetName)
            .replace("{event}", event.title)
            .replace("{date}", event.dateIso)
            .replace("{time}", event.time24)
    }

    fun buildJsonBackup(
        events: List<CalendarEvent>,
        categories: List<EventCategory>,
        templates: List<MessageTemplate>
    ): String {
        val root = JSONObject()
        root.put("app", "WishDay Calendar")
        root.put("exportedOn", todayIso())

        val eventsArray = JSONArray()
        events.forEach { ev ->
            eventsArray.put(
                JSONObject().apply {
                    put("title", ev.title)
                    put("dateIso", ev.dateIso)
                    put("time24", ev.time24)
                    put("eventType", ev.eventType)
                    put("categoryName", ev.categoryName)
                    put("colorHex", ev.colorHex)
                    put("contactName", ev.contactName)
                    put("contactPhone", ev.contactPhone)
                    put("notes", ev.notes)
                    put("whatsappTemplate", ev.whatsappTemplate)
                    put("recurringYearly", ev.recurringYearly)
                    put("reminderDaysBefore", ev.reminderDaysBefore)
                    put("originYear", ev.originYear)
                    put("isCompleted", ev.isCompleted)
                }
            )
        }
        root.put("events", eventsArray)

        val customCats = JSONArray()
        categories.filterNot { it.id.startsWith("cat_") }.forEach { cat ->
            customCats.put(
                JSONObject().apply {
                    put("name", cat.name)
                    put("colorHex", cat.colorHex)
                }
            )
        }
        root.put("customCategories", customCats)

        val customTemplates = JSONArray()
        templates.filterNot { it.id.startsWith("tpl_") }.forEach { tpl ->
            customTemplates.put(
                JSONObject().apply {
                    put("title", tpl.title)
                    put("eventType", tpl.eventType)
                    put("messageBody", tpl.messageBody)
                }
            )
        }
        root.put("customTemplates", customTemplates)
        return root.toString(2)
    }
}
