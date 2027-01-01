package com.example.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class EventReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_EVENT_TITLE) ?: "Upcoming Celebration"
        val eventType = intent.getStringExtra(EXTRA_EVENT_TYPE) ?: "BIRTHDAY"
        val dateIso = intent.getStringExtra(EXTRA_EVENT_DATE) ?: ""
        val contactPhone = intent.getStringExtra(EXTRA_CONTACT_PHONE).orEmpty()
        val whatsappMessage = intent.getStringExtra(EXTRA_WHATSAPP_MSG)
            ?: "Happy $eventType! Wishing you a wonderful day!"
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 1001)
        val includeWhatsAppAction = intent.getBooleanExtra(EXTRA_INCLUDE_WHATSAPP_ACTION, true)

        ensureNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanedPhone = contactPhone.filter { it.isDigit() || it == '+' }
        val encodedMsg = Uri.encode(whatsappMessage)
        val waUri = if (cleanedPhone.isNotBlank()) {
            Uri.parse("https://api.whatsapp.com/send?phone=$cleanedPhone&text=$encodedMsg")
        } else {
            Uri.parse("https://api.whatsapp.com/send?text=$encodedMsg")
        }
        val whatsappIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val whatsappPendingIntent = PendingIntent.getActivity(
            context,
            notificationId + 5000,
            whatsappIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val emojiPrefix = when (eventType) {
            "BIRTHDAY" -> "🎂 Birthday Alert:"
            "ANNIVERSARY" -> "💍 Anniversary Alert:"
            "TASK" -> "✅ Daily Task:"
            else -> "📅 Event Reminder:"
        }

        val contentText = if (includeWhatsAppAction) {
            "Scheduled for $dateIso • Tap to send WhatsApp wish!"
        } else {
            "Scheduled for $dateIso"
        }

        val bigText = if (includeWhatsAppAction) {
            "$emojiPrefix $title ($dateIso)\n💬 WhatsApp Wish ready: \"$whatsappMessage\""
        } else {
            "$emojiPrefix $title ($dateIso)"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$emojiPrefix $title")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)

        if (includeWhatsAppAction) {
            builder.addAction(
                android.R.drawable.ic_menu_send,
                "Send on WhatsApp",
                whatsappPendingIntent
            )
        }

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    companion object {
        const val CHANNEL_ID = "momento_orbit_reminders"
        const val EXTRA_EVENT_TITLE = "extra_event_title"
        const val EXTRA_EVENT_TYPE = "extra_event_type"
        const val EXTRA_EVENT_DATE = "extra_event_date"
        const val EXTRA_CONTACT_PHONE = "extra_contact_phone"
        const val EXTRA_WHATSAPP_MSG = "extra_whatsapp_msg"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_INCLUDE_WHATSAPP_ACTION = "extra_include_whatsapp_action"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Birthdays, Anniversaries & WhatsApp Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Customizable push notifications and WhatsApp wish shortcuts for your events."
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }
    }
}
