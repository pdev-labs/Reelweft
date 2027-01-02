package com.reelweft.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material You vertical waveform made of rounded bars that pulse like a sound
 * wave. Reused by the search-button mic and the custom voice-search dialog.
 */
@Composable
fun MaterialYouWaveform(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    barCount: Int = 5,
) {
    val transition = rememberInfiniteTransition(label = "voice-waves")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "voice-wave-phase",
    )
    Canvas(modifier) {
        if (size.width <= 0f || size.height <= 0f || barCount <= 0) return@Canvas
        val gap = size.width / (barCount * 2f)
        val barWidth = ((size.width - gap * (barCount + 1)) / barCount).coerceAtLeast(1f)
        val maxHeight = size.height
        for (index in 0 until barCount) {
            val angle = phase.toDouble() + index * 1.05 - 1.25
            val wave = (0.5 + 0.5 * sin(angle)).toFloat()
            val height = maxHeight * (0.24f + 0.76f * wave)
            val x = gap + index * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, (maxHeight - height) / 2f),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/**
 * Material You voice-search action: a tonal circular container holding a set
 * of vertically pulsing, rounded wave bars. It is a real focus target so TV
 * remotes can reach it with the D-pad.
 */
@Composable
fun MaterialYouVoiceSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusRingColor: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .size(56.dp)
            .semantics {
                contentDescription = "Voice search"
                role = Role.Button
            },
        enabled = enabled,
        shape = CircleShape,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        pressedScale = 0.92f,
        focusedScale = 1.06f,
        focusRingColor = focusRingColor,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MaterialYouWaveform(
                modifier = Modifier.size(width = 27.dp, height = 24.dp),
                color = LocalContentColor.current,
                barCount = 5,
            )
        }
    }
}
