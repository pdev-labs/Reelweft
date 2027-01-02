package com.reelweft.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import coil.imageLoader
import coil.request.ImageRequest
import com.reelweft.data.ALL_PROVIDER
import com.reelweft.data.CatalogItem
import com.reelweft.data.CustomProvider
import com.reelweft.data.HomeRecommendationRow
import com.reelweft.data.catalogItemMatchesProvider
import com.reelweft.data.providerOptions
import com.reelweft.data.providerLabel
import com.reelweft.data.continueWatchingEntries
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HeightSize
import com.reelweft.ui.HomeTab
import com.reelweft.ui.HomeUi
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.WidthSize
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.FocusButton
import com.reelweft.ui.components.FocusFilterChip
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.HomeLoadingSkeleton
import com.reelweft.ui.components.MaterialYouPullToRefreshBox
import com.reelweft.ui.components.MoveToTopButton
import com.reelweft.ui.components.PosterCard
import com.reelweft.ui.components.SkeletonPosterCard
import com.reelweft.ui.components.WavyCircularProgressIndicator
import com.reelweft.ui.components.rememberSkeletonPhase
import com.reelweft.ui.posterMinWidthDp
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberInteractionScale
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.rememberWindowLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: AppViewModel) {
    val state by viewModel.home.collectAsStateWithLifecycle()
    val recommendations by viewModel.homeRecommendations.collectAsStateWithLifecycle()
    val update by viewModel.updateUi.collectAsStateWithLifecycle()
    val customProviders by viewModel.customProviders.collectAsStateWithLifecycle()
    val homeProvider by viewModel.homeProvider.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val resumingWatchKey by viewModel.resumingWatchKey.collectAsStateWithLifecycle()
    val continueWatching = remember(watchHistory, homeProvider, customProviders) {
        val entries = continueWatchingEntries(watchHistory, 10)
        if (homeProvider == ALL_PROVIDER) {
            entries
        } else {
            entries.filter { entry -> entry.provider == homeProvider }
        }
    }
    val providers = remember(customProviders) { providerOptions(customProviders) }
    val colors = MaterialTheme.colorScheme
    val windowLayout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val dockClearance = LocalNavDockClearance.current
    val compactHeight = windowLayout.heightSize == HeightSize.Compact
    val visibleItems = remember(state.items, homeProvider, customProviders) {
        if (homeProvider == ALL_PROVIDER) {
            state.items
        } else {
            state.items.filter { catalogItemMatchesProvider(it, homeProvider, customProviders) }
        }
    }
    val visibleFeatured = remember(state.featured, state.items, homeProvider, customProviders) {
        if (homeProvider == ALL_PROVIDER) {
            state.featured
        } else {
            val matching = state.featured.filter {
                catalogItemMatchesProvider(it, homeProvider, customProviders)
            }
            matching.ifEmpty {
                state.items
                    .filter {
                        catalogItemMatchesProvider(it, homeProvider, customProviders) &&
                            !it.posterUrl.isNullOrBlank()
                    }
                    .take(6)
            }
        }
    }
    val visibleRecommendations = remember(recommendations, homeProvider, customProviders) {
        if (homeProvider == ALL_PROVIDER) {
            recommendations
        } else {
            recommendations.copy(
                data = recommendations.data.mapNotNull { row ->
                    val items = row.items.filter {
                        catalogItemMatchesProvider(it, homeProvider, customProviders)
                    }
                    if (items.isEmpty()) null else row.copy(items = items)
                },
            )
        }
    }
    val featuredIds = remember(visibleFeatured) {
        visibleFeatured.map { "${it.id.provider}:${it.id.value}" }.toSet()
    }
    val picks = remember(visibleItems, featuredIds) {
        visibleItems.filterNot { "${it.id.provider}:${it.id.value}" in featuredIds }
    }
    val heroAspect = when {
        windowLayout.heightSize == HeightSize.Compact -> 2.6f
        windowLayout.widthSize == WidthSize.Compact -> 16f / 11f
        windowLayout.widthSize == WidthSize.Medium -> 2.15f
        else -> 2.4f
    }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 8
        }
    }
    val showMoveToTop by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 4 ||
                (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset > 480)
        }
    }
    LaunchedEffect(state.shuffleSeed, homeProvider) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            gridState.scrollToItem(0)
        }
    }
    LaunchedEffect(
        shouldLoadMore,
        homeProvider,
        visibleItems.size,
        state.loadingMore,
        state.loadMoreError,
        state.loading,
        state.items.size,
        state.shuffleSeed,
    ) {
        if (shouldLoadMore && visibleItems.isNotEmpty() && !state.loading && !state.loadingMore &&
            state.loadMoreError == null && state.items.isNotEmpty()
        ) {
            viewModel.loadMoreHome()
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 1240.dp)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = spacing.horizontal,
                    end = spacing.horizontal,
                    top = spacing.top,
                ),
            ) {
                Text(
                    "Reelweft",
                    color = colors.onBackground,
                    style = titleStyle,
                )
                Spacer(Modifier.height(2.dp))
                Text("Every story, woven in.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(if (compactHeight) 8.dp else 12.dp))
                SearchPrompt(onClick = { viewModel.selectTab(HomeTab.SEARCH) })
                Spacer(Modifier.height(if (compactHeight) 8.dp else 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(providers.size) { index ->
                        val option = providers[index]
                        FocusFilterChip(
                            selected = homeProvider == option.id,
                            onClick = { viewModel.setHomeProvider(option.id) },
                            label = option.label,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = update.info != null,
                    enter = fadeIn(tween(Motion.Medium)) + expandVertically(tween(Motion.Medium)),
                    exit = fadeOut(tween(Motion.Fast)) + shrinkVertically(tween(Motion.Medium)),
                ) {
                    update.info?.let { info ->
                        Spacer(Modifier.height(10.dp))
                        UpdateBanner(info = info, onView = { viewModel.selectTab(HomeTab.YOU) })
                    }
                }
            }
            Spacer(Modifier.height(if (compactHeight) 8.dp else 12.dp))

            MaterialYouPullToRefreshBox(
                isRefreshing = state.loading && state.items.isNotEmpty(),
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
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = spacing.horizontal,
                            end = spacing.horizontal,
                            top = if (compactHeight) 4.dp else 8.dp,
                            bottom = spacing.bottom + dockClearance,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        when {
                            state.loading && state.items.isEmpty() -> item(
                                key = "loading",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "state",
                            ) {
                                HomeLoadingSkeleton()
                            }
                            state.error != null && state.items.isEmpty() -> item(
                                key = "error",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "state",
                            ) {
                                ErrorState(state.error!!, viewModel::loadHome)
                            }
                            state.items.isEmpty() -> item(
                                key = "empty",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "state",
                            ) {
                                Column {
                                    Text("No titles in this feed", color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.height(6.dp))
                                    Text("Pull down to refresh or use Search to find a title.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            visibleItems.isEmpty() -> item(
                                key = "filtered-empty:$homeProvider",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "state",
                            ) {
                                Column {
                                    Text(
                                        "No Home titles from ${providerLabel(homeProvider, customProviders)} yet",
                                        color = colors.onSurface,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Pick All to see the mixed feed from every provider and enabled add-on, or refresh to look again.",
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    FocusButton(
                                        onClick = { viewModel.setHomeProvider(ALL_PROVIDER) },
                                        shape = MaterialTheme.shapes.large,
                                    ) {
                                        Text("Show all providers", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            else -> {
                                if (visibleFeatured.isNotEmpty()) {
                                    item(
                                        key = "featured:${state.shuffleSeed}:$homeProvider",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = "featured",
                                    ) {
                                        FeaturedCarousel(
                                            items = visibleFeatured,
                                            aspectRatio = heroAspect,
                                            onClick = { viewModel.openDetails(it) },
                                            onLongClick = { viewModel.openTitleActions(it) },
                                            onMenuClick = { viewModel.openTitleActions(it) },
                                        )
                                    }
                                }
                                if (continueWatching.isNotEmpty()) {
                                    item(
                                        key = "continue-header",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = "header",
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    "Continue watching",
                                                    color = colors.onSurface,
                                                    style = MaterialTheme.typography.titleLarge,
                                                )
                                                Text(
                                                    "Pick up where you left off",
                                                    color = colors.onSurfaceVariant,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                            FocusTextButton(onClick = viewModel::openWatchHistory) {
                                                Text("History")
                                            }
                                        }
                                    }
                                    item(
                                        key = "continue-row:$homeProvider",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = "continue-row",
                                    ) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            lazyRowItems(continueWatching, key = { it.key }) { entry ->
                                                ContinueWatchingCard(
                                                    entry = entry,
                                                    resuming = resumingWatchKey == entry.key,
                                                    onClick = { viewModel.resumeWatchEntry(entry) },
                                                    onActions = { viewModel.openTitleActions(entry.toCatalogItem()) },
                                                    modifier = Modifier.animateItem(),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (state.error != null) {
                                    item(
                                        key = "refresh-error:${state.shuffleSeed}",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = "state",
                                    ) {
                                        InlineFeedMessage(
                                            message = state.error.orEmpty(),
                                            actionLabel = "Try again",
                                            onAction = viewModel::loadHome,
                                        )
                                    }
                                }
                                if (visibleRecommendations.loading && visibleRecommendations.data.isEmpty()) {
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
                                } else if (visibleRecommendations.data.isNotEmpty()) {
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
                                    visibleRecommendations.data.forEach { row ->
                                        item(
                                            key = "recommendation:${row.key}",
                                            span = { GridItemSpan(maxLineSpan) },
                                            contentType = "recommendation-row",
                                        ) {
                                            RecommendationRow(
                                                row = row,
                                                viewModel = viewModel,
                                                customProviders = customProviders,
                                            )
                                        }
                                    }
                                }
                                item(
                                    key = "top-picks-title",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "header",
                                ) {
                                    Column {
                                        Text(
                                            "Mixed for you",
                                            color = colors.onSurface,
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            if (homeProvider == ALL_PROVIDER) {
                                                "Fresh picks woven from all the providers and your enabled add-ons"
                                            } else {
                                                "Fresh picks from ${providerLabel(homeProvider, customProviders)}"
                                            },
                                            color = colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                                itemsIndexed(
                                    items = picks,
                                    key = { index, item -> "pick:$index:${item.id.provider}:${item.id.value}" },
                                    contentType = { _, _ -> "poster" },
                                ) { _, item ->
                                    PosterCard(
                                        item = item,
                                        onClick = { viewModel.openDetails(item) },
                                        onLongClick = { viewModel.openTitleActions(item) },
                                        onMenuClick = { viewModel.openTitleActions(item) },
                                        modifier = Modifier.animateItem(),
                                        cardWidth = null,
                                        sourceLabel = item.sourceLabel
                                            ?: if (item.id.provider == "moviebox") null else providerLabel(item.id.provider, customProviders),
                                    )
                                }
                                item(
                                    key = "home-feed-footer",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "footer",
                                ) {
                                    HomeFeedFooter(
                                        state = state,
                                        onRetry = viewModel::retryHomeMore,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        MoveToTopButton(
            visible = showMoveToTop && state.items.isNotEmpty(),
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
private fun HomeFeedFooter(state: HomeUi, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.loadingMore -> Row(verticalAlignment = Alignment.CenterVertically) {
                WavyCircularProgressIndicator(modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Loading more titles…", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            state.loadMoreError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    state.loadMoreError,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(4.dp))
                FocusTextButton(onClick = onRetry) { Text("Try again") }
            }
            state.sourcesExhausted -> Text(
                "Shuffling more titles…",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            else -> Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun InlineFeedMessage(message: String, actionLabel: String, onAction: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.errorContainer.copy(alpha = 0.6f),
        contentColor = colors.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FocusTextButton(onClick = onAction) {
                Text(actionLabel, color = colors.onErrorContainer, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RecommendationRow(
    row: HomeRecommendationRow,
    viewModel: AppViewModel,
    customProviders: List<CustomProvider>,
) {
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
                    sourceLabel = item.sourceLabel
                        ?: if (item.id.provider == "moviebox") null else providerLabel(item.id.provider, customProviders),
                )
            }
        }
    }
}

@Composable
private fun SearchPrompt(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val compactHeight = rememberWindowLayout().heightSize == HeightSize.Compact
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
                .padding(horizontal = 20.dp, vertical = if (compactHeight) 14.dp else 18.dp),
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
private fun FeaturedCarousel(
    items: List<CatalogItem>,
    aspectRatio: Float,
    onClick: (CatalogItem) -> Unit,
    onLongClick: (CatalogItem) -> Unit,
    onMenuClick: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val count = items.size
    // A virtual multi-cycle pager keeps swiping and auto-advance looping forever:
    // page indexes always map back to `items[page % count]`.
    val cycleStart = 500
    val totalPages = if (count > 1) count * 1000 else 1
    val pagerState = rememberPagerState(
        initialPage = if (count > 1) cycleStart * count else 0,
        pageCount = { totalPages },
    )
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleActive by remember { mutableStateOf(true) }
    var hasFocus by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> lifecycleActive = true
                Lifecycle.Event.ON_STOP -> lifecycleActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        lifecycleActive = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val currentIndex = pagerState.currentPage % count
    val nextPoster = items[(currentIndex + 1) % count].posterUrl
    LaunchedEffect(nextPoster, context) {
        if (!nextPoster.isNullOrBlank()) {
            runCatching {
                context.imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(nextPoster)
                        .size(1200)
                        .build(),
                )
            }
        }
    }
    LaunchedEffect(count, lifecycleActive, hasFocus) {
        if (count <= 1 || !lifecycleActive || hasFocus) return@LaunchedEffect
        while (true) {
            delay(4200)
            if (pagerState.isScrollInProgress) continue
            val next = pagerState.currentPage + 1
            if (next >= totalPages) {
                // Wrap invisibly to the middle cycle, aligned to the same first item.
                pagerState.scrollToPage(cycleStart * count)
                continue
            }
            pagerState.animateScrollToPage(
                page = next,
                animationSpec = tween(
                    durationMillis = 620,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    Column(modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { hasFocus = it.hasFocus },
            beyondViewportPageCount = 1,
            pageSpacing = 10.dp,
        ) { page ->
            val item = items[page % count]
            FeaturedCard(
                item = item,
                aspectRatio = aspectRatio,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
                onMenuClick = { onMenuClick(item) },
                modifier = Modifier.graphicsLayer {
                    val offset = ((pagerState.currentPage - page) +
                        pagerState.currentPageOffsetFraction)
                    val distance = abs(offset).coerceIn(0f, 1f)
                    alpha = 1f - distance * 0.38f
                    val scale = 1f - distance * 0.065f
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(count) { index ->
                val selected = index == currentIndex
                val dotWidth by animateDpAsState(
                    targetValue = if (selected) 24.dp else 8.dp,
                    animationSpec = tween(Motion.Medium),
                    label = "featured-dot-$index",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = dotWidth, height = 8.dp)
                        .clip(CircleShape)
                        .background(if (selected) colors.primary else colors.outlineVariant),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeaturedCard(
    item: CatalogItem,
    aspectRatio: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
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
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(if (compactHero) 16.dp else 22.dp),
                ) {
                    val source = item.sourceLabel?.takeIf { it.isNotBlank() }
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.42f)) {
                        Text(
                            source?.uppercase()?.let { "FEATURED · $it" } ?: "FEATURED",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    val meta = listOfNotNull(
                        item.year,
                        if (item.mediaType == "series") "Series" else "Movie",
                    ).joinToString(" · ")
                    Text(
                        meta,
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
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
