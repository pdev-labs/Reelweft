package com.reelweft.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.posterMinWidthDp
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.components.FocusSurface

@Composable
fun WatchlistScreen(viewModel: AppViewModel) {
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val layout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 1240.dp)
                .fillMaxSize(),
        ) {
        val columns = adaptiveColumnCount(
            availableWidthDp = (maxWidth - spacing.horizontal * 2f).value.toInt(),
            minItemWidthDp = posterMinWidthDp(layout.widthSize),
            spacingDp = 14,
            maxColumns = 7,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = spacing.padding(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FocusSurface(
                        onClick = { viewModel.selectTab(HomeTab.YOU) },
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                        pressedScale = 0.9f,
                        focusedScale = 1.08f,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to You",
                            tint = colors.onSurface,
                            modifier = Modifier.padding(12.dp).size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Watchlist", color = colors.onBackground, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (watchlist.isEmpty()) {
                                "Saved titles appear here."
                            } else {
                                "${watchlist.size} saved ${if (watchlist.size == 1) "title" else "titles"} on this device."
                            },
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            if (watchlist.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "state") {
                    EmptyState(
                        title = "Your watchlist is empty",
                        body = "Open any title and tap the bookmark button to save it here for later.",
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                items(watchlist, key = { it.key }, contentType = { "watchlist" }) { item ->
                    WatchlistPosterCard(
                        item = item,
                        onClick = { viewModel.openWatchlistItem(item) },
                        onRemove = { viewModel.removeWatchlistItem(item) },
                        onActions = { viewModel.openTitleActions(item.toCatalogItem()) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
        }
    }
}
