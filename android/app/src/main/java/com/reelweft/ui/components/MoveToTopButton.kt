package com.reelweft.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.reelweft.ui.Motion

/**
 * Circular floating arrow for long, endless feeds. Fades and scales in once the
 * list has scrolled away from the first items, and animates the grid back to the top.
 */
@Composable
fun MoveToTopButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(Motion.Medium)) +
            scaleIn(tween(Motion.Medium), initialScale = 0.82f),
        exit = fadeOut(tween(Motion.Fast)) +
            scaleOut(tween(Motion.Fast), targetScale = 0.82f),
    ) {
        val colors = MaterialTheme.colorScheme
        FocusSurface(
            onClick = onClick,
            shape = CircleShape,
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            pressedScale = 0.9f,
            focusedScale = 1.06f,
        ) {
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = "Move to top",
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
