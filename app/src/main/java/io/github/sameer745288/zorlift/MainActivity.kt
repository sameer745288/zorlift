package io.github.sameer745288.zorlift

import android.app.UiModeManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.domain.settings.Look
import io.github.sameer745288.zorlift.navigation.ZorliftNavigation

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Waits a moment, so that no weight is ever shown in the wrong unit.
            val current = state ?: return@setContent
            val look = current.lookAndFeel.look
            val isDark =
                when (look) {
                    Look.LIGHT -> false
                    Look.DARK -> true
                    Look.MATCH_PHONE -> isSystemInDarkTheme()
                }
            DisposableEffect(isDark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose {}
            }
            LaunchedEffect(look) { rememberForNextStart(look) }
            ZorliftTheme(darkTheme = isDark) {
                CompositionLocalProvider(
                    LocalUnits provides current.units,
                    LocalLargerNumbers provides current.lookAndFeel.largerNumbers,
                ) { ZorliftNavigation(isNew = current.isNew) }
            }
        }
    }

    /** Android draws the first moment of a start by itself, and would do that in the look of the phone. */
    private fun rememberForNextStart(look: Look) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
            when (look) {
                Look.LIGHT -> UiModeManager.MODE_NIGHT_NO
                Look.DARK -> UiModeManager.MODE_NIGHT_YES
                Look.MATCH_PHONE -> UiModeManager.MODE_NIGHT_AUTO
            },
        )
    }
}
