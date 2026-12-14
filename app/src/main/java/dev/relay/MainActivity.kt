package dev.relay

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.*
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*

class MainActivity : Activity() {
    private var pinRequested = false
    private val blue = taviBlue
    private val soft = taviSoft
    private val gray = taviGray
    private val saved by lazy { getSharedPreferences("saved", 0) }
    private val rules by lazy { getSharedPreferences("rules", 0) }
    private lateinit var draft: EditText
    private lateinit var feed: LinearLayout
    private var last = ""
    private var lastQuestion = ""
    private var lastAnswer = ""
    private var query = ""
    private var pending = false
    private var importingModel = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (b != null) {
            last = b.getString("last").orEmpty()
            lastQuestion = b.getString("lastQuestion").orEmpty()
            lastAnswer = b.getString("lastAnswer").orEmpty()
        }
        val root = col().apply {
            insets()
            background = sky()
        }
        setContentView(root)
        val page = col().apply { p(20, 12) }
        root.addView(page, -1, -1)
        with(page) {
            row().apply {
                chip("☰", "Menu") { menu() }
                val center = col().apply {
                    gravity = Gravity.CENTER
                    addView(Orb(context), dp(64), dp(64))
                    label("Tavi", 17, ink).apply { gravity = Gravity.CENTER; p(2, 0); typeface = Typeface.DEFAULT_BOLD }
                    contentDescription = "Speak to Tavi"; isFocusable = true; setOnClickListener { launch("voice") }
                }
                addView(center, LinearLayout.LayoutParams(0, -2, 1f))
                chip("＋", "New conversation") { last = ""; lastQuestion = ""; lastAnswer = ""; draft.setText(""); welcome() }
            }
            feed = col()
            addView(ScrollView(context).apply { isVerticalScrollBarEnabled = false; addView(feed) }, LinearLayout.LayoutParams(-1, 0, 1f))
            val actions = col().apply {
                background = bg(Color.WHITE, 25); p(10); visibility = View.GONE
                elevation = dp(4).toFloat()
                listOf("Scan with camera", "Choose image", "Paste or attach text", "Sample tasks").forEachIndexed { i, title ->
                    label(title, 16, ink).apply {
                        p(15, 12); minHeight = dp(48)
                        setOnClickListener {
                            (parent as View).visibility = View.GONE
                            when (i) {
                                0 -> launch("scan")
                                1 -> launch("image")
                                2 -> launch("new")
                                else -> startActivity(Intent(this@MainActivity, SandboxActivity::class.java))
                            }
                        }
                    }
                }
            }
            addView(actions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            val bar = row().apply {
                background = bg(Color.WHITE, 33); lift(7); p(5, 4)
                chip("＋", "Attach") {
                    val show = actions.visibility != View.VISIBLE
                    actions.visibility = if (show) View.VISIBLE else View.GONE
                    if (show && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                        actions.pivotX = dp(20).toFloat(); actions.pivotY = dp(210).toFloat()
                        actions.scaleX = .4f; actions.scaleY = .15f; actions.alpha = 0f
                        actions.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(235).start()
                    }
                }
            }
            draft = bar.field("Ask Tavi").apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f); background = null; p(4)
                setTextColor(ink); setHintTextColor(gray); setSingleLine(); imeOptions = EditorInfo.IME_ACTION_SEND
                setOnEditorActionListener { _, _, event ->
                    if (event == null || (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0)) ask()
                    true
                }
            }
            val go = bar.chip("", "Speak") { ask() }
            go.p(11); go.setImageResource(R.drawable.ic_mic)
            go.setColorFilter(ink)
            draft.afterChange {
                val typed = draft.text.isNotBlank()
                go.setImageResource(if (typed) R.drawable.ic_up else R.drawable.ic_mic)
                go.setColorFilter(ink); go.background = bg(if (typed) taviIce else Color.WHITE, 26)
                go.contentDescription = if (typed) "Send" else "Speak"
            }
            if (lastAnswer.isNotBlank()) {
                if (lastQuestion.isNotBlank()) feed.bubble(lastQuestion, true)
                feed.bubble(lastAnswer)
            } else {
                welcome()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("last", last)
        outState.putString("lastQuestion", lastQuestion)
        outState.putString("lastAnswer", lastAnswer)
    }

