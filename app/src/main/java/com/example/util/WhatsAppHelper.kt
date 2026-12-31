package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.CalendarEvent
import com.example.data.model.DefaultCatalog

object WhatsAppHelper {

    fun sendWhatsAppWish(
        context: Context,
        phoneNumber: String,
        message: String
    ) {
        val cleanedPhone = phoneNumber.filter { it.isDigit() || it == '+' }
        val encodedMessage = Uri.encode(message)

        try {
            if (cleanedPhone.isNotBlank()) {
                val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanedPhone&text=$encodedMessage")
                val directIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(directIntent)
                return
            }
        } catch (_: Exception) {
            // Fall through to share intent
        }

        try {
            val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(whatsappIntent)
        } catch (_: Exception) {
            // Fallback to system share sheet so it works seamlessly on emulators without WhatsApp installed
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Send WhatsApp Wish / Reminder"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun sendWhatsAppSelfReminder(context: Context, event: CalendarEvent) {
        val person = event.contactName.ifBlank { event.title }
        val formattedWish = DefaultCatalog.formatTemplate(
            event.whatsappTemplate.ifBlank {
                "Happy ${event.categoryName}, $person! Wishing you a wonderful celebration!"
            },
            event
        )
        val reminderText = buildString {
            appendLine("🔔 *WishDay Calendar Reminder*")
            appendLine("📌 *${event.title}* (${event.categoryName})")
            appendLine("📅 Date: ${event.dateIso} at ${event.time24}")
            if (event.originYear > 0) {
                val currentYear = java.time.LocalDate.now().year
                val years = (currentYear - event.originYear).coerceAtLeast(1)
                appendLine("🎉 Milestone: Turning $years years!")
            }
            if (event.notes.isNotBlank()) {
                appendLine("📝 Note: ${event.notes}")
            }
            appendLine()
            appendLine("💬 *Ready-to-forward Wish:*")
            append(formattedWish)
        }
        sendWhatsAppWish(context, event.contactPhone, reminderText)
    }

    fun shareText(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            // Safe no-op on minimal environments
        }
    }
}
