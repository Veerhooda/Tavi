package dev.relay

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

internal object DeliverableExporter {
    enum class Format(val extension: String, val mimeType: String) {
        MARKDOWN("md", "text/markdown"),
        TEXT("txt", "text/plain")
    }

    fun safeFileName(title: String): String {
        val cleaned = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
        return cleaned.ifBlank { "tavi-draft" }
    }

    fun markdown(title: String, content: String): String {
        val heading = title.trim().ifBlank { "Tavi draft" }
        return "# $heading\n\n${content.trim()}\n"
    }

    fun plainText(content: String): String = content.trim() + "\n"

    fun write(context: Context, title: String, content: String, format: Format): Uri {
        require(content.isNotBlank()) { "Nothing to export" }
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(directory, "${safeFileName(title)}-${System.currentTimeMillis()}.${format.extension}")
        val output = when (format) {
            Format.MARKDOWN -> markdown(title, content)
            Format.TEXT -> plainText(content)
        }
        file.writeText(output, Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "dev.relay.camera", file)
    }
}
