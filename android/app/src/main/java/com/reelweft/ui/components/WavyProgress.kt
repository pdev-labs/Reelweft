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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val TWO_PI_F = (2.0 * PI).toFloat()

/**
 * Material You wavy linear progress: a slim rounded track with a stop-indicator
 * dot and an animated wavy stroke for the completed portion. Pass null for
 * [progress] to show a travelling wavy segment while the total size is unknown.
 */
@Composable
fun WavyProgressIndicator(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 18.dp,
) {
    val transition = rememberInfiniteTransition(label = "wavy-progress")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy-progress-phase",
    )
    val fraction = progress?.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val phaseValue = phase.value
        val stroke = 4.dp.toPx().coerceAtMost(size.height * 0.30f)
        val dotRadius = stroke * 0.62f
        val centerY = size.height / 2f
        val startX = stroke / 2f
        val dotCenterX = size.width - dotRadius
        val lineEnd = size.width - dotRadius * 2f
        val amplitude = ((size.height - stroke) / 2f) * 0.82f
        val wavelength = (size.width / 10f).coerceAtLeast(18.dp.toPx())
        val phaseRad = phaseValue * TWO_PI_F

        fun drawWave(segStart: Float, segEnd: Float) {
            if (segEnd <= segStart) return
            val path = Path()
            val step = 2.dp.toPx().coerceAtLeast(1f)
            var x = segStart
            var first = true
            while (x < segEnd) {
                val y = centerY + sin(((x - startX) / wavelength) * TWO_PI_F + phaseRad) * amplitude
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += step
            }
            val endY = centerY + sin(((segEnd - startX) / wavelength) * TWO_PI_F + phaseRad) * amplitude
            if (first) path.moveTo(segEnd, endY) else path.lineTo(segEnd, endY)
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        if (fraction == null) {
            drawLine(
                color = trackColor,
                start = Offset(startX, centerY),
                end = Offset(lineEnd, centerY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val trackWidth = (lineEnd - startX).coerceAtLeast(1f)
            val segmentWidth = max(trackWidth * 0.34f, stroke * 3f)
            val span = trackWidth + segmentWidth
            val segmentStart = startX - segmentWidth + phaseValue * span
            val segmentEnd = segmentStart + segmentWidth
            drawWave(
                segStart = segmentStart.coerceAtLeast(startX),
                segEnd = segmentEnd.coerceAtMost(lineEnd),
            )
        } else {
            val activeEnd = startX + (lineEnd - startX) * fraction
            if (fraction > 0f) {
                drawWave(startX, activeEnd)
            }
            if (fraction < 1f) {
                drawLine(
                    color = trackColor,
                    start = Offset(activeEnd.coerceAtLeast(startX), centerY),
                    end = Offset(lineEnd, centerY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
        drawCircle(color = color, radius = dotRadius, center = Offset(dotCenterX, centerY))
    }
}

/**
 * Material You wavy circular spinner. A rotating wavy arc runs over a slim
 * rounded track, matching the look of the wavy linear download progress.
 */
@Composable
fun WavyCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
    strokeWidth: Dp = 3.dp,
) {
    val transition = rememberInfiniteTransition(label = "wavy-spinner")
    val rotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy-spinner-rotation",
    )
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy-spinner-phase",
    )
    Canvas(modifier) {
        val rotationValue = rotation.value
        val phaseValue = phase.value
        val stroke = strokeWidth.toPx()
        val amplitude = stroke * 0.72f
        val radius = size.minDimension / 2f - stroke / 2f - amplitude
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = trackColor,
            radius = radius,
            center = center,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        val sweep = 250f
        val startAngle = rotationValue - 90f
        val phaseRad = phaseValue * TWO_PI_F
        val cycles = 4.2f
        val steps = 72
        val path = Path()
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val angleDeg = startAngle + sweep * t
            val angleRad = (angleDeg * PI / 180.0).toFloat()
            val taper = min(1f, t / 0.07f) * min(1f, (1f - t) / 0.07f)
            val wave = sin(t * cycles * TWO_PI_F + phaseRad) * amplitude * taper
            val r = radius + wave
            val x = center.x + cos(angleRad) * r
            val y = center.y + sin(angleRad) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
