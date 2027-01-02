package com.reelweft.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.reelweft.ui.LocalNavDockClearance
import com.reelweft.ui.adaptiveColumnCount
import com.reelweft.ui.posterMinWidthDp
import com.reelweft.ui.rememberAdaptiveSpacing
import com.reelweft.ui.rememberWindowLayout

@Composable
fun rememberSkeletonPhase(): State<Float> {
    val transition = rememberInfiniteTransition(label = "skeleton-shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeleton-shimmer-progress",
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    phase: State<Float> = rememberSkeletonPhase(),
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val colors = MaterialTheme.colorScheme
    val base = colors.surfaceContainerHigh
    val highlight = lerp(base, colors.onSurface, 0.11f)
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                // Read the animation in the draw phase so the shimmer redraws
                // without recomposing the skeleton each frame.
                val progress = phase.value
                val sweep = 460.dp.toPx()
                val x = -sweep + progress * (sweep * 2f)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(base, highlight, base),
                        start = Offset(x, 0f),
                        end = Offset(x + sweep, 0f),
                    ),
                )
            },
    )
}

@Composable
fun SkeletonPosterCard(
    modifier: Modifier = Modifier,
    phase: State<Float> = rememberSkeletonPhase(),
) {
    Column(modifier) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            phase = phase,
            shape = MaterialTheme.shapes.large,
        )
        Spacer(Modifier.height(8.dp))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(0.88f).height(14.dp),
            phase = phase,
            shape = RoundedCornerShape(6.dp),
        )
        Spacer(Modifier.height(6.dp))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(0.48f).height(11.dp),
            phase = phase,
            shape = RoundedCornerShape(6.dp),
        )
    }
}

@Composable
fun HomeLoadingSkeleton(modifier: Modifier = Modifier) {
    val phase = rememberSkeletonPhase()
    val layout = rememberWindowLayout()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        val columns = adaptiveColumnCount(
            availableWidthDp = maxWidth.value.toInt(),
            minItemWidthDp = when {
                maxWidth < 600.dp -> 120
                maxWidth < 840.dp -> 130
                else -> 142
            },
            spacingDp = 14,
            maxColumns = if (layout.widthSize == com.reelweft.ui.WidthSize.Expanded) 7 else 6,
        )
        Column(Modifier.fillMaxWidth()) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth().aspectRatio(if (wide) 2.15f else 16f / 11f),
                phase = phase,
                shape = MaterialTheme.shapes.extraLarge,
            )
            Spacer(Modifier.height(20.dp))
            SkeletonBox(
                modifier = Modifier.width(150.dp).height(22.dp),
                phase = phase,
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
                            phase = phase,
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
    val phase = rememberSkeletonPhase()
    val spacing = rememberAdaptiveSpacing()
    val layout = rememberWindowLayout()
    val dockClearance = LocalNavDockClearance.current
    val placeholders = remember { (0 until 12).toList() }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val columns = adaptiveColumnCount(
            availableWidthDp = (maxWidth - spacing.horizontal * 2f).value.toInt(),
            minItemWidthDp = posterMinWidthDp(layout.widthSize),
            spacingDp = 14,
            maxColumns = 7,
        )
        Column(Modifier.fillMaxSize()) {
            if (label.isNotBlank()) {
                Text(
                    label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(
                        start = spacing.horizontal,
                        end = spacing.horizontal,
                        top = if (layout.heightDp < 480) 8.dp else 14.dp,
                    ),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = spacing.horizontal,
                    end = spacing.horizontal,
                    top = 12.dp,
                    bottom = spacing.bottom + dockClearance,
                ),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                userScrollEnabled = false,
            ) {
                items(placeholders) { _ ->
                    SkeletonPosterCard(
                        modifier = Modifier.fillMaxWidth(),
                        phase = phase,
                    )
                }
            }
        }
    }
}

@Composable
fun DetailsLoadingSkeleton(modifier: Modifier = Modifier) {
    val phase = rememberSkeletonPhase()
    val spacing = rememberAdaptiveSpacing()
    val layout = rememberWindowLayout()
    val compact = layout.widthSize == com.reelweft.ui.WidthSize.Compact
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize(),
        ) {
        val posterWidth = if (compact) 108.dp else 124.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.horizontal, vertical = spacing.top / 2f),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.size(44.dp), phase = phase, shape = CircleShape)
                Spacer(Modifier.width(14.dp))
                SkeletonBox(
                    Modifier.width(140.dp).height(16.dp),
                    phase = phase,
                    shape = RoundedCornerShape(6.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Row {
                SkeletonBox(
                    modifier = Modifier.width(posterWidth).height(posterWidth * 1.5f),
                    phase = phase,
                    shape = MaterialTheme.shapes.large,
                )
                Spacer(Modifier.width(if (compact) 14.dp else 18.dp))
                Column(Modifier.weight(1f)) {
                    SkeletonBox(
                        Modifier.fillMaxWidth(0.92f).height(26.dp),
                        phase = phase,
                        shape = RoundedCornerShape(8.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonBox(
                        Modifier.fillMaxWidth(0.62f).height(26.dp),
                        phase = phase,
                        shape = RoundedCornerShape(8.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    SkeletonBox(
                        Modifier.width(110.dp).height(13.dp),
                        phase = phase,
                        shape = RoundedCornerShape(6.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            SkeletonBox(
                                Modifier.weight(1f).height(28.dp),
                                phase = phase,
                                shape = CircleShape,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    repeat(3) { line ->
                        SkeletonBox(
                            Modifier.fillMaxWidth(if (line == 2) 0.7f else 1f).height(13.dp),
                            phase = phase,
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
                        phase = phase,
                        shape = MaterialTheme.shapes.large,
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            SkeletonBox(
                Modifier.width(130.dp).height(20.dp),
                phase = phase,
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(Modifier.height(14.dp))
            repeat(3) {
                SkeletonBox(
                    Modifier.fillMaxWidth().height(72.dp),
                    phase = phase,
                    shape = MaterialTheme.shapes.large,
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        }
    }
}
