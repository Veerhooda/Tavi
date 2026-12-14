package dev.relay

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrivacyStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test fun categoriesCoverKnownUserPreferenceStores() {
        assertEquals(
            setOf("conversation_history", "saved", "rules", "task_plans", "draft_versions", "local_reminders", "tavi.sandbox.v1"),
            PrivacyStore.categories.map { it.preferenceName }.toSet()
        )
    }

    @Test fun exportIncludesStoredValuesAndStringSets() {
        context.getSharedPreferences("rules", 0).edit()
            .putString("chat", "Friendly")
            .putStringSet("routines", setOf("Meeting|Summarize notes"))
            .commit()
        val file = PrivacyStore.export(context)
        val rules = JSONObject(file.readText()).getJSONObject("data").getJSONObject("preferences")
        assertEquals("Friendly", rules.getString("chat"))
        assertEquals("Meeting|Summarize notes", rules.getJSONArray("routines").getString(0))
        file.delete()
    }

    @Test fun clearingOneCategoryKeepsOtherCategories() {
        context.getSharedPreferences("saved", 0).edit().putString("draft-1", "hello").commit()
        context.getSharedPreferences("rules", 0).edit().putString("chat", "Short").commit()
        PrivacyStore.clear(context, PrivacyStore.categories.first { it.id == "drafts" })
        assertTrue(context.getSharedPreferences("saved", 0).all.isEmpty())
        assertFalse(context.getSharedPreferences("rules", 0).all.isEmpty())
    }

    @Test fun clearAllRemovesEveryKnownPreferenceStore() {
        PrivacyStore.categories.forEach {
            context.getSharedPreferences(it.preferenceName, 0).edit().putString("test", "value").commit()
        }
        PrivacyStore.clearAll(context)
        assertTrue(PrivacyStore.categories.all {
            context.getSharedPreferences(it.preferenceName, 0).all.isEmpty()
        })
    }
}
