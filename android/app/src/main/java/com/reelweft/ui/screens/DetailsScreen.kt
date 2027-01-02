package com.reelweft.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.reelweft.data.MediaDetails
import com.reelweft.data.Release
import com.reelweft.data.SubtitleOption
import com.reelweft.data.toCatalogItem
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.DetailsUi
import com.reelweft.ui.Motion
import com.reelweft.ui.PendingPlayback
import com.reelweft.ui.WidthSize
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.components.DetailsLoadingSkeleton
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusFilledTonalButton
import com.reelweft.ui.components.FocusFilledTonalIconButton
import com.reelweft.ui.components.FocusFilterChip
import com.reelweft.ui.components.FocusOutlinedButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.formatBytes
import com.reelweft.ui.rememberWindowLayout

@Composable
fun DetailsScreen(viewModel: AppViewModel) {
    val state by viewModel.details.collectAsStateWithLifecycle()
    val pending by viewModel.pendingPlayback.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            val loaded = state.details
            when {
                state.loading -> DetailsLoadingSkeleton()
                state.error != null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    ErrorState(state.error!!, onRetry = { state.item?.let(viewModel::openDetails) })
                }
                loaded != null -> DetailsContent(state, loaded, viewModel)
            }
        }
        AnimatedVisibility(
            visible = state.details != null,
            enter = slideInVertically(tween(Motion.Medium)) { it / 2 } + fadeIn(tween(Motion.Medium)),
            exit = slideOutVertically(tween(Motion.Fast)) { it / 2 } + fadeOut(tween(Motion.Fast)),
        ) {
            Surface(color = colors.surfaceContainer, tonalElevation = 0.dp) {
                Column {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val release = state.releases.getOrNull(state.selectedRelease)
                        Row(
                            modifier = Modifier
                                .widthIn(max = 1280.dp)
                                .fillMaxWidth()
                                .padding(horizontal = spacing.horizontal, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FocusFilledTonalIconButton(
                                onClick = viewModel::downloadSelectedRelease,
                                enabled = release != null && !state.resolving && !state.batchBusy,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Download for offline")
                            }
                            FocusButton(
                                onClick = viewModel::playSelectedRelease,
                                enabled = release != null && !state.resolving,
                                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                                shape = MaterialTheme.shapes.extraLarge,
                            ) {
                                AnimatedContent(
                                    targetState = state.resolving,
                                    transitionSpec = {
                                        fadeIn(tween(Motion.Fast)) togetherWith fadeOut(tween(Motion.Fast))
                                    },
                                    label = "play-preparing",
                                ) { resolving ->
                                    if (resolving) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(
                                                color = colors.onPrimary,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                "Preparing stream…",
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (release != null) "Play · ${release.displayQuality}" else "Choose a source",
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pending?.let { PendingPlaybackSheet(it, viewModel) }
}

@Composable
private fun DetailsContent(state: DetailsUi, loaded: MediaDetails, viewModel: AppViewModel) {
    val layout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()
    val expanded = layout.widthSize == WidthSize.Expanded
    val compact = layout.widthSize == WidthSize.Compact
    // In a narrow split-pane (840-1039dp) the 160dp poster plus two action
    // buttons would squeeze the title to a sliver, so use the stacked header.
    val compactHeader = compact || (expanded && layout.widthDp < 1040)
    val gap = spacing.section / 2f
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (expanded) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1280.dp)
                    .fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = spacing.horizontal,
                        end = gap,
                        top = spacing.top / 2f,
                        bottom = spacing.bottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.section),
                ) {
                    detailsHeaderItems(state, loaded, viewModel, wide = true, compact = compactHeader, showBack = true)
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = gap,
                        end = spacing.horizontal,
                        top = spacing.top / 2f,
                        bottom = spacing.bottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.section),
                ) {
                    detailsEpisodeItems(state, loaded, viewModel)
                    detailsSourceItems(state, loaded, viewModel)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = if (compact) 820.dp else 920.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = spacing.horizontal,
                    end = spacing.horizontal,
                    top = spacing.top / 2f,
                    bottom = spacing.bottom,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.section),
            ) {
                detailsHeaderItems(state, loaded, viewModel, wide = false, compact = compact, showBack = true)
                detailsEpisodeItems(state, loaded, viewModel)
                detailsSourceItems(state, loaded, viewModel)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.detailsHeaderItems(
    state: DetailsUi,
    loaded: MediaDetails,
    viewModel: AppViewModel,
    wide: Boolean,
    compact: Boolean,
    showBack: Boolean,
) {
    if (showBack) {
        item(key = "back", contentType = "action") {
            val colors = MaterialTheme.colorScheme
            FocusSurface(
                onClick = { viewModel.selectTab(viewModel.activeTab.value) },
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                pressedScale = 0.9f,
                focusedScale = 1.08f,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.onSurface,
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
        }
    }
    item(key = "title", contentType = "header") {
        val colors = MaterialTheme.colorScheme
        val posterWidth = when {
            compact -> 108.dp
            wide -> 160.dp
            else -> 124.dp
        }
        val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
        val saved = watchlist.any { it.provider == loaded.id.provider && it.mediaId == loaded.id.value }
        Row(
            Modifier.fillMaxWidth(),
        ) {
            AsyncImage(
                model = loaded.posterUrl,
                contentDescription = loaded.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(posterWidth)
                    .height(posterWidth * 1.5f)
                    .clip(MaterialTheme.shapes.large)
                    .background(colors.surfaceVariant),
            )
            Spacer(Modifier.width(if (compact) 14.dp else 18.dp))
            Column(Modifier.weight(1f)) {
                if (!compact) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            loaded.title,
                            color = colors.onSurface,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        FocusSurface(
                            onClick = { viewModel.openTitleActions(loaded.toCatalogItem()) },
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                            pressedScale = 0.9f,
                            focusedScale = 1.08f,
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "More actions for ${loaded.title}",
                                modifier = Modifier.padding(10.dp).size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        FocusSurface(
                            onClick = { viewModel.toggleWatchlist(loaded) },
                            shape = CircleShape,
                            color = if (saved) colors.primaryContainer else colors.surfaceContainerHigh,
                            contentColor = if (saved) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            pressedScale = 0.9f,
                            focusedScale = 1.08f,
                        ) {
                            Icon(
                                if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (saved) "Remove from Watchlist" else "Add to Watchlist",
                                modifier = Modifier.padding(10.dp).size(22.dp),
                            )
                        }
                    }
                } else {
                    Text(
                        loaded.title,
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FocusSurface(
                            onClick = { viewModel.openTitleActions(loaded.toCatalogItem()) },
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                            pressedScale = 0.9f,
                            focusedScale = 1.08f,
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "More actions for ${loaded.title}",
                                modifier = Modifier.padding(9.dp).size(20.dp),
                            )
                        }
                        FocusSurface(
                            onClick = { viewModel.toggleWatchlist(loaded) },
                            shape = CircleShape,
                            color = if (saved) colors.primaryContainer else colors.surfaceContainerHigh,
                            contentColor = if (saved) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            pressedScale = 0.9f,
                            focusedScale = 1.08f,
                        ) {
                            Icon(
                                if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (saved) "Remove from Watchlist" else "Add to Watchlist",
                                modifier = Modifier.padding(9.dp).size(20.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val meta = listOfNotNull(
                    loaded.year,
                    if (loaded.isSeries) "Series" else "Movie",
                    loaded.duration,
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                if (!loaded.imdbRating.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = CircleShape, color = colors.tertiaryContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.onTertiaryContainer, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(loaded.imdbRating, color = colors.onTertiaryContainer, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("  IMDb", color = colors.onTertiaryContainer, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (loaded.genres.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(loaded.genres.joinToString(" · "), color = colors.primary, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (!loaded.description.isNullOrBlank()) {
        item(key = "description", contentType = "text") {
            Text(loaded.description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun LazyListScope.detailsEpisodeItems(
    state: DetailsUi,
    loaded: MediaDetails,
    viewModel: AppViewModel,
) {
    if (!loaded.isSeries || loaded.seasons.isEmpty()) return
    item(key = "episodes", contentType = "episodes") {
        val colors = MaterialTheme.colorScheme
        val season = loaded.seasons.getOrNull(state.seasonIndex)
        Column {
            Text("Episodes", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(loaded.seasons) { index, item ->
                    SeasonChip("Season ${item.number}", index == state.seasonIndex) { viewModel.selectSeason(index) }
                }
            }
            if (season != null && season.episodes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                if (state.selectingEpisodes) {
                    Text(
                        "Select episodes to download",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(season.episodes) { _, episode ->
                            SeasonChip(
                                label = "E${episode.number}",
                                selected = episode.number in state.selectedEpisodes,
                                onClick = { viewModel.toggleEpisodeSelected(episode.number) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FocusTextButton(onClick = viewModel::selectAllEpisodes) {
                            Text("Select all")
                        }
                        FocusTextButton(onClick = viewModel::clearEpisodeSelection) {
                            Text("Clear")
                        }
                        FocusTextButton(onClick = viewModel::cancelEpisodeSelection) {
                            Text("Cancel")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    FocusButton(
                        onClick = viewModel::downloadSelectedEpisodes,
                        enabled = state.selectedEpisodes.isNotEmpty() && !state.batchBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        val count = state.selectedEpisodes.size
                        Text(
                            if (count == 0) "Select episodes above" else "Download $count selected",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(season.episodes) { index, episode ->
                            SeasonChip("E${episode.number}", index == state.episodeIndex) { viewModel.selectEpisode(index) }
                        }
                    }
                    val current = season.episodes.getOrNull(state.episodeIndex)
                    if (current != null && !current.title.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(current.title, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FocusOutlinedButton(
                            onClick = viewModel::startEpisodeSelection,
                            enabled = !state.batchBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Text(
                                "Select episodes",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FocusOutlinedButton(
                            onClick = viewModel::downloadCurrentSeason,
                            enabled = !state.batchBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "Download season",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FocusOutlinedButton(
                            onClick = viewModel::downloadAllSeasons,
                            enabled = !state.batchBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "All seasons",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FocusOutlinedButton(
                            onClick = viewModel::downloadRemainingEpisodes,
                            enabled = !state.batchBusy,
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "Remaining eps",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val selectedSource = state.releases.getOrNull(state.selectedRelease)
                    val sizeLabel = formatBytes(selectedSource?.sizeBytes)
                    if (sizeLabel.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Estimated ${sizeLabel} per episode at ${selectedSource?.displayQuality ?: "current"} quality. Low storage is checked before a batch starts.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (state.batchBusy) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            state.batchProgress ?: "Preparing downloads…",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.detailsSourceItems(
    state: DetailsUi,
    loaded: MediaDetails,
    viewModel: AppViewModel,
) {
    item(key = "sources-header", contentType = "header") {
        val colors = MaterialTheme.colorScheme
        Column {
            Text("Sources", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text("Pick a source to play, download, or open in another app.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
    when {
        state.releasesLoading -> item(key = "sources-loading", contentType = "state") {
            Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 4.dp)
            }
        }
        state.releasesError != null -> item(key = "sources-error", contentType = "state") {
            ErrorState(state.releasesError!!, onRetry = viewModel::refreshReleases)
        }
        state.releases.isEmpty() -> item(key = "sources-empty", contentType = "state") {
            Text(
                "No sources found for this selection.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        else -> itemsIndexed(
            items = state.releases,
            key = { index, release -> "${release.filename}:$index" },
            contentType = { _, _ -> "source" },
        ) { index, release ->
            ReleaseRow(
                release = release,
                selected = index == state.selectedRelease,
                onClick = { viewModel.selectRelease(index) },
            )
        }
    }
}

@Composable
private fun SeasonChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusFilterChip(selected = selected, onClick = onClick, label = label)
}

@Composable
private fun ReleaseRow(release: Release, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        animationSpec = tween(Motion.Medium),
        label = "release-container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryContainer else colors.onSurface,
        animationSpec = tween(Motion.Medium),
        label = "release-content",
    )
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
        pressedScale = 0.985f,
        focusedScale = 1.015f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = colors.primary,
                    unselectedColor = colors.outline,
                ),
            )
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (selected) colors.primary else colors.tertiaryContainer,
                    ) {
                        Text(
                            release.displayQuality,
                            color = if (selected) colors.onPrimary else colors.onTertiaryContainer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        release.mirrors.firstOrNull()?.label ?: release.provider,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    release.filename,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val extras = listOfNotNull(
                    release.language,
                    release.codec,
                    formatBytes(release.sizeBytes).takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (extras.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(extras, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingPlaybackSheet(pending: PendingPlayback, viewModel: AppViewModel) {
    val colors = MaterialTheme.colorScheme
    val narrow = rememberWindowLayout().widthDp < 420
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = viewModel::cancelPendingPlayback,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            ) {
                Text("Ready to play", color = colors.onSurface, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(pending.title, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.secondaryContainer) {
                        Text(
                            pending.release.displayQuality,
                            color = colors.onSecondaryContainer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(pending.filename, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(18.dp))
                Text("Subtitles", color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Column {
                    CaptionChoice("Off", selected = pending.selectedCaption == -1) { viewModel.chooseCaption(-1) }
                    pending.captions.forEachIndexed { index, caption ->
                        CaptionChoice(caption.name, selected = pending.selectedCaption == index) { viewModel.chooseCaption(index) }
                    }
                    if (pending.captions.isEmpty()) {
                        Text(
                            if (pending.release.provider == "netmirror") {
                                "Subtitle tracks are built into this stream when available."
                            } else {
                                "No subtitles were found for this source."
                            },
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (narrow) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FocusOutlinedButton(
                            onClick = viewModel::openInExternalPlayer,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Another app", maxLines = 1)
                        }
                        FocusFilledTonalButton(
                            onClick = viewModel::downloadPendingPlayback,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download", maxLines = 1)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FocusOutlinedButton(
                            onClick = viewModel::openInExternalPlayer,
                            modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Another app", maxLines = 1)
                        }
                        FocusFilledTonalButton(
                            onClick = viewModel::downloadPendingPlayback,
                            modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download", maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                FocusButton(
                    onClick = viewModel::confirmPlayback,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CaptionChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        contentColor = colors.onSurface,
        pressedScale = 0.985f,
        focusedScale = 1.01f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = colors.primary, unselectedColor = colors.outline),
            )
            Spacer(Modifier.width(10.dp))
            Text(label, color = if (selected) colors.onSurface else colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
