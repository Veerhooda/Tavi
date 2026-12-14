package dev.relay

import java.time.Instant
import java.time.ZoneId

internal data class BriefingSection(val title: String, val reminders: List<LocalReminder>)

internal object DailyBriefing {
    fun sections(reminders: List<LocalReminder>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): List<BriefingSection> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val overdue = reminders.filter { Instant.ofEpochMilli(it.dueAtMillis).atZone(zone).toLocalDate().isBefore(today) }.sortedBy { it.dueAtMillis }
        val dueToday = reminders.filter { Instant.ofEpochMilli(it.dueAtMillis).atZone(zone).toLocalDate() == today }.sortedBy { it.dueAtMillis }
        val upcoming = reminders.filter {
            val date = Instant.ofEpochMilli(it.dueAtMillis).atZone(zone).toLocalDate()
            date.isAfter(today) && !date.isAfter(today.plusDays(7))
        }.sortedBy { it.dueAtMillis }
        return listOf(BriefingSection("Overdue", overdue), BriefingSection("Today", dueToday), BriefingSection("Next 7 days", upcoming))
    }
}
