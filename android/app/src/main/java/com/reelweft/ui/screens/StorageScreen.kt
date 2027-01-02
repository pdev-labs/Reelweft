package com.reelweft.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.reelweft.download.DownloadState
import com.reelweft.download.DownloadTitleGroup
import com.reelweft.download.DownloadPaths
import com.reelweft.download.groupDownloadsByTitle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.formatBytes
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberScreenTitleStyle
import java.io.File

@Composable
fun StorageScreen(viewModel: AppViewModel) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val dockClearance = LocalNavDockClearance.current
    val context = LocalContext.current
    val groups = remember(downloads) { groupDownloadsByTitle(downloads) }
    val completedItems = remember(downloads) {
        downloads.filter { it.state == DownloadState.COMPLETED && File(it.filePath).isFile }
    }
    val usedBytes = remember(downloads) {
        downloads.sumOf { item ->
            File(item.filePath).length().takeIf { it > 0L } ?: item.downloaded
        }
    }
    val freeBytes = remember(downloads) {
        runCatching { DownloadPaths.libraryDir(context).usableSpace }.getOrDefault(0L)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
            contentPadding = spacing.padding(bottomExtra = dockClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header", contentType = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { viewModel.selectTab(HomeTab.YOU) },
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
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
                        Text("Storage", color = colors.onBackground, style = titleStyle)
                        Text(
                            "Saved downloads on this device",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }

            item(key = "summary", contentType = "summary") {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = colors.surfaceContainerLow,
                    tonalElevation = 0.dp,
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = colors.secondaryContainer) {
                                Icon(
                                    Icons.Rounded.Storage,
                                    contentDescription = null,
                                    tint = colors.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp).size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${formatBytes(usedBytes)} used by downloads",
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "${formatBytes(freeBytes)} free in the download library · ${completedItems.size} ${if (completedItems.size == 1) "file" else "files"}",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FocusButton(
                                onClick = { viewModel.selectTab(HomeTab.DOWNLOADS) },
                                modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Downloads", fontWeight = FontWeight.SemiBold)
                            }
                            FocusOutlinedButton(
                                onClick = { viewModel.deleteDownloads(completedItems) },
                                enabled = completedItems.isNotEmpty(),
                                modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clean up all")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Deleting asks for confirmation first and offers Undo for 3 seconds. Active downloads can be paused from Downloads.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            if (groups.isEmpty()) {
                item(key = "empty", contentType = "state") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.surfaceContainerLow,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Text(
                                "No downloads yet",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Download a movie or episodes from a title page and they will appear here with their sizes.",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            } else {
                item(key = "titles-heading", contentType = "header") {
                    Text(
                        "By title",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                items(groups, key = { "storage:${it.title}" }, contentType = { "title" }) { group ->
                    StorageTitleCard(
                        group = group,
                        onDelete = { viewModel.deleteDownloads(group.items) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageTitleCard(
    group: DownloadTitleGroup,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val bytes = remember(group) {
        group.items.sumOf { item ->
            File(item.filePath).length().takeIf { it > 0L } ?: item.downloaded
        }
    }
    val imageModel = remember(group.posterUrl, context) {
        group.posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context).data(url).crossfade(true).build()
        }
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = group.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        group.title.take(1).uppercase(),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val detail = buildString {
                    append("${group.itemCount} ${if (group.itemCount == 1) "item" else "items"}")
                    if (group.activeCount > 0) append(" · ${group.activeCount} active")
                    append(" · ${formatBytes(bytes)}")
                }
                Text(
                    detail,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(8.dp))
            FocusOutlinedButton(
                onClick = onDelete,
                modifier = Modifier.heightIn(min = 42.dp),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Delete")
            }
        }
    }
}
