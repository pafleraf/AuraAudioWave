package com.pafleraf.auraaudiowave.core.persistence

import com.pafleraf.auraaudiowave.core.AuraJson
import com.pafleraf.auraaudiowave.core.domain.AuraTubeLibraryBackup
import com.pafleraf.auraaudiowave.core.domain.LibraryBackupService
import com.pafleraf.auraaudiowave.core.domain.LibraryDomain
import com.pafleraf.auraaudiowave.core.domain.LibrarySnapshot
import com.pafleraf.auraaudiowave.core.models.DefaultSeedContent
import com.pafleraf.auraaudiowave.core.models.DynamicCompressorSettings
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.NightDimSettings
import com.pafleraf.auraaudiowave.core.models.PlaybackSpeedOptions
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.RepeatMode
import com.pafleraf.auraaudiowave.core.models.SubscribedChannel
import com.pafleraf.auraaudiowave.core.models.ThemeMode
import com.pafleraf.auraaudiowave.core.models.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Serializable
data class PersistedAppState(
    val schemaVersion: Int = 2,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val playlists: List<Playlist> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val savedPositions: Map<String, Int> = emptyMap(),
    val dailyListeningSeconds: Map<String, Int> = emptyMap(),
    val subscriptions: List<SubscribedChannel> = emptyList(),
    val seenEpisodes: Map<String, Boolean> = emptyMap(),
    val lastConnectionAt: Long = System.currentTimeMillis() - 12 * 3_600_000L,
    val playbackRate: Double = 1.0,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val nightDimSettings: NightDimSettings = NightDimSettings(),
    val compressorSettings: DynamicCompressorSettings = DynamicCompressorSettings.Default,
) {
    fun toLibrarySnapshot(): LibrarySnapshot = LibrarySnapshot(
        playlists = playlists,
        queue = queue,
        currentIndex = currentIndex,
        savedPositions = savedPositions,
        subscriptions = subscriptions,
        history = history,
    )

    fun withLibrarySnapshot(snapshot: LibrarySnapshot): PersistedAppState = copy(
        playlists = snapshot.playlists,
        queue = snapshot.queue,
        currentIndex = snapshot.currentIndex.coerceIn(0, (snapshot.queue.size - 1).coerceAtLeast(0)),
        savedPositions = snapshot.savedPositions,
        subscriptions = snapshot.subscriptions,
        history = snapshot.history.take(LibraryDomain.HISTORY_CAP),
    )

    companion object {
        fun initialDefault(nowMs: Long = System.currentTimeMillis()): PersistedAppState {
            val tracks = DefaultSeedContent.suggestedTracks(nowMs)
            val initialHistory = tracks.firstOrNull()?.let {
                listOf(
                    HistoryItem(
                        id = "hist-initial-1",
                        track = it,
                        playedAt = nowMs - 1_800_000L,
                        lastPosition = 45,
                    ),
                )
            } ?: emptyList()

            return PersistedAppState(
                queue = tracks,
                currentIndex = 0,
                playlists = DefaultSeedContent.defaultPlaylists(nowMs),
                history = initialHistory,
                savedPositions = emptyMap(),
                dailyListeningSeconds = emptyMap(),
                subscriptions = DefaultSeedContent.subscribedChannels(nowMs),
                seenEpisodes = mapOf(
                    "5qap5aO4i9A" to true,
                    "DWcJFNfaw9c" to true,
                ),
                lastConnectionAt = nowMs - 12 * 3_600_000L,
            )
        }
    }
}

/**
 * Atomic file-based JSON store mirroring AuraTubeMac's LocalPersistenceStore.
 */
class LocalPersistenceStore(
    val baseDirectory: File,
    val vgmCacheDirectory: File = File(baseDirectory, "VGM"),
) {
    val stateFile: File = File(baseDirectory, "state.json")
    private val writeLock = Any()

    fun ensureDirectoriesExist() {
        baseDirectory.mkdirs()
        vgmCacheDirectory.mkdirs()
    }

    fun loadState(): PersistedAppState {
        if (!stateFile.exists()) return PersistedAppState.initialDefault()
        val decoded = runCatching {
            AuraJson.decodeFromString<PersistedAppState>(stateFile.readText(Charsets.UTF_8))
        }.getOrNull() ?: return PersistedAppState.initialDefault()

        val safeQueue = decoded.queue.ifEmpty { DefaultSeedContent.suggestedTracks() }
        return decoded.copy(
            queue = safeQueue,
            currentIndex = decoded.currentIndex.coerceIn(0, safeQueue.lastIndex),
            history = decoded.history.take(LibraryDomain.HISTORY_CAP),
            dailyListeningSeconds = LibraryDomain.pruneDailyListeningRecord(decoded.dailyListeningSeconds),
            playbackRate = PlaybackSpeedOptions.sanitized(decoded.playbackRate),
        )
    }

    fun saveState(state: PersistedAppState) {
        synchronized(writeLock) {
            ensureDirectoriesExist()
            val sanitized = state.copy(
                history = state.history.take(LibraryDomain.HISTORY_CAP),
                dailyListeningSeconds = LibraryDomain.pruneDailyListeningRecord(state.dailyListeningSeconds),
                playbackRate = PlaybackSpeedOptions.sanitized(state.playbackRate),
            )
            val encoded = AuraJson.encodeToString(sanitized)
            val tmpFile = File.createTempFile("state-", ".json.tmp", baseDirectory)
            try {
                tmpFile.writeText(encoded, Charsets.UTF_8)
                try {
                    Files.move(
                        tmpFile.toPath(),
                        stateFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        tmpFile.toPath(),
                        stateFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                }
            } finally {
                if (tmpFile.exists()) {
                    tmpFile.delete()
                }
            }
        }
    }

    fun exportBackup(state: PersistedAppState, destination: File) {
        destination.parentFile?.mkdirs()
        val payload = LibraryBackupService.createBackupPayload(state.toLibrarySnapshot())
        destination.writeText(LibraryBackupService.encodeBackupJson(payload), Charsets.UTF_8)
    }

    fun importBackup(source: File): AuraTubeLibraryBackup =
        LibraryBackupService.parseBackupJson(source.readText(Charsets.UTF_8))
}
