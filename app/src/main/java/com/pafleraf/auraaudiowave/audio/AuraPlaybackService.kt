package com.pafleraf.auraaudiowave.audio

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.Process
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.pafleraf.auraaudiowave.MainActivity
import com.pafleraf.auraaudiowave.core.AuraJson
import com.pafleraf.auraaudiowave.core.domain.PlaybackAdapterKind
import com.pafleraf.auraaudiowave.core.domain.PlaybackDomain
import com.pafleraf.auraaudiowave.core.domain.PrevTrackAction
import com.pafleraf.auraaudiowave.core.domain.ResolvedAudioSource
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorSettings
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.persistence.LocalPersistenceStore
import com.pafleraf.auraaudiowave.data.youtube.YouTubeAudioRepository
import com.pafleraf.auraaudiowave.data.zophar.ZopharMusicService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Background audio-only Media3 MediaSessionService for Android phones, tablets, and Google TV.
 * - Keeps playback alive with screen off and handles Bluetooth/headset disconnect
 * - Exposes system lock-screen / Bluetooth / TV remote Next & Previous queue controls via ForwardingPlayer
 * - Continues queue playback headlessly even if the Activity/ViewModel is destroyed in background
 * - Restricts custom DSP commands to trusted in-app controllers
 */
@OptIn(UnstableApi::class)
class AuraPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val dynamicsController = AudioDynamicsController()

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var headlessLoadJob: Job? = null

    private lateinit var store: LocalPersistenceStore
    private val youtubeRepo by lazy { YouTubeAudioRepository() }
    private val zopharService by lazy { ZopharMusicService() }

    override fun onCreate() {
        super.onCreate()

        store = LocalPersistenceStore(
            baseDirectory = File(filesDir, "AuraAudioWave"),
            vgmCacheDirectory = File(cacheDir, "AuraAudioWaveVGM"),
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                // Strictly audio-only: never decode or render video tracks even on HLS live streams
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
            }

        player.addListener(
            object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    dynamicsController.attachToAudioSession(audioSessionId)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && findAppUiController() == null) {
                        handleHeadlessTrackEnded()
                    }
                }
            },
        )
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            dynamicsController.attachToAudioSession(player.audioSessionId)
        }

        // Load saved DSP settings on cold service creation (e.g. headset button launch)
        serviceScope.launch(Dispatchers.IO) {
            val saved = store.loadState()
            withContext(Dispatchers.Main.immediate) {
                dynamicsController.updateSettings(saved.compressorSettings)
            }
        }

        val forwardingPlayer = object : ForwardingPlayer(player) {
            override fun getAvailableCommands(): Player.Commands =
                super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()

            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                -> true
                else -> super.isCommandAvailable(command)
            }

            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true

            override fun seekToNext() = dispatchSkipCommand(isNext = true)
            override fun seekToNextMediaItem() = dispatchSkipCommand(isNext = true)
            override fun seekToPrevious() = dispatchSkipCommand(isNext = false)
            override fun seekToPreviousMediaItem() = dispatchSkipCommand(isNext = false)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(
                object : MediaSession.Callback {
                    override fun onConnect(
                        session: MediaSession,
                        controller: MediaSession.ControllerInfo,
                    ): MediaSession.ConnectionResult {
                        val baseResult = super.onConnect(session, controller)
                        val sessionCommandsBuilder = baseResult.availableSessionCommands.buildUpon()
                        if (isTrustedAppController(controller)) {
                            sessionCommandsBuilder.add(SessionCommand(ACTION_UPDATE_DSP, Bundle.EMPTY))
                        }
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                            .setAvailableSessionCommands(sessionCommandsBuilder.build())
                            .setAvailablePlayerCommands(baseResult.availablePlayerCommands)
                            .build()
                    }

                    override fun onCustomCommand(
                        session: MediaSession,
                        controller: MediaSession.ControllerInfo,
                        customCommand: SessionCommand,
                        args: Bundle,
                    ): ListenableFuture<SessionResult> {
                        if (customCommand.customAction == ACTION_UPDATE_DSP) {
                            if (!isTrustedAppController(controller)) {
                                return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
                            }
                            val json = args.getString(EXTRA_DSP_JSON)
                            if (json != null) {
                                runCatching {
                                    AuraJson.decodeFromString<DynamicCompressorSettings>(json)
                                }.onSuccess { settings ->
                                    dynamicsController.updateSettings(settings)
                                }
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }
                        return super.onCustomCommand(session, controller, customCommand, args)
                    }
                },
            )
            .build()
    }

    private fun isTrustedAppController(controller: MediaSession.ControllerInfo): Boolean =
        controller.packageName == packageName || controller.uid == Process.myUid()

    private fun findAppUiController(): MediaSession.ControllerInfo? =
        mediaSession?.connectedControllers?.firstOrNull { isTrustedAppController(it) }

    private fun dispatchSkipCommand(isNext: Boolean) {
        val session = mediaSession
        val uiController = findAppUiController()
        if (session != null && uiController != null) {
            val action = if (isNext) EVENT_SKIP_NEXT else EVENT_SKIP_PREVIOUS
            session.sendCustomCommand(uiController, SessionCommand(action, Bundle.EMPTY), Bundle.EMPTY)
        } else {
            handleHeadlessSkip(isNext = isNext)
        }
    }

    private fun handleHeadlessTrackEnded() {
        headlessLoadJob?.cancel()
        headlessLoadJob = serviceScope.launch {
            val state = withContext(Dispatchers.IO) { store.loadState() }
            if (state.repeatMode == RepeatMode.ONE) {
                player.seekTo(0L)
                player.play()
                return@launch
            }
            val next = PlaybackDomain.resolveNextTrackIndex(
                currentIndex = state.currentIndex,
                queueLength = state.queue.size,
                repeatMode = state.repeatMode,
            )
            val nextIdx = next.nextIndex ?: return@launch
            playHeadlessQueueIndex(state, nextIdx)
        }
    }

    private fun handleHeadlessSkip(isNext: Boolean) {
        headlessLoadJob?.cancel()
        headlessLoadJob = serviceScope.launch {
            val state = withContext(Dispatchers.IO) { store.loadState() }
            if (isNext) {
                val next = PlaybackDomain.resolveNextTrackIndex(
                    currentIndex = state.currentIndex,
                    queueLength = state.queue.size,
                    repeatMode = state.repeatMode,
                )
                val nextIdx = next.nextIndex ?: return@launch
                playHeadlessQueueIndex(state, nextIdx)
            } else {
                val currentSec = player.currentPosition.coerceAtLeast(0L) / 1000.0
                when (
                    val action = PlaybackDomain.resolvePrevTrackAction(
                        currentIndex = state.currentIndex,
                        queueLength = state.queue.size,
                        currentTimeSec = currentSec,
                        repeatMode = state.repeatMode,
                    )
                ) {
                    PrevTrackAction.Restart -> player.seekTo(0L)
                    is PrevTrackAction.SwitchTo -> playHeadlessQueueIndex(state, action.index)
                    PrevTrackAction.Noop -> Unit
                }
            }
        }
    }

    private suspend fun playHeadlessQueueIndex(
        state: com.pafleraf.auraaudiowave.core.persistence.PersistedAppState,
        index: Int,
    ) {
        val track = state.queue.getOrNull(index) ?: return
        val updatedState = state.copy(currentIndex = index)
        withContext(Dispatchers.IO) {
            runCatching { store.saveState(updatedState) }
        }

        val resolvedUrlAndMime: Pair<String, String?>? = when (val source = PlaybackDomain.resolveTrackAudioSource(track)) {
            is ResolvedAudioSource.Unavailable -> null
            is ResolvedAudioSource.Resolved -> when (source.adapter) {
                PlaybackAdapterKind.LOCAL_VGM -> zopharService
                    .ensurePlayableWavUri(source.source, store.vgmCacheDirectory)
                    .getOrNull()
                    ?.let { it to "audio/wav" }

                PlaybackAdapterKind.DIRECT_HTTP_STREAM -> source.source to null

                PlaybackAdapterKind.YOUTUBE_NEWPIPE -> youtubeRepo
                    .resolveAudioStream(source.source)
                    .getOrNull()
                    ?.let { it.stream.streamUrl to it.stream.mimeType }
            }
        }

        val (streamUrl, mimeType) = resolvedUrlAndMime ?: return
        val startMs = (state.savedPositions[track.videoId] ?: 0) * 1000L
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.author)
            .setArtworkUri(track.thumbnailUrl.takeIf { it.isNotBlank() }?.toUri())
            .build()
        val itemBuilder = MediaItem.Builder()
            .setMediaId(track.videoId)
            .setUri(streamUrl)
            .setMediaMetadata(metadata)
        if (!mimeType.isNullOrBlank()) {
            itemBuilder.setMimeType(mimeType)
        }
        player.setMediaItem(itemBuilder.build(), startMs)
        player.setPlaybackSpeed(state.playbackRate.toFloat())
        player.prepare()
        player.play()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing in background when user swipes app away if audio is actively playing!
        val activePlayer = mediaSession?.player
        if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        headlessLoadJob?.cancel()
        serviceScope.cancel()
        dynamicsController.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_UPDATE_DSP = "com.pafleraf.auraaudiowave.ACTION_UPDATE_DSP"
        const val EXTRA_DSP_JSON = "dsp_json"
        const val EVENT_SKIP_NEXT = "com.pafleraf.auraaudiowave.EVENT_SKIP_NEXT"
        const val EVENT_SKIP_PREVIOUS = "com.pafleraf.auraaudiowave.EVENT_SKIP_PREVIOUS"
    }
}
