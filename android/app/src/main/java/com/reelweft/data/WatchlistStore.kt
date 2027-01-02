package com.reelweft.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

@Immutable
data class WatchlistItem(
    val provider: String,
    val mediaId: String,
    val title: String,
    val mediaType: String,
    val year: String?,
    val posterUrl: String?,
    val addedAt: Long,
) {
    val key: String get() = "$provider:$mediaId"

    fun toCatalogItem(): CatalogItem = CatalogItem(
        id = MediaId(provider, mediaId),
        title = title,
        mediaType = mediaType,
        year = year,
        posterUrl = posterUrl,
        seasonCount = null,
    )

    companion object {
        fun keyFor(provider: String, mediaId: String): String = "$provider:$mediaId"
    }
}

object WatchlistStore {
    private const val TAG = "ReelweftWatchlist"
    private const val FILE_NAME = "watchlist.json"
    private const val LIMIT = 500

    private val lock = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "reelweft-watchlist").apply { isDaemon = true }
    }
    private var appContext: Context? = null
    private var loaded = false
    private val _items = MutableStateFlow<List<WatchlistItem>>(emptyList())
    val items: StateFlow<List<WatchlistItem>> = _items.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            appContext = context.applicationContext
            loaded = true
            _items.value = readItems(appContext!!)
        }
    }

    fun contains(provider: String, mediaId: String): Boolean =
        _items.value.any { it.provider == provider && it.mediaId == mediaId }

    /** Adds or removes the title. Returns true when the title is now saved. */
    fun toggle(item: WatchlistItem): Boolean {
        synchronized(lock) {
            val existing = _items.value.firstOrNull { it.key == item.key }
            if (existing != null) {
                _items.value = _items.value.filterNot { it.key == item.key }
                persistLocked()
                return false
            }
            val updated = (listOf(item) + _items.value).sortedByDescending { it.addedAt }.take(LIMIT)
            _items.value = updated
            persistLocked()
            return true
        }
    }

    fun remove(key: String) {
        synchronized(lock) {
            val before = _items.value
            val after = before.filterNot { it.key == key }
            if (after.size != before.size) {
                _items.value = after
                persistLocked()
            }
        }
    }

    fun restore(item: WatchlistItem) {
        synchronized(lock) {
            if (_items.value.any { it.key == item.key }) return
            val updated = (listOf(item) + _items.value)
                .sortedByDescending { it.addedAt }
                .take(LIMIT)
            _items.value = updated
            persistLocked()
        }
    }

    private fun persistLocked() {
        val context = appContext ?: return
        val snapshot = _items.value.toList()
        writer.execute {
            runCatching {
                val array = JSONArray()
                snapshot.forEach { item -> array.put(itemToJson(item)) }
                val target = File(context.filesDir, FILE_NAME)
                val temp = File(context.filesDir, "$FILE_NAME.tmp")
                temp.writeText(array.toString())
                if (!temp.renameTo(target)) {
                    target.writeText(array.toString())
                    temp.delete()
                }
            }.onFailure { Log.w(TAG, "Could not save watchlist: ${it.message}") }
        }
    }

    private fun readItems(context: Context): List<WatchlistItem> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching { itemFromJson(json) }.getOrNull()
            }.distinctBy { it.key }.sortedByDescending { it.addedAt }
        }.onFailure { Log.w(TAG, "Could not read watchlist: ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun itemToJson(item: WatchlistItem): JSONObject = JSONObject().apply {
        put("provider", item.provider)
        put("mediaId", item.mediaId)
        put("title", item.title)
        put("mediaType", item.mediaType)
        put("year", item.year ?: JSONObject.NULL)
        put("posterUrl", item.posterUrl ?: JSONObject.NULL)
        put("addedAt", item.addedAt)
    }

    private fun itemFromJson(json: JSONObject): WatchlistItem {
        fun nullableString(key: String): String? =
            if (!json.has(key) || json.isNull(key)) null else json.optString(key).takeIf { it.isNotBlank() }

        val provider = json.optString("provider")
        val mediaId = json.optString("mediaId")
        val title = json.optString("title")
        require(provider.isNotBlank() && mediaId.isNotBlank() && title.isNotBlank()) { "incomplete watchlist item" }
        return WatchlistItem(
            provider = provider,
            mediaId = mediaId,
            title = title,
            mediaType = json.optString("mediaType", "movie").ifBlank { "movie" },
            year = nullableString("year"),
            posterUrl = nullableString("posterUrl"),
            addedAt = json.optLong("addedAt", 0L),
        )
    }
}
