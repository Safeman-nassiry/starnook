package com.starnook.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.starnook.app.core.GrowthAnalyticsTracker
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.ui.StarNookViewModel
import com.starnook.app.ui.i18n.ProvideAppLocale
import com.starnook.app.ui.navigation.StarNookAppShell
import com.starnook.app.ui.theme.StarNookTheme

class MainActivity : ComponentActivity() {

    private var deepLinkPlaceId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkPlaceId = parseDeepLinkPlaceId(intent)

        val app = application as StarNookApplication
        if (savedInstanceState == null) {
            app.container.growthTracker.recordMilestone(GrowthAnalyticsTracker.APP_OPEN)
        }
        app.container.growthTracker.recordDeepLinkAttribution(intent?.data)
        setContent {
            val viewModel: StarNookViewModel = viewModel(
                factory = StarNookViewModel.Factory(
                    repository = app.container.repository,
                    cloudSyncGateway = app.container.cloudSyncGateway,
                    authGateway = app.container.authGateway,
                    quotaGuard = app.container.quotaGuard,
                    errorTracker = app.container.errorTracker,
                    growthTracker = app.container.growthTracker,
                    appContext = app.applicationContext,
                ),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isDark = when (uiState.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            ProvideAppLocale(appLanguage = uiState.preferences.appLanguage) {
                StarNookTheme(themeMode = uiState.preferences.themeMode) {
                    StarNookAppShell(
                        state = uiState,
                        viewModel = viewModel,
                        authGateway = app.container.authGateway,
                        notificationManager = app.container.notificationManager,
                        appUpdateManager = app.container.appUpdateManager,
                        growthTracker = app.container.growthTracker,
                        pendingDeepLinkPlaceId = deepLinkPlaceId,
                        onConsumeDeepLink = { deepLinkPlaceId = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as? StarNookApplication)?.container?.growthTracker?.recordDeepLinkAttribution(intent.data)
        parseDeepLinkPlaceId(intent)?.let { deepLinkPlaceId = it }
    }

    companion object {
        fun parseDeepLinkPlaceId(intent: Intent?): String? {
            val data = intent?.data ?: return null
            return when {
                data.scheme == "starnook" && data.host == "place" ->
                    data.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
                data.scheme == "https" && data.host == "starnook.app" -> {
                    val segs = data.pathSegments
                    if (segs.size >= 2 && segs[0] == "place") segs[1].takeIf { it.isNotBlank() } else null
                }
                data.scheme == "https" && data.host == "safeman-nassiry.github.io" ->
                    data.getQueryParameter("place")?.takeIf { it.isNotBlank() }
                else -> null
            }
        }
    }
}
