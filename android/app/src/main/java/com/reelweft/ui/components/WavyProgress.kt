package com.reelweft.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Download progress drawn as two travelling wave lines instead of a flat bar.
 * Pass null for [progress] when the total size is unknown.
 */
@Composable
fun WavyProgressIndicator(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 16.dp,
) {
    val transition = rememberInfiniteTransition(label = "wavy-progress")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy-progress-phase",
    )
    val fraction = progress?.coerceIn(0f, 1f)
    val twoPi = (2f * PI).toFloat()

    Canvas(modifier.fillMaxWidth().height(height)) {
        val midY = size.height / 2f
        val amplitude = size.height * 0.2f
        val wavelength = size.width.coerceAtLeast(1f) / 3.1f
        val stroke = 3.dp.toPx()
        val phaseRad = phase * twoPi
        val step = (size.width / 72f).coerceAtLeast(1f)

        fun yAt(x: Float, shift: Float, ampScale: Float, yOffset: Float = 0f): Float =
            midY + yOffset + sin((x / wavelength) * twoPi + phaseRad + shift) * amplitude * ampScale

        fun wavePath(shift: Float, ampScale: Float, yOffset: Float = 0f): Path {
            val path = Path()
            var x = 0f
            while (x <= size.width + step) {
                val y = yAt(x, shift, ampScale, yOffset)
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            return path
        }

        val trackStyle = Stroke(
            width = stroke * 0.8f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val mainStyle = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val echoStyle = Stroke(
            width = stroke * 0.7f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        drawPath(
            path = wavePath(shift = 0f, ampScale = 0.5f),
            color = trackColor,
            style = trackStyle,
        )

        if (fraction == null) {
            drawPath(
                path = wavePath(shift = 0.4f, ampScale = 1f),
                color = color.copy(alpha = 0.92f),
                style = mainStyle,
            )
            drawPath(
                path = wavePath(shift = 1.9f, ampScale = 0.65f, yOffset = -stroke * 0.35f),
                color = color.copy(alpha = 0.42f),
                style = echoStyle,
            )
        } else if (fraction > 0f) {
            val endX = size.width * fraction
            clipRect(left = 0f, top = 0f, right = endX, bottom = size.height) {
                drawPath(
                    path = wavePath(shift = 0f, ampScale = 1f),
                    color = color,
                    style = mainStyle,
                )
                drawPath(
                    path = wavePath(shift = 1.5f, ampScale = 0.65f, yOffset = -stroke * 0.35f),
                    color = color.copy(alpha = 0.45f),
                    style = echoStyle,
                )
            }
            val dotX = endX.coerceIn(stroke, (size.width - stroke).coerceAtLeast(stroke))
            drawCircle(
                color = color,
                radius = stroke * 1.05f,
                center = Offset(dotX, yAt(dotX, 0f, 1f)),
            )
        }
    }
}
