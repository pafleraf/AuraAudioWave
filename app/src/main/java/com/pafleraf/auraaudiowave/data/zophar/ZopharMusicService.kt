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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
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
     * Imports a local `.vgm` or `.vgz` file into the VGM cache directory and parses GD3 metadata + chips.
     * The 44.1 kHz WAV is rendered lazily on playback to keep import instant and storage bounded.
     */
    suspend fun importLocalVgmBytes(
        rawBytes: ByteArray,
        fileName: String,
        cacheDir: File,
        coverArtUrl: String? = null,
    ): Result<Track> = withContext(Dispatchers.IO) {
        runCatching {
            if (rawBytes.size > MAX_SINGLE_ENTRY_BYTES) {
                error("El archivo \"$fileName\" supera el tamaño máximo permitido (16 MB).")
            }
            cacheDir.mkdirs()
            val safeName = sanitizeFileName(fileName)
            val cachedVgm = File(cacheDir, "${rawBytes.size}-$safeName")
            if (!cachedVgm.exists()) {
                cachedVgm.writeBytes(rawBytes)
            }
            VGMParser.parseMetadataOnly(
                rawData = rawBytes,
                fileName = fileName,
                cachedFileUri = cachedVgm.toURI().toString(),
                coverArtUrl = coverArtUrl,
            )
        }
    }

    /**
     * Downloads a Zophar original music archive (`*(EMU).zophar.zip`), streams and extracts `.vgm`/`.vgz`
     * tracks safely with size guards and fast metadata parsing (WAVs are rendered lazily when played).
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

            cacheDir.mkdirs()
            val tempZip = File.createTempFile("zophar-", ".zip", cacheDir)
            try {
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Error descargando paquete original (HTTP ${res.code})")
                    val contentLen = res.body?.contentLength() ?: -1L
                    if (contentLen > MAX_ARCHIVE_BYTES) {
                        error("El paquete supera el límite de seguridad (${MAX_ARCHIVE_BYTES / (1024 * 1024)} MB).")
                    }
                    val input = res.body?.byteStream() ?: error("El archivo descargado está vacío.")
                    tempZip.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_ARCHIVE_BYTES) {
                                error("El paquete supera el límite de seguridad (${MAX_ARCHIVE_BYTES / (1024 * 1024)} MB).")
                            }
                            out.write(buf, 0, read)
                        }
                    }
                }

                val imported = mutableListOf<Track>()
                ZipInputStream(tempZip.inputStream().buffered()).use { zis ->
                    while (imported.size < MAX_ARCHIVE_TRACKS) {
                        val entry = zis.nextEntry ?: break
                        val entryName = entry.name.substringAfterLast('/')
                        if (!entry.isDirectory &&
                            (entryName.endsWith(".vgm", ignoreCase = true) || entryName.endsWith(".vgz", ignoreCase = true))
                        ) {
                            runCatching {
                                val bytes = readBoundedBytes(zis, MAX_SINGLE_ENTRY_BYTES)
                                val safeName = sanitizeFileName(entryName)
                                val cachedVgm = File(cacheDir, "${bytes.size}-$safeName")
                                if (!cachedVgm.exists()) cachedVgm.writeBytes(bytes)
                                val track = VGMParser.parseMetadataOnly(
                                    rawData = bytes,
                                    fileName = entryName,
                                    cachedFileUri = cachedVgm.toURI().toString(),
                                    coverArtUrl = coverArtUrl,
                                )
                                imported.add(track)
                            }
                        }
                        zis.closeEntry()
                    }
                }
                if (imported.isEmpty()) {
                    error("El paquete original no contiene archivos .vgm/.vgz compatibles (puede ser SPC/NSF/PSF).")
                }
                imported
            } finally {
                if (tempZip.exists()) tempZip.delete()
            }
        }
    }

    /**
     * Ensures a local `.vgm`/`.vgz` URI has a rendered 44.1 kHz WAV file on disk (with LRU cache cap)
     * and returns its `file://` URI.
     */
    suspend fun ensurePlayableWavUri(sourceUri: String, cacheDir: File): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                cacheDir.mkdirs()
                val sourceFile = File(URI(sourceUri))
                if (!sourceFile.exists()) {
                    error("El archivo local VGM/VGZ ya no existe en la caché.")
                }
                if (sourceFile.extension.equals("wav", ignoreCase = true)) {
                    sourceFile.setLastModified(System.currentTimeMillis())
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
                    val tmpWav = File.createTempFile("render-", ".wav.tmp", cacheDir)
                    try {
                        VGMParser.writeWavFile(parsed.pcmSamples, tmpWav, parsed.sampleRate)
                        if (!tmpWav.renameTo(wavFile)) {
                            tmpWav.copyTo(wavFile, overwrite = true)
                            tmpWav.delete()
                        }
                    } finally {
                        if (tmpWav.exists()) tmpWav.delete()
                    }
                    evictOldWavCache(cacheDir, MAX_WAV_CACHE_BYTES, preserve = wavFile)
                } else {
                    wavFile.setLastModified(System.currentTimeMillis())
                }
                wavFile.toURI().toString()
            }
        }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) error("Entrada demasiado grande (> ${maxBytes / (1024 * 1024)} MB)")
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").takeLast(96).ifBlank { "track.vgz" }

    private fun evictOldWavCache(cacheDir: File, maxBytes: Long, preserve: File) {
        val wavFiles = cacheDir.listFiles { f -> f.isFile && f.extension.equals("wav", ignoreCase = true) }
            ?.sortedBy { it.lastModified() }
            ?: return
        var totalBytes = wavFiles.sumOf { it.length() }
        for (file in wavFiles) {
            if (totalBytes <= maxBytes) break
            if (file.absolutePath == preserve.absolutePath) continue
            val len = file.length()
            if (file.delete()) {
                totalBytes -= len
            }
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
        private const val MAX_ARCHIVE_BYTES = 50L * 1024L * 1024L // 50 MB max zip download
        private const val MAX_SINGLE_ENTRY_BYTES = 16 * 1024 * 1024 // 16 MB max single vgm/vgz
        private const val MAX_ARCHIVE_TRACKS = 200
        private const val MAX_WAV_CACHE_BYTES = 150L * 1024L * 1024L // 150 MB LRU WAV cache cap
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
