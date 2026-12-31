package com.pdevlabs.moviebox.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pdevlabs.moviebox.MainActivity
import com.pdevlabs.moviebox.R
import com.pdevlabs.moviebox.core.NativeBridge

/**
 * Keeps the app process and its native loopback relay alive while an external
 * player is in the foreground. Android may reclaim background processes, so the
 * relay cannot rely on the activity remaining alive.
 */
class ExternalPlaybackService : Service() {
    private var sessionId: String? = null
    private var relayRunning = false

    override fun onCreate() {
        super.onCreate()
        NativeBridge.ensureInitialized(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRelay()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                stopRelay()
                sessionId = intent.getStringExtra(EXTRA_SESSION_ID)
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "External player" }
                val notification = buildNotification(title)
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
                relayRunning = true
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopRelay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopRelay() {
        if (!relayRunning && sessionId == null) return
        relayRunning = false
        val session = sessionId
        sessionId = null
        runCatching {
            NativeBridge.call(
                "stopRelay",
                org.json.JSONObject().put("sessionId", session ?: org.json.JSONObject.NULL),
            )
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "External playback relay",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps the local stream relay running while another player is open."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(title: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ExternalPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Playing in another app")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openIntent)
            .addAction(0, "Stop relay", stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.pdevlabs.moviebox.action.START_EXTERNAL_RELAY"
        const val ACTION_STOP = "com.pdevlabs.moviebox.action.STOP_EXTERNAL_RELAY"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_TITLE = "title"
        private const val CHANNEL_ID = "external_playback_relay"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context, sessionId: String, title: String) {
            val intent = Intent(context, ExternalPlaybackService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_TITLE, title)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ExternalPlaybackService::class.java))
        }
    }
}
