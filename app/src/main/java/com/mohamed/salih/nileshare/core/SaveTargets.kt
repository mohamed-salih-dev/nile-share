package com.mohamed.salih.nileshare.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

enum class SaveTarget(val id: String) {
    APP("app"),
    DOWNLOADS("downloads"),
    PICTURES("pictures"),
    CUSTOM("custom");

    companion object {
        fun from(id: String?): SaveTarget = entries.firstOrNull { it.id == id } ?: APP
    }
}

/**
 * Where saved files go. None of these needs a system folder picker:
 * the app folder is private storage, and Downloads/Pictures are written through
 * MediaStore on Android 10+, which needs no storage permission at all.
 */
object SaveTargets {

    const val FOLDER = "Zohary Share"

    fun available(target: SaveTarget): Boolean = when (target) {
        SaveTarget.APP -> true
        SaveTarget.DOWNLOADS, SaveTarget.PICTURES, SaveTarget.CUSTOM -> Build.VERSION.SDK_INT >= 29
    }

    fun locationText(ctx: Context, target: SaveTarget, prefs: Prefs? = null): String = when (target) {
        SaveTarget.APP -> appFolder(ctx)?.absolutePath ?: "—"
        SaveTarget.DOWNLOADS -> "Download/$FOLDER"
        SaveTarget.PICTURES -> "Pictures/$FOLDER"
        SaveTarget.CUSTOM -> {
            val c = Destinations.byId(prefs?.destCollection) ?: Destinations.all.first()
            Destinations.pathOf(c, prefs?.destSub ?: "")
        }
    }

    fun appFolder(ctx: Context): File? =
        ctx.getExternalFilesDir(null) ?: ctx.filesDir

    /** Copies a file the app already holds into the chosen location. Returns a readable location, or null. */
    fun export(ctx: Context, file: File, mime: String, target: SaveTarget): String? {
        if (target == SaveTarget.APP) {
            val dir = File(appFolder(ctx) ?: return null, FOLDER)
            dir.mkdirs()
            return try {
                val dest = unique(dir, file.name)
                file.inputStream().use { input -> dest.outputStream().use { out -> input.copyTo(out) } }
                dest.absolutePath
            } catch (e: Exception) {
                null
            }
        }
        if (Build.VERSION.SDK_INT < 29) return null
        val images = target == SaveTarget.PICTURES && mime.startsWith("image/")
        val collection: Uri = if (images) {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        }
        val relative = if (images) {
            Environment.DIRECTORY_PICTURES + "/" + FOLDER
        } else {
            Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (mime.isBlank()) "application/octet-stream" else mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
        }
        return try {
            val uri = ctx.contentResolver.insert(collection, values) ?: return null
            ctx.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            "$relative/${file.name}"
        } catch (e: Exception) {
            null
        }
    }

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
}
