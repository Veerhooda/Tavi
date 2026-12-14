package dev.relay

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.ConsumerIrManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.TrafficStats
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Process
import java.util.Locale

object Hardware {
    fun canVerifyBiometric(context: Context): Boolean {
        val bm = context.getSystemService(BiometricManager::class.java) ?: return false
        return runCatching {
            val status = if (Build.VERSION.SDK_INT >= 30) {
                bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
            } else {
                @Suppress("DEPRECATION")
                bm.canAuthenticate()
            }
            status == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }

    fun authenticateExport(
        activity: Activity,
        title: String = "Confirm local handoff",
        subtitle: String = "Verify with fingerprint before exporting",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canVerifyBiometric(activity)) {
            onSuccess()
            return
        }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton("Cancel", activity.mainExecutor) { _, _ -> onError("Verification cancelled") }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    onError(errString?.toString() ?: "Verification cancelled")
                }
            }
        )
    }

    fun parseNdefTextPayload(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val status = payload[0].toInt()
        val langLen = status and 0x3F
        if (1 + langLen > payload.size) return null
        val charset = if ((status and 0x80) == 0) Charsets.UTF_8 else Charsets.UTF_16
        return String(payload, 1 + langLen, payload.size - 1 - langLen, charset).trim().takeIf { it.isNotEmpty() }
    }

    fun parseNfcIntent(intent: Intent?): String? {
        if (intent == null) return null
        @Suppress("DEPRECATION")
        val raw = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES) ?: return null
        val texts = raw.filterIsInstance<NdefMessage>().flatMap { msg ->
            msg.records.mapNotNull { rec ->
                when {
                    rec.tnf == android.nfc.NdefRecord.TNF_WELL_KNOWN && rec.type.contentEquals(android.nfc.NdefRecord.RTD_TEXT) ->
                        parseNdefTextPayload(rec.payload)
                    rec.tnf == android.nfc.NdefRecord.TNF_WELL_KNOWN && rec.type.contentEquals(android.nfc.NdefRecord.RTD_URI) ->
                        rec.toUri()?.toString()
                    rec.tnf == android.nfc.NdefRecord.TNF_MIME_MEDIA ->
                        String(rec.payload, Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
                    else -> null
                }
            }
        }
        return texts.joinToString(" ").trim().takeIf { it.isNotEmpty() }
    }

    fun hasIrBlaster(context: Context): Boolean = runCatching {
        context.getSystemService(ConsumerIrManager::class.java)?.hasIrEmitter() == true
    }.getOrDefault(false)

    fun pulseIrTest(context: Context): Boolean = runCatching {
        val ir = context.getSystemService(ConsumerIrManager::class.java) ?: return false
        if (!ir.hasIrEmitter()) return false
        // Standard 38 kHz NEC test frame pattern for appliance check in field visits.
        ir.transmit(38000, intArrayOf(9000, 4500, 560, 560, 560, 1690, 560, 560, 560, 1690, 560, 560))
        true
    }.getOrDefault(false)

    fun hasNfc(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC) &&
            NfcAdapter.getDefaultAdapter(context) != null

    fun telemetrySummary(context: Context): String {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val totalGb = String.format(Locale.US, "%.1f", mem.totalMem / (1024.0 * 1024.0 * 1024.0))
        val availGb = String.format(Locale.US, "%.1f", mem.availMem / (1024.0 * 1024.0 * 1024.0))
        val speed = if (Models.lastTokPerSec > 0f) String.format(Locale.US, "%.1f tok/s", Models.lastTokPerSec) else "Ready"

        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempC = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1) / 10f
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val power = if (plugged != 0) "AC/Bypass ready" else "Battery"
        val tempStr = if (tempC > 0f) String.format(Locale.US, "%.1f°C", tempC) else "—"

        val uid = Process.myUid()
        val rx = TrafficStats.getUidRxBytes(uid).let { if (it < 0L) 0L else it }
        val tx = TrafficStats.getUidTxBytes(uid).let { if (it < 0L) 0L else it }
        val netBytes = rx + tx

        return "$speed · RAM $availGb / $totalGb GB · $tempStr ($power) · ${netBytes} B net"
    }

    fun capabilitySummary(context: Context): String {
        val bio = if (canVerifyBiometric(context)) "Fingerprint ready" else "Fingerprint unset"
        val nfc = if (hasNfc(context)) "NFC ready" else "NFC off/none"
        val ir = if (hasIrBlaster(context)) "IR blaster ready" else "No IR"
        return "$bio · $nfc · $ir"
    }
}

