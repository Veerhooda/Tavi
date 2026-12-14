package dev.relay

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DailyBriefingTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = LocalDateTime.of(2026, 12, 14, 10, 0).atZone(zone).toInstant().toEpochMilli()

    private fun reminder(id: String, title: String, date: LocalDateTime) =
        LocalReminder(id, title, date.atZone(zone).toInstant().toEpochMilli())

    @Test fun groupsOverdueTodayAndNextSevenDays() {
        val items = listOf(
            reminder("old", "Old task", LocalDateTime.of(2026, 12, 13, 9, 0)),
            reminder("today", "Today's task", LocalDateTime.of(2026, 12, 14, 12, 0)),
            reminder("later", "Later task", LocalDateTime.of(2026, 12, 20, 8, 0)),
            reminder("outside", "Outside window", LocalDateTime.of(2026, 12, 22, 8, 0))
        )
        val sections = DailyBriefing.sections(items, now, zone)
        assertEquals(listOf("Old task"), sections[0].reminders.map { it.title })
        assertEquals(listOf("Today's task"), sections[1].reminders.map { it.title })
        assertEquals(listOf("Later task"), sections[2].reminders.map { it.title })
    }

    @Test fun sortsRemindersByDueTime() {
        val items = listOf(
            reminder("late", "Later today", LocalDateTime.of(2026, 12, 14, 18, 0)),
            reminder("early", "Earlier today", LocalDateTime.of(2026, 12, 14, 11, 0))
        )
        assertEquals(listOf("Earlier today", "Later today"), DailyBriefing.sections(items, now, zone)[1].reminders.map { it.title })
    }

    @Test fun returnsEmptySectionsWhenThereAreNoReminders() {
        val sections = DailyBriefing.sections(emptyList(), now, zone)
        assertEquals(3, sections.size)
        assertEquals(0, sections.sumOf { it.reminders.size })
    }
}
