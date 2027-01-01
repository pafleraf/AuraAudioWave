package com.pafleraf.auraaudiowave.core.services

import com.pafleraf.auraaudiowave.core.models.ChannelEpisode
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import java.time.Instant
import javax.xml.parsers.SAXParserFactory

data class ParsedYouTubeFeed(
    val channelName: String?,
    val episodes: List<ChannelEpisode>,
)

/**
 * Pure JVM Atom XML parser for YouTube channel feeds (`https://www.youtube.com/feeds/videos.xml?channel_id=...`),
 * ported faithfully from AuraTubeMac's YouTubeRSSParser.swift.
 */
object YouTubeRSSParser {
    private val htmlChannelPatterns = listOf(
        Regex("""feeds/videos\.xml\?channel_id=(UC[a-zA-Z0-9_-]{20,})"""),
        Regex("""rel="canonical"\s+href="https://www\.youtube\.com/channel/(UC[a-zA-Z0-9_-]{20,})""""),
        Regex(""""externalId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})""""),
        Regex(""""channelId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})""""),
    )

    private val urlPrefixRegex = Regex("""^https?://(www\.|m\.)?youtube\.com/""", RegexOption.IGNORE_CASE)
    private val pathPrefixRegex = Regex("""^(channel/|c/|user/)""", RegexOption.IGNORE_CASE)
    private val suffixRegex = Regex("""(/(videos|featured|streams|shorts).*|\?.*|/+)$""", RegexOption.IGNORE_CASE)

    fun isCanonicalChannelId(id: String): Boolean = id.startsWith("UC") && id.length >= 20

    fun normalizeChannelQuery(rawQuery: String): String {
        var s = rawQuery.trim()
        s = urlPrefixRegex.replace(s, "")
        s = pathPrefixRegex.replace(s, "")
        s = suffixRegex.replace(s, "")
        s = s.trim()
        return s.ifEmpty { rawQuery.trim() }
    }

    fun extractChannelIdFromHtml(html: String): String? {
        for (pattern in htmlChannelPatterns) {
            val match = pattern.find(html)
            val id = match?.groupValues?.getOrNull(1)
            if (id != null && isCanonicalChannelId(id)) return id
        }
        return null
    }

    fun parse(
        xmlContent: String,
        channelId: String,
        fallbackChannelName: String,
        maxEntries: Int = 12,
        nowMs: Long = System.currentTimeMillis(),
    ): ParsedYouTubeFeed {
        val handler = FeedHandler(maxEntries = maxEntries)
        try {
            val factory = SAXParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            factory.newSAXParser().parse(InputSource(StringReader(xmlContent)), handler)
        } catch (_: Exception) {
            // Return partial or empty parsed feed on malformed XML
        }

        val resolvedName = handler.feedAuthorName?.takeIf { it.isNotBlank() }
            ?: handler.feedTitle?.takeIf { it.isNotBlank() }
            ?: fallbackChannelName

        val episodes = handler.entries.mapIndexedNotNull { idx, entry ->
            val vid = entry.videoId?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
            val title = entry.title?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
            val pubMs = entry.publishedRaw?.let(::parseIso8601Millis)
                ?: (nowMs - idx.toLong() * 3_600_000L)
            val thumb = entry.thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }
                ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
            val epAuthor = entry.authorName?.trim()?.takeIf { it.isNotEmpty() } ?: resolvedName

            ChannelEpisode(
                videoId = vid,
                url = "https://www.youtube.com/watch?v=$vid",
                title = title,
                author = epAuthor,
                channelId = channelId,
                channelName = resolvedName,
                durationSeconds = 360.0,
                thumbnailUrl = thumb,
                addedAt = nowMs,
                publishedAt = pubMs,
            )
        }

        return ParsedYouTubeFeed(
            channelName = handler.feedAuthorName?.takeIf { it.isNotBlank() }
                ?: handler.feedTitle?.takeIf { it.isNotBlank() },
            episodes = episodes,
        )
    }

    private fun parseIso8601Millis(raw: String): Long? =
        runCatching { Instant.parse(raw.trim()).toEpochMilli() }.getOrNull()

    private class RawEntry {
        var videoId: String? = null
        var title: String? = null
        var publishedRaw: String? = null
        var authorName: String? = null
        var thumbnailUrl: String? = null
    }

    private class FeedHandler(private val maxEntries: Int) : DefaultHandler() {
        var feedTitle: String? = null
        var feedAuthorName: String? = null
        val entries = mutableListOf<RawEntry>()

        private var inEntry = false
        private var inAuthor = false
        private var currentEntry = RawEntry()
        private val textBuf = StringBuilder()

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
            val tag = qName.orEmpty()
            textBuf.setLength(0)
            when (tag) {
                "entry" -> {
                    inEntry = true
                    currentEntry = RawEntry()
                }

                "author" -> inAuthor = true

                "media:thumbnail" -> if (inEntry) {
                    val url = attributes?.getValue("url")
                    if (!url.isNullOrBlank()) {
                        currentEntry.thumbnailUrl = url
                    }
                }
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            textBuf.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tag = qName.orEmpty()
            val text = textBuf.toString().trim()

            when {
                tag == "entry" -> {
                    if (entries.size < maxEntries) entries.add(currentEntry)
                    inEntry = false
                }

                tag == "author" -> inAuthor = false

                inEntry -> when (tag) {
                    "yt:videoId" -> currentEntry.videoId = text
                    "title" -> if (currentEntry.title == null && text.isNotEmpty()) currentEntry.title = text
                    "published" -> currentEntry.publishedRaw = text
                    "name" -> if (inAuthor && text.isNotEmpty()) currentEntry.authorName = text
                }

                else -> when (tag) {
                    "title" -> if (feedTitle == null && text.isNotEmpty()) feedTitle = text
                    "name" -> if (inAuthor && feedAuthorName == null && text.isNotEmpty()) feedAuthorName = text
                }
            }
            textBuf.setLength(0)
        }
    }
}
