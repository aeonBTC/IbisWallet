package github.aeonbtc.ibiswallet.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import github.aeonbtc.ibiswallet.BuildConfig
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.DryRunResult
import github.aeonbtc.ibiswallet.data.model.EstimatedSwapTerms
import github.aeonbtc.ibiswallet.data.model.KeychainType
import github.aeonbtc.ibiswallet.data.model.LiquidAsset
import github.aeonbtc.ibiswallet.data.model.LiquidElectrumConfig
import github.aeonbtc.ibiswallet.data.model.LiquidPsetDetails
import github.aeonbtc.ibiswallet.data.model.LiquidPsetState
import github.aeonbtc.ibiswallet.data.model.LiquidSendKind
import github.aeonbtc.ibiswallet.data.model.LiquidSendPreview
import github.aeonbtc.ibiswallet.data.model.LiquidSendState
import github.aeonbtc.ibiswallet.data.model.LiquidServersState
import github.aeonbtc.ibiswallet.data.model.LiquidSwapTxRole
import github.aeonbtc.ibiswallet.data.model.LiquidTxSource
import github.aeonbtc.ibiswallet.data.model.LiquidTxType
import github.aeonbtc.ibiswallet.data.model.LiquidWalletState
import github.aeonbtc.ibiswallet.data.model.PendingSwapPhase
import github.aeonbtc.ibiswallet.data.model.PendingSwapSession
import github.aeonbtc.ibiswallet.data.model.Recipient
import github.aeonbtc.ibiswallet.data.model.ServerConnectionTest
import github.aeonbtc.ibiswallet.data.model.SwapDirection
import github.aeonbtc.ibiswallet.data.model.SwapLimits
import github.aeonbtc.ibiswallet.data.model.SwapQuote
import github.aeonbtc.ibiswallet.data.model.SwapService
import github.aeonbtc.ibiswallet.data.model.SwapState
import github.aeonbtc.ibiswallet.data.model.SyncProgress
import github.aeonbtc.ibiswallet.data.model.TransactionSearchResult
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.data.model.WalletAddress
import github.aeonbtc.ibiswallet.data.model.WalletLayer
import github.aeonbtc.ibiswallet.data.repository.LiquidRepository
import github.aeonbtc.ibiswallet.data.swap.buildBitcoinSwapFundingRequest
import github.aeonbtc.ibiswallet.data.swap.buildLiquidSwapFundingRequest
import github.aeonbtc.ibiswallet.data.swap.resolveSideSwapRequestedReceiveAddress
import github.aeonbtc.ibiswallet.localization.AppLocale
import github.aeonbtc.ibiswallet.service.ConnectivityKeepAlivePolicy
import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.tor.TorState
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.util.Bip329LabelNetwork
import github.aeonbtc.ibiswallet.util.Bip329LabelScope
import github.aeonbtc.ibiswallet.util.Bip329Labels
import github.aeonbtc.ibiswallet.util.CertificateFirstUseException
import github.aeonbtc.ibiswallet.util.CertificateMismatchException
import github.aeonbtc.ibiswallet.util.SecureLog
import github.aeonbtc.ibiswallet.util.ServerConnectError
import github.aeonbtc.ibiswallet.util.isTransactionInsufficientFundsError
import github.aeonbtc.ibiswallet.util.SingleFlightGate
import github.aeonbtc.ibiswallet.viewmodel.LiquidViewModel.Companion.HEARTBEAT_MAX_FAILURES
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * ViewModel for all Layer 2 (Liquid Network) operations.
 * Fully separate from WalletViewModel - manages its own state, lifecycle,
 * and coordinates LiquidRepository for LWK and SideSwap operations.
 */
class LiquidViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = getApplication<Application>()

    companion object {
        private const val TAG = "LiquidViewModel"

        private const val CONNECTION_TIMEOUT_TOR_MS = 30_000L
        private const val CONNECTION_TIMEOUT_CLEARNET_MS = 15_000L
        private const val TOR_BOOTSTRAP_TIMEOUT_MS = 60_000L
        private const val TOR_POST_BOOTSTRAP_DELAY_MS = 2_500L
        private const val BACKGROUND_SYNC_INTERVAL_MS = 300_000L
        private const val REVIEW_ORDER_VALIDITY_MS = 5 * 60_000L
        private const val MIN_LIQUID_SEND_FEE_RATE = 0.1
        private const val HEARTBEAT_INTERVAL_MS = 60_000L
        private const val HEARTBEAT_RETRY_INTERVAL_MS = 15_000L
        private const val HEARTBEAT_PING_TIMEOUT_MS = 10_000L
        private const val HEARTBEAT_MAX_FAILURES = 3
        private const val RECONNECT_BASE_DELAY_MS = 5_000L
        private const val RECONNECT_MAX_DELAY_MS = 60_000L
        private const val RECONNECT_MAX_ATTEMPTS = 10
        private const val ADDRESS_BOOK_PREVIEW_SIZE = 20
        /** Max wait for cancelled LWK workers before destroying Wollet on unload. */
        private const val LIQUID_UNLOAD_JOB_JOIN_TIMEOUT_MS = 2_000L
    }

    private val secureStorage = SecureStorage.getInstance(application)
    private val torManager = TorManager.getInstance(application)
    private val repository = LiquidRepository(application, secureStorage, torManager)

    // ── Observable State ──

    val liquidState: StateFlow<LiquidWalletState> = repository.liquidState
    val loadedWalletId: StateFlow<String?> = repository.loadedWalletId
    val isLiquidConnected: StateFlow<Boolean> = repository.isConnected
    val torState: StateFlow<TorState> = torManager.torState

    // Dismissed via "Work offline"; persisted as "user disconnected" so the choice
    // survives app restarts, and stays hidden until the user reconnects
    private val _liquidBannerDismissed = MutableStateFlow(repository.isUserDisconnected())
    val liquidBannerDismissed: StateFlow<Boolean> = _liquidBannerDismissed

    private val _activeLayer = MutableStateFlow(WalletLayer.LAYER1)
    val activeLayer: StateFlow<WalletLayer> = _activeLayer

    private val _denominationState = MutableStateFlow(secureStorage.getLayer2Denomination())
    val denominationState: StateFlow<String> = _denominationState

    private val _swapState = MutableStateFlow<SwapState>(SwapState.Idle)
    val swapState: StateFlow<SwapState> = _swapState

    private val _sendState = MutableStateFlow<LiquidSendState>(LiquidSendState.Idle)
    val sendState: StateFlow<LiquidSendState> = _sendState

    private val _sendDraft = MutableStateFlow(emptySendDraft())
    val sendDraft: StateFlow<SendScreenDraft> = _sendDraft

    private val _pendingSwaps = MutableStateFlow<List<PendingSwapSession>>(emptyList())
    val pendingSwaps: StateFlow<List<PendingSwapSession>> = _pendingSwaps

    private val _allLiquidAddresses =
        MutableStateFlow<Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>>>(
            Triple(emptyList(), emptyList(), emptyList()),
        )
    val allLiquidAddresses: StateFlow<Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>>> =
        _allLiquidAddresses

    private val _allLiquidUtxos = MutableStateFlow<List<UtxoInfo>>(emptyList())
    val allLiquidUtxos: StateFlow<List<UtxoInfo>> = _allLiquidUtxos

    private val _preSelectedLiquidUtxo = MutableStateFlow<UtxoInfo?>(null)
    val preSelectedLiquidUtxo: StateFlow<UtxoInfo?> = _preSelectedLiquidUtxo.asStateFlow()

    private val _liquidTransactionLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val liquidTransactionLabels: StateFlow<Map<String, String>> = _liquidTransactionLabels

    private val _liquidAddressLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val liquidAddressLabels: StateFlow<Map<String, String>> = _liquidAddressLabels

    private val _swapLimits = MutableStateFlow<Map<SwapService, SwapLimits>>(emptyMap())
    val swapLimits: StateFlow<Map<SwapService, SwapLimits>> = _swapLimits

    private val _liquidServersState = MutableStateFlow(LiquidServersState())
    val liquidServersState: StateFlow<LiquidServersState> = _liquidServersState

    private val _isLayer2Enabled = MutableStateFlow(false)
    val isLayer2Enabled: StateFlow<Boolean> = _isLayer2Enabled

    // Guards notification firing until the first post-connection sync completes,
    // preventing stale Liquid transactions from being treated as new on cold start.
    private val _initialLiquidSyncComplete = MutableStateFlow(false)
    val initialLiquidSyncComplete: StateFlow<Boolean> = _initialLiquidSyncComplete
    private val _pendingFullSyncProgress = MutableStateFlow<SyncProgress?>(null)
    val pendingFullSyncProgress: StateFlow<SyncProgress?> = _pendingFullSyncProgress.asStateFlow()

    // Per-wallet Liquid toggle - reactive map so UI recomposes on change
    private val _liquidEnabledWallets = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val liquidEnabledWallets: StateFlow<Map<String, Boolean>> = _liquidEnabledWallets

    // Per-wallet Liquid gap limit - reactive map so UI recomposes on change
    private val _liquidGapLimits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val liquidGapLimits: StateFlow<Map<String, Int>> = _liquidGapLimits

    // PSET export/sign/broadcast flow state for watch-only Liquid wallets
    private val _psetState = MutableStateFlow(LiquidPsetState())
    val psetState: StateFlow<LiquidPsetState> = _psetState

    // Connection state (mirrors WalletViewModel pattern)
    private val _isLiquidConnecting = MutableStateFlow(false)
    val isLiquidConnecting: StateFlow<Boolean> = _isLiquidConnecting

    private val _liquidConnectionError = MutableStateFlow<String?>(null)
    val liquidConnectionError: StateFlow<String?> = _liquidConnectionError

    private val _certDialogState = MutableStateFlow<CertDialogState?>(null)
    val certDialogState: StateFlow<CertDialogState?> = _certDialogState

    private val _liquidBlockHeight = MutableStateFlow<UInt?>(null)
    val liquidBlockHeight: StateFlow<UInt?> = _liquidBlockHeight

    // Tor toggle for Liquid
    private val _isLiquidTorEnabled = MutableStateFlow(false)
    val isLiquidTorEnabled: StateFlow<Boolean> = _isLiquidTorEnabled

    private val _liquidExplorer = MutableStateFlow(SecureStorage.LIQUID_EXPLORER_DISABLED)
    val liquidExplorer: StateFlow<String> = _liquidExplorer

    private val _sideSwapApiSource = MutableStateFlow(SecureStorage.SIDESWAP_API_DISABLED)
    val sideSwapApiSource: StateFlow<String> = _sideSwapApiSource

    // Auto-switch server on disconnect
    private val _liquidAutoSwitchServer = MutableStateFlow(false)
    val liquidAutoSwitchServer: StateFlow<Boolean> = _liquidAutoSwitchServer

    private val _settingsRefreshVersion = MutableStateFlow(0L)
    val settingsRefreshVersion: StateFlow<Long> = _settingsRefreshVersion

    // Connection job for cancellation
    private var connectionJob: Job? = null
    private var walletLifecycleJob: Job? = null
    private var pendingWalletLoadId: String? = null
    private var sideSwapMonitorJob: Job? = null
    private val swapMonitorJobs = linkedMapOf<String, Job>()
    private var lastLiquidConnectionReadyAtMs = 0L

    private var liquidFullSyncJob: Job? = null
    private var backgroundSyncJob: Job? = null
    private var heartbeatJob: Job? = null
    private var reconnectRetryJob: Job? = null

    private var liquidAddressRefreshJob: Job? = null
    private var liquidUtxoRefreshJob: Job? = null
    private var liquidLabelRefreshJob: Job? = null
    private val derivedSnapshotConsumers = java.util.concurrent.atomic.AtomicInteger(0)
    private var sendPreviewJob: Job? = null
    private var sendPreviewRequestId = 0L
    private val sendGate = SingleFlightGate()
    private val reviewPreparationMutex = Mutex()
    private val swapExecutionMutex = Mutex()
    private val autoSwitchVisited = linkedSetOf<String>()
    private val managedJobs = linkedSetOf<Job>()
    private var liquidContextActive = false
    private var swapScreenActive = false
    private var preparedSwapSession: PendingSwapSession? = null

    private val lifecycleCoordinator =
        AppLifecycleCoordinator(
            scope = viewModelScope,
            onBackgrounded = {
                ConnectivityKeepAlivePolicy.updateAppForegroundState(
                    context = appContext,
                    isInForeground = false,
                )
                val wasConnected = isLiquidConnected.value
                wipePreparedSwapReviewOnBackground()
                wasConnected
            },
            onForegrounded = { wasConnectedBeforeBackground, _ ->
                ConnectivityKeepAlivePolicy.updateAppForegroundState(
                    context = appContext,
                    isInForeground = true,
                )
                if (wasConnectedBeforeBackground && !isLiquidConnected.value) {
                    reconnectOnForeground()
                }
            },
        )

    // One-shot events
    private val _events = MutableSharedFlow<LiquidEvent>()
    val events: SharedFlow<LiquidEvent> = _events

    init {
        // Load persisted state
        _isLayer2Enabled.value = secureStorage.isLayer2Enabled()
        _isLiquidTorEnabled.value = activeLiquidServerRequiresTor()
        _liquidExplorer.value = secureStorage.getLiquidExplorer()
        _sideSwapApiSource.value = secureStorage.getSideSwapApiSource()
        _liquidAutoSwitchServer.value = secureStorage.isLiquidAutoSwitchEnabled()
        seedDefaultServers()
        migrateLegacyLiquidServerSelection()
        loadLiquidServers()

        // Wallet load handles the initial Liquid connection and SideSwap feed
        // once the active wallet is confirmed to support Liquid.

        viewModelScope.launch {
            loadedWalletId
                .collect { walletId ->
                    if (walletId == null) {
                        clearDerivedLiquidSnapshots()
                    } else {
                        refreshLiquidTransactionLabelSnapshots(walletId)
                        refreshDerivedSnapshotsIfObserved()
                    }
                }
        }

        // Re-show the connection banner after the next successful connection
        viewModelScope.launch {
            isLiquidConnected.collect { connected ->
                if (connected) _liquidBannerDismissed.value = false
            }
        }

        viewModelScope.launch {
            combine(
                isLiquidConnected,
                _isLayer2Enabled,
                _sideSwapApiSource,
                _liquidServersState.map { it.activeServerId },
            ) { connected, layer2Enabled, sideSwapSource, activeServerId ->
                listOf(
                    connected.toString(),
                    layer2Enabled.toString(),
                    sideSwapSource,
                    activeServerId.orEmpty(),
                )
            }
                .distinctUntilChanged()
                .collect {
                    syncForegroundConnectivityPolicy()
                }
        }

        viewModelScope.launch {
            liquidState
                .map { Triple(it.lastSyncTimestamp, it.currentAddress, it.currentAddressLabel) }
                .distinctUntilChanged()
                .collect {
                    if (loadedWalletId.value != null) {
                        refreshLiquidTransactionLabelSnapshots()
                        refreshDerivedSnapshotsIfObserved()
                    }
                }
        }

        viewModelScope.launch {
            liquidState
                .map { state -> state.isFullSyncing }
                .distinctUntilChanged()
                .collect { isFullSyncing ->
                    if (isFullSyncing) {
                        clearPendingFullSyncProgress()
                    }
                }
        }

        viewModelScope.launch {
            repository.connectionEvents.collect { event ->
                when (event) {
                    LiquidRepository.ConnectionEvent.ConnectionLost -> {
                        if (BuildConfig.DEBUG) {
                            Log.w(TAG, "Liquid subscription loss detected; checking server before reconnect")
                        }
                        handleLiquidSubscriptionLost()
                    }
                }
            }
        }
    }

    private fun clearDerivedLiquidSnapshots() {
        liquidAddressRefreshJob?.cancel()
        liquidUtxoRefreshJob?.cancel()
        liquidLabelRefreshJob?.cancel()
        _allLiquidAddresses.value = Triple(emptyList(), emptyList(), emptyList())
        _allLiquidUtxos.value = emptyList()
        _liquidAddressLabels.value = emptyMap()
        _liquidTransactionLabels.value = emptyMap()
    }

    private fun showPendingFullSyncProgress(status: String) {
        _pendingFullSyncProgress.value = SyncProgress(status = status)
    }

    private fun clearPendingFullSyncProgress() {
        _pendingFullSyncProgress.value = null
    }

    private fun refreshLiquidAddressBook() {
        liquidAddressRefreshJob?.cancel()
        liquidAddressRefreshJob =
            launchLiquidJob(Dispatchers.IO) {
                runCatching {
                    if (_allLiquidAddresses.value.first.isEmpty() &&
                        _allLiquidAddresses.value.second.isEmpty() &&
                        _allLiquidAddresses.value.third.isEmpty()
                    ) {
                        _allLiquidAddresses.value =
                            repository.getAddressPreview(ADDRESS_BOOK_PREVIEW_SIZE)
                    }
                    _allLiquidAddresses.value = repository.getAllAddresses()
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    // Unload/switch can destroy Wollet while this refresh is in flight.
                    SecureLog.w(TAG, "Liquid address book refresh skipped - ${error.message}")
                }
            }
    }

    private fun refreshLiquidUtxos() {
        liquidUtxoRefreshJob?.cancel()
        liquidUtxoRefreshJob =
            launchLiquidJob(Dispatchers.IO) {
                runCatching {
                    _allLiquidUtxos.value = repository.getAllUtxos()
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    SecureLog.w(TAG, "Liquid UTXO refresh skipped - ${error.message}")
                }
            }
    }

    private fun refreshLiquidTransactionLabelSnapshots(walletId: String? = loadedWalletId.value) {
        liquidLabelRefreshJob?.cancel()
        liquidLabelRefreshJob =
            launchLiquidJob(Dispatchers.IO) {
                _liquidAddressLabels.value =
                    walletId?.let { secureStorage.getAllLiquidAddressLabels(it) }.orEmpty()
                _liquidTransactionLabels.value =
                    walletId?.let { secureStorage.getAllLiquidTransactionLabels(it) }.orEmpty()
            }
    }

    fun acquireDerivedSnapshots() {
        derivedSnapshotConsumers.incrementAndGet()
        refreshDerivedSnapshotsIfObserved(force = true)
    }

    fun releaseDerivedSnapshots() {
        derivedSnapshotConsumers.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
    }

    private fun refreshDerivedSnapshotsIfObserved(force: Boolean = false) {
        if (!force && derivedSnapshotConsumers.get() <= 0) {
            return
        }
        refreshLiquidAddressBook()
        refreshLiquidUtxos()
    }

    private fun refreshCurrentLiquidSnapshots() {
        refreshLiquidTransactionLabelSnapshots()
        refreshDerivedSnapshotsIfObserved()
    }

    private fun refreshLiquidSnapshotsIfNeeded(walletId: String) {
        if (walletId == loadedWalletId.value) {
            refreshCurrentLiquidSnapshots()
        }
    }

    override fun onCleared() {
        lifecycleCoordinator.dispose()
        stopHeartbeat()
        stopReconnectRetry()
        cancelManagedJobs()
        sideSwapMonitorJob?.cancel()
        synchronized(swapMonitorJobs) {
            swapMonitorJobs.values.toList()
        }.forEach { it.cancel() }
        val cleanupScope = MainScope()
        cleanupScope.launch {
            try {
                repository.unloadWallet()
            } catch (_: Exception) { /* best-effort cleanup */ }
            try {
                repository.sideSwapClient.unsubscribeWalletInfo()
            } catch (_: Exception) { /* best-effort cleanup */ }
            try {
                repository.sideSwapClient.disconnect()
            } catch (_: Exception) { /* best-effort cleanup */ }
            repository.close()
            cleanupScope.cancel()
        }
        ConnectivityKeepAlivePolicy.updateLiquidState(
            context = appContext,
            connected = false,
            electrumUsesTor = false,
            externalTorRequired = false,
        )
    }

    private fun syncForegroundConnectivityPolicy() {
        ConnectivityKeepAlivePolicy.updateForegroundConnectivityEnabled(
            context = appContext,
            enabled = secureStorage.isForegroundConnectivityEnabled(),
        )
        ConnectivityKeepAlivePolicy.updateLiquidState(
            context = appContext,
            connected = isLiquidConnected.value,
            electrumUsesTor = isLiquidElectrumTorRequired(),
            externalTorRequired = shouldKeepLayer2ExternalTorRunning(),
        )
    }

    private fun isLiquidElectrumTorRequired(): Boolean {
        return isLiquidConnected.value && activeLiquidServerRequiresTor()
    }

    private fun shouldKeepTorRunningForLiquid(localTorRequirement: Boolean): Boolean {
        syncForegroundConnectivityPolicy()
        return localTorRequirement || ConnectivityKeepAlivePolicy.hasTorRequirementOutsideLiquid()
    }

    private fun launchLiquidJob(
        context: CoroutineContext = EmptyCoroutineContext,
        block: suspend CoroutineScope.() -> Unit,
    ): Job {
        val job = viewModelScope.launch(context = context, block = block)
        synchronized(managedJobs) {
            managedJobs += job
        }
        job.invokeOnCompletion {
            synchronized(managedJobs) {
                managedJobs.remove(job)
            }
        }
        return job
    }

    private fun cancelManagedJobs() {
        val jobs =
            synchronized(managedJobs) {
                managedJobs.toList()
            }
        jobs.forEach { it.cancel() }
        connectionJob = null
        walletLifecycleJob = null
        pendingWalletLoadId = null
    }

    /**
     * Cancel + briefly join managed jobs so address-book / sync workers leave LWK JNI
     * before [LiquidRepository.unloadWallet] destroys the Wollet (prevents
     * "object has already been destroyed" crashes when switching L2 providers).
     */
    private suspend fun cancelManagedJobsAndJoin() {
        val jobs =
            synchronized(managedJobs) {
                managedJobs.toList()
            }
        jobs.forEach { it.cancel() }
        connectionJob = null
        walletLifecycleJob = null
        pendingWalletLoadId = null
        jobs.forEach { job ->
            runCatching {
                withTimeoutOrNull(LIQUID_UNLOAD_JOB_JOIN_TIMEOUT_MS.milliseconds) {
                    job.join()
                }
            }
        }
    }

    private fun resetLiquidUiState() {
        cancelActiveSendPreview()
        _swapState.value = SwapState.Idle
        _sendState.value = LiquidSendState.Idle
        _sendDraft.value = emptySendDraft()
        _psetState.value = LiquidPsetState()
        _preSelectedLiquidUtxo.value = null
        preparedSwapSession = null
        _pendingSwaps.value = emptyList()
        _swapLimits.value = emptyMap()
        _isLiquidConnecting.value = false
        _liquidConnectionError.value = null
        _liquidBlockHeight.value = null
    }

    private fun cancelActiveSendPreview() {
        sendPreviewRequestId += 1
        sendPreviewJob?.cancel()
        sendPreviewJob = null
    }

    /**
     * Runs a broadcast job unless one is already in flight. The send state only flips to
     * Sending inside the launched job, so a rapid second tap on Confirm could otherwise
     * start a second send before the dialog recomposes. The flag is cleared on completion,
     * including cancellation before the job starts, so a retry after a failure still works.
     */
    private fun launchSingleFlightSend(block: suspend CoroutineScope.() -> Unit) {
        if (!sendGate.tryAcquire()) return
        cancelActiveSendPreview()
        launchLiquidJob(block = block).invokeOnCompletion { sendGate.release() }
    }

    private fun startLatestSendPreview(
        kind: LiquidSendKind,
        block: suspend () -> LiquidSendPreview,
    ) {
        cancelActiveSendPreview()
        val requestId = sendPreviewRequestId
        _sendState.value = LiquidSendState.Estimating(kind = kind)
        val job =
            launchLiquidJob {
                try {
                    val preview = block()
                    if (requestId == sendPreviewRequestId) {
                        _sendState.value = LiquidSendState.ReviewReady(preview)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (requestId == sendPreviewRequestId) {
                        _sendState.value = LiquidSendState.Failed(safeLiquidErrorMessage(e, "Send failed"))
                    }
                } finally {
                    if (sendPreviewJob === currentCoroutineContext()[Job]) {
                        sendPreviewJob = null
                    }
                }
            }
        sendPreviewJob = job
    }

    private suspend fun disconnectSideSwapFeed() {
        try {
            repository.sideSwapClient.unsubscribeWalletInfo()
        } catch (_: Exception) {
            // Best-effort cleanup.
        }
        repository.sideSwapClient.disconnect()
    }

    private fun stopSideSwapMonitor() {
        sideSwapMonitorJob?.cancel()
        sideSwapMonitorJob = null
        viewModelScope.launch {
            disconnectSideSwapFeed()
        }
    }

    private fun stopAllSwapMonitors() {
        val jobs = synchronized(swapMonitorJobs) {
            val allJobs = swapMonitorJobs.values.toList()
            swapMonitorJobs.clear()
            allJobs
        }
        jobs.forEach { it.cancel() }
    }

    private suspend fun stopSwapMonitorAndJoin(swapId: String) {
        val job = synchronized(swapMonitorJobs) {
            swapMonitorJobs.remove(swapId)
        } ?: return
        if (job == currentCoroutineContext()[Job]) return
        job.cancelAndJoin()
    }

    private fun savePreparedSwap(pendingSwap: PendingSwapSession) {
        preparedSwapSession = pendingSwap
        clearPersistedReviewSwaps()
    }

    private fun getPreparedSwap(): PendingSwapSession? {
        return preparedSwapSession
    }

    private fun clearPreparedSwap() {
        preparedSwapSession = null
        clearPersistedReviewSwaps()
    }

    private fun wipePreparedSwapReviewOnBackground() {
        preparedSwapSession = null
        clearPersistedReviewSwaps()
        if (_swapState.value is SwapState.ReviewReady || _swapState.value is SwapState.PreparingReview) {
            _swapState.value = SwapState.Idle
        }
    }

    private fun upsertPendingSwap(pendingSwap: PendingSwapSession) {
        _pendingSwaps.value =
            (_pendingSwaps.value.filterNot { it.swapId == pendingSwap.swapId } + pendingSwap)
                .sortedByDescending { it.createdAt }
        repository.savePendingSwapSession(pendingSwap)
        applySwapTransactionLabels(pendingSwap)
    }

    private fun applySwapTransactionLabels(pendingSwap: PendingSwapSession) {
        val walletId = loadedWalletId.value ?: return
        val label = pendingSwap.label?.trim()?.takeIf { it.isNotBlank() } ?: return

        pendingSwap.fundingTxid?.takeIf { it.isNotBlank() }?.let { txid ->
            if (pendingSwap.direction == SwapDirection.BTC_TO_LBTC) {
                secureStorage.saveTransactionLabel(walletId, txid, label)
            } else {
                if (walletId == loadedWalletId.value) {
                    repository.saveLiquidTransactionLabel(txid, label)
                } else {
                    secureStorage.saveLiquidTransactionLabel(walletId, txid, label)
                }
            }
        }

        pendingSwap.settlementTxid?.takeIf { it.isNotBlank() }?.let { txid ->
            if (pendingSwap.direction == SwapDirection.BTC_TO_LBTC) {
                if (walletId == loadedWalletId.value) {
                    repository.saveLiquidTransactionLabel(txid, label)
                } else {
                    secureStorage.saveLiquidTransactionLabel(walletId, txid, label)
                }
            } else {
                secureStorage.saveTransactionLabel(walletId, txid, label)
            }
        }
    }

    private fun getTrackedPendingSwap(swapId: String): PendingSwapSession? {
        return _pendingSwaps.value.firstOrNull { it.swapId == swapId }
    }

    private fun removeTrackedPendingSwap(swapId: String) {
        _pendingSwaps.value = _pendingSwaps.value.filterNot { it.swapId == swapId }
        if (preparedSwapSession?.swapId == swapId) {
            preparedSwapSession = null
        }
        repository.deletePendingSwapSession(swapId)
    }

    private fun clearPersistedReviewSwaps(keepSwapId: String? = null) {
        repository.getPendingSwapSessions()
            .filter { it.phase == PendingSwapPhase.REVIEW && it.swapId != keepSwapId }
            .forEach {
                repository.deletePendingSwapSession(it.swapId)
            }
    }

    private fun nowMs(): Long = System.currentTimeMillis()

    private fun normalizeProviderCreatedAt(createdAt: Long): Long {
        if (createdAt <= 0L) return nowMs()
        return if (createdAt < 10_000_000_000L) createdAt * 1000L else createdAt
    }

    private fun buildSwapReviewRequestKey(
        service: SwapService,
        direction: SwapDirection,
        amountSats: Long,
        selectedUtxos: List<UtxoInfo>?,
        bitcoinWalletAddress: String?,
        destinationAddress: String?,
        usesMaxAmount: Boolean,
        fundingFeeRateOverride: Double?,
    ): String {
        return listOf(
            service.name,
            direction.name,
            amountSats.toString(),
            usesMaxAmount.toString(),
            bitcoinWalletAddress.orEmpty(),
            destinationAddress.orEmpty(),
            fundingFeeRateOverride?.toString().orEmpty(),
            selectedUtxos?.joinToString(",") { it.outpoint }.orEmpty(),
        ).joinToString("|")
    }

    private fun canReusePreparedSwapReview(
        pendingSwap: PendingSwapSession,
        requestKey: String,
    ): Boolean {
        val sameRequest =
            (pendingSwap.requestKey != null && pendingSwap.requestKey == requestKey) ||
                (pendingSwap.requestKey == null && preparedSwapSession?.swapId == pendingSwap.swapId)
        if (!sameRequest || pendingSwap.phase != PendingSwapPhase.REVIEW) {
            return false
        }
        if (pendingSwap.reviewExpiresAt > 0L && nowMs() > pendingSwap.reviewExpiresAt) {
            return false
        }
        return true
    }

    private fun adjustedFundingNetworkFee(
        quotedFeeSats: Long,
        quotedFeeRate: Double,
        feeRateOverride: Double?,
    ): Long? {
        val override = feeRateOverride?.takeIf { it > 0.0 } ?: return null
        if (quotedFeeSats <= 0L || quotedFeeRate <= 0.0) return null
        val estimatedVbytes = quotedFeeSats.toDouble() / quotedFeeRate
        if (estimatedVbytes <= 0.0) return null
        return kotlin.math.ceil(estimatedVbytes * override).toLong().coerceAtLeast(1L)
    }

    private fun updateTrackedPendingSwapState(
        pendingSwap: PendingSwapSession,
        phase: PendingSwapPhase = pendingSwap.phase,
        status: String = pendingSwap.status,
        fundingTxid: String? = pendingSwap.fundingTxid,
        settlementTxid: String? = pendingSwap.settlementTxid,
    ): PendingSwapSession {
        val updated =
            pendingSwap.copy(
                phase = phase,
                status = status,
                fundingTxid = fundingTxid,
                settlementTxid = settlementTxid,
            )
        upsertPendingSwap(updated)
        return updated
    }

    private fun setReviewReady(pendingSwap: PendingSwapSession) {
        val reviewSwap = pendingSwap.copy(phase = PendingSwapPhase.REVIEW)
        savePreparedSwap(reviewSwap)
        _swapState.value = SwapState.ReviewReady(reviewSwap)
    }

    private fun setSwapInProgress(
        pendingSwap: PendingSwapSession,
        status: String,
        phase: PendingSwapPhase = pendingSwap.phase,
    ): PendingSwapSession {
        return updateTrackedPendingSwapState(pendingSwap, phase = phase, status = status)
    }

    private fun pendingSwapStatus(pendingSwap: PendingSwapSession): String {
        return when {
            pendingSwap.status.isNotBlank() -> pendingSwap.status
            pendingSwap.phase == PendingSwapPhase.REVIEW -> "Exact order prepared. Review before funding."
            pendingSwap.phase == PendingSwapPhase.FUNDING ->
                "Funding may already be in flight. Verifying current status before allowing any retry."
            pendingSwap.direction == SwapDirection.BTC_TO_LBTC ->
                "Waiting for BTC deposit to ${pendingSwap.depositAddress}"
            pendingSwap.fundingTxid != null ->
                "Funding broadcast. Waiting for ${pendingSwap.service.name} payout..."
            else -> "Waiting for ${pendingSwap.service.name} to continue the swap..."
        }
    }

    private fun saveChainSwapLiquidTxDetails(
        txid: String,
        pendingSwap: PendingSwapSession,
        role: LiquidSwapTxRole,
    ) {
        repository.saveLiquidSwapDetails(
            txid = txid,
            details =
                repository.buildLiquidSwapDetails(
                    service = pendingSwap.service,
                    direction = pendingSwap.direction,
                    swapId = pendingSwap.swapId,
                    role = role,
                    depositAddress = pendingSwap.depositAddress,
                    receiveAddress = pendingSwap.receiveAddress,
                    refundAddress = pendingSwap.refundAddress,
                    sendAmountSats = pendingSwap.sendAmount,
                    expectedReceiveAmountSats = pendingSwap.estimatedTerms.receiveAmount,
                ),
        )
    }

    private fun saveChainSwapBitcoinTxDetails(
        txid: String,
        pendingSwap: PendingSwapSession,
        role: LiquidSwapTxRole,
    ) {
        val walletId = loadedWalletId.value ?: return
        secureStorage.saveTransactionSwapDetails(
            walletId = walletId,
            txid = txid,
            details =
                repository.buildLiquidSwapDetails(
                    service = pendingSwap.service,
                    direction = pendingSwap.direction,
                    swapId = pendingSwap.swapId,
                    role = role,
                    depositAddress = pendingSwap.depositAddress,
                    receiveAddress = pendingSwap.receiveAddress,
                    refundAddress = pendingSwap.refundAddress,
                    sendAmountSats = pendingSwap.sendAmount,
                    expectedReceiveAmountSats = pendingSwap.estimatedTerms.receiveAmount,
                ),
        )
    }

    private suspend fun validatePendingSwapForExecution(
        pendingSwap: PendingSwapSession,
        fromResume: Boolean = false,
    ): PendingSwapSession {
        if (pendingSwap.phase != PendingSwapPhase.REVIEW) {
            return pendingSwap
        }
        if (pendingSwap.reviewExpiresAt > 0L && nowMs() > pendingSwap.reviewExpiresAt) {
            clearPreparedSwap()
            throw Exception("Prepared order expired. Create a new review before funding.")
        }

        val isPegIn = pendingSwap.direction == SwapDirection.BTC_TO_LBTC
        val status = repository.sideSwapClient.getPegStatus(pendingSwap.swapId, isPegIn)
        ensureSideSwapStatusMatchesReview(pendingSwap, status.addr, status.addrRecv)
        val hasActivity = status.transactions.isNotEmpty()
        if (hasActivity) {
            val resumedStatus = pendingSwapStatus(pendingSwap.copy(phase = PendingSwapPhase.IN_PROGRESS))
            val resumed =
                setSwapInProgress(
                    pendingSwap,
                    status = resumedStatus,
                    phase = PendingSwapPhase.IN_PROGRESS,
                )
            clearPreparedSwap()
            _swapState.value = SwapState.Idle
            startSwapMonitor(resumed)
            throw Exception("This SideSwap order is already active. Monitoring resumed.")
        }
        if (fromResume && nowMs() - pendingSwap.createdAt > REVIEW_ORDER_VALIDITY_MS) {
            clearPreparedSwap()
            throw Exception("Prepared SideSwap order is stale after restart. Create a new review.")
        }
        val updated = pendingSwap.copy(status = "")
        savePreparedSwap(updated)
        return updated
    }
    private fun ensureSideSwapStatusMatchesReview(
        pendingSwap: PendingSwapSession,
        depositAddress: String,
        receiveAddress: String,
    ) {
        val returnedDeposit = depositAddress.takeIf { it.isNotBlank() }
        if (returnedDeposit != null && returnedDeposit != pendingSwap.depositAddress) {
            throw Exception("SideSwap deposit address changed. Create a new review before funding.")
        }

        val reviewedReceive = pendingSwap.receiveAddress.orEmpty()
        val returnedReceive = receiveAddress.takeIf { it.isNotBlank() }
        if (returnedReceive != null && returnedReceive != reviewedReceive) {
            throw Exception("SideSwap receive address changed. Create a new review before funding.")
        }
    }

    private suspend fun resumePendingSwapIfNeeded() {
        val pendingSwaps = repository.getPendingSwapSessions()
        logDebug("resumePendingSwapIfNeeded pendingSessions=${pendingSwaps.size}")
        pendingSwaps
            .filter { it.phase == PendingSwapPhase.REVIEW || it.phase == PendingSwapPhase.FAILED }
            .forEach { pendingSwap ->
                logDebug("resumePendingSwapIfNeeded deleting uncommitted review swapId=${pendingSwap.swapId}")
                repository.deletePendingSwapSession(pendingSwap.swapId)
            }

        pendingSwaps
            .filter { it.phase == PendingSwapPhase.FUNDING || it.phase == PendingSwapPhase.IN_PROGRESS }
            .forEach { pendingSwap ->
                runCatching {
                    logDebug(
                        "resumePendingSwapIfNeeded resuming active pending swap swapId=${pendingSwap.swapId} phase=${pendingSwap.phase}",
                    )
                    upsertPendingSwap(pendingSwap)
                    startSwapMonitor(pendingSwap)
                }.onFailure {
                    logWarn(
                        "resumePendingSwapIfNeeded active restore failed swapId=${pendingSwap.swapId}",
                        Exception(it),
                    )
                    repository.deletePendingSwapSession(pendingSwap.swapId)
                }
            }
    }
    private fun startBackgroundSync() {
        if (backgroundSyncJob?.isActive == true) return
        backgroundSyncJob?.cancel()
        backgroundSyncJob = launchLiquidJob background@{
            while (isActive) {
                delay(BACKGROUND_SYNC_INTERVAL_MS.milliseconds)
                if (!_isLayer2Enabled.value || !liquidContextActive || !isLiquidConnected.value) {
                    continue
                }
                try {
                    repository.sync()
                    _liquidBlockHeight.value = repository.getServerBlockHeight()
                } catch (e: Exception) {
                    SecureLog.w(TAG, "Background Liquid sync failed - ${e.message}", e)
                }
            }
        }
    }

    private fun stopBackgroundSync() {
        backgroundSyncJob?.cancel()
        backgroundSyncJob = null
    }

    /**
     * Lightweight ping loop against the Liquid Electrum server.
     *
     * Adaptive cadence - 60s while pings succeed, dropping to 15s after the
     * first failed ping so we confirm a drop within ~90s of the first failure
     * instead of ~3min, while still requiring [HEARTBEAT_MAX_FAILURES]
     * consecutive failures to absorb transient Tor/cellular blips.
     */
    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob?.cancel()
        var consecutiveFailures = 0
        heartbeatJob = launchLiquidJob {
            while (isActive) {
                val interval =
                    if (consecutiveFailures == 0) {
                        HEARTBEAT_INTERVAL_MS
                    } else {
                        HEARTBEAT_RETRY_INTERVAL_MS
                    }
                delay(interval.milliseconds)
                if (!_isLayer2Enabled.value || !liquidContextActive || !isLiquidConnected.value) {
                    break
                }

                val alive =
                    withTimeoutOrNull(HEARTBEAT_PING_TIMEOUT_MS.milliseconds) {
                        withContext(Dispatchers.IO) {
                            repository.pingServer()
                        }
                    } ?: false

                if (alive) {
                    consecutiveFailures = 0
                    continue
                }

                consecutiveFailures++
                if (consecutiveFailures < HEARTBEAT_MAX_FAILURES) {
                    continue
                }

                if (liquidState.value.isSyncing || liquidFullSyncJob?.isActive == true) {
                    consecutiveFailures = 0
                    continue
                }

                handleLiquidConnectionLost("Liquid server connection lost")
                break
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun stopReconnectRetry() {
        reconnectRetryJob?.cancel()
        reconnectRetryJob = null
    }

    private fun startReconnectRetry() {
        if (reconnectRetryJob?.isActive == true) return
        if (repository.isUserDisconnected()) return
        if (!_isLayer2Enabled.value || !liquidContextActive) return
        if (!secureStorage.hasUserSelectedLiquidServer()) return

        reconnectRetryJob =
            launchLiquidJob retry@{
                var attempt = 0
                while (isActive && attempt < RECONNECT_MAX_ATTEMPTS) {
                    val delayMs =
                        (RECONNECT_BASE_DELAY_MS shl attempt)
                            .coerceAtMost(RECONNECT_MAX_DELAY_MS)
                    delay(delayMs.milliseconds)

                    if (isLiquidConnected.value) return@retry
                    if (repository.isUserDisconnected()) return@retry
                    if (!_isLayer2Enabled.value || !liquidContextActive) return@retry
                    if (_isLiquidConnecting.value || connectionJob?.isActive == true) continue

                    attempt++
                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "Liquid reconnect retry $attempt/$RECONNECT_MAX_ATTEMPTS")
                    }

                    runCatching {
                        connectToActiveServer()
                    }.onFailure { error ->
                        SecureLog.w(TAG, "Liquid reconnect retry $attempt failed - ${error.message}", error)
                    }

                    if (isLiquidConnected.value) return@retry
                }
            }
    }

    /**
     * Silent reconnect after returning from background with a dead Liquid connection.
     */
    private suspend fun reconnectOnForeground() {
        if (!_isLayer2Enabled.value || !liquidContextActive) return
        if (connectionJob?.isActive == true) return
        stopReconnectRetry()
        try {
            connectToActiveServer()
        } catch (e: Exception) {
            SecureLog.w(TAG, "Liquid reconnect on foreground failed - ${e.message}", e)
        }
    }

    private fun launchRealtimeSubscriptions(reason: String = "startup") {
        launchLiquidJob {
            try {
                when (repository.startRealTimeSubscriptions()) {
                    LiquidRepository.SubscriptionResult.SYNCED,
                    LiquidRepository.SubscriptionResult.NO_CHANGES,
                    -> {
                        if (BuildConfig.DEBUG) {
                            Log.d(TAG, "Liquid realtime subscriptions active ($reason)")
                        }
                        _liquidBlockHeight.value = repository.getServerBlockHeight()
                    }
                    LiquidRepository.SubscriptionResult.FAILED -> {
                        if (BuildConfig.DEBUG) {
                            Log.w(TAG, "Liquid realtime subscriptions failed ($reason); falling back to one-shot sync")
                        }
                        repository.sync()
                        if (BuildConfig.DEBUG) {
                            Log.d(TAG, "Liquid one-shot sync fallback completed after subscription failure ($reason)")
                        }
                        _liquidBlockHeight.value = repository.getServerBlockHeight()
                    }
                }
            } catch (e: Exception) {
                SecureLog.w(TAG, "Liquid real-time subscription startup failed - ${e.message}", e)
                runCatching {
                    repository.sync()
                    _liquidBlockHeight.value = repository.getServerBlockHeight()
                }
            } finally {
                _initialLiquidSyncComplete.value = true
            }
        }
    }

    private suspend fun handleLiquidSubscriptionLost() {
        if (repository.isUserDisconnected()) return
        if (_isLiquidConnecting.value || connectionJob?.isActive == true) return
        if (!isLiquidConnected.value) return
        if (liquidState.value.isSyncing || liquidFullSyncJob?.isActive == true) return

        val alive =
            withTimeoutOrNull(HEARTBEAT_PING_TIMEOUT_MS.milliseconds) {
                withContext(Dispatchers.IO) {
                    repository.pingServer()
                }
            } ?: false

        if (alive) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Liquid server is alive after subscription loss; restarting subscriptions only")
            }
            startBackgroundSync()
            startHeartbeat()
            launchRealtimeSubscriptions(reason = "subscription_recovery")
            return
        }

        handleLiquidConnectionLost("Liquid server connection lost")
    }

    private suspend fun handleLiquidConnectionLost(message: String) {
        if (repository.isUserDisconnected()) return
        if (_isLiquidConnecting.value || connectionJob?.isActive == true) return
        if (!isLiquidConnected.value) return
        if (liquidState.value.isSyncing || liquidFullSyncJob?.isActive == true) return

        val failedServerId = secureStorage.getActiveLiquidServerId()
        if (BuildConfig.DEBUG) {
            Log.w(TAG, "Disconnecting Liquid after confirmed connection loss; auto-switch will be attempted if available")
        }
        stopHeartbeat()
        stopBackgroundSync()
        stopReconnectRetry()
        _initialLiquidSyncComplete.value = false
        _liquidBlockHeight.value = null
        repository.disconnect()
        _liquidConnectionError.value = message
        _events.emit(LiquidEvent.Error(message))
        failedServerId?.let(::tryAutoSwitchFrom)
        connectionJob?.join()
        if (isLiquidConnected.value) return
        startReconnectRetry()
    }

    private fun requireLiquidAvailable() {
        check(_isLayer2Enabled.value && liquidContextActive) {
            "Liquid is disabled for the active wallet"
        }
    }

    // ════════════════════════════════════════════
    // Layer 2 Toggle
    // ════════════════════════════════════════════

    fun setLayer2Enabled(enabled: Boolean) {
        secureStorage.setLayer2Enabled(enabled)
        _isLayer2Enabled.value = enabled
        if (!enabled) {
            // Keep activeLayer - Spark/Ark can still be the active L2 and the main
            // rails should stay on Receive/Balance/Send equivalent without bouncing L1.
            cancelManagedJobs()
            viewModelScope.launch(Dispatchers.IO) {
                repository.unloadWallet()
            }
            resetLiquidUiState()
            stopHeartbeat()
            stopBackgroundSync()
            stopSideSwapMonitor()
        } else if (liquidContextActive) {
            // App-level wallet lifecycle will load Liquid for the active wallet.
            // Auto-connect only runs once the user has chosen a Liquid server.
            refreshSideSwapWalletInfoMonitoring()
        }
    }

    fun setDenomination(denomination: String) {
        secureStorage.setLayer2Denomination(denomination)
        _denominationState.value = denomination
    }

    fun setLiquidContextActive(active: Boolean) {
        liquidContextActive = active
        if (active) {
            if (_isLayer2Enabled.value) {
                refreshSideSwapWalletInfoMonitoring()
                if (isLiquidConnected.value) {
                    startBackgroundSync()
                    startHeartbeat()
                    launchRealtimeSubscriptions(reason = "context_resume")
                } else if (
                    secureStorage.hasUserSelectedLiquidServer() &&
                    !repository.isUserDisconnected() &&
                    !_isLiquidConnecting.value
                ) {
                    _isLiquidConnecting.value = true
                    _liquidConnectionError.value = null
                    // Reconnect to the user's chosen Liquid server on resume.
                    launchLiquidJob {
                        reconnectOnForeground()
                    }
                }
            }
            return
        }

        // Keep activeLayer (and its persisted value) - switching L2 provider or hiding
        // Liquid UI must not bounce the main Receive/Balance/Send rails to Layer 1.
        cancelManagedJobs()
        resetLiquidUiState()
        stopHeartbeat()
        stopReconnectRetry()
        stopBackgroundSync()
        stopSideSwapMonitor()
        stopAllSwapMonitors()
    }

    /**
     * Subscribe to SideSwap hot wallet balances and dynamic min amounts.
     * Connects the SideSwap WebSocket and subscribes to all four values:
     * PegInMinAmount, PegInWalletBalance, PegOutMinAmount, PegOutWalletBalance.
     */
    private fun subscribeSideSwapWalletInfo() {
        sideSwapMonitorJob?.cancel()
        sideSwapMonitorJob = launchLiquidJob {
            while (isActive && shouldMonitorSideSwapWalletInfo()) {
                if (!isSideSwapEnabled()) {
                    repository.sideSwapClient.disconnect()
                    delay(10_000.milliseconds)
                    continue
                }
                try {
                    if (isSideSwapTor() && !torManager.isReady()) {
                        torManager.start()
                        if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                            throw Exception("Tor connection timed out")
                        }
                        delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
                    }
                    if (!repository.sideSwapClient.isConnected.value) {
                        repository.sideSwapClient.connect()
                        delay(1_000.milliseconds)
                        repository.sideSwapClient.subscribeWalletInfo()
                    }
                    delay(10_000.milliseconds)
                } catch (e: Exception) {
                    SecureLog.w(TAG, "Failed to subscribe to SideSwap wallet info - ${e.message}", e)
                    delay(5_000.milliseconds)
                }
            }
        }
    }

    private fun shouldMonitorSideSwapWalletInfo(): Boolean =
        _isLayer2Enabled.value &&
            liquidContextActive &&
            swapScreenActive &&
            isSideSwapEnabled()

    private fun refreshSideSwapWalletInfoMonitoring() {
        if (shouldMonitorSideSwapWalletInfo()) {
            subscribeSideSwapWalletInfo()
        } else {
            stopSideSwapMonitor()
        }
    }

    // ════════════════════════════════════════════
    // Layer Switching
    // ════════════════════════════════════════════

    fun setActiveLayer(layer: WalletLayer, walletId: String? = null) {
        if (_activeLayer.value == layer && walletId == null) return
        _activeLayer.value = layer
        if (walletId != null) {
            secureStorage.setActiveLayer(walletId, layer.name)
        }
    }

    fun loadActiveLayer(walletId: String) {
        val saved = secureStorage.getActiveLayer(walletId)
        _activeLayer.value = try {
            WalletLayer.valueOf(saved)
        } catch (_: Exception) {
            WalletLayer.LAYER1
        }
    }

    // ════════════════════════════════════════════
    // Wallet Lifecycle
    // ════════════════════════════════════════════

    fun loadLiquidWallet(walletId: String, mnemonic: String? = null) {
        // Do not call loadActiveLayer here - wallet-switch / explicit setActiveLayer
        // own the L1/L2 rail. Reloading disk on every Liquid load undoes exclusive L2
        // pin during provider toggles.
        if (secureStorage.needsLiquidFullSync(walletId)) {
            showPendingFullSyncProgress("Loading Liquid wallet...")
        } else {
            clearPendingFullSyncProgress()
        }
        if (pendingWalletLoadId == walletId && walletLifecycleJob?.isActive == true) {
            return
        }

        val visibleWalletId = pendingWalletLoadId ?: loadedWalletId.value
        val shouldPreloadCachedState = visibleWalletId != null && visibleWalletId != walletId
        if (shouldPreloadCachedState) {
            resetLiquidUiState()
            clearDerivedLiquidSnapshots()
            repository.clearWalletDisplayState()
        }

        _initialLiquidSyncComplete.value = false
        if (
            !isLiquidConnected.value &&
            !repository.isUserDisconnected() &&
            secureStorage.hasUserSelectedLiquidServer() &&
            secureStorage.getActiveLiquidServerId() != null
        ) {
            _isLiquidConnecting.value = true
            _liquidConnectionError.value = null
        }

        val previousLifecycleJob = walletLifecycleJob
        pendingWalletLoadId = walletId
        walletLifecycleJob = launchLiquidJob {
            previousLifecycleJob?.cancel()
            try {
                if (previousLifecycleJob == null && repository.isWalletLoaded(walletId)) {
                    handleLoadedWalletResume(walletId)
                } else {
                    handleWalletSwitch(
                        walletId = walletId,
                        mnemonic = mnemonic,
                        shouldPreloadCachedState = shouldPreloadCachedState,
                    )
                }
            } catch (e: Exception) {
                clearPendingFullSyncProgress()
                logError("Failed to load Liquid wallet", e)
            } finally {
                if (pendingWalletLoadId == walletId) {
                    pendingWalletLoadId = null
                }
                if (walletLifecycleJob?.isActive != true) {
                    walletLifecycleJob = null
                }
            }
        }
    }

    private suspend fun handleLoadedWalletResume(walletId: String) {
        if (repository.isUserDisconnected()) {
            clearPendingFullSyncProgress()
            _initialLiquidSyncComplete.value = true
        } else if (!isLiquidConnected.value && !isLiquidConnecting.value) {
            // connectToActiveServer() no-ops until the user has chosen a server.
            if (secureStorage.needsLiquidFullSync(walletId) &&
                secureStorage.hasUserSelectedLiquidServer()
            ) {
                showPendingFullSyncProgress("Connecting to Liquid server...")
            }
            connectToActiveServer()
            if (!isLiquidConnected.value && !isLiquidConnecting.value) {
                clearPendingFullSyncProgress()
                _initialLiquidSyncComplete.value = true
            }
        } else {
            startBackgroundSync()
            startHeartbeat()
            runCatching {
                repository.sync()
                _liquidBlockHeight.value = repository.getServerBlockHeight()
            }.onFailure { error ->
                SecureLog.w(TAG, "Liquid sync after wallet reload failed - ${error.message}", error)
            }
            launchRealtimeSubscriptions(reason = "wallet_reload")
        }
    }

    private suspend fun handleWalletSwitch(
        walletId: String,
        mnemonic: String?,
        shouldPreloadCachedState: Boolean,
    ) {
        lastLiquidConnectionReadyAtMs = nowMs()
        val keepServerConnection =
            !repository.isUserDisconnected() &&
                isLiquidConnected.value &&
                !isLiquidConnecting.value
        connectionJob?.cancel()
        connectionJob = null
        stopBackgroundSync()
        stopHeartbeat()
        clearPreparedSwap()
        _pendingSwaps.value = emptyList()
        stopAllSwapMonitors()

        val preloadStartedAt = System.currentTimeMillis()
        val preloaded =
            if (shouldPreloadCachedState) {
                withContext(Dispatchers.IO) {
                    repository.preloadCachedWalletState(walletId)
                }
            } else {
                false
            }
        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "Liquid startup profile - preloadCachedState enabled=$shouldPreloadCachedState " +
                    "result=$preloaded elapsedMs=${System.currentTimeMillis() - preloadStartedAt}",
            )
        }

        val switchStartedAt = System.currentTimeMillis()
        repository.switchWallet(
            walletId = walletId,
            mnemonic = mnemonic,
            preserveConnection = keepServerConnection,
            preloaded = preloaded,
        )
        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "Liquid startup profile - switchWallet preserveConnection=$keepServerConnection " +
                    "preloaded=$preloaded elapsedMs=${System.currentTimeMillis() - switchStartedAt}",
            )
        }
        if (keepServerConnection) {
            loadedWalletId.value?.let { loadedId ->
                runRequestedLiquidFullSyncIfNeeded(loadedId)
            }
            runCatching {
                repository.sync()
                _liquidBlockHeight.value = repository.getServerBlockHeight()
            }.onFailure { e ->
                SecureLog.w(TAG, "Liquid sync after wallet switch failed - ${e.message}", e)
            }
            startBackgroundSync()
            startHeartbeat()
            launchRealtimeSubscriptions(reason = "wallet_switch")
            preparedSwapSession = null
            resumePendingSwapIfNeeded()
            lastLiquidConnectionReadyAtMs = nowMs()
        } else if (!repository.isUserDisconnected()) {
            // Auto-connect only if the user previously chose a Liquid server.
            connectToActiveServer()
            if (!isLiquidConnected.value && !isLiquidConnecting.value) {
                _initialLiquidSyncComplete.value = true
            }
        } else {
            _initialLiquidSyncComplete.value = true
        }
    }

    fun unloadLiquidWallet() {
        // Do not cancel layer persistence or force LAYER1 - unloading Liquid when the
        // user enables Spark/Ark must keep Receive/Balance/Send on the same L1/L2 rail.
        //
        // A provider switch must not silently discard a prepared swap review (F1):
        // keep the prepared session, persisted review and swap state when the unload
        // is for the still-active wallet. Wallet switches and deletions reset as before
        // (the load path only resets again when the visible wallet changes).
        val preserveSwapReview =
            loadedWalletId.value == secureStorage.getActiveWalletId() &&
                (
                    preparedSwapSession != null ||
                        _swapState.value is SwapState.ReviewReady ||
                        _swapState.value is SwapState.PreparingReview ||
                        _swapState.value is SwapState.InProgress
                    )
        if (!preserveSwapReview) {
            clearPreparedSwap()
            _pendingSwaps.value = emptyList()
        }
        clearPendingFullSyncProgress()
        stopBackgroundSync()
        stopSideSwapMonitor()
        if (!preserveSwapReview) {
            stopAllSwapMonitors()
            resetLiquidUiState()
        }
        clearDerivedLiquidSnapshots()
        _initialLiquidSyncComplete.value = false
        val previousLifecycleJob = walletLifecycleJob
        pendingWalletLoadId = null
        walletLifecycleJob =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    previousLifecycleJob?.let { prev ->
                        prev.cancel()
                        runCatching {
                            withTimeoutOrNull(LIQUID_UNLOAD_JOB_JOIN_TIMEOUT_MS.milliseconds) { prev.join() }
                        }
                    }
                    cancelManagedJobsAndJoin()
                    repository.unloadWallet()
                } finally {
                    if (walletLifecycleJob?.isActive != true) {
                        walletLifecycleJob = null
                    }
                }
            }
    }

    suspend fun deleteWalletData(walletId: String) {
        clearPreparedSwap()
        _pendingSwaps.value = emptyList()
        cancelManagedJobs()
        stopBackgroundSync()
        stopSideSwapMonitor()
        stopAllSwapMonitors()

        val isLoadedWallet = loadedWalletId.value == walletId
        if (isLoadedWallet) {
            resetLiquidUiState()
            _activeLayer.value = WalletLayer.LAYER1
            withContext(Dispatchers.IO) {
                try {
                    repository.unloadWallet()
                } catch (_: Exception) { /* best-effort cleanup */ }
                try {
                    repository.sideSwapClient.unsubscribeWalletInfo()
                } catch (_: Exception) { /* best-effort cleanup */ }
                try {
                    repository.sideSwapClient.disconnect()
                } catch (_: Exception) { /* best-effort cleanup */ }
            }
        }

        repository.deleteWalletDatabase(walletId)
        _liquidEnabledWallets.value = _liquidEnabledWallets.value.toMutableMap().apply { remove(walletId) }
    }

    suspend fun prepareForFullWipe() {
        clearPreparedSwap()
        _pendingSwaps.value = emptyList()
        cancelManagedJobs()
        stopBackgroundSync()
        stopSideSwapMonitor()
        stopAllSwapMonitors()
        resetLiquidUiState()
        _activeLayer.value = WalletLayer.LAYER1
        withContext(Dispatchers.IO) {
            try {
                repository.unloadWallet()
            } catch (_: Exception) { /* best-effort cleanup */ }
            try {
                repository.sideSwapClient.unsubscribeWalletInfo()
            } catch (_: Exception) { /* best-effort cleanup */ }
            try {
                repository.sideSwapClient.disconnect()
            } catch (_: Exception) { /* best-effort cleanup */ }
        }
    }

    fun isLiquidEnabledForWallet(walletId: String): Boolean {
        // Read from reactive map if populated, otherwise fall back to storage
        return _liquidEnabledWallets.value[walletId]
            ?: secureStorage.isLiquidEnabledForWallet(walletId)
    }

    fun setLiquidEnabledForWallet(walletId: String, enabled: Boolean) {
        secureStorage.setLiquidEnabledForWallet(walletId, enabled)
        _liquidEnabledWallets.value = _liquidEnabledWallets.value.toMutableMap().apply {
            put(walletId, enabled)
        }
    }

    fun getLiquidGapLimit(walletId: String): Int =
        _liquidGapLimits.value[walletId]
            ?: secureStorage.getLiquidGapLimit(walletId)

    fun setLiquidGapLimit(walletId: String, gapLimit: Int) {
        secureStorage.setLiquidGapLimit(walletId, gapLimit)
        _liquidGapLimits.value = _liquidGapLimits.value.toMutableMap().apply {
            put(walletId, gapLimit)
        }
    }

    fun isLiquidWatchOnly(walletId: String): Boolean =
        secureStorage.isLiquidWatchOnly(walletId)

    fun setLiquidWatchOnly(walletId: String, watchOnly: Boolean) {
        secureStorage.setLiquidWatchOnly(walletId, watchOnly)
    }

    // ════════════════════════════════════════════
    // Server Connection (mirrors WalletViewModel pattern)
    // ════════════════════════════════════════════

    /**
     * Connect to a specific Liquid Electrum server by ID.
     * Cancels any existing connection, sets the server as active, and connects.
     */
    fun connectToLiquidServer(serverId: String) {
        repository.setUserDisconnected(false)
        connectToLiquidServerInternal(serverId, isAutoSwitch = false)
    }

    private fun connectToLiquidServerInternal(serverId: String, isAutoSwitch: Boolean) {
        val previousJob = connectionJob
        if (!isAutoSwitch) autoSwitchVisited.clear()
        stopBackgroundSync()
        stopHeartbeat()
        stopReconnectRetry()
        _isLiquidConnecting.value = true
        _liquidConnectionError.value = null
        val config =
            secureStorage.getLiquidServer(serverId)
                ?: run {
                    _isLiquidConnecting.value = false
                    _liquidConnectionError.value = "Server not found"
                    return
                }
        val serverRequiresTor = config.useTor || config.isOnionAddress()
        val previousServerUsedTor = shouldUseLiquidTor()
        val otherNeedsTor = shouldKeepLayer2ExternalTorRunning()
        val shouldKeepTorRunning = shouldKeepTorRunningForLiquid(serverRequiresTor || otherNeedsTor)
        connectionJob = launchLiquidJob {
            previousJob?.cancelAndJoin()
            try {
                disconnectForLiquidServerSwitch(
                    previousServerUsedTor = previousServerUsedTor,
                    shouldKeepTorRunning = shouldKeepTorRunning,
                )
                _isLiquidTorEnabled.value = serverRequiresTor
                if (!isAutoSwitch) {
                    secureStorage.setUserSelectedLiquidServer(true)
                }
                secureStorage.setActiveLiquidServerId(serverId)
                loadLiquidServers()
                connectConfig(config)
                autoSwitchVisited.clear()
            } catch (e: Exception) {
                if (handleCertificateException(e, serverId)) {
                    return@launchLiquidJob
                }
                logError("Failed to connect to Liquid server - $serverId", e)
                _isLiquidConnecting.value = false
                _liquidConnectionError.value = safeLiquidErrorMessage(e, "Connection failed")
                tryAutoSwitchFrom(serverId)
            }
        }
    }

    private suspend fun disconnectForLiquidServerSwitch(
        previousServerUsedTor: Boolean,
        shouldKeepTorRunning: Boolean,
    ) {
        withContext(Dispatchers.IO) {
            repository.disconnect()
        }

        if (previousServerUsedTor && !shouldKeepTorRunning) {
            torManager.stop()
        }
    }

    /** Disconnect from the current Liquid Electrum server */
    fun disconnectLiquidServer() {
        if (_isLiquidConnecting.value) {
            cancelLiquidConnection()
            return
        }
        stopHeartbeat()
        stopReconnectRetry()
        stopBackgroundSync()
        _liquidConnectionError.value = null
        _liquidBlockHeight.value = null
        viewModelScope.launch(Dispatchers.IO) {
            repository.setUserDisconnected(true)
            repository.disconnect()
        }
    }

    /**
     * Dismiss the "Not connected" banner until the user reconnects.
     * Persists as "user disconnected" so the choice survives app restarts
     * and suppresses auto-connect.
     */
    fun dismissLiquidConnectionBanner() {
        _liquidBannerDismissed.value = true
        repository.setUserDisconnected(true)
    }

    /** Cancel an in-progress connection attempt */
    fun cancelLiquidConnection() {
        stopHeartbeat()
        stopReconnectRetry()
        stopBackgroundSync()
        val jobToCancel = connectionJob
        connectionJob = null
        _isLiquidConnecting.value = false
        _liquidConnectionError.value = null
        _liquidBlockHeight.value = null
        viewModelScope.launch(Dispatchers.IO) {
            repository.setUserDisconnected(true)
            jobToCancel?.cancelAndJoin()
            repository.disconnect()
        }
    }

    // ════════════════════════════════════════════
    // Server Management
    // ════════════════════════════════════════════

    private fun seedDefaultServers() {
        if (secureStorage.isLiquidDefaultServersSeeded()) return
        LiquidRepository.DEFAULT_SERVERS.forEach { server ->
            secureStorage.saveLiquidServer(server)
        }
        secureStorage.setLiquidDefaultServersSeeded()
    }

    private fun migrateLegacyLiquidServerSelection() {
        if (secureStorage.hasUserSelectedLiquidServer()) return

        val activeId = secureStorage.getActiveLiquidServerId() ?: return
        val shouldClearImplicitDefault = activeId == LiquidRepository.DEFAULT_SERVERS.firstOrNull()?.id

        if (shouldClearImplicitDefault) {
            secureStorage.setActiveLiquidServerId(null)
        } else {
            secureStorage.setUserSelectedLiquidServer(true)
        }
    }

    private fun loadLiquidServers() {
        _liquidServersState.value =
            LiquidServersState(
                servers = secureStorage.getAllLiquidServers(),
                activeServerId = secureStorage.getActiveLiquidServerId(),
                hasUserSelectedServer = secureStorage.hasUserSelectedLiquidServer(),
            )
        _isLiquidTorEnabled.value = activeLiquidServerRequiresTor()
    }

    /**
     * Save a server (add or update). Returns the config with its ID.
     * Mirrors ElectrumConfigScreen's onSaveServer pattern.
     */
    fun saveLiquidServer(config: LiquidElectrumConfig): LiquidElectrumConfig {
        secureStorage.saveLiquidServer(config)
        loadLiquidServers()
        return config
    }

    fun removeLiquidServer(id: String) {
        secureStorage.removeLiquidServer(id)
        loadLiquidServers()
    }

    fun reorderLiquidServers(orderedIds: List<String>) {
        secureStorage.reorderLiquidServerIds(orderedIds)
        loadLiquidServers()
    }

    // ════════════════════════════════════════════
    // Tor
    // ════════════════════════════════════════════

    fun setLiquidExplorer(explorer: String) {
        repository.setLiquidExplorer(explorer)
        _liquidExplorer.value = explorer
        repository.refreshCachedWalletState()
    }

    fun getCustomLiquidExplorerUrl(): String = repository.getCustomLiquidExplorerUrl()

    fun setCustomLiquidExplorerUrl(url: String) {
        repository.setCustomLiquidExplorerUrl(url)
        if (_liquidExplorer.value == SecureStorage.LIQUID_EXPLORER_CUSTOM) {
            repository.refreshCachedWalletState()
        }
    }

    fun getLiquidExplorerUrl(): String = repository.getLiquidExplorerUrl()

    fun setSideSwapApiSource(source: String) {
        repository.setSideSwapApiSource(source)
        _sideSwapApiSource.value = source
        if (source == SecureStorage.SIDESWAP_API_DISABLED) {
            repository.sideSwapClient.disconnect()
            _swapLimits.value =
                _swapLimits.value.toMutableMap().apply {
                    remove(SwapService.SIDESWAP)
                }
        } else if (_isLayer2Enabled.value && liquidContextActive) {
            repository.sideSwapClient.disconnect()
        }
        syncForegroundConnectivityPolicy()
        if (shouldKeepLayer2TorRunning()) {
            torManager.start()
        } else {
            torManager.stop()
        }
        refreshSideSwapWalletInfoMonitoring()
    }

    fun isSideSwapEnabled(): Boolean = _sideSwapApiSource.value != SecureStorage.SIDESWAP_API_DISABLED

    fun setSwapScreenActive(active: Boolean) {
        if (swapScreenActive == active) return
        swapScreenActive = active
        refreshSideSwapWalletInfoMonitoring()
    }

    private fun shouldKeepLayer2TorRunning(): Boolean {
        return shouldKeepTorRunningForLiquid(shouldUseLiquidTor() || shouldKeepLayer2ExternalTorRunning())
    }

    private fun shouldKeepLayer2ExternalTorRunning(): Boolean {
        return _isLayer2Enabled.value && isSideSwapTor()
    }

    private fun isSideSwapTor(): Boolean = _sideSwapApiSource.value == SecureStorage.SIDESWAP_API_TOR

    fun setLiquidAutoSwitchServer(enabled: Boolean) {
        secureStorage.setLiquidAutoSwitchEnabled(enabled)
        _liquidAutoSwitchServer.value = enabled
    }

    fun reloadRestoredSettings() {
        val layer2Enabled = secureStorage.isLayer2Enabled()
        val denomination = secureStorage.getLayer2Denomination()
        val sideSwapSource = secureStorage.getSideSwapApiSource()
        val autoSwitchEnabled = secureStorage.isLiquidAutoSwitchEnabled()
        val explorer = secureStorage.getLiquidExplorer()

        _denominationState.value = denomination

        if (_isLayer2Enabled.value != layer2Enabled) {
            setLayer2Enabled(layer2Enabled)
        } else {
            _isLayer2Enabled.value = layer2Enabled
        }

        _isLiquidTorEnabled.value = activeLiquidServerRequiresTor()

        if (_sideSwapApiSource.value != sideSwapSource) {
            setSideSwapApiSource(sideSwapSource)
        } else {
            _sideSwapApiSource.value = sideSwapSource
        }

        if (_liquidAutoSwitchServer.value != autoSwitchEnabled) {
            setLiquidAutoSwitchServer(autoSwitchEnabled)
        } else {
            _liquidAutoSwitchServer.value = autoSwitchEnabled
        }

        _liquidExplorer.value = explorer
        loadLiquidServers()

        syncForegroundConnectivityPolicy()
        if (shouldKeepLayer2TorRunning()) {
            torManager.start()
        } else {
            torManager.stop()
        }

        _settingsRefreshVersion.value += 1
    }

    private fun activeLiquidServerRequiresTor(): Boolean {
        val activeId = secureStorage.getActiveLiquidServerId() ?: return false
        val config = secureStorage.getLiquidServer(activeId) ?: return false
        return config.useTor || config.isOnionAddress()
    }

    private fun shouldUseLiquidTor(): Boolean = activeLiquidServerRequiresTor()

    /** Private connect helper used by wallet init/load (no connection job management) */
    private suspend fun connectToActiveServer() {
        connectionJob?.cancelAndJoin()
        connectionJob = null
        stopBackgroundSync()
        stopHeartbeat()
        val walletId = loadedWalletId.value
        if (walletId != null && secureStorage.needsLiquidFullSync(walletId)) {
            showPendingFullSyncProgress("Connecting to Liquid server...")
        }
        if (!secureStorage.hasUserSelectedLiquidServer()) {
            _isLiquidConnecting.value = false
            clearPendingFullSyncProgress()
            return
        }
        val activeId = secureStorage.getActiveLiquidServerId() ?: run {
            _isLiquidConnecting.value = false
            clearPendingFullSyncProgress()
            return
        }
        val config = secureStorage.getLiquidServer(activeId) ?: run {
            _isLiquidConnecting.value = false
            clearPendingFullSyncProgress()
            return
        }
        _isLiquidTorEnabled.value = config.useTor || config.isOnionAddress()
        _isLiquidConnecting.value = true
        _liquidConnectionError.value = null
        try {
            connectConfig(config)
            autoSwitchVisited.clear()
        } catch (e: Exception) {
            if (handleCertificateException(e, activeId)) {
                return
            }
            clearPendingFullSyncProgress()
            logError("Failed to connect to Liquid server", e)
            _isLiquidConnecting.value = false
            _liquidConnectionError.value = safeLiquidErrorMessage(e, "Connection failed")
            _events.emit(LiquidEvent.Error("Connection failed"))
            tryAutoSwitchFrom(activeId)
        }
    }

    private fun handleCertificateException(exception: Exception, serverId: String): Boolean {
        val firstUse = exception.findCause<CertificateFirstUseException>()
        val mismatch = exception.findCause<CertificateMismatchException>()
        when {
            firstUse != null -> {
                _isLiquidConnecting.value = false
                _liquidConnectionError.value = null
                _certDialogState.value =
                    CertDialogState(
                        certInfo = firstUse.certInfo,
                        isFirstUse = true,
                        pendingServerId = serverId,
                    )
                return true
            }

            mismatch != null -> {
                _isLiquidConnecting.value = false
                _liquidConnectionError.value = null
                _certDialogState.value =
                    CertDialogState(
                        certInfo = mismatch.certInfo,
                        isFirstUse = false,
                        oldFingerprint = mismatch.storedFingerprint,
                        pendingServerId = serverId,
                    )
                return true
            }
        }
        return false
    }

    fun acceptCertificate() {
        val state = _certDialogState.value ?: return
        val certInfo = state.certInfo
        repository.acceptServerCertificate(certInfo.host, certInfo.port, certInfo.sha256Fingerprint)
        _certDialogState.value = null
        state.pendingServerId?.let(::connectToLiquidServer)
    }

    fun rejectCertificate() {
        _certDialogState.value = null
        _isLiquidConnecting.value = false
        _liquidConnectionError.value = null
    }

    /**
     * "Test connection" from the Liquid server dialog. Does not alter the
     * active connection or state; only prepares Tor when the server needs it.
     */
    suspend fun testLiquidServer(config: LiquidElectrumConfig): ServerConnectionTest =
        withContext(Dispatchers.IO) {
            val needsTor = shouldUseLiquidTor() || config.isOnionAddress() || config.useTor
            if (needsTor && !torManager.isReady()) {
                torManager.start()
                if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                    return@withContext ServerConnectionTest.Failure(
                        detail = null,
                        kind = ServerConnectionTest.Failure.Kind.TOR_UNAVAILABLE,
                    )
                }
                delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
            }
            repository.testServerConnection(config)
        }

    private suspend fun connectConfig(config: LiquidElectrumConfig) {
        val needsTor = shouldUseLiquidTor() || config.isOnionAddress() || config.useTor

        if (needsTor && !torManager.isReady()) {
            torManager.start()
            if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                val msg = if (torState.value.status == TorStatus.ERROR) {
                    "Tor failed to start - ${torState.value.statusMessage}"
                } else {
                    "Tor connection timed out"
                }
                throw Exception(msg)
            }
            delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
        }

        val timeoutMs = if (needsTor) CONNECTION_TIMEOUT_TOR_MS else CONNECTION_TIMEOUT_CLEARNET_MS
        val result = withTimeoutOrNull(timeoutMs.milliseconds) {
            repository.connectToElectrum(config)
        }

        if (result == null) {
            launchDisconnect()
            throw Exception("Connection timed out")
        }

        _isLiquidConnecting.value = false
        lastLiquidConnectionReadyAtMs = nowMs()
        loadedWalletId.value?.let { walletId ->
            runRequestedLiquidFullSyncIfNeeded(walletId)
        }
        startBackgroundSync()
        startHeartbeat()
        _liquidBlockHeight.value = repository.getServerBlockHeight()
        launchRealtimeSubscriptions(reason = "connect")
        preparedSwapSession = null
        resumePendingSwapIfNeeded()
    }

    private fun launchDisconnect() {
        launchLiquidJob(Dispatchers.IO) {
            repository.disconnect()
        }
    }

    private fun tryAutoSwitchFrom(failedServerId: String) {
        if (!_liquidAutoSwitchServer.value) return
        autoSwitchVisited += failedServerId
        val nextServer = _liquidServersState.value.servers.firstOrNull { it.id !in autoSwitchVisited } ?: run {
            autoSwitchVisited.clear()
            return
        }
        launchLiquidJob {
            _events.emit(LiquidEvent.Error("Switching Liquid server to ${nextServer.displayName()}"))
        }
        connectToLiquidServerInternal(nextServer.id, isAutoSwitch = true)
    }

    // ════════════════════════════════════════════
    // Sync
    // ════════════════════════════════════════════

    fun requestFullSync(walletId: String) {
        if (!isLiquidEnabledForWallet(walletId)) return
        secureStorage.setNeedsLiquidFullSync(walletId, true)
        if (loadedWalletId.value == walletId && isLiquidConnected.value) {
            launchRequestedLiquidFullSync(walletId)
        }
    }

    private fun launchRequestedLiquidFullSync(walletId: String) {
        if (liquidFullSyncJob?.isActive == true) return
        val job =
            launchLiquidJob {
                try {
                    runRequestedLiquidFullSyncIfNeeded(walletId)
                } finally {
                    if (liquidFullSyncJob == currentCoroutineContext()[Job]) {
                        liquidFullSyncJob = null
                    }
                }
            }
        liquidFullSyncJob = job
    }

    private suspend fun runRequestedLiquidFullSyncIfNeeded(walletId: String) {
        if (loadedWalletId.value != walletId) return
        if (!isLiquidConnected.value) return
        if (!secureStorage.needsLiquidFullSync(walletId)) return
        try {
            val didSync =
                repository.sync(
                forceFullScan = true,
                showFullSyncProgress = true,
                )
            if (!didSync) return
            _liquidBlockHeight.value = repository.getServerBlockHeight()
            refreshLiquidSnapshotsIfNeeded(walletId)
            secureStorage.setNeedsLiquidFullSync(walletId, false)
        } catch (_: CancellationException) {
            throw CancellationException()
        } catch (e: Exception) {
            logError("Liquid full sync failed", e)
        }
    }

    fun cancelFullSync() {
        val walletId = loadedWalletId.value ?: pendingWalletLoadId
        val jobToCancel = liquidFullSyncJob
        liquidFullSyncJob = null
        clearPendingFullSyncProgress()
        walletId?.let { secureStorage.setNeedsLiquidFullSync(it, false) }
        viewModelScope.launch {
            jobToCancel?.cancelAndJoin()
        }
    }

    fun syncLiquidWallet() {
        requireLiquidAvailable()
        launchLiquidJob {
            try {
                repository.sync()
                _liquidBlockHeight.value = repository.getServerBlockHeight()
            } catch (e: Exception) {
                logError("Liquid sync failed", e)
            }
        }
    }

    fun refreshCachedWalletState() {
        repository.refreshCachedWalletState()
        refreshCurrentLiquidSnapshots()
    }

    // ════════════════════════════════════════════
    // Receive (Address + Lightning Invoice)
    // ════════════════════════════════════════════

    fun ensureLiquidAddress() {
        launchLiquidJob(Dispatchers.IO) {
            repository.getNewAddress()
            refreshLiquidAddressBook()
        }
    }

    fun generateFreshLiquidAddress() {
        launchLiquidJob(Dispatchers.IO) {
            repository.generateFreshAddress()
            refreshLiquidAddressBook()
        }
    }

    fun getAllLiquidTransactionLabels(walletId: String): Map<String, String> {
        return if (walletId == loadedWalletId.value) {
            _liquidTransactionLabels.value
        } else {
            secureStorage.getAllLiquidTransactionLabels(walletId)
        }
    }

    fun getAllLiquidAddressLabels(walletId: String): Map<String, String> {
        return secureStorage.getAllLiquidAddressLabels(walletId)
    }

    fun getLiquidLabelCounts(walletId: String): Pair<Int, Int> {
        return Pair(
            secureStorage.getAllLiquidAddressLabels(walletId).size,
            secureStorage.getAllLiquidTransactionLabels(walletId).size,
        )
    }

    fun getLiquidBip329LabelsContent(walletId: String): String {
        val metadata = secureStorage.getWalletMetadata(walletId)
        val origin = metadata?.let {
            Bip329Labels.buildOrigin(
                addressType = it.addressType,
                fingerprint = it.masterFingerprint,
            )
        }
        return Bip329Labels.export(
            addressLabels = secureStorage.getAllLiquidAddressLabels(walletId),
            transactionLabels = secureStorage.getAllLiquidTransactionLabels(walletId),
            origin = origin,
            network = Bip329LabelNetwork.LIQUID,
        )
    }

    fun importLiquidBip329LabelsFromContent(
        walletId: String,
        content: String,
        defaultScope: Bip329LabelScope = Bip329LabelScope.LIQUID,
    ): Int {
        val result = Bip329Labels.import(content, defaultScope)

        secureStorage.saveLiquidAddressLabels(walletId, result.liquidAddressLabels)
        secureStorage.saveLiquidTransactionLabels(walletId, result.liquidTransactionLabels)

        repository.refreshCachedWalletState()
        refreshLiquidSnapshotsIfNeeded(walletId)
        return result.totalLiquidLabelsImported
    }

    fun saveLiquidAddressLabel(
        walletId: String,
        address: String,
        label: String,
    ) {
        secureStorage.saveLiquidAddressLabel(walletId, address, label)
        val normalizedLabel = label.ifBlank { null }
        patchCurrentLiquidAddressLabelIfActive(walletId, address, normalizedLabel)
        patchLiquidAddressLabelInPlaceIfActive(walletId, address, normalizedLabel)
        if (walletId == loadedWalletId.value) {
            refreshLiquidUtxos()
            refreshLiquidTransactionLabelSnapshots(walletId)
        }
    }

    fun deleteLiquidAddressLabel(
        walletId: String,
        address: String,
    ) {
        secureStorage.deleteLiquidAddressLabel(walletId, address)
        patchCurrentLiquidAddressLabelIfActive(walletId, address, null)
        patchLiquidAddressLabelInPlaceIfActive(walletId, address, null)
        if (walletId == loadedWalletId.value) {
            refreshLiquidUtxos()
            refreshLiquidTransactionLabelSnapshots(walletId)
        }
    }

    private fun patchCurrentLiquidAddressLabelIfActive(
        walletId: String,
        address: String,
        label: String?,
    ) {
        if (walletId != loadedWalletId.value) return
        repository.patchCurrentAddressLabelIfCurrent(address, label)
    }

    /**
     * Patch the in-memory Liquid address book with a changed label without re-deriving every
     * revealed change address. Labels do not move addresses to Used; only on-chain activity
     * does. Labeled unused addresses stay in Receive/Change.
     */
    private fun patchLiquidAddressLabelInPlaceIfActive(
        walletId: String,
        address: String,
        label: String?,
    ) {
        if (walletId != loadedWalletId.value) return
        val (receive, change, used) = _allLiquidAddresses.value
        var matched: WalletAddress? = null

        fun List<WalletAddress>.withoutAddress(): List<WalletAddress> {
            var changed = false
            val result =
                filter { entry ->
                    if (entry.address == address) {
                        changed = true
                        matched = entry.copy(
                            label = label,
                            isUsed = entry.transactionCount > 0,
                        )
                        false
                    } else {
                        true
                    }
                }
            return if (changed) result else this
        }

        val patchedReceive = receive.withoutAddress().toMutableList()
        val patchedChange = change.withoutAddress().toMutableList()
        val patchedUsed = used.withoutAddress().toMutableList()
        val patchedAddress = matched ?: return

        when {
            patchedAddress.isUsed -> patchedUsed.add(patchedAddress)
            patchedAddress.keychain == KeychainType.EXTERNAL -> patchedReceive.add(patchedAddress)
            else -> patchedChange.add(patchedAddress)
        }

        _allLiquidAddresses.value = Triple(
            patchedReceive.sortedBy { it.index },
            patchedChange.sortedBy { it.index },
            patchedUsed.sortedWith(compareBy<WalletAddress> { it.keychain }.thenBy { it.index }),
        )
    }

    fun saveLiquidTransactionLabel(
        walletId: String,
        txid: String,
        label: String,
    ) {
        if (walletId == loadedWalletId.value) {
            repository.saveLiquidTransactionLabel(txid, label)
        } else {
            secureStorage.saveLiquidTransactionLabel(walletId, txid, label)
        }
        repository.refreshCachedWalletState()
        refreshLiquidSnapshotsIfNeeded(walletId)
    }

    fun deleteLiquidTransactionLabel(
        walletId: String,
        txid: String,
    ) {
        if (walletId == loadedWalletId.value) {
            repository.deleteLiquidTransactionLabel(txid)
        } else {
            secureStorage.deleteLiquidTransactionLabel(walletId, txid)
        }
        repository.refreshCachedWalletState()
        refreshLiquidSnapshotsIfNeeded(walletId)
    }

    fun deleteLiquidTransactionFromHistory(txid: String) {
        repository.deleteLiquidTransactionFromHistory(txid)
        repository.refreshCachedWalletState()
    }

    fun deleteAllLiquidTransactionsFromHistory() {
        repository.deleteAllLiquidTransactionsFromHistory()
        repository.refreshCachedWalletState()
    }

    suspend fun searchTransactions(
        query: String,
        includeSwap: Boolean,
        includeNative: Boolean,
        includeUsdt: Boolean,
        limit: Int,
    ): TransactionSearchResult =
        withContext(Dispatchers.IO) {
            repository.searchLiquidTransactionTxids(
                query = query,
                includeSwap = includeSwap,
                includeNative = includeNative,
                includeUsdt = includeUsdt,
                limit = limit,
            )
        }

    fun setLiquidUtxoFrozen(
        outpoint: String,
        frozen: Boolean,
    ) {
        repository.setUtxoFrozen(outpoint, frozen)
        refreshLiquidUtxos()
    }

    // ════════════════════════════════════════════
    // Send (L-BTC + Liquid assets)
    // ════════════════════════════════════════════

    fun previewLiquidSend(
        address: String,
        amountSats: Long,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        startLatestSendPreview(kind = LiquidSendKind.LBTC) {
            repository.previewLbtcSend(
                address = address,
                amountSats = amountSats,
                feeRateSatPerVb = feeRate,
                selectedUtxos = selectedUtxos,
                isMaxSend = isMaxSend,
                label = label,
            )
        }
    }

    fun previewLiquidSendMulti(
        recipients: List<Recipient>,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        startLatestSendPreview(kind = LiquidSendKind.LBTC) {
            repository.previewLbtcSendMulti(
                recipients = recipients,
                feeRateSatPerVb = feeRate,
                selectedUtxos = selectedUtxos,
                label = label,
            )
        }
    }

    fun sendLBTC(
        address: String,
        amountSats: Long,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        launchSingleFlightSend {
            val preview =
                when (val current = _sendState.value) {
                    is LiquidSendState.ReviewReady -> current.preview
                    is LiquidSendState.Failed -> current.preview ?: repository.previewLbtcSend(
                        address = address,
                        amountSats = amountSats,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        isMaxSend = isMaxSend,
                        label = label,
                    )
                    else -> repository.previewLbtcSend(
                        address = address,
                        amountSats = amountSats,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        isMaxSend = isMaxSend,
                        label = label,
                    )
                }
            _sendState.value = LiquidSendState.Sending(preview = preview, status = "Sending L-BTC...")
            try {
                val txid = repository.sendLBTC(
                    address = address,
                    amountSats = amountSats,
                    feeRateSatPerVb = feeRate,
                    selectedUtxos = selectedUtxos,
                    isMaxSend = isMaxSend,
                    label = label,
                )
                _sendState.value = LiquidSendState.Success(
                    preview = preview,
                    message = liquidString(R.string.liquid_send_success),
                    fundingTxid = txid,
                )
                _events.emit(LiquidEvent.TransactionSent(txid))
            } catch (e: Exception) {
                _sendState.value = LiquidSendState.Failed(safeLiquidErrorMessage(e, "Send failed"), preview)
            }
        }
    }

    fun sendLBTCMulti(
        recipients: List<Recipient>,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        launchSingleFlightSend {
            val preview =
                when (val current = _sendState.value) {
                    is LiquidSendState.ReviewReady -> current.preview
                    is LiquidSendState.Failed -> current.preview ?: repository.previewLbtcSendMulti(
                        recipients = recipients,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        label = label,
                    )
                    else -> repository.previewLbtcSendMulti(
                        recipients = recipients,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        label = label,
                    )
                }
            _sendState.value = LiquidSendState.Sending(preview = preview, status = "Sending L-BTC...")
            try {
                val txid = repository.sendLBTCMulti(
                    recipients = recipients,
                    feeRateSatPerVb = feeRate,
                    selectedUtxos = selectedUtxos,
                    label = label,
                )
                _sendState.value = LiquidSendState.Success(
                    preview = preview,
                    message = liquidString(R.string.liquid_send_success),
                    fundingTxid = txid,
                )
                _events.emit(LiquidEvent.TransactionSent(txid))
            } catch (e: Exception) {
                _sendState.value = LiquidSendState.Failed(safeLiquidErrorMessage(e, "Send failed"), preview)
            }
        }
    }

    // ════════════════════════════════════════════
    // Send Liquid asset (non-L-BTC, e.g. USDT)
    // ════════════════════════════════════════════

    fun previewAssetSend(
        address: String,
        amount: Long,
        assetId: String,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        startLatestSendPreview(kind = LiquidSendKind.LIQUID_ASSET) {
            repository.previewAssetSend(
                address = address,
                amount = amount,
                assetId = assetId,
                feeRateSatPerVb = feeRate,
                selectedUtxos = selectedUtxos,
                label = label,
            )
        }
    }

    fun sendAsset(
        address: String,
        amount: Long,
        assetId: String,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        val ticker = LiquidAsset.resolve(assetId).ticker
        launchSingleFlightSend {
            val preview =
                when (val current = _sendState.value) {
                    is LiquidSendState.ReviewReady -> current.preview
                    is LiquidSendState.Failed -> current.preview ?: repository.previewAssetSend(
                        address = address,
                        amount = amount,
                        assetId = assetId,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        label = label,
                    )
                    else -> repository.previewAssetSend(
                        address = address,
                        amount = amount,
                        assetId = assetId,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        label = label,
                    )
                }
            _sendState.value = LiquidSendState.Sending(preview = preview, status = "Sending $ticker...")
            try {
                val txid = repository.sendAsset(
                    address = address,
                    amount = amount,
                    assetId = assetId,
                    feeRateSatPerVb = feeRate,
                    selectedUtxos = selectedUtxos,
                    label = label,
                )
                _sendState.value = LiquidSendState.Success(
                    preview = preview,
                    message = liquidString(R.string.liquid_send_success_asset_format, ticker),
                    fundingTxid = txid,
                )
                _events.emit(LiquidEvent.TransactionSent(txid))
            } catch (e: Exception) {
                _sendState.value = LiquidSendState.Failed(safeLiquidErrorMessage(e, "Send failed"), preview)
            }
        }
    }

    // ════════════════════════════════════════════
    // Two-stage sign / broadcast (review dialog)
    // ════════════════════════════════════════════

    /**
     * Sign the reviewed PSET without broadcasting it. Called when the user
     * checks "Sign transaction" on the review dialog.
     */
    fun signLiquidSend() {
        val current = _sendState.value as? LiquidSendState.ReviewReady ?: return
        val preview = current.preview
        if (preview.unsignedPsetBase64 == null) return
        launchSingleFlightSend {
            _sendState.value = LiquidSendState.Signing(preview)
            try {
                val prepared = repository.signReviewedLiquidSend(preview)
                // A wallet switch/reset replaces the state - never resurrect the old wallet's review.
                if (_sendState.value is LiquidSendState.Signing) {
                    _sendState.value = LiquidSendState.Signed(preview = preview, prepared = prepared)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_sendState.value is LiquidSendState.Signing) {
                    _sendState.value =
                        LiquidSendState.ReviewReady(
                            preview = preview,
                            signError = safeLiquidErrorMessage(e, "Signing failed"),
                        )
                }
            }
        }
    }

    /**
     * Broadcast the PSET that was signed on the review dialog.
     */
    fun broadcastSignedLiquidSend() {
        val current = _sendState.value as? LiquidSendState.Signed ?: return
        launchSingleFlightSend {
            val preview = current.preview
            val status =
                if (preview.kind == LiquidSendKind.LIQUID_ASSET) {
                    "Sending ${preview.resolvedAsset.ticker}..."
                } else {
                    "Sending L-BTC..."
                }
            _sendState.value = LiquidSendState.Sending(preview = preview, status = status)
            try {
                val txid = repository.broadcastPreparedLiquidSend(current.prepared, label = preview.label)
                if (_sendState.value is LiquidSendState.Sending) {
                    val message =
                        if (preview.kind == LiquidSendKind.LIQUID_ASSET) {
                            liquidString(R.string.liquid_send_success_asset_format, preview.resolvedAsset.ticker)
                        } else {
                            liquidString(R.string.liquid_send_success)
                        }
                    _sendState.value =
                        LiquidSendState.Success(
                            preview = preview,
                            message = message,
                            fundingTxid = txid,
                        )
                    _events.emit(LiquidEvent.TransactionSent(txid))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_sendState.value is LiquidSendState.Sending) {
                    _sendState.value = LiquidSendState.Failed(safeLiquidErrorMessage(e, "Send failed"), preview)
                }
            }
        }
    }

    /** Discard a signed PSET and return to the review (for example on dismiss). */
    fun clearSignedLiquidSend() {
        val current = _sendState.value as? LiquidSendState.Signed ?: return
        _sendState.value = LiquidSendState.ReviewReady(current.preview)
    }

    // ════════════════════════════════════════════
    // PSET flow (watch-only Liquid wallets)
    // ════════════════════════════════════════════

    fun createUnsignedAssetPset(
        address: String,
        amount: Long,
        assetId: String,
        feeRate: Double = MIN_LIQUID_SEND_FEE_RATE,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        launchLiquidJob {
            _psetState.value = LiquidPsetState(isCreating = true, assetId = assetId)
            try {
                val details = repository.createUnsignedAssetPset(
                    address = address,
                    amount = amount,
                    assetId = assetId,
                    feeRateSatPerVb = feeRate,
                    selectedUtxos = selectedUtxos,
                )
                applyPsetDetails(details, label)
                clearSendDraft()
                _events.emit(LiquidEvent.PsetCreated)
            } catch (e: Exception) {
                _psetState.value = LiquidPsetState(
                    error = safeLiquidErrorMessage(e, "Failed to create PSET"),
                    assetId = assetId,
                )
                _events.emit(LiquidEvent.Error(safeLiquidErrorMessage(e, "Failed to create PSET")))
            }
        }
    }

    fun createUnsignedPset(
        address: String,
        amountSats: Long,
        feeRateSatPerVb: Double = 0.1,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        label: String? = null,
    ) {
        requireLiquidAvailable()
        launchLiquidJob {
            _psetState.value = LiquidPsetState(isCreating = true)
            try {
                val details = repository.createUnsignedPset(
                    address = address,
                    amountSats = amountSats,
                    feeRateSatPerVb = feeRateSatPerVb,
                    selectedUtxos = selectedUtxos,
                    isMaxSend = isMaxSend,
                )
                applyPsetDetails(details, label)
                clearSendDraft()
                _events.emit(LiquidEvent.PsetCreated)
            } catch (e: Exception) {
                _psetState.value = LiquidPsetState(
                    error = safeLiquidErrorMessage(e, "Failed to create PSET"),
                )
                _events.emit(LiquidEvent.Error(safeLiquidErrorMessage(e, "Failed to create PSET")))
            }
        }
    }

    private fun applyPsetDetails(details: LiquidPsetDetails, label: String?) {
        _psetState.value = LiquidPsetState(
            isCreating = false,
            unsignedPsetBase64 = details.psetBase64,
            pendingLabel = label,
            recipientAddress = details.recipientAddress,
            recipientAmountSats = details.recipientAmountSats,
            feeSats = details.feeSats,
            changeAmountSats = details.changeAmountSats,
            totalInputSats = details.totalInputSats,
            unsignedPsetInputCount = details.inputCount,
            unsignedPsetOutputCount = details.outputCount,
            assetId = details.assetId,
        )
    }

    fun setSignedPsetData(data: String) {
        val unsigned = _psetState.value.unsignedPsetBase64
        if (unsigned == null) {
            _psetState.value = _psetState.value.copy(error = "No unsigned PSET to combine with")
            return
        }
        launchLiquidJob {
            _psetState.value = _psetState.value.copy(isCombining = true, error = null)
            try {
                val result = repository.importSignedPset(data, unsigned)
                if (!result.isReadyToBroadcast) {
                    val missing = result.missingFingerprints.joinToString().ifBlank { "unknown" }
                    _psetState.value = _psetState.value.copy(
                        isCombining = false,
                        error = "PSET still missing signatures ($missing)",
                    )
                    return@launchLiquidJob
                }
                _psetState.value = _psetState.value.copy(
                    isCombining = false,
                    signedData = result.combinedPsetBase64,
                    isReadyToBroadcast = true,
                    error = null,
                )
            } catch (e: Exception) {
                _psetState.value = _psetState.value.copy(
                    isCombining = false,
                    error = safeLiquidErrorMessage(e, "Failed to import signed PSET"),
                )
                _events.emit(LiquidEvent.Error(safeLiquidErrorMessage(e, "Failed to import signed PSET")))
            }
        }
    }

    fun confirmBroadcastPset() {
        val signed = _psetState.value.signedData ?: return
        val unsigned = _psetState.value.unsignedPsetBase64
        if (unsigned == null) {
            _psetState.value = _psetState.value.copy(error = "Original PSET missing")
            return
        }
        launchLiquidJob {
            _psetState.value = _psetState.value.copy(isBroadcasting = true, broadcastStatus = null, error = null)
            val pendingLabel = _psetState.value.pendingLabel
            val recipient = _psetState.value.recipientAddress
            try {
                val txid = repository.broadcastSignedPset(
                    signedPsetBase64 = signed,
                    unsignedPsetBase64 = unsigned,
                    pendingLabel = pendingLabel,
                    recipientAddress = recipient,
                    onProgress = { status ->
                        _psetState.value = _psetState.value.copy(broadcastStatus = status)
                    },
                )
                _psetState.value = LiquidPsetState()
                _events.emit(LiquidEvent.TransactionSent(txid))
            } catch (e: Exception) {
                _psetState.value = _psetState.value.copy(
                    isBroadcasting = false,
                    broadcastStatus = null,
                    error = safeLiquidErrorMessage(e, "Broadcast failed"),
                )
                _events.emit(LiquidEvent.Error(safeLiquidErrorMessage(e, "Broadcast failed")))
            }
        }
    }

    fun cancelPsetBroadcast() {
        _psetState.value = _psetState.value.copy(
            signedData = null,
            isReadyToBroadcast = false,
            error = null,
        )
    }

    fun cancelPsetFlow() {
        _psetState.value = LiquidPsetState()
    }

    fun fetchSwapLimits(direction: SwapDirection, service: SwapService) {
        requireLiquidAvailable()
        launchLiquidJob {
            if (service == SwapService.SIDESWAP && !isSideSwapEnabled()) {
                _swapLimits.value =
                    _swapLimits.value.toMutableMap().apply {
                        this[service] = SwapLimits(
                            service = service,
                            direction = direction,
                            minAmount = 0,
                            maxAmount = 0,
                            error = "SideSwap is disabled in settings",
                        )
                    }
                return@launchLiquidJob
            }
            _swapLimits.value =
                _swapLimits.value.toMutableMap().apply {
                    this[service] = SwapLimits(
                        service = service,
                        direction = direction,
                        minAmount = 0,
                        maxAmount = 0,
                        isLoading = true,
                    )
                }
            try {
                val limits = repository.getSwapLimits(direction, service)
                _swapLimits.value =
                    _swapLimits.value.toMutableMap().apply {
                        this[service] = limits
                    }
            } catch (e: Exception) {
                SecureLog.e(TAG, "Failed to fetch swap limits - ${e.message}", e)
                _swapLimits.value =
                    _swapLimits.value.toMutableMap().apply {
                        this[service] = SwapLimits(
                            service = service,
                            direction = direction,
                            minAmount = 0,
                            maxAmount = 0,
                            error = "Failed to fetch swap limits",
                        )
                    }
            }
        }
    }



    fun prepareSwapReview(
        direction: SwapDirection,
        amountSats: Long,
        service: SwapService,
        selectedUtxos: List<UtxoInfo>? = null,
        bitcoinWalletAddress: String? = null,
        destinationAddress: String? = null,
        label: String? = null,
        usesMaxAmount: Boolean = false,
        fundingFeeRateOverride: Double? = null,
        resolveBitcoinMaxSend: suspend (address: String, feeRateSatPerVb: Double, selectedUtxos: List<UtxoInfo>?) -> Long = { _, _, _ ->
            throw Exception("Bitcoin wallet funding is unavailable for max swap calculation")
        },
        previewBitcoinFunding: suspend (
            address: String,
            amountSats: Long,
            feeRateSatPerVb: Double,
            selectedUtxos: List<UtxoInfo>?,
            isMaxSend: Boolean,
        ) -> DryRunResult? = { _, _, _, _, _ -> null },
    ) {
        requireLiquidAvailable()
        if (service == SwapService.SIDESWAP && !isSideSwapEnabled()) {
            _swapState.value = SwapState.Failed("SideSwap is disabled in settings")
            return
        }
        _swapState.value = SwapState.PreparingReview
        launchLiquidJob(Dispatchers.IO) {
            reviewPreparationMutex.withLock {
                val selectedOutpoints = selectedUtxos?.map { it.outpoint }.orEmpty()
                val requestKey =
                    buildSwapReviewRequestKey(
                        service = service,
                        direction = direction,
                        amountSats = amountSats,
                        selectedUtxos = selectedUtxos,
                        bitcoinWalletAddress = bitcoinWalletAddress,
                        destinationAddress = destinationAddress,
                        usesMaxAmount = usesMaxAmount,
                        fundingFeeRateOverride = fundingFeeRateOverride,
                    )
                logDebug(
                    "prepareSwapReview start service=$service direction=$direction amount=$amountSats usesMax=$usesMaxAmount " +
                        "requestKey=$requestKey selectedOutpoints=${selectedOutpoints.size}",
                )
                getPreparedSwap()?.let { existing ->
                    val sameRequest =
                        (existing.requestKey != null && existing.requestKey == requestKey) ||
                            (existing.requestKey == null &&
                                existing.service == service &&
                                existing.direction == direction &&
                                existing.sendAmount == amountSats &&
                                existing.selectedFundingOutpoints == selectedOutpoints)
                    if (sameRequest && canReusePreparedSwapReview(existing, requestKey)) {
                        val relabeled = existing.copy(label = label)
                        logDebug(
                            "prepareSwapReview reusing prepared review swapId=${existing.swapId} requestKey=${existing.requestKey}",
                        )
                        setReviewReady(relabeled)
                        return@withLock
                    }
                    logDebug(
                        if (sameRequest) {
                            "prepareSwapReview clearing stale prepared review swapId=${existing.swapId} requestKey=${existing.requestKey}"
                        } else {
                            "prepareSwapReview clearing existing prepared review swapId=${existing.swapId} requestKey=${existing.requestKey}"
                        },
                    )
                    clearPreparedSwap()
                }
                try {
                    val quote = repository.getSwapQuote(
                        direction = direction,
                        amountSats = amountSats,
                        service = service,
                    )
                    val pendingSwap =
                        createSideSwapReview(
                            requestKey = requestKey,
                            quote = quote,
                            label = label,
                            selectedFundingUtxos = selectedUtxos,
                            bitcoinWalletAddress = bitcoinWalletAddress,
                            destinationAddress = destinationAddress,
                            usesMaxAmount = usesMaxAmount,
                            fundingFeeRateOverride = fundingFeeRateOverride,
                            resolveBitcoinMaxSend = resolveBitcoinMaxSend,
                            previewBitcoinFunding = previewBitcoinFunding,
                        )
                    logDebug(
                        "prepareSwapReview success service=$service direction=$direction amount=$amountSats " +
                            "swapId=${pendingSwap.swapId} requestKey=${pendingSwap.requestKey}",
                    )
                    setReviewReady(pendingSwap)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logError(
                        "Failed to prepare swap review service=$service direction=$direction amount=$amountSats",
                        e,
                    )
                    val errorMessage = e.message?.takeIf { it.isNotBlank() }
                        ?: "${e.javaClass.simpleName} while preparing swap review"
                    _swapState.value = SwapState.Failed(errorMessage)
                }
            }
        }
    }

    private suspend fun createSideSwapReview(
        requestKey: String,
        quote: SwapQuote,
        label: String?,
        selectedFundingUtxos: List<UtxoInfo>?,
        bitcoinWalletAddress: String?,
        destinationAddress: String?,
        usesMaxAmount: Boolean,
        fundingFeeRateOverride: Double?,
        resolveBitcoinMaxSend: suspend (address: String, feeRateSatPerVb: Double, selectedUtxos: List<UtxoInfo>?) -> Long,
        previewBitcoinFunding: suspend (
            address: String,
            amountSats: Long,
            feeRateSatPerVb: Double,
            selectedUtxos: List<UtxoInfo>?,
            isMaxSend: Boolean,
        ) -> DryRunResult?,
    ): PendingSwapSession {
        val isPegIn = quote.direction == SwapDirection.BTC_TO_LBTC
        val fundingBtcFeeRateOverride = fundingFeeRateOverride.takeIf { isPegIn }
        val fundingLiquidFeeRateOverride = fundingFeeRateOverride.takeIf { !isPegIn }
        val requestedReceiveAddress =
            resolveSideSwapRequestedReceiveAddress(
                direction = quote.direction,
                destinationAddress = destinationAddress,
                bitcoinWalletAddress = bitcoinWalletAddress,
                generatedLiquidAddress = if (isPegIn) repository.getNewAddress() else null,
            )
        val order = if (isPegIn) {
            repository.sideSwapClient.createPegIn(requestedReceiveAddress)
        } else {
            repository.sideSwapClient.createPegOut(requestedReceiveAddress)
        }
        val normalizedCreatedAt = normalizeProviderCreatedAt(order.createdAt)
        val effectiveSendAmount =
            if (quote.direction == SwapDirection.BTC_TO_LBTC) {
                resolveEffectiveSwapSendAmount(
                    quote = quote,
                    depositAddress = order.pegAddress,
                    usesMaxAmount = usesMaxAmount,
                    selectedFundingUtxos = selectedFundingUtxos,
                    fundingBitcoinFeeRateOverride = fundingBtcFeeRateOverride,
                    resolveBitcoinMaxSend = resolveBitcoinMaxSend,
                )
            } else {
                resolveEffectiveLiquidSwapSendAmount(
                    quote = quote,
                    depositAddress = order.pegAddress,
                    usesMaxAmount = usesMaxAmount,
                    selectedFundingUtxos = selectedFundingUtxos,
                    fundingLiquidFeeRateOverride = fundingLiquidFeeRateOverride,
                )
            }
        val effectiveQuote =
            if (effectiveSendAmount != quote.sendAmount) {
                repository.getSwapQuote(
                    direction = quote.direction,
                    amountSats = effectiveSendAmount,
                    service = quote.service,
                )
            } else {
                quote
            }
        // Estimate the funding transaction's change so the review can show where leftover
        // funds land. Preview failures must not block the review; the row is simply hidden.
        val fundingChange =
            try {
                when (effectiveQuote.direction) {
                    SwapDirection.BTC_TO_LBTC -> {
                        val feeRate =
                            fundingBtcFeeRateOverride
                                ?: effectiveQuote.btcFeeRate.takeIf { it > 0.0 }
                                ?: 1.0
                        previewBitcoinFunding(
                            order.pegAddress,
                            effectiveSendAmount,
                            feeRate,
                            selectedFundingUtxos,
                            usesMaxAmount,
                        )?.takeIf { dryRun ->
                            dryRun.hasChange && dryRun.changeSats > 0L
                        }?.let { dryRun ->
                            dryRun.changeSats to dryRun.changeAddress
                        }
                    }
                    SwapDirection.LBTC_TO_BTC -> {
                        val feeRate =
                            fundingLiquidFeeRateOverride
                                ?: effectiveQuote.liquidFeeRate.takeIf { it > 0.0 }
                                ?: 0.1
                        repository.previewLbtcSend(
                            address = order.pegAddress,
                            amountSats = effectiveSendAmount,
                            feeRateSatPerVb = feeRate,
                            selectedUtxos = selectedFundingUtxos,
                            isMaxSend = usesMaxAmount,
                        ).let { preview ->
                            preview.changeSats?.takeIf { it > 0L }?.let { changeSats ->
                                changeSats to preview.changeAddress
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logDebug("Swap funding change estimate unavailable - ${e.message}")
                null
            }
        return PendingSwapSession(
            service = effectiveQuote.service,
            direction = effectiveQuote.direction,
            sendAmount = effectiveQuote.sendAmount,
            requestKey = requestKey,
            label = label,
            usesMaxAmount = usesMaxAmount,
            selectedFundingOutpoints = selectedFundingUtxos?.map { it.outpoint }.orEmpty(),
            estimatedTerms =
                run {
                    val fundingFee =
                        when (effectiveQuote.direction) {
                            SwapDirection.BTC_TO_LBTC ->
                                adjustedFundingNetworkFee(
                                    quotedFeeSats = effectiveQuote.btcNetworkFee,
                                    quotedFeeRate = effectiveQuote.btcFeeRate,
                                    feeRateOverride = fundingBtcFeeRateOverride,
                                ) ?: effectiveQuote.btcNetworkFee
                            SwapDirection.LBTC_TO_BTC ->
                                adjustedFundingNetworkFee(
                                    quotedFeeSats = effectiveQuote.liquidNetworkFee,
                                    quotedFeeRate = effectiveQuote.liquidFeeRate,
                                    feeRateOverride = fundingLiquidFeeRateOverride,
                                ) ?: effectiveQuote.liquidNetworkFee
                        }
                    val fundingFeeRate =
                        when (effectiveQuote.direction) {
                            SwapDirection.BTC_TO_LBTC -> fundingBtcFeeRateOverride ?: effectiveQuote.btcFeeRate
                            SwapDirection.LBTC_TO_BTC -> fundingLiquidFeeRateOverride ?: effectiveQuote.liquidFeeRate
                        }
                    val payoutNetworkFee =
                        when (effectiveQuote.direction) {
                            SwapDirection.BTC_TO_LBTC -> effectiveQuote.liquidNetworkFee
                            SwapDirection.LBTC_TO_BTC -> effectiveQuote.btcNetworkFee
                        }
                    val payoutFeeRate =
                        when (effectiveQuote.direction) {
                            SwapDirection.BTC_TO_LBTC -> effectiveQuote.liquidFeeRate
                            SwapDirection.LBTC_TO_BTC -> effectiveQuote.btcFeeRate
                        }
                    EstimatedSwapTerms(
                        receiveAmount = effectiveQuote.receiveAmount,
                        serviceFee = effectiveQuote.serviceFee,
                        btcNetworkFee =
                            adjustedFundingNetworkFee(
                                quotedFeeSats = effectiveQuote.btcNetworkFee,
                                quotedFeeRate = effectiveQuote.btcFeeRate,
                                feeRateOverride = fundingBtcFeeRateOverride,
                            ) ?: effectiveQuote.btcNetworkFee,
                        liquidNetworkFee =
                            adjustedFundingNetworkFee(
                                quotedFeeSats = effectiveQuote.liquidNetworkFee,
                                quotedFeeRate = effectiveQuote.liquidFeeRate,
                                feeRateOverride = fundingLiquidFeeRateOverride,
                            ) ?: effectiveQuote.liquidNetworkFee,
                        providerMinerFee = effectiveQuote.providerMinerFee,
                        btcFeeRate = fundingBtcFeeRateOverride ?: effectiveQuote.btcFeeRate,
                        displayLiquidFeeRate = fundingLiquidFeeRateOverride ?: effectiveQuote.liquidFeeRate,
                        fundingNetworkFee = fundingFee,
                        fundingFeeRate = fundingFeeRate,
                        payoutNetworkFee = payoutNetworkFee,
                        payoutFeeRate = payoutFeeRate,
                        minAmount = effectiveQuote.minAmount,
                        maxAmount = effectiveQuote.maxAmount,
                        estimatedTime = effectiveQuote.estimatedTime,
                        fundingChangeSats = fundingChange?.first,
                        fundingChangeAddress = fundingChange?.second,
                    )
                },
            swapId = order.orderId,
            depositAddress = order.pegAddress,
            receiveAddress = requestedReceiveAddress,
            createdAt = normalizedCreatedAt,
            reviewExpiresAt = normalizedCreatedAt + REVIEW_ORDER_VALIDITY_MS,
            phase = PendingSwapPhase.REVIEW,
            status = "Exact SideSwap order prepared. Funding not started yet.",
            fundingLiquidFeeRate = fundingLiquidFeeRateOverride ?: effectiveQuote.liquidFeeRate,
        )
    }

    private suspend fun resolveEffectiveSwapSendAmount(
        quote: SwapQuote,
        depositAddress: String,
        usesMaxAmount: Boolean,
        selectedFundingUtxos: List<UtxoInfo>?,
        fundingBitcoinFeeRateOverride: Double?,
        resolveBitcoinMaxSend: suspend (address: String, feeRateSatPerVb: Double, selectedUtxos: List<UtxoInfo>?) -> Long,
    ): Long {
        if (!usesMaxAmount) return quote.sendAmount
        if (quote.direction != SwapDirection.BTC_TO_LBTC) {
            return quote.sendAmount
        }

        val feeRate = fundingBitcoinFeeRateOverride ?: quote.btcFeeRate.takeIf { it > 0.0 } ?: 1.0
        val effectiveSendAmount = resolveBitcoinMaxSend(depositAddress, feeRate, selectedFundingUtxos)

        if (effectiveSendAmount <= 0L) {
            throw Exception("Unable to compute the max spendable amount for this swap.")
        }

        return effectiveSendAmount
    }

    private suspend fun resolveEffectiveLiquidSwapSendAmount(
        quote: SwapQuote,
        depositAddress: String,
        usesMaxAmount: Boolean,
        selectedFundingUtxos: List<UtxoInfo>?,
        fundingLiquidFeeRateOverride: Double?,
    ): Long {
        if (!usesMaxAmount) return quote.sendAmount
        if (quote.direction != SwapDirection.LBTC_TO_BTC) {
            return quote.sendAmount
        }

        val feeRate = fundingLiquidFeeRateOverride ?: quote.liquidFeeRate.takeIf { it > 0.0 } ?: 0.1
        val effectiveSendAmount =
            repository.previewLbtcSend(
                address = depositAddress,
                amountSats = quote.sendAmount,
                feeRateSatPerVb = feeRate,
                selectedUtxos = selectedFundingUtxos,
                isMaxSend = true,
            ).totalRecipientSats ?: 0L

        if (effectiveSendAmount <= 0L) {
            throw Exception("Unable to compute the max spendable amount for this swap.")
        }

        return effectiveSendAmount
    }

    fun executeSwap(
        pendingSwap: PendingSwapSession,
        selectedUtxos: List<UtxoInfo>? = null,
        sendBitcoinFunding: suspend (address: String, amountSats: Long, feeRateSatPerVb: Double, selectedUtxos: List<UtxoInfo>?, isMaxSend: Boolean) -> Pair<String, Long>,
    ) {
        requireLiquidAvailable()
        launchLiquidJob {
            swapExecutionMutex.withLock {
                try {
                    val persisted = getPreparedSwap()
                        ?.takeIf { it.swapId == pendingSwap.swapId }
                        ?: return@withLock
                    _swapState.value = SwapState.PreparingReview
                    val validated = validatePendingSwapForExecution(persisted)
                    val reviewedSelectedUtxos = ensureSwapFundingSelectionMatchesReview(validated, selectedUtxos)
                    val active =
                        when (validated.service) {
                            SwapService.SIDESWAP -> executeSideSwapPeg(
                                validated,
                                reviewedSelectedUtxos,
                                sendBitcoinFunding,
                            )
                        }
                    clearPreparedSwap()
                    upsertPendingSwap(active)
                    _swapState.value = SwapState.Idle
                    startSwapMonitor(active)
                } catch (e: Exception) {
                    logError("Failed to execute swap", e)
                    val fundingTracked =
                        getTrackedPendingSwap(pendingSwap.swapId)?.takeIf { tracked ->
                            tracked.phase == PendingSwapPhase.FUNDING ||
                                tracked.phase == PendingSwapPhase.IN_PROGRESS ||
                                !tracked.fundingTxid.isNullOrBlank()
                        }
                    if (fundingTracked != null) {
                        // Never put a funding-started swap back into Review - a
                        // broadcast may already exist, and re-review invites a
                        // second funding transaction. If we have the txid, keep
                        // monitoring; otherwise keep the session in a terminal
                        // "verify" state so the user checks history first.
                        clearPreparedSwap()
                        if (!fundingTracked.fundingTxid.isNullOrBlank()) {
                            val status = pendingSwapStatus(fundingTracked)
                            _swapState.value = SwapState.Idle
                            startSwapMonitor(
                                setSwapInProgress(fundingTracked, status, phase = fundingTracked.phase),
                            )
                        } else {
                            // The broadcast may have succeeded before the throw.
                            // Reconcile from local Liquid history before declaring
                            // the funding unknown and risking a second send.
                            val reconciled =
                                liquidState.value.transactions
                                    .asSequence()
                                    .filter { tx ->
                                        tx.type == LiquidTxType.SEND &&
                                            tx.walletAddress.equals(
                                                fundingTracked.depositAddress,
                                                ignoreCase = true,
                                            ) &&
                                            tx.balanceSatoshi < 0L &&
                                            -tx.balanceSatoshi >= fundingTracked.sendAmount
                                    }
                                    .maxByOrNull { it.timestamp ?: 0L }
                            if (reconciled != null) {
                                val updated =
                                    fundingTracked.copy(
                                        fundingTxid = reconciled.txid,
                                        phase = PendingSwapPhase.IN_PROGRESS,
                                        status = "Funding detected after an interrupted send. Monitoring...",
                                    )
                                upsertPendingSwap(updated)
                                val status = pendingSwapStatus(updated)
                                _swapState.value = SwapState.Idle
                                startSwapMonitor(
                                    setSwapInProgress(updated, status, phase = updated.phase),
                                )
                            } else {
                                upsertPendingSwap(
                                    fundingTracked.copy(
                                        phase = PendingSwapPhase.FAILED,
                                        status = "Funding status uncertain - check history before retrying",
                                    ),
                                )
                                _swapState.value =
                                    SwapState.Failed(
                                        "Funding status uncertain - check history before retrying",
                                    )
                            }
                        }
                        _events.emit(LiquidEvent.Error(e.message ?: "Swap execution interrupted"))
                        return@withLock
                    }
                    val prepared = getPreparedSwap()
                    if (prepared != null && prepared.swapId == pendingSwap.swapId) {
                        _swapState.value = SwapState.ReviewReady(prepared)
                        _events.emit(LiquidEvent.Error(e.message ?: "Swap execution blocked"))
                    } else {
                        val fallbackTracked = getTrackedPendingSwap(pendingSwap.swapId)
                        if (fallbackTracked != null) {
                            val status = pendingSwapStatus(fallbackTracked)
                            startSwapMonitor(
                                setSwapInProgress(fallbackTracked, status, phase = fallbackTracked.phase),
                            )
                        } else {
                            _swapState.value = SwapState.Failed(e.message ?: "Swap failed")
                        }
                    }
                }
            }
        }
    }

    private fun ensureSwapFundingSelectionMatchesReview(
        pendingSwap: PendingSwapSession,
        selectedUtxos: List<UtxoInfo>?,
    ): List<UtxoInfo>? {
        val reviewedOutpoints = pendingSwap.selectedFundingOutpoints
        val currentOutpoints = selectedUtxos?.map { it.outpoint }.orEmpty()
        if (reviewedOutpoints != currentOutpoints) {
            throw Exception("Funding selection changed. Create a new review before funding.")
        }
        return selectedUtxos?.takeIf { it.isNotEmpty() }
    }

    private suspend fun executeSideSwapPeg(
        pendingSwap: PendingSwapSession,
        selectedUtxos: List<UtxoInfo>?,
        sendBitcoinFunding: suspend (address: String, amountSats: Long, feeRateSatPerVb: Double, selectedUtxos: List<UtxoInfo>?, isMaxSend: Boolean) -> Pair<String, Long>,
    ): PendingSwapSession {
        val isPegIn = pendingSwap.direction == SwapDirection.BTC_TO_LBTC
        val btcFeeRate = pendingSwap.estimatedTerms.btcFeeRate.takeIf { it > 0.0 } ?: 1.0
        val liquidFeeRate = pendingSwap.fundingLiquidFeeRate.takeIf { it > 0.0 } ?: 0.1
        return if (isPegIn) {
            val fundingState =
                pendingSwap.copy(
                    phase = PendingSwapPhase.FUNDING,
                    status = "Sending BTC to - ${pendingSwap.depositAddress}",
                )
            val fundingRequest = buildBitcoinSwapFundingRequest(fundingState, btcFeeRate)
            // Persist FUNDING before broadcasting so a post-broadcast failure
            // cannot put this swap back into Review and invite double funding.
            upsertPendingSwap(fundingState)
            val (fundingTxid, actualSendAmount) = sendBitcoinFunding(
                fundingRequest.recipientAddress,
                fundingRequest.amountSats,
                fundingRequest.feeRateSatPerVb,
                selectedUtxos,
                fundingRequest.isMaxSend,
            )
            val active =
                fundingState.copy(
                    fundingTxid = fundingTxid,
                    sendAmount = actualSendAmount,
                    phase = PendingSwapPhase.IN_PROGRESS,
                    status = "Broadcasted peg-in funding transaction, waiting for SideSwap payout...",
                )
            saveChainSwapBitcoinTxDetails(
                txid = fundingTxid,
                pendingSwap = active,
                role = LiquidSwapTxRole.FUNDING,
            )
            active.also(::applySwapTransactionLabels)
        } else {
            val fundingState =
                pendingSwap.copy(
                    phase = PendingSwapPhase.FUNDING,
                    status = "Sending L-BTC to - ${pendingSwap.depositAddress}",
                )
            val fundingRequest = buildLiquidSwapFundingRequest(fundingState, liquidFeeRate)
            if (fundingRequest.isMaxSend) {
                ensureLbtcMaxSwapFundingMatchesReview(
                    fundingRequest.recipientAddress,
                    fundingRequest.amountSats,
                    fundingRequest.feeRateSatPerVb,
                    selectedUtxos,
                )
            } else {
                ensureLbtcSwapFundingFits(
                    fundingRequest.recipientAddress,
                    fundingRequest.amountSats,
                    fundingRequest.feeRateSatPerVb,
                    selectedUtxos,
                )
            }
            upsertPendingSwap(fundingState)
            val fundingTxid = repository.sendLBTC(
                address = fundingRequest.recipientAddress,
                amountSats = fundingRequest.amountSats,
                feeRateSatPerVb = fundingRequest.feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
                isMaxSend = fundingRequest.isMaxSend,
            )
            repository.saveLiquidTransactionSource(
                txid = fundingTxid,
                source = LiquidTxSource.CHAIN_SWAP,
            )
            saveChainSwapLiquidTxDetails(
                txid = fundingTxid,
                pendingSwap = fundingState,
                role = LiquidSwapTxRole.FUNDING,
            )
            fundingState.copy(
                fundingTxid = fundingTxid,
                phase = PendingSwapPhase.IN_PROGRESS,
                status = "Broadcasted peg-out funding transaction, waiting for SideSwap payout...",
            ).also(::applySwapTransactionLabels)
        }
    }

    private suspend fun ensureLbtcSwapFundingFits(
        address: String,
        sendAmountSats: Long,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>? = null,
    ) {
        val maxSpendable = repository.getMaxSpendableLbtc(address, feeRateSatPerVb, selectedUtxos)
        if (sendAmountSats <= maxSpendable) return

        val exactFee = if (maxSpendable > 0) {
            repository.estimateLbtcSendFee(address, maxSpendable, feeRateSatPerVb, selectedUtxos)
        } else {
            0L
        }
        throw Exception(
            "Insufficient L-BTC. At the current Liquid fee rate, max deposit is $maxSpendable sats and exact fee is $exactFee sats.",
        )
    }

    private suspend fun ensureLbtcMaxSwapFundingMatchesReview(
        address: String,
        reviewedAmountSats: Long,
        feeRateSatPerVb: Double,
        selectedUtxos: List<UtxoInfo>? = null,
    ) {
        val currentMaxPreview =
            repository.previewLbtcSend(
                address = address,
                amountSats = reviewedAmountSats,
                feeRateSatPerVb = feeRateSatPerVb,
                selectedUtxos = selectedUtxos,
                isMaxSend = true,
            )
        val currentMaxAmount = currentMaxPreview.totalRecipientSats ?: 0L
        if (currentMaxAmount == reviewedAmountSats) return
        throw Exception(
            "This max Liquid swap review is stale. Current max deposit is $currentMaxAmount sats at the selected fee rate. Review again.",
        )
    }

    private suspend fun startSwapMonitor(pendingSwap: PendingSwapSession) {
        stopSwapMonitorAndJoin(pendingSwap.swapId)
        val job =
            launchLiquidJob monitor@{
                when (pendingSwap.service) {
                    SwapService.SIDESWAP -> monitorSideSwap(pendingSwap)
                }
            }
        synchronized(swapMonitorJobs) {
            swapMonitorJobs[pendingSwap.swapId] = job
        }
        job.invokeOnCompletion {
            synchronized(swapMonitorJobs) {
                if (swapMonitorJobs[pendingSwap.swapId] === job) {
                    swapMonitorJobs.remove(pendingSwap.swapId)
                }
            }
        }
    }

    private suspend fun monitorSideSwap(pendingSwap: PendingSwapSession) {
        var active = pendingSwap
        val isPegIn = active.direction == SwapDirection.BTC_TO_LBTC
        while (true) {
            try {
                val status = repository.sideSwapClient.getPegStatus(active.swapId, isPegIn)
                val completedTx =
                    status.transactions.firstOrNull {
                        it.txState.equals("Done", ignoreCase = true)
                    }
                if (completedTx != null) {
                    val settlementTxid = completedTx.payoutTxid?.takeIf { it.isNotBlank() }
                    applySwapTransactionLabels(active.copy(settlementTxid = settlementTxid))
                    removeTrackedPendingSwap(active.swapId)
                    if (settlementTxid != null) {
                        if (active.direction == SwapDirection.BTC_TO_LBTC) {
                            repository.saveLiquidTransactionSource(
                                txid = settlementTxid,
                                source = LiquidTxSource.CHAIN_SWAP,
                            )
                            saveChainSwapLiquidTxDetails(
                                txid = settlementTxid,
                                pendingSwap = active,
                                role = LiquidSwapTxRole.SETTLEMENT,
                            )
                        } else {
                            saveChainSwapBitcoinTxDetails(
                                txid = settlementTxid,
                                pendingSwap = active,
                                role = LiquidSwapTxRole.SETTLEMENT,
                            )
                        }
                    }
                    _events.emit(
                        LiquidEvent.SwapCompleted(
                            swapId = active.swapId,
                            settlementTxid = settlementTxid,
                            fundingTxid = active.fundingTxid,
                        ),
                    )
                    runCatching { repository.sync() }
                    return
                }

                val failedTx =
                    status.transactions.lastOrNull {
                        it.txState.equals("Failed", ignoreCase = true) ||
                            it.status.contains("failed", ignoreCase = true)
                    }
                if (failedTx != null) {
                    removeTrackedPendingSwap(active.swapId)
                    _events.emit(
                        LiquidEvent.Error(
                            failedTx.status.ifBlank {
                                "SideSwap swap failed. Keep the order details for support or refund tracking."
                            },
                        ),
                    )
                    return
                }

                val latest = status.transactions.lastOrNull()
                val refreshed =
                    active.copy(
                        depositAddress = status.addr.takeIf { it.isNotBlank() } ?: active.depositAddress,
                        receiveAddress = status.addrRecv.takeIf { it.isNotBlank() } ?: active.receiveAddress,
                    )
                val nextPhase = if (active.phase == PendingSwapPhase.FUNDING) PendingSwapPhase.IN_PROGRESS else active.phase
                val nextStatus = latest?.status?.takeIf { it.isNotBlank() } ?: pendingSwapStatus(refreshed.copy(phase = nextPhase))
                active = setSwapInProgress(refreshed, nextStatus, phase = nextPhase)
                delay(5_000.milliseconds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("Failed to monitor SideSwap swap", e)
                val retryStatus = if (active.phase == PendingSwapPhase.FUNDING || active.fundingTxid != null) {
                    "Funding may already be onchain. Monitoring interrupted; retrying..."
                } else {
                    "Waiting for SideSwap status update..."
                }
                active = setSwapInProgress(active, retryStatus, phase = active.phase)
                delay(5_000.milliseconds)
            }
        }
    }

    fun resetSwapState() {
        _swapState.value = SwapState.Idle
    }

    fun resetSendState() {
        cancelActiveSendPreview()
        _sendState.value = LiquidSendState.Idle
    }

    fun setPreSelectedLiquidUtxo(utxo: UtxoInfo) {
        _preSelectedLiquidUtxo.value = utxo
    }

    fun clearPreSelectedLiquidUtxo() {
        _preSelectedLiquidUtxo.value = null
    }

    fun updateSendDraft(draft: SendScreenDraft) {
        _sendDraft.value = draft
    }

    fun clearSendDraft() {
        _sendDraft.value = emptySendDraft()
    }

    fun discardPreparedSwapReview() {
        val pendingSwap = getPreparedSwap()
        if (pendingSwap?.phase == PendingSwapPhase.REVIEW) {
            _swapState.value = SwapState.PreparingReview
            launchLiquidJob {
                reviewPreparationMutex.withLock {
                    try {
                        clearPreparedSwap()
                    } catch (e: Exception) {
                        logError("Failed to discard prepared swap ${pendingSwap.swapId}", e)
                    }
                }
                _swapState.value = SwapState.Idle
            }
            return
        }
        if (_swapState.value is SwapState.ReviewReady) {
            _swapState.value = SwapState.Idle
        }
    }

    /** Permanently dismiss a failed swap, clearing all persisted data. */
    fun dismissFailedSwap() {
        clearPreparedSwap()
        _swapState.value = SwapState.Idle
    }

    private fun logError(message: String, error: Exception) {
        SecureLog.e(TAG, message, error)
    }

    private fun logWarn(message: String, error: Exception) {
        SecureLog.w(TAG, message, error)
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    private fun liquidString(resId: Int, vararg formatArgs: Any): String {
        val ctx = AppLocale.createLocalizedContext(appContext, secureStorage.getAppLocale())
        return if (formatArgs.isEmpty()) {
            ctx.getString(resId)
        } else {
            ctx.getString(resId, *formatArgs)
        }
    }

    private fun safeLiquidErrorMessage(error: Throwable?, fallback: String): String {
        if (error?.isTransactionInsufficientFundsError() == true) {
            return AppLocale.createLocalizedContext(appContext, secureStorage.getAppLocale())
                .getString(R.string.loc_534e1eb2)
        }
        val message = error?.message.orEmpty()
        // Connect failures from the repository already carry the stable status
        // framing plus the proxy's transport detail. Keep them intact instead of
        // collapsing to "Network error".
        if (ServerConnectError.detailOf(message) != null) return message
        return when {
            message.contains("dust", ignoreCase = true) -> "Amount below dust limit"
            message.contains("timed out", ignoreCase = true) ||
                message.contains("timeout", ignoreCase = true) -> "Connection timed out"
            message.contains("network", ignoreCase = true) ||
                message.contains("connection", ignoreCase = true) ||
                message.contains("socket", ignoreCase = true) -> "Network error"
            message.contains("invalid address", ignoreCase = true) -> "Invalid address"
            message.contains("exceeds maximal", ignoreCase = true) ||
                message.contains("minimum", ignoreCase = true) -> "Amount outside supported limits"
            // Prefer already-normalized user-facing messages.
            message.isNotBlank() &&
                !message.contains("Exception", ignoreCase = false) &&
                !message.contains("\n") &&
                message.length <= 220 -> message
            else -> fallback
        }
    }



    private fun emptySendDraft(): SendScreenDraft = SendScreenDraft(feeRate = MIN_LIQUID_SEND_FEE_RATE)
}

/** One-shot events from LiquidViewModel */
sealed class LiquidEvent {
    data class TransactionSent(val txid: String) : LiquidEvent()
    data class SwapCompleted(
        val swapId: String,
        val settlementTxid: String? = null,
        val fundingTxid: String? = null,
    ) : LiquidEvent()
    data object PsetCreated : LiquidEvent()
    data class Error(val message: String) : LiquidEvent()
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
