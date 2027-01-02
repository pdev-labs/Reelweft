package com.reelweft.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as lazyGridItems
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.data.ALL_PROVIDER
import com.reelweft.data.providerLabel
import com.reelweft.data.providerOptions
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HeightSize
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.posterMinWidthDp
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberScreenTitleStyle
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.FocusFilterChip
import com.reelweft.ui.components.FocusIconButton
import com.reelweft.ui.components.FocusTextButton
import com.reelweft.ui.components.MaterialYouPullToRefreshBox
import com.reelweft.ui.components.MaterialYouVoiceSearchButton
import com.reelweft.ui.components.MoveToTopButton
import com.reelweft.ui.components.VoiceSearchDialog
import com.reelweft.ui.components.PosterCard
import com.reelweft.ui.components.PosterGridSkeleton
import com.reelweft.ui.components.WavyCircularProgressIndicator
import com.reelweft.ui.rememberInteractionScale
import kotlinx.coroutines.launch

private enum class SearchPane { Suggestions, History, Loading, Error, Results, Empty }

private enum class SearchTypeFilter(val label: String) {
    ALL("All types"),
    MOVIES("Movies"),
    SERIES("Series"),
}

private enum class SearchSortOption(val label: String) {
    RELEVANCE("Relevance"),
    NEWEST("Newest"),
    TITLE("Title A–Z"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(viewModel: AppViewModel) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val suggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val incognito by viewModel.incognito.collectAsStateWithLifecycle()
    val customProviders by viewModel.customProviders.collectAsStateWithLifecycle()
    val state by viewModel.search.collectAsStateWithLifecycle()
    val provider by viewModel.searchProvider.collectAsStateWithLifecycle()
    val providers = remember(customProviders) {
        providerOptions(customProviders)
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dockClearance = LocalNavDockClearance.current
    val windowLayout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()
    val titleStyle = rememberScreenTitleStyle()
    val isTv = windowLayout.isTelevision
    val compactHeight = windowLayout.heightSize == HeightSize.Compact
    val focusManager = LocalFocusManager.current
    val providerFocus = remember { FocusRequester() }
    val suggestionFocus = remember { FocusRequester() }
    var lastPane by remember { mutableStateOf<SearchPane?>(null) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var typeFilterName by rememberSaveable { mutableStateOf(SearchTypeFilter.ALL.name) }
    var sortModeName by rememberSaveable { mutableStateOf(SearchSortOption.RELEVANCE.name) }
    val typeFilter = remember(typeFilterName) {
        SearchTypeFilter.entries.firstOrNull { it.name == typeFilterName } ?: SearchTypeFilter.ALL
    }
    val sortOption = remember(sortModeName) {
        SearchSortOption.entries.firstOrNull { it.name == sortModeName } ?: SearchSortOption.RELEVANCE
    }
    val visibleResults = remember(state.data, typeFilter, sortOption) {
        val filtered = when (typeFilter) {
            SearchTypeFilter.ALL -> state.data
            SearchTypeFilter.MOVIES -> state.data.filter {
                !it.mediaType.equals("series", ignoreCase = true) && (it.seasonCount ?: 0) <= 0
            }
            SearchTypeFilter.SERIES -> state.data.filter {
                it.mediaType.equals("series", ignoreCase = true) || (it.seasonCount ?: 0) > 0
            }
        }
        when (sortOption) {
            SearchSortOption.RELEVANCE -> filtered
            SearchSortOption.NEWEST -> filtered.sortedByDescending {
                it.year?.toIntOrNull() ?: Int.MIN_VALUE
            }
            SearchSortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
        }
    }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 6
        }
    }
    val submit = {
        keyboard?.hide()
        viewModel.submitSearch()
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            showVoiceDialog = true
        } else {
            Toast.makeText(context, "Microphone permission is needed for voice search", Toast.LENGTH_SHORT).show()
        }
    }
    val startVoiceSearch = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            showVoiceDialog = true
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val pane = when {
        suggestions.isNotEmpty() -> SearchPane.Suggestions
        query.isBlank() && history.isNotEmpty() && !incognito -> SearchPane.History
        state.loading && state.data.isEmpty() -> SearchPane.Loading
        state.error != null -> SearchPane.Error
        state.data.isNotEmpty() -> SearchPane.Results
        state.loading -> SearchPane.Loading
        else -> SearchPane.Empty
    }

