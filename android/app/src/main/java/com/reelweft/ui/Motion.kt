package com.reelweft.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shared, lightweight motion timings so the whole app moves at one pace. */
object Motion {
    const val Fast = 150
    const val Medium = 260
    const val Slow = 380
}

data class InteractionMotion(
    val scale: State<Float>,
    val focused: Boolean,
    val pressed: Boolean,
)

/**
 * Tracks press and TV/D-pad focus state with one spring so controls gain a
 * tactile press-down and a clear focus lift.
 */
@Composable
fun rememberInteractionMotion(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    focusedScale: Float = 1.045f,
): InteractionMotion {
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            focused -> focusedScale
            pressed -> pressedScale
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "interaction-scale",
    )
    return InteractionMotion(scale = scale, focused = focused, pressed = pressed)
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
): State<Float> = rememberInteractionMotion(
    interactionSource = interactionSource,
    enabled = enabled,
    pressedScale = pressedScale,
    focusedScale = focusedScale,
).scale

/** High-contrast outline used when a remote/D-pad has focus on a control. */
@Composable
fun Modifier.focusOutline(
    focused: Boolean,
    shape: Shape,
    width: Dp = 3.dp,
    color: Color? = null,
): Modifier {
    if (!focused) return this
    return border(width, color ?: MaterialTheme.colorScheme.primary, shape)
}
