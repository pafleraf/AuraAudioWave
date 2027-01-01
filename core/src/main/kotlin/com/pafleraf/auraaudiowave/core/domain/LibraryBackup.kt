package com.pafleraf.auraaudiowave.core.domain

import com.pafleraf.auraaudiowave.core.AuraAudioWaveInfo
import com.pafleraf.auraaudiowave.core.AuraJson
import com.pafleraf.auraaudiowave.core.models.HistoryItem
import com.pafleraf.auraaudiowave.core.models.Playlist
import com.pafleraf.auraaudiowave.core.models.SubscribedChannel
import com.pafleraf.auraaudiowave.core.models.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.math.floor

data class LibrarySnapshot(
    val playlists: List<Playlist>,
    val queue: List<Track>,
    val currentIndex: Int = 0,
    val savedPositions: Map<String, Int>,
    val subscriptions: List<SubscribedChannel>,
    val history: List<HistoryItem>,
)

/**
 * Wire-compatible v2 backup payload interoperable with AuraTube Web and AuraTubeMac.
 */
@Serializable
data class AuraTubeLibraryBackup(
    val app: String = AuraAudioWaveInfo.BACKUP_APP_ID,
    val version: Int = AuraAudioWaveInfo.BACKUP_SCHEMA_VERSION,
    val exportedAt: Long,
    val playlists: List<Playlist>,
    val savedQueue: List<Track>,
    val savedPositions: Map<String, Int>,
    val subscriptions: List<SubscribedChannel>,
    val history: List<HistoryItem>,
)

enum class BackupImportMode {
    MERGE,
    REPLACE,
}

sealed class LibraryBackupException(message: String) : Exception(message) {
    class InvalidJson : LibraryBackupException("El archivo seleccionado no es un JSON válido.")
    class InvalidFormat : LibraryBackupException("El archivo JSON no tiene un formato de copia de seguridad de AuraTube.")
    class EmptyBackup : LibraryBackupException("El archivo JSON no contiene listas de reproducción ni pistas compatibles con AuraTube.")
}

data class LibraryBackupApplyResult(
    val snapshot: LibrarySnapshot,
    val selectedPlaylistId: String?,
    val summaryMessage: String,
)

object LibraryBackupService {
    fun createBackupPayload(
        snapshot: LibrarySnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): AuraTubeLibraryBackup = AuraTubeLibraryBackup(
        app = AuraAudioWaveInfo.BACKUP_APP_ID,
        version = AuraAudioWaveInfo.BACKUP_SCHEMA_VERSION,
        exportedAt = nowMs,
        playlists = snapshot.playlists,
        savedQueue = snapshot.queue,
        savedPositions = snapshot.savedPositions,
        subscriptions = snapshot.subscriptions,
        history = snapshot.history,
    )

    fun encodeBackupJson(backup: AuraTubeLibraryBackup): String =
        AuraJson.encodeToString(backup)

