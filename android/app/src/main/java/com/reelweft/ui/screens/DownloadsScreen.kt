package com.reelweft.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.reelweft.download.DownloadItem
import com.reelweft.download.DownloadSeasonGroup
import com.reelweft.download.DownloadState
import com.reelweft.download.DownloadTitleGroup
import com.reelweft.download.groupDownloadsByTitle
import com.reelweft.data.shouldResumeWatch
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusFilterChip
import com.reelweft.ui.components.FocusFilledTonalButton
import com.reelweft.ui.components.FocusIconButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.MoveToTopButton
import com.reelweft.ui.components.WavyProgressIndicator
import com.reelweft.ui.components.formatBytes
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class DownloadSortOption(val label: String) {
    NEWEST("Newest"),
    TITLE("Title"),
    SIZE("Size"),
    ACTIVE("Active first"),
}

@Composable
fun DownloadsScreen(viewModel: AppViewModel) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    var selectedTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var exportTarget by remember { mutableStateOf<DownloadItem?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { uri ->
        exportTarget?.let { viewModel.exportDownloadToUri(it, uri) }
        exportTarget = null
    }

    val groups = remember(downloads) { groupDownloadsByTitle(downloads) }
    val completed = remember(downloads) {
        downloads.filter { it.state == DownloadState.COMPLETED }.sortedByDescending { it.createdAt }
    }
    val completedGroups = remember(completed) { groupDownloadsByTitle(completed) }
    val libraryBytes = remember(completed) {
        completed.sumOf { item ->
            File(item.filePath).length().takeIf { it > 0L } ?: item.downloaded
        }
    }
    val freeBytes = remember(downloads) { deviceFreeBytes() }
    val selectedGroup = groups.firstOrNull { it.title == selectedTitle }

    LaunchedEffect(selectedTitle, groups) {
        if (selectedTitle != null && selectedGroup == null) {
            selectedTitle = null
        }
    }
    BackHandler(enabled = selectedGroup != null && activeTab == HomeTab.DOWNLOADS) {
        selectedTitle = null
    }

    val exportDownload: (DownloadItem) -> Unit = { item ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.exportDownload(item)
        } else {
            exportTarget = item
            exportLauncher.launch(item.fileName)
        }
    }

    if (selectedGroup != null) {
        DownloadTitleDetailScreen(
            group = selectedGroup,
            viewModel = viewModel,
            onBack = { selectedTitle = null },
            onExport = exportDownload,
        )
    } else {
        DownloadsIndexScreen(
            downloads = downloads,
            groups = groups,
            completed = completed,
            completedTitleCount = completedGroups.size,
            libraryBytes = libraryBytes,
            freeBytes = freeBytes,
            onOpenTitle = { selectedTitle = it },
            onExport = exportDownload,
            onPauseAll = viewModel::pauseAllDownloads,
            onResumeAll = viewModel::resumeAllDownloads,
            onRetryFailed = viewModel::retryFailedDownloads,
        )
    }
}

