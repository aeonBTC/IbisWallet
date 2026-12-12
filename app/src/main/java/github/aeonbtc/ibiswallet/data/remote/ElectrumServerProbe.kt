package github.aeonbtc.ibiswallet.data.remote

import github.aeonbtc.ibiswallet.data.model.ServerConnectionTest
import github.aeonbtc.ibiswallet.util.CertificateFirstUseException
import github.aeonbtc.ibiswallet.util.CertificateMismatchException
import github.aeonbtc.ibiswallet.util.TofuTrustManager
import github.aeonbtc.ibiswallet.util.UpstreamDial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Socket
import javax.net.ssl.SSLSocket

/**
 * One-shot connectivity probe used by the "Test connection" action of the
 * Layer 1 / Liquid server dialogs.
 *
 * Dials the configured transport, performs the Electrum `server.version`
 * handshake and reports the server's advertised version. It never changes the
 * active connection, never persists anything and never consumes the caching
 * proxy. TLS uses the same TOFU manager as a real connect, so a first-use
 * certificate is reported as pending approval instead of being blindly trusted.
 */
object ElectrumServerProbe {
    private const val PROBE_TIMEOUT_MS = 10_000
    private const val MAX_DETAIL_CHARS = 160
    private const val CLIENT_NAME = "Ibis"
    private const val PROTOCOL_VERSION = "1.4"

    suspend fun test(
        host: String,
        port: Int,
        useSsl: Boolean,
        useTor: Boolean,
        storedFingerprint: String?,
    ): ServerConnectionTest =
        withContext(Dispatchers.IO) {
            var rawSocket: Socket? = null
            var sslSocket: SSLSocket? = null
            try {
                rawSocket = UpstreamDial.open(host, port, useTor, PROBE_TIMEOUT_MS)
                var transport: Socket = rawSocket

                if (useSsl) {
                    val trustManager =
                        TofuTrustManager(host, port, storedFingerprint, isOnionHost = false)
                    val factory = TofuTrustManager.createSSLSocketFactory(trustManager)
                    sslSocket =
                        (factory.createSocket(rawSocket, host, port, true) as SSLSocket).also {
                            it.startHandshake()
                        }
                    transport = sslSocket
                }

                transport.soTimeout = PROBE_TIMEOUT_MS
                val reader =
                    BufferedReader(InputStreamReader(transport.getInputStream(), Charsets.UTF_8))
                val writer = transport.getOutputStream().bufferedWriter(Charsets.UTF_8)

                val versionResponse = request(reader, writer, id = 0, method = "server.version", params = """["$CLIENT_NAME","$PROTOCOL_VERSION"]""")
                val versionError = versionResponse.opt("error")
                if (versionError != null && versionError != JSONObject.NULL) {
                    val message =
                        if (versionError is JSONObject) versionError.optString("message") else versionError.toString()
                    return@withContext ServerConnectionTest.Failure(
                        detail = message.takeIf { it.isNotBlank() }?.take(MAX_DETAIL_CHARS),
                    )
                }
                val versionResult = versionResponse.opt("result")
                val version =
                    when {
                        versionResult is JSONArray -> versionResult.optString(0)
                        versionResult is String -> versionResult
                        else -> null
                    }

                // Height is a bonus - a server that answers server.version but not
                // headers still counts as reachable.
                val blockHeight =
                    runCatching {
                        request(reader, writer, id = 1, method = "blockchain.headers.subscribe", params = "[]")
                            .optJSONObject("result")
                            ?.optInt("height", 0)
                            ?.takeIf { it > 0 }
                    }.getOrNull()

                ServerConnectionTest.Success(
                    version = version?.takeIf { it.isNotBlank() },
                    blockHeight = blockHeight,
                )
            } catch (e: Exception) {
                // JSSE wraps trust-manager rejections in SSLHandshakeException, so
                // both certificate states have to be read from the cause chain.
                when {
                    e.findCause<CertificateFirstUseException>() != null ->
                        // The transport works; the approval prompt belongs to the
                        // connect flow, so report a reachable server instead of a
                        // failure the user cannot act on here.
                        ServerConnectionTest.Success(version = null, certificatePending = true)

                    e.findCause<CertificateMismatchException>() != null ->
                        ServerConnectionTest.Failure(
                            detail = null,
                            kind = ServerConnectionTest.Failure.Kind.CERTIFICATE_MISMATCH,
                        )

                    else ->
                        ServerConnectionTest.Failure(
                            detail = e.message?.takeIf { it.isNotBlank() }?.take(MAX_DETAIL_CHARS),
                        )
                }
            } finally {
                runCatching { sslSocket?.close() }
                runCatching { rawSocket?.close() }
            }
        }

    private fun request(
        reader: BufferedReader,
        writer: java.io.BufferedWriter,
        id: Int,
        method: String,
        params: String,
    ): JSONObject {
        writer.write("""{"jsonrpc":"2.0","id":$id,"method":"$method","params":$params}""")
        writer.write("\n")
        writer.flush()
        while (true) {
            val line = reader.readLine() ?: throw java.io.IOException("Empty response")
            val json = runCatching { JSONObject(line) }.getOrNull() ?: continue
            if (json.optInt("id", Int.MIN_VALUE) == id) return json
            // Push notifications (new block headers, script status) can arrive on
            // the same socket; ignore anything that is not our reply.
        }
    }

    private inline fun <reified T : Throwable> Throwable.findCause(): T? {
        var current: Throwable? = this
        val visited = mutableSetOf<Throwable>()
        while (current != null && visited.add(current)) {
            if (current is T) return current
            current = current.cause
        }
        return null
    }
}