    fun parseBackupJson(
        rawJson: String,
        nowMs: Long = System.currentTimeMillis(),
    ): AuraTubeLibraryBackup {
        val rootElement: JsonElement = try {
            AuraJson.parseToJsonElement(rawJson)
        } catch (_: Exception) {
            throw LibraryBackupException.InvalidJson()
        }

        val obj = rootElement as? JsonObject ?: throw LibraryBackupException.InvalidFormat()

        val playlistsElem = obj["playlists"]
        val hasPlaylistsArray = playlistsElem is JsonArray
        val playlists: List<Playlist> = if (playlistsElem is JsonArray) {
            runCatching { AuraJson.decodeFromJsonElement<List<Playlist>>(playlistsElem) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val queueElem = obj["savedQueue"] ?: obj["queue"]
        val savedQueue: List<Track> = if (queueElem is JsonArray) {
            runCatching { AuraJson.decodeFromJsonElement<List<Track>>(queueElem) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        if (!hasPlaylistsArray && savedQueue.isEmpty()) {
            throw LibraryBackupException.EmptyBackup()
        }

        val savedPositions = buildMap {
            val posObj = obj["savedPositions"] as? JsonObject
            posObj?.forEach { (k, v) ->
                val prim = v as? JsonPrimitive ?: return@forEach
                val parsed = prim.intOrNull ?: prim.doubleOrNull?.let { floor(it).toInt() }
                if (parsed != null) put(k, parsed)
            }
        }

        val subscriptionsElem = obj["subscriptions"]
        val subscriptions: List<SubscribedChannel> = if (subscriptionsElem is JsonArray) {
            runCatching { AuraJson.decodeFromJsonElement<List<SubscribedChannel>>(subscriptionsElem) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val historyElem = obj["history"]
        val history: List<HistoryItem> = if (historyElem is JsonArray) {
            runCatching { AuraJson.decodeFromJsonElement<List<HistoryItem>>(historyElem) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val exportedAt = (obj["exportedAt"] as? JsonPrimitive)?.longOrNull
            ?: (obj["exportedAt"] as? JsonPrimitive)?.doubleOrNull?.toLong()
            ?: (obj["updatedAt"] as? JsonPrimitive)?.longOrNull
            ?: (obj["updatedAt"] as? JsonPrimitive)?.doubleOrNull?.toLong()
            ?: nowMs

        val version = (obj["version"] as? JsonPrimitive)?.intOrNull
            ?: AuraAudioWaveInfo.BACKUP_SCHEMA_VERSION

        return AuraTubeLibraryBackup(
            app = AuraAudioWaveInfo.BACKUP_APP_ID,
            version = version,
            exportedAt = exportedAt,
            playlists = playlists,
            savedQueue = savedQueue,
            savedPositions = savedPositions,
            subscriptions = subscriptions,
            history = history,
        )
    }

    fun applyBackup(
        current: LibrarySnapshot,
        backup: AuraTubeLibraryBackup,
        mode: BackupImportMode,
    ): LibraryBackupApplyResult {
        if (mode == BackupImportMode.REPLACE) {
            val nextSnapshot = LibrarySnapshot(
                playlists = backup.playlists.ifEmpty { current.playlists },
                queue = backup.savedQueue.ifEmpty { current.queue },
                currentIndex = if (backup.savedQueue.isEmpty()) current.currentIndex else 0,
                savedPositions = backup.savedPositions,
                subscriptions = backup.subscriptions.ifEmpty { current.subscriptions },
                history = if (backup.history.isEmpty()) {
                    current.history
                } else {
                    backup.history.take(LibraryDomain.HISTORY_CAP)
                },
            )
            return LibraryBackupApplyResult(
                snapshot = nextSnapshot,
                selectedPlaylistId = backup.playlists.firstOrNull()?.id,
                summaryMessage = "Biblioteca restaurada desde archivo JSON (${backup.playlists.size} listas y ${backup.savedQueue.size} pistas)",
            )
        }

        val mergedPlaylists = current.playlists.toMutableList()
        for (remotePl in backup.playlists) {
            val existingIdx = mergedPlaylists.indexOfFirst {
                it.id == remotePl.id || it.name.equals(remotePl.name, ignoreCase = true)
            }
            if (existingIdx >= 0) {
                val existingTracks = mergedPlaylists[existingIdx].tracks
                val seenIds = existingTracks.mapTo(HashSet()) { it.videoId }
                val newTracks = remotePl.tracks.filterNot { it.videoId in seenIds }
                mergedPlaylists[existingIdx] = mergedPlaylists[existingIdx].copy(
                    tracks = existingTracks + newTracks,
                )
            } else {
                mergedPlaylists.add(remotePl)
            }
        }

        val existingQueueIds = current.queue.mapTo(HashSet()) { it.videoId }
        val mergedQueue = current.queue + backup.savedQueue.filterNot { it.videoId in existingQueueIds }

        val mergedPositions = backup.savedPositions.toMutableMap().apply {
            putAll(current.savedPositions)
        }

        val existingSubIds = current.subscriptions.mapTo(HashSet()) { it.channelId }
        val mergedSubscriptions = current.subscriptions +
            backup.subscriptions.filterNot { it.channelId in existingSubIds }

        val existingHistoryVideoIds = current.history.mapTo(HashSet()) { it.track.videoId }
        val mergedHistory = (
            current.history + backup.history.filterNot { it.track.videoId in existingHistoryVideoIds }
            ).take(LibraryDomain.HISTORY_CAP)

        val nextSnapshot = LibrarySnapshot(
            playlists = mergedPlaylists,
            queue = mergedQueue,
            currentIndex = current.currentIndex,
            savedPositions = mergedPositions,
            subscriptions = mergedSubscriptions,
            history = mergedHistory,
        )

        return LibraryBackupApplyResult(
            snapshot = nextSnapshot,
            selectedPlaylistId = null,
            summaryMessage = "Archivo JSON fusionado (${backup.playlists.size} listas y ${backup.savedQueue.size} pistas procesadas)",
        )
    }
}
