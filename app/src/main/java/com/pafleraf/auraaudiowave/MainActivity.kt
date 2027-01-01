package com.pafleraf.auraaudiowave

import android.Manifest
import android.app.UiModeManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.pafleraf.auraaudiowave.core.domain.BackupImportMode
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.ui.mobile.MobileShell
import com.pafleraf.auraaudiowave.ui.theme.AuraAudioWaveTheme
import com.pafleraf.auraaudiowave.ui.tv.TvShell

class MainActivity : ComponentActivity() {
    private val viewModel: AuraAppViewModel by viewModels()
    private var pendingImportMode: BackupImportMode = BackupImportMode.MERGE

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* handled gracefully */ }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val json = viewModel.exportBackupJson()
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            } catch (_: Exception) {
                // Handled gracefully
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    viewModel.importBackupJson(text, pendingImportMode)
                }
            } catch (_: Exception) {
                // Handled gracefully
            }
        }

    private val openLocalVgmLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@registerForActivityResult
                val fileName = resolveDisplayName(uri) ?: "track.vgz"
                viewModel.importLocalVgmFile(bytes, fileName)
            } catch (_: Exception) {
                // Handled gracefully
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val uiModeManager = getSystemService(UI_MODE_SERVICE) as? UiModeManager
        val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        if (!isTelevision && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val state by viewModel.state.collectAsState()
            val playback by viewModel.playback.collectAsState()
            val search by viewModel.search.collectAsState()
            val zophar by viewModel.zophar.collectAsState()
            val palette by viewModel.palette.collectAsState()
            val isRefreshingChannels by viewModel.isRefreshingChannels.collectAsState()
            val transferServerUrl by viewModel.transferServerUrl.collectAsState()
            val statusBanner by viewModel.statusBanner.collectAsState()

            if (isTelevision) {
                TvShell(
                    state = state,
                    playback = playback,
                    search = search,
                    zophar = zophar,
                    palette = palette,
                    isRefreshingChannels = isRefreshingChannels,
                    transferServerUrl = transferServerUrl,
                    statusBanner = statusBanner,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipPrevious = viewModel::skipPrevious,
                    onSkipNext = viewModel::skipNext,
                    onSelectQueueIndex = { idx -> viewModel.selectQueueIndex(idx, autoPlay = true) },
                    onReorderQueue = viewModel::reorderQueue,
                    onRemoveFromQueue = viewModel::removeFromQueue,
                    onCycleSpeed = viewModel::cyclePlaybackSpeed,
                    onCycleSleepTimer = viewModel::cycleSleepTimer,
                    onSelectCompressor = viewModel::selectCompressorPreset,
                    onToggleTransferServer = viewModel::toggleTransferServer,
                    onSubscribeChannel = viewModel::subscribeToChannel,
                    onRefreshChannels = viewModel::refreshAllChannels,
                    onMarkChannelEpisodesSeen = viewModel::markChannelEpisodesSeen,
                    onPlayPlaylist = viewModel::playPlaylist,
                    onSaveQueueAsPlaylist = {
                        viewModel.createPlaylist(
                            name = "Cola TV (${TimeFormatting.localDateKey()})",
                            description = "Guardada desde Google TV",
                            tracks = state.queue,
                        )
                    },
                    onPlayHistoryItem = viewModel::playHistoryItem,
                    onLoadZopharSystems = viewModel::loadZopharSystemsIfNeeded,
                    onToggleZopharOnlyVgm = viewModel::toggleZopharOnlyVgm,
                    onSelectZopharSystem = viewModel::selectZopharSystem,
                    onZopharSearchQueryChange = viewModel::updateZopharSearchQuery,
                    onSearchZopharGames = viewModel::searchZopharGames,
                    onOpenZopharGame = viewModel::openZopharGame,
                    onCloseZopharGame = viewModel::closeZopharGame,
                    onPlayAllZopharTracks = viewModel::playZopharGameAllTracks,
                    onImportZopharArchive = viewModel::importZopharOriginalArchive,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onPerformSearch = viewModel::performSearch,
                    onPlayTrackNow = viewModel::playTrackNow,
                )
            } else {
                AuraAudioWaveTheme(
                    themeMode = state.themeMode,
                    nightDim = state.nightDimSettings,
                ) {
                    MobileShell(
                        state = state,
                        playback = playback,
                        search = search,
                        zophar = zophar,
                        palette = palette,
                        isRefreshingChannels = isRefreshingChannels,
                        transferServerUrl = transferServerUrl,
                        statusBanner = statusBanner,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onSeekTo = viewModel::seekTo,
                        onSeekRelative = viewModel::seekRelative,
                        onSelectQueueIndex = { idx -> viewModel.selectQueueIndex(idx, autoPlay = true) },
                        onReorderQueue = viewModel::reorderQueue,
                        onRemoveFromQueue = viewModel::removeFromQueue,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onCycleSpeed = viewModel::cyclePlaybackSpeed,
                        onCycleSleepTimer = viewModel::cycleSleepTimer,
                        onSelectCompressor = viewModel::selectCompressorPreset,
                        onSelectThemeMode = viewModel::selectThemeMode,
                        onTogglePureOled = viewModel::togglePureOled,
                        onToggleTransferServer = viewModel::toggleTransferServer,
                        onExportBackup = {
                            exportBackupLauncher.launch("auratube-backup-${TimeFormatting.localDateKey()}.json")
                        },
                        onImportBackup = { mode ->
                            pendingImportMode = mode
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        onSubscribeChannel = viewModel::subscribeToChannel,
                        onRefreshChannels = viewModel::refreshAllChannels,
                        onUnsubscribeChannel = viewModel::unsubscribeChannel,
                        onMarkChannelEpisodesSeen = viewModel::markChannelEpisodesSeen,
                        onCreatePlaylist = viewModel::createPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                        onPlayPlaylist = viewModel::playPlaylist,
                        onPlayHistoryItem = viewModel::playHistoryItem,
                        onClearHistory = viewModel::clearHistory,
                        onLoadZopharSystems = viewModel::loadZopharSystemsIfNeeded,
                        onToggleZopharOnlyVgm = viewModel::toggleZopharOnlyVgm,
                        onSelectZopharSystem = viewModel::selectZopharSystem,
                        onZopharSearchQueryChange = viewModel::updateZopharSearchQuery,
                        onSearchZopharGames = viewModel::searchZopharGames,
                        onOpenZopharGame = viewModel::openZopharGame,
                        onCloseZopharGame = viewModel::closeZopharGame,
                        onPlayAllZopharTracks = viewModel::playZopharGameAllTracks,
                        onImportZopharArchive = viewModel::importZopharOriginalArchive,
                        onOpenLocalVgmFile = { openLocalVgmLauncher.launch(arrayOf("*/*")) },
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onPerformSearch = viewModel::performSearch,
                        onPlayTrackNow = viewModel::playTrackNow,
                        onEnqueueTrack = viewModel::enqueueTrack,
                        onDismissBanner = viewModel::dismissBanner,
                        onDismissError = viewModel::dismissPlaybackError,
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

    private fun resolveDisplayName(uri: android.net.Uri): String? {
        return contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
}
