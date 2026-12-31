package com.pdevlabs.moviebox.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdevlabs.moviebox.ui.AppViewModel
import com.pdevlabs.moviebox.ui.components.EmptyState
import com.pdevlabs.moviebox.ui.components.ErrorState
import com.pdevlabs.moviebox.ui.components.LoadingState
import com.pdevlabs.moviebox.ui.components.PosterCard
import com.pdevlabs.moviebox.ui.theme.Amber
import com.pdevlabs.moviebox.ui.theme.InkCard
import com.pdevlabs.moviebox.ui.theme.Mist
import com.pdevlabs.moviebox.ui.theme.Muted
import com.pdevlabs.moviebox.ui.theme.OutlineSoft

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

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
            Text("Search", color = Mist, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Movies, series, anime…", color = Muted) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    viewModel.submitSearch()
                }),
                trailingIcon = {
                    IconButton(onClick = {
                        keyboard?.hide()
                        viewModel.submitSearch()
                    }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Amber)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Amber,
                    unfocusedBorderColor = OutlineSoft,
                    focusedContainerColor = InkCard,
                    unfocusedContainerColor = InkCard,
                    cursorColor = Amber,
                    focusedTextColor = Mist,
                    unfocusedTextColor = Mist,
                ),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(providers.size) { index ->
                    val (id, label) = providers[index]
                    FilterChip(
                        selected = provider == id,
                        onClick = { viewModel.selectProvider(id) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0x33FFC857),
                            selectedLabelColor = Amber,
                            containerColor = InkCard,
                            labelColor = Muted,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = provider == id,
                            borderColor = OutlineSoft,
                            selectedBorderColor = Amber,
                        ),
                    )
                }
            }
        }

        when {
            state.loading && state.data.isEmpty() -> LoadingState(label = "Searching ${providerLabel(provider)}…")
            state.error != null -> ErrorState(state.error!!, onRetry = { viewModel.submitSearch() }, modifier = Modifier.padding(top = 32.dp))
            state.data.isNotEmpty() -> {
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(132.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(state.data, key = { it.id.provider + ":" + it.id.value }) { item ->
                        PosterCard(item = item, onClick = { viewModel.openDetails(item) }, cardWidth = 136)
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
