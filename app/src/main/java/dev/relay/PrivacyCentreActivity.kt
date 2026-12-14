package dev.relay

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.FileProvider

class PrivacyCentreActivity : Activity() {
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = col().apply { insets(); background = sky() }
        setContentView(root)
        content = col().apply { p(18, 12) }
        root.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }, LinearLayout.LayoutParams(-1, -1))
        render()
    }

    private fun render() {
        content.removeAllViews()
        with(content) {
            row().apply {
                label("Privacy centre", 25, ink).apply {
                    typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                }
                action("Close") { finish() }
            }
            label("Your data stays in Tavi's app-private storage. Review what is saved, export a copy or delete it.", 15, taviGray)
            label("LOCAL STORAGE", 12, taviBlue).apply { p(6, 16) }
            PrivacyStore.categories.forEach { category ->
                val count = PrivacyStore.count(this@PrivacyCentreActivity, category)
                val card = col().apply { p(12); background = bg(android.graphics.Color.WHITE, 20); lift() }
                card.label(category.title, 17, ink).typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
                card.label(category.description, 13, taviGray)
                card.row().apply {
                    label(if (count == 0) "No saved entries" else "$count stored item" + if (count == 1) "" else "s", 13, taviGray)
                        .layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    action("Delete") { confirmDelete(category) }
                }
                addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                    setMargins(dp(2), dp(5), dp(2), dp(5))
                })
            }
            label("APP PERMISSIONS & PROCESSING", 12, taviBlue).apply { p(6, 16) }
            val info = col().apply {
                p(14); background = bg(android.graphics.Color.WHITE, 20); lift()
                label("Internet", 16, ink)
                label("Tavi removes the Android Internet permission. It does not sync these records to a Tavi server.", 14, taviGray)
                label("Microphone", 16, ink)
                label("Requested only when you start voice input. Audio is transcribed on-device and is not saved as a recording by Tavi.", 14, taviGray)
                label("Floating orb", 16, ink)
                label("Display-over-other-apps access is optional and used only when you pin the floating orb. You can revoke it in Android Settings.", 14, taviGray)
                label("Sharing", 16, ink)
                label("Export and share actions happen only after you tap them and choose another app.", 14, taviGray)
                label("AI model files", 16, ink)
                label("Installed local model files are kept when you delete personal data, so Tavi can continue working offline.", 14, taviGray)
                action("Open Android app settings") {
                    openSettings(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                }
                action("Manage floating orb permission") {
                    openSettings(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                }
            }
            addView(info, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(2), dp(5), dp(2), dp(12))
            })
            action("Export all local data", true) { exportData() }
            action("Delete all local data") { confirmDeleteAll() }
            label("Deleting local data cannot be undone. Export a copy first if you may need it.", 13, taviGray)
        }
    }

    private fun openSettings(action: String) {
        val intent = if (action == android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION) {
            Intent(action, android.net.Uri.parse("package:$packageName"))
        } else {
            Intent(action, android.net.Uri.parse("package:$packageName"))
        }
        runCatching { startActivity(intent) }.onFailure { msg("Android settings are unavailable") }
    }

    private fun exportData() {
        runCatching { PrivacyStore.export(this) }.onSuccess { file ->
            val uri = FileProvider.getUriForFile(this, "dev.relay.camera", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Tavi local data export")
                clipData = ClipData.newUri(contentResolver, "Tavi local data", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(Intent.createChooser(intent, "Export Tavi data"))
            } catch (_: android.content.ActivityNotFoundException) {
                msg("No app is available to receive the export")
            }
        }.onFailure {
            msg("Export failed: ${it.message?.take(100) ?: "Unknown error"}")
        }
    }

    private fun confirmDelete(category: PrivacyStore.Category) {
        AlertDialog.Builder(this)
            .setTitle("Delete ${category.title}?")
            .setMessage("This permanently removes this category from this device. Other categories are kept.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                PrivacyStore.clear(this, category)
                render()
                msg("Deleted from this device")
            }
            .show()
    }

    private fun confirmDeleteAll() {
        AlertDialog.Builder(this)
            .setTitle("Delete all local data?")
            .setMessage("This removes conversations, drafts, styles, routines, task plans, draft versions and sample-task progress. Installed AI model files are kept. This cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete all") { _, _ ->
                PrivacyStore.clearAll(this)
                render()
                msg("Local data deleted")
            }
            .show()
    }
}
