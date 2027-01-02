package com.reelweft.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.reelweft.BuildConfig
import com.reelweft.ui.screens.DetailsScreen
import com.reelweft.ui.screens.DownloadsScreen
import com.reelweft.ui.screens.HomeScreen
import com.reelweft.ui.screens.PlayerScreen
import com.reelweft.ui.screens.PlaylistDetailScreen
import com.reelweft.ui.screens.PlaylistsScreen
import com.reelweft.ui.screens.SearchScreen
import com.reelweft.ui.screens.SettingsScreen
import com.reelweft.ui.screens.StorageScreen
import com.reelweft.ui.screens.TitleActionsHost
import com.reelweft.ui.screens.TutorialOverlay
import com.reelweft.ui.screens.WatchHistoryScreen
import com.reelweft.ui.screens.WatchlistScreen
import com.reelweft.ui.screens.YouScreen
import com.reelweft.ui.components.FocusIconButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.theme.MiniPlayerStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

private val destinations = listOf(
    NavDestination(HomeTab.HOME, "Home", Icons.Rounded.Home),
    NavDestination(HomeTab.SEARCH, "Search", Icons.Rounded.Search),
    NavDestination(HomeTab.DOWNLOADS, "Downloads", Icons.Rounded.Download),
    NavDestination(HomeTab.YOU, "You", Icons.Rounded.Person),
)

