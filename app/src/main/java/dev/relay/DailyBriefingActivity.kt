package dev.relay

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.DateFormat
import java.util.Date

class DailyBriefingActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = col().apply { insets(); background = sky() }
        setContentView(root)
        val page = col().apply { p(18, 12) }
        root.addView(ScrollView(this).apply { isFillViewport = true; addView(page) }, LinearLayout.LayoutParams(-1, -1))
        page.row().apply {
            label("Daily briefing", 25, ink).apply {
                typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            action("Close") { finish() }
        }
        page.label("A local snapshot of your reminders. Nothing is sent to a server.", 14, taviGray)
        page.action("＋  Manage reminders", true) {
            startActivity(Intent(this@DailyBriefingActivity, LocalRemindersActivity::class.java))
        }
        val sections = DailyBriefing.sections(ReminderStore.all(this), System.currentTimeMillis())
        val total = sections.sumOf { it.reminders.size }
        page.label(if (total == 0) "You're all clear" else "$total reminders in view", 19, ink).apply {
            p(0, 18); typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        sections.forEach { section ->
            if (section.reminders.isNotEmpty()) {
                page.label(section.title, 16, taviBlue).apply { p(0, 14); typeface = android.graphics.Typeface.DEFAULT_BOLD }
                section.reminders.forEach { reminder ->
                    val card = col().apply { p(12); background = bg(Color.WHITE, 18); lift() }
                    card.label(reminder.title, 16, ink)
                    card.label(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(reminder.dueAtMillis)), 13, taviGray)
                    page.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(2), dp(3), dp(2), dp(5)) })
                }
            }
        }
        if (total == 0) {
            page.label("Create a reminder and Tavi will show what needs your attention here.", 15, taviGray)
                .apply { gravity = Gravity.CENTER; p(16, 22) }
        }
    }
}
