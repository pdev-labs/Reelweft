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
import com.reelweft.ui.components.DetailsLoadingSkeleton
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.formatBytes
import com.reelweft.ui.rememberWidthSize

@Composable
fun DetailsScreen(viewModel: AppViewModel) {
    val state by viewModel.details.collectAsStateWithLifecycle()
    val pending by viewModel.pendingPlayback.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme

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
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalIconButton(
                                onClick = viewModel::downloadSelectedRelease,
                                enabled = release != null && !state.resolving,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Download for offline")
                            }
                            Button(
                                onClick = viewModel::playSelectedRelease,
                                enabled = release != null && !state.resolving,
                                modifier = Modifier.weight(1f).height(56.dp),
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
                                            Text("Preparing stream…", style = MaterialTheme.typography.titleMedium)
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (release != null) "Play · ${release.displayQuality}" else "Choose a source",
                                                style = MaterialTheme.typography.titleMedium,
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
    val widthSize = rememberWidthSize()
    val expanded = widthSize == WidthSize.Expanded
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
                    contentPadding = PaddingValues(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    detailsHeaderItems(state, loaded, viewModel, wide = true, showBack = true)
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(start = 12.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    detailsEpisodeItems(state, loaded, viewModel)
                    detailsSourceItems(state, loaded, viewModel)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                detailsHeaderItems(state, loaded, viewModel, wide = false, showBack = true)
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
    showBack: Boolean,
) {
    if (showBack) {
        item(key = "back", contentType = "action") {
            val colors = MaterialTheme.colorScheme
            Surface(
                onClick = { viewModel.selectTab(viewModel.activeTab.value) },
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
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
        val posterWidth = if (wide) 160.dp else 124.dp
        val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
        val saved = watchlist.any { it.provider == loaded.id.provider && it.mediaId == loaded.id.value }
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {},
                    onLongClickLabel = "Title actions",
                    onLongClick = { viewModel.openTitleActions(loaded.toCatalogItem()) },
                ),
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
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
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
                    Surface(
                        onClick = { viewModel.openTitleActions(loaded.toCatalogItem()) },
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "More actions for ${loaded.title}",
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { viewModel.toggleWatchlist(loaded) },
                        shape = CircleShape,
                        color = if (saved) colors.primaryContainer else colors.surfaceContainerHigh,
                        contentColor = if (saved) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    ) {
                        Icon(
                            if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (saved) "Remove from Watchlist" else "Add to Watchlist",
                            modifier = Modifier.padding(10.dp).size(22.dp),
                        )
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
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = MaterialTheme.shapes.large,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.secondaryContainer,
            selectedLabelColor = colors.onSecondaryContainer,
            containerColor = colors.surfaceContainerLow,
            labelColor = colors.onSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color.Transparent,
            selectedBorderColor = Color.Transparent,
        ),
    )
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
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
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
                Column(Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState())) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = viewModel::openInExternalPlayer,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Another app", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = viewModel::downloadPendingPlayback,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::confirmPlayback,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.large,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = 2.dp),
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
