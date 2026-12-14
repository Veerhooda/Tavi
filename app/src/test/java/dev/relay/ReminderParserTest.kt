package dev.relay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderParserTest {
    private val now = LocalDateTime.of(2026, 12, 14, 10, 0)

    @Test fun acceptsSeparateTitleAndTimeFields() {
        val reminder = ReminderParser.parse("tomorrow at 9 AM", now, defaultTitle = "Read notes")!!
        assertEquals("Read notes", reminder.title)
        assertEquals(now.plusDays(1).withHour(9).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), reminder.dueAtMillis)
    }

    @Test fun parsesRelativeMinutes() {
        val result = ReminderParser.parse("Remind me to drink water in 20 minutes", now)!!
        assertEquals("drink water", result.title)
        assertEquals(now.plusMinutes(20).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), result.dueAtMillis)
    }

    @Test fun parsesRelativeHours() {
        val result = ReminderParser.parse("Call home in 2 hours", now)!!
        assertEquals("Call home", result.title)
        assertEquals(now.plusHours(2).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), result.dueAtMillis)
    }

    @Test fun parsesTomorrowWithAmPm() {
        val result = ReminderParser.parse("Submit lab tomorrow at 9:30 AM", now)!!
        assertEquals("Submit lab", result.title)
        assertEquals(now.toLocalDate().plusDays(1).atTime(9, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), result.dueAtMillis)
    }

    @Test fun parsesTodayIn24HourTime() {
        val result = ReminderParser.parse("Review notes today at 18:15", now)!!
        assertEquals("Review notes", result.title)
        assertEquals(now.toLocalDate().atTime(18, 15).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), result.dueAtMillis)
    }

    @Test fun rejectsMissingTimeOrPastTime() {
        assertNull(ReminderParser.parse("Review notes", now))
        assertNull(ReminderParser.parse("Review notes today at 8 AM", now))
    }

    @Test fun rejectsBlankReminderTitle() {
        assertNull(ReminderParser.parse("tomorrow at 9 AM", now))
    }

    @Test fun nextDayTimeOnlyIsAccepted() {
        val result = ReminderParser.parse("Call mom at 8 AM", now)!!
        assertTrue(result.dueAtMillis > now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        assertEquals("Call mom", result.title)
    }
}
