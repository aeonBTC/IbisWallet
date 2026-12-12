package github.aeonbtc.ibiswallet.tor

import android.util.Log
import github.aeonbtc.ibiswallet.BuildConfig
import github.aeonbtc.ibiswallet.data.local.ElectrumCache
import github.aeonbtc.ibiswallet.tor.CachingElectrumProxy.Companion.MAX_ELECTRUM_LINE_CHARS
import github.aeonbtc.ibiswallet.util.BitcoinUtils
import github.aeonbtc.ibiswallet.util.TofuTrustManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import org.bitcoindevkit.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.withLock
import kotlin.math.roundToLong

/**
 * Notifications pushed by the Electrum server over the subscription socket.
 * Collected by WalletRepository to trigger targeted wallet updates.
 */
sealed class ElectrumNotification {
    /** A subscribed script hash's status changed (new tx or confirmation). */
    data class ScriptHashChanged(val scriptHash: String, val status: String?) : ElectrumNotification()

    /** A new block was mined. */
    data class NewBlockHeader(val height: Int, val hexHeader: String) : ElectrumNotification()

    /** Subscription socket detected the server connection is dead. */
    data object ConnectionLost : ElectrumNotification()

    data class SilentPaymentsUpdate(
        val address: String,
        val startHeight: Int,
        val progress: Double,
        val history: List<SilentPaymentHistoryItem>,
    ) : ElectrumNotification()
}

data class SilentPaymentHistoryItem(
    val height: Int,
    val txHash: String,
    val tweakKey: String,
)

/**
 * Protocol-aware local TCP proxy between a local Electrum consumer (Bitcoin
 * BDK or Liquid LWK) and the real Electrum server. Combines the roles of the
 * former TorProxyBridge (SSL
 * termination, Tor SOCKS5) and ElectrumFeatureService (relay fee, verbose tx)
 * into a single class with three upstream connections:
 *
 * 1. **Bridge connection**: Bidirectional stream copy (preserves client batching)
 *    with line-level interception for cacheable Electrum methods:
 *    - `blockchain.scripthash.get_history` - cache hits served instantly when
 *      validated by a pre-subscribed script hash status
 *    - BDK→Server - cache hits served instantly without forwarding
 *    - Server→BDK - responses cached in SQLite for future hits
 *
 * 2. **Direct query connection**: Separate socket for verbose tx queries and
 *    relay fee queries. Lazy-initialized, reused across calls.
 *
 * 3. **Subscription connection**: Dedicated socket for `blockchain.scripthash.subscribe`
 *    and `blockchain.headers.subscribe`. A long-running listener coroutine reads
 *    server push notifications and emits them via [notifications] flow. This is
 *    how the app detects incoming payments, confirmations, and new blocks in
 *    real-time without polling.
 *
 * This gives 3 upstream connections while preserving BDK's batched/pipelined
 * request pattern that is critical for sync performance.
 */
internal class BoundedLineState {
    val chunk = CharArray(8192)
    var position = 0
    var length = 0
}

/**
 * Reads one newline-delimited line without discarding the unread tail of the
 * last chunk. Electrum pipelines many JSON-RPC responses per socket read, so a
 * chunk can contain several complete lines.
 */
internal fun readBoundedLine(
    reader: BufferedReader,
    state: BoundedLineState,
    maxChars: Int,
): String? {
    val sb = StringBuilder()
    while (true) {
        if (state.position >= state.length) {
            val read = reader.read(state.chunk, 0, state.chunk.size)
            if (read == -1) return if (sb.isEmpty()) null else sb.toString()
            state.position = 0
            state.length = read
            continue
        }
        val ch = state.chunk[state.position++]
        if (ch == '\n') return sb.toString()
        if (ch == '\r') continue
        sb.append(ch)
        if (sb.length > maxChars) {
            throw IOException("Electrum line exceeds $maxChars chars")
        }
    }
}

