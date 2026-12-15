/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.pairing

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * TV Livre: the settings that travel between the phone and the TV together with the account and
 * the favourites. Only choices a person makes (picture size, subtitles, language…) — nothing
 * that belongs to one device, like its layout, diagnostics or recordings folder.
 */
object SettingsTransfer {
    private const val PREFS = "opentv_settings"

    private val KEYS = setOf(
        "tvlivre_picture_mode",
        "subtitles_enabled",
        "resume_last_channel",
        "live_pause_enabled",
        "theme_mode",
        "language_tag",
    )

    fun export(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val out = JSONObject()
        for ((key, value) in prefs.all) {
            if (key !in KEYS || value == null) continue
            val entry = JSONObject()
            when (value) {
                is Boolean -> entry.put("t", "b").put("v", value)
                is Int -> entry.put("t", "i").put("v", value)
                is Long -> entry.put("t", "l").put("v", value)
                is String -> entry.put("t", "s").put("v", value)
                is Set<*> -> entry.put("t", "set").put("v", JSONArray(value.map { it.toString() }))
                else -> continue
            }
            out.put(key, entry)
        }
        return out.toString()
    }

    /** Writes the received settings. True when anything actually changed. */
    fun import(context: Context, json: String?): Boolean {
        if (json.isNullOrBlank()) return false
        val data = runCatching { JSONObject(json) }.getOrNull() ?: return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val before = prefs.all
        val editor = prefs.edit()
        var changed = false
        for (key in data.keys()) {
            if (key !in KEYS) continue
            val entry = data.optJSONObject(key) ?: continue
            val value: Any = when (entry.optString("t")) {
                "b" -> entry.optBoolean("v")
                "i" -> entry.optInt("v")
                "l" -> entry.optLong("v")
                "s" -> entry.optString("v")
                "set" -> entry.optJSONArray("v")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.toSet() }
                    ?: continue
                else -> continue
            }
            if (before[key] == value) continue
            changed = true
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is String -> editor.putString(key, value)
                is Set<*> -> editor.putStringSet(key, value.map { it.toString() }.toSet())
            }
        }
        if (changed) editor.commit()
        return changed
    }
}
