package com.pafleraf.auraaudiowave.data.zophar

import com.pafleraf.auraaudiowave.core.models.Track
import com.pafleraf.auraaudiowave.core.models.ZopharDirectoryPage
import com.pafleraf.auraaudiowave.core.models.ZopharGamePage
import com.pafleraf.auraaudiowave.core.models.ZopharGameSummary
import com.pafleraf.auraaudiowave.core.models.ZopharSystem
import com.pafleraf.auraaudiowave.core.services.ZopharHTMLParser
import com.pafleraf.auraaudiowave.core.vgm.VGMParser
import com.pafleraf.auraaudiowave.data.youtube.OkHttpNewPipeDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

/**
 * Client for Zophar's Domain Music (`https://www.zophar.net/music`) plus local `.vgm`/`.vgz`
 * and `.zophar.zip` importer with persistent cache + WAV rendering for Media3 + DSP playback.
 */
class ZopharMusicService(
    private val client: OkHttpClient = OkHttpNewPipeDownloader.defaultClient(),
) {
    @Volatile
    private var cachedSystems: List<ZopharSystem>? = null
    private val directoryCache = ConcurrentHashMap<String, ZopharDirectoryPage>()
    private val gameCache = ConcurrentHashMap<String, ZopharGamePage>()

    suspend fun fetchSystems(forceRefresh: Boolean = false): Result<List<ZopharSystem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!forceRefresh) {
                    cachedSystems?.takeIf { it.isNotEmpty() }?.let { return@runCatching it }
                }
                val html = fetchHtml("https://www.zophar.net/music")
                val systems = ZopharHTMLParser.parseSystemsIndex(html)
                if (systems.isEmpty()) error("No se pudieron cargar los sistemas de Zophar Music.")
                cachedSystems = systems
                systems
            }
        }

    suspend fun fetchSystemDirectory(
        systemSlug: String,
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): Result<ZopharDirectoryPage> = withContext(Dispatchers.IO) {
        runCatching {
            val safePage = page.coerceAtLeast(1)
            val key = "sys:$systemSlug:p$safePage"
            if (!forceRefresh) directoryCache[key]?.let { return@runCatching it }

            val url = if (safePage == 1) {
                "https://www.zophar.net/music/$systemSlug"
            } else {
                "https://www.zophar.net/music/$systemSlug?page=$safePage"
            }
            val html = fetchHtml(url)
            val parsed = ZopharHTMLParser.parseDirectoryPage(
                html = html,
                defaultSystemSlug = systemSlug,
                currentPage = safePage,
            )
            directoryCache[key] = parsed
            parsed
        }
    }

    suspend fun searchGames(query: String, page: Int = 1): Result<ZopharDirectoryPage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim()
                require(trimmed.isNotEmpty()) { "Escribe el nombre de un juego para buscar en Zophar." }
                val safePage = page.coerceAtLeast(1)
                val key = "search:${trimmed.lowercase()}:p$safePage"
                directoryCache[key]?.let { return@runCatching it }

                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = if (safePage == 1) {
                    "https://www.zophar.net/music/search?search=$encoded"
                } else {
                    "https://www.zophar.net/music/search?search=$encoded&page=$safePage"
                }
                val html = fetchHtml(url)
                val parsed = ZopharHTMLParser.parseDirectoryPage(
                    html = html,
                    defaultSystemSlug = null,
                    currentPage = safePage,
                )
                directoryCache[key] = parsed
                parsed
            }
        }

    suspend fun fetchGamePage(
        summary: ZopharGameSummary,
        forceRefresh: Boolean = false,
    ): Result<ZopharGamePage> = withContext(Dispatchers.IO) {
        runCatching {
            val key = summary.id
            if (!forceRefresh) gameCache[key]?.let { return@runCatching it }

            val html = fetchHtml(summary.pageUrl)
            val parsed = ZopharHTMLParser.parseGamePage(
                html = html,
                systemSlug = summary.systemSlug,
                gameSlug = summary.slug,
                pageUrl = summary.pageUrl,
            )
            gameCache[key] = parsed
            parsed
        }
    }

    /**
     * Imports a local `.vgm` or `.vgz` file into the persistent VGM cache directory,
     * parses GD3 metadata + chips, and pre-renders a 44.1 kHz WAV ready for Media3 + DSP.
     */
    suspend fun importLocalVgmBytes(
        rawBytes: ByteArray,
        fileName: String,
        cacheDir: File,
        coverArtUrl: String? = null,
    ): Result<Track> = withContext(Dispatchers.IO) {
        runCatching {
            cacheDir.mkdirs()
            val safeName = fileName.replace('/', '_').replace('\\', '_')
            val cachedVgm = File(cacheDir, "${rawBytes.size}-$safeName")
            if (!cachedVgm.exists()) {
                cachedVgm.writeBytes(rawBytes)
            }
            val parsed = VGMParser.parse(
                rawData = rawBytes,
                fileName = fileName,
                cachedFileUri = cachedVgm.toURI().toString(),
                coverArtUrl = coverArtUrl,
            )
            val wavFile = File(cacheDir, "${cachedVgm.nameWithoutExtension}-${rawBytes.size}.wav")
            if (!wavFile.exists()) {
                VGMParser.writeWavFile(parsed.pcmSamples, wavFile, parsed.sampleRate)
            }
            parsed.track.copy(audioStreamUrl = cachedVgm.toURI().toString())
        }
    }

    /**
     * Downloads a Zophar original music archive (`*(EMU).zophar.zip`), extracts all `.vgm`/`.vgz`
     * tracks into the local VGM cache with the real game cover art, and returns playable Tracks.
     */
    suspend fun importOriginalVgmArchive(
        archiveUrl: String,
        coverArtUrl: String?,
        cacheDir: File,
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!archiveUrl.endsWith(".zip", ignoreCase = true)) {
                error("Solo se admiten paquetes .zip con archivos .vgm/.vgz (los .7z requieren extracción externa).")
            }
            val req = Request.Builder()
                .url(archiveUrl)
                .header("User-Agent", USER_AGENT)
                .build()
            val zipBytes = client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Error descargando paquete original (HTTP ${res.code})")
                res.body?.bytes() ?: error("El archivo descargado está vacío.")
            }

            cacheDir.mkdirs()
            val imported = mutableListOf<Track>()
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val entryName = entry.name.substringAfterLast('/')
                    if (!entry.isDirectory &&
                        (entryName.endsWith(".vgm", ignoreCase = true) || entryName.endsWith(".vgz", ignoreCase = true))
                    ) {
                        val bytes = zis.readBytes()
                        runCatching {
                            val safeName = entryName.replace('/', '_').replace('\\', '_')
                            val cachedVgm = File(cacheDir, "${bytes.size}-$safeName")
                            if (!cachedVgm.exists()) cachedVgm.writeBytes(bytes)
                            val parsed = VGMParser.parse(
                                rawData = bytes,
                                fileName = entryName,
                                cachedFileUri = cachedVgm.toURI().toString(),
                                coverArtUrl = coverArtUrl,
                            )
                            val wavFile = File(cacheDir, "${cachedVgm.nameWithoutExtension}-${bytes.size}.wav")
                            if (!wavFile.exists()) {
                                VGMParser.writeWavFile(parsed.pcmSamples, wavFile, parsed.sampleRate)
                            }
                            imported.add(parsed.track)
                        }
                    }
                    zis.closeEntry()
                }
            }
            if (imported.isEmpty()) {
                error("El paquete original no contiene archivos .vgm/.vgz compatibles (puede ser SPC/NSF/PSF).")
            }
            imported
        }
    }

    /**
     * Ensures a local `.vgm`/`.vgz` URI has a rendered 44.1 kHz WAV file on disk and returns its `file://` URI.
     */
    suspend fun ensurePlayableWavUri(sourceUri: String, cacheDir: File): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourceFile = File(URI(sourceUri))
                if (!sourceFile.exists()) {
                    error("El archivo local VGM/VGZ ya no existe en la caché.")
                }
                if (sourceFile.extension.equals("wav", ignoreCase = true)) {
                    return@runCatching sourceFile.toURI().toString()
                }
                val bytes = sourceFile.readBytes()
                val wavFile = File(cacheDir, "${sourceFile.nameWithoutExtension}-${bytes.size}.wav")
                if (!wavFile.exists()) {
                    val parsed = VGMParser.parse(
                        rawData = bytes,
                        fileName = sourceFile.name,
                        cachedFileUri = sourceUri,
                    )
                    VGMParser.writeWavFile(parsed.pcmSamples, wavFile, parsed.sampleRate)
                }
                wavFile.toURI().toString()
            }
        }

    private fun fetchHtml(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Zophar devolvió HTTP ${res.code}")
            return res.body?.string().orEmpty()
        }
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
