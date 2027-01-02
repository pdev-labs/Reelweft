package com.reelweft.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.reelweft.download.DownloadItem
import com.reelweft.download.DownloadState
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.WavyProgressIndicator
import com.reelweft.ui.components.formatBytes
import java.io.File
import java.util.Locale

@Composable
fun DownloadsScreen(viewModel: AppViewModel) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val dockClearance = LocalNavDockClearance.current
    var deleteTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var exportTarget by remember { mutableStateOf<DownloadItem?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { uri ->
        exportTarget?.let { viewModel.exportDownloadToUri(it, uri) }
        exportTarget = null
    }

    val active = remember(downloads) {
        downloads.filter { it.state != DownloadState.COMPLETED }.sortedByDescending { it.createdAt }
    }
    val completed = remember(downloads) {
        downloads.filter { it.state == DownloadState.COMPLETED }.sortedByDescending { it.createdAt }
    }
    val libraryBytes = remember(completed) {
        completed.sumOf { item ->
            File(item.filePath).length().takeIf { it > 0L } ?: item.downloaded
        }
    }
    val freeBytes = remember(downloads) { deviceFreeBytes() }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 1240.dp)
                .fillMaxSize(),
        ) {
            val columns = adaptiveColumnCount(
                availableWidthDp = (maxWidth - spacing.horizontal * 2f).value.toInt(),
                minItemWidthDp = 300,
                spacingDp = 16,
                maxColumns = 3,
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = spacing.padding(bottomExtra = dockClearance),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                Column {
                    Text("Downloads", color = colors.onBackground, style = titleStyle)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Videos saved in Reelweft for offline playback. Export a copy to Movies/Reelweft any time.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            if (downloads.isNotEmpty()) {
                item(key = "summary", span = { GridItemSpan(maxLineSpan) }, contentType = "summary") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${formatBytes(libraryBytes).ifBlank { "0 MB" }} saved · ${completed.size} ${if (completed.size == 1) "title" else "titles"} · ${formatBytes(freeBytes).ifBlank { "0 MB" }} free",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            if (downloads.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "state") {
                    EmptyState(
                        title = "No downloads yet",
                        body = "Open a title, pick a source, and tap download. Reelweft saves every source as an MP4 that plays offline.",
                        modifier = Modifier.padding(top = 36.dp),
                    )
                }
            }

            if (active.isNotEmpty()) {
                item(key = "active-title", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    Text("Active downloads", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                }
                items(active, key = { "active:${it.id}" }, contentType = { "download" }) { item ->
                    DownloadCard(
                        item = item,
                        modifier = Modifier.animateItem(),
                        onPause = { viewModel.pauseDownload(item) },
                        onResume = { viewModel.resumeDownload(item) },
                        onCancel = { viewModel.cancelDownload(item) },
                        onDelete = { deleteTarget = item },
                        onPlay = { viewModel.playDownloaded(item) },
                        onVlc = { viewModel.openDownloadInExternalPlayer(item) },
                        onExport = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                viewModel.exportDownload(item)
                            } else {
                                exportTarget = item
                                exportLauncher.launch(item.fileName)
                            }
                        },
                    )
                }
            }

            if (completed.isNotEmpty()) {
                item(key = "completed-title", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    Text("Offline library", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                }
                items(completed, key = { "done:${it.id}" }, contentType = { "download" }) { item ->
                    DownloadCard(
                        item = item,
                        modifier = Modifier.animateItem(),
                        onPause = { viewModel.pauseDownload(item) },
                        onResume = { viewModel.resumeDownload(item) },
                        onCancel = { viewModel.cancelDownload(item) },
                        onDelete = { deleteTarget = item },
                        onPlay = { viewModel.playDownloaded(item) },
                        onVlc = { viewModel.openDownloadInExternalPlayer(item) },
                        onExport = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                viewModel.exportDownload(item)
                            } else {
                                exportTarget = item
                                exportLauncher.launch(item.fileName)
                            }
                        },
                    )
                }
            }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this download?") },
            text = {
                Text("\"${target.title}\" will be removed from this device. This cannot be undone.")
            },
            confirmButton = {
                FocusTextButton(onClick = {
                    viewModel.deleteDownload(target)
                    deleteTarget = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                FocusTextButton(onClick = { deleteTarget = null }) {
                    Text("Keep")
                }
            },
        )
    }
}

