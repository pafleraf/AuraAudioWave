package com.pafleraf.auraaudiowave.data.youtube

import com.pafleraf.auraaudiowave.core.domain.YouTubeIDExtractor
import com.pafleraf.auraaudiowave.core.models.ResolvedAudioStream
import com.pafleraf.auraaudiowave.core.models.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.util.concurrent.ConcurrentHashMap

data class ResolvedYouTubePlayback(
    val stream: ResolvedAudioStream,
    val updatedTrack: Track?,
)

/**
 * 100% on-device YouTube audio-only extraction, metadata lookup, and search powered by NewPipeExtractor.
 * Zero external servers or binaries required.
 */
class YouTubeAudioRepository(
    private val downloader: OkHttpNewPipeDownloader = OkHttpNewPipeDownloader(),
) {
    private val streamCache = ConcurrentHashMap<String, ResolvedYouTubePlayback>()

    init {
        ensureNewPipeInitialized(downloader)
    }

    suspend fun resolveAudioStream(
        videoId: String,
        forceRefresh: Boolean = false,
    ): Result<ResolvedYouTubePlayback> = withContext(Dispatchers.IO) {
        runCatching {
            val nowMs = System.currentTimeMillis()
            if (!forceRefresh) {
                val cached = streamCache[videoId]
                if (cached != null && !cached.stream.isExpired(nowMs)) {
                    return@runCatching cached
                }
            }

            val url = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val isLive = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM

            val bestAudio = selectBestAudioStream(info.audioStreams)
            val resolvedUrl: String
            val mimeType: String
            val codec: String
            val bitrateKbps: Int

            if (isLive && !info.hlsUrl.isNullOrBlank()) {
                resolvedUrl = info.hlsUrl
                mimeType = "application/x-mpegURL"
                codec = "HLS Audio"
                bitrateKbps = 128
            } else if (bestAudio != null && bestAudio.content.isNotBlank()) {
                resolvedUrl = bestAudio.content
                mimeType = bestAudio.format?.mimeType ?: "audio/mp4"
                codec = normalizeCodecLabel(bestAudio)
                bitrateKbps = bestAudio.averageBitrate.takeIf { it > 0 } ?: 128
            } else if (!info.hlsUrl.isNullOrBlank()) {
                resolvedUrl = info.hlsUrl
                mimeType = "application/x-mpegURL"
                codec = "HLS Audio"
                bitrateKbps = 128
            } else {
                error("No se encontró ningún stream de solo audio para $videoId")
            }

            val durationSec = info.duration.takeIf { it > 0 }?.toDouble()
            val ttlMs = if (isLive) LIVE_CACHE_TTL_MS else VOD_CACHE_TTL_MS

            val resolved = ResolvedAudioStream(
                videoId = videoId,
                streamUrl = resolvedUrl,
                mimeType = mimeType,
                codec = codec,
                bitrateKbps = bitrateKbps,
                durationSeconds = durationSec,
                isLive = isLive,
                title = info.name,
                author = info.uploaderName,
                resolvedAtMs = nowMs,
                expiresAtMs = nowMs + ttlMs,
            )

            val bestThumbnail = pickBestThumbnail(info.thumbnails)
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

            val metadataTrack = Track(
                videoId = videoId,
                url = url,
                title = info.name.ifBlank { "YouTube ($videoId)" },
                author = info.uploaderName.ifBlank { "YouTube" },
                durationSeconds = durationSec ?: 0.0,
                thumbnailUrl = bestThumbnail,
                addedAt = nowMs,
            )

            val playback = ResolvedYouTubePlayback(stream = resolved, updatedTrack = metadataTrack)
            streamCache[videoId] = playback
            playback
        }
    }

    suspend fun searchYouTube(query: String, maxResults: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim()
                if (trimmed.isEmpty()) return@runCatching emptyList()

                // If the user pasted a direct YouTube link or 11-char ID, resolve it directly
                val directId = YouTubeIDExtractor.extract(trimmed)
                if (directId != null) {
                    val resolved = resolveAudioStream(directId).getOrThrow()
                    return@runCatching listOfNotNull(resolved.updatedTrack)
                }

                val searchHandler = ServiceList.YouTube.searchQHFactory.fromQuery(
                    trimmed,
                    listOf("videos"),
                    "",
                )
                val searchInfo = SearchInfo.getInfo(ServiceList.YouTube, searchHandler)
                val nowMs = System.currentTimeMillis()

                searchInfo.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .mapNotNull { item ->
                        val vid = YouTubeIDExtractor.extract(item.url) ?: return@mapNotNull null
                        val thumb = pickBestThumbnail(item.thumbnails)
                            ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
                        Track(
                            videoId = vid,
                            url = "https://www.youtube.com/watch?v=$vid",
                            title = item.name.ifBlank { "YouTube ($vid)" },
                            author = item.uploaderName.orEmpty().ifBlank { "YouTube" },
                            durationSeconds = item.duration.takeIf { it > 0 }?.toDouble() ?: 0.0,
                            thumbnailUrl = thumb,
                            addedAt = nowMs,
                        )
                    }
                    .take(maxResults)
            }
        }

    fun invalidateStream(videoId: String) {
        streamCache.remove(videoId)
    }

    private fun selectBestAudioStream(streams: List<AudioStream>): AudioStream? {
        val valid = streams.filter { it.content.isNotBlank() }
        if (valid.isEmpty()) return null

        // Prefer original audio track (avoid dubbed/descriptive tracks when original exists),
        // then highest bitrate bucket, then M4A/Opus container reliability.
        return valid.maxWithOrNull(
            compareBy<AudioStream> { stream ->
                when (stream.audioTrackType) {
                    AudioTrackType.ORIGINAL -> 3
                    null -> 2
                    AudioTrackType.DUBBED -> 1
                    AudioTrackType.DESCRIPTIVE -> 0
                    else -> 1
                }
            }.thenBy { stream ->
                // Prioritize real bitrate quality (in 32 kbps buckets so e.g. 128k M4A ~= 130k Opus)
                stream.averageBitrate.coerceAtLeast(0) / 32
            }.thenBy { stream ->
                val mime = stream.format?.mimeType.orEmpty().lowercase()
                when {
                    mime.contains("mp4") || mime.contains("m4a") -> 3
                    mime.contains("webm") || mime.contains("opus") -> 2
                    else -> 1
                }
            }.thenBy { it.averageBitrate },
        )
    }

    private fun normalizeCodecLabel(stream: AudioStream): String {
        val codec = stream.codec.orEmpty().lowercase()
        val mime = stream.format?.mimeType.orEmpty().lowercase()
        return when {
            codec.contains("opus") || mime.contains("opus") -> "Opus"
            codec.contains("mp4a") || mime.contains("mp4") || mime.contains("m4a") -> "AAC / M4A"
            mime.contains("webm") -> "WebM Opus"
            else -> stream.format?.suffix?.uppercase() ?: "Audio"
        }
    }

    private fun pickBestThumbnail(images: List<Image>): String? =
        images
            .filter { it.url.isNotBlank() }
            .maxByOrNull { it.width.coerceAtLeast(0) }
            ?.url

    companion object {
        private const val VOD_CACHE_TTL_MS = 4L * 60L * 60L * 1000L
        private const val LIVE_CACHE_TTL_MS = 15L * 60L * 1000L

        @Volatile
        private var initialized = false

        private fun ensureNewPipeInitialized(downloader: OkHttpNewPipeDownloader) {
            if (initialized) return
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(downloader, Localization.DEFAULT, ContentCountry.DEFAULT)
                    initialized = true
                }
            }
        }
    }
}
