package com.reelweft.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

/** Shared, lightweight motion timings so the whole app moves at one pace. */
object Motion {
    const val Fast = 140
    const val Medium = 220
    const val Slow = 320
}

/**
 * Subtle press/focus feedback for tappable surfaces. TV focus gets a slightly
 * stronger lift so D-pad navigation is easy to follow from across the room.
 */
@Composable
fun rememberInteractionScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
    focusedScale: Float = 1.035f,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            focused -> focusedScale
            pressed -> pressedScale
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "interaction-scale",
    )
    return scale
}
