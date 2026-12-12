package github.aeonbtc.ibiswallet.data.payjoin

import android.content.Context
import github.aeonbtc.ibiswallet.service.ConnectivityKeepAlivePolicy
import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.util.SecureLog
import github.aeonbtc.ibiswallet.util.SilentPayment
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.payjoindevkit.CreateRequestException
import org.payjoindevkit.HasReplyableError
import org.payjoindevkit.Initialized
import org.payjoindevkit.InitializedTransitionOutcome
import org.payjoindevkit.InputPair
import org.payjoindevkit.MaybeInputsOwned
import org.payjoindevkit.MaybeInputsSeen
import org.payjoindevkit.Monitor
import org.payjoindevkit.OutputSubstitution
import org.payjoindevkit.OutputsUnknown
import org.payjoindevkit.PayjoinProposal
import org.payjoindevkit.PjNotSupported
import org.payjoindevkit.PollingForProposal
import org.payjoindevkit.PollingForProposalTransitionOutcome
import org.payjoindevkit.ProvisionalProposal
import org.payjoindevkit.ReceiveSession
import org.payjoindevkit.ReceiverBuilder
import org.payjoindevkit.ReceiverCreateRequestException
import org.payjoindevkit.ReceiverException
import org.payjoindevkit.ReceiverPersistedException
import org.payjoindevkit.ReceiverReplayException
import org.payjoindevkit.ResolvedBy
import org.payjoindevkit.ResponseException
import org.payjoindevkit.SendSession
import org.payjoindevkit.SenderBuilder
import org.payjoindevkit.SenderException
import org.payjoindevkit.SenderInputException
import org.payjoindevkit.SenderPersistedException
import org.payjoindevkit.SenderReplayException
import org.payjoindevkit.UncheckedOriginalPayload
import org.payjoindevkit.Uri
import org.payjoindevkit.WantsFeeRange
import org.payjoindevkit.WantsInputs
import org.payjoindevkit.WantsOutputs
import org.payjoindevkit.WithReplyKey
import org.payjoindevkit.classifyReceiverTx
import org.payjoindevkit.closeReceiverSession
import org.payjoindevkit.replayReceiverEventLog
import org.payjoindevkit.replaySenderEventLog

interface PayjoinWalletBridge {
    fun filesDir(): File

    fun appContext(): Context

    fun activeWalletId(): String?

    fun isWalletUnlockedAndReady(walletId: String): Boolean

    fun requiresSpendAuth(): Boolean

    fun isPayjoinEnabled(): Boolean

    fun useTorForPayjoin(): Boolean

    fun configuredDirectories(): List<String>

    fun configuredOhttpRelays(): List<String>

    fun getOrCreatePayjoinDbKey(walletId: String): ByteArray

    fun isMyOutpoint(
        walletId: String,
        txid: String,
        vout: UInt,
    ): Boolean

    fun isMyScript(
        walletId: String,
        scriptBytes: ByteArray,
    ): Boolean

    fun freshSubstituteScript(walletId: String): ByteArray?

    fun listReceiverCandidateInputs(
        walletId: String,
        excludedOutpoints: Set<String>,
    ): List<InputPair>

    fun extractPsbtInputOutpoints(psbtBase64: String): Set<String>

    fun extractRawTxInputOutpoints(rawTxBytes: ByteArray): Set<String>

    fun sumWalletOwnedOutputSats(
        walletId: String,
        rawTxBytes: ByteArray,
    ): Long

    fun hasSilentPaymentInputs(
        walletId: String,
        psbtBase64: String,
    ): Boolean

    fun computePsbtFeeSats(psbtBase64: String): Long?

    fun computePsbtFeeAndWeight(psbtBase64: String): Pair<Long, Long>?

    fun signReceiverProposalPsbt(
        walletId: String,
        psbtBase64: String,
        contributedOutpoints: Set<String>,
    ): String

    suspend fun signAndBroadcastSenderProposal(
        walletId: String,
        originalSignedPsbtBase64: String,
        proposalPsbtBase64: String,
        recipientAddress: String,
        recipientAmountSats: ULong,
        disableOutputSubstitution: Boolean,
        originalFeeSats: Long,
        feeRateSatPerVb: Double,
        label: String?,
    ): PayjoinSenderBroadcastResult

    suspend fun broadcastFallbackTxBytes(
        walletId: String,
        rawTxBytes: ByteArray,
        label: String?,
    ): String

    fun markTransactionAsPayjoin(
        walletId: String,
        txid: String,
    )

    fun saveTransactionLabel(
        walletId: String,
        txid: String,
        label: String,
    )

    fun onReservedOutpointsChanged()

    fun onPayjoinSettled(
        walletId: String,
        sessionId: String,
        txid: String,
        role: PayjoinRole,
        usedFallback: Boolean,
        recipientAddress: String = "",
        amountSats: ULong = 0UL,
        senderFeeSats: Long = 0L,
        totalTxFeeSats: Long? = null,
        label: String? = null,
    )
}

data class SyncedChainTx(
    val txid: String,
    val rawBytes: ByteArray,
    val isConfirmed: Boolean,
)

