package github.aeonbtc.ibiswallet.data.repository

import android.content.Context
import android.util.Log
import github.aeonbtc.ibiswallet.BuildConfig
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.ElectrumCache
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.KeychainType
import github.aeonbtc.ibiswallet.data.model.LiquidAsset
import github.aeonbtc.ibiswallet.data.model.LiquidAssetBalance
import github.aeonbtc.ibiswallet.data.model.LiquidElectrumConfig
import github.aeonbtc.ibiswallet.data.model.LiquidInputInfo
import github.aeonbtc.ibiswallet.data.model.LiquidPsetDetails
import github.aeonbtc.ibiswallet.data.model.LiquidSendKind
import github.aeonbtc.ibiswallet.data.model.LiquidSendPreview
import github.aeonbtc.ibiswallet.data.model.LiquidSwapDetails
import github.aeonbtc.ibiswallet.data.model.LiquidSwapTxRole
import github.aeonbtc.ibiswallet.data.model.LiquidTransaction
import github.aeonbtc.ibiswallet.data.model.LiquidTxSource
import github.aeonbtc.ibiswallet.data.model.LiquidTxType
import github.aeonbtc.ibiswallet.data.model.LiquidWalletState
import github.aeonbtc.ibiswallet.data.model.PendingSwapSession
import github.aeonbtc.ibiswallet.data.model.PreparedLiquidSend
import github.aeonbtc.ibiswallet.data.model.Recipient
import github.aeonbtc.ibiswallet.data.model.ServerConnectionTest
import github.aeonbtc.ibiswallet.data.model.StoredWallet
import github.aeonbtc.ibiswallet.data.model.SwapDirection
import github.aeonbtc.ibiswallet.data.model.SwapLimits
import github.aeonbtc.ibiswallet.data.model.SwapQuote
import github.aeonbtc.ibiswallet.data.model.SwapService
import github.aeonbtc.ibiswallet.data.model.SyncProgress
import github.aeonbtc.ibiswallet.data.model.TransactionSearchFilters
import github.aeonbtc.ibiswallet.data.model.TransactionSearchLayer
import github.aeonbtc.ibiswallet.data.model.TransactionSearchResult
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.data.model.WalletAddress
import github.aeonbtc.ibiswallet.data.remote.ElectrumServerProbe
import github.aeonbtc.ibiswallet.data.remote.SideSwapApiClient
import github.aeonbtc.ibiswallet.localization.AppLocale
import github.aeonbtc.ibiswallet.tor.CachingElectrumProxy
import github.aeonbtc.ibiswallet.tor.ElectrumNotification
import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.util.BitcoinUtils
import github.aeonbtc.ibiswallet.util.Blech32Util
import github.aeonbtc.ibiswallet.util.ElectrumSeedUtil
import github.aeonbtc.ibiswallet.util.ElementsPsetSigner
import github.aeonbtc.ibiswallet.util.LabelUtils
import github.aeonbtc.ibiswallet.util.SecureLog
import github.aeonbtc.ibiswallet.util.ServerConnectError
import github.aeonbtc.ibiswallet.util.TofuTrustManager
import github.aeonbtc.ibiswallet.util.UpstreamDial
import github.aeonbtc.ibiswallet.util.buildLiquidTransactionSearchDocument
import github.aeonbtc.ibiswallet.util.findMaxExactSendAmount
import github.aeonbtc.ibiswallet.util.isTransactionInsufficientFundsError
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import lwk.Address
import lwk.Chain
import lwk.ElectrumClient
import lwk.LwkException
import lwk.Mnemonic
import lwk.Network
import lwk.Pset
import lwk.Signer
import lwk.Wollet
import lwk.WolletDescriptor
import okhttp3.OkHttpClient
import java.io.File

internal fun findEarliestUnusedLiquidExternalIndex(occupiedIndices: Set<UInt>): UInt {
    var index = 0u
    while (index in occupiedIndices) {
        index++
    }
    return index
}

/**
 * Repository for all Liquid Network wallet operations.
 *
 * Manages:
 * - LWK Wollet (watch-only wallet) lifecycle - init, load, sync, unload
 * - LWK Signer for transaction signing
 * - LWK ElectrumClient for blockchain data
 * - SideSwap API integration for BTC<>L-BTC pegs
 *
 * Architecture follows LWK's Signer/Wollet/Client pattern:
 * - Signer - holds mnemonic, signs PSETs (in-memory only, never persisted)
 * - Wollet - watch-only wallet from CT descriptor, tracks balance/txs
 * - Client - Electrum connection for blockchain sync
 *
 * The CT descriptor uses SLIP-77 blinding + wpkh (Liquid native segwit)
 * with coin type 1776 (Liquid mainnet per SLIP-0044).
 */
