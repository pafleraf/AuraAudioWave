package com.pafleraf.auraaudiowave.core.services

import com.pafleraf.auraaudiowave.core.models.ZopharDirectoryPage
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem
import com.pafleraf.auraaudiowave.core.models.ZopharTrackEntry
import kotlin.math.max

/**
 * Pure, offline-testable HTML parsers for Zophar's Domain Music (`https://www.zophar.net/music`),
 * ported faithfully from AuraTubeMac's ZopharHTMLParser.swift.
 */
object ZopharHTMLParser {
    private val excludedRootSlugs = setOf(
        "search", "popular", "developer", "publisher", "year", "letter", "composer",
    )

    private val computerSlugs = setOf(
        "amiga", "atari-st", "atari-8bit", "commodore-64", "fm-towns",
        "ms-dos", "msx2", "pc-8801", "pc-9801", "sharp-x1",
        "windows", "x68000", "spectrum", "kss", "s98", "hsvc",
    )

    private val regexOpts = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)

    fun parseSystemsIndex(html: String): List<ZopharSystem> {
        val pattern = Regex("""<li[^>]*>\s*<a\s+href="/music/([a-z0-9\-]+)"[^>]*>(.*?)</a>\s*</li>""", regexOpts)
        val seen = HashSet<String>()
        val results = mutableListOf<ZopharSystem>()

        for (match in pattern.findAll(html)) {
            val slug = match.groupValues[1].lowercase()
            if (slug in excludedRootSlugs || !seen.add(slug)) continue
            val name = decodeHtmlEntities(stripTags(match.groupValues[2])).trim()
            if (name.isEmpty()) continue

            val isVgm = slug in ZopharSystem.vgmNativeSlugs || name.contains("vgm", ignoreCase = true)
            val group = when {
                slug == "arcade" -> "Arcade"
                slug in computerSlugs -> "Ordenadores"
                else -> "Consolas"
            }

            results.add(
                ZopharSystem(
                    slug = slug,
                    name = name,
                    group = group,
                    isVgmNative = isVgm,
                    pageUrl = "https://www.zophar.net/music/$slug",
                ),
            )
        }
        return results
    }

    fun parseDirectoryPage(
        html: String,
        defaultSystemSlug: String? = null,
        currentPage: Int = 1,
    ): ZopharDirectoryPage {
        val rowRegex = Regex("""<tr\s+class="regularrow(?:_image)?"[^>]*>(.*?)</tr>""", regexOpts)
        val nameCellRegex = Regex("""<td\s+class="name"[^>]*>(.*?)</td>""", regexOpts)
        val linkRegex = Regex("""<a\s+href="/music/([a-z0-9\-]+)/([^"?#]+)"[^>]*>(.*?)</a>""", regexOpts)
        val altRegex = Regex("""<span\s+class="alternative_names"[^>]*>(.*?)</span>""", regexOpts)
        val thumbRegex = Regex("""<img\s+[^>]*src="(https?://[^"]+soundcovers[^"]+)"""", regexOpts)
        val consoleRegex = Regex("""<td\s+class="console"[^>]*>(.*?)</td>""", regexOpts)

        val seen = HashSet<String>()
        val games = mutableListOf<ZopharGameSummary>()

        for (match in rowRegex.findAll(html)) {
            val rowHtml = match.groupValues[1]
            if (rowHtml.contains("""class="download"""")) continue

            val nameCell = nameCellRegex.find(rowHtml)?.groupValues?.getOrNull(1) ?: continue
            val linkMatch = linkRegex.find(nameCell) ?: continue

            val sysSlug = linkMatch.groupValues[1].lowercase()
            val gameSlug = linkMatch.groupValues[2]
            if (sysSlug in excludedRootSlugs) continue
            val key = "$sysSlug/$gameSlug"
            if (!seen.add(key)) continue

            val title = decodeHtmlEntities(stripTags(linkMatch.groupValues[3])).trim()
            if (title.isEmpty()) continue

            val altNames = altRegex.find(nameCell)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(stripTags(it)).trim() }
                ?.takeIf { it.isNotEmpty() }

            val thumbUrl = thumbRegex.find(rowHtml)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(it) }

            val systemDisplay = consoleRegex.find(rowHtml)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(stripTags(it)).trim() }
                ?.takeIf { it.isNotEmpty() }

            games.add(
                ZopharGameSummary(
                    slug = gameSlug,
                    systemSlug = defaultSystemSlug ?: sysSlug,
                    systemDisplayName = systemDisplay,
                    title = title,
                    alternativeNames = altNames,
                    thumbnailUrl = thumbUrl,
                    pageUrl = "https://www.zophar.net/music/$sysSlug/$gameSlug",
                ),
            )
        }

        val totalPages = parseTotalPages(html, currentPage)
        return ZopharDirectoryPage(games = games, currentPage = max(1, currentPage), totalPages = totalPages)
    }

    fun parseGamePage(
        html: String,
        systemSlug: String,
        gameSlug: String,
        pageUrl: String,
    ): ZopharGamePage {
        val infoBlock = Regex("""<div\s+id="music_info"[^>]*>(.*?)</div>""", regexOpts)
            .find(html)?.groupValues?.getOrNull(1) ?: html

        val title = Regex("""<h2[^>]*>(.*?)</h2>""", regexOpts)
            .find(infoBlock)?.groupValues?.getOrNull(1)
            ?.let { decodeHtmlEntities(stripTags(it)).trim() }
            ?.takeIf { it.isNotEmpty() }
            ?: gameSlug.replace('-', ' ').replaceFirstChar { it.uppercase() }

        val releaseDate = extractInfoField(infoBlock, "Release date")
        val consoleName = extractInfoField(infoBlock, "Console") ?: systemSlug
        val developer = extractInfoField(infoBlock, "Developer")
        val publisher = extractInfoField(infoBlock, "Publisher")
        val rippedBy = extractInfoField(infoBlock, "Ripped by")

        val tracklistIdx = html.indexOf("""<table id="tracklist"""", ignoreCase = true)
        val preTracklistHtml = if (tracklistIdx >= 0) html.substring(0, tracklistIdx) else html

        val largeCoverUrl = Regex("""<img\s+[^>]*src="(https?://[^"]+soundcovers[^"]+)"""", regexOpts)
            .find(preTracklistHtml)?.groupValues?.getOrNull(1)
            ?.let { decodeHtmlEntities(it) }

        val massDownloadBlock = Regex("""<div\s+id="mass_download"[^>]*>(.*?)</div>""", regexOpts)
            .find(html)?.groupValues?.getOrNull(1).orEmpty()
        val archivePair = parseOriginalArchive(massDownloadBlock)

        val tracklistBlock = Regex("""<table\s+id="tracklist"[^>]*>(.*?)</table>""", regexOpts)
            .find(html)?.groupValues?.getOrNull(1).orEmpty()
        val tracks = parseTracklist(tracklistBlock)

        return ZopharGamePage(
            slug = gameSlug,
            systemSlug = systemSlug,
            title = title,
            consoleName = consoleName,
            releaseDate = releaseDate,
            developer = developer,
            publisher = publisher,
            rippedBy = rippedBy,
            largeCoverUrl = largeCoverUrl,
            pageUrl = pageUrl,
            tracks = tracks,
            originalArchiveUrl = archivePair?.first,
            originalArchiveLabel = archivePair?.second,
        )
    }

    fun parseDuration(raw: String): Double {
        val parts = raw.trim().split(':').mapNotNull { it.trim().toDoubleOrNull() }
        return when (parts.size) {
            2 -> max(1.0, parts[0] * 60.0 + parts[1])
            3 -> max(1.0, parts[0] * 3600.0 + parts[1] * 60.0 + parts[2])
            else -> 120.0
        }
    }

    private fun parseTotalPages(html: String, currentPage: Int): Int {
        var maxPage = max(1, currentPage)
        Regex("""Page\s+\d+\s+of\s+(\d+)""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.let { if (it > maxPage) maxPage = it }

        val pagBlock = Regex("""<div\s+class="pagination"[^>]*>(.*?)</div>""", regexOpts)
            .find(html)?.groupValues?.getOrNull(1)
        if (pagBlock != null) {
            Regex("""[?&]page=(\d+)""").findAll(pagBlock).forEach { m ->
                val num = m.groupValues[1].toIntOrNull() ?: return@forEach
                if (num > maxPage) maxPage = num
            }
        }
        return maxPage
    }

    private fun extractInfoField(block: String, label: String): String? {
        val escaped = Regex.escape(label)
        val regex = Regex(
            """<span\s+class="infoname"[^>]*>\s*$escaped:?\s*</span>\s*<span\s+class="infodata"[^>]*>(.*?)</span>""",
            regexOpts,
        )
        val raw = regex.find(block)?.groupValues?.getOrNull(1) ?: return null
        return decodeHtmlEntities(stripTags(raw)).replace(Regex("""\s+"""), " ").trim().takeIf { it.isNotEmpty() }
    }

    private fun parseOriginalArchive(block: String): Pair<String, String>? {
        if (block.isEmpty()) return null
        val regex = Regex("""<a\s+href="(https?://[^"]+\.(?:zip|7z))"[^>]*>.*?<p[^>]*>(.*?)</p>""", regexOpts)
        for (m in regex.findAll(block)) {
            val href = decodeHtmlEntities(m.groupValues[1])
            val label = decodeHtmlEntities(stripTags(m.groupValues[2])).trim()
            if (label.contains("original", ignoreCase = true) || href.contains("emu", ignoreCase = true)) {
                return href to label
            }
        }
        return null
    }

    private fun parseTracklist(block: String): List<ZopharTrackEntry> {
        if (block.isEmpty()) return emptyList()
        val rowRegex = Regex("""<tr[^>]*class="[^"]*trackrow[^"]*"[^>]*>(.*?)</tr>""", regexOpts)
        val dlRegex = Regex("""<td\s+class="download"[^>]*>\s*<a\s+href="(https?://[^"]+)"""", regexOpts)
        val numRegex = Regex("""<td\s+class="number"[^>]*>(.*?)</td>""", regexOpts)
        val nameRegex = Regex("""<td\s+class="name"[^>]*>(.*?)</td>""", regexOpts)
        val lenRegex = Regex("""<td\s+class="length"[^>]*>(.*?)</td>""", regexOpts)

        return rowRegex.findAll(block).mapIndexedNotNull { idx, m ->
            val row = m.groupValues[1]
            val streamUrl = dlRegex.find(row)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(it) } ?: return@mapIndexedNotNull null

            val trackNum = numRegex.find(row)?.groupValues?.getOrNull(1)
                ?.let { stripTags(it).filter(Char::isDigit).toIntOrNull() }
                ?: (idx + 1)

            val name = nameRegex.find(row)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(stripTags(it)).trim() }
                ?.takeIf { it.isNotEmpty() }
                ?: "Pista $trackNum"

            val lengthRaw = lenRegex.find(row)?.groupValues?.getOrNull(1)
                ?.let { stripTags(it).trim() }
                ?: "02:00"

            ZopharTrackEntry(
                trackNumber = trackNum,
                title = name,
                durationSeconds = parseDuration(lengthRaw),
                streamUrl = streamUrl,
            )
        }.toList()
    }

    private fun stripTags(html: String): String =
        html.replace(Regex("""<[^>]+>"""), " ").replace(Regex("""\s+"""), " ")

    fun decodeHtmlEntities(text: String): String {
        var result = text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")

        result = Regex("""&#(\d+);""").replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && Character.isValidCodePoint(code)) {
                String(Character.toChars(code))
            } else {
                match.value
            }
        }
        return result
    }
}
