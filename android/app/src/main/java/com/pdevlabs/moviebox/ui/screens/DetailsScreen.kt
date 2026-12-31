package com.pdevlabs.moviebox.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.pdevlabs.moviebox.data.Episode
import com.pdevlabs.moviebox.data.MediaDetails
import com.pdevlabs.moviebox.data.Release
import com.pdevlabs.moviebox.ui.AppViewModel
import com.pdevlabs.moviebox.ui.DetailsUi
import com.pdevlabs.moviebox.ui.PendingPlayback
import com.pdevlabs.moviebox.ui.components.ErrorState
import com.pdevlabs.moviebox.ui.components.LoadingState
import com.pdevlabs.moviebox.ui.components.formatBytes
import com.pdevlabs.moviebox.ui.theme.Amber
import com.pdevlabs.moviebox.ui.theme.InkCard
import com.pdevlabs.moviebox.ui.theme.InkRaised
import com.pdevlabs.moviebox.ui.theme.Mist
import com.pdevlabs.moviebox.ui.theme.Muted
import com.pdevlabs.moviebox.ui.theme.OutlineSoft

@Composable
fun DetailsScreen(viewModel: AppViewModel) {
    val state by viewModel.details.collectAsStateWithLifecycle()
    val pending by viewModel.pendingPlayback.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            val loaded = state.details
            when {
                state.loading -> LoadingState(label = "Loading details…")
                state.error != null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    ErrorState(state.error!!, onRetry = { state.item?.let(viewModel::openDetails) })
                }
                loaded != null -> DetailsContent(state, loaded, viewModel)
            }
        }
        if (state.details != null) {
            Surface(color = InkRaised, tonalElevation = 0.dp) {
                Column {
                    HorizontalDivider(color = OutlineSoft)
                    val release = state.releases.getOrNull(state.selectedRelease)
                    Button(
                        onClick = viewModel::playSelectedRelease,
                        enabled = release != null && !state.resolving,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Amber,
                            contentColor = Color(0xFF1B1400),
                            disabledContainerColor = Color(0xFF3A3A3A),
                            disabledContentColor = Muted,
                        ),
                    ) {
                        if (state.resolving) {
                            CircularProgressIndicator(color = Color(0xFF1B1400), strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Preparing playback…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (release != null) "Play · ${release.displayQuality}" else "Select a source to play",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    pending?.let { PendingPlaybackDialog(it, viewModel) }
}

@Composable
private fun DetailsContent(state: DetailsUi, loaded: MediaDetails, viewModel: AppViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.Top) {
                IconButton(onClick = { viewModel.selectTab(viewModel.activeTab.value) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Mist)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .width(118.dp)
                        .height(177.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(InkCard),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!loaded.posterUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = loaded.posterUrl,
                            contentDescription = loaded.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(loaded.title.take(1), color = Muted, style = MaterialTheme.typography.headlineLarge)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        loaded.title,
                        color = Mist,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    val meta = listOfNotNull(
                        loaded.year,
                        if (loaded.isSeries) "Series" else "Movie",
                        loaded.duration,
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!loaded.imdbRating.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Amber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(loaded.imdbRating, color = Mist, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("  IMDb", color = Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (loaded.genres.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(loaded.genres.joinToString(" · "), color = Amber, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (!loaded.description.isNullOrBlank()) {
            item {
                Text(
                    loaded.description,
                    color = Mist.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (loaded.isSeries && loaded.seasons.isNotEmpty()) {
            item {
                val season = loaded.seasons.getOrNull(state.seasonIndex)
                Column {
                    Text("Season ${season?.number ?: 1}", color = Mist, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(loaded.seasons) { index, item ->
                            FilterChip(
                                selected = index == state.seasonIndex,
                                onClick = { viewModel.selectSeason(index) },
                                label = { Text("Season ${item.number}") },
                                colors = chipColors(index == state.seasonIndex),
                            )
                        }
                    }
                    if (season != null && season.episodes.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("Episode", color = Muted, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(season.episodes) { index, episode ->
                                FilterChip(
                                    selected = index == state.episodeIndex,
                                    onClick = { viewModel.selectEpisode(index) },
                                    label = { Text("E${episode.number}") },
                                    colors = chipColors(index == state.episodeIndex),
                                )
                            }
                        }
                        val current = season.episodes.getOrNull(state.episodeIndex)
                        if (current != null && !current.title.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(current.title, color = Mist, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        item {
            Column {
                Text("Sources", color = Mist, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Pick a quality and stream. Downloads are coming next.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        when {
            state.releasesLoading -> item {
                Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = Amber, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                }
            }
            state.releasesError != null -> item {
                ErrorState(state.releasesError!!, onRetry = viewModel::refreshReleases)
            }
            state.releases.isEmpty() -> item {
                Text("No sources found for this selection yet.", color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 12.dp))
            }
            else -> itemsIndexed(state.releases, key = { index, release -> "${release.filename}:$index" }) { index, release ->
                ReleaseRow(
                    release = release,
                    selected = index == state.selectedRelease,
                    onClick = { viewModel.selectRelease(index) },
                )
            }
        }
    }
}

@Composable
private fun chipColors(selected: Boolean) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Color(0x33FFC857),
    selectedLabelColor = Amber,
    containerColor = InkCard,
    labelColor = Muted,
)

@Composable
private fun ReleaseRow(release: Release, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0x14FFC857) else InkCard)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Amber else OutlineSoft,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = Amber, unselectedColor = Muted),
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x22FFC857))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(release.displayQuality, color = Amber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    release.mirrors.firstOrNull()?.label ?: release.provider,
                    color = Muted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                release.filename,
                color = Mist,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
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
                Text(extras, color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun PendingPlaybackDialog(pending: PendingPlayback, viewModel: AppViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::cancelPendingPlayback,
        containerColor = InkRaised,
        titleContentColor = Mist,
        textContentColor = Mist,
        title = { Text("Ready to play", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(pending.title, color = Mist, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(pending.filename, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(16.dp))
                Text("Subtitles", color = Mist, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    ChoiceRow("Off", selected = pending.selectedCaption == -1) { viewModel.chooseCaption(-1) }
                    pending.captions.forEachIndexed { index, caption ->
                        ChoiceRow(caption.name, selected = pending.selectedCaption == index) { viewModel.chooseCaption(index) }
                    }
                    if (pending.captions.isEmpty()) {
                        Text("No subtitle tracks were found for this source.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = viewModel::openInExternalPlayer) {
                    Text("Another app", color = Muted, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = viewModel::confirmPlayback) {
                    Text("Start playback", color = Amber, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::cancelPendingPlayback) {
                Text("Cancel", color = Muted)
            }
        },
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = Amber, unselectedColor = Muted),
        )
        Text(label, color = if (selected) Mist else Muted, style = MaterialTheme.typography.bodyMedium)
    }
}
