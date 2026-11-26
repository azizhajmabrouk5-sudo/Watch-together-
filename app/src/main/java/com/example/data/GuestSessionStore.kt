package com.example.data

import android.content.Context
import com.example.model.MediaPreset
import com.example.model.MediaUrlParser
import com.example.model.SourceType
import org.json.JSONArray
import org.json.JSONObject

object GuestSessionStore {
    private const val PREFS_NAME = "syncstage_guest_prefs"
    private const val KEY_CUSTOM_ITEMS = "guest_custom_items"
    private const val KEY_LAST_WATCHED = "guest_last_watched"

    fun getDisplayPlaylist(context: Context): List<MediaPreset> {
        val custom = readItems(context, KEY_CUSTOM_ITEMS)
        val defaults = MediaUrlParser.curatedPresets.filter { def ->
            custom.none { it.sourceUrl == def.sourceUrl }
        }
        return custom + defaults
    }

    fun getLastWatched(context: Context): MediaPreset? {
        val raw = prefs(context).getString(KEY_LAST_WATCHED, null) ?: return null
        return try {
            fromJson(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    fun addCustomItem(context: Context, item: MediaPreset) {
        if (item.sourceType == SourceType.SCREEN) return
        val current = readItems(context, KEY_CUSTOM_ITEMS).toMutableList()
        current.removeAll { it.sourceUrl == item.sourceUrl }
        current.add(0, item)
        writeItems(context, KEY_CUSTOM_ITEMS, current.take(25))
    }

    fun recordWatched(context: Context, item: MediaPreset) {
        if (item.sourceType == SourceType.SCREEN || item.sourceUrl.isBlank()) return
        prefs(context).edit()
            .putString(KEY_LAST_WATCHED, toJson(item).toString())
            .apply()
    }

    fun removeCustomItem(context: Context, sourceUrl: String) {
        val current = readItems(context, KEY_CUSTOM_ITEMS).filterNot { it.sourceUrl == sourceUrl }
        writeItems(context, KEY_CUSTOM_ITEMS, current)
    }

    fun consumePendingItemsForSignIn(context: Context): List<MediaPreset> {
        val custom = readItems(context, KEY_CUSTOM_ITEMS)
        val lastWatched = getLastWatched(context)
        val combined = buildList {
            if (lastWatched != null) add(lastWatched)
            custom.forEach { item ->
                if (none { it.sourceUrl == item.sourceUrl }) add(item)
            }
        }
        if (combined.isNotEmpty()) {
            prefs(context).edit()
                .remove(KEY_CUSTOM_ITEMS)
                .remove(KEY_LAST_WATCHED)
                .apply()
        }
        return combined
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun readItems(context: Context, key: String): List<MediaPreset> {
        val raw = prefs(context).getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    fromJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeItems(context: Context, key: String, items: List<MediaPreset>) {
        val arr = JSONArray()
        items.forEach { arr.put(toJson(it)) }
        prefs(context).edit().putString(key, arr.toString()).apply()
    }

    private fun toJson(item: MediaPreset): JSONObject = JSONObject().apply {
        put("title", item.title.take(140))
        put("subtitle", item.subtitle.take(80))
        put("sourceType", item.sourceType.wireValue)
        put("sourceUrl", item.sourceUrl.take(1000))
        if (!item.thumbnailUrl.isNullOrBlank()) {
            put("thumbnailUrl", item.thumbnailUrl.take(500))
        }
    }

    private fun fromJson(obj: JSONObject): MediaPreset? {
        val url = obj.optString("sourceUrl").takeIf { it.isNotBlank() } ?: return null
        val type = SourceType.fromRaw(obj.optString("sourceType"))
        if (type == SourceType.SCREEN) return null
        val title = obj.optString("title").ifBlank { type.label }
        val subtitle = obj.optString("subtitle").ifBlank { type.label }
        val thumb = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() }
        return MediaPreset(
            title = title,
            subtitle = subtitle,
            sourceType = type,
            sourceUrl = url,
            thumbnailUrl = thumb
        )
    }
}