class PayjoinManager(
    private val bridge: PayjoinWalletBridge,
    private val httpClient: PayjoinHttpClient =
        PayjoinHttpClient(
            ensureTorReady = {
                val tm = TorManager.getInstance(bridge.appContext())
                if (!tm.isReady()) {
                    tm.start()
                    if (!tm.awaitReady(60_000L)) {
                        throw IOException("Tor connection timed out")
                    }
                }
            },
        ),
) {
    companion object {
        private const val TAG = "PayjoinManager"

        /** Bounded wait for a worker blocked in a non-cancellable HTTP read before fallback/cancel. */
        private const val SESSION_JOB_JOIN_TIMEOUT_MS = 45_000L

        /** Settlement (`Monitor`) polling interval - long enough to not replay the event log needlessly. */
        private const val MONITOR_POLL_INTERVAL_MS = 30_000L

        /** Slice added to a sender deadline while the FFI still reports the session live. */
        private const val SENDER_EXPIRY_EXTENSION_MS = 5L * 60L * 1000L

        /** Hard ceiling for a sender session, independent of the URI's EX1 expiration. */
        private const val SENDER_MAX_SESSION_LIFETIME_MS = 24L * 60L * 60L * 1000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val storeMutex = Mutex()
    private val stores = ConcurrentHashMap<String, PayjoinSessionStore>()
    private val sessionJobs = ConcurrentHashMap<String, Job>()
    private val preAuthorizedSendSessions = ConcurrentHashMap.newKeySet<String>()
    private val originalPsbtCache = ConcurrentHashMap<String, String>()

    /**
     * Tor routing is snapshotted per session (F8). Re-reading the global preference on
     * every poll let a mid-session toggle silently downgrade the remaining OHTTP traffic
     * to clearnet - or add Tor to a session the user was told was clearnet. New sessions
     * still use the current preference.
     */
    private val sessionTransportTor = ConcurrentHashMap<String, Boolean>()

    /**
     * Substitute script chosen for a receiver session (F3). A transient persist failure
     * must retry with the same script - re-deriving one revealed a fresh internal address
     * on every failed attempt.
     */
    private val substituteScriptCache = ConcurrentHashMap<String, ByteArray>()

    /**
     * Receiver sessions whose signing was spend-authorized in the current unlocked
     * session (F10). Cleared on lock/wallet change so a background co-sign never
     * happens long after the user confirmed the receive.
     */
    private val receiverAuthorizedSessions = ConcurrentHashMap.newKeySet<String>()

    /** Sessions that actually reached the signing step without authorization. */
    private val receiverAuthPausedSessions = ConcurrentHashMap.newKeySet<String>()

    private val _uiState = MutableStateFlow(PayjoinUiState())
    val uiState: StateFlow<PayjoinUiState> = _uiState.asStateFlow()

    private fun storeForWallet(walletId: String): PayjoinSessionStore =
        stores.computeIfAbsent(walletId) { id ->
            PayjoinSessionStore(
                dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), id),
                aesKeyBytes = bridge.getOrCreatePayjoinDbKey(id),
            )
        }

    fun reservedOutpointsForWallet(walletId: String): Set<String> {
        val dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), walletId)
        if (!stores.containsKey(walletId) && !dbFile.exists()) return emptySet()
        return runCatching { storeForWallet(walletId).getAllReservedOutpoints() }.getOrDefault(emptySet())
    }

    fun clearLastError() {
        _uiState.value = _uiState.value.copy(lastError = null)
    }

    /** True while any live session was pinned to Tor - callers must not stop the daemon. */
    fun hasTorBoundSessions(): Boolean = sessionTransportTor.values.any { it }

    fun onWalletLockedOrChanged() {
        sessionJobs.values.forEach { it.cancel() }
        sessionJobs.clear()
        preAuthorizedSendSessions.clear()
        originalPsbtCache.clear()
        sessionTransportTor.clear()
        substituteScriptCache.clear()
        receiverAuthorizedSessions.clear()
        receiverAuthPausedSessions.clear()
        stores.values.forEach { runCatching { it.close() } }
        stores.clear()
        _uiState.value = PayjoinUiState()
        syncKeepAliveState()
    }

    /**
     * Disabling Payjoin must not leave open sessions holding UTXO reservations (F7).
     * The lock/change path only detaches in-memory state, so reuse of it here pinned
     * the reserved inputs out of coin selection until Payjoin was re-enabled.
     */
    fun onPayjoinDisabled() {
        val walletId = bridge.activeWalletId()
        onWalletLockedOrChanged()
        if (walletId == null) return
        scope.launch {
            storeMutex.withLock {
                runCatching {
                    val dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), walletId)
                    if (!dbFile.exists() && !stores.containsKey(walletId)) return@runCatching
                    val store = storeForWallet(walletId)
                    var reservationsChanged = false
                    store.listOpenSessions().forEach { record ->
                        if (record.reservedOutpoints.isNotEmpty()) reservationsChanged = true
                        closeSessionForRecord(store, record)
                        store.upsertSession(
                            record.copy(
                                status = PayjoinSessionStatus.CANCELLED,
                                reservedOutpoints = emptySet(),
                                isClosed = true,
                            ),
                        )
                    }
                    if (reservationsChanged) {
                        bridge.onReservedOutpointsChanged()
                    }
                    stores.remove(walletId)?.close()
                }.onFailure { e ->
                    SecureLog.w(TAG, "onPayjoinDisabled cleanup failed - ${e.message}", releaseMessage = "Payjoin disable cleanup failed")
                }
            }
        }
    }

    private fun closeSessionForRecord(
        store: PayjoinSessionStore,
        record: PayjoinSessionStore.StoredSessionRecord,
    ) {
        if (record.role == PayjoinRole.SENDER) {
            runCatching { extractSenderFallbackAndCancel(store.senderPersister(record.sessionId)) }
        } else {
            runCatching { extractReceiverFallbackAndCancel(store.receiverPersister(record.sessionId)) }
        }
    }

    fun deleteWalletData(walletId: String) {
        sessionJobs.entries.removeIf { (key, job) ->
            if (key.startsWith("$walletId:")) {
                job.cancel()
                true
            } else {
                false
            }
        }
        stores.remove(walletId)?.close()
        val dir = File(bridge.filesDir(), "payjoin")
        listOf("", "-journal", "-wal", "-shm").forEach { suffix ->
            runCatching { File(dir, "$walletId.db$suffix").delete() }
        }
        if (bridge.activeWalletId() == walletId) {
            _uiState.value = PayjoinUiState()
        }
        syncKeepAliveState()
    }

    fun wipeAllData() {
        onWalletLockedOrChanged()
        val dir = File(bridge.filesDir(), "payjoin")
        runCatching { dir.deleteRecursively() }
    }

    fun resumeSessionsForActiveWallet() {
        val walletId = bridge.activeWalletId() ?: return
        if (!bridge.isPayjoinEnabled() || !bridge.isWalletUnlockedAndReady(walletId)) {
            refreshUiStateForWallet(walletId)
            return
        }
        scope.launch {
            storeMutex.withLock {
                val dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), walletId)
                if (!dbFile.exists() && !stores.containsKey(walletId)) {
                    _uiState.value = PayjoinUiState()
                    syncKeepAliveState()
                    return@withLock
                }
                val store = storeForWallet(walletId)
                val openSessions = store.listOpenSessions()
                val now = System.currentTimeMillis()
                var reservationsChanged = false
                for (openRecord in openSessions) {
                    var record = openRecord
                    if (record.expiresAtMs != null && now >= record.expiresAtMs && record.status.isActivePollable) {
                        if (record.role == PayjoinRole.SENDER) {
                            // Sender validity belongs to the URI/FFI (EX1); our default window is
                            // only a placeholder, so a live async session must not be killed by it (F11).
                            val extended = extendedSenderExpiry(record, now)
                            if (extended == null) {
                                val clearedOutpoints =
                                    if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                                if (clearedOutpoints != record.reservedOutpoints) {
                                    reservationsChanged = true
                                }
                                store.upsertSession(
                                    record.copy(
                                        status = PayjoinSessionStatus.EXPIRED,
                                        reservedOutpoints = clearedOutpoints,
                                    ),
                                )
                                continue
                            }
                            record = record.copy(expiresAtMs = extended)
                            store.upsertSession(record)
                        } else {
                            if (record.reservedOutpoints.isNotEmpty()) {
                                reservationsChanged = true
                            }
                            store.upsertSession(
                                record.copy(
                                    status = PayjoinSessionStatus.EXPIRED,
                                    reservedOutpoints = emptySet(),
                                ),
                            )
                            continue
                        }
                    }
                    when (record.role) {
                        PayjoinRole.SENDER -> {
                            if (record.status == PayjoinSessionStatus.POSTING_ORIGINAL ||
                                record.status == PayjoinSessionStatus.WAITING_FOR_PROPOSAL ||
                                record.status == PayjoinSessionStatus.SIGNING_PROPOSAL
                            ) {
                                bindSessionTransport(record.sessionId)
                                launchSenderWorker(walletId, record.sessionId)
                            }
                        }
                        PayjoinRole.RECEIVER -> {
                            if (record.status == PayjoinSessionStatus.WAITING_FOR_ORIGINAL ||
                                record.status == PayjoinSessionStatus.PROCESSING_ORIGINAL ||
                                record.status == PayjoinSessionStatus.PROPOSAL_SENT
                            ) {
                                bindSessionTransport(record.sessionId)
                                launchReceiverWorker(walletId, record.sessionId)
                            }
                        }
                    }
                }
                if (reservationsChanged) {
                    bridge.onReservedOutpointsChanged()
                }
            }
            refreshUiStateForWallet(walletId)
        }
    }

    suspend fun startSendSession(
        walletId: String,
        rawBip21Uri: String,
        signedOriginalPsbtBase64: String,
        originalTxid: String,
        recipientAddress: String,
        amountSats: ULong,
        originalFeeSats: Long,
        feeRateSatPerVb: Double,
        label: String?,
        payjoinRequired: Boolean,
    ): Result<PayjoinSenderSessionSummary> =
        withContext(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isSendingPayjoin = true, lastError = null)
            try {
                require(!SilentPayment.isSilentPaymentAddress(recipientAddress)) {
                    "Payjoin is unavailable for Silent Payment addresses"
                }
                require(!bridge.hasSilentPaymentInputs(walletId, signedOriginalPsbtBase64)) {
                    "Payjoin cannot spend Silent Payment UTXOs"
                }
                val uriText =
                    PayjoinUriParser.toPayjoinKitUri(rawBip21Uri, amountSats)
                val parsedUri = Uri.parse(uriText)
                val pjUri =
                    try {
                        parsedUri.use { it.checkPjSupported() }
                    } catch (e: PjNotSupported) {
                        e.close()
                        throw IllegalArgumentException("URI does not support BIP77 Payjoin")
                    }

                val store = storeForWallet(walletId)
                val hasUnresolvedSenderSession =
                    store.listOpenSessions(PayjoinRole.SENDER).any { existing ->
                        !existing.isClosed &&
                            existing.finalTxid == null &&
                            existing.status != PayjoinSessionStatus.CANCELLED
                    }
                if (hasUnresolvedSenderSession) {
                    throw IllegalStateException("Finish or cancel the active Payjoin send first")
                }

                val reservedOutpoints = bridge.extractPsbtInputOutpoints(signedOriginalPsbtBase64)
                val requestedMinKwu = (feeRateSatPerVb * 250.0).roundToLong().coerceAtLeast(250L)
                val actualOrigKwu =
                    bridge.computePsbtFeeAndWeight(signedOriginalPsbtBase64)?.let { (feeSats, weightWu) ->
                        if (weightWu > 0L) (feeSats * 1_000L) / weightWu else null
                    }
                var safeMinKwu =
                    if (actualOrigKwu != null && actualOrigKwu > 0L) {
                        minOf(requestedMinKwu, actualOrigKwu)
                    } else {
                        requestedMinKwu
                    }
                if (actualOrigKwu != null && safeMinKwu > 1L) {
                    val f32Ceil =
                        kotlin.math.ceil(((safeMinKwu.toFloat() / 250.0f) * 250.0f).toDouble()).toLong()
                    if (f32Ceil > actualOrigKwu) {
                        safeMinKwu -= 1L
                    }
                }
                val minFeeRateSatPerKwu = safeMinKwu.coerceAtLeast(1L).toULong()

                val sessionId = UUID.randomUUID().toString()
                val persister = store.senderPersister(sessionId)
                val now = System.currentTimeMillis()
                val relay = chooseOhttpRelay(pjUri.pjEndpoint())

                pjUri.use { validPjUri ->
                    val builder =
                        try {
                            SenderBuilder(signedOriginalPsbtBase64, validPjUri)
                        } catch (e: SenderInputException) {
                            val detail = describeSenderInputException(e)
                            e.destroy()
                            throw IllegalArgumentException(detail)
                        }
                    builder.use { sb ->
                        val transition =
                            try {
                                sb.buildRecommended(minFeeRateSatPerKwu)
                            } catch (e: SenderInputException) {
                                e.destroy()
                                try {
                                    sb.buildNonIncentivizing(minFeeRateSatPerKwu)
                                } catch (e2: SenderInputException) {
                                    val detail = describeSenderInputException(e2)
                                    e2.destroy()
                                    throw IllegalArgumentException(detail)
                                }
                            }
                        transition.use { initTx ->
                            initTx.save(persister).use { }
                        }
                    }
                }

                val receiverPkHex =
                    runCatching {
                        replaySenderEventLog(persister).use { replay ->
                            replay.sessionHistory().use { hist ->
                                hist.pjParam().use { param ->
                                    param.receiverPubkey().joinToString("") { "%02x".format(it) }
                                }
                            }
                        }
                    }.getOrNull()

                if (!receiverPkHex.isNullOrBlank()) {
                    store.findSenderSessionByReceiverPubkey(receiverPkHex)?.let { prior ->
                        if (prior.status == PayjoinSessionStatus.COMPLETED_PAYJOIN ||
                            prior.status == PayjoinSessionStatus.COMPLETED_FALLBACK
                        ) {
                            throw IllegalStateException("This Payjoin request was already paid")
                        }
                        if (!prior.isClosed && prior.status != PayjoinSessionStatus.CANCELLED) {
                            throw IllegalStateException("A Payjoin session for this request is already active")
                        }
                    }
                }

                val record =
                    PayjoinSessionStore.StoredSessionRecord(
                        sessionId = sessionId,
                        walletId = walletId,
                        role = PayjoinRole.SENDER,
                        status = PayjoinSessionStatus.POSTING_ORIGINAL,
                        createdAtMs = now,
                        expiresAtMs = now + (PayjoinDefaults.DEFAULT_RECEIVER_EXPIRATION_SECS.toLong() * 1000L),
                        bip21Uri = uriText,
                        address = recipientAddress,
                        amountSats = amountSats.toLong(),
                        originalFeeSats = originalFeeSats,
                        proposedFeeSats = null,
                        feeRateSatPerVb = feeRateSatPerVb,
                        label = label,
                        payjoinRequired = payjoinRequired,
                        originalTxid = originalTxid,
                        finalTxid = null,
                        originalPsbtBase64 = signedOriginalPsbtBase64,
                        proposalPsbtBase64 = null,
                        reservedOutpoints = reservedOutpoints,
                        receiverPubkeyHex = receiverPkHex,
                        ohttpRelay = relay,
                        errorMessage = null,
                        isClosed = false,
                    )
                store.upsertSession(record)
                bindSessionTransport(sessionId)
                originalPsbtCache[sessionId] = signedOriginalPsbtBase64
                bridge.onReservedOutpointsChanged()

                launchSenderWorker(walletId, sessionId)
                val summary = record.toSenderSummary()
                _uiState.value =
                    _uiState.value.copy(
                        isSendingPayjoin = false,
                        activeSenderSession = summary,
                    )
                syncKeepAliveState()
                Result.success(summary)
            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(isSendingPayjoin = false)
                throw e
            } catch (e: Exception) {
                val msg = e.message?.ifBlank { null } ?: "Failed to start Payjoin session"
                _uiState.value = _uiState.value.copy(isSendingPayjoin = false, lastError = msg)
                Result.failure(e)
            }
        }

    suspend fun approvePendingSenderProposal(sessionId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val walletId =
                bridge.activeWalletId()
                    ?: return@withContext Result.failure(IllegalStateException("No active wallet"))
            val store = storeForWallet(walletId)
            val record =
                store.getSession(sessionId)
                    ?: return@withContext Result.failure(IllegalStateException("Payjoin session not found"))
            val proposalPsbt =
                record.proposalPsbtBase64
                    ?: return@withContext Result.failure(IllegalStateException("No Payjoin proposal available"))
            preAuthorizedSendSessions.add(sessionId)
            try {
                val txid = finalizeAndBroadcastSenderProposal(walletId, store, record, proposalPsbt)
                Result.success(txid)
            } catch (e: Exception) {
                val msg = e.message?.ifBlank { null } ?: "Failed to sign or broadcast Payjoin proposal"
                store.upsertSession(
                    record.copy(
                        status = PayjoinSessionStatus.PROPOSAL_READY_FOR_AUTH,
                        errorMessage = msg,
                    ),
                )
                refreshUiStateForWallet(walletId)
                Result.failure(e)
            }
        }

    suspend fun broadcastSenderFallback(sessionId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val walletId =
                bridge.activeWalletId()
                    ?: return@withContext Result.failure(IllegalStateException("No active wallet"))
            val store = storeForWallet(walletId)
            val record =
                store.getSession(sessionId)
                    ?: return@withContext Result.failure(IllegalStateException("Payjoin session not found"))
            if (record.payjoinRequired) {
                return@withContext Result.failure(
                    IllegalStateException("Payee requires Payjoin (req-pj) - fallback disabled"),
                )
            }
            if (!cancelSessionJobAndJoin(walletId, sessionId)) {
                return@withContext Result.failure(
                    IllegalStateException("Payjoin session is still finishing a network step - try again"),
                )
            }
            val persister = store.senderPersister(sessionId)
            try {
                val fallbackBytes = extractSenderFallbackAndCancel(persister)
                val txid = bridge.broadcastFallbackTxBytes(walletId, fallbackBytes, record.label)
                store.upsertSession(
                    record.copy(
                        status = PayjoinSessionStatus.COMPLETED_FALLBACK,
                        finalTxid = txid,
                        reservedOutpoints = emptySet(),
                        isClosed = true,
                    ),
                )
                preAuthorizedSendSessions.remove(sessionId)
                originalPsbtCache.remove(sessionId)
                bridge.onReservedOutpointsChanged()
                refreshUiStateForWallet(walletId)
                bridge.onPayjoinSettled(
                    walletId = walletId,
                    sessionId = sessionId,
                    txid = txid,
                    role = PayjoinRole.SENDER,
                    usedFallback = true,
                    recipientAddress = record.address,
                    amountSats = (record.amountSats ?: 0L).coerceAtLeast(0L).toULong(),
                    senderFeeSats = record.originalFeeSats,
                    totalTxFeeSats = record.originalFeeSats,
                    label = record.label,
                )
                Result.success(txid)
            } catch (e: Exception) {
                val msg = e.message?.ifBlank { null } ?: "Fallback broadcast failed"
                store.upsertSession(record.copy(errorMessage = msg))
                refreshUiStateForWallet(walletId)
                Result.failure(e)
            }
        }

    suspend fun cancelSenderSessionWithoutBroadcast(sessionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val walletId =
                bridge.activeWalletId()
                    ?: return@withContext Result.failure(IllegalStateException("No active wallet"))
            val joined = cancelSessionJobAndJoin(walletId, sessionId)
            val store = storeForWallet(walletId)
            val record = store.getSession(sessionId) ?: return@withContext Result.success(Unit)
            if (!joined) {
                return@withContext Result.failure(
                    IllegalStateException("Payjoin session is still finishing a network step - try again"),
                )
            }
            val persister = store.senderPersister(sessionId)
            runCatching { extractSenderFallbackAndCancel(persister) }
            store.upsertSession(
                record.copy(
                    status = PayjoinSessionStatus.CANCELLED,
                    reservedOutpoints = emptySet(),
                    isClosed = true,
                ),
            )
            preAuthorizedSendSessions.remove(sessionId)
            originalPsbtCache.remove(sessionId)
            bridge.onReservedOutpointsChanged()
            refreshUiStateForWallet(walletId)
            Result.success(Unit)
        }

    fun dismissCompletedSession(role: PayjoinRole) {
        val current = _uiState.value
        val dismissedId =
            when (role) {
                PayjoinRole.SENDER -> current.activeSenderSession?.sessionId
                PayjoinRole.RECEIVER -> current.activeReceiverSession?.sessionId
            }
        _uiState.value =
            when (role) {
                PayjoinRole.SENDER -> current.copy(activeSenderSession = null)
                PayjoinRole.RECEIVER -> current.copy(activeReceiverSession = null)
            }
        val walletId = bridge.activeWalletId()
        if (walletId != null) {
            scope.launch {
                val dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), walletId)
                if (!stores.containsKey(walletId) && !dbFile.exists()) return@launch
                val store = storeForWallet(walletId)
                var reservationsChanged = false
                store.listOpenSessions(role).forEach { rec ->
                    if (rec.sessionId == dismissedId || rec.status.isTerminal) {
                        cancelSessionJobAndJoin(walletId, rec.sessionId)
                        if (role == PayjoinRole.SENDER) {
                            runCatching { extractSenderFallbackAndCancel(store.senderPersister(rec.sessionId)) }
                            preAuthorizedSendSessions.remove(rec.sessionId)
                            originalPsbtCache.remove(rec.sessionId)
                        } else {
                            runCatching { extractReceiverFallbackAndCancel(store.receiverPersister(rec.sessionId)) }
                        }
                        if (rec.reservedOutpoints.isNotEmpty()) {
                            reservationsChanged = true
                        }
                        store.upsertSession(
                            rec.copy(
                                reservedOutpoints = emptySet(),
                                isClosed = true,
                            ),
                        )
                    }
                }
                if (reservationsChanged) {
                    bridge.onReservedOutpointsChanged()
                }
                if (bridge.activeWalletId() == walletId) {
                    refreshUiStateForWallet(walletId)
                }
            }
        }
        syncKeepAliveState()
    }

    suspend fun startReceiveSession(
        walletId: String,
        receiveAddress: String,
        amountSats: ULong?,
        label: String? = null,
        expirationSecs: ULong = PayjoinDefaults.DEFAULT_RECEIVER_EXPIRATION_SECS,
    ): Result<PayjoinReceiverSessionSummary> =
        withContext(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isCreatingReceiveSession = true, lastError = null)
            try {
                require(!SilentPayment.isSilentPaymentAddress(receiveAddress)) {
                    "Payjoin is unavailable for Silent Payment addresses"
                }
                // Cancel any existing non-terminal receiver session for this wallet before creating a fresh one.
                val store = storeForWallet(walletId)
                var cancelledHadReservations = false
                store.listOpenSessions(PayjoinRole.RECEIVER)
                    .filter { !it.status.isTerminal }
                    .forEach { existing ->
                        if (existing.reservedOutpoints.isNotEmpty()) {
                            cancelledHadReservations = true
                        }
                        cancelReceiverSessionInternal(walletId, store, existing)
                    }
                if (cancelledHadReservations) {
                    bridge.onReservedOutpointsChanged()
                }

                val candidateInputs = bridge.listReceiverCandidateInputs(walletId, emptySet())
                try {
                    if (candidateInputs.isEmpty()) {
                        throw IllegalStateException("Payjoin receive requires at least one spendable UTXO")
                    }
                } finally {
                    candidateInputs.forEach { runCatching { it.close() } }
                }

                val directories = bridge.configuredDirectories().shuffled()
                val relays = bridge.configuredOhttpRelays()
                val useTor = bridge.useTorForPayjoin()
                if (directories.isEmpty()) {
                    throw IllegalStateException("No Payjoin directory configured")
                }

                var chosenDirectory: String? = null
                var fetchedBundle: PayjoinHttpClient.FetchedOhttpKeys? = null
                var lastDirErr: Exception? = null
                for (dir in directories) {
                    try {
                        val bundle = httpClient.fetchOhttpKeys(dir, relays, useTor)
                        chosenDirectory = dir
                        fetchedBundle = bundle
                        break
                    } catch (e: Exception) {
                        lastDirErr = e
                    }
                }
                val directory = chosenDirectory ?: throw (lastDirErr ?: IllegalStateException("Payjoin directory unreachable"))
                val bundle = fetchedBundle ?: throw IllegalStateException("Missing OHTTP keys")

                val sessionId = UUID.randomUUID().toString()
                val persister = store.receiverPersister(sessionId)
                val now = System.currentTimeMillis()
                val expiresAtMs = now + (expirationSecs.toLong() * 1000L)
                val relay = bundle.relayUsed ?: chooseOhttpRelay(directory)

                val pjUriString =
                    bundle.use { fetched ->
                        var builder =
                            try {
                                ReceiverBuilder(receiveAddress, directory, fetched.keys)
                            } catch (e: Exception) {
                                if (e is org.payjoindevkit.Disposable) e.destroy()
                                throw e
                            }
                        try {
                            builder =
                                builder.use { b ->
                                    b.withExpiration(expirationSecs)
                                }
                            builder =
                                builder.use { b ->
                                    b.withMaxFeeRate(PayjoinDefaults.DEFAULT_RECEIVER_MAX_FEE_RATE_SAT_PER_VB)
                                }
                            if (amountSats != null && amountSats > 0UL) {
                                builder =
                                    builder.use { b ->
                                        b.withAmount(amountSats)
                                    }
                            }
                            builder.build().use { transition ->
                                transition.save(persister).use { initialized ->
                                    initialized.pjUri().use { it.asString() }
                                }
                            }
                        } finally {
                            runCatching { builder.close() }
                        }
                    }

                val record =
                    PayjoinSessionStore.StoredSessionRecord(
                        sessionId = sessionId,
                        walletId = walletId,
                        role = PayjoinRole.RECEIVER,
                        status = PayjoinSessionStatus.WAITING_FOR_ORIGINAL,
                        createdAtMs = now,
                        expiresAtMs = expiresAtMs,
                        bip21Uri = pjUriString,
                        address = receiveAddress,
                        amountSats = amountSats?.toLong(),
                        originalFeeSats = 0L,
                        proposedFeeSats = null,
                        feeRateSatPerVb = 1.0,
                        label = label?.trim()?.ifBlank { null },
                        payjoinRequired = false,
                        originalTxid = null,
                        finalTxid = null,
                        originalPsbtBase64 = null,
                        proposalPsbtBase64 = null,
                        reservedOutpoints = emptySet(),
                        receiverPubkeyHex = null,
                        ohttpRelay = relay,
                        errorMessage = null,
                        isClosed = false,
                    )
                store.upsertSession(record)
                sessionTransportTor[sessionId] = useTor
                // Creation is spend-auth gated by the caller, so the pending receive is
                // authorized until the app locks or the wallet changes (F10).
                receiverAuthorizedSessions.add(sessionId)
                launchReceiverWorker(walletId, sessionId)
                val summary = record.toReceiverSummary()
                _uiState.value =
                    _uiState.value.copy(
                        isCreatingReceiveSession = false,
                        activeReceiverSession = summary,
                    )
                syncKeepAliveState()
                Result.success(summary)
            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(isCreatingReceiveSession = false)
                throw e
            } catch (e: Exception) {
                val msg = e.message?.ifBlank { null } ?: "Failed to create Payjoin receive session"
                _uiState.value =
                    _uiState.value.copy(
                        isCreatingReceiveSession = false,
                        lastError = msg,
                    )
                Result.failure(e)
            }
        }

    suspend fun cancelReceiverSession(sessionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val walletId =
                bridge.activeWalletId()
                    ?: return@withContext Result.failure(IllegalStateException("No active wallet"))
            val store = storeForWallet(walletId)
            val record = store.getSession(sessionId) ?: return@withContext Result.success(Unit)
            cancelReceiverSessionInternal(walletId, store, record)
            bridge.onReservedOutpointsChanged()
            refreshUiStateForWallet(walletId)
            Result.success(Unit)
        }

    suspend fun broadcastReceiverFallback(sessionId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val walletId =
                bridge.activeWalletId()
                    ?: return@withContext Result.failure(IllegalStateException("No active wallet"))
            if (!cancelSessionJobAndJoin(walletId, sessionId)) {
                return@withContext Result.failure(
                    IllegalStateException("Payjoin session is still finishing a network step - try again"),
                )
            }
            val store = storeForWallet(walletId)
            val record =
                store.getSession(sessionId)
                    ?: return@withContext Result.failure(IllegalStateException("Payjoin session not found"))
            val persister = store.receiverPersister(sessionId)
            try {
                val fallbackBytes =
                    extractReceiverFallbackAndCancel(persister)
                        ?: throw IllegalStateException("No fallback transaction received from payer yet")
                val txid = bridge.broadcastFallbackTxBytes(walletId, fallbackBytes, record.label)
                store.upsertSession(
                    record.copy(
                        status = PayjoinSessionStatus.COMPLETED_FALLBACK,
                        finalTxid = txid,
                        reservedOutpoints = emptySet(),
                        isClosed = true,
                    ),
                )
                bridge.onReservedOutpointsChanged()
                refreshUiStateForWallet(walletId)
                bridge.onPayjoinSettled(
                    walletId = walletId,
                    sessionId = sessionId,
                    txid = txid,
                    role = PayjoinRole.RECEIVER,
                    usedFallback = true,
                    recipientAddress = record.address,
                    amountSats = (record.amountSats ?: 0L).coerceAtLeast(0L).toULong(),
                    label = record.label,
                )
                Result.success(txid)
            } catch (e: Exception) {
                val msg = e.message?.ifBlank { null } ?: "Fallback broadcast failed"
                store.upsertSession(record.copy(errorMessage = msg))
                refreshUiStateForWallet(walletId)
                Result.failure(e)
            }
        }

    /**
     * Reconciles synced on-chain/mempool wallet transactions against open sender
     * and receiver sessions using `payjoin-ffi 0.26.0` `classifyReceiverTx` +
     * `closeReceiverSession` (receiver) and contested-outpoint matching (sender).
     */
    fun onWalletTransactionsSynced(
        walletId: String,
        transactions: List<SyncedChainTx>,
    ) {
        if (transactions.isEmpty()) return
        val dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), walletId)
        if (!stores.containsKey(walletId) && !dbFile.exists()) return

        scope.launch {
            var reservationsChanged = false
            val store = storeForWallet(walletId)
            val openSend = store.listOpenSessions(PayjoinRole.SENDER)
            val openRecv = store.listOpenSessions(PayjoinRole.RECEIVER)
            if (openSend.isEmpty() && openRecv.isEmpty()) return@launch

            val orderedTxs = transactions.sortedByDescending { if (it.isConfirmed) 1 else 0 }

            for (record in openSend) {
                val senderInputs =
                    record.reservedOutpoints.ifEmpty {
                        record.originalPsbtBase64?.let(bridge::extractPsbtInputOutpoints).orEmpty()
                    }
                if (senderInputs.isEmpty() && record.originalTxid.isNullOrBlank()) continue

                for (chainTx in orderedTxs) {
                    val isFallbackMatch =
                        !record.originalTxid.isNullOrBlank() &&
                            chainTx.txid.equals(record.originalTxid, ignoreCase = true)
                    val txInputs = bridge.extractRawTxInputOutpoints(chainTx.rawBytes)
                    val spendsSenderInput = senderInputs.isNotEmpty() && txInputs.any { it in senderInputs }
                    if (!isFallbackMatch && !spendsSenderInput) continue

                    val hasCounterpartyInputs =
                        !isFallbackMatch && senderInputs.isNotEmpty() && txInputs.any { it !in senderInputs }

                    if (isFallbackMatch || hasCounterpartyInputs) {
                        val settledStatus =
                            if (hasCounterpartyInputs) {
                                bridge.markTransactionAsPayjoin(walletId, chainTx.txid)
                                PayjoinSessionStatus.COMPLETED_PAYJOIN
                            } else {
                                PayjoinSessionStatus.COMPLETED_FALLBACK
                            }
                        record.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                            bridge.saveTransactionLabel(walletId, chainTx.txid, lbl)
                        }
                        cancelSessionJobAndJoin(walletId, record.sessionId)
                        runCatching { extractSenderFallbackAndCancel(store.senderPersister(record.sessionId)) }
                        store.upsertSession(
                            record.copy(
                                status = settledStatus,
                                finalTxid = chainTx.txid,
                                reservedOutpoints = emptySet(),
                                errorMessage = null,
                                isClosed = true,
                            ),
                        )
                        preAuthorizedSendSessions.remove(record.sessionId)
                        originalPsbtCache.remove(record.sessionId)
                        reservationsChanged = true
                        if (record.finalTxid != chainTx.txid || record.status != settledStatus) {
                            bridge.onPayjoinSettled(
                                walletId = walletId,
                                sessionId = record.sessionId,
                                txid = chainTx.txid,
                                role = PayjoinRole.SENDER,
                                usedFallback = !hasCounterpartyInputs,
                                recipientAddress = record.address,
                                amountSats = (record.amountSats ?: 0L).coerceAtLeast(0L).toULong(),
                                senderFeeSats = record.originalFeeSats,
                                totalTxFeeSats =
                                    if (hasCounterpartyInputs) {
                                        record.proposedFeeSats ?: record.originalFeeSats
                                    } else {
                                        record.originalFeeSats
                                    },
                                label = record.label,
                            )
                        }
                        break
                    } else if (chainTx.isConfirmed) {
                        // Sender inputs were confirmed spent in an external non-Payjoin transaction.
                        cancelSessionJobAndJoin(walletId, record.sessionId)
                        runCatching { extractSenderFallbackAndCancel(store.senderPersister(record.sessionId)) }
                        store.upsertSession(
                            record.copy(
                                status = PayjoinSessionStatus.CANCELLED,
                                reservedOutpoints = emptySet(),
                                isClosed = true,
                            ),
                        )
                        preAuthorizedSendSessions.remove(record.sessionId)
                        originalPsbtCache.remove(record.sessionId)
                        reservationsChanged = true
                        break
                    }
                }
            }

            for (record in openRecv) {
                val persister = store.receiverPersister(record.sessionId)
                val replay =
                    try {
                        replayReceiverEventLog(persister)
                    } catch (e: ReceiverReplayException) {
                        e.close()
                        continue
                    } catch (_: Exception) {
                        continue
                    }
                replay.use { result ->
                    val state = result.state()
                    try {
                        for (chainTx in orderedTxs) {
                            val resolution =
                                runCatching { classifyReceiverTx(state, chainTx.rawBytes) }.getOrNull()
                                    ?: continue
                            resolution.use { res ->
                                val resolvedBy = res.resolvedBy()
                                val minExpectedSats = (record.amountSats ?: 1L).coerceAtLeast(1L)
                                val validUnrecognizedPayment =
                                    resolvedBy != ResolvedBy.UNRECOGNIZED ||
                                        bridge.sumWalletOwnedOutputSats(walletId, chainTx.rawBytes) >= minExpectedSats

                                if (!validUnrecognizedPayment) {
                                    if (chainTx.isConfirmed) {
                                        runCatching {
                                            closeReceiverSession(state, res).use { closeTx ->
                                                closeTx.save(persister)
                                            }
                                        }
                                    }
                                    cancelSessionJobAndJoin(walletId, record.sessionId)
                                    if (record.reservedOutpoints.isNotEmpty()) {
                                        reservationsChanged = true
                                    }
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.FAILED,
                                            errorMessage = "Sender double-spent Payjoin inputs",
                                            reservedOutpoints = emptySet(),
                                            isClosed = chainTx.isConfirmed,
                                        ),
                                    )
                                    break
                                }

                                if (resolvedBy == ResolvedBy.PAYJOIN) {
                                    bridge.markTransactionAsPayjoin(walletId, chainTx.txid)
                                }
                                record.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                                    bridge.saveTransactionLabel(walletId, chainTx.txid, lbl)
                                }
                                val settledStatus =
                                    when (resolvedBy) {
                                        ResolvedBy.PAYJOIN -> PayjoinSessionStatus.COMPLETED_PAYJOIN
                                        ResolvedBy.FALLBACK,
                                        ResolvedBy.UNRECOGNIZED,
                                        -> PayjoinSessionStatus.COMPLETED_FALLBACK
                                    }
                                if (chainTx.isConfirmed) {
                                    runCatching {
                                        closeReceiverSession(state, res).use { closeTx ->
                                            closeTx.save(persister)
                                        }
                                    }
                                }
                                cancelSessionJobAndJoin(walletId, record.sessionId)
                                val alreadyNotified =
                                    record.finalTxid == chainTx.txid && record.status == settledStatus
                                if (record.reservedOutpoints.isNotEmpty()) {
                                    reservationsChanged = true
                                }
                                store.upsertSession(
                                    record.copy(
                                        status = settledStatus,
                                        finalTxid = chainTx.txid,
                                        reservedOutpoints = emptySet(),
                                        isClosed = chainTx.isConfirmed,
                                    ),
                                )
                                if (!alreadyNotified) {
                                    bridge.onPayjoinSettled(
                                        walletId = walletId,
                                        sessionId = record.sessionId,
                                        txid = chainTx.txid,
                                        role = PayjoinRole.RECEIVER,
                                        usedFallback = resolvedBy != ResolvedBy.PAYJOIN,
                                        recipientAddress = record.address,
                                        amountSats = (record.amountSats ?: 0L).coerceAtLeast(0L).toULong(),
                                        label = record.label,
                                    )
                                }
                            }
                            break
                        }
                    } finally {
                        state.destroy()
                    }
                }
            }
            if (reservationsChanged) {
                bridge.onReservedOutpointsChanged()
            }
            if (bridge.activeWalletId() == walletId) {
                refreshUiStateForWallet(walletId)
            }
        }
    }

    private fun launchSenderWorker(
        walletId: String,
        sessionId: String,
    ) {
        val jobKey = "$walletId:$sessionId"
        sessionJobs[jobKey]?.let { existing ->
            if (existing.isActive) return
        }
        val job =
            scope.launch {
                try {
                    driveSenderSessionLoop(walletId, sessionId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SecureLog.w(TAG, "Payjoin sender worker stopped - ${e.message}", e, releaseMessage = "Payjoin sender stopped")
                } finally {
                    sessionJobs.remove(jobKey)
                    sessionTransportTor.remove(sessionId)
                    substituteScriptCache.remove(sessionId)
                    if (bridge.activeWalletId() == walletId) {
                        refreshUiStateForWallet(walletId)
                    }
                    syncKeepAliveState()
                }
            }
        sessionJobs[jobKey] = job
        syncKeepAliveState()
    }

    private suspend fun driveSenderSessionLoop(
        walletId: String,
        sessionId: String,
    ) {
        val store = storeForWallet(walletId)
        val persister = store.senderPersister(sessionId)

        while (scope.isActive && bridge.isWalletUnlockedAndReady(walletId)) {
            var record = store.getSession(sessionId) ?: return
            if (record.isClosed || record.status.isTerminal || record.status == PayjoinSessionStatus.PROPOSAL_READY_FOR_AUTH) {
                return
            }

            // Our stored deadline is a placeholder (the URI's EX1 is authoritative), so a
            // still-live async session is extended instead of being killed (F11).
            val nowMs = System.currentTimeMillis()
            if (record.expiresAtMs != null && nowMs >= record.expiresAtMs) {
                val extended = extendedSenderExpiry(record, nowMs)
                if (extended == null) {
                    val cleared = if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                    store.upsertSession(
                        record.copy(
                            status = PayjoinSessionStatus.EXPIRED,
                            reservedOutpoints = cleared,
                        ),
                    )
                    if (cleared != record.reservedOutpoints) {
                        bridge.onReservedOutpointsChanged()
                    }
                    refreshUiStateForWallet(walletId)
                    return
                }
                record = record.copy(expiresAtMs = extended)
                store.upsertSession(record)
            }

            val replay =
                try {
                    replaySenderEventLog(persister)
                } catch (e: SenderReplayException) {
                    val expired = runCatching { e.isExpired() }.getOrDefault(false)
                    e.close()
                    store.upsertSession(
                        record.copy(
                            status = if (expired) PayjoinSessionStatus.EXPIRED else PayjoinSessionStatus.FAILED,
                            errorMessage = if (expired) null else "Failed to replay Payjoin session",
                        ),
                    )
                    refreshUiStateForWallet(walletId)
                    return
                }

            var shouldSleepBeforeNextPoll = false
            var transientRetry = false

            replay.use { result ->
                val state = result.state()
                try {
                    when (state) {
                        is SendSession.WithReplyKey -> {
                            val relay = chooseOhttpRelay(record.bip21Uri, preferred = record.ohttpRelay)
                            val postOutcome = postSenderOriginal(state.inner, persister, relay, sessionId)
                            when (postOutcome) {
                                SenderStepResult.Advanced -> {
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.WAITING_FOR_PROPOSAL,
                                            ohttpRelay = relay,
                                            errorMessage = null,
                                        ),
                                    )
                                    refreshUiStateForWallet(walletId)
                                }
                                SenderStepResult.TransientRetry -> {
                                    store.upsertSession(
                                        record.copy(ohttpRelay = rotateOhttpRelay(record.bip21Uri, relay)),
                                    )
                                    transientRetry = true
                                }
                                SenderStepResult.Expired -> {
                                    val cleared = if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.EXPIRED,
                                            reservedOutpoints = cleared,
                                        ),
                                    )
                                    if (cleared != record.reservedOutpoints) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                is SenderStepResult.Failed -> {
                                    val cleared = if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.FAILED,
                                            reservedOutpoints = cleared,
                                            errorMessage = postOutcome.reason,
                                        ),
                                    )
                                    if (cleared != record.reservedOutpoints) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                is SenderStepResult.ProposalReceived -> Unit
                                SenderStepResult.Waiting -> shouldSleepBeforeNextPoll = true
                            }
                        }

                        is SendSession.PollingForProposal -> {
                            val relay = chooseOhttpRelay(record.bip21Uri, preferred = record.ohttpRelay)
                            when (val pollOutcome = pollSenderProposal(state.inner, persister, relay, sessionId)) {
                                is SenderStepResult.ProposalReceived -> {
                                    handleReceivedSenderProposal(
                                        walletId = walletId,
                                        store = store,
                                        record = record,
                                        proposalPsbtBase64 = pollOutcome.psbtBase64,
                                    )
                                    return
                                }
                                SenderStepResult.Waiting -> {
                                    shouldSleepBeforeNextPoll = true
                                }
                                SenderStepResult.TransientRetry -> {
                                    store.upsertSession(
                                        record.copy(ohttpRelay = rotateOhttpRelay(record.bip21Uri, relay)),
                                    )
                                    transientRetry = true
                                }
                                SenderStepResult.Expired -> {
                                    val cleared = if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.EXPIRED,
                                            reservedOutpoints = cleared,
                                        ),
                                    )
                                    if (cleared != record.reservedOutpoints) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                is SenderStepResult.Failed -> {
                                    val cleared = if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.FAILED,
                                            reservedOutpoints = cleared,
                                            errorMessage = pollOutcome.reason,
                                        ),
                                    )
                                    if (cleared != record.reservedOutpoints) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                SenderStepResult.Advanced -> Unit
                            }
                        }

                        is SendSession.Closed -> {
                            val proposalPsbt = state.inner.successPsbtBase64()
                            if (proposalPsbt != null && record.finalTxid == null) {
                                handleReceivedSenderProposal(
                                    walletId = walletId,
                                    store = store,
                                    record = record,
                                    proposalPsbtBase64 = proposalPsbt,
                                )
                            } else if (proposalPsbt == null && record.finalTxid == null) {
                                val cleared = if (record.payjoinRequired) emptySet() else record.reservedOutpoints
                                store.upsertSession(
                                    record.copy(
                                        status = PayjoinSessionStatus.FAILED,
                                        reservedOutpoints = cleared,
                                        errorMessage = record.errorMessage ?: "Payee aborted Payjoin session",
                                    ),
                                )
                                if (cleared != record.reservedOutpoints) {
                                    bridge.onReservedOutpointsChanged()
                                }
                                refreshUiStateForWallet(walletId)
                            }
                            return
                        }

                        is SendSession.SenderPendingFallback -> return
                    }
                } finally {
                    state.destroy()
                }
            }

            if (transientRetry) {
                delay(PayjoinDefaults.TRANSIENT_RETRY_DELAY_MS)
            } else if (shouldSleepBeforeNextPoll) {
                delay(PayjoinDefaults.POLL_INTERVAL_MS)
            }
        }
    }

    private sealed class SenderStepResult {
        data object Advanced : SenderStepResult()

        data object Waiting : SenderStepResult()

        data object TransientRetry : SenderStepResult()

        data object Expired : SenderStepResult()

        data class ProposalReceived(val psbtBase64: String) : SenderStepResult()

        data class Failed(val reason: String) : SenderStepResult()
    }

    private suspend fun postSenderOriginal(
        sender: WithReplyKey,
        persister: org.payjoindevkit.JsonSenderSessionPersister,
        relayUrl: String,
        sessionId: String,
    ): SenderStepResult {
        val reqCtx =
            try {
                sender.createV2PostRequest(relayUrl)
            } catch (e: CreateRequestException) {
                val expired = runCatching { e.isExpired() }.getOrDefault(false)
                e.close()
                return if (expired) SenderStepResult.Expired else SenderStepResult.Failed("Invalid Payjoin request")
            }

        return try {
            val httpRes = httpClient.postOhttpRequest(reqCtx.request, useTorForSession(sessionId))
            if (httpRes.statusCode !in 200..299) {
                return SenderStepResult.TransientRetry
            }
            sender.processResponse(httpRes.body, reqCtx.ohttpCtx).use { transition ->
                try {
                    transition.save(persister).use { }
                    SenderStepResult.Advanced
                } catch (e: SenderPersistedException) {
                    val isTransient = e is SenderPersistedException.Transient
                    val detail = describeSenderPersistedException(e, fallback = "Payjoin relay rejected request")
                    e.destroy()
                    if (!isTransient) {
                        SecureLog.w(TAG, "postSenderOriginal failed - $detail", releaseMessage = "Payjoin post failed")
                    }
                    if (isTransient) SenderStepResult.TransientRetry else SenderStepResult.Failed(detail)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SenderStepResult.TransientRetry
        } finally {
            runCatching { reqCtx.ohttpCtx.close() }
        }
    }

    private suspend fun pollSenderProposal(
        sender: PollingForProposal,
        persister: org.payjoindevkit.JsonSenderSessionPersister,
        relayUrl: String,
        sessionId: String,
    ): SenderStepResult {
        val reqCtx =
            try {
                sender.createPollRequest(relayUrl)
            } catch (e: CreateRequestException) {
                val expired = runCatching { e.isExpired() }.getOrDefault(false)
                e.close()
                return if (expired) SenderStepResult.Expired else SenderStepResult.Failed("Invalid Payjoin poll request")
            }

        return try {
            val httpRes = httpClient.postOhttpRequest(reqCtx.request, useTorForSession(sessionId))
            if (httpRes.statusCode !in 200..299) {
                return SenderStepResult.TransientRetry
            }
            sender.processResponse(httpRes.body, reqCtx.ohttpCtx).use { transition ->
                try {
                    val outcome = transition.save(persister)
                    when (outcome) {
                        is PollingForProposalTransitionOutcome.Progress -> {
                            SenderStepResult.ProposalReceived(outcome.psbtBase64)
                        }
                        is PollingForProposalTransitionOutcome.Stasis -> {
                            outcome.destroy()
                            SenderStepResult.Waiting
                        }
                    }
                } catch (e: SenderPersistedException) {
                    val isTransient = e is SenderPersistedException.Transient
                    val detail =
                        describeSenderPersistedException(
                            e,
                            fallback = "Payee returned an invalid Payjoin proposal",
                        )
                    e.destroy()
                    if (isTransient) {
                        SenderStepResult.TransientRetry
                    } else {
                        SecureLog.w(TAG, "pollSenderProposal failed - $detail", releaseMessage = "Payjoin proposal rejected")
                        SenderStepResult.Failed(detail)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SenderStepResult.TransientRetry
        } finally {
            runCatching { reqCtx.ohttpCtx.close() }
        }
    }

    /**
     * A proposal changes the outputs and the fee the sender pays, so it is never
     * signed/broadcast blind: park it in `PROPOSAL_READY_FOR_AUTH` and let the user
     * review the amount and fee before approving (F9).
     */
    private fun handleReceivedSenderProposal(
        walletId: String,
        store: PayjoinSessionStore,
        record: PayjoinSessionStore.StoredSessionRecord,
        proposalPsbtBase64: String,
    ) {
        val proposedFeeSats = bridge.computePsbtFeeSats(proposalPsbtBase64)
        store.upsertSession(
            record.copy(
                status = PayjoinSessionStatus.PROPOSAL_READY_FOR_AUTH,
                proposedFeeSats = proposedFeeSats,
                proposalPsbtBase64 = proposalPsbtBase64,
                errorMessage = null,
            ),
        )
        refreshUiStateForWallet(walletId)
    }

    private fun sessionIdRequiresReauth(sessionId: String): Boolean =
        sessionId !in preAuthorizedSendSessions

    private suspend fun finalizeAndBroadcastSenderProposal(
        walletId: String,
        store: PayjoinSessionStore,
        record: PayjoinSessionStore.StoredSessionRecord,
        proposalPsbtBase64: String,
    ): String {
        val originalPsbt =
            originalPsbtCache[record.sessionId]
                ?: record.originalPsbtBase64
                ?: record.proposalPsbtBase64?.takeIf { it != proposalPsbtBase64 }
                ?: throw IllegalStateException("Original PSBT context unavailable - use fallback broadcast")

        store.upsertSession(
            record.copy(
                status = PayjoinSessionStatus.SIGNING_PROPOSAL,
                proposalPsbtBase64 = proposalPsbtBase64,
            ),
        )
        refreshUiStateForWallet(walletId)

        val broadcast =
            bridge.signAndBroadcastSenderProposal(
                walletId = walletId,
                originalSignedPsbtBase64 = originalPsbt,
                proposalPsbtBase64 = proposalPsbtBase64,
                recipientAddress = record.address,
                recipientAmountSats = (record.amountSats ?: 0L).coerceAtLeast(0L).toULong(),
                disableOutputSubstitution =
                    runCatching { PayjoinUriParser.parse(record.bip21Uri) }
                        .getOrNull()
                        ?.disableOutputSubstitution == true,
                originalFeeSats = record.originalFeeSats,
                feeRateSatPerVb = record.feeRateSatPerVb,
                label = record.label,
            )

        store.upsertSession(
            record.copy(
                status = PayjoinSessionStatus.COMPLETED_PAYJOIN,
                proposedFeeSats = broadcast.totalTxFeeSats ?: bridge.computePsbtFeeSats(proposalPsbtBase64),
                finalTxid = broadcast.txid,
                reservedOutpoints = emptySet(),
                errorMessage = null,
                isClosed = true,
            ),
        )
        preAuthorizedSendSessions.remove(record.sessionId)
        originalPsbtCache.remove(record.sessionId)
        bridge.onReservedOutpointsChanged()
        refreshUiStateForWallet(walletId)
        bridge.onPayjoinSettled(
            walletId = walletId,
            sessionId = record.sessionId,
            txid = broadcast.txid,
            role = PayjoinRole.SENDER,
            usedFallback = false,
            recipientAddress = record.address,
            amountSats = (record.amountSats ?: 0L).coerceAtLeast(0L).toULong(),
            senderFeeSats = broadcast.senderFeeSats,
            totalTxFeeSats = broadcast.totalTxFeeSats,
            label = record.label,
        )
        return broadcast.txid
    }

    private fun launchReceiverWorker(
        walletId: String,
        sessionId: String,
    ) {
        val jobKey = "$walletId:$sessionId"
        sessionJobs[jobKey]?.let { existing ->
            if (existing.isActive) return
        }
        val job =
            scope.launch {
                try {
                    driveReceiverSessionLoop(walletId, sessionId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SecureLog.w(TAG, "Payjoin receiver worker stopped - ${e.message}", e, releaseMessage = "Payjoin receiver stopped")
                } finally {
                    sessionJobs.remove(jobKey)
                    sessionTransportTor.remove(sessionId)
                    substituteScriptCache.remove(sessionId)
                    // Spend authorization never outlives the worker that used it: a paused
                    // receive must be confirmed again after a lock or wallet switch (F10).
                    receiverAuthorizedSessions.remove(sessionId)
                    if (bridge.activeWalletId() == walletId) {
                        refreshUiStateForWallet(walletId)
                    }
                    syncKeepAliveState()
                }
            }
        sessionJobs[jobKey] = job
        syncKeepAliveState()
    }

    private suspend fun driveReceiverSessionLoop(
        walletId: String,
        sessionId: String,
    ) {
        val store = storeForWallet(walletId)
        val persister = store.receiverPersister(sessionId)

        while (scope.isActive && bridge.isWalletUnlockedAndReady(walletId)) {
            val record = store.getSession(sessionId) ?: return
            if (record.isClosed || record.status.isTerminal) return
            if (record.expiresAtMs != null && System.currentTimeMillis() >= record.expiresAtMs) {
                val hadReserved = record.reservedOutpoints.isNotEmpty()
                store.upsertSession(
                    record.copy(
                        status = PayjoinSessionStatus.EXPIRED,
                        reservedOutpoints = emptySet(),
                    ),
                )
                receiverAuthPausedSessions.remove(sessionId)
                if (hadReserved) {
                    bridge.onReservedOutpointsChanged()
                }
                refreshUiStateForWallet(walletId)
                return
            }

            val replay =
                try {
                    replayReceiverEventLog(persister)
                } catch (e: ReceiverReplayException) {
                    val expired = runCatching { e.isExpired() }.getOrDefault(false)
                    e.close()
                    val hadReserved = record.reservedOutpoints.isNotEmpty()
                    store.upsertSession(
                        record.copy(
                            status = if (expired) PayjoinSessionStatus.EXPIRED else PayjoinSessionStatus.FAILED,
                            reservedOutpoints = emptySet(),
                            errorMessage = if (expired) null else "Failed to replay Payjoin receive session",
                        ),
                    )
                    if (hadReserved) {
                        bridge.onReservedOutpointsChanged()
                    }
                    refreshUiStateForWallet(walletId)
                    return
                }

            var waitBeforeNextPoll = false
            var transientRetry = false
            var monitorWait = false

            replay.use { result ->
                val state = result.state()
                try {
                    when (state) {
                        is ReceiveSession.Initialized -> {
                            val relay = chooseOhttpRelay(record.bip21Uri, preferred = record.ohttpRelay)
                            when (pollReceiverMailbox(state.inner, persister, relay, sessionId)) {
                                ReceiverStepResult.Advanced -> {
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.PROCESSING_ORIGINAL,
                                            ohttpRelay = relay,
                                            errorMessage = null,
                                        ),
                                    )
                                    refreshUiStateForWallet(walletId)
                                }
                                ReceiverStepResult.Waiting -> waitBeforeNextPoll = true
                                ReceiverStepResult.TransientRetry -> {
                                    store.upsertSession(
                                        record.copy(ohttpRelay = rotateOhttpRelay(record.bip21Uri, relay)),
                                    )
                                    transientRetry = true
                                }
                                ReceiverStepResult.Expired -> {
                                    val hadReserved = record.reservedOutpoints.isNotEmpty()
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.EXPIRED,
                                            reservedOutpoints = emptySet(),
                                        ),
                                    )
                                    if (hadReserved) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                is ReceiverStepResult.Failed -> {
                                    val hadReserved = record.reservedOutpoints.isNotEmpty()
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.FAILED,
                                            reservedOutpoints = emptySet(),
                                            errorMessage = "Payjoin receive error",
                                        ),
                                    )
                                    if (hadReserved) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.UncheckedOriginalPayload -> {
                            when (val step = stepAssumeInteractive(state.inner, persister)) {
                                ReceiverStepOutcome.Advanced -> Unit
                                ReceiverStepOutcome.TransientRetry -> transientRetry = true
                                ReceiverStepOutcome.RequiresAuth -> transientRetry = true
                                is ReceiverStepOutcome.Fatal -> {
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.MaybeInputsOwned -> {
                            when (val step = stepCheckInputsNotOwned(walletId, state.inner, persister)) {
                                is ReceiverChecklistOutcome.Advanced -> Unit
                                is ReceiverChecklistOutcome.TransientRetry -> transientRetry = true
                                is ReceiverChecklistOutcome.ReplyableFailure -> {
                                    // Terminal: replaying the unchanged event log would re-run the
                                    // same failing checklist forever with no delay (F3).
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.MaybeInputsSeen -> {
                            when (val step = stepCheckInputsNotSeen(store, record.sessionId, state.inner, persister)) {
                                is ReceiverChecklistOutcome.Advanced -> Unit
                                is ReceiverChecklistOutcome.TransientRetry -> transientRetry = true
                                is ReceiverChecklistOutcome.ReplyableFailure -> {
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.OutputsUnknown -> {
                            when (val step = stepIdentifyOutputs(walletId, state.inner, persister)) {
                                is ReceiverChecklistOutcome.Advanced -> Unit
                                is ReceiverChecklistOutcome.TransientRetry -> transientRetry = true
                                is ReceiverChecklistOutcome.ReplyableFailure -> {
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.WantsOutputs -> {
                            when (val step = stepCommitOutputs(walletId, record.sessionId, state.inner, persister)) {
                                ReceiverStepOutcome.Advanced -> Unit
                                ReceiverStepOutcome.TransientRetry -> transientRetry = true
                                ReceiverStepOutcome.RequiresAuth -> transientRetry = true
                                is ReceiverStepOutcome.Fatal -> {
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.WantsInputs -> {
                            when (val step = stepContributeInputs(walletId, store, record, state.inner, persister)) {
                                ReceiverStepOutcome.Advanced -> Unit
                                ReceiverStepOutcome.TransientRetry -> transientRetry = true
                                ReceiverStepOutcome.RequiresAuth -> transientRetry = true
                                is ReceiverStepOutcome.Fatal -> {
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.WantsFeeRange -> {
                            when (val feeRes = stepApplyFeeRange(state.inner, persister)) {
                                FeeRangeOutcome.Advanced -> Unit
                                FeeRangeOutcome.TransientRetry -> transientRetry = true
                                is FeeRangeOutcome.Fatal -> {
                                    failReceiverSession(walletId, store, record, persister, feeRes.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.ProvisionalProposal -> {
                            when (val step = stepFinalizeProposal(walletId, record, state.inner, persister)) {
                                ReceiverStepOutcome.Advanced -> Unit
                                ReceiverStepOutcome.TransientRetry -> transientRetry = true
                                ReceiverStepOutcome.RequiresAuth -> {
                                    // Park the receive until the user confirms; do not spin the
                                    // event log or auto-sign without spend auth (F10).
                                    receiverAuthPausedSessions.add(record.sessionId)
                                    store.upsertSession(record)
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                is ReceiverStepOutcome.Fatal -> {
                                    failReceiverSession(walletId, store, record, persister, step.reason)
                                    return
                                }
                            }
                        }

                        is ReceiveSession.PayjoinProposal -> {
                            val relay = chooseOhttpRelay(record.bip21Uri, preferred = record.ohttpRelay)
                            when (val sendRes = postReceiverProposal(state.inner, persister, relay, sessionId)) {
                                ReceiverStepResult.Advanced -> {
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.PROPOSAL_SENT,
                                            errorMessage = null,
                                        ),
                                    )
                                    refreshUiStateForWallet(walletId)
                                }
                                ReceiverStepResult.TransientRetry -> {
                                    store.upsertSession(
                                        record.copy(ohttpRelay = rotateOhttpRelay(record.bip21Uri, relay)),
                                    )
                                    transientRetry = true
                                }
                                ReceiverStepResult.Expired -> {
                                    val hadReserved = record.reservedOutpoints.isNotEmpty()
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.EXPIRED,
                                            reservedOutpoints = emptySet(),
                                        ),
                                    )
                                    if (hadReserved) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                is ReceiverStepResult.Failed -> {
                                    val hadReserved = record.reservedOutpoints.isNotEmpty()
                                    store.upsertSession(
                                        record.copy(
                                            status = PayjoinSessionStatus.FAILED,
                                            reservedOutpoints = emptySet(),
                                            errorMessage = sendRes.reason,
                                        ),
                                    )
                                    if (hadReserved) {
                                        bridge.onReservedOutpointsChanged()
                                    }
                                    refreshUiStateForWallet(walletId)
                                    return
                                }
                                ReceiverStepResult.Waiting -> waitBeforeNextPoll = true
                            }
                        }

                        is ReceiveSession.HasReplyableError -> {
                            val relay = chooseOhttpRelay(record.bip21Uri, preferred = record.ohttpRelay)
                            postReceiverErrorReply(state.inner, persister, relay, record.sessionId)
                            failReceiverSession(
                                walletId,
                                store,
                                record,
                                persister,
                                record.errorMessage ?: "Rejected invalid sender Payjoin payload",
                            )
                            return
                        }

                        is ReceiveSession.Monitor -> {
                            // Settlement is driven via classifyReceiverTx when Electrum syncs
                            // new txs. Keep looping slowly so the expiry check at the top of
                            // the loop still runs - returning here pinned a dead QR and its
                            // reservation for the whole process lifetime (F11).
                            if (record.status != PayjoinSessionStatus.PROPOSAL_SENT) {
                                store.upsertSession(record.copy(status = PayjoinSessionStatus.PROPOSAL_SENT))
                                refreshUiStateForWallet(walletId)
                            }
                            monitorWait = true
                        }

                        is ReceiveSession.ReceiverPendingFallback,
                        is ReceiveSession.Closed,
                        -> return
                    }
                } finally {
                    state.destroy()
                }
            }

            if (transientRetry) {
                delay(PayjoinDefaults.TRANSIENT_RETRY_DELAY_MS)
            } else if (monitorWait) {
                delay(MONITOR_POLL_INTERVAL_MS)
            } else if (waitBeforeNextPoll) {
                delay(PayjoinDefaults.POLL_INTERVAL_MS)
            }
        }
    }

    private sealed class ReceiverStepResult {
        data object Advanced : ReceiverStepResult()

        data object Waiting : ReceiverStepResult()

        data object TransientRetry : ReceiverStepResult()

        data object Expired : ReceiverStepResult()

        data class Failed(val reason: String) : ReceiverStepResult()
    }

    private suspend fun pollReceiverMailbox(
        initialized: Initialized,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
        relayUrl: String,
        sessionId: String,
    ): ReceiverStepResult {
        val reqRes =
            try {
                initialized.createPollRequest(relayUrl)
            } catch (e: ReceiverCreateRequestException) {
                val expired = runCatching { e.isExpired() }.getOrDefault(false)
                e.close()
                return if (expired) ReceiverStepResult.Expired else ReceiverStepResult.Failed("Invalid poll request")
            }

        return try {
            val httpRes = httpClient.postOhttpRequest(reqRes.request, useTorForSession(sessionId))
            if (httpRes.statusCode !in 200..299) {
                return ReceiverStepResult.TransientRetry
            }
            initialized.processResponse(httpRes.body, reqRes.clientResponse).use { transition ->
                try {
                    val outcome = transition.save(persister)
                    when (outcome) {
                        is InitializedTransitionOutcome.Progress -> {
                            outcome.inner.close()
                            ReceiverStepResult.Advanced
                        }
                        is InitializedTransitionOutcome.Stasis -> {
                            outcome.destroy()
                            ReceiverStepResult.Waiting
                        }
                    }
                } catch (e: ReceiverPersistedException) {
                    val isTransient = e is ReceiverPersistedException.Transient
                    val detail = describeReceiverPersistedException(e, fallback = "Protocol error")
                    e.destroy()
                    if (!isTransient) {
                        SecureLog.w(TAG, "pollReceiverMailbox failed - $detail", releaseMessage = "Payjoin receive poll failed")
                    }
                    if (isTransient) ReceiverStepResult.TransientRetry else ReceiverStepResult.Failed(detail)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ReceiverStepResult.TransientRetry
        } finally {
            runCatching { reqRes.clientResponse.close() }
        }
    }

    private sealed class FeeRangeOutcome {
        data object Advanced : FeeRangeOutcome()

        data object TransientRetry : FeeRangeOutcome()

        data class Fatal(val reason: String) : FeeRangeOutcome()
    }

    private sealed class ReceiverChecklistOutcome {
        data object Advanced : ReceiverChecklistOutcome()

        data object TransientRetry : ReceiverChecklistOutcome()

        data class ReplyableFailure(val reason: String) : ReceiverChecklistOutcome()
    }

    private sealed class ReceiverStepOutcome {
        data object Advanced : ReceiverStepOutcome()

        data object TransientRetry : ReceiverStepOutcome()

        data object RequiresAuth : ReceiverStepOutcome()

        data class Fatal(val reason: String) : ReceiverStepOutcome()
    }

    /**
     * Ends a receiver session that cannot make progress. Uses the FFI cancel/close so the
     * payer is told the session ended, then releases the reservations (F3).
     */
    private fun failReceiverSession(
        walletId: String,
        store: PayjoinSessionStore,
        record: PayjoinSessionStore.StoredSessionRecord,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
        reason: String,
    ) {
        if (!bridge.isWalletUnlockedAndReady(walletId) || bridge.activeWalletId() != walletId) {
            // Wallet locked/switched mid-step: pause, never convert that into a terminal
            // failure. The worker restarts from the same state on the next unlock (F4).
            SecureLog.w(TAG, "Payjoin receive paused - wallet not ready", releaseMessage = "Payjoin receive paused")
            return
        }
        runCatching { extractReceiverFallbackAndCancel(persister) }
        val hadReserved = record.reservedOutpoints.isNotEmpty()
        store.upsertSession(
            record.copy(
                status = PayjoinSessionStatus.FAILED,
                reservedOutpoints = emptySet(),
                errorMessage = reason,
            ),
        )
        receiverAuthorizedSessions.remove(record.sessionId)
        receiverAuthPausedSessions.remove(record.sessionId)
        substituteScriptCache.remove(record.sessionId)
        if (hadReserved) {
            bridge.onReservedOutpointsChanged()
        }
        refreshUiStateForWallet(walletId)
    }

    private fun stepAssumeInteractive(
        unchecked: UncheckedOriginalPayload,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverStepOutcome =
        try {
            // Privacy invariant (#2080): never send the sender's Original PSBT to a
            // third-party Electrum server for broadcast suitability testing.
            unchecked.assumeInteractiveReceiver().use { transition ->
                transition.save(persister).use { }
            }
            ReceiverStepOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Original payload error")
            e.destroy()
            if (isTransient) {
                ReceiverStepOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepAssumeInteractive failed - $detail", releaseMessage = "Payjoin original payload rejected")
                ReceiverStepOutcome.Fatal(detail)
            }
        } catch (e: Exception) {
            SecureLog.w(TAG, "stepAssumeInteractive exception - ${e.message}", e, releaseMessage = "Payjoin step error")
            ReceiverStepOutcome.Fatal(e.message?.ifBlank { null } ?: "Original payload error")
        }

    private fun stepCheckInputsNotOwned(
        walletId: String,
        maybeOwned: MaybeInputsOwned,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverChecklistOutcome {
        val checklist = maybeOwned.inputsOwnedChecklist()
        val marked = ArrayList<org.payjoindevkit.MarkedInputOwnedChecklistItem>(checklist.size)
        return try {
            for (item in checklist) {
                val outpoint = item.value()
                val owned = bridge.isMyOutpoint(walletId, outpoint.txid, outpoint.vout)
                marked.add(item.mark(owned))
            }
            maybeOwned.applyInputsOwnedChecklist(marked).use { transition ->
                transition.save(persister).use { }
            }
            ReceiverChecklistOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Sender PSBT attempted to spend receiver input")
            e.destroy()
            if (isTransient) {
                ReceiverChecklistOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepCheckInputsNotOwned rejected - $detail", releaseMessage = "Payjoin input ownership check failed")
                ReceiverChecklistOutcome.ReplyableFailure(detail)
            }
        } finally {
            marked.forEach { runCatching { it.close() } }
            checklist.forEach { runCatching { it.close() } }
        }
    }

    private fun stepCheckInputsNotSeen(
        store: PayjoinSessionStore,
        sessionId: String,
        maybeSeen: MaybeInputsSeen,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverChecklistOutcome {
        val checklist = maybeSeen.inputsSeenChecklist()
        val marked = ArrayList<org.payjoindevkit.MarkedInputSeenChecklistItem>(checklist.size)
        val outpoints = ArrayList<String>(checklist.size)
        return try {
            for (item in checklist) {
                val op = item.value()
                val ref = "${op.txid}:${op.vout}"
                outpoints.add(ref)
                val seen = store.isInputSeenInOtherSession(ref, sessionId)
                marked.add(item.mark(seen))
            }
            maybeSeen.applyInputsSeenChecklist(marked).use { transition ->
                transition.save(persister).use { }
            }
            store.markInputsSeen(outpoints, sessionId)
            ReceiverChecklistOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Sender input already seen in prior Payjoin")
            e.destroy()
            if (isTransient) {
                ReceiverChecklistOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepCheckInputsNotSeen rejected - $detail", releaseMessage = "Payjoin seen-input check failed")
                ReceiverChecklistOutcome.ReplyableFailure(detail)
            }
        } finally {
            marked.forEach { runCatching { it.close() } }
            checklist.forEach { runCatching { it.close() } }
        }
    }

    private fun stepIdentifyOutputs(
        walletId: String,
        outputsUnknown: OutputsUnknown,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverChecklistOutcome {
        val checklist = outputsUnknown.outputsOwnedChecklist()
        val marked = ArrayList<org.payjoindevkit.MarkedOutputOwnedChecklistItem>(checklist.size)
        return try {
            for (item in checklist) {
                val owned = bridge.isMyScript(walletId, item.value())
                marked.add(item.mark(owned))
            }
            outputsUnknown.applyOutputsOwnedChecklist(marked).use { transition ->
                transition.save(persister).use { }
            }
            ReceiverChecklistOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Sender PSBT does not pay receiver wallet")
            e.destroy()
            if (isTransient) {
                ReceiverChecklistOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepIdentifyOutputs rejected - $detail", releaseMessage = "Payjoin output check failed")
                ReceiverChecklistOutcome.ReplyableFailure(detail)
            }
        } finally {
            marked.forEach { runCatching { it.close() } }
            checklist.forEach { runCatching { it.close() } }
        }
    }

    private fun stepCommitOutputs(
        walletId: String,
        sessionId: String,
        wantsOutputs: WantsOutputs,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverStepOutcome {
        val substituted =
            if (wantsOutputs.outputSubstitution() == OutputSubstitution.ENABLED) {
                // Reuse the script chosen on an earlier attempt: a transient persist
                // failure must not reveal another internal address per retry (F3).
                val script =
                    substituteScriptCache[sessionId]
                        ?: bridge.freshSubstituteScript(walletId)?.also {
                            substituteScriptCache[sessionId] = it
                        }
                script?.let { bytes ->
                    try {
                        wantsOutputs.substituteReceiverScript(bytes)
                    } catch (e: Exception) {
                        if (e is org.payjoindevkit.Disposable) e.destroy()
                        null
                    }
                }
            } else {
                null
            }
        return try {
            val target = substituted ?: wantsOutputs
            target.commitOutputs().use { transition ->
                transition.save(persister).use { }
            }
            ReceiverStepOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Invalid Payjoin receiver outputs")
            e.destroy()
            if (isTransient) {
                ReceiverStepOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepCommitOutputs failed - $detail", releaseMessage = "Payjoin commit outputs failed")
                ReceiverStepOutcome.Fatal(detail)
            }
        } catch (e: Exception) {
            val detail = e.message?.ifBlank { null } ?: "Invalid Payjoin receiver outputs"
            if (e is org.payjoindevkit.Disposable) e.destroy()
            SecureLog.w(TAG, "stepCommitOutputs exception - $detail", e, releaseMessage = "Payjoin commit outputs failed")
            ReceiverStepOutcome.Fatal(detail)
        } finally {
            substituted?.close()
        }
    }

    private fun stepContributeInputs(
        walletId: String,
        store: PayjoinSessionStore,
        record: PayjoinSessionStore.StoredSessionRecord,
        wantsInputs: WantsInputs,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverStepOutcome {
        val candidates = bridge.listReceiverCandidateInputs(walletId, store.getAllReservedOutpoints())
        if (candidates.isEmpty()) {
            return if (bridge.isWalletUnlockedAndReady(walletId)) {
                ReceiverStepOutcome.Fatal("No compatible spendable UTXO for Payjoin contribution")
            } else {
                ReceiverStepOutcome.TransientRetry
            }
        }
        var chosen: InputPair? = null
        return try {
            chosen =
                try {
                    wantsInputs.tryPreservingPrivacy(candidates)
                } catch (e: org.payjoindevkit.CoinSelectionException) {
                    e.close()
                    // Fall back to first candidate when UIH heuristic has no ideal match
                    val first = candidates.first()
                    InputPair(org.payjoindevkit.UniffiWithHandle, first.uniffiCloneHandle())
                }
            val op = chosen.outpoint()
            val outpointRef = "${op.txid}:${op.vout}"
            wantsInputs.contributeInputs(listOf(chosen)).use { updated ->
                updated.commitInputs().use { transition ->
                    transition.save(persister).use { }
                }
            }
            store.upsertSession(
                record.copy(
                    reservedOutpoints = record.reservedOutpoints + outpointRef,
                ),
            )
            bridge.onReservedOutpointsChanged()
            ReceiverStepOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Failed to contribute receiver UTXO")
            e.destroy()
            if (isTransient) {
                ReceiverStepOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepContributeInputs failed - $detail", releaseMessage = "Payjoin input contribution failed")
                ReceiverStepOutcome.Fatal(detail)
            }
        } catch (e: Exception) {
            val detail = e.message?.ifBlank { null } ?: "Failed to contribute receiver UTXO"
            if (e is org.payjoindevkit.Disposable) e.destroy()
            SecureLog.w(TAG, "stepContributeInputs exception - $detail", e, releaseMessage = "Payjoin input contribution failed")
            ReceiverStepOutcome.Fatal(detail)
        } finally {
            runCatching { chosen?.close() }
            candidates.forEach { runCatching { it.close() } }
        }
    }

    private fun stepApplyFeeRange(
        wantsFeeRange: WantsFeeRange,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): FeeRangeOutcome =
        try {
            wantsFeeRange.applyFeeRange(
                null,
                PayjoinDefaults.DEFAULT_RECEIVER_MAX_FEE_RATE_SAT_PER_VB,
            ).use { transition ->
                transition.save(persister).use { }
            }
            FeeRangeOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val detail = describeReceiverPersistedException(e, fallback = "Sender fee rate exceeds Payjoin limit")
            val isStorageTransient =
                e is ReceiverPersistedException.Transient &&
                    e.v1 is ReceiverException.Implementation
            e.destroy()
            if (isStorageTransient) {
                FeeRangeOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepApplyFeeRange failed - $detail", releaseMessage = "Payjoin fee negotiation failed")
                FeeRangeOutcome.Fatal(detail)
            }
        } catch (e: Exception) {
            val detail = e.message?.ifBlank { null } ?: "Sender fee rate exceeds Payjoin limit"
            if (e is org.payjoindevkit.Disposable) e.destroy()
            SecureLog.w(TAG, "stepApplyFeeRange exception - $detail", e, releaseMessage = "Payjoin fee negotiation failed")
            FeeRangeOutcome.Fatal(detail)
        }

    private fun stepFinalizeProposal(
        walletId: String,
        record: PayjoinSessionStore.StoredSessionRecord,
        provisional: ProvisionalProposal,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ReceiverStepOutcome {
        if (bridge.requiresSpendAuth() && record.sessionId !in receiverAuthorizedSessions) {
            // Never co-sign a receive in the background once the user's confirmation has
            // expired (lock, wallet switch, or a process restart) (F10).
            return ReceiverStepOutcome.RequiresAuth
        }
        return try {
            val unsignedPsbt = provisional.psbtToSign()
            val signedPsbt =
                bridge.signReceiverProposalPsbt(
                    walletId = walletId,
                    psbtBase64 = unsignedPsbt,
                    contributedOutpoints = record.reservedOutpoints,
                )
            provisional.finalizeSignedProposal(signedPsbt).use { transition ->
                transition.save(persister).use { }
            }
            ReceiverStepOutcome.Advanced
        } catch (e: ReceiverPersistedException) {
            val isTransient = e is ReceiverPersistedException.Transient
            val detail = describeReceiverPersistedException(e, fallback = "Failed to sign receiver Payjoin input")
            e.destroy()
            if (isTransient) {
                ReceiverStepOutcome.TransientRetry
            } else {
                SecureLog.w(TAG, "stepFinalizeProposal failed - $detail", releaseMessage = "Payjoin finalize failed")
                ReceiverStepOutcome.Fatal(detail)
            }
        } catch (e: Exception) {
            val detail = e.message?.ifBlank { null } ?: "Failed to sign receiver Payjoin input"
            if (e is org.payjoindevkit.Disposable) e.destroy()
            SecureLog.w(TAG, "stepFinalizeProposal exception - $detail", e, releaseMessage = "Payjoin finalize failed")
            if (!bridge.isWalletUnlockedAndReady(walletId)) {
                ReceiverStepOutcome.TransientRetry
            } else {
                ReceiverStepOutcome.Fatal(detail)
            }
        }
    }

    private suspend fun postReceiverProposal(
        proposal: PayjoinProposal,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
        relayUrl: String,
        sessionId: String,
    ): ReceiverStepResult {
        val reqRes =
            try {
                proposal.createPostRequest(relayUrl)
            } catch (e: ReceiverCreateRequestException) {
                val expired = runCatching { e.isExpired() }.getOrDefault(false)
                e.close()
                return if (expired) ReceiverStepResult.Expired else ReceiverStepResult.Failed("Invalid proposal request")
            }

        return try {
            val httpRes = httpClient.postOhttpRequest(reqRes.request, useTorForSession(sessionId))
            if (httpRes.statusCode !in 200..299) {
                return ReceiverStepResult.TransientRetry
            }
            proposal.processResponse(httpRes.body, reqRes.clientResponse).use { transition ->
                try {
                    transition.save(persister).use { }
                    ReceiverStepResult.Advanced
                } catch (e: ReceiverPersistedException) {
                    val isTransient = e is ReceiverPersistedException.Transient
                    val detail = describeReceiverPersistedException(e, fallback = "Failed to deliver Payjoin proposal")
                    e.destroy()
                    if (!isTransient) {
                        SecureLog.w(TAG, "postReceiverProposal failed - $detail", releaseMessage = "Payjoin proposal post failed")
                    }
                    if (isTransient) {
                        ReceiverStepResult.TransientRetry
                    } else {
                        ReceiverStepResult.Failed(detail)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ReceiverStepResult.TransientRetry
        } finally {
            runCatching { reqRes.clientResponse.close() }
        }
    }

    private suspend fun postReceiverErrorReply(
        replyable: HasReplyableError,
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
        relayUrl: String,
        sessionId: String,
    ) {
        val reqRes = runCatching { replyable.createErrorRequest(relayUrl) }.getOrNull()
        if (reqRes == null) {
            runCatching {
                replyable.cancel().use { cancelTx ->
                    cancelTx.save(persister)?.use { pending ->
                        pending.closeSession().use { it.save(persister) }
                    }
                }
            }
            return
        }
        try {
            val httpRes = httpClient.postOhttpRequest(reqRes.request, useTorForSession(sessionId))
            replyable.processErrorResponse(httpRes.body, reqRes.clientResponse).use { transition ->
                transition.save(persister)
            }
        } catch (_: Exception) {
            runCatching {
                replyable.cancel().use { cancelTx ->
                    cancelTx.save(persister)?.use { pending ->
                        pending.closeSession().use { it.save(persister) }
                    }
                }
            }
        } finally {
            runCatching { reqRes.clientResponse.close() }
        }
    }

    private suspend fun cancelReceiverSessionInternal(
        walletId: String,
        store: PayjoinSessionStore,
        record: PayjoinSessionStore.StoredSessionRecord,
    ) {
        // Join before replaying/cancelling the event log so a worker inside an HTTP
        // step cannot interleave its FFI transition with ours (F5).
        cancelSessionJobAndJoin(walletId, record.sessionId)
        val persister = store.receiverPersister(record.sessionId)
        runCatching { extractReceiverFallbackAndCancel(persister) }
        store.upsertSession(
            record.copy(
                status = PayjoinSessionStatus.CANCELLED,
                reservedOutpoints = emptySet(),
                isClosed = true,
            ),
        )
        receiverAuthorizedSessions.remove(record.sessionId)
        receiverAuthPausedSessions.remove(record.sessionId)
        substituteScriptCache.remove(record.sessionId)
    }

    private fun extractSenderFallbackAndCancel(
        persister: org.payjoindevkit.JsonSenderSessionPersister,
    ): ByteArray {
        val replay = replaySenderEventLog(persister)
        return replay.use { res ->
            val historyBytes = res.sessionHistory().use { it.fallbackTx() }
            val state = res.state()
            try {
                when (state) {
                    is SendSession.WithReplyKey -> {
                        state.inner.cancel().use { cancelTx ->
                            cancelTx.save(persister).use { pending ->
                                val bytes = pending.fallbackTx()
                                pending.closeSession().use { it.save(persister) }
                                bytes
                            }
                        }
                    }
                    is SendSession.PollingForProposal -> {
                        state.inner.cancel().use { cancelTx ->
                            cancelTx.save(persister).use { pending ->
                                val bytes = pending.fallbackTx()
                                pending.closeSession().use { it.save(persister) }
                                bytes
                            }
                        }
                    }
                    is SendSession.SenderPendingFallback -> {
                        val bytes = state.inner.fallbackTx()
                        state.inner.closeSession().use { it.save(persister) }
                        bytes
                    }
                    is SendSession.Closed -> historyBytes
                }
            } finally {
                state.destroy()
            }
        }
    }

    private fun extractReceiverFallbackAndCancel(
        persister: org.payjoindevkit.JsonReceiverSessionPersister,
    ): ByteArray? {
        val replay =
            try {
                replayReceiverEventLog(persister)
            } catch (e: ReceiverReplayException) {
                e.close()
                return null
            }
        return replay.use { res ->
            val historyFallback = res.sessionHistory().use { it.fallbackTx() }
            val state = res.state()
            try {
                val pending =
                    when (state) {
                        is ReceiveSession.Initialized -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.UncheckedOriginalPayload -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.MaybeInputsOwned -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.MaybeInputsSeen -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.OutputsUnknown -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.WantsOutputs -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.WantsInputs -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.WantsFeeRange -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.ProvisionalProposal -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.PayjoinProposal -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.Monitor -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.HasReplyableError -> {
                            state.inner.cancel().use { it.save(persister) }
                        }
                        is ReceiveSession.ReceiverPendingFallback -> state.inner
                        is ReceiveSession.Closed -> null
                    }
                if (pending != null) {
                    try {
                        val txBytes = pending.fallbackTx()
                        pending.closeSession().use { it.save(persister) }
                        txBytes
                    } finally {
                        if (state !is ReceiveSession.ReceiverPendingFallback) {
                            pending.close()
                        }
                    }
                } else {
                    historyFallback
                }
            } finally {
                state.destroy()
            }
        }
    }

    /**
     * Cancels a worker and waits (bounded) for it to leave any in-flight FFI/HTTP call
     * before the caller replays or mutates the same event log (F5). Returns false when
     * the worker is still inside a non-cancellable network read.
     */
    private suspend fun cancelSessionJobAndJoin(
        walletId: String,
        sessionId: String,
    ): Boolean {
        val job = sessionJobs.remove("$walletId:$sessionId")
        if (job != null) {
            job.cancel()
            val joined = withTimeoutOrNull(SESSION_JOB_JOIN_TIMEOUT_MS) { job.join() } != null
            if (!joined) {
                // Put the job back so a later cancel still targets it, and refuse to race it.
                sessionJobs["$walletId:$sessionId"] = job
                syncKeepAliveState()
                return false
            }
        }
        sessionTransportTor.remove(sessionId)
        substituteScriptCache.remove(sessionId)
        syncKeepAliveState()
        return true
    }

    private fun bindSessionTransport(sessionId: String) {
        sessionTransportTor[sessionId] = bridge.useTorForPayjoin()
        syncKeepAliveState()
    }

    private fun useTorForSession(sessionId: String): Boolean =
        sessionTransportTor[sessionId] ?: bridge.useTorForPayjoin()

    /**
     * Sender sessions are validated by the FFI against the URI's EX1. Our stored deadline
     * starts as a placeholder, so it may only be extended - never enforced - while the
     * session is still live. Null means the local hard ceiling was reached.
     */
    private fun extendedSenderExpiry(
        record: PayjoinSessionStore.StoredSessionRecord,
        nowMs: Long,
    ): Long? {
        val hardDeadline = record.createdAtMs + SENDER_MAX_SESSION_LIFETIME_MS
        if (nowMs >= hardDeadline) return null
        return minOf(hardDeadline, nowMs + SENDER_EXPIRY_EXTENSION_MS)
    }

    /**
     * Re-authorizes receiver signing after a spend-auth pause and restarts the worker (F10).
     */
    suspend fun authorizeReceiverSession(sessionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val walletId =
                bridge.activeWalletId()
                    ?: return@withContext Result.failure(IllegalStateException("No active wallet"))
            if (!bridge.isWalletUnlockedAndReady(walletId)) {
                return@withContext Result.failure(IllegalStateException("Wallet is locked"))
            }
            val store = storeForWallet(walletId)
            val record =
                store.getSession(sessionId)
                    ?: return@withContext Result.failure(IllegalStateException("Payjoin session not found"))
            if (record.isClosed || record.status.isTerminal) {
                return@withContext Result.failure(IllegalStateException("Payjoin session already finished"))
            }
            if (record.role != PayjoinRole.RECEIVER) {
                return@withContext Result.failure(IllegalStateException("Not a Payjoin receive session"))
            }
            receiverAuthorizedSessions.add(sessionId)
            receiverAuthPausedSessions.remove(sessionId)
            bindSessionTransport(sessionId)
            store.upsertSession(record.copy(errorMessage = null))
            launchReceiverWorker(walletId, sessionId)
            refreshUiStateForWallet(walletId)
            Result.success(Unit)
        }

    private fun chooseOhttpRelay(
        directoryOrUri: String,
        preferred: String? = null,
    ): String {
        val dirEndpoint = extractDirectoryEndpoint(directoryOrUri)
        val configured = bridge.configuredOhttpRelays()
        if (preferred != null &&
            configured.contains(preferred) &&
            PayjoinEndpointValidator.isRelayDistinctFromDirectory(preferred, dirEndpoint)
        ) {
            return preferred
        }
        val distinct =
            configured.filter {
                PayjoinEndpointValidator.isRelayDistinctFromDirectory(it, dirEndpoint)
            }
        return (distinct.ifEmpty { configured }).random()
    }

    private fun rotateOhttpRelay(
        directoryOrUri: String,
        failedRelay: String,
    ): String {
        val dirEndpoint = extractDirectoryEndpoint(directoryOrUri)
        val configured = bridge.configuredOhttpRelays()
        val distinctAlternatives =
            configured.filter {
                it != failedRelay &&
                    PayjoinEndpointValidator.isRelayDistinctFromDirectory(it, dirEndpoint)
            }
        if (distinctAlternatives.isNotEmpty()) {
            return distinctAlternatives.random()
        }
        return chooseOhttpRelay(directoryOrUri)
    }

    private fun extractDirectoryEndpoint(directoryOrUri: String): String =
        if (directoryOrUri.startsWith("bitcoin:", ignoreCase = true)) {
            runCatching { PayjoinUriParser.parse(directoryOrUri) }.getOrNull()
                ?.pjEndpoint
                ?.substringBefore('#')
                ?: directoryOrUri
        } else {
            directoryOrUri.substringBefore('#')
        }

    private fun refreshUiStateForWallet(walletId: String) {
        if (bridge.activeWalletId() != walletId) return
        val dbFile = PayjoinSessionStore.dbFileForWallet(bridge.filesDir(), walletId)
        if (!stores.containsKey(walletId) && !dbFile.exists()) {
            _uiState.value = _uiState.value.copy(activeSenderSession = null, activeReceiverSession = null)
            syncKeepAliveState()
            return
        }
        val store = storeForWallet(walletId)
        val openSendList = store.listOpenSessions(PayjoinRole.SENDER)
        val openSendRecord =
            openSendList.firstOrNull { !it.status.isTerminal || it.finalTxid == null }
                ?: openSendList.firstOrNull()
        val openSend = openSendRecord?.toSenderSummary()

        val openRecvList = store.listOpenSessions(PayjoinRole.RECEIVER)
        val openRecvRecord =
            openRecvList.firstOrNull { !it.status.isTerminal }
                ?: openRecvList.firstOrNull()
        val recvFallbackAvailable =
            openRecvRecord?.let { rec ->
                runCatching {
                    replayReceiverEventLog(store.receiverPersister(rec.sessionId)).use { replay ->
                        replay.sessionHistory().use { it.fallbackTx() != null }
                    }
                }.getOrDefault(false)
            } ?: false
        val openRecv = openRecvRecord?.toReceiverSummary(fallbackAvailable = recvFallbackAvailable)

        _uiState.value =
            _uiState.value.copy(
                activeSenderSession = openSend ?: _uiState.value.activeSenderSession?.takeIf { it.status.isTerminal && it.walletId == walletId },
                activeReceiverSession = openRecv ?: _uiState.value.activeReceiverSession?.takeIf { it.status.isTerminal && it.walletId == walletId },
            )
        syncKeepAliveState()
    }

    private fun syncKeepAliveState() {
        val activeJobs = sessionJobs.values.any { it.isActive }
        ConnectivityKeepAlivePolicy.updatePayjoinState(
            context = bridge.appContext(),
            active = activeJobs,
            usesTor = activeJobs && (sessionTransportTor.values.any { it } || bridge.useTorForPayjoin()),
        )
    }

    private fun PayjoinSessionStore.StoredSessionRecord.toSenderSummary(): PayjoinSenderSessionSummary =
        PayjoinSenderSessionSummary(
            sessionId = sessionId,
            walletId = walletId,
            status = status,
            recipientAddress = address,
            amountSats = (amountSats ?: 0L).coerceAtLeast(0L).toULong(),
            originalFeeSats = originalFeeSats,
            proposedFeeSats = proposedFeeSats,
            feeRateSatPerVb = feeRateSatPerVb,
            label = label,
            payjoinRequired = payjoinRequired,
            originalTxid = originalTxid.orEmpty(),
            finalTxid = finalTxid,
            createdAtMs = createdAtMs,
            expiresAtMs = expiresAtMs,
            fallbackAvailable =
                !payjoinRequired &&
                    !isClosed &&
                    finalTxid == null &&
                    status != PayjoinSessionStatus.CANCELLED,
            requiresSpendAuth = bridge.requiresSpendAuth() && sessionIdRequiresReauth(sessionId),
            errorMessage = errorMessage,
        )

    private fun PayjoinSessionStore.StoredSessionRecord.toReceiverSummary(
        fallbackAvailable: Boolean = false,
    ): PayjoinReceiverSessionSummary =
        PayjoinReceiverSessionSummary(
            sessionId = sessionId,
            walletId = walletId,
            status = status,
            receiveAddress = address,
            amountSats = amountSats?.takeIf { it > 0L }?.toULong(),
            pjUri = bip21Uri,
            finalTxid = finalTxid,
            createdAtMs = createdAtMs,
            expiresAtMs = expiresAtMs ?: (createdAtMs + 1_800_000L),
            fallbackAvailable = fallbackAvailable,
            requiresSpendAuth = sessionId in receiverAuthPausedSessions,
            errorMessage = errorMessage,
        )

    private fun describeSenderInputException(e: SenderInputException): String =
        runCatching {
            when (e) {
                is SenderInputException.UnsupportedPjVersion ->
                    "Payjoin v1 is not supported - BIP77 v2 URI required"
                is SenderInputException.Build -> e.v1.toString()
                is SenderInputException.Psbt -> e.v1.message ?: "Invalid Original PSBT"
                is SenderInputException.FfiValidation -> e.v1.message ?: "Invalid Payjoin input"
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Invalid Payjoin sender transaction"

    private fun describeSenderPersistedException(
        e: SenderPersistedException,
        fallback: String,
    ): String =
        runCatching {
            val inner =
                when (e) {
                    is SenderPersistedException.Transient -> e.v1
                    is SenderPersistedException.Fatal -> e.v1
                    is SenderPersistedException.Storage -> return e.v1.message?.ifBlank { null } ?: fallback
                }
            when (inner) {
                is SenderException.Response ->
                    when (val resp = inner.v1) {
                        is ResponseException.WellKnown -> resp.v1.toString()
                        is ResponseException.Validation -> resp.v1.toString()
                        is ResponseException.Unrecognized ->
                            "Payee rejected request (${resp.errorCode})"
                    }
                is SenderException.Decapsulation -> inner.v1.toString()
                is SenderException.BuildSender -> inner.v1.toString()
                is SenderException.Unexpected -> fallback
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback

    private fun describeReceiverPersistedException(
        e: ReceiverPersistedException,
        fallback: String,
    ): String =
        runCatching {
            val inner =
                when (e) {
                    is ReceiverPersistedException.Transient -> e.v1
                    is ReceiverPersistedException.Fatal -> e.v1
                    is ReceiverPersistedException.Storage -> return e.v1.message?.ifBlank { null } ?: fallback
                }
            when (inner) {
                is ReceiverException.Protocol -> inner.v1.toString()
                is ReceiverException.Implementation -> inner.v1.message ?: fallback
                is ReceiverException.IntoUrl -> inner.v1.toString()
                is ReceiverException.Unexpected -> fallback
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
}
