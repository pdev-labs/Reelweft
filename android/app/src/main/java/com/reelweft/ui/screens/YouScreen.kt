package com.reelweft.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.BuildConfig
import com.reelweft.data.CustomProvider
import com.reelweft.data.Playlist
import com.reelweft.data.continueWatchingEntries
import com.reelweft.data.providerLabel
import com.reelweft.data.providerOptions
import com.reelweft.data.recentWatchHistory
import com.reelweft.download.DownloadState
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.rememberInteractionMotion
import com.reelweft.ui.UpdateUi
import com.reelweft.ui.components.CreditsFooter
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusSegmentedButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.PreferenceSwitchRow
import com.reelweft.ui.components.ProviderPickerDialog
import com.reelweft.ui.components.WavyProgressIndicator
import com.reelweft.ui.components.formatBytes
import com.reelweft.ui.theme.AppearanceSettings
import com.reelweft.ui.theme.ThemeMode
import com.reelweft.update.UpdateChannel

@Composable
fun YouScreen(viewModel: AppViewModel) {
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val update by viewModel.updateUi.collectAsStateWithLifecycle()
    val updateChannel by viewModel.updateChannel.collectAsStateWithLifecycle()
    val defaultProvider by viewModel.defaultSearchProvider.collectAsStateWithLifecycle()
    val incognito by viewModel.incognito.collectAsStateWithLifecycle()
    val customProviders by viewModel.customProviders.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val resumingKey by viewModel.resumingWatchKey.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val dockClearance = LocalNavDockClearance.current
    var showProviderPicker by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    val continueWatching = remember(watchHistory) { continueWatchingEntries(watchHistory) }
    val recentHistory = remember(watchHistory) { recentWatchHistory(watchHistory, 5) }
    val savedOffline = remember(downloads) { downloads.count { it.state == DownloadState.COMPLETED } }
    val activeDownloads = remember(downloads) {
        downloads.count {
            it.state == DownloadState.QUEUED ||
                it.state == DownloadState.DOWNLOADING ||
                it.state == DownloadState.PAUSING ||
                it.state == DownloadState.PAUSED
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize(),
            contentPadding = spacing.padding(bottomExtra = dockClearance),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "header", contentType = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("You", color = colors.onBackground, style = titleStyle)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Your watch history, saved titles and preferences.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    val settingsInteraction = remember { MutableInteractionSource() }
                    val settingsMotion = rememberInteractionMotion(
                        interactionSource = settingsInteraction,
                        pressedScale = 0.9f,
                        focusedScale = 1.1f,
                    )
                    Surface(
                        onClick = viewModel::openSettings,
                        modifier = Modifier.graphicsLayer {
                            scaleX = settingsMotion.scale.value
                            scaleY = settingsMotion.scale.value
                        },
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                        border = if (settingsMotion.focused) BorderStroke(3.dp, colors.primary) else null,
                        interactionSource = settingsInteraction,
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            modifier = Modifier.padding(12.dp).size(24.dp),
                        )
                    }
                }
            }

            item(key = "quick-preferences", contentType = "card") {
                QuickPreferencesCard(
                    appearance = appearance,
                    update = update,
                    updateChannel = updateChannel,
                    defaultProvider = defaultProvider,
                    customProviders = customProviders,
                    incognito = incognito,
                    viewModel = viewModel,
                    onChangeProvider = { showProviderPicker = true },
                )
            }

            if (continueWatching.isNotEmpty()) {
                item(key = "continue-header", contentType = "header") {
                    SectionHeader(
                        title = "Continue watching",
                        actionLabel = "History",
                        onAction = viewModel::openWatchHistory,
                    )
                }
                item(key = "continue-row", contentType = "row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(continueWatching, key = { it.key }) { entry ->
                            ContinueWatchingCard(
                                entry = entry,
                                resuming = resumingKey == entry.key,
                                onClick = { viewModel.resumeWatchEntry(entry) },
                                onActions = { viewModel.openTitleActions(entry.toCatalogItem()) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }

            item(key = "watchlist-header", contentType = "header") {
                SectionHeader(
                    title = "Watchlist",
                    actionLabel = if (watchlist.isNotEmpty()) "See all" else null,
                    onAction = viewModel::openWatchlist,
                )
            }
            if (watchlist.isEmpty()) {
                item(key = "watchlist-empty", contentType = "state") {
                    EmptyHint("Save titles with the bookmark button on any details page. They will wait for you here.")
                }
            } else {
                item(key = "watchlist-row", contentType = "row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(watchlist, key = { it.key }) { item ->
                            WatchlistPosterCard(
                                item = item,
                                onClick = { viewModel.openWatchlistItem(item) },
                                onRemove = { viewModel.removeWatchlistItem(item) },
                                onActions = { viewModel.openTitleActions(item.toCatalogItem()) },
                                modifier = Modifier.width(146.dp).animateItem(),
                            )
                        }
                    }
                }
            }

            item(key = "playlists-header", contentType = "header") {
                SectionHeader(
                    title = "Playlists",
                    actionLabel = if (playlists.isNotEmpty()) "See all" else "New",
                    onAction = viewModel::openPlaylists,
                )
            }
            if (playlists.isEmpty()) {
                item(key = "playlists-empty", contentType = "state") {
                    EmptyHint("Create playlists for movie nights or rewatch queues. Add any title from its three-dot menu.")
                }
            } else {
                item(key = "playlists-row", contentType = "row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(playlists, key = { it.id }) { playlist ->
                            PlaylistPreviewCard(
                                playlist = playlist,
                                onClick = { viewModel.openPlaylistScreen(playlist.id) },
                                onPlay = { viewModel.playPlaylist(playlist.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }

            item(key = "history-header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Watch history",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (watchHistory.isNotEmpty()) {
                        FocusTextButton(onClick = viewModel::openWatchHistory) { Text("See all") }
                        FocusTextButton(onClick = { confirmClearHistory = true }) { Text("Clear") }
                    }
                }
            }
            if (recentHistory.isEmpty()) {
                item(key = "history-empty", contentType = "state") {
                    EmptyHint("Nothing watched yet. Play something and it will show up here so you can pick up where you left off.")
                }
            } else {
                items(recentHistory, key = { "history:${it.key}" }, contentType = { "history" }) { entry ->
                    WatchHistoryRow(
                        entry = entry,
                        resuming = resumingKey == entry.key,
                        onClick = { viewModel.resumeWatchEntry(entry) },
                        onRemove = { viewModel.removeWatchHistory(entry) },
                        onActions = { viewModel.openTitleActions(entry.toCatalogItem()) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            item(key = "downloads-shortcut", contentType = "card") {
                val downloadsInteraction = remember { MutableInteractionSource() }
                val downloadsMotion = rememberInteractionMotion(
                    interactionSource = downloadsInteraction,
                    pressedScale = 0.985f,
                    focusedScale = 1.015f,
                )
                Surface(
                    onClick = { viewModel.selectTab(HomeTab.DOWNLOADS) },
                    modifier = Modifier.graphicsLayer {
                        scaleX = downloadsMotion.scale.value
                        scaleY = downloadsMotion.scale.value
                    },
                    shape = MaterialTheme.shapes.extraLarge,
                    color = colors.surfaceContainerLow,
                    border = if (downloadsMotion.focused) BorderStroke(3.dp, colors.primary) else null,
                    interactionSource = downloadsInteraction,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = CircleShape, color = colors.secondaryContainer) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = null,
                                tint = colors.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp).size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Downloads", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                            val summary = buildString {
                                append("$savedOffline saved offline")
                                if (activeDownloads > 0) append(" · $activeDownloads active")
                            }
                            Text(summary, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                }
            }

            item(key = "privacy", contentType = "note") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = colors.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Your watch history, watchlist, playlists and preferences stay on this device. Reelweft sends no analytics.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item(key = "credits", contentType = "credits") {
                CreditsFooter(
                    onOpenProfile = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/pdev-labs")),
                            )
                        }
                    },
                )
            }
        }
    }

    if (showProviderPicker) {
        ProviderPickerDialog(
            selectedId = defaultProvider,
            options = providerOptions(customProviders),
            onSelect = { provider ->
                viewModel.setDefaultSearchProvider(provider)
                showProviderPicker = false
            },
            onDismiss = { showProviderPicker = false },
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear watch history?") },
            text = { Text("All watch history and continue-watching progress on this device will be removed. Your watchlist and downloads stay.") },
            confirmButton = {
                FocusTextButton(
                    onClick = {
                        viewModel.clearWatchHistory()
                        confirmClearHistory = false
                    },
                ) { Text("Clear all") }
            },
            dismissButton = {
                FocusTextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = colors.onSurface,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            FocusTextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
    ) {
        Text(
            text,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}

@Composable
private fun PlaylistPreviewCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = modifier.width(220.dp),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        pressedScale = 0.98f,
        focusedScale = 1.025f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = colors.secondaryContainer) {
                Icon(
                    Icons.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.padding(10.dp).size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    playlist.name,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    "${playlist.items.size} ${if (playlist.items.size == 1) "title" else "titles"}",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (playlist.items.isNotEmpty()) {
                FocusSurface(
                    onClick = onPlay,
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    pressedScale = 0.88f,
                    focusedScale = 1.1f,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${playlist.name}",
                        modifier = Modifier.padding(7.dp).size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QuickPreferencesCard(
    appearance: AppearanceSettings,
    update: UpdateUi,
    updateChannel: UpdateChannel,
    defaultProvider: String,
    customProviders: List<CustomProvider>,
    incognito: Boolean,
    viewModel: AppViewModel,
    onChangeProvider: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val layout = rememberWindowLayout()
    val compactHeader = layout.widthDp < 420
    val cardPadding = if (layout.widthDp < 360) 16.dp else 20.dp
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(cardPadding)) {
            if (compactHeader) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.primaryContainer) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Quick preferences", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                        Text("Common controls, also available in Settings", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(4.dp))
                FocusTextButton(
                    onClick = viewModel::openSettings,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("All settings")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.primaryContainer) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Quick preferences", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                        Text("Common controls, also available in Settings", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    FocusTextButton(onClick = viewModel::openSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("All settings")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Default search provider", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FocusOutlinedButton(
                onClick = onChangeProvider,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
            ) {
                Text("Change provider · ${providerLabel(defaultProvider, customProviders)}", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
            Text("Theme", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (mode, label) ->
                    FocusSegmentedButton(
                        selected = appearance.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        label = label,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            PreferenceSwitchRow(
                title = "Player gestures",
                detail = "Double-tap to seek or pause, drag for brightness or volume, pinch to zoom.",
                checked = appearance.playerGestures,
                enabled = true,
                onCheckedChange = viewModel::setPlayerGestures,
            )
            Spacer(Modifier.height(10.dp))
            PreferenceSwitchRow(
                title = "Wallpaper colours",
                detail = if (dynamicSupported) {
                    "Use colours from your wallpaper on Android 12 and newer."
                } else {
                    "Requires Android 12 or newer. Reelweft uses its blue palette."
                },
                checked = appearance.useDynamicColor && dynamicSupported,
                enabled = dynamicSupported,
                onCheckedChange = viewModel::setDynamicColor,
            )
            Spacer(Modifier.height(10.dp))
            PreferenceSwitchRow(
                title = "Incognito mode",
                detail = "Search and watch without saving searches, watch history or resume points.",
                checked = incognito,
                enabled = true,
                onCheckedChange = viewModel::setIncognito,
            )
            Spacer(Modifier.height(18.dp))
            QuickUpdatesSection(update = update, channel = updateChannel, viewModel = viewModel)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QuickUpdatesSection(
    update: UpdateUi,
    channel: UpdateChannel,
    viewModel: AppViewModel,
) {
    val colors = MaterialTheme.colorScheme
    val busy = update.checking || update.downloading || update.installing
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = colors.secondaryContainer) {
            Icon(
                Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.padding(10.dp).size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("App updates", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
            Text(
                "${channel.label} channel · signed by CI",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "Installed ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(12.dp))
    Text("Update channel", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(8.dp))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        UpdateChannel.entries.forEachIndexed { index, option ->
            FocusSegmentedButton(
                selected = channel == option,
                onClick = { viewModel.setUpdateChannel(option) },
                enabled = !busy,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = UpdateChannel.entries.size),
                label = option.label,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        if (channel == UpdateChannel.STABLE) {
            "Stable builds come from versioned releases on the stable branch. If this is a newer dev build, Reelweft waits for the next stable release because Android can't install an older version."
        } else {
            "Dev builds follow every push to the dev branch. They can be newer than stable, and you can switch channels here at any time."
        },
        color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )

    val info = update.info
    if (info != null) {
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = MaterialTheme.shapes.large,
            color = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer,
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Update available", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(info.versionName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val meta = listOfNotNull(
                    info.tag.takeIf { it.isNotBlank() },
                    formatBytes(info.sizeBytes).takeIf { it.isNotBlank() },
                    info.commit.take(8).takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.labelSmall)
                }
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(info.notes, style = MaterialTheme.typography.bodySmall, maxLines = 6)
                }
            }
        }
    }

    if (update.downloading) {
        Spacer(Modifier.height(14.dp))
        WavyProgressIndicator(
            progress = update.progress,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Downloading update… ${(update.progress * 100).toInt()}%",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }

    Spacer(Modifier.height(14.dp))
    FocusButton(
        onClick = {
            if (update.info == null) viewModel.checkForUpdates(manual = true) else viewModel.downloadOrInstallUpdate()
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    ) {
        if (update.checking || update.installing) {
            CircularProgressIndicator(
                color = colors.onPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (update.checking) "Checking GitHub Releases…" else "Opening installer…",
                fontWeight = FontWeight.Bold,
            )
        } else {
            Text(
                when {
                    info == null -> "Check for updates"
                    update.downloadedApk != null -> "Install update"
                    else -> "Download update"
                },
                fontWeight = FontWeight.Bold,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    FocusOutlinedButton(
        onClick = { viewModel.checkForUpdates(manual = true) },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
    ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (update.checking) "Checking again…" else "Recheck for updates",
            fontWeight = FontWeight.SemiBold,
        )
    }
    update.message?.let { message ->
        Spacer(Modifier.height(8.dp))
        Text(message, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
