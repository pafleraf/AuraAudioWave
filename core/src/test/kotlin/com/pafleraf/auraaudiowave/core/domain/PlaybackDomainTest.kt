package com.pafleraf.auraaudiowave.core.domain

import com.pafleraf.auraaudiowave.core.models.NightDimMode
import com.pafleraf.auraaudiowave.core.models.NightDimSettings
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.TrackSourceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackDomainTest {
    @Test
    fun resolvesAudioAdaptersForYouTubeDirectAndLocalVgm() {
        val ytTrack = Track("jfKfPfyJRdk", "https://youtu.be/jfKfPfyJRdk", "Lofi", "Lofi Girl")
        assertEquals(
            ResolvedAudioSource.Resolved("jfKfPfyJRdk", PlaybackAdapterKind.YOUTUBE_NEWPIPE),
            PlaybackDomain.resolveTrackAudioSource(ytTrack),
        )

        val zopharTrack = Track(
            videoId = "zophar-1",
            url = "https://www.zophar.net/music/game",
            title = "Green Hill",
            author = "SEGA",
            audioStreamUrl = "https://vgmsite.com/soundtracks/sonic/01.mp3",
            sourceMode = TrackSourceMode.DIRECT,
        )
        assertEquals(
            ResolvedAudioSource.Resolved("https://vgmsite.com/soundtracks/sonic/01.mp3", PlaybackAdapterKind.DIRECT_HTTP_STREAM),
            PlaybackDomain.resolveTrackAudioSource(zopharTrack),
        )

        val localVgm = Track(
            videoId = "vgm-1",
            url = "file:///cache/01.vgz",
            title = "Title",
            author = "Yuzo Koshiro",
            audioStreamUrl = "file:///cache/01.vgz",
            isLocalVgm = true,
        )
        assertEquals(
            ResolvedAudioSource.Resolved("file:///cache/01.vgz", PlaybackAdapterKind.LOCAL_VGM),
            PlaybackDomain.resolveTrackAudioSource(localVgm),
        )
    }

    @Test
    fun nextAndPreviousTrackRulesMatchAuraTubeMac() {
        assertEquals(NextTrackResolution(1, false), PlaybackDomain.resolveNextTrackIndex(0, 3, RepeatMode.OFF))
        assertEquals(NextTrackResolution(null, true), PlaybackDomain.resolveNextTrackIndex(2, 3, RepeatMode.OFF))
        assertEquals(NextTrackResolution(0, false), PlaybackDomain.resolveNextTrackIndex(2, 3, RepeatMode.ALL))

        assertEquals(PrevTrackAction.Restart, PlaybackDomain.resolvePrevTrackAction(1, 3, 5.0, RepeatMode.OFF))
        assertEquals(PrevTrackAction.SwitchTo(0), PlaybackDomain.resolvePrevTrackAction(1, 3, 2.0, RepeatMode.OFF))
        assertEquals(PrevTrackAction.SwitchTo(2), PlaybackDomain.resolvePrevTrackAction(0, 3, 1.0, RepeatMode.ALL))
        assertEquals(PrevTrackAction.Noop, PlaybackDomain.resolvePrevTrackAction(0, 3, 1.0, RepeatMode.OFF))
    }

    @Test
    fun nightDimAndPureOledSchedule() {
        val state = PlaybackDomain.computeEffectiveThemeState(
            themeMode = ThemeMode.DARK,
            systemPrefersDark = false,
            nightDim = NightDimSettings(mode = NightDimMode.AUTO, startHour = 21, endHour = 7, pureOledBlack = true),
            currentHour = 23,
        )
        assertTrue(state.isDarkTheme)
        assertTrue(state.isScheduledNightNow)
        assertTrue(state.isNightDimActive)
        assertTrue(state.isPureOledActive)
        assertEquals("#000000", state.themeColorHex)
    }
}
