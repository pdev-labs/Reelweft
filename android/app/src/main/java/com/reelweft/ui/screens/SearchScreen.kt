package com.reelweft.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.components.ErrorState
import com.reelweft.ui.components.LoadingState
import com.reelweft.ui.components.PosterCard

private val providers = listOf(
    "moviebox" to "MovieBox",
    "fourkhdhub" to "4KHDHub",
    "dramachi" to "Dramachi",
    "bdix_circleftp" to "CircleFTP",
    "bdix_dhakaflix" to "DhakaFlix",
)

@Composable
fun SearchScreen(viewModel: AppViewModel) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val state by viewModel.search.collectAsStateWithLifecycle()
    val provider by viewModel.searchProvider.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
            Text("Search", color = colors.onBackground, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(14.dp))
            TextField(
                value = query,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Movies, series, anime…") },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                textStyle = MaterialTheme.typography.bodyLarge,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.onSurfaceVariant) },
                trailingIcon = {
                    IconButton(onClick = {
                        keyboard?.hide()
                        viewModel.submitSearch()
                    }) {
                        Icon(Icons.Rounded.ArrowForward, contentDescription = "Search", tint = colors.primary)
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    viewModel.submitSearch()
                }),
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
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(providers.size) { index ->
                    val (id, label) = providers[index]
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

        when {
            state.loading && state.data.isEmpty() -> LoadingState(label = "Searching ${providerLabel(provider)}…")
            state.error != null -> ErrorState(state.error!!, onRetry = { viewModel.submitSearch() }, modifier = Modifier.padding(top = 28.dp))
            state.data.isNotEmpty() -> {
                Spacer(Modifier.height(10.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(138.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(state.data, key = { it.id.provider + ":" + it.id.value }) { item ->
                        PosterCard(item = item, onClick = { viewModel.openDetails(item) }, cardWidth = 146)
                    }
                }
            }
            state.loading -> LoadingState(label = "Searching…")
            else -> EmptyState(
                title = "What are you in the mood for?",
                body = "Search across providers. Results stay on your device — no account needed.",
                modifier = Modifier.padding(top = 48.dp),
            )
        }
    }
}

private fun providerLabel(id: String): String = providers.firstOrNull { it.first == id }?.second ?: id
