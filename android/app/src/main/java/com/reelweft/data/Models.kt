package com.reelweft.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class MediaId(val provider: String, val value: String)

@Immutable
data class CatalogItem(
    val id: MediaId,
    val title: String,
    val mediaType: String,
    val year: String?,
    val posterUrl: String?,
    val seasonCount: Int?,
    val sourceLabel: String? = null,
)

@Immutable
data class Episode(
    val season: Int,
    val number: Int,
    val title: String?,
)

@Immutable
data class Season(val number: Int, val episodes: List<Episode>)

@Immutable
data class AudioTrack(val subjectId: String, val language: String, val label: String)

@Immutable
data class MediaDetails(
    val id: MediaId,
    val title: String,
    val mediaType: String,
    val year: String?,
    val description: String?,
    val tagline: String?,
    val imdbRating: String?,
    val stars: String?,
    val posterUrl: String?,
    val duration: String?,
    val genres: List<String>,
    val seasons: List<Season>,
    val dubs: List<AudioTrack>,
) {
    val isSeries: Boolean get() = mediaType == "series" || seasons.isNotEmpty()

    fun siblingIds(): List<String> =
        (listOf(id.value) + dubs.map { it.subjectId }).filter { it.isNotBlank() }.distinct().sorted()
}

fun MediaDetails.toCatalogItem(): CatalogItem = CatalogItem(
    id = id,
    title = title,
    mediaType = mediaType,
    year = year,
    posterUrl = posterUrl,
    seasonCount = seasons.size.takeIf { it > 0 },
)

@Immutable
data class SourceMirror(
    val label: String,
    val resolverUrl: String,
    val headers: List<Pair<String, String>>,
    val directFile: Boolean,
)

@Immutable
data class Release(
    val provider: String,
    val filename: String,
    val quality: String?,
    val codec: String?,
    val language: String?,
    val sizeBytes: Long?,
    val season: Int?,
    val episode: Int?,
    val mirrors: List<SourceMirror>,
    val resourceId: String?,
) {
    val displayQuality: String
        get() = quality?.takeIf { it.isNotBlank() } ?: "Auto"
}

@Immutable
data class SubtitleOption(val name: String, val url: String)

@Immutable
data class PlaybackSource(
    val provider: String,
    val url: String,
    val headers: List<Pair<String, String>>,
    val subtitle: String?,
    val sourceLabel: String,
    val maxHeight: Int?,
)

@Immutable
data class RelayInfo(val sessionId: String, val url: String, val subtitleUrl: String?)

@Immutable
data class CustomProvider(
    val id: String,
    val manifestUrl: String,
    val name: String,
    val displayName: String?,
    val displayLabel: String,
    val version: String?,
    val description: String?,
    val enabled: Boolean,
    val isCore: Boolean,
    val providesCatalog: Boolean,
    val providesMeta: Boolean,
    val providesStream: Boolean,
    val types: List<String>,
)

@Immutable
data class DownloadJobStatus(
    val jobId: String,
    val state: String,
    val downloaded: Long,
    val total: Long?,
    val bytesPerSecond: Double,
    val error: String?,
    val destination: String?,
)

