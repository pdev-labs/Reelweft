package com.reelweft.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small on-device cache so Home can paint instantly and refresh in the background. */
class HomeFeedStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("home_feed", Context.MODE_PRIVATE)

    fun load(): List<CatalogItem> {
        val raw = prefs.getString(KEY_POOL, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching { parseCatalogItem(json) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    fun save(items: List<CatalogItem>) {
        val array = JSONArray()
        items.takeLast(MAX_ITEMS).forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", JSONObject().apply {
                        put("provider", item.id.provider)
                        put("value", item.id.value)
                    })
                    put("title", item.title)
                    put("media_type", item.mediaType)
                    put("year", item.year ?: JSONObject.NULL)
                    put("poster_url", item.posterUrl ?: JSONObject.NULL)
                    put("season_count", item.seasonCount ?: JSONObject.NULL)
                    put("source_label", item.sourceLabel ?: JSONObject.NULL)
                },
            )
        }
        prefs.edit().putString(KEY_POOL, array.toString()).apply()
    }

    private companion object {
        const val KEY_POOL = "pool"
        const val MAX_ITEMS = 300
    }
}