@Composable
fun ReelweftApp(
    viewModel: AppViewModel,
    onEnterPip: () -> Boolean = { false },
) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val playerNavigation by viewModel.playerNavigation.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val playerPreferences by viewModel.playerPreferences.collectAsStateWithLifecycle()
    val activeRequest by viewModel.activePlayerRequest.collectAsStateWithLifecycle()
    val recommendations by viewModel.playerRecommendations.collectAsStateWithLifecycle()
    val inPip by viewModel.inPip.collectAsStateWithLifecycle()
    val playing by viewModel.playback.playing.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val snackbar by viewModel.snackbar.collectAsStateWithLifecycle()
    val tutorialVisible by viewModel.tutorialVisible.collectAsStateWithLifecycle()
    val whatsNewVisible by viewModel.whatsNewVisible.collectAsStateWithLifecycle()
    val updateUi by viewModel.updateUi.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    val windowLayout = rememberWindowLayout()
    val widthSize = windowLayout.widthSize
    val isTv = windowLayout.isTelevision
    val useRail = isTv || widthSize != WidthSize.Compact
    val tabScreen = screen is Screen.Home || screen is Screen.Search ||
        screen is Screen.Downloads || screen is Screen.You
    val showFloatingDock = !useRail && tabScreen
    val miniPlayerVisible = activeRequest != null && screen !is Screen.Player
    val miniPlayerVideoOnly = appearance.miniPlayerStyle == MiniPlayerStyle.VIDEO_ONLY
    val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activeDownloadCount = downloads.count {
        it.state == com.reelweft.download.DownloadState.QUEUED ||
            it.state == com.reelweft.download.DownloadState.DOWNLOADING ||
            it.state == com.reelweft.download.DownloadState.PAUSING ||
            it.state == com.reelweft.download.DownloadState.PAUSED
    }
    val navBadges = remember(activeDownloadCount, updateUi.info) {
        buildMap {
            if (activeDownloadCount > 0) put(HomeTab.DOWNLOADS, activeDownloadCount)
            if (updateUi.info != null) put(HomeTab.YOU, 1)
        }
    }
    val dockClearance = if (showFloatingDock) {
        DockTotalHeight + DockBottomMargin + navigationBarInset + 20.dp +
            if (miniPlayerVisible) {
                if (miniPlayerVideoOnly) 136.dp else 92.dp
            } else {
                0.dp
            }
    } else {
        0.dp
    }
    val contentWindowInsets = if (showFloatingDock) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    } else {
        WindowInsets.safeDrawing
    }
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var isOnline by remember { mutableStateOf(true) }
    DisposableEffect(context) {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        fun refresh() {
            val caps = connectivity?.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
            isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
        refresh()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }
            override fun onLost(network: Network) {
                refresh()
            }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                refresh()
            }
        }
        runCatching { connectivity?.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { connectivity?.unregisterNetworkCallback(callback) }
        }
    }

    LaunchedEffect(snackbar?.id) {
        val current = snackbar ?: return@LaunchedEffect
        val result = snackbarHost.showSnackbar(
            message = current.message,
            actionLabel = current.actionLabel,
            withDismissAction = false,
            duration = SnackbarDuration.Indefinite,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.performSnackbarAction(current.id)
        }
    }

    LaunchedEffect(downloads.isNotEmpty(), activeRequest != null) {
        if ((downloads.isNotEmpty() || activeRequest != null) && !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.externalPlayback.collect { request ->
            val playIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(request.url), "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra("title", request.title)
                putExtra("source_label", request.sourceLabel)
            }
            try {
                context.startActivity(Intent.createChooser(playIntent, "Play with"))
            } catch (_: ActivityNotFoundException) {
                viewModel.emit("No app can open this stream. Install VLC or another player.")
            }
        }
    }

    BackHandler(
        enabled = screen is Screen.Details || screen is Screen.Player ||
            screen is Screen.Settings || screen is Screen.WatchHistory ||
            screen is Screen.Watchlist || screen is Screen.Playlists ||
            screen is Screen.PlaylistDetail || screen is Screen.Storage || (tabScreen && activeTab != HomeTab.HOME),
    ) {
        when (screen) {
            is Screen.Player -> if (activeRequest != null) viewModel.minimizePlayer() else viewModel.closePlayer()
            is Screen.Details -> viewModel.selectTab(activeTab)
            is Screen.Settings, is Screen.WatchHistory, is Screen.Watchlist, is Screen.Playlists, is Screen.Storage ->
                viewModel.selectTab(HomeTab.YOU)
            is Screen.PlaylistDetail -> viewModel.backToPlaylists()
            else -> viewModel.selectTab(HomeTab.HOME)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (screen is Screen.Player) {
            val request = (screen as Screen.Player).request
            Box(Modifier.fillMaxSize()) {
                PlayerScreen(
                    request = request,
                    playback = viewModel.playback,
                    navigation = playerNavigation,
                    onBack = viewModel::minimizePlayer,
                    onClose = viewModel::closePlayer,
                    onPrevious = viewModel::playPreviousEpisode,
                    onNext = viewModel::playNextEpisode,
                    onSelectEpisode = viewModel::playEpisode,
                    onDismissNavigationError = viewModel::dismissPlayerNavigationError,
                    gesturesEnabled = appearance.playerGestures,
                    recommendations = recommendations.data,
                    recommendationsLoading = recommendations.loading,
                    recommendationsError = recommendations.error,
                    onLoadRecommendations = viewModel::loadPlayerRecommendations,
                    onOpenRecommendation = viewModel::openPlayerRecommendation,
                    onTitleActions = viewModel::openTitleActions,
                    onEnterPip = { onEnterPip() },
                    inPictureInPicture = inPip,
                    autoplayNext = playerPreferences.autoplayNext,
                    onAutoplayNextChange = viewModel::setAutoplayNext,
                    preferredSpeed = playerPreferences.speed,
                    onSpeedChanged = viewModel::setPlayerSpeed,
                    subtitleSize = playerPreferences.subtitleSize,
                    subtitleBackground = playerPreferences.subtitleBackground,
                    subtitlePosition = playerPreferences.subtitlePosition,
                )
                SnackbarHost(
                    hostState = snackbarHost,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalNavDockClearance provides dockClearance) {
                    Scaffold(
                        containerColor = colors.background,
                        contentWindowInsets = contentWindowInsets,
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHost,
                                modifier = Modifier.padding(
                                    bottom = when {
                                        showFloatingDock -> dockClearance
                                        miniPlayerVisible && miniPlayerVideoOnly -> 148.dp
                                        miniPlayerVisible -> 106.dp
                                        else -> 0.dp
                                    },
                                ),
                            )
                        },
                    ) { innerPadding ->
                        Row(Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail && tabScreen) {
                                TvNavigationRail(
                                    destinations = destinations,
                                    selectedTab = activeTab,
                                    onSelect = viewModel::selectTab,
                                    requestInitialFocus = isTv,
                                    windowLayout = windowLayout,
                                    badges = navBadges,
                                )
                            }
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                if (tabScreen) {
                                    if (isTv) {
                                        TvTabHost(
                                            activeTab = activeTab,
                                            viewModel = viewModel,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        TabPager(
                                            activeTab = activeTab,
                                            onSelectTab = viewModel::selectTab,
                                            viewModel = viewModel,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                } else {
                                    AnimatedContent(
                                        targetState = screen,
                                        transitionSpec = {
                                            when {
                                                targetState is Screen.Settings -> {
                                                    (fadeIn(tween(Motion.Medium)) +
                                                        slideInHorizontally(tween(Motion.Medium)) { it / 5 } +
                                                        scaleIn(
                                                            initialScale = 0.96f,
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                stiffness = Spring.StiffnessMediumLow,
                                                            ),
                                                        ))
                                                        .togetherWith(
                                                            fadeOut(tween(Motion.Fast)) +
                                                                slideOutHorizontally(tween(Motion.Medium)) { -it / 10 } +
                                                                scaleOut(targetScale = 0.98f, animationSpec = tween(Motion.Fast)),
                                                        )
                                                }
                                                initialState is Screen.Settings -> {
                                                    (fadeIn(tween(Motion.Medium)) +
                                                        slideInHorizontally(tween(Motion.Medium)) { -it / 8 })
                                                        .togetherWith(
                                                            fadeOut(tween(Motion.Fast)) +
                                                                slideOutHorizontally(tween(Motion.Medium)) { it / 5 } +
                                                                scaleOut(targetScale = 0.97f, animationSpec = tween(Motion.Fast)),
                                                        )
                                                }
                                                else -> {
                                                    (fadeIn(tween(Motion.Medium)) +
                                                        slideInHorizontally(tween(Motion.Medium)) { it / 12 })
                                                        .togetherWith(fadeOut(tween(Motion.Fast)))
                                                }
                                            }
                                        },
                                        label = "app-screen",
                                        modifier = Modifier.fillMaxSize(),
                                    ) { current ->
                                        when (current) {
                                            is Screen.Details -> DetailsScreen(viewModel)
                                            is Screen.Settings -> SettingsScreen(viewModel)
                                            is Screen.WatchHistory -> WatchHistoryScreen(viewModel)
                                            is Screen.Watchlist -> WatchlistScreen(viewModel)
                                            is Screen.Playlists -> PlaylistsScreen(viewModel)
                                            is Screen.PlaylistDetail -> PlaylistDetailScreen(viewModel, current.playlistId)
                                            is Screen.Storage -> StorageScreen(viewModel)
                                            else -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = miniPlayerVisible && activeRequest != null,
                    enter = fadeIn(tween(Motion.Medium)) +
                        scaleIn(
                            initialScale = 0.9f,
                            transformOrigin = TransformOrigin(if (miniPlayerVideoOnly) 1f else 0.5f, 1f),
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ) +
                        slideInVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ) { it / 3 },
                    exit = fadeOut(tween(Motion.Fast)) +
                        scaleOut(
                            targetScale = 0.9f,
                            transformOrigin = TransformOrigin(if (miniPlayerVideoOnly) 1f else 0.5f, 1f),
                            animationSpec = tween(Motion.Fast),
                        ) +
                        slideOutVertically(tween(Motion.Fast)) { it / 3 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            bottom = when {
                                showFloatingDock ->
                                    DockTotalHeight + DockBottomMargin + navigationBarInset + 10.dp
                                screen is Screen.Details -> navigationBarInset + 96.dp
                                else -> navigationBarInset + 14.dp
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (miniPlayerVideoOnly) Alignment.BottomEnd else Alignment.BottomCenter,
                    ) {
                        activeRequest?.let { request ->
                            MiniPlayerBar(
                                title = request.title,
                                subtitle = listOfNotNull(request.episodeLabel, request.sourceLabel)
                                    .joinToString(" · ")
                                    .ifBlank { "Reelweft" },
                                playing = playing,
                                player = viewModel.playback.player,
                                style = appearance.miniPlayerStyle,
                                onTogglePlay = { viewModel.playback.togglePlayPause() },
                                onExpand = { viewModel.expandPlayer() },
                                onClose = { viewModel.closePlayer() },
                                modifier = (if (miniPlayerVideoOnly) {
                                    Modifier.width(
                                        when {
                                            windowLayout.widthDp < 360 -> 184.dp
                                            widthSize == WidthSize.Compact -> 208.dp
                                            else -> 280.dp
                                        },
                                    )
                                } else {
                                    Modifier.widthIn(
                                        max = if (widthSize == WidthSize.Expanded) 720.dp else 620.dp,
                                    )
                                }).miniPlayerSwipeToDismiss { viewModel.closePlayer() },
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showFloatingDock,
                    enter = fadeIn(tween(Motion.Medium)) +
                        slideInVertically(tween(Motion.Medium)) { it / 2 },
                    exit = fadeOut(tween(Motion.Fast)) +
                        slideOutVertically(tween(Motion.Fast)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    CurvedNavDock(
                        destinations = destinations,
                        selectedTab = activeTab,
                        onSelect = viewModel::selectTab,
                        badges = navBadges,
                    )
                }
            }
        }
        TitleActionsHost(viewModel)
        if (!isOnline && screen !is Screen.Player) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 36.dp, start = 16.dp, end = 16.dp)
                    .zIndex(10f),
                shape = CircleShape,
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer,
                tonalElevation = 4.dp,
            ) {
                Text(
                    "You're offline · Downloads and saved titles still work",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
        if (whatsNewVisible && !tutorialVisible) {
            AlertDialog(
                onDismissRequest = viewModel::dismissWhatsNew,
                title = { Text("What's new in ${BuildConfig.VERSION_NAME}") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        listOf(
                            "Continue watching on Home with progress, remaining time and the next episode.",
                            "Downloads now play offline in order, with Play all, Resume next, pause/resume all and Retry failed.",
                            "Download all seasons or only remaining episodes, with storage warnings and file checks.",
                            "Player countdown with Play now/Cancel, audio and subtitle pickers, subtitle styling and remembered speed and quality.",
                            "Search type filters, sorting, result counts, pinned provider chips and recent-search chips.",
                            "Local JSON backup and restore, Storage cleanup, provider health checks and What's new.",
                            "Interactive first-launch tour you can replay any time from Settings or You.",
                        ).forEach { line ->
                            Text(
                                "• $line",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                },
                confirmButton = {
                    FocusTextButton(onClick = viewModel::dismissWhatsNew) {
                        Text("Got it")
                    }
                },
            )
        }
        if (tutorialVisible) {
            TutorialOverlay(
                viewModel = viewModel,
                onSkip = viewModel::skipTutorial,
                onFinish = viewModel::completeTutorial,
            )
        }
        pendingConfirmation?.let { prompt ->
            AlertDialog(
                onDismissRequest = viewModel::dismissConfirmation,
                title = { Text(prompt.title) },
                text = { Text(prompt.message) },
                confirmButton = {
                    FocusTextButton(onClick = viewModel::confirmPendingConfirmation) {
                        Text(prompt.confirmLabel)
                    }
                },
                dismissButton = {
                    FocusTextButton(onClick = viewModel::dismissConfirmation) {
                        Text(prompt.dismissLabel)
                    }
                },
            )
        }
    }
}

@Composable
private fun TvNavigationRail(
    destinations: List<NavDestination>,
    selectedTab: HomeTab,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    requestInitialFocus: Boolean = false,
    badges: Map<HomeTab, Int> = emptyMap(),
    windowLayout: WindowLayout = WindowLayout(
        widthSize = WidthSize.Expanded,
        heightSize = HeightSize.Medium,
        widthDp = 960,
        heightDp = 720,
        isLandscape = true,
        isTelevision = false,
    ),
) {
    val colors = MaterialTheme.colorScheme
    val selectedRequester = remember { FocusRequester() }
    val compactHeight = windowLayout.heightSize == HeightSize.Compact
    val railWidth = when {
        compactHeight -> 80.dp
        windowLayout.isTelevision -> 96.dp
        else -> 88.dp
    }
    val itemHeight = when {
        compactHeight -> 56.dp
        windowLayout.isTelevision -> 68.dp
        else -> 64.dp
    }
    val railPadding = if (compactHeight) 8.dp else 16.dp
    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) {
            runCatching { selectedRequester.requestFocus() }
        }
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            .background(colors.surfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = railPadding),
        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 6.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        destinations.forEach { destination ->
            val selected = selectedTab == destination.tab
            val interaction = remember { MutableInteractionSource() }
            val motion = rememberInteractionMotion(
                interactionSource = interaction,
                pressedScale = 0.94f,
                focusedScale = 1.045f,
            )
            val itemShape = RoundedCornerShape(20.dp)
            val border = when {
                motion.focused -> BorderStroke(3.dp, colors.primary)
                selected -> BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.7f))
                else -> null
            }
            Surface(
                selected = selected,
                onClick = { onSelect(destination.tab) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = itemHeight)
                    .graphicsLayer {
                        scaleX = motion.scale.value
                        scaleY = motion.scale.value
                    }
                    .then(if (selected) Modifier.focusRequester(selectedRequester) else Modifier),
                shape = itemShape,
                color = if (selected) colors.secondaryContainer else Color.Transparent,
                contentColor = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                border = border,
                interactionSource = interaction,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val badge = badges[destination.tab] ?: 0
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            destination.icon,
                            contentDescription = destination.label,
                            modifier = Modifier.size(24.dp),
                        )
                        if (badge > 0) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd).padding(start = 22.dp),
                                shape = CircleShape,
                                color = colors.error,
                                contentColor = colors.onError,
                            ) {
                                Text(
                                    if (badge > 99) "99+" else badge.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        destination.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvTabHost(
    activeTab: HomeTab,
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = activeTab,
        transitionSpec = {
            val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
            (fadeIn(tween(Motion.Medium)) +
                slideInHorizontally(tween(Motion.Medium)) { (it / 10) * direction })
                .togetherWith(
                    fadeOut(tween(Motion.Fast)) +
                        slideOutHorizontally(tween(Motion.Fast)) { (-it / 14) * direction },
                )
        },
        label = "tv-tab",
        modifier = modifier,
    ) { tab ->
        when (tab) {
            HomeTab.HOME -> HomeScreen(viewModel)
            HomeTab.SEARCH -> SearchScreen(viewModel)
            HomeTab.DOWNLOADS -> DownloadsScreen(viewModel)
            HomeTab.YOU -> YouScreen(viewModel)
        }
    }
}

@Composable
private fun TabPager(
    activeTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
) {
    val tabs = remember { listOf(HomeTab.HOME, HomeTab.SEARCH, HomeTab.DOWNLOADS, HomeTab.YOU) }
    val pagerState = rememberPagerState(
        initialPage = activeTab.ordinal.coerceIn(tabs.indices),
        pageCount = { tabs.size },
    )
    val latestActiveTab by rememberUpdatedState(activeTab)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    LaunchedEffect(activeTab) {
        val target = activeTab.ordinal.coerceIn(tabs.indices)
        if (pagerState.targetPage != target) {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = tween(Motion.Slow),
            )
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }
            .distinctUntilChanged()
            .collect { page ->
                val tab = tabs.getOrNull(page) ?: return@collect
                if (tab != latestActiveTab) latestOnSelectTab(tab)
            }
    }
    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        beyondViewportPageCount = tabs.lastIndex,
        key = { pages -> tabs[pages].name },
    ) { page ->
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val offset = abs(
                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction,
                ).coerceIn(0f, 1f)
                alpha = 1f - offset * 0.12f
                val scale = 1f - offset * 0.025f
                scaleX = scale
                scaleY = scale
            },
        ) {
            when (tabs[page]) {
                HomeTab.HOME -> HomeScreen(viewModel)
                HomeTab.SEARCH -> SearchScreen(viewModel)
                HomeTab.DOWNLOADS -> DownloadsScreen(viewModel)
                HomeTab.YOU -> YouScreen(viewModel)
            }
        }
    }
}

@Composable
private fun Modifier.miniPlayerSwipeToDismiss(onDismiss: () -> Unit): Modifier {
    val dismissThreshold = with(LocalDensity.current) { 84.dp.toPx() }
    var dragOffset by remember { mutableStateOf(0f) }
    val dragState = rememberDraggableState { delta ->
        dragOffset = (dragOffset + delta).coerceAtLeast(0f)
    }
    return this
        .graphicsLayer {
            translationY = dragOffset
            alpha = 1f - (dragOffset / (dismissThreshold * 3f)).coerceIn(0f, 0.45f)
        }
        .draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            onDragStopped = { velocity ->
                if (dragOffset >= dismissThreshold || velocity > 900f) {
                    dragOffset = 0f
                    onDismiss()
                } else {
                    animate(
                        initialValue = dragOffset,
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) { value, _ ->
                        dragOffset = value
                    }
                }
            },
        )
}

@Composable
private fun MiniPlayerBar(
    title: String,
    subtitle: String,
    playing: Boolean,
    player: ExoPlayer,
    style: MiniPlayerStyle,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (style == MiniPlayerStyle.VIDEO_ONLY) {
        MiniPlayerVideoOnly(
            title = title,
            playing = playing,
            player = player,
            onTogglePlay = onTogglePlay,
            onExpand = onExpand,
            onClose = onClose,
            modifier = modifier,
        )
    } else {
        MiniPlayerWithTitle(
            title = title,
            subtitle = subtitle,
            playing = playing,
            player = player,
            onTogglePlay = onTogglePlay,
            onExpand = onExpand,
            onClose = onClose,
            modifier = modifier,
        )
    }
}

@Composable
private fun MiniPlayerVideo(
    player: ExoPlayer,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                isClickable = false
                isFocusable = false
                setOnClickListener(null)
            }
        },
        update = { view -> view.player = player },
    )
}

