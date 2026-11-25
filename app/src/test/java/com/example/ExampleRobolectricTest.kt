package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CalendarEvent
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventType
import com.example.ui.components.eventsMatchingDate
import org.junit.Assert.assertEquals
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
        assertEquals("Momento Orbit", appName)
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
}
