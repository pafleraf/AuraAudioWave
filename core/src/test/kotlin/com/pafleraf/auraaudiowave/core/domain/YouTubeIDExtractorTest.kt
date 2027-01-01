package com.pafleraf.auraaudiowave.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeIDExtractorTest {
    @Test
    fun extractsStandardAndShortYouTubeUrls() {
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("AodSJJ-ZvuI"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("https://www.youtube.com/watch?v=AodSJJ-ZvuI"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("https://m.youtube.com/watch?list=PL123&v=AodSJJ-ZvuI&t=42s"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("https://youtu.be/AodSJJ-ZvuI?si=abc123"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("https://youtube.com/shorts/AodSJJ-ZvuI"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("https://www.youtube.com/live/AodSJJ-ZvuI?feature=share"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("https://www.youtube-nocookie.com/embed/AodSJJ-ZvuI"))
        assertEquals("AodSJJ-ZvuI", YouTubeIDExtractor.extract("music.youtube.com/watch?v=AodSJJ-ZvuI"))
    }

    @Test
    fun rejectsLookalikeAndInvalidInputs() {
        assertNull(YouTubeIDExtractor.extract(""))
        assertNull(YouTubeIDExtractor.extract("   "))
        assertNull(YouTubeIDExtractor.extract("https://notyoutube.com/watch?v=AodSJJ-ZvuI"))
        assertNull(YouTubeIDExtractor.extract("https://evil-youtu.be/AodSJJ-ZvuI"))
        assertNull(YouTubeIDExtractor.extract("https://example.com/AodSJJ-ZvuI"))
        assertFalse(YouTubeIDExtractor.isValidVideoId("short"))
        assertTrue(YouTubeIDExtractor.isValidVideoId("jfKfPfyJRdk"))
    }
}
