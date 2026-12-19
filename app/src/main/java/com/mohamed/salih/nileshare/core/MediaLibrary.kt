package com.mohamed.salih.nileshare.core

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

data class MediaItem(
    val uri: Uri,
    val name: String,
    val size: Long,
    val mime: String,
    val dateAdded: Long
)

/**
 * The phone's own content, read through MediaStore. Nothing is copied or
 * uploaded; the URIs are handed straight to the share sheet or the transfer.
 */
object MediaLibrary {

    fun permissionsFor(category: String): Array<String> {
        if (Build.VERSION.SDK_INT >= 33) {
            return when (category) {
                "image" -> arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES)
                "video" -> arrayOf(android.Manifest.permission.READ_MEDIA_VIDEO)
                "audio" -> arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO)
                else -> emptyArray()
            }
        }
        return arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun photos(ctx: Context): List<MediaItem> =
        query(ctx, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null, null)

    fun videos(ctx: Context): List<MediaItem> =
        query(ctx, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null, null)

    fun audio(ctx: Context): List<MediaItem> =
        query(ctx, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null, null)

    fun documents(ctx: Context): List<MediaItem> {
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL"
        val args = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_NONE.toString())
        return query(ctx, MediaStore.Files.getContentUri("external"), selection, args)
            .filter { it.mime.contains("pdf") || it.mime.contains("word") || it.mime.contains("sheet") ||
                it.mime.contains("excel") || it.mime.contains("presentation") || it.mime.startsWith("text/") }
    }

    fun apkFiles(ctx: Context): List<MediaItem> {
        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%.apk")
        return query(ctx, MediaStore.Files.getContentUri("external"), selection, args)
            .filter { it.name.endsWith(".apk", ignoreCase = true) }
    }

    private fun query(ctx: Context, collection: Uri, selection: String?, args: Array<String>?): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_ADDED
        )
        try {
            ctx.contentResolver.query(collection, projection, selection, args, MediaStore.MediaColumns.DATE_ADDED + " DESC")?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                while (c.moveToNext() && out.size < 400) {
                    val id = c.getLong(idCol)
                    out.add(
                        MediaItem(
                            ContentUris.withAppendedId(collection, id),
                            c.getString(nameCol) ?: "ملف",
                            c.getLong(sizeCol),
                            c.getString(mimeCol) ?: "application/octet-stream",
                            c.getLong(dateCol) * 1000
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        } catch (e: Exception) {
            return emptyList()
        }
        return out
    }
}
