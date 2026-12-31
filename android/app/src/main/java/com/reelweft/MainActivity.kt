package com.reelweft

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reelweft.ui.AppViewModel
import com.reelweft.ui.ReelweftApp
import com.reelweft.ui.theme.ReelweftTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            ReelweftTheme(
                themeMode = appearance.themeMode,
                useDynamicColor = appearance.useDynamicColor,
            ) {
                ReelweftApp(viewModel)
            }
        }
    }
}
