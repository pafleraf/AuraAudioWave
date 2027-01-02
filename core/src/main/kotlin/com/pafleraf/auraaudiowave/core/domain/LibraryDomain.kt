package com.pafleraf.auraaudiowave.core.domain

import com.pafleraf.auraaudiowave.core.models.ChannelEpisode
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.SubscribedChannel
import com.pafleraf.auraaudiowave.core.models.Track
import java.text.Normalizer
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class QueueReorderResult(
    val queue: List<Track>,
    val currentIndex: Int,
)

data class QueueRemovalResult(
    val queue: List<Track>,
    val currentIndex: Int,
    val removedCurrent: Boolean,
    val error: String? = null,
)

data class QueueAppendResult(
    val queue: List<Track>,
    val addedTracks: List<Track>,
)

data class FilteredQueueTrack(
    val track: Track,
    val realIdx: Int,
) {
    val id: String get() = "$realIdx-${track.videoId}"
}

data class PlaylistCreationResult(
    val playlists: List<Playlist>,
    val created: Playlist,
)

data class PlaylistAddTrackResult(
    val playlists: List<Playlist>,
    val alreadyExists: Boolean,
    val playlistName: String,
)

data class UnseenEpisodeCounts(
    val counts: Map<String, Int>,
    val total: Int,
)

object LibraryDomain {
    const val HISTORY_CAP = 60
    const val MAX_DAILY_LISTENING_DAYS = 90

    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val dateKeyRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    internal fun normalizeSearchText(text: String): String {
        val decomposed = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
        return diacriticsRegex.replace(decomposed, "").lowercase()
    }

    // --- Queue Operations ---

    fun reorderQueue(
        queue: List<Track>,
        currentIndex: Int,
        fromIndex: Int,
        toIndex: Int,
    ): QueueReorderResult {
        if (fromIndex == toIndex ||
            fromIndex !in queue.indices ||
            toIndex !in queue.indices
        ) {
            return QueueReorderResult(queue, currentIndex)
        }

        val nextQueue = queue.toMutableList()
        val moved = nextQueue.removeAt(fromIndex)
        nextQueue.add(toIndex, moved)

        val nextIndex = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }

