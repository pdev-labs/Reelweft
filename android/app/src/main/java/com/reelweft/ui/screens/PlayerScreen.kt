package com.reelweft.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.TypedValue
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.reelweft.data.CatalogItem
import com.reelweft.data.MediaId
import com.reelweft.data.Season
import com.reelweft.data.providerLabel
import com.reelweft.player.PlaybackController
import com.reelweft.ui.Motion
import com.reelweft.ui.PlayerNavigation
import com.reelweft.ui.PlayerRequest
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusFilledIconButton
import com.reelweft.ui.components.FocusFilterChip
import com.reelweft.ui.components.FocusIconButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.PosterCard
import com.reelweft.ui.components.SkeletonPosterCard
import com.reelweft.ui.components.rememberSkeletonPhase
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.util.Locale
import kotlin.math.roundToInt

private const val MAX_ZOOM = 3f
private const val MAX_PLAYBACK_SPEED = 32f
private const val MIN_CUSTOM_SPEED = 0.05f
private val SPEED_PRESETS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f, 3.5f, 4f)

private enum class GestureMode {
    Undecided,
    LongPress,
    Scrub,
    Brightness,
    Volume,
    Pinch,
    Pan,
}

private data class PlayerHud(
    val icon: ImageVector,
    val text: String,
    val fraction: Float? = null,
)

private data class PlayerTrackOption(
    val key: String,
    val label: String,
    val group: TrackGroup,
    val trackIndex: Int,
)