class CachingElectrumProxy(
    private val targetHost: String,
    private val targetPort: Int,
    private val proxyOwner: String = "electrum-client",
    private val useSsl: Boolean = false,
    private val useTorProxy: Boolean = false,
    private val torSocksHost: String = "127.0.0.1",
    private val torSocksPortProvider: () -> Int = { TorManager.socksPort() },
    private val connectionTimeoutMs: Int = 60000,
    private val soTimeoutMs: Int = 60000,
    private val sslTrustManager: TofuTrustManager? = null,
    private val cache: ElectrumCache? = null,
) {
    companion object {
        private const val TAG = "CachingElectrumProxy"
        private const val BUFFER_SIZE = 32768

    // Max chars for a single Electrum protocol line. Verbose txs are the largest
    // legitimate payloads; an uncapped readLine() lets a malicious server OOM the app.
    private const val MAX_ELECTRUM_LINE_CHARS = 8 * 1024 * 1024
        private const val TOR_CONNECT_RETRIES = 3
        private const val TOR_RETRY_DELAY_MS = 2000L
        private const val MAX_UPSTREAM_ERROR_CHARS = 160
        /**
         * Fallback when Electrum relayfee is unavailable (LN-only wallets, offline bootstrap).
         * Mainnet minrelay is commonly sub-sat; 0.1 allows 0.1 / 0.5 sat/vB entry without
         * Electrum. Real [getMinAcceptableFeeRate] overrides this when L1 is connected.
         */
        const val DEFAULT_MIN_FEE_RATE = 0.1

        internal fun electrumHistoryStatus(history: JSONArray): String {
            if (history.length() == 0) return ""
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            for (i in 0 until history.length()) {
                val item = history.optJSONObject(i) ?: continue
                val txHash = item.optString("tx_hash", "")
                val height = item.optInt("height", 0)
                digest.update("$txHash:$height:".toByteArray(Charsets.US_ASCII))
            }
            return BitcoinUtils.bytesToHex(digest.digest())
        }
        private const val BTC_PER_KB_TO_SAT_PER_VB = 100_000.0
        private const val PIPELINE_CHUNK_SIZE = 100
        private const val SCRIPT_HASH_SUBSCRIBE_CHUNK_SIZE = 500

        /** Read timeout for the subscription socket (5 minutes).
         *  If no data arrives in this window (not even a block header),
         *  we ping the server to verify it's still alive. */
        private const val SUB_SOCKET_TIMEOUT_MS = 300_000
        /** Read timeout applied to the direct socket during ping() only (8s).
         *  Shorter than the heartbeat coroutine timeout (10s) so readLine()
         *  completes and releases directLock before the coroutine is cancelled. */
        private const val PING_SOCKET_TIMEOUT_MS = 8_000

        /** How long to wait for directLock before assuming the connection is
         *  alive (another operation is actively using the socket). */
        private const val PING_LOCK_TIMEOUT_MS = 3_000L
        private const val ELECTRUM_PROTOCOL_MIN = "1.4"
        private const val ELECTRUM_PROTOCOL_MAX = "1.4.2"
    }

    private val endpointLabel = "$targetHost:$targetPort"

    private fun roleTag(role: String): String = "[$proxyOwner/$role]"

    // ==================== Bridge (BDK traffic) ====================

    private var serverSocket: ServerSocket? = null
    private var localPort: Int = 0

    @Volatile private var isRunning = false
    private var bridgeJob: Job? = null

    // stop() cancels this scope; start() recreates it so a reused instance
    // doesn't silently launch acceptConnections into a dead scope.
    private var scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var clientSocket: Socket? = null
    private var bridgeTargetSocket: Socket? = null
    private var preConnectedSocket: Socket? = null
    @Volatile     private var bridgeSoTimeoutOverride: Int? = null

    /**
     * Message from the most recent failed upstream dial (e.g. "Connection
     * refused"). BDK only ever sees this process close the loopback socket, so
     * connect callers read this to report the real transport cause instead of
     * a meaningless "Connection reset by peer". Cleared by a successful dial.
     */
    @Volatile private var lastUpstreamError: String? = null

    /** Last upstream dial failure, or null when the last dial succeeded. */
    fun lastUpstreamError(): String? = lastUpstreamError

    // Reader-keyed remainder buffer - a socket read can contain many
    // newline-delimited JSON-RPC responses, and the tail must survive until the
    // next call. Keyed by reader (not thread) because direct-socket calls may
    // resume on a different IO thread between invocations.
    private val lineReadStates =
        java.util.Collections.synchronizedMap(
            java.util.WeakHashMap<BufferedReader, BoundedLineState>(),
        )

    // Tracks in-flight cacheable bridge requests for caching responses.
    // Populated by the BDK→Server reader, consumed by the Server→BDK reader.
    private val pendingTxGetRequests = ConcurrentHashMap<Int, String>() // id → txid
    private val pendingHistoryRequests = ConcurrentHashMap<Int, String>() // id → scriptHash
    private val validScriptHashStatuses = ConcurrentHashMap<String, String>() // scriptHash → current status

    // ==================== Direct queries (verbose tx, relay fee) ====================

    private var directSocket: Socket? = null
    private var directWriter: PrintWriter? = null
    private var directReader: BufferedReader? = null
    private val directLock = ReentrantLock()
    private var directRequestId = 100_000
    private var directHandshakeDone = false

    // ==================== Subscription socket (push notifications) ====================

    private var subSocket: Socket? = null
    private var subWriter: PrintWriter? = null
    private var subReader: BufferedReader? = null
    private val subLock = ReentrantLock()
    private var subRequestId = 200_000
    private var subHandshakeDone = false
    private var subListenerJob: Job? = null

    // Definitive server.features SP answer for this upstream server, resolved
    // once per proxy by supportsSilentPayments(). Null means "not asked or the
    // query failed", so callers retry instead of caching a transient error.
    @Volatile private var silentPaymentsCapability: Boolean? = null

    @Volatile private var subListenerPaused = false

    // Push notifications received while the listener is paused for
    // subscribeAdditionalScriptHashes - dispatched after the pause ends.
    private val pausedPushNotifications = java.util.concurrent.ConcurrentLinkedQueue<JSONObject>()

    // Acknowledgement state for additional script-hash subscriptions. The
    // listener consumes the responses (it is the only reader of the socket);
    // these fields let the writer wait until the server has actually answered
    // instead of assuming a fire-and-forget write succeeded.
    private val pendingAdditionalSubscriptionIds = ConcurrentHashMap<Int, String>()
    /** Label-bearing SP subscribes awaiting a JSON-RPC error response (true = rejected). */
    private val pendingSilentPaymentSubscribeIds =
        ConcurrentHashMap<Int, java.util.concurrent.atomic.AtomicBoolean>()
    private val SP_SUBSCRIBE_RESPONSE_TIMEOUT_MS = 2_500L
    private val pendingAdditionalSubscriptionResults = ConcurrentHashMap<String, String>()
    @Volatile private var pendingAdditionalSubscriptionLatch: CountDownLatch? = null
    private val ADDITIONAL_SUBSCRIBE_ACK_TIMEOUT_MS = 3_000L
    private val NULL_STATUS_SENTINEL = "\u0000"

    private val _notifications = MutableSharedFlow<ElectrumNotification>(extraBufferCapacity = 64)

    /** Server push notifications (script hash changes, new blocks). Collect from repository. */
    val notifications: SharedFlow<ElectrumNotification> = _notifications.asSharedFlow()

    // ==================== Lifecycle ====================

    /** Local bridge port while running, or null when stopped. */
    @Synchronized
    fun currentPort(): Int? = localPort.takeIf { isRunning && it > 0 }

    @Synchronized
    fun start(): Int {
        if (isRunning) {
            if (BuildConfig.DEBUG) {
                runCatching { Log.d(TAG, "${roleTag("lifecycle")} Proxy already running on port $localPort") }
            }
            return localPort
        }
        if (!scope.isActive) {
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        }

        try {
            serverSocket =
                ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1")).apply {
                    soTimeout = connectionTimeoutMs
                    reuseAddress = true
                }
            localPort = serverSocket!!.localPort
            isRunning = true

            // A logging failure here must not be mistaken for a bind failure and
            // send us into the catch block below, which tears the proxy back down.
            if (BuildConfig.DEBUG) {
                runCatching {
                    Log.d(
                        TAG,
                        "${roleTag("lifecycle")} Proxy started on port $localPort -> $endpointLabel " +
                            "(SSL=$useSsl, Tor=$useTorProxy)",
                    )
                }
            }

            bridgeJob = scope.launch { acceptConnections() }
            return localPort
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) runCatching { Log.e(TAG, "${roleTag("lifecycle")} Failed to start proxy", e) }
            stop()
            throw e
        }
    }

    @Synchronized
    fun stop() {
        // Wrapped - a logging failure must never abort teardown and leak the
        // listening socket / bridge job.
        if (BuildConfig.DEBUG) runCatching { Log.d(TAG, "${roleTag("lifecycle")} Stopping proxy") }
        isRunning = false
        bridgeJob?.cancel()
        bridgeJob = null
        stopSubscriptionListener()
        closeQuietly(clientSocket)
        closeQuietly(bridgeTargetSocket)
        closeQuietly(preConnectedSocket)
        closeQuietly(serverSocket)
        // Close the direct socket first (without the lock) to interrupt any
        // blocking readLine() inside ping()/subscribeScriptHashes(). This
        // causes the holder of directLock to throw and release it promptly.
        closeQuietly(directSocket)
        closeDirectConnection()
        clientSocket = null
        bridgeTargetSocket = null
        preConnectedSocket = null
        serverSocket = null
        localPort = 0
        pendingTxGetRequests.clear()
        pendingHistoryRequests.clear()
        validScriptHashStatuses.clear()
        silentPaymentsCapability = null
        scope.cancel()
    }

    fun setPreConnectedSocket(socket: Socket) {
        preConnectedSocket = socket
    }

    fun setBridgeReadTimeout(timeoutMs: Int?) {
        bridgeSoTimeoutOverride = timeoutMs
        try {
            bridgeTargetSocket?.soTimeout = timeoutMs ?: soTimeoutMs
        } catch (_: Exception) {
        }
    }

    fun setValidStatuses(statuses: Map<String, String?>) {
        validScriptHashStatuses.clear()
        statuses.forEach { (scriptHash, status) ->
            if (!status.isNullOrBlank()) {
                validScriptHashStatuses[scriptHash] = status
            }
        }
    }

    fun clearValidStatuses() {
        validScriptHashStatuses.clear()
    }

    // ==================== Bidirectional Bridge ====================

    private suspend fun acceptConnections() =
        withContext(Dispatchers.IO) {
            while (isRunning && isActive) {
                try {
                    if (BuildConfig.DEBUG) {
                        Log.d(
                            TAG,
                            "${roleTag("bridge")} Waiting for local client on port $localPort (normal between sync/request sessions)",
                        )
                    }
                    val client = serverSocket?.accept() ?: break
                    // The loopback client may pause between request bursts while
                    // processing responses. Let EOF or the upstream socket decide
                    // when this bridge session should end.
                    client.soTimeout = 0
                    clientSocket = client

                    if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("bridge")} Accepted local client connection")

                    val target = createTargetConnection("bridge")
                    if (target == null) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "${roleTag("bridge")} Failed to connect upstream to $endpointLabel")
                        closeQuietly(client)
                        continue
                    }
                    bridgeTargetSocket = target

                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "${roleTag("bridge")} Upstream connected to $endpointLabel, starting bidirectional copy")
                    }
                    bridgeConnections(client, target)
                } catch (_: SocketTimeoutException) {
                    // Accept timeout - loop
                } catch (e: CancellationException) {
                    // Expected when stop() cancels bridgeJob.
                    throw e
                } catch (e: SocketException) {
                    if (isRunning) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "${roleTag("bridge")} Socket exception in accept loop", e)
                    }
                    break
                } catch (e: Exception) {
                    if (isRunning) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "${roleTag("bridge")} Error in accept loop", e)
                    }
                }
            }
            if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("bridge")} Accept loop ended")
        }

    /**
     * Bidirectional bridge between the local client and the Electrum server.
     *
     * Uses two concurrent coroutines that copy data line-by-line in each
     * direction, preserving BDK's batched/pipelined request pattern:
     *
     * **Client → Server**: Reads each JSON-RPC line from the local client. For
     * `blockchain.transaction.get` requests with a cache hit, responds to BDK
     * directly without forwarding. Cache misses and all other requests are
     * forwarded to the server immediately (preserving batch timing). Pending
     * tx.get request ids are tracked in [pendingTxGetRequests] for response
     * caching.
     *
     * **Server → Client**: Reads each line from the server. If the response id
     * matches a pending tx.get request, the result is cached in SQLite. All
     * lines are forwarded to BDK.
     *
     * Both directions use smart flush (only when no more data is immediately
     * available), which batches small writes into fewer Tor circuit sends.
     *
     * A completed bridge session is expected - BDK/LWK may open a local TCP
     * session for one sync or query burst, close it, then reconnect later.
     */
    private suspend fun bridgeConnections(
        client: Socket,
        target: Socket,
    ) = withContext(Dispatchers.IO) {
        pendingTxGetRequests.clear()
        pendingHistoryRequests.clear()

        // Synchronized writer for BDK - both directions may write to it
        // (cache-hit responses from clientToServer, forwarded from serverToClient)
        val bdkOutput = client.getOutputStream()
        val bdkWriteLock = ReentrantLock()

        try {
            val clientToServer =
                async {
                    copyClientToServer(
                        client.getInputStream(),
                        target.getOutputStream(),
                        bdkOutput,
                        bdkWriteLock,
                    )
                }

            val serverToClient =
                async {
                    copyServerToClient(
                        target.getInputStream(),
                        bdkOutput,
                        bdkWriteLock,
                    )
                }

            // Wait for either direction to complete. Returning to the accept loop
            // afterwards is normal and means we are ready for the next local session.
            select {
                clientToServer.onAwait {}
                serverToClient.onAwait {}
            }

            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "${roleTag("bridge")} Local bridge session ended; waiting for the next client is expected",
                )
            }
        } catch (e: CancellationException) {
            // Expected when stop() cancels bridgeJob during reconnect/disconnect.
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "${roleTag("bridge")} Error in bridge", e)
        } finally {
            closeQuietly(client)
            closeQuietly(target)
            clientSocket = null
            bridgeTargetSocket = null
            pendingTxGetRequests.clear()
            pendingHistoryRequests.clear()
        }
    }

    /**
     * Local client → Server direction. Reads lines from the local client,
     * intercepts tx.get cache hits, forwards everything else to the server.
     */
    private fun copyClientToServer(
        bdkInput: InputStream,
        serverOutput: OutputStream,
        bdkOutput: OutputStream,
        bdkWriteLock: ReentrantLock,
    ): Long {
        val bdkReader = BufferedReader(InputStreamReader(bdkInput), BUFFER_SIZE)
        val serverBuffered = BufferedOutputStream(serverOutput, BUFFER_SIZE)
        var totalBytes = 0L

        try {
            while (true) {
                val line = bdkReader.readLineBounded() ?: break
                if (line.isBlank()) continue

                val json =
                    try {
                        JSONObject(line)
                    } catch (_: Exception) {
                        null
                    }

                if (json != null) {
                    // Try to serve cacheable Electrum requests from cache
                    val cacheResponse = tryServFromCache(json)
                    if (cacheResponse != null) {
                        // Cache hit - respond directly to BDK, don't forward to server
                        val responseBytes = (cacheResponse + "\n").toByteArray()
                        bdkWriteLock.withLock {
                            bdkOutput.write(responseBytes)
                            bdkOutput.flush()
                        }
                        totalBytes += responseBytes.size
                        continue
                    }

                    // Track cacheable requests so we can cache the server response (single parse)
                    trackPendingRequest(json)
                }

                // Forward to server
                val bytes = (line + "\n").toByteArray()
                serverBuffered.write(bytes)
                totalBytes += bytes.size

                // Smart flush - only flush when BDK has no more data ready.
                // This preserves batching - if BDK sent 500 lines, we write
                // them all before flushing once.
                if (!bdkReader.ready()) {
                    serverBuffered.flush()
                }
            }
        } catch (_: SocketTimeoutException) {
            if (BuildConfig.DEBUG) {
                Log.w(
                    TAG,
                    "${roleTag("bridge")} Local client read timed out unexpectedly, total bytes - $totalBytes",
                )
            }
        } catch (_: SocketException) {
            if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("bridge")} Local client socket closed, total bytes - $totalBytes")
        } catch (e: IOException) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "${roleTag("bridge")} Local client IO error - ${e.message}, total bytes - $totalBytes")
            }
        }
        try {
            serverBuffered.flush()
        } catch (_: Exception) {
        }
        return totalBytes
    }

    /**
     * Server → Local client direction. Reads lines from the server, caches
     * tx.get responses, forwards everything to the local client.
     */
    private fun copyServerToClient(
        serverInput: InputStream,
        bdkOutput: OutputStream,
        bdkWriteLock: ReentrantLock,
    ): Long {
        val serverReader = BufferedReader(InputStreamReader(serverInput), BUFFER_SIZE)
        var totalBytes = 0L

        try {
            while (true) {
                val line = serverReader.readLineBounded() ?: break

                // Never forward a raw transaction whose hash does not match the
                // txid BDK requested. A malicious server could otherwise supply
                // a different prevout (legacy amounts are not signed) or poison
                // the wallet graph.
                val safeLine = sanitizeTransactionGetResponse(line)

                // Opportunistically cache tx.get responses
                tryCacheServerResponse(line)

                val bytes = (safeLine + "\n").toByteArray()
                bdkWriteLock.withLock {
                    bdkOutput.write(bytes)
                    // Smart flush - only when no more server data is ready
                    if (!serverReader.ready()) {
                        bdkOutput.flush()
                    }
                }
                totalBytes += bytes.size
            }
        } catch (_: SocketTimeoutException) {
            if (BuildConfig.DEBUG) {
                Log.w(
                    TAG,
                    "${roleTag("bridge")} Upstream read timed out after ${soTimeoutMs}ms, total bytes - $totalBytes",
                )
            }
        } catch (_: SocketException) {
            if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("bridge")} Upstream socket closed, total bytes - $totalBytes")
        } catch (e: IOException) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "${roleTag("bridge")} Upstream IO error - ${e.message}, total bytes - $totalBytes")
            }
        }
        bdkWriteLock.withLock {
            try {
                bdkOutput.flush()
            } catch (_: Exception) {
            }
        }
        return totalBytes
    }

    // ==================== Cache Interception ====================

    private fun sanitizeTransactionGetResponse(line: String): String {
        if (pendingTxGetRequests.isEmpty()) return line
        val json = runCatching { JSONObject(line) }.getOrNull() ?: return line
        val id = json.optInt("id", -1)
        val requestedTxid = pendingTxGetRequests[id] ?: return line
        if (json.has("error") && !json.isNull("error")) return line
        val hex = json.optString("result", "")
        if (hex.isBlank()) return line
        val actualTxid =
            runCatching {
                Transaction(BitcoinUtils.hexToByteArray(hex.trim())).use { parsed ->
                    parsed.computeTxid().toString()
                }
            }.getOrNull()
        if (actualTxid != null && actualTxid.equals(requestedTxid, ignoreCase = true)) {
            return line
        }
        return JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put(
                "error",
                JSONObject()
                    .put("code", -32603)
                    .put("message", "Transaction data does not match the requested txid"),
            )
            .toString()
    }

    /**
     * Try to serve a BDK request from cache.
     *
     * @return JSON-RPC response string if cache hit, null if miss
     */
    private fun tryServFromCache(json: JSONObject): String? {
        val electrumCache = cache ?: return null
        return try {
            val method = json.optString("method", "")
            val params = json.optJSONArray("params") ?: return null
            if (params.length() < 1) return null

            when (method) {
                "blockchain.transaction.get" -> {
                    // Only intercept non-verbose (BDK always uses non-verbose)
                    if (params.length() >= 2) {
                        val verbose = params.opt(1)
                        if (verbose == true || verbose == java.lang.Boolean.TRUE) return null
                    }

                    val txid = params.optString(0, "")
                    if (txid.isBlank()) return null

                    // getRawTx already verifies the stored hex against the txid
                    // (and evicts mismatches), so do not hash it a second time.
                    val cachedHex = electrumCache.getRawTx(txid) ?: return null
                    if (BuildConfig.DEBUG) Log.d(TAG, "Cache HIT - tx $txid")
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", json.opt("id"))
                        put("result", cachedHex)
                    }.toString()
                }

                "blockchain.scripthash.get_history" -> {
                    val scriptHash = params.optString(0, "")
                    if (scriptHash.isBlank()) return null
                    val status = validScriptHashStatuses[scriptHash] ?: return null
                    val cachedHistory = electrumCache.getHistory(scriptHash, status) ?: return null
                    if (electrumHistoryStatus(JSONArray(cachedHistory)) != status) {
                        electrumCache.deleteHistory(scriptHash)
                        if (BuildConfig.DEBUG) Log.w(TAG, "Cache DROP - history $scriptHash failed status verification")
                        return null
                    }
                    if (BuildConfig.DEBUG) Log.d(TAG, "Cache HIT - history $scriptHash")
                    JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("id", json.opt("id"))
                        put("result", JSONArray(cachedHistory))
                    }.toString()
                }

                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Track cacheable bridge requests so we can cache the server's response.
     */
    private fun trackPendingRequest(json: JSONObject) {
        try {
            val method = json.optString("method", "")
            val params = json.optJSONArray("params") ?: return
            if (params.length() < 1) return
            val id = json.optInt("id", -1)

            when (method) {
                "blockchain.transaction.get" -> {
                    // Only track non-verbose requests
                    if (params.length() >= 2) {
                        val verbose = params.opt(1)
                        if (verbose == true || verbose == java.lang.Boolean.TRUE) return
                    }

                    val txid = params.optString(0, "")
                    if (txid.isNotBlank() && id >= 0) {
                        pendingTxGetRequests[id] = txid
                    }
                }

                "blockchain.scripthash.get_history" -> {
                    if (validScriptHashStatuses.isEmpty()) return
                    val scriptHash = params.optString(0, "")
                    if (scriptHash.isNotBlank() && id >= 0) {
                        pendingHistoryRequests[id] = scriptHash
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Try to cache a server response line if it matches a pending bridge request.
     */
    private fun tryCacheServerResponse(responseLine: String) {
        val electrumCache = cache ?: return
        if (pendingTxGetRequests.isEmpty() && pendingHistoryRequests.isEmpty()) return
        try {
            val json = JSONObject(responseLine)
            val id = json.optInt("id", -1)
            if (json.has("error") && !json.isNull("error")) return

            val txid = pendingTxGetRequests.remove(id)
            if (txid != null) {
                val hex = json.optString("result", "")
                if (hex.isBlank() || hex.length < 20) return

                // putRawTx performs the poison check before inserting.
                electrumCache.putRawTx(txid, hex)
                if (BuildConfig.DEBUG) Log.d(TAG, "Cache STORE - tx $txid (${hex.length / 2} bytes)")
                return
            }

            val scriptHash = pendingHistoryRequests.remove(id) ?: return
            val status = validScriptHashStatuses[scriptHash] ?: return
            val result = json.optJSONArray("result") ?: return
            if (electrumHistoryStatus(result) != status) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Cache SKIP - history $scriptHash response failed status verification")
                return
            }
            electrumCache.putHistory(scriptHash, status, result.toString())
            if (BuildConfig.DEBUG) Log.d(TAG, "Cache STORE - history $scriptHash (${result.length()} entries)")
        } catch (_: Exception) {
        }
    }

    // ==================== Direct Query Methods ====================

    /**
     * Ensure the direct query connection is alive and handshake complete.
     * Creates a new connection if needed unless [allowReconnect] is false.
     * Must be called while holding [directLock].
     */
    private fun ensureDirectConnectionLocked(allowReconnect: Boolean = true): Boolean {
        val writer = directWriter
        val reader = directReader
        if (writer != null && reader != null) {
            val socket = directSocket
            if (socket != null && !socket.isClosed && socket.isConnected) {
                if (!directHandshakeDone) {
                    return performDirectHandshakeLocked(writer, reader)
                }
                return true
            }
        }

        if (!allowReconnect) return false

        // Create a new direct connection
        closeDirectConnectionLocked()
        try {
            val socket = createTargetConnection("direct") ?: return false
            directSocket = socket

            val newWriter = PrintWriter(socket.getOutputStream(), false)
            val newReader = BufferedReader(InputStreamReader(socket.getInputStream()), BUFFER_SIZE)
            directWriter = newWriter
            directReader = newReader
            directHandshakeDone = false

            return performDirectHandshakeLocked(newWriter, newReader)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("direct")} Failed to create connection - ${e.message}")
            return false
        }
    }

    private fun performDirectHandshakeLocked(
        writer: PrintWriter,
        reader: BufferedReader,
    ): Boolean {
        return try {
            if (!sendVersionHandshake(writer, reader, directRequestId++)) return false
            directHandshakeDone = true
            if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("direct")} Handshake completed")
            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("direct")} Handshake failed - ${e.message}")
            false
        }
    }

    private fun sendDirectRequestLocked(
        writer: PrintWriter,
        reader: BufferedReader,
        method: String,
        params: JSONArray,
    ): String? {
        val id = directRequestId++
        val req = electrumRequest(id, method, params)

        writer.println(req.toString())
        writer.flush()

        // Read response, skipping push notifications and replies to other
        // requests. A late/timed-out response must never be parsed as this
        // call's result (e.g. a stale history read could corrupt spent-state).
        while (true) {
            val line = reader.readLineBounded() ?: return null
            if (isServerPushNotification(line)) continue
            val json =
                try {
                    JSONObject(line)
                } catch (_: Exception) {
                    null
                }
            // Servers that omit/null the id get the benefit of the doubt (the
            // direct socket is serialized); a concrete wrong id is stale.
            if (json != null && json.has("id") && !json.isNull("id")) {
                val responseId = json.optInt("id", -1)
                if (responseId != id) {
                    if (BuildConfig.DEBUG) {
                        Log.w(TAG, "Discarding direct response id=$responseId while waiting for $id")
                    }
                    continue
                }
            }
            return line
        }
    }

    /**
     * Bounded replacement for [BufferedReader.readLine] - a malicious or broken peer
     * could emit a single line of arbitrary size (no newline) to exhaust app memory,
     * so every Electrum socket read is capped at [MAX_ELECTRUM_LINE_CHARS].
     */
    private fun BufferedReader.readLineBounded(): String? {
        val state =
            synchronized(lineReadStates) {
                lineReadStates.getOrPut(this) { BoundedLineState() }
            }
        return readBoundedLine(this, state, MAX_ELECTRUM_LINE_CHARS)
    }

    private fun isServerPushNotification(line: String): Boolean {
        return try {
            val json = JSONObject(line)
            // A push has "method" and no "result"/"error"; a response has
            // "result"/"error" and no "method". Frigate (simplejsonrpc) pushes
            // also carry an "id", so id must NOT disqualify a push.
            isServerPushNotification(json)
        } catch (_: Exception) {
            false
        }
    }

    private fun isServerPushNotification(json: JSONObject): Boolean {
        if (!json.has("method")) return false
        if (json.has("result") && !json.isNull("result")) return false
        if (json.has("error") && !json.isNull("error")) return false
        return true
    }

    /**
     * Subscribe to script hashes via the direct query connection.
     * Pipelined - sends all requests in one flush, reads all responses.
     */
    fun subscribeScriptHashes(scriptHashes: List<String>): Map<String, String?> {
        if (scriptHashes.isEmpty()) return emptyMap()

        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock emptyMap()
            val writer = directWriter ?: return@withLock emptyMap()
            val reader = directReader ?: return@withLock emptyMap()

            try {
                val results = LinkedHashMap<String, String?>(scriptHashes.size)
                for (chunk in scriptHashes.chunked(SCRIPT_HASH_SUBSCRIBE_CHUNK_SIZE)) {
                    val idToScriptHash = HashMap<Int, String>(chunk.size)
                    for (scriptHash in chunk) {
                        val id = directRequestId++
                        idToScriptHash[id] = scriptHash
                        val req =
                            electrumRequest(
                                id,
                                "blockchain.scripthash.subscribe",
                                JSONArray().apply { put(scriptHash) },
                            )
                        writer.println(req.toString())
                    }
                    writer.flush()

                    var received = 0
                    while (received < chunk.size) {
                        val line = reader.readLineBounded()
                        if (line == null) {
                            closeDirectConnectionLocked()
                            return@withLock emptyMap()
                        }
                        if (isServerPushNotification(line)) continue

                        val json = JSONObject(line)
                        val responseId = json.optInt("id", -1)
                        val scriptHash = idToScriptHash[responseId]
                        if (scriptHash != null) {
                            val status: String? =
                                if (json.isNull("result")) {
                                    null
                                } else {
                                    json.optString("result")
                                }
                            results[scriptHash] = status
                        }
                        received++
                    }
                }
                results
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Script hash subscribe failed - ${e.message}")
                closeDirectConnectionLocked()
                emptyMap()
            }
        }
    }

    /**
     * Check if any script hashes changed compared to cached statuses.
     * @return true if changes detected (or error), false if no changes
     */
    fun checkForScriptHashChanges(cachedStatuses: Map<String, String?>): Boolean {
        if (cachedStatuses.isEmpty()) return true
        try {
            val currentStatuses = subscribeScriptHashes(cachedStatuses.keys.toList())
            if (currentStatuses.isEmpty()) return true
            if (currentStatuses.size < cachedStatuses.size) return true
            for ((scriptHash, cachedStatus) in cachedStatuses) {
                if (currentStatuses[scriptHash] != cachedStatus) {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Script hash change - $scriptHash")
                    return true
                }
            }
            return false
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Script hash check failed - ${e.message}")
            return true
        }
    }

    /**
     * Lightweight health check - sends `server.ping` on the direct query socket.
     * Returns true if the server responded, false if the connection is dead.
     *
     * Uses tryLock so that if another operation (sync, verbose tx fetch)
     * is actively using the direct socket, ping returns true immediately -
     * lock contention proves the connection is alive. A tighter socket read
     * timeout ensures readLine() completes and
     * releases the lock before the heartbeat coroutine timeout fires,
     * preventing cascading failures from stale lock holds.
     */
    fun ping(
        socketTimeoutMs: Int = PING_SOCKET_TIMEOUT_MS,
        lockTimeoutMs: Long = PING_LOCK_TIMEOUT_MS,
        allowReconnect: Boolean = true,
    ): Boolean {
        // If we can't acquire the lock, someone else is actively using the
        // direct socket - the connection is alive by definition.
        if (!directLock.tryLock(lockTimeoutMs, TimeUnit.MILLISECONDS)) {
            if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("direct")} Ping skipped because socket is busy; treating as alive")
            return true
        }
        try {
            if (!ensureDirectConnectionLocked(allowReconnect = allowReconnect)) return false
            val writer = directWriter ?: return false
            val reader = directReader ?: return false
            val socket = directSocket ?: return false

            // Temporarily tighten the read timeout so readLine() completes
            // well within the heartbeat's coroutine timeout, then restore.
            val originalTimeout = socket.soTimeout
            try {
                socket.soTimeout = socketTimeoutMs
                val response =
                    sendDirectRequestLocked(
                        writer,
                        reader,
                        "server.ping",
                        JSONArray(),
                    )
                return response != null
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("direct")} Ping failed - ${e.message}")
                closeDirectConnectionLocked()
                return false
            } finally {
                // Restore only if the socket wasn't closed by the catch block
                if (!socket.isClosed) {
                    try {
                        socket.soTimeout = originalTimeout
                    } catch (_: Exception) {
                    }
                }
            }
        } finally {
            directLock.unlock()
        }
    }

    // ==================== Subscription Socket (real-time push) ====================

    /**
     * Ensure the subscription connection is alive and handshake complete.
     * Must be called while holding [subLock].
     */
    fun isSubscriptionAlive(): Boolean =
        subLock.withLock {
            val socket = subSocket
            // The listener job is the authoritative liveness signal. After an
            // EOF or a failed liveness ping the listener exits without closing
            // the socket, and Socket.isConnected() keeps reporting true for a
            // peer-closed connection - a reference-only check would make callers
            // skip the re-subscribe and silently lose push notifications.
            subListenerJob?.isActive == true &&
                subHandshakeDone &&
                socket != null &&
                !socket.isClosed &&
                socket.isConnected &&
                subWriter != null &&
                subReader != null
        }

    private fun ensureSubConnectionLocked(): Boolean {
        val writer = subWriter
        val reader = subReader
        if (writer != null && reader != null) {
            val socket = subSocket
            if (socket != null && !socket.isClosed && socket.isConnected) {
                if (!subHandshakeDone) {
                    return performSubHandshakeLocked(writer, reader)
                }
                return true
            }
        }

        closeSubConnectionLocked()
        try {
            val socket = createTargetConnection("subscription") ?: return false
            // Subscription socket uses a read timeout so we can detect silently-dead
            // servers. On timeout we ping to verify, and emit ConnectionLost if dead.
            socket.soTimeout = SUB_SOCKET_TIMEOUT_MS
            subSocket = socket

            val newWriter = PrintWriter(socket.getOutputStream(), false)
            val newReader = BufferedReader(InputStreamReader(socket.getInputStream()), BUFFER_SIZE)
            subWriter = newWriter
            subReader = newReader
            subHandshakeDone = false

            return performSubHandshakeLocked(newWriter, newReader)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("subscription")} Failed to create connection - ${e.message}")
            return false
        }
    }

    private fun performSubHandshakeLocked(
        writer: PrintWriter,
        reader: BufferedReader,
    ): Boolean {
        return try {
            if (!sendVersionHandshake(writer, reader, subRequestId++)) return false
            subHandshakeDone = true
            if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("subscription")} Handshake completed")
            true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("subscription")} Handshake failed - ${e.message}")
            false
        }
    }

    /**
     * Subscribe ALL wallet addresses + block headers on the dedicated subscription
     * socket, then start the notification listener coroutine.
     *
     * This is a one-shot call after connecting. The listener coroutine reads
     * server push notifications for the lifetime of the connection. Call
     * [stopSubscriptionListener] on disconnect.
     *
     * @param scriptHashes All revealed script hashes (receive + change) to monitor.
     * @return Map of scriptHash -> initial status (null for unused addresses),
     *         or empty map on failure.
     */
    fun startSubscriptions(scriptHashes: List<String>): Map<String, String?> {
        return subLock.withLock {
            // A previous listener may still be blocked in readLine() (blocking
            // IO is not cancellable by coroutine cancel). Tear it down first -
            // two concurrent readers split the stream mid-line, which corrupts
            // JSON parsing and kills the subscription with EOF.
            if (subListenerJob?.isActive == true) {
                stopSubscriptionListener()
            }
            if (!ensureSubConnectionLocked()) return@withLock emptyMap()
            val writer = subWriter ?: return@withLock emptyMap()
            val reader = subReader ?: return@withLock emptyMap()

            try {
                // 1. Subscribe to block headers
                val headersReq =
                    electrumRequest(subRequestId++, "blockchain.headers.subscribe", JSONArray())
                writer.println(headersReq.toString())

                writer.flush()

                // 2. Read block header response
                var headerLine = reader.readLineBounded()
                // Skip any interleaved push notifications
                while (headerLine != null && isServerPushNotification(headerLine)) {
                    headerLine = reader.readLineBounded()
                }
                if (headerLine != null) {
                    try {
                        val headerJson = JSONObject(headerLine)
                        val result = headerJson.optJSONObject("result")
                        if (result != null) {
                            val height = result.optInt("height", -1)
                            val hex = result.optString("hex", "")
                            if (height > 0) {
                                _notifications.tryEmit(ElectrumNotification.NewBlockHeader(height, hex))
                                if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("subscription")} Subscribed to block headers, tip at $height")
                            }
                        }
                    } catch (e: Exception) {
                        if (BuildConfig.DEBUG) Log.w(TAG, "Failed to parse header subscribe response - ${e.message}")
                    }
                }

                // 3. Subscribe to script hashes in bounded chunks so very large
                // gap limits don't build one huge request/id map in memory.
                val results = LinkedHashMap<String, String?>(scriptHashes.size)
                for (chunk in scriptHashes.chunked(SCRIPT_HASH_SUBSCRIBE_CHUNK_SIZE)) {
                    val idToScriptHash = HashMap<Int, String>(chunk.size)
                    for (scriptHash in chunk) {
                        val id = subRequestId++
                        idToScriptHash[id] = scriptHash
                        val req =
                            electrumRequest(
                                id,
                                "blockchain.scripthash.subscribe",
                                JSONArray().apply { put(scriptHash) },
                            )
                        writer.println(req.toString())
                    }
                    writer.flush()

                    var received = 0
                    while (received < chunk.size) {
                        val line = reader.readLineBounded()
                        if (line == null) {
                            closeSubConnectionLocked()
                            return@withLock emptyMap()
                        }

                        val json = JSONObject(line)
                        if (isServerPushNotification(line)) {
                            dispatchPushNotification(json)
                            continue
                        }

                        val responseId = json.optInt("id", -1)
                        val scriptHash = idToScriptHash[responseId]
                        if (scriptHash != null) {
                            val status: String? =
                                if (json.isNull("result")) {
                                    null
                                } else {
                                    json.optString("result")
                                }
                            results[scriptHash] = status
                        }
                        received++
                    }
                }

                if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("subscription")} Subscribed ${results.size} script hashes")

                startNotificationListener(reader)

                results
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("subscription")} Setup failed - ${e.message}")
                closeSubConnectionLocked()
                emptyMap()
            }
        }
    }

    /**
     * Subscribe additional script hashes on the existing subscription socket
     * (e.g., after a sync reveals new addresses from gap limit expansion).
     *
     * Pauses the listener via [subListenerPaused] flag so responses are read
     * here rather than dispatched as notifications. The listener continues
     * running but ignores lines while paused.
     *
     * @return Initial statuses for the hashes the server actually acknowledged.
     *         Hashes absent from the result were NOT confirmed by the server and
     *         must not be marked subscribed by the caller.
     */
    fun subscribeAdditionalScriptHashes(scriptHashes: List<String>): Map<String, String?> {
        val unique = scriptHashes.distinct()
        if (unique.isEmpty()) return emptyMap()
        if (subListenerJob?.isActive != true) return emptyMap()

        // Serialize with start/stop and SP subscription writes - all of them share
        // the single subscription socket and the pause flag.
        return subLock.withLock {
            if (subListenerJob?.isActive != true) return@withLock emptyMap()
            val writer = subWriter ?: return@withLock emptyMap()
            val socket = subSocket ?: return@withLock emptyMap()
            if (socket.isClosed || !socket.isConnected) return@withLock emptyMap()

            val latch = CountDownLatch(unique.size)
            pendingAdditionalSubscriptionIds.clear()
            pendingAdditionalSubscriptionResults.clear()
            pendingAdditionalSubscriptionLatch = latch

            // Pause the listener - it consumes our subscription responses while
            // this flag is set. Push notifications arriving during the pause are
            // buffered (Electrum only notifies on change, so dropping one misses
            // a payment).
            subListenerPaused = true
            try {
                for (chunk in unique.chunked(SCRIPT_HASH_SUBSCRIBE_CHUNK_SIZE)) {
                    for (scriptHash in chunk) {
                        val id = subRequestId++
                        pendingAdditionalSubscriptionIds[id] = scriptHash
                        val req =
                            electrumRequest(
                                id,
                                "blockchain.scripthash.subscribe",
                                JSONArray().apply { put(scriptHash) },
                            )
                        writer.println(req.toString())
                    }
                    writer.flush()
                }

                // The listener reads the responses and counts down. A dropped
                // request leaves its latch count outstanding, so it is not
                // reported as confirmed.
                latch.await(ADDITIONAL_SUBSCRIBE_ACK_TIMEOUT_MS, TimeUnit.MILLISECONDS)

                if (BuildConfig.DEBUG) {
                    Log.d(
                        TAG,
                        "${roleTag("subscription")} Additional subscribe - " +
                            "${unique.size - latch.count}/${unique.size} acknowledged",
                    )
                }

                val confirmed = LinkedHashMap<String, String?>()
                unique.forEach { scriptHash ->
                    val status = pendingAdditionalSubscriptionResults[scriptHash] ?: return@forEach
                    confirmed[scriptHash] = if (status == NULL_STATUS_SENTINEL) null else status
                }
                confirmed
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Additional subscription failed - ${e.message}")
                emptyMap()
            } finally {
                subListenerPaused = false
                pendingAdditionalSubscriptionLatch = null
                pendingAdditionalSubscriptionIds.clear()
                pendingAdditionalSubscriptionResults.clear()
                // Dispatch push notifications buffered while the listener was paused
                while (true) {
                    val buffered = pausedPushNotifications.poll() ?: break
                    runCatching { dispatchPushNotification(buffered) }
                }
            }
        }
    }

    /**
     * Tri-state SP capability - true/false from a definitive `server.features`
     * answer, null when the query itself failed (socket hiccup, timeout).
     * Callers must keep previous state on null so a transient failure does
     * not flap the receive-screen warning.
     *
     * A definitive answer is cached for the lifetime of this proxy: the
     * capability belongs to the upstream server (one proxy per server), and
     * the refresh paths call this on every sync.
     */
    fun supportsSilentPayments(): Boolean? {
        silentPaymentsCapability?.let { return it }
        return directLock.withLock {
            // Another caller may have resolved it while we waited for the lock.
            silentPaymentsCapability?.let { return@withLock it }
            if (!ensureDirectConnectionLocked()) return@withLock null
            val writer = directWriter ?: return@withLock null
            val reader = directReader ?: return@withLock null
            try {
                val response =
                    sendDirectRequestLocked(
                        writer,
                        reader,
                        "server.features",
                        JSONArray(),
                    ) ?: return@withLock null
                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) {
                    if (BuildConfig.DEBUG) {
                        Log.w(TAG, "server.features error - ${json.opt("error")}")
                    }
                    return@withLock null
                }
                val result = json.optJSONObject("result") ?: return@withLock null
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "server.features silent_payments=${result.opt("silent_payments")}")
                }
                silentPaymentsAdvertised(result).also { silentPaymentsCapability = it }
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Silent payments features query failed - ${e.message}")
                null
            }
        }
    }

    private fun silentPaymentsAdvertised(features: JSONObject): Boolean {
        if (!features.has("silent_payments") || features.isNull("silent_payments")) return false
        val versions = features.opt("silent_payments")
        return when (versions) {
            is JSONArray ->
                (0 until versions.length()).any { i ->
                    versions.optInt(i, Int.MIN_VALUE) == 0 ||
                        versions.optString(i, "") == "0"
                }
            is Number -> versions.toInt() == 0
            // Exact match only - a substring check would treat a future
            // version "10" as advertising v0 support.
            is String -> versions.trim() == "0"
            else -> false
        }
    }

    private fun sendVersionHandshake(
        writer: PrintWriter,
        reader: BufferedReader,
        id: Int,
    ): Boolean {
        val req = electrumRequest(id, "server.version", electrumVersionParams())
        writer.println(req.toString())
        writer.flush()
        while (true) {
            val line = reader.readLineBounded() ?: return false
            if (isServerPushNotification(line)) continue
            val json = JSONObject(line)
            if (json.optInt("id", Int.MIN_VALUE) != id && json.has("id") && !json.isNull("id")) {
                continue
            }
            if (json.has("error") && !json.isNull("error")) {
                if (BuildConfig.DEBUG) Log.w(TAG, "server.version error - ${json.opt("error")}")
                return false
            }
            return json.has("result") && !json.isNull("result")
        }
    }

    private fun electrumVersionParams(): JSONArray =
        JSONArray().apply {
            put("IbisWallet")
            put(
                JSONArray().apply {
                    put(ELECTRUM_PROTOCOL_MIN)
                    put(ELECTRUM_PROTOCOL_MAX)
                },
            )
        }

    private fun electrumRequest(
        id: Int,
        method: String,
        params: JSONArray,
    ): JSONObject =
        JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            put("params", params)
        }

    fun subscribeSilentPayments(
        scanPrivateKeyHex: String,
        spendPublicKeyHex: String,
        startHeight: Int,
        labels: List<Int> = emptyList(),
    ): Boolean =
        // Serialize with additional script-hash subscriptions - both write on the
        // single subscription socket and toggle the same pause flag.
        subLock.withLock {
            val writer = subWriter ?: return@withLock false
            val socket = subSocket ?: return@withLock false
            if (socket.isClosed || !socket.isConnected) return@withLock false
            // A label-bearing subscribe is only useful if the server accepts the
            // labels array (Frigate rejects it above maxLabels and non-Frigate
            // servers reject the unknown params). Correlate the response for
            // that one case so a rejection can fall back to an unlabeled scan
            // instead of silently never receiving.
            val requestId = subRequestId++
            val rejectionFlag = java.util.concurrent.atomic.AtomicBoolean(false)
            if (labels.isNotEmpty()) {
                pendingSilentPaymentSubscribeIds[requestId] = rejectionFlag
            }
            subListenerPaused = true
            try {
                val req =
                    electrumRequest(
                        requestId,
                        "blockchain.silentpayments.subscribe",
                        JSONArray().apply {
                            put(scanPrivateKeyHex)
                            put(spendPublicKeyHex)
                            put(startHeight)
                            if (labels.isNotEmpty()) put(JSONArray().apply { labels.forEach { put(it) } })
                        },
                    )
                writer.println(req.toString())
                writer.flush()
                if (labels.isNotEmpty()) {
                    val deadline = System.currentTimeMillis() + SP_SUBSCRIBE_RESPONSE_TIMEOUT_MS
                    while (!rejectionFlag.get() && System.currentTimeMillis() < deadline) {
                        Thread.sleep(25)
                    }
                    return@withLock !rejectionFlag.get()
                }
                true
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Silent payments subscribe failed")
                false
            } finally {
                pendingSilentPaymentSubscribeIds.remove(requestId)
                subListenerPaused = false
                while (true) {
                    val buffered = pausedPushNotifications.poll() ?: break
                    runCatching { dispatchPushNotification(buffered) }
                }
            }
        }

    fun unsubscribeSilentPayments(
        scanPrivateKeyHex: String,
        spendPublicKeyHex: String,
    ) {
        subLock.withLock {
            val writer = subWriter ?: return@withLock
            val socket = subSocket ?: return@withLock
            if (socket.isClosed || !socket.isConnected) return@withLock
            try {
                val req =
                    electrumRequest(
                        subRequestId++,
                        "blockchain.silentpayments.unsubscribe",
                        JSONArray().apply {
                            put(scanPrivateKeyHex)
                            put(spendPublicKeyHex)
                        },
                    )
                writer.println(req.toString())
                writer.flush()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Start the long-running notification listener coroutine.
     * Reads lines from the subscription socket and dispatches push
     * notifications to the [_notifications] flow.
     *
     * IMPORTANT - The listener does NOT hold [subLock] during readLine().
     * The subscription socket uses a long read timeout (5 minutes), then
     * verifies liveness with [ping()]. Holding the lock during readLine() would
     * still deadlock stop(). Instead, coordination with
     * [subscribeAdditionalScriptHashes] uses [subListenerPaused] - the writer
     * sets this flag, sends requests, and waits for this listener to consume
     * and acknowledge each response before unpausing.
     */
    private fun startNotificationListener(reader: BufferedReader) {
        subListenerJob?.cancel()
        subListenerPaused = false
        subListenerJob =
            scope.launch {
                if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("subscription")} Notification listener started")
                try {
                    notificationLoop@ while (isActive && isRunning) {
                        val line =
                            withContext(Dispatchers.IO) {
                                try {
                                    reader.readLineBounded()
                                } catch (_: SocketTimeoutException) {
                                    // No data in SUB_SOCKET_TIMEOUT_MS - verify connection
                                    // is alive with a lightweight ping on the direct socket.
                                    if (BuildConfig.DEBUG) {
                                        Log.d(
                                            TAG,
                                            "${roleTag("subscription")} No push data for ${SUB_SOCKET_TIMEOUT_MS}ms; pinging direct socket",
                                        )
                                    }
                                    if (ping()) {
                                        // Server is alive, just quiet. Continue listening.
                                        if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("subscription")} Ping OK, upstream still alive")
                                        return@withContext "" // blank line = continue
                                    } else {
                                        // Server is dead - emit ConnectionLost
                                        if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("subscription")} Ping failed; emitting ConnectionLost")
                                        _notifications.tryEmit(ElectrumNotification.ConnectionLost)
                                        return@withContext null
                                    }
                                } catch (_: Exception) {
                                    null
                                }
                            }

                        if (line == null) {
                            if (BuildConfig.DEBUG) {
                                Log.w(TAG, "${roleTag("subscription")} Upstream socket closed (EOF); emitting ConnectionLost")
                            }
                            _notifications.tryEmit(ElectrumNotification.ConnectionLost)
                            break
                        }

                        if (line.isBlank()) continue

                        if (subListenerPaused) {
                            // subscribeAdditionalScriptHashes is writing on this socket and
                            // its responses are consumed here. Genuine push notifications
                            // must NOT be dropped - Electrum only notifies on CHANGE, so a
                            // discarded notification is a permanently missed payment event.
                            // Buffer and dispatch them after the pause ends.
                            runCatching {
                                val json = JSONObject(line)
                                if (isServerPushNotification(line)) {
                                    pausedPushNotifications.add(json)
                                } else {
                                    val id = json.optInt("id", -1)
                                    val spRejection = pendingSilentPaymentSubscribeIds[id]
                                    if (spRejection != null) {
                                        if (json.has("error") && !json.isNull("error")) {
                                            spRejection.set(true)
                                        }
                                        continue@notificationLoop
                                    }
                                    val scriptHash = pendingAdditionalSubscriptionIds.remove(id)
                                    if (scriptHash != null) {
                                        if (!json.has("error") || json.isNull("error")) {
                                            val status =
                                                if (json.isNull("result")) {
                                                    NULL_STATUS_SENTINEL
                                                } else {
                                                    json.optString("result")
                                                }
                                            pendingAdditionalSubscriptionResults[scriptHash] = status
                                        }
                                        pendingAdditionalSubscriptionLatch?.countDown()
                                    }
                                }
                            }
                            continue@notificationLoop
                        }

                        // Drain anything buffered during a previous pause (belt-and-braces;
                        // the writer also drains when it unpauses).
                        while (true) {
                            val buffered = pausedPushNotifications.poll() ?: break
                            runCatching { dispatchPushNotification(buffered) }
                        }

                        try {
                            val json = JSONObject(line)
                            if (isServerPushNotification(line)) {
                                dispatchPushNotification(json)
                            }
                            // Non-push lines (stale responses) are silently ignored
                        } catch (e: Exception) {
                            if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("subscription")} Failed to parse notification - ${e.message}")
                        }
                    }
                } catch (_: CancellationException) {
                    // Normal cancellation
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.w(TAG, "${roleTag("subscription")} Notification listener error - ${e.message}")
                }
                if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("subscription")} Notification listener stopped")
            }
    }

    /**
     * Parse a server push notification and emit it to the [_notifications] flow.
     */
    private fun dispatchPushNotification(json: JSONObject) {
        val method = json.optString("method", "")
        // Electrum servers send positional params (array); Frigate via
        // simplejsonrpc sends named params (object). Accept both.
        val params = json.opt("params") ?: return

        when (method) {
            "blockchain.scripthash.subscribe" -> {
                var scriptHash = ""
                var status: String? = null
                when (params) {
                    is JSONArray -> {
                        if (params.length() >= 2) {
                            scriptHash = params.optString(0, "")
                            status = if (params.isNull(1)) null else params.optString(1)
                        }
                    }
                    is JSONObject -> {
                        scriptHash = params.optString("scripthash", "")
                        status = if (params.isNull("status")) null else params.optString("status")
                    }
                }
                if (scriptHash.isNotEmpty()) {
                    if (status.isNullOrBlank()) {
                        validScriptHashStatuses.remove(scriptHash)
                    } else {
                        validScriptHashStatuses[scriptHash] = status
                    }
                    _notifications.tryEmit(ElectrumNotification.ScriptHashChanged(scriptHash, status))
                    if (BuildConfig.DEBUG) Log.d(TAG, "Push - script hash changed $scriptHash")
                }
            }
            "blockchain.headers.subscribe" -> {
                val headerObj =
                    when (params) {
                        is JSONArray -> if (params.length() >= 1) params.optJSONObject(0) else null
                        is JSONObject -> params.optJSONObject("header")
                        else -> null
                    }
                if (headerObj != null) {
                    val height = headerObj.optInt("height", -1)
                    val hex = headerObj.optString("hex", "")
                    if (height > 0) {
                        _notifications.tryEmit(ElectrumNotification.NewBlockHeader(height, hex))
                        if (BuildConfig.DEBUG) Log.d(TAG, "Push - new block at height $height")
                    }
                }
            }
            "blockchain.silentpayments.subscribe" -> {
                parseSilentPaymentsNotification(params)?.let { _notifications.tryEmit(it) }
            }
        }
    }

    private fun parseSilentPaymentsNotification(params: Any?): ElectrumNotification.SilentPaymentsUpdate? {
        return when (params) {
            is JSONArray -> {
                if (params.length() < 3) return null
                val subscription = params.optJSONObject(0) ?: return null
                val address = subscription.optString("address", "")
                if (address.isBlank()) return null
                ElectrumNotification.SilentPaymentsUpdate(
                    address = address,
                    startHeight = subscription.optInt("start_height", 0),
                    progress = params.optDouble(1, 0.0),
                    history = parseSilentPaymentsHistory(params.optJSONArray(2) ?: JSONArray()),
                )
            }
            is JSONObject -> {
                // Frigate sends named params - {"subscription": {...}, "progress": x, "history": [...]}
                val subscription = params.optJSONObject("subscription") ?: return null
                val address = subscription.optString("address", "")
                if (address.isBlank()) return null
                ElectrumNotification.SilentPaymentsUpdate(
                    address = address,
                    startHeight = subscription.optInt("start_height", 0),
                    progress = params.optDouble("progress", 0.0),
                    history = parseSilentPaymentsHistory(params.optJSONArray("history") ?: JSONArray()),
                )
            }
            else -> null
        }
    }

    private fun parseSilentPaymentsHistory(historyArr: JSONArray): List<SilentPaymentHistoryItem> {
        val history = mutableListOf<SilentPaymentHistoryItem>()
        for (i in 0 until historyArr.length()) {
            val item = historyArr.optJSONObject(i) ?: continue
            val txHash = item.optString("tx_hash", "")
            val tweakKey = item.optString("tweak_key", "")
            if (txHash.isBlank() || tweakKey.isBlank()) continue
            history +=
                SilentPaymentHistoryItem(
                    height = item.optInt("height", 0),
                    txHash = txHash,
                    tweakKey = tweakKey,
                )
        }
        return history
    }

    /**
     * Stop the subscription listener and close the subscription socket.
     *
     * Closes the socket FIRST (without holding [subLock]) to unblock
     * any readLine() call in the listener, then cancels the job and
     * cleans up references. This avoids a deadlock where stop() tries
     * to acquire [subLock] while the listener holds it during readLine().
     */
    private fun stopSubscriptionListener() {
        // 1. Close socket to unblock any blocking readLine() in the listener.
        //    This causes readLine() to throw IOException → returns null → listener exits.
        try {
            subSocket?.close()
        } catch (_: Exception) {
        }
        // 2. Cancel the coroutine job (in case it's at a suspension point)
        subListenerJob?.cancel()
        subListenerJob = null
        // 3. Clean up references (safe now - listener has exited or will exit)
        subWriter = null
        subReader = null
        subSocket = null
        subHandshakeDone = false
        subListenerPaused = false
    }

    /**
     * Close the subscription connection. Must be called while holding [subLock].
     * Used by [ensureSubConnectionLocked] and [startSubscriptions] for error cleanup.
     */
    private fun closeSubConnectionLocked() {
        try {
            subWriter?.close()
        } catch (_: Exception) {
        }
        try {
            subReader?.close()
        } catch (_: Exception) {
        }
        try {
            subSocket?.close()
        } catch (_: Exception) {
        }
        subWriter = null
        subReader = null
        subSocket = null
        subHandshakeDone = false
    }

    /**
     * Pipeline blockchain.transaction.get requests via the direct query
     * connection. Caches responses in [ElectrumCache].
     */
    fun pipelineFetchTransactions(txids: List<String>): Int {
        if (txids.isEmpty()) return 0
        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock 0
            var totalReceived = 0
            try {
                for (chunk in txids.chunked(PIPELINE_CHUNK_SIZE)) {
                    val chunkReceived = pipelineFetchChunkLocked(chunk)
                    totalReceived += chunkReceived
                    if (chunkReceived < chunk.size) break
                }
                totalReceived
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Pipeline tx fetch failed - ${e.message}")
                closeDirectConnectionLocked()
                totalReceived
            }
        }
    }

    private fun pipelineFetchChunkLocked(txids: List<String>): Int {
        val writer = directWriter ?: return 0
        val reader = directReader ?: return 0

        val idToTxid = mutableMapOf<Int, String>()
        for (txid in txids) {
            val id = directRequestId++
            idToTxid[id] = txid
            val req =
                electrumRequest(
                    id,
                    "blockchain.transaction.get",
                    JSONArray().apply { put(txid) },
                )
            writer.println(req.toString())
        }
        writer.flush()

        var received = 0
        repeat(txids.size) {
            val line = reader.readLineBounded()
            if (line == null) {
                closeDirectConnectionLocked()
                return received
            }
            val json = JSONObject(line)
            if (json.has("method") && json.optString("method") == "blockchain.scripthash.subscribe") {
                val extra = reader.readLineBounded()
                if (extra == null) {
                    closeDirectConnectionLocked()
                    return received
                }
                tryCachePipelineResponse(extra, idToTxid)
                received++
            } else {
                tryCachePipelineResponse(line, idToTxid)
                received++
            }
        }
        return received
    }

    private fun tryCachePipelineResponse(
        line: String,
        idToTxid: Map<Int, String>,
    ) {
        val txCache = cache ?: return
        try {
            val json = JSONObject(line)
            val id = json.optInt("id", -1)
            val txid = idToTxid[id] ?: return
            if (json.has("error") && !json.isNull("error")) return
            val hex = json.optString("result", "")
            if (hex.isBlank() || hex.length < 20) return
            // putRawTx validates before inserting; avoid hashing the hex twice.
            txCache.putRawTx(txid, hex)
        } catch (_: Exception) {
        }
    }

    private fun rawTxHexMatchesTxid(
        expectedTxid: String,
        txHex: String,
    ): Boolean {
        return try {
            if (txHex.isBlank() || txHex.length % 2 != 0) return false
            // Liquid/Elements txs are not valid BDK Bitcoin transactions; LWK owns that format.
            if (proxyOwner == "liquid-lwk") {
                val liquidTx = lwk.Transaction.fromString(txHex)
                try {
                    liquidTx.txid().toString().equals(expectedTxid, ignoreCase = true)
                } finally {
                    liquidTx.close()
                }
            } else {
                val txBytes = BitcoinUtils.hexToByteArray(txHex)
                Transaction(txBytes).computeTxid().toString().equals(expectedTxid, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    data class TxDetails(
        val txid: String,
        val size: Int,
        val vsize: Int,
        val weight: Int,
    )

    /**
     * Result of analyzing a transaction for a specific address.
     */
    data class AddressTxInfo(
        val netAmountSats: Long, // Positive = received, negative = spent
        val timestamp: Long?, // Unix timestamp from blocktime/time field, null if unconfirmed
        val counterpartyAddress: String? = null, // For sends - recipient address; for receives - sender is unknown
        val feeSats: Long? = null, // Transaction fee in sats (if determinable)
    )

    /**
     * Get the net amount (in sats) and timestamp for a specific address from a transaction.
     * Checks vouts for received amounts and vins (via prevout lookup) for spent amounts.
     * Returns null if the transaction can't be fetched.
     */
    fun getAddressTxInfo(
        txid: String,
        address: String,
    ): AddressTxInfo? {
        val verboseJson = getVerboseTxJson(txid) ?: return null

        // Extract timestamp (blocktime preferred, falls back to time)
        val blocktime = verboseJson.optLong("blocktime", 0L)
        val time = verboseJson.optLong("time", 0L)
        val timestamp =
            if (blocktime > 0L) {
                blocktime
            } else if (time > 0L) {
                time
            } else {
                null
            }

        // Sum outputs paying to our address (received)
        var received = 0L
        val vouts = verboseJson.optJSONArray("vout")
        if (vouts != null) {
            for (i in 0 until vouts.length()) {
                val vout = vouts.optJSONObject(i) ?: continue
                val valueBtc = vout.optDouble("value", 0.0)
                val scriptPubKey = vout.optJSONObject("scriptPubKey") ?: continue
                val addr = scriptPubKey.optString("address", "")
                if (addr == address) {
                    received += (valueBtc * 100_000_000.0).roundToLong()
                }
            }
        }

        // Sum inputs spending from our address (spent)
        var spent = 0L
        val vins = verboseJson.optJSONArray("vin")
        if (vins != null) {
            for (i in 0 until vins.length()) {
                val vin = vins.optJSONObject(i) ?: continue
                if (vin.has("coinbase")) continue

                // Try prevout (included by some Electrum servers)
                val prevout = vin.optJSONObject("prevout")
                if (prevout != null) {
                    val spk = prevout.optJSONObject("scriptPubKey")
                    val prevAddr = spk?.optString("address", "") ?: ""
                    if (prevAddr == address) {
                        spent += (prevout.optDouble("value", 0.0) * 100_000_000.0).roundToLong()
                    }
                    continue
                }

                // Fall back - fetch the previous tx and look up the referenced vout
                val prevTxid = vin.optString("txid", "")
                val prevVoutIdx = vin.optInt("vout", -1)
                if (prevTxid.isBlank() || prevVoutIdx < 0) continue

                val prevTxJson = getVerboseTxJson(prevTxid) ?: continue
                val prevVouts = prevTxJson.optJSONArray("vout") ?: continue
                if (prevVoutIdx >= prevVouts.length()) continue

                val prevVout = prevVouts.optJSONObject(prevVoutIdx) ?: continue
                val prevSpk = prevVout.optJSONObject("scriptPubKey") ?: continue
                val prevAddr = prevSpk.optString("address", "")
                if (prevAddr == address) {
                    spent += (prevVout.optDouble("value", 0.0) * 100_000_000.0).roundToLong()
                }
            }
        }

        val net = received - spent

        // For sends (net < 0), find the recipient address (first vout NOT paying to our address)
        var counterparty: String? = null
        if (net < 0 && vouts != null) {
            for (i in 0 until vouts.length()) {
                val vout = vouts.optJSONObject(i) ?: continue
                val scriptPubKey = vout.optJSONObject("scriptPubKey") ?: continue
                val addr = scriptPubKey.optString("address", "")
                if (addr.isNotBlank() && addr != address) {
                    counterparty = addr
                    break
                }
            }
        }

        // Calculate fee - sum(vin values) - sum(vout values)
        var totalVoutValue = 0L
        if (vouts != null) {
            for (i in 0 until vouts.length()) {
                val vout = vouts.optJSONObject(i) ?: continue
                totalVoutValue += (vout.optDouble("value", 0.0) * 100_000_000.0).roundToLong()
            }
        }
        // Total input value = spent (inputs from our address) + other inputs
        // We can only compute fee if we resolved all inputs
        val totalVinValue =
            spent +
                run {
                    var otherInputs = 0L
                    if (vins != null) {
                        for (i in 0 until vins.length()) {
                            val vin = vins.optJSONObject(i) ?: continue
                            if (vin.has("coinbase")) continue

                            val prevout = vin.optJSONObject("prevout")
                            if (prevout != null) {
                                val spk = prevout.optJSONObject("scriptPubKey")
                                val prevAddr = spk?.optString("address", "") ?: ""
                                if (prevAddr != address) {
                                    otherInputs += (prevout.optDouble("value", 0.0) * 100_000_000.0).roundToLong()
                                }
                                continue
                            }

                            val prevTxid = vin.optString("txid", "")
                            val prevVoutIdx = vin.optInt("vout", -1)
                            if (prevTxid.isBlank() || prevVoutIdx < 0) {
                                otherInputs = -1L
                                break
                            }

                            val prevTxJson = getVerboseTxJson(prevTxid)
                            if (prevTxJson == null) {
                                otherInputs = -1L
                                break
                            }
                            val prevVoutsArr = prevTxJson.optJSONArray("vout")
                            if (prevVoutsArr == null || prevVoutIdx >= prevVoutsArr.length()) {
                                otherInputs = -1L
                                break
                            }

                            val prevVout = prevVoutsArr.optJSONObject(prevVoutIdx)
                            if (prevVout == null) {
                                otherInputs = -1L
                                break
                            }
                            val prevSpk = prevVout.optJSONObject("scriptPubKey")
                            val prevAddr = prevSpk?.optString("address", "") ?: ""
                            if (prevAddr != address) {
                                otherInputs += (prevVout.optDouble("value", 0.0) * 100_000_000.0).roundToLong()
                            }
                        }
                    }
                    otherInputs
                }
        val feeSats =
            if (totalVinValue >= 0 && totalVoutValue >= 0) {
                val fee = totalVinValue - totalVoutValue
                if (fee >= 0) fee else null
            } else {
                null
            }

        return AddressTxInfo(
            netAmountSats = net,
            timestamp = timestamp,
            counterpartyAddress = counterparty,
            feeSats = feeSats,
        )
    }

    /**
     * Fetch the verbose transaction JSON object. Checks cache first, then queries server.
     */
    private fun getVerboseTxJson(txid: String): JSONObject? {
        cache?.getVerboseTx(txid)?.let { cachedJson ->
            return try {
                JSONObject(cachedJson)
            } catch (_: Exception) {
                null
            }
        }

        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock null
            val writer = directWriter ?: return@withLock null
            val reader = directReader ?: return@withLock null

            try {
                val response =
                    sendDirectRequestLocked(
                        writer, reader,
                        "blockchain.transaction.get",
                        JSONArray().apply {
                            put(txid)
                            put(true)
                        },
                    ) ?: return@withLock null

                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) return@withLock null

                val result = json.optJSONObject("result")
                if (result != null) {
                    // A malicious server can return verbose data for a DIFFERENT
                    // transaction; confirmed entries are cached permanently, so a
                    // poisoned entry would survive forever. Reject mismatches.
                    val resultTxid = result.optString("txid")
                    if (!resultTxid.equals(txid, ignoreCase = true)) {
                        if (BuildConfig.DEBUG) {
                            Log.w(TAG, "Verbose tx response txid mismatch for $txid - discarding")
                        }
                        return@withLock null
                    }
                    val confirmed = result.optInt("confirmations", 0) > 0
                    cache?.putVerboseTx(txid, result.toString(), confirmed)
                }
                result
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Verbose tx query failed for $txid - ${e.message}")
                closeDirectConnectionLocked()
                null
            }
        }
    }

    /**
     * Fetch verbose transaction details. Checks cache first, then queries
     * server via the direct query connection.
     */
    fun getTransactionDetails(txid: String): TxDetails? {
        val result = getVerboseTxJson(txid) ?: return null
        return parseVerboseTxDetails(txid, result)
    }

    private fun parseVerboseTxDetails(
        txid: String,
        result: JSONObject,
    ): TxDetails? {
        val size = result.optInt("size", -1)
        val vsize = result.optInt("vsize", -1)
        val weight = result.optInt("weight", -1)
        val calculatedVsize =
            when {
                vsize > 0 -> vsize
                weight > 0 -> (weight + 3) / 4
                size > 0 -> size
                else -> return null
            }
        return TxDetails(
            txid = txid,
            size = if (size > 0) size else calculatedVsize,
            vsize = calculatedVsize,
            weight = if (weight > 0) weight else calculatedVsize * 4,
        )
    }

    /**
     * Query the Electrum server's minimum relay fee via the direct query connection.
     */
    fun getMinAcceptableFeeRate(): Double {
        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock DEFAULT_MIN_FEE_RATE
            val writer = directWriter ?: return@withLock DEFAULT_MIN_FEE_RATE
            val reader = directReader ?: return@withLock DEFAULT_MIN_FEE_RATE

            try {
                val response =
                    sendDirectRequestLocked(
                        writer, reader, "blockchain.relayfee", JSONArray(),
                    ) ?: return@withLock DEFAULT_MIN_FEE_RATE

                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) return@withLock DEFAULT_MIN_FEE_RATE

                val relayFeeBtcPerKb = json.optDouble("result", -1.0)
                if (relayFeeBtcPerKb < 0) return@withLock DEFAULT_MIN_FEE_RATE

                val minFeeRate = relayFeeBtcPerKb * BTC_PER_KB_TO_SAT_PER_VB
                if (minFeeRate !in 0.01..100.0) return@withLock DEFAULT_MIN_FEE_RATE

                if (BuildConfig.DEBUG) Log.d(TAG, "Server relay fee - $relayFeeBtcPerKb BTC/kB = $minFeeRate sat/vB")
                minFeeRate
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Relay fee query failed - ${e.message}")
                closeDirectConnectionLocked()
                DEFAULT_MIN_FEE_RATE
            }
        }
    }

    /**
     * Query the balance for a script hash via blockchain.scripthash.get_balance.
     * Returns Pair(confirmed, unconfirmed) in satoshis, or null on failure.
     */
    fun getScriptHashBalance(scriptHash: String): Pair<Long, Long>? {
        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock null
            val writer = directWriter ?: return@withLock null
            val reader = directReader ?: return@withLock null

            try {
                val params = JSONArray().apply { put(scriptHash) }
                val response =
                    sendDirectRequestLocked(
                        writer, reader, "blockchain.scripthash.get_balance", params,
                    ) ?: return@withLock null

                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) return@withLock null

                val result = json.optJSONObject("result") ?: return@withLock null
                val confirmed = result.optLong("confirmed", 0L)
                val unconfirmed = result.optLong("unconfirmed", 0L)
                Pair(confirmed, unconfirmed)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Script hash balance query failed - ${e.message}")
                closeDirectConnectionLocked()
                null
            }
        }
    }

    /**
     * Query the transaction history for a script hash via blockchain.scripthash.get_history.
     * Returns list of (txid, height) pairs. Height 0 or -1 means unconfirmed.
     */
    fun getScriptHashHistory(scriptHash: String): List<Pair<String, Int>>? {
        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock null
            val writer = directWriter ?: return@withLock null
            val reader = directReader ?: return@withLock null

            try {
                val params = JSONArray().apply { put(scriptHash) }
                val response =
                    sendDirectRequestLocked(
                        writer, reader, "blockchain.scripthash.get_history", params,
                    ) ?: return@withLock null

                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) return@withLock null

                val result = json.optJSONArray("result") ?: return@withLock emptyList()
                val history = mutableListOf<Pair<String, Int>>()
                for (i in 0 until result.length()) {
                    val entry = result.getJSONObject(i)
                    val txHash = entry.optString("tx_hash", "")
                    val height = entry.optInt("height", 0)
                    if (txHash.isNotBlank()) history.add(Pair(txHash, height))
                }
                history
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Script hash history query failed - ${e.message}")
                closeDirectConnectionLocked()
                null
            }
        }
    }

    fun getVerboseTransaction(txid: String): JSONObject? = getVerboseTxJson(txid)

    fun getBlockTimestamp(height: Int): Long? {
        if (height <= 0) return null
        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock null
            val writer = directWriter ?: return@withLock null
            val reader = directReader ?: return@withLock null
            try {
                val response =
                    sendDirectRequestLocked(
                        writer,
                        reader,
                        "blockchain.block.header",
                        JSONArray().apply { put(height) },
                    ) ?: return@withLock null
                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) return@withLock null
                val hex =
                    when (val result = json.opt("result")) {
                        is String -> result
                        is JSONObject -> result.optString("hex", "")
                        else -> ""
                    }
                parseBlockHeaderTimestamp(hex)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Block header query failed for $height - ${e.message}")
                closeDirectConnectionLocked()
                null
            }
        }
    }

    private fun parseBlockHeaderTimestamp(hex: String): Long? {
        if (hex.length < 160) return null
        val bytes =
            runCatching {
                BitcoinUtils.hexToByteArray(hex)
            }.getOrNull() ?: return null
        if (bytes.size < 80) return null
        var ts = 0L
        for (i in 0 until 4) {
            ts = ts or ((bytes[68 + i].toLong() and 0xFF) shl (8 * i))
        }
        return ts.takeIf { it > 0L }
    }

    fun getRawTransactionHex(txid: String): String? {
        cache?.getRawTx(txid)?.takeIf { it.isNotBlank() }?.let { return it }
        return directLock.withLock {
            if (!ensureDirectConnectionLocked()) return@withLock null
            val writer = directWriter ?: return@withLock null
            val reader = directReader ?: return@withLock null
            try {
                val response =
                    sendDirectRequestLocked(
                        writer,
                        reader,
                        "blockchain.transaction.get",
                        JSONArray().apply { put(txid) },
                    ) ?: return@withLock null
                val json = JSONObject(response)
                if (json.has("error") && !json.isNull("error")) return@withLock null
                val hex = json.optString("result", "")
                if (hex.isBlank() || hex.length < 20) return@withLock null
                if (!rawTxHexMatchesTxid(txid, hex)) return@withLock null
                cache?.putRawTx(txid, hex)
                hex
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Raw tx query failed for $txid - ${e.message}")
                closeDirectConnectionLocked()
                null
            }
        }
    }

    // ==================== Connection Management ====================

    private fun closeDirectConnectionLocked() {
        try {
            directWriter?.close()
        } catch (_: Exception) {
        }
        try {
            directReader?.close()
        } catch (_: Exception) {
        }
        try {
            directSocket?.close()
        } catch (_: Exception) {
        }
        directWriter = null
        directReader = null
        directSocket = null
        directHandshakeDone = false
    }

    private fun closeDirectConnection() {
        directLock.withLock { closeDirectConnectionLocked() }
    }

    private fun createTargetConnection(role: String): Socket? {
        val readTimeoutMs = if (role == "bridge") bridgeSoTimeoutOverride ?: soTimeoutMs else soTimeoutMs
        preConnectedSocket?.let { socket ->
            preConnectedSocket = null
            if (!socket.isClosed && socket.isConnected) {
                try {
                    socket.soTimeout = readTimeoutMs
                } catch (_: Exception) {
                }
                if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag(role)} Reusing pre-connected socket from certificate probe")
                return socket
            }
            closeQuietly(socket)
        }

        val maxAttempts = if (useTorProxy) TOR_CONNECT_RETRIES else 1
        for (attempt in 1..maxAttempts) {
            var rawSocket: Socket? = null
            try {
                rawSocket =
                    if (useTorProxy) {
                        val proxy =
                            Proxy(
                                Proxy.Type.SOCKS,
                                InetSocketAddress(torSocksHost, torSocksPortProvider()),
                            )
                        Socket(proxy).also {
                            it.soTimeout = readTimeoutMs
                            it.connect(
                                InetSocketAddress.createUnresolved(targetHost, targetPort),
                                connectionTimeoutMs,
                            )
                        }
                    } else {
                        Socket().also {
                            it.soTimeout = readTimeoutMs
                            it.connect(InetSocketAddress(targetHost, targetPort), connectionTimeoutMs)
                        }
                    }
                val result = if (useSsl) wrapWithSsl(rawSocket) else rawSocket
                rawSocket = null // Ownership transferred to caller (or SSLSocket wraps it with autoClose)
                lastUpstreamError = null
                return result
            } catch (e: SocketException) {
                closeQuietly(rawSocket)
                lastUpstreamError = describeDialFailure(e)
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "${roleTag(role)} Connection attempt $attempt/$maxAttempts failed - ${e.message}")
                }
                if (attempt < maxAttempts) {
                    try {
                        Thread.sleep(TOR_RETRY_DELAY_MS * attempt)
                    } catch (_: InterruptedException) {
                        return null
                    }
                }
            } catch (e: SocketTimeoutException) {
                closeQuietly(rawSocket)
                lastUpstreamError = describeDialFailure(e)
                if (BuildConfig.DEBUG) {
                    Log.w(
                        TAG,
                        "${roleTag(role)} Connection attempt $attempt/$maxAttempts timed out after ${connectionTimeoutMs}ms",
                    )
                }
                if (attempt < maxAttempts) {
                    try {
                        Thread.sleep(TOR_RETRY_DELAY_MS * attempt)
                    } catch (_: InterruptedException) {
                        return null
                    }
                }
            } catch (e: Exception) {
                closeQuietly(rawSocket)
                lastUpstreamError = describeDialFailure(e)
                if (BuildConfig.DEBUG) Log.e(TAG, "${roleTag(role)} Failed to create target connection", e)
                return null
            }
        }
        return null
    }

    /** Bounded, human-readable text for the last dial failure. */
    private fun describeDialFailure(error: Exception): String =
        (error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName)
            .take(MAX_UPSTREAM_ERROR_CHARS)

    /**
     * Create a trust-all SSLSocketFactory for .onion connections.
     * Tor already provides transport security for .onion addresses.
     * Kept private to prevent misuse on non-.onion hosts.
     */
    @android.annotation.SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun createOnionSSLSocketFactory(): SSLSocketFactory {
        val trustAll =
            object : X509TrustManager {
                override fun checkClientTrusted(
                    chain: Array<out X509Certificate>,
                    authType: String,
                ) {}

                override fun checkServerTrusted(
                    chain: Array<out X509Certificate>,
                    authType: String,
                ) {}

                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustAll), null)
        return sslContext.socketFactory
    }

    private fun wrapWithSsl(socket: Socket): SSLSocket {
        val sslSocketFactory =
            if (sslTrustManager != null) {
                TofuTrustManager.createSSLSocketFactory(sslTrustManager)
            } else {
                createOnionSSLSocketFactory()
            }
        val sslSocket =
            sslSocketFactory.createSocket(
                socket,
                targetHost,
                targetPort,
                true,
            ) as SSLSocket
        sslSocket.startHandshake()
        if (BuildConfig.DEBUG) Log.d(TAG, "${roleTag("tls")} SSL handshake completed with $endpointLabel")
        return sslSocket
    }

    private fun closeQuietly(socket: Socket?) {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
    }

    private fun closeQuietly(socket: ServerSocket?) {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
    }
}
