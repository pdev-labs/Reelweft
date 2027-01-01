package com.reelweft.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

enum class WidthSize { Compact, Medium, Expanded }

/** Width classes used across phones, foldables, tablets and Android TV. */
@Composable
fun rememberWidthSize(): WidthSize {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp < 600 -> WidthSize.Compact
        widthDp < 840 -> WidthSize.Medium
        else -> WidthSize.Expanded
    }
}

@Composable
fun rememberIsTelevision(): Boolean {
    val configuration = LocalConfiguration.current
    return (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
        Configuration.UI_MODE_TYPE_TELEVISION
}
