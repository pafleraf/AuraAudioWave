package com.pafleraf.auraaudiowave.audio

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.pafleraf.auraaudiowave.MainActivity
import com.pafleraf.auraaudiowave.core.AuraJson
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorSettings

/**
 * Background audio-only Media3 MediaSessionService for Android phones, tablets, and Google TV.
 * Keeps playback alive with screen off, handles Bluetooth/headset disconnect, exposes system
 * lock-screen / TV media controls, and drives real-time DynamicsProcessing DSP.
 */
@OptIn(UnstableApi::class)
class AuraPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val dynamicsController = AudioDynamicsController()

    override fun onCreate() {
        super.onCreate()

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
            },
        )
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            dynamicsController.attachToAudioSession(player.audioSessionId)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(
                object : MediaSession.Callback {
                    override fun onConnect(
                        session: MediaSession,
                        controller: MediaSession.ControllerInfo,
                    ): MediaSession.ConnectionResult {
                        val baseResult = super.onConnect(session, controller)
                        val sessionCommands = baseResult.availableSessionCommands
                            .buildUpon()
                            .add(SessionCommand(ACTION_UPDATE_DSP, Bundle.EMPTY))
                            .build()
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                            .setAvailableSessionCommands(sessionCommands)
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
    }
}
