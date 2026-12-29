package github.aeonbtc.ibiswallet.data.repository

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import github.aeonbtc.ibiswallet.BuildConfig
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.ArkExitPlanStorage
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.ArkAutoDbBackupInfo
import github.aeonbtc.ibiswallet.data.model.ArkBoardFunding
import github.aeonbtc.ibiswallet.data.model.ArkDefaults
import github.aeonbtc.ibiswallet.data.model.ArkEvent
import github.aeonbtc.ibiswallet.data.model.ArkEmergencyExitFeeQuote
import github.aeonbtc.ibiswallet.data.model.ArkExitClaimHistory
import github.aeonbtc.ibiswallet.data.model.ArkExitProgress
import github.aeonbtc.ibiswallet.data.model.ArkExitTransaction
import github.aeonbtc.ibiswallet.data.model.ArkExitVtxo
import github.aeonbtc.ibiswallet.data.model.ArkLifecycleState
import github.aeonbtc.ibiswallet.data.model.ArkMailboxRescanSnapshot
import github.aeonbtc.ibiswallet.data.model.ArkMovement
import github.aeonbtc.ibiswallet.data.model.ArkOnchainUtxo
import github.aeonbtc.ibiswallet.data.model.ArkPresignedExit
import github.aeonbtc.ibiswallet.data.model.ArkPresignedExitPackage
import github.aeonbtc.ibiswallet.data.model.ArkPresignedExitPlan
import github.aeonbtc.ibiswallet.data.model.ArkPresignedExitStatus
import github.aeonbtc.ibiswallet.data.model.ArkPresignedWave
import github.aeonbtc.ibiswallet.data.model.ArkPendingClaim
import github.aeonbtc.ibiswallet.data.model.ArkReceiveKind
import github.aeonbtc.ibiswallet.data.model.ArkReceiveState
import github.aeonbtc.ibiswallet.data.model.ArkRefreshParticipation
import github.aeonbtc.ibiswallet.data.model.ArkRecoveredOnchainDeposit
import github.aeonbtc.ibiswallet.data.model.ArkRemainingExit
import github.aeonbtc.ibiswallet.data.model.ArkRemainingExitTransactions
import github.aeonbtc.ibiswallet.data.model.ArkSendState
import github.aeonbtc.ibiswallet.data.model.ArkServerConfig
import github.aeonbtc.ibiswallet.data.model.ArkTransferState
import github.aeonbtc.ibiswallet.data.model.ArkVtxo
import github.aeonbtc.ibiswallet.data.model.ArkWalletState
import github.aeonbtc.ibiswallet.data.model.BitcoinTxSource
import github.aeonbtc.ibiswallet.data.model.SeedFormat
import github.aeonbtc.ibiswallet.data.model.WalletPolicyType
import github.aeonbtc.ibiswallet.data.repository.ArkRepository.Companion.AUTO_BACKUP_BACKUP_NAME
import github.aeonbtc.ibiswallet.data.repository.ArkRepository.Companion.AUTO_REFRESH_FAILURE_RETRY_MS
import github.aeonbtc.ibiswallet.data.repository.ArkRepository.Companion.AUTO_REFRESH_MAX_FEE_SATS
import github.aeonbtc.ibiswallet.localization.AppLocale
import github.aeonbtc.ibiswallet.tor.EsploraClearnetRelay
import github.aeonbtc.ibiswallet.tor.EsploraTorRelay
import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.util.ArkBackupCrypto
import github.aeonbtc.ibiswallet.util.ArkWalletDataPack
import github.aeonbtc.ibiswallet.util.ElectrumSeedUtil
import github.aeonbtc.ibiswallet.util.InputLimits
import github.aeonbtc.ibiswallet.util.stringWithLimit
import github.aeonbtc.ibiswallet.util.LightningKind
import github.aeonbtc.ibiswallet.util.MoneyBadgerMerchantQr
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.PreferIpv4Dns
import github.aeonbtc.ibiswallet.util.SecureLog
import github.aeonbtc.ibiswallet.util.SilentPayment
import github.aeonbtc.ibiswallet.util.isLightningAddressPayment
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.bitcoindevkit.Psbt
import org.bitcoindevkit.Transaction
import org.json.JSONArray
import org.json.JSONObject
import tech.second.bark.notificationsFlow
import uniffi.bark.AddressWithIndex
import uniffi.bark.AutoRefreshStrategy
import uniffi.bark.Config
import uniffi.bark.ExitCancelFailure
import uniffi.bark.ExitState
import uniffi.bark.FeeEstimate
import uniffi.bark.ImportVtxoArgs
import uniffi.bark.LightningSendStatus
import uniffi.bark.Movement
import uniffi.bark.Network
import uniffi.bark.OnchainWallet
import uniffi.bark.PresignedExitStatus
import uniffi.bark.PresignedExits
import uniffi.bark.RecoveryBucket
import uniffi.bark.RecoveryReport
import uniffi.bark.RecoveryStatus
import uniffi.bark.RemainingExitTransactions
import uniffi.bark.RoundFlowKind
import uniffi.bark.RoundStatus
import uniffi.bark.Vtxo
import uniffi.bark.VtxoLockHolder
import uniffi.bark.VtxoState
import uniffi.bark.Wallet
import uniffi.bark.WalletNotification
import uniffi.bark.WalletOpenArgs
import uniffi.bark.decodeBolt11Invoice
import uniffi.bark.validateArkAddress
import uniffi.bark.walletExists
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import uniffi.bark.Exception as BarkException

/** Seed-binding verdict for a cached Ark receive address (see ArkRepository resolve path). */
internal enum class ArkAddressSeedBinding {
    /** Bound fingerprint matches the loaded wallet - safe to display. */
    MATCH,
    /** No binding recorded (pre-recording install) - adopt live binding. */
    ADOPT,
    /** Live fingerprint unavailable (offline) - cannot verify, fail open. */
    UNVERIFIED,
    /** Bound to a different seed - must never display, mint fresh. */
    MISMATCH,
}

/**
 * Ark (Bark) L2 repository - mainnet only.
 *
 * Owns one Bark [Wallet] for the active Ibis wallet. Seed material stays in
 * memory only while the wallet is loaded; smoke credentials are never logged.
 */
class ArkRepository(
    private val context: Context,
    private val secureStorage: SecureStorage,
) {
    private val mutex = Mutex()
    /** Serializes user/maintenance exit progression without blocking unrelated wallet UI. */
    private val exitOperationMutex = Mutex()
    private val checkpointedExitIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val checkpointPendingExitIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** Board txids already probed for a manual (two-tx) board pairing - one fetch each. */
    private val probedManualBoardTxids = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val nativeOperations = ArkNativeOperations()
    private val sessionOperationMutex = Mutex()
    private class SessionOperation(val owner: Wallet) :
        kotlin.coroutines.AbstractCoroutineContextElement(Key) {
        companion object Key : kotlin.coroutines.CoroutineContext.Key<SessionOperation>
    }

    /** A user action could not obtain the Ark session lock within its budget. */
    private class ArkSessionBusyException(message: String) : Exception(message)
    private val verifiedReceiveWallets = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** Normalized addresses proven to derive from the loaded wallet's seed. */
    private val verifiedReceiveAddresses = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val retiringJobs = java.util.concurrent.ConcurrentHashMap<Wallet, List<Job>>()
    @Volatile private var sessionRetiring = false
    @Volatile private var exitStateUnknown = false

    private val eventRefreshScheduled = AtomicBoolean(false)

    private val movementMetadataCache =
        object : LinkedHashMap<String, ParsedMovementMetadata>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedMovementMetadata>): Boolean =
                size > 128
        }

    private suspend fun <T> nativeCall(owner: Wallet, block: suspend () -> T): T =
        nativeOperations.run(owner, block)

    private suspend fun nativeBusy(owner: Wallet): Boolean =
        nativeOperations.isBusy(owner) || retiringJobs[owner].orEmpty().any { !it.isCompleted }

    /**
     * Run [block] inside the live Ark session context.
     *
     * A wallet switch, reload, or DB import retires the current session for a
     * bounded window. A user action that lands in that window must wait for it
     * to settle (or run in the "not loaded" context) instead of failing the
     * session invariant - that race used to abort the process (tapping Send
     * during a wallet switch). Transient retiral is waited out; a genuinely
     * empty session runs [block] with no wallet so callers surface their own
     * error.
     */
    private suspend fun <T> withArkContext(
        /** Bound only the session-lock wait; native work can run once acquired. */
        maxWaitMs: Long? = null,
        block: suspend CoroutineScope.() -> T,
    ): T {
        var retries = 0
        val startedAtNs = System.nanoTime()
        while (true) {
            if (
                maxWaitMs != null &&
                (System.nanoTime() - startedAtNs) / 1_000_000 >= maxWaitMs
            ) {
                throw ArkSessionBusyException(localizedString(R.string.ark_error_session_busy))
            }
            val state = mutex.withLock { wallet to sessionRetiring }
            val owner = state.first
            if (state.second) {
                // A caller-supplied bound must cover the retiring wait too. Without
                // this, a wedged open (mailbox/on-chain scan) made Send/refresh wait
                // past their timeout indefinitely.
                awaitSessionNotRetiring(maxWaitMs = maxWaitMs, startedAtNs = startedAtNs)
                continue
            }
            if (owner == null) {
                // No live session - run degraded so the caller can publish
                // "wallet not loaded" instead of crashing.
                return withContext(Dispatchers.IO) { block() }
            }
            if (kotlin.coroutines.coroutineContext[SessionOperation]?.owner === owner) {
                return nativeOperations.run(owner) { withContext(Dispatchers.IO, block) }
            }
            try {
                if (maxWaitMs == null) {
                    sessionOperationMutex.withLock {
                        if (mutex.withLock { wallet === owner && !sessionRetiring }) {
                            return nativeOperations.run(owner) {
                                withContext(Dispatchers.IO + SessionOperation(owner), block)
                            }
                        }
                    }
                } else {
                    // Acquire the lock separately so a timeout cancels the wait,
                    // not a running native call. Native work proceeds after it.
                    val remaining =
                        maxWaitMs - (System.nanoTime() - startedAtNs) / 1_000_000
                    if (remaining <= 0L) {
                        throw ArkSessionBusyException(localizedString(R.string.ark_error_session_busy))
                    }
                    val acquired =
                        withTimeoutOrNull(remaining) { sessionOperationMutex.lock() }
                    if (acquired == null) {
                        throw ArkSessionBusyException(localizedString(R.string.ark_error_session_busy))
                    }
                    try {
                        if (mutex.withLock { wallet === owner && !sessionRetiring }) {
                            return nativeOperations.run(owner) {
                                withContext(Dispatchers.IO + SessionOperation(owner), block)
                            }
                        }
                    } finally {
                        sessionOperationMutex.unlock()
                    }
                }
            } catch (e: IllegalStateException) {
                // The session was retired between the validity check and the
                // native lease acquisition. Re-evaluate instead of aborting.
                if (!isSessionRetiringError(e) || ++retries > ARK_SESSION_MAX_RETRIES) throw e
                continue
            }
            // Session changed while waiting for the serialization lock - retry
            // against the new state rather than failing the caller.
            if (++retries > ARK_SESSION_MAX_RETRIES) {
                throw IllegalStateException(localizedString(R.string.ark_error_wallet_not_loaded))
            }
        }
    }

    /** Native lease refusal caused by a session teardown, not by the caller's work. */
    private fun isSessionRetiringError(error: IllegalStateException): Boolean {
        val message = error.message.orEmpty()
        return message.contains("retiring", ignoreCase = true) ||
            message.contains("snapshot", ignoreCase = true)
    }

    /** Wait until a retiring session has been torn down or replaced. */
    private suspend fun awaitSessionNotRetiring(
        maxWaitMs: Long? = null,
        startedAtNs: Long = System.nanoTime(),
    ) {
        var warned = false
        while (mutex.withLock { sessionRetiring }) {
            if (maxWaitMs != null &&
                (System.nanoTime() - startedAtNs) / 1_000_000 >= maxWaitMs
            ) {
                throw ArkSessionBusyException(localizedString(R.string.ark_error_session_busy))
            }
            if (!warned && (System.nanoTime() - startedAtNs) / 1_000_000 >= 5_000L) {
                warned = true
                SecureLog.w(TAG, "Ark session still retiring; deferring the requested operation")
            }
            delay(ARK_SESSION_SETTLE_POLL_MS.milliseconds)
        }
    }

    fun requestShutdown() {
        eventScope.launch { unloadWallet() }
    }

    /**
     * Serializes native Bark open/close so a new `Wallet.open` can never race an
     * in-flight `close()` from a timed-out prior load (loadGeneration allows overlap).
     * Two live native wallets on the same datadir abort the process (SIGABRT in
     * libbark_ffi_kotlin.so). Same guard pattern as TorManager's @Synchronized start/stop.
     */
    private val nativeHandleMutex = Mutex()
    private val torManager = TorManager.getInstance(context)

    private fun localizedString(id: Int): String =
        AppLocale.createLocalizedContext(context.applicationContext, secureStorage.getAppLocale())
            .getString(id)

    private fun localizedString(
        id: Int,
        vararg formatArgs: Any,
    ): String =
        AppLocale.createLocalizedContext(context.applicationContext, secureStorage.getAppLocale())
            .getString(id, *formatArgs)

    private fun localizedQuantityString(
        id: Int,
        quantity: Int,
        vararg formatArgs: Any,
    ): String =
        AppLocale.createLocalizedContext(context.applicationContext, secureStorage.getAppLocale())
            .resources.getQuantityString(id, quantity, *formatArgs)
    private val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.IO +
        CoroutineExceptionHandler { _, error ->
            SecureLog.w(TAG, "Ark background operation failed - ${publicError(error)}")
        })
    /** Active loopback→Tor relay when Esplora is .onion (env proxies don't reach Bark FFI). */
    private var esploraTorRelay: EsploraTorRelay? = null
    /** Active loopback→IPv4 HTTPS relay so Bark never dials broken AAAA records. */
    private var esploraClearnetRelay: EsploraClearnetRelay? = null
    /** User-facing Esplora URL (may be .onion); Bark may get a 127.0.0.1 rewrite. */
    private var configuredEsploraUrl: String = secureStorage.getArkEsploraAddress()

    private val _arkState = MutableStateFlow(ArkWalletState(isInitialized = true))
    val arkState: StateFlow<ArkWalletState> = _arkState.asStateFlow()

    private val _sendState = MutableStateFlow<ArkSendState>(ArkSendState.Idle)
    val sendState: StateFlow<ArkSendState> = _sendState.asStateFlow()
    private val sendInFlight = AtomicBoolean(false)
    /** A send preview is building - background maintenance yields instead of holding the session lock. */
    private val previewInFlight = AtomicBoolean(false)
    /** Single-tx board build/register/broadcast window - must not be wiped. */
    @Volatile private var boardInFlight = false
    /** Bark on-chain recovery sweep - must not be wiped mid-flight. */
    @Volatile private var onchainRecoverInFlight = false

    private val _receiveState = MutableStateFlow<ArkReceiveState>(ArkReceiveState.Idle)
    val receiveState: StateFlow<ArkReceiveState> = _receiveState.asStateFlow()

    private val _transferState = MutableStateFlow<ArkTransferState>(ArkTransferState.Idle)
    val transferState: StateFlow<ArkTransferState> = _transferState.asStateFlow()

    private val _lifecycleState = MutableStateFlow<ArkLifecycleState>(ArkLifecycleState.Idle)
    val lifecycleState: StateFlow<ArkLifecycleState> = _lifecycleState.asStateFlow()

    /**
     * True while a session-DB wipe + mailbox rescan could strand in-flight
     * activity (pending refresh round, exits, boards, Lightning). The manual
     * Rescan button honors this, and [loadWallet] refuses the wipe while set.
     */
    private val _mailboxRescanBlocked = MutableStateFlow(false)
    val mailboxRescanBlocked: StateFlow<Boolean> = _mailboxRescanBlocked.asStateFlow()

    /** Last mailbox rescan result, persisted per wallet (Manage VTXOs card). */
    private val _lastMailboxRescan = MutableStateFlow<ArkMailboxRescanSnapshot?>(null)
    val lastMailboxRescan: StateFlow<ArkMailboxRescanSnapshot?> =
        _lastMailboxRescan.asStateFlow()

    private val _emergencyExitFeeQuote = MutableStateFlow<ArkEmergencyExitFeeQuote?>(null)
    val emergencyExitFeeQuote: StateFlow<ArkEmergencyExitFeeQuote?> = _emergencyExitFeeQuote.asStateFlow()
    private var emergencyExitFeeQuoteJob: Job? = null
    private val exitQuoteGeneration = AtomicLong(0L)

    /**
     * Read-only view of the exit transactions Bark still needs confirmed. Never
     * persisted and never touches [_lifecycleState] - the exit card renders it
     * as an inspectable list beside the live exit status.
     */
    private val _remainingExitTransactions = MutableStateFlow<ArkRemainingExitTransactions?>(null)
    val remainingExitTransactions: StateFlow<ArkRemainingExitTransactions?> =
        _remainingExitTransactions.asStateFlow()
    private var remainingExitTransactionsJob: Job? = null

    /**
     * Presigned emergency-exit plan (`Wallet.presignEmergencyExit`, bark
     * 0.8.1+). Persisted per wallet so it survives a restart - it is the
     * cold-storage escape hatch for when the ASP or the app cannot drive the
     * exit flow. Regenerate after any wallet activity.
     */
    private val _presignedExitPlan = MutableStateFlow<ArkPresignedExitPlan?>(null)
    val presignedExitPlan: StateFlow<ArkPresignedExitPlan?> = _presignedExitPlan.asStateFlow()
    private var presignExitJob: Job? = null

    private val _events = MutableSharedFlow<ArkEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ArkEvent> = _events.asSharedFlow()

    fun emitArkEvent(event: ArkEvent) {
        _events.tryEmit(event)
    }

    private val _arkMovementLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val arkMovementLabels: StateFlow<Map<String, String>> = _arkMovementLabels.asStateFlow()

    private val _arkAddressLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val arkAddressLabels: StateFlow<Map<String, String>> = _arkAddressLabels.asStateFlow()

    private val _loadedWalletId = MutableStateFlow<String?>(null)
    val loadedWalletId: StateFlow<String?> = _loadedWalletId.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isConnecting = MutableStateFlow(false)
    val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

    @Volatile
    private var wallet: Wallet? = null
    /** Bark bundled on-chain wallet used for BTC→Ark boarding (Bitcoin deposit address). */
    @Volatile
    private var onchainWallet: OnchainWallet? = null
    private var notificationJob: Job? = null
    /** Bark wallet [notificationJob] collects on - used to join that job before disposing its handle. */
    @Volatile
    private var notificationWallet: Wallet? = null
    /** Retroactive / deferred board attempts after L1→Ark funding. */
    private var deferredBoardJob: Job? = null
    @Volatile private var autoRefreshJob: Job? = null
    private var trackedRefreshRoundId: UInt? = null
    private var trackedRefreshScheduledHeight: Int? = null
    private var trackedRefreshVtxoIds: List<String> = emptyList()
    private val refreshParticipations = linkedMapOf<String, ArkRefreshParticipation>()

    private fun saveRefreshParticipationsLocked() {
        trackedRefreshVtxoIds = refreshParticipations.values.flatMap { it.vtxoIds }.distinct()
        trackedRefreshRoundId = refreshParticipations.values.firstNotNullOfOrNull { it.roundId }
        // Expose a height only when every tracked participation shares it, so the
        // UI never labels a next-round refresh as scheduled (or vice versa).
        trackedRefreshScheduledHeight =
            refreshParticipations.values
                .map { it.scheduledHeight }
                .distinct()
                .singleOrNull()
                .takeIf { refreshParticipations.isNotEmpty() }
        _loadedWalletId.value?.let {
            secureStorage.saveArkRefreshParticipations(it, refreshParticipations.values.toList())
        }
        publishPendingRefreshToWalletStateLocked()
    }

    private fun beginRefreshLocked(ids: List<String>, height: Int?, automatic: Boolean): String {
        val id = java.util.UUID.randomUUID().toString()
        refreshParticipations[id] = ArkRefreshParticipation(
            operationId = id,
            vtxoIds = ids,
            scheduledHeight = height,
            automatic = automatic,
            createdAtMs = System.currentTimeMillis(),
        )
        saveRefreshParticipationsLocked()
        return id
    }

    private fun submittedRefreshLocked(operationId: String, result: RefreshSubmission) {
        val pending = refreshParticipations[operationId] ?: return
        refreshParticipations[operationId] = pending.copy(
            roundId = result.roundId,
            scheduledHeight = result.scheduledHeight,
        )
        saveRefreshParticipationsLocked()
    }

    /**
     * VTXO ids currently locked by a submitted refresh round (tracker + published
     * state). Unilateral exit must refuse these - same rule as re-refresh.
     */
    private fun pendingRefreshVtxoIdsSnapshot(): Set<String> =
        (trackedRefreshVtxoIds + _arkState.value.pendingRefreshVtxoIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private var autoDbBackupJob: Job? = null
    /** Post-open ASP/chain sync - cancelled+joined on unload so DB import is not blocked. */
    private var postOpenSyncJob: Job? = null
    @Volatile private var manualRefreshJob: Job? = null
    /** Exited ids from the last seed-mailbox report; reconciled against live exits every refresh. */
    private var lastMailboxExitedIds: List<String> = emptyList()
    private val autoDbBackupRunning = AtomicBoolean(false)
    /** Nested user-visible hydrates (load / pull-to-refresh). Background paints must not touch this. */
    private val syncSpinner = ArkSyncSpinner()
    private var syncSpinnerTimeoutJob: Job? = null
    private var lastAutoDbBackupFingerprint: String? = null
    private var preparedDestination: String? = null
    private var preparedAmountSats: Long? = null
    /** Preview-quoted gross (amount + fee); re-checked against post-sync balance at send. */
    private var preparedGrossSats: Long? = null
    private var preparedMethod: String? = null
    private var preparedPayKind: ArkPayKind? = null
    private var preparedUseAllFunds: Boolean = false
    private var preparedLabel: String? = null
    private var preparedWalletId: String? = null
    private var preparedGeneration: Long = -1L
    /**
     * After a successful send, hold destination until it is attached to a movement id.
     * Bark history is often oldest-first and omits peer addresses; notifications can race
     * a full refresh before the stamp sticks.
     */
    private var pendingSendDestination: String? = null
    private var pendingSendAmountSats: Long? = null
    private var pendingSendKind: ArkPayKind? = null
    /** bark 0.8.0 movement id returned by arkoor sends/offboards; preferred over heuristic matching. */
    private var pendingSendMovementId: Int? = null
    /**
     * Failed-send tombstones - Bark can leave a pending movement row behind even
     * when a send throws (e.g. bad/stale VTXO input rejected as "not spendable").
     * Without this, the post-failure `refreshStateLocked(sync = true)` paints the
     * phantom as Pending and the movement journal preserves it forever. Timeout /
     * unknown-settlement Lightning paths never record here (the pay may still
     * settle) - only the generic catch for definitive failures does. Entries
     * live in memory + encrypted prefs (purged from journal/cache on record) and
     * expire after [FAILED_SEND_TOMBSTONE_TTL_MS].
     */
    private data class FailedArkSend(
        val walletId: String,
        val dest: String,
        val amountSats: Long?,
        val timestampMs: Long,
        /** BOLT11 payment hash when the failed send was a Lightning pay. */
        val paymentHash: String? = null,
    )
    private val failedArkSends = mutableListOf<FailedArkSend>()
    /** Baseline [ArkWalletState.claimableLightningReceiveSats] when a BOLT11 invoice was last created; -1L means no active tracking. */
    private var receiveLightningBaselineSats: Long = -1L
    /** Polls open BOLT11 receive until paid or cancelled. */
    private var lightningReceiveWatchJob: Job? = null
    /** Prevents spamming NeedsRefresh / RefreshSoon in-app banners across ticks. */
    private var lastNeedsRefreshEmitMs: Long = 0L
    private var lastRefreshSoonEmitMs: Long = 0L
    /**
     * Consecutive Bark transport failures (sync/hydrate). Bark has no liveness
     * callback and every call site swallows errors, so this streak is the only
     * disconnect detector - see [noteTransportResult].
     */
    private var arkTransportFailureStreak: Int = 0
    private var lastAutoRefreshAttemptMs: Long = 0L
    /** When true, next auto-refresh wait uses [AUTO_REFRESH_FAILURE_RETRY_MS] instead of full cooldown. */
    private var lastAutoRefreshFailed: Boolean = false
    private var lastExitFeeRateSatPerVb: Long = 0L
    private var lastKnownChainTipHeight: Int? = null
    private var lastTipFetchMs: Long = 0L
    /** Esplora's own tip - the chain view that serves tx status/confirmation depth. */
    private var lastEsploraTipHeight: Int? = null
    private var lastEsploraTipFetchMs: Long = 0L
    /** Monotonic generation so a timed-out prior load cannot overwrite a newer wallet. */
    private val loadGeneration = AtomicLong(0L)
    /** True when the last [Wallet.open] was expected to run a seed-mailbox scan. */
    private var lastOpenExpectedMailbox: Boolean = false
    /**
     * Wallet id that completed ASP/mailbox hydrate this process. SecureStorage paint
     * cache is paint-only until this matches the loaded wallet. External SAF arkdb
     * backups are the only durable offline DB (disaster when ASP is gone).
     */
    private var aspHydratedWalletId: String? = null
    /**
     * Per-wallet Bark working dir under `filesDir/ark-session/<walletId>`.
     * Durable across cache eviction and process death; wiped only on wallet delete /
     * auto-wipe. `allowBackup=false` keeps it out of Android backup.
     */
    private var sessionDataDir: File? = null
    private var sessionWalletId: String? = null
    /**
     * Native handles from a [Wallet.open] that has not been attached (or was superseded).
     * The next open/dispose must close these first - otherwise the datadir stays locked
     * until process death.
     */
    @Volatile
    private var unattachedBarkHandles: OpenedArkWallet? = null
    /** Last leftover wallet already closed under [nativeHandleMutex]; skip a second close. */
    @Volatile
    private var closedUnattachedWallet: Wallet? = null
    /**
     * Reaper for [unattachedBarkHandles] parked by [unloadLocked] when native code is
     * still in flight. The next open consumes the leftover, but when the user leaves
     * Ark (other wallet / provider / delete) there is no next open - without this the
     * previous wallet's Bark daemon would stay alive indefinitely.
     */
    private var parkedHandlesReapJob: Job? = null
    /** Delayed reopen after a datadir-lock failure so the UI recovers without an app restart. */
    private var datadirLockReopenJob: Job? = null
    private var datadirLockReopenAttempts: Int = 0
    /** Delayed reopen after cache-evicted / unreadable Bark SQLite. */
    private var sessionDbReopenJob: Job? = null
    private var sessionDbReopenAttempts: Int = 0
    /** Skip the already-live hydrate path so loadWallet disposes the dead native handle. */
    @Volatile private var pendingForcedSessionReopen: Boolean = false
    /**
     * Disaster import - pre-installed session dir consumed by the next [loadWallet].
     * Not durable across process death beyond the cache dir itself.
     */
    private var pendingImportSessionDir: File? = null
    private var pendingImportWalletId: String? = null
    /**
     * True when the staged import could not be bound to this wallet (legacy zip
     * without a manifest). The next open must run the seed-mailbox scan instead
     * of trusting the imported DB, even if it looks funded.
     */
    private var pendingImportForceMailboxScan: Boolean = false
    /**
     * Session dirs queued for delete after native dispose (failed opens / superseded loads).
     * Normal unload keeps the wallet dir for fast reopen.
     */
    private val pendingSessionDirsToDelete = mutableListOf<File?>()
    /**
     * Wallet ids deleted while their Bark handle was still parked (native call
     * in flight). The session dir is removed by the parked-handle reaper once
     * the handle closes - deleting it under a live native call risks corruption.
     */
    private val pendingDeleteSessionWallets =
        java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var purgedOrphanSessionDirs: Boolean = false
    private var purgedLegacyDurableArkDirs: Boolean = false
    private var migratedDurableSessionDirs: Boolean = false
    /** Debounce for forced re-open when a seed wallet is running off-chain-only. */
    private var lastOnchainReopenAttemptMs: Long = 0L
    /** Cooldown for the on-chain-unavailable snackbar. */
    private var lastOnchainUnavailableEmitMs: Long = 0L
    /**
     * After L1 recover of a stuck deposit, do not re-paint prior on-chain
     * totals from cache/Esplora bridge while Bark briefly reports 0.
     */
    private var suppressStaleOnchainPaint: Boolean = false
    /**
     * When the on-chain DB is new/empty (first open or after wipe), Bark has no revealed
     * addresses, so sync cannot see deposits made to addresses Ibis already cached.
     * Catch-up re-reveals them once per attached session before boarding.
     */
    @Volatile private var onchainRevealCatchUpDone: Boolean = false
    /** One forced session reload per attach when recover cannot see painted on-chain funds. */
    @Volatile private var recoverOnchainReopenAttempted: Boolean = false
    /** Consecutive board attempts where Bark is blind to a deposit Ibis already painted. */
    private var blindBoardAttempts: Int = 0
    /** A restored on-chain wallet has not completed its full history scan yet. */
    @Volatile private var onchainScanIncomplete: Boolean = false
    /** Rolling window of auto-refresh fees spent this UTC day (sats). */
    private var autoRefreshFeeSpentTodaySats: Long = 0L
    private var autoRefreshFeeDayEpoch: Long = -1L
    /** Shared preflight client - IPv4-first, tight timeouts for ASP + Esplora probes. */
    private val preflightHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(PreferIpv4Dns)
            .connectTimeout(ESPLORA_PREFLIGHT_CONNECT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(ESPLORA_PREFLIGHT_READ_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(ESPLORA_PREFLIGHT_READ_SECONDS, TimeUnit.SECONDS)
            .callTimeout(ESPLORA_PREFLIGHT_CALL_SECONDS, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    /** Shared Esplora HTTP client - connection reuse across tip/utxo/tx lookups. */
    private val esploraHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(PreferIpv4Dns)
            .connectTimeout(ESPLORA_DETAIL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(ESPLORA_DETAIL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(ESPLORA_DETAIL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(ESPLORA_DETAIL_TIMEOUT_SECONDS + 2L, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }
    /** Short-lived /utxo cache so one refresh does not re-hit the same address. */
    private val esploraUtxoCache =
        java.util.concurrent.ConcurrentHashMap<String, CachedEsploraUtxos>()

    private data class CachedEsploraUtxos(
        val fetchedAtMs: Long,
        val utxos: List<org.json.JSONObject>,
    )

    /**
     * Last completed Esplora deposit-UTXO enumeration. The crawl is O(deposit
     * addresses) and must never run under the Ark session lock: a 64-address
     * crawl with an 8s/10s call timeout used to hold [mutex] for minutes and
     * queue every Send preview / history paint behind it.
     */
    @Volatile private var onchainUtxoSnapshot: List<ArkOnchainUtxo> = emptyList()
    @Volatile private var onchainUtxoSnapshotWalletId: String? = null
    @Volatile private var onchainUtxoSnapshotAtMs: Long = 0L
    @Volatile private var onchainUtxoRefreshInFlight: Boolean = false
    private var onchainUtxoRefreshJob: Job? = null

    /** Root for durable Bark session dirs (filesDir; excluded from Android backup). */
    private fun arkSessionRootDir(): File =
        File(context.filesDir, ARK_SESSION_ROOT).also { it.mkdirs() }

    /**
     * On-chain BDK wallet datadir. Deliberately outside the off-chain session dir:
     * a mailbox rescan / corrupt-DB rebuild must not discard on-chain scan state and
     * trigger a multi-minute `initialScan` again.
     */
    private fun onchainRootDir(): File =
        File(context.filesDir, ARK_ONCHAIN_ROOT).also { it.mkdirs() }

    private fun onchainDataDirForWallet(walletId: String): File =
        File(onchainRootDir(), walletId)

    /** Legacy durable path - only deleted on migrate/wipe, never opened. */
    private fun legacyDurableArkRoot(): File = File(context.filesDir, "ark")

    /** Stable per-wallet Bark datadir - `filesDir/ark-session/<walletId>`. */
    private fun sessionDataDirForWallet(walletId: String): File =
        File(arkSessionRootDir(), walletId)

    private enum class SessionDbStatus {
        ABSENT,
        UNINITIALIZED,
        INITIALIZED,
        CORRUPT,
    }

    private data class SessionOpenPlan(
        val sessionDir: File,
        val createIfNotExists: Boolean,
        val skipRecovery: Boolean,
        val runImportSidecarAfterOpen: Boolean = false,
    )

    private fun inspectBarkSessionDb(dir: File): SessionDbStatus {
        val db = File(dir, ArkWalletDataPack.DB_FILE_NAME)
        if (!db.exists() || db.length() == 0L) return SessionDbStatus.ABSENT
        if (!db.isFile || db.length() < MIN_REUSABLE_BARK_DB_BYTES) return SessionDbStatus.CORRUPT
        val headerValid =
            runCatching {
                db.inputStream().use { input ->
                    val header = ByteArray(16)
                    val read = input.read(header)
                    read >= 15 && header.decodeToString(0, 15) == "SQLite format 3"
                }
            }.getOrDefault(false)
        if (!headerValid) return SessionDbStatus.CORRUPT
        return try {
            if (walletExists(dir.absolutePath)) {
                SessionDbStatus.INITIALIZED
            } else {
                SessionDbStatus.UNINITIALIZED
            }
        } catch (_: UnsatisfiedLinkError) {
            SessionDbStatus.INITIALIZED
        } catch (_: NoClassDefFoundError) {
            SessionDbStatus.INITIALIZED
        } catch (e: Exception) {
            SecureLog.w(TAG, "Ark walletExists check failed - ${publicError(e)}")
            SessionDbStatus.CORRUPT
        }
    }

    /**
     * True when [dir] holds an initialized Bark SQLite DB we can reopen without
     * seed-mailbox recovery. Missing/uninitialized dirs return false so a fresh
     * seed open creates the DB and runs initial recovery.
     */
    private fun hasReusableBarkDb(dir: File): Boolean =
        inspectBarkSessionDb(dir) == SessionDbStatus.INITIALIZED

    private fun markMailboxScanned(dir: File?) {
        if (dir == null || !dir.isDirectory) return
        runCatching {
            File(dir, ArkMailboxRecoveryPolicy.SCANNED_MARKER_NAME).writeText("1")
        }
    }

    private fun clearLegacyPendingScanMarker(dir: File) {
        if (!dir.isDirectory) return
        runCatching {
            File(dir, ArkMailboxRecoveryPolicy.PENDING_MARKER_NAME).delete()
        }
    }

    private fun prepareSessionDirForOpen(
        walletId: String,
        generation: Long,
        forceMailbox: Boolean = false,
        rescanBlockedAtEntry: Boolean = false,
    ): SessionOpenPlan {
        val (preparedDir, importForceScan) = takeSessionDataDirForOpen(walletId, generation)
        var sessionDir = preparedDir
        clearLegacyPendingScanMarker(sessionDir)
        var dbStatus = inspectBarkSessionDb(sessionDir)
        val reusable = dbStatus == SessionDbStatus.INITIALIZED
        var wipe =
            forceMailbox &&
                !importForceScan &&
                ArkMailboxRecoveryPolicy.shouldWipeForForcedMailboxRescan(reusable)
        if (wipe && rescanBlockedAtEntry) {
            // A refresh round, exit, board, or Lightning flow is in flight - wiping
            // the session DB would strand it. Refuse the wipe and reopen the existing DB.
            SecureLog.w(TAG, "Ark mailbox rescan blocked by in-flight activity - opening without wipe")
            _events.tryEmit(
                ArkEvent.MailboxRescanBlocked(
                    message = localizedString(R.string.ark_mailbox_rescan_blocked),
                ),
            )
            wipe = false
        }
        if (wipe) {
            SecureLog.w(TAG, "Ark wiping session for forced mailbox recovery")
            sessionDir = recreateEmptySessionDataDir(walletId)
            sessionDataDir = sessionDir
            sessionWalletId = walletId
            dbStatus = SessionDbStatus.ABSENT
        }
        val plan =
            when (dbStatus) {
                SessionDbStatus.INITIALIZED ->
                    SessionOpenPlan(
                        sessionDir = sessionDir,
                        createIfNotExists = false,
                        skipRecovery = true,
                        runImportSidecarAfterOpen = importForceScan,
                    )
                SessionDbStatus.CORRUPT ->
                    // Fail closed on corrupt existing DB - never silently wipe on open.
                    SessionOpenPlan(
                        sessionDir = sessionDir,
                        createIfNotExists = false,
                        skipRecovery = true,
                        runImportSidecarAfterOpen = false,
                    )
                SessionDbStatus.ABSENT,
                SessionDbStatus.UNINITIALIZED,
                -> {
                    val skipInitialScan =
                        !forceMailbox &&
                            !importForceScan &&
                            secureStorage.isArkSkipInitialMailboxScan(walletId)
                    val skipRecovery =
                        ArkMailboxRecoveryPolicy.canSkipMailboxRecovery(
                            hasReusableDb = false,
                            forceMailbox = forceMailbox || importForceScan,
                            skipInitialScan = skipInitialScan,
                        )
                    SessionOpenPlan(
                        sessionDir = sessionDir,
                        createIfNotExists = true,
                        skipRecovery = skipRecovery,
                        runImportSidecarAfterOpen = false,
                    )
                }
            }
        SecureLog.d(
            TAG,
            "Ark open plan status=$dbStatus forceMailbox=$forceMailbox " +
                "importForceScan=$importForceScan wipe=$wipe " +
                "createIfNotExists=${plan.createIfNotExists} skipRecovery=${plan.skipRecovery}",
        )
        return plan
    }

    /** Ensure stable wallet dir exists; scrub legacy `walletId-*` ephemeral dirs. */
    private fun ensureSessionDataDir(walletId: String): File {
        val root = arkSessionRootDir()
        // Pre-reuse layout used unique dirs per open; remove orphans for this wallet.
        runCatching {
            root.listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("$walletId-") }
                ?.forEach { deleteSessionDataDir(it) }
        }
        val dir = sessionDataDirForWallet(walletId)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Wipe and recreate the stable session dir (corrupt open / forced fresh recovery). */
    private fun recreateEmptySessionDataDir(
        walletId: String,
        reason: String = SESSION_BACKUP_REASON_RESCAN,
    ): File {
        val dir = sessionDataDirForWallet(walletId)
        backupSessionDirBeforeWipe(walletId, dir, reason)
        deleteSessionDataDir(dir)
        dir.mkdirs()
        return dir
    }

    /**
     * Peter's rule (Second) - never wipe a Bark session without backing it up
     * first. Only real DBs are kept (skeletons/empties are worthless), pruned
     * to the last [SESSION_BACKUP_KEEP_COUNT] per wallet. Backups live under
     * cache (never in Android backup) and are purged on wallet delete and
     * full auto-wipe, so they never outlive the wallet itself.
     */
    private fun backupSessionDirBeforeWipe(
        walletId: String,
        dir: File?,
        reason: String,
    ) {
        if (walletId.isBlank() || dir == null || !dir.isDirectory) return
        if (!hasReusableBarkDb(dir)) return
        val copied = runCatching {
            val root = arkSessionBackupRootDir()
            val stamp =
                java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                    .format(java.util.Date())
            val dest = File(root, "$walletId-$stamp-$reason")
            if (dest.exists()) dest.deleteRecursively()
            check(dir.copyRecursively(dest, overwrite = false))
            check(hasReusableBarkDb(dest))
            pruneSessionDirBackups(walletId)
        }.onFailure {
            SecureLog.w(TAG, "Ark session backup before wipe failed - ${publicError(it)}")
        }
        check(copied.isSuccess) { localizedString(R.string.ark_db_export_failed) }
    }

    private fun arkSessionBackupRootDir(): File =
        File(context.filesDir, ARK_SESSION_BACKUP_ROOT).also { it.mkdirs() }

    private fun pruneSessionDirBackups(walletId: String) {
        runCatching {
            arkSessionBackupRootDir()
                .listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("$walletId-") }
                ?.sortedByDescending { it.name }
                ?.drop(SESSION_BACKUP_KEEP_COUNT)
                ?.forEach { it.deleteRecursively() }
        }
    }

    private fun purgeSessionDirBackups(walletId: String) {
        if (walletId.isBlank()) return
        runCatching {
            arkSessionBackupRootDir()
                .listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("$walletId-") }
                ?.forEach { it.deleteRecursively() }
        }
    }

    /**
     * Remove session dirs queued by a wallet delete once no parked handle still
     * uses them. Safe to call repeatedly; no-op while a handle is parked.
     */
    private suspend fun flushPendingDeleteSessionWallets() {
        if (pendingDeleteSessionWallets.isEmpty()) return
        if (mutex.withLock { unattachedBarkHandles != null }) return
        val ids = pendingDeleteSessionWallets.toList()
        if (ids.isEmpty()) return
        pendingDeleteSessionWallets.removeAll(ids.toSet())
        ids.forEach { id ->
            deleteSessionDataDir(sessionDataDirForWallet(id))
            deleteSessionDataDir(onchainDataDirForWallet(id))
            runCatching { purgeSessionDirBackups(id) }
        }
    }

    /**
     * One-shot backstop - delete Ark session/backup dirs whose wallet no longer
     * exists. Covers deletes interrupted while the handle was parked (that
     * queue is process-local). Transient sidecar dirs are left to their owner.
     */
    private fun purgeOrphanSessionDirsOnce() {
        if (purgedOrphanSessionDirs) return
        purgedOrphanSessionDirs = true
        runCatching {
            val live = secureStorage.getWalletIds().toSet()
            // Never treat an unreadable/empty wallet list as "every wallet was
            // deleted" - that would wipe every session and on-chain DB at startup.
            if (live.isEmpty()) return@runCatching
            arkSessionRootDir().listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                if (dir.name.startsWith("tmp-rescan-")) return@forEach
                if (dir.name in live) return@forEach
                dir.deleteRecursively()
            }
            arkSessionBackupRootDir().listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                if (live.any { id -> dir.name.startsWith("$id-") }) return@forEach
                dir.deleteRecursively()
            }
            // Durable on-chain BDK dirs are per wallet too; never let a deleted
            // wallet leave its on-chain DB (and reveal history) behind.
            onchainRootDir().listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                if (dir.name in live) return@forEach
                dir.deleteRecursively()
            }
        }.onFailure {
            SecureLog.w(TAG, "Ark orphan session dir purge failed - ${publicError(it)}")
        }
    }

    private fun deleteSessionDataDir(dir: File?) {
        if (dir == null) return
        runCatching {
            if (dir.exists()) dir.deleteRecursively()
        }.onFailure {
            SecureLog.w(TAG, "Ark session dir delete failed - ${publicError(it)}")
        }
    }

    private fun flushPendingSessionDirDeletes() {
        if (pendingSessionDirsToDelete.isEmpty()) return
        val pending = pendingSessionDirsToDelete.toList()
        pendingSessionDirsToDelete.clear()
        pending.forEach { deleteSessionDataDir(it) }
    }

    /** Detach live session pointer without deleting the durable session dir (fast reopen). */
    private fun detachSessionDataDirLocked() {
        sessionDataDir = null
        sessionWalletId = null
    }

    /**
     * One-time move of the old `cacheDir/ark-session` tree into durable `filesDir`.
     * Cache eviction used to delete the wallet DB (and the on-chain DB nested inside),
     * forcing mailbox recovery + a full on-chain scan. Migrate before any open/delete
     * path touches the new roots; keep the legacy copy only if the move cannot be
     * validated.
     */
    private fun migrateLegacyCacheSessionDirsOnce() {
        if (migratedDurableSessionDirs) return
        migratedDurableSessionDirs = true
        val legacyRoot = File(context.cacheDir, ARK_SESSION_ROOT)
        if (!legacyRoot.isDirectory) return
        runCatching {
            legacyRoot.listFiles()?.forEach { legacy ->
                if (!legacy.isDirectory) return@forEach
                // Throwaway sidecar dirs are rebuilt on demand; never migrate them.
                if (legacy.name.startsWith("tmp-rescan-")) return@forEach
                val dest = File(arkSessionRootDir(), legacy.name)
                val legacyReusable = hasReusableBarkDb(legacy)
                if (dest.exists() && hasReusableBarkDb(dest)) {
                    migrateLegacyOnchainDir(legacy, legacy.name)
                    deleteSessionDataDir(legacy)
                    return@forEach
                }
                if (dest.exists()) deleteSessionDataDir(dest)
                val moved =
                    runCatching {
                        if (legacy.renameTo(dest)) {
                            true
                        } else {
                            legacy.copyRecursively(dest, overwrite = true)
                            true
                        }
                    }.getOrDefault(false)
                if (moved && (hasReusableBarkDb(dest) || !legacyReusable)) {
                    migrateLegacyOnchainDir(dest, legacy.name)
                    deleteSessionDataDir(legacy)
                } else if (!moved) {
                    // Leave the legacy dir for the next attempt.
                    if (dest.exists() && !hasReusableBarkDb(dest)) deleteSessionDataDir(dest)
                }
            }
            // Old pre-wipe safety copies are still useful; move them to durable storage.
            val legacyBackups = File(context.cacheDir, ARK_SESSION_BACKUP_ROOT)
            if (legacyBackups.isDirectory) {
                legacyBackups.listFiles()?.forEach { dir ->
                    if (!dir.isDirectory) return@forEach
                    val dest = File(arkSessionBackupRootDir(), dir.name)
                    if (!dest.exists()) runCatching { dir.renameTo(dest) }
                }
                if (legacyBackups.listFiles().isNullOrEmpty()) {
                    runCatching { legacyBackups.deleteRecursively() }
                }
            }
        }.onFailure {
            SecureLog.w(TAG, "Ark cache session migration failed - ${publicError(it)}")
        }
    }

    /** Move the legacy nested `onchain/` DB out of a session dir into durable storage. */
    private fun migrateLegacyOnchainDir(sessionDir: File, walletId: String) {
        val source = File(sessionDir, "onchain")
        if (!source.isDirectory) return
        val sourceDb = File(source, ArkWalletDataPack.DB_FILE_NAME)
        if (!sourceDb.isFile || sourceDb.length() < MIN_REUSABLE_BARK_DB_BYTES) return
        val dest = onchainDataDirForWallet(walletId)
        if (dest.exists() && File(dest, ArkWalletDataPack.DB_FILE_NAME).isFile) return
        runCatching {
            if (dest.exists()) dest.deleteRecursively()
            if (!source.renameTo(dest)) {
                source.copyRecursively(dest, overwrite = true)
                source.deleteRecursively()
            }
        }
    }

    private fun purgeLegacyDurableArkDirsOnce() {
        if (purgedLegacyDurableArkDirs) return
        purgedLegacyDurableArkDirs = true
        runCatching {
            legacyDurableArkRoot().takeIf { it.exists() }?.deleteRecursively()
        }
        runCatching {
            File(context.filesDir, LEGACY_AUTO_BACKUP_DIR).takeIf { it.exists() }?.deleteRecursively()
        }
    }

    /**
     * Resolve the working Bark datadir for this open.
     * Reuses `filesDir/ark-session/<walletId>` when present so cold start skips mailbox recovery.
     * Post-import - consume [pendingImportSessionDir] once.
     *
     * @return the dir plus true when the consumed import requires a mailbox scan.
     */
    private fun takeSessionDataDirForOpen(walletId: String, generation: Long): Pair<File, Boolean> {
        purgeLegacyDurableArkDirsOnce()
        val pending = pendingImportSessionDir
        val pendingId = pendingImportWalletId
        if (pending != null && pendingId == walletId && pending.isDirectory) {
            val forceScan = pendingImportForceMailboxScan
            pendingImportSessionDir = null
            pendingImportWalletId = null
            pendingImportForceMailboxScan = false
            // Normalize import into the stable wallet path when the install used a temp dir.
            val stable = sessionDataDirForWallet(walletId)
            val dir =
                if (pending.absolutePath == stable.absolutePath) {
                    pending
                } else {
                    backupSessionDirBeforeWipe(walletId, stable, SESSION_BACKUP_REASON_IMPORT)
                    deleteSessionDataDir(stable)
                    if (pending.renameTo(stable)) {
                        stable
                    } else {
                        // Fallback - copy tree then drop temp.
                        runCatching {
                            pending.copyRecursively(stable, overwrite = true)
                            deleteSessionDataDir(pending)
                            stable
                        }.getOrElse {
                            pending
                        }
                    }
                }
            sessionDataDir = dir
            sessionWalletId = walletId
            return dir to forceScan
        }
        // Drop a stale pending import for another wallet / failed prior open.
        if (pending != null) {
            pendingImportSessionDir = null
            pendingImportWalletId = null
            pendingImportForceMailboxScan = false
            // Only delete if it is not another wallet's stable cache dir.
            if (pendingId.isNullOrBlank() || pending != sessionDataDirForWallet(pendingId)) {
                deleteSessionDataDir(pending)
            }
        }
        val dir = ensureSessionDataDir(walletId)
        sessionDataDir = dir
        sessionWalletId = walletId
        return dir to false
    }

    /** Active session dir for [walletId], if any (export/auto-backup while loaded). */
    private fun activeSessionDataDir(walletId: String): File? =
        sessionDataDir?.takeIf { sessionWalletId == walletId && it.isDirectory }

    fun serverConfig(): ArkServerConfig =
        ArkServerConfig(
            serverAddress = secureStorage.getArkServerAddress(),
            esploraAddress = secureStorage.getArkEsploraAddress(),
        )

    fun isEligible(walletId: String): Boolean {
        val meta = secureStorage.getWalletMetadata(walletId) ?: return false
        return !meta.isWatchOnly &&
            meta.seedFormat == SeedFormat.BIP39 &&
            meta.policyType == WalletPolicyType.SINGLE_SIG &&
            secureStorage.getMnemonic(walletId) != null
    }

    suspend fun loadWallet(
        walletId: String,
        forceMailbox: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        sessionOperationMutex.withLock { loadWalletInner(walletId, forceMailbox) }
    }

    private suspend fun loadWalletInner(walletId: String, forceMailbox: Boolean) =
        withContext(Dispatchers.IO) {
            // Move the old cacheDir session (and nested on-chain DB) to durable
            // filesDir before any open/delete path looks at the new roots.
            migrateLegacyCacheSessionDirsOnce()
            // Backstop for a delete interrupted while its handle was parked.
            purgeOrphanSessionDirsOnce()
            // Single-session invariant - only the selected wallet may be loaded. Direct
            // repository callers (refresh reopen, delayed reopen timers) must never
            // resurrect a wallet that is no longer selected. Check before touching
            // [loadGeneration] so a refused load cannot abort a legitimate one.
            if (walletId != secureStorage.getActiveWalletId()) {
                SecureLog.w(TAG, "Ark load refused - not the active wallet")
                return@withContext
            }
            // Capture generation before any suspend so a timed-out prior load is discarded.
            val generation = loadGeneration.incrementAndGet()
            // Fresh session attempt - prior transport failures belong to the old one.
            arkTransportFailureStreak = 0

            // Fast path - already live - always re-hydrate from ASP (not local-DB-only).
            val sessionDirForCheck = sessionDataDirForWallet(walletId)
            val needsMailboxReopen =
                forceMailbox &&
                    ArkMailboxRecoveryPolicy.shouldWipeForForcedMailboxRescan(
                        hasReusableDb = hasReusableBarkDb(sessionDirForCheck),
                    )
            val forceReopen = pendingForcedSessionReopen
            val alreadyLive =
                !forceReopen &&
                    !needsMailboxReopen &&
                    hasReusableBarkDb(sessionDirForCheck) &&
                    mutex.withLock {
                        if (generation != loadGeneration.get()) return@withLock true
                        _loadedWalletId.value == walletId && wallet != null && _isConnected.value
                    }
            // Consume the forced-reopen request only once this load commits to a
            // full reopen or an already-live hydrate. Generation bails above leave
            // it armed so a dead handle is still retried.
            if (!alreadyLive) pendingForcedSessionReopen = false
            if (alreadyLive && !shouldRetryOnchainReopen(walletId)) {
                val snap =
                    mutex.withLock {
                        if (generation != loadGeneration.get()) return@withContext
                        wallet to onchainWallet
                    }
                val live = snap.first ?: return@withContext
                nativeCall(live) { hydrateFromAspOutsideLock(
                    reason = "reload",
                    expectedWallet = live,
                    onchain = snap.second,
                    generation = generation,
                    walletId = walletId,
                    attemptBoard = false,
                    indicateSync = true,
                ) }
                return@withContext
            }
            if (alreadyLive) {
                // Off-chain-only session with a BIP39 wallet - full re-open to retry on-chain.
                SecureLog.w(TAG, "Ark reload - off-chain-only session - retrying on-chain open")
            }

            if (!isEligible(walletId)) {
                mutex.withLock {
                    if (generation != loadGeneration.get()) return@withLock
                    _arkState.value =
                        ArkWalletState(
                            walletId = walletId,
                            isInitialized = true,
                            error = localizedString(R.string.ark_error_requires_bip39_wallet),
                        )
                }
                return@withContext
            }

            // Unload previous wallet; detach + join background work outside the mutex
            // (exit ops lock in the opposite order), dispose native handles outside
            // it too so the next open is not blocked on slow Bark close.
            // Capture rescan-blocking activity BEFORE unload clears tracking - a
            // session-DB wipe below must not strand an in-flight refresh/exit.
            var rescanBlockedAtEntry = false
            // Set once the session dir for this open is known - a fresh Bark DB has no
            // VTXO address keys, so previously revealed indices must be re-derived
            // after open (see restoreVtxoKeysLocked) before the mailbox replays.
            var keyRestoreNeeded = false
            val detached =
                mutex.withLock {
                    if (generation != loadGeneration.get()) return@withContext
                    rescanBlockedAtEntry = hasMailboxRescanBlockingActivity(_arkState.value)
                    detachBackgroundJobsLocked()
                }
            val backgroundBusy = joinDetachedJobs(detached)
            if (generation != loadGeneration.get()) return@withContext
            val staleHandles =
                mutex.withLock {
                    if (generation != loadGeneration.get()) return@withLock null
                    unloadLocked(disposeHandles = false, backgroundBusy = backgroundBusy)
                }
            if (staleHandles != null) {
                disposeBarkHandles(staleHandles.first, staleHandles.second)
                stopEsploraRelays()
            }
            if (generation != loadGeneration.get()) return@withContext

            // Esplora preflight is pure network - run outside the mutex (parallel probes).
            if (unattachedBarkHandles?.wallet?.let { nativeBusy(it) } == true) {
                // Old relays hold the busy native call open; cut them, then wait boundedly.
                stopEsploraRelays()
                _isConnecting.value = true
                var waited = 0L
                while (waited < PARKED_HANDLE_WAIT_MS &&
                    generation == loadGeneration.get() &&
                    unattachedBarkHandles?.wallet?.let { nativeBusy(it) } == true
                ) {
                    delay(250.milliseconds)
                    waited += 250
                }
                if (generation != loadGeneration.get()) return@withContext
            }
            if (unattachedBarkHandles?.wallet?.let { nativeBusy(it) } == true) {
                markLoadFailed(walletId, localizedString(R.string.ark_error_load_failed))
                scheduleDatadirLockReopen(walletId)
                return@withContext
            }
            _isConnecting.value = true
            mutex.withLock {
                if (generation == loadGeneration.get()) {
                    applyLoadingArkStateLocked(walletId)
                    // Paint last receive addresses immediately so Receive is not blocked on Bark open.
                    primeCachedReceiveStateLocked(walletId)
                }
            }
            beginSyncSpinner()
            try {
            val credentials =
                try {
                    resolveBarkCredentials(walletId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation != loadGeneration.get()) return@withContext
                    markLoadFailed(walletId, publicError(e))
                    return@withContext
                }
            // Stable session dir (or post-import). Reused across cold starts without rescanning.
            val openPlan =
                prepareSessionDirForOpen(
                    walletId,
                    generation,
                    forceMailbox = forceMailbox,
                    rescanBlockedAtEntry = rescanBlockedAtEntry,
                )
            val sessionDir = openPlan.sessionDir
            val expectedMailboxScan = openPlan.createIfNotExists && !openPlan.skipRecovery
            lastOpenExpectedMailbox = expectedMailboxScan
            // Fresh session DB (seed import, rebuild, or forced rescan) - Bark's receive
            // path trusts DB-stored keys only, so re-derive any indices previously revealed
            // on this install before the mailbox replays.
            keyRestoreNeeded = openPlan.createIfNotExists
            val datadir = sessionDir.absolutePath
            val openEndpoints = probeArkOpenEndpoints()
            if (generation != loadGeneration.get()) return@withContext
            if (!openEndpoints.aspReachable && openPlan.createIfNotExists) {
                markLoadFailed(walletId, localizedString(R.string.ark_error_asp_unreachable))
                return@withContext
            }
            val esploraOrder = openEndpoints.esploraOrder
            if (esploraOrder.isEmpty()) {
                markLoadFailed(walletId, localizedString(R.string.ark_error_chain_source))
                return@withContext
            }
            // ASP is live - pill goes Connected. Sync spinner stays until attach + local paint.
            mutex.withLock {
                if (generation == loadGeneration.get() && openEndpoints.aspReachable) {
                    markArkServerLiveLocked(walletId)
                }
            }

            var openedHandles: OpenedArkWallet? = null
            try {
                val opened =
                    openBarkWalletWithFallbacks(
                        credentials = credentials,
                        datadir = datadir,
                        esploraOrder = esploraOrder,
                        createIfNotExists = openPlan.createIfNotExists,
                        skipRecovery = openPlan.skipRecovery,
                        onchainDatadir = onchainDataDirForWallet(walletId).absolutePath,
                    )
                openedHandles = opened
                if (generation != loadGeneration.get()) {
                    disposeBarkHandles(opened.wallet, opened.onchain)
                    openedHandles = null
                    // Keep stable cache dir for the next open of this wallet.
                    if (sessionDataDir == sessionDir) detachSessionDataDirLocked()
                    return@withContext
                }
                // Attach + mint receive addresses under a short lock. Heavy local refresh runs
                // after releasing [mutex] so Receive/send are not blocked on history/Esplora.
                val attached =
                    mutex.withLock {
                        if (generation != loadGeneration.get()) {
                            false
                        } else {
                            val claimed =
                                nativeHandleMutex.withLock {
                                    if (opened.wallet === closedUnattachedWallet) {
                                        false
                                    } else {
                                        if (unattachedBarkHandles?.wallet === opened.wallet) {
                                            unattachedBarkHandles = null
                                        }
                                        wallet = opened.wallet
                                        onchainWallet = opened.onchain
                                        true
                                    }
                                }
                            if (!claimed) return@withLock false
                            sessionRetiring = false
                            _loadedWalletId.value = walletId
                            refreshParticipations.clear()
                            secureStorage.getArkRefreshParticipations(walletId).forEach {
                                refreshParticipations[it.operationId] = it
                            }
                            saveRefreshParticipationsLocked()
                            // Prefer live pointer (may be a recreated stable dir after corrupt reopen).
                            sessionDataDir =
                                sessionDataDir?.takeIf { it.isDirectory }
                                    ?: sessionDir
                            sessionWalletId = walletId
                            aspHydratedWalletId = null
                            loadLabelsLocked(walletId)
                            loadPresignedExitPlanLocked(walletId)
                            startNotificationsLocked(opened.wallet)
                            _isConnected.value = openEndpoints.aspReachable
                            _isConnecting.value = false
                            runCatching { opened.wallet.runDaemon() }
                            if (keyRestoreNeeded) {
                                // Fresh DB - re-derive revealed keys before the mailbox
                                // replays, or unprocessed payments are refused as
                                // unowned and stall the mailbox indefinitely.
                                runCatching { nativeCall(opened.wallet) {
                                    restoreVtxoKeysLocked(opened.wallet, walletId)
                                } }
                                    .onFailure {
                                        SecureLog.w(
                                            TAG,
                                            "Ark VTXO key restore failed - ${publicError(it)}",
                                        )
                                    }
                            }
                            publishReceiveAddressesFastLocked(walletId)
                            _arkState.value =
                                _arkState.value.copy(
                                    aspHydrated = false,
                                )
                            true
                        }
                    }
                if (!attached || generation != loadGeneration.get()) {
                    val drop =
                        mutex.withLock {
                            if (wallet === opened.wallet) {
                                wallet = null
                                onchainWallet = null
                            }
                            val notif =
                                notificationJob.takeIf { notificationWallet === opened.wallet }
                            if (notif != null) {
                                notificationJob = null
                                notificationWallet = null
                            }
                            Triple(opened.wallet, opened.onchain, notif)
                        }
                    drop.third?.let { job ->
                        job.cancel()
                        withTimeoutOrNull(ARK_JOB_JOIN_TIMEOUT_MS.milliseconds) { job.join() }
                    }
                    // Cancel cannot interrupt blocking Bark FFI - if the collector is
                    // still inside notificationsFlow, closing now SIGABRTs. Park and
                    // let the reaper dispose once native goes quiet (same as unload).
                    val collectorStillActive = drop.third?.isCompleted == false
                    if (collectorStillActive) {
                        SecureLog.w(
                            TAG,
                            "Ark superseded attach - collector still active - parking handles",
                        )
                        mutex.withLock {
                            val stale = unattachedBarkHandles
                            if (stale != null && stale.wallet !== drop.first) {
                                unattachedBarkHandles = null
                                eventScope.launch {
                                    nativeHandleMutex.withLock {
                                        disposeOpenedArkWalletLocked(stale)
                                    }
                                }
                            }
                            unattachedBarkHandles = OpenedArkWallet(drop.first, drop.second)
                            scheduleParkedHandlesReap()
                            if (sessionDataDir == sessionDir) detachSessionDataDirLocked()
                        }
                    } else {
                        disposeBarkHandles(drop.first, drop.second)
                        mutex.withLock {
                            if (sessionDataDir == sessionDir) detachSessionDataDirLocked()
                        }
                    }
                    openedHandles = null
                    return@withContext
                }
                openedHandles = null
                datadirLockReopenAttempts = 0
                sessionDbReopenAttempts = 0
                cancelDatadirLockReopen()
                cancelSessionDbReopen()
                // Session Bark paint only - ASP/mailbox hydrate runs in post-open.
                mutex.withLock {
                    if (generation != loadGeneration.get() || wallet !== opened.wallet) return@withLock
                    refreshStateLocked(sync = false, attemptBoard = false)
                    _arkState.value =
                        _arkState.value.copy(
                            aspHydrated = false,
                        )
                }
                if (openEndpoints.aspReachable) {
                    schedulePostOpenSync(
                        generation = generation,
                        walletId = walletId,
                        openedWallet = opened.wallet,
                        expectedInitialMailboxScan = expectedMailboxScan,
                        runImportSidecarRescan = openPlan.runImportSidecarAfterOpen,
                    )
                }
            } catch (e: CancellationException) {
                openedHandles?.let { disposeBarkHandles(it.wallet, it.onchain) }
                if (sessionDataDir == sessionDir) detachSessionDataDirLocked()
                throw e
            } catch (e: Exception) {
                openedHandles?.let { disposeBarkHandles(it.wallet, it.onchain) }
                if (sessionDataDir == sessionDir) detachSessionDataDirLocked()
                if (generation != loadGeneration.get()) return@withContext
                val msg = publicError(e)
                SecureLog.w(TAG, "Ark load failed for wallet - $msg")
                markLoadFailed(walletId, msg)
                if (generation == loadGeneration.get()) {
                    when {
                        isDatadirLockError(e) -> scheduleDatadirLockReopen(walletId)
                        isSessionDbError(e) -> scheduleSessionDbReopen(walletId)
                    }
                }
            }
            } finally {
                endSyncSpinner()
            }
        }

    suspend fun unloadWallet() =
        withContext(Dispatchers.IO) {
            // Invalidate any in-flight Wallet.open so a timed-out prior load
            // can never attach/resurrect after this explicit unload.
            loadGeneration.incrementAndGet()
            val detached = mutex.withLock { detachBackgroundJobsLocked() }
            val backgroundBusy = joinDetachedJobs(detached)
            mutex.withLock { unloadLocked(backgroundBusy = backgroundBusy) }
            flushPendingDeleteSessionWallets()
        }

    /** Background job refs detached under [mutex] for [joinDetachedJobs]. */
    private data class DetachedArkJobs(
        val postOpen: Job?,
        val stale: List<Job>,
        val quotes: List<Job>,
    )

    /**
     * Caller holds [mutex]. Cancels background jobs and detaches their refs so
     * [joinDetachedJobs] can wait outside [mutex].
     */
    private suspend fun detachBackgroundJobsLocked(): DetachedArkJobs {
        sessionRetiring = true
        wallet?.let { nativeOperations.retire(it) }
        val postOpen = postOpenSyncJob
        postOpenSyncJob = null
        lightningReceiveWatchJob?.cancel()
        val watch = lightningReceiveWatchJob
        lightningReceiveWatchJob = null
        receiveLightningBaselineSats = -1L
        val staleJobs =
            listOfNotNull(
                notificationJob,
                deferredBoardJob,
                autoRefreshJob,
                autoDbBackupJob,
                manualRefreshJob,
            )
        notificationJob = null
        notificationWallet = null
        deferredBoardJob = null
        autoRefreshJob = null
        autoDbBackupJob = null
        manualRefreshJob = null
        emergencyExitFeeQuoteJob?.cancel()
        remainingExitTransactionsJob?.cancel()
        val quotes =
            listOfNotNull(
                emergencyExitFeeQuoteJob,
                remainingExitTransactionsJob,
                presignExitJob,
                watch,
            )
        emergencyExitFeeQuoteJob = null
        remainingExitTransactionsJob = null
        presignExitJob = null
        postOpen?.cancel()
        staleJobs.forEach { it.cancel() }
        wallet?.let { retiringJobs[it] = listOfNotNull(postOpen) + staleJobs + quotes }
        return DetachedArkJobs(postOpen, staleJobs, quotes)
    }

    /**
     * Joins detached jobs WITHOUT holding [mutex], then reports whether native
     * code may still be in flight. Never wait here under [mutex] - exit ops take
     * locks in the opposite order (exitOperationMutex → mutex), so joining
     * while holding [mutex] wedges unload against an in-flight exit, and
     * cancellation cannot interrupt a blocking Bark FFI call anyway - closing
     * while a job is inside the native lib aborts the process.
     */
    private suspend fun joinDetachedJobs(detached: DetachedArkJobs): Boolean {
        // Post-open ASP sync can run longer than notification collectors; give it
        // more time so DB import does not dispose mid-sync (SIGABRT).
        withTimeoutOrNull(ARK_POST_OPEN_JOIN_TIMEOUT_MS.milliseconds) { detached.postOpen?.join() }
        withTimeoutOrNull(ARK_JOB_JOIN_TIMEOUT_MS.milliseconds) { detached.stale.joinAll() }
        // Fee quotes and the receive watch run blocking Bark FFI - join before
        // any close/dispose below.
        withTimeoutOrNull(ARK_JOB_JOIN_TIMEOUT_MS.milliseconds) { detached.quotes.joinAll() }
        withTimeoutOrNull(ARK_POST_OPEN_JOIN_TIMEOUT_MS.milliseconds) {
            exitOperationMutex.withLock { }
        }
        return detached.postOpen?.isCompleted == false ||
            detached.stale.any { !it.isCompleted } ||
            detached.quotes.any { !it.isCompleted } ||
            exitOperationMutex.isLocked
    }

    suspend fun refreshState(
        indicateSync: Boolean = true,
        maxWaitMs: Long? = null,
    ) =
        withArkContext(maxWaitMs = maxWaitMs) withContext@{
            // Always hydrate from ASP outside [mutex] so send/review is not stuck behind
            // heartbeat / maintenance, and local Bark DB is never treated as source of truth.
            data class RefreshSnap(
                val wallet: Wallet,
                val onchain: OnchainWallet?,
                val walletId: String,
                val generation: Long,
            )
            val snapshot =
                mutex.withLock {
                    val w = wallet
                    val id = _loadedWalletId.value.orEmpty().ifBlank { _arkState.value.walletId.orEmpty() }
                    if (w == null) {
                        return@withLock null
                    }
                    RefreshSnap(
                        wallet = w,
                        onchain = onchainWallet,
                        walletId = id,
                        generation = loadGeneration.get(),
                    )
                }
            if (snapshot == null) {
                val retryId =
                    _loadedWalletId.value.orEmpty().ifBlank { _arkState.value.walletId.orEmpty() }
                if (
                    retryId.isNotBlank() &&
                    isEligible(retryId) &&
                    !_isConnected.value &&
                    !_isConnecting.value
                ) {
                    SecureLog.w(TAG, "Ark refresh - no live session - reopening")
                    loadWallet(retryId)
                }
                return@withContext
            }
            if (snapshot.walletId.isBlank()) return@withContext
            if (shouldRetryOnchainReopen(snapshot.walletId)) {
                // Off-chain-only session - boarding no-ops until the on-chain wallet opens.
                // Never call loadWallet() here - refreshState already holds
                // sessionOperationMutex (withArkContext) and loadWallet re-acquires it,
                // which deadlocks the whole Ark session. Schedule the reload so it starts
                // after this block releases the session lock.
                SecureLog.w(TAG, "Ark refresh - off-chain-only session - retrying on-chain open")
                // shouldRetry... consumed the debounce above; force the scheduled
                // load to actually reopen instead of taking the already-live hydrate path.
                pendingForcedSessionReopen = true
                eventScope.launch { loadWallet(snapshot.walletId) }
                return@withContext
            }
            if (indicateSync) beginSyncSpinner()
            try {
                mutex.withLock {
                    if (wallet === snapshot.wallet) {
                        refreshStateLocked(sync = false, attemptBoard = false)
                    }
                }
            } finally {
                if (indicateSync) endSyncSpinner()
            }
            hydrateFromAspOutsideLock(
                reason = "refresh",
                expectedWallet = snapshot.wallet,
                onchain = snapshot.onchain,
                generation = snapshot.generation,
                walletId = snapshot.walletId,
                attemptBoard = false,
                indicateSync = false,
            )
            // Opt-in auto-board only (default off).
            if (secureStorage.isArkAutoBoardEnabled()) {
                scheduleDeferredBoardAttempts()
            }
        }

    private fun isArkStateVisiblyEmptyLocked(): Boolean =
        _arkState.value.spendableSats == 0L &&
            _arkState.value.needsRefreshSats == 0L &&
            _arkState.value.pendingInRoundSats == 0L &&
            _arkState.value.pendingBoardSats == 0L &&
            _arkState.value.pendingExitSats == 0L &&
            _arkState.value.pendingArkoorSendSats == 0L &&
            _arkState.value.pendingOffboardSats == 0L &&
            _arkState.value.pendingLightningSendSats == 0L &&
            _arkState.value.claimableLightningReceiveSats == 0L &&
            _arkState.value.movements.isEmpty() &&
            _arkState.value.vtxos.isEmpty() &&
            !_arkState.value.hasInboundDeposit

    /**
     * Manual Wallet Management full sync - open-time mailbox report (if any) + ASP hydrate.
     * Normal open already hydrates from ASP; this path also surfaces RecoveryReport details.
     * A missing report after a scan was expected (skeleton DB / cancelled first open) forces
     * a wipe + reopen so Bark actually runs mailbox recovery.
     */
    suspend fun runMailboxRecoveryFullSync() =
        withArkContext withContext@{
            data class Snap(
                val wallet: Wallet,
                val onchain: OnchainWallet?,
                val walletId: String,
                val generation: Long,
            )
            suspend fun currentSnapOrNull(): Snap? =
                mutex.withLock {
                    val w = wallet ?: return@withLock null
                    val id = _loadedWalletId.value.orEmpty()
                    if (id.isBlank()) return@withLock null
                    Snap(
                        wallet = w,
                        onchain = onchainWallet,
                        walletId = id,
                        generation = loadGeneration.get(),
                    )
                }
            val snapshot = currentSnapOrNull()
            if (snapshot == null) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                _events.tryEmit(
                    ArkEvent.MailboxRecoveryFailed(
                        message = localizedString(R.string.ark_error_wallet_not_loaded),
                        supported = false,
                    ),
                )
                return@withContext
            }
            _lifecycleState.value = ArkLifecycleState.InProgress
            try {
                val recovery =
                    runMailboxRecoverySteps(
                        w = snapshot.wallet,
                        onchain = snapshot.onchain,
                        walletId = snapshot.walletId,
                    )
                // A failed scan with zero failedIds (transport/ASP error before IDs)
                // must force a real rescan - otherwise retrying repeats the error.
                val needsForcedMailbox =
                    (recovery.report == null || recovery.scanFailed) &&
                        (lastOpenExpectedMailbox || recovery.scanFailed)
                if (needsForcedMailbox) {
                    sidecarMailboxRescan(snapshot.walletId)
                    return@withContext
                }
                if (snapshot.generation != loadGeneration.get()) return@withContext
                hydrateFromAspOutsideLock(
                    reason = "mailbox-full-sync",
                    expectedWallet = snapshot.wallet,
                    onchain = snapshot.onchain,
                    generation = snapshot.generation,
                    walletId = snapshot.walletId,
                    attemptBoard = false,
                    indicateSync = true,
                )
                // Finish rounds this session didn't submit (restored backup):
                // re-attach tracking and drive forfeit/claim to completion.
                resumePendingRefreshRounds()
                maybeMarkMailboxScanned(recovery)
                val recoveredCount = recovery.report?.recovered?.vtxoIds?.size ?: 0
                val notApplied =
                    ArkMailboxRecoveryPolicy.recoveredButNotApplied(
                        recoveredCount = recoveredCount,
                        liveSpendableSats = _arkState.value.spendableSats,
                        liveVtxoCount = _arkState.value.vtxos.size,
                        livePendingSats =
                            _arkState.value.pendingInRoundSats +
                                _arkState.value.pendingBoardSats +
                                _arkState.value.pendingExitSats,
                        livePendingCount = _arkState.value.vtxosToRefresh.size,
                        liveClaimableCount = _arkState.value.claimableExitVtxos.size,
                    )
                if (notApplied) {
                    sidecarMailboxRescan(snapshot.walletId)
                    return@withContext
                }
                val report = recovery.report
                val success =
                    !notApplied &&
                        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
                            reportPresent = report != null,
                            isComplete = report?.isComplete == true,
                            scanWasExpected = lastOpenExpectedMailbox || needsForcedMailbox,
                            scanFailed = recovery.scanFailed,
                        )
                val detail =
                    when {
                        notApplied ->
                            localizedString(R.string.ark_mailbox_recovery_not_applied)
                        recovery.scanFailed ->
                            localizedString(R.string.ark_mailbox_recovery_scan_failed)
                        report != null -> report.toLocalizedSummary()
                        !success -> localizedString(R.string.ark_mailbox_recovery_no_report)
                        else -> localizedString(R.string.ark_mailbox_recovery_completed)
                    }
                if (!success) {
                    _lifecycleState.value = ArkLifecycleState.Error(detail)
                    _events.tryEmit(
                        ArkEvent.MailboxRecoveryFailed(
                            message = detail,
                            supported = true,
                        ),
                    )
                } else {
                    _lifecycleState.value = ArkLifecycleState.Completed(detail = detail)
                    _events.tryEmit(
                        ArkEvent.MailboxRecoveryCompleted(
                            supported = true,
                            detail = detail,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = publicError(e)
                _lifecycleState.value = ArkLifecycleState.Error(msg)
                _events.tryEmit(
                    ArkEvent.MailboxRecoveryFailed(
                        message = msg,
                        supported = true,
                    ),
                )
            }
        }

    /**
     * Non-destructive mailbox rescan ("sidecar") - opens a throwaway Bark
     * session in a temp dir - the seed scan runs because that DB is freshly
     * created - then merges anything it finds into the LIVE session via
     * [importVtxos]. The live session (round participations, locks, tracking
     * included) is never unloaded or wiped, so this is safe mid-round, unlike
     * a wipe-first [loadWallet] rescan. When the Bark release containing the
     * delegated-refresh recovery fix lands, this same path picks those outputs
     * up with no Ibis changes - server announces → scan finds → import merges.
     */
    data class SidecarRescanResult(
        val recovered: Int,
        val skipped: Int,
        val failed: Int,
        val detail: String,
        val success: Boolean = false,
        val scanFailed: Boolean = false,
        val importFailed: Boolean = false,
    )

    suspend fun sidecarMailboxRescan(walletId: String): SidecarRescanResult {
        val result = sidecarMailboxRescanInternal(walletId)
        recordMailboxRescan(walletId, result)
        return result
    }

    /** Persist the last rescan for the Manage VTXOs card and publish it live. */
    private fun recordMailboxRescan(walletId: String, result: SidecarRescanResult) {
        if (walletId.isBlank()) return
        val snapshot =
            ArkMailboxRescanSnapshot(
                timestampMs = System.currentTimeMillis(),
                success = result.success,
                recovered = result.recovered,
                skipped = result.skipped,
                failed = result.failed,
                detail = result.detail,
            )
        secureStorage.setArkMailboxRescanSnapshot(walletId, snapshot)
        if (_loadedWalletId.value == walletId || _arkState.value.walletId == walletId) {
            _lastMailboxRescan.value = snapshot
        }
    }

    private suspend fun sidecarMailboxRescanInternal(walletId: String): SidecarRescanResult =
        withArkContext withContext@{
            val sidecarStartedAt = System.nanoTime()
            fun fail(message: String): SidecarRescanResult {
                _lifecycleState.value = ArkLifecycleState.Error(message)
                _events.tryEmit(
                    ArkEvent.MailboxRecoveryFailed(message = message, supported = true),
                )
                SecureLog.w(
                    TAG,
                    "Ark sidecar rescan failed after " +
                        "${(System.nanoTime() - sidecarStartedAt) / 1_000_000}ms - $message",
                )
                return SidecarRescanResult(0, 0, 0, message, success = false)
            }
            val live = mutex.withLock { wallet }
            if (live == null || _loadedWalletId.value != walletId) {
                return@withContext fail(localizedString(R.string.ark_error_wallet_not_loaded))
            }
            // The button's own progress + result UI covers feedback.
            val credentials =
                try {
                    resolveBarkCredentials(walletId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext fail(publicError(e))
                }
            val endpoints = probeArkOpenEndpoints()
            if (!endpoints.aspReachable) {
                return@withContext fail(localizedString(R.string.ark_error_asp_unreachable))
            }
            if (endpoints.esploraOrder.isEmpty()) {
                return@withContext fail(localizedString(R.string.ark_error_chain_source))
            }
            // Must not collide with the stable dir or the "$walletId-" orphans
            // scrubbed on open; always removed in finally, even on failure.
            val tempDir = File(arkSessionRootDir(), "tmp-rescan-$walletId")
            runCatching {
                if (tempDir.exists()) tempDir.deleteRecursively()
            }
            tempDir.mkdirs()
            var temp: Wallet? = null
            val tempOpenStartedAt = System.nanoTime()
            try {
                temp =
                    try {
                        // Phase-2 equivalent (off-chain-only) - VTXO recovery
                        // needs no on-chain wallet. Never parked in
                        // unattachedBarkHandles and never daemon-run, so the
                        // live session cannot confuse it for its own.
                        val config = buildConfig(activeEsploraHttpBase())
                        nativeHandleMutex.withLock {
                            openBarkWallet(
                                mnemonicOrSeed = credentials.mnemonicOrSeed,
                                config = config,
                                datadir = tempDir.absolutePath,
                                onchain = null,
                                skipRecovery = false,
                                runDaemon = false,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        return@withContext fail(publicError(e))
                    }
                SecureLog.d(
                    TAG,
                    "Ark sidecar temp open/scan took " +
                        "${(System.nanoTime() - tempOpenStartedAt) / 1_000_000}ms",
                )
                val outcome =
                    runMailboxRecoverySteps(
                        w = temp,
                        onchain = null,
                        startDaemon = false,
                        walletId = walletId,
                    )
                // Also route VTXOs force-exited on-chain into the exit flow -
                // a sweep before this rescan must not end in a plain
                // "recovered" count with no exit work left.
                runCatching { temp.syncForceExitedVtxos() }
                val report = outcome.report
                // bark 0.8.0 seed recovery also rebuilds delegated round
                // participations whose round completed while this wallet was
                // deleted. Their outputs only become spendable once the normal
                // pending-round sync signs the forfeit and claims - the live
                // session has no record of them, so drive it in the throwaway
                // session before we treat the scan as complete.
                val roundRecoveredIds = completeRecoveredDelegatedRounds(temp)
                val reportRecoveredIds =
                    report?.recovered?.vtxoIds.orEmpty()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                val recoveredIds =
                    (reportRecoveredIds + roundRecoveredIds)
                        .filter { it.isNotEmpty() }
                        .distinct()
                // Round outputs the live wallet does not hold yet and the mailbox
                // report did not count - surface them as recovered so a round-only
                // recovery does not read as "recovered 0".
                val liveIdsBeforeImport =
                    runCatching { live.vtxos().map { it.id }.toSet() }
                        .getOrDefault(emptySet())
                val newRoundOutputs =
                    roundRecoveredIds.count {
                        it !in liveIdsBeforeImport && it !in reportRecoveredIds
                    }
                val recoveredForDisplay =
                    (report?.recovered?.vtxoIds?.size ?: 0) + newRoundOutputs
                var sidecarImportFailed = false
                if (recoveredIds.isNotEmpty()) {
                    // Import into LIVE only if the user hasn't switched wallets
                    // mid-scan; FFI stays outside mutex like other Bark calls.
                    val current = mutex.withLock { wallet }
                    if (current === live && _loadedWalletId.value == walletId) {
                        // A repeat rescan usually recovers the same VTXOs the live
                        // DB already holds. Skip encoding/re-importing those - the
                        // full-genesis import payload is the expensive part.
                        val liveIds =
                            runCatching { live.vtxos().map { it.id }.toSet() }
                                .getOrDefault(emptySet())
                        val newIds = recoveredIds.filter { it !in liveIds }
                        SecureLog.d(
                            TAG,
                            "Ark sidecar merge - recovered=${recoveredIds.size} " +
                                "alreadyHeld=${recoveredIds.size - newIds.size} " +
                                "new=${newIds.size}",
                        )
                        if (newIds.isNotEmpty()) {
                            val encodeds =
                                newIds.mapNotNull { id ->
                                    runCatching { temp.vtxoEncoded(id) }.getOrNull()
                                }
                            if (encodeds.size != newIds.size) sidecarImportFailed = true
                            if (encodeds.isNotEmpty()) {
                                val importArgs =
                                    ImportVtxoArgs(
                                        gapLimit =
                                            ArkMailboxRecoveryPolicy.recoveryKeyGapLimit(
                                                secureStorage.getArkMaxRevealedKeyIndex(walletId),
                                            ),
                                        // The throwaway scan just validated every
                                        // recovered VTXO with the server. Re-querying
                                        // each one here doubles the network cost of a
                                        // rescan; a later live sync reconciles any
                                        // state change.
                                        skipStatusCheck = false,
                                        allowPartial = true,
                                    )
                                val importStartedAt = System.nanoTime()
                                runCatching { live.importVtxos(encodeds, importArgs) }
                                    .onSuccess { imported ->
                                        val expected = newIds.toSet()
                                        val held =
                                            imported
                                                .map { it.trim() }
                                                .filter { it.isNotEmpty() }
                                                .toSet()
                                        if (!held.containsAll(expected)) {
                                            sidecarImportFailed = true
                                            SecureLog.w(
                                                TAG,
                                                "Ark sidecar import partial - " +
                                                    "expected=${expected.size} held=${held.size}",
                                            )
                                        }
                                    }
                                    .onFailure {
                                        sidecarImportFailed = true
                                        SecureLog.w(
                                            TAG,
                                            "Ark sidecar import failed - ${publicError(it)}",
                                        )
                                    }
                                SecureLog.d(
                                    TAG,
                                    "Ark sidecar import took " +
                                        "${(System.nanoTime() - importStartedAt) / 1_000_000}ms " +
                                        "new=${newIds.size}",
                                )
                            }
                        }
                    } else {
                        // Recovered IDs but the live session changed mid-scan:
                        // must not report success against another wallet.
                        sidecarImportFailed = true
                        SecureLog.w(
                            TAG,
                            "Ark sidecar import skipped - wallet switched " +
                                "recovered=${recoveredIds.size}",
                        )
                    }
                }
                val refreshStartedAt = System.nanoTime()
                mutex.withLock {
                    if (wallet === live && _loadedWalletId.value == walletId) {
                        // Local paint only - the import already wrote the VTXOs to
                        // the live DB. A full network sync here is redundant and
                        // can block for up to ARK_SYNC_TIMEOUT_MS (2 minutes).
                        refreshStateLocked(sync = false, attemptBoard = false)
                    }
                }
                SecureLog.d(
                    TAG,
                    "Ark sidecar state refresh took " +
                        "${(System.nanoTime() - refreshStartedAt) / 1_000_000}ms",
                )
                val liveState = mutex.withLock {
                    if (wallet === live && _loadedWalletId.value == walletId) _arkState.value else null
                }
                val detail =
                    when {
                        outcome.scanFailed ->
                            localizedString(R.string.ark_mailbox_recovery_scan_failed)
                        report != null -> report.toLocalizedSummary(recoveredForDisplay)
                        else -> localizedString(R.string.ark_mailbox_recovery_no_report)
                    }
                val success =
                    liveState != null &&
                        sessionWalletId == walletId &&
                        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
                            reportPresent = report != null,
                            isComplete = report?.isComplete == true,
                            scanFailed = outcome.scanFailed,
                            importFailed = sidecarImportFailed,
                            recoveredCount = recoveredForDisplay,
                            liveSpendableSats = liveState.spendableSats,
                            liveVtxoCount = liveState.vtxos.size,
                            livePendingSats =
                                liveState.pendingInRoundSats +
                                    liveState.pendingBoardSats +
                                    liveState.pendingExitSats,
                            livePendingCount = liveState.vtxosToRefresh.size,
                            liveClaimableCount = liveState.claimableExitVtxos.size,
                        )
                if (success) {
                    markMailboxScanned(sessionDataDir)
                    _lifecycleState.value = ArkLifecycleState.Completed(detail = detail)
                    _events.tryEmit(
                        ArkEvent.MailboxRecoveryCompleted(supported = true, detail = detail),
                    )
                } else {
                    _lifecycleState.value = ArkLifecycleState.Error(detail)
                    _events.tryEmit(
                        ArkEvent.MailboxRecoveryFailed(message = detail, supported = true),
                    )
                }
                SidecarRescanResult(
                    recovered = recoveredForDisplay,
                    skipped = report?.skipped?.vtxoIds?.size ?: 0,
                    failed = report?.failed?.vtxoIds?.size ?: 0,
                    detail = detail,
                    success = success,
                    scanFailed = outcome.scanFailed,
                    importFailed = sidecarImportFailed,
                ).also { result ->
                    SecureLog.w(
                        TAG,
                        "Ark sidecar rescan took " +
                            "${(System.nanoTime() - sidecarStartedAt) / 1_000_000}ms " +
                            "success=${result.success} recovered=${result.recovered} " +
                            "failed=${result.failed} importFailed=${result.importFailed}",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = publicError(e)
                _lifecycleState.value = ArkLifecycleState.Error(message)
                _events.tryEmit(
                    ArkEvent.MailboxRecoveryFailed(message = message, supported = true),
                )
                SidecarRescanResult(0, 0, 0, message, success = false)
            } finally {
                val t = temp
                if (t != null) {
                    runCatching { disposeBarkHandles(t, null) }
                }
                runCatching {
                    if (tempDir.exists()) tempDir.deleteRecursively()
                }
            }
        }

    /**
     * Finish round participations that a seed recovery rebuilt in the throwaway
     * session (bark 0.8.0+). A delegated refresh submitted before the wallet's
     * local state was lost only completes when the wallet signs the forfeit and
     * claims the round output; the regular pending-round sync does that. Bounded
     * and fail-open - on any error the caller falls back to the plain recovery
     * report.
     *
     * Returns the spendable VTXO ids the session now holds, so the caller can
     * merge them into the live session.
     */
    private suspend fun completeRecoveredDelegatedRounds(w: Wallet): List<String> {
        val rounds = runCatching { w.pendingRoundStates() }.getOrDefault(emptyList())
        if (rounds.isEmpty()) return emptyList()
        SecureLog.w(
            TAG,
            "Ark sidecar - finishing ${rounds.size} recovered round participation(s)",
        )
        for (attempt in 1..SIDECAR_ROUND_COMPLETION_ATTEMPTS) {
            runCatching { w.progressPendingRounds() }
                .onFailure {
                    SecureLog.w(TAG, "Ark sidecar progressPendingRounds failed - ${publicError(it)}")
                }
            runCatching { w.sync() }
                .onFailure {
                    SecureLog.w(TAG, "Ark sidecar round sync failed - ${publicError(it)}")
                }
            val remaining =
                runCatching { w.pendingRoundStates() }.getOrDefault(emptyList())
            if (remaining.isEmpty()) break
            if (attempt < SIDECAR_ROUND_COMPLETION_ATTEMPTS) {
                delay(SIDECAR_ROUND_COMPLETION_DELAY_MS.milliseconds)
            }
        }
        return runCatching {
            w.spendableVtxos()
                .map { it.id }
                .distinct()
        }.getOrDefault(emptyList())
    }

    fun isMailboxRecoverySupported(): Boolean = wallet != null

    /**
     * @param recoveredOverride counts outputs recovered outside the mailbox report
     *   buckets (bark 0.8.0 delegated-round outputs found via the round sync) so
     *   the summary does not read "recovered 0" when funds did arrive.
     */
    private fun RecoveryReport.toLocalizedSummary(
        recoveredOverride: Int = recovered.vtxoIds.size,
    ): String =
        localizedString(
            R.string.ark_mailbox_recovery_report_format,
            recoveredOverride,
            skipped.vtxoIds.size,
            // `failed` and `abandoned` are both "undecided, funds may be missing";
            // abandoned additionally exhausted bark's retry budget. Bark does not
            // retry `notFound` (server says unknown), so nothing is lost by hiding it.
            failed.vtxoIds.size + abandoned.vtxoIds.size,
            foreign.vtxoIds.size,
            exited.vtxoIds.size,
        )

    /**
     * Open-time seed-mailbox report + failed-id retry. Bark only produces a report on the
     * open that creates the local DB; subsequent opens return NotRun - ASP hydrate still runs.
     * A Failed status (bark-ffi 0.23+/bark 0.7.0 `recoveryStatus()`) means the scan errored
     * before producing a report, so funds may be missing until a retry.
     */
    private data class MailboxRecoveryOutcome(
        val report: RecoveryReport?,
        val scanFailed: Boolean,
    )

    private suspend fun runMailboxRecoverySteps(
        w: Wallet,
        onchain: OnchainWallet?,
        startDaemon: Boolean = true,
        walletId: String? = null,
    ): MailboxRecoveryOutcome {
        val startedAt = System.nanoTime()
        if (startDaemon) runCatching { w.runDaemon() }
        val status = runCatching { w.recoveryStatus() }.getOrNull()
        val scanFailed = status is RecoveryStatus.Failed
        if (scanFailed) {
            SecureLog.w(TAG, "Ark seed recovery scan failed - ${status.message}")
        }
        // Bark 0.7.x returns the open-time report with the Completed status. 0.9 adds
        // InProgress: a resumable, unfinished scan (failed ids stay locked and sync
        // resumes), so read its report too - but never as a Completed one.
        var recovery =
            (status as? RecoveryStatus.Completed)?.report
                ?: (status as? RecoveryStatus.InProgress)?.report
                ?: runCatching { w.recoveryReport() }.getOrNull()
        // Do not retry `failed` ids here - Bark's recover_from_mailbox already
        // retried them three times before returning the report. A fourth pass
        // repeats the same slow network failures and adds minutes to a rescan.
        // Foreign ids need a wider gap. Retry them once against every index this
        // install has revealed (or the cap on a fresh restore).
        val foreignIds = recovery?.foreign?.vtxoIds.orEmpty()
        if (foreignIds.isNotEmpty()) {
            val gapLimit =
                ArkMailboxRecoveryPolicy.recoveryKeyGapLimit(
                    walletId?.let { secureStorage.getArkMaxRevealedKeyIndex(it) } ?: -1,
                )
            SecureLog.w(
                TAG,
                "Ark recovery retrying ${foreignIds.size} foreign VTXO(s) with gap=$gapLimit",
            )
            recovery =
                retryRecoveryIds(
                    w = w,
                    recovery = recovery,
                    ids = foreignIds,
                    gapLimit = gapLimit,
                )
        }
        // Remember exited ids for the unrecovered-exit warning - mailbox recovery
        // restores spendable VTXOs only, never in-flight exits.
        lastMailboxExitedIds =
            recovery?.exited?.vtxoIds
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()
        // bark 0.9: a recovery that left some VTXOs undecided stays InProgress and
        // resumes on every sync. Drive it once here too - a transient server gap
        // at open time must not park those ids locked forever.
        if (status is RecoveryStatus.InProgress) {
            resumePendingRecoveryLocked(w)
            // `recoveryStatus()` is a static open-time snapshot; `pendingRecovery()`
            // reflects live checkpoint state (null once finished).
            val pendingAfterDrive = runCatching { w.pendingRecovery() }.getOrNull()
            if (pendingAfterDrive != null) {
                recovery = pendingAfterDrive
            } else if (recovery != null) {
                recovery =
                    recovery.copy(
                        failed = RecoveryBucket(emptyList(), 0u),
                        isComplete =
                            recovery.foreign.vtxoIds.isEmpty() &&
                                recovery.abandoned.vtxoIds.isEmpty(),
                    )
            }
        }
        SecureLog.d(
            TAG,
            "Ark mailbox steps (${walletId ?: "sidecar"}) took " +
                "${(System.nanoTime() - startedAt) / 1_000_000}ms " +
                "recovered=${recovery?.recovered?.vtxoIds?.size ?: 0} " +
                "failed=${recovery?.failed?.vtxoIds?.size ?: 0} " +
                "foreign=${recovery?.foreign?.vtxoIds?.size ?: 0}",
        )
        return MailboxRecoveryOutcome(report = recovery, scanFailed = scanFailed)
    }

    /**
     * Best-effort resume of a recovery from seed still checkpointed in SQLite (bark 0.9).
     * Uses `pendingRecovery()` (live state) rather than `recoveryStatus()` (open snapshot).
     */
    private suspend fun resumePendingRecoveryLocked(w: Wallet) {
        val pending = runCatching { w.pendingRecovery() }.getOrNull() ?: return
        SecureLog.d(
            TAG,
            "Ark resuming pending recovery from seed (failed=${pending.failed.vtxoIds.size})",
        )
        runCatching { w.syncPendingRecovery() }
            .onFailure {
                SecureLog.w(TAG, "Ark pending recovery drive failed - ${publicError(it)}")
            }
    }

    /**
     * Retry a recovery bucket and merge the retry-only report back into the full
     * report. Bark's `recoverVtxos` returns a fresh report for the supplied ids,
     * so replacing [recovery] would drop skipped/exited/foreign buckets.
     */
    private suspend fun retryRecoveryIds(
        w: Wallet,
        recovery: RecoveryReport?,
        ids: Collection<String>,
        gapLimit: UInt?,
    ): RecoveryReport? {
        val clean = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (recovery == null || clean.isEmpty()) return recovery
        return runCatching { w.recoverVtxos(clean, gapLimit) }
            .map { retry -> ArkMailboxRecoveryPolicy.mergeRecoveryReports(recovery, retry, clean) }
            .onFailure {
                SecureLog.w(TAG, "Ark recoverVtxos retry failed - ${publicError(it)}")
            }
            .getOrDefault(recovery)
    }

    private fun maybeMarkMailboxScanned(outcome: MailboxRecoveryOutcome) {
        maybeMarkMailboxScanned(outcome.report)
    }

    private fun maybeMarkMailboxScanned(recovery: RecoveryReport?) {
        // Never mark scanned without a successful hydrate - recovered==0 with no
        // live state would permanently suppress future rescans.
        if (aspHydratedWalletId != _loadedWalletId.value) return
        val mark =
            ArkMailboxRecoveryPolicy.shouldMarkMailboxScanned(
                reportPresent = recovery != null,
                recoveredCount = recovery?.recovered?.vtxoIds?.size ?: 0,
                liveSpendableSats = _arkState.value.spendableSats,
                liveVtxoCount = _arkState.value.vtxos.size,
                isComplete = recovery?.isComplete == true,
            )
        if (mark) markMailboxScanned(sessionDataDir)
    }

    /**
     * Post-open ASP hydrate after attach. Existing DBs run a regular refresh only
     * (`hydrateFromAspOutsideLock` -> `reconnectServer` + `sync`); seed-mailbox recovery
     * steps run only when [expectedInitialMailboxScan] is true (fresh seed DB creation).
     */
    private fun schedulePostOpenSync(
        generation: Long,
        walletId: String,
        openedWallet: Wallet,
        expectedInitialMailboxScan: Boolean,
        runImportSidecarRescan: Boolean = false,
    ) {
        postOpenSyncJob?.cancel()
        val onchainSnapshot = onchainWallet
        postOpenSyncJob =
            eventScope.launch {
                val self = coroutineContext[Job]
                try {
                    if (generation != loadGeneration.get()) return@launch
                    val recovery =
                        if (expectedInitialMailboxScan) {
                            nativeCall(openedWallet) {
                                runMailboxRecoverySteps(openedWallet, onchainSnapshot, walletId = walletId)
                            }
                        } else {
                            null
                        }
                    if (generation != loadGeneration.get()) return@launch
                    nativeCall(openedWallet) { hydrateFromAspOutsideLock(
                        reason = "post-open",
                        expectedWallet = openedWallet,
                        onchain = onchainSnapshot,
                        generation = generation,
                        walletId = walletId,
                        attemptBoard = false,
                        indicateSync = false,
                    ) }
                    // Pick up rounds submitted before a restore/rescan wiped
                    // Ibis-side tracking; silent unless a round needs driving.
                    nativeCall(openedWallet) { resumePendingRefreshRounds() }
                    if (generation != loadGeneration.get()) return@launch
                    if (recovery != null) {
                        if (recovery.scanFailed) {
                            // Fresh-seed scan failure must not paint silently - funds may
                            // be missing until a retry succeeds. Never mark scanned here.
                            val msg = localizedString(R.string.ark_mailbox_recovery_scan_failed)
                            _lifecycleState.value = ArkLifecycleState.Error(msg)
                            _events.tryEmit(
                                ArkEvent.MailboxRecoveryFailed(message = msg, supported = true),
                            )
                        } else {
                            maybeMarkMailboxScanned(recovery)
                        }
                    }
                    if (runImportSidecarRescan && generation == loadGeneration.get()) {
                        val result = sidecarMailboxRescan(walletId)
                        if (!result.success) {
                            SecureLog.w(
                                TAG,
                                "Ark post-import sidecar mailbox rescan incomplete - ${result.detail}",
                            )
                        }
                    }
                    // Opt-in auto-board only (default off).
                    if (
                        onchainSnapshot != null &&
                            generation == loadGeneration.get() &&
                            secureStorage.isArkAutoBoardEnabled()
                    ) {
                        scheduleDeferredBoardAttempts()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SecureLog.w(TAG, "Ark post-open ASP hydrate failed - ${publicError(e)}")
                } finally {
                    if (postOpenSyncJob === self) {
                        postOpenSyncJob = null
                    }
                }
            }
    }

    /**
     * Source of truth for normal operation - ASP via reconnectServer + sync (+ boards/exits/LN).
     * Local SQLite is updated as a working cache; SecureStorage snapshot is paint-only.
     * Bails when [generation] is superseded (import/unload).
     */
    private suspend fun hydrateFromAspOutsideLock(
        reason: String,
        expectedWallet: Wallet,
        onchain: OnchainWallet?,
        generation: Long,
        walletId: String,
        attemptBoard: Boolean,
        indicateSync: Boolean = true,
    ) {
        if (generation != loadGeneration.get()) return
        SecureLog.w(TAG, "Ark ASP hydrate ($reason) for $walletId")
        if (indicateSync) beginSyncSpinner()
        try {
            runCatching { expectedWallet.runDaemon() }
            var lastError: String? = null
            var lastSessionDbError = false
            var networkOk = false
        // Fresh enable is usually empty; one reconnectServer+sync is enough. Retry only
        // when the first pass failed or a known-nonempty wallet still looks empty.
        val maxAttempts =
            if (
                reason == "post-open" &&
                    !lastOpenExpectedMailbox &&
                    isArkStateVisiblyEmptyForWallet(walletId)
            ) {
                1
            } else {
                2
            }
        repeat(maxAttempts) { attempt ->
            if (generation != loadGeneration.get()) return
            val refreshOk =
                runCatching { expectedWallet.reconnectServer() }
                    .onFailure {
                        if (ArkSessionDbErrorPolicy.isSessionDbError(it)) lastSessionDbError = true
                        lastError = publicError(it)
                        SecureLog.w(TAG, "Ark hydrate reconnectServer[$attempt] - $lastError")
                    }
                    .isSuccess
            if (generation != loadGeneration.get()) return
            val syncOk =
                runCatching { expectedWallet.sync() }
                    .onFailure {
                        if (ArkSessionDbErrorPolicy.isSessionDbError(it)) lastSessionDbError = true
                        lastError = publicError(it)
                        SecureLog.w(TAG, "Ark hydrate sync[$attempt] - $lastError")
                    }
                    .isSuccess
            // Both legs must succeed to heal - sync-only success masks
            // reconnectServer degradation and pins the pill connected.
            if (refreshOk && syncOk) networkOk = true
            if (generation != loadGeneration.get()) return
            // Native on-chain wallet sync stays on the explicit boarding/transfer/
            // exit paths. A large Bark on-chain history can block this refresh for
            // minutes while holding the session lock; the Esplora crawl paints
            // deposit UTXOs without it.
            runCatching { expectedWallet.progressPendingRounds() }
            runCatching { expectedWallet.tryClaimAllLightningReceives(wait = false) }
            runCatching { expectedWallet.syncPendingBoards() }
            runCatching { expectedWallet.syncExits() }
            runCatching { expectedWallet.syncForceExitedVtxos() }
            mutex.withLock {
                if (generation != loadGeneration.get() || wallet !== expectedWallet) return@withLock
                if (attemptBoard && _isConnected.value && secureStorage.isArkAutoBoardEnabled()) {
                    runCatching { boardPendingOnchainFundsLocked(force = false) }
                }
                refreshStateLocked(sync = false, attemptBoard = false)
                if (networkOk) {
                    markAspHydratedLocked(walletId)
                    noteTransportResult(true)
                    SecureLog.w(
                        TAG,
                        "Ark hydrate ok ($reason#$attempt) " +
                            "spendable=${_arkState.value.spendableSats} " +
                            "vtxos=${_arkState.value.vtxos.size} " +
                            "movements=${_arkState.value.movements.size} " +
                            "onchain=${onchain != null} " +
                            "mailbox=${runCatching { expectedWallet.mailboxIdentifier() }.getOrNull()}",
                    )
                }
            }
            if (networkOk && !isArkStateVisiblyEmptyForWallet(walletId)) {
                return
            }
            if (attempt == 0 && maxAttempts > 1) delay(750L.milliseconds)
        }
        if (generation != loadGeneration.get()) return
        // Final publish even if still empty (ASP may legitimately have zero balance).
        mutex.withLock {
            if (generation != loadGeneration.get() || wallet !== expectedWallet) return@withLock
            if (!networkOk) {
                refreshStateLocked(sync = false, attemptBoard = false)
                noteTransportResult(false)
                _arkState.value =
                    _arkState.value.copy(
                        isSyncing = isSyncSpinnerHeld(),
                        aspHydrated = false,
                        error = lastError ?: _arkState.value.error,
                    )
                if (lastSessionDbError || ArkSessionDbErrorPolicy.isSessionDbError(lastError)) {
                    scheduleSessionDbReopen(walletId)
                }
            } else if (aspHydratedWalletId != walletId) {
                markAspHydratedLocked(walletId)
            }
            SecureLog.w(
                TAG,
                "Ark hydrate finished ($reason) empty=${isArkStateVisiblyEmptyLocked()} " +
                    "hydrated=${aspHydratedWalletId == walletId} " +
                    "spendable=${_arkState.value.spendableSats} " +
                    "server=${secureStorage.getArkServerAddress()} " +
                    "mailbox=${runCatching { expectedWallet.mailboxIdentifier() }.getOrNull()}",
            )
        }
        } finally {
            if (indicateSync) endSyncSpinner()
        }
    }

    private fun beginSyncSpinner() {
        syncSpinner.begin()
        if (!_arkState.value.isSyncing) {
            _arkState.value = _arkState.value.copy(isSyncing = true)
        }
        syncSpinnerTimeoutJob?.cancel()
        syncSpinnerTimeoutJob =
            eventScope.launch {
                delay(ARK_SYNC_SPINNER_MAX_MS.milliseconds)
                forceStopSyncSpinner()
            }
    }

    private fun endSyncSpinner() {
        if (syncSpinner.end() && _arkState.value.isSyncing) {
            _arkState.value = _arkState.value.copy(isSyncing = false)
        }
        if (!syncSpinner.isHeld()) {
            syncSpinnerTimeoutJob?.cancel()
            syncSpinnerTimeoutJob = null
        }
    }

    private fun forceStopSyncSpinner() {
        syncSpinner.reset()
        syncSpinnerTimeoutJob?.cancel()
        syncSpinnerTimeoutJob = null
        if (_arkState.value.isSyncing) {
            _arkState.value = _arkState.value.copy(isSyncing = false)
        }
    }

    private fun isSyncSpinnerHeld(): Boolean = syncSpinner.isHeld()

    private fun markAspHydratedLocked(walletId: String) {
        if (walletId.isBlank() || _loadedWalletId.value != walletId) return
        aspHydratedWalletId = walletId
        _arkState.value =
            _arkState.value.copy(
                isSyncing = isSyncSpinnerHeld(),
                isConnecting = false,
                isConnected = true,
                aspHydrated = true,
                error = null,
            )
    }

    private fun isArkStateVisiblyEmptyForWallet(walletId: String): Boolean {
        val state = _arkState.value
        if (state.walletId != walletId) return true
        return state.spendableSats == 0L &&
            state.needsRefreshSats == 0L &&
            state.pendingInRoundSats == 0L &&
            state.pendingBoardSats == 0L &&
            state.pendingExitSats == 0L &&
            state.pendingArkoorSendSats == 0L &&
            state.pendingOffboardSats == 0L &&
            state.pendingLightningSendSats == 0L &&
            state.claimableLightningReceiveSats == 0L &&
            state.movements.isEmpty() &&
            state.vtxos.isEmpty() &&
            !state.hasInboundDeposit
    }

    /**
     * Snapshot of Ark fund-risk for wallet-delete UI.
     * Uses live state when loaded, else the SecureStorage cache.
     */
    data class ArkDeleteRisk(
        val hasActivity: Boolean,
        val totalSats: Long,
        val hasPendingExits: Boolean,
        val hasClaimableExits: Boolean,
        val isBackupProtected: Boolean,
        val isOffchainOnly: Boolean,
    ) {
        val blocksDelete: Boolean
            get() = hasPendingExits || hasClaimableExits

        val warnsDelete: Boolean
            get() = hasActivity && !isBackupProtected
    }

    fun assessDeleteRisk(walletId: String): ArkDeleteRisk {
        if (walletId.isBlank()) {
            return ArkDeleteRisk(
                hasActivity = false,
                totalSats = 0L,
                hasPendingExits = false,
                hasClaimableExits = false,
                isBackupProtected = false,
                isOffchainOnly = false,
            )
        }
        // Prefer live in-memory state when this wallet is loaded; otherwise cache.
        // Warn-only (no hard block) - also treat an on-disk session DB as activity
        // so risk is still surfaced when Ark is disabled or the cache is empty.
        val state =
            _arkState.value.takeIf { it.walletId == walletId && _loadedWalletId.value == walletId }
                ?: _arkState.value.takeIf { it.walletId == walletId }
                ?: secureStorage.getArkWalletStateCache(walletId)
        val total = state?.totalSats ?: 0L
        val pending =
            ArkUnilateralExitPolicy.computeHasPendingExits(
                barkHasPending = state?.hasPendingExits == true,
                exitStates = state?.exitVtxos.orEmpty().map { it.state },
            )
        val claimable = state?.hasClaimableExits == true || (state?.claimableExitVtxos?.isNotEmpty() == true)
        val hasSessionDb = runCatching { hasReusableBarkDb(sessionDataDirForWallet(walletId)) }.getOrDefault(false)
        val activity = state?.hasVtxoActivity == true || total > 0L || pending || claimable || hasSessionDb
        // Off-chain-only (no Bark on-chain wallet) disables boarding AND unilateral
        // exit - the two escape hatches. Only flag on a known state (live or cache);
        // with no state at all the on-chain status is unknown, not degraded.
        val offchainOnly = state != null && !state.onchainWalletOpen
        return ArkDeleteRisk(
            hasActivity = activity,
            totalSats = total,
            hasPendingExits = pending || (state?.pendingExitSats ?: 0L) > 0L ||
                (_loadedWalletId.value == walletId && exitStateUnknown) ||
                secureStorage.getArkPendingClaim(walletId) != null ||
                // Exits the mailbox scan reported but this session cannot find: the
                // registration may only exist in the DB, so deleting it can strand
                // funds that are already leaving the Ark.
                state?.unrecoveredExitIds?.isNotEmpty() == true,
            hasClaimableExits = claimable,
            isBackupProtected = secureStorage.isArkDbBackupProtected(walletId),
            isOffchainOnly = offchainOnly,
        )
    }

    suspend fun deleteWalletData(walletId: String) =
        withContext(Dispatchers.IO) {
            // Ensure a legacy cache session is visible to the delete paths below.
            migrateLegacyCacheSessionDirsOnce()
            // Fail-closed - a delete mid-exit destroys the exit registration and the
            // claim ledger; the seed alone cannot recover in-progress exits. The UI
            // blocks this (assessDeleteRisk), but direct callers must not bypass it.
            // Check live Bark state when loaded, else cached state.
            val liveExitRisk =
                mutex.withLock {
                    val w = wallet.takeIf { _loadedWalletId.value == walletId }
                    if (w != null) {
                        runCatching {
                            val barkPending = w.hasPendingExits()
                            val liveStates =
                                runCatching {
                                    w.getExitVtxos().map { ArkBarkMappers.exitStateLabel(it.state) }
                                }.getOrDefault(emptyList())
                            val liveClaimable =
                                runCatching {
                                    w.getExitVtxos().any {
                                        ArkBarkMappers.exitStateLabel(it.state).contains(
                                            ArkBarkMappers.EXIT_CLAIMABLE,
                                            ignoreCase = true,
                                        )
                                    }
                                }.getOrDefault(false)
                            ArkUnilateralExitPolicy.computeHasPendingExits(barkPending, liveStates) ||
                                liveClaimable ||
                                _arkState.value.claimableExitVtxos.isNotEmpty() ||
                                // Already-exiting outputs this session cannot see live -
                                // deleting the DB may drop their only registration.
                                _arkState.value.unrecoveredExitIds.isNotEmpty()
                        }.getOrDefault(true)
                    } else {
                        null
                    }
                }
            if (liveExitRisk == true || assessDeleteRisk(walletId).blocksDelete) {
                throw Exception(localizedString(R.string.wallet_delete_ark_pending_exit))
            }
            // Invalidate in-flight opens/timers so delete cannot be resurrected.
            loadGeneration.incrementAndGet()
            purgeOrphanSessionDirsOnce()
            // Detach + join outside [mutex] (exit ops lock in the opposite order);
            // re-check under the final lock so a wallet attached in between is
            // left for its owner instead of being torn down here.
            val loaded = mutex.withLock { _loadedWalletId.value == walletId }
            var deferSessionDirDelete = false
            if (loaded) {
                mutex.withLock {
                    if (_loadedWalletId.value == walletId) {
                        val owner = wallet
                        // Local Bark calls only - fast, and fail-closed on error.
                        val safe = runCatching {
                            owner != null && !owner.hasPendingExits() &&
                                owner.getExitVtxos().none {
                                    ArkUnilateralExitPolicy.isActiveExitState(ArkBarkMappers.exitStateLabel(it.state))
                                } && owner.listClaimableExits().isEmpty() &&
                                owner.balance().pendingExitSats == 0uL &&
                                secureStorage.getArkPendingClaim(walletId) == null &&
                                _arkState.value.unrecoveredExitIds.isEmpty()
                        }.getOrDefault(false)
                        if (!safe) {
                            throw Exception(localizedString(R.string.wallet_delete_ark_pending_exit))
                        }
                    }
                }
                // Deletion must not block on a native sync that cancellation cannot
                // interrupt (a post-open ASP hydrate over Tor can take 30s+). Park
                // the handle instead; the parked-handle reaper closes it once it is
                // idle and then removes the session dir.
                mutex.withLock {
                    detachBackgroundJobsLocked()
                    if (_loadedWalletId.value == walletId) {
                        unloadLocked(disposeHandles = false, backgroundBusy = true)
                    }
                }
                // Cancelled jobs are joined by the reaper; never close under them.
                if (mutex.withLock { unattachedBarkHandles != null }) {
                    deferSessionDirDelete = true
                    pendingDeleteSessionWallets.add(walletId)
                    scheduleParkedHandlesReap()
                }
            }
            mutex.withLock {
                // A parked handle still finishing a native call owns the session
                // dir until the reaper closes it; defer that dir's deletion.
                if (unattachedBarkHandles?.wallet?.let { nativeOperations.isBusy(it) } == true) {
                    deferSessionDirDelete = true
                    pendingDeleteSessionWallets.add(walletId)
                    scheduleParkedHandlesReap()
                }
                if (pendingImportWalletId == walletId) {
                    deleteSessionDataDir(pendingImportSessionDir)
                    pendingImportSessionDir = null
                    pendingImportWalletId = null
                    pendingImportForceMailboxScan = false
                }
            }
            // Presigned exit plan is per wallet - drop it with the wallet.
            ArkExitPlanStorage.delete(context.filesDir, walletId)
            // Scrub any residue (legacy durable + stable/orphan session dirs for this wallet).
            runCatching {
                File(legacyDurableArkRoot(), walletId).takeIf { it.exists() }?.deleteRecursively()
            }
            if (!deferSessionDirDelete) {
                runCatching {
                    deleteSessionDataDir(sessionDataDirForWallet(walletId))
                }
                runCatching {
                    deleteSessionDataDir(onchainDataDirForWallet(walletId))
                }
            }
            runCatching {
                arkSessionRootDir()
                    .listFiles()
                    ?.filter { it.isDirectory && it.name.startsWith("$walletId-") }
                    ?.forEach { it.deleteRecursively() }
            }
            verifiedReceiveWallets.remove(walletId)
            if (onchainUtxoSnapshotWalletId == walletId) {
                onchainUtxoSnapshot = emptyList()
                onchainUtxoSnapshotWalletId = null
                onchainUtxoSnapshotAtMs = 0L
                onchainUtxoRefreshJob?.cancel()
                onchainUtxoRefreshJob = null
            }
            secureStorage.clearArkWalletStateCache(walletId)
            secureStorage.clearArkMovementJournal(walletId)
            secureStorage.clearArkFailedSends(walletId)
            synchronized(failedArkSends) {
                failedArkSends.removeAll { it.walletId == walletId }
            }
            // Stale signed claims/destinations must not resurrect on a same-ID wallet.
            secureStorage.clearArkPendingClaim(walletId)
            secureStorage.saveArkRefreshParticipations(walletId, emptyList())
            secureStorage.setArkExitCheckpointRequired(walletId, false)
            secureStorage.clearArkMovementDestinations(walletId)
            secureStorage.setArkFundingTxids(walletId, emptyList())
            // Authoritative scrub - claim ledger, backup markers, labels, addresses,
            // recovered deposits, suppress flags - stale residue must not survive.
            secureStorage.clearArkExitClaimHistory(walletId)
            secureStorage.clearArkAutoDbBackupLastInfo(walletId)
            secureStorage.clearAllArkWalletData(walletId)
            // Safety-copy session backups must not outlive the wallet itself.
            runCatching {
                purgeSessionDirBackups(walletId)
            }
            // External auto-backup folder is user-owned; leave it on wallet delete.
            secureStorage.setArkEnabledForWallet(walletId, false)
            // Fast path - handles were already idle, so remove the queued dir now.
            flushPendingDeleteSessionWallets()
        }

    /**
     * Best-effort unload + delete of all Ark data dirs for auto-wipe.
     * Does not hang forever on a stuck native call - tries mutex with a short wait,
     * then deletes files regardless so wipe cannot leave spendable DB on disk.
     */
    suspend fun prepareForFullWipe() =
        withContext(Dispatchers.IO) {
            // Invalidate in-flight opens/timers before tearing down native handles.
            loadGeneration.incrementAndGet()
            migrateLegacyCacheSessionDirsOnce()
            val unloaded =
                withTimeoutOrNull(FULL_WIPE_UNLOAD_TIMEOUT_MS.milliseconds) {
                    // Detach + join outside [mutex] (exit ops lock in the opposite
                    // order); the timeout still bounds a hung native call.
                    val detached = mutex.withLock { detachBackgroundJobsLocked() }
                    val backgroundBusy = joinDetachedJobs(detached)
                    mutex.withLock { unloadLocked(backgroundBusy = backgroundBusy) }
                    true
                } ?: false
            if (!unloaded) {
                SecureLog.w(TAG, "Ark wipe unload timed out; parking handles for reaper + delete")
                // Park instead of dropping - closing while Bark FFI is in flight
                // aborts the process; the reaper disposes once native goes quiet.
                runCatching {
                    mutex.withLock {
                        val current = wallet
                        val currentOnchain = onchainWallet
                        wallet = null
                        onchainWallet = null
                        if (current != null) {
                            unattachedBarkHandles = OpenedArkWallet(current, currentOnchain)
                            scheduleParkedHandlesReap()
                        }
                        _loadedWalletId.value = null
                        detachSessionDataDirLocked()
                        pendingImportSessionDir = null
                        pendingImportWalletId = null
                        pendingImportForceMailboxScan = false
                        aspHydratedWalletId = null
                    }
                }
            }
            runCatching {
                legacyDurableArkRoot().takeIf { it.exists() }?.deleteRecursively()
            }.onFailure { SecureLog.w(TAG, "Ark wipe legacy dir delete failed") }
            runCatching {
                arkSessionRootDir().takeIf { it.exists() }?.deleteRecursively()
            }.onFailure { SecureLog.w(TAG, "Ark wipe session dir delete failed") }
            runCatching {
                onchainRootDir().takeIf { it.exists() }?.deleteRecursively()
            }.onFailure { SecureLog.w(TAG, "Ark wipe on-chain dir delete failed") }
            // Legacy cache-resident session + safety copies (pre filesDir migration).
            runCatching {
                File(context.cacheDir, ARK_SESSION_ROOT).takeIf { it.exists() }?.deleteRecursively()
            }
            runCatching {
                File(context.cacheDir, ARK_SESSION_BACKUP_ROOT).takeIf { it.exists() }?.deleteRecursively()
            }
            // Legacy in-app auto-backup dir (pre external-only); wipe if still present.
            runCatching {
                File(context.filesDir, LEGACY_AUTO_BACKUP_DIR).takeIf { it.exists() }?.deleteRecursively()
            }
            // Pre-wipe session safety copies must never survive auto-wipe.
            runCatching {
                arkSessionBackupRootDir().takeIf { it.exists() }?.deleteRecursively()
            }.onFailure { SecureLog.w(TAG, "Ark wipe session backup dir delete failed") }
            ArkExitPlanStorage.deleteAll(context.filesDir)
        }

    /**
     * Rebuild the off-chain Bark session without touching the on-chain BDK DB.
     * Backs up the current session first, then deletes only the off-chain DB and
     * markers; the next load runs seed-mailbox recovery. This is the safe in-app
     * equivalent of an uninstall/reimport for a bloated or wedged session, and it
     * keeps the on-chain scan state (no full on-chain rescan).
     *
     * Caller must unload the wallet first (the ViewModel does).
     */
    suspend fun rebuildOffChainSession(walletId: String) =
        withContext(Dispatchers.IO) {
            if (walletId.isBlank()) return@withContext
            sessionOperationMutex.withLock {
                mutex.withLock {
                    check(wallet == null || _loadedWalletId.value != walletId) {
                        localizedString(R.string.ark_error_session_busy)
                    }
                    check(unattachedBarkHandles?.wallet?.let { nativeBusy(it) } != true) {
                        localizedString(R.string.ark_error_session_busy)
                    }
                }
                // Same fail-closed rule as wallet delete: an in-progress exit's
                // registration lives only in this DB.
                if (assessDeleteRisk(walletId).blocksDelete) {
                    error(localizedString(R.string.wallet_delete_ark_pending_exit))
                }
                val dir = sessionDataDirForWallet(walletId)
                backupSessionDirBeforeWipe(walletId, dir, SESSION_BACKUP_REASON_REBUILD)
                deleteSessionDataDir(dir)
                // Explicit user rebuild always recovers from the seed mailbox on reopen.
                secureStorage.setArkSkipInitialMailboxScan(walletId, false)
                if (pendingImportWalletId == walletId) {
                    deleteSessionDataDir(pendingImportSessionDir)
                    pendingImportSessionDir = null
                    pendingImportWalletId = null
                    pendingImportForceMailboxScan = false
                }
                verifiedReceiveWallets.remove(walletId)
                // A fresh session cannot know about a pending invoice; the next
                // sync rebuilds what Bark can still see.
                secureStorage.clearArkOpenLightningInvoice(walletId)
                if (onchainUtxoSnapshotWalletId == walletId) {
                    onchainUtxoSnapshot = emptyList()
                    onchainUtxoSnapshotWalletId = null
                    onchainUtxoSnapshotAtMs = 0L
                }
                mutex.withLock {
                    if (_loadedWalletId.value == walletId) {
                        _loadedWalletId.value = null
                        _isConnected.value = false
                    }
                }
            }
        }

    suspend fun receive(
        kind: ArkReceiveKind,
        amountSats: Long? = null,
        description: String? = null,
        forceNew: Boolean = false,
    ) =
        withArkContext withContext@{
            // Paint cached address before waiting on [mutex] (refresh/Esplora can hold it).
            if (!forceNew) {
                paintCachedReceiveKindUnlocked(kind)
                val painted =
                    (_receiveState.value as? ArkReceiveState.Ready)
                        ?.takeIf { it.kind == kind && it.paymentRequest.isNotBlank() }
                // Cache hit is enough for address tabs - don't block on refresh/board.
                if (
                    painted != null &&
                        (kind == ArkReceiveKind.ARK_ADDRESS || kind == ArkReceiveKind.BITCOIN_ADDRESS)
                ) {
                    return@withContext
                }
            }
            mutex.withLock {
                receiveLocked(kind, amountSats, description, forceNew)
            }
        }

    /**
     * Paint last Ark/on-chain receive address immediately (prefs / in-memory), even before
     * Bark is open. BOLT11 still requires a live wallet.
     */
    fun primeReceiveFromCache(walletId: String?) {
        if (walletId.isNullOrBlank()) return
        // Best-effort without blocking UI; load path also primes under mutex.
        primeCachedReceiveStateUnlocked(walletId)
    }

    /**
     * Immediately show the cached address for [kind] without waiting for Bark / mutex.
     * Used when switching Receive tabs so BTC is not stuck behind history refresh.
     */
    fun primeReceiveKindFromCache(
        walletId: String?,
        kind: ArkReceiveKind,
    ) {
        if (walletId.isNullOrBlank()) return
        paintCachedReceiveKindUnlocked(kind, walletId)
    }

    /** Cache-only receive paint; safe without [mutex]. */
    private fun paintCachedReceiveKindUnlocked(
        kind: ArkReceiveKind,
        walletIdOverride: String? = null,
    ) {
        val walletId =
            walletIdOverride
                ?: _loadedWalletId.value
                ?: _arkState.value.walletId
                ?: return
        if (walletId !in verifiedReceiveWallets || walletId != secureStorage.getActiveWalletId()) return
        when (kind) {
            ArkReceiveKind.ARK_ADDRESS -> {
                val cached =
                    (
                        _arkState.value.takeIf { it.walletId == walletId }?.currentAddress?.takeIf { it.isNotBlank() }
                            ?: secureStorage.getArkReceiveAddress(walletId)?.takeIf { it.isNotBlank() }
                    )?.takeUnless { isAddressUsed(it, walletId = walletId) }
                        ?: return
                val current = _receiveState.value
                if (current is ArkReceiveState.Paid) return
                if (
                    current is ArkReceiveState.Ready &&
                        current.kind == ArkReceiveKind.ARK_ADDRESS &&
                        current.paymentRequest.equals(cached, ignoreCase = true)
                ) {
                    return
                }
                // Don't clobber an open LN invoice.
                if (
                    current is ArkReceiveState.Ready &&
                        current.kind == ArkReceiveKind.BOLT11_INVOICE
                ) {
                    return
                }
                _receiveState.value =
                    ArkReceiveState.Ready(
                        kind = ArkReceiveKind.ARK_ADDRESS,
                        paymentRequest = cached,
                    )
            }
            ArkReceiveKind.BITCOIN_ADDRESS -> {
                val cached =
                    secureStorage
                        .getArkOnchainDepositAddress(walletId)
                        ?.takeIf { it.isNotBlank() }
                        ?.takeUnless { isAddressUsed(it, walletId = walletId) }
                        ?: return
                val current = _receiveState.value
                if (current is ArkReceiveState.Paid) return
                if (
                    current is ArkReceiveState.Ready &&
                        current.kind == ArkReceiveKind.BITCOIN_ADDRESS &&
                        current.paymentRequest.equals(cached, ignoreCase = true)
                ) {
                    return
                }
                if (
                    current is ArkReceiveState.Ready &&
                        current.kind == ArkReceiveKind.BOLT11_INVOICE
                ) {
                    return
                }
                _receiveState.value =
                    ArkReceiveState.Ready(
                        kind = ArkReceiveKind.BITCOIN_ADDRESS,
                        paymentRequest = cached,
                    )
            }
            ArkReceiveKind.BOLT11_INVOICE -> Unit
        }
    }

    /** Must hold [mutex]. */
    private suspend fun receiveLocked(
        kind: ArkReceiveKind,
        amountSats: Long? = null,
        description: String? = null,
        forceNew: Boolean = false,
    ) {
        val w = wallet
        val walletId = _loadedWalletId.value ?: _arkState.value.walletId
        // Cache-first paint before Bark is open (addresses only).
        if (w == null) {
            if (!forceNew && walletId != null && cachedAddressTrustedOffline(walletId)) {
                when (kind) {
                    ArkReceiveKind.ARK_ADDRESS -> {
                        val cached =
                            (
                                _arkState.value.currentAddress?.takeIf { it.isNotBlank() }
                                    ?: secureStorage.getArkReceiveAddress(walletId)
                            )?.takeUnless { isAddressUsed(it, walletId = walletId) }
                        if (!cached.isNullOrBlank()) {
                            _receiveState.value =
                                ArkReceiveState.Ready(
                                    kind = ArkReceiveKind.ARK_ADDRESS,
                                    paymentRequest = cached,
                                )
                            return
                        }
                    }
                    ArkReceiveKind.BITCOIN_ADDRESS -> {
                        val cached =
                            secureStorage.getArkOnchainDepositAddress(walletId)
                                ?.takeUnless { isAddressUsed(it, walletId = walletId) }
                        if (!cached.isNullOrBlank()) {
                            _receiveState.value =
                                ArkReceiveState.Ready(
                                    kind = ArkReceiveKind.BITCOIN_ADDRESS,
                                    paymentRequest = cached,
                                )
                            return
                        }
                    }
                    ArkReceiveKind.BOLT11_INVOICE -> Unit
                }
            }
            // Wait for Bark open - do not flash a hard error while connecting.
            if (kind == ArkReceiveKind.BOLT11_INVOICE) {
                _receiveState.value =
                    ArkReceiveState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
            } else if (_receiveState.value !is ArkReceiveState.Ready) {
                _receiveState.value = ArkReceiveState.Loading
            }
            return
        }
        // Reuse last unused address unless user requests new or history shows it used.
        if (!forceNew) {
            when (kind) {
                ArkReceiveKind.ARK_ADDRESS -> {
                    val unused = resolveUnusedArkAddressLocked(w, walletId, forceNew = false)
                    if (!unused.isNullOrBlank()) {
                        _receiveState.value =
                            ArkReceiveState.Ready(
                                kind = ArkReceiveKind.ARK_ADDRESS,
                                paymentRequest = unused,
                            )
                        _arkState.value = _arkState.value.copy(currentAddress = unused)
                        return
                    }
                }
                ArkReceiveKind.BITCOIN_ADDRESS -> {
                    val unused =
                        resolveUnusedBitcoinDepositAddressLocked(forceNew = false)
                    if (!unused.isNullOrBlank()) {
                        _receiveState.value =
                            ArkReceiveState.Ready(
                                kind = ArkReceiveKind.BITCOIN_ADDRESS,
                                paymentRequest = unused,
                            )
                        return
                    }
                }
                ArkReceiveKind.BOLT11_INVOICE -> Unit
            }
        }
        val previousReady = _receiveState.value as? ArkReceiveState.Ready
        if (forceNew && walletId != null) {
            when (kind) {
                ArkReceiveKind.ARK_ADDRESS -> {
                    previousReady
                        ?.takeIf { it.kind == ArkReceiveKind.ARK_ADDRESS }
                        ?.paymentRequest
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { secureStorage.markArkReceiveAddressUsed(walletId, it) }
                    _arkState.value.currentAddress
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { secureStorage.markArkReceiveAddressUsed(walletId, it) }
                }
                ArkReceiveKind.BITCOIN_ADDRESS -> {
                    previousReady
                        ?.takeIf { it.kind == ArkReceiveKind.BITCOIN_ADDRESS }
                        ?.paymentRequest
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { secureStorage.markArkOnchainDepositAddressUsed(walletId, it) }
                    secureStorage
                        .getArkOnchainDepositAddress(walletId)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { secureStorage.markArkOnchainDepositAddressUsed(walletId, it) }
                }
                ArkReceiveKind.BOLT11_INVOICE -> Unit
            }
        }
        _receiveState.value = ArkReceiveState.Loading
        try {
            when (kind) {
                ArkReceiveKind.ARK_ADDRESS -> {
                    val address =
                        resolveUnusedArkAddressLocked(w, walletId, forceNew = true)
                            ?: mintArkAddressLocked(w, walletId)?.address
                            ?: throw IllegalStateException(
                                localizedString(R.string.ark_error_wallet_not_loaded),
                            )
                    if (walletId != null) {
                        secureStorage.setArkReceiveAddress(walletId, address)
                    }
                    _receiveState.value =
                        ArkReceiveState.Ready(
                            kind = ArkReceiveKind.ARK_ADDRESS,
                            paymentRequest = address,
                        )
                    _arkState.value = _arkState.value.copy(currentAddress = address)
                }
                ArkReceiveKind.BOLT11_INVOICE -> {
                    val sats = amountSats ?: 0L
                    if (sats <= 0L) {
                        _receiveState.value =
                            ArkReceiveState.Error(
                                localizedString(R.string.ark_error_enter_amount_lightning_invoice),
                            )
                        return
                    }
                    val desc = description?.takeIf { it.isNotBlank() }
                    // Claim must stay bound to this wallet's Ark address so delivery
                    // can complete offline. Fail closed instead of issuing an
                    // unbound invoice that needs an online claim.
                    val arkAddress =
                        resolveUnusedArkAddressLocked(w, walletId, forceNew = false)
                            ?: mintArkAddressLocked(w, walletId)?.address
                    if (arkAddress.isNullOrBlank()) {
                        throw IllegalStateException(
                            localizedString(R.string.ark_error_wallet_not_loaded),
                        )
                    }
                    val feeSats =
                        runCatching {
                            w.estimateLightningReceiveFee(sats.toULong()).feeSats.toLong()
                        }.getOrElse {
                            throw IllegalStateException(
                                localizedString(R.string.ark_error_fee_unavailable),
                                it,
                            )
                        }
                    val invoice =
                        w.bolt11InvoiceForAddress(
                            amountSats = sats.toULong(),
                            claimDestination = arkAddress,
                            description = desc,
                            token = null,
                        )
                    // The ASP sets the lifetime (its invoice_expiry, also the cap);
                    // read the real deadline back off the signed invoice.
                    val expiresAtSecs =
                        runCatching { decodeBolt11Invoice(invoice.invoice).expiresAt.toLong() }
                            .getOrNull()
                            ?.takeIf { it > 0L }
                    receiveLightningBaselineSats = _arkState.value.claimableLightningReceiveSats
                    if (walletId != null && invoice.paymentHash.isNotBlank()) {
                        // The invoice's claim data lives only in Bark's cache DB.
                        // Persist a marker so a forced mailbox wipe is refused.
                        secureStorage.setArkOpenLightningInvoice(walletId, invoice.paymentHash)
                    }
                    SecureLog.d(
                        TAG,
                        "Ark LN invoice created hash=${invoice.paymentHash.take(8)} " +
                            "baseline=$receiveLightningBaselineSats claimable=${_arkState.value.claimableLightningReceiveSats}",
                    )
                    _receiveState.value =
                        ArkReceiveState.Ready(
                            kind = ArkReceiveKind.BOLT11_INVOICE,
                            paymentRequest = invoice.invoice,
                            amountSats = invoice.amountSats.toLong(),
                            feeSats = feeSats,
                            paymentHash = invoice.paymentHash,
                            expiresAtSecs = expiresAtSecs,
                        )
                    scheduleLightningReceivePaidWatch()
                }
                ArkReceiveKind.BITCOIN_ADDRESS -> {
                    val address =
                        resolveUnusedBitcoinDepositAddressLocked(forceNew = true)
                            ?: throw IllegalStateException(
                                localizedString(R.string.ark_error_onchain_wallet_unavailable),
                            )
                    if (walletId != null) {
                        secureStorage.setArkOnchainDepositAddress(walletId, address)
                    }
                    _receiveState.value =
                        ArkReceiveState.Ready(
                            kind = ArkReceiveKind.BITCOIN_ADDRESS,
                            paymentRequest = address,
                        )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _receiveState.value = ArkReceiveState.Error(publicError(e))
        }
    }

    private suspend fun checkLightningReceivePaidLocked() {
        val current = _receiveState.value
        if (current !is ArkReceiveState.Ready || current.kind != ArkReceiveKind.BOLT11_INVOICE) return
        val w = wallet
        // Payment hashes are 64-hex - normalize case before the native paid query so a
        // differently-cased binding return can never silently wedge the invoice open.
        val hash = current.paymentHash?.trim()?.lowercase(Locale.US).orEmpty()
        val paidByHash =
            if (w != null && hash.isNotEmpty()) {
                runCatching { w.isInvoicePaid(hash) }.getOrDefault(false)
            } else {
                false
            }
        val paidByBalance =
            receiveLightningBaselineSats >= 0L &&
                _arkState.value.claimableLightningReceiveSats > receiveLightningBaselineSats
        // A landed LN payment also surfaces as an inbound movement carrying the invoice's
        // payment hash (or the invoice itself) - catch it even when the native paid query
        // and the claimable-balance heuristic both miss, so the invoice always clears.
        val paidByMovement =
            _arkState.value.movements.any { m ->
                m.effectiveBalanceSats > 0L &&
                    ((hash.isNotEmpty() && m.paymentHash?.equals(hash, ignoreCase = true) == true) ||
                        (current.paymentRequest.isNotBlank() &&
                            m.lightningInvoice?.equals(current.paymentRequest, ignoreCase = true) == true))
            }
        // paidByBalance alone is not authoritative - an unrelated concurrent inbound
        // credit could prematurely clear the invoice. Require the native paid query
        // or a matching inbound movement; balance is only supporting evidence.
        if (!paidByHash && !paidByMovement) return
        SecureLog.d(
            TAG,
            "Ark LN invoice marked paid hash=${hash.take(8)} paidByHash=$paidByHash " +
                "paidByBalance=$paidByBalance paidByMovement=$paidByMovement " +
                "baseline=$receiveLightningBaselineSats " +
                "claimable=${_arkState.value.claimableLightningReceiveSats}",
        )
        markLightningReceivePaidLocked(current)
    }

    private fun markLightningReceivePaidLocked(current: ArkReceiveState.Ready) {
        receiveLightningBaselineSats = -1L
        _loadedWalletId.value?.let { secureStorage.clearArkOpenLightningInvoice(it) }
        lightningReceiveWatchJob?.cancel()
        lightningReceiveWatchJob = null
        _receiveState.value =
            ArkReceiveState.Paid(
                kind = ArkReceiveKind.BOLT11_INVOICE,
                amountSats = current.amountSats ?: 0L,
                paymentRequest = current.paymentRequest,
            )
    }

    /** Poll invoice paid status while a BOLT11 receive is open (notifications alone can lag). */
    private fun scheduleLightningReceivePaidWatch() {
        lightningReceiveWatchJob?.cancel()
        lightningReceiveWatchJob =
            eventScope.launch {
                var elapsedMs = 0L
                while (elapsedMs < LIGHTNING_RECEIVE_WATCH_TOTAL_MS) {
                    val intervalMs =
                        if (elapsedMs < LIGHTNING_RECEIVE_WATCH_FAST_PHASE_MS) {
                            LIGHTNING_RECEIVE_WATCH_FAST_INTERVAL_MS
                        } else {
                            LIGHTNING_RECEIVE_WATCH_SLOW_INTERVAL_MS
                        }
                    delay(intervalMs.milliseconds)
                    elapsedMs += intervalMs
                    val stillOpen =
                        mutex.withLock {
                            val current = _receiveState.value
                            if (current !is ArkReceiveState.Ready ||
                                current.kind != ArkReceiveKind.BOLT11_INVOICE
                            ) {
                                return@withLock false
                            }
                            checkLightningReceivePaidLocked()
                            _receiveState.value is ArkReceiveState.Ready &&
                                (_receiveState.value as? ArkReceiveState.Ready)?.kind ==
                                ArkReceiveKind.BOLT11_INVOICE
                        }
                    if (!stillOpen) return@launch
                }
            }
    }

    fun resetReceiveState() {
        lightningReceiveWatchJob?.cancel()
        lightningReceiveWatchJob = null
        receiveLightningBaselineSats = -1L
        _receiveState.value = ArkReceiveState.Idle
    }

    private var preparedMultiItems: List<ArkSendState.MultiPreview.MultiItem> = emptyList()
    private var preparedMultiLabel: String? = null

    fun resetSendState() {
        if (sendInFlight.get()) return
        preparedDestination = null
        preparedAmountSats = null
        preparedGrossSats = null
        preparedMethod = null
        preparedPayKind = null
        preparedUseAllFunds = false
        preparedLabel = null
        preparedMultiItems = emptyList()
        preparedMultiLabel = null
        _sendState.value = ArkSendState.Idle
    }

    fun resetTransferState() {
        boardInFlight = false
        _transferState.value = ArkTransferState.Idle
    }

    suspend fun prepareSend(
        destination: String,
        amountSats: Long?,
        useAllFunds: Boolean = false,
        label: String? = null,
    ) {
        previewInFlight.set(true)
        try {
        if (sendInFlight.get()) return
        // Paint before waiting for an already-running maintenance operation.
        _sendState.value = ArkSendState.Preparing
        withArkContext(maxWaitMs = ARK_SEND_PREVIEW_TIMEOUT_MS) withContext@{
            if (sendInFlight.get()) return@withContext
            try {
                val w =
                    mutex.withLock { wallet }
                        ?: run {
                            _sendState.value =
                                ArkSendState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                            return@withContext
                        }
                val resolved =
                    resolveArkDestination(destination)
                        ?: run {
                            _sendState.value =
                                ArkSendState.Error(
                                    localizedString(R.string.ark_error_unsupported_destination),
                                )
                            return@withContext
                        }
                val quote =
                    withTimeoutOrNull(ARK_SEND_PREVIEW_TIMEOUT_MS.milliseconds) {
                        val spendable = runCatching { w.balance().spendableSats.toLong() }.getOrDefault(0L)
                        buildSendPreviewQuote(
                            w = w,
                            resolved = resolved,
                            amountSats = amountSats,
                            useAllFunds = useAllFunds,
                            spendable = spendable,
                        )
                    }
                        ?: run {
                            _sendState.value =
                                ArkSendState.Error(localizedString(R.string.ark_error_send_preview_timeout))
                            return@withContext
                        }
                when (quote) {
                    is SendPreviewQuote.Failure -> {
                        _sendState.value = ArkSendState.Error(quote.message)
                        return@withContext
                    }
                    is SendPreviewQuote.Success -> {
                        // Only commit prepared state if this wallet handle is still live.
                        mutex.withLock {
                            if (wallet !== w) {
                                _sendState.value =
                                    ArkSendState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                                return@withLock
                            }
                            preparedDestination = resolved.payTarget
                            preparedAmountSats = quote.payAmount
                            preparedGrossSats = quote.grossSats
                            preparedMethod = quote.method
                            preparedPayKind = resolved.kind
                            preparedUseAllFunds = useAllFunds
                            preparedLabel = label?.trim()?.takeIf { it.isNotBlank() }
                            preparedWalletId = _loadedWalletId.value
                            preparedGeneration = loadGeneration.get()
                            _sendState.value =
                                ArkSendState.Preview(
                                    destination = resolved.payTarget,
                                    amountSats = quote.previewAmount,
                                    feeSats = quote.feeSats,
                                    method = quote.method,
                                    netAmountSats = quote.net,
                                    useAllFunds = useAllFunds,
                                    label = preparedLabel,
                                    walletId = _loadedWalletId.value,
                                    sessionGeneration = loadGeneration.get(),
                                )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _sendState.value = ArkSendState.Error(publicError(e))
            }
        }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _sendState.value = ArkSendState.Error(publicError(e))
        } finally {
            previewInFlight.set(false)
        }
    }

    private sealed class SendPreviewQuote {
        data class Success(
            val method: String,
            val feeSats: Long?,
            val previewAmount: Long?,
            val net: Long?,
            val payAmount: Long?,
            val grossSats: Long,
        ) : SendPreviewQuote()

        data class Failure(val message: String) : SendPreviewQuote()
    }

    /**
     * Fee quotes for send review. Must not hold [mutex] - Bark estimate FFI can block on ASP/network.
     */
    private suspend fun buildSendPreviewQuote(
        w: Wallet,
        resolved: ResolvedArkDestination,
        amountSats: Long?,
        useAllFunds: Boolean,
        spendable: Long,
    ): SendPreviewQuote {
        val method: String
        val feeSats: Long?
        val previewAmount: Long?
        val net: Long?
        val payAmount: Long?
        val gross: Long?

        when (resolved.kind) {
            ArkPayKind.ARKOOR -> {
                if (!w.validateArkoorAddress(resolved.payTarget)) {
                    // validateArkoorAddress is server-aware - it rejects both a
                    // typo'd address (bad checksum) and a valid address for a
                    // different ASP. Distinguish so a typo doesn't misdirect the
                    // user into switching servers.
                    val failureRes =
                        if (isArkAddress(resolved.payTarget)) {
                            R.string.ark_error_different_server
                        } else {
                            R.string.ark_error_unsupported_destination
                        }
                    return SendPreviewQuote.Failure(localizedString(failureRes))
                }
                val maxQuote =
                    if (useAllFunds) {
                        // Fee is deducted from spendable; recipient gets net.
                        findArkMaxFeeQuote(
                            maxBudget = spendable,
                            grossAmountSats = { estimate ->
                                if (estimate.vtxosSpent.isEmpty()) Long.MAX_VALUE
                                else estimate.grossAmountSats.toLong()
                            },
                            estimate = { candidate ->
                                w.estimateArkoorPaymentFee(candidate.toULong())
                            },
                        )
                    } else {
                        null
                    }
                val amount = maxQuote?.amountSats ?: amountSats ?: resolved.fixedAmountSats
                if (amount == null || amount <= 0L) {
                    return SendPreviewQuote.Failure(localizedString(R.string.ark_enter_amount))
                }
                val estimate = maxQuote?.estimate ?: w.estimateArkoorPaymentFee(amount.toULong())
                method = "Ark"
                feeSats = estimate.feeSats.toLong()
                previewAmount = amount
                net = estimate.netAmountSats.toLong()
                payAmount = amount
                gross = estimate.grossAmountSats.toLong()
                if (ArkSendFailurePolicy.isUnaffordable(gross, spendable, estimate.vtxosSpent.size)) {
                    return SendPreviewQuote.Failure(
                        localizedString(
                            R.string.ark_error_insufficient_need_fee_format,
                            gross.toString(),
                        ),
                    )
                }
            }
            ArkPayKind.BOLT11 -> {
                val amount = amountSats ?: resolved.fixedAmountSats
                if (amount == null || amount <= 0L) {
                    return SendPreviewQuote.Failure(localizedString(R.string.ark_enter_amount))
                }
                val estimate = w.estimateLightningSendFee(amount.toULong())
                method = "Lightning"
                feeSats = estimate.feeSats.toLong()
                previewAmount = amount
                net = amount
                payAmount = amount
                gross = estimate.grossAmountSats.toLong()
                if (ArkSendFailurePolicy.isUnaffordable(gross, spendable, estimate.vtxosSpent.size)) {
                    return SendPreviewQuote.Failure(
                        localizedString(
                            R.string.ark_error_insufficient_need_fee_format,
                            gross.toString(),
                        ),
                    )
                }
            }
            ArkPayKind.BOLT12 -> {
                val fixedAmount = resolved.fixedAmountSats
                if (fixedAmount != null && amountSats != null && amountSats != fixedAmount) {
                    return SendPreviewQuote.Failure(
                        localizedString(R.string.ark_error_bolt12_fixed_amount),
                    )
                }
                val amount = amountSats ?: fixedAmount
                if (amount == null || amount <= 0L) {
                    return SendPreviewQuote.Failure(localizedString(R.string.ark_enter_amount))
                }
                val estimate =
                    runCatching {
                        w.estimateLightningSendFee(amount.toULong())
                    }.getOrNull()
                        ?: return SendPreviewQuote.Failure(
                            localizedString(R.string.ark_error_generic),
                        )
                method = "BOLT12"
                feeSats = estimate.feeSats.toLong()
                previewAmount = amount
                net = amount
                payAmount = amount
                gross = estimate.grossAmountSats.toLong()
                if (ArkSendFailurePolicy.isUnaffordable(gross, spendable, estimate.vtxosSpent.size)) {
                    return SendPreviewQuote.Failure(
                        localizedString(
                            R.string.ark_error_insufficient_need_fee_format,
                            gross.toString(),
                        ),
                    )
                }
            }
            ArkPayKind.LN_ADDRESS, ArkPayKind.LNURL -> {
                val maxQuote =
                    if (useAllFunds) {
                        findArkMaxFeeQuote(
                            maxBudget = spendable,
                            grossAmountSats = { estimate ->
                                if (estimate.vtxosSpent.isEmpty()) Long.MAX_VALUE
                                else estimate.grossAmountSats.toLong()
                            },
                            estimate = { candidate ->
                                w.estimateLightningSendFee(candidate.toULong())
                            },
                        )
                    } else {
                        null
                    }
                val amount = maxQuote?.amountSats ?: amountSats ?: resolved.fixedAmountSats
                if (amount == null || amount <= 0L) {
                    return SendPreviewQuote.Failure(localizedString(R.string.ark_enter_amount))
                }
                val estimate = maxQuote?.estimate ?: w.estimateLightningSendFee(amount.toULong())
                method =
                    if (resolved.kind == ArkPayKind.LNURL) {
                        "LNURL"
                    } else {
                        "LN Address"
                    }
                feeSats = estimate.feeSats.toLong()
                previewAmount = amount
                net = estimate.netAmountSats.toLong()
                payAmount = amount
                gross = estimate.grossAmountSats.toLong()
                if (ArkSendFailurePolicy.isUnaffordable(gross, spendable, estimate.vtxosSpent.size)) {
                    return SendPreviewQuote.Failure(
                        localizedString(
                            R.string.ark_error_insufficient_need_fee_format,
                            gross.toString(),
                        ),
                    )
                }
            }
            ArkPayKind.ONCHAIN -> {
                if (SilentPayment.isSilentPaymentAddress(resolved.payTarget)) {
                    return SendPreviewQuote.Failure(
                        localizedString(R.string.ark_error_silent_payments),
                    )
                }
                val maxQuote =
                    if (useAllFunds) {
                        findArkMaxFeeQuote(
                            maxBudget = spendable,
                            grossAmountSats = { estimate ->
                                if (estimate.vtxosSpent.isEmpty()) Long.MAX_VALUE
                                else estimate.grossAmountSats.toLong()
                            },
                            estimate = { candidate ->
                                w.estimateSendOnchainFee(
                                    resolved.payTarget,
                                    candidate.toULong(),
                                )
                            },
                        )
                    } else {
                        null
                    }
                val amount = maxQuote?.amountSats ?: amountSats ?: resolved.fixedAmountSats
                if (amount == null || amount <= 0L) {
                    return SendPreviewQuote.Failure(localizedString(R.string.ark_enter_amount))
                }
                val estimate =
                    maxQuote?.estimate
                        ?: w.estimateSendOnchainFee(resolved.payTarget, amount.toULong())
                method = "On-chain"
                feeSats = estimate.feeSats.toLong()
                previewAmount = amount
                net = estimate.netAmountSats.toLong()
                payAmount = amount
                gross = estimate.grossAmountSats.toLong()
                if (ArkSendFailurePolicy.isUnaffordable(gross, spendable, estimate.vtxosSpent.size)) {
                    return SendPreviewQuote.Failure(
                        localizedString(
                            R.string.ark_error_insufficient_need_fee_format,
                            gross.toString(),
                        ),
                    )
                }
            }
        }
        return SendPreviewQuote.Success(
            method = method,
            feeSats = feeSats,
            previewAmount = previewAmount,
            net = net,
            payAmount = payAmount,
            grossSats = gross ?: Long.MAX_VALUE,
        )
    }

    private sealed class MultiSendPreviewQuote {
        data class Success(
            val items: List<ArkSendState.MultiPreview.MultiItem>,
            val totalAmountSats: Long,
            val totalFeeSats: Long,
        ) : MultiSendPreviewQuote()

        data class Failure(val message: String) : MultiSendPreviewQuote()
    }

    /**
     * Sequential multi-payment prepare for **Arkoor addresses only** (one Bark payment each).
     * [recipients] is address → amount sats; requires ≥2 entries.
     */
    suspend fun prepareSendMany(
        recipients: List<Pair<String, Long>>,
        label: String? = null,
    ) {
        previewInFlight.set(true)
        try {
        if (sendInFlight.get()) return
        _sendState.value = ArkSendState.Preparing
        withArkContext(maxWaitMs = ARK_SEND_PREVIEW_TIMEOUT_MS) withContext@{
        if (sendInFlight.get()) return@withContext
        try {
            if (recipients.size < 2) {
                _sendState.value =
                    ArkSendState.Error(localizedString(R.string.send_multi_need_two))
                return@withContext
            }
            val w =
                mutex.withLock { wallet }
                    ?: run {
                        _sendState.value =
                            ArkSendState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                        return@withContext
                    }
            val quote =
                withTimeoutOrNull(ARK_SEND_PREVIEW_TIMEOUT_MS.milliseconds) {
                    val spendable = runCatching { w.balance().spendableSats.toLong() }.getOrDefault(0L)
                    val items = mutableListOf<ArkSendState.MultiPreview.MultiItem>()
                    var totalAmount = 0L
                    var totalFee = 0L
                    for ((rawDest, amount) in recipients) {
                        if (amount <= 0L) {
                            return@withTimeoutOrNull MultiSendPreviewQuote.Failure(
                                localizedString(R.string.ark_enter_amount),
                            )
                        }
                        val resolved =
                            resolveArkDestination(rawDest)
                                ?: return@withTimeoutOrNull MultiSendPreviewQuote.Failure(
                                    localizedString(R.string.ark_error_unsupported_destination),
                                )
                        if (resolved.kind != ArkPayKind.ARKOOR) {
                            return@withTimeoutOrNull MultiSendPreviewQuote.Failure(
                                localizedString(R.string.send_multi_ark_only),
                            )
                        }
                        if (!w.validateArkoorAddress(resolved.payTarget)) {
                            return@withTimeoutOrNull MultiSendPreviewQuote.Failure(
                                localizedString(R.string.ark_error_different_server),
                            )
                        }
                        val estimate = w.estimateArkoorPaymentFee(amount.toULong())
                        val fee = estimate.feeSats.toLong()
                        totalAmount += amount
                        totalFee += fee
                        if (totalAmount + totalFee > spendable || estimate.vtxosSpent.isEmpty()) {
                            return@withTimeoutOrNull MultiSendPreviewQuote.Failure(
                                localizedString(
                                    R.string.ark_error_insufficient_need_fee_format,
                                    (totalAmount + totalFee).toString(),
                                ),
                            )
                        }
                        items.add(
                            ArkSendState.MultiPreview.MultiItem(
                                destination = resolved.payTarget,
                                amountSats = amount,
                                feeSats = fee,
                            ),
                        )
                    }
                    MultiSendPreviewQuote.Success(
                        items = items.toList(),
                        totalAmountSats = totalAmount,
                        totalFeeSats = totalFee,
                    )
                }
                    ?: run {
                        _sendState.value =
                            ArkSendState.Error(localizedString(R.string.ark_error_send_preview_timeout))
                        return@withContext
                    }
            when (quote) {
                is MultiSendPreviewQuote.Failure -> {
                    _sendState.value = ArkSendState.Error(quote.message)
                }
                is MultiSendPreviewQuote.Success -> {
                    mutex.withLock {
                        if (wallet !== w) {
                            _sendState.value =
                                ArkSendState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                            return@withLock
                        }
                        preparedMultiItems = quote.items
                        preparedWalletId = _loadedWalletId.value
                        preparedGeneration = loadGeneration.get()
                        preparedMultiLabel = label
                        preparedDestination = null
                        preparedAmountSats = null
                        preparedGrossSats = null
                        preparedPayKind = null
                        preparedUseAllFunds = false
                        preparedLabel = null
                        _sendState.value =
                            ArkSendState.MultiPreview(
                                items = quote.items,
                                totalAmountSats = quote.totalAmountSats,
                                totalFeeSats = quote.totalFeeSats,
                                label = label,
                            )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _sendState.value = ArkSendState.Error(publicError(e))
        }
        }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _sendState.value = ArkSendState.Error(publicError(e))
        } finally {
            previewInFlight.set(false)
        }
    }

    suspend fun sendPreparedMany() =
        withArkContext(maxWaitMs = ARK_SEND_PREVIEW_TIMEOUT_MS) withContext@{
            if (!sendInFlight.compareAndSet(false, true)) return@withContext
            data class PreparedMulti(
                val wallet: Wallet,
                val items: List<ArkSendState.MultiPreview.MultiItem>,
                val label: String?,
                val walletId: String?,
            )
            val prepared =
                mutex.withLock {
                    val w = wallet
                    val items = preparedMultiItems
                    if (w == null || items.size < 2 || preparedWalletId != _loadedWalletId.value ||
                        preparedGeneration != loadGeneration.get()
                    ) {
                        null
                    } else {
                        PreparedMulti(
                            wallet = w,
                            items = items.toList(),
                            label = preparedMultiLabel,
                            walletId = _loadedWalletId.value,
                        )
                    }
                }
            if (prepared == null) {
                sendInFlight.set(false)
                _sendState.value =
                    ArkSendState.Error(localizedString(R.string.ark_error_nothing_prepared))
                return@withContext
            }
            val w = prepared.wallet
            val items = prepared.items
            _sendState.value = ArkSendState.MultiSending(completed = 0, total = items.size)
            // Narrow the race with an in-flight exit start/progress critical section:
            // wait briefly for it to finish so Bark input selection does not run
            // against exiting VTXOs. Fail-open on timeout - Bark native locks
            // remain the final guard and surface a spend error, never a double-spend.
            runCatching {
                withTimeoutOrNull(5_000L.milliseconds) { exitOperationMutex.withLock { } }
            }
            // Same bounded staleness guard as single sends. A successful batch now
            // performs one background hydrate instead of one after every recipient.
            try {
                withTimeoutOrNull(PRE_SEND_SYNC_TIMEOUT_MS.milliseconds) { w.sync() }
                    ?: SecureLog.w(TAG, "Ark multi-send pre-sync timed out - paying anyway")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SecureLog.w(TAG, "Ark pre-send sync failed - ${publicError(e)}")
            }
            var succeeded = 0
            var failed = 0
            var skipped = 0
            var lastError: String? = null
            val remaining = items.toMutableList()
            val completedSends = mutableListOf<CompletedSendMetadata>()
            try {
                while (remaining.isNotEmpty()) {
                    val item = remaining.first()
                    _sendState.value =
                        ArkSendState.MultiSending(
                            completed = succeeded,
                            total = items.size,
                        )
                    try {
                        val movementId = w.sendArkoorPayment(item.destination, item.amountSats.toULong()).toInt()
                        val metadata =
                            CompletedSendMetadata(
                                kind = ArkPayKind.ARKOOR,
                                dest = item.destination,
                                amount = item.amountSats,
                                label = prepared.label,
                                walletId = prepared.walletId,
                                movementId = movementId,
                            )
                        completedSends += metadata
                        remaining.removeAt(0)
                        succeeded++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed = 1
                        skipped = remaining.size - 1
                        val failure = publicError(e)
                        val definitive = ArkSendFailurePolicy.isDefinitive(failure)
                        lastError =
                            if (definitive) failure
                            else localizedString(R.string.ark_send_result_unknown)
                        // Only local/validation failures are tombstoned; a server or
                        // transport error may have accepted the arkoor send.
                        if (definitive) {
                            recordFailedArkSend(prepared.walletId, item.destination, item.amountSats)
                        }
                        if (isStaleInputError(failure)) {
                            lastError = localizedString(R.string.ark_send_input_not_spendable)
                            reconcileStaleSendInput(w, prepared.walletId)
                        }
                        mutex.withLock { preparedMultiItems = remaining.toList() }
                        break
                    }
                }
                scheduleSuccessfulSendsRefresh(w, completedSends)
                if (failed == 0) {
                    mutex.withLock {
                        preparedMultiItems = emptyList()
                        preparedMultiLabel = null
                    }
                    _sendState.value =
                        ArkSendState.MultiSent(
                            succeeded = succeeded,
                            failed = 0,
                            detail = null,
                        )
                } else {
                    _sendState.value =
                        ArkSendState.MultiSent(
                            succeeded = succeeded,
                            failed = failed + skipped.coerceAtLeast(0),
                            detail =
                                buildString {
                                    append(lastError.orEmpty())
                                    if (remaining.isNotEmpty()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(
                                            localizedQuantityString(
                                                R.plurals.ark_send_multi_remainder_format,
                                                remaining.size,
                                                remaining.size,
                                            ),
                                        )
                                    }
                                }.ifBlank { lastError },
                        )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutex.withLock { clearPreparedSendStateLocked() }
                _sendState.value = ArkSendState.Error(publicError(e))
            } finally {
                sendInFlight.set(false)
            }
        }

    suspend fun sendPrepared() =
        withArkContext(maxWaitMs = ARK_SEND_PREVIEW_TIMEOUT_MS) withContext@{
            if (!sendInFlight.compareAndSet(false, true)) return@withContext
            // Paint Sending before mutex wait so confirm dialog does not sit on Preview.
            _sendState.value = ArkSendState.Sending
            // Snapshot prepared fields under lock, then pay outside so heartbeat can proceed.
            data class PreparedPay(
                val wallet: Wallet,
                val dest: String,
                val kind: ArkPayKind,
                val amount: Long?,
                val grossSats: Long?,
                val comment: String?,
                val label: String?,
                val walletId: String?,
            )
            val prepared =
                mutex.withLock {
                    val w = wallet
                    val dest = preparedDestination
                    val kind = preparedPayKind
                    if (w == null || dest == null || kind == null || preparedWalletId != _loadedWalletId.value ||
                        preparedGeneration != loadGeneration.get()
                    ) {
                        null
                    } else {
                        // Disarm re-entry before leaving the lock (double-tap / concurrent send).
                        val snap =
                            PreparedPay(
                                wallet = w,
                                dest = dest,
                                kind = kind,
                                amount = preparedAmountSats,
                                grossSats = preparedGrossSats,
                                comment = preparedLabel,
                                label = preparedLabel,
                                walletId = _loadedWalletId.value,
                            )
                        clearPreparedSendStateLocked()
                        snap
                    }
                }
            if (prepared == null) {
                sendInFlight.set(false)
                _sendState.value =
                    ArkSendState.Error(localizedString(R.string.ark_error_nothing_prepared))
                return@withContext
            }
            val w = prepared.wallet
            val dest = prepared.dest
            val kind = prepared.kind
            val amount = prepared.amount
            val comment = prepared.comment
            val isLightning =
                kind == ArkPayKind.BOLT11 ||
                    kind == ArkPayKind.BOLT12 ||
                    kind == ArkPayKind.LN_ADDRESS ||
                    kind == ArkPayKind.LNURL
            val lightningInvoiceHash = if (isLightning) extractLightningPaymentHash(dest) else null
            // Declared outside the try so the timeout-catch path can reuse the same id.
            var pendingMovementId: Int? = null
            try {
                // Fail closed when a unilateral exit holds the critical section:
                // concurrent VTXO selection vs exit lock burns fees / double-attempts.
                val exitFree =
                    withTimeoutOrNull(5_000L.milliseconds) {
                        exitOperationMutex.withLock { true }
                    } ?: false
                if (!exitFree) {
                    sendInFlight.set(false)
                    _sendState.value =
                        ArkSendState.Error(localizedString(R.string.ark_error_exit_in_progress))
                    return@withContext
                }
                if (isLightning) {
                    // A previous Lightning send can still settle after a timeout
                    // or an Unknown status. Do not start another one until it is
                    // resolved; this closes the blind-retry double-pay path for
                    // BOLT12/LNURL/LN-address where no payment hash is available.
                    val pendingLightning =
                        runCatching { w.pendingLightningSends().size }.getOrDefault(0)
                    if (pendingLightning > 0) {
                        sendInFlight.set(false)
                        _sendState.value =
                            ArkSendState.Error(
                                "A previous Lightning send is still pending. Check history before sending again.",
                            )
                        return@withContext
                    }
                }
                // Refresh local VTXO statuses from the server right before paying:
                // Bark picks inputs locally and the ASP rejects stale ones ("is not
                // spendable") - typically funds moved by another device on this seed.
                // Fail-open - a sync failure still attempts the pay.
                try {
                    withTimeoutOrNull(PRE_SEND_SYNC_TIMEOUT_MS.milliseconds) { w.sync() }
                        ?: SecureLog.w(TAG, "Ark pre-send sync timed out - paying anyway")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SecureLog.w(TAG, "Ark pre-send sync failed - ${publicError(e)}")
                }
                // Re-check the preview-quoted gross against the post-sync
                // balance: preview ran against a possibly-stale snapshot
                // (prepare does not sync) and the sync above may have
                // discovered spent/expired inputs. Fail fast here instead
                // of entering Bark's pay wait with unselectable funds.
                val preparedGrossSats = prepared.grossSats
                if (preparedGrossSats != null && preparedGrossSats > 0L) {
                    val freshSpendable =
                        runCatching { w.balance().spendableSats.toLong() }.getOrDefault(0L)
                    if (preparedGrossSats > freshSpendable) {
                        recordFailedArkSend(prepared.walletId, dest, amount, lightningInvoiceHash)
                        sendInFlight.set(false)
                        _sendState.value =
                            ArkSendState.Error(
                                localizedString(
                                    R.string.ark_error_insufficient_need_fee_format,
                                    preparedGrossSats.toString(),
                                ),
                            )
                        return@withContext
                    }
                }
                val payStatus: LightningSendStatus? =
                    when (kind) {
                        ArkPayKind.ARKOOR -> {
                            val sats = amount ?: error(localizedString(R.string.ark_error_amount_required))
                            pendingMovementId = w.sendArkoorPayment(dest, sats.toULong()).toInt()
                            null
                        }
                        ArkPayKind.BOLT11 ->
                            awaitLightningSendStatus(w, lightningInvoiceHash) {
                                w.payLightningInvoice(
                                    invoice = dest,
                                    amountSats = amount?.toULong(),
                                    wait = true,
                                )
                            }
                        ArkPayKind.BOLT12 ->
                            awaitLightningSendStatus(w, lightningInvoiceHash) {
                                w.payLightningOffer(
                                    offer = dest,
                                    amountSats = amount?.toULong(),
                                    wait = true,
                                )
                            }
                        ArkPayKind.LN_ADDRESS -> {
                            val sats = amount ?: error(localizedString(R.string.ark_error_amount_required))
                            awaitLightningSendStatus(w, lightningInvoiceHash) {
                                w.payLightningAddress(
                                    lightningAddress = dest,
                                    amountSats = sats.toULong(),
                                    comment = comment,
                                    wait = true,
                                )
                            }
                        }
                        ArkPayKind.LNURL -> {
                            val sats = amount ?: error(localizedString(R.string.ark_error_amount_required))
                            val barkLnurl =
                                if (dest.startsWith("https://", ignoreCase = true) ||
                                    dest.startsWith("http://", ignoreCase = true)
                                ) {
                                    MoneyBadgerMerchantQr.encodeLnurlBech32(dest)
                                } else {
                                    dest
                                }
                            awaitLightningSendStatus(w, lightningInvoiceHash) {
                                w.payLnurl(
                                    lnurl = barkLnurl,
                                    amountSats = sats.toULong(),
                                    comment = comment,
                                    wait = true,
                                )
                            }
                        }
                        ArkPayKind.ONCHAIN -> {
                            val sats = amount ?: error(localizedString(R.string.ark_error_amount_required))
                            pendingMovementId = w.sendOnchain(dest, sats.toULong()).movementId.toInt()
                            null
                        }
                    }
                if (payStatus is LightningSendStatus.InProgress || payStatus is LightningSendStatus.Unknown) {
                    SecureLog.d(
                        TAG,
                        "Ark LN send entering settlement poll hash=${lightningInvoiceHash?.take(8)} " +
                            "initial=${payStatus::class.simpleName}",
                    )
                    _sendState.value = ArkSendState.Sending
                    val settled = awaitLightningSettlement(w, lightningInvoiceHash)
                    if (settled !is LightningSendStatus.Paid) {
                        mutex.withLock {
                            if (wallet === w) runCatching { refreshStateLocked(sync = true) }
                        }
                        // Anti-double-pay - the pay may still settle via Bark pending sends.
                        // Pin the hash in the error so the UI warns against blind retry.
                        val stillPending =
                            runCatching { w.pendingLightningSends().isNotEmpty() }
                                .getOrDefault(false)
                        val base = localizedString(R.string.ark_send_lightning_unknown)
                        val hashSuffix =
                            lightningInvoiceHash?.take(8)?.takeIf { it.isNotBlank() }
                                ?.let { " · $it" }.orEmpty()
                        val pendingSuffix = if (stillPending) " · pending" else ""
                        _sendState.value = ArkSendState.Error(base + hashSuffix + pendingSuffix)
                        return@withContext
                    }
                    finishSuccessfulSend(
                        w = w,
                        kind = kind,
                        dest = dest,
                        amount = amount,
                        label = prepared.label,
                        walletId = prepared.walletId,
                        movementId = pendingMovementId,
                        detail = lightningSendDetail(settled),
                    )
                    return@withContext
                }
                finishSuccessfulSend(
                    w = w,
                    kind = kind,
                    dest = dest,
                    amount = amount,
                    label = prepared.label,
                    walletId = prepared.walletId,
                    movementId = pendingMovementId,
                    detail = payStatus?.let { lightningSendDetail(it) },
                )
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException && isLightning) {
                    val settled = awaitLightningSettlement(w, lightningInvoiceHash)
                    if (settled is LightningSendStatus.Paid) {
                        finishSuccessfulSend(
                            w = w,
                            kind = kind,
                            dest = dest,
                            amount = amount,
                            label = prepared.label,
                            walletId = prepared.walletId,
                            movementId = pendingMovementId,
                            detail = lightningSendDetail(settled),
                        )
                        return@withContext
                    }
                    mutex.withLock {
                        if (wallet === w) runCatching { refreshStateLocked(sync = true) }
                    }
                    val base = localizedString(R.string.ark_send_lightning_unknown)
                    val hashSuffix =
                        lightningInvoiceHash?.take(8)?.takeIf { it.isNotBlank() }
                            ?.let { " · $it" }.orEmpty()
                    _sendState.value = ArkSendState.Error(base + hashSuffix + " · pending")
                    return@withContext
                }
                throw e
            } catch (e: Exception) {
                val failure = publicError(e)
                val definitive = ArkSendFailurePolicy.isDefinitive(failure)
                // Bark input-selection failure is thrown before any
                // checkpoint/movement exists: a fast local failure. Skip the
                // post-failure full sync below for it (bounded only by
                // ARK_SYNC_TIMEOUT_MS under mutex, all painted as Sending).
                val insufficientSelection = ArkSendFailurePolicy.isInsufficientSelection(failure)
                // Only local/validation failures are tombstoned. A server or
                // transport error can arrive after Bark cosigned the arkoor send
                // (inputs spent, destination registered) or after Lightning was
                // dispatched; hiding the pending movement would invite a double
                // payment. Unknown outcomes stay visible and force a sync first.
                if (definitive) {
                    recordFailedArkSend(prepared.walletId, dest, amount, lightningInvoiceHash)
                }
                mutex.withLock {
                    if (wallet === w) {
                        runCatching { refreshStateLocked(sync = !insufficientSelection) }
                    }
                }
                if (isStaleInputError(failure)) {
                    _sendState.value =
                        ArkSendState.Error(localizedString(R.string.ark_send_input_not_spendable))
                    reconcileStaleSendInput(w, prepared.walletId)
                } else if (!definitive) {
                    // The pay call can throw after the ASP accepted / the tx was
                    // broadcast (slow chain source, lost response). The post-error
                    // hydrate above is the only proof of outcome: if the outgoing
                    // movement exists, report success instead of a false failure.
                    val reconciled =
                        if (_loadedWalletId.value == prepared.walletId &&
                            // Offboard/onchain broadcasts are verified by txid, not by a
                            // movement row - a built-but-not-broadcast tx would look sent.
                            kind != ArkPayKind.ONCHAIN
                        ) {
                            findReconciledSendMovement(dest, amount, kind, pendingMovementId)
                        } else {
                            null
                        }
                    if (reconciled != null) {
                        SecureLog.w(
                            TAG,
                            "Ark send reported an error but movement ${reconciled.id} was created - treating as sent",
                        )
                        finishSuccessfulSend(
                            w = w,
                            kind = kind,
                            dest = dest,
                            amount = amount,
                            label = prepared.label,
                            walletId = prepared.walletId,
                            movementId = reconciled.id,
                            detail = null,
                        )
                    } else {
                        _sendState.value =
                            ArkSendState.Error(localizedString(R.string.ark_send_result_unknown))
                    }
                } else if (insufficientSelection) {
                    val freshSpendable =
                        runCatching { w.balance().spendableSats.toLong() }
                            .getOrDefault(_arkState.value.spendableSats)
                    _sendState.value =
                        ArkSendState.Error(
                            localizedString(
                                R.string.ark_error_insufficient_available_format,
                                "%,d".format(Locale.US, freshSpendable),
                            ),
                        )
                } else {
                    _sendState.value = ArkSendState.Error(failure)
                }
            } finally {
                sendInFlight.set(false)
            }
        }

    /**
     * Server rejected our inputs as already spent - almost always a stale local
     * DB (e.g. another device on this seed moved the funds). Never matches blank.
     */
    private fun isStaleInputError(message: String): Boolean =
        message.isNotBlank() && message.contains("is not spendable", ignoreCase = true)

    /**
     * Outgoing movement created by a send whose call threw after the ASP accepted
     * it (or after the tx was broadcast). Matches the returned movement id first,
     * then destination + amount inside a short window; never a failed row.
     */
    private fun findReconciledSendMovement(
        dest: String,
        amountSats: Long?,
        kind: ArkPayKind,
        movementId: Int?,
    ): ArkMovement? {
        val movements = _arkState.value.movements
        if (movementId != null && movementId > 0) {
            movements.firstOrNull { it.id == movementId }?.let { return it }
        }
        val now = System.currentTimeMillis()
        return movements
            .asReversed()
            .filter { it.effectiveBalanceSats < 0L }
            .filter { !isMovementFailed(it.status) }
            .filter { movement ->
                val created =
                    parseArkMovementMillis(movement.createdAt)
                        ?: parseArkMovementMillis(movement.updatedAt)
                created == null || now - created <= SEND_RECONCILE_WINDOW_MS
            }
            .firstOrNull { movement ->
                val sameAmount =
                    amountSats == null ||
                        kotlin.math.abs(
                            kotlin.math.abs(movement.effectiveBalanceSats) - amountSats,
                        ) <= 2L
                if (!sameAmount) return@firstOrNull false
                when (kind) {
                    ArkPayKind.ARKOOR ->
                        movement.sentToAddresses.any { it.equals(dest, ignoreCase = true) }
                    ArkPayKind.ONCHAIN ->
                        movement.sentToAddresses.any { it.equals(dest, ignoreCase = true) } ||
                            ArkDepositPolicy.movementChainTxids(movement).isNotEmpty()
                    else ->
                        movement.lightningInvoice?.equals(dest, ignoreCase = true) == true ||
                            movement.sentToAddresses.any { it.equals(dest, ignoreCase = true) }
                }
            }
    }

    /** BDK coin selection could not fund amount + fee (dust-size balance vs fee pad). */
    private fun isInsufficientFundsError(message: String): Boolean =
        message.isNotBlank() && message.contains("insufficient", ignoreCase = true)

    /**
     * Record a failed send so its Bark pending ghost never paints as Pending.
     * Must run BEFORE the post-failure refresh (which is what paints the ghost).
     * Immediately purges any already-painted/journaled/cached copy.
     */
    private suspend fun recordFailedArkSend(
        walletId: String?,
        dest: String,
        amountSats: Long?,
        paymentHash: String? = null,
    ) {
        if (walletId.isNullOrBlank() || dest.isBlank()) return
        val now = System.currentTimeMillis()
        val hash = paymentHash?.trim()?.takeIf { it.isNotBlank() }?.lowercase(Locale.US)
        synchronized(failedArkSends) {
            failedArkSends.removeAll { now - it.timestampMs > FAILED_SEND_TOMBSTONE_TTL_MS }
            failedArkSends.removeAll { it.walletId == walletId && it.dest.equals(dest, ignoreCase = true) && it.amountSats == amountSats }
            failedArkSends.add(FailedArkSend(walletId, dest.trim(), amountSats, now, hash))
            while (failedArkSends.size > MAX_FAILED_SEND_TOMBSTONES) {
                failedArkSends.removeAt(0)
            }
        }
        runCatching { secureStorage.addArkFailedSend(walletId, dest.trim(), amountSats) }
        mutex.withLock {
            if (_loadedWalletId.value != walletId && _arkState.value.walletId != walletId) return@withLock
            val filtered = filterFailedSendPhantoms(walletId, _arkState.value.movements)
            if (filtered.size != _arkState.value.movements.size) {
                _arkState.value = _arkState.value.copy(movements = filtered)
                secureStorage.saveArkWalletStateCache(walletId, _arkState.value)
            }
        }
        runCatching {
            val journal = secureStorage.getArkMovementJournal(walletId)
            if (journal.isNotEmpty()) {
                val filtered = filterFailedSendPhantoms(walletId, journal)
                if (filtered.size != journal.size) {
                    secureStorage.saveArkMovementJournal(walletId, filtered)
                }
            }
        }
    }

    private fun activeFailedArkSends(walletId: String): List<FailedArkSend> {
        val now = System.currentTimeMillis()
        val inMemory =
            synchronized(failedArkSends) {
                failedArkSends.removeAll { now - it.timestampMs > FAILED_SEND_TOMBSTONE_TTL_MS }
                failedArkSends.filter { it.walletId == walletId }
            }
        val persisted =
            runCatching { secureStorage.getArkFailedSends(walletId) }.getOrDefault(emptyList())
                .mapNotNull { (dest, amount, timestamp) ->
                    if (now - timestamp > FAILED_SEND_TOMBSTONE_TTL_MS) return@mapNotNull null
                    FailedArkSend(walletId, dest, amount?.takeIf { it >= 0L }, timestamp)
                }
        if (persisted.isEmpty()) return inMemory
        // Backfill memory so later filters stay cheap; dedupe on dest+amount.
        synchronized(failedArkSends) {
            persisted.forEach { tombstone ->
                if (failedArkSends.none { it.walletId == walletId && it.dest.equals(tombstone.dest, ignoreCase = true) && it.amountSats == tombstone.amountSats }) {
                    failedArkSends.add(tombstone)
                }
            }
            while (failedArkSends.size > MAX_FAILED_SEND_TOMBSTONES) {
                failedArkSends.removeAt(0)
            }
        }
        return (inMemory + persisted)
            .distinctBy { it.dest.lowercase(Locale.US) + "|" + it.amountSats }
    }

    /** True when [movement] looks like the pending ghost of a send that already threw. */
    private fun isFailedSendPhantom(
        movement: ArkMovement,
        tombstones: List<FailedArkSend>,
        nowMs: Long,
    ): Boolean {
        if (tombstones.isEmpty()) return false
        if (movement.effectiveBalanceSats >= 0L) return false
        if (!movement.completedAt.isNullOrBlank()) return false
        if (isMovementTerminalComplete(movement.status) || isMovementFailed(movement.status)) return false
        if (!isMovementExplicitPending(movement.status)) return false
        val isLightningMovement =
            !movement.paymentHash.isNullOrBlank() || !movement.lightningInvoice.isNullOrBlank() ||
                !movement.lightningOffer.isNullOrBlank()
        for (tombstone in tombstones) {
            if (nowMs - tombstone.timestampMs > FAILED_SEND_TOMBSTONE_TTL_MS) continue
            if (isLightningMovement) {
                // A Lightning ghost is only suppressed by the tombstone of that
                // same payment - matching payment hash, or the exact invoice /
                // offer that was attempted. ARKOOR/ONCHAIN tombstones must never
                // hide a real Lightning payment (and vice versa).
                val hashMatch =
                    !tombstone.paymentHash.isNullOrBlank() &&
                        movement.paymentHash.equals(tombstone.paymentHash, ignoreCase = true)
                val invoiceMatch =
                    movement.lightningInvoice?.equals(tombstone.dest, ignoreCase = true) == true ||
                        movement.lightningOffer?.equals(tombstone.dest, ignoreCase = true) == true
                if (!hashMatch && !invoiceMatch) continue
            } else {
                if (!tombstone.paymentHash.isNullOrBlank()) continue
                val amount = tombstone.amountSats
                if (amount != null && amount > 0L) {
                    val outflow = kotlin.math.abs(movement.effectiveBalanceSats)
                    val intended = kotlin.math.abs(movement.intendedBalanceSats)
                    if (outflow != amount && intended != amount &&
                        kotlin.math.abs(outflow - amount) > FAILED_SEND_AMOUNT_TOLERANCE_SATS &&
                        kotlin.math.abs(intended - amount) > FAILED_SEND_AMOUNT_TOLERANCE_SATS
                    ) {
                        continue
                    }
                }
                val destMatch =
                    movement.sentToAddresses.any { it.equals(tombstone.dest, ignoreCase = true) } ||
                        // Bark omits ARKOOR peers - an empty peer list + matching amount +
                        // recent creation is the phantom signature.
                        (movement.sentToAddresses.isEmpty() && movement.onchainTxids.isEmpty())
                if (!destMatch) continue
            }
            val createdMs = parseArkMovementMillis(movement.createdAt)
            if (createdMs != null) {
                // Ghost is created at send time; ignore older legit pendings.
                if (kotlin.math.abs(tombstone.timestampMs - createdMs) > FAILED_SEND_CREATE_WINDOW_MS) continue
            } else if (nowMs - tombstone.timestampMs > FAILED_SEND_UNKNOWN_TIME_MATCH_MS) {
                continue
            }
            return true
        }
        return false
    }

    private fun filterFailedSendPhantoms(
        walletId: String,
        movements: List<ArkMovement>,
    ): List<ArkMovement> {
        if (movements.isEmpty()) return movements
        val tombstones = activeFailedArkSends(walletId)
        if (tombstones.isEmpty()) return movements
        val now = System.currentTimeMillis()
        return movements.filterNot { isFailedSendPhantom(it, tombstones, now) }
    }

    private fun isMovementTerminalComplete(status: String): Boolean {
        val n = status.trim().lowercase(Locale.US)
        return n in setOf("complete", "completed", "confirmed", "settled", "success", "successful", "finished", "done", "ok", "finalized") ||
            n.contains("complete") || n.contains("settled") || n.contains("finish")
    }

    private fun isMovementFailed(status: String): Boolean {
        val n = status.trim().lowercase(Locale.US)
        return n in setOf("failed", "error", "cancelled", "canceled") ||
            n.contains("fail") || n.contains("error")
    }

    private fun isMovementExplicitPending(status: String): Boolean {
        val n = status.trim().lowercase(Locale.US)
        if (n.isBlank()) return true
        if (isMovementTerminalComplete(n) || isMovementFailed(n)) return false
        return n in setOf("pending", "inprogress", "in_progress", "confirming", "unconfirmed", "boarding", "mempool", "broadcast", "broadcasted") ||
            n.contains("pending") || n.contains("boarding") || n.contains("unconfirm") ||
            n.contains("in_progress") || n.contains("inprogress") ||
            (n.contains("confirming") && !n.contains("confirmed"))
    }

    private fun parseArkMovementMillis(raw: String): Long? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        value.toLongOrNull()?.takeIf { it > 0L }?.let { epoch ->
            return if (epoch > 10_000_000_000L) epoch else epoch * 1000L
        }
        runCatching { return Instant.parse(value).toEpochMilli() }
        runCatching { return java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        runCatching { return Instant.parse(value.replace(' ', 'T')).toEpochMilli() }
        return null
    }

    /**
     * After a stale-input failure, run a full hydrate (no spinner) so local VTXO
     * state converges with the ASP. Never rescans the mailbox on its own - that
     * is a user action (Full Sync or Rescan Mailbox). Bails internally when the
     * session moved on.
     */
    private fun reconcileStaleSendInput(expectedWallet: Wallet, walletId: String?) {
        if (walletId.isNullOrBlank()) return
        eventScope.launch {
            val onchain =
                mutex.withLock { if (wallet === expectedWallet) onchainWallet else null }
            hydrateFromAspOutsideLock(
                reason = "send-stale-input",
                expectedWallet = expectedWallet,
                onchain = onchain,
                generation = loadGeneration.get(),
                walletId = walletId,
                attemptBoard = false,
                indicateSync = false,
            )
        }
    }

    /** Anything in flight that a session-DB wipe + mailbox rescan could strand. */
    private fun hasMailboxRescanBlockingActivity(state: ArkWalletState): Boolean {
        val walletId = state.walletId ?: _loadedWalletId.value
        val openInvoice =
            walletId?.let { secureStorage.getArkOpenLightningInvoice(it) } != null
        return sendInFlight.get() || boardInFlight || onchainRecoverInFlight || openInvoice ||
            exitStateUnknown || state.pendingExitSats > 0L || state.pendingInRoundSats > 0L ||
            // bark 0.8.0 - in-progress arkoor send / offboard sats are separate buckets.
            state.pendingArkoorSendSats > 0L || state.pendingOffboardSats > 0L ||
            (walletId?.let { secureStorage.getArkPendingClaim(it) } != null) ||
            state.hasPendingExits || state.claimableExitVtxos.isNotEmpty() ||
            state.pendingBoardSats > 0L ||
            state.pendingRefreshVtxoIds.isNotEmpty() ||
            trackedRefreshVtxoIds.isNotEmpty() || trackedRefreshRoundId != null ||
            state.claimableLightningReceiveSats > 0L || state.pendingLightningSendSats > 0L
    }

    private data class CompletedSendMetadata(
        val kind: ArkPayKind,
        val dest: String,
        val amount: Long?,
        val label: String?,
        val walletId: String?,
        val movementId: Int?,
    )

    private suspend fun finishSuccessfulSend(
        w: Wallet,
        kind: ArkPayKind,
        dest: String,
        amount: Long?,
        label: String?,
        walletId: String?,
        movementId: Int? = null,
        detail: String?,
    ) {
        if (!walletId.isNullOrBlank() && dest.isNotBlank()) {
            // A retry that now succeeds must un-suppress this payment.
            synchronized(failedArkSends) {
                failedArkSends.removeAll {
                    it.walletId == walletId && it.dest.equals(dest, ignoreCase = true) && it.amountSats == amount
                }
            }
            runCatching { secureStorage.removeArkFailedSend(walletId, dest, amount) }
        }
        val metadata = CompletedSendMetadata(kind, dest, amount, label, walletId, movementId)
        // Never take [mutex] before publishing: a movement-notification refresh can
        // hold it for the length of its Esplora calls while the payment is already done.
        _sendState.value =
            ArkSendState.Sent(
                detail =
                    detail?.takeIf { it.isNotBlank() }
                        ?: dest.takeIf { kind == ArkPayKind.ARKOOR || kind == ArkPayKind.ONCHAIN },
            )
        // Payment is already settled. Do not hold the success dialog on ASP sync,
        // on-chain sync, history hydration and the Esplora deposit crawls behind it.
        scheduleSuccessfulSendRefresh(w, metadata)
    }

    /** Persist metadata that is already known without waiting for a history rebuild. */
    private fun stageSuccessfulSendMetadataLocked(metadata: CompletedSendMetadata) {
        val walletId = metadata.walletId ?: return
        val movementId = metadata.movementId
        if (metadata.dest.isNotBlank() &&
            (metadata.kind == ArkPayKind.ARKOOR || metadata.kind == ArkPayKind.ONCHAIN) &&
            movementId != null && movementId > 0
        ) {
            pendingSendDestination = metadata.dest
            pendingSendAmountSats = metadata.amount
            pendingSendKind = metadata.kind
            pendingSendMovementId = movementId
            // Persists by id even before the new movement appears in history.
            attachPendingSendDestinationLocked(walletId)
        }
        if (movementId != null && movementId > 0 && !metadata.label.isNullOrBlank()) {
            saveMovementLabel(walletId, movementId, metadata.label)
        }
    }

    private fun scheduleSuccessfulSendRefresh(
        w: Wallet,
        metadata: CompletedSendMetadata,
    ) = scheduleSuccessfulSendsRefresh(w, listOf(metadata))

    private fun scheduleSuccessfulSendsRefresh(
        w: Wallet,
        sends: List<CompletedSendMetadata>,
    ) {
        if (sends.isEmpty()) return
        eventScope.launch {
            withArkContext {
                mutex.withLock {
                    if (wallet !== w) return@withLock
                    sends.forEach { stageSuccessfulSendMetadataLocked(it) }
                    // Paint the local Bark history immediately. A network sync can
                    // block for minutes on a large wallet; the movement is already
                    // in the local DB, so sync=false is enough to show it.
                    val refreshed = runCatching { refreshStateLocked(sync = false) }.isSuccess
                    if (refreshed) {
                        // Newest first lets legacy/no-id batch rows consume distinct
                        // history entries even when amounts repeat.
                        sends.asReversed().forEach { metadata ->
                            attachCompletedSendDestinationLocked(metadata)
                            val movementId = metadata.movementId
                            if (movementId == null || movementId <= 0) {
                                metadata.walletId?.let { walletId ->
                                    saveSuccessfulSendLabelFallbackLocked(walletId, metadata)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Legacy/no-id label fallback, safe only after fresh history has been hydrated. */
    private fun saveSuccessfulSendLabelFallbackLocked(
        walletId: String,
        metadata: CompletedSendMetadata,
    ) {
        val label = metadata.label?.takeIf { it.isNotBlank() } ?: return
        val labeled =
            _arkState.value.movements
                .asReversed()
                .firstOrNull { movement ->
                    movement.effectiveBalanceSats < 0L &&
                        (
                            movement.sentToAddresses.any {
                                it.equals(metadata.dest, ignoreCase = true)
                            } ||
                                // Lightning sends often carry no sent-to address.
                                movement.lightningInvoice?.equals(metadata.dest, ignoreCase = true) == true
                        ) &&
                        movement.label.isNullOrBlank()
                }
        if (labeled != null) {
            saveMovementLabel(walletId, labeled.id, label)
        }
    }

    private suspend fun awaitLightningSendStatus(
        wallet: Wallet,
        paymentHash: String?,
        pay: suspend () -> LightningSendStatus,
    ): LightningSendStatus =
        try {
            withTimeout(LIGHTNING_PAY_TIMEOUT_MS.milliseconds) { pay() }
        } catch (e: TimeoutCancellationException) {
            pollLightningSendStatus(wallet, paymentHash) ?: throw e
        }

    private suspend fun awaitLightningSettlement(
        wallet: Wallet,
        paymentHash: String?,
    ): LightningSendStatus {
        val shortHash = paymentHash?.takeIf { it.isNotBlank() }?.take(8)
        repeat(LIGHTNING_SETTLE_POLL_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(LIGHTNING_SETTLE_POLL_INTERVAL_MS.milliseconds)
            val status = pollLightningSendStatus(wallet, paymentHash)
            when (status) {
                is LightningSendStatus.Paid -> {
                    SecureLog.d(TAG, "Ark LN send settled Paid hash=$shortHash")
                    return status
                }
                is LightningSendStatus.InProgress, LightningSendStatus.Unknown, null -> Unit
            }
        }
        val final =
            pollLightningSendStatus(wallet, paymentHash)
                ?: LightningSendStatus.Unknown
        SecureLog.d(TAG, "Ark LN send settlement gave up hash=$shortHash status=${final::class.simpleName}")
        return final
    }

    private suspend fun pollLightningSendStatus(
        wallet: Wallet,
        paymentHash: String?,
    ): LightningSendStatus? {
        // Truncated hash only - full hashes correlate payments in log captures.
        val shortHash = paymentHash?.takeIf { it.isNotBlank() }?.take(8)
        if (!paymentHash.isNullOrBlank()) {
            runCatching { wallet.checkLightningPayment(paymentHash, wait = false) }
                .getOrNull()
                ?.let {
                    SecureLog.d(
                        TAG,
                        "Ark LN send status via checkLightningPayment hash=$shortHash " +
                            "status=${it::class.simpleName}",
                    )
                    return it
                }
            runCatching { wallet.lightningSendState(paymentHash) }
                .getOrNull()
                ?.let {
                    SecureLog.d(
                        TAG,
                        "Ark LN send status via lightningSendState hash=$shortHash " +
                            "status=${it::class.simpleName}",
                    )
                    return it
                }
        }
        // No hash (BOLT12/LNURL/LN-address) or hash lookup missed - never coerce
        // an unrelated pending send - return Unknown so the UI does not mark the
        // wrong payment Paid. Hash-scoped queries above already covered BOLT11.
        val pendingCount = runCatching { wallet.pendingLightningSends().size }.getOrNull()
        SecureLog.d(
            TAG,
            "Ark LN send status unknown hash=$shortHash pendingCount=$pendingCount",
        )
        return null
    }

    private fun extractLightningPaymentHash(invoiceOrOffer: String): String? =
        runCatching {
            val bolt11 = lwk.Bolt11Invoice(stripLightningScheme(invoiceOrOffer))
            try {
                bolt11.paymentHash().lowercase().takeIf { it.isNotBlank() }
            } finally {
                runCatching { bolt11.destroy() }
            }
        }.getOrNull()

    private fun clearPreparedSendStateLocked() {
        preparedWalletId = null
        preparedGeneration = -1L
        preparedDestination = null
        preparedAmountSats = null
        preparedGrossSats = null
        preparedMethod = null
        preparedPayKind = null
        preparedUseAllFunds = false
        preparedLabel = null
        preparedMultiItems = emptyList()
        preparedMultiLabel = null
    }

    suspend fun prepareBoard(amountSats: Long, boardAll: Boolean) =
        withArkContext withContext@{
            mutex.withLock {
                val w = wallet
                if (w == null) {
                    _transferState.value = ArkTransferState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                    return@withLock
                }
                val walletId = _loadedWalletId.value
                val hasPassphrase = !walletId.isNullOrBlank() && !secureStorage.getPassphrase(walletId).isNullOrEmpty()
                _transferState.value = ArkTransferState.Preparing
                try {
                    // Always estimate with a concrete amount. boardAll still uses the
                    // requested amountSats (UI passes available L1 balance when Max).
                    val estimateAmount = amountSats.coerceAtLeast(1L)
                    if (estimateAmount <= 0L) {
                        _transferState.value = ArkTransferState.Error(localizedString(R.string.ark_enter_amount))
                        return@withLock
                    }
                    val minBoard = _arkState.value.minBoardAmountSats
                    if (!boardAll && minBoard != null && minBoard > 0L && estimateAmount < minBoard) {
                        _transferState.value =
                            ArkTransferState.Error(
                                localizedString(
                                    R.string.ark_boarding_min_format,
                                    "%,d".format(Locale.US, minBoard),
                                ),
                            )
                        return@withLock
                    }
                    val estimate = w.estimateBoardFee(estimateAmount.toULong())
                    val boardFeeSats = estimate.feeSats.toLong()
                    // Single-tx self-board (default) - mint a Bark funding destination and
                    // build the funding tx in the L1 wallet against it. No PDK involved -
                    // Bark only needs the PSBT. Passphrase wallets can use this path
                    // because funding comes from L1 (passphrase-capable), not Bark's
                    // bundled on-chain wallet (which stays null for passphrase wallets).
                    // Native board protocol (0.9.2+ FFI carries the cosign session on
                    // BoardFundingInfo): mint at preview only to pin the reviewed
                    // address, fee and amount. At confirm, boardSingleTxFunding re-mints
                    // a fresh funding address and builds/signs against it, so the server
                    // cosigns a session that is still live; this preview mint's session
                    // is never echoed back for cosigning.
                    val funding =
                        runCatching {
                            val minted = w.boardFundingAddress()
                            ArkTransferState.BoardFundingInfo(
                                address = minted.address,
                                userPubkey = minted.userPubkey,
                                expiryHeight = minted.expiryHeight,
                                sessionEphemeralServerPubkey = minted.session?.ephemeralServerPubkey,
                                sessionServerPubNonce = minted.session?.serverPubNonce,
                            )
                        }.getOrNull()
                    if (funding != null) {
                        _transferState.value =
                            ArkTransferState.BoardPreview(
                                amountSats = amountSats,
                                feeSats = boardFeeSats,
                                netAmountSats = estimate.netAmountSats.toLong(),
                                boardAll = boardAll,
                                bitcoinDepositAddress = funding.address,
                                feeRateSatPerVb = feeRateFromEstimate(estimate),
                                grossAmountSats = estimate.grossAmountSats.toLong(),
                                boardFunding = funding,
                                boardFeeSats = boardFeeSats,
                                walletId = _loadedWalletId.value,
                                sessionGeneration = loadGeneration.get(),
                            )
                        return@withLock
                    }
                    // Funding-address mint failed - fall back to legacy 2-tx preview.
                    if (hasPassphrase || onchainWallet == null) {
                        _transferState.value =
                            ArkTransferState.Error(
                                localizedString(
                                    if (hasPassphrase) {
                                        R.string.ark_error_passphrase_board_unavailable
                                    } else {
                                        R.string.ark_error_onchain_wallet_unavailable
                                    },
                                ),
                            )
                        return@withLock
                    }
                    // BTC→Ark boards from Bark's bundled on-chain wallet; show that Bitcoin address.
                    val bitcoinDepositAddress =
                        resolveUnusedBitcoinDepositAddressLocked(forceNew = false)
                    _transferState.value =
                        ArkTransferState.BoardPreview(
                            amountSats = amountSats,
                            feeSats = boardFeeSats,
                            netAmountSats = estimate.netAmountSats.toLong(),
                            boardAll = boardAll,
                            bitcoinDepositAddress = bitcoinDepositAddress,
                            feeRateSatPerVb = feeRateFromEstimate(estimate),
                            grossAmountSats = estimate.grossAmountSats.toLong(),
                            boardFunding = null,
                            boardFeeSats = boardFeeSats,
                            walletId = _loadedWalletId.value,
                            sessionGeneration = loadGeneration.get(),
                        )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _transferState.value = ArkTransferState.Error(publicError(e))
                }
            }
        }

    /**
     * Finish BTC→Ark after Ibis L1 funding broadcast. Completes immediately with the L1
     * funding txid - this is "funding broadcast", not "boarded" (board success is
     * reported separately via BoardSucceeded). Do not block on Bark Esplora sync /
     * board (that hung Confirm for ~1 min). Auto-board only when the user opted in;
     * otherwise funds stay on-chain until the Boarding tab.
     */
    fun completeLayer1Funding(fundingTxid: String) {
        boardInFlight = false
        val txid = fundingTxid.trim()
        _transferState.value =
            ArkTransferState.Completed(detail = txid.takeIf { it.isNotBlank() })
        if (txid.isNotBlank()) {
            recordBoardFundingTxid(txid)
        }
        if (secureStorage.isArkAutoBoardEnabled()) {
            scheduleDeferredBoardAttempts()
        } else {
            // Paint on-chain deposit without boarding.
            eventScope.launch {
                runCatching { refreshState(indicateSync = false) }
            }
        }
    }

    /**
     * Resolve Bark's on-chain deposit address for legacy-fallback sends.
     * Null when the bundled on-chain wallet is unavailable (e.g. passphrase
     * wallets) - those have no 2-tx path to fall back to.
     */
    suspend fun legacyDepositAddressForFallback(): String? =
        withArkContext withContext@{
            mutex.withLock {
                if (wallet == null || onchainWallet == null) return@withLock null
                runCatching { resolveUnusedBitcoinDepositAddressLocked(forceNew = false) }.getOrNull()
            }
        }

    /**
     * Mint a fresh new-protocol board funding address at confirm time.
     *
     * The server keeps a board cosign session only briefly and signs one exit
     * transaction per session, so the address used for building/signing must be
     * minted immediately before [boardPsbt] runs - a preview-time mint can be
     * stale by the time the user confirms on the L1 screen.
     */
    suspend fun mintBoardFundingAddress(): ArkTransferState.BoardFundingInfo? =
        withArkContext withContext@{
            mutex.withLock {
                val w = wallet ?: return@withLock null
                try {
                    val minted = w.boardFundingAddress()
                    ArkTransferState.BoardFundingInfo(
                        address = minted.address,
                        userPubkey = minted.userPubkey,
                        expiryHeight = minted.expiryHeight,
                        sessionEphemeralServerPubkey = minted.session?.ephemeralServerPubkey,
                        sessionServerPubNonce = minted.session?.serverPubNonce,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }

    /**
     * Register a fully-signed single-tx board funding PSBT with Bark (`boardPsbt`).
     * Bark cosigns the board against this exact transaction - the PSBT must already
     * carry final signatures (see `buildSignedBoardFundingTx`), and [funding] must
     * be the fresh destination minted by [mintBoardFundingAddress] at confirm time,
     * echoed back unchanged with its cosign session scalars.
     *
     * Returns the board funding txid. No transfer-state or event side effects:
     * the caller falls back to the legacy 2-tx path on failure, so a Bark
     * rejection stays transparent.
     */
    suspend fun boardSingleTxFunding(
        signedPsbtBase64: String,
        funding: ArkTransferState.BoardFundingInfo,
    ): Result<String> =
        withArkContext withContext@{
            mutex.withLock {
                val w = wallet
                    ?: return@withLock Result.failure(
                        IllegalStateException(localizedString(R.string.ark_error_wallet_not_loaded)),
                    )
                try {
                    val pending =
                        w.boardPsbt(
                            psbtBase64 = signedPsbtBase64,
                            funding =
                                uniffi.bark.BoardFundingInfo(
                                    address = funding.address,
                                    expiryHeight = funding.expiryHeight,
                                    userPubkey = funding.userPubkey,
                                    session = funding.sessionEphemeralServerPubkey?.let { pubkey ->
                                        funding.sessionServerPubNonce?.let { nonce ->
                                            uniffi.bark.BoardCosignSession(
                                                ephemeralServerPubkey = pubkey,
                                                serverPubNonce = nonce,
                                            )
                                        }
                                    },
                                ),
                        )
                    runCatching { w.syncPendingBoards() }
                    Result.success(pending.txid)
                } catch (e: CancellationException) {
                    // Never swallow cancellation into a fallback - the board may have
                    // registered server-side, and falling back would broadcast a
                    // second, different funding tx.
                    throw e
                } catch (e: Exception) {
                    Result.failure(IllegalStateException(publicError(e), e))
                }
            }
        }

    /**
     * Finish BTC→Ark after a single-tx board funding broadcast. The board is
     * already registered with Bark via [boardSingleTxFunding], so - unlike
     * [completeLayer1Funding] - no deferred board attempts are scheduled;
     * normal refresh/sync tracks the pending board to confirmation.
     *
     * No BoardSucceeded event here - like the legacy swap path, completion is
     * "funding broadcast, boarding pending" (surfaced by the transfer toast),
     * not "boarded".
     */
    fun completeSingleTxBoard(fundingTxid: String) {
        boardInFlight = false
        val txid = fundingTxid.trim()
        _transferState.value =
            ArkTransferState.Completed(detail = txid.takeIf { it.isNotBlank() })
        if (txid.isNotBlank()) {
            recordBoardFundingTxid(txid)
        }
        eventScope.launch {
            runCatching { refreshState(indicateSync = false) }
        }
    }

    /** Persist a board funding txid and resurface it on movements missing metadata. */
    private fun recordBoardFundingTxid(txid: String) {
        val walletId = _loadedWalletId.value
        if (walletId != null) {
            secureStorage.addArkFundingTxid(walletId, txid)
        }
        // Immediately resurface funding txid on any board movements missing metadata.
        runCatching {
            val current = _arkState.value
            if (current.movements.isNotEmpty()) {
                _arkState.value =
                    current.copy(
                        movements =
                            current.movements.map { movement ->
                                injectFundingTxid(movement, listOf(txid.lowercase()))
                            },
                    )
            }
        }
    }

    /** Marks BTC→Ark L1 funding in progress (dialog busy state). */
    fun markBoardFundingInProgress() {
        boardInFlight = true
        _transferState.value = ArkTransferState.InProgress
    }

    fun markBoardFundingFailed(message: String) {
        boardInFlight = false
        _transferState.value = ArkTransferState.Error(message)
    }

    /**
     * Kick off staggered board attempts (immediate + delayed). Cancels any previous schedule.
     * Only used when auto-board is enabled or after an explicit user board that needs retries.
     */
    fun scheduleDeferredBoardAttempts() {
        deferredBoardJob?.cancel()
        deferredBoardJob =
            eventScope.launch {
                val delaysMs =
                    longArrayOf(
                        0L,
                        15_000L,
                        45_000L,
                        90_000L,
                        180_000L,
                        300_000L,
                        600_000L,
                        900_000L,
                        1_200_000L,
                        1_800_000L,
                    )
                for ((index, waitMs) in delaysMs.withIndex()) {
                    if (waitMs > 0L) delay(waitMs.milliseconds)
                    if (wallet == null) break
                    // Auto path only - explicit board uses boardOnchain* APIs.
                    if (!secureStorage.isArkAutoBoardEnabled() && index > 0) break
                    val state = _arkState.value
                    if (
                        state.onchainTotalSats <= 0L &&
                        state.pendingBoardSats <= 0L &&
                        index > 0
                    ) {
                        break
                    }
                    val boarded = tryBoardPendingOnchainFunds(forceRefresh = true, force = false)
                    if (boarded) {
                        SecureLog.w(TAG, "Ark deferred board succeeded (attempt ${index + 1})")
                        repeat(4) { i ->
                            delay((if (i == 0) 10_000L else 30_000L).milliseconds)
                            if (wallet == null) return@launch
                            tryBoardPendingOnchainFunds(forceRefresh = true, force = false)
                            if (_arkState.value.pendingBoardSats <= 0L &&
                                _arkState.value.onchainTotalSats <= 0L
                            ) {
                                return@launch
                            }
                        }
                        break
                    }
                }
            }
    }

    /**
     * Explicit user board of all eligible on-chain funds ([Wallet.boardAll]).
     */
    suspend fun boardOnchainAll(): Result<Long> =
        withArkContext withContext@{
            mutex.withLock {
                val before = _arkState.value.onchainConfirmedSats
                val ok = boardPendingOnchainFundsLocked(force = true, amountSats = null)
                runCatching { refreshStateLocked(sync = true, attemptBoard = false) }
                if (ok) {
                    val amount = before.coerceAtLeast(0L)
                    _events.tryEmit(ArkEvent.BoardSucceeded(amountSats = amount))
                    Result.success(amount)
                } else {
                    Result.failure(
                        IllegalStateException(localizedString(R.string.ark_board_failed_generic)),
                    )
                }
            }
        }

    /**
     * Explicit user board of [amountSats] via [Wallet.boardAmount] (Bark coin-selects).
     */
    suspend fun boardOnchainAmount(amountSats: Long): Result<Long> =
        withArkContext withContext@{
            val amount = amountSats.coerceAtLeast(0L)
            if (amount <= 0L) {
                return@withContext Result.failure(
                    IllegalArgumentException(localizedString(R.string.ark_board_failed_generic)),
                )
            }
            val minBoard = _arkState.value.minBoardAmountSats
            if (minBoard != null && minBoard > 0L && amount < minBoard) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        localizedString(
                            R.string.ark_boarding_min_format,
                            "%,d".format(Locale.US, minBoard),
                        ),
                    ),
                )
            }
            mutex.withLock {
                val ok = boardPendingOnchainFundsLocked(force = true, amountSats = amount)
                runCatching { refreshStateLocked(sync = true, attemptBoard = false) }
                if (ok) {
                    _events.tryEmit(ArkEvent.BoardSucceeded(amountSats = amount))
                    Result.success(amount)
                } else {
                    Result.failure(
                        IllegalStateException(localizedString(R.string.ark_board_failed_generic)),
                    )
                }
            }
        }

    /**
     * Best-effort - sync Bark on-chain and board when allowed.
     * [force] true = user-initiated (ignores auto-board pref).
     */
    private suspend fun tryBoardPendingOnchainFunds(
        forceRefresh: Boolean = false,
        force: Boolean = false,
    ): Boolean {
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val boarded = boardPendingOnchainFundsLocked(force = force, amountSats = null)
                if (forceRefresh) {
                    runCatching { refreshStateLocked(sync = true, attemptBoard = false) }
                }
                boarded
            }
        }
    }

    /**
     * Session wipe erased the Bark on-chain DB's revealed-address set; replay the
     * deterministic [OnchainWallet.newAddress] sequence until every deposit address Ibis
     * handed out in previous sessions is revealed again. Without this the wallet's sync
     * scans nothing and confirmed deposits can never board or be recovered to L1.
     *
     * Callers hold [mutex] on the board path; recover may run it outside [mutex] because
     * [withArkContext] already serializes session operations.
     */
    private suspend fun catchUpOnchainDepositRevelation(onchain: OnchainWallet): Int {
        val walletId = _loadedWalletId.value ?: return 0
        // Counterparty destinations can never be re-derived by newAddress(), so
        // skipping them keeps this reveal replay from burning its budget.
        val external = externalOnchainAddresses(_arkState.value.movements)
        val known =
            secureStorage.getArkOnchainDepositAddressHistory(walletId)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filter { it.lowercase(Locale.US) !in external }
        if (known.isEmpty()) return 0
        val remaining = known.toMutableSet()
        var revealed = 0
        var consecutiveFailures = 0
        repeat(ONCHAIN_REVEAL_CATCHUP_MAX) {
            if (remaining.isEmpty()) return@repeat
            val addr =
                runCatching { onchain.newAddress() }
                    .getOrNull()
                    ?.trim()
                    .orEmpty()
            if (addr.isEmpty()) {
                consecutiveFailures++
                if (consecutiveFailures >= 2) return remaining.size
                return@repeat
            }
            consecutiveFailures = 0
            revealed++
            remaining.remove(addr)
        }
        if (remaining.isNotEmpty()) {
            SecureLog.w(
                TAG,
                "Ark on-chain reveal catch-up incomplete - ${remaining.size}/${known.size} " +
                    "known deposit address(es) not reproduced after $revealed reveals",
            )
        } else if (revealed > 0) {
            SecureLog.w(TAG, "Ark on-chain reveal catch-up - $revealed address(es) re-revealed")
        }
        return remaining.size
    }

    /**
     * Must hold [mutex]. Sync on-chain and optionally board.
     * [force] true = user-initiated (ignores auto-board pref).
     * [amountSats] null = boardAll; non-null = boardAmount.
     * Never boards while unilateral exits are pending (fee UTXOs).
     */
    private suspend fun boardPendingOnchainFundsLocked(
        force: Boolean = false,
        amountSats: Long? = null,
    ): Boolean {
        val w = wallet ?: return false
        if (!force && !secureStorage.isArkAutoBoardEnabled()) {
            runCatching { w.syncPendingBoards() }
            return false
        }
        val onchain = onchainWallet
        if (onchain == null) {
            SecureLog.w(TAG, "Ark board skipped - on-chain wallet not loaded")
            if (force || _arkState.value.hasInboundDeposit || _arkState.value.movements.isNotEmpty()) {
                emitOnchainUnavailableThrottled()
            }
            if (force) {
                _events.tryEmit(
                    ArkEvent.BoardFailed(
                        localizedString(R.string.ark_error_onchain_wallet_unavailable),
                    ),
                )
            }
            return false
        }
        val pendingExitsQuery = runCatching { w.hasPendingExits() }
        val hasPendingExits =
            ArkUnilateralExitPolicy.computeHasPendingExits(
                barkHasPending = pendingExitsQuery.getOrDefault(false),
                exitStates =
                    runCatching {
                        w.getExitVtxos().map { ArkBarkMappers.exitStateLabel(it.state) }
                    }.getOrDefault(_arkState.value.exitVtxos.map { it.state }),
            )
        // Fail closed - an unreadable exit set may hide in-flight exits whose CPFP
        // fee UTXOs boarding would compete for, stalling the exit.
        val exitsUnknown = pendingExitsQuery.isFailure
        if (!ArkUnilateralExitPolicy.shouldAutoBoardOnchainFunds(hasPendingExits) || exitsUnknown) {
            runCatching { w.syncPendingBoards() }
            if (force) {
                _events.tryEmit(
                    ArkEvent.BoardFailed(
                        localizedString(
                            if (hasPendingExits) {
                                R.string.ark_board_disabled_exit
                            } else {
                                R.string.ark_board_failed_generic
                            },
                        ),
                    ),
                )
            }
            return false
        }
        if (!onchainRevealCatchUpDone) {
            val remaining =
                catchUpOnchainDepositRevelation(onchain)
            if (remaining == 0) {
                onchainRevealCatchUpDone = true
            }
        }
        runCatching { onchain.sync() }
            .onFailure { SecureLog.w(TAG, "Ark on-chain sync failed - ${publicError(it)}") }
        var bal = runCatching { onchain.balance() }.getOrNull()
        var confirmed = bal?.confirmedSats?.toLong() ?: 0L
        var pending = bal?.pendingSats?.toLong() ?: 0L
        var total = bal?.totalSats?.toLong() ?: (confirmed + pending)
        if (total <= 0L && _arkState.value.onchainTotalSats > 0L) {
            delay(1_500L.milliseconds)
            runCatching { onchain.sync() }
            bal = runCatching { onchain.balance() }.getOrNull()
            confirmed = bal?.confirmedSats?.toLong() ?: 0L
            pending = bal?.pendingSats?.toLong() ?: 0L
            total = bal?.totalSats?.toLong() ?: (confirmed + pending)
        }
        if (total <= 0L) {
            SecureLog.d(
                TAG,
                "Ark board skipped - on-chain total=0 " +
                    "(uiOnchain=${_arkState.value.onchainTotalSats} " +
                    "pendingBoard=${_arkState.value.pendingBoardSats})",
            )
            if (_arkState.value.hasInboundDeposit) {
                blindBoardAttempts++
                if (blindBoardAttempts >= ONCHAIN_BLIND_BOARD_ATTEMPTS_ALERT) {
                    blindBoardAttempts = 0
                    SecureLog.w(
                        TAG,
                        "Ark board blind - Esplora sees deposit but Bark on-chain balance=0 " +
                            "after reveal catch-up + sync",
                    )
                    emitOnchainUnavailableThrottled()
                }
            }
            if (force) {
                _events.tryEmit(
                    ArkEvent.BoardFailed(localizedString(R.string.ark_board_failed_generic)),
                )
            }
            runCatching { w.syncPendingBoards() }
            return false
        }
        blindBoardAttempts = 0
        val boardResult =
            runCatching {
                if (amountSats != null && amountSats > 0L) {
                    w.boardAmount(amountSats.toULong())
                } else {
                    w.boardAll()
                }
            }.onFailure { err ->
                val msg = publicError(err)
                SecureLog.w(
                    TAG,
                    "Ark board deferred (onchain total=$total conf=$confirmed pend=$pending " +
                        "amount=$amountSats force=$force) - $msg",
                )
                if (force) {
                    _events.tryEmit(ArkEvent.BoardFailed(msg))
                }
            }
        runCatching { w.syncPendingBoards() }
        return boardResult.isSuccess
    }

    /**
     * Sweep confirmed Bark on-chain funds (stuck unboarded deposit) to a Layer 1 address.
     * Uses Bark [OnchainWallet.send] - not board.
     *
     * Native send/sync run **outside** [mutex] so a hung Esplora/send cannot brick Ark UI.
     * Mutex waits are bounded so a stuck refresh cannot pin the Recover spinner.
     */
    /** Sweep every confirmed Bark on-chain deposit to a Layer 1 address. */
    suspend fun recoverOnchainDepositToLayer1(
        destinationAddress: String,
        feeRateSatPerVb: Long = 2L,
    ): Result<String> =
        recoverOnchainFunds(
            destinationAddress = destinationAddress,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedOutpoints = null,
        )

    /**
     * Recover only the selected confirmed on-chain deposits to a Layer 1
     * address. Bark's on-chain wallet has no coin control, so the sweep is
     * amount-based - the selected total (minus fee) is sent, letting Bark's
     * coin selection pick the deposit outputs; any change returns to the Ark
     * on-chain balance.
     */
    suspend fun recoverSelectedOnchainDeposits(
        vtxoOutpoints: List<String>,
        destinationAddress: String,
        feeRateSatPerVb: Long = 2L,
    ): Result<String> =
        recoverOnchainFunds(
            destinationAddress = destinationAddress,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedOutpoints = vtxoOutpoints,
        )

    private suspend fun recoverOnchainFunds(
        destinationAddress: String,
        feeRateSatPerVb: Long,
        /** "txid:vout" keys to recover, or null to sweep everything confirmed. */
        selectedOutpoints: List<String>?,
    ): Result<String> =
        withArkContext withContext@{
            onchainRecoverInFlight = true
            try {
            val dest = destinationAddress.trim()
            if (dest.isBlank()) {
                return@withContext emitRecoverResult(
                    Result.failure(Exception(localizedString(R.string.loc_9f80cab8))),
                )
            }
            if (!ArkUnilateralExitPolicy.isUsableBitcoinClaimAddress(dest)) {
                return@withContext emitRecoverResult(
                    Result.failure(Exception(localizedString(R.string.loc_9f80cab8))),
                )
            }
            // Fail-closed like boarding - never sweep Bark on-chain while exits may
            // need those UTXOs for CPFP (AwaitingCpfpBroadcast stalls otherwise).
            val recoverBlockedByExits =
                _arkState.value.hasPendingExits ||
                    _arkState.value.pendingBoardSats > 0L ||
                    exitOperationMutex.isLocked ||
                    runCatching {
                        mutex.withLock { wallet }
                            ?.let { runCatching { it.hasPendingExits() }.getOrDefault(false) }
                            ?: false
                    }.getOrDefault(false)
            if (recoverBlockedByExits) {
                return@withContext emitRecoverResult(
                    Result.failure(Exception(localizedString(R.string.ark_board_disabled_exit))),
                )
            }
            val snapshot =
                withMutexTimeout(RECOVER_MUTEX_WAIT_MS) {
                    RecoverOnchainSnapshot(
                        onchain = onchainWallet,
                        walletId = _loadedWalletId.value,
                        deposit = snapshotPendingDepositForRecoverLocked(),
                        paintedConfirmedSats = _arkState.value.onchainConfirmedSats,
                        paintedUtxos = _arkState.value.onchainUtxos,
                    )
                } ?: return@withContext emitRecoverResult(
                    Result.failure(Exception(localizedString(R.string.ark_recover_onchain_busy))),
                )
            val onchain =
                snapshot.onchain
                    ?: return@withContext emitRecoverResult(
                        Result.failure(Exception(localizedString(R.string.ark_error_onchain_wallet_unavailable))),
                    )
            val walletId = snapshot.walletId
            val depositSnapshot = snapshot.deposit

            // send() spends already-indexed BDK UTXOs - do not Esplora-sync first.
            var confirmed =
                runCatching { onchain.balance().confirmedSats.toLong() }.getOrDefault(0L)
            if (confirmed <= 0L) {
                // A wiped/reopened session DB has no revealed deposit addresses, so sync
                // scans nothing. Replay the deterministic address sequence first; only
                // mark it done once every remembered address was reproduced (a cancelled
                // or partial catch-up must be retried on the next tap).
                if (!onchainRevealCatchUpDone) {
                    val remaining =
                        try {
                            withTimeout(RECOVER_ONCHAIN_REVEAL_TIMEOUT_MS.milliseconds) {
                                catchUpOnchainDepositRevelation(onchain)
                            }
                        } catch (err: TimeoutCancellationException) {
                            SecureLog.w(TAG, "Ark recover reveal catch-up timed out")
                            -1
                        } catch (err: CancellationException) {
                            throw err
                        }
                    if (remaining == 0) onchainRevealCatchUpDone = true
                }
                var syncFailure: Exception? = null
                for (attempt in 0 until 2) {
                    try {
                        withTimeout(RECOVER_ONCHAIN_SYNC_TIMEOUT_MS.milliseconds) {
                            onchain.sync()
                        }
                        syncFailure = null
                    } catch (err: TimeoutCancellationException) {
                        syncFailure = Exception(localizedString(R.string.ark_recover_onchain_timeout))
                    } catch (err: CancellationException) {
                        throw err
                    } catch (err: Exception) {
                        syncFailure = err
                    }
                    confirmed =
                        runCatching { onchain.balance().confirmedSats.toLong() }.getOrDefault(0L)
                    if (confirmed > 0L) break
                    if (attempt == 0) delay(1_500L.milliseconds)
                }
                // A painted total can outlive the UTXO it came from (previous-state
                // carryover). Verify against Esplora before treating it as real funds.
                if (confirmed <= 0L && snapshot.paintedConfirmedSats > 0L && walletId != null) {
                    val painted = liveOnchainDepositUtxos(walletId)
                    if (painted.isSuccess && painted.getOrThrow().isEmpty()) {
                        // Provider answered and no unspent deposit output remains - the
                        // paint is stale (already boarded/spent/recovered). Clear it so the
                        // UI stops advertising funds Bark cannot sweep.
                        withMutexTimeout(RECOVER_MUTEX_WAIT_MS) {
                            _arkState.value =
                                _arkState.value.copy(
                                    onchainConfirmedSats = 0L,
                                    onchainPendingSats = 0L,
                                    onchainUtxos = emptyList(),
                                )
                            secureStorage.saveArkWalletStateCache(
                                walletId,
                                _arkState.value.withNoiseMovementsFiltered(walletId),
                            )
                        }
                        return@withContext emitRecoverResult(
                            Result.failure(
                                Exception(localizedString(R.string.ark_recover_onchain_nothing)),
                            ),
                        )
                    }
                }
                // sync() only covers addresses this wallet instance has revealed, so a
                // restored/reused on-chain DB can miss a deposit Esplora already sees.
                // initialScan() is Bark's gap-limited full scan for exactly that case.
                if (confirmed <= 0L && snapshot.paintedConfirmedSats > 0L) {
                    try {
                        withTimeout(RECOVER_ONCHAIN_RESCAN_TIMEOUT_MS.milliseconds) {
                            onchain.initialScan(null)
                        }
                    } catch (err: TimeoutCancellationException) {
                        SecureLog.w(TAG, "Ark recover initialScan timed out")
                    } catch (err: CancellationException) {
                        throw err
                    } catch (err: Exception) {
                        SecureLog.w(TAG, "Ark recover initialScan failed - ${publicError(err)}")
                    }
                    confirmed =
                        runCatching { onchain.balance().confirmedSats.toLong() }.getOrDefault(0L)
                }
                if (confirmed <= 0L) {
                    // Esplora may already paint the deposit, so "nothing to recover" would
                    // hide the real cause - the sync failed or Bark has not indexed it yet.
                    SecureLog.w(
                        TAG,
                        "Ark recover found no confirmed on-chain funds " +
                            "(painted=${snapshot.paintedConfirmedSats} " +
                            "syncFailure=${syncFailure?.let { publicError(it) }})",
                    )
                    if (
                        snapshot.paintedConfirmedSats > 0L &&
                        walletId != null &&
                        !recoverOnchainReopenAttempted
                    ) {
                        // The attached on-chain wallet may still point at a dead loopback
                        // relay. Reopen once so the next tap uses a fresh relay/handle;
                        // loadWallet() must not run while withArkContext holds the session.
                        recoverOnchainReopenAttempted = true
                        pendingForcedSessionReopen = true
                        eventScope.launch { loadWallet(walletId) }
                    }
                    val failure = syncFailure
                    return@withContext emitRecoverResult(
                        Result.failure(
                            when {
                                failure != null -> Exception(publicError(failure))
                                snapshot.paintedConfirmedSats > 0L ->
                                    Exception(localizedString(R.string.ark_recover_onchain_not_indexed))
                                else -> Exception(localizedString(R.string.ark_recover_onchain_nothing))
                            },
                        ),
                    )
                }
            }

            // Amount to sweep - everything confirmed, or just the selected deposits.
            val selectedTargetSats =
                selectedOutpoints?.let { ids ->
                    if (ids.none { it.isNotBlank() }) {
                        return@withContext emitRecoverResult(
                            Result.failure(
                                Exception(localizedString(R.string.ark_recover_onchain_nothing)),
                            ),
                        )
                    }
                    ArkDepositPolicy.selectedOnchainTargetSats(
                        utxos = snapshot.paintedUtxos,
                        selectedOutpoints = ids,
                    )
                }
            val targetSats =
                when {
                    selectedTargetSats == null -> confirmed
                    selectedTargetSats <= 0L ->
                        return@withContext emitRecoverResult(
                            Result.failure(
                                Exception(localizedString(R.string.ark_recover_onchain_nothing)),
                            ),
                        )
                    else -> selectedTargetSats.coerceAtMost(confirmed)
                }

            val rate = feeRateSatPerVb.coerceIn(1L, 200L)
            // 1-in-1-out P2TR is ~110 vB, but multi-input wallets need more; keep a
            // small pad so change is not dust. Under-estimation fails at build time
            // (nothing broadcast) - back the pad off and retry so small balances can
            // still sweep instead of failing a few sats short of the fee.
            var feePadVb = 140L
            var finalTxid: String? = null
            var finalSendAmount: Long = 0L
            var lastBuildError: Exception? = null
            var attempt = 0
            while (attempt < 3 && finalTxid == null) {
                attempt++
                val feePad = (rate * feePadVb).coerceAtLeast(200L)
                val sendAmount = (targetSats - feePad).coerceAtLeast(546L)
                if (sendAmount >= targetSats) {
                    lastBuildError =
                        Exception(localizedString(R.string.ark_recover_onchain_fee_too_high))
                    break
                }
                try {
                    finalTxid =
                        exitOperationMutex.withLock {
                            onchain.send(dest, sendAmount.toULong(), rate.toULong())
                        }
                    finalSendAmount = sendAmount
                } catch (err: CancellationException) {
                    throw err
                } catch (err: Exception) {
                    lastBuildError = err
                    if (!isInsufficientFundsError(publicError(err))) break
                    feePadVb *= 2
                }
            }
            val txid =
                finalTxid
                    ?: return@withContext emitRecoverResult(
                        Result.failure(
                            lastBuildError
                                ?: Exception(localizedString(R.string.ark_recover_onchain_fee_too_high)),
                        ),
                    )

            val sweptAmount = finalSendAmount.takeIf { it > 0L } ?: targetSats
            val persistBlock = {
                if (selectedOutpoints == null) {
                    // Full sweep - clear the whole on-chain paint and suppress it.
                    persistRecoveredOnchainDepositLocked(
                        walletId = walletId,
                        destinationAddress = dest,
                        recoverTxid = txid,
                        snapshot = depositSnapshot,
                        amountSats = sweptAmount,
                        paintedUtxos = snapshot.paintedUtxos,
                    )
                    applyRecoverOnchainPaintClearedLocked(walletId)
                } else {
                    // Partial sweep - record the recovery but keep the remaining
                    // deposits painted; only the sweep tx is suppressed.
                    persistRecoveredOnchainDepositLocked(
                        walletId = walletId,
                        destinationAddress = dest,
                        recoverTxid = txid,
                        snapshot = null,
                        amountSats = sweptAmount,
                        paintedUtxos = emptyList(),
                    )
                }
            }
            val persisted = withMutexTimeout(RECOVER_MUTEX_WAIT_MS) {
                persistBlock()
                true
            }
            if (persisted == null) {
                persistBlock()
            }
            if (selectedOutpoints != null) {
                // Repaint the remaining deposits (and the reduced balance) now.
                withMutexTimeout(RECOVER_MUTEX_WAIT_MS) {
                    refreshStateLocked(sync = false, attemptBoard = false)
                }
            }
            emitRecoverResult(Result.success(txid))
            } finally {
                onchainRecoverInFlight = false
            }
        }

    private fun emitRecoverResult(result: Result<String>): Result<String> {
        result.fold(
            onSuccess = { txid -> _events.tryEmit(ArkEvent.RecoverSucceeded(txid)) },
            onFailure = { err ->
                _events.tryEmit(
                    ArkEvent.RecoverFailed(
                        err.message ?: localizedString(R.string.ark_error_generic),
                    ),
                )
            },
        )
        return result
    }

    private suspend fun <T> withMutexTimeout(
        timeoutMs: Long,
        block: suspend () -> T,
    ): T? =
        withTimeoutOrNull(timeoutMs.milliseconds) {
            mutex.withLock { block() }
        }

    private data class RecoverOnchainSnapshot(
        val onchain: OnchainWallet?,
        val walletId: String?,
        val deposit: ArkMovement?,
        val paintedConfirmedSats: Long,
        val paintedUtxos: List<ArkOnchainUtxo>,
    )

    /** Must hold [mutex]. Clear on-chain paint + funding tags after L1 recover. */
    private fun applyRecoverOnchainPaintClearedLocked(walletId: String?) {
        markOnchainRecoverSuppressedLocked(walletId, suppressed = true)
        _arkState.value =
            _arkState.value.copy(
                onchainConfirmedSats = 0L,
                onchainPendingSats = 0L,
                onchainUtxos = emptyList(),
            )
        if (walletId != null) {
            secureStorage.setArkFundingTxids(walletId, emptyList())
            secureStorage.saveArkWalletStateCache(
                walletId,
                _arkState.value.withNoiseMovementsFiltered(walletId),
            )
        }
    }

    suspend fun prepareOffboard(
        destinationAddress: String,
        amountSats: Long?,
        offboardAll: Boolean,
    ) =
        withArkContext withContext@{
            mutex.withLock {
                val w = wallet
                if (w == null) {
                    _transferState.value = ArkTransferState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                    return@withLock
                }
                _transferState.value = ArkTransferState.Preparing
                try {
                    val dest = destinationAddress.trim()
                    if (dest.isBlank()) {
                        _transferState.value =
                            ArkTransferState.Error(localizedString(R.string.loc_9f80cab8))
                        return@withLock
                    }
                    if (!ArkUnilateralExitPolicy.isUsableBitcoinClaimAddress(dest)) {
                        _transferState.value =
                            ArkTransferState.Error(localizedString(R.string.loc_9f80cab8))
                        return@withLock
                    }
                    val spendable = runCatching { w.balance().spendableSats.toLong() }.getOrDefault(0L)
                    if (!offboardAll) {
                        val amount = amountSats ?: 0L
                        if (amount > spendable) {
                            _transferState.value =
                                ArkTransferState.Error(
                                    localizedString(
                                        R.string.ark_error_insufficient_available_format,
                                        "%,d".format(Locale.US, spendable),
                                    ),
                                )
                            return@withLock
                        }
                    }
                    val estimate: FeeEstimate =
                        if (offboardAll) {
                            w.estimateOffboardAllFee(dest)
                        } else {
                            val amount = amountSats ?: 0L
                            if (amount <= 0L) {
                                _transferState.value = ArkTransferState.Error(localizedString(R.string.ark_enter_amount))
                                return@withLock
                            }
                            // Partial exact amount - cooperative on-chain send fee path
                            w.estimateSendOnchainFee(dest, amount.toULong())
                        }
                    _transferState.value =
                        ArkTransferState.OffboardPreview(
                            destinationAddress = dest,
                            amountSats = amountSats ?: estimate.netAmountSats.toLong(),
                            feeSats = estimate.feeSats.toLong(),
                            netAmountSats = estimate.netAmountSats.toLong(),
                            offboardAll = offboardAll,
                            feeRateSatPerVb = feeRateFromEstimate(estimate),
                            grossAmountSats = estimate.grossAmountSats.toLong(),
                            walletId = _loadedWalletId.value,
                            sessionGeneration = loadGeneration.get(),
                        )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _transferState.value = ArkTransferState.Error(publicError(e))
                }
            }
        }

    suspend fun executeOffboard(label: String? = null) =
        withArkContext withContext@{
            exitOperationMutex.withLock {
            mutex.withLock {
                val w = wallet
                val preview = _transferState.value as? ArkTransferState.OffboardPreview
                if (w == null || preview == null) {
                    _transferState.value = ArkTransferState.Error(localizedString(R.string.ark_error_nothing_prepared))
                    return@withLock
                }
                if (preview.walletId != _loadedWalletId.value || preview.sessionGeneration != loadGeneration.get()) {
                    _transferState.value = ArkTransferState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                    return@withLock
                }
                if (_arkState.value.pendingBoardSats > 0L) {
                    _transferState.value =
                        ArkTransferState.Error(localizedString(R.string.ark_error_exit_in_progress))
                    return@withLock
                }
                _transferState.value = ArkTransferState.InProgress
                try {
                    val result =
                        if (preview.offboardAll) {
                            w.offboardAll(preview.destinationAddress)
                        } else {
                            val amount = preview.amountSats ?: error(localizedString(R.string.ark_error_amount_required))
                            // bark 0.8.0 - send_onchain returns OffboardResult (txid + movement id).
                            w.sendOnchain(preview.destinationAddress, amount.toULong())
                        }
                    // Link the offboard movement directly by the id Bark returned so
                    // repeated identical withdrawals still show the right destination.
                    _loadedWalletId.value?.let { walletId ->
                        secureStorage.setArkMovementDestination(
                            walletId,
                            result.movementId.toInt(),
                            preview.destinationAddress,
                        )
                        // Center Swap (Ark -> L1) - tag both legs. The L1 tx source drives the
                        // "Swap" title on Layer 1; the movement->txid link lets the Ark row
                        // resolve that L1 leg exactly instead of guessing by amount/time.
                        secureStorage.setArkMovementTxid(walletId, result.movementId.toInt(), result.txid)
                        secureStorage.saveTransactionSource(
                            walletId,
                            result.txid.trim().lowercase(Locale.US),
                            BitcoinTxSource.CENTER_SWAP,
                        )
                        val trimmedLabel = label?.trim()
                        if (!trimmedLabel.isNullOrBlank()) {
                            saveMovementLabel(walletId, result.movementId.toInt(), trimmedLabel)
                            secureStorage.saveTransactionLabel(
                                walletId,
                                result.txid.trim().lowercase(Locale.US),
                                trimmedLabel,
                            )
                        }
                    }
                    _transferState.value = ArkTransferState.Completed(detail = result.txid)
                    refreshStateLocked(sync = true)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _transferState.value = ArkTransferState.Error(publicError(e))
                }
            }
            }
        }

    suspend fun maintenance() =
        withArkContext withContext@{
            // An interactive send preview/send owns the session. Yield instead of
            // queueing a background sync ahead of it on the session lock - with a
            // slow fallback Esplora that wait is what made Send look hung.
            if (previewInFlight.get() || sendInFlight.get()) return@withContext
            // Native maintenance can block for a long time - never hold [mutex] across it
            // or send review waits forever behind the 5-minute tick.
            // Snapshot handles under mutex so unload cannot close them mid-FFI.
            data class MaintenanceSnap(
                val wallet: Wallet,
                val onchain: OnchainWallet?,
            )
            val snap =
                mutex.withLock {
                    val current = wallet ?: return@withLock null
                    MaintenanceSnap(current, onchainWallet)
                } ?: return@withContext
            val w = snap.wallet
            val feeRate = resolveExitProgressFeeRateSatPerVbLocked(onchainSnapshot = snap.onchain)
            if (sessionRetiring) return@withContext
            val serverOk = runCatching { nativeCall(w) { w.reconnectServer() } }.isSuccess
            noteTransportResult(serverOk)
            if (previewInFlight.get() || sendInFlight.get()) return@withContext
            if (serverOk) runCatching { nativeCall(w) { w.sync() } }
            if (previewInFlight.get() || sendInFlight.get()) return@withContext
            runCatching { nativeCall(w) { w.progressPendingRounds() } }
            val onchain =
                mutex.withLock {
                    if (wallet !== w) return@withContext
                    onchainWallet
                }
            // Do not run the native on-chain wallet sync on every 30 s tick.
            // It can block for minutes on a large Bark on-chain history while it
            // holds the session lock, delaying sends, reviews and history paints.
            // Explicit refresh/open and the boarding paths still sync it.
            runCatching { nativeCall(w) { onchain?.balance() } }
            if (previewInFlight.get() || sendInFlight.get()) return@withContext
            runCatching {
                exitOperationMutex.withLock {
                    if (mutex.withLock { wallet !== w }) return@withLock
                    val pending =
                        runCatching { w.hasPendingExits() }.getOrDefault(false) ||
                            runCatching {
                                w.getExitVtxos().any {
                                    ArkUnilateralExitPolicy.isActiveExitState(
                                        ArkBarkMappers.exitStateLabel(it.state),
                                    )
                                }
                            }.getOrDefault(_arkState.value.hasPendingExits)
                    if (pending) {
                        _loadedWalletId.value?.let { id ->
                            if (secureStorage.isArkExitCheckpointRequired(id)) checkpointRegisteredExit(w, id)
                        }
                        // Same authoritative unfundable gate as the manual path
                        // (uncapped by user choice - only known-unfundable skips).
                        val activeIds =
                            runCatching {
                                w.getExitVtxos()
                                    .filter {
                                        ArkUnilateralExitPolicy.isActiveExitState(
                                            ArkBarkMappers.exitStateLabel(it.state),
                                        )
                                    }
                                    .map { it.vtxoId }
                            }.getOrDefault(emptyList())
                        val quote = runCatching {
                            nativeCall(w) { w.estimateEmergencyExitFee(activeIds, feeRate.toULong(), null) }
                        }.getOrNull()?.let {
                            ArkUnilateralExitPolicy.mapEmergencyExitFeeQuote(
                                activeIds, it.exitBroadcastFeeSats, it.claimFeeSats, it.totalFeeSats,
                                it.feeRateSatPerVb, it.txsToBroadcast, it.fundable,
                            )
                        }
                        // Compare the fresh funding target against the freshly
                        // synced on-chain balance (bark 0.8.0 dropped `fundable`;
                        // only the balance is authoritative).
                        val confirmedNow =
                            runCatching { onchain?.balance()?.confirmedSats?.toLong() }
                                .getOrNull()
                                ?.coerceAtLeast(0L)
                        if (quote != null &&
                            ArkUnilateralExitPolicy.isEmergencyExitBlockedByQuote(quote, confirmedNow)
                        ) {
                            SecureLog.w(TAG, "Ark maintenance - exit unfundable per quote - skipping progress")
                            return@withLock
                        }
                        val progress =
                            w.progressExits(
                                feeRateSatPerVb = feeRate.toULong(),
                            )
                        if (progress.isNotEmpty()) {
                            val mapped = progress.map { it.toArkExitProgress() }
                            resolveExitProgressError(mapped)?.let { message ->
                                _lifecycleState.value = ArkLifecycleState.Error(message)
                            }
                            _events.tryEmit(
                                ArkEvent.ExitProgressUpdate(
                                    statuses = mapped,
                                ),
                            )
                        }
                    }
                }
            }.onFailure { error ->
                SecureLog.w(TAG, "Ark exit progress failed")
                _lifecycleState.value = ArkLifecycleState.Error(publicError(error))
            }
            runCatching { nativeCall(w) { w.syncExits() } }
            runCatching { nativeCall(w) { w.syncForceExitedVtxos() } }
            runCatching { nativeCall(w) { w.syncPendingBoards() } }
            // Do not start the long history/on-chain/Esplora hydrate when Review
            // or Confirm is waiting for the session; the next tick can finish it.
            if (previewInFlight.get() || sendInFlight.get()) return@withContext
            mutex.withLock {
                if (wallet !== w) return@withLock
                // Opt-in auto-board only (default off).
                if (secureStorage.isArkAutoBoardEnabled()) {
                    runCatching { boardPendingOnchainFundsLocked(force = false) }
                }
                // reconnectServer()/sync()/syncExits()/syncPendingBoards() already ran
                // above for this tick; syncing again here doubled maintenance work.
                refreshStateLocked(sync = false, attemptBoard = false)
            }
        }

    fun resetLifecycleState() {
        // Pending refresh badges live on [ArkWalletState.pendingRefreshVtxoIds]; lifecycle
        // can return to Idle so Manual refresh is not locked after the dialog closes.
        _lifecycleState.value = ArkLifecycleState.Idle
    }

    private fun publishPendingRefreshToWalletStateLocked() {
        val ids = trackedRefreshVtxoIds
        val height = trackedRefreshScheduledHeight
        // A restored/scheduled round hides its inputs until it starts - publish a
        // separate signal so re-refresh is blocked and stale recovery stays visible.
        val untargeted = refreshParticipations.values.any { it.vtxoIds.isEmpty() }
        val current = _arkState.value
        if (
            current.pendingRefreshVtxoIds == ids &&
                current.pendingRefreshScheduledHeight == height &&
                current.pendingRefreshUntargetedRound == untargeted
        ) {
            publishMailboxRescanBlockedLocked()
            return
        }
        _arkState.value =
            current.copy(
                pendingRefreshVtxoIds = ids,
                pendingRefreshScheduledHeight = height,
                pendingRefreshUntargetedRound = untargeted,
            )
        publishMailboxRescanBlockedLocked()
    }

    /** Caller holds [mutex]. Recomputes [mailboxRescanBlocked] from live state + refresh tracking. */
    private fun publishMailboxRescanBlockedLocked() {
        _mailboxRescanBlocked.value = hasMailboxRescanBlockingActivity(_arkState.value)
    }

    /**
     * Explicit recovery for a refresh whose submission outcome was lost.
     *
     * Only drops participations Bark proves idle - no live round owns the inputs
     * and every submitted input is still spendable. If Bark cannot answer, or
     * an input is locked/spent, nothing is cleared. This is the user-facing
     * escape hatch for a `roundId=null` participation that would otherwise keep
     * blocking a retry or a whole-wallet exit.
     */
    suspend fun clearStaleRefreshParticipations(): Int =
        withArkContext withContext@{
            val w = mutex.withLock { wallet }
            val walletId = _loadedWalletId.value
            if (w == null || walletId.isNullOrBlank()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                return@withContext 0
            }
            // Never discard a reservation while its submission is still running:
            // the response may not have populated roundId yet, and clearing would
            // lose tracking of a round that is about to be created.
            if (manualRefreshJob?.isActive == true || autoRefreshJob?.isActive == true) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_refresh_already_pending))
                return@withContext 0
            }
            val rounds =
                runCatching { nativeCall(w) { w.pendingRoundStates() } }.getOrElse {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(it))
                    return@withContext 0
                }
            val pendingInputs =
                runCatching { nativeCall(w) { w.pendingRoundInputVtxos().map { it.id }.toSet() } }.getOrElse {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(it))
                    return@withContext 0
                }
            val liveRoundIds =
                rounds
                    .filter { it.state != RoundFlowKind.FAILED && it.state != RoundFlowKind.CANCELED }
                    .map { it.id }
                    .toSet()
            var cleared = 0
            mutex.withLock {
                if (wallet !== w) return@withLock
                for (participation in refreshParticipations.values.toList()) {
                    if (ArkRefreshPolicy.shouldAbandonParticipation(
                            participation = participation,
                            liveRoundIds = liveRoundIds,
                            pendingRoundInputIds = pendingInputs,
                            requireAge = false,
                        )
                    ) {
                        refreshParticipations.remove(participation.operationId)
                        cleared += 1
                        if (participation.automatic) lastAutoRefreshFailed = true
                    }
                }
                if (cleared > 0) {
                    saveRefreshParticipationsLocked()
                    runCatching { refreshStateLocked(sync = true, attemptBoard = false) }
                }
                _lifecycleState.value =
                    ArkLifecycleState.Completed(
                        detail = localizedString(
                            if (cleared > 0) {
                                R.string.ark_refresh_stale_cleared
                            } else {
                                R.string.ark_refresh_none_stale
                            },
                        ),
                    )
            }
            if (cleared > 0) {
                _events.tryEmit(
                    ArkEvent.RefreshFailed(
                        message = localizedString(R.string.ark_refresh_stale_cleared),
                        automatic = false,
                        delegated = true,
                    ),
                )
            }
            cleared
        }

    /**
     * Reconcile each participation independently using terminal phases and matching
     * completed movements. Missing round/input rows alone do not prove settlement.
     */
    private suspend fun reconcileTrackedRefreshLocked(
        w: Wallet,
        liveVtxoIds: Collection<String>,
    ) {
        if (refreshParticipations.isNotEmpty()) {
            val rounds = runCatching { nativeCall(w) { w.pendingRoundStates() } }.getOrElse { return }
            // Movement history is best-effort - a history failure must not stop the
            // round/input-based stale cleanup below.
            val history = runCatching { nativeCall(w) { w.history() } }.getOrNull()
            val live = liveVtxoIds.toSet()
            var anyFailed = false
            // Terminal round state is authoritative even when history() is
            // unavailable - clear the reservation and surface the failure now.
            for (participation in refreshParticipations.values.toList()) {
                val round = rounds.firstOrNull { it.id == participation.roundId }
                if (round?.state == RoundFlowKind.FAILED || round?.state == RoundFlowKind.CANCELED) {
                    refreshParticipations.remove(participation.operationId)
                    anyFailed = true
                    if (participation.automatic) lastAutoRefreshFailed = true
                    _arkState.value = _arkState.value.copy(autoRefreshNeedsAttention = true)
                    _events.tryEmit(
                        ArkEvent.RefreshFailed(
                            localizedString(R.string.ark_refresh_round_failed),
                            participation.automatic,
                            true,
                        ),
                    )
                }
            }
            if (history != null) {
                val movements = history.map { it.toArkMovement(null, null, null) }
                for (participation in refreshParticipations.values.toList()) {
                    val round = rounds.firstOrNull { it.id == participation.roundId }
                    val outcome = ArkRefreshOutcomePolicy.resolve(participation, movements, live)
                    val failed = round == null && outcome == ArkRefreshOutcomePolicy.Outcome.FAILED
                    // Disappearance is not settlement - require a completed refresh movement
                    // associating the submitted inputs with replacement outputs.
                    val settled = outcome == ArkRefreshOutcomePolicy.Outcome.CONFIRMED
                    if (failed || settled) {
                        refreshParticipations.remove(participation.operationId)
                        if (failed) {
                            anyFailed = true
                            if (participation.automatic) lastAutoRefreshFailed = true
                            _arkState.value = _arkState.value.copy(autoRefreshNeedsAttention = true)
                            _events.tryEmit(ArkEvent.RefreshFailed(
                                localizedString(R.string.ark_refresh_round_failed), participation.automatic, true,
                            ))
                        } else {
                            _events.tryEmit(ArkEvent.RefreshCompleted(automatic = participation.automatic, delegated = true))
                        }
                    }
                }
            }
            // Recover from a submission whose outcome never materialised. Bark's
            // refresh APIs return null when no VTXO needed work (handled above),
            // but a thrown transport error can leave roundId=null forever. Clear
            // only when no live round owns the inputs and no pending round still
            // holds them, after a registration grace period. Inputs may be spent
            // already (a round finished elsewhere) or still spendable (submission
            // never happened); either way the local reservation is stale.
            val liveRounds =
                rounds.filter { it.state != RoundFlowKind.FAILED && it.state != RoundFlowKind.CANCELED }
            val liveRoundIds = liveRounds.map { it.id }.toSet()
            val pendingRoundInputs =
                runCatching {
                    nativeCall(w) { w.pendingRoundInputVtxos().map { it.id }.toSet() }
                }.getOrNull()
            if (pendingRoundInputs != null) {
                // Bark 0.9.1 sync() auto-schedules unlocked DELEGATED_PENDING rounds; drop
                // any leftover untargeted restored entry for one so it cannot lock out UI.
                for (participation in refreshParticipations.values.toList()) {
                    if (participation.operationId.startsWith("restored-") &&
                        participation.vtxoIds.isEmpty() &&
                        pendingRoundInputs.isEmpty()
                    ) {
                        val round = rounds.firstOrNull { it.id == participation.roundId }
                        if (round == null || round.state == RoundFlowKind.DELEGATED_PENDING) {
                            refreshParticipations.remove(participation.operationId)
                        }
                    }
                }
                // A restored active/locked round starts with no input ids until inputs lock;
                // once a unique live round reports inputs, attach them. For lost-response
                // submissions (roundId == null), match uniquely by scheduledHeight even when
                // background DELEGATED_PENDING rounds also exist.
                for (participation in refreshParticipations.values.toList()) {
                    if (participation.vtxoIds.isEmpty() && participation.roundId != null) {
                        if (liveRoundIds.size == 1 &&
                            participation.roundId == liveRoundIds.first() &&
                            pendingRoundInputs.isNotEmpty()
                        ) {
                            refreshParticipations[participation.operationId] =
                                participation.copy(vtxoIds = pendingRoundInputs.toList())
                        }
                    } else if (participation.roundId == null && participation.vtxoIds.isNotEmpty()) {
                        val heightMatches =
                            liveRounds.filter {
                                it.scheduledHeight?.toInt() == participation.scheduledHeight
                            }
                        if (heightMatches.size == 1 &&
                            (pendingRoundInputs.isEmpty() ||
                                participation.vtxoIds.all { it in pendingRoundInputs })
                        ) {
                            refreshParticipations[participation.operationId] =
                                participation.copy(roundId = heightMatches.first().id)
                        }
                    }
                }
                val now = System.currentTimeMillis()
                for (participation in refreshParticipations.values.toList()) {
                    if (ArkRefreshPolicy.shouldAbandonParticipation(
                            participation = participation,
                            liveRoundIds = liveRoundIds,
                            pendingRoundInputIds = pendingRoundInputs,
                            nowMs = now,
                        )
                    ) {
                        refreshParticipations.remove(participation.operationId)
                        anyFailed = true
                        if (participation.automatic) lastAutoRefreshFailed = true
                        _arkState.value = _arkState.value.copy(autoRefreshNeedsAttention = true)
                        _events.tryEmit(
                            ArkEvent.RefreshFailed(
                                localizedString(R.string.ark_refresh_stale_cleared),
                                participation.automatic,
                                true,
                            ),
                        )
                    }
                }
            }
            saveRefreshParticipationsLocked()
            if (refreshParticipations.isEmpty() && _lifecycleState.value is ArkLifecycleState.RefreshPending) {
                _lifecycleState.value = if (anyFailed) {
                    ArkLifecycleState.Error(localizedString(R.string.ark_refresh_round_failed))
                } else ArkLifecycleState.Completed()
            }
            return
        }
    }

    /**
     * Re-attach to refresh rounds the loaded Bark session knows about but Ibis
     * isn't tracking - e.g. session restored from backup, or tracking wiped by
     * an earlier rescan. Re-publishes pending badges from
     * [pendingRoundInputVtxos], then drives [progressPendingRounds] + sync
     * until no live round remains. Terminal outcomes flow through the existing
     * [reconcileTrackedRefreshLocked] events; progression errors are reported
     * instead of swallowed. Silent (no lifecycle churn) unless a round actually
     * needs driving. Returns true when a live round was found.
     */
    private suspend fun resumePendingRefreshRounds(): Boolean {
        val w = mutex.withLock { wallet } ?: return false
        val rounds =
            runCatching { w.pendingRoundStates() }.getOrElse { return false }
        val live =
            rounds.filter {
                it.state != RoundFlowKind.FAILED && it.state != RoundFlowKind.CANCELED
            }
        val inputs =
            runCatching { w.pendingRoundInputVtxos() }.getOrDefault(emptyList())
        // Bark 0.9.1 sync() auto-schedules unlocked DELEGATED_PENDING participations for
        // every spendable VTXO. Only restore active/locked rounds (non-DELEGATED_PENDING,
        // or a DELEGATED_PENDING round that actually holds locked inputs); restoring an
        // unlocked background schedule with vtxoIds=emptyList() sets
        // pendingRefreshUntargetedRound=true and permanently locks out manual refresh/rescan.
        val activeRounds = live.filter { it.state != RoundFlowKind.DELEGATED_PENDING }
        val roundsToRestore =
            when {
                activeRounds.isNotEmpty() -> activeRounds
                inputs.isNotEmpty() -> live
                else -> emptyList()
            }
        var changed = false
        mutex.withLock {
            if (wallet !== w) return false
            for (participation in refreshParticipations.values.toList()) {
                if (participation.operationId.startsWith("restored-") &&
                    participation.vtxoIds.isEmpty() &&
                    inputs.isEmpty()
                ) {
                    val round = rounds.firstOrNull { it.id == participation.roundId }
                    if (round == null || round.state == RoundFlowKind.DELEGATED_PENDING) {
                        refreshParticipations.remove(participation.operationId)
                        changed = true
                    }
                }
            }
            for (round in roundsToRestore) {
                if (refreshParticipations.values.none { it.roundId == round.id }) {
                    val id = "restored-${round.id}"
                    refreshParticipations[id] = ArkRefreshParticipation(
                        id, inputs.map { it.id }, round.id, round.scheduledHeight?.toInt(),
                        createdAtMs = System.currentTimeMillis(),
                    )
                    changed = true
                }
            }
            if (changed) {
                saveRefreshParticipationsLocked()
                publishPendingRefreshToWalletStateLocked()
            }
        }
        if (roundsToRestore.isEmpty()) {
            if (changed || (rounds.isNotEmpty() && live.isEmpty())) {
                mutex.withLock {
                    if (wallet !== w) return false
                    refreshStateLocked(sync = false, attemptBoard = false)
                }
            }
            return false
        }
        // Scheduled-but-future rounds need no driving - badges are back, the
        // round runs on its own schedule.
        val tip = mutex.withLock { _arkState.value.chainTipHeight }
        val awaitingBlock =
            tip != null &&
                roundsToRestore.all { it.state == RoundFlowKind.DELEGATED_PENDING } &&
                roundsToRestore.all { round -> round.scheduledHeight?.toInt()?.let { it > tip } == true }
        if (awaitingBlock) return true
        repeat(4) {
            val progressError =
                runCatching { nativeCall(w) { w.progressPendingRounds() } }.exceptionOrNull()
            if (progressError is CancellationException) throw progressError
            runCatching { nativeCall(w) { w.sync() } }
            mutex.withLock {
                if (wallet !== w) return false
                refreshStateLocked(sync = false, attemptBoard = false)
            }
            if (progressError != null) {
                _events.tryEmit(
                    ArkEvent.RefreshFailed(
                        message = publicError(progressError),
                        automatic = false,
                        delegated = true,
                    ),
                )
                return false
            }
            val stillLiveRounds =
                runCatching { w.pendingRoundStates() }.getOrDefault(emptyList())
                    .filter {
                        it.state != RoundFlowKind.FAILED && it.state != RoundFlowKind.CANCELED
                    }
            val stillInputs =
                runCatching { w.pendingRoundInputVtxos() }.getOrDefault(emptyList())
            val stillActive =
                stillLiveRounds.any { it.state != RoundFlowKind.DELEGATED_PENDING } ||
                    (stillLiveRounds.isNotEmpty() && stillInputs.isNotEmpty())
            if (!stillActive) return true
            delay(15_000.milliseconds)
        }
        return true
    }

    /**
     * Opens the refresh review dialog. With selected [vtxoIds], paints [RefreshPreview]
     * **synchronously** (no Loading spinner, no wait on ASP). Fee quote is best-effort in
     * the background and may stay Unavailable.
     */
    fun prepareRefresh(vtxoIds: List<String> = emptyList()) {
        val alreadyPending = trackedRefreshVtxoIds.toSet()
        // A restored/scheduled round hides its inputs until it starts. Submitting
        // another refresh for the same outputs would create a duplicate round, so
        // refuse until reconciliation attaches the ids or stale recovery drops it.
        if (_arkState.value.pendingRefreshUntargetedRound) {
            _lifecycleState.value =
                ArkLifecycleState.Error(
                    localizedString(R.string.ark_error_refresh_already_pending),
                )
            return
        }
        if (vtxoIds.isNotEmpty()) {
            val targets = vtxoIds.filter { it !in alreadyPending }
            if (targets.isEmpty()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(
                        localizedString(R.string.ark_error_refresh_already_pending),
                    )
                return
            }
            val snap = _arkState.value
            val selectedVtxos = snap.vtxos.filter { it.id in targets.toSet() }
            val scheduledHeight = if (selectedVtxos.any { selected ->
                    snap.vtxosToRefresh.any { it.id == selected.id }
                }) null else
                ArkRefreshPolicy.scheduledHeight(
                    snap.nextRefreshHeight,
                    snap.firstExpiringHeight,
                    snap.chainTipHeight,
                    selectedVtxos,
                )
            // Instant paint on caller thread - dialog never blocks on IO / fee FFI.
            _lifecycleState.value =
                ArkLifecycleState.RefreshPreview(
                    vtxoIds = targets,
                    feeSats = null,
                    netAmountSats = null,
                    refreshAll = false,
                    scheduledHeight = scheduledHeight,
                    walletId = snap.walletId,
                    sessionGeneration = loadGeneration.get(),
                )
            eventScope.launch {
                fillRefreshFeeQuote(targets)
            }
            return
        }

        // No ids - resolve due list off the UI thread (rare / auto path).
        _lifecycleState.value = ArkLifecycleState.Loading
        eventScope.launch {
            try {
                val startGeneration = loadGeneration.get()
                val startWalletId = _loadedWalletId.value
                val w =
                    mutex.withLock { wallet }
                        ?: run {
                            _lifecycleState.value =
                                ArkLifecycleState.Error(
                                    localizedString(R.string.ark_error_wallet_not_loaded),
                                )
                            return@launch
                        }
                val rawTargets =
                    withTimeoutOrNull(ARK_REFRESH_QUOTE_TIMEOUT_MS.milliseconds) {
                        runCatching { nativeCall(w) { w.getVtxosToRefresh().map { it.id } } }.getOrNull()
                    }.orEmpty()
                // A wallet switch/unload during the native query must not paint the
                // old wallet's due ids under the new wallet's identity.
                if (mutex.withLock { wallet !== w } ||
                    _loadedWalletId.value != startWalletId ||
                    loadGeneration.get() != startGeneration
                ) {
                    _lifecycleState.value =
                        ArkLifecycleState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                    return@launch
                }
                val targets = rawTargets.filter { it !in alreadyPending }
                if (targets.isEmpty()) {
                    _lifecycleState.value =
                        ArkLifecycleState.Error(
                            if (rawTargets.isNotEmpty() && alreadyPending.isNotEmpty()) {
                                localizedString(R.string.ark_error_refresh_already_pending)
                            } else {
                                localizedString(R.string.ark_error_no_vtxos_need_refresh)
                            },
                        )
                    return@launch
                }
                val snap = _arkState.value
                if (snap.walletId != startWalletId) {
                    _lifecycleState.value =
                        ArkLifecycleState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                    return@launch
                }
                val scheduledHeight: Int? = null // Bark due selection also includes depth-limited inputs.
                _lifecycleState.value =
                    ArkLifecycleState.RefreshPreview(
                        vtxoIds = targets,
                        feeSats = null,
                        netAmountSats = null,
                        refreshAll = true,
                        scheduledHeight = scheduledHeight,
                        walletId = startWalletId,
                        sessionGeneration = startGeneration,
                    )
                fillRefreshFeeQuote(targets)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lifecycleState.value = ArkLifecycleState.Error(publicError(e))
            }
        }
    }

    /** Best-effort fee fill for an already-painted [RefreshPreview]. Never blocks the dialog. */
    private suspend fun fillRefreshFeeQuote(targets: List<String>) {
        val preview = _lifecycleState.value as? ArkLifecycleState.RefreshPreview ?: return
        val w = mutex.withLock { wallet } ?: return
        val estimate =
            withTimeoutOrNull(ARK_REFRESH_QUOTE_TIMEOUT_MS.milliseconds) {
                runCatching { nativeCall(w) { w.estimateRefreshFee(targets) } }.getOrNull()
            } ?: return
        val current = _lifecycleState.value as? ArkLifecycleState.RefreshPreview ?: return
        if (current !== preview) return
        if (current.vtxoIds != targets) return
        if (mutex.withLock { wallet !== w }) return
        // Scheduled-leg quote from the server fee schedule at the booked height,
        // so the dialog can price both modes. Best-effort - stays null on failure.
        var scheduledFee: Long? = null
        val scheduledHeight = current.scheduledHeight
        if (scheduledHeight != null) {
            val snap = _arkState.value
            scheduledFee =
                withTimeoutOrNull(ARK_REFRESH_QUOTE_TIMEOUT_MS.milliseconds) {
                    runCatching {
                        estimateScheduledRefreshFeeLocked(
                            wallet = w,
                            vtxos = snap.vtxos.filter { it.id in targets.toSet() },
                            scheduledHeight = scheduledHeight,
                        )
                    }.getOrNull()
                }
            val latest = _lifecycleState.value as? ArkLifecycleState.RefreshPreview ?: return
            if (latest.vtxoIds != targets || mutex.withLock { wallet !== w }) return
        }
        mutex.withLock {
            if (wallet === w && _lifecycleState.value === current) {
                _lifecycleState.value = current.copy(
                    feeSats = estimate.feeSats.toLong(),
                    netAmountSats = estimate.netAmountSats.toLong(),
                    scheduledFeeSats = scheduledFee,
                )
            }
        }
    }

    /**
     * Authoritative unilateral-exit cost via Bark `estimateEmergencyExitFee`
     * (bark-ffi 0.23+/bark 0.6.2+). Debounced and dialog-independent - never
     * touches [_lifecycleState]. Bark syncs the on-chain wallet first so
     * `fundable` reflects confirmed funds; the UI keeps the manual 2x-weight
     * estimate until this lands (or when it fails and clears back to null).
     */
    fun refreshEmergencyExitFeeQuote(vtxoIds: List<String>) {
        val requestGeneration = exitQuoteGeneration.incrementAndGet()
        val ids = vtxoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        emergencyExitFeeQuoteJob?.cancel()
        emergencyExitFeeQuoteJob = null
        if (ids.isEmpty()) {
            _emergencyExitFeeQuote.value = null
            return
        }
        _emergencyExitFeeQuote.value =
            ArkEmergencyExitFeeQuote(
                vtxoIds = ids,
                broadcastFeeSats = null,
                claimFeeSats = null,
                totalFeeSats = null,
                feeRateSatPerVb = null,
                txsToBroadcast = null,
                fundable = null,
                isQuoting = true,
            )
        emergencyExitFeeQuoteJob =
            eventScope.launch {
                delay(FEE_QUOTE_DEBOUNCE_MS.milliseconds)
                val w = mutex.withLock { wallet }
                val walletId = _loadedWalletId.value
                if (w == null || walletId.isNullOrBlank()) {
                    clearQuotingEmergencyExitFeeQuote(ids)
                    return@launch
                }
                val quote =
                    withTimeoutOrNull(EMERGENCY_EXIT_QUOTE_TIMEOUT_MS.milliseconds) {
                        runCatching {
                            nativeCall(w) {
                                w.estimateEmergencyExitFee(ids, resolveExitProgressFeeRateSatPerVbLocked().toULong(), null)
                            }
                        }.getOrNull()
                    }?.let { estimate ->
                        ArkUnilateralExitPolicy.mapEmergencyExitFeeQuote(
                            vtxoIds = ids,
                            broadcastFeeSats = estimate.exitBroadcastFeeSats,
                            claimFeeSats = estimate.claimFeeSats,
                            totalFeeSats = estimate.totalFeeSats,
                            feeRateSatPerVb = estimate.feeRateSatPerVb,
                            txsToBroadcast = estimate.txsToBroadcast,
                            fundable = estimate.fundable,
                        )
                    }
                if (mutex.withLock { wallet !== w } || _loadedWalletId.value != walletId ||
                    exitQuoteGeneration.get() != requestGeneration
                ) return@launch
                val painting = _emergencyExitFeeQuote.value
                if (painting == null || !painting.isQuoting || painting.vtxoIds.toSet() != ids.toSet()) {
                    return@launch
                }
                _emergencyExitFeeQuote.value = quote
            }
    }

    private fun clearQuotingEmergencyExitFeeQuote(ids: List<String>) {
        val current = _emergencyExitFeeQuote.value
        if (current != null && current.isQuoting && current.vtxoIds.toSet() == ids.toSet()) {
            _emergencyExitFeeQuote.value = null
        }
    }

    /**
     * Load the exit transactions Bark still needs confirmed for [vtxoIds]
     * (`Wallet.remainingExitTransactions`, bark 0.8.1+). Read-only: signs
     * nothing, never touches the onchain wallet, and leaves [_lifecycleState]
     * alone. Process-lifetime state only.
     */
    fun loadRemainingExitTransactions(vtxoIds: List<String>) {
        val ids = vtxoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        remainingExitTransactionsJob?.cancel()
        remainingExitTransactionsJob = null
        if (ids.isEmpty()) {
            _remainingExitTransactions.value = null
            return
        }
        val walletId = _loadedWalletId.value
        _remainingExitTransactions.value =
            ArkRemainingExitTransactions(
                vtxoIds = ids,
                exits = emptyList(),
                transactions = emptyList(),
                isLoading = true,
            )
        remainingExitTransactionsJob =
            eventScope.launch {
                val w = mutex.withLock { wallet }
                if (w == null || walletId.isNullOrBlank()) {
                    clearLoadingRemainingExitTransactions(ids)
                    return@launch
                }
                val snapshot =
                    withTimeoutOrNull(REMAINING_EXIT_TX_TIMEOUT_MS.milliseconds) {
                        runCatching { nativeCall(w) { w.remainingExitTransactions(ids) } }.getOrNull()
                    }
                if (mutex.withLock { wallet !== w } || _loadedWalletId.value != walletId) {
                    return@launch
                }
                val painting = _remainingExitTransactions.value
                if (painting == null || !painting.isLoading || painting.vtxoIds.toSet() != ids.toSet()) {
                    return@launch
                }
                _remainingExitTransactions.value =
                    if (snapshot == null) {
                        ArkRemainingExitTransactions(
                            vtxoIds = ids,
                            exits = emptyList(),
                            transactions = emptyList(),
                            error = localizedString(R.string.ark_exit_remaining_error),
                        )
                    } else {
                        mapRemainingExitTransactions(ids, snapshot)
                    }
            }
    }

    /** Drop the remaining-exit snapshot (card collapsed or wallet switched). */
    fun clearRemainingExitTransactions() {
        remainingExitTransactionsJob?.cancel()
        remainingExitTransactionsJob = null
        _remainingExitTransactions.value = null
    }

    private fun clearLoadingRemainingExitTransactions(ids: List<String>) {
        val current = _remainingExitTransactions.value
        if (current != null && current.isLoading && current.vtxoIds.toSet() == ids.toSet()) {
            _remainingExitTransactions.value = null
        }
    }

    /**
     * One entry per requested VTXO in request order; every transaction appears
     * once, parents before children. An empty `txids` list means that VTXO's
     * exit chain is already confirmed.
     */
    private fun mapRemainingExitTransactions(
        vtxoIds: List<String>,
        snapshot: RemainingExitTransactions,
    ): ArkRemainingExitTransactions =
        ArkRemainingExitTransactions(
            vtxoIds = vtxoIds,
            exits =
                snapshot.exits.map { exit ->
                    ArkRemainingExit(vtxoId = exit.vtxoId, txids = exit.txids)
                },
            transactions =
                snapshot.transactions.map {
                    ArkExitTransaction(txid = it.txid, txHex = it.txHex)
                },
        )

    /**
     * Sign (without broadcasting) a CPFP child for every remaining exit
     * transaction of [vtxoIds] (`Wallet.presignEmergencyExit`, bark 0.8.1+) and
     * persist the resulting broadcast plan.
     *
     * Works for VTXOs that never exited (the whole chain is signed) as well as
     * for exits in progress. A zero-fee exit tx can never relay alone, so the
     * plan's `(exit, child)` packages are meant for `submitpackage` - Ibis has
     * no Esplora package endpoint and therefore never broadcasts it itself.
     * Presigning reveals the onchain change addresses and reserves no funds.
     */
    fun presignUnilateralExit(vtxoIds: List<String>) {
        val ids = vtxoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        presignExitJob?.cancel()
        presignExitJob = null
        val walletId = _loadedWalletId.value
        if (ids.isEmpty() || walletId.isNullOrBlank()) {
            _presignedExitPlan.value = null
            return
        }
        val previous = _presignedExitPlan.value
        _presignedExitPlan.value =
            ArkPresignedExitPlan(
                vtxoIds = ids,
                chainTipHeight = previous?.chainTipHeight ?: _arkState.value.chainTipHeight,
                feeRateSatPerVb = previous?.feeRateSatPerVb ?: 0L,
                isSigning = true,
            )
        presignExitJob =
            eventScope.launch {
                val w = mutex.withLock { wallet }
                if (w == null) {
                    failPresign(ids, localizedString(R.string.ark_error_wallet_not_loaded))
                    return@launch
                }
                val feeRate = resolveExitProgressFeeRateSatPerVbLocked()
                if (mutex.withLock { wallet !== w } || _loadedWalletId.value != walletId) {
                    return@launch
                }
                _presignedExitPlan.value =
                    _presignedExitPlan.value?.copy(feeRateSatPerVb = feeRate)
                val plan =
                    withTimeoutOrNull(PRESIGN_EXIT_TIMEOUT_MS.milliseconds) {
                        runCatching {
                            nativeCall(w) {
                                w.presignEmergencyExit(ids, feeRate.toULong())
                            }
                        }
                    }
                if (mutex.withLock { wallet !== w } || _loadedWalletId.value != walletId) {
                    return@launch
                }
                val painting = _presignedExitPlan.value
                if (painting == null || !painting.isSigning || painting.vtxoIds != ids) {
                    return@launch
                }
                val signed = plan?.getOrNull()
                if (signed == null) {
                    failPresign(ids, localizedString(R.string.ark_exit_presign_failed))
                    return@launch
                }
                val mapped =
                    mapPresignedExitPlan(
                        vtxoIds = ids,
                        chainTipHeight = _arkState.value.chainTipHeight,
                        feeRateSatPerVb = feeRate,
                        signed = signed,
                    )
                _presignedExitPlan.value = mapped
                presignedExitPlanJson(mapped)?.let {
                    ArkExitPlanStorage.write(context.filesDir, walletId, it)
                }
            }
    }

    private fun failPresign(ids: List<String>, message: String) {
        _presignedExitPlan.value =
            ArkPresignedExitPlan(
                vtxoIds = ids,
                chainTipHeight = _arkState.value.chainTipHeight,
                feeRateSatPerVb = 0L,
                error = message,
            )
    }

    /** Drop the presigned plan (memory + the persisted file). */
    fun clearPresignedExitPlan() {
        presignExitJob?.cancel()
        presignExitJob = null
        _presignedExitPlan.value = null
        _loadedWalletId.value?.let { ArkExitPlanStorage.delete(context.filesDir, it) }
    }

    /** Reload the persisted plan for [walletId]; drops one that belongs to another wallet. */
    private fun loadPresignedExitPlanLocked(walletId: String) {
        presignExitJob?.cancel()
        presignExitJob = null
        val raw = ArkExitPlanStorage.read(context.filesDir, walletId)
        _presignedExitPlan.value =
            raw?.let {
                runCatching { parsePresignedExitPlan(it) }.getOrNull()
            }
    }

    private fun mapPresignedExitPlan(
        vtxoIds: List<String>,
        chainTipHeight: Int?,
        feeRateSatPerVb: Long,
        signed: PresignedExits,
    ): ArkPresignedExitPlan =
        ArkPresignedExitPlan(
            vtxoIds = vtxoIds,
            chainTipHeight = chainTipHeight,
            feeRateSatPerVb = feeRateSatPerVb,
            exits =
                signed.exits.map { exit ->
                    val status =
                        when (val s = exit.status) {
                            is PresignedExitStatus.FullySigned ->
                                ArkPresignedExit(
                                    vtxoId = exit.vtxoId,
                                    status = ArkPresignedExitStatus.FULLY_SIGNED,
                                    exitedInWave = s.exitedInWave?.toInt(),
                                    totalFeeSats = s.feeInfo.totalFeeSats.toLong(),
                                    feeRateSatPerVb = (s.feeInfo.feeRateSatPerKwu.toLong() + 125L) / 250L,
                                )
                            is PresignedExitStatus.PartiallySigned ->
                                ArkPresignedExit(
                                    vtxoId = exit.vtxoId,
                                    status = ArkPresignedExitStatus.PARTIALLY_SIGNED,
                                    lastWave = s.lastWave.toInt(),
                                )
                            is PresignedExitStatus.Unsigned ->
                                ArkPresignedExit(
                                    vtxoId = exit.vtxoId,
                                    status = ArkPresignedExitStatus.UNSIGNED,
                                )
                        }
                    status.copy(
                        unsignedTxs =
                            exit.unsigned.map { ArkExitTransaction(it.txid, it.txHex) },
                    )
                },
            waves =
                signed.waves.mapIndexed { index, wave ->
                    ArkPresignedWave(
                        index = index,
                        packages =
                            wave.packages.map { package_ ->
                                ArkPresignedExitPackage(
                                    vtxoId = package_.vtxoId,
                                    exit =
                                        ArkExitTransaction(
                                            package_.exit.txid,
                                            package_.exit.txHex,
                                        ),
                                    childTxid = package_.child.txid,
                                    childTxHex = package_.child.txHex,
                                    packageFeeSats = package_.child.feeInfo.totalFeeSats.toLong(),
                                )
                            },
                        inMempool = wave.inMempool.map { ArkExitTransaction(it.txid, it.txHex) },
                    )
                },
        )

    /**
     * Public, wallet-agnostic plan document. Everything needed to execute it by
     * hand is inside: `submitpackage` each wave's packages together, then wait
     * for that wave to confirm before the next one. No wallet id and no labels.
     */
    fun presignedExitPlanJson(plan: ArkPresignedExitPlan? = _presignedExitPlan.value): String? {
        val current = plan?.takeIf { !it.isSigning && it.error == null } ?: return null
        if (!current.hasBroadcastableWork) return null
        return runCatching {
            JSONObject()
                .put(PLAN_FORMAT, PLAN_FORMAT_VALUE)
                .put("version", ArkExitPlanStorage.VERSION)
                .put("network", "bitcoin")
                .put("createdAtMs", current.generatedAtMs)
                .put("chainTipHeight", current.chainTipHeight ?: JSONObject.NULL)
                .put("feeRateSatPerVb", current.feeRateSatPerVb)
                .put("instructions", localizedString(R.string.ark_exit_presign_instructions))
                .put("vtxoIds", JSONArray(current.vtxoIds))
                .put(
                    "exits",
                    JSONArray().apply {
                        current.exits.forEach { exit ->
                            put(
                                JSONObject()
                                    .put("vtxoId", exit.vtxoId)
                                    .put("status", exit.status.name)
                                    .put("exitedInWave", exit.exitedInWave ?: JSONObject.NULL)
                                    .put("lastWave", exit.lastWave ?: JSONObject.NULL)
                                    .put("totalFeeSats", exit.totalFeeSats ?: JSONObject.NULL)
                                    .put(
                                        "unsignedTxs",
                                        JSONArray().apply {
                                            exit.unsignedTxs.forEach { tx ->
                                                put(JSONObject().put("txid", tx.txid).put("txHex", tx.txHex))
                                            }
                                        },
                                    ),
                            )
                        }
                    },
                )
                .put(
                    "waves",
                    JSONArray().apply {
                        current.waves.forEach { wave ->
                            put(
                                JSONObject()
                                    .put("wave", wave.index)
                                    .put(
                                        "inMempool",
                                        JSONArray().apply {
                                            wave.inMempool.forEach { tx ->
                                                put(JSONObject().put("txid", tx.txid).put("txHex", tx.txHex))
                                            }
                                        },
                                    )
                                    .put(
                                        "packages",
                                        JSONArray().apply {
                                            wave.packages.forEach { package_ ->
                                                put(
                                                    JSONObject()
                                                        .put("vtxoId", package_.vtxoId)
                                                        .put(
                                                            "exit",
                                                            JSONObject()
                                                                .put("txid", package_.exit.txid)
                                                                .put("txHex", package_.exit.txHex),
                                                        )
                                                        .put(
                                                            "child",
                                                            JSONObject()
                                                                .put("txid", package_.childTxid)
                                                                .put("txHex", package_.childTxHex)
                                                                .put("feeSats", package_.packageFeeSats),
                                                        ),
                                                )
                                            }
                                        },
                                    ),
                            )
                        }
                    },
                )
                .toString(2)
        }.getOrNull()
    }

    /** Read back a persisted plan document (best effort - a bad file is dropped). */
    private fun parsePresignedExitPlan(raw: String): ArkPresignedExitPlan? {
        val head = JSONObject(raw)
        if (head.optString(PLAN_FORMAT) != PLAN_FORMAT_VALUE) return null
        if (head.optInt("version") != ArkExitPlanStorage.VERSION) return null
        fun txs(array: JSONArray?): List<ArkExitTransaction> =
            buildList {
                if (array == null) return@buildList
                for (i in 0 until array.length()) {
                    val tx = array.optJSONObject(i) ?: continue
                    val hex = tx.optString("txHex").takeIf { it.isNotBlank() } ?: continue
                    add(ArkExitTransaction(txid = tx.optString("txid"), txHex = hex))
                }
            }
        val exitsArray = head.optJSONArray("exits")
        val exits =
            buildList {
                if (exitsArray == null) return@buildList
                for (i in 0 until exitsArray.length()) {
                    val exit = exitsArray.optJSONObject(i) ?: continue
                    val vtxoId = exit.optString("vtxoId").takeIf { it.isNotBlank() } ?: continue
                    val status =
                        runCatching {
                            ArkPresignedExitStatus.valueOf(exit.optString("status"))
                        }.getOrDefault(ArkPresignedExitStatus.UNSIGNED)
                    add(
                        ArkPresignedExit(
                            vtxoId = vtxoId,
                            status = status,
                            exitedInWave = exit.optIntOrNull("exitedInWave"),
                            lastWave = exit.optIntOrNull("lastWave"),
                            totalFeeSats = exit.optLongOrNull("totalFeeSats"),
                            unsignedTxs = txs(exit.optJSONArray("unsignedTxs")),
                        ),
                    )
                }
            }
        val wavesArray = head.optJSONArray("waves")
        val waves =
            buildList {
                if (wavesArray == null) return@buildList
                for (i in 0 until wavesArray.length()) {
                    val wave = wavesArray.optJSONObject(i) ?: continue
                    val packagesArray = wave.optJSONArray("packages")
                    val packages =
                        buildList {
                            if (packagesArray == null) return@buildList
                            for (p in 0 until packagesArray.length()) {
                                val package_ = packagesArray.optJSONObject(p) ?: continue
                                val exit = package_.optJSONObject("exit") ?: continue
                                val child = package_.optJSONObject("child") ?: continue
                                val exitHex = exit.optString("txHex").takeIf { it.isNotBlank() } ?: continue
                                val childHex = child.optString("txHex").takeIf { it.isNotBlank() } ?: continue
                                add(
                                    ArkPresignedExitPackage(
                                        vtxoId = package_.optString("vtxoId"),
                                        exit = ArkExitTransaction(exit.optString("txid"), exitHex),
                                        childTxid = child.optString("txid"),
                                        childTxHex = childHex,
                                        packageFeeSats = child.optLong("feeSats"),
                                    ),
                                )
                            }
                        }
                    add(
                        ArkPresignedWave(
                            index = wave.optInt("wave"),
                            packages = packages,
                            inMempool = txs(wave.optJSONArray("inMempool")),
                        ),
                    )
                }
            }
        if (exits.isEmpty() && waves.isEmpty()) return null
        return ArkPresignedExitPlan(
            vtxoIds =
                head.optJSONArray("vtxoIds")?.let { array ->
                    buildList {
                        for (i in 0 until array.length()) {
                            array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                } ?: exits.map { it.vtxoId },
            chainTipHeight = head.optIntOrNull("chainTipHeight"),
            feeRateSatPerVb = head.optLong("feeRateSatPerVb"),
            generatedAtMs = head.optLong("createdAtMs"),
            exits = exits,
            waves = waves,
        )
    }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    /**
     * Landed authoritative exit quote covering [ids], or null when missing,
     * still quoting, or stale. Blocks when the landed quote covers all targets
     * and reports fundable=false, even if the quote was taken for a superset
     * (e.g. entire-wallet start vs active-exit progress selection).
     * Callers fail open on null.
     */
    private fun authoritativeExitQuoteFor(ids: Collection<String>): ArkEmergencyExitFeeQuote? {
        val quote = _emergencyExitFeeQuote.value?.takeIf {
            !it.isQuoting && System.currentTimeMillis() - it.quotedAtMs < 30_000L
        } ?: return null
        if (ids.isNotEmpty()) {
            val targets = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val quoted = quote.vtxoIds.toSet()
            // Exact match - full quote. Subset - block only on known-unfundable,
            // never treat a superset fundable=true as proof for a subset.
            if (targets != quoted) {
                return null
            }
        }
        return quote
    }

    /*     * Lifecycle confirm. Scheduled height when known, then delegated, then non-delegated.
     */
    suspend fun executeRefresh(delegated: Boolean = true, useScheduled: Boolean = true) =
        withArkContext withContext@{
            val preview =
                _lifecycleState.value as? ArkLifecycleState.RefreshPreview
                    ?: run {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(localizedString(R.string.ark_error_nothing_prepared))
                        return@withContext
                    }
            if (preview.walletId != _loadedWalletId.value ||
                preview.sessionGeneration != loadGeneration.get()
            ) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                return@withContext
            }
            // Mode choice from the review dialog - false forces the next round even
            // when a cheaper scheduled height was previewed. A non-delegated
            // interactive refresh cannot be scheduled, so it always uses the
            // next-round quote.
            val effectiveScheduledHeight =
                if (useScheduled && delegated) preview.scheduledHeight else null
            val w =
                mutex.withLock { wallet }
                    ?: run {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                        return@withContext
                    }
            val preferDelegated = delegated
            // Allow another manual refresh only for VTXOs not already in a pending round.
            val submitIds = preview.vtxoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (submitIds.isEmpty()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_no_vtxos_need_refresh))
                return@withContext
            }
            // Another round may still hide its inputs (restored scheduled round).
            // Refuse the submission before pricing it rather than racing that round.
            if (_arkState.value.pendingRefreshUntargetedRound) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_refresh_already_pending))
                return@withContext
            }
            val expectedFee = if (effectiveScheduledHeight != null) preview.scheduledFeeSats else preview.feeSats
            val currentFee = if (effectiveScheduledHeight != null) {
                withTimeoutOrNull(ARK_REFRESH_QUOTE_TIMEOUT_MS.milliseconds) {
                    estimateScheduledRefreshFeeLocked(
                        w,
                        _arkState.value.vtxos.filter { it.id in submitIds },
                        effectiveScheduledHeight,
                    )
                }
            } else {
                withTimeoutOrNull(ARK_REFRESH_QUOTE_TIMEOUT_MS.milliseconds) {
                    runCatching { w.estimateRefreshFee(submitIds).feeSats.toLong() }.getOrNull()
                }
            }
            if (currentFee == null || expectedFee == null || currentFee != expectedFee) {
                _lifecycleState.value = ArkLifecycleState.Error(
                    localizedString(R.string.ark_error_claim_preview_stale),
                )
                return@withContext
            }
            val operationId = mutex.withLock {
                if (wallet !== w || sessionRetiring || _lifecycleState.value !== preview ||
                    preview.walletId != _loadedWalletId.value || preview.sessionGeneration != loadGeneration.get() ||
                    submitIds.any { it in pendingRefreshVtxoIdsSnapshot() } || manualRefreshJob?.isActive == true ||
                    refreshParticipations.values.any { it.vtxoIds.isEmpty() }
                ) return@withLock null
                beginRefreshLocked(submitIds, effectiveScheduledHeight, false)
            }
            if (operationId == null) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_refresh_already_pending))
                return@withContext
            }
            // Submission is not settlement. beginRefreshLocked already persisted
            // the participation and published the pending ids/height.
            _lifecycleState.value =
                ArkLifecycleState.RefreshPending(
                    scheduledHeight = effectiveScheduledHeight,
                    vtxoIds = submitIds,
                    inFlight = true,
                    submitting = true,
                )
            _events.tryEmit(
                ArkEvent.RefreshSubmitted(
                    automatic = false,
                    scheduledHeight = effectiveScheduledHeight,
                    vtxoCount = submitIds.size,
                ),
            )
            val job =
                eventScope.launch {
                    nativeCall(w) {
                    try {
                        val result =
                            runDelegatedRefreshWithFallbackLocked(
                                wallet = w,
                                vtxoIds = submitIds,
                                preferDelegated = preferDelegated,
                                scheduledHeight = effectiveScheduledHeight,
                            )
                        mutex.withLock {
                            if (wallet !== w) return@withLock
                            if (result.delegated) {
                                submittedRefreshLocked(operationId, result)
                            }
                            runCatching {
                                refreshStateLocked(sync = !result.delegated, attemptBoard = false)
                            }
                            val current = _lifecycleState.value
                            // Don't clobber Error (user may still see dialog).
                            if (current is ArkLifecycleState.Error) return@withLock
                            if (!result.delegated) {
                                refreshParticipations.remove(operationId)
                                saveRefreshParticipationsLocked()
                                _lifecycleState.value =
                                    if (result.noWork) {
                                        ArkLifecycleState.Error(result.detail)
                                    } else {
                                        ArkLifecycleState.Completed(detail = result.detail)
                                    }
                            } else {
                                _lifecycleState.value =
                                    ArkLifecycleState.RefreshPending(
                                        scheduledHeight = result.scheduledHeight,
                                        vtxoIds = submitIds,
                                        inFlight = result.roundId != null,
                                        submitting = false,
                                    )
                            }
                        }
                        if (!result.delegated) {
                            _events.tryEmit(
                                if (result.noWork) {
                                    ArkEvent.RefreshFailed(
                                        message = result.detail,
                                        automatic = false,
                                        delegated = true,
                                    )
                                } else {
                                    ArkEvent.RefreshCompleted(
                                        detail = result.detail,
                                        automatic = false,
                                        delegated = false,
                                    )
                                },
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = publicError(e)
                        val definitive =
                            e is DefinitiveRefreshException || ArkRefreshFailurePolicy.isDefinitive(msg)
                        mutex.withLock {
                            if (wallet === w) {
                                // A definitive rejection means no round exists for these
                                // inputs; keeping the reservation blocks retry and exit.
                                if (definitive) {
                                    refreshParticipations.remove(operationId)
                                    _arkState.value =
                                        _arkState.value.copy(autoRefreshNeedsAttention = true)
                                }
                                // Unknown outcomes stay reserved until round reconciliation
                                // or the stale-participation recovery proves otherwise.
                                saveRefreshParticipationsLocked()
                            }
                        }
                        val current = _lifecycleState.value
                        if (
                            current is ArkLifecycleState.InProgress ||
                                current is ArkLifecycleState.RefreshPending
                        ) {
                            _lifecycleState.value = ArkLifecycleState.Error(msg)
                        }
                        _events.tryEmit(
                            ArkEvent.RefreshFailed(
                                message = msg,
                                automatic = false,
                                delegated = preferDelegated,
                            ),
                        )
                    } finally {
                        if (manualRefreshJob === currentCoroutineContext()[Job]) manualRefreshJob = null
                    }
                    }
                }
            manualRefreshJob = job
        }

    /** Balance one-tap - schedule ahead when soon, otherwise submit delegated to the next round. */
    suspend fun quickRefreshVtxos() =
        withArkContext withContext@{
            data class QuickPlan(
                val wallet: Wallet,
                val targets: List<ArkVtxo>,
                val scheduledHeight: Int?,
                val operationId: String,
            )
            val plan =
                mutex.withLock {
                    val w = wallet
                    if (w == null) {
                        _events.tryEmit(
                            ArkEvent.RefreshFailed(
                                message = localizedString(R.string.ark_error_wallet_not_loaded),
                                automatic = false,
                                delegated = true,
                            ),
                        )
                        return@withLock null
                    }
                    if (manualRefreshJob?.isActive == true) return@withLock null
                    val due = w.getVtxosToRefresh().map { it.toArkVtxo() }
                    val allVtxos =
                        if (due.isEmpty()) {
                            w.vtxos()
                                .map { it.toArkVtxo() }
                                .filter { ArkBarkMappers.isSpendableLabel(it.state) }
                        } else {
                            emptyList()
                        }
                    val firstExpiry =
                        runCatching { w.getFirstExpiringVtxoBlockheight()?.toInt() }.getOrNull()
                    val targets = ArkRefreshPolicy.autoRefreshTargets(due, allVtxos, firstExpiry)
                        .filterNot { it.id in pendingRefreshVtxoIdsSnapshot() }
                    if (targets.isEmpty()) return@withLock null
                    val tip = resolveChainTipHeight()
                    val nextHeight =
                        runCatching { w.getNextRequiredRefreshBlockheight()?.toInt() }.getOrNull()
                    val scheduledHeight = if (due.isNotEmpty()) null else
                        ArkRefreshPolicy.scheduledHeight(nextHeight, firstExpiry, tip, targets)
                    val ids = targets.map { it.id }
                    trackedRefreshVtxoIds = (trackedRefreshVtxoIds + ids).distinct()
                    trackedRefreshScheduledHeight = scheduledHeight
                    publishPendingRefreshToWalletStateLocked()
                    _arkState.value = _arkState.value.copy(isAutoRefreshing = true)
                    _lifecycleState.value =
                        ArkLifecycleState.RefreshPending(
                            scheduledHeight = scheduledHeight,
                            vtxoIds = ids,
                            inFlight = true,
                            submitting = true,
                        )
                    QuickPlan(w, targets, scheduledHeight, beginRefreshLocked(ids, scheduledHeight, false))
                } ?: return@withContext
            val job =
                eventScope.launch {
                    nativeCall(plan.wallet) {
                    try {
                        val result =
                            runDelegatedRefreshWithFallbackLocked(
                                wallet = plan.wallet,
                                vtxoIds = plan.targets.map { it.id },
                                preferDelegated = true,
                                scheduledHeight = plan.scheduledHeight,
                            )
                        mutex.withLock {
                            if (wallet !== plan.wallet) return@withLock
                            if (result.delegated) {
                                submittedRefreshLocked(plan.operationId, result)
                                runCatching { refreshStateLocked(sync = false, attemptBoard = false) }
                                _lifecycleState.value =
                                    ArkLifecycleState.RefreshPending(
                                        scheduledHeight = result.scheduledHeight,
                                        vtxoIds = plan.targets.map { it.id },
                                        inFlight = result.roundId != null,
                                        submitting = false,
                                    )
                            } else {
                                // No VTXO needed refreshing (or a plain refresh already
                                // completed) - drop the reservation instead of pinning a
                                // roundId-null participation forever.
                                refreshParticipations.remove(plan.operationId)
                                saveRefreshParticipationsLocked()
                                runCatching { refreshStateLocked(sync = true, attemptBoard = false) }
                                _lifecycleState.value =
                                    if (result.noWork) {
                                        ArkLifecycleState.Error(result.detail)
                                    } else {
                                        ArkLifecycleState.Completed(detail = result.detail)
                                    }
                            }
                        }
                        if (result.delegated) {
                            _events.tryEmit(
                                ArkEvent.RefreshSubmitted(
                                    automatic = false,
                                    scheduledHeight = result.scheduledHeight,
                                    vtxoCount = plan.targets.size,
                                ),
                            )
                        } else {
                            _events.tryEmit(
                                if (result.noWork) {
                                    ArkEvent.RefreshFailed(
                                        message = result.detail,
                                        automatic = false,
                                        delegated = true,
                                    )
                                } else {
                                    ArkEvent.RefreshCompleted(
                                        detail = result.detail,
                                        automatic = false,
                                        delegated = false,
                                    )
                                },
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val msg = publicError(e)
                        val definitive =
                            e is DefinitiveRefreshException || ArkRefreshFailurePolicy.isDefinitive(msg)
                        mutex.withLock {
                            if (wallet === plan.wallet) {
                                if (definitive) {
                                    refreshParticipations.remove(plan.operationId)
                                    _arkState.value =
                                        _arkState.value.copy(autoRefreshNeedsAttention = true)
                                }
                                saveRefreshParticipationsLocked()
                                // One-tap has no review dialog to surface the error:
                                // never leave the shared lifecycle state pinned at
                                // "submitting" after the submission already failed.
                                val current = _lifecycleState.value
                                if (current is ArkLifecycleState.RefreshPending ||
                                    current is ArkLifecycleState.InProgress
                                ) {
                                    _lifecycleState.value = ArkLifecycleState.Error(msg)
                                }
                            }
                        }
                        _events.tryEmit(
                            ArkEvent.RefreshFailed(
                                message = msg,
                                automatic = false,
                                delegated = true,
                            ),
                        )
                    } finally {
                        mutex.withLock {
                            if (wallet === plan.wallet) {
                                _arkState.value = _arkState.value.copy(isAutoRefreshing = false)
                            }
                            if (manualRefreshJob === currentCoroutineContext()[Job]) {
                                manualRefreshJob = null
                            }
                        }
                    }
                    }
                }
            mutex.withLock { manualRefreshJob = job }
        }

    /**
     * Shared path for auto + one-tap + lifecycle.
     * [preferDelegated]=true tries ASP-delegated first.
     * [scheduledHeight] uses height-priced delegated refresh when ahead of tip.
     * Executes only the reviewed mode. Ambiguous errors never trigger a second submission.
     */
    private data class RefreshSubmission(
        val detail: String,
        val delegated: Boolean,
        val scheduledHeight: Int? = null,
        val roundId: UInt? = null,
        /** Bark reported that none of the supplied VTXOs needed work. */
        val noWork: Boolean = false,
    )

    /** A non-delegated round reported a terminal failure/cancel status. */
    private class DefinitiveRefreshException(message: String) : Exception(message)

    private suspend fun runDelegatedRefreshWithFallbackLocked(
        wallet: Wallet,
        vtxoIds: List<String>,
        preferDelegated: Boolean,
        scheduledHeight: Int? = null,
    ): RefreshSubmission =
        exitOperationMutex.withLock {
            check(wallet === this.wallet && !sessionRetiring) {
                localizedString(R.string.ark_error_wallet_not_loaded)
            }
            nativeCall(wallet) { runDelegatedRefreshWithFallbackInnerLocked(
                wallet = wallet,
                vtxoIds = vtxoIds,
                preferDelegated = preferDelegated,
                scheduledHeight = scheduledHeight,
            ) }
        }

    private suspend fun runDelegatedRefreshWithFallbackInnerLocked(
        wallet: Wallet,
        vtxoIds: List<String>,
        preferDelegated: Boolean,
        scheduledHeight: Int?,
    ): RefreshSubmission {
        if (preferDelegated) {
            val height = scheduledHeight?.takeIf { it > 0 }
            // A thrown submission may have committed remotely. Never replace it with
            // a differently priced mode or a second participation without reconciliation.
            // Bark returns null when no supplied VTXO needed refreshing; that is a
            // definitive "no work" result, not a failed submission.
            val round = if (height != null) {
                wallet.refreshVtxosScheduled(vtxoIds, height.toUInt())
            } else {
                wallet.refreshVtxosDelegated(vtxoIds)
            } ?: return RefreshSubmission(
                detail = localizedString(R.string.ark_error_no_vtxos_need_refresh),
                delegated = false,
                noWork = true,
            )
            return RefreshSubmission(
                detail = "refresh round ${round.id}",
                delegated = true,
                scheduledHeight = height,
                roundId = round.id,
            )
        }
        // Bark 0.9.2+ returns a typed RoundStatus instead of a debug string.
        val status = wallet.refreshVtxos(vtxoIds)
            ?: return RefreshSubmission(
                detail = localizedString(R.string.ark_error_no_vtxos_need_refresh),
                delegated = false,
                noWork = true,
            )
        return when (status) {
            is RoundStatus.Confirmed ->
                RefreshSubmission(detail = "Confirmed(${status.fundingTxid})", delegated = false)
            is RoundStatus.Failed ->
                throw DefinitiveRefreshException(status.error.ifBlank { "refresh failed" })
            RoundStatus.Canceled ->
                throw DefinitiveRefreshException("Canceled")
            // Pending/Unconfirmed - keep a reservation. Do not guess a round id from
            // unrelated pending rounds; round/pending-input reconciliation owns it.
            is RoundStatus.Unconfirmed ->
                RefreshSubmission(
                    detail = "Unconfirmed(${status.fundingTxid})",
                    delegated = true,
                    roundId = null,
                )
            RoundStatus.Pending ->
                RefreshSubmission(
                    detail = "Pending",
                    delegated = true,
                    roundId = null,
                )
        }
    }

    private fun autoRefreshFeeDayKey(): Long =
        System.currentTimeMillis() / (24L * 60L * 60L * 1000L)

    private fun ensureAutoRefreshFeeDayLocked() {
        val day = autoRefreshFeeDayKey()
        val persisted = secureStorage.getArkAutoRefreshFeeBudget()
        if (persisted.first == day) {
            autoRefreshFeeDayEpoch = day
            autoRefreshFeeSpentTodaySats = maxOf(autoRefreshFeeSpentTodaySats, persisted.second)
        }
        if (autoRefreshFeeDayEpoch != day) {
            autoRefreshFeeDayEpoch = day
            autoRefreshFeeSpentTodaySats = 0L
        }
    }

    private fun recordAutoRefreshFeeLocked(feeSats: Long) {
        if (feeSats <= 0L) return
        ensureAutoRefreshFeeDayLocked()
        autoRefreshFeeSpentTodaySats += feeSats
        secureStorage.saveArkAutoRefreshFeeBudget(autoRefreshFeeDayEpoch, autoRefreshFeeSpentTodaySats)
    }

    private fun autoRefreshDailyRemainingLocked(): Long {
        ensureAutoRefreshFeeDayLocked()
        return (AUTO_REFRESH_DAILY_CAP_SATS - autoRefreshFeeSpentTodaySats).coerceAtLeast(0L)
    }

    private suspend fun estimateScheduledRefreshFeeLocked(
        wallet: Wallet,
        vtxos: Collection<ArkVtxo>,
        scheduledHeight: Int,
    ): Long? {
        val refresh =
                            runCatching { nativeCall(wallet) { wallet.arkInfo()?.feeSchedule?.refresh } }.getOrNull() ?: return null
        val base = refresh.baseFeeSats.toLong().takeIf { it >= 0L } ?: return null
        val tiers =
            refresh.ppmExpiryTable.map { entry ->
                ArkRefreshPolicy.PpmTier(
                    expiryBlocksThreshold = entry.expiryBlocksThreshold.toInt(),
                    ppm = entry.ppm.toLong(),
                )
            }.filter { it.expiryBlocksThreshold >= 0 && it.ppm >= 0L }
        if (tiers.isEmpty()) return null
        if (BuildConfig.DEBUG) {
            SecureLog.d(
                TAG,
                "Ark scheduled fee inputs height=$scheduledHeight n=${vtxos.size} base=$base " +
                    "tiers=${tiers.sortedBy { it.expiryBlocksThreshold }.joinToString { "${it.expiryBlocksThreshold}:${it.ppm}" }} " +
                    "expiryBlocks=${vtxos.map { (it.expiryHeight - scheduledHeight).coerceAtLeast(0) }}",
            )
        }
        return ArkRefreshPolicy.estimateScheduledFeeSats(vtxos, scheduledHeight, base, tiers)
    }

    suspend fun startUnilateralExit(
        vtxoIds: List<String> = emptyList(),
        entireWallet: Boolean = false,
        expectedWalletId: String? = _loadedWalletId.value,
    ) =
        withArkContext withContext@{
            _lifecycleState.value = ArkLifecycleState.InProgress
            val w = mutex.withLock { wallet }
            val walletId = mutex.withLock { _loadedWalletId.value }
            if (walletId != expectedWalletId) {
                _lifecycleState.value = ArkLifecycleState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                return@withContext
            }
            if (!walletId.isNullOrBlank() && !secureStorage.getPassphrase(walletId).isNullOrEmpty()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_passphrase_exit_unavailable))
                return@withContext
            }
            // Registration lives in the cache DB; the seed alone cannot restore an
            // in-progress exit. Refuse to register until a durable checkpoint
            // folder exists, so we always snapshot after registration and before
            // the first CPFP broadcast.
            if (!walletId.isNullOrBlank() &&
                secureStorage.getArkAutoDbBackupFolderUri().isNullOrBlank()
            ) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_exit_checkpoint_required))
                return@withContext
            }
            val onchainPresent = mutex.withLock { onchainWallet != null }
            val spendableIds =
                if (w != null) {
                    runCatching { w.spendableVtxos().map { it.id } }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            // Expired-but-unswept VTXOs stay exitable per Bark docs even when Bark
            // drops them from spendableVtxos(). Merge live past-expiry ids so exit
            // remains available after expiry (cooperative refresh may also still
            // accept them; exit needs no ASP permission).
            // VTXOs already submitted to a refresh round are locked by that round -
            // exit must refuse them, never race the round.
            val pendingRefreshAtPlan = pendingRefreshVtxoIdsSnapshot()
            val tipAtPlan = runCatching { resolveChainTipHeight() }.getOrNull()
            val liveAtPlan =
                if (w != null) {
                    runCatching { listLiveVtxos(w) }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            val exitEligibleIds =
                ArkUnilateralExitPolicy.exitEligibleIds(
                    spendableVtxoIds = spendableIds,
                    liveVtxos = liveAtPlan.map { it.toArkVtxo() },
                    chainTipHeight = tipAtPlan,
                    excludedVtxoIds = pendingRefreshAtPlan,
                )
            val plan =
                ArkUnilateralExitPolicy.planStartExit(
                    walletLoaded = w != null,
                    entireWallet = entireWallet,
                    requestedVtxoIds = vtxoIds,
                    spendableVtxoIds = exitEligibleIds,
                    onchainWalletPresent = onchainPresent,
                    excludedVtxoIds = pendingRefreshAtPlan,
                )
            if (plan is ArkUnilateralExitPolicy.StartExitPlan.Error) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(
                        when (plan.reason) {
                            ArkUnilateralExitPolicy.StartExitError.WALLET_NOT_LOADED ->
                                localizedString(R.string.ark_error_wallet_not_loaded)
                            ArkUnilateralExitPolicy.StartExitError.ONCHAIN_WALLET_UNAVAILABLE ->
                                localizedString(R.string.ark_error_onchain_wallet_unavailable)
                            ArkUnilateralExitPolicy.StartExitError.NO_SPENDABLE_VTXOS ->
                                localizedString(R.string.ark_error_no_spendable_vtxos)
                            ArkUnilateralExitPolicy.StartExitError.PENDING_REFRESH ->
                                localizedString(R.string.ark_error_refresh_already_pending)
                        },
                    )
                return@withContext
            }
            // Strict affordability gate - refuse to register an exit the wallet cannot
            // fund. Fail-open when weights are unknown (no false blocks).
            val gateTargets =
                when (plan) {
                    is ArkUnilateralExitPolicy.StartExitPlan.EntireWallet -> exitEligibleIds
                    is ArkUnilateralExitPolicy.StartExitPlan.Selected -> plan.vtxoIds
                    is ArkUnilateralExitPolicy.StartExitPlan.Error -> emptyList()
                }
            if (vtxoIds.isNotEmpty() && vtxoIds.toSet() != gateTargets.toSet()) {
                _lifecycleState.value = ArkLifecycleState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                return@withContext
            }
            // Confirmed on-chain funds used by both fee gates below (bark 0.8.0:
            // the authoritative estimate is a funding target, not a `fundable` flag).
            var gateConfirmed: Long? = null
            if (gateTargets.isNotEmpty()) {
                // Refresh the authoritative quote synchronously for these exact ids:
                // a debounced background quote may be missing/stale and would fail-open
                // an unfundable start. Best-effort with a short timeout - fail-open on error.
                runCatching {
                    withTimeoutOrNull(8_000L.milliseconds) {
                        val fresh =
                            w?.let {
                                runCatching {
                                    it.estimateEmergencyExitFee(
                                        gateTargets, resolveExitProgressFeeRateSatPerVbLocked().toULong(), null,
                                    )
                                }
                                    .getOrNull()
                            }
                        if (fresh != null) {
                            _emergencyExitFeeQuote.value =
                                ArkUnilateralExitPolicy.mapEmergencyExitFeeQuote(
                                    vtxoIds = gateTargets,
                                    broadcastFeeSats = fresh.exitBroadcastFeeSats,
                                    claimFeeSats = fresh.claimFeeSats,
                                    totalFeeSats = fresh.totalFeeSats,
                                    feeRateSatPerVb = fresh.feeRateSatPerVb,
                                    txsToBroadcast = fresh.txsToBroadcast,
                                    fundable = fresh.fundable,
                                )
                        }
                    }
                }
                val liveWeights =
                    runCatching { w?.let { listLiveVtxos(it) }.orEmpty() }.getOrDefault(emptyList())
                        .associate { it.id to it.exitTxWeightWu.toLong() }
                // Price at the same live rate the start/progress path spends at -
                // a cached rate could pass an exit the network can no longer fund.
                // No dust padding - confirmed >= fee is sufficient (a sub-dust
                // remainder is absorbed into the fee, no change output needed).
                val gateFee =
                    ArkUnilateralExitPolicy.estimateCpfpFeeSats(
                        gateTargets.map { liveWeights[it] ?: 0L },
                        feeRateSatPerVb = resolveExitProgressFeeRateSatPerVbLocked(),
                    )
                // Keep in sync with the review dialog's "Overhead required" row:
                // both prefer Bark's authoritative broadcast leg (a fee-margin
                // funding target since bark 0.8.0) and fall back to the manual
                // 2x-weight estimate. The dialog must never show less than this
                // gate enforces.
                val gateRequired =
                    authoritativeExitQuoteFor(gateTargets)?.broadcastFeeSats ?: gateFee
                if (gateRequired != null) {
                    runCatching { mutex.withLock { onchainWallet }?.sync() }
                    gateConfirmed =
                        runCatching {
                            mutex.withLock { onchainWallet }
                                ?.balance()
                                ?.confirmedSats
                                ?.toLong()
                        }.getOrNull()?.coerceAtLeast(0L) ?: 0L
                    val gateShortfall = (gateRequired - gateConfirmed).coerceAtLeast(0L)
                    if (gateShortfall > 0L) {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(
                                localizedString(
                                    R.string.ark_error_exit_cpfp_funding_format,
                                    "%,d".format(Locale.US, gateRequired),
                                    "%,d".format(Locale.US, gateConfirmed),
                                    "%,d".format(Locale.US, gateShortfall),
                                ),
                            )
                        return@withContext
                    }
                }
            }
            // Authoritative Bark quote gate - compare the quote's funding target
            // (broadcast leg incl. fee margin, bark 0.8.0+) against confirmed
            // on-chain funds. Fail-open when the quote or balance is unknown.
            val landedQuote = authoritativeExitQuoteFor(gateTargets)
            if (landedQuote != null &&
                ArkUnilateralExitPolicy.isEmergencyExitBlockedByQuote(landedQuote, gateConfirmed)
            ) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(
                        localizedString(R.string.ark_exit_emergency_fee_unfundable),
                    )
                return@withContext
            }
            checkNotNull(w)
            exitOperationMutex.withLock {
                try {
                    // TOCTOU - the pre-lock spendable snapshot may be stale (refresh/send
                    // landed during the 8s quote window). Re-read inside the lock and
                    // recompute the lock set; abort if the session changed underneath.
                    if (wallet !== w) {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                        return@withLock
                    }
                    val freshSpendableIds =
                        w.spendableVtxos().map { it.id }
                    // Re-resolve exit eligibility inside the lock - expiry heights
                    // move with the tip, and a refresh round may have been
                    // submitted during the quote window above.
                    val freshPendingRefresh = pendingRefreshVtxoIdsSnapshot()
                    val freshTip =
                        runCatching { resolveChainTipHeight() }.getOrNull() ?: tipAtPlan
                    val freshLive =
                        listLiveVtxos(w)
                    val freshExitEligibleIds =
                        ArkUnilateralExitPolicy.exitEligibleIds(
                            spendableVtxoIds = freshSpendableIds,
                            liveVtxos = freshLive.map { it.toArkVtxo() },
                            chainTipHeight = freshTip,
                            excludedVtxoIds = freshPendingRefresh,
                        )
                    val freshPlan =
                        ArkUnilateralExitPolicy.planStartExit(
                            walletLoaded = true,
                            entireWallet = entireWallet,
                            requestedVtxoIds = vtxoIds,
                            spendableVtxoIds = freshExitEligibleIds,
                            onchainWalletPresent = onchainWallet != null,
                            excludedVtxoIds = freshPendingRefresh,
                        )
                    if (freshPlan is ArkUnilateralExitPolicy.StartExitPlan.Error) {
                        _lifecycleState.value = ArkLifecycleState.Error(
                            localizedString(R.string.ark_error_claim_preview_stale),
                        )
                        return@withLock
                    }
                    val effectivePlan = freshPlan
                    val holder = VtxoLockHolder.Action(ArkUnilateralExitPolicy.EXIT_LOCK_HOLDER_ID)
                    val lockIds =
                        ArkUnilateralExitPolicy.idsToLockBeforeStart(
                            effectivePlan,
                            freshExitEligibleIds,
                        )
                    if (lockIds.isEmpty()) {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(localizedString(R.string.ark_error_no_spendable_vtxos))
                        return@withLock
                    }
                    if (lockIds.toSet() != gateTargets.toSet()) {
                        _lifecycleState.value = ArkLifecycleState.Error(
                            localizedString(R.string.ark_error_claim_preview_stale),
                        )
                        return@withLock
                    }
                    walletId?.let { secureStorage.setArkExitCheckpointRequired(it, true) }
                    try {
                        w.lockVtxos(lockIds, holder)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        runCatching { w.unlockVtxos(lockIds, holder) }
                        throw e
                    }
                    val selected =
                        try {
                            when (effectivePlan) {
                                is ArkUnilateralExitPolicy.StartExitPlan.EntireWallet -> {
                                    // Bark's whole-wallet helper also includes other-holder locks.
                                    // Execute only the exact IDs priced and reserved above.
                                    w.startExitForVtxos(lockIds)
                                    lockIds
                                }
                                is ArkUnilateralExitPolicy.StartExitPlan.Selected -> {
                                    w.startExitForVtxos(effectivePlan.vtxoIds)
                                    ArkUnilateralExitPolicy.resolveStartedVtxoIds(effectivePlan, emptyList())
                                }
                                is ArkUnilateralExitPolicy.StartExitPlan.Error -> emptyList()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Registration commits per input. Retain reservations if
                            // status is unreadable or any part may have registered.
                            val registered = runCatching { w.getExitVtxos().map { it.vtxoId }.toSet() }
                            registered.getOrNull()?.let { ids ->
                                val unstarted = lockIds.filterNot { it in ids }
                                if (unstarted.isNotEmpty()) runCatching { w.unlockVtxos(unstarted, holder) }
                            }
                            throw e
                        }
                    val relockIds = selected.ifEmpty { lockIds }
                    runCatching { w.lockVtxos(relockIds, holder) }
                    walletId?.let { checkpointRegisteredExit(w, it) }

                    // Starting only registers the exit. Advance once immediately so the user
                    // does not have to discover and press a separate Push action.
                    runCatching { onchainWallet?.sync() }
                    runCatching { w.syncExits() }
                    // Fee helper is pure (no wallet handle) - avoid taking [mutex] under
                    // [exitOperationMutex] (opposite of maintenance lock order).
                    val feeRate = resolveExitProgressFeeRateSatPerVbLocked().toULong()
                    val statuses =
                        w.progressExits(feeRateSatPerVb = feeRate)
                            .map { it.toArkExitProgress() }
                    runCatching { w.syncExits() }
                    val progressError = resolveExitProgressError(statuses)

                    mutex.withLock {
                        if (wallet !== w) return@withLock
                        refreshStateLocked(sync = false, attemptBoard = false)
                        // Re-check live exit state before declaring hollow - Bark may have
                        // registered the exit but progressExits returned empty (e.g. AwaitingCpfp).
                        // Only unlock when nothing is actually tracked.
                        val liveExitIds =
                            runCatching { w.getExitVtxos().map { it.vtxoId } }
                                .getOrDefault(emptyList())
                                .toSet()
                        val hollowUnlockIds = relockIds.filter { it !in liveExitIds }
                        _lifecycleState.value =
                            when {
                                progressError != null ->
                                    // Exit is registered; surface the push failure so the user can retry.
                                    ArkLifecycleState.Error(progressError)
                                statuses.isNotEmpty() ->
                                    ArkLifecycleState.ExitProgressing(statuses)
                                selected.isNotEmpty() ->
                                    ArkLifecycleState.ExitStarted(
                                        vtxoIds = selected,
                                        entireWallet =
                                            ArkUnilateralExitPolicy.markEntireWalletInResult(effectivePlan),
                                    )
                                else -> {
                                    // Bark accepted the call but no exit is trackable -
                                    // re-sync once more before unlocking - registration may
                                    // not be query-visible yet, and dropping locks early
                                    // opens a refresh/send window on an exiting VTXO.
                                    // Default to keeping locks on uncertainty.
                                    val confirmedHollow =
                                        if (hollowUnlockIds.isEmpty()) {
                                            emptyList()
                                        } else {
                                            runCatching { w.syncExits() }
                                            val retryIds =
                                                runCatching { w.getExitVtxos().map { it.vtxoId } }
                                                    .getOrDefault(emptyList())
                                                    .toSet()
                                            hollowUnlockIds.filter { it !in retryIds }
                                        }
                                    if (confirmedHollow.isNotEmpty()) {
                                        runCatching {
                                            w.unlockVtxos(
                                                confirmedHollow,
                                                VtxoLockHolder.Action(ArkUnilateralExitPolicy.EXIT_LOCK_HOLDER_ID),
                                            )
                                        }
                                    }
                                    ArkLifecycleState.Error(
                                        localizedString(R.string.ark_error_generic),
                                    )
                                }
                            }
                    }
                    if (progressError == null && statuses.isNotEmpty()) {
                        _events.tryEmit(ArkEvent.ExitProgressUpdate(statuses))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(e))
                    // Start may have persisted before a later network call failed.
                    mutex.withLock {
                        if (wallet === w) refreshStateLocked(sync = false, attemptBoard = false)
                    }
                }
            }
        }

    suspend fun cancelUnilateralExits(vtxoIds: List<String> = emptyList()) =
        withArkContext withContext@{
            _lifecycleState.value = ArkLifecycleState.InProgress
            val w = mutex.withLock { wallet }
            if (w == null) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                return@withContext
            }
            val loadedId = _loadedWalletId.value
            if (!loadedId.isNullOrBlank() && !secureStorage.getPassphrase(loadedId).isNullOrEmpty()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_passphrase_exit_unavailable))
                return@withContext
            }
            val requested = vtxoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val pending =
                runCatching { w.getExitVtxos() }.getOrDefault(emptyList())
            val targets =
                if (requested.isEmpty()) {
                    pending.filter { ArkBarkMappers.canCancelLabel(ArkBarkMappers.exitStateLabel(it.state)) }
                } else {
                    pending.filter {
                        it.vtxoId in requested.toSet() &&
                            ArkBarkMappers.canCancelLabel(ArkBarkMappers.exitStateLabel(it.state))
                    }
                }
            if (targets.isEmpty()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_exit_cancel_none))
                return@withContext
            }
            exitOperationMutex.withLock {
                try {
                    val holder = VtxoLockHolder.Action(ArkUnilateralExitPolicy.EXIT_LOCK_HOLDER_ID)
                    var canceledCount = 0
                    var lastFailure: String? = null
                    for (exit in targets) {
                        val result = w.cancelExit(exit.vtxoId)
                        if (result.canceled) {
                            canceledCount++
                            runCatching { w.unlockVtxos(listOf(exit.vtxoId), holder) }
                        } else {
                            lastFailure = exitCancelFailureMessage(result.reason)
                        }
                    }
                    unlockTerminalExitLocksLocked(w)
                    mutex.withLock {
                        if (wallet !== w) return@withLock
                        refreshStateLocked(sync = false, attemptBoard = false)
                        _lifecycleState.value =
                            if (canceledCount > 0) {
                                ArkLifecycleState.Completed(
                                    detail = localizedQuantityString(
                                        R.plurals.ark_exit_cancel_done_format,
                                        canceledCount,
                                        canceledCount,
                                    ),
                                )
                            } else {
                                ArkLifecycleState.Error(
                                    lastFailure ?: localizedString(R.string.ark_exit_cancel_none),
                                )
                            }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(e))
                    mutex.withLock {
                        if (wallet === w) refreshStateLocked(sync = false, attemptBoard = false)
                    }
                }
            }
        }

    suspend fun progressUnilateralExits(
        feeRateSatPerVb: Long = ArkUnilateralExitPolicy.DEFAULT_EXIT_FEE_RATE_SAT_VB,
    ) =
        withArkContext withContext@{
            _lifecycleState.value = ArkLifecycleState.InProgress
            val (w, onchain) =
                mutex.withLock {
                    val current = wallet
                    if (current == null) {
                        null
                    } else {
                        current to onchainWallet
                    }
                } ?: run {
                    _lifecycleState.value =
                        ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                    return@withContext
                }
            val loadedId = _loadedWalletId.value
            if (!loadedId.isNullOrBlank() && !secureStorage.getPassphrase(loadedId).isNullOrEmpty()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_passphrase_exit_unavailable))
                return@withContext
            }
            if (onchain == null) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_onchain_wallet_unavailable))
                return@withContext
            }
            val feeRate = resolveExitProgressFeeRateSatPerVbLocked(feeRateSatPerVb)
            // Authoritative Bark quote gate - pushing an exit Bark reports as
            // unfundable only burns time - surface the clear error instead.
            // Fail-open when the quote is missing or stale.
            val activeExitIds =
                runCatching {
                    w.getExitVtxos()
                        .filter {
                            ArkUnilateralExitPolicy.isActiveExitState(
                                ArkBarkMappers.exitStateLabel(it.state),
                            )
                        }
                        .map { it.vtxoId }
                }.getOrDefault(emptyList())
            // Mirror the start-path sync refresh for the active set - after partial
            // progress the set shrinks and a cached superset quote no longer matches
            // (exact-or-unfundable-superset), so Push would fail-open on the manual
            // estimate only and stall mid-walk. Bounded + fail-open on error.
            if (activeExitIds.isNotEmpty()) {
                runCatching {
                    withTimeoutOrNull(8_000L.milliseconds) {
                        val fresh =
                            runCatching { w.estimateEmergencyExitFee(activeExitIds, feeRate.toULong(), null) }
                                .getOrNull()
                        if (fresh != null) {
                            _emergencyExitFeeQuote.value =
                                ArkUnilateralExitPolicy.mapEmergencyExitFeeQuote(
                                    vtxoIds = activeExitIds,
                                    broadcastFeeSats = fresh.exitBroadcastFeeSats,
                                    claimFeeSats = fresh.claimFeeSats,
                                    totalFeeSats = fresh.totalFeeSats,
                                    feeRateSatPerVb = fresh.feeRateSatPerVb,
                                    txsToBroadcast = fresh.txsToBroadcast,
                                    fundable = fresh.fundable,
                                )
                        }
                    }
                }
            }
            val progressQuote = authoritativeExitQuoteFor(activeExitIds)
            val progressConfirmed =
                runCatching { onchain.balance().confirmedSats.toLong() }
                    .getOrNull()
                    ?.coerceAtLeast(0L)
            if (progressQuote != null &&
                ArkUnilateralExitPolicy.isEmergencyExitBlockedByQuote(progressQuote, progressConfirmed)
            ) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(
                        localizedString(R.string.ark_exit_emergency_fee_unfundable),
                    )
                return@withContext
            }
            exitOperationMutex.withLock {
                try {
                    // CPFP / package broadcast needs a fresh on-chain UTXO view.
                    loadedId?.let { id ->
                        if (secureStorage.isArkExitCheckpointRequired(id)) checkpointRegisteredExit(w, id)
                    }
                    runCatching { onchain.sync() }
                        .onFailure {
                            SecureLog.w(TAG, "Ark exit on-chain sync failed - ${publicError(it)}")
                        }
                    runCatching { w.syncExits() }
                    runCatching { w.syncForceExitedVtxos() }
                    val statuses =
                        w.progressExits(feeRateSatPerVb = feeRate.toULong())
                            .map { it.toArkExitProgress() }
                    runCatching { w.syncExits() }
                    val progressError = resolveExitProgressError(statuses)
                    mutex.withLock {
                        if (wallet !== w) return@withLock
                        refreshStateLocked(sync = false, attemptBoard = false)
                        _lifecycleState.value =
                            if (progressError != null) {
                                ArkLifecycleState.Error(progressError)
                            } else {
                                ArkLifecycleState.ExitProgressing(statuses = statuses)
                            }
                    }
                    if (progressError == null) {
                        _events.tryEmit(ArkEvent.ExitProgressUpdate(statuses = statuses))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(e))
                    mutex.withLock {
                        if (wallet === w) refreshStateLocked(sync = false, attemptBoard = false)
                    }
                }
            }
        }

    suspend fun prepareClaimExits(
        destinationAddress: String,
        vtxoIds: List<String> = emptyList(),
        feeRateSatPerVb: Long? = null,
    ) =
        withArkContext withContext@{
            data class ClaimPrep(
                val wallet: Wallet,
                val plan: ArkUnilateralExitPolicy.ClaimPreparePlan.Ready,
            )
            // Null means auto - price at the same live rate the start/progress
            // path spends at instead of the fixed default.
            val effectiveRate =
                feeRateSatPerVb?.let { ArkUnilateralExitPolicy.clampExitFeeRateSatPerVb(it) }
                    ?: resolveExitProgressFeeRateSatPerVbLocked()
            val prep =
                mutex.withLock {
                    val w = wallet
                    val claimable =
                        if (w != null) {
                            runCatching { w.listClaimableExits() }.getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                    val claimableFromWallet = claimable.map { it.vtxoId }
                    when (
                        val plan =
                            ArkUnilateralExitPolicy.planClaimPrepare(
                                walletLoaded = w != null,
                                destinationAddress = destinationAddress,
                                requestedVtxoIds = vtxoIds,
                                claimableVtxoIds = claimableFromWallet,
                                feeRateSatPerVb = effectiveRate,
                            )
                    ) {
                        is ArkUnilateralExitPolicy.ClaimPreparePlan.Error -> {
                            _lifecycleState.value =
                                ArkLifecycleState.Error(
                                    when (plan.reason) {
                                        ArkUnilateralExitPolicy.ClaimPrepareError.WALLET_NOT_LOADED ->
                                            localizedString(R.string.ark_error_wallet_not_loaded)
                                        ArkUnilateralExitPolicy.ClaimPrepareError.INVALID_DESTINATION ->
                                            localizedString(R.string.loc_9f80cab8)
                                        ArkUnilateralExitPolicy.ClaimPrepareError.NO_CLAIMABLE_EXITS ->
                                            localizedString(R.string.ark_error_no_claimable_exits)
                                    },
                                )
                            null
                        }
                        is ArkUnilateralExitPolicy.ClaimPreparePlan.Ready -> {
                            checkNotNull(w)
                            _lifecycleState.value = ArkLifecycleState.Loading
                            ClaimPrep(w, plan)
                        }
                    }
                } ?: return@withContext
            exitOperationMutex.withLock {
                try {
                    val claim =
                        prep.wallet.drainExits(
                            vtxoIds = prep.plan.vtxoIds,
                            drainAll = false,
                            address = prep.plan.destinationAddress,
                            feeRateSatPerVb = prep.plan.feeRateSatPerVb.toULong(),
                        )
                    mutex.withLock {
                        if (wallet !== prep.wallet) return@withLock
                        // Snapshot the preview-time total - if the live amount query
                        // fails at execute time, the ledger still records reality.
                        val previewAmount =
                            runCatching {
                                prep.wallet.listClaimableExits()
                                    .filter { it.vtxoId in prep.plan.vtxoIds.toSet() }
                                    .sumOf { it.amountSats.toLong() }
                            }.getOrNull()?.takeIf { it > 0L }
                        _lifecycleState.value =
                            ArkLifecycleState.ClaimPreview(
                                vtxoIds = prep.plan.vtxoIds,
                                destinationAddress = prep.plan.destinationAddress,
                                feeSats = claim.feeSats.toLong(),
                                feeRateSatPerVb = prep.plan.feeRateSatPerVb,
                                psbtBase64 = claim.psbtBase64,
                                claimAmountSats = previewAmount,
                                walletId = _loadedWalletId.value,
                                sessionGeneration = loadGeneration.get(),
                            )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(e))
                }
            }
        }

    /**
     * Sign + broadcast the claim PSBT from [ClaimPreview].
     * @param expectedPsbtBase64 when non-null, must match the preview PSBT exactly (TOCTOU guard).
     */
    suspend fun executeClaimExits(expectedPsbtBase64: String? = null) =
        withArkContext withContext@{
            data class ClaimExec(
                val wallet: Wallet,
                val walletId: String?,
                val preview: ArkLifecycleState.ClaimPreview,
            )
            val exec =
                mutex.withLock {
                    val w = wallet
                    val preview = _lifecycleState.value as? ArkLifecycleState.ClaimPreview
                    when (
                        ArkUnilateralExitPolicy.planClaimExecute(
                            walletLoaded = w != null,
                            hasClaimPreview = preview != null,
                        )
                    ) {
                        ArkUnilateralExitPolicy.ClaimExecuteError.WALLET_NOT_LOADED -> {
                            _lifecycleState.value =
                                ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                            return@withLock null
                        }
                        ArkUnilateralExitPolicy.ClaimExecuteError.NOTHING_PREPARED -> {
                            _lifecycleState.value =
                                ArkLifecycleState.Error(localizedString(R.string.ark_error_nothing_prepared))
                            return@withLock null
                        }
                        null -> Unit
                    }
                    checkNotNull(w)
                    checkNotNull(preview)
                    if (preview.walletId != _loadedWalletId.value ||
                        preview.sessionGeneration != loadGeneration.get()
                    ) {
                        _lifecycleState.value = ArkLifecycleState.Error(
                            localizedString(R.string.ark_error_claim_preview_stale),
                        )
                        return@withLock null
                    }
                    if (expectedPsbtBase64 != null &&
                        expectedPsbtBase64 != preview.psbtBase64
                    ) {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(localizedString(R.string.ark_error_claim_preview_stale))
                        return@withLock null
                    }
                    if (!ArkUnilateralExitPolicy.isUsableBitcoinClaimAddress(preview.destinationAddress)) {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(localizedString(R.string.loc_9f80cab8))
                        return@withLock null
                    }
                    _lifecycleState.value = ArkLifecycleState.InProgress
                    ClaimExec(w, _loadedWalletId.value, preview)
                } ?: return@withContext
            exitOperationMutex.withLock {
                var journalSignedHex: String? = null
                var journalClaimAmount = 0L
                var acceptedTxid: String? = null
                try {
                    val interrupted = exec.walletId?.let { secureStorage.getArkPendingClaim(it) }
                    if (interrupted != null &&
                        (interrupted.signedHex != null || interrupted.txid != null)
                    ) {
                        val alreadyResolved =
                            mutex.withLock {
                                val currentId = exec.walletId
                                if (wallet !== exec.wallet) return@withLock false
                                reconcilePendingClaimLocked(currentId)
                                secureStorage.getArkPendingClaim(currentId) == null
                            }
                        if (alreadyResolved) {
                            val resolvedTxid =
                                interrupted.txid
                                    ?: interrupted.signedHex?.let { claimBundleForBroadcast(it)?.second }
                            mutex.withLock {
                                if (wallet === exec.wallet) {
                                    _lifecycleState.value =
                                        ArkLifecycleState.Completed(detail = resolvedTxid)
                                    refreshStateLocked(sync = true)
                                }
                            }
                            return@withLock
                        }
                        // Retry the identical signed transaction. Never replace an
                        // ambiguously accepted claim with a fresh signing attempt.
                        require(interrupted.destinationAddress == exec.preview.destinationAddress &&
                            interrupted.vtxoIds.toSet() == exec.preview.vtxoIds.toSet()) {
                            localizedString(R.string.ark_error_claim_preview_stale)
                        }
                        val retryBundle =
                            interrupted.signedHex?.let { claimBundleForBroadcast(it) }
                                ?: throw Exception(
                                    localizedString(R.string.ark_error_claim_sign_failed),
                                )
                        val (retryHex, expectedRetryTxid) = retryBundle
                        interrupted.txid?.let { storedTxid ->
                            require(storedTxid.equals(expectedRetryTxid, ignoreCase = true)) {
                                localizedString(R.string.ark_error_claim_preview_stale)
                            }
                        }
                        val retryTxid = exec.wallet.broadcastTx(retryHex)
                        require(retryTxid.equals(expectedRetryTxid, ignoreCase = true))
                        secureStorage.saveArkPendingClaim(checkNotNull(exec.walletId),
                            interrupted.copy(
                                signedHex = retryHex,
                                txid = retryTxid,
                                broadcastAccepted = true,
                            ))
                        mutex.withLock {
                            if (wallet === exec.wallet) {
                                reconcilePendingClaimLocked(exec.walletId)
                                _lifecycleState.value = ArkLifecycleState.Completed(retryTxid)
                                refreshStateLocked(sync = true)
                            }
                        }
                        return@withLock
                    }
                    journalClaimAmount =
                        ArkUnilateralExitPolicy.resolveClaimLedgerAmount(
                            liveAmountSats =
                                runCatching {
                                    exec.wallet.listClaimableExits()
                                        .filter { it.vtxoId in exec.preview.vtxoIds }
                                        .sumOf { it.amountSats.toLong() }
                                }.getOrNull(),
                            previewAmountSats = exec.preview.claimAmountSats,
                        )
                    // Bark signs *PSBT inputs* and returns a base64 PSBT. The
                    // claim must be finalized and extracted to raw tx hex before
                    // broadcastTx (which only accepts serialized transaction hex).
                    val signedPsbt = exec.wallet.signExitClaimInputs(exec.preview.psbtBase64)
                    val signedBundle =
                        claimBundleFromSignedPsbt(signedPsbt)
                            ?: throw Exception(
                                localizedString(R.string.ark_error_claim_sign_failed),
                            )
                    val (signedHex, signedTxid) = signedBundle
                    journalSignedHex = signedHex
                    // Journal BEFORE broadcast - a crash from here on retains the
                    // signed transaction hex and txid, reconciled on the next load.
                    persistPendingClaim(
                        walletId = exec.walletId,
                        preview = exec.preview,
                        claimAmount = journalClaimAmount,
                        signedHex = signedHex,
                        txid = signedTxid,
                    )
                    val txid = exec.wallet.broadcastTx(signedHex)
                    require(txid.equals(signedTxid, ignoreCase = true))
                    acceptedTxid = txid
                    persistPendingClaim(
                        walletId = exec.walletId,
                        preview = exec.preview,
                        claimAmount = journalClaimAmount,
                        signedHex = signedHex,
                        txid = txid,
                        broadcastAccepted = true,
                    )
                    mutex.withLock {
                        if (wallet !== exec.wallet) {
                            // Broadcast succeeded but the UI moved on - persist the
                            // history row anyway - a txid must never be dropped.
                            if (exec.walletId != null) {
                                secureStorage.saveArkExitClaimHistory(
                                    exec.walletId,
                                    claimHistoryRow(exec.preview, journalClaimAmount, txid),
                                )
                                secureStorage.clearArkPendingClaim(exec.walletId)
                            }
                            return@withLock
                        }
                        val walletId = exec.walletId
                        if (walletId != null) {
                            secureStorage.saveArkExitClaimHistory(
                                walletId,
                                claimHistoryRow(exec.preview, journalClaimAmount, txid),
                            )
                            secureStorage.clearArkPendingClaim(walletId)
                        }
                        _lifecycleState.value = ArkLifecycleState.Completed(detail = txid)
                        refreshStateLocked(sync = true)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Broadcast may throw post-accept - journal the derived txid so the
                    // attempt stays trackable, then surface the error for retry.
                    val derived = journalSignedHex?.let { claimBundleForBroadcast(it)?.second }
                    if (derived != null) {
                        persistPendingClaim(
                            walletId = exec.walletId,
                            preview = exec.preview,
                            claimAmount = journalClaimAmount,
                            signedHex = journalSignedHex,
                            txid = derived,
                            broadcastAccepted = acceptedTxid == derived,
                        )
                    }
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(e))
                }
            }
        }

    /**
     * Bark's `signExitClaimInputs` returns a signed base64 **PSBT**, not raw
     * transaction hex. Finalize/extract it and return the exact broadcast
     * payload plus its txid. Null means the PSBT could not be finalized - never
     * journal or broadcast a guess.
     */
    private fun claimBundleFromSignedPsbt(psbtBase64: String): Pair<String, String>? {
        val psbt = runCatching { Psbt(psbtBase64.trim()) }.getOrNull() ?: return null
        runCatching { psbt.extractTx() }.getOrNull()?.let { return claimBundleFromTx(it) }
        val finalized = runCatching { psbt.finalize() }.getOrNull() ?: return null
        if (!finalized.couldFinalize) return null
        return runCatching { claimBundleFromTx(finalized.psbt.extractTx()) }.getOrNull()
    }

    /**
     * Recover a broadcastable claim from either a raw signed tx hex (new journal)
     * or a legacy journal that stored Bark's signed PSBT base64. This keeps old
     * pending journals recoverable after the PSBT/hex format fix.
     */
    private fun claimBundleForBroadcast(stored: String): Pair<String, String>? {
        val raw = stored.trim()
        if (raw.isEmpty()) return null
        hexToBytesOrNull(raw)?.let { bytes ->
            runCatching { Transaction(bytes) }.getOrNull()?.let { tx ->
                claimBundleFromTx(tx)?.let { return it }
            }
        }
        return claimBundleFromSignedPsbt(raw)
    }

    private fun claimBundleFromTx(tx: Transaction): Pair<String, String>? =
        runCatching {
            require(tx.input().isNotEmpty() && tx.output().isNotEmpty())
            val txid = tx.computeTxid().toString()
            val hex = tx.serialize().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            hex to txid
        }.getOrNull()

    private fun hexToBytesOrNull(value: String): ByteArray? {
        if (value.isEmpty() || value.length % 2 != 0) return null
        if (value.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
        return runCatching {
            ByteArray(value.length / 2) { index ->
                value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    private fun claimHistoryRow(
        preview: ArkLifecycleState.ClaimPreview,
        claimAmount: Long,
        txid: String,
    ) = ArkExitClaimHistory(
        txid = txid,
        destinationAddress = preview.destinationAddress,
        amountSats = (claimAmount - preview.feeSats).coerceAtLeast(0L),
        feeSats = preview.feeSats,
        vtxoIds = preview.vtxoIds,
        createdAt = Instant.now().toString(),
    )

    private fun persistPendingClaim(
        walletId: String?,
        preview: ArkLifecycleState.ClaimPreview,
        claimAmount: Long,
        signedHex: String?,
        txid: String?,
        broadcastAccepted: Boolean = false,
    ) {
        if (walletId.isNullOrBlank()) return
        secureStorage.saveArkPendingClaim(
            walletId,
            ArkPendingClaim(
                vtxoIds = preview.vtxoIds,
                destinationAddress = preview.destinationAddress,
                amountSats = (claimAmount - preview.feeSats).coerceAtLeast(0L),
                feeSats = preview.feeSats,
                feeRateSatPerVb = preview.feeRateSatPerVb,
                psbtBase64 = preview.psbtBase64,
                signedHex = signedHex,
                txid = txid,
                createdAt = Instant.now().toString(),
                broadcastAccepted = broadcastAccepted,
            ),
        )
    }

    /**
     * Explicit recovery for a claim journal that can never be resolved by retrying
     * the same signed transaction (e.g. its inputs were refreshed away).
     *
     * Fails closed - only clears when the tx is provably absent from chain and every
     * journaled VTXO is still claimable. Any uncertainty (accepted flag, provider
     * unreachable, txid present with signed bytes but unverifiable, one input no
     * longer claimable) keeps the journal and reports why.
     */
    suspend fun discardPendingClaimIfSafe(): Boolean =
        withArkContext withContext@{
            val w = mutex.withLock { wallet }
            val walletId = _loadedWalletId.value
            if (w == null || walletId.isNullOrBlank()) {
                _lifecycleState.value =
                    ArkLifecycleState.Error(localizedString(R.string.ark_error_wallet_not_loaded))
                return@withContext false
            }
            val pending = secureStorage.getArkPendingClaim(walletId)
            if (pending == null) {
                _lifecycleState.value =
                    ArkLifecycleState.Completed(detail = localizedString(R.string.ark_claim_none_saved))
                return@withContext false
            }
            val storedTxid = pending.txid?.trim()?.takeIf { it.isNotEmpty() }
            val derivedTxid = pending.signedHex?.let { claimBundleForBroadcast(it)?.second }
            val txid = storedTxid ?: derivedTxid
            val txOnChain =
                if (txid != null) {
                    fetchEsploraTransactionChecked(txid).getOrElse {
                        _lifecycleState.value =
                            ArkLifecycleState.Error(
                                localizedString(R.string.ark_claim_discard_verify_failed),
                            )
                        return@withContext false
                    }.let { it != null }
                } else {
                    null
                }
            val claimable =
                runCatching {
                    nativeCall(w) { w.listClaimableExits().map { it.vtxoId }.toSet() }
                }.getOrElse {
                    _lifecycleState.value = ArkLifecycleState.Error(publicError(it))
                    return@withContext false
                }
            when (
                ArkClaimRecoveryPolicy.verdict(
                    busy = exitOperationMutex.isLocked ||
                        _lifecycleState.value is ArkLifecycleState.InProgress,
                    broadcastAccepted = pending.broadcastAccepted,
                    signedHexPresent = !pending.signedHex.isNullOrBlank(),
                    txidPresent = txid != null,
                    txOnChain = txOnChain,
                    vtxoIds = pending.vtxoIds,
                    claimableIds = claimable,
                )
            ) {
                ArkClaimRecoveryPolicy.Verdict.SAFE_TO_DISCARD -> Unit
                ArkClaimRecoveryPolicy.Verdict.NONE -> {
                    _lifecycleState.value =
                        ArkLifecycleState.Completed(
                            detail = localizedString(R.string.ark_claim_none_saved),
                        )
                    return@withContext false
                }
                ArkClaimRecoveryPolicy.Verdict.BROADCAST_ACCEPTED,
                ArkClaimRecoveryPolicy.Verdict.UNVERIFIABLE_SIGNED_TX,
                ArkClaimRecoveryPolicy.Verdict.ON_CHAIN,
                ArkClaimRecoveryPolicy.Verdict.NOT_CLAIMABLE,
                -> {
                    _lifecycleState.value =
                        ArkLifecycleState.Error(localizedString(R.string.ark_claim_discard_blocked))
                    return@withContext false
                }
            }
            secureStorage.clearArkPendingClaim(walletId)
            mutex.withLock {
                if (wallet !== w) return@withLock
                runCatching { refreshStateLocked(sync = false, attemptBoard = false) }
                _arkState.value = _arkState.value.copy(pendingClaimPresent = false)
                _lifecycleState.value =
                    ArkLifecycleState.Completed(detail = localizedString(R.string.ark_claim_discarded))
            }
            true
        }

    /**
     * Consume a pending-claim journal left by an interrupted [executeClaimExits].
     * A recorded txid means broadcast may have succeeded - ensure the history row
     * exists (dedupe by txid makes this idempotent). Without a txid the attempt
     * died pre-sign/post-failure untracked - funds remain claimable, drop the row.
     * No-op when no journal exists (hot refresh path).
     */
    private fun reconcilePendingClaimLocked(walletId: String) {
        val pending = secureStorage.getArkPendingClaim(walletId) ?: return
        if (!pending.broadcastAccepted &&
            pending.txid.isNullOrBlank() &&
            pending.signedHex.isNullOrBlank()
        ) {
            secureStorage.clearArkPendingClaim(walletId)
            return
        }
        // A derived/stored txid proves signing, not acceptance. Retain ambiguous
        // attempts and their signed bytes until chain/exit reconciliation
        // establishes acceptance.
        val txid = pending.txid?.takeIf { it.isNotBlank() }
            ?: pending.signedHex?.let { claimBundleForBroadcast(it)?.second }
        val chainAccepted = txid?.let { fetchEsploraTransaction(it) } != null
        if ((pending.broadcastAccepted || chainAccepted) && !txid.isNullOrBlank()) {
            secureStorage.saveArkExitClaimHistory(
                walletId,
                ArkExitClaimHistory(
                    txid = txid,
                    destinationAddress = pending.destinationAddress,
                    amountSats = pending.amountSats,
                    feeSats = pending.feeSats,
                    vtxoIds = pending.vtxoIds,
                    createdAt = pending.createdAt,
                ),
            )
            secureStorage.clearArkPendingClaim(walletId)
        }
    }

    /**
     * Snapshot Bark per-wallet data dir (db.sqlite + onchain) as base64 encrypted payload for full backup.
     * Returns null when the directory is missing or empty.
     */
    suspend fun exportWalletDataBase64(walletId: String): String? {
        val payload = exportWalletDataZipBytes(walletId) ?: return null
        return android.util.Base64.encodeToString(payload, android.util.Base64.NO_WRAP)
    }

    /**
     * Encrypted Bark session snapshot for standalone external file export.
     * Must zip **while loaded**: the session dir is deleted on unload.
     * Durable copies live only on the user-chosen SAF path (Backup tab / auto-backup).
     */
    suspend fun exportWalletDataZipBytes(walletId: String): ByteArray? =
        withContext(Dispatchers.IO) {
            sessionOperationMutex.withLock {
            val owner = mutex.withLock { wallet.takeIf { _loadedWalletId.value == walletId } }
                ?: return@withLock null
            nativeOperations.snapshot(owner) {
                mutex.withLock {
                    if (wallet !== owner || sessionRetiring) return@withLock null
                    owner.stopDaemonWait()
                    try {
                        zipWalletDataBytes(walletId)
                    } finally {
                        if (wallet === owner && !sessionRetiring) owner.runDaemon()
                    }
                }
            }
            }
        }

    /** Called after registration and before the first exit CPFP broadcast. */
    private suspend fun checkpointRegisteredExit(owner: Wallet, walletId: String) {
        // A new exit registration is never present in a pre-exit manual backup.
        // Always write a fresh snapshot before any CPFP, even when the automatic
        // background backup toggle is off.
        val checkpointIds =
            runCatching { owner.getExitVtxos().map { it.vtxoId } }.getOrDefault(emptyList())
        val folder = secureStorage.getArkAutoDbBackupFolderUri()
            ?: error(localizedString(R.string.ark_exit_checkpoint_required))
        val bytes = nativeOperations.exclusiveCheckpoint(owner) {
            mutex.withLock {
                check(wallet === owner && !sessionRetiring)
                owner.stopDaemonWait()
                try {
                    zipWalletDataBytes(walletId)
                        ?: error(localizedString(R.string.ark_db_export_failed))
                } finally {
                    owner.runDaemon()
                }
            }
        }
        val written = writeExternalAutoBackup(walletId, folder, bytes)
            ?: error(localizedString(R.string.ark_db_auto_backup_failed))
        secureStorage.setArkAutoDbBackupLastInfo(
            walletId, System.currentTimeMillis(), AUTO_BACKUP_LATEST_NAME, bytes.size.toLong(), written.snapshotCount,
        )
        checkpointedExitIds.addAll(checkpointIds)
        checkpointPendingExitIds.removeAll(checkpointIds.toSet())
        secureStorage.setArkExitCheckpointRequired(walletId, false)
    }

    fun getAutoDbBackupLastMs(walletId: String): Long = secureStorage.getArkAutoDbBackupLastMs(walletId)

    /** Metadata for the newest external auto-backup (from last successful write + folder scan). */
    fun getLatestAutoDbBackupInfo(walletId: String): ArkAutoDbBackupInfo? {
        if (walletId.isBlank()) return null
        val folderUri = secureStorage.getArkAutoDbBackupFolderUri() ?: return storedAutoDbBackupInfo(walletId)
        val scanned = scanExternalLatestBackup(walletId, folderUri)
        if (scanned != null) return scanned
        return storedAutoDbBackupInfo(walletId)
    }

    private fun storedAutoDbBackupInfo(walletId: String): ArkAutoDbBackupInfo? {
        val ms = secureStorage.getArkAutoDbBackupLastMs(walletId)
        val name = secureStorage.getArkAutoDbBackupLastFileName(walletId)
        if (ms <= 0L || name.isNullOrBlank()) return null
        val count = secureStorage.getArkAutoDbBackupLastCount(walletId).coerceAtLeast(1)
        return ArkAutoDbBackupInfo(
            fileName = name,
            sizeBytes = secureStorage.getArkAutoDbBackupLastSizeBytes(walletId),
            timestampMs = ms,
            snapshotCount = count,
            hasBackupCopy = count >= 2,
        )
    }

    /**
     * Restore Bark DB from the latest zip in the linked external auto-backup folder.
     * Unloads first when loaded. Caller should reload Ark after.
     */
    suspend fun restoreLatestAutoDbBackup(walletId: String) =
        withContext(Dispatchers.IO) {
            val folderUriRaw =
                secureStorage.getArkAutoDbBackupFolderUri()
                    ?: error(localizedString(R.string.ark_db_auto_backup_folder_required))
            val docs = listExternalBackupDocs(walletId, folderUriRaw)
            val candidates =
                listOfNotNull(
                    docs.firstOrNull { it.fileName.equals(AUTO_BACKUP_LATEST_NAME, ignoreCase = true) },
                    docs.firstOrNull { it.fileName.equals(AUTO_BACKUP_BACKUP_NAME, ignoreCase = true) },
                ) +
                    docs
                        .filter { isCommittedAutoBackupName(it.fileName).not() }
                        .sortedByDescending { it.modifiedMs }
            var lastError: Exception? = null
            for (candidate in candidates) {
                val bytes =
                    runCatching {
                        context.contentResolver.openInputStream(candidate.docUri)?.use { ArkWalletDataPack.readBounded(it) }
                    }.getOrNull()
                if (bytes == null || !isValidAutoBackupPayload(bytes)) {
                    lastError = Exception(localizedString(R.string.ark_db_import_empty))
                    continue
                }
                try {
                    importWalletDataZipBytes(walletId, bytes)
                    return@withContext
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
            throw lastError
                ?: Exception(localizedString(R.string.ark_db_auto_backup_none))
        }

    /**
     * Restore Bark per-wallet data dir from a base64 zip produced by [exportWalletDataBase64].
     * Unloads the wallet first when it matches [walletId].
     */
    suspend fun importWalletDataBase64(walletId: String, base64: String) =
        withContext(Dispatchers.IO) {
            val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
            importWalletDataZipBytes(walletId, bytes)
        }

    /**
     * Restore Bark data from an external backup zip into a **session** dir (cache only).
     * Unloads first when loaded. Caller should reload Ark after - [loadWallet] will open
     * the pending import session (mailbox/ASP hydrate still runs when reachable).
     *
     * Durable copies remain only on the user SAF folder; nothing is written under filesDir.
     */
    suspend fun importWalletDataZipBytes(
        walletId: String,
        zipBytes: ByteArray,
    ) = withContext(Dispatchers.IO) {
        require(zipBytes.size <= ArkWalletDataPack.MAX_BACKUP_BYTES)
        // Supersede any in-flight load so it bails after its next generation check instead of
        // holding [mutex] through ASP recover while import waits.
        val importGeneration = loadGeneration.incrementAndGet()
        var installedDir: File? = null
        try {
            val seed = resolveBip39Seed(walletId)
            val plainZip: ByteArray
            val expectedFingerprint: String
            val wasEncrypted = ArkBackupCrypto.isEncrypted(zipBytes)
            try {
                plainZip = ArkBackupCrypto.unwrapIfEncrypted(zipBytes, seed)
                expectedFingerprint = ArkBackupCrypto.seedFingerprint(seed)
            } catch (e: ArkBackupCrypto.WrongWalletException) {
                throw Exception(localizedString(R.string.ark_db_import_wrong_wallet))
            } catch (e: ArkBackupCrypto.InvalidPayloadException) {
                throw Exception(localizedString(R.string.ark_db_import_invalid))
            } finally {
                seed.fill(0)
            }
            if (!ArkWalletDataPack.isValidZipStructure(plainZip)) {
                throw Exception(localizedString(R.string.ark_db_import_invalid))
            }
            // Bind the backup to this seed before anything on disk is touched:
            // a foreign seed's export is rejected, never installed. walletId in
            // the manifest is diagnostic only - same seed reimported under a new
            // wallet id (or renamed) must still restore.
            val importedManifest = ArkWalletDataPack.readManifest(plainZip)
            if (importedManifest != null &&
                !ArkWalletDataPack.isManifestBoundToWallet(importedManifest, expectedFingerprint)
            ) {
                throw Exception(localizedString(R.string.ark_db_import_wrong_wallet))
            }
            // Detach (and dispose outside mutex) until no live handles, then install
            // into a TEMP dir. Detach + join run outside [mutex] (exit ops lock in
            // the opposite order); the final lock re-checks the generation so a
            // newer load attached in between is never torn down here.
            repeat(4) { attempt ->
                // Fast-fail before detaching anything - a newer load owns the session.
                if (loadGeneration.get() != importGeneration) {
                    throw Exception(localizedString(R.string.ark_db_import_failed))
                }
                val detached = mutex.withLock { detachBackgroundJobsLocked() }
                val backgroundBusy = joinDetachedJobs(detached)
                if (backgroundBusy || mutex.withLock { wallet?.let { nativeBusy(it) } == true }) {
                    throw Exception(localizedString(R.string.ark_db_import_failed))
                }
                val stale =
                    mutex.withLock {
                        if (loadGeneration.get() != importGeneration) {
                            throw Exception(localizedString(R.string.ark_db_import_failed))
                        }
                        if (wallet != null || _loadedWalletId.value == walletId) {
                            // Never re-write pre-import history into SecureStorage during unload -
                            // that race re-paints ghost txs after the imported DB is installed.
                            unloadLocked(
                                disposeHandles = false,
                                persistCache = false,
                                backgroundBusy = backgroundBusy,
                            )
                        } else {
                            null
                        }
                    }
                    if (stale != null) {
                    disposeBarkHandles(stale.first, stale.second)
                    stopEsploraRelays()
                }
                    val installed =
                        mutex.withLock {
                            check(unattachedBarkHandles?.wallet?.let { nativeBusy(it) } != true) {
                                localizedString(R.string.ark_db_import_failed)
                            }
                        if (wallet != null || _loadedWalletId.value == walletId) {
                            false
                        } else {
                            val dir =
                                File(
                                    arkSessionRootDir(),
                                    "$walletId-import-tmp-${System.nanoTime()}",
                                ).apply { mkdirs() }
                            installedDir = dir
                            installImportedArkDbLocked(
                                walletId = walletId,
                                dir = dir,
                                plainZip = plainZip,
                                importedManifest = importedManifest,
                                wasEncrypted = wasEncrypted,
                            )
                            true
                        }
                    }
                if (installed) return@withContext
                SecureLog.w(TAG, "Ark DB import retry detach attempt ${attempt + 1}")
            }
            throw Exception(localizedString(R.string.ark_db_import_failed))
        } catch (e: CancellationException) {
            deleteSessionDataDir(installedDir)
            throw e
        } catch (e: Exception) {
            deleteSessionDataDir(installedDir)
            mutex.withLock {
                wallet?.let { nativeOperations.resume(it) }
                sessionRetiring = false
                if (pendingImportSessionDir == installedDir) {
                    pendingImportSessionDir = null
                    pendingImportWalletId = null
                    pendingImportForceMailboxScan = false
                }
            }
            SecureLog.w(TAG, "Ark data import failed")
            throw e
        }
    }

    /** Caller holds [mutex]; wallet handles must already be null. */
    private fun installImportedArkDbLocked(
        walletId: String,
        dir: File,
        plainZip: ByteArray,
        importedManifest: ArkWalletDataPack.Manifest?,
        wasEncrypted: Boolean,
    ) {
        // Extract Ibis history + claim ledger before install (sidecars are not
        // written into the Bark datadir).
        val importedMovements =
            ArkWalletDataPack.readHistoryJson(plainZip)
                ?.let { secureStorage.decodeArkMovementsFromBackup(it) }
                .orEmpty()
        val importedClaims =
            ArkWalletDataPack.readClaimsJson(plainZip)
                ?.let { secureStorage.decodeArkExitClaimsFromBackup(it) }
                .orEmpty()
        val importedHistoryHasFunds =
            importedMovements.any { it.effectiveBalanceSats != 0L || it.intendedBalanceSats != 0L }
        // Only an encrypted + fingerprint-bound import may install its DB as the
        // live session. A plaintext or unbound DB is unauthenticated - opening it
        // can paint foreign balances and, worse, supply a foreign on-chain
        // deposit address. For those, keep the Ibis sidecars but rebuild the
        // Bark DB from the seed mailbox so the on-chain wallet is ours.
        val manifestBound = importedManifest?.seedFingerprint?.isNotBlank() == true
        val untrustedImport = !wasEncrypted || !manifestBound
        var secureScanMark = false
        if (untrustedImport) {
            SecureLog.w(TAG, "Ark import - unauthenticated DB discarded; rebuilding from seed")
            deleteSessionDataDir(dir)
            dir.mkdirs()
        } else {
            try {
                ArkWalletDataPack.installAtomically(dir, plainZip)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw Exception(localizedString(R.string.ark_db_import_invalid))
            }
            if (!hasReusableBarkDb(dir)) {
                throw Exception(localizedString(R.string.ark_db_import_invalid))
            }
            // Restore the journal only. Marking the DB as mailbox-scanned here
            // unconditionally would let an old (but valid) encrypted backup skip
            // seed-mailbox recovery and hide funds received after that snapshot.
            ArkWalletDataPack.readRecoveryJson(plainZip)?.let {
                secureStorage.restoreArkRecoveryJournal(walletId, it)
            }
            secureScanMark =
                ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScannedSecure(
                    manifestBound = manifestBound,
                    wasEncrypted = wasEncrypted,
                    hasReusableDb = hasReusableBarkDb(dir),
                    importedSpendableSats = importedManifest.spendableSats,
                    importedHistoryHasFunds = importedHistoryHasFunds,
                )
            if (secureScanMark) {
                markMailboxScanned(dir)
            }
        }
        // Disaster restore into session dir - next load opens this path (stable wallet path preferred).
        // ASP/mailbox still hydrates when reachable; external SAF remains the durable copy.
        deleteSessionDataDir(pendingImportSessionDir)
        pendingImportSessionDir = dir
        pendingImportWalletId = walletId
        pendingImportForceMailboxScan =
            untrustedImport ||
                ArkMailboxRecoveryPolicy.shouldForceImportMailboxScanAfterInstall(
                    manifestBound = manifestBound,
                    wasEncrypted = wasEncrypted,
                    secureScanMark = secureScanMark,
                )
        // Prefer history embedded in the zip; legacy zips without a sidecar keep
        // existing journal/cache - a stale backup must not wipe newer rows.
        // Seed the journal too so imported rows survive later session-DB recreations.
        // Union (sidecar wins ties) - a stale backup must not wipe newer journal rows.
        val orderedImport = ArkDepositPolicy.sortMovementsChronologically(importedMovements)
        if (orderedImport.isNotEmpty()) {
            val seeded =
                ArkDepositPolicy.distinctPaintedMovements(
                    orderedImport + secureStorage.getArkMovementJournal(walletId),
                ).take(ArkDepositPolicy.MOVEMENT_JOURNAL_MAX_ROWS)
            secureStorage.saveArkMovementJournal(walletId, seeded)
        }
        if (orderedImport.isNotEmpty()) {
            // Preserve prior cached balances so delete-risk stays conservative until
            // reload hydrates live VTXOs; movements-only zero-balance would flash 0.
            val prior = secureStorage.getArkWalletStateCache(walletId)
            secureStorage.saveArkWalletStateCache(
                walletId,
                ArkWalletState(
                    walletId = walletId,
                    isInitialized = true,
                    spendableSats = prior?.spendableSats ?: 0L,
                    needsRefreshSats = prior?.needsRefreshSats ?: 0L,
                    pendingArkoorSendSats = prior?.pendingArkoorSendSats ?: 0L,
                    pendingOffboardSats = prior?.pendingOffboardSats ?: 0L,
                    pendingInRoundSats = prior?.pendingInRoundSats ?: 0L,
                    pendingBoardSats = prior?.pendingBoardSats ?: 0L,
                    pendingExitSats = prior?.pendingExitSats ?: 0L,
                    onchainConfirmedSats = prior?.onchainConfirmedSats ?: 0L,
                    onchainPendingSats = prior?.onchainPendingSats ?: 0L,
                    movements = orderedImport,
                    lastSyncTimestamp = System.currentTimeMillis(),
                ),
            )
        }
        aspHydratedWalletId = null
        sessionDataDir = null
        sessionWalletId = null
        _arkState.value =
            ArkWalletState(
                walletId = walletId,
                isInitialized = true,
                isSyncing = true,
                aspHydrated = false,
                movements = orderedImport,
                pendingClaimPresent = secureStorage.getArkPendingClaim(walletId) != null,
            )
        verifiedReceiveWallets.remove(walletId)
        _arkMovementLabels.value = emptyMap()
        // Movement labels key on the local integer id space, which the imported DB replaces.
        secureStorage.clearArkMovementLabels(walletId)
        // Destinations / funding txids are app-side annotations keyed by movement id - they can
        // mis-attach onto the imported DB's different id space and invent peer/txid details.
        secureStorage.clearArkMovementDestinations(walletId)
        secureStorage.clearArkOpenLightningInvoice(walletId)
        secureStorage.clearArkFailedSends(walletId)
        synchronized(failedArkSends) {
            failedArkSends.removeAll { it.walletId == walletId }
        }
        if (importedClaims.isNotEmpty()) {
            // Claim rows are keyed by on-chain txid (stable across DBs) - restore the
            // ledger instead of clearing it. Legacy zips without the sidecar keep it:
            // without it a broadcast claim goes invisible.
            secureStorage.restoreArkExitClaimHistory(walletId, importedClaims)
        }
        secureStorage.setArkFundingTxids(walletId, emptyList())
        secureStorage.markArkAutoDbBackupSuppressOnce(walletId)
        lastAutoDbBackupFingerprint = null
        autoDbBackupJob?.cancel()
        autoDbBackupJob = null
        clearPendingSendLink()
    }

    /**
     * Build encrypted Bark snapshot for [walletId] from the **live session dir**.
     * Must be called while the wallet is loaded (export / auto-backup under mutex).
     */
    private fun zipWalletDataBytes(walletId: String): ByteArray? {
        val dir = activeSessionDataDir(walletId) ?: return null
        val seed = runCatching { resolveBip39Seed(walletId) }.getOrNull() ?: return null
        return try {
            val state =
                _arkState.value.takeIf { it.walletId == walletId }
                    ?: secureStorage.getArkWalletStateCache(walletId)
            val movements = state?.movements.orEmpty()
            val manifest =
                ArkWalletDataPack.Manifest(
                    seedFingerprint = ArkBackupCrypto.seedFingerprint(seed),
                    walletId = walletId,
                    movementCount = movements.size,
                    maxMovementId = movements.maxOfOrNull { it.id } ?: 0,
                    spendableSats = state?.spendableSats ?: 0L,
                    chainTipHeight = state?.chainTipHeight?.toLong() ?: 0L,
                    createdAtMs = System.currentTimeMillis(),
                )
            // Mailbox restores VTXOs only - embed Ibis history so disaster restore keeps txs.
            val historyJson =
                movements
                    .takeIf { it.isNotEmpty() }
                    ?.let { secureStorage.encodeArkMovementsForBackup(it) }
            // Claim txids are on-chain facts - embed the ledger so broadcast claims
            // stay visible after a session-DB loss even before Bark re-derives them.
            val claimsJson = secureStorage.encodeArkExitClaimsForBackup(walletId)
            val zip =
                ArkWalletDataPack.zipDirectory(
                    dir = dir,
                    manifest = manifest,
                    historyJson = historyJson,
                    claimsJson = claimsJson,
                    recoveryJson = secureStorage.encodeArkRecoveryJournal(walletId),
                ) ?: return null
            ArkBackupCrypto.encrypt(zip, seed)
        } catch (e: Exception) {
            SecureLog.w(TAG, "Ark data export failed")
            null
        } finally {
            seed.fill(0)
        }
    }

    /** BIP39 64-byte seed for [walletId] (mnemonic + optional passphrase). Caller must zero. */
    private fun resolveBip39Seed(walletId: String): ByteArray {
        val raw =
            secureStorage.getMnemonic(walletId)
                ?: error(localizedString(R.string.ark_error_wallet_not_loaded))
        val mnemonic =
            raw
                .trim()
                .lowercase()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ")
        if (mnemonic.isBlank()) error(localizedString(R.string.ark_error_wallet_not_loaded))
        val passphrase = secureStorage.getPassphrase(walletId)
        return ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, passphrase)
    }

    /**
     * Fingerprint of Bark state that should trigger a new auto-backup when it changes
     * (VTXO set, movements, balances). Labels alone do not change this.
     */
    private fun arkStateBackupFingerprint(state: ArkWalletState): String {
        val vtxoPart =
            state.vtxos
                .asSequence()
                .map { "${it.id}:${it.amountSats}:${it.state}:${it.expiryHeight}" }
                .sorted()
                .joinToString("|")
        val movementPart =
            state.movements
                .asSequence()
                .map {
                    "${it.id}:${it.status}:${it.effectiveBalanceSats}:${it.offchainFeeSats}:" +
                        "${it.updatedAt}:${it.completedAt.orEmpty()}"
                }
                .sorted()
                .joinToString("|")
        val exitPart =
            state.exitVtxos
                .asSequence()
                .map { "${it.vtxoId}:${it.state}:${it.isClaimable}:${it.amountSats}" }
                .sorted()
                .joinToString("|")
        return listOf(
            state.walletId.orEmpty(),
            state.spendableSats.toString(),
            state.pendingInRoundSats.toString(),
            state.pendingBoardSats.toString(),
            state.pendingExitSats.toString(),
            state.pendingLightningSendSats.toString(),
            state.claimableLightningReceiveSats.toString(),
            state.onchainConfirmedSats.toString(),
            state.onchainPendingSats.toString(),
            vtxoPart,
            movementPart,
            exitPart,
        ).joinToString("§")
    }

    /**
     * Debounced auto-snapshot after VTXO/movement activity → external folder only.
     * No folder linked or toggle off → no-op. Snapshot drains accepted native calls
     * and stops the daemon before copying SQLite.
     *
     * First observation after load/import only baselines the fingerprint (no write) when
     * a valid external latest already exists, or after an explicit DB import/restore.
     * Empty wallets never auto-backup. Payload is seed-encrypted ([ArkBackupCrypto]).
     */
    private fun scheduleAutoDbBackup(
        walletId: String,
        fingerprint: String,
    ) {
        if (!secureStorage.isArkAutoDbBackupEnabled()) return
        if (secureStorage.getArkAutoDbBackupFolderUri().isNullOrBlank()) return
        if (walletId.isBlank()) return
        if (fingerprint == lastAutoDbBackupFingerprint) return
        // Empty Bark state - nothing useful to snapshot (seed-only / pre-fund).
        if (isEmptyAutoBackupFingerprint(fingerprint)) {
            lastAutoDbBackupFingerprint = fingerprint
            return
        }
        // Post-import / full-backup restore - adopt state as baseline without rewriting folder.
        if (secureStorage.consumeArkAutoDbBackupSuppressOnce(walletId)) {
            lastAutoDbBackupFingerprint = fingerprint
            return
        }
        // First observation this session with external latest already present - baseline only.
        // Avoids re-writing the same VTXO set on every cold start / reload.
        autoDbBackupJob?.cancel()
        autoDbBackupJob =
            eventScope.launch {
                delay(AUTO_DB_BACKUP_DEBOUNCE_MS.milliseconds)
                if (!secureStorage.isArkAutoDbBackupEnabled()) return@launch
                if (secureStorage.getArkAutoDbBackupFolderUri().isNullOrBlank()) return@launch
                if (_loadedWalletId.value != walletId) return@launch
                if (fingerprint == lastAutoDbBackupFingerprint) return@launch
                if (!autoDbBackupRunning.compareAndSet(false, true)) return@launch
                try {
                    runAutoDbBackup(walletId, fingerprint)
                } finally {
                    autoDbBackupRunning.set(false)
                }
            }
    }

    /** Fingerprint with no VTXOs/movements/balances - skip external auto-backup. */
    private fun isEmptyAutoBackupFingerprint(fingerprint: String): Boolean {
        // arkStateBackupFingerprint joins walletId + numeric balances + empty list parts.
        val parts = fingerprint.split("§")
        if (parts.size < 9) return false
        // indices 1..8 are balance fields (spendable … onchainPending)
        val balancesEmpty = parts.subList(1, 9).all { it == "0" }
        val listsEmpty = parts.drop(9).all { it.isEmpty() }
        return balancesEmpty && listsEmpty
    }

    private suspend fun runAutoDbBackup(
        walletId: String,
        fingerprint: String,
    ) {
        val folderUriRaw = secureStorage.getArkAutoDbBackupFolderUri() ?: return
        // Use the same quiesced snapshot path as explicit file exports.
        val zip = exportWalletDataZipBytes(walletId) ?: return
        if (zip.isEmpty()) return
        val now = System.currentTimeMillis()
        try {
            val writeResult =
                writeExternalAutoBackup(walletId, folderUriRaw, zip)
                    ?: error(localizedString(R.string.ark_db_auto_backup_failed))
            lastAutoDbBackupFingerprint = fingerprint
            val count = writeResult.snapshotCount.coerceAtLeast(1)
            val info =
                ArkAutoDbBackupInfo(
                    fileName = AUTO_BACKUP_LATEST_NAME,
                    sizeBytes = zip.size.toLong(),
                    timestampMs = now,
                    snapshotCount = count,
                    hasBackupCopy = count >= 2 || writeResult.hasBackupCopy,
                )
            secureStorage.setArkAutoDbBackupLastInfo(
                walletId = walletId,
                timestampMs = now,
                fileName = AUTO_BACKUP_LATEST_NAME,
                sizeBytes = zip.size.toLong(),
                snapshotCount = if (info.hasBackupCopy) 2 else count,
            )
            _events.tryEmit(ArkEvent.ArkDbAutoBackedUp(info = info))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SecureLog.w(TAG, "Ark auto DB backup failed - ${publicError(e)}")
            _events.tryEmit(
                ArkEvent.ArkDbAutoBackupFailed(
                    message = publicError(e).ifBlank { localizedString(R.string.ark_db_auto_backup_failed) },
                ),
            )
        }
    }

    private data class ExternalBackupWriteResult(
        val snapshotCount: Int,
        val hasBackupCopy: Boolean,
    )

    private data class ExternalBackupDoc(
        val docUri: Uri,
        val fileName: String,
        val sizeBytes: Long,
        val modifiedMs: Long,
    )

    /**
     * Durable two-slot external backup (mirror):
     * 1. Write full zip to a temp document (fsync + size/zip verify)
     * 2. Promote temp → latest
     * 3. Write the same bytes to backup (copy of latest)
     * Crash/interrupt during (1) leaves previous latest/backup untouched.
     * [AUTO_BACKUP_BACKUP_NAME] is always a second copy of the current latest, not an older generation.
     */
    private fun writeExternalAutoBackup(
        walletId: String,
        folderUriRaw: String,
        zip: ByteArray,
    ): ExternalBackupWriteResult? {
        if (!isValidAutoBackupPayload(zip)) return null
        val treeUri = runCatching { folderUriRaw.toUri() }.getOrNull() ?: return null
        if (treeUri == Uri.EMPTY) return null
        val resolver = context.contentResolver
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val walletDocUri =
            resolveOrCreateAutoBackupWalletDir(resolver, treeDocUri, walletId) ?: return null
        cleanupAutoBackupTempsAndStrays(resolver, walletDocUri)
        // Stage complete payload first - never overwrite latest until this succeeds.
        val tempUri =
            writeDocumentBytesDurable(
                resolver = resolver,
                parentDocUri = walletDocUri,
                fileName = AUTO_BACKUP_LATEST_TMP_NAME,
                bytes = zip,
            ) ?: return null
        try {
            // 1) Commit latest from verified temp
            promoteTempToLatest(resolver, walletDocUri, tempUri, zip)
            // 2) Mirror - backup is a second full copy of the same bytes as latest
            val backupOk =
                writeDocumentBytesDurable(
                    resolver = resolver,
                    parentDocUri = walletDocUri,
                    fileName = AUTO_BACKUP_BACKUP_NAME,
                    bytes = zip,
                ) != null
            if (!backupOk) {
                SecureLog.w(TAG, "Ark auto-backup mirror (backup copy) failed; latest is intact")
            }
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, tempUri) }
            throw e
        } finally {
            cleanupAutoBackupTempsAndStrays(resolver, walletDocUri, keepManaged = true)
        }
        val committed =
            listZipChildren(resolver, walletDocUri)
                .filter { isCommittedAutoBackupName(it.fileName) }
        val hasBackup =
            committed.any { it.fileName.equals(AUTO_BACKUP_BACKUP_NAME, ignoreCase = true) }
        return ExternalBackupWriteResult(
            snapshotCount = committed.size.coerceAtLeast(1),
            hasBackupCopy = hasBackup,
        )
    }

    /**
     * Write [bytes] to [fileName] under [parentDocUri] with fsync and post-checks.
     * Replaces any existing same-name child only after the new payload is verified.
     */
    private fun writeDocumentBytesDurable(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        fileName: String,
        bytes: ByteArray,
    ): Uri? {
        if (bytes.isEmpty() || !isValidAutoBackupPayload(bytes)) return null
        // Unique staging name avoids clobbering a live file mid-write.
        val stagingName =
            if (fileName.endsWith(".tmp.zip", ignoreCase = true)) {
                fileName
            } else {
                "$fileName.partial"
            }
        deleteChildrenNamed(resolver, parentDocUri, stagingName)
        val stagingUri =
            DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/zip",
                stagingName,
            ) ?: return null
        val writtenOk =
            runCatching {
                writeAndSyncDocument(resolver, stagingUri, bytes)
            }.getOrDefault(false)
        if (!writtenOk) {
            runCatching { DocumentsContract.deleteDocument(resolver, stagingUri) }
            return null
        }
        // Final name - rename staging → target when needed.
        if (stagingName.equals(fileName, ignoreCase = true)) {
            return stagingUri
        }
        deleteChildrenNamed(resolver, parentDocUri, fileName)
        val renamed =
            runCatching {
                DocumentsContract.renameDocument(resolver, stagingUri, fileName)
            }.getOrNull()
        if (renamed != null) return renamed
        // Rename unsupported - write target directly (still fsync), then drop staging.
        deleteChildrenNamed(resolver, parentDocUri, fileName)
        val targetUri =
            DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/zip",
                fileName,
            )
        if (targetUri == null) {
            runCatching { DocumentsContract.deleteDocument(resolver, stagingUri) }
            return null
        }
        val targetOk =
            runCatching { writeAndSyncDocument(resolver, targetUri, bytes) }.getOrDefault(false)
        runCatching { DocumentsContract.deleteDocument(resolver, stagingUri) }
        if (!targetOk) {
            runCatching { DocumentsContract.deleteDocument(resolver, targetUri) }
            return null
        }
        return targetUri
    }

    private fun writeAndSyncDocument(
        resolver: android.content.ContentResolver,
        docUri: Uri,
        bytes: ByteArray,
    ): Boolean {
        val pfd =
            resolver.openFileDescriptor(docUri, "w")
                ?: return false
        pfd.use { descriptor ->
            FileOutputStream(descriptor.fileDescriptor).use { fos ->
                fos.write(bytes)
                fos.flush()
                // Force kernel buffers to storage before we treat the write as durable.
                runCatching { fos.fd.sync() }
            }
        }
        val size = queryDocumentSize(resolver, docUri)
        if (size != null && size != bytes.size.toLong()) {
            return false
        }
        // Re-read head to confirm provider stored payload magic (encrypted or legacy zip).
        val head =
            runCatching {
                resolver.openInputStream(docUri)?.use { input ->
                    val buf = ByteArray(8)
                    val n = input.read(buf)
                    if (n < 4) null else buf.copyOf(n)
                }
            }.getOrNull()
        return head != null && isValidAutoBackupPayloadHead(head)
    }

    private fun isValidAutoBackupPayloadHead(head: ByteArray): Boolean {
        if (head.size >= 8) {
            val magic = ArkBackupCrypto.MAGIC.toByteArray(Charsets.US_ASCII)
            var match = true
            for (i in magic.indices) {
                if (head[i] != magic[i]) {
                    match = false
                    break
                }
            }
            if (match) return true
        }
        return ArkWalletDataPack.isZipMagic(head)
    }

    private fun promoteTempToLatest(
        resolver: android.content.ContentResolver,
        walletDocUri: Uri,
        tempUri: Uri,
        zip: ByteArray,
    ) {
        deleteChildrenNamed(resolver, walletDocUri, AUTO_BACKUP_LATEST_NAME)
        val renamed =
            runCatching {
                DocumentsContract.renameDocument(
                    resolver,
                    tempUri,
                    AUTO_BACKUP_LATEST_NAME,
                )
            }.getOrNull()
        if (renamed != null) return
        // Fallback - durable write of in-memory zip (already verified), then drop temp.
        val latestUri =
            writeDocumentBytesDurable(
                resolver = resolver,
                parentDocUri = walletDocUri,
                fileName = AUTO_BACKUP_LATEST_NAME,
                bytes = zip,
            )
        runCatching { DocumentsContract.deleteDocument(resolver, tempUri) }
        if (latestUri == null) {
            error("Failed to promote Ark auto-backup temp to latest")
        }
    }

    private fun cleanupAutoBackupTempsAndStrays(
        resolver: android.content.ContentResolver,
        walletDocUri: Uri,
        keepManaged: Boolean = false,
    ) {
        listZipChildren(resolver, walletDocUri).forEach { child ->
            val name = child.fileName
            val isTemp =
                name.endsWith(".tmp.zip", ignoreCase = true) ||
                    name.endsWith(".partial", ignoreCase = true) ||
                    name.equals(AUTO_BACKUP_LATEST_TMP_NAME, ignoreCase = true)
            val isCommitted = isCommittedAutoBackupName(name)
            val drop =
                when {
                    isTemp -> true
                    keepManaged && isCommitted -> false
                    !isCommitted -> true // legacy timestamped names
                    else -> false
                }
            if (drop) {
                runCatching { DocumentsContract.deleteDocument(resolver, child.docUri) }
            }
        }
    }

    private fun deleteChildrenNamed(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        fileName: String,
    ) {
        listZipChildren(resolver, parentDocUri)
            .filter { it.fileName.equals(fileName, ignoreCase = true) }
            .forEach { child ->
                runCatching { DocumentsContract.deleteDocument(resolver, child.docUri) }
            }
    }

    private fun queryDocumentSize(
        resolver: android.content.ContentResolver,
        docUri: Uri,
    ): Long? =
        runCatching {
            resolver
                .query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    if (idx < 0) null else cursor.getLong(idx)
                }
        }.getOrNull()

    /** Accept encrypted Ark payloads or legacy plaintext zip snapshots. */
    private fun isValidAutoBackupPayload(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        if (ArkBackupCrypto.isEncrypted(bytes)) {
            return bytes.size >= ArkBackupCrypto.MIN_ENCRYPTED_SIZE
        }
        return ArkWalletDataPack.isValidZipStructure(bytes)
    }

    private fun isCommittedAutoBackupName(fileName: String): Boolean {
        val n = fileName.trim()
        return n.equals(AUTO_BACKUP_LATEST_NAME, ignoreCase = true) ||
            n.equals(AUTO_BACKUP_BACKUP_NAME, ignoreCase = true)
    }

    private fun scanExternalLatestBackup(
        walletId: String,
        folderUriRaw: String,
    ): ArkAutoDbBackupInfo? {
        val docs = listExternalBackupDocs(walletId, folderUriRaw)
        val latest = findPreferredExternalBackup(docs) ?: return null
        val hasBackup =
            docs.any { it.fileName.equals(AUTO_BACKUP_BACKUP_NAME, ignoreCase = true) }
        val count =
            docs.count { isCommittedAutoBackupName(it.fileName) }.coerceAtLeast(1)
        return ArkAutoDbBackupInfo(
            fileName = latest.fileName,
            sizeBytes = latest.sizeBytes,
            timestampMs = latest.modifiedMs,
            snapshotCount = count,
            hasBackupCopy = hasBackup,
        )
    }

    /** Prefer labelled latest, then labelled backup, then newest zip (legacy). */
    private fun findPreferredExternalBackup(docs: List<ExternalBackupDoc>): ExternalBackupDoc? {
        docs.firstOrNull { it.fileName.equals(AUTO_BACKUP_LATEST_NAME, ignoreCase = true) }
            ?.let { return it }
        docs.firstOrNull { it.fileName.equals(AUTO_BACKUP_BACKUP_NAME, ignoreCase = true) }
            ?.let { return it }
        return docs
            .filter { isCommittedAutoBackupName(it.fileName) || it.fileName.endsWith(".zip", true) }
            .filter { !it.fileName.contains(".tmp", ignoreCase = true) }
            .filter { !it.fileName.endsWith(".partial", ignoreCase = true) }
            .maxByOrNull { it.modifiedMs }
    }

    private fun listExternalBackupDocs(
        walletId: String,
        folderUriRaw: String,
    ): List<ExternalBackupDoc> {
        val treeUri = runCatching { folderUriRaw.toUri() }.getOrNull() ?: return emptyList()
        if (treeUri == Uri.EMPTY) return emptyList()
        return try {
            val resolver = context.contentResolver
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val walletDocUri =
                findAutoBackupWalletDir(resolver, treeDocUri, walletId) ?: return emptyList()
            listZipChildren(resolver, walletDocUri)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Human-readable per-wallet folder - `ibis-ark-{WalletName}-{shortId}`.
     * shortId keeps uniqueness if two wallets share a name.
     */
    private fun autoBackupWalletFolderName(walletId: String): String {
        val rawName =
            secureStorage.getWalletMetadata(walletId)?.name?.trim().orEmpty()
        val safeName = sanitizeAutoBackupFolderLabel(rawName).ifBlank { "wallet" }
        val shortId =
            walletId
                .replace("-", "")
                .take(8)
                .ifBlank { walletId.take(8) }
        return "ibis-ark-$safeName-$shortId"
    }

    private fun legacyAutoBackupWalletFolderName(walletId: String): String = "ibis-ark-$walletId"

    private fun sanitizeAutoBackupFolderLabel(name: String): String {
        val cleaned =
            name
                .map { ch ->
                    when {
                        ch.isLetterOrDigit() -> ch
                        ch == ' ' || ch == '-' || ch == '_' -> '-'
                        else -> '-'
                    }
                }
                .joinToString("")
                .replace(Regex("-+"), "-")
                .trim('-')
        return cleaned.take(40)
    }

    private fun findAutoBackupWalletDir(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        walletId: String,
    ): Uri? {
        val preferred = autoBackupWalletFolderName(walletId)
        findDocumentDir(resolver, parentDocUri, preferred)?.let { return it }
        // Legacy uuid-only folders from earlier builds.
        findDocumentDir(resolver, parentDocUri, legacyAutoBackupWalletFolderName(walletId))
            ?.let { return it }
        // Match any dir ending with -{shortId} or containing full walletId (renamed manually).
        val shortId = walletId.replace("-", "").take(8)
        return findDocumentDirMatching(resolver, parentDocUri) { name ->
            name.startsWith("ibis-ark-", ignoreCase = true) &&
                (
                    name.endsWith("-$shortId", ignoreCase = true) ||
                        name.contains(walletId, ignoreCase = true)
                )
        }
    }

    private fun resolveOrCreateAutoBackupWalletDir(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        walletId: String,
    ): Uri? {
        findAutoBackupWalletDir(resolver, parentDocUri, walletId)?.let { existing ->
            // Best-effort rename legacy uuid folder → name+shortId when possible.
            val preferred = autoBackupWalletFolderName(walletId)
            val legacy = legacyAutoBackupWalletFolderName(walletId)
            val currentName = queryDocumentDisplayName(resolver, existing)
            if (currentName != null &&
                currentName.equals(legacy, ignoreCase = true) &&
                !currentName.equals(preferred, ignoreCase = true) &&
                findDocumentDir(resolver, parentDocUri, preferred) == null
            ) {
                val renamed =
                    runCatching {
                        DocumentsContract.renameDocument(resolver, existing, preferred)
                    }.getOrNull()
                if (renamed != null) return renamed
            }
            return existing
        }
        return findOrCreateDocumentDir(
            resolver,
            parentDocUri,
            autoBackupWalletFolderName(walletId),
        )
    }

    private fun queryDocumentDisplayName(
        resolver: android.content.ContentResolver,
        docUri: Uri,
    ): String? =
        runCatching {
            resolver
                .query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx < 0) null else cursor.getString(idx)?.takeIf { it.isNotBlank() }
                }
        }.getOrNull()

    private fun findDocumentDir(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        displayName: String,
    ): Uri? =
        findDocumentDirMatching(resolver, parentDocUri) { name ->
            name.equals(displayName, ignoreCase = true)
        }

    private fun findDocumentDirMatching(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        predicate: (String) -> Boolean,
    ): Uri? {
        queryChildDocuments(resolver, parentDocUri).use { cursor ->
            if (cursor == null) return null
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                if (idIdx < 0 || nameIdx < 0 || mimeIdx < 0) break
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: continue
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR && predicate(name)) {
                    val childId = cursor.getString(idIdx) ?: continue
                    return DocumentsContract.buildDocumentUriUsingTree(parentDocUri, childId)
                }
            }
        }
        return null
    }

    private fun listZipChildren(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
    ): List<ExternalBackupDoc> {
        val zips = mutableListOf<ExternalBackupDoc>()
        queryChildDocuments(resolver, parentDocUri).use { cursor ->
            if (cursor == null) return emptyList()
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                if (idIdx < 0 || nameIdx < 0 || mimeIdx < 0) break
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx).orEmpty()
                if (!name.endsWith(".zip", ignoreCase = true) &&
                    !mime.contains("zip", ignoreCase = true)
                ) {
                    continue
                }
                val childId = cursor.getString(idIdx) ?: continue
                val modified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                zips +=
                    ExternalBackupDoc(
                        docUri = DocumentsContract.buildDocumentUriUsingTree(parentDocUri, childId),
                        fileName = name,
                        sizeBytes = size.coerceAtLeast(0L),
                        modifiedMs = modified,
                    )
            }
        }
        return zips
    }

    private fun findOrCreateDocumentDir(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        displayName: String,
    ): Uri? {
        queryChildDocuments(resolver, parentDocUri).use { cursor ->
            if (cursor != null) {
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    if (idIdx < 0 || nameIdx < 0 || mimeIdx < 0) break
                    val name = cursor.getString(nameIdx) ?: continue
                    val mime = cursor.getString(mimeIdx) ?: continue
                    if (name == displayName && mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val childId = cursor.getString(idIdx) ?: continue
                        return DocumentsContract.buildDocumentUriUsingTree(parentDocUri, childId)
                    }
                }
            }
        }
        return DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            displayName,
        )
    }

    private fun queryChildDocuments(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
    ): android.database.Cursor? {
        val childrenUri =
            DocumentsContract.buildChildDocumentsUriUsingTree(
                parentDocUri,
                DocumentsContract.getDocumentId(parentDocUri),
            )
        return runCatching {
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_SIZE,
                ),
                null,
                null,
                null,
            )
        }.getOrNull()
    }

    fun saveMovementLabel(walletId: String, movementId: Int, label: String) {
        secureStorage.setArkMovementLabel(walletId, movementId, label)
        if (_loadedWalletId.value == walletId) {
            _arkMovementLabels.value = secureStorage.getAllArkMovementLabels(walletId)
        }
    }

    fun deleteArkMovementFromHistory(
        walletId: String,
        movementId: Int,
    ) {
        secureStorage.hideArkMovement(walletId, movementId)
        secureStorage.purgeHiddenArkMovementMetadata(walletId, movementId)
        if (_loadedWalletId.value == walletId || _arkState.value.walletId == walletId) {
            val updated =
                filterHiddenArkMovements(
                    walletId,
                    _arkState.value.movements.filterNot { it.id == movementId },
                )
            _arkState.value = _arkState.value.copy(movements = updated)
            _arkMovementLabels.value = secureStorage.getAllArkMovementLabels(walletId)
            secureStorage.saveArkWalletStateCache(walletId, _arkState.value)
        }
    }

    fun deleteAllArkMovementsFromHistory(walletId: String) {
        val ids =
            _arkState.value
                .takeIf { it.walletId == walletId }
                ?.movements
                ?.map { it.id }
                .orEmpty()
                .ifEmpty {
                    secureStorage.getArkWalletStateCache(walletId)?.movements?.map { it.id }.orEmpty()
                }
                .distinct()
        if (ids.isEmpty()) return
        ids.forEach { id ->
            secureStorage.hideArkMovement(walletId, id)
            secureStorage.purgeHiddenArkMovementMetadata(walletId, id)
        }
        if (_loadedWalletId.value == walletId || _arkState.value.walletId == walletId) {
            _arkState.value = _arkState.value.copy(movements = emptyList())
            _arkMovementLabels.value = secureStorage.getAllArkMovementLabels(walletId)
            secureStorage.saveArkWalletStateCache(walletId, _arkState.value)
        }
    }

    private fun filterHiddenArkMovements(
        walletId: String?,
        movements: List<ArkMovement>,
    ): List<ArkMovement> {
        // Drop Bark bookkeeping / unpaid stubs before user-hidden ids.
        val withoutNoise = movements.filterNot { ArkDepositPolicy.isNoiseArkMovement(it) }
        val visible =
            if (walletId.isNullOrBlank() || withoutNoise.isEmpty()) {
                withoutNoise
            } else {
                val hidden = secureStorage.getHiddenArkMovementIds(walletId)
                if (hidden.isEmpty()) {
                    withoutNoise
                } else {
                    // Live unboarded deposits must always show (even if user hid legacy id -1
                    // via "delete all history"). Boarding manage list and history stay in sync.
                    withoutNoise.filterNot { movement ->
                        movement.id in hidden &&
                            !ArkDepositPolicy.isSyntheticPendingOnchainDeposit(movement)
                    }
                }
            }
        // Bark history and synthetic pending deposits are not always chronological;
        // never pin pending above newer confirmed movements.
        return ArkDepositPolicy.sortMovementsChronologically(visible)
    }

    /**
     * Durable history journal - union painted rows into the per-wallet SecureStorage
     * journal so rows survive session-DB recreation (Bark movement ids restart per
     * DB) and restarts where Bark returns newest-only/empty history. Painted rows
     * win on fingerprint collision (status updates); oldest beyond the cap drop.
     * Noise filtering runs after the merge on every paint, so journaled rows that
     * later classify as noise are still hidden.
     */
    private fun persistMovementJournal(walletId: String, painted: List<ArkMovement>) {
        if (walletId.isBlank() || painted.isEmpty()) return
        val journalable =
            filterFailedSendPhantoms(
                walletId,
                painted.filterNot { ArkDepositPolicy.isSyntheticPendingOnchainDeposit(it) },
            )
        if (journalable.isEmpty()) return
        val journalableKeys = journalable.mapTo(HashSet()) { ArkDepositPolicy.movementUnionKey(it) }
        val stored =
            filterFailedSendPhantoms(walletId, secureStorage.getArkMovementJournal(walletId))
                .filterNot { row ->
                    // Manual-board deposit rows are rebuilt from pairings every
                    // refresh - a stored copy the paint no longer emits (pairing
                    // dropped/invalid) must leave the journal, not resurrect.
                    ArkDepositPolicy.isManualBoardFundingRow(row) &&
                        ArkDepositPolicy.movementUnionKey(row) !in journalableKeys
                }
        val merged =
            ArkDepositPolicy.distinctPaintedMovements(journalable + stored)
                .take(ArkDepositPolicy.MOVEMENT_JOURNAL_MAX_ROWS)
        fun keys(rows: List<ArkMovement>) =
            rows.mapTo(HashSet(rows.size)) { ArkDepositPolicy.movementUnionKey(it) }
        if (keys(merged) == keys(stored)) return
        secureStorage.saveArkMovementJournal(walletId, merged)
    }

    fun saveAddressLabel(walletId: String, address: String, label: String) {
        secureStorage.setArkAddressLabel(walletId, address, label)
        if (_loadedWalletId.value == walletId) {
            _arkAddressLabels.value = secureStorage.getAllArkAddressLabels(walletId)
        }
    }

    fun deleteAddressLabel(walletId: String, address: String) {
        secureStorage.setArkAddressLabel(walletId, address, "")
        if (_loadedWalletId.value == walletId) {
            _arkAddressLabels.value = secureStorage.getAllArkAddressLabels(walletId)
        }
    }

    fun getAllArkMovementLabels(walletId: String): Map<String, String> =
        secureStorage.getAllArkMovementLabels(walletId)

    fun getAllArkAddressLabels(walletId: String): Map<String, String> =
        secureStorage.getAllArkAddressLabels(walletId)

    /** Merge imported address labels (non-blank values overwrite matching keys). */
    fun saveArkAddressLabels(
        walletId: String,
        labels: Map<String, String>,
    ) {
        if (labels.isEmpty()) return
        val merged = secureStorage.getAllArkAddressLabels(walletId).toMutableMap()
        labels.forEach { (address, label) ->
            val trimmed = label.trim()
            val key = address.trim()
            if (trimmed.isNotEmpty() && key.isNotEmpty()) {
                merged[key] = trimmed
            }
        }
        secureStorage.saveArkAddressLabels(walletId, merged)
        if (_loadedWalletId.value == walletId) {
            _arkAddressLabels.value = secureStorage.getAllArkAddressLabels(walletId)
        }
    }

    /**
     * Merge imported movement labels. BIP 329 `tx` refs for Ark are movement ids
     * (decimal strings), not on-chain txids.
     */
    fun saveArkMovementLabels(
        walletId: String,
        labels: Map<String, String>,
    ) {
        if (labels.isEmpty()) return
        val merged = secureStorage.getAllArkMovementLabels(walletId).toMutableMap()
        labels.forEach { (movementId, label) ->
            val trimmed = label.trim()
            val key = movementId.trim()
            if (trimmed.isNotEmpty() && key.isNotEmpty()) {
                merged[key] = trimmed
            }
        }
        secureStorage.saveArkMovementLabels(walletId, merged)
        if (_loadedWalletId.value == walletId) {
            _arkMovementLabels.value = secureStorage.getAllArkMovementLabels(walletId)
            // Refresh movement list labels without a full network sync.
            val current = _arkState.value
            if (current.walletId == walletId && current.movements.isNotEmpty()) {
                val labelMap = secureStorage.getAllArkMovementLabels(walletId)
                _arkState.value =
                    current.copy(
                        movements =
                            current.movements.map { m ->
                                m.copy(label = labelMap[m.id.toString()] ?: m.label)
                            },
                    )
            }
        }
    }

    fun clearWalletDisplayState() {
        val walletId = _loadedWalletId.value ?: _arkState.value.walletId
        _sendState.value = ArkSendState.Idle
        _receiveState.value = ArkReceiveState.Idle
        _transferState.value = ArkTransferState.Idle
        _lifecycleState.value = ArkLifecycleState.Idle
        preparedDestination = null
        preparedAmountSats = null
        preparedGrossSats = null
        preparedMethod = null
        // Keep last-known balance/history offline (cache), same as Spark/L1.
        if (walletId.isNullOrBlank()) {
            _arkState.value = ArkWalletState(isInitialized = true)
            _arkMovementLabels.value = emptyMap()
            _arkAddressLabels.value = emptyMap()
        } else {
            applyDisconnectedArkStateLocked(walletId)
            // Same wallet still active - keep Receive QR from cache while offline.
            primeCachedReceiveStateLocked(walletId)
        }
    }

    /**
     * Eager UI retarget for wallet switches - paint SecureStorage cache for [walletId]
     * immediately so Balance never shows the previous wallet while Bark unload/open runs.
     */
    fun beginConnecting(walletId: String) {
        if (walletId.isBlank()) return
        // Persist the wallet we are leaving before overwriting display state.
        val leavingId = _loadedWalletId.value ?: _arkState.value.walletId
        if (!leavingId.isNullOrBlank() && leavingId != walletId) {
            val live = _arkState.value
            if (
                live.walletId == leavingId &&
                live.isInitialized &&
                live.error == null &&
                (live.movements.isNotEmpty() || live.totalSats > 0L || live.vtxos.isNotEmpty())
            ) {
                secureStorage.saveArkWalletStateCache(
                    leavingId,
                    live.withNoiseMovementsFiltered(leavingId),
                )
            }
        }
        _isConnecting.value = true
        _isConnected.value = false
        sendInFlight.set(false)
        _sendState.value = ArkSendState.Idle
        _receiveState.value = ArkReceiveState.Idle
        _transferState.value = ArkTransferState.Idle
        _lifecycleState.value = ArkLifecycleState.Idle
        clearPreparedSendStateLocked()
        clearPendingSendLink()
        applyLoadingArkStateLocked(walletId)
        primeCachedReceiveStateUnlocked(walletId)
    }

    /** Pill = ASP liveness. Sync spinner = mailbox / hydrate / refresh. */
    private fun markArkServerLiveLocked(walletId: String) {
        _isConnecting.value = false
        _isConnected.value = true
        if (_arkState.value.walletId != walletId) return
        _arkState.value =
            _arkState.value.copy(
                isConnecting = false,
                isConnected = true,
                isSyncing = true,
                error = null,
            )
    }

    /**
     * Transport-liveness accounting. Bark exposes no connection state and every
     * call site swallows errors, so consecutive sync/hydrate outcomes are the
     * disconnect detector - sustained failure flips the pill (unblocking every
     * reload path gated on the stale `connected=true`), any success heals.
     * Pure thresholds live in [ArkConnectionPolicy].
     */
    private fun noteTransportResult(ok: Boolean) {
        if (wallet == null) return
        arkTransportFailureStreak = ArkConnectionPolicy.nextFailureStreak(ok, arkTransportFailureStreak)
        if (ok) {
            if (!_isConnected.value) {
                SecureLog.w(TAG, "Ark transport recovered - marking connected")
                _isConnected.value = true
                _arkState.value = _arkState.value.copy(isConnected = true)
            }
            return
        }
        if (
            ArkConnectionPolicy.shouldMarkDisconnected(
                streak = arkTransportFailureStreak,
                connected = _isConnected.value,
                walletLoaded = true,
            )
        ) {
            SecureLog.w(
                TAG,
                "Ark transport failed ${arkTransportFailureStreak}x consecutively - marking disconnected",
            )
            _isConnected.value = false
            _arkState.value = _arkState.value.copy(isConnected = false)
        }
    }

    fun markLoadFailed(walletId: String, message: String) {
        aspHydratedWalletId = null
        forceStopSyncSpinner()
        _arkState.value =
            ArkWalletState(
                walletId = walletId,
                isInitialized = true,
                aspHydrated = false,
                error = message,
                pendingClaimPresent = secureStorage.getArkPendingClaim(walletId) != null,
            )
        _isConnected.value = false
        _isConnecting.value = false
    }

    /**
     * Restore last-known Ark balances/movements from SecureStorage (or keep same-wallet memory)
     * so Balance paints immediately while Bark open + sync run.
     */
    private fun applyLoadingArkStateLocked(walletId: String) {
        loadLabelsLocked(walletId)
        loadPresignedExitPlanLocked(walletId)
        val cached = secureStorage.getArkWalletStateCache(walletId)?.withNoiseMovementsFiltered(walletId)
        val inMemory =
            _arkState.value
                .takeIf { it.walletId == walletId && it.isInitialized && it.error == null }
                ?.withNoiseMovementsFiltered(walletId)
        val base =
            cached
                ?: inMemory
                ?: ArkWalletState(
                    walletId = walletId,
                    isInitialized = true,
                    serverAddress = secureStorage.getArkServerAddress(),
                )
        val cachedArkAddress =
            base.currentAddress?.takeIf { it.isNotBlank() }
                ?: secureStorage.getArkReceiveAddress(walletId)?.takeIf { it.isNotBlank() }
        // Cache/local paint only - ASP remains source of truth until hydrate completes.
        aspHydratedWalletId = null
        _lastMailboxRescan.value = secureStorage.getArkMailboxRescanSnapshot(walletId)
        _arkState.value =
            base.copy(
                walletId = walletId,
                isInitialized = true,
                isConnecting = true,
                isConnected = false,
                isSyncing = true,
                isAutoRefreshing = false,
                autoRefreshNeedsAttention = false,
                onchainWalletOpen = false,
                aspHydrated = false,
                error = null,
                currentAddress = cachedArkAddress ?: base.currentAddress,
                serverAddress = base.serverAddress ?: secureStorage.getArkServerAddress(),
                pendingClaimPresent = secureStorage.getArkPendingClaim(walletId) != null,
            )
    }

    /**
     * Publish cached Ark / on-chain deposit addresses into [receiveState] so Receive can show a
     * QR before Bark finishes opening. Validated/rotated once the wallet is connected.
     */
    private fun primeCachedReceiveStateLocked(walletId: String) {
        primeCachedReceiveStateUnlocked(walletId)
    }

    /** Safe without [mutex] - only writes receive/address StateFlows from prefs. */
    private fun primeCachedReceiveStateUnlocked(walletId: String) {
        if (walletId !in verifiedReceiveWallets || walletId != secureStorage.getActiveWalletId()) return
        val ark =
            (
                _arkState.value.takeIf { it.walletId == walletId }?.currentAddress?.takeIf { it.isNotBlank() }
                    ?: secureStorage.getArkReceiveAddress(walletId)?.takeIf { it.isNotBlank() }
            )?.takeUnless { isAddressUsed(it, walletId = walletId) }
        val bitcoin =
            secureStorage
                .getArkOnchainDepositAddress(walletId)
                ?.takeIf { it.isNotBlank() }
                ?.takeUnless { isAddressUsed(it, walletId = walletId) }
        primeReceiveStateIfNeededLocked(arkAddress = ark, bitcoinAddress = bitcoin)
    }

    /**
     * Promote a known address into Ready when receive UI has nothing useful yet.
     * Does not clobber Lightning invoices, Paid state, or a Ready address of another kind
     * the user is already viewing (tab switch reloads via [receive]).
     */
    private fun primeReceiveStateIfNeededLocked(
        arkAddress: String?,
        bitcoinAddress: String?,
    ) {
        val current = _receiveState.value
        if (current is ArkReceiveState.Paid) return
        if (current is ArkReceiveState.Ready && current.kind == ArkReceiveKind.BOLT11_INVOICE) return

        val preferredArk = arkAddress?.takeIf { it.isNotBlank() }
        val preferredBtc = bitcoinAddress?.takeIf { it.isNotBlank() }

        when (current) {
            is ArkReceiveState.Ready -> {
                when (current.kind) {
                    ArkReceiveKind.ARK_ADDRESS -> {
                        if (preferredArk != null &&
                            !current.paymentRequest.equals(preferredArk, ignoreCase = true)
                        ) {
                            _receiveState.value =
                                ArkReceiveState.Ready(
                                    kind = ArkReceiveKind.ARK_ADDRESS,
                                    paymentRequest = preferredArk,
                                )
                        }
                    }
                    ArkReceiveKind.BITCOIN_ADDRESS -> {
                        if (preferredBtc != null &&
                            !current.paymentRequest.equals(preferredBtc, ignoreCase = true)
                        ) {
                            _receiveState.value =
                                ArkReceiveState.Ready(
                                    kind = ArkReceiveKind.BITCOIN_ADDRESS,
                                    paymentRequest = preferredBtc,
                                )
                        }
                    }
                    ArkReceiveKind.BOLT11_INVOICE -> Unit
                }
            }
            else -> {
                when {
                    preferredArk != null -> {
                        _receiveState.value =
                            ArkReceiveState.Ready(
                                kind = ArkReceiveKind.ARK_ADDRESS,
                                paymentRequest = preferredArk,
                            )
                        if (_arkState.value.currentAddress.isNullOrBlank()) {
                            _arkState.value = _arkState.value.copy(currentAddress = preferredArk)
                        }
                    }
                    preferredBtc != null -> {
                        _receiveState.value =
                            ArkReceiveState.Ready(
                                kind = ArkReceiveKind.BITCOIN_ADDRESS,
                                paymentRequest = preferredBtc,
                            )
                    }
                }
            }
        }
    }

    /**
     * Offline paint after Bark unload - last cache, not empty zeros.
     * @param persistCache when false (DB import), do not write live history back to SecureStorage.
     */
    private fun applyDisconnectedArkStateLocked(
        walletId: String,
        persistCache: Boolean = true,
    ) {
        loadLabelsLocked(walletId)
        val live = _arkState.value
        if (
            persistCache &&
            live.walletId == walletId &&
            live.isInitialized &&
            live.error == null &&
            (live.movements.isNotEmpty() || live.totalSats > 0L || live.vtxos.isNotEmpty())
        ) {
            secureStorage.saveArkWalletStateCache(
                walletId,
                live.withNoiseMovementsFiltered(walletId),
            )
        }
        val cached = secureStorage.getArkWalletStateCache(walletId)?.withNoiseMovementsFiltered(walletId)
        val inMemory =
            live
                .takeIf { it.walletId == walletId && it.isInitialized }
                ?.withNoiseMovementsFiltered(walletId)
        val base =
            if (persistCache) {
                cached ?: inMemory
            } else {
                // Import path - never re-surface pre-import in-memory history.
                cached
            }
                ?: ArkWalletState(
                    walletId = walletId,
                    isInitialized = true,
                    serverAddress = secureStorage.getArkServerAddress(),
                )
        val cachedArkAddress =
            base.currentAddress?.takeIf { it.isNotBlank() }
                ?: secureStorage.getArkReceiveAddress(walletId)?.takeIf { it.isNotBlank() }
        // Offline/cache paint is never ASP-confirmed for this session.
        if (aspHydratedWalletId == walletId) {
            aspHydratedWalletId = null
        }
        _arkState.value =
            base.copy(
                walletId = walletId,
                isInitialized = true,
                isConnecting = false,
                isConnected = false,
                isSyncing = false,
                isAutoRefreshing = false,
                autoRefreshNeedsAttention = false,
                onchainWalletOpen = false,
                aspHydrated = false,
                error = null,
                currentAddress = cachedArkAddress ?: base.currentAddress,
                serverAddress = base.serverAddress ?: secureStorage.getArkServerAddress(),
                pendingClaimPresent = secureStorage.getArkPendingClaim(walletId) != null,
            )
    }

    private fun ArkWalletState.withNoiseMovementsFiltered(walletId: String): ArkWalletState {
        if (movements.isEmpty()) return this
        // distinctPaintedMovements also collapses same-key duplicates (pending
        // ghost + settled copy) so cached paints can never crash LazyColumn keys.
        val filtered =
            ArkDepositPolicy.distinctPaintedMovements(filterHiddenArkMovements(walletId, movements))
        return if (filtered == movements) this else copy(movements = filtered)
    }

    private suspend fun refreshStateLocked(
        sync: Boolean = false,
        attemptBoard: Boolean = false,
    ) {
        val owner = wallet ?: return
        if (sessionRetiring) return
        nativeCall(owner) { refreshStateInnerLocked(sync, attemptBoard) }
    }

    private suspend fun refreshStateInnerLocked(
        sync: Boolean,
        attemptBoard: Boolean,
    ) {
        val w = wallet ?: return
        val walletId = _loadedWalletId.value ?: return
        val previousNeedsRefresh = _arkState.value.needsRefresh
        val previousRefreshSoon = _arkState.value.refreshSoon
        try {
            if (sync) {
                // w.sync() is the transport-liveness signal - account it so a dead
                // ASP flips the pill instead of wedging every gated reload path.
                // Bound - native Bark sync can stall inside FFI (dead ASP/Esplora
                // socket) and this runs under [mutex] on the maintenance tick and
                // post-send refresh - an unbounded hang queues every Ark
                // operation silently behind it. Timeout counts as transport
                // failure so the pill/auto-reconnect logic engages.
                val syncOk =
                    withTimeoutOrNull(ARK_SYNC_TIMEOUT_MS.milliseconds) {
                        val reachable = runCatching { nativeCall(w) { w.reconnectServer() } }.isSuccess
                        if (reachable) runCatching { nativeCall(w) { w.sync() } }
                        reachable
                    } ?: false
                if (!syncOk) {
                    SecureLog.w(TAG, "Ark sync timed out or failed")
                }
                noteTransportResult(syncOk)
                // On-chain sync is explicit (board/transfer/exit); do not block
                // this refresh on a large Bark on-chain history.
                runCatching { w.tryClaimAllLightningReceives(wait = false) }
                runCatching { w.syncExits() }
                // Detect force-exited VTXOs on-chain too - sync() already runs
                // this, but only when the ASP is reachable, and a sweep must
                // still surface as exit work instead of staying "Spendable".
                runCatching { w.syncForceExitedVtxos() }
                runCatching { w.syncPendingBoards() }
            }
            // Auto-board only when opted in (default off). Explicit board uses boardOnchain*.
            if (
                attemptBoard &&
                _isConnected.value &&
                secureStorage.isArkAutoBoardEnabled()
            ) {
                runCatching { boardPendingOnchainFundsLocked(force = false) }
            }
            val balance = w.balance()
            val onchainBalance = runCatching { onchainWallet?.balance() }.getOrNull()
            val previousState = _arkState.value
            // Unsynced paints often read 0 from Bark on-chain before Esplora catches up.
            // Final on-chain buckets are resolved after depositChainDetails (Esplora bridge).
            val liveOnchainConfirmed = onchainBalance?.confirmedSats?.toLong() ?: 0L
            val liveOnchainPending = onchainBalance?.pendingSats?.toLong() ?: 0L
            val history = runCatching { w.history() }.getOrDefault(emptyList())
            // Keep the durable open-invoice marker aligned with Bark. It may lag
            // right after creation, so only clear an absent marker after a grace
            // period; a live pending receive always refreshes it.
            runCatching {
                val pendingReceives = w.pendingLightningReceives()
                val marker = secureStorage.getArkOpenLightningInvoice(walletId)
                val activeHash =
                    pendingReceives.firstOrNull()?.paymentHash?.takeIf { it.isNotBlank() }
                if (activeHash != null) {
                    secureStorage.setArkOpenLightningInvoice(walletId, activeHash)
                } else if (marker != null &&
                    System.currentTimeMillis() - marker.second > OPEN_INVOICE_MARKER_GRACE_MS
                ) {
                    secureStorage.clearArkOpenLightningInvoice(walletId)
                }
            }
            val vtxos = listLiveVtxos(w)
            val pendingBoards = runCatching { w.pendingBoards() }.getOrDefault(emptyList())
            val pendingBoardVtxos = runCatching { w.pendingBoardVtxos() }.getOrDefault(emptyList())
            val allVtxos =
                (vtxos + pendingBoardVtxos)
                    .distinctBy { it.id }
            val refreshList = runCatching { w.getVtxosToRefresh() }.getOrDefault(emptyList())
            val expiringSoonList =
                runCatching {
                    w.getExpiringVtxos(ArkWalletState.EXPIRING_SOON_THRESHOLD_BLOCKS.toUInt())
                }.getOrDefault(emptyList())
            // Exit-state errors must not erase the evidence that blocks destructive recovery.
            // Abort this hydration and retain the last complete wallet snapshot.
            exitStateUnknown = true
            val exitList = w.getExitVtxos()
            val claimableList = w.listClaimableExits()
            val pendingExits = w.hasPendingExits()
            exitStateUnknown = false
            val nextRefresh =
                runCatching {
                    w.getNextRequiredRefreshBlockheight()?.toInt()?.takeIf { it > 0 }
                }.getOrNull()
            val firstExpiring =
                runCatching {
                    w.getFirstExpiringVtxoBlockheight()?.toInt()?.takeIf { it > 0 }
                }.getOrNull()
            val tipHeight = resolveChainTipHeight()
            if (tipHeight != null) lastKnownChainTipHeight = tipHeight
            val fingerprint = runCatching { w.fingerprint() }.getOrNull()
            // Cross-wallet guard - the previous paint may belong to another wallet
            // (stale session paint mid-switch, or a prefs cache poisoned by an
            // earlier mixup). Bark fingerprints are seed-derived - a positive
            // mismatch proves foreign data, and a walletId mismatch means the
            // paint was retargeted mid-switch. Either way, none of its on-chain
            // or movement carryover may feed this wallet.
            val previousForeignFingerprint =
                !fingerprint.isNullOrBlank() &&
                    !previousState.fingerprint.isNullOrBlank() &&
                    !previousState.fingerprint.equals(fingerprint, ignoreCase = true)
            val previousForeign = previousState.walletId != walletId || previousForeignFingerprint
            if (previousForeignFingerprint) {
                // Proven foreign paint - its deposit addresses can never be ours
                // (different seed), so drop them from this wallet's remembered
                // history - otherwise Esplora keeps attributing their UTXOs here.
                // The live session re-derives and re-remembers its own below.
                val foreignAddresses =
                    previousState.onchainUtxos
                        .map { it.address.trim() }
                        .filter { it.isNotEmpty() }
                secureStorage.removeArkOnchainDepositAddresses(walletId, foreignAddresses)
            }
            // Null previous feeds zero carryover (amounts) and empty collections.
            val carryPrevious = if (previousForeign) null else previousState
            val labels = secureStorage.getAllArkMovementLabels(walletId)
            val destinations = secureStorage.getAllArkMovementDestinations(walletId)
            val linkedTxids = secureStorage.getAllArkMovementTxids(walletId)
            val mappedRefresh = refreshList.map { it.toArkVtxo() }
            val liveWeightsById = allVtxos.associate { it.id to it.exitTxWeightWu.toLong() }
            val previousWeightsById =
                ((carryPrevious?.vtxos.orEmpty()).associate { it.id to it.exitTxWeightWu } +
                    (carryPrevious?.exitVtxos.orEmpty()).associate { it.vtxoId to it.exitTxWeightWu })
            val exitIds = exitList.map { it.vtxoId } + claimableList.map { it.vtxoId }
            val previousExitIds =
                (
                    carryPrevious?.exitVtxos.orEmpty().map { it.vtxoId } +
                        carryPrevious?.claimableExitVtxos.orEmpty().map { it.vtxoId }
                ).toSet()
            val newCheckpointExitIds =
                ArkUnilateralExitPolicy.newExitIdsForCheckpoint(
                    liveExitIds = exitIds,
                    previouslyKnownExitIds = previousExitIds,
                    checkpointedExitIds = checkpointedExitIds + checkpointPendingExitIds,
                )
            if (newCheckpointExitIds.isNotEmpty()) {
                if (!secureStorage.isArkExitCheckpointRequired(walletId)) {
                    secureStorage.setArkExitCheckpointRequired(walletId, true)
                }
                checkpointPendingExitIds.addAll(newCheckpointExitIds)
            }
            val vtxoWeightsById =
                ArkUnilateralExitPolicy.mergeExitWeights(
                    liveWeightsById = liveWeightsById,
                    previousWeightsById = previousWeightsById,
                    exitIds = exitIds.distinct(),
                )
            val mappedExpiring =
                expiringSoonList
                    .map { it.toArkVtxo() }
                    .filter { soon -> mappedRefresh.none { it.id == soon.id } }
            // Expired-but-unswept - still live in Bark, still exitable per Bark
            // docs (cooperative refresh may also still accept them; exit is
            // guaranteed). Tracked separately so the UI can surface both paths
            // instead of hiding them behind NO_SPENDABLE.
            val exitTrackedIds =
                (exitList.map { it.vtxoId } + claimableList.map { it.vtxoId }).toSet()
            val mappedExpired =
                allVtxos
                    .map { it.toArkVtxo() }
                    .filter { vtxo ->
                        vtxo.id !in exitTrackedIds &&
                            ArkUnilateralExitPolicy.isExpired(vtxo.expiryHeight, tipHeight)
                    }
                    // Advance past used receive addresses before publishing state / receive UI.
            val address =
                resolveUnusedArkAddressLocked(w, walletId, forceNew = false)
                    ?: _arkState.value.currentAddress
                    ?: mintArkAddressLocked(w, walletId)?.address?.also { fresh ->
                        secureStorage.setArkReceiveAddress(walletId, fresh)
                    }
            val bitcoinDeposit =
                runCatching { resolveUnusedBitcoinDepositAddressLocked(forceNew = false) }.getOrNull()
            val arkInfo = runCatching { w.arkInfo() }.getOrNull()
            val requiredBoardConfirmations =
                arkInfo?.requiredBoardConfirmations?.toInt()?.takeIf { it >= 0 }
                    ?: _arkState.value.requiredBoardConfirmations?.takeIf { it >= 0 }
                    ?: DEFAULT_BOARD_CONFIRMATIONS
            val minBoardAmountSats =
                arkInfo?.minBoardAmountSats?.toLong()?.takeIf { it > 0L }
                    ?: _arkState.value.minBoardAmountSats?.takeIf { it > 0L }
            val maxVtxoAmountSats =
                arkInfo?.maxVtxoAmountSats?.toLong()?.takeIf { it > 0L }
                    ?: _arkState.value.maxVtxoAmountSats?.takeIf { it > 0L }
            val exitDeltaBlocks =
                arkInfo?.vtxoExitDelta?.toInt()?.takeIf { it > 0 }
                    ?: _arkState.value.exitDeltaBlocks?.takeIf { it > 0 }
            val roundIntervalSecs =
                arkInfo?.roundIntervalSecs?.toLong()?.takeIf { it > 0L }
                    ?: _arkState.value.roundIntervalSecs?.takeIf { it > 0L }
            // Live depth per in-progress board. The ASP waits on the board tx, not
            // the deposit tx, so this is the counter that decides "boarded".
            // A failed lookup stays null (unknown) instead of masquerading as 0.
            val pendingBoardDetails =
                pendingBoards.map { board ->
                    val txid = board.txid.trim().lowercase(Locale.US)
                    val confs =
                        if (txid.length == 64) {
                            fetchEsploraTransactionChecked(txid).fold(
                                onSuccess = { tx ->
                                    tx?.optJSONObject("status")
                                        ?.let { esploraConfirmationCount(it, tipHeight) }
                                        ?: 0
                                },
                                onFailure = { null },
                            )
                        } else {
                            null
                        }
                    if (confs != null && confs >= requiredBoardConfirmations) {
                        SecureLog.d(
                            TAG,
                            "Ark board $txid has $confs/$requiredBoardConfirmations confs but is still pending - registration retry",
                        )
                    } else if (BuildConfig.DEBUG) {
                        SecureLog.d(
                            TAG,
                            "Ark board $txid depth=$confs tip=$tipHeight required=$requiredBoardConfirmations",
                        )
                    }
                    github.aeonbtc.ibiswallet.data.model.ArkPendingBoard(
                        txid = txid,
                        vtxoId = board.vtxoId,
                        amountSats = board.amountSats.toLong(),
                        confirmations = confs,
                        requiredConfirmations = requiredBoardConfirmations,
                    )
                }
            val knownBoardTxids =
                (
                    pendingBoards.map { it.txid } +
                        history
                            .filter { movement ->
                                val kind =
                                    "${movement.subsystemName} ${movement.subsystemKind}"
                                        .lowercase(Locale.US)
                                kind.contains("board") && !kind.contains("offboard")
                            }
                            .flatMap { movement ->
                                parseMovementMetadata(movement.metadataJson).txids
                            }
                ).map { it.trim().lowercase() }
                    .filter { it.length == 64 }
                    .distinct()
            // Bridge Esplora-known inbound + preserve previous when Bark on-chain still 0.
            // Also preserve across sync=true (session wipe forces full resync every open).
            // After L1 recover of a stuck deposit, never re-inflate stale inbound paint -
            // including fee-pad leftover dust (session + prefs flag).
            val liveOnchainTotal = liveOnchainConfirmed + liveOnchainPending
            // /utxo already includes mempool. /txs fallback can resurrect spent boarded funding.
            val allowTxHistoryFallback = balance.pendingBoardSats.toLong() > 0L
            val recoveredOnchainTxids = recoveredOnchainTxidsLocked(walletId)
            val boardedOnchainTxids = boardedOnchainTxidsLocked(walletId, carryPrevious?.movements.orEmpty())
            val ignoredOnchainTxids = recoveredOnchainTxids + boardedOnchainTxids + knownBoardTxids
            // Destinations we sent to are not our deposit addresses. Older builds
            // remembered them as such, so an external offboard output could be
            // painted as an unboarded self-deposit; exclude them from every crawl.
            // Stored movement destinations cover the same refresh a send lands on
            // (its movement is stamped only at the end of this pass), while the
            // live receive address is never excluded - a self-transfer to it is
            // still our own deposit.
            val liveDepositAddress = bitcoinDeposit?.trim()?.lowercase(Locale.US)
            // Any address some movement says we received on is ours, even if a
            // stamp or an old build also recorded it as a send destination.
            val receivedOnchain =
                (carryPrevious?.movements.orEmpty() + _arkState.value.movements)
                    .flatMap { it.receivedOnAddresses }
                    .map { it.trim().lowercase(Locale.US) }
                    .filter { it.isNotEmpty() }
                    .toSet()
            val externalOnchain =
                (
                    externalOnchainAddresses(carryPrevious?.movements.orEmpty()) +
                        destinations.values
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .filter { looksLikeBitcoinAddress(it) }
                            .map { it.lowercase(Locale.US) }
                            .filter { it !in receivedOnchain }
                ).filterNot { it == liveDepositAddress }
                    .toSet()
            // Never carry previous on-chain paint that came from a counterparty
            // address - it would keep a phantom "unboarded" balance alive even
            // after the excluded address is no longer crawled.
            val (carriedConfirmed, carriedPending) =
                carriedOnchainPaint(carryPrevious, externalOnchain)
            val onchainExtraAddresses =
                (
                    listOfNotNull(bitcoinDeposit) +
                        carryPrevious?.onchainUtxos.orEmpty().map { it.address }
                ).map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            val liveListedOnchainUtxos =
                if (onchainWallet == null) {
                    emptyList()
                } else {
                    // Never block the state build on Esplora. Use the last
                    // off-lock snapshot and refresh it in the background.
                    scheduleOnchainUtxoRefresh(
                        walletId = walletId,
                        tipHeight = tipHeight,
                        extraAddresses = onchainExtraAddresses,
                        allowTxHistoryFallback = allowTxHistoryFallback,
                        excludeAddresses = externalOnchain,
                    )
                    currentOnchainUtxoSnapshot(walletId)
                        .filterNot { ignoredOnchainTxids.contains(it.txid.trim().lowercase()) }
                }
            val depositChainDetails =
                resolveArkDepositChainDetails(
                    walletId = walletId,
                    pendingBoards = pendingBoards,
                    fallbackAmountSats =
                        maxOf(
                            liveOnchainTotal,
                            carriedConfirmed + carriedPending,
                            balance.pendingBoardSats.toLong(),
                            liveListedOnchainUtxos.sumOf { it.amountSats.coerceAtLeast(0L) },
                        ),
                    tipHeight = tipHeight,
                    knownUtxos = liveListedOnchainUtxos,
                    excludeAddresses = externalOnchain,
                )
            // Leftover recover change lives on an unremembered Bark address, so Esplora never
            // lists it while Bark balance still counts it. With no fresh listed UTXO, that is
            // recover dust - keep suppress on even if the flag was already cleared.
            val recoverSuppressed =
                suppressStaleOnchainPaint ||
                    secureStorage.isArkOnchainRecoverSuppressed(walletId) ||
                    (
                        recoveredOnchainTxids.isNotEmpty() &&
                            liveListedOnchainUtxos.isEmpty()
                    )
            if (recoverSuppressed != suppressStaleOnchainPaint) {
                suppressStaleOnchainPaint = recoverSuppressed
            }
            val suppressActive = recoverSuppressed && liveListedOnchainUtxos.isEmpty()
            if (recoverSuppressed && liveListedOnchainUtxos.isNotEmpty()) {
                // A new unspent deposit (not a recovered funding / leftover change tx) resumes paint.
                markOnchainRecoverSuppressedLocked(walletId, suppressed = false)
            }
            val listedOnchainUtxos =
                if (suppressActive || onchainWallet == null) {
                    emptyList()
                } else {
                    liveListedOnchainUtxos
                }
            // Prefer sum of unspent deposit UTXOs (self-fund / multi-deposit) over a single
            // chainDetails pick when listing Esplora UTXOs. Include 0-conf.
            val utxoConfirmedSats =
                listedOnchainUtxos.filter { it.isConfirmed }.sumOf { it.amountSats.coerceAtLeast(0L) }
            val utxoPendingSats =
                listedOnchainUtxos.filter { !it.isConfirmed }.sumOf { it.amountSats.coerceAtLeast(0L) }
            val utxoTotalSats = utxoConfirmedSats + utxoPendingSats
            // Bark may see mempool deposits before Esplora /utxo indexes them - still paint.
            val barkPendingOnly =
                liveOnchainPending.coerceAtLeast(0L).takeIf {
                    it > 0L && utxoTotalSats <= 0L && (depositChainDetails?.amountSats ?: 0L) <= 0L
                } ?: 0L
            val onchainUtxos =
                when {
                    listedOnchainUtxos.isNotEmpty() -> listedOnchainUtxos
                    barkPendingOnly > 0L ->
                        listOf(
                            ArkOnchainUtxo(
                                txid = "",
                                vout = 0,
                                amountSats = barkPendingOnly,
                                confirmations = 0,
                                address =
                                    bitcoinDeposit
                                        ?: depositChainDetails?.address.orEmpty(),
                                isConfirmed = false,
                            ),
                        )
                    depositChainDetails != null &&
                        depositChainDetails.amountSats > 0L &&
                        depositChainDetails.fundingConfirmations <= 0 &&
                        depositChainDetails.boardTxid.isNullOrBlank() ->
                        listOf(
                            ArkOnchainUtxo(
                                txid = depositChainDetails.fundingTxid,
                                vout = depositChainDetails.fundingVout,
                                amountSats = depositChainDetails.amountSats,
                                confirmations = 0,
                                address = depositChainDetails.address,
                                isConfirmed = false,
                            ),
                        )
                    else -> listedOnchainUtxos
                }
            val esploraAmountForBuckets =
                when {
                    utxoTotalSats > 0L -> utxoTotalSats
                    barkPendingOnly > 0L -> barkPendingOnly
                    depositChainDetails?.boardTxid.isNullOrBlank() ->
                        depositChainDetails?.amountSats ?: 0L
                    else -> 0L
                }
            val esploraConfsForBuckets =
                when {
                    utxoConfirmedSats > 0L ->
                        listedOnchainUtxos.filter { it.isConfirmed }.maxOfOrNull { it.confirmations }
                            ?: 1
                    utxoPendingSats > 0L || barkPendingOnly > 0L -> 0
                    depositChainDetails != null && depositChainDetails.fundingConfirmations <= 0 -> 0
                    else -> depositChainDetails?.fundingConfirmations
                }
            val onchainBuckets =
                if (suppressActive) {
                    ArkDepositPolicy.OnchainBuckets(confirmedSats = 0L, pendingSats = 0L)
                } else {
                    ArkDepositPolicy.resolveOnchainBuckets(
                        liveConfirmedSats = liveOnchainConfirmed,
                        livePendingSats = liveOnchainPending,
                        previousConfirmedSats = carriedConfirmed,
                        previousPendingSats = carriedPending,
                        pendingBoardSats = balance.pendingBoardSats.toLong(),
                        esploraAmountSats = esploraAmountForBuckets,
                        esploraFundingConfirmations = esploraConfsForBuckets,
                        onchainWalletPresent = onchainWallet != null,
                        preservePreviousWhenLiveZero = !recoverSuppressed,
                    spendableSats =
                        maxOf(
                            balance.spendableSats.toLong(),
                            allVtxos
                                .filter { it.state is VtxoState.Spendable }
                                .sumOf { it.amountSats.toLong().coerceAtLeast(0L) },
                        ),
                    )
                }
            // Keep mempool (0-conf) deposits visible even when Bark live total > 0 but lagging.
            val resolvedOnchainConfirmed =
                maxOf(onchainBuckets.confirmedSats, utxoConfirmedSats)
            val resolvedOnchainPending =
                maxOf(
                    onchainBuckets.pendingSats,
                    utxoPendingSats,
                    barkPendingOnly,
                    liveOnchainPending.coerceAtLeast(0L),
                )
            if (
                onchainWallet != null &&
                    (liveOnchainConfirmed + liveOnchainPending) <= 0L &&
                    onchainBuckets.totalSats > 0L
            ) {
                SecureLog.d(
                    TAG,
                    "Ark on-chain paint bridge - bark=0 esplora/prev=${onchainBuckets.totalSats} " +
                        "pendingBoard=${balance.pendingBoardSats} confs=" +
                        "${depositChainDetails?.fundingConfirmations}/${depositChainDetails?.boardConfirmations}",
                )
            }
            // Keep open Receive UI warm without waiting for a separate receive() call.
            primeReceiveStateIfNeededLocked(
                arkAddress = address,
                bitcoinAddress = bitcoinDeposit,
            )
            val fundingTxids =
                secureStorage.getArkFundingTxids(walletId).map { it.lowercase() }
            // Recover deposit/board pairings for completed manual boards (the
            // pending-board record is gone once it registers). Runs once per board.
            archiveManualBoardFundings(walletId, history, fundingTxids)
            // Pairings tied to a recorded Swap funding txid are bogus (a
            // single-tx board's parent UTXO archived as a deposit) - never
            // annotate/board-title from them, so stored copies self-heal.
            val recordedFundingSet = fundingTxids.toSet()
            val boardFundingsByBoard =
                secureStorage
                    .getArkBoardFundings(walletId)
                    .filter { funding ->
                        funding.boardTxid.lowercase(Locale.US) !in recordedFundingSet &&
                            funding.fundingTxid.lowercase(Locale.US) !in recordedFundingSet
                    }.associateBy { it.boardTxid }
            reconcilePendingClaimLocked(walletId)
            val claimHistory = secureStorage.getArkExitClaimHistory(walletId)
            val movements =
                history
                    .map {
                        annotateManualBoardMovement(
                            movement =
                                it.toArkMovement(
                                    label = labels[it.id.toString()],
                                    storedDestination = destinations[it.id.toString()],
                                    storedTxid = linkedTxids[it.id.toString()],
                                ),
                            metadataJson = it.metadataJson,
                            fundingsByBoard = boardFundingsByBoard,
                        )
                    }
                    .let { mapped ->
                        val claimMovements =
                            claimHistory.map { claim ->
                                val confirmed =
                                    claim.vtxoIds.isNotEmpty() &&
                                        claim.vtxoIds.all { vtxoId ->
                                            runCatching {
                                                w.getExitStatus(
                                                    vtxoId = vtxoId,
                                                    includeHistory = false,
                                                    includeTransactions = false,
                                                 )?.state?.let { state ->
                                                     state is ExitState.Claimed && state.txid == claim.txid
                                                 } == true
                                            }.getOrDefault(false)
                                        }
                                exitClaimToArkMovement(claim, confirmed)
                            }
                        val transactionHistory =
                            mapped.filterNot(::isArkExitBookkeepingMovement) +
                                claimMovements
                        val pendingBoardTxids =
                            pendingBoards
                                .mapNotNull { board ->
                                    board.txid.trim().lowercase().takeIf { it.length == 64 }
                                }
                        val knownTxids = (pendingBoardTxids + fundingTxids).distinct()
                        val withFunding =
                            if (knownTxids.isEmpty()) {
                                transactionHistory
                            } else {
                                transactionHistory.map { injectFundingTxid(it, knownTxids) }
                            }
                        val withRecovered =
                            withFunding + recoveredOnchainDepositsToMovements(walletId)
                        val withPendingDeposit =
                            addPendingOnchainDepositMovement(
                                walletId = walletId,
                                movements = withRecovered,
                                previousMovements = carryPrevious?.movements.orEmpty(),
                                confirmedSats = resolvedOnchainConfirmed,
                                pendingSats = resolvedOnchainPending,
                                pendingBoardSats = balance.pendingBoardSats.toLong(),
                                pendingBoards = pendingBoards,
                                // Prefer stable cached deposit address; never invent a rotated one
                                // solely for the synthetic history row.
                                depositAddress =
                                    carryPrevious?.movements
                                        ?.firstOrNull {
                                            ArkDepositPolicy.isSyntheticPendingOnchainDeposit(it)
                                        }
                                        ?.receivedOnAddresses
                                        ?.firstOrNull()
                                        ?.takeIf { it.isNotBlank() }
                                        ?: secureStorage.getArkOnchainDepositAddress(walletId)
                                        ?: onchainUtxos.firstOrNull()?.address
                                        ?: bitcoinDeposit,
                                fundingTxids = fundingTxids,
                                chainDetails = depositChainDetails,
                                onchainUtxos = onchainUtxos,
                                requiredBoardConfirmations = requiredBoardConfirmations,
                            )
                        // Fresh session - Bark history() is often empty after mailbox VTXO
                        // recovery - never clobber SecureStorage-painted movements with [].
                        // The journal also guards id-space resets - Bark movement ids are
                        // per-DB row ids, so any session recreation restarts them.
                        val journaledMovements =
                            filterFailedSendPhantoms(
                                walletId,
                                secureStorage.getArkMovementJournal(walletId),
                            )
                        val previousMovements =
                            filterFailedSendPhantoms(
                                walletId,
                                (carryPrevious?.movements.orEmpty() + journaledMovements)
                                    .distinctBy { ArkDepositPolicy.movementUnionKey(it) },
                            )
                        val liveWithoutGhosts =
                            filterFailedSendPhantoms(walletId, withPendingDeposit)
                        val liveWithManualBoards =
                            addManualBoardFundingRows(walletId, liveWithoutGhosts)
                        val mergedHistory =
                            filterFailedSendPhantoms(
                                walletId,
                                ArkDepositPolicy.mergePreservedMovements(
                                    live = liveWithManualBoards,
                                    previous = previousMovements,
                                ),
                            )
                        filterHiddenArkMovements(
                            walletId,
                            attachPendingSendDestinationToList(walletId, mergedHistory),
                        )
                    }
            // Journal painted history so rows survive session-DB recreation and
            // restarts where Bark returns newest-only/empty history.
            persistMovementJournal(walletId, movements)
            // A failed send's Bark ghost must never survive in the journal even if
            // it was journaled before the tombstone existed.
            runCatching {
                val journal = secureStorage.getArkMovementJournal(walletId)
                if (journal.isNotEmpty()) {
                    val filtered = filterFailedSendPhantoms(walletId, journal)
                    if (filtered.size != journal.size) {
                        secureStorage.saveArkMovementJournal(walletId, filtered)
                    }
                }
            }
            // Persist proven-used addresses, then rotate current receive past them.
            rememberUsedAddressesFromMovements(walletId, movements)
            val unusedAfterHistory =
                ensureReceiveAddressUnusedLocked(
                    w = w,
                    walletId = walletId,
                    movements = movements,
                    preferredArk = address,
                )
            val unusedBitcoinAfterHistory =
                bitcoinDeposit
                    ?.takeIf { !isAddressUsed(it, movements = movements, walletId = walletId) }
                    ?: runCatching {
                        resolveUnusedBitcoinDepositAddressLocked(forceNew = bitcoinDeposit != null)
                    }.getOrNull()
            primeReceiveStateIfNeededLocked(
                arkAddress = unusedAfterHistory ?: address,
                bitcoinAddress = unusedBitcoinAfterHistory,
            )
            val wasAspHydrated = aspHydratedWalletId == walletId
            relockActiveExitsLocked(w)
            // Drop refresh tracking once the round is gone or submitted VTXO ids were replaced.
            reconcileTrackedRefreshLocked(w, allVtxos.map { it.id })
            // Exits the mailbox scan saw but this session cannot find live,
            // progressing, or claimed - surface instead of silently dropping.
            val unrecoveredExitIds =
                run {
                    val liveExitIds =
                        (exitList.map { it.vtxoId } + claimableList.map { it.vtxoId }).toSet()
                    if (lastMailboxExitedIds.isEmpty()) {
                        emptyList()
                    } else {
                        val claimedExitIds = claimHistory.flatMap { it.vtxoIds }.toSet()
                        lastMailboxExitedIds.filter { it !in liveExitIds && it !in claimedExitIds }
                    }
                }
            _arkState.value =
                ArkWalletState(
                    walletId = walletId,
                    isInitialized = true,
                    isSyncing = isSyncSpinnerHeld(),
                    isConnected = _isConnected.value,
                    isConnecting = false,
                    fingerprint = fingerprint,
                    spendableSats = balance.spendableSats.toLong(),
                    // bark 0.8.0 - these sats live outside spendableSats; keep them in the
                    // header total and out of "available" (they cannot be sent out-of-round).
                    needsRefreshSats = balance.needsRefreshSats.toLong(),
                    pendingArkoorSendSats = balance.pendingArkoorSendSats.toLong(),
                    pendingOffboardSats = balance.pendingOffboardSats.toLong(),
                    pendingInRoundSats = balance.pendingInRoundSats.toLong(),
                    pendingBoardSats = balance.pendingBoardSats.toLong(),
                    pendingExitSats = balance.pendingExitSats.toLong(),
                    pendingLightningSendSats = balance.pendingLightningSendSats.toLong(),
                    claimableLightningReceiveSats = balance.claimableLightningReceiveSats.toLong(),
                    onchainConfirmedSats = resolvedOnchainConfirmed,
                    onchainPendingSats = resolvedOnchainPending,
                    onchainUtxos = onchainUtxos,
                    movements = movements,
                    vtxos = allVtxos.map { it.toArkVtxo() },
                    vtxosToRefresh = mappedRefresh,
                    expiringSoonVtxos = mappedExpiring,
                    expiredVtxos = mappedExpired,
                     exitVtxos =
                         exitList
                             .map { it.toArkExitVtxo(vtxoWeightsById) }
                             .filter { !ArkBarkMappers.isTerminalExitLabel(it.state) },
                     claimableExitVtxos = claimableList.map { it.toArkExitVtxo(vtxoWeightsById) },
                     hasPendingExits =
                         ArkUnilateralExitPolicy.computeHasPendingExits(
                             barkHasPending = pendingExits,
                             exitStates = exitList.map { ArkBarkMappers.exitStateLabel(it.state) },
                         ),
                      onchainWalletOpen = onchainWallet != null,
                      exitFeeRateSatPerVb = lastExitFeeRateSatPerVb,
                      // Clear a stale banner once manual refresh fixed the due list.
                      autoRefreshNeedsAttention =
                          lastAutoRefreshFailed &&
                               (mappedRefresh.isNotEmpty() || mappedExpiring.isNotEmpty() ||
                                   (nextRefresh != null && tipHeight != null && nextRefresh - tipHeight <=
                                       ArkWalletState.EXPIRING_SOON_THRESHOLD_BLOCKS)),
                    nextRefreshHeight = nextRefresh,
                    firstExpiringHeight = firstExpiring,
                    chainTipHeight = tipHeight,
                    isAutoRefreshing = _arkState.value.isAutoRefreshing,
                    pendingRefreshVtxoIds = trackedRefreshVtxoIds,
                    pendingRefreshScheduledHeight = trackedRefreshScheduledHeight,
                    pendingRefreshUntargetedRound = refreshParticipations.values.any { it.vtxoIds.isEmpty() },
                    pendingBoardVtxoIds = pendingBoardVtxos.map { it.id },
                    pendingBoards = pendingBoardDetails,
                    activeEsploraUrl = activeEsploraUrl(),
                    currentAddress = unusedAfterHistory ?: address,
                    serverAddress = secureStorage.getArkServerAddress(),
                    lastSyncTimestamp = System.currentTimeMillis(),
                    aspHydrated = wasAspHydrated,
                    minBoardAmountSats = minBoardAmountSats,
                    maxVtxoAmountSats = maxVtxoAmountSats,
                    requiredBoardConfirmations = requiredBoardConfirmations,
                    exitDeltaBlocks = exitDeltaBlocks,
                    roundIntervalSecs = roundIntervalSecs,
                    unrecoveredExitIds = unrecoveredExitIds,
                    pendingClaimPresent = secureStorage.getArkPendingClaim(walletId) != null,
                )
            // Never persist empty movements over a non-empty cache.
            // Fresh mailbox sessions often return empty history() - that must not
            // clobber SecureStorage-painted movements, even for a drained (0 + empty
            // vtxos) wallet where balance already proves the drain.
            val stateToCache = _arkState.value
            val priorCache = secureStorage.getArkWalletStateCache(walletId)
            val priorMovements = priorCache?.movements.orEmpty()
            val cacheSafe =
                if (stateToCache.movements.isEmpty() && priorMovements.isNotEmpty()) {
                    stateToCache.copy(movements = priorMovements)
                } else {
                    stateToCache
                }
            if (cacheSafe.movements !== stateToCache.movements) {
                _arkState.value = cacheSafe
            }
            secureStorage.saveArkWalletStateCache(walletId, cacheSafe)
            checkLightningReceivePaidLocked()
            // Keep open receive UI on the unused address after a payment lands.
            advanceOpenReceiveIfAddressUsedLocked()
            val now = System.currentTimeMillis()
             if (mappedRefresh.isNotEmpty() &&
                 (!previousNeedsRefresh || now - lastNeedsRefreshEmitMs > REFRESH_SIGNAL_COOLDOWN_MS)
             ) {
                lastNeedsRefreshEmitMs = now
                _events.tryEmit(
                    ArkEvent.NeedsRefresh(
                        vtxoCount = mappedRefresh.size,
                        nextRefreshHeight = nextRefresh,
                        autoStarted = false,
                    ),
                )
            }
            val soonState = _arkState.value
            if (soonState.refreshSoon &&
                (!previousRefreshSoon || now - lastRefreshSoonEmitMs > REFRESH_SIGNAL_COOLDOWN_MS)
            ) {
                lastRefreshSoonEmitMs = now
                _events.tryEmit(
                    ArkEvent.RefreshSoon(
                        vtxoCount =
                            maxOf(
                                soonState.expiringSoonVtxos.size,
                                if (soonState.blocksUntilRequiredRefresh != null) 1 else 0,
                            ),
                        blocksRemaining = soonState.blocksUntilRequiredRefresh,
                    ),
                )
            }
            maybeScheduleAutoRefreshLocked()
            val refreshed = _arkState.value
            if (refreshed.isInitialized &&
                refreshed.error == null &&
                secureStorage.isArkAutoDbBackupEnabled() &&
                secureStorage.getArkAutoDbBackupFolderUri() != null
            ) {
                scheduleAutoDbBackup(
                    walletId = walletId,
                    fingerprint = arkStateBackupFingerprint(refreshed),
                )
            }
            publishMailboxRescanBlockedLocked()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A throw before the hydrate relock must not leave exiting VTXOs
            // unlocked for refresh to spend - best-effort relock here.
            runCatching { wallet?.let { relockActiveExitsLocked(it) } }
            _arkState.value =
                _arkState.value.copy(
                    isSyncing = isSyncSpinnerHeld(),
                    error = publicError(e),
                )
            publishMailboxRescanBlockedLocked()
            if (isSessionDbError(e)) {
                val id = _loadedWalletId.value.orEmpty().ifBlank { _arkState.value.walletId.orEmpty() }
                if (id.isNotBlank()) scheduleSessionDbReopen(id)
            }
        }
    }

    /**
     * Clear in-memory Ark session state.
     * @param disposeHandles when true, close Bark handles under the lock (slow). When false,
     *   returns the handles so the caller can dispose them outside the mutex (faster wallet switch).
     * @param persistCache when false, skip writing live balances/history to SecureStorage
     *   (required for DB import so pre-import ghosts cannot reappear).
     */
    private suspend fun unloadLocked(
        disposeHandles: Boolean = true,
        persistCache: Boolean = true,
        backgroundBusy: Boolean = false,
    ): Pair<Wallet?, OnchainWallet?>? {
        refreshParticipations.clear()
        trackedRefreshRoundId = null
        trackedRefreshScheduledHeight = null
        trackedRefreshVtxoIds = emptyList()
        // Wallet state is wiped below; no need to publishPendingRefresh here.
        _mailboxRescanBlocked.value = false
        _lastMailboxRescan.value = null
        cancelDatadirLockReopen()
        cancelSessionDbReopen()
        datadirLockReopenAttempts = 0
        sessionDbReopenAttempts = 0
        pendingForcedSessionReopen = false
        val nativeBusy = backgroundBusy || exitOperationMutex.isLocked ||
            (wallet?.let { nativeBusy(it) } == true)
        lastNeedsRefreshEmitMs = 0L
        lastRefreshSoonEmitMs = 0L
        lastAutoRefreshAttemptMs = 0L
        lastAutoRefreshFailed = false
        lastExitFeeRateSatPerVb = 0L
        lastMailboxExitedIds = emptyList()
        // Job handles are detached + joined outside [mutex] before this runs
        // (see detachBackgroundJobsLocked/joinDetachedJobs) - only clear paint.
        _emergencyExitFeeQuote.value = null
        _remainingExitTransactions.value = null
        presignExitJob?.cancel()
        presignExitJob = null
        _presignedExitPlan.value = null
        lastKnownChainTipHeight = null
        lastEsploraTipHeight = null
        lastEsploraTipFetchMs = 0L
        probedManualBoardTxids.clear()
        lastAutoDbBackupFingerprint = null
        onchainRevealCatchUpDone = false
        recoverOnchainReopenAttempted = false
        onchainScanIncomplete = false
        blindBoardAttempts = 0
        val current = wallet
        val currentOnchain = onchainWallet
        wallet = null
        onchainWallet = null
        aspHydratedWalletId = null
        // No session exists past this point, so it cannot be "retiring". Leaving
        // the flag set after a plain unload made every later user action (Send,
        // refresh, receive) fail the withArkContext invariant and crash the app.
        sessionRetiring = false
        // Keep the durable session dir for fast reopen; wipe only on deleteWalletData / full wipe.
        detachSessionDataDirLocked()
        val unloadedWalletId = _loadedWalletId.value
        // beginConnecting may already have painted the *next* wallet's cache; don't clobber it.
        val displayWalletId = _arkState.value.walletId
        val switchedAway =
            !unloadedWalletId.isNullOrBlank() &&
                !displayWalletId.isNullOrBlank() &&
                unloadedWalletId != displayWalletId
        val walletIdForCache = unloadedWalletId ?: displayWalletId
        val parkNative =
            nativeBusy && current != null
        if (parkNative) {
            // Single-slot park - dispose any previous leftover first so repeated
            // busy unloads cannot leak a daemon + datadir lock.
            val stale = unattachedBarkHandles
            if (stale != null && stale.wallet !== current) {
                unattachedBarkHandles = null
                eventScope.launch {
                    nativeHandleMutex.withLock { disposeOpenedArkWalletLocked(stale) }
                    stopEsploraRelays()
                }
            }
            unattachedBarkHandles = OpenedArkWallet(current, currentOnchain)
            // No follow-up open is guaranteed (user may have left Ark entirely):
            // reap the parked daemon instead of leaving the wallet alive.
            scheduleParkedHandlesReap()
        } else if (disposeHandles) {
            disposeBarkHandles(current, currentOnchain)
            stopEsploraRelays()
            flushPendingSessionDirDeletes()
        }
        unloadedWalletId?.let { verifiedReceiveWallets.remove(it) }
        _loadedWalletId.value = null
        _isConnected.value = false
        forceStopSyncSpinner()
        // Keep isConnecting when UI already retargeted to another wallet mid-switch.
        if (!switchedAway) {
            _isConnecting.value = false
        }
        _sendState.value = ArkSendState.Idle
        _receiveState.value = ArkReceiveState.Idle
        _transferState.value = ArkTransferState.Idle
        _lifecycleState.value = ArkLifecycleState.Idle
        clearPreparedSendStateLocked()
        clearPendingSendLink()
        sendInFlight.set(false)
        if (switchedAway) {
            // Display already retargeted via beginConnecting - leave next-wallet paint alone.
        } else if (walletIdForCache.isNullOrBlank()) {
            _arkState.value = ArkWalletState(isInitialized = true, aspHydrated = false)
            _arkMovementLabels.value = emptyMap()
            _arkAddressLabels.value = emptyMap()
        } else {
            applyDisconnectedArkStateLocked(walletIdForCache, persistCache = persistCache)
        }
        return if (disposeHandles || parkNative) null else (current to currentOnchain)
    }

    /**
     * Opt-in **auto delegated** refresh - only when the settings toggle is on, wallet is live,
     * Bark lists due VTXOs, and the fee estimate is under [AUTO_REFRESH_MAX_FEE_SATS].
     * Always uses [runDelegatedRefreshWithFallbackLocked] (delegated first).
     * Not a closed-wallet / OS background job - live Ark session only.
     *
     * Triggered from [refreshStateLocked] after each successful state rebuild (heartbeat,
     * notifications, manual refresh, opt-in toggle). Cooldown applies only after a real
     * refresh attempt starts - fee-cap skips do not burn the cooldown window.
     */
    private fun autoRefreshCooldownMs(): Long =
        if (lastAutoRefreshFailed) AUTO_REFRESH_FAILURE_RETRY_MS else AUTO_REFRESH_COOLDOWN_MS

    private fun maybeScheduleAutoRefreshLocked() {
        if (!secureStorage.isArkAutoDelegatedRefreshEnabled() || sessionRetiring) return
        if (!_isConnected.value || wallet == null) return
        if (refreshParticipations.values.any { it.vtxoIds.isEmpty() || it.roundId == null }) return
        if (_arkState.value.isAutoRefreshing) return
        if (autoRefreshJob?.isActive == true) return
        if (!ArkRefreshPolicy.shouldRunAutoRefresh(_arkState.value.needsRefresh, _arkState.value.refreshSoon)) return
        val now = System.currentTimeMillis()
        if (now - lastAutoRefreshAttemptMs < autoRefreshCooldownMs()) return
        val plannedWallet = wallet ?: return
        autoRefreshJob =
            eventScope.launch {
                try {
                nativeCall(plannedWallet) {
                data class AutoPlan(
                    val wallet: Wallet,
                    val targets: List<String>,
                    val scheduledHeight: Int?,
                    val fee: Long,
                    val operationId: String,
                )
                val plan =
                    mutex.withLock {
                        if (!secureStorage.isArkAutoDelegatedRefreshEnabled()) return@withLock null
                        val w = wallet
                        if (w == null || w !== plannedWallet || !_isConnected.value) return@withLock null
                        if (_arkState.value.isAutoRefreshing) return@withLock null
                        if (!ArkRefreshPolicy.shouldRunAutoRefresh(
                                _arkState.value.needsRefresh,
                                _arkState.value.refreshSoon,
                            )
                        ) {
                            return@withLock null
                        }
                        val lockedNow = System.currentTimeMillis()
                        if (lockedNow - lastAutoRefreshAttemptMs < autoRefreshCooldownMs()) {
                            return@withLock null
                        }
                        Triple(w, lockedNow, _arkState.value)
                    } ?: return@nativeCall
                val w = plan.first
                val lockedNow = plan.second
                val snap = plan.third
                val due = nativeCall(w) { w.getVtxosToRefresh().map { it.toArkVtxo() } }
                val allVtxos =
                    if (due.isEmpty()) {
                        nativeCall(w) { w.vtxos() }
                            .map { it.toArkVtxo() }
                            .filter { ArkBarkMappers.isSpendableLabel(it.state) }
                    } else {
                        emptyList()
                    }
                val firstExpiry = snap.firstExpiringHeight
                val targetVtxos = ArkRefreshPolicy.autoRefreshTargets(due, allVtxos, firstExpiry)
                    .filterNot { it.id in pendingRefreshVtxoIdsSnapshot() }
                val targets = targetVtxos.map { it.id }
                if (targets.isEmpty()) return@nativeCall
                val tip = resolveChainTipHeight()
                val scheduledHeight = if (due.isNotEmpty()) null else
                    ArkRefreshPolicy.scheduledHeight(
                        snap.nextRefreshHeight,
                        firstExpiry,
                        tip,
                        targetVtxos,
                    )
                val fee =
                    if (scheduledHeight != null) {
                        estimateScheduledRefreshFeeLocked(w, targetVtxos, scheduledHeight)
                    } else {
                        runCatching { nativeCall(w) { w.estimateRefreshFee(targets).feeSats.toLong() } }.getOrNull()
                    }
                val committed =
                    mutex.withLock {
                        if (wallet !== w || !_isConnected.value || sessionRetiring ||
                            !secureStorage.isArkAutoDelegatedRefreshEnabled() ||
                            targets.any { it in pendingRefreshVtxoIdsSnapshot() }
                        ) return@withLock null
                        val dailyRemaining = autoRefreshDailyRemainingLocked()
                        val skipFee =
                            ArkRefreshPolicy.shouldSkipAutoRefreshForFee(
                                feeSats = fee,
                                needsRefresh = _arkState.value.needsRefresh,
                                maxFeeSats = AUTO_REFRESH_MAX_FEE_SATS,
                                dailyRemainingSats = dailyRemaining,
                            )
                        if (skipFee) {
                            lastAutoRefreshFailed = true
                            _arkState.value =
                                _arkState.value.copy(autoRefreshNeedsAttention = true)
                            val emitNow = System.currentTimeMillis()
                            if (emitNow - lastNeedsRefreshEmitMs > REFRESH_SIGNAL_COOLDOWN_MS) {
                                lastNeedsRefreshEmitMs = emitNow
                                _events.tryEmit(
                                    ArkEvent.NeedsRefresh(
                                        vtxoCount = targets.size,
                                        nextRefreshHeight = _arkState.value.nextRefreshHeight,
                                        autoStarted = false,
                                    ),
                                )
                            }
                            return@withLock null
                        }
                        lastAutoRefreshAttemptMs = lockedNow
                        // Reserve before submission - acceptance with a lost response
                        // must not reset the daily fee allowance after a restart.
                        recordAutoRefreshFeeLocked(checkNotNull(fee))
                        lastAutoRefreshFailed = false
                        _arkState.value =
                            _arkState.value.copy(
                                isAutoRefreshing = true,
                                autoRefreshNeedsAttention = false,
                            )
                        AutoPlan(w, targets, scheduledHeight, fee,
                            beginRefreshLocked(targets, scheduledHeight, true))
                    } ?: return@nativeCall
                _events.tryEmit(
                    ArkEvent.NeedsRefresh(
                        vtxoCount = committed.targets.size,
                        nextRefreshHeight = _arkState.value.nextRefreshHeight,
                        autoStarted = true,
                    ),
                )
                var shouldReschedule = false
                try {
                    val result =
                        runDelegatedRefreshWithFallbackLocked(
                            wallet = committed.wallet,
                            vtxoIds = committed.targets,
                            preferDelegated = true,
                            // Auto is fee-capped delegated-only. A null result means no
                            // supplied VTXO needed refreshing; it never triggers a second
                            // submission.
                            scheduledHeight = committed.scheduledHeight,
                        )
                    mutex.withLock {
                        if (wallet !== committed.wallet) return@withLock
                        if (result.delegated) {
                            submittedRefreshLocked(committed.operationId, result)
                            refreshStateLocked(sync = false, attemptBoard = false)
                        } else {
                            // Null from Bark means no supplied VTXO needed refreshing:
                            // drop the reservation so auto refresh is not wedged forever
                            // by a roundId-null participation.
                            refreshParticipations.remove(committed.operationId)
                            saveRefreshParticipationsLocked()
                            refreshStateLocked(sync = true, attemptBoard = false)
                        }
                        lastAutoRefreshFailed = false
                        _arkState.value =
                            _arkState.value.copy(autoRefreshNeedsAttention = false)
                    }
                    if (result.delegated) {
                        _events.tryEmit(
                            ArkEvent.RefreshSubmitted(
                                automatic = true,
                                scheduledHeight = result.scheduledHeight,
                                vtxoCount = committed.targets.size,
                            ),
                        )
                    } else {
                        _events.tryEmit(
                            ArkEvent.RefreshCompleted(
                                detail = result.detail,
                                automatic = true,
                                delegated = false,
                            ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                        val msg = publicError(e)
                        val definitive =
                            e is DefinitiveRefreshException || ArkRefreshFailurePolicy.isDefinitive(msg)
                        mutex.withLock {
                        lastAutoRefreshFailed = true
                        if (wallet === committed.wallet) {
                            if (definitive) {
                                refreshParticipations.remove(committed.operationId)
                                saveRefreshParticipationsLocked()
                            }
                            _arkState.value =
                                _arkState.value.copy(autoRefreshNeedsAttention = true)
                        }
                    }
                    _events.tryEmit(
                        ArkEvent.RefreshFailed(
                            message = msg,
                            automatic = true,
                            delegated = true,
                        ),
                    )
                } finally {
                    mutex.withLock {
                        if (wallet === committed.wallet) {
                            _arkState.value = _arkState.value.copy(isAutoRefreshing = false)
                        }
                        shouldReschedule =
                            secureStorage.isArkAutoDelegatedRefreshEnabled() &&
                                _isConnected.value &&
                                trackedRefreshRoundId == null &&
                                ArkRefreshPolicy.shouldRunAutoRefresh(
                                    _arkState.value.needsRefresh,
                                    _arkState.value.refreshSoon,
                                )
                    }
                    if (shouldReschedule) {
                        mutex.withLock { maybeScheduleAutoRefreshLocked() }
                    }
                }
                }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    mutex.withLock {
                        if (wallet === plannedWallet) {
                            lastAutoRefreshFailed = true
                            lastAutoRefreshAttemptMs = System.currentTimeMillis()
                            _arkState.value = _arkState.value.copy(
                                isAutoRefreshing = false,
                                autoRefreshNeedsAttention = true,
                            )
                        }
                    }
                    _events.tryEmit(ArkEvent.RefreshFailed(publicError(e), automatic = true, delegated = true))
                }
            }
    }

    /**
     * Best chain tip for confirmation depth and refresh scheduling.
     *
     * Confirmation counts are derived from Esplora tx status, so the tip must come
     * from that same chain view. Bark's BDK on-chain tip only advances on its own
     * on-chain sync and can lag several blocks behind Esplora, which made deposits
     * and board txs read 0/1 confirmations while the network was many blocks deep.
     * Take the higher of the two live views; fall back to the last known value.
     */
    private suspend fun resolveChainTipHeight(): Int? {
        val now = System.currentTimeMillis()
        if (lastKnownChainTipHeight != null && now - lastTipFetchMs < TIP_CACHE_MS) {
            return lastKnownChainTipHeight
        }
        val fromEsplora = fetchEsploraTipHeight()
        val fromOnchain =
            runCatching {
                onchainWallet?.tipHeight()?.toInt()?.takeIf { it > 0 }
            }.getOrNull()
        val best =
            maxOf(fromEsplora ?: 0, fromOnchain ?: 0)
                .takeIf { it > 0 }
                ?: lastKnownChainTipHeight
        if (best != null) {
            lastKnownChainTipHeight = best
            lastTipFetchMs = now
        }
        return best
    }

    /** Best-effort Bitcoin tip from configured Esplora (short-lived cache). */
    private fun fetchEsploraTipHeight(): Int? {
        val now = System.currentTimeMillis()
        if (lastEsploraTipHeight != null && now - lastEsploraTipFetchMs < ESPLORA_TIP_CACHE_MS) {
            return lastEsploraTipHeight
        }
        // Same base as fetchEsploraJson - onion goes through EsploraTorRelay when running.
        val base = activeEsploraHttpBase()
        if (base.isBlank()) return lastEsploraTipHeight ?: lastKnownChainTipHeight
        // Direct onion without relay cannot be reached from app OkHttp; keep last tip.
        if (isOnionEsplora(base) && esploraTorRelay?.takeIf { it.isRunning() } == null) {
            return lastEsploraTipHeight ?: lastKnownChainTipHeight
        }
        val tip =
            runCatching {
                val request =
                    Request.Builder()
                        .url("${base.trimEnd('/')}/blocks/tip/height")
                        .header("Accept", "text/plain,application/json")
                        .get()
                        .build()
                esploraHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    response.body.stringWithLimit(InputLimits.MEDIUM_JSON_BYTES).trim().toIntOrNull()?.takeIf { it > 0 }
                }
            }.getOrNull()
        if (tip != null) {
            lastEsploraTipHeight = tip
            lastEsploraTipFetchMs = now
        }
        return tip ?: lastEsploraTipHeight ?: lastKnownChainTipHeight
    }

    private suspend fun disposeBarkHandles(
        barkWallet: Wallet?,
        onchain: OnchainWallet?,
    ) = nativeHandleMutex.withLock {
        disposeBarkHandlesLocked(barkWallet, onchain)
        // Orphan/temp dirs queued after failed opens or import cleanup.
        flushPendingSessionDirDeletes()
    }

    /** Caller must hold [nativeHandleMutex]. */
    private suspend fun disposeBarkHandlesLocked(
        barkWallet: Wallet?,
        onchain: OnchainWallet?,
    ) {
        if (unattachedBarkHandles?.wallet === barkWallet) {
            unattachedBarkHandles = null
        }
        if (barkWallet != null && barkWallet === closedUnattachedWallet) {
            closedUnattachedWallet = null
            return
        }
        if (barkWallet != null) {
            nativeOperations.retire(barkWallet)
            check(!nativeBusy(barkWallet)) { localizedString(R.string.ark_error_load_failed) }
            // Finish daemon shutdown before releasing handles. A UI deadline may
            // park the session, but never authorizes closing unfinished native work.
            withContext(NonCancellable) { barkWallet.stopDaemonWait() }
            barkWallet.close()
            nativeOperations.forget(barkWallet)
            retiringJobs.remove(barkWallet)
        }
        if (onchain != null) {
            runCatching { onchain.close() }
        }
    }

    private suspend fun disposeOpenedArkWalletLocked(opened: OpenedArkWallet) {
        if (opened.wallet === closedUnattachedWallet) return
        nativeOperations.retire(opened.wallet)
        check(!nativeBusy(opened.wallet)) { localizedString(R.string.ark_error_load_failed) }
        closedUnattachedWallet = opened.wallet
        withContext(NonCancellable) { opened.wallet.stopDaemonWait() }
        opened.wallet.close()
        nativeOperations.forget(opened.wallet)
        retiringJobs.remove(opened.wallet)
        opened.onchain?.let { runCatching { it.close() } }
    }

    private fun cancelDatadirLockReopen() {
        datadirLockReopenJob?.cancel()
        datadirLockReopenJob = null
    }

    private fun cancelSessionDbReopen() {
        sessionDbReopenJob?.cancel()
        sessionDbReopenJob = null
    }

    /**
     * Deferred kill for native handles parked by [unloadLocked]. Runs only while a
     * leftover is parked and no load is in flight (a fresh open consumes the leftover
     * itself). Guarantees a deselected wallet's Bark daemon always dies - switching
     * wallets, leaving Ark, or deleting the wallet must never leave it running.
     */
    private fun scheduleParkedHandlesReap() {
        if (parkedHandlesReapJob?.isActive == true) return
        parkedHandlesReapJob =
            eventScope.launch {
                try {
                    // Grace period - a quick switch-back consumes the parked session
                    // on open instead of paying a full close + reopen. A deleted
                    // wallet has no switch-back, so reap it immediately.
                    val deletePending = pendingDeleteSessionWallets.isNotEmpty()
                    delay((if (deletePending) 0L else PARKED_HANDLES_REAP_GRACE_MS).milliseconds)
                    while (unattachedBarkHandles != null) {
                        val quietGeneration = loadGeneration.get()
                        delay(
                            if (pendingDeleteSessionWallets.isNotEmpty()) {
                                PARKED_HANDLES_REAP_DELETE_QUIET_MS
                            } else {
                                PARKED_HANDLES_REAP_QUIET_MS
                            },
                        )
                        if (unattachedBarkHandles == null) break
                        // A new load owns the leftover - never race its open/attach.
                        if (loadGeneration.get() != quietGeneration) continue
                        if (_isConnecting.value) continue
                        nativeHandleMutex.withLock {
                            val leftover = unattachedBarkHandles ?: return@withLock
                            if (leftover.wallet === wallet) return@withLock
                            if (nativeBusy(leftover.wallet)) return@withLock
                            unattachedBarkHandles = null
                            disposeOpenedArkWalletLocked(leftover)
                        }
                        flushPendingDeleteSessionWallets()
                        delay(PARKED_HANDLES_REAP_RETRY_MS.milliseconds)
                    }
                    flushPendingDeleteSessionWallets()
                } finally {
                    if (parkedHandlesReapJob === coroutineContext[Job]) {
                        parkedHandlesReapJob = null
                    }
                }
            }
    }

    /**
     * Cache-evicted or unreadable Bark SQLite - drop the stale native handle and reopen
     * so mailbox recovery can rebuild the session without an app restart.
     */
    private fun scheduleSessionDbReopen(walletId: String) {
        if (walletId.isBlank()) return
        if (sessionDbReopenAttempts >= ArkSessionDbErrorPolicy.MAX_AUTO_REOPENS) return
        sessionDbReopenAttempts += 1
        val scheduledGeneration = loadGeneration.get()
        cancelSessionDbReopen()
        pendingForcedSessionReopen = true
        sessionDbReopenJob =
            eventScope.launch {
                delay(ArkSessionDbErrorPolicy.retryDelayMs(sessionDbReopenAttempts).milliseconds)
                if (loadGeneration.get() != scheduledGeneration) return@launch
                if (_isConnecting.value) return@launch
                if (_arkState.value.walletId != walletId) return@launch
                if (!isEligible(walletId)) return@launch
                SecureLog.w(TAG, "Ark session DB - automatic reopen")
                runCatching { loadWallet(walletId) }
            }
    }

    /**
     * After a datadir-lock failure the UI would otherwise stay on the error until
     * the user restarts the app. Retry load once the stale close has had time to finish.
     */
    private fun scheduleDatadirLockReopen(walletId: String) {
        if (walletId.isBlank()) return
        if (datadirLockReopenAttempts >= ArkDatadirLockPolicy.MAX_AUTO_REOPENS) return
        datadirLockReopenAttempts += 1
        val scheduledGeneration = loadGeneration.get()
        cancelDatadirLockReopen()
        datadirLockReopenJob =
            eventScope.launch {
                delay(ArkDatadirLockPolicy.retryDelayMs(datadirLockReopenAttempts).milliseconds)
                if (loadGeneration.get() != scheduledGeneration) return@launch
                if (_isConnected.value || _isConnecting.value) return@launch
                if (_arkState.value.walletId != walletId) return@launch
                if (!isEligible(walletId)) return@launch
                SecureLog.w(TAG, "Ark datadir lock - automatic reopen")
                runCatching { loadWallet(walletId) }
            }
    }

    private fun loadLabelsLocked(walletId: String) {
        _arkMovementLabels.value = secureStorage.getAllArkMovementLabels(walletId)
        _arkAddressLabels.value = secureStorage.getAllArkAddressLabels(walletId)
    }

    /**
     * Coalesce Bark movement notifications - a single payment commonly emits
     * several MovementCreated/MovementUpdated events back to back. The event
     * itself is emitted immediately; only the expensive state rebuild is debounced.
     */
    private fun scheduleMovementRefresh(
        opened: Wallet,
        attachGeneration: Long,
        checkLightning: Boolean,
    ) {
        if (!eventRefreshScheduled.compareAndSet(false, true)) return
        eventScope.launch {
            try {
                delay(400.milliseconds)
                mutex.withLock {
                    if (wallet !== opened || loadGeneration.get() != attachGeneration) return@withLock
                    if (checkLightning) checkLightningReceivePaidLocked()
                    refreshStateLocked(sync = false)
                }
            } finally {
                eventRefreshScheduled.set(false)
            }
        }
    }

    private fun startNotificationsLocked(opened: Wallet) {
        val prev = notificationJob.takeIf { notificationWallet !== opened }
        val prevWallet = notificationWallet.takeIf { notificationWallet !== opened }
        prev?.cancel()
        // Join the previous collector outside the attach path - cancel cannot
        // interrupt a blocking native notificationsFlow, so bound the overlap
        // instead of disposing its handle underneath it.
        if (prev != null) {
            eventScope.launch {
                withTimeoutOrNull(ARK_JOB_JOIN_TIMEOUT_MS.milliseconds) { prev.join() }
            }
        }
        if (prevWallet != null && prevWallet !== opened) {
            SecureLog.w(TAG, "Ark notifications collector superseded")
            // Never drop the previous handle - park it for the reaper so a fast
            // re-attach cannot leak a daemon + datadir lock.
            val orphan = prevWallet
            val stale = unattachedBarkHandles
            if (stale != null && stale.wallet !== orphan) {
                unattachedBarkHandles = null
                eventScope.launch {
                    nativeHandleMutex.withLock { disposeOpenedArkWalletLocked(stale) }
                }
            }
            // Only park if not already tracked; the superseded collector owns it
            // until its join above completes, and the reaper waits for quiet.
            if (unattachedBarkHandles?.wallet !== orphan) {
                // Find its onchain counterpart if still parked alongside; else null.
                // Park wallet-only - onchain (if any) is closed with the wallet reap.
                unattachedBarkHandles = OpenedArkWallet(orphan, null)
                scheduleParkedHandlesReap()
            }
        }
        notificationWallet = opened
        val attachGeneration = loadGeneration.get()
        notificationJob =
            eventScope.launch {
                runCatching {
                    opened.notificationsFlow().collect { event ->
                        // Stale collector from a superseded wallet must never paint
                        // or refresh the newly attached session.
                        if (wallet !== opened || loadGeneration.get() != attachGeneration) return@collect
                        when (event) {
                            is WalletNotification.MovementCreated -> {
                                val amount = event.movement.effectiveBalanceSats
                                if (amount > 0L) {
                                    _events.tryEmit(
                                        ArkEvent.PaymentReceived(
                                            amountSats = amount,
                                            movementId = event.movement.id.toInt(),
                                        ),
                                    )
                                }
                                scheduleMovementRefresh(opened, attachGeneration, checkLightning = true)
                            }
                            is WalletNotification.MovementUpdated ->
                                scheduleMovementRefresh(opened, attachGeneration, checkLightning = true)
                            is WalletNotification.ChannelLagging ->
                                scheduleMovementRefresh(opened, attachGeneration, checkLightning = false)
                        }
                    }
                }
            }
    }

    private data class BarkCredentials(
        /** Value for Wallet.open - space-separated BIP39 words, or 64-byte hex when passphrase. */
        val mnemonicOrSeed: String,
        /** Value for OnchainWallet.default (phrase only); null when passphrase is set. */
        val onchainMnemonic: String?,
    )

    /**
     * Bark's on-chain default wallet requires a BIP-39 phrase. Without a passphrase we pass
     * the normalized word list. With a passphrase we pass the 64-byte seed hex to
     * [Wallet.open] (supported) and skip the built-in on-chain wallet (no seed-hex ctor).
     */
    private fun resolveBarkCredentials(walletId: String): BarkCredentials {
        val raw =
            secureStorage.getMnemonic(walletId)
                ?: error("No mnemonic for wallet")
        val mnemonic =
            raw
                .trim()
                .lowercase()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ")
        if (mnemonic.isBlank()) error("Empty mnemonic")
        val wordCount = mnemonic.split(" ").size
        if (wordCount !in setOf(12, 15, 18, 21, 24)) {
            error("Invalid mnemonic word count - $wordCount")
        }
        val passphrase = secureStorage.getPassphrase(walletId).orEmpty()
        return if (passphrase.isEmpty()) {
            BarkCredentials(
                mnemonicOrSeed = mnemonic,
                onchainMnemonic = mnemonic,
            )
        } else {
            val seed = ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, passphrase)
            val seedHex = seed.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
            BarkCredentials(
                mnemonicOrSeed = seedHex,
                onchainMnemonic = null,
            )
        }
    }

    private fun buildConfig(esploraAddress: String = secureStorage.getArkEsploraAddress()): Config =
        Config(
            serverAddress = secureStorage.getArkServerAddress(),
            esploraAddress = esploraAddress.trim().trimEnd('/'),
            bitcoindAddress = null,
            bitcoindCookiefile = null,
            bitcoindUser = null,
            bitcoindPass = null,
            vtxoRefreshExpiryThreshold = null,
            // Null keeps Bark's default scheduled-refresh settings (mainnet
            // margin 72 / participation delta 144 / grace 24, bark 0.9.2+).
            vtxoRefreshScheduleMargin = null,
            vtxoRefreshParticipationDelta = null,
            vtxoRefreshScheduleGrace = null,
            vtxoExitMargin = null,
            htlcRecvClaimDelta = null,
            fallbackFeeRate = null,
            roundTxRequiredConfirmations = null,
            daemonSyncIntervalSecs = null,
            offboardRequiredConfirmations = null,
            // Ibis owns fee-paying refresh and exit automation. DISABLED stops the
            // daemon/maintenance from self-signing refreshes behind Ibis's capped
            // automation; explicit Ibis refreshes ignore the strategy, and Bark's
            // scheduled delegated refresh (0.9.1) still runs near expiry regardless.
            autoRefreshStrategy = AutoRefreshStrategy.DISABLED,
            daemonManualSync = true,
            lightningReceiveClaimRetries = null,
            userAgent = ArkDefaults.USER_AGENT,
            // Null keeps Bark's default VTXO key gap limit (250) - bounds how many
            // consecutive unused key indices a mailbox recovery scan crosses.
            vtxoKeyGapLimit = null,
            // Null keeps Bark 0.9's default board lifetime (432 blocks on mainnet,
            // 4320 elsewhere), capped by the server's VTXO lifetime.
            boardLifetime = null,
        )

    private fun normalizeEsploraUrl(url: String): String = url.trim().trimEnd('/')

    private fun activeEsploraHttpBase(): String =
        esploraTorRelay?.takeIf { it.isRunning() }?.apiBaseUrl()
            ?: esploraClearnetRelay?.takeIf { it.isRunning() }?.apiBaseUrl()
            ?: normalizeEsploraUrl(
                configuredEsploraUrl.ifBlank { secureStorage.getArkEsploraAddress() },
            )

    /** In-memory Esplora base actually used after open (may differ from configured on fallback). */
    fun activeEsploraUrl(): String =
        configuredEsploraUrl.ifBlank { secureStorage.getArkEsploraAddress() }

    /** Last Esplora that successfully opened Bark this process (and persisted across cold starts). */
    private var lastSuccessfulEsploraUrl: String? =
        secureStorage.getArkLastSuccessfulEsploraAddress()

    private fun maybeEmitEsploraFallback(
        preferred: String,
        active: String,
    ) {
        val pref = normalizeEsploraUrl(preferred)
        val act = normalizeEsploraUrl(active)
        if (!ArkEsploraOpenPolicy.shouldNotifyFallback(pref, act)) return
        if (isOnionEsplora(pref)) return
        _events.tryEmit(
            ArkEvent.EsploraFallbackUsed(
                configuredUrl = pref,
                activeUrl = act,
            ),
        )
    }

    private fun isOnionEsplora(url: String): Boolean =
        runCatching {
            java.net.URI(normalizeEsploraUrl(url)).host?.endsWith(".onion", ignoreCase = true) == true
        }.getOrDefault(false)

    private fun esploraCandidates(): List<String> {
        val preferred = normalizeEsploraUrl(secureStorage.getArkEsploraAddress())
        // Onion is explicit privacy choice - don't silently fall back to clearnet.
        if (isOnionEsplora(preferred)) {
            return listOf(preferred)
        }
        // Fail-closed mode - only the configured host is ever contacted.
        if (!secureStorage.getArkEsploraAutoFallback()) {
            return listOf(preferred)
        }
        val lastGood =
            lastSuccessfulEsploraUrl
                ?.let { normalizeEsploraUrl(it) }
                ?.takeIf { it.isNotBlank() && !isOnionEsplora(it) }
        return (listOfNotNull(preferred, lastGood) + ArkDefaults.ESPLORA_FALLBACKS)
            .map { normalizeEsploraUrl(it) }
            .filter { it.isNotBlank() && !isOnionEsplora(it) }
            .distinct()
    }

    private data class ArkOpenEndpoints(
        val esploraOrder: List<String>,
        val aspReachable: Boolean,
    )

    /**
     * Probe ASP + Esplora in parallel before [Wallet.open]. Only reachable Esplora
     * hosts (fastest first) are handed to Bark. Runs outside the wallet mutex.
     */
    private suspend fun probeArkOpenEndpoints(): ArkOpenEndpoints {
        val aspUrl = secureStorage.getArkServerAddress()
        val candidates = esploraCandidates()
        if (candidates.isEmpty()) {
            return ArkOpenEndpoints(emptyList(), preflightClearnetHttps(aspUrl))
        }
        if (candidates.size == 1 && isOnionEsplora(candidates.first())) {
            return ArkOpenEndpoints(candidates, preflightClearnetHttps(aspUrl))
        }
        val clearnet = candidates.filter { !isOnionEsplora(it) }
        if (clearnet.isEmpty()) {
            return ArkOpenEndpoints(candidates, preflightClearnetHttps(aspUrl))
        }
        return coroutineScope {
            val aspProbe = async(Dispatchers.IO) { preflightClearnetHttps(aspUrl) }
            val esploraProbes =
                clearnet.map { url ->
                    async(Dispatchers.IO) { url to preflightClearnetEsploraTimed(url) }
                }
            val aspOk = aspProbe.await()
            if (!aspOk) {
                SecureLog.w(TAG, "Ark ASP preflight failed ($aspUrl)")
            }
            val reachable =
                esploraProbes.awaitAll()
                    .mapNotNull { (url, elapsedMs) -> elapsedMs?.let { url to it } }
                    .sortedBy { it.second }
                    .map { it.first }
            if (reachable.isEmpty()) {
                SecureLog.w(TAG, "All Esplora preflights failed")
            }
            ArkOpenEndpoints(
                esploraOrder =
                    ArkEsploraOpenPolicy.orderForOpen(
                        reachable,
                        preferred = secureStorage.getArkEsploraAddress(),
                    ),
                aspReachable = aspOk,
            )
        }
    }

    private fun rememberSuccessfulEsplora(esplora: String) {
        val normalized = normalizeEsploraUrl(esplora)
        if (normalized.isBlank() || isOnionEsplora(normalized)) return
        lastSuccessfulEsploraUrl = normalized
        secureStorage.setArkLastSuccessfulEsploraAddress(normalized)
    }

    /**
     * Fast HTTP probe before handing Esplora to Bark. Skips hosts that hang forever on
     * broken IPv6 (common with mempool.space AAAA) so fallbacks can run quickly.
     * Onion is not preflighted here (handled by the Tor loopback relay).
     * @return elapsed ms when reachable, null when the host failed.
     */
    private fun preflightClearnetEsploraTimed(esplora: String): Long? {
        if (isOnionEsplora(esplora)) return 0L
        val started = System.nanoTime()
        val ok =
            runCatching {
                val base = normalizeEsploraUrl(esplora)
                val request =
                    Request.Builder()
                        .url("$base/blocks/tip/height")
                        .header("Accept", "text/plain,application/json")
                        .get()
                        .build()
                preflightHttpClient.newCall(request).execute().use { response ->
                    response.isSuccessful
                }
            }.getOrElse { error ->
                SecureLog.w(TAG, "Esplora preflight failed ($esplora) - ${publicError(error)}")
                false
            }
        return if (ok) (System.nanoTime() - started) / 1_000_000L else null
    }

    /** TCP/TLS reachability for the ASP so enable fails fast instead of hanging in Wallet.open. */
    private fun preflightClearnetHttps(url: String): Boolean {
        val normalized = url.trim().trimEnd('/')
        if (normalized.isBlank()) return false
        // Bark cannot dial .onion ASP (no Tor path in current bindings) - fail fast
        // with asp_unreachable instead of hanging native DNS inside Wallet.open.
        if (isOnionEsplora(normalized)) {
            SecureLog.w(TAG, "Ark ASP onion unsupported by Bark bindings - $normalized")
            return false
        }
        if (secureStorage.isTorEnabled()) {
            SecureLog.w(TAG, "Ark ASP connects direct even with Tor on (Bark limitation)")
        }
        return runCatching {
            val request =
                Request.Builder()
                    .url(normalized)
                    .header("Accept", "*/*")
                    .get()
                    .build()
            preflightHttpClient.newCall(request).execute().use { response ->
                // Any HTTP response means TLS + route work (ASP root is often 404).
                response.code > 0
            }
        }.getOrElse { error ->
            SecureLog.w(TAG, "HTTPS preflight failed ($normalized) - ${publicError(error)}")
            false
        }
    }

    /**
     * Resolve the Esplora base URL Bark should actually dial.
     *
     * Clearnet - start [EsploraClearnetRelay] (loopback HTTP → IPv4-first HTTPS)
     * so Bark never dials broken AAAA records.
     * Onion - start [EsploraTorRelay] (loopback HTTP → Tor SOCKS) so Bark never
     * DNS-resolves `.onion` itself - the UniFFI stack does not reliably honor
     * Android `ALL_PROXY` env vars.
     *
     * @return URL to put in Bark [Config.esploraAddress]
     */
    private suspend fun resolveBarkEsploraEndpoint(esplora: String): String {
        stopEsploraRelays()
        configuredEsploraUrl = esplora
        if (!isOnionEsplora(esplora)) {
            // L1 Tor does not force onion Esplora - clearnet Ark Esplora stays
            // direct (the ASP is direct-only too - Bark has no Tor path for it).
            // Only .onion Esplora goes over Tor.
            val relay = EsploraClearnetRelay.fromUrl(esplora)
            if (relay == null) return esplora
            val localBase = relay.start()
            esploraClearnetRelay = relay
            SecureLog.w(TAG, "Clearnet Esplora via IPv4 loopback relay $localBase → $esplora")
            return localBase
        }
        val relay =
            EsploraTorRelay.fromUrl(esplora)
                ?: error("Invalid onion Esplora URL")
        if (!torManager.isReady()) {
            torManager.start()
            if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                error("Tor connection timed out for onion Esplora")
            }
            delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
        }
        val localBase = relay.start()
        esploraTorRelay = relay
        SecureLog.w(TAG, "Onion Esplora via loopback relay $localBase → $esplora")
        return localBase
    }

    private fun stopEsploraRelays() {
        runCatching { esploraTorRelay?.stop() }
        esploraTorRelay = null
        runCatching { esploraClearnetRelay?.stop() }
        esploraClearnetRelay = null
    }

    /**
     * Try Esplora hosts until Bark can create its chain source. Some networks fail
     * DNS for niche hosts while public mempool.space / Blockstream work.
     * If on-chain setup is the only failure, open Ark without the bundled on-chain
     * wallet so off-chain still loads (boarding needs on-chain later).
     */
    private data class OpenedArkWallet(
        val wallet: Wallet,
        val onchain: OnchainWallet?,
        /** True when a BIP39 wallet had to open without the on-chain wallet (no boarding). */
        val onchainDegraded: Boolean = false,
    )

    /**
     * @param esploraOrder pre-ordered (and preferably preflighted) hosts from
     * [selectEsploraCandidatesForOpen]. Skips a second sequential preflight.
     * @param skipRecovery when true, reopen an existing local Bark DB without seed-mailbox
     * recovery (ASP hydrate still runs post-open).
     */
    private suspend fun openBarkWalletWithFallbacks(
        credentials: BarkCredentials,
        datadir: String,
        esploraOrder: List<String> = emptyList(),
        skipRecovery: Boolean = false,
        createIfNotExists: Boolean = !skipRecovery,
        onchainDatadir: String? = null,
    ): OpenedArkWallet {
        // Serialize native open vs close, but release [nativeHandleMutex] between
        // datadir-lock retries so a stale close can finish. Holding the mutex across
        // delay() deadlocks reopen until process death.
        var lastError: Exception? = null
        repeat(ArkDatadirLockPolicy.MAX_ATTEMPTS) { attempt ->
            try {
                return nativeHandleMutex.withLock { withContext(NonCancellable) {
                    unattachedBarkHandles?.let { leftover ->
                        check(!nativeBusy(leftover.wallet)) {
                            localizedString(R.string.ark_error_load_failed)
                        }
                        unattachedBarkHandles = null
                        if (leftover.wallet !== wallet) {
                            disposeOpenedArkWalletLocked(leftover)
                        }
                    }
                    val opened =
                        openBarkWalletWithFallbacksLocked(
                            credentials = credentials,
                            datadir = datadir,
                            esploraOrder = esploraOrder,
                            createIfNotExists = createIfNotExists,
                            skipRecovery = skipRecovery,
                            onchainDatadir = onchainDatadir,
                        )
                    unattachedBarkHandles = opened
                    scheduleParkedHandlesReap()
                    opened
                } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isDatadirLockError(e) ||
                    !ArkDatadirLockPolicy.shouldRetry(attempt)
                ) {
                    throw e
                }
                lastError = e
                SecureLog.w(
                    TAG,
                    "Ark open hit datadir lock, retry ${attempt + 1}/${ArkDatadirLockPolicy.MAX_ATTEMPTS}",
                )
                delay(ArkDatadirLockPolicy.retryDelayMs(attempt).milliseconds)
            }
        }
        throw lastError ?: Exception("Ark datadir lock retry failed")
    }

    /**
     * Caller must hold [nativeHandleMutex].
     *
     * Phase 1 tries on-chain open across preflight-reachable Esplora hosts (fastest first).
     * Degrading to off-chain-only is phase 2 only - boarding needs a working chain source.
     */
    private suspend fun openBarkWalletWithFallbacksLocked(
        credentials: BarkCredentials,
        datadir: String,
        esploraOrder: List<String>,
        createIfNotExists: Boolean,
        skipRecovery: Boolean,
        onchainDatadir: String?,
    ): OpenedArkWallet {
        var lastError: Exception? = null
        val hosts =
            ArkEsploraOpenPolicy.orderForOpen(
                esploraOrder,
                preferred = secureStorage.getArkEsploraAddress(),
            )
        if (hosts.isEmpty()) {
            throw lastError ?: Exception(localizedString(R.string.ark_error_chain_source))
        }
        suspend fun prepareHost(esplora: String): Config? =
            try {
                buildConfig(resolveBarkEsploraEndpoint(esplora))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                SecureLog.w(TAG, "Ark Tor/Esplora prepare failed ($esplora) - ${publicError(e)}")
                stopEsploraRelays()
                null
            }
        // Phase 1 - full open (ASP + on-chain) - one host at a time so the IPv4 relay stays live.
        if (credentials.onchainMnemonic != null && onchainDatadir != null) {
            for (esplora in hosts) {
                val config = prepareHost(esplora) ?: continue
                try {
                    val opened =
                        run {
                            // On-chain DB lives outside the off-chain session dir so a
                            // mailbox rescan / corrupt-DB rebuild keeps its scan state.
                            File(onchainDatadir).mkdirs()
                            val onchainDir = File(onchainDatadir)
                            val scanMarker = File(onchainDir, ONCHAIN_SCAN_MARKER)
                            // A failed scan leaves a DB behind. Treat only a *new*
                            // on-chain DB as needing the full history scan; otherwise
                            // every open after an interrupted scan re-ran it inside
                            // the NonCancellable open path with no timeout - the
                            // exact multi-minute stall a clean reinstall cleared.
                            val onchainDbExists =
                                File(onchainDir, ArkWalletDataPack.DB_FILE_NAME).let {
                                    it.isFile && it.length() >= MIN_REUSABLE_BARK_DB_BYTES
                                }
                            val needsInitialScan =
                                shouldRunOnchainInitialScan(
                                    scanMarkerExists = scanMarker.isFile,
                                    onchainDbExists = onchainDbExists,
                                )
                            val onchain =
                                OnchainWallet.default(
                                    network = Network.BITCOIN,
                                    mnemonic = credentials.onchainMnemonic,
                                    config = config,
                                    datadir = onchainDatadir,
                                )
                            try {
                                if (needsInitialScan) {
                                    runCatching { onchain.initialScan(null) }
                                        .onSuccess {
                                            onchainScanIncomplete = false
                                            runCatching { scanMarker.writeText("1") }
                                        }
                                        .onFailure {
                                            // Do not pretend the on-chain wallet is ready - a
                                            // restored seed may still have undiscovered funds.
                                            // Keep the failure latched so refresh re-opens and
                                            // retries the scan (the marker stays absent).
                                            onchainScanIncomplete = true
                                            SecureLog.w(
                                                TAG,
                                                "Ark on-chain initialScan failed - ${publicError(it)}",
                                            )
                                        }
                                } else {
                                    onchainScanIncomplete = false
                                }
                                openBarkWallet(
                                    credentials.mnemonicOrSeed,
                                    config,
                                    datadir,
                                    onchain,
                                    createIfNotExists = createIfNotExists,
                                    skipRecovery = skipRecovery,
                                ) to onchain
                            } catch (e: Exception) {
                                disposeBarkHandlesLocked(null, onchain)
                                throw e
                            }
                        }
                    maybeEmitEsploraFallback(preferred = secureStorage.getArkEsploraAddress(), active = esplora)
                    configuredEsploraUrl = esplora
                    rememberSuccessfulEsplora(esplora)
                    return OpenedArkWallet(wallet = opened.first, onchain = opened.second)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    SecureLog.w(TAG, "Ark open+onchain failed ($esplora) - ${publicError(e)}")
                    if (!isChainSourceError(e) && !isDnsOrNetworkError(e)) {
                        stopEsploraRelays()
                        throw e
                    }
                    // Chain-source/network only - try on-chain with the next host.
                }
            }
            SecureLog.w(
                TAG,
                "Ark on-chain open failed on all Esplora hosts - boarding disabled this session",
            )
        }
        // Phase 2 - off-chain-only so ASP features still work; boarding is retried on reload.
        for (esplora in hosts) {
            val config = prepareHost(esplora) ?: continue
            try {
                val opened =
                    openBarkWallet(
                        credentials.mnemonicOrSeed,
                        config,
                        datadir,
                        onchain = null,
                        createIfNotExists = createIfNotExists,
                        skipRecovery = skipRecovery,
                    )
                maybeEmitEsploraFallback(preferred = secureStorage.getArkEsploraAddress(), active = esplora)
                configuredEsploraUrl = esplora
                rememberSuccessfulEsplora(esplora)
                val degraded = credentials.onchainMnemonic != null
                if (degraded) {
                    lastOnchainReopenAttemptMs = System.currentTimeMillis()
                    emitOnchainUnavailableThrottled(force = true)
                }
                return OpenedArkWallet(
                    wallet = opened,
                    onchain = null,
                    onchainDegraded = degraded,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                SecureLog.w(TAG, "Ark open failed ($esplora) - ${publicError(e)}")
                if (!isChainSourceError(e) && !isDnsOrNetworkError(e)) {
                    stopEsploraRelays()
                    throw e
                }
                stopEsploraRelays()
            }
        }
        stopEsploraRelays()
        throw lastError ?: Exception("Ark open failed")
    }

    /**
     * True when this session opened off-chain-only but the wallet can have an on-chain
     * wallet - boarding silently no-ops until a re-open succeeds. Debounced.
     */
    private fun shouldRetryOnchainReopen(walletId: String): Boolean {
        if (walletId.isBlank()) return false
        val canHaveOnchain =
            runCatching { resolveBarkCredentials(walletId).onchainMnemonic != null }
                .getOrDefault(false)
        if (!canHaveOnchain) return false
        // A completed initial scan is required for restored seeds. Keep reopening
        // until the marker is written; otherwise pre-existing on-chain funds can
        // remain invisible even though the wallet itself opened successfully.
        // Never tear down a working on-chain wallet just because a scan was
        // incomplete: the old rule forced a full reopen on every refresh, which
        // re-ran the scan and wedged the session. Only a missing on-chain wallet
        // (off-chain-only fallback) is worth retrying.
        if (onchainWallet != null) return false
        val now = System.currentTimeMillis()
        if (now - lastOnchainReopenAttemptMs < ONCHAIN_REOPEN_DEBOUNCE_MS) return false
        lastOnchainReopenAttemptMs = now
        return true
    }

    private fun markOnchainRecoverSuppressedLocked(
        walletId: String?,
        suppressed: Boolean,
    ) {
        suppressStaleOnchainPaint = suppressed
        if (walletId.isNullOrBlank()) return
        secureStorage.setArkOnchainRecoverSuppressed(walletId, suppressed)
    }

    private fun emitOnchainUnavailableThrottled(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastOnchainUnavailableEmitMs < ONCHAIN_UNAVAILABLE_COOLDOWN_MS) return
        lastOnchainUnavailableEmitMs = now
        _events.tryEmit(
            ArkEvent.OnchainUnavailable(
                message = localizedString(R.string.ark_onchain_unavailable),
            ),
        )
    }

    private suspend fun openBarkWallet(
        mnemonicOrSeed: String,
        config: Config,
        datadir: String,
        onchain: OnchainWallet?,
        skipRecovery: Boolean,
        createIfNotExists: Boolean = !skipRecovery,
        runDaemon: Boolean = true,
    ): Wallet {
        val dir = File(datadir)
        val hadDbBeforeOpen = File(dir, ArkWalletDataPack.DB_FILE_NAME).exists()
        val openArgs =
            WalletOpenArgs(
                runDaemon = runDaemon,
                datadir = datadir,
                onchain = onchain,
                createIfNotExists = createIfNotExists,
                createWithoutServer = false,
                skipRecovery = skipRecovery,
            )
        return try {
            Wallet.open(
                network = Network.BITCOIN,
                mnemonicOrSeed = mnemonicOrSeed,
                config = config,
                args = openArgs,
            )
        } catch (e: Throwable) {
            if (createIfNotExists && !hadDbBeforeOpen) {
                // First-time creation failed before Wallet.open returned (for example
                // chain.require_version failed after bark_properties was written, before
                // start_recovery checkpointed). Remove partial creation files so the
                // fallback host / next open still treats it as a fresh wallet.
                deleteSessionDataDir(dir)
                dir.mkdirs()
            }
            throw e
        }
    }

    /**
     * Bark [FeeEstimate] has no explicit sat/vB; approximate from fee vs amount delta when
     * the package looks like a typical single-input board/offboard (≈140–250 vB).
     * Returns null when fee is zero/unknown so the UI doesn't show a fake rate.
     */
    private fun feeRateFromEstimate(estimate: FeeEstimate): Double? {
        val fee = estimate.feeSats.toLong()
        if (fee <= 0L) return null
        val gross = estimate.grossAmountSats.toLong().coerceAtLeast(0L)
        val net = estimate.netAmountSats.toLong().coerceAtLeast(0L)
        val impliedFromAmounts = (gross - net).takeIf { it > 0L }
        val feeForRate = maxOf(fee, impliedFromAmounts ?: 0L)
        // Typical P2WPKH single-in boarding/claim size band; used only for display.
        val assumedVbytes = 180.0
        val rate = feeForRate.toDouble() / assumedVbytes
        return rate.takeIf { it > 0.0 }
    }

    /**
     * Bark datadir lock-manager conflict - a timed-out prior native open/close still holds
     * the datadir lock (holder PID is this same process). Transient - retry lets the stale
     * handle finish closing before the next [Wallet.open].
     */
    private fun isDatadirLockError(error: Throwable): Boolean =
        ArkDatadirLockPolicy.isDatadirLockError(error.message)

    private fun isChainSourceError(error: Throwable): Boolean {
        val message = error.message.orEmpty().lowercase()
        return message.contains("chain source") ||
            message.contains("esplora") ||
            message.contains("dns error") ||
            message.contains("failed to lookup") ||
            message.contains("error sending request") ||
            message.contains("connection refused") ||
            message.contains("connection reset") ||
            message.contains("tls") ||
            message.contains("certificate") ||
            message.contains("http status") ||
            message.contains("status code") ||
            message.contains("503") ||
            message.contains("502") ||
            message.contains("429") ||
            message.contains("unable to get") ||
            message.contains("blockchain")
    }

    private fun isDnsOrNetworkError(error: Throwable): Boolean =
        ArkSessionDbErrorPolicy.isDnsOrNetworkError(error.message)

    private fun isSessionDbError(error: Throwable): Boolean =
        ArkSessionDbErrorPolicy.isSessionDbError(error.message)

    private fun publicError(error: Throwable): String {
        val raw =
            when (error) {
                is BarkException -> error.message
                else -> error.message
            }
        val message =
            raw
                ?.lineSequence()
                ?.firstOrNull()
                ?.take(220)
                ?.takeIf { it.isNotBlank() }
                ?: localizedString(R.string.ark_error_generic)
        // Surface clearer copy for common chain-source DNS failures / Bark jargon.
        return when {
            ArkDatadirLockPolicy.isDatadirLockError(message) ->
                localizedString(R.string.ark_error_datadir_locked)
            ArkSessionDbErrorPolicy.isSessionDbError(message) ->
                localizedString(R.string.ark_error_session_db)
            message.contains("dns error", ignoreCase = true) ||
                message.contains("failed to lookup", ignoreCase = true) ->
                localizedString(R.string.ark_error_esplora_dns)
            message.contains("chain source", ignoreCase = true) ->
                localizedString(R.string.ark_error_chain_source)
            else ->
                message
                    .replace(Regex("(?i)board\\s*all"), "deposit all")
                    .replace(Regex("(?i)offboard\\s*all"), "withdraw all")
                    .replace(Regex("(?i)\\bboarding\\b"), "deposit")
                    .replace(Regex("(?i)\\boffboarding\\b"), "withdrawal")
                    .replace(Regex("(?i)\\boffboard\\b"), "withdraw")
                    .replace(Regex("(?i)\\bboard\\b"), "deposit")
        }
    }

    private enum class ArkPayKind {
        ARKOOR,
        BOLT11,
        BOLT12,
        LN_ADDRESS,
        LNURL,
        ONCHAIN,
    }

    private data class ResolvedArkDestination(
        val kind: ArkPayKind,
        val payTarget: String,
        val fixedAmountSats: Long? = null,
        val displayRaw: String,
    )

    /**
     * Normalize paste/scan input into a Bark pay target via [parseSendRecipient],
     * falling back to lightweight detectors for bare forms the shared parser skips.
     */
    private fun resolveArkDestination(raw: String): ResolvedArkDestination? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        when (val parsed = parseSendRecipient(trimmed)) {
            is ParsedSendRecipient.Ark ->
                return ResolvedArkDestination(
                    kind = ArkPayKind.ARKOOR,
                    payTarget = parsed.address,
                    fixedAmountSats = parsed.amountSats,
                    displayRaw = trimmed,
                )
            is ParsedSendRecipient.Bitcoin -> {
                if (SilentPayment.isSilentPaymentAddress(parsed.address)) return null
                return ResolvedArkDestination(
                    kind = ArkPayKind.ONCHAIN,
                    payTarget = parsed.address,
                    fixedAmountSats = parsed.amountSats,
                    displayRaw = trimmed,
                )
            }
            is ParsedSendRecipient.Lightning -> {
                val target = stripLightningScheme(parsed.paymentInput)
                return when {
                    isLightningAddressPayment(parsed) || looksLikeLnAddress(target) ->
                        ResolvedArkDestination(
                            kind = ArkPayKind.LN_ADDRESS,
                            payTarget = target,
                            fixedAmountSats = parsed.amountSats,
                            displayRaw = trimmed,
                        )
                    parsed.kind == LightningKind.LNURL || looksLikeLnurl(target) ->
                        ResolvedArkDestination(
                            kind = ArkPayKind.LNURL,
                            payTarget = target,
                            fixedAmountSats = parsed.amountSats,
                            displayRaw = trimmed,
                        )
                    parsed.kind == LightningKind.BOLT12 || looksLikeBolt12(target) ->
                        ResolvedArkDestination(
                            kind = ArkPayKind.BOLT12,
                            payTarget = target,
                            fixedAmountSats = parsed.amountSats,
                            displayRaw = trimmed,
                        )
                    else ->
                        ResolvedArkDestination(
                            kind = ArkPayKind.BOLT11,
                            payTarget = target,
                            fixedAmountSats = parsed.amountSats,
                            displayRaw = trimmed,
                        )
                }
            }
            else -> Unit
        }
        // Fallback bare detectors (parser Unknown missing schemes).
        val bare = stripLightningScheme(trimmed)
        return when {
            isArkAddress(bare) ->
                ResolvedArkDestination(ArkPayKind.ARKOOR, bare, null, trimmed)
            looksLikeBolt11(bare) ->
                ResolvedArkDestination(ArkPayKind.BOLT11, bare, null, trimmed)
            looksLikeBolt12(bare) ->
                ResolvedArkDestination(ArkPayKind.BOLT12, bare, null, trimmed)
            looksLikeLnurl(bare) ->
                ResolvedArkDestination(ArkPayKind.LNURL, bare, null, trimmed)
            looksLikeLnAddress(bare) ->
                ResolvedArkDestination(ArkPayKind.LN_ADDRESS, bare, null, trimmed)
            looksLikeBitcoinAddress(bare) && !SilentPayment.isSilentPaymentAddress(bare) ->
                ResolvedArkDestination(ArkPayKind.ONCHAIN, bare, null, trimmed)
            else -> null
        }
    }

    private fun stripLightningScheme(value: String): String {
        val t = value.trim()
        return if (t.startsWith("lightning:", ignoreCase = true)) {
            t.substringAfter(':').trim()
        } else {
            t
        }
    }

    /**
     * wait=true Lightning calls throw on real failures. Non-Paid terminal status here
     * means the payment was dispatched but not yet settled - report honestly instead
     * of erroring (Bark returns InProgress for in-flight pays that settle fine).
     */
    private fun lightningSendDetail(status: LightningSendStatus): String =
        when (status) {
            is LightningSendStatus.Paid ->
                status.preimage.takeIf { it.isNotBlank() }
                    ?: localizedString(R.string.ark_send_lightning_settled_detail)
            is LightningSendStatus.InProgress ->
                localizedString(R.string.ark_send_lightning_in_progress)
            LightningSendStatus.Unknown ->
                localizedString(R.string.ark_send_lightning_unknown)
        }

    private fun isArkAddress(value: String): Boolean {
        val trimmed = value.trim()
        if (!trimmed.startsWith("ark1", ignoreCase = true)) return false
        return runCatching { validateArkAddress(trimmed) }.getOrDefault(false)
    }

    private fun looksLikeBolt11(value: String): Boolean =
        value.startsWith("lnbc", ignoreCase = true) ||
            value.startsWith("lightning:lnbc", ignoreCase = true)

    private fun looksLikeBolt12(value: String): Boolean =
        value.startsWith("lno", ignoreCase = true) ||
            value.startsWith("lightning:lno", ignoreCase = true)

    private fun looksLikeLnurl(value: String): Boolean =
        value.startsWith("lnurl1", ignoreCase = true) ||
            value.startsWith("lightning:lnurl1", ignoreCase = true)

    private fun looksLikeLnAddress(value: String): Boolean {
        val parts = value.trim().split("@", limit = 3)
        return parts.size == 2 && parts[0].isNotBlank() && parts[1].contains('.')
    }

    private fun looksLikeBitcoinAddress(value: String): Boolean =
        ArkDepositPolicy.looksLikeBitcoinAddress(value)

    /**
     * True if [address] is known used - durable prefs, Bark history/metadata, or funded BTC
     * deposit evidence (pending deposit / Esplora history).
     */
    private fun isAddressUsed(
        address: String,
        movements: List<ArkMovement> = _arkState.value.movements,
        walletId: String? = _loadedWalletId.value ?: _arkState.value.walletId,
    ): Boolean {
        val needle = address.trim()
        if (needle.isEmpty()) return false
        if (walletId != null) {
            if (secureStorage.isArkReceiveAddressUsed(walletId, needle)) return true
            if (secureStorage.isArkOnchainDepositAddressUsed(walletId, needle)) return true
        }
        return movements.any { m ->
            m.receivedOnAddresses.any { it.equals(needle, ignoreCase = true) } ||
                m.sentToAddresses.any { it.equals(needle, ignoreCase = true) } ||
                m.metadataJson
                    ?.let { parseMovementMetadata(it).addresses }
                    ?.any { it.equals(needle, ignoreCase = true) } == true
        }
    }

    /**
     * Persist addresses proven used by the current movement set.
     *
     * Receiving addresses are ours and safe to remember. Outbound destinations
     * are counterparties - recording them as used addresses made an external
     * offboard/on-chain send look like an unboarded self-deposit (a phantom
     * "Received" row plus a bogus on-chain balance), because that address then
     * got crawled by the deposit-UTXO listing.
     */
    private fun rememberUsedAddressesFromMovements(
        walletId: String,
        movements: List<ArkMovement>,
    ) {
        movements.forEach { m ->
            val received =
                m.receivedOnAddresses
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            received.forEach { addr ->
                when {
                    looksLikeBitcoinAddress(addr) ->
                        secureStorage.markArkOnchainDepositAddressUsed(walletId, addr)
                    else -> secureStorage.markArkReceiveAddressUsed(walletId, addr)
                }
            }
        }
    }

    /** Counterparty on-chain destinations (see [ArkDepositPolicy.counterpartyOnchainAddresses]). */
    private fun externalOnchainAddresses(movements: List<ArkMovement>): Set<String> =
        ArkDepositPolicy.counterpartyOnchainAddresses(movements)

    /**
     * Previous-refresh on-chain paint, with any portion attributable to a
     * counterparty address removed. When the prior UTXOs were all external the
     * result is zero, so [ArkDepositPolicy.resolveOnchainBuckets] cannot
     * preserve a phantom balance.
     */
    private fun carriedOnchainPaint(
        previous: ArkWalletState?,
        external: Set<String>,
    ): Pair<Long, Long> {
        val fallbackConfirmed = previous?.onchainConfirmedSats ?: 0L
        val fallbackPending = previous?.onchainPendingSats ?: 0L
        val utxos = previous?.onchainUtxos.orEmpty()
        if (external.isEmpty() || utxos.isEmpty()) return fallbackConfirmed to fallbackPending
        val kept = utxos.filter { it.address.trim().lowercase(Locale.US) !in external }
        if (kept.size == utxos.size) return fallbackConfirmed to fallbackPending
        return kept.filter { it.isConfirmed }.sumOf { it.amountSats.coerceAtLeast(0L) } to
            kept.filter { !it.isConfirmed }.sumOf { it.amountSats.coerceAtLeast(0L) }
    }

    /**
     * Local-only address mint right after Bark open. Skips history/Esplora so Receive can
     * paint before [refreshStateLocked] finishes.
     */
    private suspend fun publishReceiveAddressesFastLocked(walletId: String) {
        val w = wallet ?: return
        val ark =
            resolveUnusedArkAddressLocked(w, walletId, forceNew = false)
                ?: mintArkAddressLocked(w, walletId)?.address?.also {
                    secureStorage.setArkReceiveAddress(walletId, it)
                }
        // Prefer one quick onchain.newAddress() when cache is empty - don't burn the
        // reveal-catchup loop on first paint (that runs later during board).
        val bitcoin =
            runCatching {
                val cached =
                    secureStorage
                        .getArkOnchainDepositAddress(walletId)
                        ?.takeIf { it.isNotBlank() }
                        ?.takeUnless { isAddressUsed(it, walletId = walletId) }
                if (!cached.isNullOrBlank()) return@runCatching cached
                val onchain = onchainWallet ?: return@runCatching null
                onchain.newAddress().takeIf { it.isNotBlank() }?.also {
                    secureStorage.setArkOnchainDepositAddress(walletId, it)
                }
            }.getOrNull()?.takeIf { it.isNotBlank() }
        if (!ark.isNullOrBlank()) {
            _arkState.value = _arkState.value.copy(currentAddress = ark)
            secureStorage.setArkReceiveAddress(walletId, ark)
        }
        if (!bitcoin.isNullOrBlank()) {
            secureStorage.setArkOnchainDepositAddress(walletId, bitcoin)
        }
        // Prefer promoting whichever kind Receive is already waiting on.
        val current = _receiveState.value
        when (current) {
            is ArkReceiveState.Ready -> {
                when (current.kind) {
                    ArkReceiveKind.ARK_ADDRESS -> {
                        if (
                            !ark.isNullOrBlank() &&
                                (
                                    current.paymentRequest.isBlank() ||
                                        isAddressUsed(current.paymentRequest, walletId = walletId)
                                )
                        ) {
                            _receiveState.value =
                                ArkReceiveState.Ready(
                                    kind = ArkReceiveKind.ARK_ADDRESS,
                                    paymentRequest = ark,
                                )
                        }
                    }
                    ArkReceiveKind.BITCOIN_ADDRESS -> {
                        if (
                            !bitcoin.isNullOrBlank() &&
                                (
                                    current.paymentRequest.isBlank() ||
                                        isAddressUsed(current.paymentRequest, walletId = walletId)
                                )
                        ) {
                            _receiveState.value =
                                ArkReceiveState.Ready(
                                    kind = ArkReceiveKind.BITCOIN_ADDRESS,
                                    paymentRequest = bitcoin,
                                )
                        }
                    }
                    ArkReceiveKind.BOLT11_INVOICE -> Unit
                }
            }
            is ArkReceiveState.Loading,
            is ArkReceiveState.Idle,
            is ArkReceiveState.Error,
            -> {
                when {
                    !ark.isNullOrBlank() ->
                        _receiveState.value =
                            ArkReceiveState.Ready(
                                kind = ArkReceiveKind.ARK_ADDRESS,
                                paymentRequest = ark,
                            )
                    !bitcoin.isNullOrBlank() ->
                        _receiveState.value =
                            ArkReceiveState.Ready(
                                kind = ArkReceiveKind.BITCOIN_ADDRESS,
                                paymentRequest = bitcoin,
                            )
                }
            }
            else -> Unit
        }
        // Keep the other kind warm in prefs / state for instant tab switch.
        primeReceiveStateIfNeededLocked(arkAddress = ark, bitcoinAddress = bitcoin)
    }

    /**
     * Mint the next Ark address, recording its key index durably. Bark derives
     * deterministically per seed and stores the key at mint time; the recorded
     * max lets a future session-DB wipe re-derive every previously revealed key
     * (see restoreVtxoKeysLocked) instead of relying on address footprints that
     * journal pruning (200 rows) and the used-address cap (64) may have dropped.
     * Returns null on FFI failure. Caller holds [mutex].
     */
    private suspend fun mintArkAddressLocked(w: Wallet, walletId: String?): AddressWithIndex? {
        val minted =
            try {
                w.newAddressWithIndex()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SecureLog.w(TAG, "Ark address mint failed - ${publicError(e)}")
                return null
            }
        if (walletId != null && minted.address.isNotBlank()) {
            secureStorage.recordArkRevealedKeyIndex(walletId, minted.index.toInt())
            // A just-minted key is owned by construction; mark it proven so a
            // later load does not need to re-derive it.
            secureStorage.setArkVerifiedReceiveAddress(walletId, minted.address)
            // Bind the address to this seed - a cached address that fails this
            // binding later is never displayed (it would receive into a mailbox
            // this wallet never polls). Fail-open when fingerprint is unavailable.
            val fp =
                try {
                    w.fingerprint()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            if (!fp.isNullOrBlank()) {
                secureStorage.setArkReceiveAddressSeedFp(walletId, fp)
                verifiedReceiveWallets.add(walletId)
            }
        }
        return minted.takeIf { it.address.isNotBlank() }
    }

    /**
     * Offline receive paint is safe only when this process has already verified
     * the wallet's live Bark fingerprint, and the stored address fingerprint
     * (when both are known) matches the cached Bark fingerprint. A cold start
     * with no live binding must not show a cached address - it may belong to a
     * different seed after a restore, and funds sent there would be stranded.
     */
    private fun cachedAddressTrustedOffline(walletId: String): Boolean =
        offlineAddressTrusted(
            verifiedThisProcess = walletId in verifiedReceiveWallets,
            boundFp = secureStorage.getArkReceiveAddressSeedFp(walletId),
            cachedBarkFp = _arkState.value.takeIf { it.walletId == walletId }?.fingerprint,
        )

    /**
     * True when [address] may be shown as this wallet's receive address.
     *
     * Ownership is proven by derivation, not by the stored seed fingerprint:
     * the fingerprint is per wallet, so a stale or foreign cached address can
     * carry a matching fingerprint and still receive into a mailbox this
     * wallet cannot read. The proof is cached per address (process + prefs) so
     * the bounded key scan runs once, not on every load. A failed proof mints
     * fresh instead of displaying the address. Caller holds [mutex].
     */
    private suspend fun arkAddressSeedBindingOk(
        w: Wallet,
        walletId: String?,
        address: String,
    ): Boolean {
        if (walletId.isNullOrBlank() || address.isBlank()) return true
        val normalized = address.trim().lowercase(Locale.US)
        if (normalized in verifiedReceiveAddresses) return true
        if (
            secureStorage.getArkVerifiedReceiveAddress(walletId)
                ?.equals(normalized, ignoreCase = true) == true
        ) {
            verifiedReceiveAddresses.add(normalized)
            verifiedReceiveWallets.add(walletId)
            return true
        }
        val liveFp =
            try {
                w.fingerprint().trim().takeIf { it.isNotEmpty() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        if (!addressOwnedByLoadedWallet(w, walletId, address)) {
            rejectForeignCachedAddress(walletId)
            return false
        }
        secureStorage.setArkVerifiedReceiveAddress(walletId, normalized)
        if (liveFp != null) {
            secureStorage.setArkReceiveAddressSeedFp(walletId, liveFp)
        }
        verifiedReceiveAddresses.add(normalized)
        verifiedReceiveWallets.add(walletId)
        SecureLog.w(TAG, "Ark receive address ownership verified by derivation")
        return true
    }

    /**
     * True when [address] is derived from the loaded wallet's seed.
     *
     * Used only when the stored seed-binding fingerprint cannot prove it
     * (missing binding or unavailable live fingerprint). Bounded [Wallet.peekAddress]
     * scan - derivation only, no minting - up to the highest key index this
     * install could have revealed. A false result means the cached address
     * belongs to another seed and must never be shown as this wallet's receive
     * address: payments to it land in a mailbox this wallet cannot read.
     *
     * Caller holds [mutex].
     */
    private suspend fun addressOwnedByLoadedWallet(
        w: Wallet,
        walletId: String,
        address: String,
    ): Boolean {
        val target = address.trim().lowercase(Locale.US)
        if (target.isBlank()) return false
        val peek: suspend (Int) -> String? = { idx ->
            try {
                w.peekAddress(idx.toUInt()).trim().lowercase(Locale.US)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        suspend fun scan(upper: Int): Boolean {
            var i = 0
            while (i <= upper) {
                val candidate = peek(i) ?: break
                if (candidate.isNullOrBlank()) break
                if (candidate == target) return true
                i++
            }
            return false
        }
        val recordedMax = secureStorage.getArkMaxRevealedKeyIndex(walletId)
        if (recordedMax >= 0) {
            val upper =
                (recordedMax + VTXO_KEY_RESTORE_ALLOC_EXTRA)
                    .coerceAtMost(VTXO_KEY_RESTORE_SCAN_CAP)
            if (scan(upper)) return true
        }
        // A legacy address may have been revealed without its index being
        // recorded. One spare mint gives the exact live counter; derivation is
        // deterministic, so it cannot change which address the cached address
        // maps to. Only reached when the recorded range did not match.
        val counter =
            runCatching { w.newAddressWithIndex().index.toInt() }
                .getOrNull()
                ?.coerceAtMost(VTXO_KEY_RESTORE_SCAN_CAP)
                ?: return false
        return counter >= 0 && scan(counter)
    }

    /** Drop a cached receive address whose ownership could not be proven. */
    private fun rejectForeignCachedAddress(walletId: String) {
        verifiedReceiveWallets.remove(walletId)
        secureStorage.clearArkReceiveAddress(walletId)
        _receiveState.value = ArkReceiveState.Loading
        _arkState.value = _arkState.value.copy(currentAddress = null)
        SecureLog.w(
            TAG,
            "Ark cached receive address failed seed ownership - minting fresh",
        )
        _events.tryEmit(ArkEvent.ForeignReceiveAddressRejected)
    }

    /**
     * Every address this wallet lineage ever showed or touched, from durable prefs.
     * Used after a session-DB wipe to find which VTXO key indices must be re-derived
     * (current receive address, labeled addresses, journal/cache movement addresses).
     */
    private fun collectKnownArkAddresses(walletId: String): Set<String> {
        fun norm(value: String?) = value?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
        val out = HashSet<String>()
        norm(secureStorage.getArkReceiveAddress(walletId))?.let(out::add)
        runCatching { secureStorage.getUsedArkReceiveAddresses(walletId) }.getOrDefault(emptySet())
            .forEach { norm(it)?.let(out::add) }
        runCatching { secureStorage.getAllArkAddressLabels(walletId).keys }.getOrDefault(emptySet())
            .forEach { norm(it)?.let(out::add) }
        fun addMovements(movements: List<ArkMovement>) {
            movements.forEach { movement ->
                movement.receivedOnAddresses.forEach { norm(it)?.let(out::add) }
                movement.sentToAddresses.forEach { norm(it)?.let(out::add) }
            }
        }
        runCatching { addMovements(secureStorage.getArkMovementJournal(walletId)) }
        runCatching {
            secureStorage.getArkWalletStateCache(walletId)?.movements?.let(::addMovements)
        }
        return out
    }

    /**
     * Re-derive + store VTXO keys up to the highest previously revealed index.
     * A session-DB wipe (mailbox rescan, reinstall, cache eviction) drops Bark's
     * key table; Bark's receive path trusts DB keys only and seed recovery cannot
     * rebuild keys for payments this instance never processed - without this, the
     * mailbox replay refuses them as unowned and stalls (invisible forever, and a
     * rescan cannot fix it). Derivation is deterministic per seed, so re-minting
     * reproduces the exact original addresses. Caller holds [mutex].
     */
    private suspend fun restoreVtxoKeysLocked(w: Wallet, walletId: String) {
        val known = collectKnownArkAddresses(walletId)
        // Authoritative floor - every mint records its index, independent of
        // footprint pruning (journal cap, used-address cap). Footprints cover
        // installs predating the recording.
        val recordedMax = secureStorage.getArkMaxRevealedKeyIndex(walletId)
        if (known.isEmpty() && recordedMax < 0) return
        // Read the live mint counter with one spare mint - Bark derives
        // deterministically per seed, so indices 0..counter reproduce the exact
        // original addresses. This bounds the re-derivation scan precisely.
        val counter =
            try {
                w.newAddressWithIndex().index.toInt().also { secureStorage.recordArkRevealedKeyIndex(walletId, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SecureLog.w(TAG, "Ark VTXO key restore - counter read failed - ${publicError(e)}")
                return
            }
        if (counter < 0) return
        val peek: suspend (Int) -> String? = { idx: Int ->
            try {
                w.peekAddress(idx.toUInt())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        val scanMax = counter.coerceAtMost(VTXO_KEY_RESTORE_SCAN_CAP)
        val footprintTarget = planVtxoKeyRestore(known, scanMax, peek)
        // The recorded max is authoritative for this install; footprints cover
        // installs predating the recording. A foreign lineage matches neither
        // (no shared addresses, no recorded max) and mints nothing further.
        val target = maxOf(footprintTarget, recordedMax)
        if (target < 0) {
            SecureLog.w(
                TAG,
                "Ark VTXO key restore - no known address re-derived " +
                    "(known=${known.size} counter=$counter)",
            )
            return
        }
        check(target <= VTXO_KEY_RESTORE_ALLOC_CAP - VTXO_KEY_RESTORE_ALLOC_EXTRA) {
            localizedString(R.string.ark_mailbox_recovery_not_applied)
        }
        val goal = target + VTXO_KEY_RESTORE_ALLOC_EXTRA
        // Counter already sits past the counter-read mint; its index is known.
        var lastIndex = counter
        var minted = 1
        while (lastIndex < goal && minted <= VTXO_KEY_RESTORE_ALLOC_CAP) {
            // mintArkAddressLocked records each re-derived index durably.
            val mintedAddress = mintArkAddressLocked(w, walletId) ?: break
            minted++
            lastIndex = mintedAddress.index.toInt()
        }
        check(lastIndex >= goal) { localizedString(R.string.ark_mailbox_recovery_not_applied) }
        SecureLog.w(
            TAG,
            "Ark VTXO key restore - known=${known.size} target=$target minted=$minted lastIndex=$lastIndex",
        )
    }

    /**
     * Return a cached unused Ark address, or generate a new one when [forceNew] or used.
     * Must run under [mutex].
     */
    private suspend fun resolveUnusedArkAddressLocked(
        w: Wallet,
        walletId: String?,
        forceNew: Boolean,
    ): String? {
        if (!forceNew) {
            val cached =
                _arkState.value.currentAddress?.takeIf { it.isNotBlank() }
                    ?: walletId?.let { secureStorage.getArkReceiveAddress(it) }
            if (!cached.isNullOrBlank() && !isAddressUsed(cached, walletId = walletId)) {
                // Never hand out an address minted under a different seed - it would
                // receive into a mailbox this wallet never polls (silent stranding).
                // Mismatches fall through to a fresh mint below (never marked used
                // under this wallet - it is not ours).
                if (arkAddressSeedBindingOk(w, walletId, cached)) {
                    if (walletId != null) secureStorage.setArkReceiveAddress(walletId, cached)
                    return cached
                }
                SecureLog.w(TAG, "Ark cached receive address failed seed binding - minting fresh")
            } else if (
                !cached.isNullOrBlank() && walletId != null &&
                isAddressUsed(cached, walletId = walletId)
            ) {
                secureStorage.markArkReceiveAddressUsed(walletId, cached)
            }
        }
        // Generate until unused (cap avoids infinite loop if history is noisy).
        repeat(16) {
            val fresh = mintArkAddressLocked(w, walletId)?.address ?: return null
            if (!isAddressUsed(fresh, walletId = walletId)) {
                if (walletId != null) secureStorage.setArkReceiveAddress(walletId, fresh)
                return fresh
            }
            if (walletId != null) {
                secureStorage.markArkReceiveAddressUsed(walletId, fresh)
            }
        }
        return mintArkAddressLocked(w, walletId)?.address?.also { fresh ->
            if (walletId != null && fresh.isNotBlank()) {
                secureStorage.setArkReceiveAddress(walletId, fresh)
            }
        }
    }

    /**
     * Return a cached unused Bark on-chain deposit address, or generate when [forceNew]/used.
     * Must run under [mutex].
     */
    private suspend fun resolveUnusedBitcoinDepositAddressLocked(forceNew: Boolean): String? {
        val walletId = _loadedWalletId.value
        val onchain = onchainWallet ?: return null
        if (!forceNew) {
            val id = walletId
            val cached = id?.let { secureStorage.getArkOnchainDepositAddress(it) }
            if (!cached.isNullOrBlank() && !isAddressUsed(cached, walletId = id)) {
                return cached
            }
            if (id != null && !cached.isNullOrBlank()) {
                secureStorage.markArkOnchainDepositAddressUsed(id, cached)
            }
        }
        repeat(16) {
            val fresh =
                runCatching { onchain.newAddress() }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: return null
            if (!isAddressUsed(fresh, walletId = walletId)) {
                if (walletId != null) secureStorage.setArkOnchainDepositAddress(walletId, fresh)
                return fresh
            }
            if (walletId != null) {
                secureStorage.markArkOnchainDepositAddressUsed(walletId, fresh)
            }
        }
        return runCatching { onchain.newAddress() }.getOrNull()?.also { fresh ->
            if (walletId != null && !fresh.isNullOrBlank()) {
                secureStorage.setArkOnchainDepositAddress(walletId, fresh)
            }
        }
    }

    /**
     * After history is known, ensure cached Ark receive is unused; rotate if needed.
     */
    private suspend fun ensureReceiveAddressUnusedLocked(
        w: Wallet,
        walletId: String,
        movements: List<ArkMovement>,
        preferredArk: String?,
    ): String? {
        val current =
            preferredArk?.takeIf { it.isNotBlank() }
                ?: secureStorage.getArkReceiveAddress(walletId)
                ?: return null
        if (!isAddressUsed(current, movements = movements, walletId = walletId)) return current
        secureStorage.markArkReceiveAddressUsed(walletId, current)
        return resolveUnusedArkAddressLocked(w, walletId, forceNew = true)
    }

    /** If receive UI is showing a now-used address, advance it to a fresh unused one. */
    private suspend fun advanceOpenReceiveIfAddressUsedLocked() {
        val ready = _receiveState.value as? ArkReceiveState.Ready ?: return
        val shown = ready.paymentRequest.trim()
        if (shown.isEmpty()) return
        val walletId = _loadedWalletId.value
        when (ready.kind) {
            ArkReceiveKind.ARK_ADDRESS -> {
                if (!isAddressUsed(shown, walletId = walletId)) return
                val w = wallet ?: return
                if (walletId != null) secureStorage.markArkReceiveAddressUsed(walletId, shown)
                val next = resolveUnusedArkAddressLocked(w, walletId, forceNew = true) ?: return
                _receiveState.value =
                    ArkReceiveState.Ready(
                        kind = ArkReceiveKind.ARK_ADDRESS,
                        paymentRequest = next,
                    )
                _arkState.value = _arkState.value.copy(currentAddress = next)
            }
            ArkReceiveKind.BITCOIN_ADDRESS -> {
                if (!isAddressUsed(shown, walletId = walletId)) return
                if (walletId != null) {
                    secureStorage.markArkOnchainDepositAddressUsed(walletId, shown)
                }
                val next = resolveUnusedBitcoinDepositAddressLocked(forceNew = true) ?: return
                _receiveState.value =
                    ArkReceiveState.Ready(
                        kind = ArkReceiveKind.BITCOIN_ADDRESS,
                        paymentRequest = next,
                    )
            }
            ArkReceiveKind.BOLT11_INVOICE -> Unit
        }
    }

    /**
     * Stamp [pendingSendDestination] onto the newest matching outbound movement.
     * History is typically oldest-first - always prefer highest movement id / last match.
     */
    private fun attachPendingSendDestinationLocked(walletId: String) {
        if (pendingSendDestination.isNullOrBlank()) return
        val updated = attachPendingSendDestinationToList(walletId, _arkState.value.movements)
        if (updated !== _arkState.value.movements) {
            _arkState.value = _arkState.value.copy(movements = updated)
        }
    }

    /**
     * Stamp [pendingSendDestination] onto the movement Bark returned for the send.
     * bark 0.8.0 returns a movement id from arkoor sends/offboards, so use it when
     * present; the legacy amount/time heuristic is only a fallback.
     */
    private fun attachPendingSendDestinationToList(
        walletId: String,
        movements: List<ArkMovement>,
    ): List<ArkMovement> {
        val dest = pendingSendDestination?.takeIf { it.isNotBlank() } ?: return movements
        val metadata =
            CompletedSendMetadata(
                kind = pendingSendKind ?: ArkPayKind.ARKOOR,
                dest = dest,
                amount = pendingSendAmountSats,
                label = null,
                walletId = walletId,
                movementId = pendingSendMovementId,
            )
        val updated = attachCompletedSendDestinationToList(metadata, movements)
        if ((metadata.movementId ?: 0) > 0 || updated !== movements) {
            clearPendingSendLink()
        }
        return updated
    }

    /** Attach one captured send, independent of any later send's pending-link slot. */
    private fun attachCompletedSendDestinationLocked(metadata: CompletedSendMetadata) {
        if (metadata.walletId == null ||
            (metadata.kind != ArkPayKind.ARKOOR && metadata.kind != ArkPayKind.ONCHAIN)
        ) {
            return
        }
        val movements = _arkState.value.movements
        val updated = attachCompletedSendDestinationToList(metadata, movements)
        if (updated !== movements) {
            _arkState.value = _arkState.value.copy(movements = updated)
        }
        if (((metadata.movementId ?: 0) > 0 || updated !== movements) &&
            pendingSendDestination?.equals(metadata.dest, ignoreCase = true) == true &&
            pendingSendMovementId == metadata.movementId
        ) {
            clearPendingSendLink()
        }
    }

    private fun attachCompletedSendDestinationToList(
        metadata: CompletedSendMetadata,
        movements: List<ArkMovement>,
    ): List<ArkMovement> {
        val walletId = metadata.walletId ?: return movements
        val dest = metadata.dest.takeIf { it.isNotBlank() } ?: return movements
        val movementId = metadata.movementId
        if (movementId != null && movementId > 0) {
            // Persist by id even when history has not painted the row yet; the
            // stored destination is applied when the movement appears.
            secureStorage.setArkMovementDestination(walletId, movementId, dest)
            return movements.map { movement ->
                if (movement.id == movementId) {
                    movement.copy(sentToAddresses = listOf(dest))
                } else {
                    movement
                }
            }
        }
        val amount = metadata.amount
        val candidates =
            movements.filter { movement ->
                movement.effectiveBalanceSats < 0L &&
                    when (metadata.kind) {
                        ArkPayKind.ARKOOR ->
                            (
                                movement.sentToAddresses.isEmpty() ||
                                    movement.sentToAddresses.any {
                                        it.equals(metadata.dest, ignoreCase = true)
                                    }
                            ) &&
                                movement.paymentHash.isNullOrBlank() &&
                                movement.lightningInvoice.isNullOrBlank() &&
                                !movement.subsystemName.lowercase(Locale.US).contains("board") &&
                                !movement.subsystemKind.lowercase(Locale.US).contains("board")
                        ArkPayKind.ONCHAIN ->
                            movement.onchainTxids.isNotEmpty() ||
                                movement.subsystemName.lowercase(Locale.US).let {
                                    it.contains("offboard") || it.contains("onchain") || it.contains("bitcoin")
                                }
                        else -> false
                    }
            }
        // Prefer newest (highest id); Bark ids increase. Fall back to last in list.
        val newest =
            if (amount != null && amount > 0L) {
                candidates
                    .filter { kotlin.math.abs(it.effectiveBalanceSats) == amount }
                    .maxByOrNull { it.id }
                    ?: candidates
                        .filter {
                            kotlin.math.abs(kotlin.math.abs(it.effectiveBalanceSats) - amount) <= 2L
                        }
                        .maxByOrNull { it.id }
                    ?: candidates.maxByOrNull { it.id }
            } else {
                candidates.maxByOrNull { it.id }
            } ?: return movements
        secureStorage.setArkMovementDestination(walletId, newest.id, dest)
        return movements.map { movement ->
            if (movement.id == newest.id) {
                movement.copy(sentToAddresses = listOf(dest))
            } else {
                movement
            }
        }
    }

    private fun clearPendingSendLink() {
        pendingSendDestination = null
        pendingSendAmountSats = null
        pendingSendKind = null
        pendingSendMovementId = null
    }

    private fun Movement.toArkMovement(
        label: String?,
        storedDestination: String? = null,
        storedTxid: String? = null,
    ): ArkMovement {
        val parsed = parseMovementMetadata(metadataJson)
        val isLightning =
            !paymentHash.isNullOrBlank() ||
                !lightningInvoice.isNullOrBlank() ||
                !lightningOffer.isNullOrBlank() ||
                listOf(subsystemName, subsystemKind)
                    .joinToString(" ")
                    .lowercase(Locale.US)
                    .let { blob ->
                        blob.contains("lightning") ||
                            blob.contains("bolt") ||
                            blob.contains("lnurl") ||
                            blob.contains("invoice")
                    }
        // Payment hashes are 64-hex and must not be treated as on-chain txids.
        val onchainTxids =
            if (isLightning) {
                emptyList()
            } else {
                parsed.txids.filterNot { txid ->
                    paymentHash?.equals(txid, ignoreCase = true) == true
                }
            }
        // Bark address lists are often empty for ARKOOR; fall back to metadata + Ibis-stored dest.
        // Bark 0.8 FFI serializes each destination as a JSON object
        // ({"type":"ark","value":"ark1..."}), so unwrap those before validation.
        val barkSent =
            ArkDepositPolicy.normalizeMovementDestinationEntries(sentToAddresses)
                .filter(::looksLikeUsableAddressField)
        val barkReceived =
            ArkDepositPolicy.normalizeMovementDestinationEntries(receivedOnAddresses)
                .filter(::looksLikeUsableAddressField)
        val metaAddrs = parsed.addresses.filter(::looksLikeUsableAddressField)
        val dest = storedDestination?.trim()?.takeIf { looksLikeUsableAddressField(it) }
        val isSend = effectiveBalanceSats < 0L
        val sent =
            when {
                barkSent.isNotEmpty() -> barkSent
                isSend && dest != null -> listOf(dest)
                isSend && metaAddrs.isNotEmpty() -> metaAddrs
                else -> emptyList()
            }
        val received =
            when {
                // Prefer genuine Bark / metadata addresses only. The Ibis-stored
                // destination is the *send* destination and its id is keyed to a
                // Bark movement id, which restarts when a session DB is recreated.
                // Reusing it here mislabels a later receive with the counterparty's
                // address (and would mark the wrong address as used).
                barkReceived.isNotEmpty() -> barkReceived
                !isSend && metaAddrs.isNotEmpty() -> metaAddrs
                else -> emptyList()
            }
        return ArkMovement(
            id = id.toInt(),
            status = status,
            subsystemName = subsystemName,
            subsystemKind = subsystemKind,
            intendedBalanceSats = intendedBalanceSats,
            effectiveBalanceSats = effectiveBalanceSats,
            offchainFeeSats = offchainFeeSats.toLong(),
            sentToAddresses = sent,
            receivedOnAddresses = received,
            createdAt = createdAt,
            updatedAt = updatedAt,
            completedAt = completedAt,
            paymentHash = paymentHash,
            lightningInvoice = lightningInvoice,
            lightningOffer = lightningOffer,
            label = label,
            metadataJson = metadataJson.takeIf { it.isNotBlank() },
            onchainTxids =
                if (isLightning || storedTxid.isNullOrBlank()) {
                    onchainTxids
                } else {
                    (onchainTxids + storedTxid.trim().lowercase(Locale.US)).distinct()
                },
            inputVtxoIds = inputVtxoIds.ifEmpty { parsed.inputVtxoIds },
            outputVtxoIds = outputVtxoIds.ifEmpty { parsed.outputVtxoIds },
            onchainFeeSats = if (isLightning) null else parsed.onchainFeeSats,
        )
    }

    /**
     * Board txid from a Bark board movement's metadata (`chain_anchor: "<txid>:vout"`).
     * This is the tx the ASP waits on for `required_board_confirmations`.
     */
    private fun boardAnchorTxid(metadataJson: String?): String? {
        if (metadataJson.isNullOrBlank()) return null
        return runCatching {
            org.json.JSONObject(metadataJson)
                .optString("chain_anchor")
                .trim()
                .substringBefore(':')
                .lowercase(Locale.US)
                .takeIf { it.length == 64 }
        }.getOrNull()
    }

    /**
     * Bark on-chain deposit addresses Ibis has handed out or crawled for this
     * wallet (lowercase). A genuine manual-board deposit input spends an output
     * at one of these; a single-tx Swap board's inputs spend parent L1 UTXOs at
     * L1 wallet addresses, which are never in this set.
     */
    private fun knownArkDepositAddresses(
        walletId: String,
        extraAddresses: Collection<String> = emptyList(),
    ): Set<String> =
        (
            secureStorage.getArkOnchainDepositAddressHistory(walletId) +
                listOfNotNull(secureStorage.getArkOnchainDepositAddress(walletId)) +
                secureStorage.getUsedArkOnchainDepositAddresses(walletId) +
                extraAddresses
        ).map { it.trim().lowercase(Locale.US) }.filter { it.isNotEmpty() }.toSet()

    /**
     * Record the deposit/board tx pairing for manual (two-tx) boards. The Swap
     * flow is single-tx (its funding txid is recorded via [recordBoardFundingTxid])
     * and must stay one history row, so anything tied to a recorded funding txid
     * is skipped. Runs once per board txid; the pairing is then used to paint the
     * deposit row separately after the board completes and to title the board row.
     */
    private fun archiveManualBoardFundings(
        walletId: String,
        history: List<Movement>,
        fundingTxids: List<String>,
    ) {
        val recorded = fundingTxids.map { it.lowercase(Locale.US) }.toSet()
        val known = secureStorage.getArkBoardFundings(walletId).mapTo(HashSet()) { it.boardTxid }
        val candidates =
            history
                .asSequence()
                .filter { movement ->
                    val blob = "${movement.subsystemName} ${movement.subsystemKind}".lowercase(Locale.US)
                    blob.contains("board") && !blob.contains("offboard")
                }
                .sortedByDescending { it.id.toLong() }
                .take(5)
                .toList()
        for (movement in candidates) {
            val boardTxid =
                boardAnchorTxid(movement.metadataJson)
                    ?: parseMovementMetadata(movement.metadataJson)
                        .txids
                        .firstOrNull { it.length == 64 && it !in recorded }
                    ?: continue
            if (boardTxid in recorded || boardTxid in known) continue
            if (boardTxid in probedManualBoardTxids) continue
            val boardTx = fetchEsploraTransaction(boardTxid) ?: continue
            // Only a fetched tx counts as probed - a pre-broadcast lookup miss
            // must not burn this board's one probe for the process lifetime.
            probedManualBoardTxids.add(boardTxid)
            val input = boardTx.optJSONArray("vin")?.optJSONObject(0) ?: continue
            val prevout = input.optJSONObject("prevout") ?: continue
            val fundingTxid = input.optString("txid").trim().lowercase(Locale.US)
            val fundingVout = input.optInt("vout", -1)
            val address = prevout.optString("scriptpubkey_address").trim()
            val valueSats = prevout.optLong("value", 0L)
            if (fundingTxid.length != 64 || fundingVout < 0 || valueSats <= 0L) continue
            // A manual board spends a Bark deposit UTXO. A single-tx Swap board
            // is the L1 funding tx itself - its first input is a parent L1 UTXO
            // at an L1 wallet address, and pairing it here paints a phantom
            // "Received" row next to the real board row. The recorded-txid guard
            // alone misses boards probed before Ibis records the funding txid
            // (registration-to-broadcast window), so require a known deposit
            // address as well.
            val knownDeposits =
                knownArkDepositAddresses(
                    walletId,
                    history.flatMap { it.receivedOnAddresses },
                )
            if (!ArkDepositPolicy.isKnownDepositInput(address, knownDeposits)) continue
            // The board tx spends the deposit. A recorded funding txid means the
            // Swap flow initiated this board - keep it a single history line.
            if (fundingTxid == boardTxid || fundingTxid in recorded) continue
            secureStorage.saveArkBoardFunding(
                walletId,
                ArkBoardFunding(
                    fundingTxid = fundingTxid,
                    fundingVout = fundingVout,
                    boardTxid = boardTxid,
                    amountSats = valueSats,
                    depositAddress = address.takeIf { it.isNotBlank() },
                    createdAt = movement.createdAt,
                ),
            )
        }
    }

    /** Tag a Bark board movement with its manual-board deposit/board pairing. */
    private fun annotateManualBoardMovement(
        movement: ArkMovement,
        metadataJson: String?,
        fundingsByBoard: Map<String, ArkBoardFunding>,
    ): ArkMovement {
        if (!ArkDepositPolicy.isBoardDepositMovement(movement)) return movement
        val boardTxid =
            movement.boardTxid?.trim()?.lowercase(Locale.US)
                ?: boardAnchorTxid(metadataJson)
                ?: movement.onchainTxids.singleOrNull()?.takeIf { it.length == 64 }
                ?: return movement
        val funding = fundingsByBoard[boardTxid] ?: return movement
        return movement.copy(
            boardTxid = funding.boardTxid,
            boardFundingTxid = funding.fundingTxid,
            onchainTxids = (listOf(funding.boardTxid) + movement.onchainTxids).distinct(),
        )
    }

    /**
     * Keep the manual-board deposit row after the board completes. A completed
     * board has no pending-board record and its deposit UTXO is spent, so the
     * live synthetic row disappears; this restores it from the persisted pairing.
     */
    private fun addManualBoardFundingRows(
        walletId: String,
        movements: List<ArkMovement>,
    ): List<ArkMovement> {
        // Skip pairings tied to a recorded Swap funding txid (single-tx boards
        // archived by mistake) - their deposit row is a phantom duplicate.
        val recordedFunding =
            secureStorage.getArkFundingTxids(walletId).map { it.lowercase(Locale.US) }.toSet()
        val fundings =
            secureStorage.getArkBoardFundings(walletId).filter { funding ->
                funding.boardTxid.lowercase(Locale.US) !in recordedFunding &&
                    funding.fundingTxid.lowercase(Locale.US) !in recordedFunding
            }
        if (fundings.isEmpty()) return movements
        val boardTxids = fundings.mapTo(HashSet()) { it.boardTxid }
        val existingDepositTxids =
            movements
                .asSequence()
                .filter { movement ->
                    // The annotated board row is not the deposit row.
                    movement.onchainTxids.none { it.lowercase(Locale.US) in boardTxids }
                }
                .flatMap { it.onchainTxids.asSequence() }
                .map { it.lowercase(Locale.US) }
                .toSet()
        val rows =
            fundings.mapNotNull { funding ->
                if (funding.fundingTxid in existingDepositTxids) return@mapNotNull null
                ArkMovement(
                    id =
                        ArkDepositPolicy.pendingOnchainOutpointMovementId(
                            funding.fundingTxid,
                            funding.fundingVout,
                        ),
                    status = "completed",
                    subsystemName = "Bitcoin",
                    subsystemKind = "board-funding",
                    intendedBalanceSats = funding.amountSats,
                    effectiveBalanceSats = funding.amountSats,
                    offchainFeeSats = 0L,
                    receivedOnAddresses = listOfNotNull(funding.depositAddress),
                    createdAt = funding.createdAt,
                    updatedAt = funding.createdAt,
                    completedAt = funding.createdAt,
                    onchainTxids = listOf(funding.fundingTxid),
                )
            }
        return if (rows.isEmpty()) movements else movements + rows
    }

    /**
     * Bark exposes on-chain balance and pending boards separately from movement history.
     * Keep unboarded deposits visible as a synthetic inbound row until Bark publishes a
     * board movement for the same funding - including after older boards already exist
     * (self-fund Ark→own deposit must show Sent + Received).
     */
    private fun addPendingOnchainDepositMovement(
        walletId: String,
        movements: List<ArkMovement>,
        previousMovements: List<ArkMovement>,
        confirmedSats: Long,
        pendingSats: Long,
        pendingBoardSats: Long,
        pendingBoards: List<uniffi.bark.PendingBoard>,
        depositAddress: String?,
        fundingTxids: List<String> = emptyList(),
        chainDetails: ArkDepositChainDetails? = null,
        onchainUtxos: List<ArkOnchainUtxo> = emptyList(),
        requiredBoardConfirmations: Int = DEFAULT_BOARD_CONFIRMATIONS,
    ): List<ArkMovement> {
        // Annotate only board rows that match this funding/board txid (never all boards).
        val annotated =
            if (chainDetails == null) {
                movements
            } else {
                val fundingKey = chainDetails.fundingTxid.trim().lowercase(Locale.US)
                val boardKey = chainDetails.boardTxid?.trim()?.lowercase(Locale.US)
                // Exactly one board in flight + one unfinished board row of the same
                // amount - Bark's movement often omits the board txid, so matching only
                // by onchainTxids would leave the row stuck at "Pending 0/N".
                val singleBoard = pendingBoards.singleOrNull()
                movements.map { movement ->
                    if (!ArkDepositPolicy.isBoardDepositMovement(movement)) return@map movement
                    val chainIds = ArkDepositPolicy.movementChainTxids(movement)
                    val amountMatchesSingleBoard =
                        singleBoard != null &&
                            movement.boardTxid.isNullOrBlank() &&
                            movement.completedAt.isNullOrBlank() &&
                            movement.displayBalanceSats() == singleBoard.amountSats.toLong()
                    val matches =
                        (fundingKey.length == 64 && fundingKey in chainIds) ||
                            (boardKey != null && boardKey.length == 64 && boardKey in chainIds) ||
                            amountMatchesSingleBoard
                    if (!matches) {
                        movement
                    } else {
                        movement.copy(
                            receivedOnAddresses =
                                listOfNotNull(
                                    chainDetails.address.takeIf { it.isNotBlank() },
                                ).ifEmpty { movement.receivedOnAddresses },
                            onchainTxids =
                                listOfNotNull(
                                    chainDetails.fundingTxid.takeIf { it.length == 64 },
                                ).ifEmpty { movement.onchainTxids },
                            boardTxid = chainDetails.boardTxid ?: movement.boardTxid,
                            fundingConfirmations = chainDetails.fundingConfirmations,
                            boardConfirmations = chainDetails.boardConfirmations,
                            requiredBoardConfirmations = requiredBoardConfirmations,
                        )
                    }
                }
            }

        val onchainTotal = (confirmedSats + pendingSats).coerceAtLeast(0L)
        val pendingBoardTotal =
            pendingBoards.sumOf { it.amountSats.toLong() }.coerceAtLeast(pendingBoardSats)
        val now = Instant.now().toString()
        val boardTxid = chainDetails?.boardTxid ?: pendingBoards.firstOrNull()?.txid?.trim()
        val boardVtxoIds = pendingBoards.map { it.vtxoId }.filter { it.isNotBlank() }
        val recordedFundingTxids = fundingTxids.map { it.lowercase(Locale.US) }.toSet()
        // Manual (two-tx) board: persist the deposit/board pairing so both rows
        // survive completion. Swap boards are single-tx and stay one row.
        val chainBoard = chainDetails?.boardTxid?.trim()?.lowercase(Locale.US)
        val chainFunding = chainDetails?.fundingTxid?.trim()?.lowercase(Locale.US)
        if (chainBoard != null && chainBoard.length == 64 &&
            chainFunding != null && chainFunding.length == 64 &&
            chainBoard != chainFunding &&
            chainBoard !in recordedFundingTxids && chainFunding !in recordedFundingTxids &&
            // Genuine manual boards spend a Bark deposit output; a single-tx
            // board's chain details point at a parent L1 UTXO instead.
            ArkDepositPolicy.isKnownDepositInput(
                chainDetails.address,
                knownArkDepositAddresses(walletId, onchainUtxos.map { it.address }),
            )
        ) {
            secureStorage.saveArkBoardFunding(
                walletId,
                ArkBoardFunding(
                    fundingTxid = chainFunding,
                    fundingVout = chainDetails.fundingVout,
                    boardTxid = chainBoard,
                    amountSats = chainDetails.amountSats,
                    depositAddress = chainDetails.address.takeIf { it.isNotBlank() },
                    createdAt = now,
                ),
            )
        }
        val manualBoardFundingTxids =
            secureStorage.getArkBoardFundings(walletId).mapTo(HashSet()) { it.fundingTxid }

        // One history row per unspent deposit UTXO (0-conf included).
        val depositUtxos =
            onchainUtxos.filter { it.amountSats > 0L }.ifEmpty {
                val chainAmt = chainDetails?.amountSats?.takeIf { it > 0L }
                val fallbackAmt = chainAmt ?: maxOf(onchainTotal, pendingBoardTotal)
                if (fallbackAmt <= 0L) {
                    emptyList()
                } else {
                    val confs = chainDetails?.fundingConfirmations ?: if (confirmedSats > 0L) 1 else 0
                    listOf(
                        ArkOnchainUtxo(
                            txid = chainDetails?.fundingTxid.orEmpty(),
                            vout = chainDetails?.fundingVout ?: 0,
                            amountSats = fallbackAmt,
                            confirmations = confs.coerceAtLeast(0),
                            address =
                                chainDetails?.address
                                    ?: depositAddress.orEmpty(),
                            isConfirmed = confs > 0 || confirmedSats > 0L,
                        ),
                    )
                }
            }

        // Drop all prior synthetic pending deposits; rebuild from live UTXOs.
        val withoutSynthetics =
            annotated.filterNot { ArkDepositPolicy.isSyntheticPendingOnchainDeposit(it) }

        if (depositUtxos.isEmpty()) {
            return withoutSynthetics
        }

        val previousByOutpoint =
            (previousMovements + annotated)
                .filter { ArkDepositPolicy.isSyntheticPendingOnchainDeposit(it) }
                .associateBy { m ->
                    val tx = m.onchainTxids.firstOrNull()?.lowercase(Locale.US).orEmpty()
                    // Prefer outpoint id match; fall back to funding txid key.
                    if (tx.length == 64) tx else m.id.toString()
                }

        val syntheticRows =
            depositUtxos.mapNotNull { utxo ->
                val fundingTxid = utxo.txid.trim().lowercase(Locale.US)
                val isManualBoard = fundingTxid.length == 64 && fundingTxid in manualBoardFundingTxids
                // Skip if Bark already published a real board for this funding tx.
                // Manual boards keep their own deposit row - the board tx is a
                // separate line.
                if (
                    !isManualBoard &&
                    fundingTxid.length == 64 &&
                    withoutSynthetics.any { m ->
                        ArkDepositPolicy.isBoardDepositMovement(m) &&
                            !ArkDepositPolicy.isSyntheticPendingOnchainDeposit(m) &&
                            fundingTxid in ArkDepositPolicy.movementChainTxids(m)
                    }
                ) {
                    return@mapNotNull null
                }
                val movementId =
                    if (fundingTxid.length == 64) {
                        ArkDepositPolicy.pendingOnchainOutpointMovementId(fundingTxid, utxo.vout)
                    } else {
                        ArkDepositPolicy.PENDING_ONCHAIN_DEPOSIT_MOVEMENT_ID
                    }
                val previous =
                    previousByOutpoint[fundingTxid]
                        ?: previousByOutpoint[movementId.toString()]
                        ?: previousMovements.firstOrNull {
                            it.id == movementId ||
                                (
                                    fundingTxid.length == 64 &&
                                        fundingTxid in
                                        it.onchainTxids.map { t -> t.lowercase(Locale.US) }
                                )
                        }
                val amount = utxo.amountSats.coerceAtLeast(0L)
                val confs = utxo.confirmations.coerceAtLeast(0)
                val fundingConfirmed = utxo.isConfirmed && confs > 0
                val status =
                    when {
                        isManualBoard ->
                            if (fundingConfirmed) "completed" else "confirming"
                        pendingBoardTotal > 0L -> "boarding"
                        !fundingConfirmed -> "confirming"
                        else -> "pending"
                    }
                val address =
                    utxo.address.takeIf { it.isNotBlank() }
                        ?: chainDetails?.address?.takeIf { it.isNotBlank() }
                        ?: previous?.receivedOnAddresses?.firstOrNull()?.takeIf { it.isNotBlank() }
                        ?: depositAddress?.takeIf { it.isNotBlank() }
                ArkMovement(
                    id = movementId,
                    status = status,
                    subsystemName = "Bitcoin",
                    subsystemKind = if (isManualBoard) "board-funding" else "board",
                    intendedBalanceSats = amount,
                    effectiveBalanceSats = amount,
                    offchainFeeSats = 0L,
                    receivedOnAddresses = listOfNotNull(address),
                    createdAt = previous?.createdAt ?: now,
                    // Keep the first-sighting time for an unchanged synthetic row.
                    // Bumping it every refresh made the backup fingerprint churn
                    // (auto-snapshot every tick) and made the wallet look newer than
                    // its last backup forever, re-raising the backup popup.
                    updatedAt = previous?.updatedAt ?: now,
                    completedAt =
                        if (isManualBoard && fundingConfirmed) {
                            previous?.completedAt ?: now
                        } else {
                            null
                        },
                    onchainTxids =
                        listOfNotNull(fundingTxid.takeIf { it.length == 64 })
                            .ifEmpty { fundingTxids.map { it.lowercase(Locale.US) }.filter { it.length == 64 } },
                    outputVtxoIds = if (isManualBoard) emptyList() else boardVtxoIds,
                    boardTxid =
                        if (isManualBoard) null else boardTxid?.takeIf { it.length == 64 },
                    fundingConfirmations =
                        if (chainDetails?.fundingTxid?.equals(utxo.txid, ignoreCase = true) == true) {
                            chainDetails.fundingConfirmations
                        } else if (utxo.txid.isBlank()) {
                            // Synthetic row with no tx lookup: depth is unknown, not 0.
                            null
                        } else {
                            utxo.confirmations
                        },
                    boardConfirmations =
                        if (isManualBoard) null else chainDetails?.boardConfirmations,
                    requiredBoardConfirmations = requiredBoardConfirmations,
                )
            }

        if (syntheticRows.isEmpty()) return withoutSynthetics
        return syntheticRows + withoutSynthetics
    }

    private fun recoveredOnchainDepositsToMovements(
        walletId: String,
    ): List<ArkMovement> =
        secureStorage.getArkRecoveredOnchainDeposits(walletId)
            // One history row per recover sweep, even if older builds wrote one record
            // per painted funding UTXO.
            .distinctBy { deposit ->
                deposit.recoverTxid.trim().lowercase().ifBlank {
                    deposit.fundingTxid.trim().lowercase()
                }
            }
            .map { deposit ->
            val fundingKey =
                deposit.fundingTxid.trim().lowercase().ifBlank {
                    deposit.recoverTxid.trim().lowercase()
                }
            val onchainTxids =
                listOf(deposit.fundingTxid, deposit.recoverTxid)
                    .map { it.trim().lowercase() }
                    .filter { it.length == 64 }
                    .distinct()
            ArkMovement(
                id = ArkDepositPolicy.recoveredOnchainMovementId(fundingKey),
                status = ArkDepositPolicy.STATUS_RECOVERED_L1,
                subsystemName = "Bitcoin",
                subsystemKind = "board",
                intendedBalanceSats = deposit.amountSats,
                effectiveBalanceSats = deposit.amountSats,
                offchainFeeSats = 0L,
                sentToAddresses =
                    listOfNotNull(deposit.destinationAddress.takeIf { it.isNotBlank() }),
                receivedOnAddresses =
                    listOfNotNull(deposit.depositAddress?.takeIf { it.isNotBlank() }),
                createdAt = deposit.createdAt.ifBlank { deposit.recoveredAt },
                updatedAt = deposit.recoveredAt,
                completedAt = deposit.recoveredAt,
                onchainTxids = onchainTxids,
            )
        }

    private fun snapshotPendingDepositForRecoverLocked(): ArkMovement? {
        val synthetics =
            _arkState.value.movements.filter {
                ArkDepositPolicy.isSyntheticPendingOnchainDeposit(it)
            }
        if (synthetics.isEmpty()) return null
        // Recover sweeps all confirmed on-chain; snapshot largest for history amount/txid.
        return synthetics.maxByOrNull { it.effectiveBalanceSats }
    }

    private fun persistRecoveredOnchainDepositLocked(
        walletId: String?,
        destinationAddress: String,
        recoverTxid: String,
        snapshot: ArkMovement?,
        amountSats: Long,
        paintedUtxos: List<ArkOnchainUtxo> = emptyList(),
    ) {
        if (walletId.isNullOrBlank()) return
        val fundingTxid =
            snapshot?.onchainTxids?.firstOrNull { it.length == 64 }.orEmpty().ifBlank {
                // Prefer longest-known funding id from secure storage when synthetic row lacked it.
                secureStorage.getArkFundingTxids(walletId).lastOrNull().orEmpty()
            }
        // Suppress every painted funding output + the recover sweep itself, not just the
        // snapshot row - leftover recover change must never re-paint as a fresh deposit.
        val suppressTxids =
            (
                paintedUtxos.map { it.txid } +
                    listOfNotNull(
                        fundingTxid.takeIf { it.length == 64 },
                        recoverTxid.takeIf { it.length == 64 },
                    )
            )
        secureStorage.addArkRecoveredTxids(walletId, suppressTxids)
        val now = Instant.now().toString()
        secureStorage.saveArkRecoveredOnchainDeposit(
            walletId,
            ArkRecoveredOnchainDeposit(
                fundingTxid = fundingTxid.ifBlank { recoverTxid },
                amountSats = amountSats.coerceAtLeast(snapshot?.effectiveBalanceSats ?: 0L),
                destinationAddress = destinationAddress,
                recoverTxid = recoverTxid,
                depositAddress = snapshot?.receivedOnAddresses?.firstOrNull(),
                createdAt = snapshot?.createdAt ?: now,
                recoveredAt = now,
            ),
        )
    }

    private fun recoveredOnchainTxidsLocked(walletId: String): Set<String> =
        secureStorage.getArkRecoveredTxids(walletId) +
            secureStorage.getArkRecoveredOnchainDeposits(walletId)
                .flatMap { deposit ->
                    listOf(deposit.fundingTxid, deposit.recoverTxid)
                }
                .map { it.trim().lowercase() }
                .filter { it.length == 64 }

    private fun boardedOnchainTxidsLocked(
        walletId: String,
        previousMovements: List<ArkMovement>,
    ): Set<String> =
        (
            previousMovements +
                recoveredOnchainDepositsToMovements(walletId)
        ).filter { movement ->
            ArkDepositPolicy.isBoardDepositMovement(movement) &&
                !ArkDepositPolicy.isSyntheticPendingOnchainDeposit(movement) &&
                !ArkDepositPolicy.isRecoveredOnchainMovement(movement)
        }
            .flatMap { ArkDepositPolicy.movementChainTxids(it) }
            .toSet()

    private data class ArkDepositChainDetails(
        val fundingTxid: String,
        val fundingVout: Int,
        val address: String,
        val amountSats: Long,
        val fundingConfirmations: Int,
        val boardTxid: String?,
        val boardConfirmations: Int,
    )

    /**
     * Resolve actual Bitcoin details from Esplora. A pending-board tx spends the external
     * funding output, so its vin.prevout is authoritative for Received at / amount.
     */
    private fun resolveArkDepositChainDetails(
        walletId: String,
        pendingBoards: List<uniffi.bark.PendingBoard>,
        fallbackAmountSats: Long,
        tipHeight: Int?,
        knownUtxos: List<ArkOnchainUtxo> = emptyList(),
        /** Counterparty addresses (lowercase) that must never be treated as ours. */
        excludeAddresses: Set<String> = emptySet(),
    ): ArkDepositChainDetails? {
        // Live pending boards only - historical board txids resurrect already-boarded funding.
        val liveBoardTxids =
            pendingBoards
                .map { it.txid.trim().lowercase() }
                .filter { it.length == 64 }
                .distinct()
        val knownDeposits =
            knownArkDepositAddresses(walletId, knownUtxos.map { it.address })
        val recordedFunding =
            secureStorage.getArkFundingTxids(walletId).map { it.lowercase(Locale.US) }.toSet()
        // First recorded (single-tx Swap) board seen - its tx is the funding tx,
        // so there is no separate deposit input to resolve from its vin.
        var singleTxBoard: ArkDepositChainDetails? = null
        for (boardTxid in liveBoardTxids) {
            fetchEsploraTransaction(boardTxid)?.let { boardTx ->
                val boardStatus = boardTx.optJSONObject("status")
                // Store uncapped confs; UI caps only the X/required progress label.
                val boardConfirmations = esploraConfirmationCount(boardStatus, tipHeight)
                if (boardTxid in recordedFunding && singleTxBoard == null) {
                    singleTxBoard =
                        ArkDepositChainDetails(
                            fundingTxid = boardTxid,
                            fundingVout = 0,
                            address = "",
                            amountSats = fallbackAmountSats,
                            fundingConfirmations = boardConfirmations,
                            boardTxid = boardTxid,
                            boardConfirmations = boardConfirmations,
                        )
                    return@let
                }
                val inputs = boardTx.optJSONArray("vin")
                for (index in 0 until (inputs?.length() ?: 0)) {
                    val input = inputs?.optJSONObject(index) ?: continue
                    val prevout = input.optJSONObject("prevout") ?: continue
                    val address = prevout.optString("scriptpubkey_address").trim()
                    val amount = prevout.optLong("value", 0L)
                    val fundingTxid = input.optString("txid").trim()
                    val fundingVout = input.optInt("vout", -1)
                    if (
                        address.isNotBlank() &&
                        amount > 0L &&
                        fundingTxid.length == 64 &&
                        fundingVout >= 0
                    ) {
                        // Only a known Bark deposit address is remembered as one.
                        // A single-tx board probed before its funding txid was
                        // recorded points here at a parent L1 UTXO - remembering
                        // that L1 address pollutes the deposit crawl, and the
                        // pairing save downstream requires a known address too.
                        if (
                            ArkDepositPolicy.isKnownDepositInput(address, knownDeposits)
                        ) {
                            secureStorage.rememberArkOnchainDepositAddress(walletId, address)
                        }
                        val fundingStatus = fetchEsploraTransaction(fundingTxid)?.optJSONObject("status")
                        return ArkDepositChainDetails(
                            fundingTxid = fundingTxid,
                            fundingVout = fundingVout,
                            address = address,
                            amountSats = amount,
                            fundingConfirmations = esploraConfirmationCount(fundingStatus, tipHeight),
                            boardTxid = boardTxid,
                            boardConfirmations = boardConfirmations,
                        )
                    }
                }
            }
        }
        singleTxBoard?.let { return it }

        // Reuse UTXOs already listed this refresh - avoid a second address crawl.
        if (knownUtxos.isNotEmpty()) {
            val best =
                knownUtxos.minByOrNull {
                    kotlin.math.abs(it.amountSats - fallbackAmountSats)
                } ?: return null
            if (best.txid.length != 64 || best.amountSats <= 0L) return null
            return ArkDepositChainDetails(
                fundingTxid = best.txid,
                fundingVout = best.vout,
                address = best.address,
                amountSats = best.amountSats,
                fundingConfirmations = best.confirmations,
                boardTxid = null,
                boardConfirmations = 0,
            )
        }

        // Before Bark creates a board tx, only unspent deposit outputs (spent funding after
        // boardAll must not re-inflate on-chain paint / double the balance).
        val addresses =
            secureStorage.getArkOnchainDepositAddressHistory(walletId)
                .filter { it.trim().lowercase(Locale.US) !in excludeAddresses }
        val candidates =
            addresses.flatMap { address ->
                fetchEsploraAddressUtxos(address).mapNotNull { utxo ->
                    val txid = utxo.optString("txid").trim()
                    val vout = utxo.optInt("vout", -1)
                    val amount = utxo.optLong("value", 0L)
                    if (txid.length != 64 || vout < 0 || amount <= 0L) return@mapNotNull null
                    val status = utxo.optJSONObject("status")
                    ArkDepositChainDetails(
                        fundingTxid = txid,
                        fundingVout = vout,
                        address = address,
                        amountSats = amount,
                        fundingConfirmations = esploraConfirmationCount(status, tipHeight),
                        boardTxid = null,
                        boardConfirmations = 0,
                    )
                }
            }
        return candidates.minByOrNull { kotlin.math.abs(it.amountSats - fallbackAmountSats) }
    }

    private fun fetchEsploraTransaction(txid: String): org.json.JSONObject? =
        fetchEsploraJson("tx/$txid") as? org.json.JSONObject

    /**
     * Tri-state tx lookup for fund-recovery decisions - success(null) means the
     * provider definitively does not know the tx; failure means we could not
     * verify (offline, relay down, provider error). Callers must fail closed on
     * failure instead of treating it as "not broadcast".
     */
    private fun fetchEsploraTransactionChecked(txid: String): Result<org.json.JSONObject?> {
        val base = activeEsploraHttpBase()
        if (base.isBlank()) return Result.failure(IllegalStateException("No Esplora configured"))
        return runCatching {
            val request =
                Request.Builder()
                    .url("${base.trimEnd('/')}/tx/${txid.trim()}")
                    .header("Accept", "application/json")
                    .get()
                    .build()
            esploraHttpClient.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> null
                    !response.isSuccessful -> error("Esplora HTTP ${response.code}")
                    else -> {
                        val raw = response.body.stringWithLimit(InputLimits.MEDIUM_JSON_BYTES).takeIf { it.isNotBlank() }
                            ?: return@use null
                        org.json.JSONObject(raw)
                    }
                }
            }
        }
    }

    private fun fetchEsploraOutspend(
        txid: String,
        vout: Int,
    ): org.json.JSONObject? = fetchEsploraJson("tx/$txid/outspend/$vout") as? org.json.JSONObject

    private fun fetchEsploraAddressUtxos(
        address: String,
        force: Boolean = false,
    ): List<org.json.JSONObject> {
        val key = address.trim()
        if (key.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        if (!force) {
            esploraUtxoCache[key]?.let { cached ->
                val ttl =
                    if (cached.utxos.isEmpty()) {
                        ESPLORA_EMPTY_UTXO_CACHE_MS
                    } else {
                        ESPLORA_UTXO_CACHE_MS
                    }
                if (now - cached.fetchedAtMs <= ttl) return cached.utxos
            }
        }
        val array =
            fetchEsploraJson("address/$key/utxo") as? org.json.JSONArray ?: return emptyList()
        val utxos = List(array.length()) { index -> array.optJSONObject(index) }.filterNotNull()
        esploraUtxoCache[key] = CachedEsploraUtxos(fetchedAtMs = now, utxos = utxos)
        return utxos
    }

    /**
     * Fresh (uncached) unspent-output presence check for recover. `Result.failure`
     * means every deposit-address lookup failed, so callers must not treat it as
     * "spent". Success with an empty list means the provider answered for at
     * least one address and saw no unspent deposit outputs.
     */
    private fun liveOnchainDepositUtxos(walletId: String): Result<List<ArkOnchainUtxo>> {
        val external = externalOnchainAddresses(_arkState.value.movements)
        val addresses =
            secureStorage.getArkOnchainDepositAddressHistory(walletId)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filter { it.lowercase(Locale.US) !in external }
                .distinct()
                .take(RECOVER_ESPLORA_VERIFY_MAX_ADDRESSES)
        if (addresses.isEmpty()) return Result.success(emptyList())
        var answered = false
        val utxos = mutableListOf<ArkOnchainUtxo>()
        for (address in addresses) {
            val result = fetchEsploraAddressUtxosChecked(address)
            if (result.isFailure) continue
            answered = true
            utxos +=
                result.getOrThrow().mapNotNull { utxo ->
                    parseEsploraUtxoJson(utxo, address, tipHeight = null)
                }
        }
        return if (answered) {
            Result.success(utxos.distinctBy { it.outpoint })
        } else {
            Result.failure(IllegalStateException("Esplora unreachable"))
        }
    }

    private fun fetchEsploraAddressUtxosChecked(address: String): Result<List<org.json.JSONObject>> {
        val base = activeEsploraHttpBase()
        if (base.isBlank()) return Result.failure(IllegalStateException("No Esplora configured"))
        return runCatching {
            val request =
                Request.Builder()
                    .url("${base.trimEnd('/')}/address/${address.trim()}/utxo")
                    .header("Accept", "application/json")
                    .get()
                    .build()
            esploraHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Esplora HTTP ${response.code}")
                val raw = response.body.stringWithLimit(InputLimits.MEDIUM_JSON_BYTES).orEmpty()
                if (raw.isBlank()) return@use emptyList()
                val array = org.json.JSONArray(raw)
                List(array.length()) { index -> array.optJSONObject(index) }.filterNotNull()
            }
        }
    }

    /** Last off-lock Esplora deposit-UTXO list for [walletId] (cached state fallback). */
    private fun currentOnchainUtxoSnapshot(walletId: String): List<ArkOnchainUtxo> {
        if (onchainUtxoSnapshotWalletId == walletId) return onchainUtxoSnapshot
        val state = _arkState.value
        return if (state.walletId == walletId) state.onchainUtxos else emptyList()
    }

    /**
     * Start an Esplora deposit crawl outside the Ark session lock. The result is
     * applied by a short local repaint; callers never wait for the network here.
     * Keyed by wallet id so a switch cannot paint another wallet's UTXOs.
     */
    private fun scheduleOnchainUtxoRefresh(
        walletId: String,
        tipHeight: Int?,
        extraAddresses: List<String>,
        allowTxHistoryFallback: Boolean,
        excludeAddresses: Set<String>,
    ) {
        if (walletId.isBlank()) return
        if (onchainUtxoRefreshInFlight) return
        val now = System.currentTimeMillis()
        if (onchainUtxoSnapshotWalletId == walletId &&
            now - onchainUtxoSnapshotAtMs < ESPLORA_UTXO_CACHE_MS
        ) {
            return
        }
        onchainUtxoRefreshInFlight = true
        onchainUtxoRefreshJob?.cancel()
        onchainUtxoRefreshJob =
            eventScope.launch(Dispatchers.IO) {
                val startedAt = System.nanoTime()
                try {
                    val list =
                        listArkOnchainUtxos(
                            walletId = walletId,
                            tipHeight = tipHeight,
                            extraAddresses = extraAddresses,
                            allowTxHistoryFallback = allowTxHistoryFallback,
                            excludeAddresses = excludeAddresses,
                        )
                    // A wallet switch while the crawl was in flight must not
                    // replace the new wallet's snapshot.
                    if (secureStorage.getActiveWalletId() != walletId) return@launch
                    onchainUtxoSnapshot = list
                    onchainUtxoSnapshotWalletId = walletId
                    onchainUtxoSnapshotAtMs = System.currentTimeMillis()
                    SecureLog.d(
                        TAG,
                        "Ark deposit UTXO crawl (${list.size}) took " +
                            "${(System.nanoTime() - startedAt) / 1_000_000}ms",
                    )
                    // Apply with a short local repaint; the crawl already finished.
                    withArkContext {
                        mutex.withLock {
                            if (_loadedWalletId.value == walletId &&
                                wallet != null &&
                                !sessionRetiring
                            ) {
                                refreshStateLocked(sync = false, attemptBoard = false)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Back off for one cache window instead of hammering a dead provider.
                    onchainUtxoSnapshotAtMs = System.currentTimeMillis()
                    SecureLog.w(TAG, "Ark on-chain UTXO background refresh failed - ${publicError(e)}")
                } finally {
                    onchainUtxoRefreshInFlight = false
                }
            }
    }

    /**
     * Esplora UTXOs across remembered Bark deposit addresses.
     * Includes **0-conf / mempool** outputs via `/utxo`. Falls back to address tx history only
     * when `/utxo` is empty and Bark/previous state already shows on-chain funds (slow path).
     * Call only outside the Ark session lock.
     */
    private suspend fun listArkOnchainUtxos(
        walletId: String,
        tipHeight: Int?,
        extraAddresses: List<String> = emptyList(),
        allowTxHistoryFallback: Boolean = false,
        /** Counterparty addresses (lowercase) that must never be crawled as ours. */
        excludeAddresses: Set<String> = emptySet(),
    ): List<ArkOnchainUtxo> {
        val addresses =
            (
                secureStorage.getArkOnchainDepositAddressHistory(walletId) +
                    listOfNotNull(secureStorage.getArkOnchainDepositAddress(walletId)) +
                    extraAddresses
            ).map { it.trim() }
                .filter { it.isNotEmpty() }
                .filter { it.lowercase(Locale.US) !in excludeAddresses }
                .distinct()
        if (addresses.isEmpty()) return emptyList()
        // The live deposit address and addresses holding known outputs bypass the
        // empty-result cache so a new deposit/spend is seen promptly. Everything
        // else (old, already-empty addresses) is reused for a few minutes.
        val forced =
            (
                extraAddresses +
                    listOfNotNull(secureStorage.getArkOnchainDepositAddress(walletId))
            ).map { it.trim().lowercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .toSet()
        return coroutineScope {
            val permits = Semaphore(ARK_ONCHAIN_UTXO_CONCURRENCY)
            addresses
                .map { address ->
                    async(Dispatchers.IO) {
                        permits.withPermit {
                            val force = address.lowercase(Locale.US) in forced
                            val fromUtxoEndpoint =
                                fetchEsploraAddressUtxos(address, force = force).mapNotNull { utxo ->
                                    parseEsploraUtxoJson(utxo, address, tipHeight)
                                }
                            if (fromUtxoEndpoint.isNotEmpty() || !allowTxHistoryFallback) {
                                fromUtxoEndpoint
                            } else {
                                // Slow path - /txs + outspend only when /utxo is empty but funds are expected.
                                fetchEsploraAddressUnspentFromTxs(address, tipHeight)
                            }
                        }
                    }
                }
                .awaitAll()
                .flatten()
                .distinctBy { it.outpoint }
                .sortedWith(
                    // Pending (0-conf) first so new deposits are obvious.
                    compareBy<ArkOnchainUtxo> { it.isConfirmed }
                        .thenByDescending { it.amountSats },
                )
        }
    }

    private fun parseEsploraUtxoJson(
        utxo: org.json.JSONObject,
        address: String,
        tipHeight: Int?,
    ): ArkOnchainUtxo? {
        val txid = utxo.optString("txid").trim().lowercase(Locale.US)
        val vout = utxo.optInt("vout", -1)
        val amount = utxo.optLong("value", 0L)
        if (txid.length != 64 || vout < 0 || amount <= 0L) return null
        val status = utxo.optJSONObject("status")
        val confs = esploraConfirmationCount(status, tipHeight)
        val confirmed = status?.optBoolean("confirmed", false) == true || confs > 0
        return ArkOnchainUtxo(
            txid = txid,
            vout = vout,
            amountSats = amount,
            confirmations = confs,
            address = address,
            isConfirmed = confirmed,
        )
    }

    /**
     * Unspent outputs from address tx history (includes mempool). Used when `/utxo` is empty
     * or lags on 0-conf; skips spent outs via outspend check.
     */
    private fun fetchEsploraAddressUnspentFromTxs(
        address: String,
        tipHeight: Int?,
    ): List<ArkOnchainUtxo> {
        // Cap history + outspend fan-out - full address history is too slow over Tor/clearnet.
        val txs = fetchEsploraAddressTransactions(address).take(ESPLORA_TX_HISTORY_FALLBACK_LIMIT)
        return txs.flatMap { tx ->
            val txid = tx.optString("txid").trim().lowercase(Locale.US)
            if (txid.length != 64) return@flatMap emptyList()
            val status = tx.optJSONObject("status")
            val confs = esploraConfirmationCount(status, tipHeight)
            val confirmed = status?.optBoolean("confirmed", false) == true || confs > 0
            val outputs = tx.optJSONArray("vout") ?: return@flatMap emptyList()
            buildList {
                for (index in 0 until outputs.length()) {
                    val output = outputs.optJSONObject(index) ?: continue
                    if (
                        !output.optString("scriptpubkey_address")
                            .equals(address, ignoreCase = true)
                    ) {
                        continue
                    }
                    val amount = output.optLong("value", 0L)
                    if (amount <= 0L) continue
                    val outspend = fetchEsploraOutspend(txid, index)
                    val spent = outspend?.optBoolean("spent")
                    if (spent == true) continue
                    // Do not resurrect old confirmed funding when outspend lookup failed.
                    // Mempool outputs may be absent from /utxo briefly, so retain that fallback.
                    if (confirmed && spent != false) continue
                    add(
                        ArkOnchainUtxo(
                            txid = txid,
                            vout = index,
                            amountSats = amount,
                            confirmations = confs,
                            address = address,
                            isConfirmed = confirmed,
                        ),
                    )
                }
            }
        }
    }

    private fun fetchEsploraAddressTransactions(address: String): List<org.json.JSONObject> {
        val array = fetchEsploraJson("address/$address/txs") as? org.json.JSONArray ?: return emptyList()
        return List(array.length()) { index -> array.optJSONObject(index) }.filterNotNull()
    }

    private fun fetchEsploraJson(path: String): Any? {
        val base = activeEsploraHttpBase()
        if (base.isBlank()) return null
        return runCatching {
            val request =
                Request.Builder()
                    .url("${base.trimEnd('/')}/${path.trimStart('/')}")
                    .header("Accept", "application/json")
                    .get()
                    .build()
            esploraHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val raw = response.body.stringWithLimit(InputLimits.MEDIUM_JSON_BYTES).takeIf { it.isNotBlank() } ?: return@use null
                when (raw.firstOrNull()) {
                    '{' -> org.json.JSONObject(raw)
                    '[' -> org.json.JSONArray(raw)
                    else -> null
                }
            }
        }.getOrNull()
    }

    private fun esploraConfirmationCount(
        status: org.json.JSONObject?,
        tipHeight: Int?,
    ): Int {
        val confirmed = status?.optBoolean("confirmed", false) == true
        val blockHeight = status?.optInt("block_height", 0)?.takeIf { it > 0 }
        return ArkDepositPolicy.confirmationCount(
            confirmed = confirmed,
            blockHeight = blockHeight,
            tipHeight = tipHeight,
        )
    }

    private fun isArkExitBookkeepingMovement(movement: ArkMovement): Boolean {
        val blob =
            listOf(movement.subsystemName, movement.subsystemKind)
                .joinToString(" ")
                .lowercase(Locale.US)
        return blob.contains("exit") && !blob.contains("offboard")
    }

    private fun exitClaimToArkMovement(
        claim: ArkExitClaimHistory,
        confirmed: Boolean,
    ): ArkMovement =
        ArkMovement(
            // Stable negative id namespace avoids collisions with Bark movement ids.
            id = -(claim.txid.takeLast(7).toIntOrNull(16) ?: 1),
            status = if (confirmed) "completed" else "pending",
            subsystemName = "Bitcoin",
            subsystemKind = "exit-claim",
            intendedBalanceSats = -claim.amountSats,
            effectiveBalanceSats = -claim.amountSats,
            offchainFeeSats = 0L,
            sentToAddresses = listOf(claim.destinationAddress),
            createdAt = claim.createdAt,
            updatedAt = claim.createdAt,
            completedAt = claim.createdAt.takeIf { confirmed },
            onchainTxids = listOf(claim.txid),
            inputVtxoIds = claim.vtxoIds,
            onchainFeeSats = claim.feeSats,
        )

    /** True for real addresses/invoices; false for metadata JSON dumped into address fields. */
    private fun looksLikeUsableAddressField(value: String): Boolean {
        val v = value.trim()
        if (v.isEmpty()) return false
        if (v.startsWith("{") || v.startsWith("[")) return false
        // Drop pure 64-hex (payment hash / txid masquerading as address).
        if (v.length == 64 && v.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return false
        val lower = v.lowercase(Locale.US)
        // Prefer recognizable payment destinations over free-form labels.
        if (lower.startsWith("ark1") ||
            lower.startsWith("bc1") ||
            lower.startsWith("tb1") ||
            lower.startsWith("lnbc") ||
            lower.startsWith("lntb") ||
            lower.startsWith("lightning:") ||
            lower.startsWith("lnurl") ||
            (lower.length in 26..90 && (lower.startsWith("1") || lower.startsWith("3")))
        ) {
            return true
        }
        // Allow other non-json strings that look like bech32/base58 peers (length gate).
        return v.length in 14..200 && !v.contains(' ') && !v.contains('\n')
    }

    /** Walk nested JSON for address-like strings (Bark metadata is often nested). */
    private fun harvestNestedAddresses(
        node: Any?,
        into: MutableList<String>,
        depth: Int = 0,
    ) {
        if (node == null || depth > 6) return
        when (node) {
            is org.json.JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val lowerKey = key.lowercase(Locale.US)
                    val value = node.opt(key)
                    if (value is String &&
                        looksLikeUsableAddressField(value) &&
                        (
                            lowerKey.contains("address") ||
                                lowerKey.contains("dest") ||
                                lowerKey.contains("recipient") ||
                                lowerKey == "to" ||
                                lowerKey.contains("ark") ||
                                lowerKey.contains("peer")
                        )
                    ) {
                        into.add(value.trim())
                    }
                    harvestNestedAddresses(value, into, depth + 1)
                }
            }
            is org.json.JSONArray -> {
                for (i in 0 until node.length()) {
                    harvestNestedAddresses(node.opt(i), into, depth + 1)
                }
            }
        }
    }

    /**
     * Attach known L1 funding / board txids onto Bitcoin-rail movements that lack metadata.
     * Matches by board list first, then injects onto deposit-shaped movements still missing a txid.
     */
    private fun injectFundingTxid(
        movement: ArkMovement,
        knownTxids: List<String>,
    ): ArkMovement {
        if (knownTxids.isEmpty()) return movement
        if (movement.onchainTxids.isNotEmpty()) return movement
        val blob =
            listOf(movement.subsystemName, movement.subsystemKind)
                .joinToString(" ")
                .lowercase(Locale.US)
        val looksLikeBoardDeposit =
            movement.effectiveBalanceSats >= 0L &&
                (
                    blob.contains("board") ||
                        blob.contains("deposit") ||
                        blob.contains("onchain") ||
                        blob.contains("on-chain") ||
                        blob.contains("bitcoin")
                )
        if (!looksLikeBoardDeposit) return movement
        // Prefer a single newest funding tx when only one is outstanding.
        val txid = knownTxids.lastOrNull() ?: return movement
        return movement.copy(onchainTxids = listOf(txid))
    }

    private data class ParsedMovementMetadata(
        val txids: List<String> = emptyList(),
        val inputVtxoIds: List<String> = emptyList(),
        val outputVtxoIds: List<String> = emptyList(),
        val onchainFeeSats: Long? = null,
        val addresses: List<String> = emptyList(),
    )

    /**
     * Best-effort parse of Bark [Movement.metadataJson]. Schema varies by subsystem;
     * we harvest any 64-hex txids, common fee fields, and address-like strings.
     */
    private fun parseMovementMetadata(raw: String?): ParsedMovementMetadata {
        if (raw.isNullOrBlank()) return ParsedMovementMetadata()
        synchronized(movementMetadataCache) {
            movementMetadataCache[raw]?.let { return it }
        }
        val txids =
            MOVEMENT_TXID_REGEX
                .findAll(raw)
                .map { it.value.lowercase() }
                .distinct()
                .toList()
        var onchainFee: Long? = null
        val inputIds = mutableListOf<String>()
        val outputIds = mutableListOf<String>()
        val addresses = mutableListOf<String>()
        runCatching {
            val obj = org.json.JSONObject(raw)
            fun harvestFee(key: String) {
                if (onchainFee != null) return
                if (!obj.has(key) || obj.isNull(key)) return
                val v =
                    when (val any = obj.get(key)) {
                        is Number -> any.toLong()
                        is String -> any.toLongOrNull()
                        else -> null
                    }
                if (v != null && v >= 0L) onchainFee = v
            }
            listOf(
                "onchain_fee_sats",
                "onchainFeeSats",
                "chain_fee_sats",
                "chainFeeSats",
                "fee_sats",
                "feeSats",
                "network_fee_sats",
                "networkFeeSats",
            ).forEach(::harvestFee)
            fun harvestStringArray(key: String, into: MutableList<String>) {
                val arr = obj.optJSONArray(key) ?: return
                for (i in 0 until arr.length()) {
                    arr.optString(i)?.takeIf { it.isNotBlank() }?.let(into::add)
                }
            }
            harvestStringArray("input_vtxo_ids", inputIds)
            harvestStringArray("inputVtxoIds", inputIds)
            harvestStringArray("output_vtxo_ids", outputIds)
            harvestStringArray("outputVtxoIds", outputIds)
            fun harvestAddress(key: String) {
                val v = obj.optString(key).trim().takeIf { it.isNotBlank() } ?: return
                if (looksLikeUsableAddressField(v)) addresses.add(v)
            }
            listOf(
                "address",
                "ark_address",
                "arkAddress",
                "destination",
                "destination_address",
                "destinationAddress",
                "to",
                "to_address",
                "toAddress",
                "recipient",
                "recipient_address",
                "recipientAddress",
                "bitcoin_address",
                "bitcoinAddress",
            ).forEach(::harvestAddress)
            listOf(
                "addresses",
                "sent_to",
                "sentTo",
                "sent_to_addresses",
                "sentToAddresses",
                "received_on",
                "receivedOn",
                "received_on_addresses",
                "receivedOnAddresses",
            ).forEach { key -> harvestStringArray(key, addresses) }
            harvestNestedAddresses(obj, addresses)
        }
        // Also scan raw JSON for ark1… / bc1… tokens when keys are nested/unknown.
        MOVEMENT_ADDRESS_REGEX
            .findAll(raw)
            .map { it.value }
            .filter(::looksLikeUsableAddressField)
            .forEach { addresses.add(it) }
        val parsed =
            ParsedMovementMetadata(
                txids = txids,
                inputVtxoIds = inputIds.distinct(),
                outputVtxoIds = outputIds.distinct(),
                onchainFeeSats = onchainFee,
                addresses = addresses.distinct(),
            )
        synchronized(movementMetadataCache) {
            movementMetadataCache[raw] = parsed
        }
        return parsed
    }

    private suspend fun listLiveVtxos(w: Wallet): List<Vtxo> {
        // w.vtxos() returns every tracked VTXO, including Spent/Exited ones the
        // mailbox recovery re-imports. Only Spendable + Locked (in-round/in-exit)
        // are live - anything else (e.g. pre-refresh outputs after a rescan) must
        // never paint or count toward the balance. Same filter as the fallback
        // below and the refresh-target queries.
        fun isLive(vtxo: Vtxo): Boolean =
            vtxo.state is VtxoState.Spendable || vtxo.state is VtxoState.Locked
        val spendable = w.spendableVtxos()
        val current = w.vtxos()
        val merged = (spendable + current).distinctBy { it.id }.filter(::isLive)
        if (merged.isNotEmpty()) return merged
        return w.allVtxos().filter(::isLive)
    }

    private fun Vtxo.toArkVtxo(): ArkVtxo =
        ArkVtxo(
            id = id,
            amountSats = amountSats.toLong(),
            expiryHeight = expiryHeight.toInt(),
            kind = kind,
            state = ArkBarkMappers.vtxoStateLabel(state),
            exitDepth = exitDepth.toInt(),
            exitTxWeightWu = exitTxWeightWu.toLong(),
            registered = registered,
        )

    private fun uniffi.bark.ExitVtxo.toArkExitVtxo(
        vtxoWeightsById: Map<String, Long> = emptyMap(),
    ): ArkExitVtxo =
        ArkExitVtxo(
            vtxoId = vtxoId,
            amountSats = amountSats.toLong(),
            state = ArkBarkMappers.exitStateLabel(state),
            isClaimable = isClaimable,
            exitTxWeightWu = vtxoWeightsById[vtxoId] ?: 0L,
        )

    private fun uniffi.bark.ExitProgressStatus.toArkExitProgress(): ArkExitProgress =
        ArkExitProgress(
            vtxoId = vtxoId,
            state = ArkBarkMappers.exitStateLabel(state),
            error = error?.takeIf { it.isNotBlank() },
        )

    private fun exitCancelFailureMessage(reason: ExitCancelFailure?): String =
        when (reason) {
            is ExitCancelFailure.NotExiting ->
                localizedString(R.string.ark_exit_cancel_not_exiting)
            is ExitCancelFailure.TooLate ->
                localizedString(R.string.ark_exit_cancel_too_late)
            is ExitCancelFailure.AlreadyBroadcast ->
                localizedString(R.string.ark_exit_cancel_broadcast)
            null -> localizedString(R.string.ark_exit_cancel_none)
        }

    private fun resolveExitProgressError(statuses: List<ArkExitProgress>): String? =
        ArkUnilateralExitPolicy.firstProgressErrorFromMessages(statuses.map { it.error })
            ?: if (ArkUnilateralExitPolicy.needsCpfpFunding(statuses.map { it.state })) {
                val statusIds = statuses.map { it.vtxoId }.toSet()
                val state = _arkState.value
                val estimatedFee =
                    ArkUnilateralExitPolicy.estimateCpfpFeeSats(
                        ArkUnilateralExitPolicy.cpfpWeightsForExits(
                            exitVtxoWeightsWu =
                                state.exitVtxos
                                    .filter { it.vtxoId in statusIds }
                                    .map { it.exitTxWeightWu },
                            spendableWeightsWu =
                                state.vtxos
                                    .filter { it.id in statusIds }
                                    .map { it.exitTxWeightWu },
                        ),
                        feeRateSatPerVb =
                            lastExitFeeRateSatPerVb.takeIf { it > 0L }
                                ?: ArkUnilateralExitPolicy.PROGRESS_EXIT_FEE_RATE_SAT_VB,
                    )
                // No dust padding here either - the message must quote the fee the
                // gate enforces, otherwise it overstates the top-up by 330 sats.
                val requiredFunds = estimatedFee
                if (requiredFunds != null) {
                    val confirmed = state.onchainConfirmedSats.coerceAtLeast(0L)
                    val shortfall = (requiredFunds - confirmed).coerceAtLeast(0L)
                    localizedString(
                        R.string.ark_error_exit_cpfp_funding_format,
                        "%,d".format(Locale.US, requiredFunds),
                        "%,d".format(Locale.US, confirmed),
                        "%,d".format(Locale.US, shortfall),
                    )
                } else {
                    localizedString(R.string.ark_error_exit_cpfp_funding)
                }
            } else {
                null
            }

    /**
     * Prefer a modest market-aware fee for automatic exit progression.
     * Floor at default (2), ceiling at [ArkUnilateralExitPolicy.MAX_EXIT_FEE_RATE_SAT_VB].
     * When the caller passes an explicit rate above default, use that (still clamped).
     * Bark [OnchainWallet.feeRates] (sat/kwu) is preferred when the on-chain wallet is open.
     */
    /**
     * Caller must hold [mutex] OR guarantee the wallet cannot be unloaded
     * concurrently (maintenance/progress snapshot paths). Reads [onchainWallet]
     * directly to avoid nested [mutex] deadlock - never take [mutex] in here.
     */
    private suspend fun resolveExitProgressFeeRateSatPerVbLocked(
        requestedFeeRateSatPerVb: Long = ArkUnilateralExitPolicy.DEFAULT_EXIT_FEE_RATE_SAT_VB,
        onchainSnapshot: OnchainWallet? = onchainWallet,
    ): Long {
        val fromBark =
            runCatching {
                onchainSnapshot
                    ?.feeRates()
                    ?.regularSatPerKwu
                    ?.toLong()
                    ?.takeIf { it > 0L }
                    ?.let { kwu ->
                        // 1 sat/vB = 250 sat/kWU
                        kotlin.math.ceil(kwu.toDouble() / 250.0).toLong().coerceAtLeast(1L)
                    }
            }.getOrNull()
        val preferred =
            fromBark ?: ArkUnilateralExitPolicy.PROGRESS_EXIT_FEE_RATE_SAT_VB
        val floor =
            maxOf(
                ArkUnilateralExitPolicy.DEFAULT_EXIT_FEE_RATE_SAT_VB,
                preferred,
                requestedFeeRateSatPerVb,
            )
        val clamped = ArkUnilateralExitPolicy.clampExitFeeRateSatPerVb(floor)
        lastExitFeeRateSatPerVb = clamped
        return clamped
    }

    /**
     * Resolve the live exit CPFP fee rate (same source the start/progress path
     * spends at) and publish it so review dialogs price at the current network
     * rate instead of the last-resolved - or flat fallback - value.
     */
    suspend fun refreshExitFeeRate() =
        withArkContext withContext@{
            val rate =
                mutex.withLock {
                    if (wallet == null) return@withLock null
                    resolveExitProgressFeeRateSatPerVbLocked()
                } ?: return@withContext
            mutex.withLock {
                _arkState.value = _arkState.value.copy(exitFeeRateSatPerVb = rate)
            }
        }

    /**
     * Best-effort relock of active exits during hydrate (caller holds [mutex]).
     * Never blocks on [exitOperationMutex] (opposite lock order vs exit ops):
     * uses tryLock and skips when an exit/cancel holds it. Re-reads exit state
     * after acquiring so a just-canceled VTXO is not re-frozen.
     */
    private suspend fun relockActiveExitsLocked(w: Wallet) {
        if (!exitOperationMutex.tryLock()) return
        try {
            if (wallet !== w) return
            val exits = runCatching { w.getExitVtxos() }.getOrNull() ?: return
            val ids =
                exits
                    .filter {
                        ArkUnilateralExitPolicy.isActiveExitState(ArkBarkMappers.exitStateLabel(it.state))
                    }
                    .map { it.vtxoId }
            if (ids.isNotEmpty()) {
                runCatching {
                    w.lockVtxos(ids, VtxoLockHolder.Action(ArkUnilateralExitPolicy.EXIT_LOCK_HOLDER_ID))
                }.onFailure { SecureLog.w(TAG, "Ark exit relock failed - ${publicError(it)}") }
            }
            unlockTerminalExitLocksLocked(w, exits)
        } finally {
            exitOperationMutex.unlock()
        }
    }

    private suspend fun unlockTerminalExitLocksLocked(
        w: Wallet,
        exits: List<uniffi.bark.ExitVtxo>? = null,
    ) {
        if (wallet !== w) return
        val exitList = exits ?: runCatching { w.getExitVtxos() }.getOrNull() ?: return
        val exitStates = exitList.associate { it.vtxoId to ArkBarkMappers.exitStateLabel(it.state) }
        val activeIds =
            exitStates.filterValues { ArkUnilateralExitPolicy.isActiveExitState(it) }.keys
        val lockedExitIds =
            runCatching {
                w.vtxos().mapNotNull { vtxo ->
                    val state = vtxo.state
                    val holder = (state as? VtxoState.Locked)?.holder
                    val holderId = (holder as? VtxoLockHolder.Action)?.id
                    vtxo.id.takeIf { holderId == ArkUnilateralExitPolicy.EXIT_LOCK_HOLDER_ID }
                }
            }.getOrNull() ?: return
        val staleIds =
            ArkUnilateralExitPolicy.orphanExitLockIds(
                lockedExitIds = lockedExitIds,
                exitStates = exitStates,
                activeExitIds = activeIds,
                // Callers hold the exit-operation mutex and just re-read a complete
                // exit list - a start cannot be between lock and registration, so an
                // id with no live exit record is a lock orphaned by an aborted start.
                includeUnknown = true,
            )
        if (staleIds.isEmpty()) return
        runCatching {
            w.unlockVtxos(
                staleIds,
                VtxoLockHolder.Action(ArkUnilateralExitPolicy.EXIT_LOCK_HOLDER_ID),
            )
        }.onFailure { SecureLog.w(TAG, "Ark orphan exit unlock failed - ${publicError(it)}") }
    }

    companion object {
        private val MOVEMENT_TXID_REGEX = Regex("""\b[0-9a-fA-F]{64}\b""")
        private val MOVEMENT_ADDRESS_REGEX =
            Regex(
                """\b(ark1[0-9a-z]{20,}|bc1[qpzry9x8gf2tvdw0s3jn54khce6mua7l]{20,}|[13][a-km-zA-HJ-NP-Z1-9]{25,34})\b""",
            )

        private const val TAG = "ArkRepository"
        /** Reserved local-only history id for BTC visible before Bark creates a board movement. */
        /** Bark working dirs under filesDir - durable across cache eviction; never Android-backed-up. */
        private const val ARK_SESSION_ROOT = "ark-session"
        /** Durable BDK on-chain wallet dirs - kept across off-chain session rebuilds. */
        private const val ARK_ONCHAIN_ROOT = "ark-onchain"
        /** Pre-wipe safety copies of Bark session dirs (see backupSessionDirBeforeWipe). */
        private const val ARK_SESSION_BACKUP_ROOT = "ark-session-backups"
        /** Safety copies kept per wallet (mirrors the auto-backup latest + backup pair). */
        private const val SESSION_BACKUP_KEEP_COUNT = 2
        private const val SESSION_BACKUP_REASON_RESCAN = "rescan"
        private const val SESSION_BACKUP_REASON_IMPORT = "import-replace"
        private const val SESSION_BACKUP_REASON_REBUILD = "manual-rebuild"
        /**
         * A sidecar rescan drives round participations rebuilt by a seed recovery
         * (bark 0.8.0 delegated-round recovery) until the claim lands. Bounded so a
         * slow/absent round cannot hang the rescan UI.
         */
        private const val SIDECAR_ROUND_COMPLETION_ATTEMPTS = 3
        private const val SIDECAR_ROUND_COMPLETION_DELAY_MS = 3_000L
        /** Poll interval while a retiring session (switch/reload/import) settles. */
        private const val ARK_SESSION_SETTLE_POLL_MS = 25L
        /** Bound on re-acquisitions when a session is swapped under an operation. */
        private const val ARK_SESSION_MAX_RETRIES = 40
        /** Minimum SQLite size to treat a cached Bark DB as reopenable (skip mailbox recovery). */
        private const val MIN_REUSABLE_BARK_DB_BYTES = 100L
        /** Written only after a full on-chain history scan succeeds. */
        private const val ONCHAIN_SCAN_MARKER = "ibis-onchain-initial-scanned"
        private const val TOR_BOOTSTRAP_TIMEOUT_MS = 90_000L
        private const val TOR_POST_BOOTSTRAP_DELAY_MS = 1_500L
        // Tight preflight - ASP + Esplora probes run in parallel; dead hosts never reach Wallet.open.
        private const val ESPLORA_PREFLIGHT_CONNECT_SECONDS = 2L
        private const val ESPLORA_PREFLIGHT_READ_SECONDS = 2L
        private const val ESPLORA_PREFLIGHT_CALL_SECONDS = 3L
        private const val ESPLORA_DETAIL_TIMEOUT_SECONDS = 8L
        /** Reuse /utxo responses within one pull-to-refresh burst. */
        private const val ESPLORA_UTXO_CACHE_MS = 30_000L
        /** Empty addresses are unlikely to receive again; check them far less often. */
        private const val ESPLORA_EMPTY_UTXO_CACHE_MS = 120_000L
        /** Bound concurrent deposit-address lookups so a 64-address crawl is not serial. */
        private const val ARK_ONCHAIN_UTXO_CONCURRENCY = 4
        /** Cap slow /txs fallback (and its per-output outspend fan-out). */
        private const val ESPLORA_TX_HISTORY_FALLBACK_LIMIT = 8
        /** Fallback when ArkInfo is unknown - Second ASP uses 6. */
        private const val DEFAULT_BOARD_CONFIRMATIONS = 6
        /** Only used when Bark's local BDK cache has no confirmed funds. */
        private const val RECOVER_ONCHAIN_SYNC_TIMEOUT_MS = 20_000L
        /** Bound address re-derivation so a stuck FFI call cannot pin the recover spinner. */
        private const val RECOVER_ONCHAIN_REVEAL_TIMEOUT_MS = 30_000L
        /** Gap-limited full scan when Esplora sees a deposit Bark's BDK wallet does not. */
        private const val RECOVER_ONCHAIN_RESCAN_TIMEOUT_MS = 120_000L
        /** Bound the failure-path Esplora presence check (newest deposit addresses first). */
        private const val RECOVER_ESPLORA_VERIFY_MAX_ADDRESSES = 32
        /** Fail recover quickly when another Ark job is holding [mutex]. */
        private const val RECOVER_MUTEX_WAIT_MS = 3_000L
        /** Balance-card spinner hard cap - native ASP hydrate must not hold it indefinitely. */
        private const val ARK_SYNC_SPINNER_MAX_MS = 12_000L
        /** Poll open BOLT11 receive for paid status while Receive is open. */
        private const val LIGHTNING_RECEIVE_WATCH_FAST_INTERVAL_MS = 2_000L
        private const val LIGHTNING_RECEIVE_WATCH_SLOW_INTERVAL_MS = 10_000L
        private const val LIGHTNING_RECEIVE_WATCH_FAST_PHASE_MS = 30_000L
        private const val LIGHTNING_RECEIVE_WATCH_TOTAL_MS = 300_000L
        /** Grace before clearing a persisted open-invoice marker Bark no longer lists. */
        private const val OPEN_INVOICE_MARKER_GRACE_MS = 2 * 60_000L
        /** Quiet auto-refresh fee cap per attempt - above this, only banner / manual refresh. */
        private const val AUTO_REFRESH_MAX_FEE_SATS = 5_000L
        /** Cumulative auto-refresh fee budget per UTC day. */
        private const val AUTO_REFRESH_DAILY_CAP_SATS = 25_000L
        /** Minimum gap between successful auto-refresh attempts while session is live. */
        private const val AUTO_REFRESH_COOLDOWN_MS = 15 * 60_000L
        /** Faster retry after a failed auto-refresh (still rate-limited). */
        private const val AUTO_REFRESH_FAILURE_RETRY_MS = 2 * 60_000L
        private const val REFRESH_SIGNAL_COOLDOWN_MS = 10 * 60_000L
        private const val TIP_CACHE_MS = 30_000L
        /** Esplora tip cache - same order as the UI refresh tick. */
        private const val ESPLORA_TIP_CACHE_MS = 30_000L
        /** Pre external-only path; deleted on full wipe if still present. */
        private const val LEGACY_AUTO_BACKUP_DIR = "ark_auto_backup"
        private const val AUTO_DB_BACKUP_DEBOUNCE_MS = 8_000L
        /** Most recent auto snapshot. */
        private const val AUTO_BACKUP_LATEST_NAME = "ibis-ark-db-latest.zip"
        /** Second copy of the same snapshot as latest (redundancy, not an older generation). */
        private const val AUTO_BACKUP_BACKUP_NAME = "ibis-ark-db-backup.zip"
        /** Staging file; never treated as restore source. */
        private const val AUTO_BACKUP_LATEST_TMP_NAME = "ibis-ark-db-latest.tmp.zip"
        /** Bound wait=true Lightning pays so a hung ASP cannot hold the wallet mutex forever. */
        private const val LIGHTNING_PAY_TIMEOUT_MS = 120_000L
        private const val LIGHTNING_SETTLE_POLL_INTERVAL_MS = 2_000L
        private const val LIGHTNING_SETTLE_POLL_ATTEMPTS = 30
        /** Max wait for mutex unload during auto-wipe before force-deleting files. */
        private const val FULL_WIPE_UNLOAD_TIMEOUT_MS = 5_000L
        /**
         * Max wait for cancelled Ark jobs (notifications/board/refresh/backup) to unwind
         * native FFI calls before handles are closed. Bounded so a stuck native call
         * cannot hang unload; on timeout we close anyway rather than leak the wallet.
         */
        private const val ARK_JOB_JOIN_TIMEOUT_MS = 10_000L
        /** Post-open ASP sync may be mid-native call; wait longer before dispose on import/unload. */
        private const val ARK_POST_OPEN_JOIN_TIMEOUT_MS = 30_000L
        /**
         * Parked-handle reaper (see [ArkRepository.scheduleParkedHandlesReap]) - grace
         * before the first kill attempt so a quick switch-back reuses the session,
         * quiet window to never race an in-flight open, retry cadence while parked.
         */
        private const val PARKED_HANDLE_WAIT_MS = 30_000L
        private const val PRE_SEND_SYNC_TIMEOUT_MS = 10_000L
        private const val PARKED_HANDLES_REAP_GRACE_MS = 30_000L
        private const val PARKED_HANDLES_REAP_QUIET_MS = 10_000L
        /** Shorter quiet window when the parked handle belongs to a deleted wallet. */
        private const val PARKED_HANDLES_REAP_DELETE_QUIET_MS = 1_000L
        private const val PARKED_HANDLES_REAP_RETRY_MS = 15_000L
        /**
         * Background fee quote after RefreshPreview is already painted. The
         * dialog no longer allows confirm without a quoted fee, so allow enough
         * time for a slow ASP/Tor round-trip.
         */
        private const val ARK_REFRESH_QUOTE_TIMEOUT_MS = 15_000L
        /** Debounce fee-quote triggers so rapid toggles do not spam FFI. */
        private const val FEE_QUOTE_DEBOUNCE_MS = 400L
        /** Bound send fee-quote FFI so review cannot spin forever on a hung ASP. */
        private const val ARK_SEND_PREVIEW_TIMEOUT_MS = 45_000L
        /** Post-error send reconciliation only trusts outgoing rows created this recently. */
        private const val SEND_RECONCILE_WINDOW_MS = 10 * 60_000L
        /**
         * Bound Bark sync in refreshStateLocked - native sync can stall inside FFI
         * and this path holds [mutex]. Generous (healthy syncs take seconds even
         * over Tor); only a genuine hang trips it.
         */
        private const val ARK_SYNC_TIMEOUT_MS = 120_000L
        /**
         * Bound the authoritative exit-fee quote. Bark syncs the on-chain wallet
         * first, so allow longer than refresh quotes - the dialog paints the
         * manual estimate meanwhile.
         */
        private const val EMERGENCY_EXIT_QUOTE_TIMEOUT_MS = 45_000L
        /**
         * Bound the read-only remaining-exit listing. It is local and cheap, but
         * this path holds [mutex] while the FFI call runs, so a hung native call
         * must not wedge the wallet.
         */
        private const val REMAINING_EXIT_TX_TIMEOUT_MS = 15_000L
        /**
         * Bound presigning. Each child signs against the onchain wallet, so a large
         * selection of deep chains can take a while - but a hung native call must
         * not wedge the wallet.
         */
        private const val PRESIGN_EXIT_TIMEOUT_MS = 90_000L
        /** Marker key/version of the exported presigned-exit plan document. */
        private const val PLAN_FORMAT = "format"
        private const val PLAN_FORMAT_VALUE = "ibis-ark-presigned-exit"
        /** Min gap between forced re-opens when a seed wallet is running off-chain-only. */
        private const val ONCHAIN_REOPEN_DEBOUNCE_MS = 10 * 60_000L
        /** Min gap between on-chain-unavailable snackbars. */
        private const val ONCHAIN_UNAVAILABLE_COOLDOWN_MS = 10 * 60_000L
        /** Max newAddress() replays to re-reveal prior-session deposit addresses. */
        private const val ONCHAIN_REVEAL_CATCHUP_MAX = 64
        /** Blind board attempts (Esplora sees funds, Bark doesn't) before alerting. */
        private const val ONCHAIN_BLIND_BOARD_ATTEMPTS_ALERT = 3
        /** Failed-send tombstone lifetime - long enough for Bark ghosts to settle/drop. */
        private const val FAILED_SEND_TOMBSTONE_TTL_MS = 30 * 60_000L
        /** Max tombstones kept (per process; purged oldest-first). */
        private const val MAX_FAILED_SEND_TOMBSTONES = 20
        /** Amount tolerance when matching a ghost to a failed send (fee rounding). */
        private const val FAILED_SEND_AMOUNT_TOLERANCE_SATS = 2L
        /** Ghost must be created within this window of the failed send. */
        private const val FAILED_SEND_CREATE_WINDOW_MS = 10 * 60_000L
        /** When movement time is unparseable, only match very recent failures. */
        private const val FAILED_SEND_UNKNOWN_TIME_MATCH_MS = 2 * 60_000L
        /**
         * Bound peekAddress() probes when re-discovering revealed VTXO key indices
         * after a fresh session DB. Wallet mint counters only advance, so the live
         * counter (read via one spare mint) is the exact upper bound; this cap only
         * guards pathological counters.
         */
        private const val VTXO_KEY_RESTORE_SCAN_CAP = 1024
        /** Mint this many spare addresses past the highest known index. */
        private const val VTXO_KEY_RESTORE_ALLOC_EXTRA = 8
        /** Hard bound on mint operations per restore (includes the counter read). */
        private const val VTXO_KEY_RESTORE_ALLOC_CAP = 1040

        /**
         * Highest revealed VTXO key index at or below [maxIndex] among [known]
         * addresses, or -1 when none match. [peek] maps key index to address
         * (Bark peekAddress - pure derivation, no storage). Indices are dense from
         * zero (the mint counter only advances), so every revealed index at or
         * below the highest hit is covered by re-minting up to it.
         */        internal suspend fun planVtxoKeyRestore(
            known: Set<String>,
            maxIndex: Int,
            peek: suspend (Int) -> String?,
        ): Int {
            if (known.isEmpty() || maxIndex < 0) return -1
            val normalized = known.mapTo(HashSet(known.size)) { it.trim().lowercase(Locale.US) }
            if (normalized.isEmpty()) return -1
            var maxFound = -1
            var i = 0
            while (i <= maxIndex) {
                val candidate = peek(i)?.trim()?.lowercase(Locale.US)
                if (candidate.isNullOrBlank()) break
                if (candidate in normalized) maxFound = i
                i++
            }
            return maxFound
        }

        /**
         * Pure verdict for whether a cached receive address may be shown for the
         * loaded wallet. Both fingerprints are Bark seed-derived wallet
         * fingerprints; comparison is case-insensitive.
         */
        internal fun arkAddressSeedBindingVerdict(
            boundFp: String?,
            liveFp: String?,
        ): ArkAddressSeedBinding {
            val live = liveFp?.trim()?.takeIf { it.isNotEmpty() } ?: return ArkAddressSeedBinding.UNVERIFIED
            val bound = boundFp?.trim()?.takeIf { it.isNotEmpty() } ?: return ArkAddressSeedBinding.ADOPT
            return if (bound.equals(live, ignoreCase = true)) {
                ArkAddressSeedBinding.MATCH
            } else {
                ArkAddressSeedBinding.MISMATCH
            }
        }

        /**
         * Offline receive paint requires a live verification earlier this process.
         * When both fingerprints are known they must match; a missing one cannot be
         * checked offline but is acceptable only after the live verification.
         */
        internal fun offlineAddressTrusted(
            verifiedThisProcess: Boolean,
            boundFp: String?,
            cachedBarkFp: String?,
        ): Boolean {
            if (!verifiedThisProcess) return false
            val bound = boundFp?.trim()?.takeIf { it.isNotEmpty() } ?: return true
            val cached = cachedBarkFp?.trim()?.takeIf { it.isNotEmpty() } ?: return true
            return bound.equals(cached, ignoreCase = true)
        }

        /**
         * Only a brand-new on-chain DB needs the full history scan. An existing DB
         * (including one left by an interrupted scan) must not re-run it on every
         * open - that repeated inside the NonCancellable open path and produced
         * multi-minute stalls. A manual rescan can be added for the interrupted case.
         */
        internal fun shouldRunOnchainInitialScan(
            scanMarkerExists: Boolean,
            onchainDbExists: Boolean,
        ): Boolean = !onchainDbExists
    }
}
