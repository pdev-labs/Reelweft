package com.reelweft.data

import android.content.Context
import com.reelweft.core.NativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

interface ReelweftRepository {
    suspend fun home(tabId: String = "2", page: Int = 1): List<CatalogItem>
    suspend fun homeAddons(page: Int = 1): List<CatalogItem>
    suspend fun search(provider: String, query: String, page: Int = 1): List<CatalogItem>
    suspend fun suggest(query: String): List<String>
    suspend fun setNetMirrorBase(baseUrl: String?): String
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
    suspend fun resolveDownload(release: Release): PlaybackSource
    suspend fun startRelay(source: PlaybackSource, subtitleUrl: String?): RelayInfo
    suspend fun stopRelay(sessionId: String? = null)
    suspend fun startDownload(
        jobId: String,
        url: String,
        headers: List<Pair<String, String>>,
        destination: String,
        maxHeight: Int?,
        ffmpegPath: String,
    ): DownloadJobStatus
    suspend fun downloadStatuses(): List<DownloadJobStatus>
    suspend fun pauseDownload(jobId: String): DownloadJobStatus
    suspend fun cancelDownload(jobId: String)
    suspend fun removeDownload(jobId: String)
    suspend fun saveSubtitle(url: String, headers: List<Pair<String, String>>, destination: String)
    suspend fun listAddons(): List<CustomProvider>
    suspend fun addAddon(manifestUrl: String, name: String?): List<CustomProvider>
    suspend fun updateAddon(id: String, manifestUrl: String, name: String?): List<CustomProvider>
    suspend fun setAddonEnabled(id: String, manifestUrl: String, enabled: Boolean): List<CustomProvider>
    suspend fun removeAddon(id: String, manifestUrl: String): List<CustomProvider>
}

class NativeReelweftRepository(context: Context) : ReelweftRepository {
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

    override suspend fun homeAddons(page: Int): List<CatalogItem> {
        val data = call("homeAddons", JSONObject().put("page", page))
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

    override suspend fun setNetMirrorBase(baseUrl: String?): String {
        val args = JSONObject().put("baseUrl", baseUrl?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        val data = call("setNetMirrorBase", args)
        return data.optString("baseUrl")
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

    override suspend fun resolve(release: Release): PlaybackSource = resolveRelease(release, download = false)

    override suspend fun resolveDownload(release: Release): PlaybackSource = resolveRelease(release, download = true)

    private suspend fun resolveRelease(release: Release, download: Boolean): PlaybackSource {
        val data = call(
            "resolve",
            JSONObject().put("release", releaseToJson(release)).put("download", download),
        )
        return parsePlaybackSource(data)
    }

    override suspend fun startRelay(source: PlaybackSource, subtitleUrl: String?): RelayInfo {
        val args = JSONObject()
            .put("url", source.url)
            .put("headers", headersToJson(source.headers))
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

    override suspend fun startDownload(
        jobId: String,
        url: String,
        headers: List<Pair<String, String>>,
        destination: String,
        maxHeight: Int?,
        ffmpegPath: String,
    ): DownloadJobStatus {
        val args = JSONObject()
            .put("jobId", jobId)
            .put("url", url)
            .put("headers", headersToJson(headers))
            .put("destination", destination)
            .put("maxHeight", maxHeight ?: JSONObject.NULL)
            .put("ffmpegPath", ffmpegPath)
        return parseDownloadJobStatus(call("downloadStart", args))
    }

    override suspend fun downloadStatuses(): List<DownloadJobStatus> {
        val data = call("downloadStatus")
        val items = data.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { index ->
            items.optJSONObject(index)?.let(::parseDownloadJobStatus)
        }
    }

    override suspend fun pauseDownload(jobId: String): DownloadJobStatus =
        parseDownloadJobStatus(call("downloadPause", JSONObject().put("jobId", jobId)))

    override suspend fun cancelDownload(jobId: String) {
        call("downloadCancel", JSONObject().put("jobId", jobId))
    }

    override suspend fun removeDownload(jobId: String) {
        call("downloadRemove", JSONObject().put("jobId", jobId))
    }

    override suspend fun saveSubtitle(
        url: String,
        headers: List<Pair<String, String>>,
        destination: String,
    ) {
        call(
            "saveSubtitle",
            JSONObject()
                .put("url", url)
                .put("headers", headersToJson(headers))
                .put("destination", destination),
        )
    }

    override suspend fun listAddons(): List<CustomProvider> {
        return parseAddonList(call("addons"))
    }

    override suspend fun addAddon(manifestUrl: String, name: String?): List<CustomProvider> {
        val args = JSONObject()
            .put("manifestUrl", manifestUrl)
            .put("name", name?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        return parseAddonList(call("addAddon", args))
    }

    override suspend fun updateAddon(id: String, manifestUrl: String, name: String?): List<CustomProvider> {
        val args = JSONObject()
            .put("id", id)
            .put("manifestUrl", manifestUrl)
            .put("name", name?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        val data = call("updateAddon", args)
        return parseAddonList(data)
    }

    override suspend fun setAddonEnabled(
        id: String,
        manifestUrl: String,
        enabled: Boolean,
    ): List<CustomProvider> {
        val data = call(
            "setAddonEnabled",
            JSONObject()
                .put("id", id)
                .put("manifestUrl", manifestUrl)
                .put("enabled", enabled),
        )
        return parseAddonList(data)
    }

    override suspend fun removeAddon(id: String, manifestUrl: String): List<CustomProvider> {
        val data = call(
            "removeAddon",
            JSONObject().put("id", id).put("manifestUrl", manifestUrl),
        )
        return parseAddonList(data)
    }

    private fun parseAddonList(data: JSONObject): List<CustomProvider> =
        data.optJSONArray("items")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let(::parseCustomProvider)
            }
        } ?: emptyList()

    private fun headersToJson(headers: List<Pair<String, String>>): JSONArray =
        JSONArray().apply {
            headers.forEach { (name, value) -> put(JSONArray().put(name).put(value)) }
        }

    private fun toObjectList(data: JSONObject): List<JSONObject> {
        val array = data.optJSONArray("items") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }
}
