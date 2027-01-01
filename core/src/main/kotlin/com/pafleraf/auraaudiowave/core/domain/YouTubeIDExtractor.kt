package com.pafleraf.auraaudiowave.core.domain

import java.net.URI

/**
 * Canonical 11-character YouTube video ID extractor.
 * Supports standard watch URLs, youtu.be links, /shorts/, /live/, /embed/, /v/, and raw 11-char IDs.
 * Enforces exact domain boundaries to reject lookalike domains.
 */
object YouTubeIDExtractor {
    private val allowedPathPrefixes = setOf("shorts", "live", "embed", "v")
    private val fallbackRegex = Regex(
        """(?:^|//|(?:www\.|m\.|music\.)?)(?:youtube\.com/(?:watch\?(?:.*&)?v=|v/|embed/|shorts/|live/)|youtu\.be/)([a-zA-Z0-9_-]{11})""",
        RegexOption.IGNORE_CASE,
    )

    fun isValidVideoId(candidate: String): Boolean {
        if (candidate.length != 11) return false
        return candidate.all { ch ->
            ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' || ch == '-'
        }
    }

    fun extract(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        if (isValidVideoId(trimmed)) return trimmed

        val normalizedUrl = if (
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = runCatching { URI(normalizedUrl) }.getOrNull()
        val host = uri?.host?.lowercase()
        if (!host.isNullOrEmpty()) {
            if (host == "youtu.be" || host.endsWith(".youtu.be")) {
                val firstSegment = uri.path.orEmpty().split('/').firstOrNull { it.isNotEmpty() }
                return firstSegment?.takeIf { isValidVideoId(it) }
            }

            val isYouTubeDomain = host == "youtube.com" ||
                host.endsWith(".youtube.com") ||
                host == "youtube-nocookie.com" ||
                host.endsWith(".youtube-nocookie.com")

            if (isYouTubeDomain) {
                val vParam = extractQueryParam(uri.rawQuery, "v")
                if (vParam != null && isValidVideoId(vParam)) {
                    return vParam
                }
                val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
                if (segments.size >= 2 &&
                    segments[0].lowercase() in allowedPathPrefixes &&
                    isValidVideoId(segments[1])
                ) {
                    return segments[1]
                }
                return null
            }

            if (host.contains('.')) {
                return null
            }
        }

        val match = fallbackRegex.find(trimmed) ?: return null
        val id = match.groupValues.getOrNull(1) ?: return null
        return id.takeIf { isValidVideoId(it) }
    }

    private fun extractQueryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrEmpty()) return null
        for (pair in rawQuery.split('&')) {
            val eqIdx = pair.indexOf('=')
            val k = if (eqIdx >= 0) pair.substring(0, eqIdx) else pair
            if (k == key && eqIdx >= 0) {
                return pair.substring(eqIdx + 1)
            }
        }
        return null
    }
}
