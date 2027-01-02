package com.reelweft.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.data.CatalogItem
import com.reelweft.data.Playlist
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton

@Composable
fun TitleActionsHost(viewModel: AppViewModel) {
    val actionItem = viewModel.titleActionsItem.collectAsStateWithLifecycle().value
    val addItem = viewModel.addToPlaylistItem.collectAsStateWithLifecycle().value
    val watchlist = viewModel.watchlist.collectAsStateWithLifecycle().value
    val playlists = viewModel.playlists.collectAsStateWithLifecycle().value

    actionItem?.let { item ->
        val saved = watchlist.any { it.provider == item.id.provider && it.mediaId == item.id.value }
        TitleActionSheet(
            item = item,
            watchlisted = saved,
            onDismiss = viewModel::dismissTitleActions,
            onPlay = { viewModel.playCatalogItem(item) },
            onDetails = {
                viewModel.dismissTitleActions()
                viewModel.openDetails(item)
            },
            onToggleWatchlist = { viewModel.toggleWatchlistItem(item) },
            onAddToPlaylist = { viewModel.requestAddToPlaylist(item) },
            onFindSimilar = { viewModel.searchSimilar(item) },
        )
    }

    addItem?.let { item ->
        AddToPlaylistSheet(
            item = item,
            playlists = playlists,
            onDismiss = viewModel::dismissAddToPlaylist,
            onToggle = { playlistId, included ->
                viewModel.setPlaylistMembership(playlistId, item, included)
            },
            onCreate = { name -> viewModel.createPlaylist(name, item) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleActionSheet(
    item: CatalogItem,
    watchlisted: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onFindSimilar: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            ) {
                Text(
                    item.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(item.year, if (item.mediaType == "series") "Series" else "Movie").joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(meta, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                TitleMenuRow(Icons.Rounded.PlayArrow, "Play now", onPlay)
                TitleMenuRow(
                    icon = if (watchlisted) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (watchlisted) "Remove from Watchlist" else "Add to Watchlist",
                    onClick = onToggleWatchlist,
                )
                TitleMenuRow(Icons.Rounded.PlaylistAdd, "Add to playlist", onAddToPlaylist)
                TitleMenuRow(Icons.Rounded.Info, "View details", onDetails)
                TitleMenuRow(Icons.Rounded.Search, "Find similar titles", onFindSimilar)
            }
        }
    }
}

@Composable
private fun TitleMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerHigh.copy(alpha = 0.7f),
        pressedScale = 0.985f,
        focusedScale = 1.015f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, color = colors.onSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToPlaylistSheet(
    item: CatalogItem,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onCreate: (String) -> Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val itemKey = "${item.id.provider}:${item.id.value}"
    var newName by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            ) {
                Text(
                    "Add to playlist",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            Spacer(Modifier.height(2.dp))
            Text(
                item.title,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            if (playlists.isEmpty()) {
                Text(
                    "No playlists yet. Create your first one below.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            } else {
                Column {
                    playlists.forEach { playlist ->
                        val checked = playlist.items.any { it.key == itemKey }
                        FocusSurface(
                            onClick = { onToggle(playlist.id, !checked) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            shape = MaterialTheme.shapes.large,
                            color = if (checked) colors.secondaryContainer else colors.surfaceContainerHigh.copy(alpha = 0.55f),
                            pressedScale = 0.985f,
                            focusedScale = 1.015f,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { onToggle(playlist.id, it) })
                                Spacer(Modifier.width(4.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        playlist.name,
                                        color = colors.onSurface,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${playlist.items.size} ${if (playlist.items.size == 1) "title" else "titles"}",
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it.take(60) },
                label = { Text("New playlist name") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            FocusButton(
                onClick = {
                    if (onCreate(newName)) newName = ""
                },
                enabled = newName.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Create and add", fontWeight = FontWeight.Bold)
            }
                Spacer(Modifier.height(4.dp))
                FocusTextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Done")
                }
            }
        }
    }
}
