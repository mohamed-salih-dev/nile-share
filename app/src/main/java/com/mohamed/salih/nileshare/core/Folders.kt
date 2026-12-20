package com.mohamed.salih.nileshare.core

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

data class FolderNode(val path: String, val name: String, val count: Int)

data class Entry(val path: String, val item: MediaItem)

/**
 * The phone's folder tree as MediaStore sees it. Built from RELATIVE_PATH on
 * Android 10+ (no storage permission needed for the app's own visible media) and
 * from the absolute path below that. Folders MediaStore cannot see never appear,
 * so nothing shows up empty and misleading.
 */
object Folders {

    private const val LIMIT = 6000

    fun snapshot(ctx: Context): List<Entry> {
        val out = mutableListOf<Entry>()
        val collection = MediaStore.Files.getContentUri("external")
        val projection = if (Build.VERSION.SDK_INT >= 29) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.RELATIVE_PATH
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.DATA
            )
        }
        try {
            ctx.contentResolver.query(collection, projection, null, null, MediaStore.MediaColumns.DATE_ADDED + " DESC")?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val pathCol = c.getColumnIndexOrThrow(if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA)
                while (c.moveToNext() && out.size < LIMIT) {
                    val mime = c.getString(mimeCol) ?: continue
                    val raw = c.getString(pathCol) ?: continue
                    val folder = normalise(raw, Build.VERSION.SDK_INT >= 29)
                    if (folder.isEmpty()) continue
                    val id = c.getLong(idCol)
                    out.add(
                        Entry(
                            folder,
                            MediaItem(
                                ContentUris.withAppendedId(collection, id),
                                c.getString(nameCol) ?: "ملف",
                                c.getLong(sizeCol),
                                mime,
                                c.getLong(dateCol) * 1000
                            )
                        )
                    )
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out
    }

    private fun normalise(raw: String, relative: Boolean): String {
        if (!relative) {
            val idx = raw.lastIndexOf('/')
            if (idx <= 0) return ""
            val dir = raw.substring(0, idx)
            val marker = "/storage/emulated/0/"
            return when {
                dir.startsWith(marker) -> dir.removePrefix(marker).trim('/')
                dir.startsWith("/storage/") -> dir.substringAfter("/storage/").substringAfter('/').trim('/')
                else -> dir.trim('/')
            }
        }
        return raw.trim('/')
    }

    fun roots(entries: List<Entry>): List<FolderNode> {
        return entries.groupBy { it.path.substringBefore('/') }
            .map { (name, list) -> FolderNode(name, name, list.size) }
            .filter { it.name.isNotBlank() }
            .sortedByDescending { it.count }
    }

    fun children(entries: List<Entry>, path: String): List<FolderNode> {
        val rows = entries.filter { it.path == path || it.path.startsWith("$path/") }
        return rows.groupBy { row ->
            val rest = row.path.removePrefix(path).trim('/')
            if (rest.isEmpty()) "" else rest.substringBefore('/')
        }.filterKeys { it.isNotEmpty() }
            .map { (name, list) -> FolderNode("$path/$name", name, list.size) }
            .sortedByDescending { it.count }
    }

    fun files(entries: List<Entry>, path: String): List<MediaItem> =
        entries.filter { it.path == path }.map { it.item }

    /** Files anywhere under a folder, used when the folder itself holds none. */
    fun filesUnder(entries: List<Entry>, path: String): List<MediaItem> =
        entries.filter { it.path == path || it.path.startsWith("$path/") }.map { it.item }
}
