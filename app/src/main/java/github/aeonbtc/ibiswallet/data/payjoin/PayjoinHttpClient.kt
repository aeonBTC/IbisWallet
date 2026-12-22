package github.aeonbtc.ibiswallet.data.payjoin

import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.util.PreferIpv4Dns
import github.aeonbtc.ibiswallet.util.SocksProxyHostnameDns
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.payjoindevkit.OhttpKeys

/**
 * HTTP and OHTTP transport for BIP77 Async Payjoin v2.
 *
 * Enforces two strict BIP77 privacy invariants:
 * 1. OHTTP-encapsulated requests are NEVER retried (`retryOnConnectionFailure(false)`),
 *    because retransmitting the same ciphertext allows the relay to correlate requests.
 * 2. Fetching OHTTP key configs (`/.well-known/ohttp-gateway`) never contacts a clearnet
 *    directory directly - it routes either over Tor SOCKS5 or through an HTTPS `CONNECT`
 *    tunnel on an independent OHTTP relay so the directory never learns client IP or DNS.
 */
class PayjoinHttpClient(
    private val ensureTorReady: (suspend () -> Unit)? = null,
) {
    data class HttpResult(
        val statusCode: Int,
        val body: ByteArray,
    )

    data class FetchedOhttpKeys(
        val keys: OhttpKeys,
        val relayUsed: String?,
    ) : AutoCloseable {
        override fun close() {
            keys.close()
        }
    }

    private val clearnetClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(PreferIpv4Dns)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var cachedTorPort: Int = -1

    @Volatile
    private var cachedTorEpoch: Long = -1L

    @Volatile
    private var cachedTorClient: OkHttpClient? = null

    private fun torClient(): OkHttpClient {
        val socksPort = TorManager.socksPort()
        val epoch = TorManager.transportEpoch()
        val existing = cachedTorClient
        if (existing != null && cachedTorPort == socksPort && cachedTorEpoch == epoch) {
            return existing
        }
        return synchronized(this) {
            val recheck = cachedTorClient
            if (recheck != null && cachedTorPort == socksPort && cachedTorEpoch == epoch) {
                recheck
            } else {
                // Tor restarted (or changed SOCKS port): pooled connections point at
                // the dead daemon. Evict them instead of letting the next request
                // reuse a stale socket and fail before retryOnConnectionFailure(false).
                cachedTorClient?.connectionPool?.evictAll()
                OkHttpClient.Builder()
                    .proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort)))
                    .dns(SocksProxyHostnameDns)
                    .protocols(listOf(Protocol.HTTP_1_1))
                    .retryOnConnectionFailure(false)
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(35, TimeUnit.SECONDS)
                    .writeTimeout(25, TimeUnit.SECONDS)
                    .build()
                    .also {
                        cachedTorPort = socksPort
                        cachedTorEpoch = epoch
                        cachedTorClient = it
                    }
            }
        }
    }

    suspend fun postOhttpRequest(
        pjRequest: org.payjoindevkit.Request,
        useTor: Boolean,
    ): HttpResult =
        withContext(Dispatchers.IO) {
            val routeViaTor = useTor || PayjoinEndpointValidator.isOnionUrl(pjRequest.url)
            if (routeViaTor) {
                ensureTorReady?.invoke()
            }
            val client = if (routeViaTor) torClient() else clearnetClient
            val httpRequest =
                Request.Builder()
                    .url(pjRequest.url)
                    .header("Content-Type", pjRequest.contentType)
                    .post(pjRequest.body.toRequestBody(pjRequest.contentType.toMediaType()))
                    .build()

            client.newCall(httpRequest).execute().use { response ->
                val stream = response.body.byteStream()
                val bytes = readBoundedBytes(stream, PayjoinDefaults.MAX_OHTTP_RESPONSE_BYTES)
                HttpResult(statusCode = response.code, body = bytes)
            }
        }

    suspend fun fetchOhttpKeys(
        directoryUrl: String,
        ohttpRelays: List<String>,
        useTor: Boolean,
    ): FetchedOhttpKeys =
        withContext(Dispatchers.IO) {
            val validatedDir =
                PayjoinEndpointValidator.validateEndpoint(directoryUrl)
                    ?: throw IOException("Invalid Payjoin directory URL")
            val routeViaTor = useTor || validatedDir.isOnion
            if (routeViaTor) {
                ensureTorReady?.invoke()
                val keysUrl = "${validatedDir.normalizedUrl}/.well-known/ohttp-gateway"
                val request =
                    Request.Builder()
                        .url(keysUrl)
                        .header("Accept", "application/ohttp-keys")
                        .get()
                        .build()
                torClient().newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Payjoin directory returned HTTP ${response.code}")
                    }
                    val bytes =
                        readBoundedBytes(
                            response.body.byteStream(),
                            PayjoinDefaults.MAX_OHTTP_KEYS_BODY_BYTES,
                        )
                    return@withContext FetchedOhttpKeys(
                        keys = OhttpKeys.decode(bytes),
                        relayUsed = null,
                    )
                }
            }

            val distinctRelays =
                ohttpRelays
                    .filter { PayjoinEndpointValidator.isRelayDistinctFromDirectory(it, validatedDir.normalizedUrl) }
                    .shuffled()
            if (distinctRelays.isEmpty()) {
                throw IOException("No distinct OHTTP relay available for Payjoin directory")
            }

            var lastError: Exception? = null
            for (relayUrl in distinctRelays) {
                try {
                    val keyBytes = fetchOhttpKeysViaHttpsConnectTunnel(validatedDir, relayUrl)
                    return@withContext FetchedOhttpKeys(
                        keys = OhttpKeys.decode(keyBytes),
                        relayUsed = relayUrl,
                    )
                } catch (e: Exception) {
                    lastError = e
                }
            }
            throw lastError ?: IOException("Failed to fetch OHTTP keys from Payjoin directory")
        }

    private fun fetchOhttpKeysViaHttpsConnectTunnel(
        directory: PayjoinEndpointValidator.ValidatedEndpoint,
        relayUrl: String,
    ): ByteArray {
        val relay =
            PayjoinEndpointValidator.validateEndpoint(relayUrl)
                ?: throw IOException("Invalid OHTTP relay URL")
        if (!relay.isHttps || !directory.isHttps) {
            throw IOException("Clearnet Payjoin directory and relay require HTTPS")
        }

        val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val hostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        val rawSocket = Socket()
        try {
            val relayAddr = PreferIpv4Dns.lookup(relay.host).firstOrNull()
                ?: throw IOException("Could not resolve OHTTP relay host")
            rawSocket.soTimeout = 15_000
            rawSocket.connect(InetSocketAddress(relayAddr, relay.port), 12_000)

            val outerSsl =
                (sslFactory.createSocket(rawSocket, relay.host, relay.port, true) as SSLSocket).apply {
                    soTimeout = 15_000
                    sslParameters = sslParameters.apply { serverNames = listOf(SNIHostName(relay.host)) }
                    startHandshake()
                }
            if (!hostnameVerifier.verify(relay.host, outerSsl.session)) {
                outerSsl.close()
                throw SSLHandshakeException("OHTTP relay hostname verification failed")
            }

            outerSsl.use { tunnelSocket ->
                val connectTarget = "${directory.host}:${directory.port}"
                val connectReq =
                    "CONNECT $connectTarget HTTP/1.1\r\n" +
                        "Host: $connectTarget\r\n" +
                        "Proxy-Connection: keep-alive\r\n\r\n"
                tunnelSocket.outputStream.write(connectReq.toByteArray(StandardCharsets.US_ASCII))
                tunnelSocket.outputStream.flush()

                val tunnelIn = BufferedInputStream(tunnelSocket.inputStream)
                val statusLine = readAsciiLine(tunnelIn)
                val statusParts = statusLine.split(' ')
                val tunnelCode = statusParts.getOrNull(1)?.toIntOrNull() ?: -1
                drainHeaders(tunnelIn)
                if (tunnelCode !in 200..299) {
                    throw IOException("OHTTP relay CONNECT refused with HTTP $tunnelCode")
                }

                val innerSsl =
                    (sslFactory.createSocket(tunnelSocket, directory.host, directory.port, true) as SSLSocket).apply {
                        soTimeout = 15_000
                        sslParameters =
                            sslParameters.apply {
                                serverNames = listOf(SNIHostName(directory.host))
                            }
                        startHandshake()
                    }
                if (!hostnameVerifier.verify(directory.host, innerSsl.session)) {
                    innerSsl.close()
                    throw SSLHandshakeException("Payjoin directory hostname verification failed")
                }

                innerSsl.use { dirSocket ->
                    val pathPrefix = URI(directory.normalizedUrl).rawPath?.trimEnd('/').orEmpty()
                    val requestPath = "$pathPrefix/.well-known/ohttp-gateway"
                    val hostHeader =
                        if (directory.port == 443) directory.host else "${directory.host}:${directory.port}"
                    val getReq =
                        "GET $requestPath HTTP/1.1\r\n" +
                            "Host: $hostHeader\r\n" +
                            "Accept: application/ohttp-keys\r\n" +
                            "Connection: close\r\n\r\n"
                    dirSocket.outputStream.write(getReq.toByteArray(StandardCharsets.US_ASCII))
                    dirSocket.outputStream.flush()

                    val dirIn = BufferedInputStream(dirSocket.inputStream)
                    val dirStatusLine = readAsciiLine(dirIn)
                    val dirCode = dirStatusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: -1
                    val headers = readHeaders(dirIn)
                    if (dirCode !in 200..299) {
                        throw IOException("Payjoin directory returned HTTP $dirCode")
                    }
                    val transferEncoding = headers["transfer-encoding"].orEmpty().lowercase(Locale.US)
                    if (transferEncoding.contains("chunked")) {
                        return readChunkedBoundedBytes(dirIn, PayjoinDefaults.MAX_OHTTP_KEYS_BODY_BYTES)
                    }
                    val contentLength = headers["content-length"]?.toIntOrNull()
                    if (contentLength != null && contentLength > PayjoinDefaults.MAX_OHTTP_KEYS_BODY_BYTES) {
                        throw IOException("OHTTP keys response exceeds maximum length")
                    }
                    return readBoundedBytes(
                        dirIn,
                        contentLength ?: PayjoinDefaults.MAX_OHTTP_KEYS_BODY_BYTES,
                        exactLength = contentLength,
                    )
                }
            }
        } catch (e: Exception) {
            runCatching { rawSocket.close() }
            throw e
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String {
        val out = ByteArrayOutputStream(128)
        while (true) {
            val b = input.read()
            if (b == -1) break
            if (b == '\n'.code) break
            if (b != '\r'.code) {
                out.write(b)
                if (out.size() > 8_192) throw IOException("HTTP header line too long")
            }
        }
        return out.toString(StandardCharsets.US_ASCII.name())
    }

    private fun drainHeaders(input: BufferedInputStream) {
        var count = 0
        while (true) {
            val line = readAsciiLine(input)
            if (line.isEmpty()) return
            count++
            if (count > 128) throw IOException("Too many HTTP headers")
        }
    }

    private fun readHeaders(input: BufferedInputStream): Map<String, String> {
        val map = mutableMapOf<String, String>()
        var count = 0
        while (true) {
            val line = readAsciiLine(input)
            if (line.isEmpty()) return map
            count++
            if (count > 128) throw IOException("Too many HTTP headers")
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().lowercase(Locale.US)
                val value = line.substring(idx + 1).trim()
                map[key] = value
            }
        }
    }

    private fun readChunkedBoundedBytes(
        input: BufferedInputStream,
        maxBytes: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeHeader = readAsciiLine(input).substringBefore(';').trim()
            val chunkSize = sizeHeader.toIntOrNull(16) ?: throw IOException("Invalid chunk size")
            if (chunkSize == 0) {
                drainHeaders(input)
                return out.toByteArray()
            }
            if (out.size() + chunkSize > maxBytes) {
                throw IOException("Chunked HTTP body exceeds maximum length")
            }
            val chunk = readBoundedBytes(input, chunkSize, exactLength = chunkSize)
            out.write(chunk)
            readAsciiLine(input)
        }
    }

    private fun readBoundedBytes(
        input: java.io.InputStream,
        maxBytes: Int,
        exactLength: Int? = null,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (true) {
            val toRead =
                if (exactLength != null) {
                    val rem = exactLength - out.size()
                    if (rem <= 0) break
                    minOf(buf.size, rem)
                } else {
                    buf.size
                }
            val read = input.read(buf, 0, toRead)
            if (read == -1) {
                if (exactLength != null && out.size() < exactLength) {
                    throw IOException("Unexpected EOF reading HTTP response")
                }
                break
            }
            if (out.size() + read > maxBytes) {
                throw IOException("HTTP response exceeds maximum allowed size")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
