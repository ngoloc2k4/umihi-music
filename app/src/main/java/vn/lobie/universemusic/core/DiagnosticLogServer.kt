package vn.lobie.universemusic.core

import android.content.Context
import vn.lobie.universemusic.core.helpers.LogHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Live diagnostics over HTTP on the local network, so logs can be
 * read directly instead of exporting and uploading a file.
 *
 * Off by default. When enabled in Settings it serves, behind a
 * per-install token in the path:
 *   /<token>/          auto-refreshing HTML viewer
 *   /<token>/log       plain-text log (?tail=N for the last N lines)
 * The token and enabled state persist, so the URL stays stable
 * across restarts until the user turns it off.
 */
object DiagnosticLogServer {
    private const val PREFS = "diagnostic_server"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_TOKEN = "token"
    const val PORT = 8765

    private val _url = MutableStateFlow<String?>(null)
    val url: StateFlow<String?> = _url.asStateFlow()

    /** Public tunnel URL when available, otherwise the LAN URL. */
    val publicUrl: StateFlow<String?> get() = DiagnosticLogTunnel.publicUrl

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var token: String = ""

    fun initialize(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        token = prefs.getString(KEY_TOKEN, null) ?: UUID.randomUUID()
            .toString().replace("-", "").take(16).also {
                prefs.edit().putString(KEY_TOKEN, it).apply()
            }
        if (prefs.getBoolean(KEY_ENABLED, false)) {
            start(context)
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) start(context) else stop()
    }

    val isRunning: Boolean get() = serverSocket != null

    @Synchronized
    private fun start(context: Context) {
        if (serverSocket != null) return
        if (token.isBlank()) initialize(context)
        try {
            val socket = ServerSocket(PORT)
            serverSocket = socket
            _url.value = localIpAddress()?.let { "http://$it:$PORT/$token/" }
            LogHelper.printd("Diagnostic log server: ${_url.value}")
            DiagnosticLogTunnel.start(token)
            thread(name = "diagnostic-log-server", isDaemon = true) {
                while (!socket.isClosed) {
                    try {
                        val client = socket.accept()
                        thread(isDaemon = true) { handle(client) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            LogHelper.printe("Failed to start diagnostic log server", exception = e)
            serverSocket = null
            _url.value = null
        }
    }

    @Synchronized
    private fun stop() {
        DiagnosticLogTunnel.stop()
        runCatching { serverSocket?.close() }
        serverSocket = null
        _url.value = null
    }

    private fun handle(client: Socket) {
        client.use { socket ->
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val requestLine = reader.readLine().orEmpty()
            // Drain headers.
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }
            val path = requestLine.split(' ').getOrNull(1).orEmpty()
            val (status, contentType, body) = route(path)
            val bytes = body.toByteArray(Charsets.UTF_8)
            val header = "HTTP/1.1 $status\r\n" +
                "Content-Type: $contentType; charset=utf-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Cache-Control: no-store\r\n" +
                "Connection: close\r\n\r\n"
            socket.getOutputStream().apply {
                write(header.toByteArray(Charsets.UTF_8))
                write(bytes)
                flush()
            }
        }
    }

    private fun route(path: String): Triple<String, String, String> {
        val clean = path.substringBefore('?')
        val query = path.substringAfter('?', "")
        if (!clean.startsWith("/$token")) {
            return Triple("404 Not Found", "text/plain", "Not found")
        }
        return when {
            clean.endsWith("/log") -> {
                val tail = query.split('&')
                    .firstOrNull { it.startsWith("tail=") }
                    ?.substringAfter('=')?.toIntOrNull()
                Triple(
                    "200 OK", "text/plain",
                    if (tail != null) DiagnosticLog.getLastLines(tail)
                    else DiagnosticLog.readAll()
                )
            }
            else -> Triple("200 OK", "text/html", viewerHtml())
        }
    }

    private fun viewerHtml(): String = """
        <!doctype html><html><head><meta charset="utf-8">
        <title>Universe Music diagnostics</title>
        <style>body{background:#111;color:#ddd;font:13px monospace;margin:16px}
        pre{white-space:pre-wrap;word-break:break-word}</style></head>
        <body><h3>Universe Music diagnostics (live)</h3><pre id="log">loading...</pre>
        <script>
        async function refresh(){
          const r = await fetch('log?tail=500');
          document.getElementById('log').textContent = await r.text();
          window.scrollTo(0, document.body.scrollHeight);
        }
        refresh(); setInterval(refresh, 2000);
        </script></body></html>
    """.trimIndent()

    private fun localIpAddress(): String? =
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
}
