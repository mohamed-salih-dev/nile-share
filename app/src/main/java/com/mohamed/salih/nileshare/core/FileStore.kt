package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File

data class StoredFile(
    val file: File,
    val name: String,
    val size: Long,
    val mime: String,
    val time: Long,
    val direction: String
) {
    val category: String
        get() = when {
            mime.startsWith("image/") -> "image"
            mime.startsWith("video/") -> "video"
            mime.startsWith("audio/") -> "audio"
            mime == "application/vnd.android.package-archive" -> "apk"
            mime.startsWith("text/") -> "docs"
            mime.contains("pdf") || mime.contains("word") || mime.contains("sheet") ||
                mime.contains("excel") || mime.contains("presentation") -> "docs"
            else -> "other"
        }
}

/**
 * Files the app itself holds. Received files are copied here so they survive
 * after the sending app closes; nothing else on the device is touched.
 */
class FileStore(ctx: Context) {
    private val root = File(ctx.applicationContext.filesDir, "files")

    private fun dirFor(direction: String) = File(root, direction).apply { mkdirs() }

    fun save(ctx: Context, uri: Uri, direction: String): StoredFile? {
        val resolver = ctx.contentResolver
        val name = ShareEngine.displayName(ctx, uri)
        val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifEmpty { "file" }
        val target = unique(dirFor(direction), safe)
        return try {
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            } ?: return null
            describe(target, direction)
        } catch (e: Exception) {
            null
        }
    }

    fun saveBytes(bytes: ByteArray, name: String, mime: String, direction: String): StoredFile? = try {
        val target = unique(dirFor(direction), name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80))
        target.writeBytes(bytes)
        describe(target, direction)
    } catch (e: Exception) {
        null
    }

    fun list(direction: String = "in"): List<StoredFile> =
        dirFor(direction).listFiles()
            // A file still arriving is not a file he has: it is a .part until it
            // is whole, and it never shows in the list or in any count.
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.map { describe(it, direction) }
            ?.sortedByDescending { it.time } ?: emptyList()

    fun delete(entry: StoredFile): Boolean = entry.file.delete()

    private fun unique(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (f.exists()) {
            f = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
            i++
        }
        return f
    }

    private fun describe(file: File, direction: String): StoredFile {
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        return StoredFile(file, file.name, file.length(), mime, file.lastModified(), direction)
    }
}
