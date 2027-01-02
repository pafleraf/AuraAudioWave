package com.pafleraf.auraaudiowave.transfer

import com.pafleraf.auraaudiowave.core.domain.BackupImportMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.security.SecureRandom

/**
 * Lightweight on-demand local Wi-Fi HTTP server so users on Google TV (or Android) can scan
 * a QR code from their phone or Mac to send YouTube links or import an AuraTube v2 JSON backup.
 * Starts only on explicit user action and stops immediately when dismissed.
 */
class LocalTransferServer(
    private val onYouTubeUrlReceived: (url: String, playNow: Boolean) -> Unit,
    private val onBackupJsonReceived: (json: String, mode: BackupImportMode) -> Result<String>,
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    @Volatile
    private var sessionToken: String = ""

    val isRunning: Boolean
        get() = serverSocket?.isClosed == false

    fun start(scope: CoroutineScope, preferredPort: Int = 8765): String? {
        stop()
        val socket = runCatching { ServerSocket(preferredPort) }
            .recoverCatching { ServerSocket(0) }
            .getOrNull() ?: return null

        serverSocket = socket
        sessionToken = generateSessionToken()
        val ip = findLocalLanIpv4() ?: "127.0.0.1"
        val url = "http://$ip:${socket.localPort}"

        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                launch(Dispatchers.IO) {
                    handleClient(client)
                }
            }
        }

        return url
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
            // Ignore close errors
        }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 10_000
            val input = BufferedInputStream(s.getInputStream())
            val output = s.getOutputStream()

            val requestLine = readLineCrlf(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore('?')

            val headers = mutableMapOf<String, String>()
            while (headers.size < MAX_HEADERS) {
                val line = readLineCrlf(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] =
                        line.substring(colon + 1).trim()
                }
            }

            val rawContentLength = headers["content-length"]?.toLongOrNull() ?: 0L
            if (rawContentLength < 0L) {
                writeResponse(output, 400, "text/plain; charset=utf-8", "Content-Length inválido.")
                return
            }
            if (rawContentLength > MAX_BODY_BYTES) {
                writeResponse(
                    output,
                    413,
                    "text/plain; charset=utf-8",
                    "Archivo demasiado grande (máximo ${MAX_BODY_BYTES / (1024 * 1024)} MB).",
                )
                return
            }
            val contentLength = rawContentLength.toInt()
            val bodyBytes = if (contentLength > 0) readExact(input, contentLength) else ByteArray(0)
            val bodyText = bodyBytes.toString(Charsets.UTF_8)

            when {
                method == "GET" && path == "/" -> {
                    val pageHtml = COMPANION_HTML.replace("__AURA_TOKEN__", sessionToken)
                    writeResponse(output, 200, "text/html; charset=utf-8", pageHtml)
                }

                method == "POST" && (path == "/api/youtube" || path == "/api/backup") -> {
                    if (!isAuthorizedPost(headers)) {
                        writeResponse(output, 403, "text/plain; charset=utf-8", "Sesión inválida o origen no autorizado. Recarga la página.")
                        return
                    }
                    if (path == "/api/youtube") {
                        val params = parseFormUrlEncoded(bodyText)
                        val ytUrl = params["url"].orEmpty().trim()
                        val playNow = params["mode"] != "queue"
                        if (ytUrl.isBlank()) {
                            writeResponse(output, 400, "text/plain; charset=utf-8", "Introduce un enlace o ID de YouTube.")
                        } else {
                            onYouTubeUrlReceived(ytUrl, playNow)
                            writeResponse(
                                output,
                                200,
                                "text/plain; charset=utf-8",
                                if (playNow) "Enviado a AudioWave para reproducir." else "Añadido a la cola de AudioWave.",
                            )
                        }
                    } else {
                        val modeHeader = headers["x-aura-import-mode"]?.lowercase()
                        val mode = if (modeHeader == "replace") BackupImportMode.REPLACE else BackupImportMode.MERGE
                        val result = onBackupJsonReceived(bodyText, mode)
                        result.onSuccess { msg ->
                            writeResponse(output, 200, "text/plain; charset=utf-8", msg)
                        }.onFailure { err ->
                            writeResponse(output, 400, "text/plain; charset=utf-8", err.message ?: "Backup JSON inválido.")
                        }
                    }
                }

                else -> {
                    writeResponse(output, 404, "text/plain; charset=utf-8", "Not found")
                }
            }
        }
    }

    private fun isAuthorizedPost(headers: Map<String, String>): Boolean {
        val token = headers["x-aura-token"]
        if (sessionToken.isEmpty() || token != sessionToken) return false
        val origin = headers["origin"]
        val host = headers["host"]
        if (!origin.isNullOrBlank() && !host.isNullOrBlank()) {
            val originAuthority = runCatching { URI(origin).authority }.getOrNull()
            if (originAuthority != null && !originAuthority.equals(host, ignoreCase = true)) {
                return false
            }
        }
        return true
    }

    private fun generateSessionToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun readLineCrlf(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (baos.size() < MAX_HEADER_LINE_BYTES) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.UTF_8)
            }
            baos.write(b)
            prev = b
        }
        return null
    }

    private fun readExact(input: BufferedInputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(out, offset, count - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == count) out else out.copyOf(offset)
    }

    private fun parseFormUrlEncoded(raw: String): Map<String, String> =
        raw.split('&').mapNotNull { pair ->
            val eq = pair.indexOf('=')
            if (eq <= 0) return@mapNotNull null
            runCatching {
                val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
                val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                k to v
            }.getOrNull()
        }.toMap()

    private fun writeResponse(output: OutputStream, status: Int, contentType: String, body: String) {
        val payload = body.toByteArray(Charsets.UTF_8)
        val statusText = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            413 -> "Payload Too Large"
            else -> "Not Found"
        }
        val header = buildString {
            append("HTTP/1.1 $status $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${payload.size}\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        output.write(payload)
        output.flush()
    }

    private fun findLocalLanIpv4(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            var fallback: String? = null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        if (iface.name.startsWith("wlan") || iface.name.startsWith("eth")) {
                            return host
                        }
                        if (fallback == null) fallback = host
                    }
                }
            }
            fallback
        }.getOrNull()
    }

    companion object {
        private const val MAX_BODY_BYTES = 5 * 1024 * 1024 // 5 MB max JSON backup
        private const val MAX_HEADER_LINE_BYTES = 8 * 1024
        private const val MAX_HEADERS = 64

        private val COMPANION_HTML = """
            <!doctype html>
            <html lang="es">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>AudioWave · Envío rápido</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; background: #090A0F; color: #F8FAFC; margin: 0; padding: 24px; }
                .wrap { max-width: 520px; margin: 0 auto; display: grid; gap: 18px; }
                .card { background: #121624; border: 1px solid #1E293B; border-radius: 22px; padding: 20px; }
                h1 { margin: 0 0 6px; font-size: 1.45rem; }
                h2 { margin: 0 0 12px; font-size: 1.05rem; color: #38BDF8; }
                p { margin: 0 0 12px; color: #94A3B8; font-size: 0.92rem; }
                input[type=text], select { width: 100%; box-sizing: border-box; background: #090A0F; color: #F8FAFC; border: 1px solid #334155; border-radius: 14px; padding: 12px 14px; font-size: 1rem; margin-bottom: 12px; }
                input[type=file] { width: 100%; margin-bottom: 12px; color: #CBD5E1; }
                .row { display: flex; gap: 10px; }
                button { flex: 1; background: #38BDF8; color: #04131E; border: 0; border-radius: 14px; padding: 12px 14px; font-weight: 700; font-size: 0.95rem; cursor: pointer; }
                button.secondary { background: #1E293B; color: #E2E8F0; }
                .status { min-height: 20px; font-size: 0.9rem; color: #34D399; margin-top: 8px; }
              </style>
            </head>
            <body>
              <div class="wrap">
                <div>
                  <h1>AudioWave</h1>
                  <p>Envía enlaces de YouTube o tu copia de seguridad JSON v2 (Mac/Web) directamente a este dispositivo.</p>
                </div>

                <div class="card">
                  <h2>Enviar audio de YouTube</h2>
                  <input id="ytUrl" type="text" placeholder="Pega enlace de YouTube o ID de 11 caracteres..." />
                  <div class="row">
                    <button onclick="sendYt('play')">Reproducir ahora</button>
                    <button class="secondary" onclick="sendYt('queue')">Añadir a la cola</button>
                  </div>
                  <div id="ytStatus" class="status"></div>
                </div>

                <div class="card">
                  <h2>Importar backup AuraTube (.json v2)</h2>
                  <p>Compatible con exportaciones de AuraTubeMac y AuraTube Web.</p>
                  <input id="backupFile" type="file" accept=".json,application/json" />
                  <select id="importMode">
                    <option value="merge">Fusionar con la biblioteca actual</option>
                    <option value="replace">Sustituir biblioteca actual</option>
                  </select>
                  <button onclick="sendBackup()">Importar copia de seguridad</button>
                  <div id="backupStatus" class="status"></div>
                </div>
              </div>
              <script>
                const AURA_TOKEN = '__AURA_TOKEN__';
                async function sendYt(mode) {
                  const url = document.getElementById('ytUrl').value.trim();
                  const st = document.getElementById('ytStatus');
                  st.textContent = 'Enviando...';
                  const res = await fetch('/api/youtube', {
                    method: 'POST',
                    headers: {
                      'Content-Type': 'application/x-www-form-urlencoded',
                      'X-Aura-Token': AURA_TOKEN
                    },
                    body: 'url=' + encodeURIComponent(url) + '&mode=' + encodeURIComponent(mode)
                  });
                  st.style.color = res.ok ? '#34D399' : '#FCA5A5';
                  st.textContent = await res.text();
                  if (res.ok) document.getElementById('ytUrl').value = '';
                }
                async function sendBackup() {
                  const file = document.getElementById('backupFile').files[0];
                  const mode = document.getElementById('importMode').value;
                  const st = document.getElementById('backupStatus');
                  if (!file) { st.style.color = '#FCA5A5'; st.textContent = 'Selecciona un archivo .json'; return; }
                  st.textContent = 'Importando...';
                  const text = await file.text();
                  const res = await fetch('/api/backup', {
                    method: 'POST',
                    headers: {
                      'Content-Type': 'application/json',
                      'X-Aura-Import-Mode': mode,
                      'X-Aura-Token': AURA_TOKEN
                    },
                    body: text
                  });
                  st.style.color = res.ok ? '#34D399' : '#FCA5A5';
                  st.textContent = await res.text();
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
