package com.pafleraf.auraaudiowave.core.domain

import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.persistence.LocalPersistenceStore
import com.pafleraf.auraaudiowave.core.persistence.PersistedAppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibraryBackupAndPersistenceTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun roundTripAuraTubeV2BackupAndMergeMode() {
        val initial = PersistedAppState.initialDefault(nowMs = 1_700_000_000_000L)
        val macStyleJson = """
            {
              "app": "AuraTube",
              "version": 2,
              "exportedAt": 1700000005000,
              "playlists": [
                {
                  "id": "pl-mac-1",
                  "name": "Retro SEGA",
                  "description": "Exportada desde AuraTubeMac",
                  "createdAt": 1700000001000,
                  "tracks": [
                    {
                      "videoId": "dQw4w9WgXcQ",
                      "url": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                      "title": "Retro Mix",
                      "author": "ChipMaster",
                      "durationSeconds": 212.5,
                      "thumbnailUrl": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                      "addedAt": 1700000002000
                    }
                  ]
                }
              ],
              "savedQueue": [
                {
                  "videoId": "dQw4w9WgXcQ",
                  "url": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                  "title": "Retro Mix",
                  "author": "ChipMaster",
                  "durationSeconds": 212.5,
                  "thumbnailUrl": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                  "addedAt": 1700000002000
                }
              ],
              "savedPositions": {
                "dQw4w9WgXcQ": 42.8
              },
              "subscriptions": [],
              "history": []
            }
        """.trimIndent()

        val parsed = LibraryBackupService.parseBackupJson(macStyleJson)
        assertEquals("AuraTube", parsed.app)
        assertEquals(2, parsed.version)
        assertEquals(42, parsed.savedPositions["dQw4w9WgXcQ"])

        val merged = LibraryBackupService.applyBackup(
            current = initial.toLibrarySnapshot(),
            backup = parsed,
            mode = BackupImportMode.MERGE,
        )
        assertTrue(merged.snapshot.playlists.any { it.name == "Retro SEGA" })
        assertTrue(merged.snapshot.queue.any { it.videoId == "dQw4w9WgXcQ" })
        assertEquals(42, merged.snapshot.savedPositions["dQw4w9WgXcQ"])

        val reEncoded = LibraryBackupService.encodeBackupJson(
            LibraryBackupService.createBackupPayload(merged.snapshot, nowMs = 1_700_000_010_000L),
        )
        val reparsed = LibraryBackupService.parseBackupJson(reEncoded)
        assertEquals(merged.snapshot.playlists.size, reparsed.playlists.size)
        assertEquals(merged.snapshot.queue.size, reparsed.savedQueue.size)
    }

    @Test
    fun localPersistenceStoreSavesAndRestoresAtomically() {
        val store = LocalPersistenceStore(tempFolder.newFolder("aura-store"))
        val state = PersistedAppState.initialDefault(nowMs = 1_700_000_000_000L).copy(
            playbackRate = 1.25,
            savedPositions = mapOf("AodSJJ-ZvuI" to 120),
            queue = listOf(
                Track("AodSJJ-ZvuI", "https://youtu.be/AodSJJ-ZvuI", "Chillhop", "Chillhop Music"),
            ),
        )
        store.saveState(state)
        assertTrue(store.stateFile.exists())

        val reloaded = store.loadState()
        assertEquals(1.25, reloaded.playbackRate, 0.001)
        assertEquals(120, reloaded.savedPositions["AodSJJ-ZvuI"])
        assertEquals(1, reloaded.queue.size)
    }

    @Test
    fun localPersistenceStoreHandlesConcurrentSavesSafely() {
        val store = LocalPersistenceStore(tempFolder.newFolder("aura-concurrent"))
        val base = PersistedAppState.initialDefault(nowMs = 1_700_000_000_000L)
        val threads = (1..8).map { worker ->
            Thread {
                repeat(15) { step ->
                    store.saveState(base.copy(savedPositions = mapOf("vid" to (worker * 100 + step))))
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        val finalState = store.loadState()
        assertTrue(finalState.savedPositions["vid"] != null)
    }
}
