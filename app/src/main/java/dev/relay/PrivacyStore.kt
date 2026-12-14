package dev.relay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal object PrivacyStore {
    data class Category(val id: String, val title: String, val description: String, val preferenceName: String)

    val categories = listOf(
        Category("conversations", "Conversation history", "Saved chat titles and message text", "conversation_history"),
        Category("drafts", "Saved drafts", "Drafts you chose to keep on this device", "saved"),
        Category("preferences", "Styles and routines", "Writing styles, routines, corrections and layout choices", "rules"),
        Category("plans", "Task plans", "Saved plans, steps and completion status", "task_plans"),
        Category("versions", "Draft versions", "Original and edited draft snapshots", "draft_versions"),
        Category("reminders", "Reminders", "Scheduled reminders and notification times", "local_reminders"),
        Category("sample", "Sample-task progress", "Progress saved in the sample tasks area", "tavi.sandbox.v1")
    )

    fun count(context: Context, category: Category): Int =
        context.getSharedPreferences(category.preferenceName, Context.MODE_PRIVATE).all.size

    fun export(context: Context): File {
        val root = JSONObject()
            .put("format", "tavi-local-data-export-v1")
            .put("exportedAt", System.currentTimeMillis())
            .put("storage", "App-private local preferences. Model files and temporary cache are not included.")
        val data = JSONObject()
        categories.forEach { category ->
            val values = JSONObject()
            context.getSharedPreferences(category.preferenceName, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                when (value) {
                    is Set<*> -> values.put(key, JSONArray(value.filterIsInstance<String>()))
                    else -> values.put(key, value)
                }
            }
            data.put(category.id, values)
        }
        root.put("data", data)
        val directory = File(context.cacheDir, "privacy-export").apply { mkdirs() }
        val file = File(directory, "tavi-local-data-${System.currentTimeMillis()}.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        return file
    }

    fun clear(context: Context, category: Category) {
        if (category.id == "reminders") ReminderStore.clear(context)
        context.getSharedPreferences(category.preferenceName, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun clearAll(context: Context) {
        categories.forEach { clear(context, it) }
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
}
