package com.reelweft.data

import org.json.JSONArray
import org.json.JSONObject

const val BACKUP_FORMAT_VERSION = 1

data class BackupData(
    val version: Int = BACKUP_FORMAT_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val watchHistory: List<WatchHistoryEntry> = emptyList(),
    val watchlist: List<WatchlistItem> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val settings: Map<String, Any?> = emptyMap(),
)

object BackupCodec {
    fun encode(data: BackupData): String = JSONObject().apply {
        put("format", "reelweft-backup")
        put("version", data.version)
        put("exportedAt", data.exportedAt)
        put("watchHistory", JSONArray().apply {
            data.watchHistory.forEach { put(historyToJson(it)) }
        })
        put("watchlist", JSONArray().apply {
            data.watchlist.forEach { put(watchlistToJson(it)) }
        })
        put("playlists", JSONArray().apply {
            data.playlists.forEach { put(playlistToJson(it)) }
        })
        put("searchHistory", JSONArray().apply {
            data.searchHistory.forEach { put(it) }
        })
        put("settings", JSONObject().apply {
            data.settings.forEach { (key, value) ->
                when (value) {
                    null -> put(key, JSONObject.NULL)
                    is Boolean -> put(key, value)
                    is Number -> put(key, value)
                    else -> put(key, value.toString())
                }
            }
        })
    }.toString(2)

