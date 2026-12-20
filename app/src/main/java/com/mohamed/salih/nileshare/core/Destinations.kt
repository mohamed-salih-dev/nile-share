package com.mohamed.salih.nileshare.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.mohamed.salih.nileshare.R
import java.io.File

/** A public collection the app can write into through MediaStore, with no storage permission. */
data class DestCollection(val id: String, val labelRes: Int, val base: String)

/**
 * Destination folders for received files, built only from public MediaStore
 * collections. No SAF, no MANAGE_EXTERNAL_STORAGE, no arbitrary paths: those
 * writes would fail on Android 11 and would only produce another error screen.
 */
object Destinations {

    val all = listOf(
        DestCollection("download", R.string.dest_download, "Download"),
        DestCollection("pictures", R.string.dest_pictures, "Pictures"),
        DestCollection("dcim", R.string.dest_dcim, "DCIM"),
        DestCollection("movies", R.string.dest_movies, "Movies"),
        DestCollection("music", R.string.dest_music, "Music"),
        DestCollection("documents", R.string.dest_documents, "Documents")
    )

    fun byId(id: String?): DestCollection? = all.firstOrNull { it.id == id }

    /**
     * Whether the app can really write into this collection. Below Android 10
     * there is no permission-free MediaStore write, so nothing is offered as writable.
     */
    fun writable(c: DestCollection): Boolean = Build.VERSION.SDK_INT >= 29

    fun pathOf(c: DestCollection, sub: String): String =
        if (sub.isBlank()) c.base else c.base + "/" + sub

    /** Subfolders that already exist under this collection and that MediaStore can see. */
    fun subFolders(ctx: Context, c: DestCollection): List<String> {
        val out = sortedSetOf<String>()
        try {
            val uri = MediaStore.Files.getContentUri("external")
            ctx.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { cur ->
                var n = 0
                while (cur.moveToNext() && n < 4000) {
                    n++
                    val rel = cur.getString(0)?.trim('/') ?: continue
                    if (!rel.startsWith(c.base + "/")) continue
                    val first = rel.removePrefix(c.base + "/").substringBefore('/')
                    if (first.isNotBlank()) out.add(first)
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out.take(24).toList()
    }

    /**
     * Makes the folder really exist as soon as it is chosen. MediaStore only
     * materialises a directory when a file is written into it, so a fresh
     * Download/test would be invisible in his file manager until the first file
     * arrived. We drop a hidden zero-byte ".nomedia" marker in the collection's
     * own provider, which creates the directory, keeps it out of the gallery and
     * proves the write path works right now instead of at the first transfer.
     */
    fun ensureFolder(ctx: Context, c: DestCollection, sub: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        if (sub.isBlank()) return true
        clearLegacyMarker(ctx, c, sub)
        if (subFolders(ctx, c).contains(sub)) return true
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, MARKER)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, pathOf(c, sub))
        }
        return try {
            val row = ctx.contentResolver.insert(MediaStore.Files.getContentUri("external"), values) ?: return false
            ctx.contentResolver.openOutputStream(row)?.use { it.flush() } ?: return false
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Older builds dropped a ".nomedia" into the chosen folder. In Pictures or
     * DCIM that hides every photo the user receives from the gallery, so remove
     * our own zero-byte marker when we find one in the destination.
     */
    private fun clearLegacyMarker(ctx: Context, c: DestCollection, sub: String) {
        try {
            val rel = pathOf(c, sub).trimEnd('/') + "/"
            val uri = MediaStore.Files.getContentUri("external")
            ctx.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
                "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?",
                arrayOf(rel, ".nomedia"),
                null
            )?.use { cur ->
                while (cur.moveToNext()) {
                    if (cur.getLong(1) <= 0L) {
                        val row = android.content.ContentUris.withAppendedId(uri, cur.getLong(0))
                        try { ctx.contentResolver.delete(row, null, null) } catch (e: Exception) { }
                    }
                }
            }
        } catch (e: Exception) {
            // best effort
        }
    }

    /**
     * A zero-byte dotfile. Creating it is what makes MediaStore materialise the
     * directory, but unlike ".nomedia" it does not hide the folder's real files
     * from the gallery, and being a dotfile it never shows up as a stray item.
     */
    private const val MARKER = ".zoharyshare"

    private fun collectionUri(c: DestCollection, mime: String): Uri {
        val m = mime.lowercase()
        return when {
            m.startsWith("image/") && (c.base == "Pictures" || c.base == "DCIM") ->
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            m.startsWith("video/") && (c.base == "Movies" || c.base == "DCIM") ->
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            m.startsWith("audio/") && c.base == "Music" ->
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri("external")
        }
    }

    /** Copies a file into the chosen collection/subfolder. Returns the visible path, or null. */
    fun save(ctx: Context, src: File, name: String, mime: String, c: DestCollection, sub: String): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        val rel = pathOf(c, sub)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (mime.isBlank()) "application/octet-stream" else mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
        }
        return try {
            val uri = ctx.contentResolver.insert(collectionUri(c, mime), values) ?: return null
            ctx.contentResolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            "$rel/$name"
        } catch (e: Exception) {
            null
        }
    }
}
