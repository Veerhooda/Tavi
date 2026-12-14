package dev.relay

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Environment
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object Models {
    val worker = Executors.newSingleThreadExecutor()
    private val loaded = AtomicBoolean(false)

    @Volatile var lastTokens: Int = 0
        private set
    @Volatile var lastElapsedMs: Long = 0
        private set
    @Volatile var lastTokPerSec: Float = 0f
        private set

    interface TokenSink {
        fun onChunk(bytes: ByteArray)
    }

    fun file(c: Context, name: String) = File(c.filesDir, name)

    fun find(c: Context, name: String): File? {
        val candidates = buildList {
            add(File(c.filesDir, name))
            c.getExternalFilesDir(null)?.let { add(File(it, name)) }
            @Suppress("DEPRECATION")
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            add(File(downloads, "Tavi/$name"))
            add(File("/sdcard/Download/Tavi/$name"))
        }
        return candidates.firstOrNull { it.isFile && it.canRead() && it.length() > 0L }
    }

    fun importModel(c: Context, name: String, uri: Uri): File {
        val target = file(c, name)
        val tmp = File(c.filesDir, "$name.part")
        c.contentResolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { out -> input.copyTo(out, 65536) }
        } ?: error("Cannot read selected file")
        require(tmp.length() > 0L) { "Selected file is empty" }
        if (target.exists()) target.delete()
        check(tmp.renameTo(target)) { "Could not store $name locally" }
        return target
    }

    private fun ensureLib() {
        if (loaded.compareAndSet(false, true)) {
            try {
                System.loadLibrary("relay")
            } catch (t: Throwable) {
                loaded.set(false)
                throw t
            }
        }
    }

    private external fun cancel()
    private external fun lastTokens(): Int
    private external fun lastElapsedMs(): Long
    fun interrupt() {
        if (loaded.get()) runCatching { cancel() }
    }

    private external fun generate(path: ByteArray, input: ByteArray, limit: Int, grammar: ByteArray?): ByteArray?
    private external fun generateStream(path: ByteArray, input: ByteArray, limit: Int, grammar: ByteArray?, callback: TokenSink?): ByteArray?
    private external fun transcribe(path: ByteArray, samples: FloatArray): ByteArray?

    private fun path(c: Context, name: String): ByteArray {
        val f = find(c, name) ?: error("Install $name via scripts/install.sh or import from storage")
        ensureLib()
        return f.path.toByteArray()
    }

    private fun recordTelemetry() {
        val t = runCatching { lastTokens() }.getOrDefault(0)
        val ms = runCatching { lastElapsedMs() }.getOrDefault(0L)
        lastTokens = t
        lastElapsedMs = ms
        lastTokPerSec = if (ms > 0L && t > 0) (t * 1000f / ms) else 0f
    }

    fun complete(c: Context, prompt: String, grammar: String, onStream: ((String) -> Unit)? = null): String {
        val modelPath = path(c, "nanbeige.gguf")
        val raw = if (onStream == null) {
            generate(modelPath, prompt.toByteArray(), 480, grammar.toByteArray())
        } else {
            val acc = StringBuilder()
            val sink = object : TokenSink {
                override fun onChunk(bytes: ByteArray) {
                    acc.append(bytes.decodeToString())
                    onStream(acc.toString())
                }
            }
            generateStream(modelPath, prompt.toByteArray(), 480, grammar.toByteArray(), sink)
        }
        recordTelemetry()
        return raw?.decodeToString()?.trim()?.takeIf { it.isNotBlank() }
            ?: error("No valid generation. Shorten input or check the model.")
    }

    internal fun hostTurn(path: String, prompt: String, grammar: String): String {
        loaded.set(true)
        return requireNotNull(generate(path.toByteArray(), prompt.toByteArray(), 480, grammar.toByteArray())).decodeToString()
            .also { recordTelemetry() }
    }

    internal fun hostSpeech(path: String, pcm: FloatArray): String {
        loaded.set(true)
        return requireNotNull(transcribe(path.toByteArray(), pcm)).decodeToString()
    }

    internal fun smoke(c: Context) = generate(path(c, "nanbeige.gguf"), "One, two,".toByteArray(), 2, null)?.decodeToString()

    fun hear(c: Context, samples: FloatArray) = transcribe(path(c, "whisper-small.bin"), samples)?.decodeToString()?.trim()
        ?.takeIf { it.isNotBlank() } ?: error("No speech recognized. Try again or type.")

    @Volatile private var detector: Interpreter? = null
    @Volatile private var cachedLabels: List<String>? = null
    @Volatile private var cachedModelBuffer: ByteBuffer? = null
    private val detectorLock = Any()

    private fun getDetector(c: Context): Pair<Interpreter, List<String>> {
        detector?.let { d -> cachedLabels?.let { l -> return d to l } }
        synchronized(detectorLock) {
            detector?.let { d -> cachedLabels?.let { l -> return d to l } }
            val bytes = c.assets.open("detect.tflite").use { it.readBytes() }
            val labels = c.assets.open("labels.txt").bufferedReader().use { it.readLines() }
            val model = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply { put(bytes); rewind() }
            val opts = Interpreter.Options().setUseXNNPACK(true).setNumThreads(4)
            val interp = try {
                Interpreter(model, opts).apply { allocateTensors() }
            } catch (_: Throwable) {
                model.rewind()
                Interpreter(model, Interpreter.Options().setUseXNNPACK(false).setNumThreads(2)).apply { allocateTensors() }
            }
            cachedModelBuffer = model
            detector = interp
            cachedLabels = labels
            return interp to labels
        }
    }

    data class Scan(val text: String, val objects: String, val preview: Bitmap)

    fun scan(c: Context, uri: Uri): Scan {
        require(uri.scheme == "content")
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            val max = maxOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize(((max + 1599) / 1600).coerceAtLeast(1))
        }
        return scanBitmap(c, bitmap)
    }

    fun scanBitmap(c: Context, bitmap: Bitmap): Scan {
        val input = InputImage.fromBitmap(bitmap, 0)
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val latinText = try {
            Tasks.await(latin.process(input)).text
        } finally {
            latin.close()
        }
        val devText = runCatching {
            val dev = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
            try {
                Tasks.await(dev.process(input)).text
            } finally {
                dev.close()
            }
        }.getOrDefault("")
        val hasDevanagari = Regex("""[\u0900-\u097F]""").containsMatchIn(devText)
        val text = when {
            hasDevanagari && latinText.isBlank() -> devText
            hasDevanagari -> {
                val seen = latinText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                val extra = devText.lines().map { it.trim() }.filter { it.isNotEmpty() && it !in seen }
                if (extra.isEmpty()) latinText else (listOf(latinText.trim()) + extra).filter { it.isNotEmpty() }.joinToString("\n")
            }
            else -> latinText
        }

        val objects = runCatching {
            val (engine, labels) = getDetector(c)
            val rgb = ByteBuffer.allocateDirect(320 * 320 * 3).order(ByteOrder.nativeOrder())
            val pixels = IntArray(320 * 320)
            val scaled = Bitmap.createScaledBitmap(bitmap, 320, 320, true)
            try {
                scaled.getPixels(pixels, 0, 320, 0, 0, 320, 320)
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
            for (p in pixels) {
                rgb.put((p shr 16).toByte())
                rgb.put((p shr 8).toByte())
                rgb.put(p.toByte())
            }
            rgb.rewind()
            synchronized(detectorLock) {
                val n = engine.getOutputTensor(0).shape()[1]
                val boxes = Array(1) { Array(n) { FloatArray(4) } }
                val classes = Array(1) { FloatArray(n) }
                val scores = Array(1) { FloatArray(n) }
                val count = FloatArray(1)
                engine.runForMultipleInputsOutputs(arrayOf(rgb), mapOf(0 to boxes, 1 to classes, 2 to scores, 3 to count))
                val canvas = Canvas(bitmap)
                val paint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = mint }
                (0 until count[0].toInt().coerceAtMost(n)).filter { scores[0][it] > .42f }.take(5).joinToString { i ->
                    val b = boxes[0][i]
                    canvas.drawRect(b[1] * bitmap.width, b[0] * bitmap.height, b[3] * bitmap.width, b[2] * bitmap.height, paint)
                    labels.getOrElse(classes[0][i].toInt()) { "object" }
                }.ifEmpty { "No confident objects" }
            }
        }.getOrElse { "Object detection unavailable • ${it.message?.take(90)}" }
        return Scan(text, objects, bitmap)
    }
}