    fun decode(raw: String): BackupData {
        val json = JSONObject(raw)
        val format = json.optString("format")
        require(format == "reelweft-backup") { "This file is not a Reelweft backup." }
        val version = json.optInt("version", 0)
        require(version in 1..BACKUP_FORMAT_VERSION) { "This backup was made by a newer version of Reelweft." }

        val history = json.optJSONArray("watchHistory")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { item ->
                    runCatching { historyFromJson(item) }.getOrNull()
                }
            }.distinctBy { it.key }
        }.orEmpty()

        val watchlist = json.optJSONArray("watchlist")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { item ->
                    runCatching { watchlistFromJson(item) }.getOrNull()
                }
            }.distinctBy { it.key }
        }.orEmpty()

        val playlists = json.optJSONArray("playlists")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { item ->
                    runCatching { playlistFromJson(item) }.getOrNull()
                }
            }.distinctBy { it.id }
        }.orEmpty()

        val searches = json.optJSONArray("searchHistory")?.let { array ->
            (0 until array.length()).mapNotNull {
                if (array.isNull(it)) null else array.optString(it).trim().takeIf { value -> value.isNotEmpty() }
            }
        }.orEmpty()

        val settingsJson = json.optJSONObject("settings")
        val settings = LinkedHashMap<String, Any?>()
        if (settingsJson != null) {
            val keys = settingsJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (settingsJson.isNull(key)) continue
                when (val value = settingsJson.opt(key)) {
                    is Boolean, is Number -> settings[key] = value
                    else -> settings[key] = value?.toString()
                }
            }
        }

        return BackupData(
            version = version,
            exportedAt = json.optLong("exportedAt", 0L),
            watchHistory = history,
            watchlist = watchlist,
            playlists = playlists,
            searchHistory = searches,
            settings = settings,
        )
    }

    private fun historyToJson(entry: WatchHistoryEntry): JSONObject = JSONObject().apply {
        put("key", entry.key)
        put("provider", entry.provider)
        put("mediaId", entry.mediaId)
        put("title", entry.title)
        put("mediaType", entry.mediaType)
        put("year", entry.year ?: JSONObject.NULL)
        put("posterUrl", entry.posterUrl ?: JSONObject.NULL)
        put("season", entry.season ?: JSONObject.NULL)
        put("episode", entry.episode ?: JSONObject.NULL)
        put("episodeTitle", entry.episodeTitle ?: JSONObject.NULL)
        put("positionMs", entry.positionMs)
        put("durationMs", entry.durationMs)
        put("updatedAt", entry.updatedAt)
        put("completed", entry.completed)
        put("releaseJson", entry.releaseJson ?: JSONObject.NULL)
        put("captionName", entry.captionName ?: JSONObject.NULL)
        put("sourceLabel", entry.sourceLabel ?: JSONObject.NULL)
        put("offlineDownloadId", entry.offlineDownloadId ?: JSONObject.NULL)
        put("nextEpisodeLabel", entry.nextEpisodeLabel ?: JSONObject.NULL)
    }

    private fun historyFromJson(json: JSONObject): WatchHistoryEntry {
        fun nullableString(key: String): String? =
            if (!json.has(key) || json.isNull(key)) null else json.optString(key).takeIf { it.isNotBlank() }
        fun nullableInt(key: String): Int? =
            if (!json.has(key) || json.isNull(key)) null else json.optInt(key).takeIf { it > 0 }

        val provider = json.optString("provider")
        val mediaId = json.optString("mediaId")
        val title = json.optString("title")
        require(provider.isNotBlank() && mediaId.isNotBlank() && title.isNotBlank()) { "incomplete history entry" }
        val offlineId = nullableString("offlineDownloadId")
        return WatchHistoryEntry(
            key = json.optString("key").ifBlank {
                if (offlineId != null) WatchHistoryEntry.offlineKey(offlineId)
                else WatchHistoryEntry.onlineKey(provider, mediaId, nullableInt("season"), nullableInt("episode"))
            },
            provider = provider,
            mediaId = mediaId,
            title = title,
            mediaType = json.optString("mediaType", "movie").ifBlank { "movie" },
            year = nullableString("year"),
            posterUrl = nullableString("posterUrl"),
            season = nullableInt("season"),
            episode = nullableInt("episode"),
            episodeTitle = nullableString("episodeTitle"),
            positionMs = json.optLong("positionMs", 0L).coerceAtLeast(0L),
            durationMs = json.optLong("durationMs", 0L).coerceAtLeast(0L),
            updatedAt = json.optLong("updatedAt", 0L),
            completed = json.optBoolean("completed", false),
            releaseJson = nullableString("releaseJson"),
            captionName = nullableString("captionName"),
            sourceLabel = nullableString("sourceLabel"),
            offlineDownloadId = offlineId,
            nextEpisodeLabel = nullableString("nextEpisodeLabel"),
        )
    }

    private fun watchlistToJson(item: WatchlistItem): JSONObject = JSONObject().apply {
        put("provider", item.provider)
        put("mediaId", item.mediaId)
        put("title", item.title)
        put("mediaType", item.mediaType)
        put("year", item.year ?: JSONObject.NULL)
        put("posterUrl", item.posterUrl ?: JSONObject.NULL)
        put("addedAt", item.addedAt)
    }

    private fun watchlistFromJson(json: JSONObject): WatchlistItem {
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

    private fun playlistToJson(playlist: Playlist): JSONObject = JSONObject().apply {
        put("id", playlist.id)
        put("name", playlist.name)
        put("createdAt", playlist.createdAt)
        put("updatedAt", playlist.updatedAt)
        put("items", JSONArray().apply {
            playlist.items.forEach { item ->
                put(JSONObject().apply {
                    put("provider", item.provider)
                    put("mediaId", item.mediaId)
                    put("title", item.title)
                    put("mediaType", item.mediaType)
                    put("year", item.year ?: JSONObject.NULL)
                    put("posterUrl", item.posterUrl ?: JSONObject.NULL)
                    put("addedAt", item.addedAt)
                })
            }
        })
    }

    private fun playlistFromJson(json: JSONObject): Playlist {
        fun nullableString(obj: JSONObject, key: String): String? =
            if (!obj.has(key) || obj.isNull(key)) null else obj.optString(key).takeIf { it.isNotBlank() }
        val id = json.optString("id")
        val name = normalizePlaylistName(json.optString("name"))
        require(id.isNotBlank() && name.isNotBlank()) { "incomplete playlist" }
        val items = json.optJSONArray("items")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val provider = item.optString("provider")
                val mediaId = item.optString("mediaId")
                val title = item.optString("title")
                if (provider.isBlank() || mediaId.isBlank() || title.isBlank()) return@mapNotNull null
                PlaylistItem(
                    provider = provider,
                    mediaId = mediaId,
                    title = title,
                    mediaType = item.optString("mediaType", "movie").ifBlank { "movie" },
                    year = nullableString(item, "year"),
                    posterUrl = nullableString(item, "posterUrl"),
                    addedAt = item.optLong("addedAt", 0L),
                )
            }.distinctBy { it.key }.take(MAX_PLAYLIST_ITEMS)
        }.orEmpty()
        return Playlist(
            id = id,
            name = name,
            createdAt = json.optLong("createdAt", 0L),
            updatedAt = json.optLong("updatedAt", 0L),
            items = items,
        )
    }
}
