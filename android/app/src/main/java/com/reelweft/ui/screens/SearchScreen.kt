package com.reelweft.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as lazyGridItems
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.data.PROVIDER_OPTIONS
import com.reelweft.data.providerLabel
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.Motion
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.PosterCard
import com.reelweft.ui.components.PosterGridSkeleton
import com.reelweft.ui.rememberInteractionScale

private val providers = PROVIDER_OPTIONS

private enum class SearchPane { Suggestions, History, Loading, Error, Results, Empty }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(viewModel: AppViewModel) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val suggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val state by viewModel.search.collectAsStateWithLifecycle()
    val provider by viewModel.searchProvider.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dockClearance = LocalNavDockClearance.current
    var showClearHistory by remember { mutableStateOf(false) }
    val submit = {
        keyboard?.hide()
        viewModel.submitSearch()
    }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                keyboard?.hide()
                viewModel.onSearchQueryChange(spoken)
                viewModel.submitSearch()
            }
        }
    }
    val startVoiceSearch = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Reelweft")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No speech recognition app is available", Toast.LENGTH_SHORT).show()
        }
    }
    val pane = when {
        suggestions.isNotEmpty() -> SearchPane.Suggestions
        query.isBlank() && history.isNotEmpty() -> SearchPane.History
        state.loading && state.data.isEmpty() -> SearchPane.Loading
        state.error != null -> SearchPane.Error
        state.data.isNotEmpty() -> SearchPane.Results
        state.loading -> SearchPane.Loading
        else -> SearchPane.Empty
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize(),
        ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                Text("Search", color = colors.onBackground, style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(14.dp))
                TextField(
                    value = query,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search movies and series") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.onSurfaceVariant) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = viewModel::clearSearch) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = colors.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { startVoiceSearch() }) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Voice search", tint = colors.primary)
                            }
                        }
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
            }

            PullToRefreshBox(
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
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp + dockClearance),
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
                            lazyListItems(suggestions, key = { it }, contentType = { "suggestion" }) { suggestion ->
                                SearchActionRow(
                                    icon = Icons.Rounded.Search,
                                    label = suggestion,
                                    onClick = {
                                        keyboard?.hide()
                                        viewModel.selectSuggestion(suggestion)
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
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Column(Modifier.padding(start = 20.dp, end = 20.dp)) {
                                Spacer(Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(providers.size) { index ->
                                        val option = providers[index]
                                        val id = option.id
                                        val label = option.label
                                        val selected = provider == id
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.selectProvider(id) },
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
                                    onClearAll = { showClearHistory = true },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                SearchPane.Loading -> PosterGridSkeleton(
                                    label = if (provider == "all") {
                                        "Searching all providers…"
                                    } else {
                                        "Searching ${providerLabel(provider)}…"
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
                                    Spacer(Modifier.height(10.dp))
                                    LazyVerticalGrid(
                                        columns = GridCells.Adaptive(138.dp),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp + dockClearance),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        lazyGridItems(
                                            items = state.data,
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
                                                sourceLabel = if (provider == "all") providerLabel(item.id.provider) else null,
                                            )
                                        }
                                    }
                                }
                                SearchPane.Empty -> EmptyState(
                                    title = "Start a search",
                                    body = if (provider == "all") {
                                        "Enter a title to search across every provider. No account is needed."
                                    } else {
                                        "Enter a title to search the selected provider. No account is needed."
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
    }

    if (showClearHistory) {
        AlertDialog(
            onDismissRequest = { showClearHistory = false },
            title = { Text("Clear search history?") },
            text = { Text("All recent searches on this device will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearSearchHistory()
                        showClearHistory = false
                    },
                ) {
                    Text("Clear all")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistory = false }) {
                    Text("Cancel")
                }
            },
        )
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
    val dockClearance = LocalNavDockClearance.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp + dockClearance),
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
                TextButton(onClick = onClearAll) {
                    Text("Clear all")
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
                    IconButton(onClick = { onDelete(entry) }) {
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

@Composable
private fun SearchActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = rememberInteractionScale(interactionSource, focusedScale = 1.015f)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        border = if (focused) BorderStroke(2.dp, colors.primary) else null,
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
