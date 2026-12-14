package dev.relay

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

internal object ReminderParser {
    data class Parsed(val title: String, val dueAtMillis: Long)

    private val relative = Regex("""\bin\s+(\d+)\s+(minutes?|mins?|hours?|hrs?)\b""", RegexOption.IGNORE_CASE)
    private val datedTime = Regex("""\b(today|tomorrow)\s+(?:at\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE)
    private val timeOnly = Regex("""\b(?:at\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b|\b(?:at\s+)(\d{1,2})(?::(\d{2}))?\b""", RegexOption.IGNORE_CASE)

    fun parse(input: String, now: LocalDateTime = LocalDateTime.now(), defaultTitle: String = ""): Parsed? {
        val raw = input.trim()
        if (raw.isEmpty()) return null
        var due: LocalDateTime? = null
        var matched = ""

        val relativeMatch = relative.find(raw)
        if (relativeMatch != null) {
            val amount = relativeMatch.groupValues[1].toLongOrNull() ?: return null
            if (amount !in 1..525600) return null
            val unit = relativeMatch.groupValues[2].lowercase(Locale.ROOT)
            due = if (unit.startsWith("h")) now.plusHours(amount) else now.plusMinutes(amount)
            matched = relativeMatch.value
        } else {
            val dated = datedTime.find(raw)
            if (dated != null) {
                val date = if (dated.groupValues[1].equals("tomorrow", true)) now.toLocalDate().plusDays(1) else now.toLocalDate()
                val hour = parseHour(dated.groupValues[2], dated.groupValues[4]) ?: return null
                val minute = dated.groupValues[3].ifBlank { "0" }.toIntOrNull() ?: return null
                if (minute !in 0..59) return null
                due = date.atTime(hour, minute)
                matched = dated.value
            } else {
                val time = timeOnly.find(raw) ?: return null
                val hourText = time.groupValues[1].ifBlank { time.groupValues[4] }
                val minuteText = time.groupValues[2].ifBlank { time.groupValues[5] }
                val meridiem = time.groupValues[3]
                val hour = parseHour(hourText, meridiem) ?: return null
                val minute = minuteText.ifBlank { "0" }.toIntOrNull() ?: return null
                if (minute !in 0..59) return null
                var candidate = now.toLocalDate().atTime(hour, minute)
                if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
                due = candidate
                matched = time.value
            }
        }

        val title = raw.replace(matched, " ", ignoreCase = true)
            .replace(Regex("""\b(remind\s+me\s+to|remind\s+me|please)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', '-', ':')
            .ifBlank { defaultTitle }
        val finalDue = due ?: return null
        if (title.isBlank() || !finalDue.isAfter(now.plusSeconds(5))) return null
        val millis = finalDue.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return Parsed(title, millis)
    }

    private fun parseHour(value: String, meridiem: String): Int? {
        val h = value.toIntOrNull() ?: return null
        if (meridiem.isBlank()) return h.takeIf { it in 0..23 }
        if (h !in 1..12) return null
        return when (meridiem.lowercase(Locale.ROOT)) {
            "am" -> if (h == 12) 0 else h
            "pm" -> if (h == 12) 12 else h + 12
            else -> null
        }
    }
}
