package com.pdevlabs.moviebox.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdevlabs.moviebox.ui.screens.DetailsScreen
import com.pdevlabs.moviebox.ui.screens.HomeScreen
import com.pdevlabs.moviebox.ui.screens.PlayerScreen
import com.pdevlabs.moviebox.ui.screens.SearchScreen
import com.pdevlabs.moviebox.ui.screens.SettingsScreen
import com.pdevlabs.moviebox.ui.theme.Amber
import com.pdevlabs.moviebox.ui.theme.Ink
import com.pdevlabs.moviebox.ui.theme.InkRaised
import com.pdevlabs.moviebox.ui.theme.Muted

private data class NavDestination(val tab: HomeTab, val label: String, val icon: ImageVector)

private val destinations = listOf(
    NavDestination(HomeTab.HOME, "Home", Icons.Rounded.Home),
    NavDestination(HomeTab.SEARCH, "Search", Icons.Rounded.Search),
    NavDestination(HomeTab.SETTINGS, "Settings", Icons.Rounded.Settings),
)

@Composable
fun MovieBoxApp(viewModel: AppViewModel) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val configuration = LocalConfiguration.current
    val isTv = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val useRail = isTv || configuration.screenWidthDp >= 840
    val tabScreen = screen is Screen.Home || screen is Screen.Search || screen is Screen.Settings
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHost.showSnackbar(it) }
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
            val request = (screen as Screen.Player).request
            PlayerScreen(request = request, onBack = viewModel::closePlayer)
        } else {
            Scaffold(
                containerColor = Ink,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHost) },
                bottomBar = {
                    if (!useRail && tabScreen) {
                        NavigationBar(containerColor = InkRaised, tonalElevation = 0.dp) {
                            destinations.forEach { destination ->
                                val selected = tabScreen && activeTab == destination.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(destination.tab) },
                                    icon = { Icon(destination.icon, contentDescription = destination.label) },
                                    label = { Text(destination.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Amber,
                                        selectedTextColor = Amber,
                                        indicatorColor = Color(0x22FFC857),
                                        unselectedIconColor = Muted,
                                        unselectedTextColor = Muted,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail && tabScreen) {
                        NavigationRail(containerColor = InkRaised) {
                            destinations.forEach { destination ->
                                val selected = activeTab == destination.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(destination.tab) },
                                    icon = { Icon(destination.icon, contentDescription = destination.label) },
                                    label = { Text(destination.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Amber,
                                        selectedTextColor = Amber,
                                        indicatorColor = Color(0x22FFC857),
                                        unselectedIconColor = Muted,
                                        unselectedTextColor = Muted,
                                    ),
                                )
                            }
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        when (val current = screen) {
                            is Screen.Home -> HomeScreen(viewModel)
                            is Screen.Search -> SearchScreen(viewModel)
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
