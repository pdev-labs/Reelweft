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
import java.util.UUID
import java.util.concurrent.Executors

const val PLAYLIST_NAME_MAX_LENGTH = 60
const val MAX_PLAYLISTS = 50
const val MAX_PLAYLIST_ITEMS = 500

@Immutable
data class PlaylistItem(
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
        fun fromMedia(media: MediaDetails, addedAt: Long = System.currentTimeMillis()): PlaylistItem =
            PlaylistItem(
                provider = media.id.provider,
                mediaId = media.id.value,
                title = media.title,
                mediaType = media.mediaType,
                year = media.year,
                posterUrl = media.posterUrl,
                addedAt = addedAt,
            )

        fun fromCatalogItem(item: CatalogItem, addedAt: Long = System.currentTimeMillis()): PlaylistItem =
            PlaylistItem(
                provider = item.id.provider,
                mediaId = item.id.value,
                title = item.title,
                mediaType = item.mediaType,
                year = item.year,
                posterUrl = item.posterUrl,
                addedAt = addedAt,
            )
    }
}

@Immutable
data class Playlist(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val items: List<PlaylistItem>,
)

private val PLAYLIST_WHITESPACE = Regex("\\s+")

fun normalizePlaylistName(raw: String): String =
    raw.trim().replace(PLAYLIST_WHITESPACE, " ").take(PLAYLIST_NAME_MAX_LENGTH).trim()

fun playlistItemsWithIncluded(
    items: List<PlaylistItem>,
    item: PlaylistItem,
    included: Boolean,
): List<PlaylistItem> {
    val without = items.filterNot { it.key == item.key }
    return if (included) without + item else without
}

object PlaylistStore {
    private const val TAG = "ReelweftPlaylists"
    private const val FILE_NAME = "playlists.json"

