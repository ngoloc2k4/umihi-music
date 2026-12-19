package vn.lobie.universemusic.core

import vn.lobie.universemusic.core.helpers.LogHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@Serializable
private data class LocalTunnelResponse(
    val id: String,
    val port: Int,
    val max_conn_count: Int = 2,
    val url: String,
)

/**
 * Public tunnel for the live log server via localtunnel (free, no
 * account): the app dials out to localtunnel.me and pipes each
 * incoming connection to the local HTTP log server, so the log is
 * readable from outside the LAN. The log path still requires the
 * per-install token. Reconnects with backoff while enabled; the
 * public URL changes whenever a new tunnel is assigned.
 */
object DiagnosticLogTunnel {
    private val _publicUrl = MutableStateFlow<String?>(null)
    val publicUrl: StateFlow<String?> = _publicUrl.asStateFlow()

    @Volatile
    private var running = false

    @Volatile
    private var sockets: List<Socket> = emptyList()

    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    @Synchronized
    fun start(token: String) {
        if (running) return
        running = true
        thread(name = "diagnostic-log-tunnel", isDaemon = true) {
            var backoffMs = 2_000L
            while (running) {
                try {
                    try {
                        val tunnel = requestTunnel()
                        _publicUrl.value = "${tunnel.url}/$token/"
                        LogHelper.printd("Diagnostic log tunnel: ${_publicUrl.value}")
                        backoffMs = 2_000L
                        runTunnel(tunnel)
                    } catch (e: Exception) {
                        // localtunnel down (503 seen 19/12): fall
                        // back to bore.pub, free TCP tunnel, no
                        // account. URL is http://bore.pub:<port>/.
                        LogHelper.printe(
                            "localtunnel failed, trying bore.pub",
                            exception = e
                        )
                        runBoreTunnel(token)
                        backoffMs = 2_000L
                    }
                } catch (e: Exception) {
                    if (running) {
                        LogHelper.printe(
                            "Diagnostic log tunnel failed, retrying",
                            exception = e
                        )
                    }
                }
                _publicUrl.value = null
                if (running) {
                    Thread.sleep(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(60_000L)
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        running = false
        sockets.forEach { runCatching { it.close() } }
        sockets = emptyList()
        _publicUrl.value = null
    }

    private fun requestTunnel(): LocalTunnelResponse {
        val request = Request.Builder()
            .url("https://localtunnel.me/?new")
            .build()
        http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "localtunnel HTTP ${response.code}" }
            return json.decodeFromString(response.body.string())
        }
    }

    private fun runTunnel(tunnel: LocalTunnelResponse) {
        val workers = (1..tunnel.max_conn_count.coerceIn(1, 4)).map {
            thread(isDaemon = true) {
                // localtunnel sockets carry one connection each;
                // replace the socket after every request.
                while (running) {
                    val remote = Socket("localtunnel.me", tunnel.port)
                    sockets = sockets + remote
                    try {
                        pipeConnection(remote)
                    } finally {
                        sockets = sockets - remote
                        runCatching { remote.close() }
                    }
                }
            }
        }
        workers.forEach { it.join() }
        sockets = emptyList()
    }

    private fun pipeConnection(remote: Socket) {
        val requestBuffer = ByteArray(16 * 1024)
        val remoteIn = remote.getInputStream()
        val remoteOut = remote.getOutputStream()
        val first = remoteIn.read(requestBuffer)
        if (first < 0) return
        Socket("127.0.0.1", DiagnosticLogServer.PORT).use { local ->
            val localOut = local.getOutputStream()
            localOut.write(requestBuffer, 0, first)
            localOut.flush()
            val upstream = thread(isDaemon = true) {
                val responseBuffer = ByteArray(16 * 1024)
                try {
                    val localIn = local.getInputStream()
                    while (true) {
                        val read = localIn.read(responseBuffer)
                        if (read < 0) break
                        remoteOut.write(responseBuffer, 0, read)
                        remoteOut.flush()
                    }
                } catch (_: Exception) {
                }
            }
            // The log server closes after each response
            // (Connection: close), which ends upstream.
            upstream.join(30_000)
        }
    }

    // bore protocol (ekzhang/bore): null-delimited JSON frames on
    // bore.pub:7835. {"Hello":0} -> {"Hello":<port>}; each
    // {"Connection":"<uuid>"} is accepted on a fresh socket with
    // {"Accept":"<uuid>"} and then piped to the local log server.
    private fun runBoreTunnel(token: String) {
        Socket("bore.pub", 7835).use { control ->
            sockets = sockets + control
            val input = control.getInputStream()
            val output = control.getOutputStream()
            fun send(frame: String) {
                output.write(frame.toByteArray())
                output.write(0)
                output.flush()
            }
            fun readFrame(): String? {
                val bytes = java.io.ByteArrayOutputStream()
                while (true) {
                    val b = input.read()
                    if (b < 0) return null
                    if (b == 0) return bytes.toString("UTF-8")
                    bytes.write(b)
                }
            }
            send("{\"Hello\":0}")
            val hello = readFrame() ?: error("bore closed")
            val port = Regex("\"Hello\":(\\d+)").find(hello)
                ?.groupValues?.get(1)?.toIntOrNull()
                ?: error("bore unexpected: $hello")
            _publicUrl.value = "http://bore.pub:$port/$token/"
            LogHelper.printd("Diagnostic log tunnel (bore): ${_publicUrl.value}")
            while (running) {
                val frame = readFrame() ?: break
                val uuid = Regex("\"Connection\":\"([^\"]+)\"")
                    .find(frame)?.groupValues?.get(1) ?: continue
                thread(isDaemon = true) {
                    runCatching {
                        Socket("bore.pub", 7835).use { remote ->
                            sockets = sockets + remote
                            val out = remote.getOutputStream()
                            out.write("{\"Accept\":\"$uuid\"}".toByteArray())
                            out.write(0)
                            out.flush()
                            pipeConnection(remote)
                            sockets = sockets - remote
                        }
                    }
                }
            }
            sockets = sockets - control
        }
    }
}
