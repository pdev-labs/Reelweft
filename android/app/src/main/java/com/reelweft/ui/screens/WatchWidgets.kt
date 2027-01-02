package com.reelweft.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.reelweft.data.WatchHistoryEntry
import com.reelweft.data.WatchlistItem
import com.reelweft.data.formatWatchTime
import com.reelweft.data.watchProgressFraction
import com.reelweft.data.watchProgressLabel
import com.reelweft.ui.components.FocusIconButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.PosterCard
import com.reelweft.ui.rememberInteractionMotion

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WatchHistoryRow(
    entry: WatchHistoryEntry,
    resuming: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onActions: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val posterModel = rememberPosterModel(entry.posterUrl, context)
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        pressedScale = 0.985f,
        focusedScale = 1.015f,
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onLongClickLabel = "Title actions",
                onLongClick = onActions,
                onClick = onClick,
            ),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        border = if (motion.focused) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(78.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (posterModel != null) {
                    AsyncImage(
                        model = posterModel,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(width = 52.dp, height = 78.dp),
                    )
                } else {
                    Text(
                        entry.title.take(1).uppercase(),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (resuming) {
                    Box(
                        modifier = Modifier
                            .size(52.dp, 78.dp)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    entry.episodeLabel(),
                    if (entry.isOffline) "Offline" else entry.sourceLabel,
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { watchProgressFraction(entry.positionMs, entry.durationMs) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    trackColor = colors.surfaceContainerHighest,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${watchProgressLabel(entry)} · ${formatWatchTime(entry.updatedAt)}",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Spacer(Modifier.width(4.dp))
            if (onActions != null) {
                FocusIconButton(onClick = onActions) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More actions for ${entry.title}",
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
            FocusIconButton(onClick = onRemove) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Remove ${entry.title} from watch history",
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContinueWatchingCard(
    entry: WatchHistoryEntry,
    resuming: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onActions: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val narrow = LocalConfiguration.current.screenWidthDp < 340
    val posterModel = rememberPosterModel(entry.posterUrl, context)
    val interaction = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interaction,
        pressedScale = 0.985f,
        focusedScale = 1.015f,
    )
    Surface(
        modifier = modifier
            .width(if (narrow) 248.dp else 280.dp)
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onLongClickLabel = "Title actions",
                onLongClick = onActions,
                onClick = onClick,
            ),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        border = if (motion.focused) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(78.dp)
                    .height(117.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (posterModel != null) {
                    AsyncImage(
                        model = posterModel,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(width = 78.dp, height = 117.dp),
                    )
                } else {
                    Text(
                        entry.title.take(1).uppercase(),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                if (resuming) {
                    Box(
                        modifier = Modifier
                            .size(78.dp, 117.dp)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val episode = entry.episodeLabel()
                if (episode != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        episode,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                entry.nextEpisodeLabel?.takeIf { it.isNotBlank() }?.let { next ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Up next · $next",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { watchProgressFraction(entry.positionMs, entry.durationMs) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    trackColor = colors.surfaceContainerHighest,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (resuming) "Opening…" else watchProgressLabel(entry),
                    color = colors.primary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (onActions != null) {
                FocusIconButton(onClick = onActions) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More actions for ${entry.title}",
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun WatchlistPosterCard(
    item: WatchlistItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onActions: (() -> Unit)? = null,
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
                Icons.Rounded.Bookmark,
                contentDescription = "Remove ${item.title} from Watchlist",
                modifier = Modifier.padding(7.dp).size(18.dp),
            )
        }
    }
}

@Composable
private fun rememberPosterModel(posterUrl: String?, context: android.content.Context): ImageRequest? =
    androidx.compose.runtime.remember(posterUrl, context) {
        posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(240)
                .crossfade(true)
                .build()
        }
    }