@Composable
private fun DownloadsIndexScreen(
    downloads: List<DownloadItem>,
    groups: List<DownloadTitleGroup>,
    completed: List<DownloadItem>,
    completedTitleCount: Int,
    libraryBytes: Long,
    freeBytes: Long,
    onOpenTitle: (String) -> Unit,
    onExport: (DownloadItem) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryFailed: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(DownloadSortOption.NEWEST.name) }
    val selectedSort = remember(sortMode) {
        DownloadSortOption.entries.firstOrNull { it.name == sortMode } ?: DownloadSortOption.NEWEST
    }
    val visibleGroups = remember(groups, query, selectedSort) {
        val clean = query.trim().lowercase()
        val filtered = if (clean.isEmpty()) {
            groups
        } else {
            groups.filter { group ->
                group.title.lowercase().contains(clean) ||
                    group.items.any { item ->
                        item.episodeTitle?.lowercase()?.contains(clean) == true ||
                            item.fileName.lowercase().contains(clean)
                    }
            }
        }
        when (selectedSort) {
            DownloadSortOption.NEWEST -> filtered
            DownloadSortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
            DownloadSortOption.SIZE -> filtered.sortedByDescending { group ->
                group.items.sumOf { item ->
                    File(item.filePath).length().takeIf { it > 0L } ?: item.downloaded
                }
            }
            DownloadSortOption.ACTIVE -> filtered.sortedWith(
                compareByDescending<DownloadTitleGroup> { it.activeCount > 0 }
                    .thenByDescending { group ->
                        group.seasons.flatMap { it.items }.maxOfOrNull { it.createdAt } ?: 0L
                    },
            )
        }
    }
    val activeCount = remember(downloads) {
        downloads.count {
            it.state == DownloadState.QUEUED ||
                it.state == DownloadState.DOWNLOADING ||
                it.state == DownloadState.PAUSING
        }
    }
    val pausedCount = remember(downloads) { downloads.count { it.state == DownloadState.PAUSED } }
    val failedCount = remember(downloads) { downloads.count { it.state == DownloadState.FAILED } }
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val dockClearance = LocalNavDockClearance.current
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val showMoveToTop by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 4 ||
                (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset > 480)
        }
    }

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
                state = gridState,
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
                            "Your downloaded titles. Tap a title to open its seasons and episodes, or export a copy to Movies/Reelweft any time.",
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
                                    "${formatBytes(libraryBytes).ifBlank { "0 MB" }} saved · ${completed.size} ${if (completed.size == 1) "video" else "videos"} in $completedTitleCount ${if (completedTitleCount == 1) "title" else "titles"} · ${formatBytes(freeBytes).ifBlank { "0 MB" }} free",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (downloads.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "state") {
                        EmptyState(
                            title = "No downloads yet",
                            body = "Open a title, pick a source, and tap download. Episodes are grouped by show and season, and every source is saved as an MP4 that plays offline.",
                            modifier = Modifier.padding(top = 36.dp),
                        )
                    }
                } else {
                    item(key = "download-controls", span = { GridItemSpan(maxLineSpan) }, contentType = "controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Search your downloads") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.extraLarge,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                    )
                                },
                                trailingIcon = if (query.isNotEmpty()) {
                                    {
                                        FocusIconButton(onClick = { query = "" }) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Clear download search",
                                                tint = colors.onSurfaceVariant,
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = colors.surfaceContainerHighest,
                                    unfocusedContainerColor = colors.surfaceContainerHigh,
                                    disabledContainerColor = colors.surfaceContainerLow,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent,
                                    cursorColor = colors.primary,
                                    focusedTextColor = colors.onSurface,
                                    unfocusedTextColor = colors.onSurface,
                                    focusedPlaceholderColor = colors.onSurfaceVariant,
                                    unfocusedPlaceholderColor = colors.onSurfaceVariant,
                                ),
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                lazyRowItems(DownloadSortOption.entries) { option ->
                                    FocusFilterChip(
                                        selected = selectedSort == option,
                                        onClick = { sortMode = option.name },
                                        label = option.label,
                                    )
                                }
                            }
                            if (activeCount > 0 || pausedCount > 0 || failedCount > 0) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (activeCount > 0) {
                                        item {
                                            FocusOutlinedButton(
                                                onClick = onPauseAll,
                                                modifier = Modifier.heightIn(min = 42.dp),
                                            ) { Text("Pause all ($activeCount)") }
                                        }
                                    }
                                    if (pausedCount > 0) {
                                        item {
                                            FocusOutlinedButton(
                                                onClick = onResumeAll,
                                                modifier = Modifier.heightIn(min = 42.dp),
                                            ) { Text("Resume all ($pausedCount)") }
                                        }
                                    }
                                    if (failedCount > 0) {
                                        item {
                                            FocusOutlinedButton(
                                                onClick = onRetryFailed,
                                                modifier = Modifier.heightIn(min = 42.dp),
                                            ) { Text("Retry failed ($failedCount)") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "titles-heading", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                        Text(
                            if (query.isBlank()) {
                                "Your titles (${visibleGroups.size})"
                            } else {
                                "${visibleGroups.size} ${if (visibleGroups.size == 1) "title" else "titles"} match \"${query.trim()}\""
                            },
                            color = colors.onSurface,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    if (visibleGroups.isEmpty()) {
                        item(key = "filtered-empty", span = { GridItemSpan(maxLineSpan) }, contentType = "state") {
                            Column {
                                Text(
                                    "No downloads match your search",
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Try a different title or clear the search.",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(Modifier.height(10.dp))
                                FocusOutlinedButton(onClick = { query = "" }) {
                                    Text("Clear search")
                                }
                            }
                        }
                    }
                    items(
                        visibleGroups,
                        key = { group -> "title:${group.title}" },
                        contentType = { "title-card" },
                    ) { group ->
                        DownloadTitleCard(
                            group = group,
                            onClick = { onOpenTitle(group.title) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
        MoveToTopButton(
            visible = showMoveToTop && groups.isNotEmpty(),
            onClick = { scope.launch { gridState.animateScrollToItem(0) } },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = spacing.horizontal,
                    bottom = if (dockClearance != 0.dp) dockClearance + 12.dp else spacing.bottom,
                ),
        )
    }
}

@Composable
private fun DownloadTitleDetailScreen(
    group: DownloadTitleGroup,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onExport: (DownloadItem) -> Unit,
) {
    val spacing = rememberAdaptiveSpacing()
    val dockClearance = LocalNavDockClearance.current
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val hasResume = remember(watchHistory, group) {
        group.items.any { item ->
            if (item.state != DownloadState.COMPLETED) return@any false
            val entry = watchHistory.firstOrNull { it.offlineDownloadId == item.id } ?: return@any false
            shouldResumeWatch(entry.positionMs, entry.durationMs, entry.completed)
        }
    }
    val allIds = remember(group) { group.items.map { it.id }.toSet() }
    LaunchedEffect(group.title, allIds) {
        selectedIds = selectedIds.intersect(allIds)
        if (selecting && allIds.isEmpty()) selecting = false
    }
    val showMoveToTop by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 4 ||
                (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset > 480)
        }
    }
    LaunchedEffect(group.title) {
        gridState.scrollToItem(0)
    }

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
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = spacing.padding(bottomExtra = dockClearance),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(
                    key = "detail-header",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header",
                ) {
                    DownloadTitleDetailHeader(
                        group = group,
                        onBack = onBack,
                        selecting = selecting,
                        selectedCount = selectedIds.size,
                        playAllLabel = if (hasResume) "Resume next" else "Play all",
                        onPlayAll = { viewModel.playDownloadedGroup(group.title) },
                        onStartSelect = {
                            selecting = true
                            selectedIds = emptySet()
                        },
                        onCancelSelect = {
                            selecting = false
                            selectedIds = emptySet()
                        },
                        onSelectAll = { selectedIds = allIds },
                        onClearSelection = { selectedIds = emptySet() },
                        onDeleteSelected = {
                            val items = group.items.filter { it.id in selectedIds }
                            if (items.isNotEmpty()) {
                                viewModel.deleteDownloads(items)
                            }
                            selecting = false
                            selectedIds = emptySet()
                        },
                    )
                }
                group.seasons.forEach { seasonGroup ->
                    item(
                        key = "season:${group.title}:${seasonGroup.seasonNumber ?: "videos"}",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "season",
                    ) {
                        DownloadSeasonCard(
                            seasonGroup = seasonGroup,
                            viewModel = viewModel,
                            onExport = onExport,
                            selectionMode = selecting,
                            selectedIds = selectedIds,
                            onToggleItem = { id ->
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            },
                            onToggleSeason = { items ->
                                val ids = items.map { it.id }.toSet()
                                selectedIds = if (ids.isNotEmpty() && ids.all { it in selectedIds }) {
                                    selectedIds - ids
                                } else {
                                    selectedIds + ids
                                }
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
        MoveToTopButton(
            visible = showMoveToTop,
            onClick = { scope.launch { gridState.animateScrollToItem(0) } },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = spacing.horizontal,
                    bottom = if (dockClearance != 0.dp) dockClearance + 12.dp else spacing.bottom,
                ),
        )
    }
}

@Composable
private fun DownloadTitleDetailHeader(
    group: DownloadTitleGroup,
    onBack: () -> Unit,
    selecting: Boolean,
    selectedCount: Int,
    playAllLabel: String,
    onPlayAll: () -> Unit,
    onStartSelect: () -> Unit,
    onCancelSelect: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val posterModel = remember(group.posterUrl, context) {
        group.posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(360)
                .crossfade(Motion.Medium)
                .build()
        }
    }
    val activeLabel = titleGroupActiveLabel(group)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FocusSurface(
                onClick = onBack,
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                pressedScale = 0.9f,
                focusedScale = 1.08f,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to downloads",
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "Downloads",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(138.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (posterModel != null) {
                    AsyncImage(
                        model = posterModel,
                        contentDescription = group.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.title,
                    color = colors.onBackground,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    titleGroupSubtitle(group),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (activeLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        activeLabel,
                        color = colors.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (selecting) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "$selectedCount selected",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                FocusTextButton(onClick = onSelectAll) { Text("Select all") }
                FocusTextButton(onClick = onClearSelection) { Text("Clear") }
                FocusTextButton(onClick = onCancelSelect) { Text("Cancel") }
            }
            Spacer(Modifier.height(6.dp))
            FocusButton(
                onClick = onDeleteSelected,
                enabled = selectedCount > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (selectedCount == 0) "Select episodes to delete" else "Delete $selectedCount selected",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusButton(
                    onClick = onPlayAll,
                    enabled = group.completedCount > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(playAllLabel, fontWeight = FontWeight.SemiBold)
                }
                FocusOutlinedButton(
                    onClick = onStartSelect,
                    enabled = group.itemCount > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Select", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DownloadTitleCard(
    group: DownloadTitleGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val posterModel = remember(group.posterUrl, context) {
        group.posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(280)
                .crossfade(Motion.Medium)
                .build()
        }
    }
    val workingItems = remember(group) {
        group.items.filter {
            it.state == DownloadState.QUEUED ||
                it.state == DownloadState.DOWNLOADING ||
                it.state == DownloadState.PAUSING
        }
    }
    val progress: Float? = remember(workingItems) {
        val known = workingItems.filter { it.total != null && it.total > 0L }
        if (known.isEmpty()) {
            null
        } else {
            val downloaded = known.sumOf { it.downloaded.coerceAtLeast(0L) }
            val total = known.sumOf { it.total ?: 0L }
            if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
        }
    }
    val activeLabel = titleGroupActiveLabel(group)
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(84.dp)
                    .height(118.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (posterModel != null) {
                    AsyncImage(
                        model = posterModel,
                        contentDescription = group.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    titleGroupSubtitle(group),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (activeLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        activeLabel,
                        color = colors.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (workingItems.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        WavyProgressIndicator(
                            progress = progress,
                            modifier = Modifier.fillMaxWidth(),
                            height = 14.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = "Open ${group.title}",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DownloadSeasonCard(
    seasonGroup: DownloadSeasonGroup,
    viewModel: AppViewModel,
    onExport: (DownloadItem) -> Unit,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    onToggleItem: (String) -> Unit,
    onToggleSeason: (List<DownloadItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val seasonNumber = seasonGroup.seasonNumber
    val heading = when {
        seasonNumber != null -> "Season $seasonNumber"
        seasonGroup.items.size == 1 -> "Movie"
        else -> "Videos"
    }
    val baseCount = if (seasonNumber != null) {
        "${seasonGroup.items.size} ${if (seasonGroup.items.size == 1) "episode" else "episodes"}"
    } else {
        "${seasonGroup.items.size} ${if (seasonGroup.items.size == 1) "video" else "videos"}"
    }
    val activeCount = seasonGroup.items.count { it.state != DownloadState.COMPLETED }
    val countLabel = if (activeCount > 0) "$baseCount · $activeCount active" else baseCount
    val allSeasonSelected = seasonGroup.items.isNotEmpty() && seasonGroup.items.all { it.id in selectedIds }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    Checkbox(
                        checked = allSeasonSelected,
                        onCheckedChange = { onToggleSeason(seasonGroup.items) },
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Surface(shape = CircleShape, color = colors.secondaryContainer) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.padding(9.dp).size(20.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        heading,
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        countLabel,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            seasonGroup.items.forEachIndexed { index, item ->
                if (index > 0) Spacer(Modifier.height(10.dp))
                DownloadCard(
                    item = item,
                    containerColor = colors.surfaceContainer,
                    selectionMode = selectionMode,
                    selected = item.id in selectedIds,
                    onToggleSelected = { onToggleItem(item.id) },
                    onPause = { viewModel.pauseDownload(item) },
                    onResume = { viewModel.resumeDownload(item) },
                    onCancel = { viewModel.cancelDownload(item) },
                    onDelete = { viewModel.deleteDownload(item) },
                    onPlay = { viewModel.playDownloaded(item) },
                    onVlc = { viewModel.openDownloadInExternalPlayer(item) },
                    onExport = { onExport(item) },
                )
            }
        }
    }
}

private fun titleGroupSubtitle(group: DownloadTitleGroup): String {
    val seasonNumbers = group.seasonNumbers
    return if (seasonNumbers.isNotEmpty()) {
        val episodes = "${group.itemCount} ${if (group.itemCount == 1) "episode" else "episodes"}"
        val seasons = "${seasonNumbers.size} ${if (seasonNumbers.size == 1) "season" else "seasons"}"
        "$episodes · $seasons"
    } else if (group.itemCount == 1) {
        "1 video"
    } else {
        "${group.itemCount} videos"
    }
}

private fun titleGroupActiveLabel(group: DownloadTitleGroup): String? {
    if (group.activeCount == 0) return null
    val working = group.items.any {
        it.state == DownloadState.QUEUED ||
            it.state == DownloadState.DOWNLOADING ||
            it.state == DownloadState.PAUSING
    }
    val prefix = if (working) {
        "${group.activeCount} active"
    } else {
        "${group.activeCount} unfinished"
    }
    return if (group.completedCount > 0) "$prefix · ${group.completedCount} saved" else prefix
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
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelected: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val completed = item.state == DownloadState.COMPLETED
    val episodeLabel = remember(item.seasonNumber, item.episodeNumber, item.episodeTitle) {
        val season = item.seasonNumber
        val episode = item.episodeNumber
        if (season != null && episode != null) {
            listOfNotNull(
                "S$season E$episode",
                item.episodeTitle?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
        } else {
            null
        }
    }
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
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                if (selectionMode && onToggleSelected != null) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onToggleSelected() },
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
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
                    if (episodeLabel != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            episodeLabel,
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
