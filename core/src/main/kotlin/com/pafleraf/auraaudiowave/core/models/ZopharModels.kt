package com.pafleraf.auraaudiowave.core.models

import kotlinx.serialization.Serializable
import kotlin.math.max

@Serializable
data class ZopharSystem(
    val slug: String,
    val name: String,
    val group: String,
    val isVgmNative: Boolean,
    val pageUrl: String,
) {
    val id: String get() = slug

    companion object {
        val vgmNativeSlugs: Set<String> = setOf(
            "sega-mega-drive-genesis",
            "sega-master-system-vgm",
            "sega-game-gear-sgc",
            "arcade",
            "msx2",
            "pc-8801",
            "pc-9801",
            "x68000",
            "fm-towns",
            "sharp-x1",
            "s98",
        )
    }
}

@Serializable
data class ZopharGameSummary(
    val slug: String,
    val systemSlug: String,
    val systemDisplayName: String? = null,
    val title: String,
    val alternativeNames: String? = null,
    val thumbnailUrl: String? = null,
    val pageUrl: String,
) {
    val id: String get() = "$systemSlug/$slug"

    val inferredLargeCoverUrl: String?
        get() = thumbnailUrl?.replace("/thumbs_small/", "/thumbs_large/")
}

data class ZopharDirectoryPage(
    val games: List<ZopharGameSummary>,
    val currentPage: Int,
    val totalPages: Int,
) {
    val hasNextPage: Boolean get() = currentPage < totalPages
}

@Serializable
data class ZopharTrackEntry(
    val trackNumber: Int,
    val title: String,
    val durationSeconds: Double,
    val streamUrl: String,
) {
    val id: String get() = "$trackNumber-$streamUrl"
}

@Serializable
data class ZopharGamePage(
    val slug: String,
    val systemSlug: String,
    val title: String,
    val consoleName: String,
    val releaseDate: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val rippedBy: String? = null,
    val largeCoverUrl: String? = null,
    val pageUrl: String,
    val tracks: List<ZopharTrackEntry>,
    val originalArchiveUrl: String? = null,
    val originalArchiveLabel: String? = null,
) {
    fun makeDirectTrack(
        entry: ZopharTrackEntry,
        nowMs: Long = System.currentTimeMillis(),
    ): Track {
        val displayTitle = "${entry.title} — $title"
        val authorParts = listOfNotNull(
            developer?.trim()?.takeIf { it.isNotEmpty() },
            consoleName.trim().takeIf { it.isNotEmpty() },
        )
        val author = if (authorParts.isEmpty()) "Zophar's Domain" else authorParts.joinToString(" · ")
        val fileName = entry.streamUrl.substringAfterLast('/').substringBefore('?')

        return Track(
            videoId = "zophar-$systemSlug-$slug-${entry.trackNumber}",
            url = pageUrl,
            title = displayTitle,
            author = author,
            durationSeconds = max(1.0, entry.durationSeconds),
            thumbnailUrl = largeCoverUrl.orEmpty(),
            audioStreamUrl = entry.streamUrl,
            sourceMode = TrackSourceMode.DIRECT,
            addedAt = nowMs,
            isLocalVgm = false,
            vgmMetadata = VgmMetadata(
                gameTitle = title,
                systemName = consoleName,
                chips = emptyList(),
                releaseDate = releaseDate,
                fileName = fileName,
                notes = rippedBy?.let { "Ripped by $it" },
            ),
        )
    }

    fun makeAllDirectTracks(nowMs: Long = System.currentTimeMillis()): List<Track> =
        tracks.map { makeDirectTrack(it, nowMs) }
}
