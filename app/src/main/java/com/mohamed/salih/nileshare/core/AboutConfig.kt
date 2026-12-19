package com.mohamed.salih.nileshare.core

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AboutContent(
    val about: String,
    val aboutDev: String,
    val facebook: String,
    val telegram: String,
    val portfolio: String,
    val privacy: String,
    val updated: String
)

/**
 * The "من نحن" content is a small JSON file in the project's own public repo.
 * The app reads a cached copy first, so it works with no network at all, and
 * refreshes it in the background when there is one. Editing the page means
 * editing that file on GitHub — no server, no login inside the app.
 */
object AboutConfig {
    const val REMOTE = "https://raw.githubusercontent.com/mohamed-salih-dev/nile-share/main/about.json"

    fun defaults(ctx: Context): AboutContent = AboutContent(
        about = ctx.getString(com.mohamed.salih.nileshare.R.string.about_default_text),
        aboutDev = ctx.getString(com.mohamed.salih.nileshare.R.string.about_default_dev),
        facebook = "https://www.facebook.com/profile.php?id=61572929499548",
        telegram = "https://t.me/mohamed_salih_new",
        portfolio = "https://mohamed-salih-dev.github.io",
        privacy = "https://github.com/mohamed-salih-dev/nile-share/blob/main/PRIVACY.md",
        updated = ""
    )

    fun cached(ctx: Context): AboutContent {
        val raw = ctx.getSharedPreferences("nile_share", Context.MODE_PRIVATE)
            .getString("about_json", null) ?: return defaults(ctx)
        return parse(raw) ?: defaults(ctx)
    }

    fun refresh(ctx: Context) {
        try {
            val conn = (URL(REMOTE).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            if (parse(body) != null) {
                ctx.getSharedPreferences("nile_share", Context.MODE_PRIVATE)
                    .edit().putString("about_json", body).apply()
            }
        } catch (e: Exception) {
            // offline or blocked: the cached copy stays in use
        }
    }

    private fun parse(raw: String): AboutContent? {
        return try {
            val o = JSONObject(raw)
            val about = o.optString("about_ar")
            if (about.isBlank()) return null
            AboutContent(
                about = about,
                aboutDev = o.optString("about_dev_ar"),
                facebook = o.optString("facebook"),
                telegram = o.optString("telegram"),
                portfolio = o.optString("portfolio"),
                privacy = o.optString("privacy"),
                updated = o.optString("updated")
            )
        } catch (e: Exception) {
            null
        }
    }
}
