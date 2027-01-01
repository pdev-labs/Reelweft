package com.reelweft.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.reelweft.MainActivity
import com.reelweft.R

object PlaybackRuntime {
    @Volatile
    var controller: PlaybackController? = null

    @Volatile
    var onStopRequested: (() -> Unit)? = null
}

/**
 * Keeps audio and picture-in-picture playback alive when Reelweft is in the
 * background or the screen is off, with play/pause/stop controls in the shade.
 */
class PlaybackService : Service() {
    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            PlaybackRuntime.onStopRequested?.invoke()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == ACTION_TOGGLE) {
            val controller = PlaybackRuntime.controller
            if (controller != null) {
                controller.togglePlayPause()
                update(this, lastTitle, lastSubtitle, controller.player.isPlaying)
            }
            return START_NOT_STICKY
        }
        if (intent != null) {
            lastTitle = intent.getStringExtra(EXTRA_TITLE) ?: lastTitle
            lastSubtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: lastSubtitle
            if (intent.hasExtra(EXTRA_PLAYING)) {
                lastPlaying = intent.getBooleanExtra(EXTRA_PLAYING, false)
            }
        }
        startForeground(NOTIFICATION_ID, buildNotification(this, lastTitle, lastSubtitle, lastPlaying))
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        private const val CHANNEL_ID = "reelweft_playback"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_TOGGLE = "com.reelweft.action.TOGGLE_PLAYBACK"
        private const val ACTION_STOP = "com.reelweft.action.STOP_PLAYBACK"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_PLAYING = "playing"

        @Volatile
        private var isRunning: Boolean = false

        @Volatile
        private var lastTitle: String = ""

        @Volatile
        private var lastSubtitle: String = ""

        @Volatile
        private var lastPlaying: Boolean = false

        fun start(context: Context, title: String, subtitle: String, playing: Boolean) {
            val app = context.applicationContext
            isRunning = true
            lastTitle = title
            lastSubtitle = subtitle
            lastPlaying = playing
            createChannel(app)
            val intent = Intent(app, PlaybackService::class.java).apply {
                action = "com.reelweft.action.START_PLAYBACK"
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_PLAYING, playing)
            }
            ContextCompat.startForegroundService(app, intent)
        }

        fun update(context: Context, title: String, subtitle: String, playing: Boolean) {
            lastTitle = title
            lastSubtitle = subtitle
            lastPlaying = playing
            if (!isRunning) return
            val app = context.applicationContext
            val manager = app.getSystemService(NotificationManager::class.java) ?: return
            createChannel(app)
            manager.notify(NOTIFICATION_ID, buildNotification(app, title, subtitle, playing))
        }

        fun stop(context: Context) {
            isRunning = false
            context.stopService(Intent(context, PlaybackService::class.java))
        }

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationChannel::class.java)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Playback",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Playback controls while Reelweft plays in the background."
                    setShowBadge(false)
                }
                manager?.createNotificationChannel(channel)
            }
        }

        private fun buildNotification(
            context: Context,
            title: String,
            subtitle: String,
            playing: Boolean,
        ): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val toggleIntent = PendingIntent.getService(
                context,
                1,
                Intent(context, PlaybackService::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val stopIntent = PendingIntent.getService(
                context,
                2,
                Intent(context, PlaybackService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title.ifBlank { "Reelweft" })
                .setContentText(subtitle)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(
                    R.drawable.ic_notification,
                    if (playing) "Pause" else "Play",
                    toggleIntent,
                )
                .addAction(R.drawable.ic_notification, "Stop", stopIntent)
                .build()
        }
    }
}
