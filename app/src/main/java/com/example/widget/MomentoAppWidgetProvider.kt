package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.CalendarEvent

class MomentoAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidgetView(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val PREFS_NAME = "momento_widget_cache"
        private const val KEY_LINE_1 = "line_1"
        private const val KEY_LINE_2 = "line_2"
        private const val KEY_LINE_3 = "line_3"

        const val EXTRA_WIDGET_ACTION = "extra_widget_action"
        const val ACTION_OPEN_ADD = "action_open_add"
        const val ACTION_OPEN_VOICE = "action_open_voice"

        fun pushEventsToWidget(context: Context, upcomingEvents: List<CalendarEvent>) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lines = upcomingEvents.take(3).map { ev ->
                val icon = when (ev.eventType) {
                    "BIRTHDAY" -> "🎂"
                    "ANNIVERSARY" -> "💍"
                    "TASK" -> "✅"
                    else -> "📅"
                }
                "$icon ${ev.dateIso} • ${ev.title} (${ev.time24})"
            }
            prefs.edit()
                .putString(KEY_LINE_1, lines.getOrNull(0) ?: "🎂 No upcoming events — Tap ＋ to add!")
                .putString(KEY_LINE_2, lines.getOrNull(1) ?: "🎙️ Use voice natural language entry anytime")
                .putString(KEY_LINE_3, lines.getOrNull(2) ?: "☁️ Cloud backup & WhatsApp wishes active")
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MomentoAppWidgetProvider::class.java))
            for (id in ids) {
                updateWidgetView(context, manager, id)
            }
        }

        internal fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val line1 = prefs.getString(KEY_LINE_1, "🎂 Tap to view & sync your calendar")
            val line2 = prefs.getString(KEY_LINE_2, "💍 Add birthdays, anniversaries & WhatsApp wishes")
            val line3 = prefs.getString(KEY_LINE_3, "📅 12M • 4M • 1M • Pinch-to-Zoom Day View")

            val views = RemoteViews(context.packageName, R.layout.widget_momento)
            views.setTextViewText(R.id.widget_event_1, line1)
            views.setTextViewText(R.id.widget_event_2, line2)
            views.setTextViewText(R.id.widget_event_3, line3)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                100,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val addIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_WIDGET_ACTION, ACTION_OPEN_ADD)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val addPending = PendingIntent.getActivity(
                context,
                101,
                addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_add, addPending)

            val voiceIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_WIDGET_ACTION, ACTION_OPEN_VOICE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val voicePending = PendingIntent.getActivity(
                context,
                102,
                voiceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_voice, voicePending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
