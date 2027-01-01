package com.pafleraf.auraaudiowave.core.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZopharHTMLParserTest {
    @Test
    fun parsesSystemsAndFlagsVgmNative() {
        val html = """
            <ul>
              <li><a href="/music/sega-mega-drive-genesis">Sega Genesis / Mega Drive</a></li>
              <li><a href="/music/nintendo-snes-spc">Super Nintendo (SPC)</a></li>
              <li><a href="/music/search">Search</a></li>
            </ul>
        """.trimIndent()
        val systems = ZopharHTMLParser.parseSystemsIndex(html)
        assertEquals(2, systems.size)
        assertTrue(systems[0].isVgmNative)
        assertEquals("Consolas", systems[0].group)
        assertEquals("nintendo-snes-spc", systems[1].slug)
    }

    @Test
    fun parsesGamePageTracksAndArchiveLink() {
        val html = """
            <div id="music_info">
              <h2>Sonic the Hedgehog</h2>
              <span class="infoname">Console:</span><span class="infodata">Sega Genesis</span>
              <span class="infoname">Developer:</span><span class="infodata">Sonic Team</span>
            </div>
            <img src="https://www.zophar.net/soundcovers/thumbs_large/sonic.jpg" />
            <div id="mass_download">
              <a href="https://fi.zophar.net/soundfiles/sonic/sonic(EMU).zophar.zip"><p>Download original music files</p></a>
            </div>
            <table id="tracklist">
              <tr class="trackrow">
                <td class="number">1</td>
                <td class="name">Green Hill Zone</td>
                <td class="length">02:15</td>
                <td class="download"><a href="https://fi.zophar.net/soundfiles/sonic/01.mp3">MP3</a></td>
              </tr>
            </table>
        """.trimIndent()

        val page = ZopharHTMLParser.parseGamePage(
            html = html,
            systemSlug = "sega-mega-drive-genesis",
            gameSlug = "sonic-the-hedgehog",
            pageUrl = "https://www.zophar.net/music/sega-mega-drive-genesis/sonic-the-hedgehog",
        )
        assertEquals("Sonic the Hedgehog", page.title)
        assertEquals("Sonic Team", page.developer)
        assertEquals(1, page.tracks.size)
        assertEquals("Green Hill Zone", page.tracks.first().title)
        assertEquals(135.0, page.tracks.first().durationSeconds, 0.01)
        assertTrue(page.originalArchiveUrl?.endsWith(".zip") == true)
    }
}
