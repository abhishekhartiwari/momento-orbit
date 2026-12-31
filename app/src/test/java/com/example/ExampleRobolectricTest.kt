package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CalendarEvent
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventType
import com.example.data.model.computeDaysUntilNextOccurrence
import com.example.data.model.computeMilestoneLabel
import com.example.data.model.filterUpcomingEvents
import com.example.data.model.normalizeDateIso
import com.example.data.model.normalizeTime24
import com.example.data.model.sortEventsByUpcoming
import com.example.ui.components.eventsMatchingDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("WishDay Calendar", appName)
    }

    @Test
    fun `formatTemplate replaces placeholders and recurring events match across years`() {
        val bday = CalendarEvent(
            id = "ev_1",
            title = "Priya's Birthday",
            dateIso = "2024-11-20",
            time24 = "09:00",
            eventType = EventType.BIRTHDAY.name,
            contactName = "Priya",
            recurringYearly = true
        )
        val formatted = DefaultCatalog.formatTemplate("Happy Birthday, {name} on {date}!", bday)
        assertEquals("Happy Birthday, Priya on 2024-11-20!", formatted)

        val matched = eventsMatchingDate(listOf(bday), LocalDate.of(2028, 11, 20))
        assertTrue(matched.isNotEmpty())
    }

    @Test
    fun `normalizeDateIso and normalizeTime24 reject invalid values`() {
        assertEquals("2026-12-29", normalizeDateIso("not-a-date", fallback = "2026-12-29"))
        assertEquals("2026-12-29", normalizeDateIso("2026-02-31", fallback = "2026-12-29"))
        assertEquals("2026-05-14", normalizeDateIso("2026-05-14", fallback = "2026-12-29"))

        assertEquals("09:00", normalizeTime24("99:ab", fallback = "09:00"))
        assertEquals("09:00", normalizeTime24("24:00", fallback = "09:00"))
        assertEquals("19:30", normalizeTime24("19:30", fallback = "09:00"))
    }

    @Test
    fun `sortEventsByUpcoming and filterUpcomingEvents order correctly`() {
        val today = LocalDate.of(2026, 12, 29)
        val soon = CalendarEvent(id = "soon", title = "Soon", dateIso = "2026-12-31", eventType = EventType.EVENT.name)
        val todayEv = CalendarEvent(id = "today", title = "Today", dateIso = "2026-12-29", eventType = EventType.TASK.name)
        val past = CalendarEvent(id = "past", title = "Past", dateIso = "2026-12-01", eventType = EventType.EVENT.name, recurringYearly = false)
        val recurringNextYear = CalendarEvent(id = "rec", title = "Jan Bday", dateIso = "1998-01-05", eventType = EventType.BIRTHDAY.name, recurringYearly = true)

        val sorted = sortEventsByUpcoming(listOf(past, recurringNextYear, soon, todayEv), today)
        assertEquals(listOf("today", "soon", "rec", "past"), sorted.map { it.id })

        val upcoming = filterUpcomingEvents(listOf(past, recurringNextYear, soon, todayEv), today)
        assertEquals(listOf("today", "soon", "rec"), upcoming.map { it.id })
        assertEquals(7L, computeDaysUntilNextOccurrence("1998-01-05", true, today))
    }

    @Test
    fun `resolveCategoryForType maps EVENT to valid built-in category`() {
        val cat = DefaultCatalog.resolveCategoryForType(EventType.EVENT, "Event")
        assertEquals("cat_family", cat.id)
        val bday = DefaultCatalog.resolveCategoryForType(EventType.BIRTHDAY, "Birthday")
        assertEquals("cat_birthday", bday.id)
    }

    @Test
    fun `computeMilestoneLabel computes birthday and anniversary labels`() {
        val bday = CalendarEvent(title = "A", eventType = EventType.BIRTHDAY.name, originYear = 1998L)
        assertEquals("Turns 28", computeMilestoneLabel(bday, 2026))
        val anniv = CalendarEvent(title = "B", eventType = EventType.ANNIVERSARY.name, originYear = 2020L)
        assertEquals("6 Yrs", computeMilestoneLabel(anniv, 2026))
        val noOrigin = CalendarEvent(title = "C", eventType = EventType.EVENT.name, originYear = 0L)
        assertNull(computeMilestoneLabel(noOrigin, 2026))
    }

    @Test
    fun `buildJsonBackup exports valid JSON containing events`() {
        val json = DefaultCatalog.buildJsonBackup(
            events = listOf(CalendarEvent(title = "Test Bday", dateIso = "2026-12-30", eventType = EventType.BIRTHDAY.name)),
            categories = DefaultCatalog.builtInCategories,
            templates = DefaultCatalog.builtInTemplates
        )
        assertTrue(json.contains("WishDay Calendar"))
        assertTrue(json.contains("Test Bday"))
    }
}