    private fun LinearLayout.chip(symbol: String, desc: String, fn: () -> Unit): ImageView {
        val v = ImageView(context)
        if (symbol.isNotEmpty()) {
            val a = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
            Canvas(a).drawText(symbol, 60f, 81f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 64f; textAlign = Paint.Align.CENTER })
            v.setImageBitmap(a)
        }
        if (desc == "Menu" || desc == "New conversation") v.lift()
        v.background = bg(Color.WHITE, 32); v.contentDescription = desc; v.isFocusable = true
        v.setOnClickListener { fn() }; v.p(5)
        addView(v, dp(48), dp(48)); return v
    }

    private fun LinearLayout.bubble(s: String, mine: Boolean = false) {
        label(s, 17, ink).apply {
            background = bg(if (mine) taviIce else soft, 21); p(16, 13)
            appear(); maxWidth = resources.displayMetrics.widthPixels - dp(80)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { gravity = if (mine) Gravity.END else Gravity.START; topMargin = dp(10) }
        }
    }

    private fun welcome(): Unit = with(feed) {
        removeAllViews()
        addView(Space(context), 1, dp(35))
        label("What can I help with?", 27, ink).apply {
            typeface = Typeface.create("sans-serif-medium", 0); gravity = Gravity.CENTER; appear()
        }
        label("Start with a photo, a message or your voice.", 16, gray).apply { gravity = Gravity.CENTER; p(10, 8) }
        val card = col().apply { p(10, 6); background = bg(Color.WHITE, 26); lift(); appear(60) }
        fun option(icon: Int, title: String, fn: () -> Unit) {
            if (card.childCount > 0) card.addView(View(this@MainActivity).apply { setBackgroundColor(soft) }, LinearLayout.LayoutParams(-1, dp(1)).apply { marginStart = dp(58) })
            card.row().apply {
                p(6, 10); isFocusable = true; setOnClickListener { fn() }
                addView(ImageView(context).apply { setImageResource(icon); background = bg(taviIce, 14); p(9) }, dp(40), dp(40))
                label(title, 17, ink).apply { p(14, 8); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
                label("›", 24, gray).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }
        option(R.drawable.ic_pen, "Polish a reply") { launch("chat") }
        option(R.drawable.ic_scan, "Scan a note") { launch("scan") }
        option(R.drawable.ic_tasks, "Try sample tasks") { startActivity(Intent(this@MainActivity, SandboxActivity::class.java)) }
        addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(4), dp(21), dp(4), dp(16)) })
        action(if (OrbService.active == null) "Pin floating orb" else "Remove orb", true) {
            if (OrbService.active != null) {
                stopService(Intent(context, OrbService::class.java))
                postDelayed({ if (lastAnswer.isBlank()) welcome() }, 300)
            } else {
                requestPinOrb()
            }
        }.appear(100)
        label("Keep Tavi within reach in other apps.", 14, gray).gravity = Gravity.CENTER
    }

    private fun requestPinOrb() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pinRequested = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 12)
            return
        }
        proceedToOverlayPermission()
    }

    private fun proceedToOverlayPermission() {
        pinRequested = true
        if (Settings.canDrawOverlays(this)) pin()
        else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 12 && pinRequested) {
            proceedToOverlayPermission()
        }
    }

    private fun ask() {
        query = draft.text.toString().trim()
        launch(if (query.isBlank()) "voice" else "ask")
    }

    private fun menu() {
        val items = arrayOf("Insights", "Connectors", "Saved drafts", "Visit workflow", "Practice conversation", "Import offline models", if (rules.getBoolean("biometricGate", false)) "Fingerprint lock: ON" else "Fingerprint lock: OFF", "Reset preferences", "Sample tasks")
        val dialog = Dialog(this)
        val body = col().apply { p(20, 22); background = bg(Color.WHITE, 30) }
        body.label("Tavi", 25, ink).typeface = Typeface.DEFAULT_BOLD
        items.forEachIndexed { _, name ->
            body.label(name, 17, if (name == "Reset preferences") gray else ink).apply {
                p(12, 15); minWidth = dp(270)
                setOnClickListener {
                    dialog.dismiss()
                    when (name) {
                        "Insights" -> insights()
                        "Connectors" -> connectors()
                        "Saved drafts" -> {
                            if (rules.getBoolean("biometricGate", false)) {
                                Hardware.authenticateExport(this@MainActivity, "Unlock saved drafts", "Verify fingerprint to open offline drafts", { library() }, { msg(it) })
                            } else library()
                        }
                        "Visit workflow" -> launch("visit", withHistory = false)
                        "Practice conversation" -> launch("chat", "haan ₹15,700 final hai, revised copy 18 Dec tak bhej dunga", withHistory = false)
                        "Import offline models" -> importModels()
                        "Fingerprint lock: ON", "Fingerprint lock: OFF" -> {
                            val next = !rules.getBoolean("biometricGate", false)
                            if (next && !Hardware.canVerifyBiometric(this@MainActivity)) {
                                msg("Enroll a fingerprint in device Settings first")
                            } else {
                                rules.edit().putBoolean("biometricGate", next).apply()
                                msg(if (next) "Fingerprint approval enabled for exports" else "Fingerprint approval disabled")
                            }
                        }
                        "Sample tasks" -> startActivity(Intent(this@MainActivity, SandboxActivity::class.java))
                        else -> AlertDialog.Builder(this@MainActivity).setMessage("Remove saved styles and routines?")
                            .setPositiveButton("Remove") { _, _ -> rules.edit().clear().apply() }
                            .setNegativeButton("Cancel", null).show()
                    }
                }
            }
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(body)
        dialog.show()
    }

    private fun importModels() {
        val files = arrayOf("nanbeige.gguf (LLM)", "whisper-small.bin (Speech)")
        AlertDialog.Builder(this).setTitle("Import local model")
            .setItems(files) { _, which ->
                importingModel = if (which == 0) "nanbeige.gguf" else "whisper-small.bin"
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                startActivityForResult(pick, 45)
            }.show()
    }

    private fun insights() = brief(LabStore(this).read(), { library() }, { launch("routines") })

    private fun library() {
        val entries = saved.all.toSortedMap().entries.reversed()
        if (entries.isEmpty()) { msg("Choose More → Save on device on a draft"); return }
        AlertDialog.Builder(this).setTitle("Saved drafts").setItems(entries.map { it.value.toString().take(64) }.toTypedArray()) { _, i ->
            val entry = entries[i]; val s = entry.value.toString()
            AlertDialog.Builder(this).setMessage(s).setPositiveButton("Use as source") { _, _ -> launch("new", s, withHistory = false) }
                .setNegativeButton("Delete") { _, _ -> saved.edit().remove(entry.key).apply() }.show()
        }.show()
    }

    private fun connectors() = connections()

    private fun launch(mode: String, text: String = "", withHistory: Boolean = true) {
        if (pending) return
        pending = true
        getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(draft.windowToken, 0)
        try {
            startActivityForResult(
                Intent(this, Assistant::class.java).setAction(Intent.ACTION_PROCESS_TEXT)
                    .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false).putExtra(Intent.EXTRA_PROCESS_TEXT, text)
                    .putExtra("ask", if (mode == "ask") query else "")
                    .putExtra("previous", if (withHistory) last else "")
                    .putExtra("mode", mode),
                31
            )
        } catch (t: Throwable) {
            pending = false
            msg(t.message ?: "Unable to launch assistant")
        }
    }

    private fun pin() {
        pinRequested = false
        startForegroundService(Intent(this, OrbService::class.java))
        feed.postDelayed({ if (lastAnswer.isBlank()) welcome() }, 500)
    }

    override fun onResume() {
        super.onResume()
        pending = false
        if (pinRequested && Settings.canDrawOverlays(this)) pin()
    }

    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (code == 31) pending = false
        if (code == 45 && result == RESULT_OK) {
            val uri = data?.data ?: return
            val targetName = importingModel.ifBlank { return }
            msg("Importing $targetName locally…")
            Models.worker.execute {
                val res = runCatching { Models.importModel(applicationContext, targetName, uri) }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        res.fold({ msg("$targetName ready offline") }, { msg(it.message ?: "Import failed") })
                    }
                }
            }
            return
        }
        if (result == RESULT_OK && code == 31) data?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.let {
            if (last.isEmpty()) feed.removeAllViews()
            val q = data.getStringExtra("question").orEmpty()
            if (q.isNotBlank()) feed.bubble(q, true)
            feed.bubble(it.toString())
            lastQuestion = q
            lastAnswer = it.toString()
            last = q + "\n" + it
            draft.setText("")
            feed.post { (feed.parent as ScrollView).fullScroll(View.FOCUS_DOWN) }
        }
    }
}