    private val lock = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "reelweft-playlists").apply { isDaemon = true }
    }
    private var appContext: Context? = null
    private var loaded = false
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            appContext = context.applicationContext
            loaded = true
            _playlists.value = readPlaylists(appContext!!)
        }
    }

    fun create(rawName: String): Playlist? {
        val name = normalizePlaylistName(rawName)
        if (name.isEmpty()) return null
        synchronized(lock) {
            val current = _playlists.value
            if (current.size >= MAX_PLAYLISTS) return null
            if (current.any { it.name.equals(name, ignoreCase = true) }) return null
            val now = System.currentTimeMillis()
            val playlist = Playlist(
                id = UUID.randomUUID().toString(),
                name = name,
                createdAt = now,
                updatedAt = now,
                items = emptyList(),
            )
            _playlists.value = listOf(playlist) + current
            persistLocked()
            return playlist
        }
    }

    fun delete(playlistId: String): Boolean {
        synchronized(lock) {
            val current = _playlists.value
            val updated = current.filterNot { it.id == playlistId }
            if (updated.size == current.size) return false
            _playlists.value = updated
            persistLocked()
            return true
        }
    }

    fun restore(playlist: Playlist, index: Int = 0): Boolean {
        synchronized(lock) {
            val current = _playlists.value
            if (current.any { it.id == playlist.id }) return true
            if (current.size >= MAX_PLAYLISTS) return false
            if (current.any { it.name.equals(playlist.name, ignoreCase = true) }) return false
            val mutable = current.toMutableList()
            mutable.add(index.coerceIn(0, mutable.size), playlist)
            _playlists.value = mutable
            persistLocked()
            return true
        }
    }

    fun rename(playlistId: String, rawName: String): Boolean {
        val name = normalizePlaylistName(rawName)
        if (name.isEmpty()) return false
        synchronized(lock) {
            val current = _playlists.value
            if (current.any { it.id != playlistId && it.name.equals(name, ignoreCase = true) }) return false
            val playlist = current.firstOrNull { it.id == playlistId } ?: return false
            if (playlist.name == name) return true
            val updatedPlaylist = playlist.copy(name = name, updatedAt = System.currentTimeMillis())
            _playlists.value = current.map { if (it.id == playlistId) updatedPlaylist else it }
            persistLocked()
            return true
        }
    }

    fun setItem(playlistId: String, item: PlaylistItem, included: Boolean): Boolean {
        synchronized(lock) {
            val current = _playlists.value
            val playlist = current.firstOrNull { it.id == playlistId } ?: return false
            val exists = playlist.items.any { it.key == item.key }
            if (included && exists) return false
            if (!included && !exists) return false
            if (included && playlist.items.size >= MAX_PLAYLIST_ITEMS) return false
            val items = playlistItemsWithIncluded(playlist.items, item, included)
            val updatedPlaylist = playlist.copy(items = items, updatedAt = System.currentTimeMillis())
            _playlists.value = current.map { if (it.id == playlistId) updatedPlaylist else it }
            persistLocked()
            return true
        }
    }

    fun restoreItem(playlistId: String, item: PlaylistItem, index: Int): Boolean {
        synchronized(lock) {
            val current = _playlists.value
            val playlist = current.firstOrNull { it.id == playlistId } ?: return false
            if (playlist.items.any { it.key == item.key }) return true
            if (playlist.items.size >= MAX_PLAYLIST_ITEMS) return false
            val items = playlist.items.toMutableList()
            items.add(index.coerceIn(0, items.size), item)
            val updatedPlaylist = playlist.copy(items = items, updatedAt = System.currentTimeMillis())
            _playlists.value = current.map { if (it.id == playlistId) updatedPlaylist else it }
            persistLocked()
            return true
        }
    }

    private fun persistLocked() {
        val context = appContext ?: return
        val snapshot = _playlists.value.toList()
        writer.execute {
            runCatching {
                val array = JSONArray()
                snapshot.forEach { playlist -> array.put(playlistToJson(playlist)) }
                val target = File(context.filesDir, FILE_NAME)
                val temp = File(context.filesDir, "$FILE_NAME.tmp")
                temp.writeText(array.toString())
                if (!temp.renameTo(target)) {
                    target.writeText(array.toString())
                    temp.delete()
                }
            }.onFailure { Log.w(TAG, "Could not save playlists: ${it.message}") }
        }
    }

    private fun readPlaylists(context: Context): List<Playlist> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching { playlistFromJson(json) }.getOrNull()
            }.distinctBy { it.id }.sortedByDescending { it.createdAt }
        }.onFailure { Log.w(TAG, "Could not read playlists: ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun playlistToJson(playlist: Playlist): JSONObject = JSONObject().apply {
        put("id", playlist.id)
        put("name", playlist.name)
        put("createdAt", playlist.createdAt)
        put("updatedAt", playlist.updatedAt)
        put("items", JSONArray().apply {
            playlist.items.forEach { item -> put(itemToJson(item)) }
        })
    }

    private fun playlistFromJson(json: JSONObject): Playlist {
        val id = json.optString("id")
        val name = normalizePlaylistName(json.optString("name"))
        require(id.isNotBlank() && name.isNotBlank()) { "incomplete playlist" }
        val itemsArray = json.optJSONArray("items")
        val items = if (itemsArray == null) {
            emptyList()
        } else {
            (0 until itemsArray.length()).mapNotNull { index ->
                val itemJson = itemsArray.optJSONObject(index) ?: return@mapNotNull null
                runCatching { itemFromJson(itemJson) }.getOrNull()
            }.distinctBy { it.key }.take(MAX_PLAYLIST_ITEMS)
        }
        return Playlist(
            id = id,
            name = name,
            createdAt = json.optLong("createdAt", 0L),
            updatedAt = json.optLong("updatedAt", 0L),
            items = items,
        )
    }

    private fun itemToJson(item: PlaylistItem): JSONObject = JSONObject().apply {
        put("provider", item.provider)
        put("mediaId", item.mediaId)
        put("title", item.title)
        put("mediaType", item.mediaType)
        put("year", item.year ?: JSONObject.NULL)
        put("posterUrl", item.posterUrl ?: JSONObject.NULL)
        put("addedAt", item.addedAt)
    }

    private fun itemFromJson(json: JSONObject): PlaylistItem {
        fun nullableString(key: String): String? =
            if (!json.has(key) || json.isNull(key)) null else json.optString(key).takeIf { it.isNotBlank() }

        val provider = json.optString("provider")
        val mediaId = json.optString("mediaId")
        val title = json.optString("title")
        require(provider.isNotBlank() && mediaId.isNotBlank() && title.isNotBlank()) { "incomplete playlist item" }
        return PlaylistItem(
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
