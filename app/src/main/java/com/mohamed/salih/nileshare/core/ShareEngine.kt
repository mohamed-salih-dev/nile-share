package com.mohamed.salih.nileshare.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ShareEngine {

    fun mimeFor(filter: String): String = when (filter) {
        "image" -> "image/*"
        "video" -> "video/*"
        "audio" -> "audio/*"
        "apk" -> "application/vnd.android.package-archive"
        else -> "*/*"
    }

    fun shareUris(ctx: Context, uris: List<Uri>, mime: String, title: String) {
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uris[0])
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        launch(ctx, intent, title)
    }

    fun shareText(ctx: Context, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launch(ctx, intent, title)
    }

    fun shareApk(ctx: Context, pkg: String): Boolean {
        val info = try {
            ctx.packageManager.getApplicationInfo(pkg, 0)
        } catch (e: Exception) {
            return false
        }
        val src = File(info.sourceDir)
        if (!src.exists() || !src.canRead()) return false
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val dest = File(dir, safeName(info.loadLabel(ctx.packageManager).toString()) + ".apk")
        return try {
            src.inputStream().use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", dest)
            shareUris(ctx, listOf(uri), "application/vnd.android.package-archive", dest.name)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun displayName(ctx: Context, uri: Uri): String {
        var name: String? = null
        try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0)
                }
        } catch (e: Exception) {
            name = null
        }
        return name ?: (uri.lastPathSegment ?: "file")
    }

    private fun safeName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(48).ifEmpty { "file" }

    private fun launch(ctx: Context, intent: Intent, title: String) {
        try {
            ctx.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // no app can handle it
        }
    }
}
