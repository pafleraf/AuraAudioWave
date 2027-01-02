package com.pafleraf.auraaudiowave

import android.app.Application
import android.content.ComponentName
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.pafleraf.auraaudiowave.audio.AuraPlaybackService
import com.pafleraf.auraaudiowave.core.AuraJson
import com.pafleraf.auraaudiowave.core.domain.BackupImportMode
import com.pafleraf.auraaudiowave.core.domain.LibraryBackupService
import com.pafleraf.auraaudiowave.core.domain.LibraryDomain
import com.pafleraf.auraaudiowave.core.domain.PlaybackAdapterKind
import com.pafleraf.auraaudiowave.core.domain.PlaybackDomain
import com.pafleraf.auraaudiowave.core.domain.PrevTrackAction
import com.pafleraf.auraaudiowave.core.domain.ResolvedAudioSource
import com.pafleraf.auraaudiowave.core.domain.YouTubeIDExtractor
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorPreset
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorSettings
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.PlaybackSpeedOptions
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.models.SleepTimerOption
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import com.pafleraf.auraaudiowave.core.models.TimeFormatting
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.ZopharDirectoryPage
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem
import com.pafleraf.auraaudiowave.core.persistence.LocalPersistenceStore
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import com.pafleraf.auraaudiowave.data.youtube.YouTubeAudioRepository
import com.pafleraf.auraaudiowave.data.youtube.YouTubeChannelService
import com.pafleraf.auraaudiowave.data.zophar.ZopharMusicService
import com.pafleraf.auraaudiowave.transfer.LocalTransferServer
import com.pafleraf.auraaudiowave.ui.theme.ArtworkPaletteExtractor
import com.pafleraf.auraaudiowave.ui.theme.AuraCyan
import com.pafleraf.auraaudiowave.ui.theme.AuraPaletteColors
import com.pafleraf.auraaudiowave.ui.theme.AuraViolet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File

data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolvingStream: Boolean = false,
    val isLiveStream: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeCodecLabel: String? = null,
    val activeBitrateKbps: Int? = null,
    val sleepTimer: SleepTimerOption = SleepTimerOption.Off,
    val sleepTimerRemainingSec: Int? = null,
    val errorMessage: String? = null,
)

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<Track> = emptyList(),
    val errorMessage: String? = null,
)

data class ZopharUiState(
    val systems: List<ZopharSystem> = emptyList(),
    val onlyVgmSystems: Boolean = true,
    val selectedSystem: ZopharSystem? = null,
    val directoryPage: ZopharDirectoryPage? = null,
    val selectedGame: ZopharGamePage? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isImportingArchive: Boolean = false,
    val errorMessage: String? = null,
)

class AuraAppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalPersistenceStore(
        baseDirectory = File(application.filesDir, "AuraAudioWave"),
        vgmCacheDirectory = File(application.cacheDir, "AuraAudioWaveVGM"),
    )
    private val youtubeRepo = YouTubeAudioRepository()
    private val channelService = YouTubeChannelService()
    private val zopharService = ZopharMusicService()

    var pendingImportMode: BackupImportMode = BackupImportMode.MERGE

    private val stateLoaded = CompletableDeferred<Unit>()
    private val saveChannel = Channel<PersistedAppState>(Channel.CONFLATED)

    private val _state = MutableStateFlow(PersistedAppState.initialDefault())
    val state: StateFlow<PersistedAppState> = _state.asStateFlow()

    private val _zophar = MutableStateFlow(ZopharUiState())
    val zophar: StateFlow<ZopharUiState> = _zophar.asStateFlow()

    private val _isRefreshingChannels = MutableStateFlow(false)
    val isRefreshingChannels: StateFlow<Boolean> = _isRefreshingChannels.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackUiState())
    val playback: StateFlow<PlaybackUiState> = _playback.asStateFlow()

    private val _search = MutableStateFlow(SearchUiState())
    val search: StateFlow<SearchUiState> = _search.asStateFlow()

    private val _palette = MutableStateFlow(AuraPaletteColors(AuraCyan, AuraViolet))
    val palette: StateFlow<AuraPaletteColors> = _palette.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _transferServerUrl = MutableStateFlow<String?>(null)
    val transferServerUrl: StateFlow<String?> = _transferServerUrl.asStateFlow()

    private val transferServer = LocalTransferServer(
        onYouTubeUrlReceived = { url, playNow ->
            viewModelScope.launch {
                enqueueOrPlayUrl(url, playNow = playNow)
            }
        },
        onBackupJsonReceived = { json, mode ->
            importBackupJson(json, mode)
        },
    )

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var activeTrackIdLoaded: String? = null
    private var loadTrackJob: Job? = null
    private var paletteJob: Job? = null
    private var searchJob: Job? = null
    private var zopharJob: Job? = null
    private var retriedCurrentTrack = false
    private var sleepTimerEndAtMs: Long? = null
    private var accumulatedListenTicks = 0

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playback.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _playback.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val currentTrack = currentTrack()
            val resolvedSource = currentTrack?.let { PlaybackDomain.resolveTrackAudioSource(it) }
            val isYouTube = (resolvedSource as? ResolvedAudioSource.Resolved)?.adapter == PlaybackAdapterKind.YOUTUBE_NEWPIPE
            if (currentTrack != null && !retriedCurrentTrack && !currentTrack.isLocalVgmTrack) {
                retriedCurrentTrack = true
                if (isYouTube) {
                    youtubeRepo.invalidateStream(currentTrack.videoId)
                }
                val resumeMs = mediaController?.currentPosition?.coerceAtLeast(0L) ?: 0L
                loadAndPlayTrack(currentTrack, startPositionMs = resumeMs, autoPlay = true, forceRefresh = isYouTube)
            } else {
                _playback.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isResolvingStream = false,
                        errorMessage = "Error de reproducción: ${error.localizedMessage ?: "stream no disponible"}",
                    )
                }
            }
        }
    }

    init {
        startPersistenceWriter()
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { store.loadState() }
            val activeMediaId = mediaController?.currentMediaItem?.mediaId
            val reconciledIndex = activeMediaId?.let { id ->
                loaded.queue.indexOfFirst { it.videoId == id }.takeIf { it >= 0 }
            } ?: loaded.currentIndex
            val reconciled = loaded.copy(currentIndex = reconciledIndex)
            _state.value = reconciled
            stateLoaded.complete(Unit)

            // Apply persisted playback rate & DSP settings if MediaController is already connected
            mediaController?.let { controller ->
                controller.setPlaybackSpeed(reconciled.playbackRate.toFloat())
                pushCompressorSettingsToService(reconciled.compressorSettings)
            }
            reconciled.queue.getOrNull(reconciled.currentIndex)?.let { track ->
                refreshArtworkPalette(track.thumbnailUrl)
            }
        }
        connectMediaController()
        startProgressLoop()
    }

    private fun startPersistenceWriter() {
        viewModelScope.launch(Dispatchers.IO) {
            for (snapshot in saveChannel) {
                try {
                    store.saveState(snapshot)
                } catch (_: Exception) {
                    // Best-effort atomic persistence
                }
            }
        }
    }

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, AuraPlaybackService::class.java))
        val controllerListener = object : MediaController.Listener {
            override fun onCustomCommand(
                controller: MediaController,
                command: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                return when (command.customAction) {
                    AuraPlaybackService.EVENT_SKIP_NEXT -> {
                        skipNext()
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    AuraPlaybackService.EVENT_SKIP_PREVIOUS -> {
                        skipPrevious()
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    else -> super.onCustomCommand(controller, command, args)
                }
            }
        }

        val future = MediaController.Builder(app, token)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)

                    // Re-sync currently loaded media item if background playback was already active
                    val loadedId = controller.currentMediaItem?.mediaId
                    if (!loadedId.isNullOrBlank()) {
                        activeTrackIdLoaded = loadedId
                        if (stateLoaded.isCompleted) {
                            val idx = _state.value.queue.indexOfFirst { it.videoId == loadedId }
                            if (idx >= 0 && idx != _state.value.currentIndex) {
                                _state.update { it.copy(currentIndex = idx) }
                                _state.value.queue.getOrNull(idx)?.let { refreshArtworkPalette(it.thumbnailUrl) }
                            }
                        }
                    }

                    if (stateLoaded.isCompleted) {
                        controller.setPlaybackSpeed(_state.value.playbackRate.toFloat())
                        pushCompressorSettingsToService(_state.value.compressorSettings)
                    }
                    _playback.update {
                        it.copy(
                            isPlaying = controller.isPlaying,
                            currentPositionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(0L),
                        )
                    }
                }
            },
            ContextCompat.getMainExecutor(app),
        )
    }

    private fun startProgressLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(500L)
                val controller = mediaController ?: continue
                val posMs = controller.currentPosition.coerceAtLeast(0L)
                val durMs = controller.duration.takeIf { it > 0L }
                    ?: ((currentTrack()?.durationSeconds ?: 0.0) * 1000.0).toLong()

                // Sleep timer countdown + 5-second fade out
                val endAt = sleepTimerEndAtMs
                var remainingSec: Int? = null
                if (endAt != null) {
                    val remainingMs = endAt - System.currentTimeMillis()
                    if (remainingMs <= 0L) {
                        controller.pause()
                        controller.volume = 1f
                        sleepTimerEndAtMs = null
                        _playback.update {
                            it.copy(sleepTimer = SleepTimerOption.Off, sleepTimerRemainingSec = null)
                        }
                        _statusBanner.value = "Temporizador finalizado · reproducción pausada"
                    } else {
                        remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                        if (remainingMs <= 5_000L && controller.isPlaying) {
                            controller.volume = (remainingMs / 5_000f).coerceIn(0.05f, 1f)
                        }
                    }
                }

                _playback.update {
                    it.copy(
                        currentPositionMs = posMs,
                        durationMs = durMs,
                        sleepTimerRemainingSec = remainingSec,
                    )
                }

                if (controller.isPlaying) {
                    accumulatedListenTicks++
                    if (accumulatedListenTicks >= 10) { // every ~5 seconds
                        val elapsedSeconds = 5
                        accumulatedListenTicks = 0
                        recordListeningProgress(posMs, elapsedSeconds)
                    }
                }
            }
        }
    }

    private fun recordListeningProgress(positionMs: Long, elapsedSeconds: Int) {
        val track = currentTrack() ?: return
        val posSec = (positionMs / 1000L).toInt()
        val todayKey = TimeFormatting.localDateKey()
        updateState { current ->
            val nextPositions = current.savedPositions.toMutableMap().apply {
                put(track.videoId, posSec)
            }
            val nextDaily = current.dailyListeningSeconds.toMutableMap().apply {
                put(todayKey, (this[todayKey] ?: 0) + elapsedSeconds)
            }
            val nextHistory = LibraryDomain.updateHistoryPosition(
                history = current.history,
                videoId = track.videoId,
                positionSec = posSec,
            )
            current.copy(
                savedPositions = nextPositions,
                dailyListeningSeconds = LibraryDomain.pruneDailyListeningRecord(nextDaily),
                history = nextHistory,
            )
        }
    }

    private fun handleTrackEnded() {
        if (_playback.value.sleepTimer == SleepTimerOption.EndOfTrack) {
            setSleepTimer(SleepTimerOption.Off)
            _statusBanner.value = "Fin de pista · temporizador completado"
            return
        }

        val currentState = _state.value
        if (currentState.repeatMode == RepeatMode.ONE) {
            mediaController?.seekTo(0L)
            mediaController?.play()
            return
        }

        val next = PlaybackDomain.resolveNextTrackIndex(
            currentIndex = currentState.currentIndex,
            queueLength = currentState.queue.size,
            repeatMode = currentState.repeatMode,
        )
        next.nextIndex?.let { idx ->
            selectQueueIndex(idx, autoPlay = true)
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        val track = currentTrack() ?: return
        if (controller == null) {
            _statusBanner.value = "Inicializando motor de audio..."
            return
        }

        if (activeTrackIdLoaded != track.videoId || controller.mediaItemCount == 0) {
            val savedSec = _state.value.savedPositions[track.videoId] ?: 0
            loadAndPlayTrack(track, startPositionMs = savedSec * 1000L, autoPlay = true)
            return
        }

        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.volume = 1f
            controller.play()
        }
    }

    fun selectQueueIndex(index: Int, autoPlay: Boolean = true) {
        val currentQueue = _state.value.queue
        if (index !in currentQueue.indices) return
        val track = currentQueue[index]
        updateState { it.copy(currentIndex = index) }
        refreshArtworkPalette(track.thumbnailUrl)
        val savedSec = _state.value.savedPositions[track.videoId] ?: 0
        loadAndPlayTrack(track, startPositionMs = savedSec * 1000L, autoPlay = autoPlay)
    }

    fun skipNext() {
        val s = _state.value
        val next = PlaybackDomain.resolveNextTrackIndex(s.currentIndex, s.queue.size, s.repeatMode)
        next.nextIndex?.let { idx ->
            selectQueueIndex(idx, autoPlay = true)
        }
    }

    fun skipPrevious() {
        val s = _state.value
        val currentSec = (mediaController?.currentPosition ?: 0L) / 1000.0
        when (val action = PlaybackDomain.resolvePrevTrackAction(s.currentIndex, s.queue.size, currentSec, s.repeatMode)) {
            PrevTrackAction.Restart -> seekTo(0L)
            is PrevTrackAction.SwitchTo -> selectQueueIndex(action.index, autoPlay = true)
            PrevTrackAction.Noop -> Unit
        }
    }

    fun seekTo(positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(safePos)
        _playback.update { it.copy(currentPositionMs = safePos) }
    }

    fun seekRelative(deltaMs: Long) {
        val current = mediaController?.currentPosition ?: _playback.value.currentPositionMs
        val maxDur = _playback.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        seekTo((current + deltaMs).coerceIn(0L, maxDur))
    }

    fun setPlaybackSpeed(rate: Double) {
        val sanitized = PlaybackSpeedOptions.sanitized(rate)
        mediaController?.setPlaybackSpeed(sanitized.toFloat())
        updateState { it.copy(playbackRate = sanitized) }
    }

    fun cyclePlaybackSpeed() {
        val all = PlaybackSpeedOptions.all
        val currentIdx = all.indexOf(_state.value.playbackRate).takeIf { it >= 0 } ?: 2
        val nextRate = all[(currentIdx + 1) % all.size]
        setPlaybackSpeed(nextRate)
    }

    fun setSleepTimer(option: SleepTimerOption) {
        mediaController?.volume = 1f
        when (option) {
            SleepTimerOption.Off -> {
                sleepTimerEndAtMs = null
                _playback.update { it.copy(sleepTimer = option, sleepTimerRemainingSec = null) }
            }

            is SleepTimerOption.Minutes -> {
                sleepTimerEndAtMs = System.currentTimeMillis() + option.minutes * 60_000L
                _playback.update {
                    it.copy(sleepTimer = option, sleepTimerRemainingSec = option.minutes * 60)
                }
            }

            SleepTimerOption.EndOfTrack -> {
                sleepTimerEndAtMs = null
                _playback.update { it.copy(sleepTimer = option, sleepTimerRemainingSec = null) }
            }
        }
    }

    fun cycleSleepTimer() {
        val options = SleepTimerOption.standardOptions
        val idx = options.indexOf(_playback.value.sleepTimer).takeIf { it >= 0 } ?: 0
        setSleepTimer(options[(idx + 1) % options.size])
    }

    fun cycleRepeatMode() {
        updateState { current ->
            current.copy(repeatMode = PlaybackDomain.nextRepeatMode(current.repeatMode))
        }
    }

    fun selectCompressorPreset(preset: DynamicCompressorPreset, enabled: Boolean) {
        val nextSettings = DynamicCompressorSettings.withPreset(preset, enabled)
        updateState { current -> current.copy(compressorSettings = nextSettings) }
        pushCompressorSettingsToService(nextSettings)
    }

    fun selectThemeMode(themeMode: ThemeMode) {
        updateState { it.copy(themeMode = themeMode) }
    }

    fun togglePureOled(enabled: Boolean) {
        updateState { current ->
            current.copy(nightDimSettings = current.nightDimSettings.copy(pureOledBlack = enabled))
        }
    }

    // --- YouTube Search & URL Ingestion ---

    fun updateSearchQuery(query: String) {
        _search.update { it.copy(query = query) }
    }

    fun performSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _search.value.query).trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        _search.update { it.copy(query = q, isSearching = true, errorMessage = null) }

        searchJob = viewModelScope.launch {
            youtubeRepo.searchYouTube(q)
                .onSuccess { results ->
                    _search.update {
                        it.copy(
                            isSearching = false,
                            results = results,
                            errorMessage = if (results.isEmpty()) "Sin resultados para \"$q\"" else null,
                        )
                    }
                }
                .onFailure { err ->
                    _search.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = "Error buscando en YouTube: ${err.localizedMessage ?: "sin conexión"}",
                        )
                    }
                }
        }
    }

    fun playTrackNow(track: Track) {
        updateState { current ->
            val updatedQueue = LibraryDomain.prependTracksToQueue(current.queue, listOf(track))
            current.copy(queue = updatedQueue, currentIndex = 0)
        }
        refreshArtworkPalette(track.thumbnailUrl)
        loadAndPlayTrack(track, startPositionMs = 0L, autoPlay = true)
    }

    fun enqueueTrack(track: Track) {
        updateState { current ->
            val result = LibraryDomain.appendTracksToQueue(current.queue, listOf(track))
            current.copy(queue = result.queue)
        }
        _statusBanner.value = "Añadido a la cola: ${track.title}"
    }

    fun removeFromQueue(index: Int) {
        val current = _state.value
        val result = LibraryDomain.removeTrackFromQueue(current.queue, current.currentIndex, index)
        if (result.error != null) {
            _statusBanner.value = result.error
            return
        }
        updateState { it.copy(queue = result.queue, currentIndex = result.currentIndex) }
        if (result.removedCurrent) {
            result.queue.getOrNull(result.currentIndex)?.let { nextTrack ->
                loadAndPlayTrack(nextTrack, startPositionMs = 0L, autoPlay = _playback.value.isPlaying)
            }
        }
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        updateState { current ->
            val result = LibraryDomain.reorderQueue(current.queue, current.currentIndex, fromIndex, toIndex)
            current.copy(queue = result.queue, currentIndex = result.currentIndex)
        }
    }

    fun toggleTransferServer() {
        if (transferServer.isRunning) {
            transferServer.stop()
            _transferServerUrl.value = null
        } else {
            val url = transferServer.start(viewModelScope)
            _transferServerUrl.value = url
            if (url == null) {
                _statusBanner.value = "No se pudo abrir el servidor local Wi-Fi."
            }
        }
    }

    fun stopTransferServer() {
        transferServer.stop()
        _transferServerUrl.value = null
    }

    fun importBackupJson(rawJson: String, mode: BackupImportMode): Result<String> {
        return runCatching {
            val parsed = LibraryBackupService.parseBackupJson(rawJson)
            val applied = LibraryBackupService.applyBackup(
                current = _state.value.toLibrarySnapshot(),
                backup = parsed,
                mode = mode,
            )
            updateState { it.withLibrarySnapshot(applied.snapshot) }
            _statusBanner.value = applied.summaryMessage
            applied.summaryMessage
        }
    }

    fun exportBackupJson(): String {
        val payload = LibraryBackupService.createBackupPayload(_state.value.toLibrarySnapshot())
        return LibraryBackupService.encodeBackupJson(payload)
    }

    // --- Channel Subscriptions (RSS + NewPipe) ---

    fun subscribeToChannel(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return
        _isRefreshingChannels.value = true
        viewModelScope.launch {
            channelService.resolveAndFetchChannel(q)
                .onSuccess { channel ->
                    updateState { current ->
                        val existingIdx = current.subscriptions.indexOfFirst { it.channelId == channel.channelId }
                        val nextSubs = if (existingIdx >= 0) {
                            current.subscriptions.mapIndexed { idx, old ->
                                if (idx == existingIdx) channel.copy(subscribedAt = old.subscribedAt) else old
                            }
                        } else {
                            listOf(channel) + current.subscriptions
                        }
                        current.copy(subscriptions = nextSubs)
                    }
                    _statusBanner.value = "Suscrito a ${channel.name} (${channel.episodes.size} episodios)"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "No se pudo suscribir al canal"
                }
            _isRefreshingChannels.value = false
        }
    }

    fun refreshAllChannels() {
        val currentSubs = _state.value.subscriptions
        if (currentSubs.isEmpty()) return
        _isRefreshingChannels.value = true
        viewModelScope.launch {
            var updatedCount = 0
            val refreshed = coroutineScope {
                currentSubs.map { ch ->
                    async {
                        val res = channelService.resolveAndFetchChannel(
                            ch.channelId,
                            existingSubscribedAt = ch.subscribedAt,
                        )
                        ch to res.getOrNull()
                    }
                }.awaitAll().map { (old, fresh) ->
                    if (fresh != null) {
                        updatedCount++
                        fresh
                    } else {
                        old
                    }
                }
            }
            updateState { it.copy(subscriptions = refreshed) }
            _statusBanner.value = "Feeds actualizados ($updatedCount/${currentSubs.size} canales)"
            _isRefreshingChannels.value = false
        }
    }

    fun unsubscribeChannel(channelId: String) {
        updateState { current ->
            current.copy(subscriptions = current.subscriptions.filterNot { it.channelId == channelId })
        }
        _statusBanner.value = "Suscripción eliminada"
    }

    fun markChannelEpisodesSeen(selectedChannelFilter: String = "all") {
        updateState { current ->
            val updatedSeen = LibraryDomain.markChannelEpisodesSeen(
                subscriptions = current.subscriptions,
                seenEpisodes = current.seenEpisodes,
                selectedChannelFilter = selectedChannelFilter,
            )
            current.copy(
                seenEpisodes = updatedSeen,
                lastConnectionAt = System.currentTimeMillis(),
            )
        }
        _statusBanner.value = "Episodios marcados como vistos"
    }

    // --- Custom Playlists & History ---

    fun createPlaylist(name: String, description: String = "", tracks: List<Track> = emptyList()) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        updateState { current ->
            val res = LibraryDomain.createPlaylistEntry(
                playlists = current.playlists,
                name = cleanName,
                description = description.trim(),
                tracks = tracks,
            )
            current.copy(playlists = res.playlists)
        }
        _statusBanner.value = "Lista creada: $cleanName"
    }

    fun deletePlaylist(playlistId: String) {
        updateState { current ->
            current.copy(playlists = current.playlists.filterNot { it.id == playlistId })
        }
        _statusBanner.value = "Lista eliminada"
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        var feedback = ""
        updateState { current ->
            val res = LibraryDomain.addTrackToPlaylistEntry(current.playlists, playlistId, track)
            feedback = if (res.alreadyExists) {
                "Ya estaba en \"${res.playlistName}\""
            } else {
                "Añadido a \"${res.playlistName}\""
            }
            current.copy(playlists = res.playlists)
        }
        if (feedback.isNotEmpty()) _statusBanner.value = feedback
    }

    fun removeTrackFromPlaylist(playlistId: String, videoId: String) {
        updateState { current ->
            val next = current.playlists.map { pl ->
                if (pl.id == playlistId) pl.copy(tracks = pl.tracks.filterNot { it.videoId == videoId }) else pl
            }
            current.copy(playlists = next)
        }
    }

    fun playPlaylist(playlist: Playlist) {
        val tracks = playlist.tracks
        if (tracks.isEmpty()) {
            _statusBanner.value = "La lista \"${playlist.name}\" está vacía"
            return
        }
        updateState { current ->
            val nextQueue = LibraryDomain.prependTracksToQueue(current.queue, tracks)
            current.copy(queue = nextQueue, currentIndex = 0)
        }
        val first = tracks.first()
        refreshArtworkPalette(first.thumbnailUrl)
        loadAndPlayTrack(first, startPositionMs = 0L, autoPlay = true)
        _statusBanner.value = "Reproduciendo lista: ${playlist.name}"
    }

    fun playHistoryItem(item: HistoryItem) {
        val savedSec = _state.value.savedPositions[item.track.videoId] ?: 0
        val resumeMs = maxOf(item.lastPosition, savedSec).coerceAtLeast(0) * 1000L
        updateState { current ->
            val updatedQueue = LibraryDomain.prependTracksToQueue(current.queue, listOf(item.track))
            current.copy(queue = updatedQueue, currentIndex = 0)
        }
        refreshArtworkPalette(item.track.thumbnailUrl)
        loadAndPlayTrack(item.track, startPositionMs = resumeMs, autoPlay = true)
    }

    fun clearHistory() {
        updateState { it.copy(history = emptyList()) }
        _statusBanner.value = "Historial vaciado"
    }

    // --- Zophar's Domain Music & Local VGM/VGZ ---

    fun loadZopharSystemsIfNeeded() {
        if (_zophar.value.systems.isNotEmpty() || _zophar.value.isLoading) return
        _zophar.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            zopharService.fetchSystems()
                .onSuccess { list ->
                    _zophar.update { it.copy(systems = list, isLoading = false, errorMessage = null) }
                }
                .onFailure { err ->
                    _zophar.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Error cargando Zophar")
                    }
                }
        }
    }

    fun toggleZopharOnlyVgm(onlyVgm: Boolean) {
        _zophar.update { it.copy(onlyVgmSystems = onlyVgm) }
    }

    fun selectZopharSystem(system: ZopharSystem, page: Int = 1) {
        zopharJob?.cancel()
        _zophar.update {
            it.copy(
                selectedSystem = system,
                selectedGame = null,
                isLoading = true,
                errorMessage = null,
            )
        }
        zopharJob = viewModelScope.launch {
            zopharService.fetchSystemDirectory(system.slug, page = page)
                .onSuccess { dir ->
                    _zophar.update { it.copy(directoryPage = dir, isLoading = false) }
                }
                .onFailure { err ->
                    _zophar.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Error cargando juegos")
                    }
                }
        }
    }

    fun updateZopharSearchQuery(query: String) {
        _zophar.update { it.copy(searchQuery = query) }
    }

    fun searchZopharGames(page: Int = 1) {
        val q = _zophar.value.searchQuery.trim()
        if (q.isEmpty()) return
        zopharJob?.cancel()
        _zophar.update {
            it.copy(selectedSystem = null, selectedGame = null, isLoading = true, errorMessage = null)
        }
        zopharJob = viewModelScope.launch {
            zopharService.searchGames(q, page = page)
                .onSuccess { dir ->
                    _zophar.update { it.copy(directoryPage = dir, isLoading = false) }
                }
                .onFailure { err ->
                    _zophar.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Error buscando en Zophar")
                    }
                }
        }
    }

    fun openZopharGame(summary: ZopharGameSummary) {
        zopharJob?.cancel()
        _zophar.update { it.copy(isLoading = true, errorMessage = null) }
        zopharJob = viewModelScope.launch {
            zopharService.fetchGamePage(summary)
                .onSuccess { gamePage ->
                    _zophar.update { it.copy(selectedGame = gamePage, isLoading = false) }
                }
                .onFailure { err ->
                    _zophar.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Error abriendo juego")
                    }
                }
        }
    }

    fun closeZopharGame() {
        _zophar.update { it.copy(selectedGame = null) }
    }

    fun playZopharGameAllTracks(game: ZopharGamePage) {
        val tracks = game.makeAllDirectTracks()
        if (tracks.isEmpty()) {
            _statusBanner.value = "Este juego no tiene pistas reproducibles"
            return
        }
        updateState { current ->
            val nextQueue = LibraryDomain.prependTracksToQueue(current.queue, tracks)
            current.copy(queue = nextQueue, currentIndex = 0)
        }
        val first = tracks.first()
        refreshArtworkPalette(first.thumbnailUrl)
        loadAndPlayTrack(first, startPositionMs = 0L, autoPlay = true)
        _statusBanner.value = "Reproduciendo BSO: ${game.title} (${tracks.size} pistas)"
    }

    fun importZopharOriginalArchive(game: ZopharGamePage) {
        val archiveUrl = game.originalArchiveUrl
        if (archiveUrl.isNullOrBlank()) {
            _statusBanner.value = "Este juego no incluye paquete original descargable"
            return
        }
        _zophar.update { it.copy(isImportingArchive = true) }
        _statusBanner.value = "Descargando y sintetizando paquete VGM/VGZ..."
        viewModelScope.launch {
            zopharService.importOriginalVgmArchive(
                archiveUrl = archiveUrl,
                coverArtUrl = game.largeCoverUrl,
                cacheDir = store.vgmCacheDirectory,
            ).onSuccess { tracks ->
                updateState { current ->
                    val nextQueue = LibraryDomain.prependTracksToQueue(current.queue, tracks)
                    current.copy(queue = nextQueue, currentIndex = 0)
                }
                val first = tracks.first()
                refreshArtworkPalette(first.thumbnailUrl)
                loadAndPlayTrack(first, startPositionMs = 0L, autoPlay = true)
                _statusBanner.value = "Importadas ${tracks.size} pistas VGM/VGZ nativas de ${game.title}"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Error importando paquete VGM/VGZ"
            }
            _zophar.update { it.copy(isImportingArchive = false) }
        }
    }

    fun importLocalVgmFile(rawBytes: ByteArray, fileName: String) {
        _statusBanner.value = "Analizando y sintetizando $fileName..."
        viewModelScope.launch {
            zopharService.importLocalVgmBytes(
                rawBytes = rawBytes,
                fileName = fileName,
                cacheDir = store.vgmCacheDirectory,
            ).onSuccess { track ->
                playTrackNow(track)
                val chipsLabel = track.vgmMetadata?.chips?.joinToString(" + ").orEmpty()
                _statusBanner.value = "VGM listo: ${track.title} ($chipsLabel)"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Archivo VGM/VGZ no válido"
            }
        }
    }

    fun enqueueOrPlayUrl(rawText: String, playNow: Boolean) {
        val videoId = YouTubeIDExtractor.extract(rawText)
        if (videoId == null) {
            _statusBanner.value = "No se encontró un enlace válido de YouTube."
            return
        }

        _statusBanner.value = "Resolviendo audio de YouTube..."
        viewModelScope.launch {
            stateLoaded.await()
            youtubeRepo.resolveAudioStream(videoId)
                .onSuccess { resolved ->
                    val track = resolved.updatedTrack ?: Track(
                        videoId = videoId,
                        url = "https://www.youtube.com/watch?v=$videoId",
                        title = resolved.stream.title?.takeIf { it.isNotBlank() } ?: "YouTube ($videoId)",
                        author = resolved.stream.author?.takeIf { it.isNotBlank() } ?: "YouTube",
                        durationSeconds = resolved.stream.durationSeconds ?: 0.0,
                        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    )
                    if (playNow) {
                        playTrackNow(track)
                        _statusBanner.value = "Reproduciendo: ${track.title}"
                    } else {
                        enqueueTrack(track)
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = "No se pudo abrir el vídeo: ${err.localizedMessage ?: "error de red"}"
                }
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun enqueueSharedText(rawText: String) {
        enqueueOrPlayUrl(rawText, playNow = true)
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun dismissPlaybackError() {
        _playback.update { it.copy(errorMessage = null) }
    }

    private fun loadAndPlayTrack(
        track: Track,
        startPositionMs: Long,
        autoPlay: Boolean,
        forceRefresh: Boolean = false,
    ) {
        loadTrackJob?.cancel()
        if (!forceRefresh) retriedCurrentTrack = false

        loadTrackJob = viewModelScope.launch {
            _playback.update {
                it.copy(
                    isResolvingStream = true,
                    errorMessage = null,
                    activeCodecLabel = null,
                    activeBitrateKbps = null,
                )
            }

            when (val source = PlaybackDomain.resolveTrackAudioSource(track)) {
                is ResolvedAudioSource.Unavailable -> {
                    _playback.update {
                        it.copy(isResolvingStream = false, errorMessage = source.reason)
                    }
                    return@launch
                }

                is ResolvedAudioSource.Resolved -> {
                    when (source.adapter) {
                        PlaybackAdapterKind.LOCAL_VGM -> {
                            zopharService.ensurePlayableWavUri(
                                sourceUri = source.source,
                                cacheDir = store.vgmCacheDirectory,
                            ).onSuccess { wavUri ->
                                val chipLabel = track.vgmMetadata?.chips?.firstOrNull() ?: "VGM Synth"
                                startMedia3Playback(
                                    track = track,
                                    streamUrl = wavUri,
                                    mimeType = "audio/wav",
                                    codecLabel = "$chipLabel · 44.1k",
                                    bitrateKbps = 705,
                                    isLive = false,
                                    startPositionMs = startPositionMs,
                                    autoPlay = autoPlay,
                                )
                            }.onFailure { err ->
                                _playback.update {
                                    it.copy(
                                        isResolvingStream = false,
                                        errorMessage = err.message ?: "No se pudo sintetizar el archivo VGM/VGZ.",
                                    )
                                }
                            }
                        }

                        PlaybackAdapterKind.DIRECT_HTTP_STREAM -> {
                            startMedia3Playback(
                                track = track,
                                streamUrl = source.source,
                                mimeType = null,
                                codecLabel = "HTTP Direct",
                                bitrateKbps = 192,
                                isLive = false,
                                startPositionMs = startPositionMs,
                                autoPlay = autoPlay,
                            )
                        }

                        PlaybackAdapterKind.YOUTUBE_NEWPIPE -> {
                            youtubeRepo.resolveAudioStream(source.source, forceRefresh = forceRefresh)
                                .onSuccess { resolved ->
                                    val enrichedTrack = resolved.updatedTrack?.let { fresh ->
                                        track.copy(
                                            title = fresh.title.ifBlank { track.title },
                                            author = fresh.author.ifBlank { track.author },
                                            durationSeconds = fresh.durationSeconds.takeIf { it > 0.0 }
                                                ?: track.durationSeconds,
                                            thumbnailUrl = fresh.thumbnailUrl.ifBlank { track.thumbnailUrl },
                                        )
                                    } ?: track

                                    // Update queue item with fresh metadata if resolved
                                    if (enrichedTrack != track) {
                                        updateState { current ->
                                            val updatedQueue = current.queue.map {
                                                if (it.videoId == enrichedTrack.videoId) enrichedTrack else it
                                            }
                                            current.copy(queue = updatedQueue)
                                        }
                                        refreshArtworkPalette(enrichedTrack.thumbnailUrl)
                                    }

                                    startMedia3Playback(
                                        track = enrichedTrack,
                                        streamUrl = resolved.stream.streamUrl,
                                        mimeType = resolved.stream.mimeType,
                                        codecLabel = resolved.stream.codec,
                                        bitrateKbps = resolved.stream.bitrateKbps,
                                        isLive = resolved.stream.isLive,
                                        startPositionMs = if (resolved.stream.isLive) 0L else startPositionMs,
                                        autoPlay = autoPlay,
                                    )
                                }
                                .onFailure { err ->
                                    _playback.update {
                                        it.copy(
                                            isResolvingStream = false,
                                            isPlaying = false,
                                            errorMessage = "No se pudo extraer audio de YouTube: ${err.localizedMessage ?: "revisa tu conexión"}",
                                        )
                                    }
                                }
                        }
                    }
                }
            }
        }
    }

    private fun startMedia3Playback(
        track: Track,
        streamUrl: String,
        mimeType: String?,
        codecLabel: String,
        bitrateKbps: Int,
        isLive: Boolean,
        startPositionMs: Long,
        autoPlay: Boolean,
    ) {
        val controller = mediaController
        if (controller == null) {
            _playback.update {
                it.copy(
                    isResolvingStream = false,
                    errorMessage = "El servicio de audio aún no está conectado.",
                )
            }
            return
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.author)
            .setArtworkUri(track.thumbnailUrl.takeIf { it.isNotBlank() }?.toUri())
            .build()

        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(track.videoId)
            .setUri(streamUrl)
            .setMediaMetadata(metadata)

        if (!mimeType.isNullOrBlank()) {
            mediaItemBuilder.setMimeType(mimeType)
        }

        activeTrackIdLoaded = track.videoId
        controller.volume = 1f
        controller.setMediaItem(mediaItemBuilder.build(), startPositionMs)
        controller.setPlaybackSpeed(_state.value.playbackRate.toFloat())
        controller.prepare()
        if (autoPlay) controller.play()

        // Record in listening history
        updateState { current ->
            current.copy(
                history = LibraryDomain.recordTrackInHistory(
                    history = current.history,
                    track = track,
                    positionSec = startPositionMs / 1000.0,
                ),
            )
        }

        _playback.update {
            it.copy(
                isResolvingStream = false,
                isLiveStream = isLive,
                activeCodecLabel = codecLabel,
                activeBitrateKbps = bitrateKbps,
                currentPositionMs = startPositionMs,
                durationMs = (track.durationSeconds * 1000.0).toLong(),
                errorMessage = null,
            )
        }
    }

    private fun pushCompressorSettingsToService(settings: DynamicCompressorSettings) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putString(AuraPlaybackService.EXTRA_DSP_JSON, AuraJson.encodeToString(settings))
        }
        controller.sendCustomCommand(
            SessionCommand(AuraPlaybackService.ACTION_UPDATE_DSP, Bundle.EMPTY),
            args,
        )
    }

    private fun refreshArtworkPalette(thumbnailUrl: String) {
        paletteJob?.cancel()
        paletteJob = viewModelScope.launch {
            _palette.value = ArtworkPaletteExtractor.extract(
                context = getApplication(),
                imageUrl = thumbnailUrl,
            )
        }
    }

    private fun currentTrack(): Track? = _state.value.queue.getOrNull(_state.value.currentIndex)

    private fun updateState(transform: (PersistedAppState) -> PersistedAppState) {
        var nextState: PersistedAppState? = null
        _state.update { current ->
            transform(current).also { nextState = it }
        }
        val toPersist = nextState ?: return
        saveChannel.trySend(toPersist)
    }

    override fun onCleared() {
        saveChannel.close()
        transferServer.stop()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
