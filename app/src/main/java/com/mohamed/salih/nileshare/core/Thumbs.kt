package com.mohamed.salih.nileshare.core

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Small cached thumbnails for the grids. Never decodes a full-size photo into the tile. */
object Thumbs {
    private val cache = LruCache<String, ImageBitmap>(160)

    fun get(ctx: Context, uri: Uri, px: Int = 220): ImageBitmap? {
        val key = "$uri@$px"
        cache.get(key)?.let { return it }
        var bitmap: ImageBitmap? = null
        if (Build.VERSION.SDK_INT >= 29) {
            bitmap = try {
                ctx.contentResolver.loadThumbnail(uri, android.util.Size(px, px), null)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
        if (bitmap == null) bitmap = decode(ctx, uri, px)
        if (bitmap != null) cache.put(key, bitmap)
        return bitmap
    }

    private fun decode(ctx: Context, uri: Uri, px: Int): ImageBitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= px) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}
