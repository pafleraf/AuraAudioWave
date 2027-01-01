package com.pafleraf.auraaudiowave.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.max

@Serializable
data class VgmMetadata(
    val gameTitle: String? = null,
    val systemName: String? = null,
    val chips: List<String> = emptyList(),
    val releaseDate: String? = null,
    val vgmVersion: String? = null,
    val loopSamples: Int? = null,
    val fileName: String? = null,
    val notes: String? = null,
)

@Serializable
enum class TrackSourceMode {
    @SerialName("direct")
    DIRECT,

    @SerialName("proxy")
    PROXY,

    @SerialName("synth")
    SYNTH,
}

@Serializable
data class Track(
    val videoId: String,
    val url: String,
    val title: String,
    val author: String,
    val channelId: String? = null,
    val durationSeconds: Double = 240.0,
    val thumbnailUrl: String = "",
    val audioStreamUrl: String? = null,
    val sourceMode: TrackSourceMode? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPosition: Double? = null,
    val publishedAt: Long? = null,
    val isLocalVgm: Boolean? = null,
    val vgmMetadata: VgmMetadata? = null,
) {
    val id: String get() = videoId
    val isLocalVgmTrack: Boolean get() = isLocalVgm == true
}

/**
 * Flat wire-compatible representation of AuraTube Web / Mac ChannelEpisode.
 */
@Serializable
data class ChannelEpisode(
    val videoId: String,
    val url: String,
    val title: String,
    val author: String,
    val channelId: String,
    val channelName: String = author,
    val durationSeconds: Double = 360.0,
    val thumbnailUrl: String = "",
    val audioStreamUrl: String? = null,
    val sourceMode: TrackSourceMode? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPosition: Double? = null,
    val publishedAt: Long = System.currentTimeMillis(),
    val isLocalVgm: Boolean? = null,
    val vgmMetadata: VgmMetadata? = null,
) {
    val id: String get() = videoId

    fun toTrack(): Track = Track(
        videoId = videoId,
        url = url,
        title = title,
        author = author,
        channelId = channelId,
        durationSeconds = durationSeconds,
        thumbnailUrl = thumbnailUrl,
        audioStreamUrl = audioStreamUrl,
        sourceMode = sourceMode,
        addedAt = addedAt,
        lastPosition = lastPosition,
        publishedAt = publishedAt,
        isLocalVgm = isLocalVgm,
        vgmMetadata = vgmMetadata,
    )
}

@Serializable
data class SubscribedChannel(
    val channelId: String,
    val name: String,
    val handle: String = "@${name.replace(" ", "")}",
    val avatarUrl: String = "",
    val subscribedAt: Long = System.currentTimeMillis(),
    val lastCheckedAt: Long = System.currentTimeMillis(),
    val episodes: List<ChannelEpisode> = emptyList(),
) {
    val id: String get() = channelId
}

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val tracks: List<Track> = emptyList(),
)

@Serializable
data class HistoryItem(
    val id: String,
    val track: Track,
    val playedAt: Long = System.currentTimeMillis(),
    val lastPosition: Int = 0,
)

@Serializable
enum class RepeatMode {
    @SerialName("off")
    OFF,

    @SerialName("all")
    ALL,

    @SerialName("one")
    ONE,
}

object DefaultSeedContent {
    fun suggestedTracks(nowMs: Long = System.currentTimeMillis()): List<Track> = listOf(
        Track(
            videoId = "AodSJJ-ZvuI",
            url = "https://www.youtube.com/watch?v=AodSJJ-ZvuI",
            title = "Chillhop Sanctuary ❄️ [cozy beats / winter lofi mix]",
            author = "Chillhop Music",
            channelId = "UCOxqgCwgOqC2lMqC5PYz_Dg",
            durationSeconds = 3600.0,
            thumbnailUrl = "https://i.ytimg.com/vi/AodSJJ-ZvuI/hqdefault.jpg",
            addedAt = nowMs - 1_800_000L,
        ),
        Track(
            videoId = "34GOO-dOZNU",
            url = "https://www.youtube.com/watch?v=34GOO-dOZNU",
            title = "Forest Retreat 🌳 [lofi beats / chillhop x planet wild]",
            author = "Chillhop Music",
            channelId = "UCOxqgCwgOqC2lMqC5PYz_Dg",
            durationSeconds = 3600.0,
            thumbnailUrl = "https://i.ytimg.com/vi/34GOO-dOZNU/hqdefault.jpg",
            addedAt = nowMs - 3_600_000L,
        ),
        Track(
            videoId = "jfKfPfyJRdk",
            url = "https://www.youtube.com/watch?v=jfKfPfyJRdk",
            title = "lofi hip hop radio — beats to relax/study to",
            author = "Lofi Girl",
            channelId = "UCSJ4gkVC6NrvII8umztf0Ow",
            durationSeconds = 360.0,
            thumbnailUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
            addedAt = nowMs - 10_800_000L,
        ),
    )

