package com.pafleraf.auraaudiowave.data.youtube

import com.pafleraf.auraaudiowave.core.models.SubscribedChannel
import com.pafleraf.auraaudiowave.core.services.YouTubeRSSParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import java.net.URLEncoder

/**
 * Resolves YouTube channels by UC ID, @handle, URL, or display name, and fetches their
 * live Atom XML RSS feed directly on-device (no server required).
 */
class YouTubeChannelService(
    private val client: OkHttpClient = OkHttpNewPipeDownloader.defaultClient(),
) {
    suspend fun resolveAndFetchChannel(
        rawQuery: String,
        existingSubscribedAt: Long? = null,
    ): Result<SubscribedChannel> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawQuery.trim()
            require(trimmed.isNotEmpty()) { "Introduce un nombre, @handle o enlace de canal." }

            val clean = YouTubeRSSParser.normalizeChannelQuery(trimmed)
            val nowMs = System.currentTimeMillis()

            var channelId: String? = when {
                YouTubeRSSParser.isCanonicalChannelId(clean) -> clean
                else -> knownChannelIds[clean.lowercase().removePrefix("@")]
            }
            var resolvedHandle = if (clean.startsWith("@")) clean else "@${clean.replace(" ", "")}"
            var resolvedName = clean.removePrefix("@")
            var resolvedAvatar = ""

            // Step 1: Try HTML lookup for @handle or direct youtube.com channel URL
            if (channelId == null) {
                val candidateUrl = when {
                    trimmed.startsWith("http://", ignoreCase = true) ||
                        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                    clean.startsWith("@") -> "https://www.youtube.com/$clean"
                    else -> "https://www.youtube.com/@${clean.replace(" ", "")}"
                }
                channelId = fetchHtmlAndExtractChannelId(candidateUrl)
            }

            // Step 2: Fallback to NewPipeExtractor channel search for arbitrary display names
            if (channelId == null) {
                val searchHandler = ServiceList.YouTube.searchQHFactory.fromQuery(
                    trimmed,
                    listOf("channels"),
                    "",
                )
                val info = SearchInfo.getInfo(ServiceList.YouTube, searchHandler)
                val firstChannel = info.relatedItems.filterIsInstance<ChannelInfoItem>().firstOrNull()
                if (firstChannel != null) {
                    resolvedName = firstChannel.name.ifBlank { resolvedName }
                    resolvedAvatar = firstChannel.thumbnails.maxByOrNull { it.width }?.url.orEmpty()
                    val urlNorm = YouTubeRSSParser.normalizeChannelQuery(firstChannel.url)
                    channelId = if (YouTubeRSSParser.isCanonicalChannelId(urlNorm)) {
                        urlNorm
                    } else {
                        if (urlNorm.startsWith("@")) resolvedHandle = urlNorm
                        fetchHtmlAndExtractChannelId(firstChannel.url)
                    }
                }
            }

            val canonicalId = channelId
                ?: error("No se pudo localizar el canal de YouTube \"$trimmed\". Prueba con su @usuario o enlace directo.")

            // Step 3: Fetch public YouTube Atom XML RSS feed
            val encodedId = URLEncoder.encode(canonicalId, "UTF-8")
            val rssUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$encodedId"
            val req = Request.Builder()
                .url(rssUrl)
                .header("Accept", "application/atom+xml, application/xml, text/xml")
                .header("User-Agent", "Mozilla/5.0")
                .build()

            val xml = client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("El feed RSS devolvió HTTP ${res.code}")
                res.body?.string().orEmpty()
            }

            val parsed = YouTubeRSSParser.parse(
                xmlContent = xml,
                channelId = canonicalId,
                fallbackChannelName = resolvedName,
                maxEntries = 15,
                nowMs = nowMs,
            )

            val finalName = parsed.channelName?.takeIf { it.isNotBlank() } ?: resolvedName
            val finalAvatar = resolvedAvatar.ifBlank {
                parsed.episodes.firstOrNull()?.thumbnailUrl.orEmpty()
                    .ifBlank { "https://i.ytimg.com/vi/AodSJJ-ZvuI/hqdefault.jpg" }
            }

            SubscribedChannel(
                channelId = canonicalId,
                name = finalName,
                handle = resolvedHandle,
                avatarUrl = finalAvatar,
                subscribedAt = existingSubscribedAt ?: nowMs,
                lastCheckedAt = nowMs,
                episodes = parsed.episodes,
            )
        }
    }

    private fun fetchHtmlAndExtractChannelId(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Cookie", "SOCS=CAI")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@runCatching null
            val html = res.body?.string().orEmpty()
            YouTubeRSSParser.extractChannelIdFromHtml(html)
        }
    }.getOrNull()

    companion object {
        private val knownChannelIds = mapOf(
            "chillhop" to "UCOxqgCwgOqC2lMqC5PYz_Dg",
            "chillhopmusic" to "UCOxqgCwgOqC2lMqC5PYz_Dg",
            "lofigirl" to "UCSJ4gkVC6NrvII8umztf0Ow",
        )
    }
}
