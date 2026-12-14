package dev.relay

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.DateFormat
import java.util.Date

class LocalRemindersActivity : Activity() {
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = col().apply { insets(); background = sky() }
        setContentView(root)
        val page = col().apply { p(18, 12) }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(page) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        page.row().apply {
            label("Reminders", 25, ink).apply {
                typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            action("Close") { finish() }
        }
        page.label("Create one-time reminders that run on this device. Example: “Remind me to review DSA in 20 minutes” or “Submit lab tomorrow at 9 AM”.", 14, taviGray)
        page.action("＋  New reminder", true) { editReminder(null) }
        list = page.col().apply { p(0, 10) }
        render()
        requestNotificationPermissionIfNeeded()
    }

    private fun render() {
        list.removeAllViews()
        val reminders = ReminderStore.all(this)
        if (reminders.isEmpty()) {
            list.label("No reminders yet", 18, ink).gravity = Gravity.CENTER
            list.label("Your reminders stay on this device.", 14, taviGray).gravity = Gravity.CENTER
            return
        }
        reminders.forEach { reminder ->
            val card = col().apply { p(12); background = bg(Color.WHITE, 20); lift() }
            card.label(reminder.title, 17, ink).typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
            card.label(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(reminder.dueAtMillis)), 13, taviGray)
            card.row().apply {
                action("Edit") { editReminder(reminder) }
                action("Snooze 10m") { ReminderStore.snooze(this@LocalRemindersActivity, reminder.id); render(); msg("Reminder snoozed for 10 minutes") }
                action("Delete") { confirmDelete(reminder) }
            }
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(2), dp(5), dp(2), dp(5)) })
        }
    }

    private fun editReminder(existing: LocalReminder?) {
        val box = col().apply { p(16); background = bg(0xff171c28.toInt(), 18) }
        val title = EditText(this).apply {
            setTextColor(Color.WHITE); setHintTextColor(0xffaab5c8.toInt())
            hint = "What should Tavi remind you about?"
            textSize = 16f; setSingleLine(true); setPadding(dp(12), dp(12), dp(12), dp(12))
            importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
            background = bg(0xff2a3242.toInt(), 12)
            setText(existing?.title.orEmpty())
        }
        val whenField = EditText(this).apply {
            setTextColor(Color.WHITE); setHintTextColor(0xffaab5c8.toInt())
            hint = "When? e.g. tomorrow at 9:30 AM / in 20 minutes"
            textSize = 15f; setSingleLine(true); setPadding(dp(12), dp(12), dp(12), dp(12))
            importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
            background = bg(0xff2a3242.toInt(), 12)
        }
        box.label("Reminder", 13, muted)
        box.addView(title, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        box.label("Time", 13, muted)
        box.addView(whenField, LinearLayout.LayoutParams(-1, -2))
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "New reminder" else "Edit reminder")
            .setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val parsed = ReminderParser.parse(whenField.text.toString())
                val reminderTitle = title.text.toString().trim().ifBlank { parsed?.title.orEmpty() }
                if (parsed == null || reminderTitle.isBlank()) {
                    msg("Enter a title and a valid future time, such as tomorrow at 9 AM")
                    return@setOnClickListener
                }
                val cleanTitle = if (title.text.isNullOrBlank()) parsed.title else reminderTitle
                val saved = if (existing == null) {
                    ReminderStore.create(this, cleanTitle, parsed.dueAtMillis)
                } else {
                    existing.copy(title = cleanTitle, dueAtMillis = parsed.dueAtMillis).also { ReminderStore.save(this, it) }
                }
                dialog.dismiss()
                render()
                msg("Reminder saved")
                requestNotificationPermissionIfNeeded()
            }
        }
        dialog.show()
    }

    private fun confirmDelete(reminder: LocalReminder) {
        AlertDialog.Builder(this).setTitle("Delete reminder?")
            .setMessage(reminder.title)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                ReminderStore.delete(this, reminder.id)
                render()
                msg("Reminder deleted")
            }.show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS && (grantResults.isEmpty() || grantResults[0] != PackageManager.PERMISSION_GRANTED)) {
            AlertDialog.Builder(this).setTitle("Notifications are off")
                .setMessage("Tavi can save reminders, but Android won't show them until notification permission is enabled.")
                .setPositiveButton("Open settings") { _, _ ->
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }.setNegativeButton("Later", null).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::list.isInitialized) render()
    }

    companion object { private const val REQUEST_NOTIFICATIONS = 401 }
}
