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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pdevlabs.moviebox.data.CatalogItem
import com.pdevlabs.moviebox.ui.AppViewModel
import com.pdevlabs.moviebox.ui.HomeTab
import com.pdevlabs.moviebox.ui.components.ErrorState
import com.pdevlabs.moviebox.ui.components.LoadingState
import com.pdevlabs.moviebox.ui.components.PosterCard
import com.pdevlabs.moviebox.ui.theme.Amber
import com.pdevlabs.moviebox.ui.theme.InkCard
import com.pdevlabs.moviebox.ui.theme.Mist
import com.pdevlabs.moviebox.ui.theme.Muted
import com.pdevlabs.moviebox.ui.theme.OutlineSoft

@Composable
fun HomeScreen(viewModel: AppViewModel) {
    val state by viewModel.home.collectAsStateWithLifecycle()
    val update by viewModel.updateUi.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "MovieBox",
                        color = Mist,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x22FFC857))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text("ANDROID", color = Amber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Find something worth watching.", color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(InkCard)
                    .border(1.dp, OutlineSoft, RoundedCornerShape(16.dp))
                    .clickable { viewModel.selectTab(HomeTab.SEARCH) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Search movies, series and more", color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
            }
        }

        update.info?.let { info ->
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x1AFFC857))
                        .border(1.dp, Color(0x55FFC857), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Amber)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Development update available", color = Mist, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(info.versionName, color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { viewModel.selectTab(HomeTab.SETTINGS) }) {
                        Text("View", color = Amber, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        when {
            state.loading && state.data.isEmpty() -> item { LoadingState(Modifier.height(280.dp), "Finding something good…") }
            state.error != null && state.data.isEmpty() -> item { ErrorState(state.error!!, viewModel::loadHome) }
            state.data.isEmpty() -> item {
                Column {
                    Text("Nothing here yet", color = Mist, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Search to explore the catalogue.", color = Muted)
                }
            }
            else -> {
                val featured = state.data.first()
                item { FeaturedHero(featured) { viewModel.openDetails(featured) } }
                item {
                    Column {
                        Text("Top picks", color = Mist, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(state.data.drop(1), key = { it.id.provider + ":" + it.id.value }) { item ->
                                PosterCard(item = item, onClick = { viewModel.openDetails(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedHero(item: CatalogItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(InkCard)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color(0x220B0D10),
                        0.55f to Color(0x660B0D10),
                        1f to Color(0xF20B0D10),
                    ),
                ),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(20.dp),
            ) {
                Text("FEATURED", color = Amber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    item.title,
                    color = Mist,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(item.year, if (item.mediaType == "series") "Series" else "Movie").joinToString(" · ")
                Text(meta, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Color(0xFF1B1400)),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View details", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