@Composable
private fun DownloadCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit,
    onVlc: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val completed = item.state == DownloadState.COMPLETED
    val filePresent = remember(item.filePath, item.state) { File(item.filePath).isFile }
    val targetFraction = if (item.total != null && item.total > 0L) {
        (item.downloaded.toFloat() / item.total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(400),
        label = "download-fraction",
    )
    val posterModel = remember(item.posterUrl, context) {
        item.posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(220)
                .crossfade(Motion.Medium)
                .build()
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(96.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(colors.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (posterModel != null) {
                        AsyncImage(
                            model = posterModel,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = colors.secondaryContainer) {
                            Text(
                                item.quality,
                                color = colors.onSecondaryContainer,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                        if (item.subtitleUrl != null) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (item.subtitlePath != null && filePresent) "Subtitles saved" else "Subtitles",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        statusText(item),
                        color = if (item.state == DownloadState.FAILED) colors.error else colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            if (completed) {
                if (!filePresent) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "This file is missing from device storage.",
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    FocusTextButton(onClick = onDelete) { Text("Remove entry") }
                } else {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FocusButton(
                            onClick = onPlay,
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Play", fontWeight = FontWeight.Bold)
                        }
                        FocusOutlinedButton(
                            onClick = onVlc,
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("VLC", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FocusTextButton(onClick = onExport) { Text("Export") }
                        FocusTextButton(onClick = onDelete) { Text("Delete") }
                    }
                }
                return@Column
            }

            Spacer(Modifier.height(12.dp))
            if (item.state == DownloadState.QUEUED ||
                item.state == DownloadState.DOWNLOADING ||
                item.state == DownloadState.PAUSING
            ) {
                WavyProgressIndicator(
                    progress = when {
                        item.state == DownloadState.QUEUED -> null
                        item.total != null && item.total > 0L -> animatedFraction
                        else -> null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (item.state) {
                    DownloadState.QUEUED, DownloadState.DOWNLOADING -> {
                        FocusTextButton(onClick = onPause) { Text("Pause") }
                        FocusTextButton(onClick = onCancel) { Text("Cancel") }
                    }
                    DownloadState.PAUSING -> {
                        FocusTextButton(onClick = onCancel) { Text("Cancel") }
                    }
                    DownloadState.PAUSED, DownloadState.FAILED -> {
                        FocusTextButton(onClick = onDelete) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                        Spacer(Modifier.width(4.dp))
                        FocusButton(
                            onClick = onResume,
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Text(if (item.state == DownloadState.FAILED) "Retry" else "Resume")
                        }
                    }
                    DownloadState.COMPLETED -> Unit
                }
            }
        }
    }
}

private fun statusText(item: DownloadItem): String = when (item.state) {
    DownloadState.QUEUED -> "Waiting to start"
    DownloadState.DOWNLOADING -> {
        val percent = item.total?.takeIf { it > 0L }?.let {
            ((item.downloaded * 100L) / it).coerceIn(0L, 100L).toInt()
        }
        val downloaded = formatBytes(item.downloaded).ifBlank { "0 MB" }
        val size = if (item.total != null && item.total > 0L) {
            "$downloaded of ${formatBytes(item.total)} · $percent%"
        } else {
            "$downloaded downloaded"
        }
        val speed = if (item.bytesPerSecond >= 1.0) {
            " · " + String.format(Locale.US, "%.1f MB/s", item.bytesPerSecond / (1024.0 * 1024.0))
        } else {
            ""
        }
        val eta = if (item.bytesPerSecond > 1.0 && item.total != null && item.total > item.downloaded) {
            val seconds = ((item.total - item.downloaded) / item.bytesPerSecond).toLong()
            " · ${formatEta(seconds)} left"
        } else {
            ""
        }
        "$size$speed$eta"
    }
    DownloadState.PAUSING -> "Pausing…"
    DownloadState.PAUSED -> "Paused at ${formatBytes(item.downloaded).ifBlank { "0 MB" }}"
    DownloadState.FAILED -> item.error ?: "Download failed"
    DownloadState.COMPLETED -> {
        val subtitle = if (item.subtitlePath != null) " · subtitles saved" else ""
        "${formatBytes(item.downloaded).ifBlank { "0 MB" }} · Saved offline$subtitle"
    }
}

private fun formatEta(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${secs}s"
        else -> "${secs}s"
    }
}

private fun deviceFreeBytes(): Long {
    return runCatching {
        val dir = File("/data")
        dir.usableSpace
    }.getOrDefault(0L)
}
