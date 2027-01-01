package com.pafleraf.auraaudiowave

import android.app.UiModeManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pafleraf.auraaudiowave.ui.mobile.MobileShell
import com.pafleraf.auraaudiowave.ui.theme.AuraAudioWaveTheme
import com.pafleraf.auraaudiowave.ui.tv.TvShell

class MainActivity : ComponentActivity() {
    private val viewModel: AuraAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val uiModeManager = getSystemService(UI_MODE_SERVICE) as? UiModeManager
        val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        setContent {
            val state by viewModel.state.collectAsState()
            val statusBanner by viewModel.statusBanner.collectAsState()

            if (isTelevision) {
                TvShell(
                    state = state,
                    onSelectQueueIndex = viewModel::selectQueueIndex,
                    onSelectCompressor = viewModel::selectCompressorPreset,
                )
            } else {
                AuraAudioWaveTheme(
                    themeMode = state.themeMode,
                    nightDim = state.nightDimSettings,
                ) {
                    MobileShell(
                        state = state,
                        statusBanner = statusBanner,
                        onSelectQueueIndex = viewModel::selectQueueIndex,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onSelectCompressor = viewModel::selectCompressorPreset,
                        onSelectThemeMode = viewModel::selectThemeMode,
                        onTogglePureOled = viewModel::togglePureOled,
                        onDismissBanner = viewModel::dismissBanner,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                viewModel.enqueueSharedText(sharedText)
            }
        }
    }
}
