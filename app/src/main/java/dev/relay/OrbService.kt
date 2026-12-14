package dev.relay

import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.*
import kotlin.math.abs

class OrbService : Service() {
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private var orb: Orb? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(i: Intent?) = null

    private fun screenBounds(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            resources.displayMetrics.widthPixels to resources.displayMetrics.heightPixels
        }
    }

    private fun topSafeY(): Int {
        return if (Build.VERSION.SDK_INT >= 30) {
            val ins = wm.currentWindowMetrics.windowInsets.getInsets(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
            )
            ins.top + dp(6)
        } else dp(32)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        if (intent?.action == "stop" || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("orb", "Pinned orb", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, javaClass).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        startForeground(
            41,
            Notification.Builder(this, "orb")
                .setSmallIcon(R.drawable.ic_orb_notify)
                .setContentTitle("Tavi orb is pinned")
                .setContentText("Drag to move. Tap this notification to remove.")
                .setOngoing(true)
                .setContentIntent(stop)
                .build()
        )
        if (orb != null) return START_NOT_STICKY
        val (w, h) = screenBounds()
        val lp = WindowManager.LayoutParams(
            dp(68), dp(68),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = w - width
            y = dp(280).coerceIn(topSafeY(), (h - dp(140)).coerceAtLeast(topSafeY()))
        }
        var x = 0
        var y = 0
        var moved = false
        val o = Orb(this)
        o.setOnClickListener {
            startActivity(
                Intent(this, Assistant::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }
        o.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    x = e.rawX.toInt() - lp.x
                    y = e.rawY.toInt() - lp.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val nx = e.rawX.toInt() - x
                    val ny = e.rawY.toInt() - y
                    if (abs(nx - lp.x) + abs(ny - lp.y) > dp(5)) moved = true
                    if (moved) {
                        lp.x = nx
                        lp.y = ny
                        wm.updateViewLayout(v, lp)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) v.performClick() else {
                    val (curW, curH) = screenBounds()
                    val minY = topSafeY()
                    val maxY = (curH - dp(140)).coerceAtLeast(minY)
                    lp.x = if (lp.x < curW / 2) 0 else curW - lp.width
                    lp.y = lp.y.coerceIn(minY, maxY)
                    wm.updateViewLayout(v, lp)
                }
            }
            true
        }
        try {
            wm.addView(o, lp)
            orb = o
            params = lp
            active = o
        } catch (_: SecurityException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val o = orb ?: return
        val lp = params ?: return
        val (w, h) = screenBounds()
        val minY = topSafeY()
        val maxY = (h - dp(140)).coerceAtLeast(minY)
        lp.x = if (lp.x < w / 2) 0 else (w - lp.width).coerceAtLeast(0)
        lp.y = lp.y.coerceIn(minY, maxY)
        runCatching { wm.updateViewLayout(o, lp) }
    }

    override fun onDestroy() {
        orb?.let { runCatching { wm.removeView(it) } }
        orb = null
        params = null
        active = null
        super.onDestroy()
    }

    companion object {
        var active: Orb? = null
    }
}
