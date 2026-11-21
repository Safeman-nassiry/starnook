package com.starnook.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.starnook.app.ui.StarNookViewModel
import com.starnook.app.ui.navigation.StarNookAppShell
import com.starnook.app.ui.theme.StarNookTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as StarNookApplication
        setContent {
            val viewModel: StarNookViewModel = viewModel(
                factory = StarNookViewModel.Factory(app.container.repository),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            StarNookTheme(themeMode = uiState.preferences.themeMode) {
                StarNookAppShell(
                    state = uiState,
                    viewModel = viewModel,
                )
            }
        }
    }
}