    fun defaultPlaylists(nowMs: Long = System.currentTimeMillis()): List<Playlist> {
        val tracks = suggestedTracks(nowMs)
        return listOf(
            Playlist(
                id = "pl-default-focus",
                name = "Sesiones Deep Focus",
                description = "Audio continuo para concentración con pantalla apagada",
                createdAt = nowMs - 86_400_000L,
                tracks = tracks.take(2),
            ),
        )
    }

    fun subscribedChannels(nowMs: Long = System.currentTimeMillis()): List<SubscribedChannel> = listOf(
        SubscribedChannel(
            channelId = "UCOxqgCwgOqC2lMqC5PYz_Dg",
            name = "Chillhop Music",
            handle = "@ChillhopMusic",
            avatarUrl = "https://i.ytimg.com/vi/AodSJJ-ZvuI/hqdefault.jpg",
            subscribedAt = nowMs - 86_400_000L * 5,
            lastCheckedAt = nowMs - 3_600_000L * 4,
            episodes = listOf(
                ChannelEpisode(
                    videoId = "AodSJJ-ZvuI",
                    url = "https://www.youtube.com/watch?v=AodSJJ-ZvuI",
                    title = "Chillhop Sanctuary ❄️ [cozy beats / winter lofi mix]",
                    author = "Chillhop Music",
                    channelId = "UCOxqgCwgOqC2lMqC5PYz_Dg",
                    channelName = "Chillhop Music",
                    durationSeconds = 3600.0,
                    thumbnailUrl = "https://i.ytimg.com/vi/AodSJJ-ZvuI/hqdefault.jpg",
                    addedAt = nowMs - 1_800_000L,
                    publishedAt = nowMs - 1_800_000L,
                ),
                ChannelEpisode(
                    videoId = "34GOO-dOZNU",
                    url = "https://www.youtube.com/watch?v=34GOO-dOZNU",
                    title = "Forest Retreat 🌳 [lofi beats / chillhop x planet wild]",
                    author = "Chillhop Music",
                    channelId = "UCOxqgCwgOqC2lMqC5PYz_Dg",
                    channelName = "Chillhop Music",
                    durationSeconds = 3600.0,
                    thumbnailUrl = "https://i.ytimg.com/vi/34GOO-dOZNU/hqdefault.jpg",
                    addedAt = nowMs - 86_400_000L * 2,
                    publishedAt = nowMs - 86_400_000L * 2,
                ),
            ),
        ),
        SubscribedChannel(
            channelId = "UCSJ4gkVC6NrvII8umztf0Ow",
            name = "Lofi Girl",
            handle = "@LofiGirl",
            avatarUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
            subscribedAt = nowMs - 86_400_000L * 3,
            lastCheckedAt = nowMs - 3_600_000L * 5,
            episodes = listOf(
                ChannelEpisode(
                    videoId = "jfKfPfyJRdk",
                    url = "https://www.youtube.com/watch?v=jfKfPfyJRdk",
                    title = "lofi hip hop radio — beats to relax/study to",
                    author = "Lofi Girl",
                    channelId = "UCSJ4gkVC6NrvII8umztf0Ow",
                    channelName = "Lofi Girl",
                    durationSeconds = 360.0,
                    thumbnailUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
                    addedAt = nowMs - 5_400_000L,
                    publishedAt = nowMs - 5_400_000L,
                ),
                ChannelEpisode(
                    videoId = "4xDzrJKXOOY",
                    url = "https://www.youtube.com/watch?v=4xDzrJKXOOY",
                    title = "synthwave radio — chill & retro beats to code/game to",
                    author = "Lofi Girl",
                    channelId = "UCSJ4gkVC6NrvII8umztf0Ow",
                    channelName = "Lofi Girl",
                    durationSeconds = 390.0,
                    thumbnailUrl = "https://i.ytimg.com/vi/4xDzrJKXOOY/hqdefault.jpg",
                    addedAt = nowMs - 86_400_000L * 2,
                    publishedAt = nowMs - 86_400_000L * 2,
                ),
            ),
        ),
    )
}

object TimeFormatting {
    private val dateKeyFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun formatDuration(seconds: Double): String {
        if (!seconds.isFinite() || seconds < 0.0) return "00:00"
        val total = floor(seconds).toLong()
        val hrs = total / 3600
        val mins = (total % 3600) / 60
        val secs = total % 60
        return if (hrs > 0) {
            "%d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffSec = max(0L, (nowMs - timestampMs) / 1000L)
        if (diffSec < 60L) return "Hace unos segundos"
        val diffMin = diffSec / 60L
        if (diffMin < 60L) return "Hace $diffMin min"
        val diffHr = diffMin / 60L
        if (diffHr < 24L) return "Hace $diffHr h"
        val diffDays = diffHr / 24L
        return "Hace $diffDays d"
    }

    fun localDateKey(
        epochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().format(dateKeyFormatter)
}
