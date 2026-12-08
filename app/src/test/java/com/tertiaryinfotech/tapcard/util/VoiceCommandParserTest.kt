package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.Opportunities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Spoken opportunities and appointments. Mirrors the iOS `VoiceCommandParserTests`. */
class VoiceCommandParserTest {
    private val natalie = Contact(id = "c1", name = "Natalie Oh", company = "Kwong Wai Shiu Hospital")
    private val alfred = Contact(id = "c2", name = "Dr. Alfred Ang", company = "Tertiary Infotech")

    /** A Tuesday morning, and one day of each other kind, so weekday rules are exercised. */
    private val nows = (0L..6L).map { LocalDateTime.of(2026, 12, 8, 10, 0).plusDays(it) }

    @Test fun opportunityFromAContact() {
        val r = VoiceCommandParser.opportunity("explore copilot training and projects", listOf(natalie, alfred), Opportunities.defaultTags)
        assertEquals("Explore copilot training and projects", r.title)
        assertEquals("MEDIUM", r.priority)
        assertEquals(setOf("Training", "Project", "Copilot"), r.tags.toSet())
        assertNull(r.contactId)
        assertNull(r.due)
    }

    @Test fun opportunityNamesContactPriorityAndDue() {
        for (now in nows) {
            val r = VoiceCommandParser.opportunity(
                "Add an opportunity: explore Copilot training with Natalie Oh by next Friday, high priority",
                listOf(natalie, alfred),
                Opportunities.defaultTags,
                now,
            )
            assertEquals("c1", r.contactId)
            assertEquals("HIGH", r.priority)
            assertEquals("Explore Copilot training", r.title)
            val due = r.due
            assertNotNull(due)
            assertEquals(DayOfWeek.FRIDAY, due!!.dayOfWeek)
            assertTrue(due.isAfter(now))
        }
    }

    @Test fun appointment() {
        for (now in nows) {
            val r = VoiceCommandParser.appointment(
                "Meet Natalie next Tuesday at 3pm for 45 minutes about Copilot training",
                listOf(natalie, alfred),
                now,
            )
            assertEquals("c1", r.contactId)
            assertEquals(45, r.minutes)
            assertEquals("Copilot training", r.topic)
            val start = r.start!!
            assertEquals(DayOfWeek.TUESDAY, start.dayOfWeek)
            assertEquals(15, start.hour)
            assertTrue(start.isAfter(now))
        }
    }

    @Test fun contactResolver() {
        assertEquals("c2", ContactResolver.match("Alfred Ang", listOf(natalie, alfred))?.id)
        assertEquals("c2", ContactResolver.find("call alfred tomorrow", listOf(natalie, alfred))?.first?.id)
        val natalie2 = Contact(id = "c3", name = "Natalie Tan")
        assertNull(ContactResolver.find("meet natalie", listOf(natalie, natalie2)))
        assertEquals("c3", ContactResolver.find("meet Natalie Tan", listOf(natalie, natalie2))?.first?.id)
    }

    @Test fun datePhrases() {
        val now = LocalDateTime.of(2026, 12, 8, 10, 0) // Tuesday
        fun at(text: String) = DatePhrases.find(text, now)?.at
        assertEquals(LocalDateTime.of(2026, 12, 9, 9, 0), at("call her tomorrow"))
        assertEquals(LocalDateTime.of(2026, 12, 10, 9, 0), at("the day after tomorrow"))
        assertEquals(LocalDateTime.of(2026, 12, 8, 15, 30), at("today at 3:30 pm"))
        assertEquals(LocalDateTime.of(2026, 12, 8, 15, 0), at("at 15:00"))
        assertEquals(LocalDateTime.of(2026, 12, 9, 12, 0), at("tomorrow at noon"))
        assertEquals(LocalDateTime.of(2026, 12, 20, 9, 0), at("by 20 December"))
        assertEquals(LocalDateTime.of(2026, 12, 20, 14, 0), at("December 20th at 2pm"))
        assertEquals(LocalDateTime.of(2027, 3, 5, 9, 0), at("5 March"))
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), at("in 3 days"))
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), at("Friday"))
        assertEquals(LocalDateTime.of(2026, 12, 15, 9, 0), at("next Tuesday"))
        // "Monday" has passed this week: the coming one.
        assertEquals(LocalDate.of(2026, 12, 14), at("on Monday")?.toLocalDate())
        // A time alone that has passed today means tomorrow.
        assertEquals(LocalDateTime.of(2026, 12, 9, 9, 0), at("at 9am"))
        assertEquals(LocalTime.of(14, 0), at("tomorrow afternoon")?.toLocalTime())
        assertNull(at("explore copilot training"))
        // The whole phrase is found, so it can be cut out of a title.
        val text = "send the proposal by next Friday at 5pm please"
        val m = DatePhrases.find(text, now)!!
        assertEquals("next Friday at 5pm", text.substring(m.start, m.end))
    }

    @Test fun appointmentDurations() {
        assertEquals(30, VoiceCommandParser.appointment("meet Natalie for half an hour", listOf(natalie)).minutes)
        assertEquals(90, VoiceCommandParser.appointment("lunch with Alfred for an hour and a half", listOf(alfred)).minutes)
        assertEquals(120, VoiceCommandParser.appointment("workshop for 2 hours", emptyList()).minutes)
        assertEquals(60, VoiceCommandParser.appointment("meet Natalie tomorrow", listOf(natalie)).minutes)
    }

    @Test fun lowPriorityAndKnownTags() {
        val r = VoiceCommandParser.opportunity("Grant application for the Funding scheme, not urgent", emptyList(), listOf("Funding", "Grants"))
        assertEquals("LOW", r.priority)
        assertEquals("Funding", r.tags.first())
        assertEquals("Grant application for the Funding scheme", r.title)
    }
}
