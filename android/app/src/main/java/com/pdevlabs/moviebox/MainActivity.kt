package com.pdevlabs.moviebox

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.pdevlabs.moviebox.ui.AppViewModel
import com.pdevlabs.moviebox.ui.MovieBoxApp
import com.pdevlabs.moviebox.ui.theme.MovieBoxTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            MovieBoxTheme {
                MovieBoxApp(viewModel)
            }
        }
    }
}
