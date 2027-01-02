package com.reelweft.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.HomeTab
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberWindowLayout
import com.reelweft.ui.components.EmptyState
import com.reelweft.ui.components.FocusSurface
import com.reelweft.ui.components.FocusTextButton

@Composable
fun WatchHistoryScreen(viewModel: AppViewModel) {
    val history by viewModel.watchHistory.collectAsStateWithLifecycle()
    val resumingKey by viewModel.resumingWatchKey.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val layout = rememberWindowLayout()
    val spacing = rememberAdaptiveSpacing()
    val narrow = layout.widthDp < 420
    var confirmClear by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize(),
            contentPadding = spacing.padding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header", contentType = "header") {
                Column {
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
                    Column(Modifier.weight(1f)) {
                        Text("Watch history", color = colors.onBackground, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Everything watched on this device, newest first.",
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (history.isNotEmpty() && !narrow) {
                        FocusTextButton(onClick = { confirmClear = true }) { Text("Clear all") }
                    }
                }
                if (history.isNotEmpty() && narrow) {
                    FocusTextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Clear all") }
                }
                }
            }

            if (history.isEmpty()) {
                item(key = "empty", contentType = "state") {
                    EmptyState(
                        title = "No watch history yet",
                        body = "Start a title and Reelweft remembers where you left off.",
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                items(history, key = { it.key }, contentType = { "history" }) { entry ->
                    WatchHistoryRow(
                        entry = entry,
                        resuming = resumingKey == entry.key,
                        onClick = { viewModel.resumeWatchEntry(entry) },
                        onRemove = { viewModel.removeWatchHistory(entry) },
                        onActions = { viewModel.openTitleActions(entry.toCatalogItem()) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear watch history?") },
            text = { Text("All watch history and continue-watching progress on this device will be removed. Your watchlist and downloads stay.") },
            confirmButton = {
                FocusTextButton(
                    onClick = {
                        viewModel.clearWatchHistory()
                        confirmClear = false
                    },
                ) { Text("Clear all") }
            },
            dismissButton = {
                FocusTextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }
}
