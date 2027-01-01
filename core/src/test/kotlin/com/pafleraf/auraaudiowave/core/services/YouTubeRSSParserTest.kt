package com.pafleraf.auraaudiowave.core.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeRSSParserTest {
    @Test
    fun parsesAtomFeedEntriesAndMetadata() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015"
                  xmlns:media="http://search.yahoo.com/mrss/"
                  xmlns="http://www.w3.org/2005/Atom">
              <title>Chillhop Music</title>
              <author>
                <name>Chillhop Music</name>
              </author>
              <entry>
                <yt:videoId>AodSJJ-ZvuI</yt:videoId>
                <title>Winter Lofi Mix</title>
                <author><name>Chillhop Music</name></author>
                <published>2026-12-01T15:00:00+00:00</published>
                <media:group>
                  <media:thumbnail url="https://i.ytimg.com/vi/AodSJJ-ZvuI/hqdefault.jpg" />
                </media:group>
              </entry>
            </feed>
        """.trimIndent()

        val parsed = YouTubeRSSParser.parse(
            xmlContent = xml,
            channelId = "UCOxqgCwgOqC2lMqC5PYz_Dg",
            fallbackChannelName = "Fallback",
        )
        assertEquals("Chillhop Music", parsed.channelName)
        assertEquals(1, parsed.episodes.size)
        assertEquals("AodSJJ-ZvuI", parsed.episodes.first().videoId)
        assertEquals("Winter Lofi Mix", parsed.episodes.first().title)
        assertTrue(parsed.episodes.first().publishedAt > 0L)
    }

    @Test
    fun extractsChannelIdFromHtmlAndNormalizesQueries() {
        val html = """<link rel="canonical" href="https://www.youtube.com/channel/UCSJ4gkVC6NrvII8umztf0Ow">"""
        assertEquals("UCSJ4gkVC6NrvII8umztf0Ow", YouTubeRSSParser.extractChannelIdFromHtml(html))
        assertEquals("@LofiGirl", YouTubeRSSParser.normalizeChannelQuery("https://www.youtube.com/@LofiGirl/videos"))
        assertTrue(YouTubeRSSParser.isCanonicalChannelId("UCSJ4gkVC6NrvII8umztf0Ow"))
    }
}
