package com.reelweft.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.reelweft.MainActivity
import com.reelweft.R
import com.reelweft.data.NativeReelweftRepository
import com.reelweft.data.ReelweftRepository
import com.reelweft.data.parseRelease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.Locale

class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository: ReelweftRepository by lazy { NativeReelweftRepository(this) }
    private var loopJob: Job? = null
    private var lastNotificationStamp: String? = null

    override fun onCreate() {
        super.onCreate()
        DownloadStore.ensureLoaded(this)
        ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val jobId = intent?.getStringExtra(EXTRA_JOB_ID)
        lastNotificationStamp = null
        updateProgressNotification(force = true)

        when (action) {
            ACTION_PAUSE -> if (jobId != null) scope.launch { handlePause(jobId) }
            ACTION_CANCEL -> if (jobId != null) scope.launch { handleCancel(jobId) }
            ACTION_RESUME -> {
                if (jobId != null) DownloadStore.markQueued(jobId, refreshSource = true)
                ensureLoop()
            }
            ACTION_START -> ensureLoop()
            else -> ensureLoop()
        }
        if (action == ACTION_PAUSE || action == ACTION_CANCEL) ensureLoop()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureLoop() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch { runLoop() }
    }

    private fun canStartQueuedNow(): Boolean {
        val preferences = DownloadPreferencesStore(this).load()
        if (!preferences.wifiOnly) return true
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private suspend fun runLoop() {
        var ticks = 0
        while (currentCoroutineContext().isActive) {
            val snapshot = DownloadStore.items.value
            val active = snapshot.filter {
                it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PAUSING
            }
            val queued = snapshot.filter { it.state == DownloadState.QUEUED }
            val limit = DownloadPreferencesStore(this).load().maxConcurrent.coerceIn(1, 3)
            var started = false
            if (queued.isNotEmpty()) {
                if (canStartQueuedNow()) {
                    val slots = (limit - active.size).coerceAtLeast(0)
                    queued.take(slots).forEach { next ->
                        startQueued(next)
                        started = true
                    }
                } else {
                    updateProgressNotification(force = true)
                    delay(1_500)
                    continue
                }
            }
            if (active.isEmpty() && !started) {
                finishService()
                return
            }

            if (active.isNotEmpty()) {
                refreshStatuses()
            }
            updateProgressNotification()
            ticks++
            if (ticks % 10 == 0) DownloadStore.persist()
            delay(500)
        }
    }

    private suspend fun startQueued(record: DownloadItem) {
        try {
            var current = DownloadStore.find(record.id) ?: return
            if (current.refreshSource && current.releaseJson.isNotBlank()) {
                val release = parseRelease(JSONObject(current.releaseJson))
                val source = repository.resolveDownload(release)
                current = DownloadStore.update(current.id) {
                    it.copy(
                        downloadUrl = source.url,
                        headers = source.headers,
                        maxHeight = source.maxHeight,
                        refreshSource = false,
                    )
                } ?: return
            }
            val ffmpegPath = File(applicationInfo.nativeLibraryDir, "libffmpeg.so").absolutePath
            val status = repository.startDownload(
                jobId = current.id,
                url = current.downloadUrl,
                headers = current.headers,
                destination = current.filePath,
                maxHeight = current.maxHeight,
                ffmpegPath = ffmpegPath,
            )
            DownloadStore.update(current.id) { item ->
                item.copy(
                    state = DownloadState.DOWNLOADING,
                    downloaded = status.downloaded,
                    total = status.total ?: item.total,
                    bytesPerSecond = status.bytesPerSecond,
                    error = null,
                )
            }
        } catch (error: Exception) {
            DownloadStore.update(record.id) { item ->
                item.copy(
                    state = DownloadState.FAILED,
                    bytesPerSecond = 0.0,
                    error = friendlyDownloadError(error.message),
                )
            }
        }
    }

    private suspend fun refreshStatuses() {
        val active = DownloadStore.items.value.filter {
            it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PAUSING
        }
        if (active.isEmpty()) return
        val statuses = runCatching { repository.downloadStatuses() }.getOrNull() ?: return
        val byId = statuses.associateBy { it.jobId }
        for (item in active) {
            val status = byId[item.id] ?: continue
            when (status.state) {
                "running" -> {
                    if (item.state != DownloadState.PAUSING) {
                        DownloadStore.update(item.id, persist = false) { current ->
                            current.copy(
                                downloaded = status.downloaded,
                                total = status.total ?: current.total,
                                bytesPerSecond = status.bytesPerSecond,
                            )
                        }
                    }
                }
                "paused" -> {
                    DownloadStore.update(item.id) { current ->
                        current.copy(
                            state = DownloadState.PAUSED,
                            downloaded = status.downloaded,
                            total = status.total ?: current.total,
                            bytesPerSecond = 0.0,
                            error = null,
                        )
                    }
                    startForegroundWith(currentProgressNotification())
                }
                "completed" -> finalizeCompleted(item, status.downloaded)
                "failed" -> {
                    DownloadStore.update(item.id) { current ->
                        current.copy(
                            state = DownloadState.FAILED,
                            downloaded = status.downloaded,
                            total = status.total ?: current.total,
                            bytesPerSecond = 0.0,
                            error = friendlyDownloadError(status.error),
                        )
                    }
                    startForegroundWith(currentProgressNotification())
                }
                "cancelled" -> DownloadStore.remove(item.id)
            }
        }
    }

    private suspend fun finalizeCompleted(item: DownloadItem, reportedBytes: Long) {
        val file = File(item.filePath)
        val fileBytes = file.length().takeIf { it > 0L } ?: 0L
        if (!file.isFile || fileBytes <= 0L) {
            DownloadStore.update(item.id) { current ->
                current.copy(
                    state = DownloadState.FAILED,
                    downloaded = reportedBytes.coerceAtLeast(current.downloaded),
                    bytesPerSecond = 0.0,
                    error = "The downloaded file is missing or incomplete. Tap Retry to download it again.",
                )
            }
            startForegroundWith(currentProgressNotification())
            return
        }
        var savedSubtitle: String? = null
        val subtitleDestination = item.subtitlePath
        if (!item.subtitleUrl.isNullOrBlank() && !subtitleDestination.isNullOrBlank()) {
            val ok = runCatching {
                repository.saveSubtitle(item.subtitleUrl, item.headers, subtitleDestination)
            }.isSuccess && File(subtitleDestination).isFile
            if (ok) savedSubtitle = subtitleDestination else File(subtitleDestination).delete()
        }
        DownloadStore.update(item.id) { current ->
            current.copy(
                state = DownloadState.COMPLETED,
                downloaded = fileBytes,
                total = fileBytes,
                bytesPerSecond = 0.0,
                error = null,
                subtitlePath = savedSubtitle,
            )
        }
        notifyCompleted(item.title)
    }

    private suspend fun handlePause(jobId: String) {
        val item = DownloadStore.find(jobId) ?: return
        when (item.state) {
            DownloadState.QUEUED -> DownloadStore.markPaused(jobId)
            DownloadState.DOWNLOADING -> {
                DownloadStore.update(jobId) { it.copy(state = DownloadState.PAUSING, bytesPerSecond = 0.0) }
                runCatching { repository.pauseDownload(jobId) }
                    .onFailure { error ->
                        DownloadStore.update(jobId) { current ->
                            current.copy(
                                state = DownloadState.PAUSED,
                                bytesPerSecond = 0.0,
                                error = error.message,
                            )
                        }
                    }
            }
            else -> Unit
        }
    }

    private suspend fun handleCancel(jobId: String) {
        val item = DownloadStore.find(jobId)
        runCatching { repository.cancelDownload(jobId) }
        DownloadStore.remove(jobId)
        if (item != null) {
            item.subtitlePath?.let { runCatching { File(it).delete() } }
        }
    }

    private suspend fun finishService() {
        DownloadStore.persist()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun updateProgressNotification(force: Boolean = false) {
        val items = DownloadStore.items.value
        val active = items.firstOrNull {
            it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PAUSING
        } ?: items.firstOrNull { it.state == DownloadState.QUEUED }
        val stamp = active?.let {
            "${it.id}|${it.state.wire}|${it.downloaded / 65_536L}|${it.total}|${(it.bytesPerSecond / 131_072.0).toInt()}"
        } ?: "idle"
        if (!force && stamp == lastNotificationStamp) return
        lastNotificationStamp = stamp
        startForegroundWith(currentProgressNotification())
    }

    private fun startForegroundWith(notification: Notification) {
        runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                },
            )
        }
    }

    private fun currentProgressNotification(): Notification {
        val items = DownloadStore.items.value
        val active = items.firstOrNull {
            it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PAUSING
        } ?: items.firstOrNull { it.state == DownloadState.QUEUED }
        if (active == null) {
            return buildProgressNotification(
                title = "Reelweft downloads",
                text = "Finishing up…",
                progress = 0,
                indeterminate = true,
            )
        }
        if (active.state == DownloadState.QUEUED && !canStartQueuedNow()) {
            return buildProgressNotification(
                title = active.title,
                text = "Waiting for Wi-Fi to start downloading",
                progress = 0,
                indeterminate = true,
            )
        }
        val percent = active.total?.takeIf { it > 0L }?.let {
            ((active.downloaded * 100L) / it).coerceIn(0L, 100L).toInt()
        }
        val text = when (active.state) {
            DownloadState.DOWNLOADING -> {
                val downloaded = formatBytes(active.downloaded).ifBlank { "0 MB" }
                val bytes = if (active.total != null) {
                    "$downloaded of ${formatBytes(active.total)} · $percent%"
                } else {
                    "$downloaded downloaded"
                }
                val speed = if (active.bytesPerSecond > 1.0) " · ${formatBytes(active.bytesPerSecond.toLong())}/s" else ""
                "$bytes$speed"
            }
            DownloadState.PAUSING -> "Pausing…"
            DownloadState.QUEUED -> "Waiting to start"
            else -> active.quality
        }
        return buildProgressNotification(
            title = active.title,
            text = text,
            progress = percent ?: 0,
            indeterminate = active.state != DownloadState.DOWNLOADING || active.total == null,
        )
    }

    private fun buildProgressNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openIntent)
            .setProgress(100, progress, indeterminate)
        return builder.build()
    }

    private fun notifyCompleted(title: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            3,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Download complete")
            .setContentText("$title is ready to watch offline.")
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(title.hashCode(), notification)
        }
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_PROGRESS) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PROGRESS,
                    "Downloads",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Progress for offline video downloads."
                    setShowBadge(false)
                },
            )
        }
        if (manager.getNotificationChannel(CHANNEL_COMPLETE) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_COMPLETE,
                    "Download complete",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Alerts when a title is ready for offline playback."
                },
            )
        }
    }

    companion object {
        const val ACTION_START = "com.reelweft.action.START_DOWNLOAD"
        const val ACTION_PAUSE = "com.reelweft.action.PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "com.reelweft.action.RESUME_DOWNLOAD"
        const val ACTION_CANCEL = "com.reelweft.action.CANCEL_DOWNLOAD"
        const val EXTRA_JOB_ID = "job_id"
        private const val CHANNEL_PROGRESS = "downloads_progress"
        private const val CHANNEL_COMPLETE = "downloads_complete"
        private const val NOTIFICATION_ID = 4103

        fun start(context: Context, jobId: String) {
            send(context, ACTION_START, jobId)
        }

        fun pause(context: Context, jobId: String) {
            send(context, ACTION_PAUSE, jobId)
        }

        fun resume(context: Context, jobId: String) {
            send(context, ACTION_RESUME, jobId)
        }

        fun cancel(context: Context, jobId: String) {
            send(context, ACTION_CANCEL, jobId)
        }

        private fun send(context: Context, action: String, jobId: String) {
            val intent = Intent(context, DownloadService::class.java)
                .setAction(action)
                .putExtra(EXTRA_JOB_ID, jobId)
            ContextCompat.startForegroundService(context, intent)
        }

        private fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1024.0) {
                String.format(Locale.US, "%.2f GB", mb / 1024.0)
            } else {
                String.format(Locale.US, "%.1f MB", mb)
            }
        }
    }
}

private fun friendlyDownloadError(raw: String?): String {
    val message = raw?.trim().orEmpty()
    if (message.isEmpty()) return "The download failed. Tap Retry to try again."
    val lower = message.lowercase()
    val network = listOf(
        "timed out",
        "timeout",
        "connection",
        "connect",
        "network",
        "offline",
        "unreachable",
        "host",
        "dns",
        "resolve",
        "broken pipe",
        "reset by peer",
    )
    if (network.any { it in lower }) {
        return "Connection lost. Check your network and tap Retry to continue."
    }
    return message
}
