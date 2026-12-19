package com.mohamed.salih.nileshare.core

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.ContactsContract

data class AppEntry(val label: String, val pkg: String, val icon: Drawable)

object AppsRepo {
    fun installed(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            pm.queryIntentActivities(intent, 0)
        } catch (e: Exception) {
            emptyList()
        }
        return resolved.mapNotNull { ri ->
            val ai = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
            val label = try { ai.loadLabel(pm).toString() } catch (e: Exception) { ai.packageName }
            val icon = try { ai.loadIcon(pm) } catch (e: Exception) { null }
            AppEntry(label, ai.packageName, icon ?: pm.defaultActivityIcon)
        }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    }

    fun playLink(pkg: String): String = "https://play.google.com/store/apps/details?id=$pkg"

    /** Copies the installed APK into app cache and returns a shareable URI, or null when Android blocks reading it. */
    fun apkUri(ctx: Context, pkg: String): Uri? {
        return try {
            val info = ctx.packageManager.getApplicationInfo(pkg, 0)
            val src = java.io.File(info.sourceDir)
            if (!src.exists() || !src.canRead()) return null
            val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }
            val name = (try { info.loadLabel(ctx.packageManager).toString() } catch (e: Exception) { pkg })
                .replace(Regex("[^A-Za-z0-9._-]"), "_").take(48)
            val dest = java.io.File(dir, "$name.apk")
            src.inputStream().use { input -> dest.outputStream().use { out -> input.copyTo(out) } }
            androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", dest)
        } catch (e: Exception) {
            null
        }
    }
}

object ContactsHelper {
    fun toVCard(ctx: Context, uri: Uri): String? {
        val id = uri.lastPathSegment ?: return null
        val cr = ctx.contentResolver
        var name = ""
        try {
            cr.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), "_id=?", arrayOf(id), null)
                ?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: "" }
        } catch (e: Exception) {
            return null
        }
        if (name.isBlank()) return null
        val sb = StringBuilder()
        sb.append("BEGIN:VCARD\nVERSION:3.0\n")
        sb.append("FN:").append(name).append('\n')
        sb.append("N:").append(name).append(";;;;\n")
        try {
            cr.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?",
                arrayOf(id), null
            )?.use { c ->
                while (c.moveToNext()) {
                    val num = c.getString(0) ?: continue
                    sb.append("TEL;TYPE=CELL:").append(num).append('\n')
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        try {
            cr.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                ContactsContract.CommonDataKinds.Email.CONTACT_ID + "=?",
                arrayOf(id), null
            )?.use { c ->
                while (c.moveToNext()) {
                    val mail = c.getString(0) ?: continue
                    sb.append("EMAIL:").append(mail).append('\n')
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        sb.append("END:VCARD")
        return sb.toString()
    }
}
