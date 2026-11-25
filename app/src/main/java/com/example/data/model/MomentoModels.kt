package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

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
    val dateIso: String = "2026-11-13", // YYYY-MM-DD
    val time24: String = "09:00", // HH:mm
    val eventType: String = EventType.EVENT.name,
    val categoryId: String = "cat_event",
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
            messageBody = "🔔 *Momento Orbit Reminder*: Today is *{name}*'s Birthday ({date})! Don't forget to send your wishes or call them!"
        )
    )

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
}
