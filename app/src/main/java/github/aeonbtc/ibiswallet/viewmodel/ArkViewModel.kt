package github.aeonbtc.ibiswallet.viewmodel

import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.ArkAutoDbBackupInfo
import github.aeonbtc.ibiswallet.data.model.ArkEvent
import github.aeonbtc.ibiswallet.data.model.ArkReceiveKind
import github.aeonbtc.ibiswallet.data.model.ArkTransferState
import github.aeonbtc.ibiswallet.data.model.Layer2Provider
import android.os.SystemClock
import github.aeonbtc.ibiswallet.data.repository.ArkConnectionPolicy
import github.aeonbtc.ibiswallet.data.repository.ArkRepository
import github.aeonbtc.ibiswallet.data.repository.ArkUnilateralExitPolicy
import github.aeonbtc.ibiswallet.service.ConnectivityKeepAlivePolicy
import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.tor.TorState
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.util.Bip329LabelNetwork
import github.aeonbtc.ibiswallet.util.Bip329LabelScope
import github.aeonbtc.ibiswallet.util.Bip329Labels
import github.aeonbtc.ibiswallet.util.SecureLog
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class ArkViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = getApplication<Application>()
    private val secureStorage = SecureStorage.getInstance(application)
    private val repository = ArkRepository(application, secureStorage)
    private val torManager = TorManager.getInstance(application)

    /** Shared singleton Tor state - drives the Settings onion indicator. */
    val torState: StateFlow<TorState> = torManager.torState

    val arkState = repository.arkState
    val sendState = repository.sendState
    val receiveState = repository.receiveState
    val transferState = repository.transferState
    val lifecycleState = repository.lifecycleState
    val mailboxRescanBlocked = repository.mailboxRescanBlocked
    val lastMailboxRescan = repository.lastMailboxRescan
    val emergencyExitFeeQuote = repository.emergencyExitFeeQuote
    val remainingExitTransactions = repository.remainingExitTransactions
    val presignedExitPlan = repository.presignedExitPlan
    val events = repository.events
    val arkMovementLabels = repository.arkMovementLabels
    val arkAddressLabels = repository.arkAddressLabels
    val loadedWalletId = repository.loadedWalletId
    val isArkConnected = repository.isConnected
    val isArkConnecting = repository.isConnecting

    private val _isArkLayer2Enabled = MutableStateFlow(secureStorage.isArkLayer2Enabled())
    val isArkLayer2Enabled: StateFlow<Boolean> = _isArkLayer2Enabled.asStateFlow()

    private val _autoDelegatedRefreshEnabled =
        MutableStateFlow(secureStorage.isArkAutoDelegatedRefreshEnabled())
    val autoDelegatedRefreshEnabled: StateFlow<Boolean> = _autoDelegatedRefreshEnabled.asStateFlow()

    private val _autoBoardEnabled =
        MutableStateFlow(secureStorage.isArkAutoBoardEnabled())
    val autoBoardEnabled: StateFlow<Boolean> = _autoBoardEnabled.asStateFlow()

    private val _autoDbBackupEnabled =
        MutableStateFlow(secureStorage.isArkAutoDbBackupEnabled())
    val autoDbBackupEnabled: StateFlow<Boolean> = _autoDbBackupEnabled.asStateFlow()

    private val _autoDbBackupFolderUri =
        MutableStateFlow(secureStorage.getArkAutoDbBackupFolderUri())
    val autoDbBackupFolderUri: StateFlow<String?> = _autoDbBackupFolderUri.asStateFlow()

    private val _autoDbBackupLastMs =
        MutableStateFlow(
            // Seed from the persisted value so the first composition after a cold
            // start (e.g. an APK update) already knows the last successful backup
            // instead of rendering "no backup" until the SAF scan finishes.
            secureStorage.getActiveWalletId()
                ?.let { secureStorage.getArkAutoDbBackupLastMs(it) }
                ?.coerceAtLeast(0L)
                ?: 0L,
        )
    val autoDbBackupLastMs: StateFlow<Long> = _autoDbBackupLastMs.asStateFlow()

    private val _latestAutoDbBackup = MutableStateFlow<ArkAutoDbBackupInfo?>(null)
    val latestAutoDbBackup: StateFlow<ArkAutoDbBackupInfo?> = _latestAutoDbBackup.asStateFlow()

    /** True while the external-folder snapshot scan is running (SAF can stall). */
    private val _autoDbBackupLoading = MutableStateFlow(false)
    val autoDbBackupLoading: StateFlow<Boolean> = _autoDbBackupLoading.asStateFlow()

    private var autoDbBackupMetaJob: Job? = null

    /** Bumps when backup protection state may have changed (export / folder / toggle). */
    private val _dbBackupProtectionRevision = MutableStateFlow(0L)
    val dbBackupProtectionRevision: StateFlow<Long> = _dbBackupProtectionRevision.asStateFlow()

    /**
     * Process-lifetime only - wallet IDs for which the Ark DB backup popup was dismissed.
     * Cleared on process death so the alert can show again on next app launch.
     */
    private val _backupAlertDismissedWalletIds = MutableStateFlow<Set<String>>(emptySet())
    val backupAlertDismissedWalletIds: StateFlow<Set<String>> =
        _backupAlertDismissedWalletIds.asStateFlow()

    /**
     * Process-lifetime only - per-wallet epoch-ms until which the VTXO refresh
     * popup stays snoozed. Unlike backup dismiss (gone for the session), a due
     * refresh re-nags after the snooze lapses so expiry can't be slept through.
     */
    private val _refreshAlertSnoozeUntilMs = MutableStateFlow<Map<String, Long>>(emptyMap())
    val refreshAlertSnoozeUntilMs: StateFlow<Map<String, Long>> =
        _refreshAlertSnoozeUntilMs.asStateFlow()

    private val _sendDraft = MutableStateFlow(SendScreenDraft())
    val sendDraft: StateFlow<SendScreenDraft> = _sendDraft.asStateFlow()

    private val _arkEnabledWallets = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val arkEnabledWallets: StateFlow<Map<String, Boolean>> = _arkEnabledWallets

    private val _arkEsploraAddress = MutableStateFlow(secureStorage.getArkEsploraAddress())
    val arkEsploraAddress: StateFlow<String> = _arkEsploraAddress.asStateFlow()

    private val _arkExplorer = MutableStateFlow(secureStorage.getArkExplorer())
    val arkExplorer: StateFlow<String> = _arkExplorer.asStateFlow()

    private val _arkExplorerUrl = MutableStateFlow(secureStorage.getArkExplorerUrl())
    val arkExplorerUrl: StateFlow<String> = _arkExplorerUrl.asStateFlow()

    private val _isRecoveringOnchain = MutableStateFlow(false)
    val isRecoveringOnchain: StateFlow<Boolean> = _isRecoveringOnchain.asStateFlow()

    /** Manual export / import / auto-backup restore in flight (UI busy indicator). */
    private val _dbTransferInProgress = MutableStateFlow<ArkDbTransferProgress?>(null)
    val dbTransferInProgress: StateFlow<ArkDbTransferProgress?> = _dbTransferInProgress.asStateFlow()

    private var walletLifecycleJob: Job? = null
    private var pendingWalletLoadId: String? = null
    private var heartbeatJob: Job? = null
    private var maintenanceJob: Job? = null
    /** Tracked preview job; dismissing Preparing must really cancel it. */
    private var prepareJob: Job? = null
    /** Monotonic ms of the last silent auto-reconnect (cooldown in [ArkConnectionPolicy]). */
    private var lastAutoReconnectElapsedMs: Long = 0L
    private var isAppInBackground = false

    private val lifecycleCoordinator =
        AppLifecycleCoordinator(
            scope = viewModelScope,
            onBackgrounded = {
                isAppInBackground = true
                ConnectivityKeepAlivePolicy.updateAppForegroundState(
                    context = appContext,
                    isInForeground = false,
                )
                if (!isBackgroundKeepAliveActive()) {
                    stopHeartbeat()
                }
                loadedWalletId.value != null && isArkConnected.value
            },
            onForegrounded = { wasConnectedBeforeBackground, _ ->
                isAppInBackground = false
                ConnectivityKeepAlivePolicy.updateAppForegroundState(
                    context = appContext,
                    isInForeground = true,
                )
                if (
                    loadedWalletId.value != null &&
                    isArkLayer2Enabled.value
                ) {
                    startMaintenanceLoop()
                    if (isArkConnected.value) {
                        startHeartbeat()
                        // Full validate, not bare maintenance - hydrate exercises the
                        // transport and the failure streak flips a dead session so
                        // the auto-reconnect below can reload it.
                        validateSession()
                    } else {
                        loadedWalletId.value?.let { loadArkWallet(it) }
                    }
                }
            },
        )

    init {
        viewModelScope.launch {
            combine(loadedWalletId, _isArkLayer2Enabled) { walletId, enabled ->
                walletId != null && enabled
            }
                .distinctUntilChanged()
                .collect { keepAliveConnected ->
                    syncForegroundConnectivityPolicy()
                    if (keepAliveConnected) {
                        startHeartbeat()
                        startMaintenanceLoop()
                    } else {
                        stopHeartbeat()
                        stopMaintenanceLoop()
                    }
                }
        }
        // Silent reconnect - the repository flips connected=false after sustained
        // transport failure. Reload once per episode (cooldown-guarded) instead of
        // leaving the session wedged until the next manual refresh.
        viewModelScope.launch {
            isArkConnected.collect { connected ->
                if (connected) return@collect
                val id = loadedWalletId.value ?: pendingWalletLoadId ?: return@collect
                val elapsed = SystemClock.elapsedRealtime() - lastAutoReconnectElapsedMs
                if (
                    ArkConnectionPolicy.shouldAutoReconnect(
                        connected = false,
                        connecting = isArkConnecting.value,
                        walletPresent = true,
                        arkEnabled = isArkLayer2Enabled.value,
                        foregrounded = !isAppInBackground,
                        cooldownElapsedMs = elapsed,
                    )
                ) {
                    lastAutoReconnectElapsedMs = SystemClock.elapsedRealtime()
                    SecureLog.w(TAG, "Ark auto-reconnect after transport failure")
                    loadArkWallet(id)
                }
            }
        }
        viewModelScope.launch {
            loadedWalletId.collect { id ->
                refreshAutoDbBackupMeta(id)
            }
        }
        viewModelScope.launch {
            events.collect { event ->
                when (event) {
                    is ArkEvent.ArkDbAutoBackedUp -> {
                        _latestAutoDbBackup.value = event.info
                        _autoDbBackupLastMs.value = event.info.timestampMs
                        bumpDbBackupProtectionRevision()
                    }
                    is ArkEvent.ArkDbExported -> bumpDbBackupProtectionRevision()
                    else -> Unit
                }
            }
        }
    }

    private fun bumpDbBackupProtectionRevision() {
        _dbBackupProtectionRevision.value = _dbBackupProtectionRevision.value + 1L
    }

    fun isDbBackupProtected(walletId: String?): Boolean {
        if (walletId.isNullOrBlank()) return false
        return secureStorage.isArkDbBackupProtected(walletId)
    }

    /** True when the backup-required popup was dismissed this process for [walletId]. */
    fun isBackupAlertDismissed(walletId: String?): Boolean {
        if (walletId.isNullOrBlank()) return false
        return walletId in _backupAlertDismissedWalletIds.value
    }

    fun dismissBackupAlert(walletId: String?) {
        if (walletId.isNullOrBlank()) return
        _backupAlertDismissedWalletIds.value = _backupAlertDismissedWalletIds.value + walletId
    }

    /** True when the refresh popup was snoozed for [walletId] and it hasn't lapsed. */
    fun isRefreshAlertSnoozed(walletId: String?): Boolean {
        if (walletId.isNullOrBlank()) return false
        return (_refreshAlertSnoozeUntilMs.value[walletId] ?: 0L) > System.currentTimeMillis()
    }

    /** Snooze the VTXO refresh popup for [walletId] (default 30 minutes). */
    fun snoozeRefreshAlert(walletId: String?, durationMs: Long = 30L * 60L * 1000L) {
        if (walletId.isNullOrBlank()) return
        _refreshAlertSnoozeUntilMs.value =
            _refreshAlertSnoozeUntilMs.value + (walletId to System.currentTimeMillis() + durationMs)
    }

    private fun refreshAutoDbBackupMeta(walletId: String?) {
        autoDbBackupMetaJob?.cancel()
        if (walletId.isNullOrBlank()) {
            // Cold start / wallet switch: the Ark session may not be loaded yet, but
            // the active wallet's last successful backup timestamp is already on
            // disk. Resolve the active wallet right away instead of zeroing the
            // metadata - this ran as a reset on every launch, so the backup-required
            // popup fired before the real metadata arrived (visible after an update).
            val activeWalletId = secureStorage.getActiveWalletId()
            if (!activeWalletId.isNullOrBlank()) {
                refreshAutoDbBackupMeta(activeWalletId)
                return
            }
            _autoDbBackupLastMs.value = 0L
            _latestAutoDbBackup.value = null
            _autoDbBackupLoading.value = false
            return
        }
        // Cheap persisted value first - the SAF scan below can take a moment.
        _autoDbBackupLastMs.value = secureStorage.getArkAutoDbBackupLastMs(walletId)
        // SAF folder scan blocks - run off Main and paint a spinner meanwhile.
        // Stale results are dropped - only the currently visible wallet paints.
        _autoDbBackupLoading.value = true
        autoDbBackupMetaJob =
            viewModelScope.launch(Dispatchers.IO) {
                val info = runCatching { repository.getLatestAutoDbBackupInfo(walletId) }.getOrNull()
                val stored = secureStorage.getArkAutoDbBackupLastMs(walletId)
                if (loadedWalletId.value != walletId && secureStorage.getActiveWalletId() != walletId) {
                    return@launch
                }
                _latestAutoDbBackup.value = info
                _autoDbBackupLastMs.value = maxOf(info?.timestampMs ?: 0L, stored)
                _autoDbBackupLoading.value = false
            }
    }

    private fun isBackgroundKeepAliveActive(): Boolean =
        ConnectivityKeepAlivePolicy.isForegroundConnectivityEnabled()

    private fun syncForegroundConnectivityPolicy() {
        ConnectivityKeepAlivePolicy.updateForegroundConnectivityEnabled(
            context = appContext,
            enabled = secureStorage.isForegroundConnectivityEnabled(),
        )
        ConnectivityKeepAlivePolicy.updateArkState(
            context = appContext,
            connected = isArkConnected.value && isArkLayer2Enabled.value,
            usesTor = arkEsploraUsesTor(),
        )
    }

    private fun arkEsploraUsesTor(): Boolean {
        val url = _arkEsploraAddress.value.trim()
        if (url.isBlank()) return false
        return runCatching {
            java.net.URI(url).host?.endsWith(".onion", ignoreCase = true) == true
        }.getOrDefault(false)
    }

    /** True when the configured Ark Esplora needs Tor (.onion). */
    fun isArkEsploraOnion(): Boolean = arkEsploraUsesTor()

    /**
     * Start Tor up front when the configured Esplora is .onion - mirroring
     * `WalletViewModel.ensureTorReadyForBitcoin`. Tor used to start only deep
     * inside `ArkRepository.resolveBarkEsploraEndpoint`, so picking onion in
     * Settings with no wallet loaded (or any early load return) never started
     * Tor at all and the "will start automatically" hint was a lie.
     * @return false when Tor failed to bootstrap (caller must abort the load).
     */
    private suspend fun ensureTorReadyForArk(): Boolean {
        if (!arkEsploraUsesTor()) return true
        if (torManager.isReady()) return true
        torManager.start()
        if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
            val msg =
                if (torState.value.status == TorStatus.ERROR) {
                    "Tor failed to start - ${torState.value.statusMessage}"
                } else {
                    appContext.getString(R.string.ark_error_tor_bootstrap_timeout)
                }
            SecureLog.w(TAG, "Ark Tor bootstrap failed - $msg")
            val failedId = loadedWalletId.value ?: pendingWalletLoadId
            if (!failedId.isNullOrBlank()) {
                repository.markLoadFailed(walletId = failedId, message = msg)
            }
            return false
        }
        delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
        return true
    }

    private fun startHeartbeat() {
        // Full ASP hydrate is pull-to-refresh / maintenance only.
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun startMaintenanceLoop() {
        if (maintenanceJob?.isActive == true) return
        maintenanceJob?.cancel()
        maintenanceJob =
            viewModelScope.launch {
                while (true) {
                    delay(MAINTENANCE_INTERVAL_MS.milliseconds)
                    if (loadedWalletId.value == null) break
                    if (isAppInBackground && !isBackgroundKeepAliveActive()) break
                    runCatching { repository.maintenance() }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            SecureLog.w(TAG, "Ark maintenance tick failed")
                        }
                }
            }
    }

    private fun stopMaintenanceLoop() {
        maintenanceJob?.cancel()
        maintenanceJob = null
    }

    /** Foreground return re-validates the transport with a full refresh probe.
     * Hydrate alone can mask reconnectServer degradation (sync success heals the
     * pill), so when the pill already flipped to disconnected, reload instead
     * of re-hydrating a dead session. Expiry-critical VTXOs cannot wait for the
     * 3-strike background window. */
    fun validateSession() {
        viewModelScope.launch(Dispatchers.IO) {
            val walletId = loadedWalletId.value ?: arkState.value.walletId
            runCatching { repository.refreshState() }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                }
            // Full probe done - if transport flipped to disconnected, reload now
            // (foreground, user-visible) instead of waiting for maintenance ticks.
            if (!isArkConnected.value && !walletId.isNullOrBlank() &&
                walletId == secureStorage.getActiveWalletId()
            ) {
                loadArkWallet(walletId)
            }
        }
    }

    fun loadArkWallet(walletId: String) {
        // Only the selected (active) wallet may hold a native Bark session. Refuse loads for
        // background wallets (e.g. list-wide full sync) and kill a stale session of the
        // requested id instead of leaving it alive.
        if (walletId != secureStorage.getActiveWalletId()) {
            if (loadedWalletId.value == walletId || pendingWalletLoadId == walletId) {
                unloadArkWallet()
            }
            return
        }
        if (pendingWalletLoadId == walletId && walletLifecycleJob?.isActive == true) {
            return
        }
        // Already live for this wallet - avoid disconnect/reconnect churn.
        if (
            pendingWalletLoadId == null &&
            loadedWalletId.value == walletId &&
            isArkConnected.value &&
            walletLifecycleJob?.isActive != true
        ) {
            return
        }
        val visibleWalletId = pendingWalletLoadId ?: loadedWalletId.value ?: arkState.value.walletId
        if (visibleWalletId != walletId) {
            // Immediate retarget - never leave previous wallet balances on screen.
            repository.beginConnecting(walletId)
            resetArkUiState()
        }
        val previous = walletLifecycleJob
        val previousWalletId = pendingWalletLoadId ?: loadedWalletId.value
        pendingWalletLoadId = walletId
        walletLifecycleJob =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    previous?.cancelAndJoinForWalletSwitch(previousWalletId, walletId)
                    if (pendingWalletLoadId != walletId) {
                        // Stale job after switch - do not load a superseded walletId.
                        return@launch
                    }
                    // Onion Esplora needs Tor before Bark can dial it - start here
                    // (not deep in the repo open path) so an early load return or a
                    // fresh Settings pick still bootstraps Tor visibly.
                    if (!ensureTorReadyForArk()) {
                        if (pendingWalletLoadId == walletId) pendingWalletLoadId = null
                        return@launch
                    }
                    if (pendingWalletLoadId != walletId) {
                        return@launch
                    }
                    runCatching { repository.loadWallet(walletId) }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            if (pendingWalletLoadId == walletId) {
                                repository.markLoadFailed(
                                    walletId = walletId,
                                    message = error.message?.takeIf { it.isNotBlank() } ?: appContext.getString(R.string.ark_error_load_failed),
                                )
                            }
                        }
                } finally {
                    if (walletLifecycleJob === coroutineContext[Job]) {
                        if (pendingWalletLoadId == walletId) pendingWalletLoadId = null
                        walletLifecycleJob = null
                    }
                }
            }
    }

    fun unloadArkWallet() {
        val previous = walletLifecycleJob
        pendingWalletLoadId = null
        repository.clearWalletDisplayState()
        resetArkUiState()
        walletLifecycleJob =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    previous?.cancelAndJoinWithinSwitchTimeout()
                    // unload keeps SecureStorage snapshot on Balance (offline paint).
                    repository.unloadWallet()
                } finally {
                    if (walletLifecycleJob?.isActive != true) walletLifecycleJob = null
                }
            }
    }

    /** Blocks until Bark handles are released so full backup can zip a consistent DB. */
    suspend fun unloadArkWalletAndAwait() {
        val previous = walletLifecycleJob
        walletLifecycleJob = null
        pendingWalletLoadId = null
        repository.clearWalletDisplayState()
        resetArkUiState()
        withContext(Dispatchers.IO) {
            previous?.cancelAndJoinWithinSwitchTimeout()
            // unload keeps SecureStorage snapshot on Balance (offline paint).
            repository.unloadWallet()
        }
    }

    /**
     * Rebuild the off-chain Bark session (seed-mailbox recovery) while keeping
     * the on-chain BDK DB and app-side history. Mirrors an uninstall/reimport
     * without wiping the wallet.
     */
    fun rebuildOffChainSession(walletId: String) {
        if (walletId != secureStorage.getActiveWalletId()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                unloadArkWalletAndAwait()
                repository.rebuildOffChainSession(walletId)
                withContext(Dispatchers.Main.immediate) { loadArkWallet(walletId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                repository.markLoadFailed(
                    walletId = walletId,
                    message =
                        e.message?.takeIf { it.isNotBlank() }
                            ?: appContext.getString(R.string.ark_error_load_failed),
                )
                // The unload already succeeded - reattach so a refused rebuild
                // (pending exit / busy native call) does not leave Ark offline.
                withContext(Dispatchers.Main.immediate) { loadArkWallet(walletId) }
            }
        }
    }

    suspend fun deleteWalletData(walletId: String) {
        repository.deleteWalletData(walletId)
        _arkEnabledWallets.value =
            _arkEnabledWallets.value.toMutableMap().apply { remove(walletId) }
    }

    suspend fun prepareForFullWipe() {
        walletLifecycleJob?.cancel()
        walletLifecycleJob = null
        pendingWalletLoadId = null
        // Repository bounds the mutex wait and force-deletes files on timeout.
        repository.prepareForFullWipe()
    }

    /** Ark fund-risk snapshot for wallet-delete confirmation UI. */
    fun assessDeleteRisk(walletId: String): ArkRepository.ArkDeleteRisk =
        repository.assessDeleteRisk(walletId)

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            // Opt-in auto-board only (default off).
            if (secureStorage.isArkAutoBoardEnabled()) {
                repository.scheduleDeferredBoardAttempts()
            }
            val walletId = loadedWalletId.value ?: arkState.value.walletId
            if (!isArkConnected.value && !walletId.isNullOrBlank()) {
                loadArkWallet(walletId)
                return@launch
            }
            runCatching { repository.refreshState(maxWaitMs = ARK_REFRESH_WAIT_MS) }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    repository.emitArkEvent(
                        ArkEvent.RefreshFailed(
                            message =
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: appContext.getString(R.string.ark_error_session_busy),
                            automatic = false,
                        ),
                    )
                }
        }
    }

    /** Wallet Management full sync, including Bark's seed-mailbox recovery report. */
    fun fullSyncMailboxRecovery(
        walletId: String,
        forceMailbox: Boolean = false,
    ) {
        // Same active-wallet invariant as loadArkWallet - never pull a background wallet's
        // Bark session in (it would evict the selected wallet). Sync it after selecting it.
        if (walletId != secureStorage.getActiveWalletId()) {
            if (loadedWalletId.value == walletId || pendingWalletLoadId == walletId) {
                unloadArkWallet()
            }
            return
        }
        val previous = walletLifecycleJob
        val previousWalletId = pendingWalletLoadId ?: loadedWalletId.value
        pendingWalletLoadId = walletId
        // Switching wallets mid-recovery must not keep the prior wallet's draft/send UI.
        if (loadedWalletId.value != null && loadedWalletId.value != walletId) {
            resetArkUiState()
        }
        walletLifecycleJob =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    previous?.cancelAndJoinForWalletSwitch(previousWalletId, walletId)
                    if (forceMailbox) {
                        _dbTransferInProgress.value = ArkDbTransferProgress.RESCANNING
                    }
                    runCatching { repository.loadWallet(walletId, forceMailbox = forceMailbox) }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            // Only mark failed if this load is still the intended one.
                            if (pendingWalletLoadId == walletId) {
                                val message =
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: appContext.getString(R.string.ark_error_load_failed)
                                repository.markLoadFailed(
                                    walletId = walletId,
                                    message = message,
                                )
                                repository.emitArkEvent(
                                    ArkEvent.MailboxRecoveryFailed(
                                        message = message,
                                        supported = true,
                                    ),
                                )
                            }
                            return@launch
                        }
                    if (pendingWalletLoadId != walletId) return@launch
                    runCatching { repository.runMailboxRecoveryFullSync() }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            SecureLog.w(TAG, "Ark mailbox recovery full sync failed - ${error.message}")
                        }
                } finally {
                    if (walletLifecycleJob === coroutineContext[Job]) {
                        if (pendingWalletLoadId == walletId) pendingWalletLoadId = null
                        walletLifecycleJob = null
                    }
                    if (forceMailbox &&
                        _dbTransferInProgress.value == ArkDbTransferProgress.RESCANNING
                    ) {
                        _dbTransferInProgress.value = null
                    }
                }
            }
    }

    /**
     * Manual Rescan button - non-destructive sidecar merge into the live
     * session (never wipes). Safe to run mid-round; blocked-round and
     * limbo outputs are picked up here automatically once the ASP announces
     * them (Bark delegated-refresh recovery).
     */
    fun rescanMailbox(walletId: String) {
        if (walletId != secureStorage.getActiveWalletId()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (_dbTransferInProgress.value != null) return@launch
                _dbTransferInProgress.value = ArkDbTransferProgress.RESCANNING
                runCatching { repository.sidecarMailboxRescan(walletId) }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        SecureLog.w(TAG, "Ark sidecar rescan failed - ${error.message}")
                    }
            } finally {
                if (_dbTransferInProgress.value == ArkDbTransferProgress.RESCANNING) {
                    _dbTransferInProgress.value = null
                }
            }
        }
    }

    fun receive(
        kind: ArkReceiveKind,
        amountSats: Long? = null,
        description: String? = null,
        forceNew: Boolean = false,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.receive(kind, amountSats, description, forceNew)
        }
    }

    /** Instant Receive paint from prefs before Bark finishes opening. */
    fun primeReceiveFromCache(walletId: String?) {
        repository.primeReceiveFromCache(walletId)
    }

    /** Instant paint for a specific Receive tab (Ark / BTC) from prefs. */
    fun primeReceiveKindFromCache(
        walletId: String?,
        kind: ArkReceiveKind,
    ) {
        repository.primeReceiveKindFromCache(walletId, kind)
    }

    fun prepareSend(
        destination: String,
        amountSats: Long?,
        useAllFunds: Boolean = false,
        label: String? = null,
    ) {
        prepareJob?.cancel()
        prepareJob =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    awaitArkSessionForSend()
                    repository.prepareSend(destination, amountSats, useAllFunds, label)
                } finally {
                    if (prepareJob === coroutineContext[Job]) prepareJob = null
                }
            }
    }

    fun prepareSendMany(
        recipients: List<Pair<String, Long>>,
        label: String? = null,
    ) {
        prepareJob?.cancel()
        prepareJob =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    awaitArkSessionForSend()
                    repository.prepareSendMany(recipients, label)
                } finally {
                    if (prepareJob === coroutineContext[Job]) prepareJob = null
                }
            }
    }

    /** Cancel an in-flight preview; this also releases a session-lock wait. */
    fun cancelPrepareSend() {
        prepareJob?.cancel()
        prepareJob = null
        repository.resetSendState()
    }

    /**
     * A send started while the session is unloaded (for example an Esplora change
     * is re-opening Bark) used to fail immediately with "wallet not loaded". Kick
     * the load and wait for it to attach so the only visible delay is the reconnect.
     * Bounded - a real load failure still surfaces through the repository error.
     */
    private suspend fun awaitArkSessionForSend() {
        if (!isArkLayer2Enabled.value) return
        val active = secureStorage.getActiveWalletId() ?: return
        if (loadedWalletId.value == active) return
        loadArkWallet(active)
        val attached =
            withTimeoutOrNull(ARK_SEND_WAIT_FOR_LOAD_MS.milliseconds) {
                loadedWalletId.first { it == active }
            }
        if (attached == null) {
            SecureLog.w(
                TAG,
                "Ark send waited ${ARK_SEND_WAIT_FOR_LOAD_MS}ms for the session - still unloaded",
            )
        }
    }

    fun sendPrepared() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.sendPrepared()
        }
    }

    fun sendPreparedMany() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.sendPreparedMany()
        }
    }

    fun prepareBoard(amountSats: Long, boardAll: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.prepareBoard(amountSats, boardAll)
        }
    }

    fun markBoardFundingInProgress() {
        repository.markBoardFundingInProgress()
    }

    fun markBoardFundingFailed(message: String) {
        repository.markBoardFundingFailed(message)
    }

    /** L1 funding broadcast finished - complete transfer UI and defer Bark board. */
    fun completeLayer1Funding(fundingTxid: String) {
        repository.completeLayer1Funding(fundingTxid)
    }

    /**
     * Mint a fresh board funding address at confirm time (native protocol session).
     * Null when no live Bark session or the mint failed - caller falls back.
     */
    suspend fun mintBoardFundingAddress(): ArkTransferState.BoardFundingInfo? =
        repository.mintBoardFundingAddress()

    /**
     * Register a signed single-tx board funding PSBT with Bark.
     * Returns the board funding txid, or failure (caller falls back to legacy 2-tx).
     */
    suspend fun boardSingleTxFunding(
        signedPsbtBase64: String,
        funding: ArkTransferState.BoardFundingInfo,
    ): Result<String> = repository.boardSingleTxFunding(signedPsbtBase64, funding)

    /** Single-tx board funding broadcast finished - complete transfer UI, track board. */
    fun completeSingleTxBoard(fundingTxid: String) {
        repository.completeSingleTxBoard(fundingTxid)
    }

    /** Deposit address for legacy-fallback sends. Null when no 2-tx path exists. */
    suspend fun legacyDepositAddressForFallback(): String? = repository.legacyDepositAddressForFallback()

    /** Retry boarding any BTC still on Bark's on-chain deposit wallet (auto-board path). */
    fun retryBoardPendingDeposits() {
        if (secureStorage.isArkAutoBoardEnabled()) {
            repository.scheduleDeferredBoardAttempts()
        }
    }

    fun setArkAutoBoardEnabled(enabled: Boolean) {
        secureStorage.setArkAutoBoardEnabled(enabled)
        _autoBoardEnabled.value = enabled
        if (enabled && isArkConnected.value) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.scheduleDeferredBoardAttempts()
                runCatching { repository.refreshState() }
            }
        }
    }

    fun boardOnchainAll(onResult: (Result<Long>) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.boardOnchainAll()
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun boardOnchainAmount(
        amountSats: Long,
        onResult: (Result<Long>) -> Unit = {},
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.boardOnchainAmount(amountSats)
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    /**
     * Sweep stuck Bark on-chain deposit (below ASP min board) to a Layer 1 Bitcoin address.
     */
    fun recoverOnchainDepositToLayer1(
        destinationAddress: String,
        feeRateSatPerVb: Long = 2L,
        onResult: (Result<String>) -> Unit = {},
    ) {
        if (_isRecoveringOnchain.value) return
        _isRecoveringOnchain.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result =
                    try {
                        repository.recoverOnchainDepositToLayer1(
                            destinationAddress = destinationAddress,
                            feeRateSatPerVb = feeRateSatPerVb,
                        )
                    } catch (err: CancellationException) {
                        throw err
                    } catch (err: Exception) {
                        repository.emitArkEvent(
                            ArkEvent.RecoverFailed(
                                err.message ?: appContext.getString(R.string.ark_error_generic),
                            ),
                        )
                        Result.failure(err)
                    }
                withContext(Dispatchers.Main) {
                    onResult(result)
                }
            } finally {
                _isRecoveringOnchain.value = false
            }
        }
    }

    /**
     * Sweep only the selected confirmed Bark on-chain deposits to a Layer 1 address.
     * Bark has no on-chain coin control, so this sends the selected amount and lets
     * Bark pick the outputs (change returns to the Ark on-chain balance).
     */
    fun recoverSelectedOnchainDeposits(
        vtxoOutpoints: List<String>,
        destinationAddress: String,
        feeRateSatPerVb: Long = 2L,
        onResult: (Result<String>) -> Unit = {},
    ) {
        if (_isRecoveringOnchain.value) return
        _isRecoveringOnchain.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result =
                    try {
                        repository.recoverSelectedOnchainDeposits(
                            vtxoOutpoints = vtxoOutpoints,
                            destinationAddress = destinationAddress,
                            feeRateSatPerVb = feeRateSatPerVb,
                        )
                    } catch (err: CancellationException) {
                        throw err
                    } catch (err: Exception) {
                        repository.emitArkEvent(
                            ArkEvent.RecoverFailed(
                                err.message ?: appContext.getString(R.string.ark_error_generic),
                            ),
                        )
                        Result.failure(err)
                    }
                withContext(Dispatchers.Main) {
                    onResult(result)
                }
            } finally {
                _isRecoveringOnchain.value = false
            }
        }
    }

    fun prepareOffboard(
        destinationAddress: String,
        amountSats: Long?,
        offboardAll: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.prepareOffboard(destinationAddress, amountSats, offboardAll)
        }
    }

    fun executeOffboard(label: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.executeOffboard(label)
        }
    }

    fun prepareRefresh(vtxoIds: List<String> = emptyList()) {
        // Sync paint of RefreshPreview (selected ids) - do not hop to IO first.
        repository.prepareRefresh(vtxoIds)
    }

    /** User recovery - drop refresh reservations Bark proves idle. */
    fun clearStaleRefreshParticipations() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.clearStaleRefreshParticipations() }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                }
        }
    }

    /** User recovery - discard a claim journal that was never accepted and is not on-chain. */
    fun discardPendingClaimIfSafe() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.discardPendingClaimIfSafe() }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                }
        }
    }

    /** Exit review - debounced authoritative Bark exit-cost quote for the selection. */
    fun refreshEmergencyExitFeeQuote(vtxoIds: List<String>) {
        repository.refreshEmergencyExitFeeQuote(vtxoIds)
    }

    /** Exit card - read-only list of the exit txs Bark still needs confirmed. */
    fun loadRemainingExitTransactions(vtxoIds: List<String>) {
        repository.loadRemainingExitTransactions(vtxoIds)
    }

    fun clearRemainingExitTransactions() {
        repository.clearRemainingExitTransactions()
    }

    /**
     * Sign a presigned emergency-exit plan for [vtxoIds] (call behind spend
     * auth). Nothing is broadcast - the plan is exported and executed by hand.
     */
    fun presignUnilateralExit(vtxoIds: List<String>) {
        repository.presignUnilateralExit(vtxoIds)
    }

    fun clearPresignedExitPlan() {
        repository.clearPresignedExitPlan()
    }

    /** Current plan document (for the clipboard); null when nothing is signed. */
    fun presignedExitPlanJson(): String? = repository.presignedExitPlanJson()

    /** Writes the current plan document to a user-picked file. */
    suspend fun exportPresignedExitPlanToUri(uri: Uri) {
        withContext(Dispatchers.IO) {
            val json = repository.presignedExitPlanJson()
                ?: throw IllegalStateException("No presigned exit plan to export")
            appContext.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not write the selected file")
        }
    }

    /** Lifecycle confirm - prefers ASP-delegated (same path as auto opt-in). */
    fun executeRefresh(delegated: Boolean = true, useScheduled: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.executeRefresh(delegated = delegated, useScheduled = useScheduled)
        }
    }

    /**
     * Balance one-tap - ASP-delegated refresh of due VTXOs (shared helper with auto refresh).
     * Non-delegated only as fallback inside the repository if delegated fails.
     */
    fun quickRefreshVtxos() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.quickRefreshVtxos() }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                }
        }
    }

    /** Review dialogs - refresh the live CPFP rate so the fee preview matches spend. */
    fun refreshExitFeeRate() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.refreshExitFeeRate() }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                }
        }
    }

    fun startUnilateralExit(
        vtxoIds: List<String> = emptyList(),
        entireWallet: Boolean = false,
    ) {
        val expectedWalletId = loadedWalletId.value
        viewModelScope.launch(Dispatchers.IO) {
            repository.startUnilateralExit(
                vtxoIds = vtxoIds, entireWallet = entireWallet, expectedWalletId = expectedWalletId,
            )
        }
    }

    fun progressUnilateralExits(
        feeRateSatPerVb: Long = ArkUnilateralExitPolicy.DEFAULT_EXIT_FEE_RATE_SAT_VB,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.progressUnilateralExits(feeRateSatPerVb)
        }
    }

    fun cancelUnilateralExits(vtxoIds: List<String> = emptyList()) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.cancelUnilateralExits(vtxoIds)
        }
    }

    fun prepareClaimExits(
        destinationAddress: String,
        vtxoIds: List<String> = emptyList(),
        feeRateSatPerVb: Long? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.prepareClaimExits(
                destinationAddress = destinationAddress,
                vtxoIds = vtxoIds,
                feeRateSatPerVb = feeRateSatPerVb,
            )
        }
    }

    fun executeClaimExits(expectedPsbtBase64: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.executeClaimExits(expectedPsbtBase64 = expectedPsbtBase64)
        }
    }

    fun resetSendState() {
        repository.resetSendState()
    }

    fun resetReceiveState() {
        repository.resetReceiveState()
    }

    fun resetTransferState() {
        repository.resetTransferState()
    }

    fun resetLifecycleState() {
        repository.resetLifecycleState()
    }

    /** Export live Bark session zip to external [uri] (only durable offline copy path). */
    fun exportArkDbToUri(uri: Uri) {
        if (_dbTransferInProgress.value != null) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = loadedWalletId.value ?: secureStorage.getActiveWalletId()
            if (id.isNullOrBlank()) {
                repository.emitArkEvent(
                    ArkEvent.ArkDbTransferFailed(appContext.getString(R.string.ark_error_wallet_not_loaded)),
                )
                return@launch
            }
            _dbTransferInProgress.value = ArkDbTransferProgress.EXPORTING
            try {
                // Zip while loaded - session dir is deleted on unload.
                val bytes = repository.exportWalletDataZipBytes(id)
                    ?: throw Exception(appContext.getString(R.string.ark_db_export_empty))
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw Exception(appContext.getString(R.string.ark_db_export_failed))
                secureStorage.setArkManualDbBackupLastMs(id)
                repository.emitArkEvent(ArkEvent.ArkDbExported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SecureLog.w(TAG, "Ark DB export failed - ${e.message}")
                repository.emitArkEvent(
                    ArkEvent.ArkDbTransferFailed(
                        e.message?.takeIf { it.isNotBlank() }
                            ?: appContext.getString(R.string.ark_db_export_failed),
                    ),
                )
            } finally {
                _dbTransferInProgress.value = null
            }
        }
    }

    /** Import Bark DB zip from [uri] into the active wallet, then reload Ark. */
    fun importArkDbFromUri(uri: Uri) {
        if (_dbTransferInProgress.value != null) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = loadedWalletId.value ?: secureStorage.getActiveWalletId()
            if (id.isNullOrBlank()) {
                repository.emitArkEvent(
                    ArkEvent.ArkDbTransferFailed(appContext.getString(R.string.ark_error_wallet_not_loaded)),
                )
                return@launch
            }
            _dbTransferInProgress.value = ArkDbTransferProgress.IMPORTING
            try {
                val previous = walletLifecycleJob
                pendingWalletLoadId = null
                previous?.cancelAndJoinWithinSwitchTimeout()
                walletLifecycleJob = null
                val bytes =
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        github.aeonbtc.ibiswallet.util.ArkWalletDataPack.readBounded(input)
                    } ?: throw Exception(appContext.getString(R.string.ark_db_import_failed))
                if (bytes.isEmpty()) {
                    throw Exception(appContext.getString(R.string.ark_db_import_empty))
                }
                repository.importWalletDataZipBytes(id, bytes)
                // File install is done - clear spinner before Bark reopen/ASP sync.
                _dbTransferInProgress.value = null
                repository.emitArkEvent(ArkEvent.ArkDbImported)
                loadArkWallet(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SecureLog.w(TAG, "Ark DB import failed - ${e.message}")
                repository.emitArkEvent(
                    ArkEvent.ArkDbTransferFailed(
                        e.message?.takeIf { it.isNotBlank() }
                            ?: appContext.getString(R.string.ark_db_import_failed),
                    ),
                )
            } finally {
                _dbTransferInProgress.value = null
            }
        }
    }

    fun setSendDraft(draft: SendScreenDraft) {
        _sendDraft.value = draft
    }

    private fun resetArkUiState() {
        repository.resetSendState()
        repository.resetReceiveState()
        // A provider switch for the still-active wallet must not discard a prepared or
        // running board/offboard (F1). Wallet switches reset because the loaded wallet
        // no longer matches the active one by the time this runs; the explicit Reset
        // buttons call repository.resetTransferState directly and still clear it.
        val preserveTransfer =
            loadedWalletId.value == secureStorage.getActiveWalletId() &&
                transferState.value.let { state ->
                    state is ArkTransferState.BoardPreview ||
                        state is ArkTransferState.OffboardPreview ||
                        state is ArkTransferState.InProgress
                }
        if (!preserveTransfer) {
            repository.resetTransferState()
        }
        repository.resetLifecycleState()
        _sendDraft.value = SendScreenDraft()
    }

    fun saveMovementLabel(
        walletId: String,
        movementId: Int,
        label: String,
    ) {
        repository.saveMovementLabel(walletId, movementId, label)
    }

    fun deleteArkMovementFromHistory(
        walletId: String,
        movementId: Int,
    ) {
        repository.deleteArkMovementFromHistory(walletId, movementId)
    }

    fun deleteAllArkMovementsFromHistory(walletId: String) {
        repository.deleteAllArkMovementsFromHistory(walletId)
    }

    fun saveAddressLabel(
        walletId: String,
        address: String,
        label: String,
    ) {
        repository.saveAddressLabel(walletId, address, label)
    }

    fun deleteAddressLabel(
        walletId: String,
        address: String,
    ) {
        repository.deleteAddressLabel(walletId, address)
    }

    fun getArkBip329LabelsContent(walletId: String): String =
        Bip329Labels.export(
            addressLabels = repository.getAllArkAddressLabels(walletId),
            // Ark has no chain txids for ARKOOR; BIP 329 `tx` refs are movement ids.
            transactionLabels = repository.getAllArkMovementLabels(walletId),
            network = Bip329LabelNetwork.ARK,
        )

    fun importArkBip329LabelsFromContent(
        walletId: String,
        content: String,
        defaultScope: Bip329LabelScope = Bip329LabelScope.ARK,
    ): Int {
        val result = Bip329Labels.import(content, defaultScope)
        repository.saveArkAddressLabels(walletId, result.arkAddressLabels)
        repository.saveArkMovementLabels(walletId, result.arkTransactionLabels)
        return result.totalArkLabelsImported
    }

    fun getArkLabelCounts(walletId: String): Pair<Int, Int> =
        Pair(
            repository.getAllArkAddressLabels(walletId).size,
            repository.getAllArkMovementLabels(walletId).size,
        )

    fun isArkEnabledForWallet(walletId: String): Boolean {
        // Prefer live storage (other L2s may have cleared ARK) over a stale map hit.
        val stored = secureStorage.isArkEnabledForWallet(walletId)
        val mapped = _arkEnabledWallets.value[walletId]
        return if (mapped != null && mapped != stored) {
            _arkEnabledWallets.value =
                _arkEnabledWallets.value.toMutableMap().apply { put(walletId, stored) }
            stored
        } else {
            mapped ?: stored
        }
    }

    fun setArkLayer2Enabled(enabled: Boolean) {
        secureStorage.setArkLayer2Enabled(enabled)
        _isArkLayer2Enabled.value = enabled
        if (!enabled) {
            unloadArkWallet()
        }
    }

    fun setArkAutoDelegatedRefreshEnabled(enabled: Boolean) {
        secureStorage.setArkAutoDelegatedRefreshEnabled(enabled)
        _autoDelegatedRefreshEnabled.value = enabled
        if (enabled && isArkConnected.value) {
            // Retroactively pick up due VTXOs when user opts in.
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { repository.refreshState() }
            }
        }
    }

    fun setArkAutoDbBackupEnabled(enabled: Boolean) {
        secureStorage.setArkAutoDbBackupEnabled(enabled)
        _autoDbBackupEnabled.value = enabled
        bumpDbBackupProtectionRevision()
        if (enabled && isArkConnected.value) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { repository.refreshState() }
            }
        }
    }

    fun setArkAutoDbBackupFolderUri(uri: Uri?) {
        val previous = secureStorage.getArkAutoDbBackupFolderUri()
        if (!previous.isNullOrBlank() && previous != uri?.toString()) {
            runCatching {
                appContext.contentResolver.releasePersistableUriPermission(
                    previous.toUri(),
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        if (uri != null) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            secureStorage.setArkAutoDbBackupFolderUri(uri.toString())
            _autoDbBackupFolderUri.value = uri.toString()
            if (isArkConnected.value) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { repository.refreshState() }
                }
            }
        } else {
            secureStorage.setArkAutoDbBackupFolderUri(null)
            _autoDbBackupFolderUri.value = null
        }
        refreshAutoDbBackupMeta(loadedWalletId.value ?: secureStorage.getActiveWalletId())
        bumpDbBackupProtectionRevision()
    }

    fun clearArkAutoDbBackupFolderUri() {
        setArkAutoDbBackupFolderUri(null)
    }

    fun restoreLatestAutoDbBackup() {
        if (_dbTransferInProgress.value != null) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = loadedWalletId.value ?: secureStorage.getActiveWalletId()
            if (id.isNullOrBlank()) {
                repository.emitArkEvent(
                    ArkEvent.ArkDbTransferFailed(appContext.getString(R.string.ark_error_wallet_not_loaded)),
                )
                return@launch
            }
            _dbTransferInProgress.value = ArkDbTransferProgress.RESTORING
            try {
                val previous = walletLifecycleJob
                pendingWalletLoadId = null
                previous?.cancelAndJoinWithinSwitchTimeout()
                walletLifecycleJob = null
                repository.restoreLatestAutoDbBackup(id)
                _dbTransferInProgress.value = null
                repository.emitArkEvent(ArkEvent.ArkDbImported)
                loadArkWallet(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SecureLog.w(TAG, "Ark auto DB restore failed - ${e.message}")
                repository.emitArkEvent(
                    ArkEvent.ArkDbTransferFailed(
                        e.message?.takeIf { it.isNotBlank() }
                            ?: appContext.getString(R.string.ark_db_import_failed),
                    ),
                )
            } finally {
                _dbTransferInProgress.value = null
            }
        }
    }

    fun setArkEnabledForWallet(walletId: String, enabled: Boolean) {
        if (enabled) {
            secureStorage.setArkLayer2Enabled(true)
            _isArkLayer2Enabled.value = true
            // Keep provider in sync so Layer2 routing loads Ark immediately.
            secureStorage.setLayer2ProviderForWallet(walletId, Layer2Provider.ARK)
        }
        secureStorage.setArkEnabledForWallet(walletId, enabled)
        _arkEnabledWallets.value =
            _arkEnabledWallets.value.toMutableMap().apply {
                put(walletId, enabled)
            }
        if (!enabled && (loadedWalletId.value == walletId || pendingWalletLoadId == walletId)) {
            unloadArkWallet()
        } else if (enabled) {
            loadArkWallet(walletId)
        }
    }

    fun getLayer2ProviderForWallet(walletId: String): Layer2Provider =
        secureStorage.getLayer2ProviderForWallet(walletId)

    fun setLayer2ProviderForWallet(walletId: String, provider: Layer2Provider) {
        secureStorage.setLayer2ProviderForWallet(walletId, provider)
        if (provider == Layer2Provider.ARK) {
            _isArkLayer2Enabled.value = true
            secureStorage.setArkLayer2Enabled(true)
            secureStorage.setArkEnabledForWallet(walletId, true)
        }
        _arkEnabledWallets.value =
            _arkEnabledWallets.value.toMutableMap().apply {
                put(walletId, provider == Layer2Provider.ARK)
            }
        if (provider == Layer2Provider.ARK) {
            loadArkWallet(walletId)
        } else if (loadedWalletId.value == walletId || pendingWalletLoadId == walletId) {
            unloadArkWallet()
        }
    }

    fun getArkServerAddress(): String = secureStorage.getArkServerAddress()

    fun setArkExplorer(explorer: String) {
        secureStorage.setArkExplorer(explorer)
        _arkExplorer.value = secureStorage.getArkExplorer()
        _arkExplorerUrl.value = secureStorage.getArkExplorerUrl()
    }

    fun getArkCustomExplorerUrl(): String = secureStorage.getCustomArkExplorerUrl().orEmpty()

    fun setArkCustomExplorerUrl(url: String) {
        secureStorage.setCustomArkExplorerUrl(url)
        _arkExplorerUrl.value = secureStorage.getArkExplorerUrl()
    }

    fun setArkServerAddress(address: String) {
        val normalized = github.aeonbtc.ibiswallet.util.ArkEndpointValidator.normalize(address)
        if (!github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isValid(normalized)) return
        // Bark always opens Network.BITCOIN - a testnet ASP paired with a mainnet
        // Esplora can never open, so refuse to save the mismatch at the source.
        val currentEsplora = secureStorage.getArkEsploraAddress()
        if (!github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isConsistentPair(normalized, currentEsplora)) return
        secureStorage.setArkServerAddress(normalized)
    }

    fun getArkEsploraAddress(): String = _arkEsploraAddress.value

    fun getArkCustomEsploraAddress(): String = secureStorage.getArkCustomEsploraAddress()

    fun setArkCustomEsploraAddress(address: String) {
        secureStorage.setArkCustomEsploraAddress(address)
    }

    fun setArkEsploraAddress(address: String) {
        val normalized = github.aeonbtc.ibiswallet.util.ArkEndpointValidator.normalize(address)
        if (!github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isValid(normalized)) return
        if (!github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isConsistentPair(
                secureStorage.getArkServerAddress(),
                normalized,
            )
        ) {
            return
        }
        secureStorage.setArkEsploraAddress(normalized)
        _arkEsploraAddress.value = secureStorage.getArkEsploraAddress()
        syncForegroundConnectivityPolicy()
    }

    /** Persist Esplora URL and reload the active Ark wallet so Bark picks it up. */
    fun setArkEsploraAddressAndReload(address: String) {
        val normalized = github.aeonbtc.ibiswallet.util.ArkEndpointValidator.normalize(address)
        if (!github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isValid(normalized)) return
        if (!github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isConsistentPair(
                secureStorage.getArkServerAddress(),
                normalized,
            )
        ) {
            return
        }
        secureStorage.setArkEsploraAddress(normalized)
        _arkEsploraAddress.value = secureStorage.getArkEsploraAddress()
        syncForegroundConnectivityPolicy()
        // Start Tor immediately on an onion pick - even with no wallet loaded yet -
        // so the Settings indicator leaves DISCONNECTED instead of implying Tor runs.
        if (isArkEsploraOnion()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { ensureTorReadyForArk() }
            }
        }
        val walletId = loadedWalletId.value ?: pendingWalletLoadId
        if (walletId != null && isArkLayer2Enabled.value) {
            reloadArkWallet(walletId)
        }
    }

    /**
     * Re-open the live Ark session after an endpoint change.
     *
     * Goes through the ViewModel lifecycle instead of calling
     * `repository.unloadWallet()` + [loadArkWallet] directly: that path left the
     * previous [walletLifecycleJob] active, so [loadArkWallet] returned early on
     * its "load already pending" guard and the wallet stayed unloaded (Send then
     * failed with "wallet not loaded"). Here the prior job is cancelled and
     * joined first, so the reload always attaches the new Esplora.
     */
    fun reloadArkWallet(walletId: String) {
        if (walletId != secureStorage.getActiveWalletId()) return
        SecureLog.w(TAG, "Ark endpoint change - reloading session for $walletId")
        val previous = walletLifecycleJob
        val previousWalletId = pendingWalletLoadId ?: loadedWalletId.value
        pendingWalletLoadId = null
        walletLifecycleJob = null
        viewModelScope.launch(Dispatchers.IO) {
            previous?.cancelAndJoinForWalletSwitch(previousWalletId, walletId)
            repository.unloadWallet()
            withContext(Dispatchers.Main.immediate) {
                loadArkWallet(walletId)
            }
        }
    }

    /** Whether Ark may auto-fall-back to another clearnet Esplora host. */
    fun getArkEsploraAutoFallback(): Boolean = secureStorage.getArkEsploraAutoFallback()

    fun setArkEsploraAutoFallback(enabled: Boolean) {
        secureStorage.setArkEsploraAutoFallback(enabled)
    }

    /** True when the wallet has a BIP39 passphrase (Bark on-chain boarding unavailable). */
    fun hasBip39Passphrase(walletId: String?): Boolean {
        if (walletId.isNullOrBlank()) return false
        return !secureStorage.getPassphrase(walletId).isNullOrEmpty()
    }

    fun activeEsploraUrl(): String = repository.activeEsploraUrl()

    fun isEligible(walletId: String): Boolean = repository.isEligible(walletId)

    fun reloadRestoredSettings() {
        val arkLayer2Enabled = secureStorage.isArkLayer2Enabled()
        _isArkLayer2Enabled.value = arkLayer2Enabled
        _autoDelegatedRefreshEnabled.value = secureStorage.isArkAutoDelegatedRefreshEnabled()
        _autoBoardEnabled.value = secureStorage.isArkAutoBoardEnabled()
        _autoDbBackupEnabled.value = secureStorage.isArkAutoDbBackupEnabled()
        _autoDbBackupFolderUri.value = secureStorage.getArkAutoDbBackupFolderUri()
        refreshAutoDbBackupMeta(loadedWalletId.value ?: secureStorage.getActiveWalletId())
        _arkEsploraAddress.value = secureStorage.getArkEsploraAddress()
        _arkExplorer.value = secureStorage.getArkExplorer()
        _arkExplorerUrl.value = secureStorage.getArkExplorerUrl()
        _arkEnabledWallets.value =
            secureStorage.getWalletIds().associateWith { walletId ->
                ArkRestoredSettings.isWalletArkEnabled(
                    storedArkEnabled = secureStorage.isArkEnabledForWallet(walletId),
                    provider = secureStorage.getLayer2ProviderForWallet(walletId),
                )
            }
        syncForegroundConnectivityPolicy()
        if (!arkLayer2Enabled) {
            unloadArkWallet()
        }
    }

    private suspend fun Job.cancelAndJoinWithinSwitchTimeout() {
        cancel()
        withTimeoutOrNull(ARK_WALLET_SWITCH_CANCEL_TIMEOUT_MS.milliseconds) {
            join()
        }
    }

    /**
     * Same-wallet reload/full-sync must wait for an in-flight [Wallet.open] so a 2s
     * timeout cannot leave a skeleton DB that later opens with skipRecovery.
     */
    private suspend fun Job.cancelAndJoinForWalletSwitch(
        previousWalletId: String?,
        nextWalletId: String,
    ) {
        if (previousWalletId == nextWalletId) {
            join()
        } else {
            cancelAndJoinWithinSwitchTimeout()
        }
    }

    override fun onCleared() {
        lifecycleCoordinator.dispose()
        stopHeartbeat()
        stopMaintenanceLoop()
        ConnectivityKeepAlivePolicy.updateArkState(
            context = appContext,
            connected = false,
            usesTor = false,
        )
        repository.requestShutdown()
    }

    companion object {
        private const val TAG = "ArkViewModel"
        private const val MAINTENANCE_INTERVAL_MS = 30_000L
        private const val ARK_WALLET_SWITCH_CANCEL_TIMEOUT_MS = 2_000L
        /** How long a Send waits for a session that is re-opening (endpoint change). */
        private const val ARK_SEND_WAIT_FOR_LOAD_MS = 30_000L
        /** Bound a manual quick refresh's wait for a busy Ark session. */
        private const val ARK_REFRESH_WAIT_MS = 30_000L
        private const val TOR_BOOTSTRAP_TIMEOUT_MS = 90_000L
        private const val TOR_POST_BOOTSTRAP_DELAY_MS = 1_500L
    }
}

enum class ArkDbTransferProgress {
    EXPORTING,
    IMPORTING,
    RESTORING,
    RESCANNING,
}

internal object ArkRestoredSettings {
    fun isWalletArkEnabled(
        storedArkEnabled: Boolean,
        provider: Layer2Provider,
    ): Boolean = storedArkEnabled || provider == Layer2Provider.ARK
}
