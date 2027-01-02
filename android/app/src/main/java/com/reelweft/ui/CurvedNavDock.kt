package com.reelweft.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private val DockBodyHeight = 62.dp
internal val DockTotalHeight = 76.dp
internal val DockBottomMargin = 8.dp
private val DockSidePadding = 12.dp
private val DockCornerRadius = 22.dp
private val DockBumpHeight = 8.dp
private val DockBumpHalfWidth = 22.dp

data class NavDestination(
    val tab: HomeTab,
    val label: String,
    val icon: ImageVector,
)

/**
 * Floating curved bottom dock used on compact layouts. Its top edge has a
 * soft rise that follows the selected tab with spring motion. The shape is
 * updated in the draw layer, so the animation stays smooth without
 * recomposing the dock on every frame.
 */
@Composable
fun CurvedNavDock(
    destinations: List<NavDestination>,
    selectedTab: HomeTab,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<HomeTab, Int> = emptyMap(),
) {
    val colors = MaterialTheme.colorScheme
    val selectedIndex = destinations.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)
    val curvePosition = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = 750f,
        ),
        label = "dock-curve",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = DockBottomMargin)
            .height(DockTotalHeight),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    this.shape = CurvedDockShape(
                        selectedFraction = curvePosition.value,
                        count = destinations.size,
                    )
                    clip = true
                    shadowElevation = 8.dp.toPx()
                }
                .background(colors.surfaceContainer)
                .drawWithContent {
                    drawContent()
                    val borderPath = buildCurvedDockPath(
                        size = size,
                        selectedFraction = curvePosition.value,
                        count = destinations.size,
                        density = this,
                    )
                    drawPath(
                        path = borderPath,
                        color = colors.outlineVariant.copy(alpha = 0.45f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(DockBodyHeight)
                    .padding(horizontal = DockSidePadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEachIndexed { index, destination ->
                    CurvedNavItem(
                        destination = destination,
                        selected = index == selectedIndex,
                        onClick = { onSelect(destination.tab) },
                        badge = badges[destination.tab] ?: 0,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun CurvedNavItem(
    destination: NavDestination,
    selected: Boolean,
    onClick: () -> Unit,
    badge: Int = 0,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val selection = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = 800f,
        ),
        label = "nav-item-selection",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) colors.onSurface else colors.onSurfaceVariant,
        animationSpec = tween(Motion.Medium),
        label = "nav-label-color",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        animationSpec = tween(Motion.Medium),
        label = "nav-icon-color",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val motion = rememberInteractionMotion(
        interactionSource = interactionSource,
        pressedScale = 0.93f,
        focusedScale = 1.04f,
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            }
            .then(
                if (motion.focused) {
                    Modifier.border(3.dp, colors.primary, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                },
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(width = 52.dp, height = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val selectionValue = selection.value
                            val scale = 0.55f + 0.45f * selectionValue
                            scaleX = scale
                            scaleY = scale
                            alpha = selectionValue
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.secondaryContainer),
                )
                Icon(
                    destination.icon,
                    contentDescription = destination.label,
                    tint = iconColor,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            val scale = 0.94f + 0.1f * selection.value
                            scaleX = scale
                            scaleY = scale
                        },
                )
                if (badge > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-3).dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ) {
                        Text(
                            if (badge > 99) "99+" else badge.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                destination.label,
                color = labelColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/**
 * Builds a rounded dock outline whose top edge rises smoothly around the
 * currently selected tab. Kept as a real Shape so elevation, shadow, clip
 * and border all follow the curve.
 */
private fun buildCurvedDockPath(
    size: Size,
    selectedFraction: Float,
    count: Int,
    density: Density,
): Path {
    val path = Path()
    with(density) {
        val width = size.width
        val bottom = size.height
        val bodyHeight = DockBodyHeight.toPx()
        val top = bottom - bodyHeight
        val radius = DockCornerRadius.toPx().coerceAtMost(width / 2f)
        val sidePadding = DockSidePadding.toPx()
        val bumpHeight = DockBumpHeight.toPx()
        val tabCount = count.coerceAtLeast(1)
        val usableWidth = (width - sidePadding * 2f).coerceAtLeast(1f)
        val fraction = selectedFraction.coerceIn(0f, (tabCount - 1).toFloat())
        val bumpCenter = sidePadding + usableWidth * (fraction + 0.5f) / tabCount.toFloat()
        val bumpHalf = minOf(
            DockBumpHalfWidth.toPx(),
            (bumpCenter - radius).coerceAtLeast(radius * 0.15f),
            ((width - radius) - bumpCenter).coerceAtLeast(radius * 0.15f),
        )

        path.moveTo(radius, bottom)
        path.lineTo(width - radius, bottom)
        path.arcTo(
            Rect(width - 2f * radius, bottom - 2f * radius, width, bottom),
            startAngleDegrees = 90f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )
        path.lineTo(width, top + radius)
        path.arcTo(
            Rect(width - 2f * radius, top, width, top + 2f * radius),
            startAngleDegrees = 0f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )

        // Top edge, right to left, with a smooth bump around the active tab.
        val steps = 56
        for (step in 1..steps) {
            val t = step.toFloat() / steps.toFloat()
            val x = (width - radius) + (radius - (width - radius)) * t
            val distance = abs(x - bumpCenter)
            val rise = if (distance >= bumpHalf) {
                0f
            } else {
                val u = 1f - distance / bumpHalf
                u * u * (3f - 2f * u)
            }
            path.lineTo(x, top - bumpHeight * rise)
        }

        path.arcTo(
            Rect(0f, top, 2f * radius, top + 2f * radius),
            startAngleDegrees = -90f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )
        path.lineTo(0f, bottom - radius)
        path.arcTo(
            Rect(0f, bottom - 2f * radius, 2f * radius, bottom),
            startAngleDegrees = 180f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )
        path.close()
    }
    return path
}

private class CurvedDockShape(
    private val selectedFraction: Float,
    private val count: Int,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Generic(
        buildCurvedDockPath(
            size = size,
            selectedFraction = selectedFraction,
            count = count,
            density = density,
        ),
    )
}
