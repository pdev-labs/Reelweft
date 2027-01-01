package com.reelweft.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.screens.DetailsScreen
import com.reelweft.ui.screens.DownloadsScreen
import com.reelweft.ui.screens.HomeScreen
import com.reelweft.ui.screens.PlayerScreen
import com.reelweft.ui.screens.SearchScreen
import com.reelweft.ui.screens.SettingsScreen
import com.reelweft.ui.screens.WatchHistoryScreen
import com.reelweft.ui.screens.WatchlistScreen
import com.reelweft.ui.screens.YouScreen

private val destinations = listOf(
    NavDestination(HomeTab.HOME, "Home", Icons.Rounded.Home),
    NavDestination(HomeTab.SEARCH, "Search", Icons.Rounded.Search),
    NavDestination(HomeTab.DOWNLOADS, "Downloads", Icons.Rounded.Download),
    NavDestination(HomeTab.YOU, "You", Icons.Rounded.Person),
)

@Composable
fun ReelweftApp(viewModel: AppViewModel) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val playerNavigation by viewModel.playerNavigation.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    val widthSize = rememberWidthSize()
    val isTv = rememberIsTelevision()
    val useRail = isTv || widthSize != WidthSize.Compact
    val tabScreen = screen is Screen.Home || screen is Screen.Search ||
        screen is Screen.Downloads || screen is Screen.You
    val showFloatingDock = !useRail && tabScreen
    val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockClearance = if (showFloatingDock) {
        DockTotalHeight + DockBottomMargin + navigationBarInset + 20.dp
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

    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHost.showSnackbar(it) }
    }

    LaunchedEffect(downloads.isNotEmpty()) {
        if (downloads.isNotEmpty() && !askedNotificationPermission &&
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
            screen is Screen.Watchlist || (tabScreen && activeTab != HomeTab.HOME),
    ) {
        when (screen) {
            is Screen.Player -> viewModel.closePlayer()
            is Screen.Details -> viewModel.selectTab(activeTab)
            is Screen.Settings, is Screen.WatchHistory, is Screen.Watchlist ->
                viewModel.selectTab(HomeTab.YOU)
            else -> viewModel.selectTab(HomeTab.HOME)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (screen is Screen.Player) {
            PlayerScreen(
                request = (screen as Screen.Player).request,
                navigation = playerNavigation,
                onBack = viewModel::closePlayer,
                onPrevious = viewModel::playPreviousEpisode,
                onNext = viewModel::playNextEpisode,
                onDismissNavigationError = viewModel::dismissPlayerNavigationError,
                gesturesEnabled = appearance.playerGestures,
                onProgress = { positionMs, durationMs, ended, persistNow ->
                    viewModel.onPlaybackProgress(positionMs, durationMs, ended, persistNow)
                },
            )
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
                                    bottom = if (showFloatingDock) dockClearance else 0.dp,
                                ),
                            )
                        },
                    ) { innerPadding ->
                Row(Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail && tabScreen) {
                        NavigationRail(containerColor = colors.surfaceContainer) {
                            destinations.forEach { destination ->
                                val selected = activeTab == destination.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(destination.tab) },
                                    icon = { Icon(destination.icon, contentDescription = destination.label) },
                                    label = { Text(destination.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = colors.onSecondaryContainer,
                                        selectedTextColor = colors.onSurface,
                                        indicatorColor = colors.secondaryContainer,
                                        unselectedIconColor = colors.onSurfaceVariant,
                                        unselectedTextColor = colors.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = screen,
                            transitionSpec = {
                                when {
                                    targetState is Screen.Details -> {
                                        (fadeIn(tween(Motion.Medium)) +
                                            slideInHorizontally(tween(Motion.Medium)) { it / 10 })
                                            .togetherWith(fadeOut(tween(Motion.Fast)))
                                    }
                                    initialState is Screen.Details -> {
                                        (fadeIn(tween(Motion.Medium)) +
                                            slideInHorizontally(tween(Motion.Medium)) { -it / 16 })
                                            .togetherWith(
                                                slideOutHorizontally(tween(Motion.Fast)) { it / 10 } +
                                                    fadeOut(tween(Motion.Fast)),
                                            )
                                    }
                                    else -> {
                                        // Depth fade-through for tab changes.
                                        (fadeIn(tween(Motion.Medium)) +
                                            scaleIn(
                                                animationSpec = spring(
                                                    dampingRatio = 0.85f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                                initialScale = 0.985f,
                                            ) +
                                            slideInVertically(tween(Motion.Medium)) { it / 48 })
                                            .togetherWith(
                                                fadeOut(tween(Motion.Fast)) +
                                                    scaleOut(tween(Motion.Fast), targetScale = 1.015f),
                                            )
                                    }
                                }
                            },
                            label = "app-screen",
                            modifier = Modifier.fillMaxSize(),
                        ) { current ->
                            when (current) {
                                is Screen.Home -> HomeScreen(viewModel)
                                is Screen.Search -> SearchScreen(viewModel)
                                is Screen.Downloads -> DownloadsScreen(viewModel)
                                is Screen.You -> YouScreen(viewModel)
                                is Screen.Details -> DetailsScreen(viewModel)
                                is Screen.Settings -> SettingsScreen(viewModel)
                                is Screen.WatchHistory -> WatchHistoryScreen(viewModel)
                                is Screen.Watchlist -> WatchlistScreen(viewModel)
                                is Screen.Player -> Unit
                            }
                        }
                    }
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
                    )
                }
            }
        }
    }
}
