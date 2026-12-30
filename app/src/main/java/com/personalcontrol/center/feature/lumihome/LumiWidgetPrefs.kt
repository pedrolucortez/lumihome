package com.personalcontrol.center.feature.lumihome

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

/**
 * Shared preference helper for custom dashboard widgets, keeping JSON list
 * serialization and preference names consistent across widget modules.
 */
internal object LumiWidgetPrefs {
    private const val EXTRA_PREFS_NAME = "lumi_extra_widgets"

    fun prefs(context: Context, name: String = EXTRA_PREFS_NAME): SharedPreferences =
        context.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun loadStringList(context: Context, key: String, prefsName: String = EXTRA_PREFS_NAME): List<String> {
        val raw = prefs(context, prefsName).getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.getOrDefault(emptyList())
    }

    fun saveStringList(context: Context, key: String, list: List<String>, prefsName: String = EXTRA_PREFS_NAME) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs(context, prefsName).edit().putString(key, arr.toString()).apply()
    }
}
