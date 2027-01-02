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

const val WATCH_RESUME_MIN_MS = 5_000L
const val WATCH_COMPLETE_FRACTION = 0.92f
const val WATCH_HISTORY_LIMIT = 200

@Immutable
data class WatchHistoryEntry(
    val key: String,
    val provider: String,
    val mediaId: String,
    val title: String,
    val mediaType: String,
    val year: String?,
    val posterUrl: String?,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val completed: Boolean,
    val releaseJson: String?,
    val captionName: String?,
    val sourceLabel: String?,
    val offlineDownloadId: String?,
    val nextEpisodeLabel: String? = null,
) {
    val isOffline: Boolean get() = !offlineDownloadId.isNullOrBlank()
    val isSeriesEpisode: Boolean get() = season != null && episode != null
    val groupKey: String
        get() = if (isOffline) "offline:$offlineDownloadId" else "online:$provider:$mediaId"

    fun episodeLabel(): String? {
        val seasonNumber = season ?: return null
        val episodeNumber = episode ?: return null
        val base = "S${seasonNumber} E${episodeNumber}"
        val name = episodeTitle?.trim()?.takeIf { it.isNotEmpty() }
        return if (name == null) base else "$base · $name"
    }

    fun toCatalogItem(): CatalogItem = CatalogItem(
        id = MediaId(provider, mediaId),
        title = title,
        mediaType = mediaType,
        year = year,
        posterUrl = posterUrl,
        seasonCount = null,
    )

    companion object {
        fun onlineKey(
            provider: String,
            mediaId: String,
            season: Int?,
            episode: Int?,
        ): String = "online:$provider:$mediaId:${season ?: 0}:${episode ?: 0}"

        fun offlineKey(downloadId: String): String = "offline:$downloadId"
    }
}

fun watchProgressFraction(positionMs: Long, durationMs: Long): Float =
    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

fun isWatchCompleted(positionMs: Long, durationMs: Long): Boolean =
    durationMs > 0L && (positionMs >= durationMs || watchProgressFraction(positionMs, durationMs) >= WATCH_COMPLETE_FRACTION)

fun shouldResumeWatch(positionMs: Long, durationMs: Long, completed: Boolean = false): Boolean {
    if (completed || positionMs < WATCH_RESUME_MIN_MS) return false
    if (durationMs <= 0L) return true
    return watchProgressFraction(positionMs, durationMs) < WATCH_COMPLETE_FRACTION
}

fun resumePositionMs(
    positionMs: Long,
    durationMs: Long,
    completed: Boolean = false,
): Long = if (shouldResumeWatch(positionMs, durationMs, completed)) positionMs else 0L

fun watchProgressLabel(entry: WatchHistoryEntry): String {
    if (entry.completed) return "Watched"
    val fraction = watchProgressFraction(entry.positionMs, entry.durationMs)
    if (entry.durationMs <= 0L || fraction <= 0f) return "Started"
    if (entry.positionMs < WATCH_RESUME_MIN_MS) return "Started"
    val remainingMs = (entry.durationMs - entry.positionMs).coerceAtLeast(0L)
    val minutesLeft = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
    return "$minutesLeft min left"
}

fun trimWatchHistory(
    entries: List<WatchHistoryEntry>,
    limit: Int = WATCH_HISTORY_LIMIT,
): List<WatchHistoryEntry> {
    val sorted = entries.sortedByDescending { it.updatedAt }
    if (sorted.size <= limit) return sorted
    val keepInProgress = sorted.filter { !it.completed }.take(limit)
    val completed = sorted.filter { it.completed }
    val remaining = (limit - keepInProgress.size).coerceAtLeast(0)
    return (keepInProgress + completed.take(remaining)).sortedByDescending { it.updatedAt }
}

