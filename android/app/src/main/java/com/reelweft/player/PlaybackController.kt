package com.reelweft.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.reelweft.ui.PlayerRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the single ExoPlayer instance so playback can continue while the player
 * UI is minimized to the in-app floating card, Android picture-in-picture, or
 * the background audio notification.
 */
class PlaybackController(
    context: Context,
    private val onProgress: (positionMs: Long, durationMs: Long, ended: Boolean, persistNow: Boolean) -> Unit,
    private val onEnded: () -> Unit,
    private val onPlayingChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastDurationMs = 0L
    private var tickerJob: Job? = null
    private var activeStreamKey: String? = null
    private var suppressProgress = false

    private val _buffering = MutableStateFlow(true)
    val buffering: StateFlow<Boolean> = _buffering.asStateFlow()

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private val _ended = MutableStateFlow(false)
    val ended: StateFlow<Boolean> = _ended.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
                .build(),
        )
        .setAudioAttributes(AudioAttributes.DEFAULT, true)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            setWakeMode(C.WAKE_MODE_LOCAL)
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    val message = friendlyPlaybackError(error)
                    _error.value = message
                    _buffering.value = false
                    _ended.value = false
                    onError(message)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _playing.value = isPlaying
                    onPlayingChanged(isPlaying)
                    if (!isPlaying && !suppressProgress) {
                        val pos = currentPosition.coerceAtLeast(0L)
                        if (pos >= 1_000L && playbackState != Player.STATE_ENDED) {
                            val dur = duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: lastDurationMs
                            onProgress(pos, dur, false, true)
                        }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _buffering.value = playbackState == Player.STATE_BUFFERING
                    val isEnded = playbackState == Player.STATE_ENDED
                    _ended.value = isEnded
                    if (isEnded && !suppressProgress) {
                        val dur = duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: lastDurationMs
                        if (dur > 0L) lastDurationMs = dur
                        val pos = currentPosition.coerceAtLeast(dur)
                        onProgress(pos, lastDurationMs, true, true)
                        onEnded()
                    }
                }
            })
        }

    var currentSpeed: Float = 1f
        private set

    fun start(request: PlayerRequest) {
        val key = request.streamUrl to request.subtitleUrl
        activeStreamKey = request.streamUrl
        _error.value = null
        _buffering.value = true
        _playing.value = false
        _ended.value = false
        lastDurationMs = 0L
        suppressProgress = true
        try {
            player.stop()
            player.clearMediaItems()
            player.setPlaybackSpeed(currentSpeed)
            player.setMediaItem(buildMediaItem(request))
            if (request.initialPositionMs > 0L) {
                player.seekTo(request.initialPositionMs)
            }
            player.prepare()
            player.playWhenReady = true
        } finally {
            suppressProgress = false
        }
        startTicker(key)
    }

    fun stop() {
        activeStreamKey = null
        tickerJob?.cancel()
        tickerJob = null
        _error.value = null
        _buffering.value = false
        _playing.value = false
        _ended.value = false
        suppressProgress = true
        try {
            player.stop()
            player.clearMediaItems()
        } finally {
            suppressProgress = false
        }
    }

    fun pause() {
        player.pause()
    }

    fun play() {
        player.play()
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun replay() {
        _ended.value = false
        player.seekToDefaultPosition()
        player.play()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun setSpeed(speed: Float) {
        currentSpeed = speed
        player.setPlaybackSpeed(speed)
    }

    fun release() {
        tickerJob?.cancel()
        scope.cancel()
        player.release()
    }

    private fun startTicker(key: Pair<String, String?>) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                if (!suppressProgress &&
                    (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
                ) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val reported = player.duration
                    if (reported != C.TIME_UNSET && reported > 0L) {
                        lastDurationMs = reported
                    }
                    if (player.playbackState != Player.STATE_IDLE) {
                        onProgress(pos, lastDurationMs, false, false)
                    }
                }
                delay(500)
            }
        }
    }

    private fun buildMediaItem(request: PlayerRequest): MediaItem {
        val subtitles = ArrayList<MediaItem.SubtitleConfiguration>()
        if (request.subtitleUrl != null) {
            subtitles += MediaItem.SubtitleConfiguration.Builder(Uri.parse(request.subtitleUrl))
                .setMimeType(request.subtitleMimeType ?: "text/vtt")
                .setLanguage("und")
                .setLabel(request.subtitleName ?: "Subtitle")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
        request.subtitles.forEach { option ->
            val sameAsSelected = request.subtitleName != null &&
                option.name.trim().equals(request.subtitleName.trim(), ignoreCase = true)
            if (sameAsSelected || option.url.isBlank()) return@forEach
            val mime = when {
                option.url.contains(".srt", ignoreCase = true) -> "application/x-subrip"
                option.url.contains(".ass", ignoreCase = true) -> "text/x-ssa"
                else -> "text/vtt"
            }
            subtitles += MediaItem.SubtitleConfiguration.Builder(Uri.parse(option.url))
                .setMimeType(mime)
                .setLanguage("und")
                .setLabel(option.name)
                .setSelectionFlags(0)
                .build()
        }
        return MediaItem.Builder()
            .setUri(request.streamUrl)
            .setSubtitleConfigurations(subtitles)
            .build()
    }
}

private fun friendlyPlaybackError(error: PlaybackException): String {
    val raw = error.cause?.message ?: error.message ?: "Unknown error"
    return when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Could not reach the stream server. Check your connection or pick another source."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "The source refused the stream. Try another source or quality."
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FAILED ->
            "This device cannot play this stream. Try another quality or source."
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
            "Could not read the stream. Try another source."
        else -> raw.take(240)
    }
}