private fun JSONObject.nullableString(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.nullableInt(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

private fun JSONObject.nullableLong(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

private fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray.strings(): List<String> =
    (0 until length()).mapNotNull { if (isNull(it)) null else optString(it) }

fun parseMediaId(json: JSONObject): MediaId =
    MediaId(json.getString("provider"), json.getString("value"))

fun parseCatalogItem(json: JSONObject): CatalogItem = CatalogItem(
    id = parseMediaId(json.getJSONObject("id")),
    title = json.getString("title"),
    mediaType = json.optString("media_type", "movie"),
    year = json.nullableString("year"),
    posterUrl = json.nullableString("poster_url"),
    seasonCount = json.nullableInt("season_count"),
    sourceLabel = json.nullableString("source_label"),
)

fun parseDetails(json: JSONObject): MediaDetails = MediaDetails(
    id = parseMediaId(json.getJSONObject("id")),
    title = json.getString("title"),
    mediaType = json.optString("media_type", "movie"),
    year = json.nullableString("year"),
    description = json.nullableString("description"),
    tagline = json.nullableString("tagline"),
    imdbRating = json.nullableString("imdb_rating"),
    stars = json.nullableString("stars"),
    posterUrl = json.nullableString("poster_url"),
    duration = json.nullableString("duration"),
    genres = json.optJSONArray("genres")?.strings() ?: emptyList(),
    seasons = json.optJSONArray("seasons")?.objects()?.map { season ->
        Season(
            number = season.optInt("number"),
            episodes = season.optJSONArray("episodes")?.objects()?.map { ep ->
                Episode(ep.optInt("season"), ep.optInt("number"), ep.nullableString("title"))
            } ?: emptyList(),
        )
    } ?: emptyList(),
    dubs = json.optJSONArray("dubs")?.objects()?.map { dub ->
        AudioTrack(
            subjectId = dub.optString("subject_id"),
            language = dub.optString("language"),
            label = dub.optString("label"),
        )
    } ?: emptyList(),
)

private fun parseHeaders(json: JSONArray?): List<Pair<String, String>> =
    json?.let { array ->
        (0 until array.length()).mapNotNull { index ->
            val pair = array.optJSONArray(index) ?: return@mapNotNull null
            if (pair.length() < 2) null else pair.optString(0) to pair.optString(1)
        }
    } ?: emptyList()

fun parseRelease(json: JSONObject): Release = Release(
    provider = json.optString("provider"),
    filename = json.optString("filename"),
    quality = json.nullableString("quality"),
    codec = json.nullableString("codec"),
    language = json.nullableString("language"),
    sizeBytes = json.nullableLong("size_bytes"),
    season = json.nullableInt("season"),
    episode = json.nullableInt("episode"),
    mirrors = json.optJSONArray("mirrors")?.objects()?.map { mirror ->
        SourceMirror(
            label = mirror.optString("label"),
            resolverUrl = mirror.optString("resolver_url"),
            headers = parseHeaders(mirror.optJSONArray("headers")),
            directFile = mirror.optBoolean("direct_file", false),
        )
    } ?: emptyList(),
    resourceId = json.nullableString("resource_id"),
)

fun parseSubtitle(json: JSONObject): SubtitleOption =
    SubtitleOption(json.optString("name"), json.optString("url"))

fun parsePlaybackSource(json: JSONObject): PlaybackSource = PlaybackSource(
    provider = json.optString("provider"),
    url = json.getString("url"),
    headers = parseHeaders(json.optJSONArray("headers")),
    subtitle = json.nullableString("subtitle"),
    sourceLabel = json.optString("source_label", "Direct"),
    maxHeight = json.nullableInt("max_height"),
)

fun parseRelay(json: JSONObject): RelayInfo = RelayInfo(
    sessionId = json.getString("sessionId"),
    url = json.getString("url"),
    subtitleUrl = json.nullableString("subtitleUrl"),
)

fun parseCustomProvider(json: JSONObject): CustomProvider {
    val manifestUrl = json.optString("manifestUrl")
    val manifestName = json.optString("name", "Custom provider").ifBlank { "Custom provider" }
    val displayName = json.nullableString("displayName")
    val isCore = json.optBoolean("isCore", false)
    val displayLabel = json.optString("displayLabel").trim().takeIf { it.isNotEmpty() }
        ?: if (isCore) manifestName else displayName?.takeIf { it.isNotBlank() } ?: "Custom providers"
    val id = json.optString("id").trim().ifBlank { manifestUrl }
    return CustomProvider(
        id = id,
        manifestUrl = manifestUrl,
        name = manifestName,
        displayName = displayName,
        displayLabel = displayLabel,
        version = json.nullableString("version"),
        description = json.nullableString("description"),
        enabled = json.optBoolean("enabled", true),
        isCore = isCore,
        providesCatalog = json.optBoolean("providesCatalog", false),
        providesMeta = json.optBoolean("providesMeta", false),
        providesStream = json.optBoolean("providesStream", false),
        types = json.optJSONArray("types")?.strings() ?: emptyList(),
    )
}

fun parseDownloadJobStatus(json: JSONObject): DownloadJobStatus = DownloadJobStatus(
    jobId = json.optString("jobId"),
    state = json.optString("state", "unknown"),
    downloaded = json.optLong("downloaded", 0L),
    total = json.nullableLong("total"),
    bytesPerSecond = json.optDouble("bytesPerSecond", 0.0),
    error = json.nullableString("error"),
    destination = json.nullableString("destination"),
)

private fun JSONObject.putNullable(key: String, value: Any?) {
    put(key, value ?: JSONObject.NULL)
}

fun releaseToJson(release: Release): JSONObject = JSONObject().apply {
    put("provider", release.provider)
    put("filename", release.filename)
    putNullable("quality", release.quality)
    putNullable("codec", release.codec)
    putNullable("language", release.language)
    putNullable("size_bytes", release.sizeBytes)
    putNullable("season", release.season)
    putNullable("episode", release.episode)
    put("resource_id", release.resourceId)
    put("mirrors", JSONArray().apply {
        release.mirrors.forEach { mirror ->
            put(JSONObject().apply {
                put("label", mirror.label)
                put("resolver_url", mirror.resolverUrl)
                put("direct_file", mirror.directFile)
                put("headers", JSONArray().apply {
                    mirror.headers.forEach { (name, value) -> put(JSONArray().put(name).put(value)) }
                })
            })
        }
    })
}