@Composable
private fun MiniPlayerVideoOnly(
    title: String,
    playing: Boolean,
    player: ExoPlayer,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onExpand,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.Black,
        contentColor = Color.White,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        pressedScale = 0.98f,
        focusedScale = 1.02f,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
        ) {
            MiniPlayerVideo(
                player = player,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties { canFocus = false }
                    .clickable(onClick = onExpand),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.74f),
                        ),
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusSurface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                    focusRingColor = Color.White,
                    pressedScale = 0.88f,
                    focusedScale = 1.1f,
                ) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Resume",
                        modifier = Modifier.padding(6.dp).size(18.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                FocusSurface(
                    onClick = onClose,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                    focusRingColor = Color.White,
                    pressedScale = 0.88f,
                    focusedScale = 1.1f,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Stop playback",
                        modifier = Modifier.padding(6.dp).size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerWithTitle(
    title: String,
    subtitle: String,
    playing: Boolean,
    player: ExoPlayer,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val narrow = LocalConfiguration.current.screenWidthDp < 360
    val videoWidth = if (narrow) 96.dp else 118.dp
    FocusSurface(
        onClick = onExpand,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        pressedScale = 0.985f,
        focusedScale = 1.015f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(videoWidth)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                MiniPlayerVideo(
                    player = player,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusProperties { canFocus = false }
                        .clickable(onClick = onExpand),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            FocusSurface(
                onClick = onTogglePlay,
                shape = CircleShape,
                color = colors.primary,
                contentColor = colors.onPrimary,
                focusRingColor = colors.onSurface,
                pressedScale = 0.88f,
                focusedScale = 1.1f,
            ) {
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Resume",
                    modifier = Modifier.padding(8.dp).size(20.dp),
                )
            }
            FocusIconButton(onClick = onClose) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Stop playback",
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}
