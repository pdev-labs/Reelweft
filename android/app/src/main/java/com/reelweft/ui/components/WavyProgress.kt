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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * A linear progress bar with a flat remaining track and a moving wavy liquid
 * fill for the downloaded portion. Pass null for [progress] when the total size
 * is unknown to show an indeterminate travelling wave.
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
        val barHeight = size.height * 0.58f
        val top = (size.height - barHeight) / 2f
        val bottom = top + barHeight
        val corner = CornerRadius(barHeight / 2f, barHeight / 2f)
        val barRect = Rect(0f, top, size.width, bottom)

        drawRoundRect(
            color = trackColor,
            topLeft = barRect.topLeft,
            size = barRect.size,
            cornerRadius = corner,
        )

        val clipShape = Path().apply {
            addRoundRect(RoundRect(barRect, corner))
        }
        val amplitude = barHeight * 0.34f
        val baseline = top + barHeight * 0.5f
        val wavelength = size.width.coerceAtLeast(1f) / 2.8f
        val step = (size.width / 84f).coerceAtLeast(1f)
        val phaseRad = phase * twoPi

        fun waveFill(shift: Float, ampScale: Float, alpha: Float, widthLimit: Float) {
            if (widthLimit <= 0f) return
            val path = Path()
            var x = 0f
            path.moveTo(0f, bottom)
            var first = true
            while (x <= widthLimit + step) {
                val px = x.coerceAtMost(widthLimit)
                val y = baseline + sin((px / wavelength) * twoPi + phaseRad + shift) * amplitude * ampScale
                if (first) {
                    path.lineTo(px, y)
                    first = false
                } else {
                    path.lineTo(px, y)
                }
                if (px >= widthLimit) break
                x += step
            }
            path.lineTo(widthLimit, bottom)
            path.close()
            clipPath(clipShape) {
                clipRect(left = 0f, top = 0f, right = widthLimit, bottom = size.height) {
                    drawPath(path, color = color.copy(alpha = alpha))
                }
            }
        }

        if (fraction == null) {
            // Indeterminate: a soft wavy fill runs across the track while a brighter
            // wave window keeps travelling so queued/preparing downloads feel alive.
            clipPath(clipShape) {
                val basePath = Path()
                var x = 0f
                basePath.moveTo(0f, bottom)
                while (x <= size.width + step) {
                    val y = baseline + sin((x / wavelength) * twoPi + phaseRad) * amplitude * 0.62f
                    basePath.lineTo(x, y)
                    x += step
                }
                basePath.lineTo(size.width, bottom)
                basePath.close()
                drawPath(basePath, color = color.copy(alpha = 0.28f))

                val windowWidth = size.width * 0.46f
                val travel = (phase * 1.35f) % 1f
                val start = -windowWidth + travel * (size.width + windowWidth)
                val left = start.coerceIn(0f, size.width)
                val right = (start + windowWidth).coerceIn(0f, size.width)
                if (right > left) {
                    clipRect(left = left, top = 0f, right = right, bottom = size.height) {
                        val brightPath = Path()
                        var bx = 0f
                        brightPath.moveTo(0f, bottom)
                        while (bx <= size.width + step) {
                            val y = baseline + sin((bx / wavelength) * twoPi + phaseRad + 0.8f) * amplitude
                            brightPath.lineTo(bx, y)
                            bx += step
                        }
                        brightPath.lineTo(size.width, bottom)
                        brightPath.close()
                        drawPath(brightPath, color = color)
                    }
                }
            }
        } else if (fraction > 0f) {
            val widthLimit = size.width * fraction
            waveFill(shift = 0f, ampScale = 1f, alpha = 1f, widthLimit = widthLimit)
            waveFill(shift = 1.6f, ampScale = 0.72f, alpha = 0.42f, widthLimit = widthLimit)
        }
    }
}
