package dev.relay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

internal data class LocalReminder(
    val id: String,
    val title: String,
    val dueAtMillis: Long,
    val repeat: String = REPEAT_ONCE
) {
    companion object {
        const val REPEAT_ONCE = "ONCE"
        const val REPEAT_DAILY = "DAILY"
        const val REPEAT_WEEKLY = "WEEKLY"
    }
}

internal object ReminderStore {
    private const val PREFS = "local_reminders"
    private const val KEY = "items"

    fun all(context: Context): List<LocalReminder> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id")
                val title = item.optString("title")
                val due = item.optLong("dueAtMillis", 0L)
                val repeat = item.optString("repeat", LocalReminder.REPEAT_ONCE)
                if (id.isBlank() || title.isBlank() || due <= 0L) null
                else LocalReminder(id, title, due, repeat.takeIf {
                    it in setOf(LocalReminder.REPEAT_ONCE, LocalReminder.REPEAT_DAILY, LocalReminder.REPEAT_WEEKLY)
                } ?: LocalReminder.REPEAT_ONCE)
            }.sortedBy { it.dueAtMillis }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, reminder: LocalReminder) {
        cancelWork(context, reminder.id)
        val items = all(context).filterNot { it.id == reminder.id } + reminder
        persist(context, items)
        schedule(context, reminder)
    }

    fun create(context: Context, title: String, dueAtMillis: Long, repeat: String = LocalReminder.REPEAT_ONCE): LocalReminder {
        val item = LocalReminder(UUID.randomUUID().toString(), title, dueAtMillis, repeat)
        save(context, item)
        return item
    }

    fun delete(context: Context, id: String) {
        cancel(context, id)
        persist(context, all(context).filterNot { it.id == id })
    }

    fun snooze(context: Context, id: String, minutes: Long = 10L) {
        val item = all(context).firstOrNull { it.id == id } ?: return
        save(context, item.copy(dueAtMillis = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes)))
    }

    fun clear(context: Context) {
        all(context).forEach { cancel(context, it.id) }
        persist(context, emptyList())
    }

    fun advanceAfterFire(context: Context, id: String, firedAtMillis: Long) {
        val reminder = all(context).firstOrNull { it.id == id && it.dueAtMillis == firedAtMillis } ?: return
        if (reminder.repeat == LocalReminder.REPEAT_ONCE) return
        val zone = ZoneId.systemDefault()
        var next = Instant.ofEpochMilli(firedAtMillis).atZone(zone)
        val now = java.time.ZonedDateTime.now(zone)
        do {
            next = when (reminder.repeat) {
                LocalReminder.REPEAT_DAILY -> next.plusDays(1)
                LocalReminder.REPEAT_WEEKLY -> next.plusWeeks(1)
                else -> return
            }
        } while (!next.isAfter(now))
        val updated = reminder.copy(dueAtMillis = next.toInstant().toEpochMilli())
        persist(context, all(context).map { if (it.id == id) updated else it })
        schedule(context, updated)
    }

    private fun cancel(context: Context, id: String) {
        cancelWork(context, id)
        context.getSystemService(android.app.NotificationManager::class.java).cancel(id.hashCode())
    }

    private fun cancelWork(context: Context, id: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(tagName(id))
    }

    private fun persist(context: Context, items: List<LocalReminder>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("dueAtMillis", item.dueAtMillis)
                .put("repeat", item.repeat))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    private fun schedule(context: Context, reminder: LocalReminder) {
        val delay = (reminder.dueAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_ID to reminder.id, ReminderWorker.KEY_DUE to reminder.dueAtMillis))
            .addTag(tagName(reminder.id))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(reminder.id, reminder.dueAtMillis),
            androidx.work.ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun tagName(id: String) = "tavi-reminder-$id"
    private fun workName(id: String, dueAtMillis: Long) = "tavi-reminder-$id-$dueAtMillis"
}
