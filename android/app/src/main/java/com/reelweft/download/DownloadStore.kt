package com.reelweft.download

import android.content.Context
import android.os.Environment
import android.util.Log
import com.reelweft.data.Release
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

enum class DownloadState(val wire: String) {
    QUEUED("queued"),
    DOWNLOADING("downloading"),
    PAUSING("pausing"),
    PAUSED("paused"),
    COMPLETED("completed"),
    FAILED("failed"),
}

@Immutable
data class DownloadItem(
    val id: String,
    val title: String,
    val fileName: String,
    val filePath: String,
    val posterUrl: String?,
    val quality: String,
    val releaseJson: String,
    val downloadUrl: String,
    val headers: List<Pair<String, String>>,
    val maxHeight: Int? = null,
    val subtitleUrl: String?,
    val subtitlePath: String?,
    val state: DownloadState,
    val downloaded: Long = 0L,
    val total: Long? = null,
    val bytesPerSecond: Double = 0.0,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val refreshSource: Boolean = false,
    val groupTitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
)

object DownloadPaths {
    fun libraryDir(context: Context): File {
        val external = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
        val dir = if (external != null) {
            File(external, "Reelweft")
        } else {
            File(context.filesDir, "Reelweft")
        }
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun sanitizeStem(input: String): String {
        val cleaned = input
            .take(110)
            .map { character ->
                if (character.isISOControl() || character in "/\\:*?\"<>|") '_' else character
            }
            .joinToString("")
            .trim('.', ' ', '_')
        return cleaned.ifBlank { "Reelweft download" }
    }

    fun folderName(title: String): String =
        sanitizeStem(title).ifBlank { "Reelweft downloads" }

    /** Relative folders under the Reelweft library: `Title` or `Title/Season N`. */
    fun relativeDirectory(title: String, seasonNumber: Int? = null): List<String> {
        val folders = mutableListOf(folderName(title))
        if (seasonNumber != null && seasonNumber > 0) {
            folders += "Season $seasonNumber"
        }
        return folders
    }

    fun prepareDirectory(baseDir: File, title: String, seasonNumber: Int? = null): File {
        var directory = baseDir
        relativeDirectory(title, seasonNumber).forEach { part ->
            directory = File(directory, part)
            if (!directory.exists()) {
                directory.mkdirs()
            }
        }
        return directory
    }

    fun cleanupEmptyFolders(filePath: String, libraryRoot: File) {
        runCatching {
            val root = libraryRoot.canonicalFile
            var directory: File? = File(filePath).parentFile?.canonicalFile
            while (true) {
                val current = directory ?: break
                if (!current.path.startsWith(root.path + File.separator)) break
                val children = current.listFiles()
                if (children.isNullOrEmpty()) {
                    if (!current.delete()) break
                    directory = current.parentFile?.canonicalFile
                } else {
                    break
                }
            }
        }
    }

    fun fileNameFor(
        release: Release,
        title: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
    ): String {
        val base = release.filename.takeIf { it.isNotBlank() } ?: "$title ${release.displayQuality}"
        val knownExtensions = listOf(".mp4", ".mkv", ".webm", ".avi", ".mov", ".flv", ".wmv", ".m4v", ".ts", ".m2ts")
        val withoutContainer = if (knownExtensions.any { base.endsWith(it, ignoreCase = true) }) {
            base.substringBeforeLast('.')
        } else {
            base
        }
        var stem = sanitizeStem(withoutContainer)
        if (seasonNumber != null && episodeNumber != null) {
            val code = "S${seasonNumber.toString().padStart(2, '0')}E${episodeNumber.toString().padStart(2, '0')}"
            val marker = Regex(
                "(?i)(^|[^a-z0-9])s0*${seasonNumber}\\s*[._ -]?\\s*e0*${episodeNumber}([^0-9]|$)",
            )
            if (!marker.containsMatchIn(withoutContainer)) {
                stem = "$code - $stem"
            }
        }
        return "$stem.mp4"
    }

    fun subtitlePathFor(videoPath: String, subtitleUrl: String): String {
        val clean = subtitleUrl.substringBefore('?').substringBefore('#').lowercase()
        val ext = when {
            clean.endsWith(".vtt") -> "vtt"
            clean.endsWith(".srt") -> "srt"
            clean.endsWith(".ass") -> "ass"
            clean.endsWith(".ssa") -> "ssa"
            clean.endsWith(".ttml") -> "ttml"
            clean.endsWith(".xml") -> "ttml"
            else -> "vtt"
        }
        val file = File(videoPath)
        return File(file.parentFile, "${file.nameWithoutExtension}.$ext").absolutePath
    }

    fun subtitleMimeForPath(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return when (path.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase()) {
            "vtt" -> "text/vtt"
            "srt" -> "application/x-subrip"
            "ass", "ssa" -> "text/x-ssa"
            "ttml", "xml" -> "application/ttml+xml"
            else -> "text/vtt"
        }
    }

}

object DownloadStore {
    private const val TAG = "ReelweftDownloads"
    private const val FILE_NAME = "downloads.json"

