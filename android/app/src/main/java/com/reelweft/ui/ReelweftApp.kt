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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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

private data class NavDestination(val tab: HomeTab, val label: String, val icon: ImageVector)

private val destinations = listOf(
    NavDestination(HomeTab.HOME, "Home", Icons.Rounded.Home),
    NavDestination(HomeTab.SEARCH, "Search", Icons.Rounded.Search),
    NavDestination(HomeTab.DOWNLOADS, "Downloads", Icons.Rounded.Download),
    NavDestination(HomeTab.SETTINGS, "Settings", Icons.Rounded.Settings),
)

@Composable
fun ReelweftApp(viewModel: AppViewModel) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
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
        screen is Screen.Downloads || screen is Screen.Settings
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
                viewModel.emit("No app on this device can open the stream. Install VLC or another player.")
            }
        }
    }

    BackHandler(
        enabled = screen is Screen.Details || screen is Screen.Player ||
            (tabScreen && activeTab != HomeTab.HOME),
    ) {
        when (screen) {
            is Screen.Player -> viewModel.closePlayer()
            is Screen.Details -> viewModel.selectTab(activeTab)
            else -> viewModel.selectTab(HomeTab.HOME)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (screen is Screen.Player) {
            PlayerScreen(
                request = (screen as Screen.Player).request,
                onBack = viewModel::closePlayer,
                gesturesEnabled = appearance.playerGestures,
            )
        } else {
            Scaffold(
                containerColor = colors.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHost) },
                bottomBar = {
                    if (!useRail && tabScreen) {
                        NavigationBar(containerColor = colors.surfaceContainer, tonalElevation = 0.dp) {
                            destinations.forEach { destination ->
                                val selected = tabScreen && activeTab == destination.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(destination.tab) },
                                    icon = { Icon(destination.icon, contentDescription = destination.label) },
                                    label = { Text(destination.label) },
                                    colors = NavigationBarItemDefaults.colors(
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
                                (fadeIn(animationSpec = tween(Motion.Medium)) +
                                    slideInHorizontally(animationSpec = tween(Motion.Medium)) { it / 12 })
                                    .togetherWith(fadeOut(animationSpec = tween(Motion.Fast)))
                            },
                            label = "app-screen",
                            modifier = Modifier.fillMaxSize(),
                        ) { current ->
                            when (current) {
                                is Screen.Home -> HomeScreen(viewModel)
                                is Screen.Search -> SearchScreen(viewModel)
                                is Screen.Downloads -> DownloadsScreen(viewModel)
                                is Screen.Details -> DetailsScreen(viewModel)
                                is Screen.Settings -> SettingsScreen(viewModel)
                                is Screen.Player -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
