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
                    val tunnel = requestTunnel()
                    _publicUrl.value = "${tunnel.url}/$token/"
                    LogHelper.printd("Diagnostic log tunnel: ${_publicUrl.value}")
                    backoffMs = 2_000L
                    runTunnel(tunnel)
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
        val connections = (1..tunnel.max_conn_count.coerceIn(1, 4)).map {
            Socket("localtunnel.me", tunnel.port)
        }
        sockets = connections
        val workers = connections.map { remote ->
            thread(isDaemon = true) { pipeConnection(remote) }
        }
        workers.forEach { it.join() }
        sockets = emptyList()
    }

    /**
     * One tunnel socket carries one HTTP request at a time: wait for
     * bytes, connect to the local log server, pipe both ways until
     * the local side closes, then keep the tunnel socket for the
     * next request.
     */
    private fun pipeConnection(remote: Socket) {
        val buffer = ByteArray(16 * 1024)
        try {
            val remoteIn = remote.getInputStream()
            val remoteOut = remote.getOutputStream()
            while (running && !remote.isClosed) {
                val first = remoteIn.read(buffer)
                if (first < 0) break
                Socket("127.0.0.1", DiagnosticLogServer.PORT).use { local ->
                    val localOut = local.getOutputStream()
                    localOut.write(buffer, 0, first)
                    localOut.flush()
                    val upstream = thread(isDaemon = true) {
                        try {
                            val localIn = local.getInputStream()
                            while (true) {
                                val read = localIn.read(buffer)
                                if (read < 0) break
                                remoteOut.write(buffer, 0, read)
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
        } catch (_: Exception) {
        } finally {
            runCatching { remote.close() }
        }
    }
}
