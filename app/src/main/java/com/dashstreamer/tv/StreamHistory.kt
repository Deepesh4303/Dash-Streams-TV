package com.dashstreamer.tv

import android.content.Context
import org.json.JSONArray

object StreamHistory {
    private const val PREFS_NAME = "dash_streamer_history"
    private const val KEY_URLS = "recent_urls"
    private const val MAX_ITEMS = 12

    fun getAll(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_URLS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(context: Context, url: String) {
        val cleaned = url.trim()
        if (cleaned.isEmpty()) return
        val updated = getAll(context).toMutableList()
        updated.removeAll { it == cleaned }
        updated.add(0, cleaned)
        save(context, updated.take(MAX_ITEMS))
    }

    fun remove(context: Context, url: String) {
        val updated = getAll(context).filterNot { it == url }
        save(context, updated)
    }

    private fun save(context: Context, items: List<String>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_URLS, array.toString())
            .apply()
    }
}