@Composable
fun PlayerScreen(
    request: PlayerRequest,
    playback: PlaybackController,
    navigation: PlayerNavigation = PlayerNavigation(),
    onBack: () -> Unit,
    onClose: () -> Unit = onBack,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onSelectEpisode: (Int, Int) -> Unit = { _, _ -> },
    onDismissNavigationError: () -> Unit = {},
    gesturesEnabled: Boolean = true,
    recommendations: List<CatalogItem> = emptyList(),
    recommendationsLoading: Boolean = false,
    recommendationsError: String? = null,
    onLoadRecommendations: (String, String?, String?) -> Unit = { _, _, _ -> },
    onOpenRecommendation: (CatalogItem) -> Unit = {},
    onTitleActions: (CatalogItem) -> Unit = {},
    onEnterPip: () -> Unit = {},
    inPictureInPicture: Boolean = false,
    autoplayNext: Boolean = true,
    onAutoplayNextChange: (Boolean) -> Unit = {},
    preferredSpeed: Float = 1f,
    onSpeedChanged: (Float) -> Unit = {},
    subtitleSize: String = "medium",
    subtitleBackground: String = "dark",
    subtitlePosition: String = "bottom",
) {
    // Include the episode identity, not just the relay URL, so every automatic
    // or manual episode change resets and restarts the timeline/position state.
    val playbackKey = listOf(
        request.streamUrl,
        request.subtitleUrl,
        request.title,
        request.episodeLabel,
        request.seasonNumber,
        request.episodeNumber,
    )
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current
    val windowLayout = rememberWindowLayout()
    val haptics = LocalHapticFeedback.current
    val player = playback.player
    val errorMessage by playback.error.collectAsStateWithLifecycle()
    val buffering by playback.buffering.collectAsStateWithLifecycle()
    val playing by playback.playing.collectAsStateWithLifecycle()
    val playbackEnded by playback.ended.collectAsStateWithLifecycle()
    var fullscreen by remember { mutableStateOf(configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val initialBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    val initialVolume = remember(audioManager) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
    }

    var controlsVisible by remember(playbackKey) { mutableStateOf(true) }
    var interactionTick by remember(playbackKey) { mutableStateOf(0) }
    val overlayInsets = if (fullscreen) {
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
    } else {
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    }

    fun setFullscreen(next: Boolean) {
        fullscreen = next
        // Phones return to portrait when leaving fullscreen, but tablets,
        // foldables, TVs and resizable desktop windows keep their own
        // orientation instead of being locked upright by the player.
        activity?.requestedOrientation = when {
            windowLayout.isTelevision -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            next -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            configuration.smallestScreenWidthDp >= 600 -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        interactionTick++
    }
    var positionMs by remember(playbackKey) { mutableStateOf(0L) }
    var durationMs by remember(playbackKey) { mutableStateOf(0L) }
    var scrubbing by remember(playbackKey) { mutableStateOf(false) }
    var scrubFraction by remember(playbackKey) { mutableStateOf(0f) }
    var zoom by remember(playbackKey) { mutableStateOf(1f) }
    var pan by remember(playbackKey) { mutableStateOf(Offset.Zero) }
    var dragOffsetY by remember(playbackKey) { mutableStateOf(0f) }
    var locked by remember { mutableStateOf(false) }
    var playbackSpeed by remember(playbackKey) { mutableStateOf(preferredSpeed) }
    var audioTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var videoQualityLabel by remember { mutableStateOf<String?>(null) }
    var selectedAudioKey by remember { mutableStateOf<String?>(null) }
    var subtitlesEnabled by remember(playbackKey) {
        mutableStateOf(request.subtitleUrl != null || !request.subtitleName.isNullOrBlank())
    }
    var countdownSeconds by remember(playbackKey) { mutableStateOf(5) }
    var countdownCancelled by remember(playbackKey) { mutableStateOf(false) }
    var brightness by remember(activity) {
        mutableStateOf(if (initialBrightness >= 0f) initialBrightness else 0.5f)
    }
    var volumeFraction by remember(audioManager) { mutableStateOf(initialVolume) }
    var hud by remember(playbackKey) { mutableStateOf<PlayerHud?>(null) }
    var hudVisible by remember(playbackKey) { mutableStateOf(false) }
    var hudToken by remember(playbackKey) { mutableStateOf(0) }

    fun showHud(icon: ImageVector, text: String, fraction: Float? = null) {
        hud = PlayerHud(icon, text, fraction)
        hudToken += 1
        hudVisible = true
    }

    fun selectSpeed(next: Float) {
        val clamped = next.coerceIn(MIN_CUSTOM_SPEED, MAX_PLAYBACK_SPEED)
        playbackSpeed = clamped
        playback.setSpeed(clamped)
        onSpeedChanged(clamped)
        interactionTick++
        showHud(Icons.Rounded.Speed, "${formatSpeed(clamped)} speed", null)
    }

    fun applySubtitleTrack(option: PlayerTrackOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .addOverride(TrackSelectionOverride(option.group, option.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
        subtitlesEnabled = option != null
        interactionTick++
        showHud(
            Icons.Rounded.Subtitles,
            if (option == null) "Subtitles off" else "Subtitles: ${option.label}",
            null,
        )
    }

    fun applyAudioTrack(option: PlayerTrackOption) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .addOverride(TrackSelectionOverride(option.group, option.trackIndex))
            .build()
        selectedAudioKey = option.key
        interactionTick++
        showHud(Icons.Rounded.Audiotrack, "Audio: ${option.label}", null)
    }

    fun syncTracks(tracks: Tracks) {
        val audio = ArrayList<PlayerTrackOption>()
        val text = ArrayList<PlayerTrackOption>()
        var detectedQuality: String? = null
        tracks.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (index in 0 until group.length()) {
                        if (!group.isSupported(index)) continue
                        val format = group.getTrackFormat(index)
                        val label = format.label?.trim()?.takeIf { it.isNotEmpty() }
                            ?: format.language?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", true) }
                                ?.uppercase(Locale.getDefault())
                            ?: "Audio ${audio.size + 1}"
                        val option = PlayerTrackOption(
                            key = "$groupIndex:$index",
                            label = label,
                            group = group.mediaTrackGroup,
                            trackIndex = index,
                        )
                        audio += option
                        if (group.isSelected(index)) selectedAudioKey = option.key
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (index in 0 until group.length()) {
                        if (!group.isSupported(index)) continue
                        val format = group.getTrackFormat(index)
                        val label = format.label?.trim()?.takeIf { it.isNotEmpty() }
                            ?: format.language?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", true) }
                                ?.uppercase(Locale.getDefault())
                            ?: "Subtitle ${text.size + 1}"
                        text += PlayerTrackOption(
                            key = "$groupIndex:$index",
                            label = label,
                            group = group.mediaTrackGroup,
                            trackIndex = index,
                        )
                    }
                }
                C.TRACK_TYPE_VIDEO -> {
                    for (index in 0 until group.length()) {
                        if (!group.isSupported(index)) continue
                        val format = group.getTrackFormat(index)
                        if (format.height > 0) detectedQuality = "${format.height}p"
                    }
                }
            }
        }
        audioTracks = audio
        textTracks = text
        detectedQuality?.let { videoQualityLabel = it }
    }

    fun applyWindowBrightness(value: Float) {
        val window = activity?.window ?: return
        val attributes = window.attributes
        attributes.screenBrightness = value.coerceIn(0.01f, 1f)
        window.attributes = attributes
    }

    val previousOrientation = remember(activity) { activity?.requestedOrientation }
    DisposableEffect(activity, view) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousKeepScreenOn = view.keepScreenOn
        val previousBehavior = insetsController?.systemBarsBehavior
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = previousKeepScreenOn
            insetsController?.systemBarsBehavior = previousBehavior ?: WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            window?.let { playerWindow ->
                val attributes = playerWindow.attributes
                attributes.screenBrightness = initialBrightness
                playerWindow.attributes = attributes
            }
            if (previousOrientation != null && activity != null) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }

    DisposableEffect(fullscreen, activity, view) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen) {
            insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }

    LaunchedEffect(configuration.orientation) {
        fullscreen = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    LaunchedEffect(request.mediaProvider, request.mediaId, request.title) {
        onLoadRecommendations(request.title, request.mediaProvider, request.mediaId)
    }

    LaunchedEffect(playbackKey, preferredSpeed) {
        val clamped = preferredSpeed.coerceIn(MIN_CUSTOM_SPEED, MAX_PLAYBACK_SPEED)
        playbackSpeed = clamped
        playback.setSpeed(clamped)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                syncTracks(tracks)
            }
        }
        player.addListener(listener)
        syncTracks(player.currentTracks)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(playbackEnded, request.hasNext, autoplayNext, playbackKey, countdownCancelled) {
        if (!playbackEnded || !request.hasNext || !autoplayNext || countdownCancelled) {
            return@LaunchedEffect
        }
        countdownSeconds = 5
        while (countdownSeconds > 0) {
            delay(1_000L)
            countdownSeconds -= 1
        }
        onNext()
    }

    LaunchedEffect(player, scrubbing, playbackKey) {
        while (true) {
            if (!scrubbing) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            val reportedDuration = player.duration
            if (reportedDuration != C.TIME_UNSET && reportedDuration > 0) {
                durationMs = reportedDuration
            }
            delay(400)
        }
    }

    LaunchedEffect(playbackKey, controlsVisible, interactionTick, playing, scrubbing, locked) {
        if (controlsVisible && playing && !scrubbing && !locked) {
            delay(4000)
            controlsVisible = false
        }
    }

    LaunchedEffect(configuration.orientation, configuration.screenWidthDp) {
        zoom = 1f
        pan = Offset.Zero
    }

    LaunchedEffect(hudToken) {
        if (hudToken > 0) {
            delay(1100)
            hudVisible = false
        }
    }

    LaunchedEffect(playbackKey, navigation.switching) {
        if (navigation.switching) {
            player.pause()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (fullscreen) Modifier else Modifier.statusBarsPadding()),
    ) {
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (fullscreen) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
            .background(Color.Black)
            .graphicsLayer { translationY = dragOffsetY },
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                },
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setKeepContentOnPlayerReset(true)
                }
            },
            update = { playerView ->
                playerView.player = player
                val sizeSp = when (subtitleSize) {
                    "small" -> 14f
                    "large" -> 24f
                    else -> 18f
                }
                val background = when (subtitleBackground) {
                    "none" -> 0
                    "light" -> 0xE6FAFAFA.toInt()
                    else -> 0xB8000000.toInt()
                }
                val foreground = if (subtitleBackground == "light") 0xFF101010.toInt() else 0xFFFFFFFF.toInt()
                playerView.subtitleView?.let { captionView ->
                    captionView.setStyle(
                        CaptionStyleCompat(
                            foreground,
                            background,
                            Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            foreground,
                        ),
                    )
                    captionView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
                    captionView.setBottomPaddingFraction(
                        when (subtitlePosition) {
                            "lower" -> 0.035f
                            "middle" -> 0.24f
                            else -> 0.09f
                        },
                    )
                }
            },
        )

        val gestureModifier = when {
            locked -> Modifier
            fullscreen && gesturesEnabled && !navigation.switching -> Modifier.pointerInput("player-gestures", player) {
                var lastTapTime = 0L
                var lastTapPosition = Offset.Zero
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPosition = down.position
                        val startWallTime = System.currentTimeMillis()
                        val startPlaybackPosition = player.currentPosition.coerceAtLeast(0L)
                        val startBrightness = brightness
                        val startVolume = volumeFraction
                        val startZoom = zoom
                        val doubleTapSlop = viewConfiguration.touchSlop * 4f
                        var mode = GestureMode.Undecided
                        var total = Offset.Zero
                        var lastMovePosition = startPosition
                        var scrubTarget = startPlaybackPosition
                        var upPosition = startPosition
                        var upWallTime = startWallTime
                        var longPressActive = false
                        var longPressEnded = false

                        val longPressJob = launch {
                            delay(viewConfiguration.longPressTimeoutMillis.toLong())
                            if (mode == GestureMode.Undecided) {
                                mode = GestureMode.LongPress
                                longPressActive = true
                                player.setPlaybackSpeed(2f)
                                showHud(Icons.Rounded.Speed, "2× speed", null)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    val upChange = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (upChange != null) upPosition = upChange.position
                                    upWallTime = System.currentTimeMillis()
                                    break
                                }
                                if (pressed.size >= 2) {
                                    mode = GestureMode.Pinch
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val nextZoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
                                    if (nextZoom <= 1.001f) {
                                        zoom = 1f
                                        pan = Offset.Zero
                                    } else {
                                        zoom = nextZoom
                                        pan = clampPan(pan + panChange, zoom, size.width, size.height)
                                    }
                                    event.changes.forEach { it.consume() }
                                    lastMovePosition = pressed.first().position
                                    showHud(Icons.Rounded.ZoomIn, "Zoom ${(zoom * 100).roundToInt()}%", null)
                                    continue
                                }
                                val change = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                                val currentPosition = change.position
                                total = currentPosition - startPosition
                                if (mode == GestureMode.Pinch) {
                                    mode = GestureMode.Pan
                                    lastMovePosition = currentPosition
                                }
                                if (mode == GestureMode.Undecided && total.getDistance() > viewConfiguration.touchSlop) {
                                    mode = when {
                                        startZoom > 1.01f -> GestureMode.Pan
                                        abs(total.x) >= abs(total.y) -> GestureMode.Scrub
                                        startPosition.x < size.width / 2f -> GestureMode.Brightness
                                        else -> GestureMode.Volume
                                    }
                                }
                                when (mode) {
                                    GestureMode.Scrub -> {
                                        val dur = durationMs
                                        val width = size.width.coerceAtLeast(1).toFloat()
                                        if (dur > 0L) {
                                            val deltaMs = (total.x / width * dur.toFloat()).toLong()
                                            val target = (startPlaybackPosition + deltaMs).coerceIn(0L, dur)
                                            scrubTarget = target
                                            val deltaSeconds = (target - startPlaybackPosition) / 1000L
                                            scrubbing = true
                                            scrubFraction = target.toFloat() / dur.toFloat()
                                            val sign = if (deltaSeconds >= 0) "+" else "-"
                                            showHud(
                                                Icons.Rounded.FastForward,
                                                "${formatTime(target)} ($sign${abs(deltaSeconds)}s)",
                                                null,
                                            )
                                        }
                                        change.consume()
                                    }
                                    GestureMode.Brightness -> {
                                        val height = size.height.coerceAtLeast(1).toFloat()
                                        val next = (startBrightness - total.y / (height * 0.72f)).coerceIn(0.01f, 1f)
                                        brightness = next
                                        applyWindowBrightness(next)
                                        showHud(Icons.Rounded.BrightnessMedium, "${(next * 100).roundToInt()}%", next)
                                        change.consume()
                                    }
                                    GestureMode.Volume -> {
                                        val height = size.height.coerceAtLeast(1).toFloat()
                                        val next = (startVolume - total.y / (height * 0.72f)).coerceIn(0f, 1f)
                                        volumeFraction = next
                                        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                        val target = (next * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                        showHud(
                                            if (next <= 0.001f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                            "${(next * 100).roundToInt()}%",
                                            next,
                                        )
                                        change.consume()
                                    }
                                    GestureMode.Pan -> {
                                        pan = clampPan(pan + (currentPosition - lastMovePosition), zoom, size.width, size.height)
                                        change.consume()
                                    }
                                    else -> Unit
                                }
                                lastMovePosition = currentPosition
                            }
                        } finally {
                            longPressJob.cancel()
                            if (longPressActive) {
                                playback.setSpeed(playbackSpeed)
                                longPressActive = false
                                longPressEnded = true
                            }
                            if (scrubbing) scrubbing = false
                        }

                        when {
                            longPressEnded || mode == GestureMode.LongPress -> {
                                showHud(Icons.Rounded.Speed, "Speed ${formatSpeed(playbackSpeed)}", null)
                            }
                            mode == GestureMode.Scrub -> {
                                if (durationMs > 0L) {
                                    player.seekTo(scrubTarget)
                                    positionMs = scrubTarget
                                    interactionTick++
                                }
                                scrubbing = false
                            }
                            mode == GestureMode.Brightness || mode == GestureMode.Volume -> {
                                interactionTick++
                            }
                            mode == GestureMode.Pinch || mode == GestureMode.Pan -> {
                                interactionTick++
                                if (zoom > 1.01f) {
                                    showHud(Icons.Rounded.ZoomIn, "Zoom ${(zoom * 100).roundToInt()}%", null)
                                } else {
                                    zoom = 1f
                                    pan = Offset.Zero
                                }
                            }
                            mode == GestureMode.Undecided -> {
                                val now = System.currentTimeMillis()
                                val tapDistance = (upPosition - startPosition).getDistance()
                                val isTap = tapDistance <= doubleTapSlop && upWallTime - startWallTime <= 450L
                                if (isTap) {
                                    val isDoubleTap = lastTapTime != 0L &&
                                        now - lastTapTime <= 320L &&
                                        (upPosition - lastTapPosition).getDistance() <= doubleTapSlop
                                    if (isDoubleTap) {
                                        lastTapTime = 0L
                                        val width = size.width.coerceAtLeast(1).toFloat()
                                        when {
                                            upPosition.x < width / 3f -> {
                                                val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                                                player.seekTo(target)
                                                positionMs = target
                                                interactionTick++
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showHud(Icons.Rounded.Replay10, "10 seconds back", null)
                                            }
                                            upPosition.x > width * 2f / 3f -> {
                                                val current = player.currentPosition.coerceAtLeast(0L)
                                                val target = if (durationMs > 0L) {
                                                    (current + 10_000L).coerceAtMost(durationMs)
                                                } else {
                                                    current + 10_000L
                                                }
                                                player.seekTo(target)
                                                positionMs = target
                                                interactionTick++
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showHud(Icons.Rounded.Forward10, "10 seconds forward", null)
                                            }
                                            else -> {
                                                val wasPlaying = player.isPlaying
                                                if (wasPlaying) player.pause() else player.play()
                                                interactionTick++
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showHud(
                                                    if (wasPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    if (wasPlaying) "Paused" else "Playing",
                                                    null,
                                                )
                                            }
                                        }
                                    } else {
                                        lastTapTime = now
                                        lastTapPosition = upPosition
                                        controlsVisible = !controlsVisible
                                        if (controlsVisible) interactionTick++
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
            !fullscreen -> Modifier.pointerInput(playbackKey) {
                var lastTapTime = 0L
                var lastTapPosition = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()
                    val threshold = maxOf(72.dp.toPx(), size.height * 0.18f)
                    val doubleTapSlop = viewConfiguration.touchSlop * 4f
                    var moved = false
                    var draggingDown = false
                    var draggingUp = false
                    var upPosition = down.position
                    var upTime = downTime
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val dy = change.position.y - down.position.y
                        val dx = change.position.x - down.position.x
                        if (!moved && (abs(dy) > viewConfiguration.touchSlop || abs(dx) > viewConfiguration.touchSlop)) {
                            moved = true
                            val vertical = abs(dy) >= abs(dx)
                            draggingDown = vertical && dy > 0f
                            draggingUp = vertical && dy < 0f
                        }
                        if (draggingDown) {
                            dragOffsetY = dy.coerceAtLeast(0f)
                            change.consume()
                        } else if (draggingUp) {
                            change.consume()
                        }
                        if (!change.pressed) {
                            upPosition = change.position
                            upTime = System.currentTimeMillis()
                            break
                        }
                    }
                    val dy = upPosition.y - down.position.y
                    when {
                        draggingDown && dy > threshold -> {
                            dragOffsetY = 0f
                            onBack()
                        }
                        draggingUp && -dy > threshold -> {
                            dragOffsetY = 0f
                            setFullscreen(true)
                        }
                        !moved -> {
                            val now = System.currentTimeMillis()
                            val isTap = upTime - downTime <= 450L
                            val isDoubleTap = isTap && gesturesEnabled &&
                                lastTapTime != 0L &&
                                now - lastTapTime <= 320L &&
                                (upPosition - lastTapPosition).getDistance() <= doubleTapSlop
                            if (isDoubleTap) {
                                lastTapTime = 0L
                                val width = size.width.coerceAtLeast(1).toFloat()
                                when {
                                    upPosition.x < width / 3f -> {
                                        val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                                        player.seekTo(target)
                                        positionMs = target
                                        interactionTick++
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showHud(Icons.Rounded.Replay10, "10 seconds back", null)
                                    }
                                    upPosition.x > width * 2f / 3f -> {
                                        val current = player.currentPosition.coerceAtLeast(0L)
                                        val target = if (durationMs > 0L) {
                                            (current + 10_000L).coerceAtMost(durationMs)
                                        } else {
                                            current + 10_000L
                                        }
                                        player.seekTo(target)
                                        positionMs = target
                                        interactionTick++
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showHud(Icons.Rounded.Forward10, "10 seconds forward", null)
                                    }
                                    else -> {
                                        val wasPlaying = player.isPlaying
                                        if (wasPlaying) player.pause() else player.play()
                                        interactionTick++
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showHud(
                                            if (wasPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            if (wasPlaying) "Paused" else "Playing",
                                            null,
                                        )
                                    }
                                }
                            } else {
                                if (isTap) {
                                    lastTapTime = now
                                    lastTapPosition = upPosition
                                }
                                controlsVisible = !controlsVisible
                                if (controlsVisible) interactionTick++
                            }
                        }
                    }
                    dragOffsetY = 0f
                }
            }
            else -> Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                controlsVisible = !controlsVisible
                if (controlsVisible) interactionTick++
            }
        }
        Box(Modifier.fillMaxSize().then(gestureModifier))

        androidx.compose.animation.AnimatedVisibility(
            visible = buffering && errorMessage == null && !navigation.switching,
            enter = fadeIn(tween(Motion.Fast)),
            exit = fadeOut(tween(Motion.Fast)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp,
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                ) {
                    Text(
                        "Buffering…",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = navigation.switching,
            enter = fadeIn(tween(Motion.Fast)),
            exit = fadeOut(tween(Motion.Fast)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (navigation.direction < 0) "Loading previous episode…" else "Loading next episode…",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = playbackEnded && request.hasNext && !locked,
            enter = fadeIn(tween(Motion.Fast)),
            exit = fadeOut(tween(Motion.Fast)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 20.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 340.dp).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Episode finished",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            !autoplayNext -> "Autoplay is off"
                            countdownCancelled -> "Autoplay cancelled"
                            else -> "Next episode in ${countdownSeconds}s"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FocusButton(
                            onClick = {
                                countdownCancelled = true
                                onNext()
                            },
                            enabled = !navigation.switching,
                            shape = CircleShape,
                        ) {
                            Text("Play now", fontWeight = FontWeight.Bold)
                        }
                        FocusTextButton(
                            onClick = { countdownCancelled = true },
                        ) {
                            Text("Cancel")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    FocusTextButton(
                        onClick = {
                            val next = !autoplayNext
                            countdownCancelled = !next
                            onAutoplayNextChange(next)
                        },
                    ) {
                        Text(
                            if (autoplayNext) "Turn autoplay off" else "Turn autoplay on",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(tween(Motion.Fast)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            hud?.let { PlayerHudPill(it) }
        }

        navigation.error?.let { message ->
            Surface(
                onClick = onDismissNavigationError,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .then(overlayInsets)
                    .padding(top = if (fullscreen) 68.dp else 12.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = 520.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                tonalElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (locked) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(overlayInsets)
                    .padding(16.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                FocusIconButton(
                    onClick = {
                        locked = false
                        controlsVisible = true
                        interactionTick++
                    },
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock controls")
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible && !locked && !inPictureInPicture,
            enter = fadeIn(tween(Motion.Medium)),
            exit = fadeOut(tween(Motion.Medium)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(overlayInsets),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.72f),
                                1f to Color.Transparent,
                            ),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                    )
                    if (fullscreen) {
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                request.title,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.large)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f))
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                listOfNotNull(request.episodeLabel, request.sourceLabel).joinToString(" · "),
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PlayerStatusPill(
                            quality = videoQualityLabel ?: "Auto",
                            buffering = buffering,
                        )
                        if (zoom > 1.01f) {
                            Spacer(Modifier.width(4.dp))
                            PlayerIconButton(
                                icon = Icons.Rounded.ZoomOutMap,
                                contentDescription = "Reset zoom",
                                onClick = {
                                    zoom = 1f
                                    pan = Offset.Zero
                                    interactionTick++
                                },
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Spacer(Modifier.width(4.dp))
                            PlayerIconButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Play in picture-in-picture",
                                onClick = {
                                    interactionTick++
                                    onEnterPip()
                                },
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        PlayerIconButton(
                            icon = Icons.Rounded.Lock,
                            contentDescription = "Lock controls",
                            onClick = {
                                locked = true
                                controlsVisible = false
                            },
                        )
                    } else {
                        Spacer(Modifier.width(8.dp))
                        PlayerStatusPill(
                            quality = videoQualityLabel ?: "Auto",
                            buffering = buffering,
                        )
                        Spacer(Modifier.weight(1f))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            PlayerIconButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Play in picture-in-picture",
                                onClick = {
                                    interactionTick++
                                    onEnterPip()
                                },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.84f),
                            ),
                        )
                        .padding(
                            start = if (fullscreen) 16.dp else 8.dp,
                            end = if (fullscreen) 16.dp else 8.dp,
                            top = if (fullscreen) 42.dp else 14.dp,
                            bottom = if (fullscreen) 14.dp else 0.dp,
                        ),
                ) {
                    val fraction = if (durationMs > 0) {
                        if (scrubbing) scrubFraction else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    if (fullscreen) {
                    Slider(
                        value = fraction,
                        onValueChange = { value ->
                            if (durationMs > 0) {
                                scrubbing = true
                                scrubFraction = value
                            }
                        },
                        onValueChangeFinished = {
                            if (durationMs > 0) {
                                player.seekTo((scrubFraction * durationMs).toLong())
                                positionMs = (scrubFraction * durationMs).toLong()
                                scrubbing = false
                                interactionTick++
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) {
                            Text(
                                "${formatTime(if (scrubbing) (scrubFraction * durationMs).toLong() else positionMs)} / ${formatTime(durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlayerTrackPickers(
                                audioTracks = audioTracks,
                                textTracks = textTracks,
                                selectedAudioKey = selectedAudioKey,
                                subtitlesEnabled = subtitlesEnabled,
                                onSelectAudio = { applyAudioTrack(it) },
                                onSelectSubtitle = { applySubtitleTrack(it) },
                            )
                            SpeedPicker(
                                speed = playbackSpeed,
                                onSpeedSelected = { selectSpeed(it) },
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            PlayerOverlayIconButton(
                                onClick = onPrevious,
                                enabled = request.hasPrevious && !navigation.switching,
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = Color.White,
                                    disabledContentColor = Color.White.copy(alpha = 0.28f),
                                ),
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous episode")
                            }
                            PlayerOverlayIconButton(
                                onClick = {
                                    val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                                    player.seekTo(target)
                                    positionMs = target
                                    interactionTick++
                                },
                                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                            ) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds")
                            }
                            PlayerOverlayFilledIconButton(
                                onClick = {
                                    if (playbackEnded) {
                                        playback.replay()
                                    } else {
                                        playback.togglePlayPause()
                                    }
                                    interactionTick++
                                },
                                modifier = Modifier.size(56.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            PlayerOverlayIconButton(
                                onClick = {
                                    val current = player.currentPosition.coerceAtLeast(0L)
                                    val target = if (durationMs > 0) {
                                        (current + 10_000L).coerceAtMost(durationMs)
                                    } else {
                                        current + 10_000L
                                    }
                                    player.seekTo(target)
                                    positionMs = target
                                    interactionTick++
                                },
                                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                            ) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds")
                            }
                            PlayerOverlayIconButton(
                                onClick = onNext,
                                enabled = request.hasNext && !navigation.switching,
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = Color.White,
                                    disabledContentColor = Color.White.copy(alpha = 0.28f),
                                ),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next episode")
                            }
                        }
                        PlayerOverlayIconButton(
                            onClick = { setFullscreen(false) },
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                        ) {
                            Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen")
                        }
                    }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${formatTime(if (scrubbing) (scrubFraction * durationMs).toLong() else positionMs)} / ${formatTime(durationMs)}",
                                color = Color.White.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                            Spacer(Modifier.weight(1f))
                            PlayerTrackPickers(
                                audioTracks = audioTracks,
                                textTracks = textTracks,
                                selectedAudioKey = selectedAudioKey,
                                subtitlesEnabled = subtitlesEnabled,
                                onSelectAudio = { applyAudioTrack(it) },
                                onSelectSubtitle = { applySubtitleTrack(it) },
                                compact = true,
                            )
                            SpeedPicker(
                                speed = playbackSpeed,
                                onSpeedSelected = { selectSpeed(it) },
                                compact = true,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerOverlayIconButton(
                                onClick = {
                                    if (playbackEnded) {
                                        playback.replay()
                                    } else {
                                        playback.togglePlayPause()
                                    }
                                    interactionTick++
                                },
                            ) {
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            if (request.hasPrevious) {
                                PlayerOverlayIconButton(
                                    onClick = onPrevious,
                                    enabled = !navigation.switching,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        contentColor = Color.White,
                                        disabledContentColor = Color.White.copy(alpha = 0.28f),
                                    ),
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous episode")
                                }
                            }
                            if (request.hasNext) {
                                PlayerOverlayIconButton(
                                    onClick = onNext,
                                    enabled = !navigation.switching,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        contentColor = Color.White,
                                        disabledContentColor = Color.White.copy(alpha = 0.28f),
                                    ),
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next episode")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            PlayerOverlayIconButton(onClick = { setFullscreen(true) }) {
                                Icon(
                                    Icons.Rounded.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                )
                            }
                        }
                        SlimTimelineScrubber(
                            value = fraction,
                            activeColor = MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.28f),
                            onScrubStart = {
                                if (durationMs > 0) scrubbing = true
                            },
                            onScrub = { value ->
                                if (durationMs > 0) scrubFraction = value
                            },
                            onScrubEnd = {
                                if (durationMs > 0) {
                                    player.seekTo((scrubFraction * durationMs).toLong())
                                    positionMs = (scrubFraction * durationMs).toLong()
                                    scrubbing = false
                                    interactionTick++
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        )
                    }
                }
            }
        }

        if (!fullscreen && !inPictureInPicture && !controlsVisible && durationMs > 0L) {
            LinearProgressIndicator(
                progress = { (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.22f),
            )
        }

        errorMessage?.let { message ->
            Dialog(
                onDismissRequest = onClose,
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 6.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Could not start playback",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        FocusButton(
                            onClick = onClose,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Text("Close player", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
        if (!fullscreen && !inPictureInPicture) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.widthIn(max = 1120.dp).fillMaxSize()) {
                    PlayerTitleBlock(request = request, onTitleActions = onTitleActions)
                    PlayerRecommendationsSection(
                        modifier = Modifier.fillMaxWidth().weight(1f).navigationBarsPadding(),
                        seasons = request.seasons,
                        currentSeason = request.seasonNumber,
                        currentEpisode = request.episodeNumber,
                        onSelectEpisode = onSelectEpisode,
                        recommendations = recommendations,
                        loading = recommendationsLoading,
                        error = recommendationsError,
                        onOpen = onOpenRecommendation,
                        onActions = onTitleActions,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlimTimelineScrubber(
    value: Float,
    activeColor: Color,
    trackColor: Color,
    onScrubStart: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var localValue by remember { mutableStateOf<Float?>(null) }
    val shown = (localValue ?: value).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(30.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val horizontalPad = 5.dp.toPx()
                    val usableWidth = (size.width.toFloat() - horizontalPad * 2f).coerceAtLeast(1f)
                    fun fractionAt(x: Float): Float =
                        ((x - horizontalPad) / usableWidth).coerceIn(0f, 1f)

                    val initial = fractionAt(down.position.x)
                    dragging = true
                    localValue = initial
                    onScrubStart()
                    onScrub(initial)
                    down.consume()

                    var upPosition = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            upPosition = change.position
                            break
                        }
                        val next = fractionAt(change.position.x)
                        localValue = next
                        onScrub(next)
                        change.consume()
                    }
                    val finalValue = fractionAt(upPosition.x)
                    localValue = finalValue
                    onScrub(finalValue)
                    onScrubEnd()
                    dragging = false
                    localValue = null
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val horizontalPad = 5.dp.toPx()
            val startX = horizontalPad
            val endX = size.width - horizontalPad
            val trackHeight = 4.dp.toPx()
            val trackY = size.height - 7.dp.toPx()
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(startX, trackY - trackHeight / 2f),
                size = Size((endX - startX).coerceAtLeast(0f), trackHeight),
                cornerRadius = radius,
            )
            val progressWidth = ((endX - startX) * shown).coerceAtLeast(0f)
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(startX, trackY - trackHeight / 2f),
                size = Size(progressWidth, trackHeight),
                cornerRadius = radius,
            )
            val thumbRadius = if (dragging) 6.5.dp.toPx() else 4.5.dp.toPx()
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(startX + (endX - startX) * shown, trackY),
            )
        }
    }
}

@Composable
private fun SpeedPicker(
    speed: Float,
    onSpeedSelected: (Float) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    Box(modifier) {
        FocusSurface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = if (compact) Color.White.copy(alpha = 0.16f) else colors.secondaryContainer.copy(alpha = 0.92f),
            contentColor = if (compact) Color.White else colors.onSecondaryContainer,
            focusRingColor = Color.White,
            pressedScale = 0.93f,
            focusedScale = 1.07f,
        ) {
            Text(
                formatSpeed(speed),
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(
                    horizontal = if (compact) 8.dp else 12.dp,
                    vertical = if (compact) 3.dp else 8.dp,
                ),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            SPEED_PRESETS.forEach { option ->
                val selected = abs(option - speed) < 0.001f
                DropdownMenuItem(
                    text = {
                        Text(
                            formatSpeed(option),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) colors.primary else colors.onSurface,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSpeedSelected(option)
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        "Custom speed…",
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                onClick = {
                    expanded = false
                    showCustom = true
                },
            )
        }
    }
    if (showCustom) {
        CustomSpeedDialog(
            initialSpeed = speed,
            onDismiss = { showCustom = false },
            onConfirm = { value ->
                showCustom = false
                onSpeedSelected(value)
            },
        )
    }
}

@Composable
private fun CustomSpeedDialog(
    initialSpeed: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var text by remember { mutableStateOf(formatSpeedInput(initialSpeed)) }
    val parsed = text.trim().toFloatOrNull()
    val valid = parsed != null && parsed >= MIN_CUSTOM_SPEED && parsed <= MAX_PLAYBACK_SPEED
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom playback speed") },
        text = {
            Column {
                Text(
                    "Enter any speed from 0.05× to 32×.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it.isDigit() || it == '.' }.take(6)
                    },
                    label = { Text("Speed (×)") },
                    placeholder = { Text("1.5") },
                    singleLine = true,
                    isError = text.isNotBlank() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        Text(
                            if (text.isNotBlank() && !valid) {
                                "Use a number from 0.05 to 32."
                            } else {
                                "Examples: 0.25, 1.5, 18"
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            FocusTextButton(
                onClick = {
                    val value = parsed
                    if (value != null && valid) {
                        onConfirm((value * 100f).roundToInt() / 100f)
                    }
                },
                enabled = valid,
            ) { Text("Apply") }
        },
        dismissButton = {
            FocusTextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatSpeedInput(speed: Float): String =
    if (speed == speed.toInt().toFloat()) {
        speed.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    }

@Composable
private fun PlayerTitleBlock(
    request: PlayerRequest,
    onTitleActions: (CatalogItem) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val actionItem = remember(request.mediaProvider, request.mediaId, request.title, request.episodeLabel) {
        val provider = request.mediaProvider
        val mediaId = request.mediaId
        if (!provider.isNullOrBlank() && provider != "offline" && !mediaId.isNullOrBlank()) {
            CatalogItem(
                id = MediaId(provider, mediaId),
                title = request.title,
                mediaType = if (request.episodeLabel != null) "series" else "movie",
                year = null,
                posterUrl = null,
                seasonCount = null,
            )
        } else {
            null
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    request.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(request.episodeLabel, request.sourceLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        meta,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (actionItem != null) {
                FocusIconButton(onClick = { onTitleActions(actionItem) }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Title actions",
                        tint = colors.onSurfaceVariant,
                    )
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }
    }
}

@Composable
private fun PlayerRecommendationsSection(
    modifier: Modifier = Modifier,
    seasons: List<Season>,
    currentSeason: Int?,
    currentEpisode: Int?,
    onSelectEpisode: (Int, Int) -> Unit,
    recommendations: List<CatalogItem>,
    loading: Boolean,
    error: String?,
    onOpen: (CatalogItem) -> Unit,
    onActions: (CatalogItem) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val skeletonPhase = rememberSkeletonPhase()
    BoxWithConstraints(modifier) {
    val columnCount = adaptiveColumnCount(
        availableWidthDp = (maxWidth - 32.dp).value.toInt(),
        minItemWidthDp = if (maxWidth < 600.dp) 120 else 126,
        spacingDp = 12,
        maxColumns = 7,
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (seasons.isNotEmpty() && currentSeason != null && currentEpisode != null) {
            item(key = "episodes", span = { GridItemSpan(maxLineSpan) }, contentType = "episodes") {
                PlayerEpisodesSection(
                    seasons = seasons,
                    currentSeason = currentSeason,
                    currentEpisode = currentEpisode,
                    onSelectEpisode = onSelectEpisode,
                )
            }
        }
        item(key = "up-next", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Column {
                Text(
                    "Up next",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (recommendations.isEmpty() && !loading && error == null) {
                        "No similar titles found yet."
                    } else {
                        "More stories picked from your providers"
                    },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        when {
            loading -> {
                items(6) {
                    SkeletonPosterCard(
                        modifier = Modifier.fillMaxWidth(),
                        phase = skeletonPhase,
                    )
                }
            }
            error != null -> item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    error,
                    color = colors.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            else -> items(
                items = recommendations,
                key = { it.id.provider + ":" + it.id.value },
                contentType = { "recommendation" },
            ) { item ->
                PosterCard(
                    item = item,
                    onClick = { onOpen(item) },
                    onLongClick = { onActions(item) },
                    onMenuClick = { onActions(item) },
                    modifier = Modifier.fillMaxWidth(),
                    cardWidth = null,
                    sourceLabel = item.sourceLabel ?: providerLabel(item.id.provider),
                )
            }
        }
    }
    }
}

@Composable
private fun PlayerEpisodesSection(
    seasons: List<Season>,
    currentSeason: Int,
    currentEpisode: Int,
    onSelectEpisode: (Int, Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val orderedSeasons = remember(seasons) { seasons.sortedBy { it.number } }
    var browsedSeason by remember(orderedSeasons, currentSeason) { mutableStateOf(currentSeason) }
    LaunchedEffect(currentSeason) { browsedSeason = currentSeason }
    val season = orderedSeasons.firstOrNull { it.number == browsedSeason } ?: orderedSeasons.firstOrNull()
    val orderedEpisodes = remember(season) { season?.episodes.orEmpty().sortedBy { it.number } }
    Column {
        Text(
            "Episodes",
            color = colors.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(orderedSeasons, key = { _, item -> "season-${item.number}" }) { _, item ->
                EpisodeChoiceChip(
                    label = "Season ${item.number}",
                    selected = item.number == browsedSeason,
                    onClick = { browsedSeason = item.number },
                )
            }
        }
        if (season != null && orderedEpisodes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(orderedEpisodes, key = { _, item -> "episode-${item.number}" }) { _, item ->
                    val selected = season.number == currentSeason && item.number == currentEpisode
                    EpisodeChoiceChip(
                        label = "E${item.number}",
                        selected = selected,
                        onClick = {
                            if (!selected) onSelectEpisode(season.number, item.number)
                        },
                    )
                }
            }
            val playing = orderedEpisodes.firstOrNull {
                season.number == currentSeason && it.number == currentEpisode
            }
            if (playing != null && !playing.title.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    playing.title,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EpisodeChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FocusFilterChip(selected = selected, onClick = onClick, label = label)
}

@Composable
private fun PlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    FocusIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        focusRingColor = Color.White,
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}

@Composable
private fun PlayerOverlayIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
    content: @Composable () -> Unit,
) {
    FocusIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        focusRingColor = Color.White,
        content = content,
    )
}

@Composable
private fun PlayerOverlayFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(),
    content: @Composable () -> Unit,
) {
    FocusFilledIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        focusRingColor = Color.White,
        content = content,
    )
}

@Composable
private fun PlayerStatusPill(
    quality: String,
    buffering: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.55f),
        contentColor = Color.White,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (buffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    color = Color.White,
                    strokeWidth = 1.5.dp,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                if (buffering) "Buffering" else quality,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlayerTrackPickers(
    audioTracks: List<PlayerTrackOption>,
    textTracks: List<PlayerTrackOption>,
    selectedAudioKey: String?,
    subtitlesEnabled: Boolean,
    onSelectAudio: (PlayerTrackOption) -> Unit,
    onSelectSubtitle: (PlayerTrackOption?) -> Unit,
    compact: Boolean = false,
) {
    if (audioTracks.size <= 1 && textTracks.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (audioTracks.size > 1) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                PlayerOverlayIconButton(onClick = { expanded = true }) {
                    Icon(
                        Icons.Rounded.Audiotrack,
                        contentDescription = "Audio track",
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    audioTracks.forEach { option ->
                        val selected = option.key == selectedAudioKey
                        DropdownMenuItem(
                            text = {
                                Text(
                                    option.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) colors.primary else colors.onSurface,
                                )
                            },
                            onClick = {
                                expanded = false
                                onSelectAudio(option)
                            },
                        )
                    }
                }
            }
        }
        if (textTracks.isNotEmpty()) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                PlayerOverlayIconButton(onClick = { expanded = true }) {
                    Icon(
                        Icons.Rounded.Subtitles,
                        contentDescription = "Subtitles",
                        tint = if (subtitlesEnabled) Color.White else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (subtitlesEnabled) "Off" else "Off (current)",
                                color = if (!subtitlesEnabled) colors.primary else colors.onSurface,
                                fontWeight = if (!subtitlesEnabled) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectSubtitle(null)
                        },
                    )
                    textTracks.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                expanded = false
                                onSelectSubtitle(option)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerHudPill(hud: PlayerHud) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerHighest.copy(alpha = 0.94f),
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(hud.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(hud.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            hud.fraction?.let { value ->
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { value.coerceIn(0f, 1f) },
                    modifier = Modifier.width(150.dp).height(6.dp),
                    trackColor = colors.surfaceVariant,
                )
            }
        }
    }
}

private fun clampPan(pan: Offset, zoom: Float, width: Int, height: Int): Offset {
    if (zoom <= 1.01f) return Offset.Zero
    val maxX = (width * (zoom - 1f)) / 2f
    val maxY = (height * (zoom - 1f)) / 2f
    return Offset(
        pan.x.coerceIn(-maxX, maxX),
        pan.y.coerceIn(-maxY, maxY),
    )
}

private fun formatSpeed(speed: Float): String {
    val rounded = (speed * 100f).roundToInt() / 100f
    val text = if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
    return "${text}×"
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun friendlyPlaybackError(error: PlaybackException): String {
    val raw = error.cause?.message ?: error.message ?: "Unknown error"
    return when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Could not reach the stream server. Check your connection or pick another source."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "The source refused the stream. Try another source or quality."
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FAILED -> "This device cannot play this stream. Try another quality or source."
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "Could not read the stream. Try another source."
        else -> raw.take(240)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
