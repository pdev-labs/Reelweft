package com.reelweft.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WidthSize { Compact, Medium, Expanded }

/** Height classes keep landscape phones and short split-screen windows usable. */
enum class HeightSize { Compact, Medium, Expanded }

data class WindowLayout(
    val widthSize: WidthSize,
    val heightSize: HeightSize,
    val widthDp: Int,
    val heightDp: Int,
    val isLandscape: Boolean,
    val isTelevision: Boolean,
)

/**
 * Screen padding shared by headers and content so a window resize or rotation
 * keeps them aligned. Narrow phones use tighter gutters; tablets get roomier
 * margins; short landscape windows shed vertical padding.
 */
data class AdaptiveSpacing(
    val horizontal: Dp,
    val top: Dp,
    val bottom: Dp,
    val section: Dp,
) {
    fun padding(bottomExtra: Dp = 0.dp): PaddingValues = PaddingValues(
        start = horizontal,
        end = horizontal,
        top = top,
        bottom = bottom + bottomExtra,
    )
}

/** Extra bottom scroll clearance for content that passes behind the floating dock. */
val LocalNavDockClearance = compositionLocalOf { 0.dp }

fun widthSizeFor(widthDp: Int): WidthSize = when {
    widthDp < 600 -> WidthSize.Compact
    widthDp < 840 -> WidthSize.Medium
    else -> WidthSize.Expanded
}

fun heightSizeFor(heightDp: Int): HeightSize = when {
    heightDp < 480 -> HeightSize.Compact
    heightDp < 900 -> HeightSize.Medium
    else -> HeightSize.Expanded
}

/**
 * Fits as many fixed-width items as the available width allows. Callers pass
 * the width left after horizontal padding, so a 320dp phone still gets two
 * poster columns while tablets and TVs grow up to [maxColumns].
 */
fun adaptiveColumnCount(
    availableWidthDp: Int,
    minItemWidthDp: Int,
    spacingDp: Int,
    maxColumns: Int,
): Int {
    if (availableWidthDp <= 0 || minItemWidthDp <= 0) return 1
    val gap = spacingDp.coerceAtLeast(0)
    val stride = minItemWidthDp + gap
    return ((availableWidthDp + gap) / stride).coerceIn(1, maxColumns.coerceAtLeast(1))
}

/** Poster cards get slightly denser minimums on narrow phones and TVs. */
fun posterMinWidthDp(widthSize: WidthSize): Int = when (widthSize) {
    WidthSize.Compact -> 120
    WidthSize.Medium -> 126
    WidthSize.Expanded -> 138
}

/** Width classes used across phones, foldables, tablets and Android TV. */
@Composable
fun rememberWindowLayout(): WindowLayout {
    val configuration = LocalConfiguration.current
    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    val orientation = configuration.orientation
    val uiMode = configuration.uiMode
    return remember(widthDp, heightDp, orientation, uiMode) {
        WindowLayout(
            widthSize = widthSizeFor(widthDp),
            heightSize = heightSizeFor(heightDp),
            widthDp = widthDp,
            heightDp = heightDp,
            isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE,
            isTelevision = (uiMode and Configuration.UI_MODE_TYPE_MASK) ==
                Configuration.UI_MODE_TYPE_TELEVISION,
        )
    }
}

@Composable
fun rememberWidthSize(): WidthSize = rememberWindowLayout().widthSize

@Composable
fun rememberIsTelevision(): Boolean = rememberWindowLayout().isTelevision

@Composable
fun rememberAdaptiveSpacing(): AdaptiveSpacing {
    val layout = rememberWindowLayout()
    val horizontal = when {
        layout.widthDp < 360 -> 14.dp
        layout.widthSize == WidthSize.Compact -> 16.dp
        layout.widthSize == WidthSize.Medium -> 24.dp
        else -> 32.dp
    }
    val top = if (layout.heightSize == HeightSize.Compact) 12.dp else 24.dp
    val bottom = if (layout.heightSize == HeightSize.Compact) 24.dp else 40.dp
    val section = if (layout.widthSize == WidthSize.Compact) 16.dp else 20.dp
    return remember(horizontal, top, bottom, section) {
        AdaptiveSpacing(horizontal, top, bottom, section)
    }
}

/** Large headers shrink in short landscape windows so content stays visible. */
@Composable
fun rememberScreenTitleStyle(): TextStyle {
    val layout = rememberWindowLayout()
    return if (layout.heightSize == HeightSize.Compact) {
        MaterialTheme.typography.headlineMedium
    } else {
        MaterialTheme.typography.displaySmall
    }
}
