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

    fun scheduleReminderForEvent(
        context: Context,
        event: CalendarEvent,
        includeWhatsAppAction: Boolean = true
    ) {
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
            putExtra(EventReminderReceiver.EXTRA_INCLUDE_WHATSAPP_ACTION, includeWhatsAppAction)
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

    fun cancelReminderForEvent(context: Context, eventIdOrTitle: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notificationId = eventIdOrTitle.hashCode()
        val intent = Intent(context, EventReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun triggerInstantNotificationPreview(
        context: Context,
        event: CalendarEvent,
        includeWhatsAppAction: Boolean = true
    ) {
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
            putExtra(EventReminderReceiver.EXTRA_INCLUDE_WHATSAPP_ACTION, includeWhatsAppAction)
        }
        EventReminderReceiver().onReceive(context, intent)
    }

    private fun computeNextTriggerMillis(event: CalendarEvent): Long {
        return try {
            val baseDate = LocalDate.parse(event.dateIso)
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val parts = event.time24.split(":")
            val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            val eventTime = LocalTime.of(hour, minute)
            val daysBefore = event.reminderDaysBefore.coerceAtLeast(0L)

            val targetDateTime = if (event.recurringYearly) {
                var candidateEventDate = baseDate.withYear(today.year)
                var candidateTrigger = LocalDateTime.of(candidateEventDate.minusDays(daysBefore), eventTime)
                if (!candidateTrigger.isAfter(now)) {
                    candidateEventDate = candidateEventDate.plusYears(1)
                    candidateTrigger = LocalDateTime.of(candidateEventDate.minusDays(daysBefore), eventTime)
                }
                candidateTrigger
            } else {
                LocalDateTime.of(baseDate.minusDays(daysBefore), eventTime)
            }

            targetDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis() + 60_000L
        }
    }
}