fun continueWatchingEntries(
    entries: List<WatchHistoryEntry>,
    limit: Int = 10,
): List<WatchHistoryEntry> =
    entries
        .filter { shouldResumeWatch(it.positionMs, it.durationMs, it.completed) }
        .groupBy { it.groupKey }
        .values
        .mapNotNull { group -> group.maxByOrNull { it.updatedAt } }
        .sortedByDescending { it.updatedAt }
        .take(limit)

fun recentWatchHistory(entries: List<WatchHistoryEntry>, limit: Int = 5): List<WatchHistoryEntry> =
    entries.sortedByDescending { it.updatedAt }.take(limit)

fun formatWatchTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val delta = (nowMs - timestampMs).coerceAtLeast(0L)
    val minutes = delta / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "$minutes min ago"
        hours < 24L -> "$hours h ago"
        days < 7L -> "$days d ago"
        else -> "${days / 7L} w ago"
    }
}

object WatchHistoryStore {
    private const val TAG = "ReelweftWatchHistory"
    private const val FILE_NAME = "watch_history.json"

    private val lock = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "reelweft-watch-history").apply { isDaemon = true }
    }
    private var appContext: Context? = null
    private var loaded = false
    private val _entries = MutableStateFlow<List<WatchHistoryEntry>>(emptyList())
    val entries: StateFlow<List<WatchHistoryEntry>> = _entries.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            appContext = context.applicationContext
            loaded = true
            _entries.value = readEntries(appContext!!)
        }
    }

    fun find(key: String): WatchHistoryEntry? = _entries.value.firstOrNull { it.key == key }

    fun upsert(entry: WatchHistoryEntry, persist: Boolean = true) {
        synchronized(lock) {
            val updated = _entries.value.filterNot { it.key == entry.key } + entry
            _entries.value = trimWatchHistory(updated)
            if (persist) persistLocked()
        }
    }

    fun remove(key: String) {
        synchronized(lock) {
            val before = _entries.value
            val after = before.filterNot { it.key == key }
            if (after.size != before.size) {
                _entries.value = after
                persistLocked()
            }
        }
    }

    fun removeOffline(downloadId: String) {
        synchronized(lock) {
            val before = _entries.value
            val after = before.filterNot { it.offlineDownloadId == downloadId }
            if (after.size != before.size) {
                _entries.value = after
                persistLocked()
            }
        }
    }

    fun restore(entry: WatchHistoryEntry) = restoreAll(listOf(entry))

    fun restoreAll(entries: List<WatchHistoryEntry>) {
        if (entries.isEmpty()) return
        synchronized(lock) {
            val existing = _entries.value
            val missing = entries.filter { entry -> existing.none { it.key == entry.key } }
            if (missing.isEmpty()) return
            _entries.value = trimWatchHistory(existing + missing)
            persistLocked()
        }
    }

    fun clear() {
        synchronized(lock) {
            if (_entries.value.isEmpty()) return
            _entries.value = emptyList()
            persistLocked()
        }
    }

    fun persist() {
        synchronized(lock) { persistLocked() }
    }

    private fun persistLocked() {
        val context = appContext ?: return
        val snapshot = _entries.value.toList()
        writer.execute {
            runCatching {
                val array = JSONArray()
                snapshot.forEach { entry -> array.put(entryToJson(entry)) }
                val target = File(context.filesDir, FILE_NAME)
                val temp = File(context.filesDir, "$FILE_NAME.tmp")
                temp.writeText(array.toString())
                if (!temp.renameTo(target)) {
                    target.writeText(array.toString())
                    temp.delete()
                }
            }.onFailure { Log.w(TAG, "Could not save watch history: ${it.message}") }
        }
    }

    private fun readEntries(context: Context): List<WatchHistoryEntry> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching { entryFromJson(json) }.getOrNull()
            }.let { trimWatchHistory(it) }
        }.onFailure { Log.w(TAG, "Could not read watch history: ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun entryToJson(entry: WatchHistoryEntry): JSONObject = JSONObject().apply {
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

    private fun entryFromJson(json: JSONObject): WatchHistoryEntry {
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
}
