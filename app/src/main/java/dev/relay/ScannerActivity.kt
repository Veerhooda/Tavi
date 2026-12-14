package dev.relay

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.concurrent.Executors

class ScannerActivity : Activity(), LifecycleOwner {
    private lateinit var registry: LifecycleRegistry
    override fun getLifecycle(): Lifecycle = registry

    private lateinit var previewView: PreviewView
    private lateinit var liveTextView: TextView
    private lateinit var zoomInfoView: TextView
    private lateinit var useLiveBtn: TextView
    private val zoomButtons = mutableListOf<Pair<Float, TextView>>()

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val latinClient by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    @Volatile private var latestLiveText = ""
    @Volatile private var lastAnalyzedMs = 0L
    private var selectedZoom = 1f
    private var shotFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registry = LifecycleRegistry(this)
        registry.currentState = Lifecycle.State.CREATED

        val root = FrameLayout(this).apply {
            setBackgroundColor(0xff080c17.toInt())
            insets()
        }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        root.addView(previewView, FrameLayout.LayoutParams(-1, -1))

        val overlay = col().apply { p(14) }
        val topBar = overlay.row()
        topBar.action("Close") { setResult(RESULT_CANCELED); finish() }
        topBar.label("Live Scanner", 19).apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.5f)
        }
        topBar.action("System Cam") {
            setResult(RESULT_OK, Intent().putExtra("fallback_system_camera", true))
            finish()
        }

        overlay.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))

        val hud = col().apply {
            background = bg(0xdc10121a.toInt(), 22)
            p(14, 12)
        }
        zoomInfoView = hud.label("Optical Zoom · 1.0x", 13, mint)
        liveTextView = hud.label("Aim at text, bill, or serial tag…", 15, Color.WHITE).apply {
            maxLines = 4
        }
        useLiveBtn = hud.action("Use live text", primary = false) {
            val txt = latestLiveText.trim()
            if (txt.isBlank()) {
                msg("Hold steady to read text first")
            } else {
                setResult(RESULT_OK, Intent().putExtra("live_text", txt))
                finish()
            }
        }.apply { visibility = View.GONE }

        val zoomRow = hud.row()
        listOf(1f to "1x", 2f to "2x", 3f to "3x Periscope").forEach { (ratio, title) ->
            val btn = zoomRow.action(title) { applyZoom(ratio) }
            zoomButtons += ratio to btn
        }
        hud.action("Capture & Scan", primary = true) { capturePhoto() }

        overlay.addView(hud, LinearLayout.LayoutParams(-1, -2))
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        startCamera()
    }

    private fun applyZoom(desired: Float) {
        selectedZoom = desired
        val cam = camera ?: return
        val state = cam.cameraInfo.zoomState.value
        val maxZ = state?.maxZoomRatio ?: desired
        val minZ = state?.minZoomRatio ?: 1f
        val target = desired.coerceIn(minZ, maxZ)
        cam.cameraControl.setZoomRatio(target)
        val clampedNote = if (desired > maxZ) " (max ${String.format(java.util.Locale.US, "%.1fx", maxZ)})" else ""
        zoomInfoView.text = "Zoom · ${String.format(java.util.Locale.US, "%.1fx", target)}$clampedNote"
        zoomButtons.forEach { (r, v) ->
            v.background = bg(if (r == desired) taviBlue else 0xff292e3b.toInt(), 28)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCapture = capture

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { proxy ->
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastAnalyzedMs < 450L) {
                        proxy.close()
                        return@setAnalyzer
                    }
                    lastAnalyzedMs = now
                    val bmp = try {
                        proxy.toBitmap()
                    } catch (_: Throwable) {
                        proxy.close()
                        return@setAnalyzer
                    }
                    try {
                        val img = InputImage.fromBitmap(bmp, proxy.imageInfo.rotationDegrees)
                        val res = Tasks.await(latinClient.process(img)).text.trim()
                        if (res.isNotBlank()) {
                            latestLiveText = res
                            val serials = Workflows.serials(res)
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed) {
                                    liveTextView.text = if (serials.isNotEmpty()) {
                                        "Detected: ${serials.joinToString(", ")}\n${res.take(140)}"
                                    } else res.take(160)
                                    useLiveBtn.visibility = View.VISIBLE
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        // Ignore transient analyzer frame errors
                    } finally {
                        bmp.recycle()
                        proxy.close()
                    }
                }

                provider.unbindAll()
                camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture, analysis)
                applyZoom(selectedZoom)
            }.onFailure {
                msg("Camera preview unavailable")
                setResult(RESULT_OK, Intent().putExtra("fallback_system_camera", true))
                finish()
            }
        }, mainExecutor)
    }

    private fun capturePhoto() {
        val capture = imageCapture ?: return
        val dir = File(cacheDir, "shots").apply { mkdirs() }
        shotFile?.delete()
        val outFile = File.createTempFile("scan", ".jpg", dir).also { shotFile = it }
        val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
        capture.takePicture(
            opts,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val uri: Uri = FileProvider.getUriForFile(this@ScannerActivity, "dev.relay.camera", outFile)
                    setResult(RESULT_OK, Intent().setData(uri))
                    finish()
                }

                override fun onError(exception: ImageCaptureException) {
                    msg("Capture failed: ${exception.message ?: "try again"}")
                }
            }
        )
    }

    override fun onStart() {
        super.onStart()
        registry.currentState = Lifecycle.State.STARTED
    }

    override fun onResume() {
        super.onResume()
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onPause() {
        registry.currentState = Lifecycle.State.STARTED
        super.onPause()
    }

    override fun onStop() {
        registry.currentState = Lifecycle.State.CREATED
        super.onStop()
    }

    override fun onDestroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        runCatching { latinClient.close() }
        analysisExecutor.shutdownNow()
        super.onDestroy()
    }
}