    LaunchedEffect(query.trim(), provider, pane, typeFilterName, sortModeName) {
        if (pane == SearchPane.Results &&
            (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0)
        ) {
            gridState.scrollToItem(0)
        }
    }
    LaunchedEffect(
        shouldLoadMore,
        pane,
        state.loadingMore,
        state.loadMoreError,
        state.loading,
        state.data.size,
    ) {
        if (pane == SearchPane.Results && shouldLoadMore && !state.loading &&
            !state.loadingMore && state.loadMoreError == null && state.data.isNotEmpty()
        ) {
            viewModel.loadMoreSearch()
        }
    }
    val showMoveToTop by remember {
        derivedStateOf {
            pane == SearchPane.Results && (
                gridState.firstVisibleItemIndex > 4 ||
                    (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset > 480)
                )
        }
    }
    LaunchedEffect(pane, isTv) {
        val previous = lastPane
        if (isTv && previous != null && previous != pane &&
            (previous == SearchPane.Suggestions || previous == SearchPane.History) &&
            (pane == SearchPane.Results || pane == SearchPane.Loading || pane == SearchPane.Error)
        ) {
            runCatching { providerFocus.requestFocus() }
                .onFailure { focusManager.moveFocus(FocusDirection.Down) }
        }
        lastPane = pane
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 1240.dp)
                .fillMaxSize(),
        ) {
            Column(Modifier.padding(start = spacing.horizontal, end = spacing.horizontal, top = spacing.top)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Search",
                        color = colors.onBackground,
                        style = titleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    FocusFilterChip(
                        selected = incognito,
                        onClick = viewModel::toggleIncognito,
                        label = if (incognito) "Incognito on" else "Incognito",
                    )
                }
                Spacer(Modifier.height(if (compactHeight) 8.dp else 14.dp))
                Row(
                    modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = query,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (isTv) {
                                    Modifier.onPreviewKeyEvent { event ->
                                        if (event.type != KeyEventType.KeyDown) {
                                            return@onPreviewKeyEvent false
                                        }
                                        when (event.key) {
                                            Key.DirectionRight -> {
                                                focusManager.moveFocus(FocusDirection.Right)
                                                true
                                            }
                                            Key.DirectionLeft -> {
                                                focusManager.moveFocus(FocusDirection.Left)
                                                true
                                            }
                                            Key.DirectionDown -> {
                                                val target = if (pane == SearchPane.Suggestions) {
                                                    suggestionFocus
                                                } else {
                                                    providerFocus
                                                }
                                                runCatching { target.requestFocus() }
                                                    .onFailure { focusManager.moveFocus(FocusDirection.Down) }
                                                true
                                            }
                                            Key.DirectionUp -> {
                                                focusManager.moveFocus(FocusDirection.Up)
                                                true
                                            }
                                            else -> false
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                        placeholder = { Text("Search movies and series") },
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
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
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
                    if (query.isNotEmpty()) {
                        FocusIconButton(onClick = viewModel::clearSearch) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    }
                    MaterialYouVoiceSearchButton(onClick = { startVoiceSearch() })
                }
                if (incognito) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Incognito is on. Searches and watch history won't be saved.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            MaterialYouPullToRefreshBox(
                isRefreshing = state.loading && state.data.isNotEmpty(),
                onRefresh = {
                    if (query.isNotBlank() && pane != SearchPane.Suggestions) {
                        viewModel.submitSearch()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                AnimatedContent(
                    targetState = pane,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(Motion.Medium)) togetherWith
                            fadeOut(animationSpec = tween(Motion.Fast))
                    },
                    label = "search-pane",
                    modifier = Modifier.fillMaxSize(),
                ) { current ->
                    if (current == SearchPane.Suggestions) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = spacing.horizontal,
                                end = spacing.horizontal,
                                top = 12.dp,
                                bottom = spacing.bottom + dockClearance,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "suggestions-label", contentType = "header") {
                                Text(
                                    "Suggestions",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                                )
                            }
                            lazyListItemsIndexed(
                                suggestions,
                                key = { _, suggestion -> suggestion },
                                contentType = { _, _ -> "suggestion" },
                            ) { index, suggestion ->
                                SearchActionRow(
                                    icon = Icons.Rounded.Search,
                                    label = suggestion,
                                    onClick = {
                                        keyboard?.hide()
                                        viewModel.selectSuggestion(suggestion)
                                    },
                                    modifier = if (index == 0 && current == pane) {
                                        Modifier.focusRequester(suggestionFocus)
                                    } else {
                                        Modifier
                                    },
                                    trailing = {
                                        Icon(
                                            Icons.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                )
                            }
                            item(key = "suggestions-hint", contentType = "footer") {
                                Text(
                                    "MovieBox suggestions. Pick one, or press Search on your keyboard to search exactly what you typed.",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                                )
                            }
                        }
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Column(Modifier.padding(start = spacing.horizontal, end = spacing.horizontal)) {
                                Spacer(Modifier.height(if (compactHeight) 8.dp else 12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(providers.size) { index ->
                                        val option = providers[index]
                                        val id = option.id
                                        val label = option.label
                                        val selected = provider == id
                                        FocusFilterChip(
                                            selected = selected,
                                            onClick = { viewModel.selectProvider(id) },
                                            label = label,
                                            modifier = if (index == 0 && current == pane) {
                                                Modifier.focusRequester(providerFocus)
                                            } else {
                                                Modifier
                                            },
                                        )
                                    }
                                }
                            }

                            when (current) {
                                SearchPane.History -> HistoryPanel(
                                    history = history,
                                    onPick = { entry ->
                                        keyboard?.hide()
                                        viewModel.submitSearch(entry)
                                    },
                                    onDelete = viewModel::removeSearchHistory,
                                    onClearAll = viewModel::clearSearchHistory,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                SearchPane.Loading -> PosterGridSkeleton(
                                    label = if (provider == ALL_PROVIDER) {
                                        "Searching all providers…"
                                    } else {
                                        "Searching ${providerLabel(provider, customProviders)}…"
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                SearchPane.Error -> ErrorState(
                                    message = state.error.orEmpty(),
                                    onRetry = { viewModel.submitSearch() },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 28.dp),
                                )
                                SearchPane.Results -> {
                                    Column(
                                        modifier = Modifier.padding(
                                            start = spacing.horizontal,
                                            end = spacing.horizontal,
                                        ),
                                    ) {
                                        Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            lazyRowItems(SearchTypeFilter.entries) { option ->
                                                FocusFilterChip(
                                                    selected = typeFilter == option,
                                                    onClick = { typeFilterName = option.name },
                                                    label = option.label,
                                                )
                                            }
                                            lazyRowItems(SearchSortOption.entries) { option ->
                                                FocusFilterChip(
                                                    selected = sortOption == option,
                                                    onClick = { sortModeName = option.name },
                                                    label = option.label,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        val count = visibleResults.size
                                        val countLabel = buildString {
                                            append(count)
                                            if (!state.exhausted) append("+")
                                            append(' ')
                                            append(if (count == 1) "result" else "results")
                                            val clean = query.trim()
                                            if (clean.isNotEmpty()) append(" for \"$clean\"")
                                            if (visibleResults.size != state.data.size) {
                                                append(" · ${state.data.size} loaded")
                                            }
                                        }
                                        Text(
                                            countLabel,
                                            color = colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    Spacer(Modifier.height(if (compactHeight) 4.dp else 6.dp))
                                    BoxWithConstraints(Modifier.fillMaxSize()) {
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
                                                top = if (compactHeight) 6.dp else 10.dp,
                                                bottom = spacing.bottom + dockClearance,
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            if (visibleResults.isEmpty()) {
                                                item(
                                                    key = "search-filtered-empty",
                                                    span = { GridItemSpan(maxLineSpan) },
                                                    contentType = "state",
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                    ) {
                                                        Text(
                                                            "No ${if (typeFilter == SearchTypeFilter.SERIES) "series" else "movies"} match this search",
                                                            color = colors.onSurface,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(
                                                            "Try another filter or clear the filters to see all ${state.data.size} loaded results.",
                                                            color = colors.onSurfaceVariant,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                        Spacer(Modifier.height(10.dp))
                                                        FocusTextButton(
                                                            onClick = {
                                                                typeFilterName = SearchTypeFilter.ALL.name
                                                                sortModeName = SearchSortOption.RELEVANCE.name
                                                            },
                                                        ) { Text("Clear filters") }
                                                    }
                                                }
                                            }
                                            lazyGridItems(
                                                items = visibleResults,
                                                key = { it.id.provider + ":" + it.id.value },
                                                contentType = { "poster" },
                                            ) { item ->
                                                val sourceLabel = item.sourceLabel ?: if (provider == ALL_PROVIDER) {
                                                    if (item.id.provider == "moviebox") null else providerLabel(item.id.provider, customProviders)
                                                } else {
                                                    null
                                                }
                                                PosterCard(
                                                    item = item,
                                                    onClick = { viewModel.openDetails(item) },
                                                    onLongClick = { viewModel.openTitleActions(item) },
                                                    onMenuClick = { viewModel.openTitleActions(item) },
                                                    modifier = Modifier.animateItem(),
                                                    cardWidth = null,
                                                    sourceLabel = sourceLabel,
                                                )
                                            }
                                            if (visibleResults.isNotEmpty()) {
                                                item(
                                                    key = "search-footer",
                                                    span = { GridItemSpan(maxLineSpan) },
                                                    contentType = "footer",
                                                ) {
                                                    SearchFeedFooter(
                                                        loadingMore = state.loadingMore,
                                                        loadMoreError = state.loadMoreError,
                                                        exhausted = state.exhausted,
                                                        onRetry = viewModel::retrySearchMore,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                SearchPane.Empty -> EmptyState(
                                    title = if (incognito) "Incognito search" else "Start a search",
                                    body = when {
                                        incognito -> "Search and play without saving searches, watch history or resume points. Turn incognito off from the button above."
                                        provider == ALL_PROVIDER -> "Enter a title to search across every provider. No account is needed."
                                        else -> "Enter a title to search the selected provider. No account is needed."
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 48.dp),
                                )
                                SearchPane.Suggestions -> Unit
                            }
                        }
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

    if (showVoiceDialog) {
        VoiceSearchDialog(
            onDismiss = { showVoiceDialog = false },
            onResult = { spoken ->
                showVoiceDialog = false
                keyboard?.hide()
                viewModel.onSearchQueryChange(spoken)
                viewModel.submitSearch()
            },
        )
    }
}

@Composable
private fun SearchFeedFooter(
    loadingMore: Boolean,
    loadMoreError: String?,
    exhausted: Boolean,
    onRetry: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loadingMore -> Row(verticalAlignment = Alignment.CenterVertically) {
                WavyCircularProgressIndicator(modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Loading more results…", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            loadMoreError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(loadMoreError, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                FocusTextButton(onClick = onRetry) { Text("Try again") }
            }
            exhausted -> Text(
                "No more results for this search",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            else -> Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun HistoryPanel(
    history: List<String>,
    onPick: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val spacing = rememberAdaptiveSpacing()
    val dockClearance = LocalNavDockClearance.current
    Box(modifier, contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.horizontal,
            end = spacing.horizontal,
            top = 4.dp,
            bottom = spacing.bottom + dockClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "history-header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Recent searches",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FocusTextButton(onClick = onClearAll) {
                    Text("Clear all")
                }
            }
        }
        item(key = "history-chips", contentType = "chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lazyRowItems(history.take(12), key = { "chip:${it.lowercase()}" }) { entry ->
                    FocusFilterChip(
                        selected = false,
                        onClick = { onPick(entry) },
                        label = entry,
                    )
                }
            }
        }
        lazyListItems(history, key = { it.lowercase() }, contentType = { "history" }) { entry ->
            SearchActionRow(
                icon = Icons.Rounded.History,
                label = entry,
                onClick = { onPick(entry) },
                modifier = Modifier.animateItem(),
                trailing = {
                    FocusIconButton(onClick = { onDelete(entry) }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Remove $entry",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }
    }
    }
}

@Composable
private fun SearchActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = rememberInteractionScale(interactionSource, pressedScale = 0.975f, focusedScale = 1.025f)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        border = if (focused) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                color = colors.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            )
            if (trailing != null) {
                Spacer(Modifier.width(4.dp))
                trailing()
            }
        }
    }
}
