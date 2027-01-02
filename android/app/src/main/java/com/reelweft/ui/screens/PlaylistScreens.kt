package com.reelweft.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as lazyGridItems
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.data.Playlist
import com.reelweft.data.PlaylistItem
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.posterMinWidthDp
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusIconButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.PosterCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlaylistsScreen(viewModel: AppViewModel) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
            contentPadding = spacing.padding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header", contentType = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FocusSurface(
                        onClick = { viewModel.selectTab(HomeTab.YOU) },
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                        pressedScale = 0.9f,
                        focusedScale = 1.08f,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to You",
                            tint = colors.onSurface,
                            modifier = Modifier.padding(12.dp).size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Playlists", color = colors.onBackground, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (playlists.isEmpty()) "Build your own collections of films and series." else "${playlists.size} ${if (playlists.size == 1) "playlist" else "playlists"} on this device.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    FocusButton(
                        onClick = { showCreate = true },
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (playlists.isEmpty()) {
                item(key = "empty", contentType = "state") {
                    EmptyState(
                        title = "No playlists yet",
                        body = "Create a playlist, then add titles from any three-dot menu or the add-to-playlist action. Everything stays on this device.",
                        modifier = Modifier.padding(top = 40.dp),
                    )
                }
            } else {
                lazyListItems(playlists, key = { it.id }, contentType = { "playlist" }) { playlist ->
                    PlaylistRow(
                        playlist = playlist,
                        onClick = { viewModel.openPlaylistScreen(playlist.id) },
                        onPlay = { viewModel.playPlaylist(playlist.id) },
                        onRename = { renameTarget = playlist },
                        onDelete = { deleteTarget = playlist },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (showCreate) {
        PlaylistNameDialog(
            title = "New playlist",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                val ok = viewModel.createPlaylist(name)
                if (ok) showCreate = false
                ok
            },
        )
    }

    renameTarget?.let { playlist ->
        PlaylistNameDialog(
            title = "Rename playlist",
            initial = playlist.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                val ok = viewModel.renamePlaylist(playlist.id, name)
                if (ok) renameTarget = null
                ok
            },
        )
    }

    deleteTarget?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${playlist.name}\"?") },
            text = { Text("The playlist and its ${playlist.items.size} saved ${if (playlist.items.size == 1) "title" else "titles"} will be removed. Your watchlist and history stay.") },
            confirmButton = {
                FocusTextButton(
                    onClick = {
                        viewModel.deletePlaylist(playlist)
                        deleteTarget = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                FocusTextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerLow,
        pressedScale = 0.985f,
        focusedScale = 1.015f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = colors.secondaryContainer) {
                Icon(
                    Icons.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    playlist.name,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val count = "${playlist.items.size} ${if (playlist.items.size == 1) "title" else "titles"}"
                val stamp = playlist.items.maxOfOrNull { it.addedAt } ?: playlist.updatedAt
                Text(
                    if (count.isNotBlank() && stamp > 0L) "$count · updated ${formatPlaylistDate(stamp)}" else count,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (playlist.items.isNotEmpty()) {
                FocusIconButton(onClick = onPlay) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play ${playlist.name}", tint = colors.primary)
                }
            }
            Box {
                FocusIconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist actions for ${playlist.name}", tint = colors.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(viewModel: AppViewModel, playlistId: String) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val openingKey by viewModel.playlistOpeningKey.collectAsStateWithLifecycle()
    val playlist = playlists.firstOrNull { it.id == playlistId }
    val colors = MaterialTheme.colorScheme
    val layout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()
    val narrow = layout.widthDp < 420
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var itemMenu by remember { mutableStateOf(false) }

    LaunchedEffect(playlist == null) {
        if (playlist == null) viewModel.backToPlaylists()
    }
    if (playlist == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Opening playlist…", color = colors.onSurfaceVariant)
        }
        return
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(
            modifier = Modifier.widthIn(max = 1240.dp).fillMaxSize(),
        ) {
        val columns = adaptiveColumnCount(
            availableWidthDp = (maxWidth - spacing.horizontal * 2f).value.toInt(),
            minItemWidthDp = posterMinWidthDp(layout.widthSize),
            spacingDp = 14,
            maxColumns = 7,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = spacing.padding(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FocusSurface(
                            onClick = viewModel::backToPlaylists,
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            pressedScale = 0.9f,
                            focusedScale = 1.08f,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to playlists",
                                tint = colors.onSurface,
                                modifier = Modifier.padding(12.dp).size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                playlist.name,
                                color = colors.onBackground,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${playlist.items.size} ${if (playlist.items.size == 1) "title" else "titles"} · saved on this device",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Box {
                            FocusIconButton(onClick = { itemMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist actions", tint = colors.onSurface)
                            }
                            DropdownMenu(expanded = itemMenu, onDismissRequest = { itemMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rename playlist") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        itemMenu = false
                                        renameOpen = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete playlist") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                                    onClick = {
                                        itemMenu = false
                                        deleteOpen = true
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (narrow) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FocusButton(
                                onClick = { viewModel.playPlaylist(playlist.id) },
                                enabled = playlist.items.isNotEmpty() && openingKey == null,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (openingKey != null) "Opening…" else "Play all", fontWeight = FontWeight.Bold)
                            }
                            FocusOutlinedButton(
                                onClick = { viewModel.selectTab(HomeTab.SEARCH) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Find titles in Search")
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FocusButton(
                                onClick = { viewModel.playPlaylist(playlist.id) },
                                enabled = playlist.items.isNotEmpty() && openingKey == null,
                                modifier = Modifier.heightIn(min = 50.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (openingKey != null) "Opening…" else "Play all", fontWeight = FontWeight.Bold)
                            }
                            FocusOutlinedButton(
                                onClick = { viewModel.selectTab(HomeTab.SEARCH) },
                                modifier = Modifier.heightIn(min = 50.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Find titles in Search")
                            }
                        }
                    }
                }
            }

            if (playlist.items.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "state") {
                    EmptyState(
                        title = "This playlist is empty",
                        body = "Open any title, tap its three-dot menu, and add it to \"${playlist.name}\".",
                        modifier = Modifier.padding(top = 40.dp),
                    )
                }
            } else {
                lazyGridItems(playlist.items, key = { it.key }, contentType = { "playlist-item" }) { item ->
                    PlaylistItemCard(
                        item = item,
                        onClick = { viewModel.openDetails(item.toCatalogItem()) },
                        onRemove = { viewModel.removePlaylistItem(playlist.id, item) },
                        onActions = { viewModel.openTitleActions(item.toCatalogItem()) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
        }
    }

    if (renameOpen) {
        PlaylistNameDialog(
            title = "Rename playlist",
            initial = playlist.name,
            confirmLabel = "Rename",
            onDismiss = { renameOpen = false },
            onConfirm = { name ->
                val ok = viewModel.renamePlaylist(playlist.id, name)
                if (ok) renameOpen = false
                ok
            },
        )
    }
    if (deleteOpen) {
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            title = { Text("Delete \"${playlist.name}\"?") },
            text = { Text("The playlist and its saved titles will be removed. Your watchlist and history stay.") },
            confirmButton = {
                FocusTextButton(
                    onClick = {
                        viewModel.deletePlaylist(playlist)
                        deleteOpen = false
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                FocusTextButton(onClick = { deleteOpen = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PlaylistItemCard(
    item: PlaylistItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        PosterCard(
            item = item.toCatalogItem(),
            onClick = onClick,
            onLongClick = onActions,
            onMenuClick = onActions,
            cardWidth = null,
            modifier = Modifier.fillMaxWidth(),
        )
        FocusSurface(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.68f),
            contentColor = Color.White,
            focusRingColor = Color.White,
            pressedScale = 0.88f,
            focusedScale = 1.1f,
        ) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = "Remove ${item.title} from playlist",
                modifier = Modifier.padding(5.dp).size(18.dp),
            )
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Boolean,
) {
    var name by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${name.trim().length}/60 characters",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        },
        confirmButton = {
            FocusTextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            FocusTextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatPlaylistDate(timestamp: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