class LiquidRepository(
    private val context: Context,
    private val secureStorage: SecureStorage,
    private val torManager: TorManager,
) {
    private fun buildLiquidTransactionSearchDocuments(
        walletId: String,
        transactions: Collection<LiquidTransaction>,
    ) = run {
        val labels = secureStorage.getAllLiquidTransactionLabels(walletId)
        val hiddenTxids = secureStorage.getHiddenLiquidTransactionIds(walletId)
        transactions.filterNot { it.txid in hiddenTxids }.map { transaction ->
            buildLiquidTransactionSearchDocument(
                walletId = walletId,
                transaction = transaction,
                transactionLabel = labels[transaction.txid],
            )
        }
    }

    private fun filterHiddenLiquidTransactions(
        walletId: String?,
        transactions: List<LiquidTransaction>,
    ): List<LiquidTransaction> {
        val hiddenTxids = walletId?.let(secureStorage::getHiddenLiquidTransactionIds).orEmpty()
        if (hiddenTxids.isEmpty()) return transactions
        return transactions.filterNot { it.txid in hiddenTxids }
    }

    private fun scheduleLiquidTransactionSearchIndexRefresh(
        walletId: String?,
        transactions: Collection<LiquidTransaction>,
    ) {
        val resolvedWalletId = walletId ?: return
        val transactionSnapshot = transactions.toList()
        liquidSearchIndexJob?.cancel()
        liquidSearchIndexJob =
            repositoryScope.launch {
                electrumCache.replaceTransactionSearchDocuments(
                    walletId = resolvedWalletId,
                    layer = TransactionSearchLayer.LIQUID,
                    documents = buildLiquidTransactionSearchDocuments(resolvedWalletId, transactionSnapshot),
                )
            }
    }

    private fun upsertLiquidTransactionSearchDocument(
        walletId: String?,
        transaction: LiquidTransaction,
    ) {
        val resolvedWalletId = walletId ?: return
        if (transaction.txid in secureStorage.getHiddenLiquidTransactionIds(resolvedWalletId)) return
        electrumCache.upsertTransactionSearchDocuments(
            listOf(
                buildLiquidTransactionSearchDocument(
                    walletId = resolvedWalletId,
                    transaction = transaction,
                    transactionLabel = secureStorage.getAllLiquidTransactionLabels(resolvedWalletId)[transaction.txid],
                ),
            ),
        )
    }

    companion object {
        private const val TAG = "LiquidRepository"
        private const val MAX_CONNECT_ERROR_DETAIL_CHARS = 160
        private const val LWK_DB_DIR = "lwk"
        private const val ADDRESS_PEEK_AHEAD = 60
        private const val ADDRESS_INTERNAL_PEEK_AHEAD = 60
        private const val MAX_LIQUID_ADDRESS_SCAN_ATTEMPTS = 10_000
        private const val NOTIFICATION_DEBOUNCE_MS = 1_000L
        private const val LIQUID_SYNC_TIMEOUT_MS = 90_000L

        // Typical BTC tx vsize for a simple 1-in-1-out + change (~140 vB)
        private const val TYPICAL_BTC_TX_VSIZE = 140
        private const val TYPICAL_LIQUID_TX_VSIZE = 200
        private const val SIDESWAP_PEG_IN_LIQUID_TX_VSIZE = 2860
        private const val DEFAULT_LIQUID_SWAP_FEE_RATE = 0.1
        private const val MAX_SIDESWAP_LIQUID_FEE_RATE = 25.0

        // Default Liquid Electrum servers
        val DEFAULT_SERVERS = listOf(
            LiquidElectrumConfig(
                id = "blockstream_liquid",
                name = "Blockstream Liquid",
                url = "blockstream.info",
                port = 995,
                useSsl = true,
                useTor = false,
            ),
            LiquidElectrumConfig(
                id = "bullbitcoin_liquid",
                name = "Bull Bitcoin Liquid",
                url = "les.bullbitcoin.com",
                port = 995,
                useSsl = true,
                useTor = false,
            ),
        )
    }

    // ── LWK typed instances ──
    private var lwkNetwork: Network? = null
    private var lwkSigner: Signer? = null
    private var lwkWollet: Wollet? = null
    private var lwkClient: ElectrumClient? = null
    private var liquidElectrumProxy: CachingElectrumProxy? = null

    private val _liquidState = MutableStateFlow(LiquidWalletState())
    val liquidState: StateFlow<LiquidWalletState> = _liquidState

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _loadedWalletId = MutableStateFlow<String?>(null)
    val loadedWalletId: StateFlow<String?> = _loadedWalletId

    private val _connectionEvents = MutableSharedFlow<ConnectionEvent>(extraBufferCapacity = 1)
    val connectionEvents: SharedFlow<ConnectionEvent> = _connectionEvents.asSharedFlow()

    private val connectionMutex = Mutex()
    private val syncMutex = Mutex()
    private val electrumCache = ElectrumCache(context)
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentWalletId: String? = null
    private data class UnsignedPsetSession(val walletId: String, val generation: Long)
    private var unsignedPsetSession: UnsignedPsetSession? = null
    private var notificationCollectorJob: Job? = null
    private var notificationDebounceJob: Job? = null
    private var notificationSyncJob: Job? = null
    private var transactionRefreshJob: Job? = null
    private var liquidSearchIndexJob: Job? = null
    private val subscribedScriptHashes = mutableSetOf<String>()
    private val scriptHashStatusCache = mutableMapOf<String, String?>()

    // Cached address strings keyed by derivation index, per keychain. LWK derives addresses
    // through a JNI call (external) or manual blech32/SLIP-77 derivation (internal) that adds
    // up on wallets with thousands of revealed addresses. Cleared on wallet switch/unload.
    private val liquidExternalAddressCache = java.util.concurrent.ConcurrentHashMap<UInt, String>()
    private val liquidInternalAddressCache = java.util.concurrent.ConcurrentHashMap<UInt, String>()

    @Volatile
    private var walletSwitchGeneration: Long = 0

    @Volatile
    private var lastKnownBlockHeight: UInt? = null

    @Volatile
    private var pendingSyncRequested = false

    @Volatile
    private var pendingForceFullSyncRequested = false

    @Volatile
    private var pendingFullSyncProgressRequested = false

    private var cachedMetadataSnapshot: SecureStorage.LiquidMetadataSnapshot? = null
    private var metadataSnapshotWalletId: String? = null

    private fun getConfiguredLiquidGapLimit(walletId: String? = currentWalletId): Int =
        walletId
            ?.let(secureStorage::getLiquidGapLimit)
            ?.coerceIn(1, StoredWallet.MAX_GAP_LIMIT)
            ?: StoredWallet.DEFAULT_GAP_LIMIT

    // API clients - initialized lazily (SideSwap)
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    val sideSwapClient: SideSwapApiClient by lazy {
        SideSwapApiClient(
            httpClient = okHttpClient,
            useTor = { requireSideSwapTorWhenSelected() },
        )
    }

    /**
     * Returns true if SideSwap traffic should be routed through Tor.
     *
     * Fails closed - when the user has selected the Tor variant for SideSwap but
     * the Tor daemon is not bootstrapped, this throws instead of silently falling
     * back to clearnet. Without this guard, SideSwap peg traffic could go over
     * clearnet whenever Tor died between operations.
     */
    private fun requireSideSwapTorWhenSelected(): Boolean {
        val source = secureStorage.getSideSwapApiSource()
        if (source != SecureStorage.SIDESWAP_API_TOR) return false
        if (torManager.isReady()) return true
        throw java.io.IOException(
            "Tor is required for SideSwap but is not ready. Wait for Tor to bootstrap or change the SideSwap API source.",
        )
    }

    private fun getLiquidMetadata(walletId: String): SecureStorage.LiquidMetadataSnapshot {
        if (metadataSnapshotWalletId == walletId && cachedMetadataSnapshot != null) {
            return cachedMetadataSnapshot!!
        }
        val snapshot = secureStorage.getLiquidMetadataSnapshot(walletId)
        cachedMetadataSnapshot = snapshot
        metadataSnapshotWalletId = walletId
        return snapshot
    }

    fun invalidateMetadataCache() {
        cachedMetadataSnapshot = null
    }

    fun getLiquidExplorer(): String = secureStorage.getLiquidExplorer()

    fun setLiquidExplorer(explorer: String) {
        secureStorage.setLiquidExplorer(explorer)
    }

    fun getCustomLiquidExplorerUrl(): String = secureStorage.getCustomLiquidExplorerUrl().orEmpty()

    fun setCustomLiquidExplorerUrl(url: String) {
        secureStorage.setCustomLiquidExplorerUrl(url)
    }

    fun getLiquidExplorerUrl(): String = secureStorage.getLiquidExplorerUrl()

    fun getSideSwapApiSource(): String = secureStorage.getSideSwapApiSource()

    fun setSideSwapApiSource(source: String) {
        secureStorage.setSideSwapApiSource(source)
    }

    fun isSideSwapEnabled(): Boolean = secureStorage.getSideSwapApiSource() != SecureStorage.SIDESWAP_API_DISABLED

    // ════════════════════════════════════════════
    // Wallet Lifecycle
    // ════════════════════════════════════════════

    /**
     * Load an existing Liquid wallet from persisted CT descriptor.
     * Used on app restart when the wallet was previously initialized.
     */
    suspend fun loadWallet(walletId: String, mnemonic: String? = null) =
        withContext(Dispatchers.IO) {
            connectionMutex.withLock {
                loadWalletLocked(walletId, mnemonic)
            }
        }

    /**
     * Atomically switch the loaded Liquid wallet without leaving the old Wollet active
     * between visible-state clear, teardown, and new-wallet load.
     *
     * @param preloaded when `true`, the caller already called [preloadCachedWalletState]
     *   which published a lightweight snapshot and incremented the generation counter.
     *   [beginWalletSwitchLocked] is skipped to avoid clearing that preloaded state;
     *   [unloadWalletLocked] still performs its own generation increment and teardown.
     */
    suspend fun switchWallet(
        walletId: String,
        mnemonic: String? = null,
        preserveConnection: Boolean = false,
        preloaded: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        connectionMutex.withLock {
            if (!preloaded) {
                beginWalletSwitchLocked()
            }
            unloadWalletLocked(
                preserveConnection = preserveConnection,
                visibleStateAlreadyCleared = preloaded,
            )
            loadWalletLocked(
                walletId = walletId,
                mnemonic = mnemonic,
                preserveVisibleState = preloaded,
            )
        }
    }

    /** Unload the current Liquid wallet, optionally preserving the Electrum connection. */
    suspend fun unloadWallet(preserveConnection: Boolean = false) =
        withContext(Dispatchers.IO) {
            connectionMutex.withLock {
                unloadWalletLocked(preserveConnection)
            }
        }

    private fun initializeWalletLocked(
        walletId: String,
        mnemonic: String,
        preserveVisibleState: Boolean = false,
    ) {
        try {
            SecureLog.d(TAG, "Initializing Liquid wallet for $walletId")
            if (!preserveVisibleState) {
                _liquidState.value = LiquidWalletState(walletId = walletId)
            }

            val network = Network.mainnet()
            lwkNetwork = network

            val passphrase = secureStorage.getPassphrase(walletId)
            val descriptorStr: String

            if (passphrase.isNullOrEmpty()) {
                val lwkMnemonic = Mnemonic(mnemonic)
                val signer = Signer(lwkMnemonic, network)
                lwkSigner = signer
                val descriptor: WolletDescriptor = signer.wpkhSlip77Descriptor()
                descriptorStr = descriptor.toString()
            } else {
                lwkSigner = null
                val seed = ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, passphrase)
                descriptorStr = ElectrumSeedUtil.buildLiquidCtDescriptor(seed)
            }

            secureStorage.setLiquidDescriptor(walletId, descriptorStr)

            val descriptor = WolletDescriptor(descriptorStr)
            val dbPath = getLwkDbPath(walletId)
            val wollet = Wollet(network, descriptor, dbPath)
            lwkWollet = wollet
            invalidateMetadataCache()
            currentWalletId = walletId
            _loadedWalletId.value = walletId

            if (preserveVisibleState) {
                scheduleDetailedLiquidTransactionRefresh(
                    wollet = wollet,
                    switchGeneration = walletSwitchGeneration,
                )
            } else {
                refreshLiquidWalletState(
                    wollet = wollet,
                    updateLastSyncTimestamp = false,
                )
            }

            SecureLog.d(TAG, "Liquid wallet initialized successfully")
        } catch (e: LwkException) {
            logError("LWK error initializing Liquid wallet", e)
            _liquidState.value = _liquidState.value.copy(error = "Failed to init Liquid wallet - ${e.message}")
        } catch (e: Exception) {
            logError("Failed to initialize Liquid wallet", e)
            _liquidState.value = _liquidState.value.copy(error = "Failed to init Liquid wallet - ${e.message}")
        }
    }

    private fun deriveLiquidDescriptorFromMnemonic(
        walletId: String,
        mnemonic: String,
    ): String? =
        try {
            val passphrase = secureStorage.getPassphrase(walletId)
            if (passphrase.isNullOrEmpty()) {
                val signer = Signer(Mnemonic(mnemonic), Network.mainnet())
                try {
                    signer.wpkhSlip77Descriptor().toString()
                } finally {
                    runCatching { signer.destroy() }
                }
            } else {
                ElectrumSeedUtil.buildLiquidCtDescriptor(
                    ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, passphrase),
                )
            }
        } catch (e: Exception) {
            SecureLog.w(TAG, "Could not derive Liquid descriptor for verification - ${e.message}")
            null
        }

    private fun loadWalletLocked(
        walletId: String,
        mnemonic: String? = null,
        preserveVisibleState: Boolean = false,
    ) {
        try {
            if (!preserveVisibleState) {
                _liquidState.value = LiquidWalletState(walletId = walletId)
            }

            var descriptorStr = secureStorage.getLiquidDescriptor(walletId)

            // A stored descriptor is only authoritative for a watch-only
            // wallet. For a seed/private-key wallet it must match the seed;
            // otherwise a descriptor restored from a crafted backup could
            // redirect L-BTC receive addresses. Re-derive and repair.
            val liquidWalletIsWatchOnly =
                secureStorage.getWalletMetadata(walletId)?.isWatchOnly == true
            if (!liquidWalletIsWatchOnly && descriptorStr != null) {
                val resolvedMnemonic = mnemonic ?: secureStorage.getMnemonic(walletId)
                if (resolvedMnemonic != null) {
                    val correctDescriptor =
                        deriveLiquidDescriptorFromMnemonic(walletId, resolvedMnemonic)
                    if (correctDescriptor != null &&
                        descriptorStr.substringBefore("#") !=
                        correctDescriptor.substringBefore("#")
                    ) {
                        SecureLog.i(TAG, "Liquid descriptor mismatch - re-deriving from seed")
                        deleteWalletDatabaseFiles(walletId)
                        secureStorage.removeLiquidDescriptor(walletId)
                        descriptorStr = null
                    }
                }
            }

            if (descriptorStr == null) {
                val resolvedMnemonic = mnemonic ?: secureStorage.getMnemonic(walletId)
                if (resolvedMnemonic != null) {
                    initializeWalletLocked(
                        walletId = walletId,
                        mnemonic = resolvedMnemonic,
                        preserveVisibleState = preserveVisibleState,
                    )
                    return
                }
                _liquidState.value = _liquidState.value.copy(error = "No Liquid descriptor found")
                return
            }

            val network = Network.mainnet()
            lwkNetwork = network

            val descriptor = WolletDescriptor(descriptorStr)
            val dbPath = getLwkDbPath(walletId)
            val wollet = Wollet(network, descriptor, dbPath)
            lwkWollet = wollet

            invalidateMetadataCache()
            currentWalletId = walletId
            _loadedWalletId.value = walletId
            if (preserveVisibleState) {
                scheduleDetailedLiquidTransactionRefresh(
                    wollet = wollet,
                    switchGeneration = walletSwitchGeneration,
                )
            } else {
                refreshLiquidWalletState(
                    wollet = wollet,
                    updateLastSyncTimestamp = false,
                )
            }

            SecureLog.d(TAG, "Liquid wallet loaded from descriptor")
        } catch (e: LwkException) {
            logError("LWK error loading Liquid wallet", e)
            _liquidState.value = _liquidState.value.copy(error = "Failed to load - ${e.message}")
        } catch (e: Exception) {
            logError("Failed to load Liquid wallet", e)
            _liquidState.value = _liquidState.value.copy(error = "Failed to load - ${e.message}")
        }
    }

    private fun beginWalletSwitchLocked() {
        walletSwitchGeneration++
        stopNotificationCollector()
        transactionRefreshJob?.cancel()
        liquidSearchIndexJob?.cancel()
        subscribedScriptHashes.clear()
        scriptHashStatusCache.clear()
        liquidExternalAddressCache.clear()
        liquidInternalAddressCache.clear()
        unsignedPsetSession = null
        liquidUsedIndexSummaryCache = LiquidUsedIndexSummary()
        _loadedWalletId.value = null
        _liquidState.value = LiquidWalletState()
    }

    private suspend fun unloadWalletLocked(
        preserveConnection: Boolean,
        visibleStateAlreadyCleared: Boolean = false,
    ) {
        walletSwitchGeneration++
        stopNotificationCollector()
        transactionRefreshJob?.cancel()
        liquidSearchIndexJob?.cancel()
        subscribedScriptHashes.clear()
        scriptHashStatusCache.clear()
        liquidExternalAddressCache.clear()
        liquidInternalAddressCache.clear()
        unsignedPsetSession = null
        liquidUsedIndexSummaryCache = LiquidUsedIndexSummary()
        try {
            lwkWollet?.destroy()
        } catch (_: Exception) {}
        try {
            lwkSigner?.destroy()
        } catch (_: Exception) {}
        try {
            lwkNetwork?.destroy()
        } catch (_: Exception) {}

        lwkWollet = null
        lwkSigner = null
        lwkNetwork = null
        currentWalletId = null
        _loadedWalletId.value = null
        if (!visibleStateAlreadyCleared) {
            _liquidState.value = LiquidWalletState()
        }
        if (!preserveConnection) {
            liquidElectrumProxy?.stop()
            liquidElectrumProxy = null
            try {
                lwkClient?.destroy()
            } catch (_: Exception) {}
            lwkClient = null
            _isConnected.value = false
        }
        SecureLog.d(TAG, "Liquid wallet unloaded (preserveConnection=$preserveConnection)")
    }

    suspend fun deleteWalletDatabase(walletId: String) =
        withContext(Dispatchers.IO) {
            if (currentWalletId == walletId) {
                unloadWallet()
            }
            electrumCache.clearTransactionSearchDocuments(walletId)
            if (!deleteWalletDatabaseFiles(walletId)) {
                SecureLog.e(
                    TAG,
                    "Failed to delete Liquid wallet database for $walletId",
                    releaseMessage = "Liquid wallet database cleanup failed",
                )
            }
        }

    fun isWalletLoaded(walletId: String): Boolean = currentWalletId == walletId && lwkWollet != null

    /**
     * Immediately clears visible wallet display state so the UI never renders
     * stale data from the previous wallet. Called synchronously on the main
     * thread before launching the async lifecycle job.
     */
    fun clearWalletDisplayState() {
        _loadedWalletId.value = null
        _liquidState.value = LiquidWalletState(isInitialized = true)
    }

    /**
     * Reads the new wallet's cached balance, address, and transactions from its
     * separate LWK database file and publishes them immediately. This does NOT
     * touch [connectionMutex] or any shared wallet/connection state, so it can
     * run while a previous connection or sync is still finishing.
     *
     * The state published here is a lightweight snapshot - no labels, sources,
     * swap details, or unblinded URLs. [switchWallet] fills those in once it
     * acquires the mutex and calls [refreshLiquidWalletState].
     */
    fun preloadCachedWalletState(walletId: String): Boolean {
        val descriptorStr = secureStorage.getLiquidDescriptor(walletId) ?: return false
        var tempNetwork: Network? = null
        var tempWollet: Wollet? = null
        try {
            val network = Network.mainnet()
            tempNetwork = network
            val descriptor = WolletDescriptor(descriptorStr)
            val dbPath = getLwkDbPath(walletId)
            val wollet = Wollet(network, descriptor, dbPath)
            tempWollet = wollet

            val policyAsset = network.policyAsset()
            val lbtcBalance = wollet.balance()[policyAsset]?.toLong() ?: 0L

            val addr = try {
                resolveEarliestUnusedLiquidExternalAddress(
                    wollet = wollet,
                    walletId = walletId,
                )
            } catch (_: Exception) {
                null
            }

            val transactions = filterHiddenLiquidTransactions(
                walletId,
                wollet.transactions().mapNotNull { walletTx ->
                    try {
                        val txid = walletTx.txid().toString()
                        val lbtcDelta = walletTx.balance()[policyAsset] ?: 0L
                        val txType = walletTx.type()
                        LiquidTransaction(
                            txid = txid,
                            balanceSatoshi = lbtcDelta,
                            fee = walletTx.fee().toLong(),
                            height = walletTx.height()?.toInt(),
                            timestamp = walletTx.timestamp()?.toLong(),
                            type = when {
                                txType == "incoming" -> LiquidTxType.RECEIVE
                                txType == "outgoing" -> LiquidTxType.SEND
                                lbtcDelta >= 0 -> LiquidTxType.RECEIVE
                                else -> LiquidTxType.SEND
                            },
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.sortedByDescending { it.timestamp ?: Long.MIN_VALUE },
            )

            walletSwitchGeneration++
            stopNotificationCollector()
            subscribedScriptHashes.clear()
            scriptHashStatusCache.clear()

            _liquidState.value = LiquidWalletState(
                walletId = walletId,
                isInitialized = true,
                balanceSats = lbtcBalance,
                transactions = transactions,
                currentAddress = addr?.address,
                currentAddressIndex = addr?.index,
            )
            return true
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Preload cached Liquid state failed - ${e.message}")
            return false
        } finally {
            try { tempWollet?.destroy() } catch (_: Exception) {}
            try { tempNetwork?.destroy() } catch (_: Exception) {}
        }
    }

    fun getPendingSwapSessions(): List<PendingSwapSession> {
        val walletId = currentWalletId ?: return emptyList()
        return secureStorage.getPendingSwaps(walletId)
    }

    fun getPendingSwapSession(swapId: String): PendingSwapSession? {
        val walletId = currentWalletId ?: return null
        return secureStorage.getPendingSwap(walletId, swapId)
    }

    fun savePendingSwapSession(session: PendingSwapSession) {
        val walletId = currentWalletId ?: return
        secureStorage.savePendingSwap(walletId, session)
    }

    fun deletePendingSwapSession(swapId: String? = null) {
        val walletId = currentWalletId ?: return
        secureStorage.deletePendingSwap(walletId, swapId)
    }


    fun isUserDisconnected(): Boolean = secureStorage.isLiquidUserDisconnected()

    fun setUserDisconnected(disconnected: Boolean) = secureStorage.setLiquidUserDisconnected(disconnected)

    private fun ensureSigner(): Signer {
        lwkSigner?.let { return it }

        val walletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Liquid network not initialized")
        val mnemonic = secureStorage.getMnemonic(walletId)
            ?: throw Exception("Signer not available (read-only mode)")

        return try {
            Signer(Mnemonic(mnemonic), network).also { signer ->
                lwkSigner = signer
            }
        } catch (e: Exception) {
            throw Exception("Signer not available (read-only mode)", e)
        }
    }

    private fun signPset(
        pset: Pset,
        expectedWalletId: String? = null,
    ): Pset {
        val walletId = currentWalletId ?: throw Exception("Wallet not loaded")
        // A wallet switch mid-send must never sign the old wallet's PSET with the
        // new wallet's key.
        if (expectedWalletId != null && walletId != expectedWalletId) {
            throw Exception("Wallet changed during send - aborted before signing")
        }
        val passphrase = secureStorage.getPassphrase(walletId)

        if (passphrase.isNullOrEmpty()) {
            val signer = ensureSigner()
            return signer.sign(pset)
        }

        val mnemonic = secureStorage.getMnemonic(walletId)
            ?: throw Exception("Signer not available (read-only mode)")
        val seed = ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, passphrase)
        val psetBase64 = pset.toString()
        val signedBase64 = ElementsPsetSigner.sign(psetBase64, seed)
        return Pset(signedBase64)
    }

    // ════════════════════════════════════════════
    // Electrum Connection
    // ════════════════════════════════════════════

    /**
     * Probe a Liquid server without touching the active connection ("Test
     * connection" in the server dialog). Never changes connection state and
     * never persists anything.
     */
    suspend fun testServerConnection(config: LiquidElectrumConfig): ServerConnectionTest =
        withContext(Dispatchers.IO) {
            val host = config.cleanUrl()
            ElectrumServerProbe.test(
                host = host,
                port = config.port,
                useSsl = config.useSsl,
                useTor = shouldUseLiquidTor() || config.isOnionAddress() || config.useTor,
                storedFingerprint = secureStorage.getServerCertFingerprint(host, config.port),
            )
        }

    /**
     * Connect to a Liquid Electrum server.
     * If the server is .onion, starts Tor first.
     */
    suspend fun connectToElectrum(config: LiquidElectrumConfig) = withContext(Dispatchers.IO) {
        connectionMutex.withLock {
            try {
                SecureLog.d(TAG, "Connecting to Liquid Electrum - ${config.displayName()}")
                stopNotificationCollector()
                subscribedScriptHashes.clear()
                scriptHashStatusCache.clear()

                val useTor = shouldUseLiquidTor() || config.isOnionAddress() || config.useTor
                if (useTor && !torManager.isReady()) {
                    torManager.start()
                    torManager.awaitReady(60_000)
                    delay(500.milliseconds)
                }

                val maxAttempts = if (useTor) 2 else 1
                var lastError: Exception? = null
                var upstreamDetail: String? = null
                val cleanHost = config.cleanUrl()

                repeat(maxAttempts) { attempt ->
                    var newProxy: CachingElectrumProxy? = null
                    var newClient: ElectrumClient? = null
                    try {
                        try {
                            lwkClient?.destroy()
                        } catch (_: Exception) {}
                        lwkClient = null
                        liquidElectrumProxy?.stop()
                        liquidElectrumProxy = null
                        _isConnected.value = false

                        newProxy = if (config.useSsl) {
                            val preConnectedSocket = verifyCertificateProbe(cleanHost, config.port, useTor)
                            val stored = secureStorage.getServerCertFingerprint(cleanHost, config.port)
                            val bridgeTrustManager = TofuTrustManager(cleanHost, config.port, stored, isOnionHost = false)
                            CachingElectrumProxy(
                                targetHost = cleanHost,
                                targetPort = config.port,
                                proxyOwner = "liquid-lwk",
                                useSsl = true,
                                useTorProxy = useTor,
                                connectionTimeoutMs = if (useTor) 30_000 else 15_000,
                                soTimeoutMs = if (useTor) 30_000 else 15_000,
                                sslTrustManager = bridgeTrustManager,
                                cache = electrumCache,
                            ).also {
                                it.setPreConnectedSocket(preConnectedSocket)
                            }
                        } else {
                            val upstreamSocket =
                                UpstreamDial.open(
                                    cleanHost,
                                    config.port,
                                    useTor = useTor,
                                    timeoutMs = if (useTor) 30_000 else 15_000,
                                )
                            CachingElectrumProxy(
                                targetHost = cleanHost,
                                targetPort = config.port,
                                proxyOwner = "liquid-lwk",
                                useSsl = false,
                                useTorProxy = useTor,
                                connectionTimeoutMs = if (useTor) 30_000 else 15_000,
                                soTimeoutMs = if (useTor) 30_000 else 15_000,
                                cache = electrumCache,
                            ).also {
                                it.setPreConnectedSocket(upstreamSocket)
                            }
                        }
                        val localPort = newProxy.start()
                        if (BuildConfig.DEBUG) {
                            Log.d(
                                TAG,
                                "Liquid proxy started on port $localPort -> $cleanHost:${config.port} (tor=$useTor, ssl=${config.useSsl})",
                            )
                        }
                        val client = ElectrumClient.fromUrl("tcp://127.0.0.1:$localPort")
                        newClient = client

                        // Prove the LWK client actually consumed the local proxy before
                        // we publish the connection as active.
                        client.tip()
                        currentCoroutineContext().ensureActive()

                        liquidElectrumProxy = newProxy
                        lwkClient = client
                        _isConnected.value = true

                        SecureLog.d(TAG, "Connected to Liquid Electrum server")
                        repositoryScope.launch {
                            electrumCache.pruneStaleUnconfirmed()
                        }
                        return@withContext
                    } catch (e: CancellationException) {
                        if (lwkClient === newClient) {
                            try {
                                lwkClient?.destroy()
                            } catch (_: Exception) {}
                            lwkClient = null
                        }
                        if (liquidElectrumProxy === newProxy) liquidElectrumProxy = null
                        newProxy?.stop()
                        _isConnected.value = false
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        upstreamDetail = newProxy?.lastUpstreamError()
                        if (lwkClient === newClient) {
                            try {
                                lwkClient?.destroy()
                            } catch (_: Exception) {}
                            lwkClient = null
                        }
                        if (liquidElectrumProxy === newProxy) liquidElectrumProxy = null
                        newProxy?.stop()
                        _isConnected.value = false
                        if (useTor && attempt < maxAttempts - 1) {
                            delay(1_500.milliseconds)
                        }
                    }
                }

                // Carry the proxy's upstream dial failure (or a dial exception thrown
                // by the preflight) so the card can show the real cause. Without one,
                // keep the original exception (and its type) so existing error mapping
                // and TOFU approval still work.
                val failure = lastError ?: Exception("Liquid Electrum connection failed")
                val dialDetail =
                    upstreamDetail
                        ?: failure.message?.takeIf {
                            failure is java.net.SocketException ||
                                failure is java.net.SocketTimeoutException ||
                                failure is java.net.UnknownHostException
                        }?.take(MAX_CONNECT_ERROR_DETAIL_CHARS)
                if (dialDetail.isNullOrBlank()) throw failure
                throw Exception(ServerConnectError.withDetail(dialDetail), failure)
            } catch (e: LwkException) {
                logError("LWK error connecting to Liquid Electrum", e)
                _isConnected.value = false
                throw Exception("Connection failed", e)
            } catch (e: Exception) {
                logError("Failed to connect to Liquid Electrum", e)
                _isConnected.value = false
                throw e
            }
        }
    }

    private fun verifyCertificateProbe(
        host: String,
        port: Int,
        useTor: Boolean,
    ): java.net.Socket {
        val storedFingerprint = secureStorage.getServerCertFingerprint(host, port)
        val trustManager = TofuTrustManager(host, port, storedFingerprint, isOnionHost = false)
        val sslFactory = TofuTrustManager.createSSLSocketFactory(trustManager)

        var rawSocket: java.net.Socket? = null
        var sslSocket: java.net.Socket? = null
        var success = false
        try {
            rawSocket = if (useTor) {
                val proxy = java.net.Proxy(
                    java.net.Proxy.Type.SOCKS,
                    java.net.InetSocketAddress(
                        "127.0.0.1",
                        TorManager.socksPort(),
                    ),
                )
                java.net.Socket(proxy).also {
                    it.soTimeout = 30_000
                    it.connect(
                        java.net.InetSocketAddress.createUnresolved(host, port),
                        30_000,
                    )
                }
            } else {
                java.net.Socket().also {
                    it.soTimeout = 15_000
                    it.connect(java.net.InetSocketAddress(host, port), 15_000)
                }
            }

            sslSocket = sslFactory.createSocket(rawSocket, host, port, true)
            (sslSocket as javax.net.ssl.SSLSocket).startHandshake()
            if (BuildConfig.DEBUG) Log.d(TAG, "SSL probe OK for $host:$port")
            success = true
            return sslSocket
        } finally {
            if (!success) {
                try {
                    sslSocket?.close()
                } catch (_: Exception) {}
                try {
                    rawSocket?.close()
                } catch (_: Exception) {}
            }
        }
    }

    fun acceptServerCertificate(
        host: String,
        port: Int,
        fingerprint: String,
    ) {
        secureStorage.saveServerCertFingerprint(host, port, fingerprint)
    }

    suspend fun disconnect() =
        withContext(Dispatchers.IO) {
            connectionMutex.withLock {
                stopNotificationCollector()
                subscribedScriptHashes.clear()
                scriptHashStatusCache.clear()
                lastKnownBlockHeight = null
                liquidElectrumProxy?.stop()
                liquidElectrumProxy = null
                try {
                    lwkClient?.destroy()
                } catch (_: Exception) {}
                lwkClient = null
                _isConnected.value = false
            }
        }

    fun pingServer(): Boolean {
        return liquidElectrumProxy?.ping() ?: false
    }

    suspend fun getServerBlockHeight(): UInt? =
        withContext(Dispatchers.IO) {
            val client = lwkClient ?: return@withContext null
            try {
                client.tip().height()
            } catch (e: Exception) {
                SecureLog.w(TAG, "Failed to query Liquid tip height - ${e.message}", e)
                null
            }
        }

    private fun refreshLiquidWalletState(
        wollet: Wollet,
        updateLastSyncTimestamp: Boolean,
        switchGeneration: Long = walletSwitchGeneration,
    ) {
        val network = lwkNetwork ?: Network.mainnet()
        val policyAsset = network.policyAsset()
        val walletId = currentWalletId

        val balanceMap: Map<String, ULong> = wollet.balance()
        val lbtcBalance = balanceMap[policyAsset]?.toLong() ?: 0L
        val assetBalances = balanceMap.map { (assetId, amount) ->
            LiquidAssetBalance(
                asset = LiquidAsset.resolve(assetId),
                amount = amount.toLong(),
            )
        }.sortedByDescending { it.asset.isPolicyAsset }

        val transactions =
            filterHiddenLiquidTransactions(
                walletId,
                buildLiquidTransactionList(wollet, switchGeneration) ?: return,
            )

        val existingState = _liquidState.value
        val derivedCurrentAddress = try {
            val addrResult = resolveEarliestUnusedLiquidExternalAddress(
                wollet = wollet,
                walletId = walletId,
            )
            addrResult.index to addrResult.address
        } catch (_: Exception) {
            null
        }
        val currentAddr = derivedCurrentAddress?.second ?: existingState.currentAddress
        val currentAddressIndex = derivedCurrentAddress?.first ?: existingState.currentAddressIndex
        val currentAddressLabel = if (walletId != null && currentAddr != null) {
            secureStorage.getLiquidAddressLabel(walletId, currentAddr)
        } else {
            null
        }

        if (switchGeneration != walletSwitchGeneration) return

        _liquidState.value = _liquidState.value.copy(
            walletId = walletId,
            isInitialized = true,
            balanceSats = lbtcBalance,
            assetBalances = assetBalances,
            transactions = transactions,
            currentAddress = currentAddr,
            currentAddressIndex = currentAddressIndex,
            currentAddressLabel = currentAddressLabel,
            isSyncing = false,
            isTransactionHistoryLoading = false,
            lastSyncTimestamp = if (updateLastSyncTimestamp) {
                System.currentTimeMillis()
            } else {
                _liquidState.value.lastSyncTimestamp
            },
            error = null,
        )
        scheduleLiquidTransactionSearchIndexRefresh(walletId, transactions)
    }

    private fun refreshLiquidWalletStateLightweight(
        wollet: Wollet,
        switchGeneration: Long = walletSwitchGeneration,
        keepSyncing: Boolean = false,
    ) {
        val network = lwkNetwork ?: Network.mainnet()
        val policyAsset = network.policyAsset()
        val walletId = currentWalletId

        val balanceMap: Map<String, ULong> = wollet.balance()
        val lbtcBalance = balanceMap[policyAsset]?.toLong() ?: 0L
        val assetBalances = balanceMap.map { (assetId, amount) ->
            LiquidAssetBalance(
                asset = LiquidAsset.resolve(assetId),
                amount = amount.toLong(),
            )
        }.sortedByDescending { it.asset.isPolicyAsset }

        val existingState = _liquidState.value
        val shouldPreserveDerivedState = existingState.walletId == walletId
        val derivedCurrentAddress = try {
            val addrResult = resolveEarliestUnusedLiquidExternalAddress(
                wollet = wollet,
                walletId = walletId,
            )
            addrResult.index to addrResult.address
        } catch (_: Exception) {
            null
        }
        val currentAddr = derivedCurrentAddress?.second ?: existingState.currentAddress
        val currentAddressIndex = derivedCurrentAddress?.first ?: existingState.currentAddressIndex
        val currentAddressLabel = if (walletId != null && currentAddr != null) {
            secureStorage.getLiquidAddressLabel(walletId, currentAddr)
        } else {
            null
        }

        if (switchGeneration != walletSwitchGeneration) return

        _liquidState.value = existingState.copy(
            walletId = walletId,
            isInitialized = true,
            balanceSats = lbtcBalance,
            assetBalances = assetBalances,
            isTransactionHistoryLoading = true,
            transactions = if (shouldPreserveDerivedState) existingState.transactions else emptyList(),
            currentAddress = currentAddr,
            currentAddressIndex = currentAddressIndex,
            currentAddressLabel = currentAddressLabel,
            isSyncing = keepSyncing,
            lastSyncTimestamp = System.currentTimeMillis(),
            error = null,
        )
    }

    private fun scheduleDetailedLiquidTransactionRefresh(
        wollet: Wollet,
        switchGeneration: Long,
    ): Job {
        transactionRefreshJob?.cancel()
        transactionRefreshJob = repositoryScope.launch {
            try {
                val builtTransactions = filterHiddenLiquidTransactions(
                    currentWalletId,
                    buildLiquidTransactionList(wollet, switchGeneration) ?: return@launch,
                )
                if (switchGeneration != walletSwitchGeneration) return@launch
                _liquidState.value = _liquidState.value.copy(
                    transactions = builtTransactions,
                    isTransactionHistoryLoading = false,
                )
                scheduleLiquidTransactionSearchIndexRefresh(currentWalletId, builtTransactions)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("Background Liquid transaction refresh failed", e)
                if (switchGeneration == walletSwitchGeneration) {
                    _liquidState.value = _liquidState.value.copy(
                        isTransactionHistoryLoading = false,
                    )
                }
            }
        }
        return transactionRefreshJob!!
    }

    private fun buildLiquidTransactionList(
        wollet: Wollet,
        switchGeneration: Long,
    ): List<LiquidTransaction>? {
        data class LiquidTxAddressSummary(
            var walletAddress: String? = null,
            var walletAddressAmountSats: Long = 0,
            var changeAddress: String? = null,
            var changeAmountSats: Long = 0,
        )

        val network = lwkNetwork ?: Network.mainnet()
        val policyAsset = network.policyAsset()
        val walletId = currentWalletId
        val metadata = walletId?.let(::getLiquidMetadata)
        val txLabels = metadata?.txLabels?.toMutableMap() ?: mutableMapOf()
        val txSources = metadata?.txSources?.toMutableMap() ?: mutableMapOf()
        val txSwapDetails = metadata?.txSwapDetails?.toMutableMap() ?: mutableMapOf()
        val txRecipients = metadata?.txRecipients ?: emptyMap()
        val txFeeDetails = metadata?.txFeeDetails ?: emptyMap()

        val txAddressSummaries = mutableMapOf<String, LiquidTxAddressSummary>()
        try {
            wollet.txos().forEach { txo ->
                val txid = txo.outpoint().txid().toString()
                val address = txo.address().toString()
                val value = txo.unblinded().value().toLong()
                val summary = txAddressSummaries.getOrPut(txid) { LiquidTxAddressSummary() }
                if (txo.extInt() == Chain.INTERNAL) {
                    if (summary.changeAddress == null) summary.changeAddress = address
                    summary.changeAmountSats += value
                } else {
                    if (summary.walletAddress == null) summary.walletAddress = address
                    summary.walletAddressAmountSats += value
                }
            }
        } catch (e: Exception) {
            logWarn("Failed to derive Liquid transaction address summaries", e)
        }

        if (switchGeneration != walletSwitchGeneration) return null

        val wolletTransactions = wollet.transactions()
        prewarmTxidList(wolletTransactions.map { it.txid().toString() })

        val liquidExplorerUrl = secureStorage.getLiquidExplorerUrl().takeIf { it.isNotBlank() }
        return wolletTransactions
            .mapNotNull { walletTx ->
                try {
                    val txid = walletTx.txid().toString()
                    val balMap: Map<String, Long> = walletTx.balance()
                    val lbtcDelta = balMap[policyAsset] ?: 0L
                    val fee = walletTx.fee().toLong()
                    val height = walletTx.height()?.toInt()
                    val timestamp = if (height != null) {
                        walletTx.timestamp()?.toLong().also {
                            walletId?.let { wid -> secureStorage.removeTxFirstSeen(wid, txid) }
                        }
                    } else {
                        walletId?.let { wid ->
                            val firstSeen = secureStorage.getTxFirstSeen(wid, txid)
                            if (firstSeen != null) {
                                firstSeen
                            } else {
                                val ts = walletTx.timestamp()?.toLong() ?: (System.currentTimeMillis() / 1000)
                                secureStorage.setTxFirstSeenIfAbsent(wid, txid, ts)
                                ts
                            }
                        } ?: walletTx.timestamp()?.toLong()
                    }
                    val addressSummary = txAddressSummaries[txid]

                    val txType = walletTx.type()
                    val source = txSources[txid] ?: LiquidTxSource.NATIVE
                    val unblindedUrl =
                        liquidExplorerUrl?.let { explorerBaseUrl ->
                            try {
                                walletTx.unblindedUrl(explorerBaseUrl).takeIf { it.isNotBlank() }
                            } catch (e: Exception) {
                                logWarn("Failed to build Liquid unblinded explorer URL for $txid", e)
                                null
                            }
                        }

                    LiquidTransaction(
                        txid = txid,
                        balanceSatoshi = lbtcDelta,
                        fee = fee,
                        feeRate = txFeeDetails[txid]?.feeRate,
                        vsize = txFeeDetails[txid]?.vsize,
                        assetDeltas = balMap,
                        height = height,
                        timestamp = timestamp,
                        unblindedUrl = unblindedUrl,
                        walletAddress = addressSummary?.walletAddress,
                        walletAddressAmountSats =
                            addressSummary?.walletAddressAmountSats?.takeIf { it > 0L },
                        changeAddress = addressSummary?.changeAddress,
                        changeAmountSats =
                            addressSummary?.changeAmountSats?.takeIf { it > 0L },
                        recipientAddress = txRecipients[txid],
                        memo = txLabels[txid].orEmpty(),
                        source = source,
                        swapDetails = txSwapDetails[txid],
                        type = when {
                            source == LiquidTxSource.CHAIN_SWAP -> LiquidTxType.SWAP
                            txType == "incoming" -> LiquidTxType.RECEIVE
                            txType == "outgoing" -> LiquidTxType.SEND
                            lbtcDelta >= 0 -> LiquidTxType.RECEIVE
                            else -> LiquidTxType.SEND
                        },
                    )
                } catch (e: Exception) {
                    logWarn("Failed to parse LWK transaction", e)
                    null
                }
            }.sortedWith(
                compareByDescending<LiquidTransaction> { it.timestamp ?: Long.MIN_VALUE }
                    .thenByDescending { it.height ?: -1 }
            )
    }

    fun saveLiquidTransactionSource(
        txid: String,
        source: LiquidTxSource,
    ) {
        val walletId = currentWalletId ?: return
        secureStorage.saveLiquidTransactionSource(walletId, txid, source)
        invalidateMetadataCache()
        updateTransactionInPlace(txid) { it.copy(source = source) }
    }

    fun saveLiquidTransactionLabel(
        txid: String,
        label: String,
    ) {
        val walletId = currentWalletId ?: return
        secureStorage.saveLiquidTransactionLabel(walletId, txid, label)
        electrumCache.updateTransactionSearchLabel(
            walletId = walletId,
            layer = TransactionSearchLayer.LIQUID,
            txid = txid,
            label = label,
        )
        invalidateMetadataCache()
        updateTransactionInPlace(txid) { it.copy(memo = label) }
    }

    fun deleteLiquidTransactionLabel(txid: String) {
        val walletId = currentWalletId ?: return
        secureStorage.deleteLiquidTransactionLabel(walletId, txid)
        electrumCache.updateTransactionSearchLabel(
            walletId = walletId,
            layer = TransactionSearchLayer.LIQUID,
            txid = txid,
            label = "",
        )
        invalidateMetadataCache()
        updateTransactionInPlace(txid) { it.copy(memo = "") }
    }

    fun deleteLiquidTransactionFromHistory(txid: String) {
        val walletId = currentWalletId ?: return
        secureStorage.hideLiquidTransaction(walletId, txid)
        secureStorage.purgeHiddenLiquidTransactionMetadata(walletId, txid)
        electrumCache.deleteTransactionCache(txid)
        electrumCache.deleteTransactionSearchDocuments(
            walletId = walletId,
            layer = TransactionSearchLayer.LIQUID,
            txids = listOf(txid),
        )
        val currentState = _liquidState.value
        val visibleTransactions = currentState.transactions.filterNot { it.txid == txid }
        if (visibleTransactions.size != currentState.transactions.size) {
            _liquidState.value = currentState.copy(transactions = visibleTransactions)
        }
    }

    fun deleteAllLiquidTransactionsFromHistory() {
        val walletId = currentWalletId ?: return
        val currentState = _liquidState.value
        val txids = currentState.transactions.map { it.txid }.filter { it.isNotBlank() }.distinct()
        if (txids.isEmpty()) return

        txids.forEach { txid ->
            secureStorage.hideLiquidTransaction(walletId, txid)
            secureStorage.purgeHiddenLiquidTransactionMetadata(walletId, txid)
            electrumCache.deleteTransactionCache(txid)
        }
        electrumCache.deleteTransactionSearchDocuments(
            walletId = walletId,
            layer = TransactionSearchLayer.LIQUID,
            txids = txids,
        )
        _liquidState.value = currentState.copy(transactions = emptyList())
    }

    fun searchLiquidTransactionTxids(
        query: String,
        includeSwap: Boolean,
        includeNative: Boolean,
        includeUsdt: Boolean,
        limit: Int,
    ): TransactionSearchResult {
        val walletId = currentWalletId ?: return TransactionSearchResult(emptyList(), 0)
        val hiddenTxids = secureStorage.getHiddenLiquidTransactionIds(walletId)
        val result = electrumCache.searchTransactionTxids(
            walletId = walletId,
            layer = TransactionSearchLayer.LIQUID,
            query = query,
            limit = limit,
            filters =
                TransactionSearchFilters(
                    includeSwap = includeSwap,
                    includeLightning = false,
                    includeNative = includeNative,
                    includeUsdt = includeUsdt,
                ),
        )
        if (hiddenTxids.isEmpty()) return result
        val visibleTxids = result.txids.filterNot { it in hiddenTxids }
        return result.copy(
            txids = visibleTxids,
            totalCount = (result.totalCount - (result.txids.size - visibleTxids.size)).coerceAtLeast(0),
        )
    }

    fun saveLiquidSwapDetails(
        txid: String,
        details: LiquidSwapDetails,
    ) {
        val walletId = currentWalletId ?: return
        secureStorage.saveLiquidSwapDetails(walletId, txid, details)
        invalidateMetadataCache()
        updateTransactionInPlace(txid) { it.copy(swapDetails = details) }
    }

    fun buildLiquidSwapDetails(
        service: SwapService,
        direction: SwapDirection,
        swapId: String,
        role: LiquidSwapTxRole,
        depositAddress: String,
        receiveAddress: String? = null,
        refundAddress: String? = null,
        sendAmountSats: Long = 0L,
        expectedReceiveAmountSats: Long = 0L,
        status: String? = null,
    ): LiquidSwapDetails {
        return LiquidSwapDetails(
            service = service,
            direction = direction,
            swapId = swapId,
            role = role,
            depositAddress = depositAddress,
            receiveAddress = receiveAddress,
            refundAddress = refundAddress,
            sendAmountSats = sendAmountSats,
            expectedReceiveAmountSats = expectedReceiveAmountSats,
            status = status,
        )
    }

    // ════════════════════════════════════════════
    // Sync
    // ════════════════════════════════════════════

    private fun isTransientLwkSyncError(error: Throwable): Boolean {
        val details = generateSequence(error) { it.cause }
            .mapNotNull { throwable -> throwable.message?.trim()?.takeIf { it.isNotEmpty() } }
            .joinToString(separator = " | ")
        if (details.isBlank()) return false
        return details.contains("AllAttemptsErrored", ignoreCase = true) ||
            details.contains("timed out", ignoreCase = true) ||
            details.contains("Timeout(", ignoreCase = true) ||
            details.contains("Connection reset", ignoreCase = true) ||
            details.contains("Broken pipe", ignoreCase = true) ||
            details.contains("EOF", ignoreCase = true)
    }

    private data class LiquidUsedIndexSummary(
        val externalUsedIndices: Set<UInt> = emptySet(),
        val highestExternalUsedIndex: Int = -1,
        val highestInternalUsedIndex: Int = -1,
    ) {
        val highestUsedIndex: Int get() = maxOf(highestExternalUsedIndex, highestInternalUsedIndex)
    }

    private data class LiquidExternalAddressSelection(
        val index: UInt,
        val address: String,
    )

    private var liquidUsedIndexSummaryCache = LiquidUsedIndexSummary()

    private fun collectLiquidUsedIndices(wollet: Wollet): LiquidUsedIndexSummary {
        val externalUsedIndices = mutableSetOf<UInt>()
        var highestExternalUsedIndex = -1
        var highestInternalUsedIndex = -1

        runCatching {
            wollet.txos().forEach { txo ->
                val index = txo.wildcardIndex().toInt()
                if (txo.extInt() == Chain.INTERNAL) {
                    highestInternalUsedIndex = maxOf(highestInternalUsedIndex, index)
                } else {
                    externalUsedIndices.add(txo.wildcardIndex())
                    highestExternalUsedIndex = maxOf(highestExternalUsedIndex, index)
                }
            }
        }.onFailure { error ->
            val exception = error as? Exception ?: Exception(error.message ?: "Unknown Liquid scan error", error)
            logWarn("Failed to inspect Liquid used indices during full scan", exception)
        }

        return LiquidUsedIndexSummary(
            externalUsedIndices = externalUsedIndices,
            highestExternalUsedIndex = highestExternalUsedIndex,
            highestInternalUsedIndex = highestInternalUsedIndex,
        ).also { liquidUsedIndexSummaryCache = it }
    }

    private fun collectReservedLiquidExternalAddresses(walletId: String?): Set<String> {
        if (walletId == null) return emptySet()

        val reservedAddresses = linkedSetOf<String>()
        fun addLiquidOnly(address: String?) {
            address
                ?.takeIf { it.isNotBlank() && isLikelyLiquidAddress(it) }
                ?.let(reservedAddresses::add)
        }

        secureStorage.getPendingSwaps(walletId).forEach { pendingSwap ->
            // Swap sessions store both sides - Liquid claim/refund and Bitcoin payouts.
            // Only Liquid addresses may occupy the LWK external gap; BTC bc1… values
            // parse-fail in lwk.Address (Base58 InvalidCharacterError on '0').
            when (pendingSwap.direction) {
                SwapDirection.BTC_TO_LBTC -> {
                    addLiquidOnly(pendingSwap.receiveAddress)
                    // Peg/chain receive is Liquid; refund on peg-in is typically BTC.
                    addLiquidOnly(pendingSwap.refundAddress)
                }
                SwapDirection.LBTC_TO_BTC -> {
                    // Receive/payout is Bitcoin; refund is Liquid.
                    addLiquidOnly(pendingSwap.refundAddress)
                }
            }
        }

        secureStorage.getAllLiquidAddressLabels(walletId).forEach { (address, label) ->
            if (label.isNotBlank()) {
                addLiquidOnly(address)
            }
        }

        return reservedAddresses
    }

    /**
     * Cheap prefilter before constructing lwk.Address.
     * Rejects Bitcoin bech32 (bc1/tb1). Accepts Liquid/Elements bech32 and Base58
     * confidential addresses (Base58 alphabet excludes 0/O/I/l - so '0' is a hard reject).
     */
    private fun isLikelyLiquidAddress(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        if (
            lower.startsWith("bc1") ||
            lower.startsWith("tb1") ||
            lower.startsWith("bcrt1")
        ) {
            return false
        }
        if (
            lower.startsWith("lq1") ||
            lower.startsWith("ex1") ||
            lower.startsWith("tex1") ||
            lower.startsWith("tlq1") ||
            lower.startsWith("el1") ||
            lower.startsWith("ert1")
        ) {
            return true
        }
        // Confidential Base58 Liquid addresses cannot contain Base58-invalid chars.
        // InvalidCharacterError { invalid - 48 } is ASCII '0': common in bc1 leftovers.
        return trimmed.none { c -> c == '0' || c == 'O' || c == 'I' || c == 'l' }
    }

    private fun resolveEarliestUnusedLiquidExternalAddress(
        wollet: Wollet,
        walletId: String? = currentWalletId,
    ): LiquidExternalAddressSelection {
        val occupiedIndices = collectLiquidUsedIndices(wollet).externalUsedIndices.toMutableSet()
        val reservedAddresses = collectReservedLiquidExternalAddresses(walletId)

        repeat(MAX_LIQUID_ADDRESS_SCAN_ATTEMPTS) {
            val candidateIndex = findEarliestUnusedLiquidExternalIndex(occupiedIndices)
            val candidateAddress = wollet.address(candidateIndex).address().toString()
            if (candidateAddress !in reservedAddresses) {
                return LiquidExternalAddressSelection(
                    index = candidateIndex,
                    address = candidateAddress,
                )
            }
            occupiedIndices.add(candidateIndex)
        }

        throw IllegalStateException("Failed to derive earliest unused Liquid address")
    }

    private fun resolveFreshLiquidExternalAddress(
        wollet: Wollet,
        walletId: String? = currentWalletId,
        currentIndex: UInt? = _liquidState.value.currentAddressIndex,
    ): LiquidExternalAddressSelection {
        if (currentIndex == null) {
            return resolveEarliestUnusedLiquidExternalAddress(
                wollet = wollet,
                walletId = walletId,
            )
        }

        val occupiedIndices = liquidUsedIndexSummaryCache.externalUsedIndices
        val reservedAddresses = collectReservedLiquidExternalAddresses(walletId)
        var candidateIndex = currentIndex + 1u

        repeat(MAX_LIQUID_ADDRESS_SCAN_ATTEMPTS) {
            val candidateAddress =
                liquidExternalAddressAt(wollet, candidateIndex)
                    ?: throw IllegalStateException("Liquid wallet unloaded during address scan")
            if (candidateIndex !in occupiedIndices && candidateAddress !in reservedAddresses) {
                return LiquidExternalAddressSelection(
                    index = candidateIndex,
                    address = candidateAddress,
                )
            }
            candidateIndex++
        }

        throw IllegalStateException("Failed to derive fresh Liquid address")
    }

    private suspend fun runFullScanWithTimeout(
        client: ElectrumClient,
        wollet: Wollet,
        liquidGapLimit: Int,
        showFullSyncProgress: Boolean,
    ): Boolean = withTimeout(LIQUID_SYNC_TIMEOUT_MS.milliseconds) {
        val stopGap = liquidGapLimit.coerceAtLeast(1)
        var targetIndex = stopGap - 1
        var hadChanges = false

        while (currentCoroutineContext().isActive) {
            val scannedAddressCount = (targetIndex + 1).toULong()
            updateLiquidFullSyncProgress(
                showFullSyncProgress = showFullSyncProgress,
                status = "Scanned $scannedAddressCount addresses...",
                current = scannedAddressCount,
                total = 0UL,
            )

            val update = client.fullScanToIndex(wollet, targetIndex.toUInt())
            if (update != null) {
                wollet.applyUpdate(update)
                hadChanges = true
            }

            val usedIndices = collectLiquidUsedIndices(wollet)
            val requiredTargetIndex = usedIndices.highestUsedIndex + stopGap
            if (requiredTargetIndex <= targetIndex) {
                break
            }

            targetIndex = requiredTargetIndex
        }

        hadChanges
    }

    /**
     * Sync the Liquid wallet with the Electrum server.
     * Updates balance and transaction history.
     */
    private fun updateLiquidFullSyncProgress(
        showFullSyncProgress: Boolean,
        status: String,
        current: ULong? = null,
        total: ULong? = null,
    ) {
        if (!showFullSyncProgress) return
        val existingProgress = _liquidState.value.syncProgress
        _liquidState.value = _liquidState.value.copy(
            isFullSyncing = true,
            syncProgress = SyncProgress(
                current = current ?: existingProgress?.current ?: 0UL,
                total = total ?: existingProgress?.total ?: 0UL,
                status = status,
            ),
        )
    }

    private fun clearLiquidFullSyncProgress(showFullSyncProgress: Boolean) {
        if (!showFullSyncProgress) return
        _liquidState.value = _liquidState.value.copy(
            isFullSyncing = false,
            syncProgress = null,
            isSyncing = false,
            isTransactionHistoryLoading = false,
        )
    }

    private fun hasLiquidScriptHashStatusChanges(
        currentStatuses: Map<String, String?>,
        persistedStatuses: Map<String, String?>,
    ): Boolean {
        if (persistedStatuses.isEmpty()) {
            return currentStatuses.values.any { !it.isNullOrBlank() }
        }
        persistedStatuses.forEach { (scriptHash, persistedStatus) ->
            if (currentStatuses[scriptHash] != persistedStatus) return true
        }
        return currentStatuses.any { (scriptHash, currentStatus) ->
            !currentStatus.isNullOrBlank() && persistedStatuses[scriptHash] != currentStatus
        }
    }

    private fun saveLiquidScriptHashStatusSnapshot(
        walletId: String,
        statuses: Map<String, String?>,
    ) {
        secureStorage.saveLiquidScriptHashStatuses(
            walletId = walletId,
            statuses = statuses.filterValues { !it.isNullOrBlank() },
        )
    }

    private fun rememberLiquidScriptHashStatuses(statuses: Map<String, String?>) {
        scriptHashStatusCache.clear()
        scriptHashStatusCache.putAll(statuses.filterValues { !it.isNullOrBlank() })
    }

    suspend fun sync(
        forceFullScan: Boolean = false,
        showFullSyncProgress: Boolean = false,
    ): Boolean {
        if (!syncMutex.tryLock()) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Liquid sync already in progress, queuing re-sync")
            pendingSyncRequested = true
            pendingForceFullSyncRequested = pendingForceFullSyncRequested || forceFullScan
            pendingFullSyncProgressRequested = pendingFullSyncProgressRequested || showFullSyncProgress
            return false
        }
        try {
            return withContext(Dispatchers.IO) {
                syncInternal(
                    forceFullScan = forceFullScan,
                    showFullSyncProgress = showFullSyncProgress,
                )
            }
        } finally {
            syncMutex.unlock()
            if (pendingSyncRequested) {
                val queuedForceFullSync = pendingForceFullSyncRequested
                val queuedShowFullSyncProgress = pendingFullSyncProgressRequested
                pendingSyncRequested = false
                pendingForceFullSyncRequested = false
                pendingFullSyncProgressRequested = false
                repositoryScope.launch {
                    sync(
                        forceFullScan = queuedForceFullSync,
                        showFullSyncProgress = queuedShowFullSyncProgress,
                    )
                }
            }
        }
    }

    private suspend fun syncInternal(
        forceFullScan: Boolean,
        showFullSyncProgress: Boolean,
    ): Boolean {
        val syncGeneration = walletSwitchGeneration
        val wollet = lwkWollet ?: run {
            SecureLog.w(TAG, "Cannot sync - wallet not loaded")
            return false
        }
        val client = lwkClient ?: run {
            SecureLog.w(TAG, "Cannot sync - not connected")
            return false
        }

        return try {
            if (syncGeneration != walletSwitchGeneration) return false
            pendingSyncRequested = false
            pendingForceFullSyncRequested = false
            pendingFullSyncProgressRequested = false
            _liquidState.value = _liquidState.value.copy(isSyncing = true)
            val currentTipHeight =
                runCatching { client.tip().height() }
                    .getOrNull()
            val previousTipHeight = lastKnownBlockHeight
            val newBlockDetected =
                currentTipHeight != null &&
                    previousTipHeight != null &&
                    currentTipHeight > previousTipHeight
            updateLiquidFullSyncProgress(
                showFullSyncProgress = showFullSyncProgress,
                status = "Preparing sync...",
                current = 0UL,
                total = 0UL,
            )

            val hasUntrackedScriptHashes =
                subscribedScriptHashes.isNotEmpty() &&
                    getAllRevealedLiquidScriptHashes(wollet).any { it !in subscribedScriptHashes }
            val shouldRefreshScriptHashStatusCache =
                forceFullScan || subscribedScriptHashes.isEmpty() || hasUntrackedScriptHashes

            // An empty status cache means there is no baseline of what LWK has
            // already processed - the pre-check must be bypassed so a scan runs.
            // Callers deliberately clear the cache to force exactly this.
            val canUseCachedStatuses =
                !forceFullScan &&
                    !newBlockDetected &&
                    subscribedScriptHashes.isNotEmpty() &&
                    !hasUntrackedScriptHashes &&
                    scriptHashStatusCache.isNotEmpty()
            if (canUseCachedStatuses) {
                val hasChanges =
                    liquidElectrumProxy?.checkForScriptHashChanges(scriptHashStatusCache) ?: true
                if (!hasChanges) {
                    if (syncGeneration != walletSwitchGeneration) return false
                    if (currentTipHeight != null) {
                        lastKnownBlockHeight = currentTipHeight
                    }
                    scheduleLiquidTransactionSearchIndexRefresh(currentWalletId, _liquidState.value.transactions)
                    _liquidState.value = _liquidState.value.copy(
                        isSyncing = false,
                        lastSyncTimestamp = System.currentTimeMillis(),
                        error = null,
                    )
                    return true
                }
            }

            prewarmLiquidTransactionHistoryCache(wollet)

            val walletId = currentWalletId
            val liquidGapLimit = getConfiguredLiquidGapLimit(walletId)
            val hadChanges = try {
                runFullScanWithTimeout(
                    client = client,
                    wollet = wollet,
                    liquidGapLimit = liquidGapLimit,
                    showFullSyncProgress = showFullSyncProgress,
                )
            } catch (e: Exception) {
                if (isTransientLwkSyncError(e)) {
                    if (BuildConfig.DEBUG) Log.w(TAG, "Transient Liquid sync error, retrying - ${e.message}")
                    delay(1_000.milliseconds)
                    runFullScanWithTimeout(
                        client = client,
                        wollet = wollet,
                        liquidGapLimit = liquidGapLimit,
                        showFullSyncProgress = showFullSyncProgress,
                    )
                } else throw e
            }
            if (syncGeneration != walletSwitchGeneration) return false
            if (hadChanges) {
                updateLiquidFullSyncProgress(
                    showFullSyncProgress = showFullSyncProgress,
                    status = "Applying updates...",
                    current = 0UL,
                    total = 0UL,
                )
                refreshLiquidWalletStateLightweight(
                    wollet = wollet,
                    switchGeneration = syncGeneration,
                    keepSyncing = showFullSyncProgress,
                )
                updateLiquidFullSyncProgress(
                    showFullSyncProgress = showFullSyncProgress,
                    status = "Refreshing address cache...",
                    current = 0UL,
                    total = 0UL,
                )
                val detailedRefreshJob = scheduleDetailedLiquidTransactionRefresh(wollet, syncGeneration)
                if (showFullSyncProgress) {
                    detailedRefreshJob.join()
                }
                refreshScriptHashStatusCache(wollet)
                subscribeNewlyRevealedAddresses()
                lastKnownBlockHeight =
                    runCatching { client.tip().height() }
                        .getOrNull()
                        ?: currentTipHeight
                        ?: lastKnownBlockHeight
            } else {
                if (syncGeneration == walletSwitchGeneration) {
                    if (currentTipHeight != null) {
                        lastKnownBlockHeight = currentTipHeight
                    }
                    _liquidState.value = _liquidState.value.copy(
                        isSyncing = false,
                        lastSyncTimestamp = System.currentTimeMillis(),
                        error = null,
                    )
                }
                if (shouldRefreshScriptHashStatusCache) {
                    refreshScriptHashStatusCache(wollet)
                    subscribeNewlyRevealedAddresses()
                }
            }

            SecureLog.d(
                TAG,
                "Liquid sync complete - balance=${_liquidState.value.balanceSats} sats, ${_liquidState.value.transactions.size} txs",
            )
            true
        } catch (e: LwkException) {
            logError("LWK sync failed", e)
            if (syncGeneration == walletSwitchGeneration) {
                _liquidState.value = _liquidState.value.copy(
                    isSyncing = false,
                    error = "Sync failed - ${e.message}",
                )
            }
            false
        } catch (e: TimeoutCancellationException) {
            logError("LWK sync timed out", e)
            if (syncGeneration == walletSwitchGeneration) {
                _liquidState.value = _liquidState.value.copy(
                    isSyncing = false,
                    isFullSyncing = false,
                    isTransactionHistoryLoading = false,
                    syncProgress = null,
                    error = "Liquid sync timed out",
                )
            }
            false
        } catch (e: CancellationException) {
            if (syncGeneration == walletSwitchGeneration) {
                _liquidState.value = _liquidState.value.copy(
                    isSyncing = false,
                    error = null,
                )
            }
            throw e
        } catch (e: Exception) {
            logError("Liquid sync failed", e)
            if (syncGeneration == walletSwitchGeneration) {
                _liquidState.value = _liquidState.value.copy(
                    isSyncing = false,
                    error = "Sync failed - ${e.message}",
                )
            }
            false
        } finally {
            if (syncGeneration == walletSwitchGeneration) {
                clearLiquidFullSyncProgress(showFullSyncProgress)
            }
        }
    }

    fun refreshCachedWalletState() {
        val wollet = lwkWollet ?: return
        invalidateMetadataCache()
        refreshLiquidWalletState(
            wollet = wollet,
            updateLastSyncTimestamp = false,
        )
    }

    fun patchCurrentAddressLabelIfCurrent(
        address: String,
        label: String?,
    ) {
        val currentState = _liquidState.value
        if (currentState.currentAddress != address || currentState.currentAddressLabel == label) return
        // Stay on the current receive address; labels only update display here.
        _liquidState.value = currentState.copy(currentAddressLabel = label)
    }

    private fun updateTransactionInPlace(
        txid: String,
        transform: (LiquidTransaction) -> LiquidTransaction,
    ) {
        val currentState = _liquidState.value
        val existingTx = currentState.transactions.firstOrNull { it.txid == txid } ?: return
        val updatedTx = transform(existingTx)
        if (updatedTx == existingTx) return
        _liquidState.value = currentState.copy(
            transactions = currentState.transactions.map { if (it.txid == txid) updatedTx else it },
        )
        upsertLiquidTransactionSearchDocument(currentWalletId, updatedTx)
    }

    private fun prewarmLiquidTransactionHistoryCache(wollet: Wollet) {
        prewarmTxidList(wollet.transactions().mapTo(linkedSetOf()) { it.txid().toString() }.toList())
    }

    private fun prewarmTxidList(knownTxids: List<String>) {
        try {
            if (knownTxids.isEmpty()) return

            val proxy = liquidElectrumProxy ?: return
            val uncached = electrumCache.findMissingRawTxids(knownTxids)
            if (uncached.isEmpty()) {
                if (BuildConfig.DEBUG) Log.d(TAG, "All ${knownTxids.size} Liquid txs already in persistent cache")
                return
            }

            val warmed = proxy.pipelineFetchTransactions(uncached)
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "Liquid prewarmed $warmed/${uncached.size} uncached txs (${knownTxids.size - uncached.size} already cached)",
                )
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Liquid tx history warmup failed - ${e.message}")
        }
    }

    suspend fun startRealTimeSubscriptions(): SubscriptionResult =
        withContext(Dispatchers.IO) {
            val walletId = currentWalletId ?: return@withContext SubscriptionResult.FAILED
            val wollet = lwkWollet ?: return@withContext SubscriptionResult.FAILED
            val proxy = liquidElectrumProxy ?: return@withContext SubscriptionResult.FAILED

            stopNotificationCollector()

            val allScriptHashes = getAllRevealedLiquidScriptHashes(wollet)
            if (allScriptHashes.isEmpty()) {
                logWarn("Failed to start Liquid subscriptions - no revealed script hashes", Exception("No addresses"))
                return@withContext SubscriptionResult.FAILED
            }

            val currentStatuses = proxy.startSubscriptions(allScriptHashes)
            if (currentStatuses.isEmpty()) {
                SecureLog.w(TAG, "Failed to start Liquid subscriptions - proxy returned empty status set")
                return@withContext SubscriptionResult.FAILED
            }

            lastKnownBlockHeight =
                runCatching { lwkClient?.tip()?.height() }
                    .getOrNull()

            subscribedScriptHashes.clear()
            subscribedScriptHashes.addAll(currentStatuses.keys)

            val persistedStatuses = secureStorage.getLiquidScriptHashStatuses(walletId)
            val needsSync = hasLiquidScriptHashStatusChanges(currentStatuses, persistedStatuses)

            val result =
                if (needsSync) {
                    scriptHashStatusCache.clear()
                    if (sync()) {
                        if (scriptHashStatusCache.isEmpty()) {
                            rememberLiquidScriptHashStatuses(currentStatuses)
                        }
                        subscribeNewlyRevealedAddresses()
                        saveLiquidScriptHashStatusSnapshot(walletId, scriptHashStatusCache.toMap())
                        SubscriptionResult.SYNCED
                    } else {
                        // Sync failed - do NOT persist the server's statuses. Keeping the
                        // stale persisted snapshot forces change detection (and a scan)
                        // on the next launch instead of hiding the unprocessed changes.
                        SubscriptionResult.FAILED
                    }
                } else {
                    rememberLiquidScriptHashStatuses(currentStatuses)
                    saveLiquidScriptHashStatusSnapshot(walletId, scriptHashStatusCache.toMap())
                    SubscriptionResult.NO_CHANGES
                }

            startNotificationCollector(proxy)
            result
        }

    private fun startNotificationCollector(proxy: CachingElectrumProxy) {
        notificationCollectorJob?.cancel()
        notificationDebounceJob?.cancel()
        notificationDebounceJob = null
        notificationSyncJob?.cancel()
        notificationSyncJob = null
        val collectorGeneration = walletSwitchGeneration
        notificationCollectorJob =
            repositoryScope.launch {
                val pendingNotifications = mutableListOf<ElectrumNotification>()

                fun launchDebouncedSync() {
                    notificationDebounceJob?.cancel()
                    notificationDebounceJob =
                        launch {
                            delay(NOTIFICATION_DEBOUNCE_MS.milliseconds)
                            if (collectorGeneration != walletSwitchGeneration) return@launch
                            notificationSyncJob?.join()
                            if (collectorGeneration != walletSwitchGeneration) return@launch
                            val batch = pendingNotifications.toList()
                            pendingNotifications.clear()
                            if (batch.isEmpty()) return@launch

                            notificationSyncJob =
                                repositoryScope.launch {
                                    if (collectorGeneration != walletSwitchGeneration) return@launch
                                    scriptHashStatusCache.clear()
                                    if (sync()) {
                                        subscribeNewlyRevealedAddresses()
                                        currentWalletId?.let { walletId ->
                                            if (scriptHashStatusCache.isNotEmpty()) {
                                                saveLiquidScriptHashStatusSnapshot(walletId, scriptHashStatusCache.toMap())
                                            }
                                        }
                                    }
                                }
                        }
                }

                proxy.notifications.collect { notification ->
                    if (!currentCoroutineContext().isActive || collectorGeneration != walletSwitchGeneration) return@collect
                    if (notification is ElectrumNotification.ConnectionLost) {
                        SecureLog.w(TAG, "Liquid subscription socket reported connection lost")
                        _connectionEvents.tryEmit(ConnectionEvent.ConnectionLost)
                        return@collect
                    }

                    if (notification is ElectrumNotification.NewBlockHeader) {
                        lastKnownBlockHeight = notification.height.toUInt()
                    }

                    pendingNotifications.add(notification)
                    launchDebouncedSync()
                }
            }
    }

    private fun stopNotificationCollector() {
        notificationDebounceJob?.cancel()
        notificationDebounceJob = null
        notificationSyncJob?.cancel()
        notificationSyncJob = null
        notificationCollectorJob?.cancel()
        notificationCollectorJob = null
    }

    private fun refreshScriptHashStatusCache(wollet: Wollet) {
        val walletId = currentWalletId ?: return
        val proxy = liquidElectrumProxy ?: return
        val allScriptHashes = getAllRevealedLiquidScriptHashes(wollet)
        if (allScriptHashes.isEmpty()) return

        val statuses = proxy.subscribeScriptHashes(allScriptHashes)
        if (statuses.isEmpty()) return

        rememberLiquidScriptHashStatuses(statuses)
        saveLiquidScriptHashStatusSnapshot(walletId, statuses)
    }

    private fun subscribeNewlyRevealedAddresses() {
        val wollet = lwkWollet ?: return
        val proxy = liquidElectrumProxy ?: return
        val allScriptHashes = getAllRevealedLiquidScriptHashes(wollet)
        val newHashes = allScriptHashes.filter { it !in subscribedScriptHashes }
        if (newHashes.isEmpty()) return

        val newStatuses = proxy.subscribeAdditionalScriptHashes(newHashes)
        subscribedScriptHashes.addAll(newHashes)
        scriptHashStatusCache.putAll(newStatuses.filterValues { !it.isNullOrBlank() })
    }

    private fun getAllRevealedLiquidScriptHashes(wollet: Wollet): List<String> {
        val scriptHashes = linkedSetOf<String>()
        val usedIndices = collectLiquidUsedIndices(wollet)
        val reservedAddresses = collectReservedLiquidExternalAddresses(currentWalletId)
        val gapLimit = getConfiguredLiquidGapLimit().coerceAtLeast(1)
        val currentReceive =
            runCatching {
                resolveEarliestUnusedLiquidExternalAddress(wollet)
            }.getOrNull()

        runCatching {
            val descriptor = wollet.descriptor()
            addLiquidScriptHashesForKeychain(
                scriptHashes = scriptHashes,
                descriptor = descriptor,
                chain = Chain.EXTERNAL,
                coverageIndex = maxOf(
                    currentReceive?.index?.toInt() ?: -1,
                    usedIndices.highestExternalUsedIndex + gapLimit,
                    gapLimit - 1,
                ),
            )
            addLiquidScriptHashesForKeychain(
                scriptHashes = scriptHashes,
                descriptor = descriptor,
                chain = Chain.INTERNAL,
                coverageIndex = maxOf(
                    usedIndices.highestInternalUsedIndex + gapLimit,
                    gapLimit - 1,
                ),
            )
        }

        reservedAddresses.forEach { address ->
            computeLiquidScriptHashForAddress(address)?.let(scriptHashes::add)
        }

        runCatching {
            wollet.txos().forEach { txo ->
                if (txo.extInt() == Chain.INTERNAL) {
                    computeLiquidScriptHashForAddress(txo.address().toString())?.let(scriptHashes::add)
                }
            }
        }

        return scriptHashes.toList()
    }

    private fun addLiquidScriptHashesForKeychain(
        scriptHashes: MutableSet<String>,
        descriptor: WolletDescriptor,
        chain: Chain,
        coverageIndex: Int,
    ) {
        if (coverageIndex < 0) return
        for (i in 0..coverageIndex) {
            runCatching {
                descriptor.scriptPubkey(chain, i.toUInt()).bytes()
            }.getOrNull()
                ?.let(::computeLiquidScriptHashForBytes)
                ?.let(scriptHashes::add)
        }
    }

    private fun computeLiquidScriptHashForBytes(scriptBytes: ByteArray): String? =
        try {
            BitcoinUtils.computeScriptHash(scriptBytes)
        } catch (e: Exception) {
            logWarn("Failed to derive Liquid script hash", e)
            null
        }

    private fun computeLiquidScriptHashForAddress(address: String): String? {
        if (!isLikelyLiquidAddress(address)) {
            return null
        }
        return try {
            val scriptBytes = Address(address).scriptPubkey().bytes()
            computeLiquidScriptHashForBytes(scriptBytes)
        } catch (e: Exception) {
            // Only log unexpected liquid parse failures; BTC leftovers are filtered above.
            logWarn("Failed to derive Liquid script hash for ${summarizeValue(address)}", e)
            null
        }
    }

    // ════════════════════════════════════════════
    // Address Generation
    // ════════════════════════════════════════════

    /** Get the earliest unused receive address (confidential Liquid address). */
    fun getNewAddress(): String? {
        val wollet = lwkWollet ?: return null
        return try {
            val addressResult = resolveEarliestUnusedLiquidExternalAddress(
                wollet = wollet,
                walletId = currentWalletId,
            )
            val address = addressResult.address
            val addressIndex = addressResult.index
            val walletId = currentWalletId
            val label = if (walletId != null) secureStorage.getLiquidAddressLabel(walletId, address) else null
            _liquidState.value = _liquidState.value.copy(
                currentAddress = address,
                currentAddressIndex = addressIndex,
                currentAddressLabel = label,
            )
            address
        } catch (e: LwkException) {
            logError("LWK error getting address", e)
            null
        } catch (e: Exception) {
            logError("Failed to get Liquid address", e)
            null
        }
    }

    /** Explicit "New" requests should advance past the currently shown receive address. */
    fun generateFreshAddress(): String? {
        val wollet = lwkWollet ?: return null
        return try {
            val addressResult = resolveFreshLiquidExternalAddress(
                wollet = wollet,
                walletId = currentWalletId,
            )
            val address = addressResult.address
            val addressIndex = addressResult.index
            val walletId = currentWalletId
            val label = if (walletId != null) secureStorage.getLiquidAddressLabel(walletId, address) else null
            _liquidState.value = _liquidState.value.copy(
                currentAddress = address,
                currentAddressIndex = addressIndex,
                currentAddressLabel = label,
            )
            address
        } catch (e: LwkException) {
            logError("LWK error generating fresh Liquid address", e)
            null
        } catch (e: Exception) {
            logError("Failed to generate fresh Liquid address", e)
            null
        }
    }

    /**
     * Memoised external-address derivation. `wollet.address(i)` crosses a JNI boundary and
     * is called hundreds to thousands of times on large wallets when rebuilding the address book.
     *
     * Returns null if [wollet] was destroyed mid-switch (L2 provider toggle race).
     */
    private fun liquidExternalAddressAt(wollet: Wollet, index: UInt): String? {
        if (wollet !== lwkWollet) return null
        liquidExternalAddressCache[index]?.let { return it }
        return try {
            val address = wollet.address(index).address().toString()
            if (wollet === lwkWollet) {
                liquidExternalAddressCache[index] = address
            }
            address
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // "object has already been destroyed" when unload races address-book refresh.
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "liquidExternalAddressAt failed at $index - ${e.message}")
            }
            null
        }
    }

    /**
     * Memoised internal (change) address derivation. Each derivation runs SLIP-77 blinding
     * key derivation + blech32 confidential encoding in Kotlin - cheap per call, but the
     * peek-ahead range can produce dozens of derivations per [getAllAddresses] invocation.
     */
    private fun liquidInternalAddressAt(
        descriptor: WolletDescriptor,
        isMainnet: Boolean,
        index: UInt,
    ): String? {
        liquidInternalAddressCache[index]?.let { return it }
        val script = descriptor.scriptPubkey(Chain.INTERNAL, index)
        val scriptBytes = script.bytes()
        if (scriptBytes.size < 2) return null
        val blindingKey = descriptor.deriveBlindingKey(script) ?: return null
        val blindingPubKey = ElectrumSeedUtil.publicKeyFromPrivate(blindingKey.bytes())
        val witnessVersion =
            if (scriptBytes[0].toInt() == 0x00) 0
            else (scriptBytes[0].toInt() - 0x50)
        val programLen = scriptBytes[1].toInt() and 0xFF
        val witnessProgram = scriptBytes.copyOfRange(2, 2 + programLen)
        val address =
            Blech32Util.encodeConfidentialAddress(
                blindingPubKey = blindingPubKey,
                witnessProgram = witnessProgram,
                witnessVersion = witnessVersion,
                isMainnet = isMainnet,
            )
        liquidInternalAddressCache[index] = address
        return address
    }

    fun getAddressPreview(limitPerSection: Int): Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>> {
        val wollet = lwkWollet ?: return Triple(emptyList(), emptyList(), emptyList())
        val walletId = currentWalletId ?: return Triple(emptyList(), emptyList(), emptyList())
        val network = lwkNetwork ?: return Triple(emptyList(), emptyList(), emptyList())
        // Bail if unload destroyed Wollet between the reads above and first use.
        if (wollet !== lwkWollet) return Triple(emptyList(), emptyList(), emptyList())
        val labels = secureStorage.getAllLiquidAddressLabels(walletId)
        val balanceByAddress = HashMap<String, ULong>()
        val externalTxCountByIndex = HashMap<UInt, Int>()
        val internalTxCountByIndex = HashMap<UInt, Int>()

        try {
            val policyAsset = network.policyAsset()
            wollet.utxos().forEach { utxo ->
                if (wollet !== lwkWollet) return Triple(emptyList(), emptyList(), emptyList())
                val address = utxo.address().toString()
                val secrets = utxo.unblinded()
                if (secrets.asset() == policyAsset) {
                    balanceByAddress[address] = (balanceByAddress[address] ?: 0UL) + secrets.value()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error listing Liquid UTXOs for address preview", e)
            if (wollet !== lwkWollet) return Triple(emptyList(), emptyList(), emptyList())
        }

        try {
            wollet.txos().forEach { txo ->
                val idx = txo.wildcardIndex()
                when (txo.extInt()) {
                    Chain.EXTERNAL -> externalTxCountByIndex[idx] = (externalTxCountByIndex[idx] ?: 0) + 1
                    Chain.INTERNAL -> internalTxCountByIndex[idx] = (internalTxCountByIndex[idx] ?: 0) + 1
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error listing Liquid TXOs for address preview", e)
        }

        val usedAddresses = mutableListOf<WalletAddress>()
        val externalUsedIndices = externalTxCountByIndex.keys

        externalUsedIndices.sorted().take(limitPerSection).forEach { index ->
            val address = liquidExternalAddressAt(wollet, index) ?: return@forEach
            usedAddresses.add(
                WalletAddress(
                    address = address,
                    index = index,
                    keychain = KeychainType.EXTERNAL,
                    label = labels[address],
                    balanceSats = balanceByAddress[address] ?: 0UL,
                    transactionCount = externalTxCountByIndex[index] ?: 0,
                    isUsed = true,
                ),
            )
        }

        val receiveAddresses = mutableListOf<WalletAddress>()
        var externalIndex = 0u
        var externalScanAttempts = 0
        while (receiveAddresses.size < limitPerSection && externalScanAttempts < limitPerSection * 4) {
            externalScanAttempts++
            if (externalIndex !in externalUsedIndices) {
                val address = liquidExternalAddressAt(wollet, externalIndex) ?: break
                val label = labels[address]
                val entry = WalletAddress(
                    address = address,
                    index = externalIndex,
                    keychain = KeychainType.EXTERNAL,
                    label = label,
                    balanceSats = 0UL,
                    transactionCount = 0,
                    isUsed = false,
                )
                receiveAddresses.add(entry)
            }
            externalIndex++
        }

        val changeAddresses = mutableListOf<WalletAddress>()
        try {
            val descriptor = wollet.descriptor()
            val isMainnet = network.isMainnet()
            internalTxCountByIndex.keys.sorted().take(limitPerSection).forEach { index ->
                val address = liquidInternalAddressAt(descriptor, isMainnet, index) ?: return@forEach
                usedAddresses.add(
                    WalletAddress(
                        address = address,
                        index = index,
                        keychain = KeychainType.INTERNAL,
                        label = labels[address],
                        balanceSats = balanceByAddress[address] ?: 0UL,
                        transactionCount = internalTxCountByIndex[index] ?: 0,
                        isUsed = true,
                    ),
                )
            }

            var internalIndex = 0u
            while (changeAddresses.size < limitPerSection) {
                if (internalIndex !in internalTxCountByIndex) {
                    val address = liquidInternalAddressAt(descriptor, isMainnet, internalIndex)
                    if (address != null) {
                        val label = labels[address]
                        val entry = WalletAddress(
                            address = address,
                            index = internalIndex,
                            keychain = KeychainType.INTERNAL,
                            label = label,
                            balanceSats = 0UL,
                            transactionCount = 0,
                            isUsed = false,
                        )
                        changeAddresses.add(entry)
                    }
                }
                internalIndex++
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error deriving Liquid address preview", e)
        }

        // Used tab lists every address with on-chain activity, funded or spent.
        // Do not reclassify empty used into Receive/Change (LWK indices still occupy for next receive).
        return Triple(receiveAddresses, changeAddresses, usedAddresses)
    }

    fun getAllAddresses(): Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>> {
        val wollet = lwkWollet ?: return Triple(emptyList(), emptyList(), emptyList())
        val walletId = currentWalletId ?: return Triple(emptyList(), emptyList(), emptyList())
        val network = lwkNetwork ?: return Triple(emptyList(), emptyList(), emptyList())
        if (wollet !== lwkWollet) return Triple(emptyList(), emptyList(), emptyList())
        val labels = secureStorage.getAllLiquidAddressLabels(walletId)

        // Bucket balances/counts by (chain, index) from wallet-owned utxos/txos. For UTXOs
        // we still need the address string (policy-asset only balances), but for txos we can
        // aggregate per-index and derive the address lazily through the peek cache, avoiding
        // thousands of `txo.address()` JNI calls on wallets with deep history.
        val balanceByAddress = HashMap<String, ULong>()
        val addressesWithUtxos = HashSet<String>()
        val externalTxCountByIndex = HashMap<UInt, Int>()
        val internalTxCountByIndex = HashMap<UInt, Int>()
        var maxInternalIndex = -1
        var maxExternalIndexFromTxos = -1

        try {
            val policyAsset = network.policyAsset()
            wollet.utxos().forEach { utxo ->
                if (wollet !== lwkWollet) return Triple(emptyList(), emptyList(), emptyList())
                val address = utxo.address().toString()
                addressesWithUtxos.add(address)
                val secrets = utxo.unblinded()
                if (secrets.asset() == policyAsset) {
                    balanceByAddress[address] = (balanceByAddress[address] ?: 0UL) + secrets.value()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error listing Liquid UTXOs for address balances", e)
            if (wollet !== lwkWollet) return Triple(emptyList(), emptyList(), emptyList())
        }

        try {
            wollet.txos().forEach { txo ->
                val idx = txo.wildcardIndex()
                when (txo.extInt()) {
                    Chain.EXTERNAL -> {
                        externalTxCountByIndex[idx] = (externalTxCountByIndex[idx] ?: 0) + 1
                        if (idx.toInt() > maxExternalIndexFromTxos) maxExternalIndexFromTxos = idx.toInt()
                    }
                    Chain.INTERNAL -> {
                        internalTxCountByIndex[idx] = (internalTxCountByIndex[idx] ?: 0) + 1
                        if (idx.toInt() > maxInternalIndex) maxInternalIndex = idx.toInt()
                    }
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error listing Liquid TXOs", e)
        }

        val receiveAddresses = mutableListOf<WalletAddress>()
        val changeAddresses = mutableListOf<WalletAddress>()
        val usedAddresses = mutableListOf<WalletAddress>()
        // Same gap for receive and change lists (mirrors sync subscription coverage).
        val gapLimit = getConfiguredLiquidGapLimit(walletId).coerceAtLeast(1)
        val targetUnusedCount = maxOf(gapLimit, ADDRESS_PEEK_AHEAD)

        // ── Change (internal) keychain ─────────────────────────────────
        val internalByIndex = linkedMapOf<UInt, WalletAddress>()
        try {
            val descriptor = wollet.descriptor()
            val isMainnet = network.isMainnet()
            // Cover gap past highest used change index; also honor peek floor for empty wallets.
            val peekEnd = maxOf(
                maxInternalIndex + gapLimit,
                gapLimit - 1,
                maxInternalIndex + ADDRESS_INTERNAL_PEEK_AHEAD,
            )
            for (i in 0..peekEnd) {
                val idx = i.toUInt()
                val txCount = internalTxCountByIndex[idx] ?: 0
                val address = liquidInternalAddressAt(descriptor, isMainnet, idx) ?: continue
                val balance = balanceByAddress[address] ?: 0UL
                val label = labels[address]
                // Used = on-chain activity only. Labels reserve receive selection, not Used tab.
                val isUsed = txCount > 0 || address in addressesWithUtxos
                internalByIndex[idx] =
                    WalletAddress(
                        address = address,
                        index = idx,
                        keychain = KeychainType.INTERNAL,
                        label = label,
                        balanceSats = balance,
                        transactionCount = txCount,
                        isUsed = isUsed,
                    )
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error deriving Liquid change addresses", e)
        }

        // ── Receive (external) keychain ────────────────────────────────
        val usedSummary = collectLiquidUsedIndices(wollet)
        val currentReceive =
            runCatching {
                resolveEarliestUnusedLiquidExternalAddress(
                    wollet = wollet,
                    walletId = walletId,
                )
            }.getOrNull()

        try {
            val highestExternalUsed = maxOf(
                usedSummary.highestExternalUsedIndex,
                maxExternalIndexFromTxos,
            )
            val lastExternalIndex = maxOf(
                currentReceive?.index?.toInt() ?: -1,
                highestExternalUsed,
                // Gap window past last used receive (same rule as change).
                highestExternalUsed + gapLimit,
                gapLimit - 1,
            )

            if (lastExternalIndex >= 0) {
                for (i in 0..lastExternalIndex) {
                    val index = i.toUInt()
                    val address = liquidExternalAddressAt(wollet, index) ?: break
                    val txCount = externalTxCountByIndex[index] ?: 0
                    val label = labels[address]
                    // Used = on-chain activity only. Labels reserve receive selection, not Used tab.
                    val isUsed = txCount > 0 || address in addressesWithUtxos
                    val balance = balanceByAddress[address] ?: 0UL
                    val entry =
                        WalletAddress(
                            address = address,
                            index = index,
                            keychain = KeychainType.EXTERNAL,
                            label = label,
                            balanceSats = balance,
                            transactionCount = txCount,
                            isUsed = isUsed,
                        )
                    if (isUsed) usedAddresses.add(entry) else receiveAddresses.add(entry)
                }
            }

            val nextIndex = (lastExternalIndex + 1).coerceAtLeast(0).toUInt()
            val extraCount = maxOf(0, targetUnusedCount - receiveAddresses.size)
            for (offset in 0 until extraCount) {
                val index = nextIndex + offset.toUInt()
                val address = liquidExternalAddressAt(wollet, index) ?: break
                val label = labels[address]
                val entry = WalletAddress(
                    address = address,
                    index = index,
                    keychain = KeychainType.EXTERNAL,
                    label = label,
                    balanceSats = 0UL,
                    transactionCount = 0,
                    isUsed = false,
                )
                receiveAddresses.add(entry)
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error deriving Liquid receive addresses", e)
        }

        val sortedChangeAddresses = internalByIndex.entries.sortedBy { it.key }.map { it.value }
        changeAddresses.addAll(sortedChangeAddresses.filter { !it.isUsed })
        usedAddresses.addAll(sortedChangeAddresses.filter { it.isUsed })

        // Top up change unused to the same target as receive when labels collapse early.
        if (changeAddresses.size < targetUnusedCount) {
            try {
                val descriptor = wollet.descriptor()
                val isMainnet = network.isMainnet()
                var nextChangeIndex =
                    (
                        (internalByIndex.keys.maxOrNull()?.toInt() ?: -1) + 1
                    ).coerceAtLeast(0).toUInt()
                var attempts = 0
                while (changeAddresses.size < targetUnusedCount && attempts < MAX_LIQUID_ADDRESS_SCAN_ATTEMPTS) {
                    attempts++
                    val address =
                        liquidInternalAddressAt(descriptor, isMainnet, nextChangeIndex) ?: break
                    val label = labels[address]
                    val entry =
                        WalletAddress(
                            address = address,
                            index = nextChangeIndex,
                            keychain = KeychainType.INTERNAL,
                            label = label,
                            balanceSats = 0UL,
                            transactionCount = 0,
                            isUsed = false,
                        )
                    changeAddresses.add(entry)
                    nextChangeIndex = nextChangeIndex.inc()
                }
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Error topping up Liquid change addresses", e)
            }
        }

        // Used tab lists every address with on-chain activity, funded or spent.
        // Do not reclassify empty used into Receive/Change (LWK indices still occupy for next receive).
        return Triple(receiveAddresses, changeAddresses, usedAddresses)
    }

    fun getAllUtxos(): List<UtxoInfo> {
        val wollet = lwkWollet ?: return emptyList()
        val walletId = currentWalletId ?: return emptyList()
        if (wollet !== lwkWollet) return emptyList()
        val labels = secureStorage.getAllLiquidAddressLabels(walletId)
        val frozenUtxos = secureStorage.getFrozenUtxos(walletId)

        return try {
            val txTimestamps =
                runCatching {
                    wollet.transactions().associate { walletTx ->
                        val txid = walletTx.txid().toString()
                        val ts = walletTx.timestamp()?.toLong()?.takeIf { it > 0L }
                        txid to ts
                    }
                }.getOrDefault(emptyMap())
            wollet.utxos().mapNotNull { utxo ->
                if (wollet !== lwkWollet) return emptyList()
                try {
                    val address = utxo.address().toString()
                    val outpointObj = utxo.outpoint()
                    val txid = outpointObj.txid().toString()
                    val vout = outpointObj.vout()
                    val outpoint = "$txid:$vout"
                    val secrets = utxo.unblinded()

                    UtxoInfo(
                        outpoint = outpoint,
                        txid = txid,
                        vout = vout,
                        address = address,
                        amountSats = secrets.value(),
                        label = labels[address],
                        isConfirmed = utxo.height() != null,
                        isFrozen = frozenUtxos.contains(outpoint),
                        assetId = secrets.asset(),
                        timestamp = txTimestamps[txid],
                    )
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.e(TAG, "Error parsing Liquid UTXO", e)
                    null
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Error listing Liquid UTXOs", e)
            emptyList()
        }
    }

    fun setUtxoFrozen(
        outpoint: String,
        frozen: Boolean,
    ) {
        val walletId = currentWalletId ?: return
        if (frozen) {
            secureStorage.freezeUtxo(walletId, outpoint)
        } else {
            secureStorage.unfreezeUtxo(walletId, outpoint)
        }
    }

    // ════════════════════════════════════════════
    // Send L-BTC
    // ════════════════════════════════════════════

    /**
     * Send L-BTC to a Liquid address.
     * Uses LWK's TxBuilder -> Signer -> Wollet.finalize -> Client.broadcast flow.
     *
     * @return Transaction ID on success
     */
    suspend fun previewLbtcSend(
        address: String,
        amountSats: Long,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        label: String? = null,
    ): LiquidSendPreview = withContext(Dispatchers.IO) {
        if (isMaxSend) {
            return@withContext previewDrainTransfer(
                address = address,
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
                label = label,
            )
        }
        if (amountSats <= 0L) {
            throw Exception("No spendable L-BTC available")
        }
        previewLbtcTransfer(
            recipients = listOf(Recipient(address, amountSats.toULong())),
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
            label = label,
        )
    }

    suspend fun previewLbtcSendMulti(
        recipients: List<Recipient>,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ): LiquidSendPreview = withContext(Dispatchers.IO) {
        previewLbtcTransfer(
            recipients = recipients,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
            label = label,
        )
    }

    /**
     * Sign and finalize the exact PSET the user reviewed, without broadcasting.
     * The result is held by the review dialog until the user presses Send.
     *
     * The PSET comes from the preview ([LiquidSendPreview.unsignedPsetBase64]),
     * so the signed transaction cannot drift from the reviewed inputs, change
     * address, or fee.
     */
    suspend fun signReviewedLiquidSend(preview: LiquidSendPreview): PreparedLiquidSend =
        withContext(Dispatchers.IO) {
            val unsignedBase64 = preview.unsignedPsetBase64
                ?: throw Exception(localizedString(R.string.send_error_requires_external_signing))
            val sendWalletId = currentWalletId ?: throw Exception("Wallet not loaded")
            val sendGeneration = walletSwitchGeneration
            val wollet = lwkWollet ?: throw Exception("Wallet not loaded")

            try {
                val pset = Pset(unsignedBase64)
                val signedPset = signPset(pset, expectedWalletId = sendWalletId)
                if (sendGeneration != walletSwitchGeneration || currentWalletId != sendWalletId) {
                    throw Exception(localizedString(R.string.send_error_wallet_changed))
                }
                val feeDetails = extractLiquidTxFeeDetails(wollet, pset, preview.feeRate)
                val finalizedPset = wollet.finalize(signedPset)
                val tx = finalizedPset.extractTx()
                val txidStr = tx.txid().toString()
                if (BuildConfig.DEBUG) Log.d(TAG, "Reviewed Liquid PSET signed - $txidStr")

                PreparedLiquidSend(
                    finalizedPsetBase64 = finalizedPset.toString(),
                    txid = txidStr,
                    walletId = sendWalletId,
                    walletGeneration = sendGeneration,
                    recipientAddress = preview.recipients.singleOrNull()?.address,
                    saveRecipientLabel = preview.recipients.size == 1,
                    feeRate = feeDetails?.feeRate ?: 0.0,
                    vsize = feeDetails?.vsize ?: 0.0,
                )
            } catch (e: LwkException) {
                logError("LWK error signing Liquid send", e)
                val shortfall = extractMissingSats(e.message)
                if (shortfall != null) {
                    throw Exception(
                        "Insufficient L-BTC for the send amount plus Liquid fee. Reduce the amount by at least $shortfall sats.",
                    )
                }
                throw Exception(
                    localizedString(R.string.sign_error_signing_failed_format, e.message ?: "unknown"),
                )
            } catch (e: Exception) {
                logError("Failed to sign Liquid send", e)
                throw Exception(
                    localizedString(R.string.sign_error_signing_failed_format, e.message ?: "unknown"),
                )
            }
        }

    /**
     * Broadcast a Liquid PSET previously signed by [signReviewedLiquidSend].
     * Refuses if the wallet changed after signing and verifies the txid matches
     * the reviewed transaction.
     */
    suspend fun broadcastPreparedLiquidSend(
        prepared: PreparedLiquidSend,
        label: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val client = lwkClient ?: throw Exception("Not connected to Electrum")
        if (currentWalletId != prepared.walletId || walletSwitchGeneration != prepared.walletGeneration) {
            throw Exception("Wallet changed during send - aborted before broadcast")
        }

        try {
            val pset = Pset(prepared.finalizedPsetBase64)
            val tx = pset.extractTx()
            require(tx.txid().toString().equals(prepared.txid, ignoreCase = true)) {
                localizedString(R.string.send_error_signed_tx_changed)
            }
            val txid = client.broadcast(tx)
            val txidStr = txid.toString()

            if (BuildConfig.DEBUG) Log.d(TAG, "Prepared Liquid send broadcast - $txidStr")

            val feeDetails =
                if (prepared.feeRate > 0.0 && prepared.vsize > 0.0) {
                    SecureStorage.LiquidTxFeeDetails(
                        feeRate = prepared.feeRate,
                        vsize = prepared.vsize,
                    )
                } else {
                    null
                }
            persistLiquidSendLabel(
                txid = txidStr,
                label = label,
                recipientAddress = prepared.recipientAddress,
                feeDetails = feeDetails,
                saveRecipientLabel = prepared.saveRecipientLabel,
            )

            runCatching { sync() }
                .onFailure { error ->
                    val syncError = (error as? Exception) ?: Exception(error.message ?: "Post-send sync failed")
                    logWarn("Post-send sync failed after Liquid broadcast", syncError)
                }

            txidStr
        } catch (e: Exception) {
            logError("Failed to broadcast prepared Liquid send", e)
            throw Exception("Send failed - ${e.message}")
        }
    }

    suspend fun sendLBTC(
        address: String,
        amountSats: Long,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        label: String? = null,
        saveRecipientLabel: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        if (isMaxSend) {
            return@withContext sendDrainTransfer(
                address = address,
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
                label = label,
                saveRecipientLabel = saveRecipientLabel,
            )
        }
        if (amountSats <= 0L) {
            throw Exception("No spendable L-BTC available")
        }
        sendLbtcTransfer(
            recipients = listOf(Recipient(address, amountSats.toULong())),
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
            label = label,
            saveRecipientLabel = saveRecipientLabel,
        )
    }

    suspend fun sendLBTCMulti(
        recipients: List<Recipient>,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ): String = withContext(Dispatchers.IO) {
        sendLbtcTransfer(
            recipients = recipients,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
            label = label,
            saveRecipientLabel = false,
        )
    }

    private suspend fun sendLbtcTransfer(
        recipients: List<Recipient>,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
        saveRecipientLabel: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val sendWalletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val sendGeneration = walletSwitchGeneration
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val client = lwkClient ?: throw Exception("Not connected to Electrum")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        require(recipients.isNotEmpty()) { "At least one Liquid recipient is required" }

        try {
            val pset = buildLbtcSendPset(
                wollet = wollet,
                network = network,
                recipients = recipients,
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
            )
            val feeDetails = extractLiquidTxFeeDetails(wollet, pset, feeRateSatPerVb)

            val signedPset: Pset = signPset(pset, expectedWalletId = sendWalletId)
            if (sendGeneration != walletSwitchGeneration || currentWalletId != sendWalletId) {
                throw Exception("Wallet changed during send - aborted before broadcast")
            }

            val finalizedPset: Pset = wollet.finalize(signedPset)

            // 4. Extract the transaction from the finalized PSET
            val tx = finalizedPset.extractTx()

            // 5. Broadcast
            val txid = client.broadcast(tx)
            val txidStr = txid.toString()

            if (BuildConfig.DEBUG) Log.d(TAG, "L-BTC sent successfully - $txidStr")

            persistLiquidSendLabel(
                txid = txidStr,
                label = label,
                recipientAddress = recipients.singleOrNull()?.address,
                feeDetails = feeDetails,
                saveRecipientLabel = saveRecipientLabel,
            )

            // Keep the send successful even if the post-broadcast sync fails.
            runCatching { sync() }
                .onFailure { error ->
                    val syncError = (error as? Exception) ?: Exception(error.message ?: "Post-send sync failed")
                    logWarn("Post-send sync failed after L-BTC broadcast", syncError)
                }

            txidStr
        } catch (e: LwkException) {
            logError("LWK error sending L-BTC", e)
            val shortfall = extractMissingSats(e.message)
            if (shortfall != null) {
                throw Exception(
                    "Insufficient L-BTC for the send amount plus Liquid fee. Reduce the amount by at least $shortfall sats.",
                )
            }
            throw Exception("Send failed - ${e.message}")
        } catch (e: Exception) {
            logError("Failed to send L-BTC", e)
            throw Exception("Send failed - ${e.message}")
        }
    }

    private suspend fun previewLbtcTransfer(
        recipients: List<Recipient>,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
        isMaxSend: Boolean = false,
    ): LiquidSendPreview = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        require(recipients.isNotEmpty()) { "At least one Liquid recipient is required" }

        val pset = buildLbtcSendPset(
            wollet = wollet,
            network = network,
            recipients = recipients,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
        )
        val details = wollet.psetDetails(pset)
        val balance = details.balance()
        try {
            val feeSats = balance.fee().toLong()
            val changeOutput = extractLiquidPreviewChangeOutput(pset, recipients, network, wollet)
            val totalRecipientSats = recipients.sumOf { it.amountSats.toLong() }
            val availableSats =
                selectedUtxos
                    ?.takeIf { it.isNotEmpty() }
                    ?.sumOf { it.amountSats.toLong() }
                    ?: _liquidState.value.balanceSats.coerceAtLeast(0L)
            val txVBytes = if (feeRateSatPerVb > 0.0) feeSats.toDouble() / feeRateSatPerVb else null
            val effectiveFeeRate = if (txVBytes != null && txVBytes > 0.0) feeSats.toDouble() / txVBytes else feeRateSatPerVb
            LiquidSendPreview(
                kind = LiquidSendKind.LBTC,
                recipientDisplay =
                    if (recipients.size == 1) {
                        recipients.first().address
                    } else {
                        "${recipients.size} Liquid recipients"
                    },
                recipients = recipients,
                totalRecipientSats = totalRecipientSats,
                feeSats = feeSats,
                changeSats = changeOutput?.amountSats,
                changeAddress = changeOutput?.address,
                feeRate = effectiveFeeRate,
                availableSats = availableSats,
                remainingSats = (availableSats - totalRecipientSats - feeSats).coerceAtLeast(0L),
                label = label?.trim()?.takeIf { it.isNotBlank() },
                isMaxSend = isMaxSend,
                selectedUtxoCount = selectedUtxos?.size ?: 0,
                txVBytes = txVBytes,
                inputs = extractLiquidPreviewInputs(wollet, pset, selectedUtxos),
                unsignedPsetBase64 = pset.toString(),
            )
        } finally {
            balance.destroy()
            details.destroy()
        }
    }

    /**
     * Build a drain PSET and return a preview. One PSET build - no binary search.
     * The drain recipient amount is read back from the PSET outputs.
     */
    private suspend fun previewDrainTransfer(
        address: String,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
    ): LiquidSendPreview = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")

        val pset = buildDrainPset(
            wollet = wollet,
            network = network,
            address = address,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
        )
        val details = wollet.psetDetails(pset)
        val balance = details.balance()
        try {
            val feeSats = balance.fee().toLong()
            val availableSats =
                selectedUtxos
                    ?.takeIf { it.isNotEmpty() }
                    ?.sumOf { it.amountSats.toLong() }
                    ?: _liquidState.value.balanceSats.coerceAtLeast(0L)
            val totalRecipientSats =
                extractLiquidPreviewRecipientAmount(
                    pset = pset,
                    recipientAddress = address,
                ) ?: (availableSats - feeSats).coerceAtLeast(0L)
            val txVBytes = if (feeRateSatPerVb > 0.0) feeSats.toDouble() / feeRateSatPerVb else null
            val effectiveFeeRate = if (txVBytes != null && txVBytes > 0.0) feeSats.toDouble() / txVBytes else feeRateSatPerVb
            LiquidSendPreview(
                kind = LiquidSendKind.LBTC,
                recipientDisplay = address,
                recipients = listOf(Recipient(address, totalRecipientSats.toULong())),
                totalRecipientSats = totalRecipientSats,
                feeSats = feeSats,
                changeSats = null,
                changeAddress = null,
                feeRate = effectiveFeeRate,
                availableSats = availableSats,
                remainingSats = 0L,
                label = label?.trim()?.takeIf { it.isNotBlank() },
                isMaxSend = true,
                selectedUtxoCount = selectedUtxos?.size ?: 0,
                txVBytes = txVBytes,
                inputs = extractLiquidPreviewInputs(wollet, pset, selectedUtxos),
                unsignedPsetBase64 = pset.toString(),
            )
        } finally {
            balance.destroy()
            details.destroy()
        }
    }

    /**
     * Sign, finalize, and broadcast a drain PSET (max send).
     */
    private suspend fun sendDrainTransfer(
        address: String,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
        saveRecipientLabel: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val sendWalletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val sendGeneration = walletSwitchGeneration
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val client = lwkClient ?: throw Exception("Not connected to Electrum")
        val network = lwkNetwork ?: throw Exception("Network not initialized")

        try {
            val pset = buildDrainPset(
                wollet = wollet,
                network = network,
                address = address,
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
            )
            val feeDetails = extractLiquidTxFeeDetails(wollet, pset, feeRateSatPerVb)
            val signedPset: Pset = signPset(pset, expectedWalletId = sendWalletId)
            if (sendGeneration != walletSwitchGeneration || currentWalletId != sendWalletId) {
                throw Exception("Wallet changed during send - aborted before broadcast")
            }
            val finalizedPset: Pset = wollet.finalize(signedPset)
            val tx = finalizedPset.extractTx()
            val txid = client.broadcast(tx)
            val txidStr = txid.toString()

            if (BuildConfig.DEBUG) Log.d(TAG, "L-BTC drain sent successfully - $txidStr")

            persistLiquidSendLabel(
                txid = txidStr,
                label = label,
                recipientAddress = address,
                feeDetails = feeDetails,
                saveRecipientLabel = saveRecipientLabel,
            )

            runCatching { sync() }
                .onFailure { error ->
                    val syncError = (error as? Exception) ?: Exception(error.message ?: "Post-send sync failed")
                    logWarn("Post-send sync failed after L-BTC drain broadcast", syncError)
                }

            txidStr
        } catch (e: LwkException) {
            logError("LWK error draining L-BTC", e)
            val shortfall = extractMissingSats(e.message)
            if (shortfall != null) {
                throw Exception(
                    "Insufficient L-BTC for the send amount plus Liquid fee. Reduce the amount by at least $shortfall sats.",
                )
            }
            throw Exception("Send failed - ${e.message}")
        } catch (e: Exception) {
            logError("Failed to drain L-BTC", e)
            throw Exception("Send failed - ${e.message}")
        }
    }

    // ════════════════════════════════════════════
    // Send Liquid asset (non-L-BTC, e.g. USDT)
    // ════════════════════════════════════════════

    suspend fun previewAssetSend(
        address: String,
        amount: Long,
        assetId: String,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ): LiquidSendPreview = withContext(Dispatchers.IO) {
        require(amount > 0L) { "Amount must be positive" }
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")

        val recipient = Recipient(address, amount.toULong(), assetId)
        val pset = buildLbtcSendPset(
            wollet = wollet,
            network = network,
            recipients = listOf(recipient),
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
        )
        val details = wollet.psetDetails(pset)
        val balance = details.balance()
        try {
            val feeSats = balance.fee().toLong()
            val availableAsset = _liquidState.value.balanceForAsset(assetId).coerceAtLeast(0L)
            val txVBytes = if (feeRateSatPerVb > 0.0) feeSats.toDouble() / feeRateSatPerVb else null
            val effectiveFeeRate = if (txVBytes != null && txVBytes > 0.0) feeSats.toDouble() / txVBytes else feeRateSatPerVb
            LiquidSendPreview(
                kind = LiquidSendKind.LIQUID_ASSET,
                assetId = assetId,
                recipientDisplay = address,
                recipients = listOf(recipient),
                totalRecipientSats = amount,
                feeSats = feeSats,
                changeSats = null,
                changeAddress = null,
                feeRate = effectiveFeeRate,
                availableSats = availableAsset,
                remainingSats = (availableAsset - amount).coerceAtLeast(0L),
                label = label?.trim()?.takeIf { it.isNotBlank() },
                selectedUtxoCount = selectedUtxos?.size ?: 0,
                txVBytes = txVBytes,
                inputs = extractLiquidPreviewInputs(wollet, pset, selectedUtxos),
                unsignedPsetBase64 = pset.toString(),
            )
        } finally {
            balance.destroy()
            details.destroy()
        }
    }

    suspend fun sendAsset(
        address: String,
        amount: Long,
        assetId: String,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
        saveRecipientLabel: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        require(amount > 0L) { "Amount must be positive" }
        val sendWalletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val sendGeneration = walletSwitchGeneration
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val client = lwkClient ?: throw Exception("Not connected to Electrum")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        val ticker = LiquidAsset.resolve(assetId).ticker

        try {
            val recipient = Recipient(address, amount.toULong(), assetId)
            val pset = buildLbtcSendPset(
                wollet = wollet,
                network = network,
                recipients = listOf(recipient),
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
            )
            val feeDetails = extractLiquidTxFeeDetails(wollet, pset, feeRateSatPerVb)
            val signedPset: Pset = signPset(pset, expectedWalletId = sendWalletId)
            if (sendGeneration != walletSwitchGeneration || currentWalletId != sendWalletId) {
                throw Exception("Wallet changed during send - aborted before broadcast")
            }
            val finalizedPset: Pset = wollet.finalize(signedPset)
            val tx = finalizedPset.extractTx()
            val txid = client.broadcast(tx)
            val txidStr = txid.toString()

            if (BuildConfig.DEBUG) Log.d(TAG, "$ticker sent successfully - $txidStr")

            persistLiquidSendLabel(
                txid = txidStr,
                label = label,
                recipientAddress = address,
                feeDetails = feeDetails,
                saveRecipientLabel = saveRecipientLabel,
            )

            runCatching { sync() }
                .onFailure { error ->
                    val syncError = (error as? Exception) ?: Exception(error.message ?: "Post-send sync failed")
                    logWarn("Post-send sync failed after $ticker broadcast", syncError)
                }

            txidStr
        } catch (e: LwkException) {
            logError("LWK error sending $ticker", e)
            val shortfall = extractMissingSats(e.message)
            if (shortfall != null) {
                throw Exception(
                    "Insufficient L-BTC for the Liquid network fee. You need at least $shortfall more sats of L-BTC.",
                )
            }
            throw Exception("Send failed - ${e.message}")
        } catch (e: Exception) {
            logError("Failed to send $ticker", e)
            throw Exception("Send failed - ${e.message}")
        }
    }

    suspend fun createUnsignedAssetPset(
        address: String,
        amount: Long,
        assetId: String,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
    ): LiquidPsetDetails = withContext(Dispatchers.IO) {
        require(amount > 0L) { "Amount must be positive" }
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        val recipients = listOf(Recipient(address, amount.toULong(), assetId))
        val pset = buildLbtcSendPset(
            wollet = wollet,
            network = network,
            recipients = recipients,
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
        )
        val walletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val details =
            buildLiquidPsetDetails(
                pset = pset,
                recipients = recipients,
                selectedUtxos = selectedUtxos,
                assetId = assetId,
            )
        unsignedPsetSession = UnsignedPsetSession(walletId, walletSwitchGeneration)
        details
    }

    // ════════════════════════════════════════════
    // Swap Limits & Quotes
    // ════════════════════════════════════════════

    /**
     * Fetch min/max swap limits for a service + direction.
     * Lightweight call - suitable for firing on tab selection.
     */
    suspend fun getSwapLimits(
        direction: SwapDirection,
        service: SwapService,
    ): SwapLimits = withContext(Dispatchers.IO) {
        when (service) {
            SwapService.SIDESWAP -> {
                check(isSideSwapEnabled()) { "SideSwap is disabled in settings" }
                ensureSideSwapTorReadyIfNeeded()
                val status = sideSwapClient.getServerStatus()
                val walletInfo = sideSwapClient.walletInfo.value
                val isPegIn = direction == SwapDirection.BTC_TO_LBTC

                // Prefer dynamic min amounts from subscribe_value over server_status
                val minAmount = if (isPegIn) {
                    walletInfo.pegInMinAmount.takeIf { it > 0 } ?: status.minPegInAmount
                } else {
                    walletInfo.pegOutMinAmount.takeIf { it > 0 } ?: status.minPegOutAmount
                }

                SwapLimits(
                    service = service,
                    direction = direction,
                    minAmount = minAmount,
                    maxAmount = 0, // SideSwap doesn't publish a max
                    serviceFeePercent = if (isPegIn) status.serverFeePercentPegIn else status.serverFeePercentPegOut,
                )
            }
        }
    }

    suspend fun getSwapQuote(
        direction: SwapDirection,
        amountSats: Long,
        service: SwapService,
    ): SwapQuote = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        try {
            when (service) {
                SwapService.SIDESWAP -> getSideSwapQuote(direction, amountSats)
            }
        } finally {
            logTiming("getSwapQuote[$service/$direction]", startedAt)
        }
    }

    private suspend fun getSideSwapQuote(
        direction: SwapDirection,
        amountSats: Long,
    ): SwapQuote {
        check(isSideSwapEnabled()) { "SideSwap is disabled in settings" }
        ensureSideSwapTorReadyIfNeeded()
        val isPegIn = direction == SwapDirection.BTC_TO_LBTC

        val status = sideSwapClient.getServerStatus()
        val walletInfo = sideSwapClient.walletInfo.value
        val feePercent = if (isPegIn) status.serverFeePercentPegIn else status.serverFeePercentPegOut
        val serviceFee = (amountSats * feePercent / 100).toLong()
        val btcFeeRate = status.bitcoinFeeRate
        val liquidFeeRate = normalizeSideSwapLiquidFeeRate(status.elementsFeeRate)

        // Estimated time based on hot wallet balance from subscribe_value API:
        // Peg-in -  amount <= pegInWalletBalance  → 2 BTC conf (~20 min)
        //          amount >  pegInWalletBalance  → 102 BTC conf (~17 hrs)
        // Peg-out - amount <= pegOutWalletBalance → 2 Liquid conf (~2 min)
        //          amount >  pegOutWalletBalance → ~20-30 min
        val estimatedTime = if (isPegIn) {
            if (walletInfo.pegInWalletBalance > 0 && amountSats <= walletInfo.pegInWalletBalance) {
                "~20 min (2 BTC confirmations)"
            } else if (walletInfo.pegInWalletBalance > 0) {
                "~17 hrs (102 BTC confirmations)"
            } else {
                "~20 min (2 BTC confirmations)" // No wallet info yet - show optimistic
            }
        } else {
            if (walletInfo.pegOutWalletBalance > 0 && amountSats <= walletInfo.pegOutWalletBalance) {
                "~20 min (2 BTC confirmations)"
            } else if (walletInfo.pegOutWalletBalance > 0) {
                "~20-30 min"
            } else {
                "~2-30 min" // No wallet info yet
            }
        }

        // Network fees:
        // - Sending-chain fee is paid separately by the user.
        // - Receive-side payout fee is deducted from the amount received.
        val btcNetworkFee: Long
        val liquidNetworkFee: Long
        val recvAmount: Long
        if (isPegIn) {
            btcNetworkFee = estimateNetworkFeeSats(TYPICAL_BTC_TX_VSIZE, btcFeeRate)
            liquidNetworkFee = estimateNetworkFeeSats(SIDESWAP_PEG_IN_LIQUID_TX_VSIZE, liquidFeeRate)
            recvAmount = (amountSats - serviceFee - liquidNetworkFee).coerceAtLeast(0)
        } else {
            liquidNetworkFee = estimateNetworkFeeSats(TYPICAL_LIQUID_TX_VSIZE, liquidFeeRate)
            btcNetworkFee = estimateNetworkFeeSats(status.pegOutBitcoinTxVsize, btcFeeRate)
            recvAmount = (amountSats - serviceFee - btcNetworkFee).coerceAtLeast(0)
        }

        // Prefer dynamic min amounts from subscribe_value over server_status
        val minAmount = if (isPegIn) {
            walletInfo.pegInMinAmount.takeIf { it > 0 } ?: status.minPegInAmount
        } else {
            walletInfo.pegOutMinAmount.takeIf { it > 0 } ?: status.minPegOutAmount
        }

        return SwapQuote(
            service = SwapService.SIDESWAP,
            direction = direction,
            sendAmount = amountSats,
            receiveAmount = recvAmount,
            serviceFee = serviceFee,
            btcNetworkFee = btcNetworkFee,
            liquidNetworkFee = liquidNetworkFee,
            providerMinerFee = 0L,
            btcFeeRate = btcFeeRate,
            liquidFeeRate = liquidFeeRate,
            minAmount = minAmount,
            maxAmount = 0, // SideSwap doesn't publish a max
            estimatedTime = estimatedTime,
        )
    }

    private fun normalizeSideSwapLiquidFeeRate(rawElementsFeeRate: Double): Double {
        if (rawElementsFeeRate <= 0.0) return DEFAULT_LIQUID_SWAP_FEE_RATE
        val candidate =
            if (rawElementsFeeRate < 0.001) {
                rawElementsFeeRate * 100_000.0
            } else {
                rawElementsFeeRate
            }
        return candidate.coerceIn(DEFAULT_LIQUID_SWAP_FEE_RATE, MAX_SIDESWAP_LIQUID_FEE_RATE)
    }


    // ── Helpers ──

    private data class LiquidPreviewChangeOutput(
        val address: String? = null,
        val amountSats: Long? = null,
    )

    private fun extractLiquidPreviewChangeOutput(
        pset: Pset,
        recipients: List<Recipient>,
        network: Network,
        wollet: Wollet,
    ): LiquidPreviewChangeOutput? {
        return try {
            val recipientScripts =
                recipients.mapNotNull { recipient ->
                    runCatching { Address(recipient.address).scriptPubkey().toString() }.getOrNull()
                }.toSet()
            val descriptor = wollet.descriptor()
            val isMainnet = network.isMainnet()

            pset.outputs().firstNotNullOfOrNull { output ->
                val script = output.scriptPubkey()
                val scriptStr = script.toString()
                val scriptBytes = script.bytes()

                if (scriptStr in recipientScripts || scriptBytes.size < 2) {
                    return@firstNotNullOfOrNull null
                }

                val blindingKey = descriptor.deriveBlindingKey(script)
                    ?: return@firstNotNullOfOrNull null

                val blindingPubKey =
                    ElectrumSeedUtil.publicKeyFromPrivate(blindingKey.bytes())
                val witnessVersion =
                    if (scriptBytes[0].toInt() == 0x00) 0
                    else (scriptBytes[0].toInt() - 0x50)
                val programLen = scriptBytes[1].toInt() and 0xFF
                val witnessProgram = scriptBytes.copyOfRange(2, 2 + programLen)

                LiquidPreviewChangeOutput(
                    address =
                        Blech32Util.encodeConfidentialAddress(
                            blindingPubKey = blindingPubKey,
                            witnessProgram = witnessProgram,
                            witnessVersion = witnessVersion,
                            isMainnet = isMainnet,
                        ),
                    amountSats = output.amount()?.toLong(),
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolve the wallet UTXOs a preview PSET spends, in PSET input order, so
     * the send review can list them with the amount taken from each.
     */
    private fun extractLiquidPreviewInputs(
        wollet: Wollet,
        pset: Pset,
        selectedUtxos: List<UtxoInfo>?,
    ): List<LiquidInputInfo> {
        val psetInputs = pset.inputs()
        if (psetInputs.isEmpty()) return emptyList()
        val known = HashMap<String, Pair<Long, String?>>()
        try {
            wollet.utxos().forEach { utxo ->
                try {
                    val outpoint = utxo.outpoint()
                    val secrets = utxo.unblinded()
                    known["${outpoint.txid()}:${outpoint.vout()}"] = secrets.value().toLong() to secrets.asset()
                } catch (_: Exception) {
                    // Unresolvable UTXOs fall back to the selected-UTXO snapshot below.
                }
            }
        } catch (_: Exception) {
            // Wallet UTXO lookup is best-effort; outpoints are listed without amounts.
        }
        selectedUtxos?.forEach { utxo ->
            known.putIfAbsent(
                utxo.outpoint,
                utxo.amountSats.toLong() to (utxo.assetId ?: LiquidAsset.LBTC_ASSET_ID),
            )
        }
        return psetInputs.map { input ->
            val outpoint = "${input.previousTxid()}:${input.previousVout()}"
            val match = known[outpoint]
            LiquidInputInfo(outpoint = outpoint, amount = match?.first, assetId = match?.second)
        }
    }

    private fun extractLiquidPreviewRecipientAmount(
        pset: Pset,
        recipientAddress: String,
    ): Long? {
        return try {
            val recipientScript = Address(recipientAddress).scriptPubkey().toString()
            pset.outputs()
                .firstOrNull { output -> output.scriptPubkey().toString() == recipientScript }
                ?.amount()
                ?.toLong()
        } catch (_: Exception) {
            null
        }
    }


    private suspend fun ensureSideSwapTorReadyIfNeeded() {
        if (secureStorage.getSideSwapApiSource() != SecureStorage.SIDESWAP_API_TOR) return
        if (!torManager.isReady()) {
            torManager.start()
            if (!torManager.awaitReady(30_000L)) {
                throw Exception("Tor connection timed out")
            }
            delay(500.milliseconds)
        }
    }


    suspend fun estimateLbtcSendFee(
        address: String,
        amountSats: Long,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
    ): Long = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        val pset = buildLbtcSendPset(
            wollet = wollet,
            network = network,
            recipients = listOf(Recipient(address, amountSats.toULong())),
            feeRateSatPerVb = feeRateSatPerVb,
            selectedUtxos = selectedUtxos,
        )
        val details = wollet.psetDetails(pset)
        try {
            details.balance().fee().toLong()
        } finally {
            details.destroy()
        }
    }

    suspend fun getMaxSpendableLbtc(
        address: String,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
    ): Long = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        val balance =
            selectedUtxos
                ?.takeIf { it.isNotEmpty() }
                ?.sumOf { it.amountSats.toLong() }
                ?: _liquidState.value.balanceSats.coerceAtLeast(0L)
        if (balance <= 0L) return@withContext 0L

        findMaxExactSendAmount(
            upperBoundSats = balance,
            canSendAmount = { candidate ->
            try {
                buildLbtcSendPset(
                    wollet = wollet,
                    network = network,
                    recipients = listOf(Recipient(address, candidate.toULong())),
                    feeRateSatPerVb = feeRateSatPerVb,
                    selectedUtxos = selectedUtxos,
                )
                true
            } catch (e: LwkException) {
                if (e.isTransactionInsufficientFundsError()) {
                    false
                } else {
                    throw e
                }
            }
            },
        )
    }

    fun buildLbtcSendPset(
        wollet: Wollet,
        network: Network,
        recipients: List<Recipient>,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>? = null,
    ): Pset {
        require(recipients.isNotEmpty()) { "At least one recipient is required" }
        require(recipients.all { it.amountSats > 0UL }) { "Recipient amounts must be positive" }
        require(recipients.all { BitcoinUtils.isLiquidMainnetAddress(it.address) }) {
            BitcoinUtils.UNSUPPORTED_NON_MAINNET_LIQUID_MESSAGE
        }

        val hasNonLbtcRecipient = recipients.any { recipient ->
            val assetId = recipient.assetId
            assetId != null && !LiquidAsset.isPolicyAsset(assetId)
        }
        val effectiveUtxos = if (hasNonLbtcRecipient && selectedUtxos != null) {
            augmentWithLbtcUtxos(wollet, selectedUtxos)
        } else {
            selectedUtxos
        }

        return withLiquidConsolidateFallback(effectiveUtxos) { preferChangeOnly ->
            val txBuilder = network.txBuilder()
            applyUtxoSelection(txBuilder, wollet, effectiveUtxos, preferChangeOnly)
            recipients.forEach { recipient ->
                val assetId = recipient.assetId
                if (assetId != null && !LiquidAsset.isPolicyAsset(assetId)) {
                    txBuilder.addRecipient(Address(recipient.address), recipient.amountSats, assetId)
                } else {
                    txBuilder.addLbtcRecipient(Address(recipient.address), recipient.amountSats)
                }
            }
            // Fail closed instead of silently raising a user-reviewed fee:
            // a below-minimum rate must be re-confirmed, not coerced.
            require(feeRateSatPerVb in DEFAULT_LIQUID_SWAP_FEE_RATE..MAX_SIDESWAP_LIQUID_FEE_RATE) {
                "Fee rate ${feeRateSatPerVb}sat/vB outside $DEFAULT_LIQUID_SWAP_FEE_RATE..$MAX_SIDESWAP_LIQUID_FEE_RATE - review again"
            }
            txBuilder.feeRate((feeRateSatPerVb * 1000.0).toFloat())
            txBuilder.finish(wollet)
        }
    }

    /**
     * Build a PSET that drains the entire L-BTC balance to a single address.
     * Uses LWK's native `drainLbtcWallet()` + `drainLbtcTo()` so the builder
     * handles coin selection and fee deduction in one pass -- no binary search.
     */
    fun buildDrainPset(
        wollet: Wollet,
        network: Network,
        address: String,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>? = null,
    ): Pset {
        require(BitcoinUtils.isLiquidMainnetAddress(address)) {
            BitcoinUtils.UNSUPPORTED_NON_MAINNET_LIQUID_MESSAGE
        }
        // Drain intentionally is not change-only - spend the full balance.
        val txBuilder = network.txBuilder()
        applyUtxoSelection(txBuilder, wollet, selectedUtxos, preferChangeOnly = false)
        txBuilder.drainLbtcWallet()
        txBuilder.drainLbtcTo(Address(address))
        require(feeRateSatPerVb in DEFAULT_LIQUID_SWAP_FEE_RATE..MAX_SIDESWAP_LIQUID_FEE_RATE) {
            "Fee rate ${feeRateSatPerVb}sat/vB outside $DEFAULT_LIQUID_SWAP_FEE_RATE..$MAX_SIDESWAP_LIQUID_FEE_RATE - review again"
        }
        txBuilder.feeRate((feeRateSatPerVb * 1000.0).toFloat())
        return txBuilder.finish(wollet)
    }

    private fun applyUtxoSelection(
        txBuilder: lwk.TxBuilder,
        wollet: Wollet,
        selectedUtxos: List<UtxoInfo>?,
        preferChangeOnly: Boolean? = null,
    ) {
        selectedUtxos
            ?.takeIf { it.isNotEmpty() }
            ?.let { requestedUtxos ->
                // Fail closed - manual coin control must not bypass the frozen
                // do-not-spend flag. The automatic path below filters frozen;
                // the manual path returns early so check explicitly here.
                val frozenOutpoints = currentWalletId?.let { secureStorage.getFrozenUtxos(it) }.orEmpty()
                if (frozenOutpoints.isNotEmpty()) {
                    val frozenSelected = requestedUtxos.map { it.outpoint }.filter { it in frozenOutpoints }
                    require(frozenSelected.isEmpty()) {
                        "Cannot send using frozen UTXOs - unfreeze coins or change selection"
                    }
                }
                val selectedOutpoints = requestedUtxos.map { it.outpoint }.toSet()
                val walletUtxos =
                    wollet.utxos().filter { utxo ->
                        val outpoint = utxo.outpoint()
                        "${outpoint.txid()}:${outpoint.vout()}" in selectedOutpoints
                    }
                if (walletUtxos.size != selectedOutpoints.size) {
                    throw Exception("Some selected Liquid UTXOs are no longer available")
                }
                txBuilder.setWalletUtxos(walletUtxos.map { it.outpoint() })
                return
            }

        // No manual selection - exclude frozen UTXOs from automatic coin selection.
        // Frozen status is an app-level do-not-spend flag that LWK knows nothing about.
        // When consolidate-change is on, prefer INTERNAL (change) outs first.
        val frozenOutpoints = currentWalletId?.let { secureStorage.getFrozenUtxos(it) }.orEmpty()
        val useChangeOnly = preferChangeOnly ?: secureStorage.getConsolidateChange()
        val allUtxos = wollet.utxos()
        val spendableUtxos =
            allUtxos.filter { utxo ->
                val outpoint = utxo.outpoint()
                "${outpoint.txid()}:${outpoint.vout()}" !in frozenOutpoints
            }
        val pool =
            if (useChangeOnly) {
                val changeAddresses = liquidChangeAddressSet(wollet)
                val changeOnly =
                    spendableUtxos.filter { utxo ->
                        runCatching { utxo.address().toString() in changeAddresses }.getOrDefault(false)
                    }
                // Empty change set → normal pool (toggle must not brick sends).
                changeOnly.ifEmpty { spendableUtxos }
            } else {
                spendableUtxos
            }
        if (pool.size != allUtxos.size || frozenOutpoints.isNotEmpty() || useChangeOnly) {
            txBuilder.setWalletUtxos(pool.map { it.outpoint() })
        }
    }

    /** Collect known INTERNAL (change) addresses from spent/unspent TXOs + a short lookahead. */
    private fun liquidChangeAddressSet(wollet: Wollet): Set<String> {
        val addresses = linkedSetOf<String>()
        val descriptor = runCatching { wollet.descriptor() }.getOrNull() ?: return emptySet()
        val isMainnet = lwkNetwork?.isMainnet() == true
        try {
            wollet.txos().forEach { txo ->
                if (txo.extInt() == Chain.INTERNAL) {
                    liquidInternalAddressAt(descriptor, isMainnet, txo.wildcardIndex())?.let { addresses += it }
                }
            }
        } catch (_: Exception) {
            // Best-effort - still try lookahead below.
        }
        // Lookahead so fresh unused change outs still count as INTERNAL.
        var i = 0u
        while (i < 40u) {
            liquidInternalAddressAt(descriptor, isMainnet, i)?.let { addresses += it }
            i++
        }
        return addresses
    }

    /**
     * Prefer change UTXOs first when enabled; retry without the restriction if
     * selection fails for insufficient funds. Manual coin control skips this.
     */
    private fun <T> withLiquidConsolidateFallback(
        selectedUtxos: List<UtxoInfo>?,
        build: (preferChangeOnly: Boolean?) -> T,
    ): T {
        if (!secureStorage.getConsolidateChange() || !selectedUtxos.isNullOrEmpty()) {
            return build(null)
        }
        return try {
            build(true)
        } catch (e: Exception) {
            if (!e.isTransactionInsufficientFundsError()) throw e
            build(false)
        }
    }

    /**
     * When coin control selects only non-L-BTC UTXOs, the tx builder still needs
     * L-BTC inputs to cover the fee. This adds all unfrozen L-BTC UTXOs to the
     * selection so the builder can pick from them for fee coverage.
     */
    private fun augmentWithLbtcUtxos(
        wollet: Wollet,
        selectedUtxos: List<UtxoInfo>,
    ): List<UtxoInfo> {
        val selectedOutpoints = selectedUtxos.map { it.outpoint }.toSet()
        val hasLbtcSelected = selectedUtxos.any { utxo ->
            val assetId = utxo.assetId
            assetId == null || LiquidAsset.isPolicyAsset(assetId)
        }
        if (hasLbtcSelected) return selectedUtxos

        val policyAssetId = lwkNetwork?.policyAsset()
        val frozenOutpoints = currentWalletId?.let { secureStorage.getFrozenUtxos(it) }.orEmpty()
        val lbtcUtxos = wollet.utxos()
            .filter { utxo ->
                val outpoint = utxo.outpoint()
                val op = "${outpoint.txid()}:${outpoint.vout()}"
                op !in selectedOutpoints &&
                    op !in frozenOutpoints &&
                    utxo.unblinded().asset() == policyAssetId
            }
            .map { utxo ->
                val outpoint = utxo.outpoint()
                val txid = outpoint.txid().toString()
                val vout = outpoint.vout()
                val secrets = utxo.unblinded()
                UtxoInfo(
                    outpoint = "$txid:$vout",
                    txid = txid,
                    vout = vout,
                    amountSats = secrets.value(),
                    address = "",
                    isConfirmed = utxo.height() != null,
                    isFrozen = false,
                    assetId = secrets.asset(),
                )
            }
        return selectedUtxos + lbtcUtxos
    }

    /**
     * Create an unsigned PSET for watch-only wallets (external hardware signing).
     */
    suspend fun createUnsignedPset(
        address: String,
        amountSats: Long,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
    ): LiquidPsetDetails = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")

        val pset = if (isMaxSend) {
            buildDrainPset(
                wollet = wollet,
                network = network,
                address = address,
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
            )
        } else {
            if (amountSats <= 0L) throw Exception("No spendable L-BTC available")
            buildLbtcSendPset(
                wollet = wollet,
                network = network,
                recipients = listOf(Recipient(address, amountSats.toULong())),
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
            )
        }
        val recipients = listOf(Recipient(address, amountSats.coerceAtLeast(0L).toULong()))
        val walletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val details =
            buildLiquidPsetDetails(
                pset = pset,
                recipients = recipients,
                selectedUtxos = selectedUtxos,
                assetId = null,
                isMaxSend = isMaxSend,
            )
        unsignedPsetSession = UnsignedPsetSession(walletId, walletSwitchGeneration)
        details
    }

    /**
     * Import a signed PSET from an external signer and combine with the original unsigned PSET
     * so blinding metadata retained in the export survives QR size trimming.
     */
    suspend fun importSignedPset(
        signedPsetBase64: String,
        unsignedPsetBase64: String,
    ): LiquidPsetImportResult = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val session =
            unsignedPsetSession
                ?: throw Exception("No unsigned PSET session; create the PSET again")
        if (session.walletId != currentWalletId ||
            session.generation != walletSwitchGeneration
        ) {
            throw Exception("PSET was created for a different wallet session; create it again")
        }
        val trimmed = signedPsetBase64.trim()
        require(trimmed.isNotEmpty()) { "Empty PSET" }

        val original = Pset(unsignedPsetBase64)
        val signed = try {
            Pset(trimmed)
        } catch (e: Exception) {
            throw Exception("Invalid signed PSET", e)
        }

        val originalId = try {
            original.uniqueId().toString()
        } catch (e: Exception) {
            throw Exception("Could not read original PSET id", e)
        }

        val combined = try {
            original.combine(signed)
        } catch (_: Exception) {
            try {
                signed.combine(original)
            } catch (e: Exception) {
                throw Exception("Could not combine signed PSET with original", e)
            }
        }

        val combinedId = try {
            combined.uniqueId().toString()
        } catch (e: Exception) {
            throw Exception("Could not read combined PSET id", e)
        }
        if (combinedId != originalId) {
            throw Exception("Signed PSET does not match the reviewed transaction")
        }

        val details = wollet.psetDetails(combined)
        try {
            val missing = details.fingerprintsMissing()
            val ready = missing.isEmpty() || canFinalizePset(wollet, combined)
            LiquidPsetImportResult(
                combinedPsetBase64 = combined.toString(),
                isReadyToBroadcast = ready,
                missingFingerprints = missing,
            )
        } finally {
            details.destroy()
        }
    }

    /**
     * Finalize and broadcast a signed PSET after combine with the reviewed unsigned original.
     */
    suspend fun broadcastSignedPset(
        signedPsetBase64: String,
        unsignedPsetBase64: String,
        pendingLabel: String? = null,
        recipientAddress: String? = null,
        onProgress: (String) -> Unit = {},
    ): String = withContext(Dispatchers.IO) {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val client = lwkClient ?: throw Exception("Not connected to Electrum")
        val sendWalletId = currentWalletId ?: throw Exception("Wallet not loaded")
        val sendGeneration = walletSwitchGeneration

        onProgress("Combining PSET...")
        val imported = importSignedPset(signedPsetBase64, unsignedPsetBase64)
        if (!imported.isReadyToBroadcast) {
            val missing = imported.missingFingerprints.joinToString().ifBlank { "unknown" }
            throw Exception("PSET still missing signatures ($missing)")
        }

        if (sendGeneration != walletSwitchGeneration || currentWalletId != sendWalletId) {
            throw Exception("Wallet changed during send - aborted before broadcast")
        }

        onProgress("Finalizing PSET...")
        val combined = Pset(imported.combinedPsetBase64)
        val finalizedPset = try {
            wollet.finalize(combined)
        } catch (e: Exception) {
            throw Exception("Finalize failed - ${e.message}", e)
        }

        onProgress("Broadcasting...")
        val tx = finalizedPset.extractTx()
        val txid = client.broadcast(tx)
        val txidStr = txid.toString()

        if (BuildConfig.DEBUG) Log.d(TAG, "Signed PSET broadcast - $txidStr")
        // One unsigned session may be broadcast once; a replayed signed PSET
        // must be re-created and reviewed for the current wallet.
        unsignedPsetSession = null

        persistLiquidSendLabel(
            txid = txidStr,
            label = pendingLabel,
            recipientAddress = recipientAddress,
            feeDetails = null,
        )

        runCatching { sync() }
            .onFailure { error ->
                val syncError = (error as? Exception) ?: Exception(error.message ?: "Post-send sync failed")
                logWarn("Post-send sync failed after PSET broadcast", syncError)
            }

        txidStr
    }

    private fun buildLiquidPsetDetails(
        pset: Pset,
        recipients: List<Recipient>,
        selectedUtxos: List<UtxoInfo>?,
        assetId: String?,
        isMaxSend: Boolean = false,
    ): LiquidPsetDetails {
        val wollet = lwkWollet ?: throw Exception("Wallet not loaded")
        val network = lwkNetwork ?: throw Exception("Network not initialized")
        val details = wollet.psetDetails(pset)
        val balance = details.balance()
        try {
            val feeSats = balance.fee().toLong()
            val primaryRecipient = recipients.singleOrNull()
            val recipientAmount = if (isMaxSend && primaryRecipient != null) {
                extractLiquidPreviewRecipientAmount(pset, primaryRecipient.address)
                    ?: primaryRecipient.amountSats.toLong()
            } else {
                recipients.sumOf { it.amountSats.toLong() }
            }
            val changeOutput = extractLiquidPreviewChangeOutput(pset, recipients, network, wollet)
            val totalInputSats = selectedUtxos
                ?.takeIf { it.isNotEmpty() }
                ?.sumOf { it.amountSats.toLong() }
                ?: (recipientAmount + feeSats + (changeOutput?.amountSats ?: 0L))
            return LiquidPsetDetails(
                psetBase64 = pset.toString(),
                recipientAddress = primaryRecipient?.address,
                recipientAmountSats = recipientAmount,
                feeSats = feeSats,
                changeAmountSats = changeOutput?.amountSats,
                totalInputSats = totalInputSats,
                inputCount = pset.inputs().size,
                outputCount = pset.outputs().size,
                assetId = assetId,
                missingFingerprints = details.fingerprintsMissing(),
            )
        } finally {
            balance.destroy()
            details.destroy()
        }
    }

    private fun canFinalizePset(wollet: Wollet, pset: Pset): Boolean =
        try {
            wollet.finalize(pset)
            true
        } catch (_: Exception) {
            try {
                pset.finalize()
                true
            } catch (_: Exception) {
                false
            }
        }

    data class LiquidPsetImportResult(
        val combinedPsetBase64: String,
        val isReadyToBroadcast: Boolean,
        val missingFingerprints: List<String>,
    )


    private fun localizedString(
        id: Int,
        vararg formatArgs: Any,
    ): String =
        AppLocale
            .createLocalizedContext(context.applicationContext, secureStorage.getAppLocale())
            .getString(id, *formatArgs)

    private fun persistLiquidSendLabel(
        txid: String,
        label: String?,
        recipientAddress: String? = null,
        feeDetails: SecureStorage.LiquidTxFeeDetails? = null,
        saveRecipientLabel: Boolean = true,
    ) {
        val walletId = currentWalletId ?: return
        recipientAddress
            ?.takeIf { it.isNotBlank() }
            ?.let { addr ->
                secureStorage.saveLiquidTransactionRecipient(walletId, txid, addr)
            }
        feeDetails?.let { details ->
            secureStorage.saveLiquidTransactionFeeDetails(
                walletId = walletId,
                txid = txid,
                feeRate = details.feeRate,
                vsize = details.vsize,
            )
        }
        invalidateMetadataCache()
        updateTransactionInPlace(txid) {
            it.copy(
                recipientAddress = recipientAddress ?: it.recipientAddress,
                feeRate = feeDetails?.feeRate ?: it.feeRate,
                vsize = feeDetails?.vsize ?: it.vsize,
            )
        }
        val normalizedLabel = LabelUtils.normalize(label) ?: return
        secureStorage.saveLiquidTransactionLabel(walletId, txid, normalizedLabel)
        electrumCache.updateTransactionSearchLabel(
            walletId = walletId,
            layer = TransactionSearchLayer.LIQUID,
            txid = txid,
            label = normalizedLabel,
        )
        if (saveRecipientLabel) {
            recipientAddress
                ?.takeIf { it.isNotBlank() }
                ?.let { secureStorage.saveLiquidAddressLabel(walletId, it, normalizedLabel) }
        }
        updateTransactionInPlace(txid) { it.copy(memo = normalizedLabel) }
    }

    private fun extractLiquidTxFeeDetails(
        wollet: Wollet,
        pset: Pset,
        fallbackFeeRateSatPerVb: Double,
    ): SecureStorage.LiquidTxFeeDetails? {
        val details = wollet.psetDetails(pset)
        val balance = details.balance()
        return try {
            val feeSats = balance.fee().toLong()
            val txVBytes = if (fallbackFeeRateSatPerVb > 0.0) feeSats.toDouble() / fallbackFeeRateSatPerVb else null
            val effectiveFeeRate = if (txVBytes != null && txVBytes > 0.0) feeSats.toDouble() / txVBytes else fallbackFeeRateSatPerVb
            if (effectiveFeeRate > 0.0 && txVBytes != null && txVBytes > 0.0) {
                SecureStorage.LiquidTxFeeDetails(
                    feeRate = effectiveFeeRate,
                    vsize = txVBytes,
                )
            } else {
                null
            }
        } finally {
            balance.destroy()
            details.destroy()
        }
    }

    private fun estimateNetworkFeeSats(vsize: Int, feeRateSatPerVb: Double): Long {
        return kotlin.math.ceil(vsize * feeRateSatPerVb).toLong().coerceAtLeast(1L)
    }

    private fun extractMissingSats(message: String?): Long? {
        if (message.isNullOrBlank()) return null
        val match = Regex("""missing_sats:\s*(\d+)""").find(message) ?: return null
        return match.groupValues.getOrNull(1)?.toLongOrNull()
    }





    private fun shouldUseLiquidTor(): Boolean {
        val activeId = secureStorage.getActiveLiquidServerId() ?: return false
        val config = secureStorage.getLiquidServer(activeId) ?: return false
        return config.useTor || config.isOnionAddress()
    }

    private fun getLwkDbPath(walletId: String): String {
        val dir = File(context.filesDir, LWK_DB_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$walletId.db").absolutePath
    }

    private fun deleteWalletDatabaseFiles(walletId: String): Boolean {
        return deleteSqliteArtifacts(getLwkDbPath(walletId))
    }

    private fun deleteSqliteArtifacts(dbPath: String): Boolean {
        val sqliteFiles = listOf(
            File(dbPath),
            File("$dbPath-wal"),
            File("$dbPath-shm"),
            File("$dbPath-journal"),
        )

        var deletedAllExistingFiles = true
        sqliteFiles.forEach { file ->
            if (file.exists() && !file.delete()) {
                deletedAllExistingFiles = false
            }
        }

        return deletedAllExistingFiles && sqliteFiles.none { it.exists() }
    }

    fun close() {
        stopNotificationCollector()
        repositoryScope.cancel()
    }

    private fun logError(message: String, error: Exception) {
        SecureLog.e(TAG, message, error)
    }

    private fun logWarn(message: String, error: Exception) {
        SecureLog.w(TAG, message, error)
    }

    private fun logTiming(operation: String, startedAt: Long) {
        if (!BuildConfig.DEBUG) return
        Log.d(TAG, "$operation took ${System.currentTimeMillis() - startedAt}ms")
    }

    private fun summarizeValue(value: String?): String {
        if (value.isNullOrBlank()) return "null"
        return if (value.length <= 12) value else "${value.take(6)}...${value.takeLast(4)}"
    }

    enum class SubscriptionResult {
        NO_CHANGES,
        SYNCED,
        FAILED,
    }

    sealed interface ConnectionEvent {
        data object ConnectionLost : ConnectionEvent
    }
}