        return QueueReorderResult(nextQueue, nextIndex)
    }

    fun removeTrackFromQueue(
        queue: List<Track>,
        currentIndex: Int,
        at: Int,
    ): QueueRemovalResult {
        if (queue.size <= 1) {
            return QueueRemovalResult(
                queue = queue,
                currentIndex = currentIndex,
                removedCurrent = false,
                error = "La cola debe mantener al menos una pista activa",
            )
        }
        if (at !in queue.indices) {
            return QueueRemovalResult(
                queue = queue,
                currentIndex = currentIndex,
                removedCurrent = false,
                error = null,
            )
        }

        val nextQueue = queue.toMutableList().apply { removeAt(at) }
        return when {
            at < currentIndex -> QueueRemovalResult(
                queue = nextQueue,
                currentIndex = max(0, currentIndex - 1),
                removedCurrent = false,
            )

            at == currentIndex -> QueueRemovalResult(
                queue = nextQueue,
                currentIndex = min(at, nextQueue.lastIndex),
                removedCurrent = true,
            )

            else -> QueueRemovalResult(
                queue = nextQueue,
                currentIndex = currentIndex,
                removedCurrent = false,
            )
        }
    }

    fun prependTracksToQueue(queue: List<Track>, incoming: List<Track>): List<Track> {
        val incomingIds = incoming.mapTo(HashSet()) { it.videoId }
        return incoming + queue.filterNot { it.videoId in incomingIds }
    }

    fun appendTracksToQueue(
        queue: List<Track>,
        incoming: List<Track>,
        replaceExisting: Boolean = false,
    ): QueueAppendResult {
        val next = queue.toMutableList()
        val addedTracks = mutableListOf<Track>()
        for (track in incoming) {
            val existingIdx = next.indexOfFirst { it.videoId == track.videoId }
            if (existingIdx >= 0) {
                if (replaceExisting) {
                    next[existingIdx] = track
                }
            } else {
                next.add(track)
                addedTracks.add(track)
            }
        }
        return QueueAppendResult(next, addedTracks)
    }

    fun filterQueueTracks(queue: List<Track>, query: String): List<FilteredQueueTrack> {
        val normQuery = normalizeSearchText(query)
        return queue.mapIndexedNotNull { idx, track ->
            if (normQuery.isEmpty() ||
                normalizeSearchText(track.title).contains(normQuery) ||
                normalizeSearchText(track.author).contains(normQuery)
            ) {
                FilteredQueueTrack(track = track, realIdx = idx)
            } else {
                null
            }
        }
    }

    // --- Playlists Operations ---

    fun createPlaylistEntry(
        playlists: List<Playlist>,
        name: String,
        description: String,
        tracks: List<Track> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
    ): PlaylistCreationResult {
        val created = Playlist(
            id = "pl-$nowMs",
            name = name.trim(),
            description = description,
            createdAt = nowMs,
            tracks = tracks,
        )
        return PlaylistCreationResult(playlists = listOf(created) + playlists, created = created)
    }

    fun addTrackToPlaylistEntry(
        playlists: List<Playlist>,
        playlistId: String,
        track: Track,
    ): PlaylistAddTrackResult {
        var alreadyExists = false
        var playlistName = ""
        val next = playlists.map { pl ->
            if (pl.id != playlistId) return@map pl
            playlistName = pl.name
            if (pl.tracks.any { it.videoId == track.videoId }) {
                alreadyExists = true
                pl
            } else {
                pl.copy(tracks = pl.tracks + track)
            }
        }
        return PlaylistAddTrackResult(next, alreadyExists, playlistName)
    }

    fun reorderPlaylistTracks(
        playlists: List<Playlist>,
        playlistId: String,
        fromIndex: Int,
        toIndex: Int,
    ): List<Playlist> = playlists.map { pl ->
        if (pl.id != playlistId ||
            fromIndex == toIndex ||
            fromIndex !in pl.tracks.indices ||
            toIndex !in pl.tracks.indices
        ) {
            pl
        } else {
            val nextTracks = pl.tracks.toMutableList()
            val moved = nextTracks.removeAt(fromIndex)
            nextTracks.add(toIndex, moved)
            pl.copy(tracks = nextTracks)
        }
    }

    // --- Listening History & Daily Stats ---

    fun recordTrackInHistory(
        history: List<HistoryItem>,
        track: Track,
        positionSec: Double = 0.0,
        nowMs: Long = System.currentTimeMillis(),
    ): List<HistoryItem> {
        val filtered = history.filterNot { it.track.videoId == track.videoId }
        val entry = HistoryItem(
            id = "hist-${track.videoId}-$nowMs",
            track = track,
            playedAt = nowMs,
            lastPosition = floor(max(0.0, positionSec)).toInt(),
        )
        return (listOf(entry) + filtered).take(HISTORY_CAP)
    }

    fun updateHistoryPosition(
        history: List<HistoryItem>,
        videoId: String,
        positionSec: Int,
    ): List<HistoryItem> {
        val safePos = max(0, positionSec)
        var changed = false
        val updated = history.map { item ->
            if (item.track.videoId == videoId && item.lastPosition != safePos) {
                changed = true
                item.copy(lastPosition = safePos)
            } else {
                item
            }
        }
        return if (changed) updated else history
    }

    fun reorderHistoryItems(
        history: List<HistoryItem>,
        sourceId: String,
        targetId: String,
    ): List<HistoryItem> {
        val fromIdx = history.indexOfFirst { it.id == sourceId }
        val toIdx = history.indexOfFirst { it.id == targetId }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return history
        val next = history.toMutableList()
        val moved = next.removeAt(fromIdx)
        next.add(toIdx, moved)
        return next
    }

    fun filterHistoryItems(history: List<HistoryItem>, query: String): List<HistoryItem> {
        val q = normalizeSearchText(query)
        if (q.isEmpty()) return history
        return history.filter {
            normalizeSearchText(it.track.title).contains(q) ||
                normalizeSearchText(it.track.author).contains(q)
        }
    }

    fun pruneDailyListeningRecord(
        record: Map<String, Int>,
        maxDays: Int = MAX_DAILY_LISTENING_DAYS,
    ): Map<String, Int> {
        val valid = record.filter { (k, v) -> v >= 0 && dateKeyRegex.matches(k) }
        if (valid.size <= maxDays) return valid
        val keptKeys = valid.keys.sorted().takeLast(maxDays)
        return buildMap(keptKeys.size) {
            for (key in keptKeys) {
                valid[key]?.let { put(key, it) }
            }
        }
    }

    // --- Channel Subscriptions & Episodes ---

    fun isEpisodeUnseen(
        episode: ChannelEpisode,
        seenEpisodes: Map<String, Boolean>,
        lastConnectionAt: Long,
    ): Boolean {
        if (seenEpisodes[episode.videoId] == true) return false
        return episode.publishedAt >= lastConnectionAt
    }

    fun countNewEpisodes(
        subscriptions: List<SubscribedChannel>,
        seenEpisodes: Map<String, Boolean>,
        lastConnectionAt: Long,
    ): UnseenEpisodeCounts {
        val counts = mutableMapOf<String, Int>()
        var total = 0
        for (ch in subscriptions) {
            val count = ch.episodes.count { isEpisodeUnseen(it, seenEpisodes, lastConnectionAt) }
            counts[ch.channelId] = count
            total += count
        }
        return UnseenEpisodeCounts(counts, total)
    }

    fun getDisplayedChannelEpisodes(
        subscriptions: List<SubscribedChannel>,
        selectedChannelFilter: String,
        channelEpisodeOrder: List<String>,
        seenEpisodes: Map<String, Boolean>,
        lastConnectionAt: Long,
    ): List<ChannelEpisode> {
        val all = buildList {
            for (ch in subscriptions) {
                if (selectedChannelFilter != "all" && ch.channelId != selectedChannelFilter) continue
                addAll(ch.episodes)
            }
        }
        val orderMap = channelEpisodeOrder.withIndex().associate { (idx, vid) -> vid to idx }

        return all.sortedWith { a, b ->
            val aOrder = orderMap[a.videoId]
            val bOrder = orderMap[b.videoId]
            when {
                aOrder != null && bOrder != null -> aOrder.compareTo(bOrder)
                aOrder != null -> -1
                bOrder != null -> 1
                else -> {
                    val aNew = isEpisodeUnseen(a, seenEpisodes, lastConnectionAt)
                    val bNew = isEpisodeUnseen(b, seenEpisodes, lastConnectionAt)
                    if (aNew != bNew) {
                        if (aNew) -1 else 1
                    } else {
                        b.publishedAt.compareTo(a.publishedAt)
                    }
                }
            }
        }
    }

    fun markChannelEpisodesSeen(
        subscriptions: List<SubscribedChannel>,
        seenEpisodes: Map<String, Boolean>,
        selectedChannelFilter: String,
    ): Map<String, Boolean> {
        val updated = seenEpisodes.toMutableMap()
        for (ch in subscriptions) {
            if (selectedChannelFilter != "all" && ch.channelId != selectedChannelFilter) continue
            for (ep in ch.episodes) {
                updated[ep.videoId] = true
            }
        }
        return updated
    }
}
