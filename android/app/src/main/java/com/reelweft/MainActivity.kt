package com.reelweft

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Rational
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.TvDirectionKeyFilter
import com.reelweft.ui.ReelweftApp
import com.reelweft.ui.theme.ReelweftTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private val tvDirectionFilter = TvDirectionKeyFilter()

    private fun isTelevision(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
            Configuration.UI_MODE_TYPE_TELEVISION

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isTelevision() && tvDirectionFilter.shouldConsume(
                keyCode = event.keyCode,
                action = event.action,
                repeatCount = event.repeatCount,
                now = SystemClock.uptimeMillis(),
            )
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        tvDirectionFilter.reset()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        if (!hasFocus) tvDirectionFilter.reset()
        super.onWindowFocusChanged(hasFocus)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            ReelweftTheme(
                themeMode = appearance.themeMode,
                useDynamicColor = appearance.useDynamicColor,
            ) {
                ReelweftApp(
                    viewModel = viewModel,
                    onEnterPip = { enterReelweftPip() },
                )
            }
        }
    }

    fun enterReelweftPip(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (!viewModel.canEnterPictureInPicture()) return false
        if (isInPictureInPictureMode) return true
        return runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !isInPictureInPictureMode &&
            viewModel.canEnterPictureInPicture()
        ) {
            enterReelweftPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setPipMode(isInPictureInPictureMode)
    }
}
