package com.reelweft.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefreshIndicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Pull-to-refresh container with a Material You/expressive refresh capsule:
 * it grows while pulled, turns as the threshold is crossed, and shows a wavy
 * primary-tinted circular spinner while reloading. The pull arrow morphs into
 * that spinner as the threshold is reached.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialYouPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        contentAlignment = contentAlignment,
        indicator = {
            MaterialYouRefreshIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialYouRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val pullProgress = state.distanceFraction.coerceIn(0f, 1f)
    val scale by animateFloatAsState(
        targetValue = if (isRefreshing) 1f else 0.62f + 0.38f * pullProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "reload-capsule-scale",
    )
    val targetMorph = if (isRefreshing) {
        1f
    } else {
        ((pullProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
    }
    val loadingMorph by animateFloatAsState(
        targetValue = targetMorph,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "reload-arrow-morph",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pullToRefreshIndicator(
                state = state,
                isRefreshing = isRefreshing,
                threshold = PullToRefreshDefaults.PositionalThreshold,
                shape = shape,
                containerColor = colors.primaryContainer,
                elevation = 7.dp,
            )
            .border(1.5.dp, colors.primary.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center,
    ) {
        // As the pull approaches the refresh threshold the downward arrow
        // rotates, shrinks and cross-morphs into the moving wavy spinner
        // instead of snapping from one icon to the other.
        if (loadingMorph < 0.99f) {
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = if (loadingMorph < 0.5f) "Pull to reload" else null,
                tint = colors.primary,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        alpha = (1f - loadingMorph).coerceIn(0f, 1f)
                        scaleX = 1f - 0.5f * loadingMorph
                        scaleY = 1f - 0.5f * loadingMorph
                        rotationZ = 180f * pullProgress
                    },
            )
        }
        if (loadingMorph > 0.01f) {
            WavyCircularProgressIndicator(
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        alpha = loadingMorph.coerceIn(0f, 1f)
                        val spinnerScale = 0.5f + 0.5f * loadingMorph
                        scaleX = spinnerScale
                        scaleY = spinnerScale
                    },
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.16f),
                strokeWidth = 3.dp,
            )
        }
    }
}
