package com.pdevlabs.moviebox.data

import android.content.Context
import com.pdevlabs.moviebox.core.NativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

interface MovieBoxRepository {
    suspend fun home(tabId: String = "2", page: Int = 1): List<CatalogItem>
    suspend fun search(provider: String, query: String, page: Int = 1): List<CatalogItem>
    suspend fun suggest(query: String): List<String>
    suspend fun details(provider: String, id: String): MediaDetails
    suspend fun releases(provider: String, id: String, season: Int, episode: Int): List<Release>
    suspend fun captions(
        subjectId: String,
        resourceId: String,
        siblingIds: List<String>,
        season: Int,
        episode: Int,
    ): List<SubtitleOption>
    suspend fun resolve(release: Release): PlaybackSource
    suspend fun startRelay(source: PlaybackSource, subtitleUrl: String?): RelayInfo
    suspend fun stopRelay(sessionId: String? = null)
}

class NativeMovieBoxRepository(context: Context) : MovieBoxRepository {
    private val appContext = context.applicationContext

    private suspend fun call(method: String, args: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) {
            NativeBridge.ensureInitialized(appContext)
            NativeBridge.call(method, args)
        }

    override suspend fun home(tabId: String, page: Int): List<CatalogItem> {
        val data = call("home", JSONObject().put("tabId", tabId).put("page", page))
        return toObjectList(data).map(::parseCatalogItem)
    }

    override suspend fun search(provider: String, query: String, page: Int): List<CatalogItem> {
        val data = call(
            "search",
            JSONObject().put("provider", provider).put("query", query).put("page", page),
        )
        return toObjectList(data).map(::parseCatalogItem)
    }

    override suspend fun suggest(query: String): List<String> {
        val args = JSONObject().put("provider", "moviebox").put("query", query)
        val data = call("suggest", args)
        return data.optJSONArray("items")?.let { json ->
            (0 until json.length()).mapNotNull { if (json.isNull(it)) null else json.optString(it) }
        } ?: emptyList()
    }

    override suspend fun details(provider: String, id: String): MediaDetails {
        val data = call("details", JSONObject().put("provider", provider).put("id", id))
        return parseDetails(data)
    }

    override suspend fun releases(provider: String, id: String, season: Int, episode: Int): List<Release> {
        val data = call(
            "releases",
            JSONObject()
                .put("provider", provider)
                .put("id", id)
                .put("season", season)
                .put("episode", episode),
        )
        return toObjectList(data).map(::parseRelease)
    }

    override suspend fun captions(
        subjectId: String,
        resourceId: String,
        siblingIds: List<String>,
        season: Int,
        episode: Int,
    ): List<SubtitleOption> {
        val data = call(
            "captions",
            JSONObject()
                .put("subjectId", subjectId)
                .put("resourceId", resourceId)
                .put("siblingIds", JSONArray(siblingIds))
                .put("season", season)
                .put("episode", episode),
        )
        return toObjectList(data).map(::parseSubtitle)
    }

    override suspend fun resolve(release: Release): PlaybackSource {
        val data = call("resolve", JSONObject().put("release", releaseToJson(release)).put("download", false))
        return parsePlaybackSource(data)
    }

    override suspend fun startRelay(source: PlaybackSource, subtitleUrl: String?): RelayInfo {
        val headers = JSONArray().apply {
            source.headers.forEach { (name, value) -> put(JSONArray().put(name).put(value)) }
        }
        val args = JSONObject()
            .put("url", source.url)
            .put("headers", headers)
            .put("subtitleUrl", subtitleUrl ?: JSONObject.NULL)
            .put("maxHeight", source.maxHeight ?: JSONObject.NULL)
        return parseRelay(call("startRelay", args))
    }

    override suspend fun stopRelay(sessionId: String?) {
        withContext(Dispatchers.IO) {
            NativeBridge.ensureInitialized(appContext)
            try {
                NativeBridge.call("stopRelay", JSONObject().put("sessionId", sessionId ?: JSONObject.NULL))
            } catch (_: Exception) {
                // A dead relay must never prevent leaving the player.
            }
        }
    }

    private fun toObjectList(data: JSONObject): List<JSONObject> {
        val array = data.optJSONArray("items") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }
}
