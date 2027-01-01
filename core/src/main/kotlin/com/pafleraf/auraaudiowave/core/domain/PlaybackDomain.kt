package com.pafleraf.auraaudiowave.core.domain

import com.pafleraf.auraaudiowave.core.models.NightDimMode
import com.pafleraf.auraaudiowave.core.models.NightDimSettings
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.TrackSourceMode

enum class PlaybackAdapterKind {
    YOUTUBE_NEWPIPE,
    DIRECT_HTTP_STREAM,
    LOCAL_VGM,
}

sealed interface ResolvedAudioSource {
    data class Resolved(val source: String, val adapter: PlaybackAdapterKind) : ResolvedAudioSource
    data class Unavailable(val reason: String) : ResolvedAudioSource
}

data class NextTrackResolution(
    val nextIndex: Int?,
    val shouldStop: Boolean,
)

sealed interface PrevTrackAction {
    data object Restart : PrevTrackAction
    data class SwitchTo(val index: Int) : PrevTrackAction
    data object Noop : PrevTrackAction
}

data class EffectiveThemeState(
    val isDarkTheme: Boolean,
    val isScheduledNightNow: Boolean,
    val isNightDimActive: Boolean,
    val isPureOledActive: Boolean,
    val themeColorHex: String,
)

object PlaybackDomain {
    fun resolveTrackAudioSource(track: Track): ResolvedAudioSource {
        if (track.isLocalVgmTrack) {
            val streamUrl = track.audioStreamUrl
            if (streamUrl.isNullOrEmpty() ||
                (!streamUrl.startsWith("file://") && !streamUrl.startsWith("content://"))
            ) {
                return ResolvedAudioSource.Unavailable(
                    reason = "El archivo local VGM/VGZ pertenece a una sesión anterior. Vuelve a cargarlo en la biblioteca.",
                )
            }
            return ResolvedAudioSource.Resolved(source = streamUrl, adapter = PlaybackAdapterKind.LOCAL_VGM)
        }

        val streamUrl = track.audioStreamUrl
        if (track.sourceMode == TrackSourceMode.DIRECT &&
            !streamUrl.isNullOrEmpty() &&
            (streamUrl.startsWith("https://") || streamUrl.startsWith("http://"))
        ) {
            return ResolvedAudioSource.Resolved(source = streamUrl, adapter = PlaybackAdapterKind.DIRECT_HTTP_STREAM)
        }

        return ResolvedAudioSource.Resolved(source = track.videoId, adapter = PlaybackAdapterKind.YOUTUBE_NEWPIPE)
    }

    fun resolveNextTrackIndex(
        currentIndex: Int,
        queueLength: Int,
        repeatMode: RepeatMode,
    ): NextTrackResolution {
        if (queueLength <= 0) return NextTrackResolution(nextIndex = null, shouldStop = true)
        if (currentIndex < queueLength - 1) {
            return NextTrackResolution(nextIndex = currentIndex + 1, shouldStop = false)
        }
        if (repeatMode == RepeatMode.ALL) {
            return NextTrackResolution(nextIndex = 0, shouldStop = false)
        }
        return NextTrackResolution(nextIndex = null, shouldStop = true)
    }

    fun resolvePrevTrackAction(
        currentIndex: Int,
        queueLength: Int,
        currentTimeSec: Double,
        repeatMode: RepeatMode,
    ): PrevTrackAction {
        if (currentTimeSec > 4.0) return PrevTrackAction.Restart
        if (currentIndex > 0) return PrevTrackAction.SwitchTo(currentIndex - 1)
        if (repeatMode == RepeatMode.ALL && queueLength > 0) {
            return PrevTrackAction.SwitchTo(queueLength - 1)
        }
        return PrevTrackAction.Noop
    }

    fun nextRepeatMode(after: RepeatMode): RepeatMode = when (after) {
        RepeatMode.OFF -> RepeatMode.ALL
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
    }

    fun isHourWithinSchedule(currentHour: Int, startHour: Int, endHour: Int): Boolean {
        if (startHour == endHour) return true
        return if (startHour > endHour) {
            currentHour >= startHour || currentHour < endHour
        } else {
            currentHour in startHour until endHour
        }
    }

    fun computeEffectiveThemeState(
        themeMode: ThemeMode,
        systemPrefersDark: Boolean,
        nightDim: NightDimSettings,
        currentHour: Int,
    ): EffectiveThemeState {
        val isDarkTheme = themeMode == ThemeMode.DARK || (themeMode == ThemeMode.SYSTEM && systemPrefersDark)
        val isScheduledNightNow = isHourWithinSchedule(currentHour, nightDim.startHour, nightDim.endHour)
        val isNightDimActive = isDarkTheme &&
            (nightDim.mode == NightDimMode.FORCED || (nightDim.mode == NightDimMode.AUTO && isScheduledNightNow))
        val isPureOledActive = isDarkTheme && isNightDimActive && nightDim.pureOledBlack
        val themeColorHex = when {
            isPureOledActive -> "#000000"
            isDarkTheme -> "#090A0F"
            else -> "#F1F5F9"
        }

        return EffectiveThemeState(
            isDarkTheme = isDarkTheme,
            isScheduledNightNow = isScheduledNightNow,
            isNightDimActive = isNightDimActive,
            isPureOledActive = isPureOledActive,
            themeColorHex = themeColorHex,
        )
    }
}