    private val lock = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "reelweft-download-store").apply { isDaemon = true }
    }
    private var appContext: Context? = null
    private var loaded = false
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (loaded) return
            appContext = context.applicationContext
            loaded = true
            val loadedItems = readItems(appContext!!)
            val recovered = loadedItems.map { item ->
                if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSING ||
                    item.state == DownloadState.QUEUED
                ) {
                    item.copy(
                        state = DownloadState.PAUSED,
                        bytesPerSecond = 0.0,
                        error = "Interrupted. Tap resume to continue.",
                        refreshSource = true,
                    )
                } else {
                    item
                }
            }
            _items.value = recovered
            if (recovered != loadedItems) persistLocked()
        }
    }

    fun find(id: String): DownloadItem? = _items.value.firstOrNull { it.id == id }

    fun add(item: DownloadItem) {
        synchronized(lock) {
            _items.value = _items.value.filterNot { it.id == item.id } + item
            persistLocked()
        }
    }

    fun update(
        id: String,
        persist: Boolean = true,
        transform: (DownloadItem) -> DownloadItem,
    ): DownloadItem? {
        synchronized(lock) {
            var changed: DownloadItem? = null
            var didChange = false
            _items.value = _items.value.map { item ->
                if (item.id == id) {
                    val next = transform(item)
                    if (next != item) {
                        changed = next
                        didChange = true
                        next
                    } else {
                        item
                    }
                } else {
                    item
                }
            }
            if (didChange && persist) persistLocked()
            return changed
        }
    }

    fun remove(id: String) {
        synchronized(lock) {
            _items.value = _items.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    fun markQueued(id: String, refreshSource: Boolean): DownloadItem? =
        update(id) { item ->
            item.copy(
                state = DownloadState.QUEUED,
                error = null,
                bytesPerSecond = 0.0,
                refreshSource = refreshSource || item.refreshSource,
            )
        }

    fun markPaused(id: String): DownloadItem? =
        update(id) { item ->
            if (item.state == DownloadState.QUEUED || item.state == DownloadState.DOWNLOADING ||
                item.state == DownloadState.PAUSING
            ) {
                item.copy(state = DownloadState.PAUSED, bytesPerSecond = 0.0, error = null)
            } else {
                item
            }
        }

    fun persist() {
        synchronized(lock) { persistLocked() }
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
            }.onFailure { Log.w(TAG, "Could not save download queue: ${it.message}") }
        }
    }

    private fun readItems(context: Context): List<DownloadItem> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching { itemFromJson(json) }.getOrNull()
            }
        }.onFailure { Log.w(TAG, "Could not read download queue: ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun itemToJson(item: DownloadItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("title", item.title)
        put("fileName", item.fileName)
        put("filePath", item.filePath)
        put("posterUrl", item.posterUrl ?: JSONObject.NULL)
        put("quality", item.quality)
        put("releaseJson", item.releaseJson)
        put("downloadUrl", item.downloadUrl)
        put("headers", JSONArray().apply {
            item.headers.forEach { (name, value) -> put(JSONArray().put(name).put(value)) }
        })
        put("maxHeight", item.maxHeight ?: JSONObject.NULL)
        put("subtitleUrl", item.subtitleUrl ?: JSONObject.NULL)
        put("subtitlePath", item.subtitlePath ?: JSONObject.NULL)
        put("state", item.state.wire)
        put("downloaded", item.downloaded)
        put("total", item.total ?: JSONObject.NULL)
        put("bytesPerSecond", item.bytesPerSecond)
        put("error", item.error ?: JSONObject.NULL)
        put("createdAt", item.createdAt)
        put("refreshSource", item.refreshSource)
        put("groupTitle", item.groupTitle ?: JSONObject.NULL)
        put("seasonNumber", item.seasonNumber ?: JSONObject.NULL)
        put("episodeNumber", item.episodeNumber ?: JSONObject.NULL)
        put("episodeTitle", item.episodeTitle ?: JSONObject.NULL)
    }

    private fun itemFromJson(json: JSONObject): DownloadItem {
        val headersArray = json.optJSONArray("headers")
        val headers = headersArray?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                val pair = array.optJSONArray(index) ?: return@mapNotNull null
                if (pair.length() < 2) null else pair.optString(0) to pair.optString(1)
            }
        } ?: emptyList()
        val state = DownloadState.entries.firstOrNull { it.wire == json.optString("state") }
            ?: DownloadState.PAUSED
        return DownloadItem(
            id = json.getString("id"),
            title = json.optString("title"),
            fileName = json.optString("fileName"),
            filePath = json.getString("filePath"),
            posterUrl = json.optString("posterUrl").takeIf { it.isNotBlank() && !json.isNull("posterUrl") },
            quality = json.optString("quality"),
            releaseJson = json.optString("releaseJson"),
            downloadUrl = json.optString("downloadUrl"),
            headers = headers,
            maxHeight = if (json.isNull("maxHeight")) null else json.optInt("maxHeight").takeIf { it > 0 },
            subtitleUrl = json.optString("subtitleUrl").takeIf { it.isNotBlank() && !json.isNull("subtitleUrl") },
            subtitlePath = json.optString("subtitlePath").takeIf { it.isNotBlank() && !json.isNull("subtitlePath") },
            state = state,
            downloaded = json.optLong("downloaded", 0L),
            total = if (json.isNull("total")) null else json.optLong("total").takeIf { it > 0L },
            bytesPerSecond = json.optDouble("bytesPerSecond", 0.0),
            error = json.optString("error").takeIf { it.isNotBlank() && !json.isNull("error") },
            createdAt = json.optLong("createdAt", System.currentTimeMillis()),
            refreshSource = json.optBoolean("refreshSource", false),
            groupTitle = json.optString("groupTitle").takeIf { it.isNotBlank() && !json.isNull("groupTitle") },
            seasonNumber = if (json.isNull("seasonNumber")) null else json.optInt("seasonNumber").takeIf { it > 0 },
            episodeNumber = if (json.isNull("episodeNumber")) null else json.optInt("episodeNumber").takeIf { it > 0 },
            episodeTitle = json.optString("episodeTitle").takeIf { it.isNotBlank() && !json.isNull("episodeTitle") },
        )
    }
}
