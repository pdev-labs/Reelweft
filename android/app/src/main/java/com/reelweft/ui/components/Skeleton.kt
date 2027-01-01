package com.reelweft.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.reelweft.ui.LocalNavDockClearance

@Composable
fun rememberSkeletonBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    val base = colors.surfaceContainerHigh
    val highlight = lerp(base, colors.onSurface, 0.11f)
    val transition = rememberInfiniteTransition(label = "skeleton-shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeleton-shimmer-progress",
    )
    val sweep = with(LocalDensity.current) { 460.dp.toPx() }
    val x = -sweep + progress * (sweep * 2f)
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(x, 0f),
        end = Offset(x + sweep, 0f),
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    brush: Brush = rememberSkeletonBrush(),
    shape: Shape = RoundedCornerShape(12.dp),
) {
    Box(modifier.clip(shape).background(brush))
}

@Composable
fun SkeletonPosterCard(
    modifier: Modifier = Modifier,
    brush: Brush = rememberSkeletonBrush(),
) {
    Column(modifier) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            brush = brush,
            shape = MaterialTheme.shapes.large,
        )
        Spacer(Modifier.height(8.dp))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(0.88f).height(14.dp),
            brush = brush,
            shape = RoundedCornerShape(6.dp),
        )
        Spacer(Modifier.height(6.dp))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(0.48f).height(11.dp),
            brush = brush,
            shape = RoundedCornerShape(6.dp),
        )
    }
}

@Composable
fun HomeLoadingSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        val columns = (maxWidth / 154.dp).toInt().coerceIn(2, 6)
        Column(Modifier.fillMaxWidth()) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth().aspectRatio(if (wide) 2.15f else 16f / 11f),
                brush = brush,
                shape = MaterialTheme.shapes.extraLarge,
            )
            Spacer(Modifier.height(20.dp))
            SkeletonBox(
                modifier = Modifier.width(150.dp).height(22.dp),
                brush = brush,
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(Modifier.height(14.dp))
            repeat(2) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    repeat(columns) {
                        SkeletonPosterCard(
                            modifier = Modifier.weight(1f),
                            brush = brush,
                        )
                    }
                }
                if (row == 0) Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
fun PosterGridSkeleton(
    label: String,
    modifier: Modifier = Modifier,
) {
    val brush = rememberSkeletonBrush()
    val dockClearance = LocalNavDockClearance.current
    val placeholders = remember { (0 until 12).toList() }
    Column(modifier.fillMaxSize()) {
        if (label.isNotBlank()) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(138.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp + dockClearance),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            userScrollEnabled = false,
        ) {
            items(placeholders) { index ->
                SkeletonPosterCard(
                    modifier = Modifier.fillMaxWidth(),
                    brush = brush,
                )
            }
        }
    }
}

@Composable
fun DetailsLoadingSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.size(44.dp), brush = brush, shape = CircleShape)
                Spacer(Modifier.width(14.dp))
                SkeletonBox(
                    Modifier.width(140.dp).height(16.dp),
                    brush = brush,
                    shape = RoundedCornerShape(6.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Row {
                SkeletonBox(
                    modifier = Modifier.width(124.dp).height(186.dp),
                    brush = brush,
                    shape = MaterialTheme.shapes.large,
                )
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    SkeletonBox(
                        Modifier.fillMaxWidth(0.92f).height(26.dp),
                        brush = brush,
                        shape = RoundedCornerShape(8.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonBox(
                        Modifier.fillMaxWidth(0.62f).height(26.dp),
                        brush = brush,
                        shape = RoundedCornerShape(8.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    SkeletonBox(
                        Modifier.width(110.dp).height(13.dp),
                        brush = brush,
                        shape = RoundedCornerShape(6.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            SkeletonBox(
                                Modifier.width(66.dp).height(28.dp),
                                brush = brush,
                                shape = CircleShape,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    repeat(3) { line ->
                        SkeletonBox(
                            Modifier.fillMaxWidth(if (line == 2) 0.7f else 1f).height(13.dp),
                            brush = brush,
                            shape = RoundedCornerShape(6.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    SkeletonBox(
                        Modifier.weight(1f).height(52.dp),
                        brush = brush,
                        shape = MaterialTheme.shapes.large,
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            SkeletonBox(
                Modifier.width(130.dp).height(20.dp),
                brush = brush,
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(Modifier.height(14.dp))
            repeat(3) {
                SkeletonBox(
                    Modifier.fillMaxWidth().height(72.dp),
                    brush = brush,
                    shape = MaterialTheme.shapes.large,
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
