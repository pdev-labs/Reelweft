package com.reelweft.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.reelweft.data.CatalogItem
import com.reelweft.data.HomeRecommendationRow
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.UpdateUi
import com.reelweft.ui.HeightSize
import com.reelweft.ui.WidthSize
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.HomeLoadingSkeleton
import com.reelweft.ui.components.MaterialYouPullToRefreshBox
import com.reelweft.ui.components.PosterCard
import com.reelweft.ui.components.SkeletonPosterCard
import com.reelweft.ui.components.rememberSkeletonPhase
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.posterMinWidthDp
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberInteractionScale
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.rememberWindowLayout

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: AppViewModel) {
    val state by viewModel.home.collectAsStateWithLifecycle()
    val recommendations by viewModel.homeRecommendations.collectAsStateWithLifecycle()
    val update by viewModel.updateUi.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val windowLayout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val dockClearance = LocalNavDockClearance.current
    val picks = remember(state.data) { state.data.drop(1) }
    val heroAspect = when {
        windowLayout.heightSize == HeightSize.Compact -> 2.6f
        windowLayout.widthSize == WidthSize.Compact -> 16f / 11f
        windowLayout.widthSize == WidthSize.Medium -> 2.15f
        else -> 2.4f
    }

    MaterialYouPullToRefreshBox(
        isRefreshing = state.loading && state.data.isNotEmpty(),
        onRefresh = viewModel::loadHome,
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 1240.dp)
                .fillMaxSize(),
        ) {
            val columns = adaptiveColumnCount(
                availableWidthDp = (maxWidth - spacing.horizontal * 2f).value.toInt(),
                minItemWidthDp = posterMinWidthDp(windowLayout.widthSize),
                spacingDp = 14,
                maxColumns = 7,
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = spacing.padding(bottomExtra = dockClearance),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                Column {
                    Text(
                        "Reelweft",
                        color = colors.onBackground,
                        style = titleStyle,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("Every story, woven in.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
            }

            item(key = "search", span = { GridItemSpan(maxLineSpan) }, contentType = "action") {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SearchPrompt(onClick = { viewModel.selectTab(HomeTab.SEARCH) })
                    AnimatedVisibility(
                        visible = update.info != null,
                        enter = fadeIn(tween(Motion.Medium)) + expandVertically(tween(Motion.Medium)),
                        exit = fadeOut(tween(Motion.Fast)) + shrinkVertically(tween(Motion.Medium)),
                    ) {
                        update.info?.let { info ->
                            UpdateBanner(info = info, onView = { viewModel.selectTab(HomeTab.YOU) })
                        }
                    }
                }
            }

            when {
                state.loading && state.data.isEmpty() -> item(
                    key = "loading",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "state",
                ) {
                    HomeLoadingSkeleton()
                }
                state.error != null && state.data.isEmpty() -> item(
                    key = "error",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "state",
                ) {
                    ErrorState(state.error!!, viewModel::loadHome)
                }
                state.data.isEmpty() -> item(
                    key = "empty",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "state",
                ) {
                    Column {
                        Text("No titles in this feed", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text("Use Search to find a title.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                else -> {
                    val featured = state.data.first()
                    item(
                        key = "hero:${featured.id.provider}:${featured.id.value}",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "hero",
                    ) {
                        FeaturedHero(
                            item = featured,
                            aspectRatio = heroAspect,
                            onClick = { viewModel.openDetails(featured) },
                            onLongClick = { viewModel.openTitleActions(featured) },
                            onMenuClick = { viewModel.openTitleActions(featured) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (recommendations.loading && recommendations.data.isEmpty()) {
                        item(
                            key = "recommendations-loading",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "recommendations",
                        ) {
                            Column {
                                val skeletonPhase = rememberSkeletonPhase()
                                Text(
                                    "Recommended for you",
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Picked from what you watch and save",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    lazyRowItems(items = List(3) { it }) {
                                        SkeletonPosterCard(
                                            modifier = Modifier.width(138.dp),
                                            phase = skeletonPhase,
                                        )
                                    }
                                }
                            }
                        }
                    } else if (recommendations.data.isNotEmpty()) {
                        item(
                            key = "recommendations-header",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "header",
                        ) {
                            Column {
                                Text(
                                    "Recommended for you",
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Picked from what you watch and save",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        recommendations.data.forEach { row ->
                            item(
                                key = "recommendation:${row.key}",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "recommendation-row",
                            ) {
                                RecommendationRow(row = row, viewModel = viewModel)
                            }
                        }
                    }
                    item(
                        key = "top-picks-title",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "header",
                    ) {
                        Text("More titles", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                    }
                    items(
                        items = picks,
                        key = { it.id.provider + ":" + it.id.value },
                        contentType = { "poster" },
                    ) { item ->
                        PosterCard(
                            item = item,
                            onClick = { viewModel.openDetails(item) },
                            onLongClick = { viewModel.openTitleActions(item) },
                            onMenuClick = { viewModel.openTitleActions(item) },
                            modifier = Modifier.animateItem(),
                            cardWidth = null,
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun RecommendationRow(row: HomeRecommendationRow, viewModel: AppViewModel) {
    val colors = MaterialTheme.colorScheme
    val windowLayout = rememberWindowLayout()
    val cardWidth = if (windowLayout.widthSize == WidthSize.Compact) 134 else 148
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(
            row.title,
            color = colors.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            lazyRowItems(
                items = row.items,
                key = { it.id.provider + ":" + it.id.value },
            ) { item ->
                PosterCard(
                    item = item,
                    onClick = { viewModel.openDetails(item) },
                    onLongClick = { viewModel.openTitleActions(item) },
                    onMenuClick = { viewModel.openTitleActions(item) },
                    cardWidth = cardWidth,
                    sourceLabel = if (item.id.provider == "moviebox") null else com.reelweft.data.providerLabel(item.id.provider),
                )
            }
        }
    }
}

@Composable
private fun SearchPrompt(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = rememberInteractionScale(interactionSource, pressedScale = 0.97f, focusedScale = 1.025f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerHigh,
        border = if (focused) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Search for movies and series",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun UpdateBanner(info: com.reelweft.update.UpdateInfo, onView: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Update available", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(info.versionName, style = MaterialTheme.typography.bodySmall)
            }
            FocusTextButton(onClick = onView) {
                Text("View", color = colors.onTertiaryContainer, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeaturedHero(
    item: CatalogItem,
    aspectRatio: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = rememberInteractionScale(interactionSource, pressedScale = 0.985f, focusedScale = 1.018f)
    val poster = item.posterUrl
    val imageModel = remember(poster, context) {
        if (poster.isNullOrBlank()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(poster)
                .size(1200)
                .crossfade(Motion.Medium)
                .build()
        }
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onLongClickLabel = "Title actions",
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = if (focused) BorderStroke(3.dp, colors.primary) else null,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val heroHeight = maxOf(maxWidth / aspectRatio, 216.dp)
            val compactHero = maxWidth < 360.dp
            Box(Modifier.fillMaxWidth().height(heroHeight)) {
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(colors.surfaceVariant),
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.05f),
                        0.45f to Color.Black.copy(alpha = 0.28f),
                        1f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
            )
            if (onMenuClick != null) {
                FocusSurface(
                    onClick = onMenuClick,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                    focusRingColor = Color.White,
                    pressedScale = 0.9f,
                    focusedScale = 1.1f,
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More actions for ${item.title}",
                        modifier = Modifier.padding(8.dp).size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(if (compactHero) 16.dp else 22.dp),
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.42f)) {
                    Text(
                        "FEATURED",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.height(if (compactHero) 8.dp else 10.dp))
                Text(
                    item.title,
                    color = Color.White,
                    style = if (compactHero) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(item.year, if (item.mediaType == "series") "Series" else "Movie").joinToString(" · ")
                Text(meta, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(if (compactHero) 12.dp else 16.dp))
                FocusButton(onClick = onClick) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View details", fontWeight = FontWeight.Bold)
                }
            }
            }
        }
    }
}
