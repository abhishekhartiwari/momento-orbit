package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.model.CalendarEvent
import com.example.data.model.DefaultCatalog
import com.example.receiver.EventReminderReceiver
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {

    fun scheduleReminderForEvent(context: Context, event: CalendarEvent) {
        EventReminderReceiver.ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val triggerMillis = computeNextTriggerMillis(event)
        if (triggerMillis <= System.currentTimeMillis()) return

        val wishMessage = DefaultCatalog.formatTemplate(
            event.whatsappTemplate.ifBlank {
                "Happy ${event.categoryName}, ${event.contactName.ifBlank { event.title }}! 🎉"
            },
            event
        )

        val notificationId = event.id.ifBlank { event.title }.hashCode()
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EventReminderReceiver.EXTRA_EVENT_TITLE, event.title)
            putExtra(EventReminderReceiver.EXTRA_EVENT_TYPE, event.eventType)
            putExtra(EventReminderReceiver.EXTRA_EVENT_DATE, "${event.dateIso} ${event.time24}")
            putExtra(EventReminderReceiver.EXTRA_CONTACT_PHONE, event.contactPhone)
            putExtra(EventReminderReceiver.EXTRA_WHATSAPP_MSG, wishMessage)
            putExtra(EventReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        } catch (_: SecurityException) {
            // Fallback if exact alarms are restricted
        }
    }

    fun triggerInstantNotificationPreview(context: Context, event: CalendarEvent) {
        val wishMessage = DefaultCatalog.formatTemplate(
            event.whatsappTemplate.ifBlank {
                "Happy ${event.categoryName}, ${event.contactName.ifBlank { event.title }}! 🎉"
            },
            event
        )
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EventReminderReceiver.EXTRA_EVENT_TITLE, event.title)
            putExtra(EventReminderReceiver.EXTRA_EVENT_TYPE, event.eventType)
            putExtra(EventReminderReceiver.EXTRA_EVENT_DATE, "${event.dateIso} at ${event.time24}")
            putExtra(EventReminderReceiver.EXTRA_CONTACT_PHONE, event.contactPhone)
            putExtra(EventReminderReceiver.EXTRA_WHATSAPP_MSG, wishMessage)
            putExtra(EventReminderReceiver.EXTRA_NOTIFICATION_ID, (System.currentTimeMillis() % 10000).toInt())
        }
        EventReminderReceiver().onReceive(context, intent)
    }

    private fun computeNextTriggerMillis(event: CalendarEvent): Long {
        return try {
            val baseDate = LocalDate.parse(event.dateIso)
            val today = LocalDate.now()
            val targetDate = if (event.recurringYearly) {
                var candidate = baseDate.withYear(today.year)
                if (candidate.isBefore(today)) {
                    candidate = candidate.plusYears(1)
                }
                candidate.minusDays(event.reminderDaysBefore.coerceAtLeast(0L))
            } else {
                baseDate.minusDays(event.reminderDaysBefore.coerceAtLeast(0L))
            }

            val parts = event.time24.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            LocalDateTime.of(targetDate, LocalTime.of(hour, minute))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis() + 60_000L
        }
    }
}
