package com.mohamed.salih.nileshare.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val kind: String,
    val title: String,
    val count: Int,
    val time: Long
)

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("nile_share", Context.MODE_PRIVATE)

    /** What the welcome card calls him. Empty until he sets it. */
    var userName: String
        get() = sp.getString("user_name", "") ?: ""
        set(v) = sp.edit().putString("user_name", v).apply()

    /** The real points balance. Nothing awards points yet, so it stays 0. */
    var points: Int
        get() = sp.getInt("points", 0)
        set(v) = sp.edit().putInt("points", v).apply()

    var themeMode: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()

    var filter: String
        get() = sp.getString("filter", "all") ?: "all"
        set(v) = sp.edit().putString("filter", v).apply()

    var saveTarget: String
        get() = sp.getString("save_target", "app") ?: "app"
        set(v) = sp.edit().putString("save_target", v).apply()

    var destCollection: String?
        get() = sp.getString("dest_collection", null)
        set(v) = sp.edit().putString("dest_collection", v).apply()

    var destSub: String?
        get() = sp.getString("dest_sub", null)
        set(v) = sp.edit().putString("dest_sub", v).apply()

    var folderUri: String?
        get() = sp.getString("folder", null)
        set(v) = sp.edit().putString("folder", v).apply()

    var showBanner: Boolean
        get() = sp.getBoolean("banner", true)
        set(v) = sp.edit().putBoolean("banner", v).apply()

    var encryptByDefault: Boolean
        get() = sp.getBoolean("encrypt_default", false)
        set(v) = sp.edit().putBoolean("encrypt_default", v).apply()

    var welcomeDone: Boolean
        get() = sp.getBoolean("welcome", false)
        set(v) = sp.edit().putBoolean("welcome", v).apply()

    var maxAdRating: String
        get() = sp.getString("ad_rating", "G") ?: "G"
        set(v) = sp.edit().putString("ad_rating", v).apply()

    fun history(): List<HistoryEntry> {
        val raw = sp.getString("history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(
                    o.optString("kind"),
                    o.optString("title"),
                    o.optInt("count", 1),
                    o.optLong("time", 0L)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addHistory(entry: HistoryEntry) {
        val list = (listOf(entry) + history()).take(40)
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("kind", it.kind)
                    .put("title", it.title)
                    .put("count", it.count)
                    .put("time", it.time)
            )
        }
        sp.edit().putString("history", arr.toString()).apply()
    }

    fun clearHistory() = sp.edit().remove("history").apply()
}
