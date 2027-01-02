package com.pafleraf.auraaudiowave.core.domain

import com.pafleraf.auraaudiowave.core.models.DefaultSeedContent
import com.pafleraf.auraaudiowave.core.models.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDomainTest {
    private fun track(id: String, title: String = "Track $id", author: String = "Author $id") = Track(
        videoId = id,
        url = "https://www.youtube.com/watch?v=$id",
        title = title,
        author = author,
        durationSeconds = 180.0,
    )

    @Test
    fun reorderQueueUpdatesCurrentIndexAccurately() {
        val queue = listOf(track("a"), track("b"), track("c"), track("d"))
        val movedCurrent = LibraryDomain.reorderQueue(queue, currentIndex = 1, fromIndex = 1, toIndex = 3)
        assertEquals(listOf("a", "c", "d", "b"), movedCurrent.queue.map { it.videoId })
        assertEquals(3, movedCurrent.currentIndex)

        val movedBeforeToAfter = LibraryDomain.reorderQueue(queue, currentIndex = 2, fromIndex = 0, toIndex = 3)
        assertEquals(1, movedBeforeToAfter.currentIndex)
    }

    @Test
    fun removeTrackPreventsEmptyQueue() {
        val single = listOf(track("only"))
        val blocked = LibraryDomain.removeTrackFromQueue(single, currentIndex = 0, at = 0)
        assertNotNull(blocked.error)
        assertEquals(1, blocked.queue.size)

        val pair = listOf(track("a"), track("b"))
        val removed = LibraryDomain.removeTrackFromQueue(pair, currentIndex = 0, at = 0)
        assertNull(removed.error)
        assertTrue(removed.removedCurrent)
        assertEquals(0, removed.currentIndex)
        assertEquals(listOf("b"), removed.queue.map { it.videoId })
    }

    @Test
    fun filterQueueIgnoresAccentsAndCase() {
        val queue = listOf(
            track("1", title = "Música Electrónica", author = "Estudio Café"),
            track("2", title = "Ambient Rain", author = "Nature"),
        )
        val filtered = LibraryDomain.filterQueueTracks(queue, "electronica")
        assertEquals(1, filtered.size)
        assertEquals("1", filtered.first().track.videoId)
    }

    @Test
    fun historyDeduplicatesAndCapsAt60() {
        var history = emptyList<com.pafleraf.auraaudiowave.core.models.HistoryItem>()
        for (i in 1..65) {
            history = LibraryDomain.recordTrackInHistory(
                history = history,
                track = track("vid-$i"),
                positionSec = i.toDouble(),
                nowMs = 1_000L + i,
            )
        }
        assertEquals(LibraryDomain.HISTORY_CAP, history.size)
        assertEquals("vid-65", history.first().track.videoId)

        val updated = LibraryDomain.recordTrackInHistory(history, track("vid-60"), positionSec = 99.9, nowMs = 9_999L)
        assertEquals("vid-60", updated.first().track.videoId)
        assertEquals(99, updated.first().lastPosition)
        assertEquals(1, updated.count { it.track.videoId == "vid-60" })
    }

    @Test
    fun channelUnseenCountAndMarkSeenRespectsLastConnectionAt() {
        val now = 10_000_000_000L
        val channels = DefaultSeedContent.subscribedChannels(nowMs = now)
        // Only the 2 episodes published within the last 2 hours should count as new; 2-day-old episodes should not
        val counts = LibraryDomain.countNewEpisodes(
            subscriptions = channels,
            seenEpisodes = emptyMap(),
            lastConnectionAt = now - 7_200_000L,
        )
        assertEquals(2, counts.total)

        val marked = LibraryDomain.markChannelEpisodesSeen(
            subscriptions = channels,
            seenEpisodes = emptyMap(),
            selectedChannelFilter = channels.first().channelId,
        )
        val afterMark = LibraryDomain.countNewEpisodes(
            subscriptions = channels,
            seenEpisodes = marked,
            lastConnectionAt = now - 7_200_000L,
        )
        assertEquals(0, afterMark.counts[channels.first().channelId])
        assertEquals(1, afterMark.total)
    }

    @Test
    fun updateHistoryPositionUpdatesMatchingTrackOnly() {
        val h1 = LibraryDomain.recordTrackInHistory(emptyList(), track("a"), positionSec = 5.0, nowMs = 1_000L)
        val h2 = LibraryDomain.recordTrackInHistory(h1, track("b"), positionSec = 10.0, nowMs = 2_000L)
        val updated = LibraryDomain.updateHistoryPosition(h2, "a", 142)
        assertEquals(142, updated.first { it.track.videoId == "a" }.lastPosition)
        assertEquals(10, updated.first { it.track.videoId == "b" }.lastPosition)
    }
}
