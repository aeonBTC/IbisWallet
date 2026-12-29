package github.aeonbtc.ibiswallet.viewmodel

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import github.aeonbtc.ibiswallet.BuildConfig
import github.aeonbtc.ibiswallet.data.AppUpdateDownloader
import github.aeonbtc.ibiswallet.data.AppUpdateService
import github.aeonbtc.ibiswallet.data.BtcPriceService
import github.aeonbtc.ibiswallet.data.FeeEstimationService
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.data.model.DryRunResult
import github.aeonbtc.ibiswallet.data.model.ElectrumConfig
import github.aeonbtc.ibiswallet.data.model.FeeEstimationResult
import github.aeonbtc.ibiswallet.data.model.KeychainType
import github.aeonbtc.ibiswallet.data.model.LightningNodeConfig
import github.aeonbtc.ibiswallet.data.model.PsbtDetails
import github.aeonbtc.ibiswallet.data.model.PsbtSessionStatus
import github.aeonbtc.ibiswallet.data.model.Recipient
import github.aeonbtc.ibiswallet.data.model.SeedFormat
import github.aeonbtc.ibiswallet.data.model.ServerConnectionTest
import github.aeonbtc.ibiswallet.data.model.SignedBitcoinSend
import github.aeonbtc.ibiswallet.data.model.SignedBoardFunding
import github.aeonbtc.ibiswallet.data.model.StoredWallet
import github.aeonbtc.ibiswallet.data.model.TransactionSearchResult
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.data.model.WalletAddress
import github.aeonbtc.ibiswallet.data.model.WalletImportConfig
import github.aeonbtc.ibiswallet.data.model.WalletKind
import github.aeonbtc.ibiswallet.data.model.WalletPolicyType
import github.aeonbtc.ibiswallet.data.model.WalletResult
import github.aeonbtc.ibiswallet.data.model.WalletState
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinRole
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinUiState
import github.aeonbtc.ibiswallet.data.repository.WalletRepository
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.localization.AppLocale
import github.aeonbtc.ibiswallet.service.ConnectivityKeepAlivePolicy
import github.aeonbtc.ibiswallet.tor.TorManager
import github.aeonbtc.ibiswallet.tor.TorState
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.util.AppUpdateInstaller
import github.aeonbtc.ibiswallet.util.AppVersion
import github.aeonbtc.ibiswallet.util.BackupJsonAdapters
import github.aeonbtc.ibiswallet.util.Bip329LabelNetwork
import github.aeonbtc.ibiswallet.util.Bip329LabelScope
import github.aeonbtc.ibiswallet.util.Bip329Labels
import github.aeonbtc.ibiswallet.util.BitcoinSendPreparationCacheKey
import github.aeonbtc.ibiswallet.util.BitcoinSendPreparationState
import github.aeonbtc.ibiswallet.util.BitcoinUtils
import github.aeonbtc.ibiswallet.util.CertificateFirstUseException
import github.aeonbtc.ibiswallet.util.CertificateInfo
import github.aeonbtc.ibiswallet.util.CertificateMismatchException
import github.aeonbtc.ibiswallet.util.CryptoUtils
import github.aeonbtc.ibiswallet.util.DustPolicy
import github.aeonbtc.ibiswallet.util.InputLimits
import github.aeonbtc.ibiswallet.util.SecureLog
import github.aeonbtc.ibiswallet.util.ServerUrlValidator
import github.aeonbtc.ibiswallet.util.SignerInputKind
import github.aeonbtc.ibiswallet.util.SignerInputPolicy
import github.aeonbtc.ibiswallet.util.SparkBackupMetadata
import github.aeonbtc.ibiswallet.util.buildMultiBitcoinSendPreparationKey
import github.aeonbtc.ibiswallet.util.buildSingleBitcoinSendPreparationKey
import github.aeonbtc.ibiswallet.util.readBytesWithLimit
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel.Companion.HEARTBEAT_INTERVAL_MS
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel.Companion.HEARTBEAT_MAX_FAILURES
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel.Companion.HEARTBEAT_RETRY_INTERVAL_MS
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ViewModel for managing wallet state across the app
 */
class WalletViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = getApplication<Application>()
    private val repository = WalletRepository(application)
    private val secureStorage = SecureStorage.getInstance(application)
    private val torManager = TorManager.getInstance(application)
    private val feeEstimationService = FeeEstimationService()
    private val btcPriceService = BtcPriceService()
    private val appUpdateService = AppUpdateService()

    val walletState: StateFlow<WalletState> = repository.walletState
    val torState: StateFlow<TorState> = torManager.torState

    private val _uiState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

    private val _sendSigningState = MutableStateFlow(SendSigningState())
    val sendSigningState: StateFlow<SendSigningState> = _sendSigningState.asStateFlow()
    /** Invalidates late sign/broadcast completions after a clear or wallet switch. */
    private var sendSigningRequestId = 0L

    private val _events = MutableSharedFlow<WalletEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<WalletEvent> = _events.asSharedFlow()

    private val _fullBackupResultMessage = MutableStateFlow<String?>(null)
    val fullBackupResultMessage: StateFlow<String?> = _fullBackupResultMessage.asStateFlow()

    private val _settingsRefreshVersion = MutableStateFlow(0L)
    val settingsRefreshVersion: StateFlow<Long> = _settingsRefreshVersion.asStateFlow()

    fun clearFullBackupResult() {
        _fullBackupResultMessage.value = null
    }

    fun setFullBackupResult(message: String) {
        _fullBackupResultMessage.value = message
    }

    // Active connection job (cancellable)
    private var connectionJob: Job? = null

    // Delayed Tor teardown after switching to a non-Tor server. Keeps the
    // daemon warm across rapid Tor↔clearnet server switches (cold re-bootstrap
    // is slow over VPN and sometimes wedges in STARTING). Cancelled as soon
    // as any Tor-requiring consumer appears again. Always fires within
    // TOR_STOP_GRACE_MS - Tor is never left running indefinitely.
    private var torStopGraceJob: Job? = null

    /** Bumped on each connect request so stale jobs exit after a server switch. */
    @Volatile
    private var bitcoinConnectionEpoch = 0

    // Refresh watchdog - keeps L1 fresh when push subscriptions are unavailable
    private var refreshWatchdogJob: Job? = null

    // Heartbeat loop job - pings server every ~60s to detect dead connections fast
    private var heartbeatJob: Job? = null

    @Volatile private var isAppInBackground = false
    @Volatile private var isAppSessionUnlocked = false

    /** Whether the current process session has passed the lock screen. */
    fun isSessionUnlocked(): Boolean = isAppSessionUnlocked

    // Tracks cloak (calculator) bypass within this process so a configuration-change
    // recreation doesn't bounce the user back to the calculator disguise.
    @Volatile private var cloakBypassedThisSession = false
    fun isCloakBypassedThisSession(): Boolean = cloakBypassedThisSession
    fun markCloakBypassedThisSession() {
        cloakBypassedThisSession = true
    }
    private var postUnlockBootstrapJob: Job? = null

    // Foreground-only BTC/fiat price refresh
    private var btcPriceRefreshJob: Job? = null
    private var btcPriceFetchJob: Job? = null
    private var lastBtcPriceFetchElapsedMs = 0L
    private var lastBtcPriceFetchSource = SecureStorage.PRICE_SOURCE_OFF
    private var lastBtcPriceFetchCurrency = SecureStorage.DEFAULT_PRICE_CURRENCY
    private var feeFetchJob: Job? = null
    private var lastFeeFetchElapsedMs = 0L
    private var lastFeeFetchSource = SecureStorage.FEE_SOURCE_OFF
    private val historicalPriceSeriesCache = mutableMapOf<String, List<BtcPriceService.HistoricalPricePoint>>()
    private val historicalPriceSeriesFetchedAt = mutableMapOf<String, Long>()
    private var appUpdateCheckJob: Job? = null
    private var lastAppUpdateCheckElapsedMs = 0L

    // Reconnect retry job - exponential backoff reconnection after connection loss
    private var reconnectRetryJob: Job? = null

    private var fullSyncJob: Job? = null
    @Volatile private var fullSyncCancelRequested = false

    private var addressRefreshJob: Job? = null
    private var labelRefreshJob: Job? = null
    private var syncTimesRefreshJob: Job? = null
    private val derivedSnapshotConsumers = java.util.concurrent.atomic.AtomicInteger(0)

    // Server state for reactive UI updates
    private val _serversState = MutableStateFlow(ServersState())
    val serversState: StateFlow<ServersState> = _serversState.asStateFlow()

    // Layer 1 denomination state (BTC or SATS)
    private val _denominationState = MutableStateFlow(secureStorage.getLayer1Denomination())
    val denominationState: StateFlow<String> = _denominationState.asStateFlow()

    private val _appLocale = MutableStateFlow(repository.getAppLocale())
    val appLocale: StateFlow<AppLocale> = _appLocale.asStateFlow()

    // Mempool server state
    private val _mempoolServerState = MutableStateFlow(secureStorage.getMempoolServer())
    val mempoolServerState: StateFlow<String> = _mempoolServerState.asStateFlow()
    private val _mempoolUrlState = MutableStateFlow(secureStorage.getMempoolUrl())
    val mempoolUrlState: StateFlow<String> = _mempoolUrlState.asStateFlow()

    // Fee estimation state
    private val _feeSourceState = MutableStateFlow(secureStorage.getFeeSource())
    val feeSourceState: StateFlow<String> = _feeSourceState.asStateFlow()

    private val _feeEstimationState = MutableStateFlow<FeeEstimationResult>(FeeEstimationResult.Disabled)
    val feeEstimationState: StateFlow<FeeEstimationResult> = _feeEstimationState.asStateFlow()

    // BTC/USD price source state
    private val _priceSourceState = MutableStateFlow(secureStorage.getPriceSource())
    val priceSourceState: StateFlow<String> = _priceSourceState.asStateFlow()

    private val _priceCurrencyState = MutableStateFlow(repository.getPriceCurrency())
    val priceCurrencyState: StateFlow<String> = _priceCurrencyState.asStateFlow()

    private val _historicalTxFiatEnabledState = MutableStateFlow(repository.isHistoricalTxFiatEnabled())
    val historicalTxFiatEnabledState: StateFlow<Boolean> = _historicalTxFiatEnabledState.asStateFlow()

    // BTC/fiat price state (null if disabled or fetch failed)
    private val _btcPriceState = MutableStateFlow<Double?>(null)
    val btcPriceState: StateFlow<Double?> = _btcPriceState.asStateFlow()

    private val _historicalTxBtcPriceState = MutableStateFlow<Map<String, Double>>(emptyMap())
    val historicalTxBtcPriceState: StateFlow<Map<String, Double>> = _historicalTxBtcPriceState.asStateFlow()
    private val _externalHistoricalTxTimestamps = MutableStateFlow<Map<String, Long?>>(emptyMap())

    private val _appUpdateStatus =
        MutableStateFlow<AppUpdateStatus>(
            if (repository.isAppUpdateCheckEnabled()) {
                AppUpdateStatus.Checking
            } else {
                AppUpdateStatus.Disabled
            },
        )
    val appUpdateStatus: StateFlow<AppUpdateStatus> = _appUpdateStatus.asStateFlow()
    private val _appUpdatePrompt = MutableStateFlow<AppUpdateStatus.UpdateAvailable?>(null)
    val appUpdatePrompt: StateFlow<AppUpdateStatus.UpdateAvailable?> = _appUpdatePrompt.asStateFlow()

    private val appUpdateDownloader = AppUpdateDownloader(appContext)
    private var appUpdateDownloadJob: Job? = null
    private var lastAppUpdateVersionName: String? = null
    private var lastAppUpdateApkUrl: String? = null
    private val _appUpdateDownload = MutableStateFlow<AppUpdateDownloadState>(AppUpdateDownloadState.Idle)
    val appUpdateDownload: StateFlow<AppUpdateDownloadState> = _appUpdateDownload.asStateFlow()

    // Minimum fee rate from connected Electrum server
    val minFeeRate: StateFlow<Double> = repository.minFeeRate

    // Privacy mode - hides all amounts when active (persisted across sessions)
    private val _privacyMode = MutableStateFlow(secureStorage.getPrivacyMode())
    val privacyMode: StateFlow<Boolean> = _privacyMode.asStateFlow()

    // Swipe navigation mode
    private val _swipeMode = MutableStateFlow(secureStorage.getSwipeMode())
    val swipeMode: StateFlow<String> = _swipeMode.asStateFlow()

    private val _balanceDateFormatState = MutableStateFlow(secureStorage.getBalanceDateFormat())
    val balanceDateFormatState: StateFlow<String> = _balanceDateFormatState.asStateFlow()

    private val _themeModeState = MutableStateFlow(secureStorage.getThemeMode())
    val themeModeState: StateFlow<String> = _themeModeState.asStateFlow()

    private val _typefaceState = MutableStateFlow(secureStorage.getTypeface())
    val typefaceState: StateFlow<String> = _typefaceState.asStateFlow()

    // QR density for PSBT/PSET animated exports
    private val _psbtQrDensityState = MutableStateFlow(secureStorage.getPsbtQrDensity())
    val psbtQrDensityState: StateFlow<SecureStorage.QrDensity> = _psbtQrDensityState.asStateFlow()

    private val _psbtQrBrightnessState = MutableStateFlow(secureStorage.getPsbtQrBrightness())
    val psbtQrBrightnessState: StateFlow<Float> = _psbtQrBrightnessState.asStateFlow()

    // Pre-selected UTXO for coin control (set from AllUtxosScreen)
    private val _preSelectedUtxo = MutableStateFlow<UtxoInfo?>(null)
    val preSelectedUtxo: StateFlow<UtxoInfo?> = _preSelectedUtxo.asStateFlow()

    private data class HistoricalTxWalletSnapshot(
        val walletId: String?,
        val transactions: List<HistoricalTxSnapshot>,
    )

    private data class HistoricalTxSnapshot(
        val txid: String,
        val timestamp: Long?,
    )

    private data class HistoricalTxPriceRequest(
        val walletId: String?,
        val transactions: List<HistoricalTxSnapshot>,
        val priceSource: String,
        val fiatCurrency: String,
        val enabled: Boolean,
    )

    // All UTXOs - populated asynchronously on IO to avoid BDK JNI calls on the main thread.
    // Refreshed when balance or active wallet changes, and after freeze/unfreeze operations.
    private val _allUtxos = MutableStateFlow<List<UtxoInfo>>(emptyList())
    val allUtxos: StateFlow<List<UtxoInfo>> = _allUtxos.asStateFlow()

    private val _allAddresses =
        MutableStateFlow<Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>>>(
            Triple(emptyList(), emptyList(), emptyList()),
        )
    val allAddresses: StateFlow<Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>>> =
        _allAddresses.asStateFlow()

    private val _addressLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val addressLabels: StateFlow<Map<String, String>> = _addressLabels.asStateFlow()

    private val _transactionLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val transactionLabels: StateFlow<Map<String, String>> = _transactionLabels.asStateFlow()

    private val _walletLastFullSyncTimes = MutableStateFlow<Map<String, Long?>>(emptyMap())
    val walletLastFullSyncTimes: StateFlow<Map<String, Long?>> = _walletLastFullSyncTimes.asStateFlow()

    // Track which wallet is currently being synced (for UI progress indicator)
    private val _syncingWalletId = MutableStateFlow<String?>(null)
    val syncingWalletId: StateFlow<String?> = _syncingWalletId.asStateFlow()

    // Send screen draft state (persisted while app is open/minimized)
    private val _sendScreenDraft = MutableStateFlow(SendScreenDraft())
    val sendScreenDraft: StateFlow<SendScreenDraft> = _sendScreenDraft.asStateFlow()

    val payjoinState: StateFlow<PayjoinUiState> = repository.payjoinManager.uiState

    // Pending send input from external intent or NFC (consumed by IbisWalletApp after unlock)
    private val _pendingSendInput = MutableStateFlow<String?>(null)
    val pendingSendInput: StateFlow<String?> = _pendingSendInput.asStateFlow()

    /** Origin of the current pending send input; reset to USER_TYPED on consume. */
    enum class PendingSendOrigin {
        USER_TYPED,
        DEEP_LINK,
        NFC,
        EXTERNAL,
    }

    private val _pendingSendOrigin = MutableStateFlow(PendingSendOrigin.USER_TYPED)
    val pendingSendOrigin: StateFlow<PendingSendOrigin> = _pendingSendOrigin.asStateFlow()

    /**
     * Origin of the active send draft when it was applied from an external
     * source (NFC tag, deep link, or unrecognized-source intent); null when
     * the draft is user-typed or consumed. Send surfaces label the banner
     * by this value until the user edits the fields or sends.
     */
    private val _sendExternalOriginNotice = MutableStateFlow<PendingSendOrigin?>(null)
    val sendExternalOriginNotice: StateFlow<PendingSendOrigin?> = _sendExternalOriginNotice.asStateFlow()

    fun setSendExternalOriginNotice(origin: PendingSendOrigin?) {
        _sendExternalOriginNotice.value = origin
    }

    // PSBT state for watch-only wallet signing flow
    private val _psbtState = MutableStateFlow(PsbtState())
    val psbtState: StateFlow<PsbtState> = _psbtState.asStateFlow()

    // Certificate TOFU state
    private val _certDialogState = MutableStateFlow<CertDialogState?>(null)
    val certDialogState: StateFlow<CertDialogState?> = _certDialogState.asStateFlow()

    // Dry-run fee estimation from BDK TxBuilder
    private val _dryRunResult = MutableStateFlow<DryRunResult?>(null)
    val dryRunResult: StateFlow<DryRunResult?> = _dryRunResult.asStateFlow()
    private val _isDryRunInProgress = MutableStateFlow(false)
    val isDryRunInProgress: StateFlow<Boolean> = _isDryRunInProgress.asStateFlow()
    private var dryRunJob: Job? = null
    private var dryRunRequestToken = 0L
    private var activeDryRunRequestKey: BitcoinSendPreparationCacheKey? = null
    private var completedDryRunRequestKey: BitcoinSendPreparationCacheKey? = null
    private val _sendRecipientIsSelfTransfer = MutableStateFlow(false)
    val sendRecipientIsSelfTransfer: StateFlow<Boolean> = _sendRecipientIsSelfTransfer.asStateFlow()
    private var selfTransferCheckJob: Job? = null
    private var selfTransferRequestToken = 0L

    // Manual broadcast state (standalone tx broadcast, not tied to any wallet)
    private val _manualBroadcastState = MutableStateFlow(ManualBroadcastState())
    val manualBroadcastState: StateFlow<ManualBroadcastState> = _manualBroadcastState.asStateFlow()

    // Offline PSBT signer state (cold-storage flow - import, review, sign, export - never broadcasts)
    private val _signState = MutableStateFlow(SignPsbtState())
    val signState: StateFlow<SignPsbtState> = _signState.asStateFlow()

    // Auto-switch server on disconnect
    private val _autoSwitchServer = MutableStateFlow(secureStorage.isAutoSwitchServerEnabled())
    val autoSwitchServer: StateFlow<Boolean> = _autoSwitchServer.asStateFlow()

    // Duress mode state (not persisted - resets on app restart which forces re-auth via lock screen)
    private val _isDuressMode = MutableStateFlow(false)
    val isDuressMode: StateFlow<Boolean> = _isDuressMode.asStateFlow()

    // Guards notification firing until the first post-connection sync completes,
    // preventing stale transactions from being treated as new on cold start.
    private val _initialSyncComplete = MutableStateFlow(false)
    val initialSyncComplete: StateFlow<Boolean> = _initialSyncComplete.asStateFlow()

    private val lifecycleCoordinator =
        AppLifecycleCoordinator(
            scope = viewModelScope,
            onBackgrounded = {
                isAppInBackground = true
                ConnectivityKeepAlivePolicy.updateAppForegroundState(
                    context = appContext,
                    isInForeground = false,
                )
                stopBtcPriceRefreshLoop()
                // When the user has enabled the foreground keep-alive service,
                // the process stays alive and the Electrum TCP socket must be
                // kept active via the heartbeat ping loop - otherwise idle
                // servers will close the connection (many have 10–15min
                // inactivity timeouts) and we only notice on resume.
                if (!isBackgroundKeepAliveActive()) {
                    stopHeartbeat()
                }
                _uiState.value.isConnected
            },
            onForegrounded = { wasConnectedBeforeBackground, _ ->
                isAppInBackground = false
                ConnectivityKeepAlivePolicy.updateAppForegroundState(
                    context = appContext,
                    isInForeground = true,
                )
                if (!isAppSessionUnlocked) {
                    return@AppLifecycleCoordinator
                }
                if (secureStorage.getPriceSource() != SecureStorage.PRICE_SOURCE_OFF) {
                    fetchBtcPrice(force = true)
                    startBtcPriceRefreshLoop()
                }

                if (!wasConnectedBeforeBackground) return@AppLifecycleCoordinator
                if (repository.isUserDisconnected()) return@AppLifecycleCoordinator

                if (!_uiState.value.isConnected) {
                    reconnectOnForeground()
                    return@AppLifecycleCoordinator
                }

                verifyConnectionOnForeground()
            },
        )

    /**
     * True when the user has enabled the foreground keep-alive service and the
     * app is expected to keep Electrum sockets alive while backgrounded. When
     * this is true we keep heartbeat, subscription listening and the reconnect
     * retry loop running in background; otherwise we fall back to the
     * "pause-and-resume-on-foreground" policy.
     */
    private fun isBackgroundKeepAliveActive(): Boolean =
        repository.isForegroundConnectivityEnabled()

    fun onAppUnlocked() {
        if (isAppSessionUnlocked && postUnlockBootstrapJob?.isActive == true) return
        if (isAppSessionUnlocked && walletState.value.isInitialized) return

        isAppSessionUnlocked = true
        // Reconcile duress state after process death - if the persisted active wallet
        // is the duress wallet, the app was killed mid-duress - restore duress UI
        // semantics (wallet filtering, hidden security cards) for this session.
        if (isPersistedDuressSession()) {
            _isDuressMode.value = true
        }
        val willAutoConnectElectrum =
            !isActiveLightningNodeWallet() &&
                !repository.isUserDisconnected() &&
                repository.hasUserSelectedElectrumServer() &&
                repository.getElectrumConfig() != null
        if (willAutoConnectElectrum) {
            _uiState.value =
                _uiState.value.copy(
                    isConnecting = true,
                    isConnected = false,
                    error = null,
                    electrumBannerDismissed = false,
                )
        }
        postUnlockBootstrapJob?.cancel()
        postUnlockBootstrapJob =
            viewModelScope.launch {
                refreshServersState()
                refreshPricePreferences()

                // A persisted "Route Payjoin over Tor" choice must bring Tor up
                // at launch: with a clearnet server and off-chain fee/price
                // sources nothing else starts it, leaving payjoin stalled on
                // "Tor will start automatically" until the toggle is cycled.
                if (isPayjoinTorRequired() && !isTorReady()) {
                    startTor()
                }

                fetchFeeEstimates()
                if (repository.isAppUpdateCheckEnabled()) {
                    checkForAppUpdate()
                }
                if (_priceSourceState.value != SecureStorage.PRICE_SOURCE_OFF) {
                    fetchBtcPrice()
                    startBtcPriceRefreshLoop()
                }

                if ((secureStorage.getActiveWalletId() != null)) {
                    _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                    when (val result = repository.loadWallet()) {
                        is WalletResult.Success -> {
                            _uiState.value = _uiState.value.copy(isLoading = false)
                        }
                        is WalletResult.Error -> {
                            _uiState.value =
                                _uiState.value.copy(
                                    isLoading = false,
                                    error = result.message,
                                )
                        }
                    }
                }

                if (isActiveLightningNodeWallet()) {
                    // L2 Lightning Node wallets handle L1 via the node - no Electrum.
                    disconnectBitcoinForLightningNodeWallet()
                    _initialSyncComplete.value = true
                } else if (
                    !repository.isUserDisconnected() &&
                    repository.hasUserSelectedElectrumServer()
                ) {
                    repository.getElectrumConfig()?.let { config ->
                        connectToElectrum(config)
                    } ?: run {
                        _uiState.value = _uiState.value.copy(isConnecting = false)
                        _initialSyncComplete.value = true
                    }
                } else {
                    // No auto-connect until the user has chosen an Electrum server
                    // (or after explicit disconnect). Offline notified-txid tracking
                    // still needs initial sync marked complete.
                    _initialSyncComplete.value = true
                }
            }
    }

    fun onAppLocked() {
        if (!isAppSessionUnlocked && postUnlockBootstrapJob == null) return
        isAppSessionUnlocked = false
        postUnlockBootstrapJob?.cancel()
        postUnlockBootstrapJob = null
        connectionJob?.cancel()
        connectionJob = null
        appUpdateCheckJob?.cancel()
        appUpdateCheckJob = null
        cancelAppUpdateDownload()
        btcPriceFetchJob?.cancel()
        btcPriceFetchJob = null
        feeFetchJob?.cancel()
        feeFetchJob = null
        stopBtcPriceRefreshLoop()
        stopHeartbeat()
        stopReconnectRetry()
        clearTransientSpendState()
        _initialSyncComplete.value = false
        _uiState.value =
            _uiState.value.copy(
                isLoading = false,
                isConnecting = false,
                isConnected = false,
                serverVersion = null,
            )
        ConnectivityKeepAlivePolicy.updateBitcoinState(
            context = appContext,
            connected = false,
            electrumUsesTor = false,
            externalTorRequired = false,
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.disconnect()
            repository.unloadWalletFromMemoryForLock()
        }
    }

    init {
        // Initialize servers state
        refreshServersState()
        refreshPricePreferences()

        // A persisted "Work offline" choice keeps the banner hidden across sessions
        _uiState.value = _uiState.value.copy(electrumBannerDismissed = repository.isUserDisconnected())

        viewModelScope.launch {
            repository.payjoinSettledEvents.collect { event ->
                if (event.walletId == walletState.value.activeWallet?.id) {
                    if (event.role == PayjoinRole.SENDER) {
                        _events.emit(
                            WalletEvent.PayjoinSettled(
                                sessionId = event.sessionId,
                                txid = event.txid,
                                recipientAddress = event.recipientAddress,
                                amountSats = event.amountSats,
                                senderFeeSats = event.senderFeeSats,
                                totalTxFeeSats = event.totalTxFeeSats,
                                usedFallback = event.usedFallback,
                                label = event.label,
                            ),
                        )
                    }
                    sync()
                    refreshUtxos()
                }
            }
        }

        viewModelScope.launch {
            var seenInitial = false
            repository.payjoinReservationVersion.collect {
                if (!seenInitial) {
                    seenInitial = true
                    return@collect
                }
                if (walletState.value.isInitialized) {
                    refreshUtxos()
                }
            }
        }

        // Refresh UTXOs asynchronously when wallet sync state changes in a way that can
        // affect confirmation status, balance, or the active wallet.
        // Wait until deferred transaction hydration completes so large-wallet startup
        // does not overlap multiple full BDK scans (tx history + UTXOs + addresses).
        viewModelScope.launch(Dispatchers.IO) {
            walletState
                .map { state ->
                    state.isInitialized to Pair(
                        state.isTransactionHistoryLoading,
                        Triple(
                            state.balanceSats,
                            state.activeWallet?.id,
                            state.lastSyncTimestamp,
                        ),
                    )
                }
                .distinctUntilChanged()
                .collectLatest { (initialized, derivedState) ->
                    val (isTransactionHistoryLoading, _) = derivedState
                    if (!initialized) {
                        clearDerivedWalletSnapshots()
                        return@collectLatest
                    }

                    refreshLabelSnapshots()

                    if (isTransactionHistoryLoading) {
                        clearLargeDerivedWalletSnapshots()
                        return@collectLatest
                    }

                    refreshDerivedSnapshotsIfObserved()
                }
        }

        viewModelScope.launch {
            walletState
                .map { state -> state.wallets.map { it.id } to state.activeWallet?.id }
                .distinctUntilChanged()
                .collect {
                    refreshWalletLastFullSyncTimes()
                }
        }

        viewModelScope.launch {
            combine(
                _uiState.map { it.isConnected },
                _feeSourceState,
                _priceSourceState,
                _serversState.map { it.activeServerId },
            ) { isConnected, feeSource, priceSource, activeServerId ->
                listOf(isConnected.toString(), feeSource, priceSource, activeServerId.orEmpty())
            }
                .distinctUntilChanged()
                .collect {
                    syncForegroundConnectivityPolicy()
                }
        }

        viewModelScope.launch {
            combine(
                walletState
                    .filter { state -> !state.isSyncing && !state.isFullSyncing }
                    .map { state ->
                        HistoricalTxWalletSnapshot(
                            walletId = state.activeWallet?.id,
                            transactions =
                                state.transactions.map { tx ->
                                    HistoricalTxSnapshot(
                                        txid = tx.txid,
                                        timestamp = tx.timestamp,
                                    )
                                },
                        )
                    }
                    .distinctUntilChanged(),
                _externalHistoricalTxTimestamps,
                _priceSourceState,
                _priceCurrencyState,
                _historicalTxFiatEnabledState,
            ) { snapshot, externalTimestamps, priceSource, fiatCurrency, enabled ->
                HistoricalTxPriceRequest(
                    walletId = snapshot.walletId,
                    transactions =
                        (
                            snapshot.transactions +
                                externalTimestamps.map { (id, timestamp) ->
                                    HistoricalTxSnapshot(
                                        txid = id,
                                        timestamp = normalizeHistoricalPriceTimestamp(timestamp),
                                    )
                                }
                            ).distinctBy { it.txid },
                    priceSource = priceSource,
                    fiatCurrency = fiatCurrency,
                    enabled = enabled,
                )
            }
                .distinctUntilChanged()
                .collectLatest { request ->
                    refreshHistoricalTxBtcPrices(request)
                }
        }

        viewModelScope.launch {
            repository.connectionEvents.collect { event ->
                when (event) {
                    WalletRepository.ConnectionEvent.ConnectionLost -> {
                        if (!_uiState.value.isConnected) return@collect
                        // Only skip background handling when the foreground
                        // keep-alive service is disabled - in that mode we
                        // intentionally wait for resume to re-verify. When
                        // keep-alive is active we must act on the loss now so
                        // the retry loop / auto-switch can self-heal before
                        // the user returns.
                        if (isAppInBackground && !isBackgroundKeepAliveActive()) {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.d(
                                    "WalletViewModel",
                                    "Ignoring background subscription loss; foreground resume will verify the base connection",
                                )
                            }
                            return@collect
                        }

                        // Subscription socket died, but the bridge/direct sockets
                        // may still be alive (and mid-sync). Verify before teardown.
                        val alive =
                            probeServerConnection(
                                timeoutMs = HEARTBEAT_PING_TIMEOUT_MS,
                                socketTimeoutMs = HEARTBEAT_PING_SOCKET_TIMEOUT_MS,
                                lockTimeoutMs = HEARTBEAT_PING_LOCK_TIMEOUT_MS,
                            )

                        if (alive) {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.d(
                                    "WalletViewModel",
                                    "Subscription socket lost but base connection is still alive; restarting subscriptions",
                                )
                            }
                            launchSubscriptions(reason = "recovery")
                        } else {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w(
                                    "WalletViewModel",
                                    "Subscription loss confirmed a full connection loss; starting reconnect flow",
                                )
                            }
                            handleConnectionLost()
                        }
                    }
                }
            }
        }
    }

    private fun clearDerivedWalletSnapshots() {
        clearLargeDerivedWalletSnapshots()
        _allAddresses.value = Triple(emptyList(), emptyList(), emptyList())
        _addressLabels.value = emptyMap()
        _transactionLabels.value = emptyMap()
        _walletLastFullSyncTimes.value = emptyMap()
        _sendRecipientIsSelfTransfer.value = false
    }

    private fun clearLargeDerivedWalletSnapshots() {
        addressRefreshJob?.cancel()
        _allUtxos.value = emptyList()
        _allAddresses.value = Triple(emptyList(), emptyList(), emptyList())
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
        viewModelScope.launch(Dispatchers.IO) {
            refreshUtxoSnapshot()
        }
        refreshAddressBook()
    }

    private fun refreshAddressBook() {
        addressRefreshJob?.cancel()
        addressRefreshJob =
            viewModelScope.launch(Dispatchers.IO) {
                if (_allAddresses.value.first.isEmpty() && _allAddresses.value.second.isEmpty() && _allAddresses.value.third.isEmpty()) {
                    _allAddresses.value = repository.getAddressPreview(ADDRESS_BOOK_PREVIEW_SIZE)
                }
                val addresses = repository.getAllAddresses()
                _allAddresses.value = addresses
            }
    }

    private fun refreshLabelSnapshots() {
        labelRefreshJob?.cancel()
        labelRefreshJob =
            viewModelScope.launch(Dispatchers.IO) {
                _addressLabels.value = repository.getAllAddressLabels()
                _transactionLabels.value = repository.getAllTransactionLabels()
            }
    }

    private fun refreshWalletLastFullSyncTimes() {
        syncTimesRefreshJob?.cancel()
        syncTimesRefreshJob =
            viewModelScope.launch(Dispatchers.IO) {
                val walletIds = walletState.value.wallets.map { it.id }
                _walletLastFullSyncTimes.value =
                    walletIds.associateWith { walletId ->
                        repository.getLastFullSyncTime(walletId)
                    }
            }
    }

    private suspend fun refreshWalletLastFullSyncTime(walletId: String?) {
        val resolvedWalletId = walletId ?: return
        val lastFullSyncTime =
            withContext(Dispatchers.IO) {
                repository.getLastFullSyncTime(resolvedWalletId)
            }
        _walletLastFullSyncTimes.value =
            _walletLastFullSyncTimes.value.toMutableMap().apply {
                put(resolvedWalletId, lastFullSyncTime)
            }
    }

    private fun refreshCurrentWalletSnapshots() {
        refreshLabelSnapshots()
        refreshDerivedSnapshotsIfObserved()
    }

    private fun refreshActiveWalletSnapshotsIfNeeded(walletId: String) {
        if (walletId == repository.getActiveWalletId()) {
            refreshCurrentWalletSnapshots()
        }
    }

    /**
     * Verify the server is still alive after returning from background while
     * isConnected is still true (heartbeat may not have caught a drop yet).
     * If dead, reconnect immediately. If alive, restart the foreground heartbeat
     * and re-subscribe (the subscription socket likely died in background).
     */
    private suspend fun verifyConnectionOnForeground() {
        if (!isAppSessionUnlocked) return
        if (connectionJob?.isActive == true) return

        val alive =
            probeServerConnection(
                timeoutMs = FOREGROUND_RESUME_PING_TIMEOUT_MS,
                socketTimeoutMs = FOREGROUND_RESUME_PING_SOCKET_TIMEOUT_MS,
                lockTimeoutMs = FOREGROUND_RESUME_PING_LOCK_TIMEOUT_MS,
                allowReconnect = false,
            )

        if (!alive) {
            reconnectOnForeground()
        } else {
            startHeartbeat()
            launchSubscriptions(reason = "foreground_resume")
        }
    }

    private suspend fun probeServerConnection(
        timeoutMs: Long,
        socketTimeoutMs: Int,
        lockTimeoutMs: Long,
        allowReconnect: Boolean = true,
    ): Boolean =
        withTimeoutOrNull(timeoutMs.milliseconds) {
            withContext(Dispatchers.IO) {
                repository.pingServer(
                    socketTimeoutMs = socketTimeoutMs,
                    lockTimeoutMs = lockTimeoutMs,
                    allowReconnect = allowReconnect,
                )
            }
        } ?: false

    /**
     * Silent reconnect after returning from background with a dead connection.
     * Shows "Connecting" status in UI.
     */
    private suspend fun reconnectOnForeground() {
        if (!isAppSessionUnlocked) return
        if (repository.isUserDisconnected()) return
        if (!repository.hasUserSelectedElectrumServer()) return
        if (connectionJob?.isActive == true) return
        val config = repository.getElectrumConfig() ?: return

        stopReconnectRetry()
        stopHeartbeat()
        _uiState.value = _uiState.value.copy(isConnecting = true, isConnected = false)

        val needsTor = config.useTor || config.isOnionAddress()

        if (needsTor) {
            // Trust-but-verify like ensureTorReadyForBitcoin - a stale CONNECTED
            // (SOCKS died while status stayed up) must re-bootstrap instead of
            // failing the server connect below.
            val warm = torManager.isReady() && torManager.awaitReady(TOR_READY_VERIFY_TIMEOUT_MS)
            if (!warm) {
                torManager.start()
                if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                    val msg =
                        if (torState.value.status == TorStatus.ERROR) {
                            "Tor failed to start - ${torState.value.statusMessage}"
                        } else {
                            "Tor connection timed out"
                        }
                    _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false)
                    _events.emit(WalletEvent.Error(msg))
                    return
                }
                delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
            }
        }

        val timeoutMs = if (needsTor) CONNECTION_TIMEOUT_TOR_MS else CONNECTION_TIMEOUT_CLEARNET_MS
        val result =
            withTimeoutOrNull(timeoutMs.milliseconds) {
                repository.connectToElectrum(config)
            }

        when (result) {
            is WalletResult.Success<*> -> {
                _uiState.value =
                    _uiState.value.copy(
                        isConnecting = false,
                        isConnected = true,
                        electrumBannerDismissed = false,
                    )
                startHeartbeat()
                launchSubscriptions(reason = "foreground_reconnect")
            }
            is WalletResult.Error -> {
                _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false)
                _events.emit(WalletEvent.Error(result.message))
                startReconnectRetry()
            }
            else -> {
                _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false)
                _events.emit(WalletEvent.Error("Connection lost"))
                startReconnectRetry()
            }
        }
    }

    /**
     * Refresh the servers state from storage
     */
    private fun refreshServersState() {
        ensureElectrumServerSelectionMigrated()
        _serversState.value =
            ServersState(
                servers = repository.getAllElectrumServers(),
                activeServerId = repository.getActiveServerId(),
                hasUserSelectedServer = repository.hasUserSelectedElectrumServer(),
            )
    }

    /**
     * Existing installs that already have an active Electrum server should keep
     * auto-connecting. Only installs with no selected server stay offline until connect.
     */
    private fun ensureElectrumServerSelectionMigrated() {
        if (repository.hasUserSelectedElectrumServer()) return
        if (repository.getActiveServerId() != null) {
            repository.setUserSelectedElectrumServer(true)
        }
    }

    /**
     * Import a wallet with full configuration
     */
    fun importWallet(config: WalletImportConfig) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            when (val result = repository.importWallet(config)) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    _initialSyncComplete.value = false
                    _events.emit(WalletEvent.WalletImported)

                    if (_uiState.value.isConnected) {
                        if (repository.isWatchAddressWallet()) {
                            when (val syncResult = repository.syncWatchAddress(repository.getActiveWalletId() ?: return@launch)) {
                                is WalletResult.Success -> {
                                    refreshWalletLastFullSyncTime(repository.getActiveWalletId())
                                    _events.emit(WalletEvent.SyncCompleted)
                                }
                                is WalletResult.Error -> _events.emit(WalletEvent.Error(syncResult.message))
                            }
                            _initialSyncComplete.value = true
                        } else {
                            launchSubscriptions(reason = "wallet import")
                        }
                    } else {
                        _initialSyncComplete.value = true
                    }
                }
                is WalletResult.Error -> {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Generate a new wallet with a fresh BIP39 mnemonic.
     * Uses BDK's Mnemonic constructor which sources entropy from the platform's
     * cryptographically secure random number generator (getrandom on Linux/Android).
     */
    fun generateWallet(config: WalletImportConfig) {
        val tip = repository.currentTipHeightForScan()
        importWallet(
            config.copy(
                birthdayHeight = config.birthdayHeight ?: tip,
                isFreshlyGenerated = true,
            ),
        )
    }

    fun importLiquidWatchOnlyWallet(name: String, ctDescriptor: String, gapLimit: Int) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = repository.importLiquidWatchOnlyWallet(name, ctDescriptor, gapLimit)) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    _events.emit(WalletEvent.WalletImported)
                }
                is WalletResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = result.message)
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    fun createLightningNodeWallet(
        name: String,
        config: LightningNodeConfig,
        navigateToWallet: Boolean = true,
    ) {
        viewModelScope.launch {
            createLightningNodeWalletNow(name, config, navigateToWallet)
        }
    }

    /**
     * Create a standalone Lightning Node wallet. When [navigateToWallet] is false the form can
     * stay open so the user can immediately add another node connection.
     */
    suspend fun createLightningNodeWalletNow(
        name: String,
        config: LightningNodeConfig,
        navigateToWallet: Boolean = true,
    ): WalletResult<String> {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        return when (val result = repository.createLightningNodeWallet(name, config)) {
            is WalletResult.Success -> {
                _uiState.value = _uiState.value.copy(isLoading = false)
                if (navigateToWallet) {
                    _events.emit(WalletEvent.WalletImported)
                } else {
                    _events.emit(WalletEvent.LightningNodeWalletCreated(result.data, name.trim()))
                }
                result
            }
            is WalletResult.Error -> {
                _uiState.value = _uiState.value.copy(isLoading = false, error = result.message)
                _events.emit(WalletEvent.Error(result.message))
                result
            }
        }
    }

    /**
     * Connect to an Electrum server
     * Automatically enables/disables Tor based on server type
     */
    fun connectToElectrum(config: ElectrumConfig) {
        if (!isAppSessionUnlocked) return
        // Lightning Node wallets do not use Electrum for Layer 1.
        if (isActiveLightningNodeWallet()) {
            disconnectBitcoinForLightningNodeWallet()
            return
        }
        val serverRequiresTor = config.useTor || config.isOnionAddress()
        val previousJob = connectionJob
        val epoch = ++bitcoinConnectionEpoch
        updateBitcoinTorStateForServer(serverRequiresTor)
        stopHeartbeat()
        stopReconnectRetry()
        repository.setUserDisconnected(false)
        repository.setUserSelectedElectrumServer(true)
        _uiState.value =
            _uiState.value.copy(
                isConnecting = true,
                isConnected = false,
                error = null,
                serverVersion = null,
                electrumBannerDismissed = false,
            )
        connectionJob =
            viewModelScope.launch {
                val thisJob = currentCoroutineContext()[Job] ?: return@launch

                try {
                    if (!prepareBitcoinServerSwitch(epoch, previousJob)) return@launch
                    if (!ensureTorReadyForBitcoin(serverRequiresTor, epoch)) return@launch

                    // Connect with timeout
                    val timeoutMs = if (serverRequiresTor) CONNECTION_TIMEOUT_TOR_MS else CONNECTION_TIMEOUT_CLEARNET_MS
                    val result =
                        withTimeoutOrNull(timeoutMs.milliseconds) {
                            repository.connectToElectrum(config)
                        }

                    if (epoch != bitcoinConnectionEpoch) return@launch

                    when (result) {
                        null -> {
                            // Update UI immediately - don't wait for disconnect IO
                            _uiState.value =
                                _uiState.value.copy(
                                    isConnecting = false,
                                    isConnected = false,
                                    error = "Connection timed out",
                                )
                            _events.emit(WalletEvent.Error("Connection timed out"))
                            launch(Dispatchers.IO) { repository.disconnect() }
                            if (_autoSwitchServer.value) attemptAutoSwitch()
                        }
                        is WalletResult.Success<*> -> {
                            _uiState.value =
                                _uiState.value.copy(
                                    isConnecting = false,
                                    isConnected = true,
                                    electrumBannerDismissed = false,
                                    serverVersion = null,
                                )
                            refreshServersState()
                            _events.emit(WalletEvent.Connected)
                            val serverVersion =
                                withContext(Dispatchers.IO) {
                                    repository.getServerVersion()
                                }
                            _uiState.value = _uiState.value.copy(serverVersion = serverVersion)
                            // Electrum fees need a live client; HTTP sources already raced unlock.
                            if (secureStorage.getFeeSource() == SecureStorage.FEE_SOURCE_ELECTRUM) {
                                fetchFeeEstimates(force = true)
                            }
                            startHeartbeat()
                            // Smart sync + real-time subscriptions (Sparrow-style).
                            // Runs in the background - does NOT block the connection
                            // flow. Creates a third upstream socket for push
                            // notifications. Over Tor this takes 3-10s extra.
                            launchSubscriptions(reason = "connect")
                        }
                        is WalletResult.Error -> {
                            _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false)
                            // Check the full cause chain for TOFU exceptions.
                            // SSLSocket.startHandshake() wraps TrustManager exceptions
                            // in SSLHandshakeException, so we need to unwrap.
                            val firstUse = result.exception?.findCause<CertificateFirstUseException>()
                            val mismatch = result.exception?.findCause<CertificateMismatchException>()
                            when {
                                firstUse != null -> {
                                    _certDialogState.value =
                                        CertDialogState(
                                            certInfo = firstUse.certInfo,
                                            isFirstUse = true,
                                            pendingConfig = config,
                                        )
                                }
                                mismatch != null -> {
                                    _certDialogState.value =
                                        CertDialogState(
                                            certInfo = mismatch.certInfo,
                                            isFirstUse = false,
                                            oldFingerprint = mismatch.storedFingerprint,
                                            pendingConfig = config,
                                        )
                                }
                                else -> {
                                    _uiState.value = _uiState.value.copy(error = result.message)
                                    _events.emit(WalletEvent.Error(result.message))
                                    if (_autoSwitchServer.value) attemptAutoSwitch()
                                }
                            }
                        }
                    }
                } finally {
                    if (connectionJob === thisJob) {
                        connectionJob = null
                    }
                }
            }
    }

    /**
     * Apply Tor enabled flag and start/stop the Tor service for the target server.
     * Called eagerly before waiting on a cancelled in-flight connect.
     */
    private fun updateBitcoinTorStateForServer(serverRequiresTor: Boolean) {
        // Payjoin-over-Tor is an external consumer: a clearnet Electrum server
        // must not tear the daemon down while a payjoin receive still needs it
        // (stopping mid-bootstrap destroys the native daemon under its own
        // thread - the destroyed-mutex SIGABRT).
        val otherNeedsTor =
            isFeeSourceOnion() || isPriceSourceOnion() || isPayjoinTorRequired() ||
                repository.hasTorBoundPayjoinSessions()
        if (serverRequiresTor) {
            torStopGraceJob?.cancel()
            torStopGraceJob = null
            secureStorage.setTorEnabled(true)
        } else {
            secureStorage.setTorEnabled(false)
            if (!shouldKeepTorRunningForBitcoin(otherNeedsTor)) {
                when (torState.value.status) {
                    TorStatus.STARTING, TorStatus.CONNECTING -> {
                        // An abandoned bootstrap is not a warm daemon - tear it down now
                        // instead of leaving it racing the clearnet connection.
                        torStopGraceJob?.cancel()
                        torStopGraceJob = null
                        torManager.stop()
                    }
                    else -> scheduleTorStopAfterGrace()
                }
            } else {
                torStopGraceJob?.cancel()
                torStopGraceJob = null
            }
        }
    }

    /**
     * Tear down the Tor daemon after a grace period instead of instantly.
     * Rapid Tor↔clearnet server switches otherwise force a cold re-bootstrap
     * on every return to Tor (slow over VPN, occasionally stuck in STARTING
     * with the indicator on standby). Routing is per-connection, so an idling
     * daemon carries no traffic while warm. The stop is only deferred, never
     * skipped - the job fires once after TOR_STOP_GRACE_MS and stops Tor unless
     * a Tor-requiring consumer appeared meanwhile.
     */
    private fun scheduleTorStopAfterGrace() {
        torStopGraceJob?.cancel()
        torStopGraceJob =
            viewModelScope.launch {
                delay(TOR_STOP_GRACE_MS.milliseconds)
                if (!shouldKeepTorRunning()) {
                    torManager.stop()
                }
                torStopGraceJob = null
            }
    }

    private suspend fun prepareBitcoinServerSwitch(epoch: Int, previousJob: Job?): Boolean {
        if (epoch != bitcoinConnectionEpoch) return false
        withContext(Dispatchers.IO) {
            repository.abortActiveElectrumConnection()
        }
        previousJob?.cancel()
        previousJob?.cancelAndJoin()
        if (epoch != bitcoinConnectionEpoch) return false
        withContext(Dispatchers.IO) {
            repository.disconnect()
        }
        return epoch == bitcoinConnectionEpoch
    }

    private suspend fun ensureTorReadyForBitcoin(serverRequiresTor: Boolean, epoch: Int): Boolean {
        if (!serverRequiresTor) return epoch == bitcoinConnectionEpoch
        if (torManager.isReady()) {
            // Trust-but-verify - CONNECTED can be stale (SOCKS died while the
            // status stayed CONNECTED). awaitReady probes the SOCKS port and
            // kicks a restart when unreachable.
            if (torManager.awaitReady(TOR_READY_VERIFY_TIMEOUT_MS)) {
                return epoch == bitcoinConnectionEpoch
            }
            // Probe failed - fall through to a full bootstrap below.
            // TorManager already stopped/restarted on unreachable SOCKS.
        }
        torManager.start()
        if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
            val msg =
                if (torState.value.status == TorStatus.ERROR) {
                    "Tor failed to start - ${torState.value.statusMessage}"
                } else {
                    "Tor connection timed out"
                }
            _uiState.value = _uiState.value.copy(isConnecting = false, error = msg)
            _events.emit(WalletEvent.Error(msg))
            return false
        }
        if (epoch != bitcoinConnectionEpoch) return false
        delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
        return epoch == bitcoinConnectionEpoch
    }

    /**
     * Quick sync wallet with the blockchain (revealed addresses only)
     * Used by balance screen refresh
     */
    fun sync() {
        viewModelScope.launch {
            // Watch address wallets use Electrum-only sync
            if (repository.isWatchAddressWallet()) {
                val activeId = repository.getActiveWalletId() ?: return@launch
                when (val result = repository.syncWatchAddress(activeId)) {
                    is WalletResult.Success -> {
                        refreshWalletLastFullSyncTime(activeId)
                        _events.emit(WalletEvent.SyncCompleted)
                    }
                    is WalletResult.Error -> _events.emit(WalletEvent.Error(result.message))
                }
                return@launch
            }
            // A user-initiated refresh must bypass the status pre-check. Empty statuses from
            // older cache snapshots may not include a just-funded receive address.
            when (val result = repository.sync(force = true)) {
                is WalletResult.Success -> {
                    refreshWalletLastFullSyncTime(repository.getActiveWalletId())
                    _events.emit(WalletEvent.SyncCompleted)
                }
                is WalletResult.Error -> {
                    // Mutex skip is not a real error - another sync is already
                    // running and will deliver the result. Silently ignore it.
                    if (!result.message.contains("already in progress")) {
                        _events.emit(WalletEvent.Error(result.message))
                    }
                }
            }
        }
    }

    /**
     * Attempt to connect to the next available saved server (round-robin).
     * Skips the currently active (failed) server and tries each remaining
     * server once. Stops on first successful connection.
     */
    private fun attemptAutoSwitch() {
        viewModelScope.launch {
            val currentId = _serversState.value.activeServerId
            val servers = _serversState.value.servers
            if (servers.size < 2) return@launch

            // Build candidate list - all servers except the one that just failed
            val candidates = servers.filter { it.id != currentId && it.id != null }
            if (candidates.isEmpty()) return@launch

            for (candidate in candidates) {
                val id = candidate.id ?: continue
                // connectToServer updates UI state, starts background sync, etc.
                connectToServer(id)
                // Wait for connection attempt to finish
                connectionJob?.join()
                if (_uiState.value.isConnected) {
                    _events.emit(WalletEvent.Error("Auto-switched to ${candidate.displayName()}"))
                    return@launch
                }
            }
            // All candidates failed
            _events.emit(WalletEvent.Error("Auto-switch failed - no reachable servers"))
        }
    }

    /**
     * Cheap freshness fallback for when push subscriptions are not live.
     *
     * The L1 refresh path is subscription-driven, so when the subscription
     * socket cannot be established (common over Tor) or dies without being
     * noticed, nothing else refreshes the wallet for the rest of the session.
     * This watchdog keeps push updates honest: while connected it verifies
     * that a collector is running on a live subscription socket, and if not it
     * periodically re-establishes subscriptions (which also runs a
     * change-detected sync) and polls in between.
     *
     * It holds no locks and only does network work while subscriptions are
     * down. The healthy path is a single job-state check per interval.
     */
    private fun startRefreshWatchdog() {
        if (isAppInBackground && !isBackgroundKeepAliveActive()) return
        if (refreshWatchdogJob?.isActive == true) return
        refreshWatchdogJob?.cancel()
        refreshWatchdogJob =
            viewModelScope.launch {
                var unhealthyCycles = 0
                while (true) {
                    delay(REFRESH_WATCHDOG_INTERVAL_MS.milliseconds)
                    if (!_uiState.value.isConnected) break
                    if (_uiState.value.isConnecting || connectionJob?.isActive == true) continue
                    if (walletState.value.isSyncing || walletState.value.isFullSyncing) continue
                    if (fullSyncJob?.isActive == true) continue
                    // Provider-only wallets have no L1 BDK wallet to refresh.
                    val activeWallet = walletState.value.activeWallet
                    if (activeWallet?.walletKind == WalletKind.LIGHTNING_NODE ||
                        activeWallet?.derivationPath == "liquid_ct"
                    ) {
                        continue
                    }

                    val live =
                        withContext(Dispatchers.IO) {
                            repository.hasLiveSubscriptions()
                        }
                    if (live) {
                        unhealthyCycles = 0
                        continue
                    }

                    unhealthyCycles++
                    val attemptResubscribe =
                        unhealthyCycles == 1 ||
                            unhealthyCycles % REFRESH_WATCHDOG_RESUBSCRIBE_CYCLES == 0
                    when (
                        val result =
                            withContext(Dispatchers.IO) {
                                if (attemptResubscribe) {
                                    repository.startRealTimeSubscriptions()
                                } else {
                                    // Cheap freshness poll - the pre-check on the
                                    // direct socket returns immediately when
                                    // nothing changed.
                                    repository.sync()
                                }
                            }
                    ) {
                        WalletRepository.SubscriptionResult.FAILED -> {
                            // Push path is unusable right now - fall back to a
                            // one-shot sync so the balance still advances.
                            withContext(Dispatchers.IO) { repository.sync() }
                        }
                        is WalletResult.Error -> {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.d(
                                    TAG,
                                    "Refresh watchdog poll failed - ${result.message}",
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            }
    }

    private fun stopRefreshWatchdog() {
        refreshWatchdogJob?.cancel()
        refreshWatchdogJob = null
    }

    /**
     * Start a lightweight heartbeat loop that pings the server via the proxy's
     * direct socket. Does NOT hold the sync mutex, so it runs independently of
     * background sync.
     *
     * Adaptive cadence - while pings succeed we sleep [HEARTBEAT_INTERVAL_MS]
     * (60s) - cheap enough to double as a TCP keep-alive against idle-timeout
     * servers. After the first failed ping we drop to
     * [HEARTBEAT_RETRY_INTERVAL_MS] (15s) so we confirm a genuine drop quickly
     * while still requiring [HEARTBEAT_MAX_FAILURES] consecutive failures to
     * avoid false positives from transient Tor/cellular blips. Worst-case
     * detection is ~90s from the first failure instead of ~3min.
     */
    private fun startHeartbeat() {
        // In background, only keep pinging when the foreground keep-alive
        // service is active - otherwise Android will likely suspend the
        // process and the ping is wasted. With keep-alive on, the ping also
        // doubles as a TCP keep-alive to prevent idle-timeout disconnects.
        if (isAppInBackground && !isBackgroundKeepAliveActive()) return
        // The watchdog shares the heartbeat lifecycle. Start it before the
        // early return so it is never left dead while the heartbeat is running.
        startRefreshWatchdog()
        if (heartbeatJob?.isActive == true) return
        heartbeatJob?.cancel()
        var consecutiveFailures = 0
        heartbeatJob =
            viewModelScope.launch {
                while (true) {
                    val interval =
                        if (consecutiveFailures == 0) {
                            HEARTBEAT_INTERVAL_MS
                        } else {
                            HEARTBEAT_RETRY_INTERVAL_MS
                        }
                    delay(interval.milliseconds)
                    if (!_uiState.value.isConnected) break

                    // Ping with a hard timeout so a blocking socket read
                    // can't stall detection beyond HEARTBEAT_PING_TIMEOUT_MS.
                    val alive =
                        withTimeoutOrNull(HEARTBEAT_PING_TIMEOUT_MS.milliseconds) {
                            withContext(Dispatchers.IO) {
                                repository.pingServer()
                            }
                        } ?: false

                    if (alive) {
                        consecutiveFailures = 0
                    } else {
                        consecutiveFailures++
                        if (consecutiveFailures >= HEARTBEAT_MAX_FAILURES) {
                            // Mid-sync failures are expected on a slow circuit;
                            // reset instead of tearing down the transport.
                            if (walletState.value.isSyncing || walletState.value.isFullSyncing) {
                                consecutiveFailures = 0
                                continue
                            }
                            // Only stop pinging when the loss was actually
                            // handled. An early-declined loss (auto-switch
                            // already in flight, backgrounded, etc.) must not
                            // kill the heartbeat for the rest of the session.
                            if (handleConnectionLost()) break
                            consecutiveFailures = 0
                        }
                    }
                }
            }
    }

    /**
     * Stop the heartbeat loop.
     */
    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        stopRefreshWatchdog()
    }

    private fun stopReconnectRetry() {
        reconnectRetryJob?.cancel()
        reconnectRetryJob = null
    }

    /**
     * React to a confirmed connection loss (from subscription EOF or heartbeat).
     * Tears down the dead connection, attempts auto-switch, and falls back to
     * an exponential-backoff retry loop to the same server.
     *
     * @return true when the loss was handled and the transport was torn down;
     *   false when the call declined (already reconnecting, backgrounded without
     *   keep-alive, mid-sync) and the caller should keep its own loop alive.
     */
    private suspend fun handleConnectionLost(): Boolean {
        if (repository.isUserDisconnected()) return false
        // With the foreground keep-alive service on, self-heal in background
        // too; otherwise defer to the next foreground resume so we don't
        // burn battery retrying against a suspended process.
        if (isAppInBackground && !isBackgroundKeepAliveActive()) return false
        if (_uiState.value.isConnecting || connectionJob?.isActive == true) return false
        if (!_uiState.value.isConnected) return false
        if (walletState.value.isSyncing || walletState.value.isFullSyncing || fullSyncJob?.isActive == true) return false

        stopHeartbeat()
        stopReconnectRetry()

        // The heartbeat calls this from inside the job stopped above, so the
        // teardown must run uncancellable - otherwise its own cancellation
        // aborts the disconnect and leaves the state claiming it is connected.
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) { repository.disconnect() }
            _uiState.value = _uiState.value.copy(isConnected = false)
            _events.emit(WalletEvent.Error("Server connection lost"))

            var reconnected = false
            val servers = _serversState.value.servers
            if (_autoSwitchServer.value && servers.size >= 2) {
                attemptAutoSwitch()
                connectionJob?.join()
                reconnected = _uiState.value.isConnected
            }
            if (!reconnected) startReconnectRetry()
        }
        return true
    }

    /**
     * Exponential-backoff retry loop - reconnects to the last-used server
     * after a connection loss when auto-switch is unavailable or failed.
     * Delays - 5s, 10s, 20s, 40s, 60s, 60s, ... (capped), max 10 attempts.
     */
    private fun startReconnectRetry() {
        if (reconnectRetryJob?.isActive == true) return
        if (repository.isUserDisconnected()) return
        if (!repository.hasUserSelectedElectrumServer()) return
        reconnectRetryJob =
            viewModelScope.launch {
                val config = repository.getElectrumConfig() ?: return@launch
                var attempt = 0
                while (attempt < RECONNECT_MAX_ATTEMPTS) {
                    val delayMs = (RECONNECT_BASE_DELAY_MS shl attempt)
                        .coerceAtMost(RECONNECT_MAX_DELAY_MS)
                    delay(delayMs.milliseconds)

                    if (_uiState.value.isConnected) return@launch
                    if (repository.isUserDisconnected()) return@launch
                    if (!repository.hasUserSelectedElectrumServer()) return@launch

                    attempt++
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d(
                            "WalletViewModel",
                            "Reconnect retry $attempt/$RECONNECT_MAX_ATTEMPTS",
                        )
                    }

                    connectToElectrum(config)
                    connectionJob?.join()

                    if (_uiState.value.isConnected) return@launch
                }
            }
    }

    /**
     * Launch real-time subscriptions in the background (fire-and-forget).
     *
     * Creates a third upstream socket for Electrum push notifications.
     * Over Tor this takes 3-10s to establish the circuit, so it MUST NOT
     * block the connection flow. If subscriptions fail (e.g., Tor circuit
     * doesn't establish), the refresh watchdog polls as the fallback.
     *
     * Also handles the initial sync - if needsFullSync is set (first import),
     * runs full sync first. Otherwise compares subscription statuses to
     * persisted cache and only syncs if changes were detected.
     */
    private fun launchSubscriptions(reason: String = "startup") {
        // Coming back from the background, or recovering after the push socket
        // died, must always re-verify: pushes may have been missed while the
        // process was suspended or the listener was down.
        val forceStatusCheck = reason == "foreground_resume" || reason == "recovery"
        viewModelScope.launch {
            val subResult =
                withContext(Dispatchers.IO) {
                    repository.startRealTimeSubscriptions(force = forceStatusCheck)
                }
            when (subResult) {
                WalletRepository.SubscriptionResult.SYNCED,
                WalletRepository.SubscriptionResult.FULL_SYNCED,
                -> {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d(
                            "WalletViewModel",
                            "Realtime subscriptions active ($reason, result=$subResult)",
                        )
                    }
                    refreshWalletLastFullSyncTime(repository.getActiveWalletId())
                    _events.emit(WalletEvent.SyncCompleted)
                }
                WalletRepository.SubscriptionResult.NO_CHANGES -> {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d(
                            "WalletViewModel",
                            "Realtime subscriptions active ($reason, no sync needed)",
                        )
                    }
                }
                WalletRepository.SubscriptionResult.FAILED -> {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.w(
                            "WalletViewModel",
                            "Realtime subscriptions failed ($reason); falling back to one-shot sync",
                        )
                    }
                    // Subscription socket failed (common over Tor).
                    // The refresh watchdog keeps polling while push updates are
                    // unavailable; run a sync now so the wallet is current
                    // immediately.
                    when (val syncResult = repository.sync()) {
                        is WalletResult.Success -> {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.d(
                                    "WalletViewModel",
                                    "One-shot sync fallback succeeded after subscription failure ($reason)",
                                )
                            }
                            refreshWalletLastFullSyncTime(repository.getActiveWalletId())
                            _events.emit(WalletEvent.SyncCompleted)
                        }
                        is WalletResult.Error -> {
                            if (!syncResult.message.contains("already in progress")) {
                                _events.emit(WalletEvent.Error(syncResult.message))
                            }
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w(
                                    "WalletViewModel",
                                    "One-shot sync fallback failed after subscription failure ($reason) - ${syncResult.message}",
                                )
                            }
                        }
                    }
                }
            }
            _initialSyncComplete.value = true
        }
    }

    /**
     * Full sync for a specific wallet (address discovery scan).
     * Used by Manage Wallets screen for manual full rescan.
     * If the wallet is not active, switches to it first.
     */
    fun fullSync(walletId: String) {
        fullSyncJob?.cancel()
        fullSyncCancelRequested = false
        val newJob =
            viewModelScope.launch {
                _syncingWalletId.value = walletId
                val previousActiveWalletId = repository.getActiveWalletId()
                val targetWallet =
                    repository.getWalletMetadata(walletId)
                        ?: run {
                            _events.emit(WalletEvent.Error("Wallet not found"))
                            return@launch
                        }
                if (targetWallet.walletKind == WalletKind.LIGHTNING_NODE) {
                    _initialSyncComplete.value = true
                    return@launch
                }
                val shouldRestorePreviousWallet =
                    previousActiveWalletId != null && previousActiveWalletId != walletId
                var switchedWalletForSync = false

                try {
                    // Switch to the wallet if it's not already active
                    if (shouldRestorePreviousWallet) {
                        when (val switchResult = repository.switchWallet(walletId)) {
                            is WalletResult.Success -> {
                                switchedWalletForSync = true
                            }
                            is WalletResult.Error -> {
                                _events.emit(WalletEvent.Error(switchResult.message))
                                return@launch
                            }
                        }
                    }

                    // Watch address wallets use Electrum-only sync
                    val result =
                        if (targetWallet.isWatchOnly && targetWallet.derivationPath == "single") {
                            repository.syncWatchAddress(walletId)
                        } else {
                            repository.requestFullSync(walletId)
                        }

                    if (fullSyncCancelRequested) return@launch

                    when (result) {
                        is WalletResult.Success -> {
                            refreshWalletLastFullSyncTimes()
                            _events.emit(WalletEvent.SyncCompleted)
                        }
                        is WalletResult.Error -> {
                            _events.emit(WalletEvent.Error(result.message))
                        }
                    }
                } catch (_: CancellationException) {
                    // User cancelled the manual full sync.
                } finally {
                    if (switchedWalletForSync) {
                        restoreActiveWalletAfterManualFullSync(
                            previousActiveWalletId = previousActiveWalletId,
                            syncedWalletId = walletId,
                        )
                    }
                    _syncingWalletId.value = null
                    if (fullSyncJob === currentCoroutineContext()[Job]) {
                        fullSyncJob = null
                    }
                    fullSyncCancelRequested = false
                }
            }
        fullSyncJob = newJob
    }

    private suspend fun restoreActiveWalletAfterManualFullSync(
        previousActiveWalletId: String?,
        syncedWalletId: String,
    ) {
        if (previousActiveWalletId == null || previousActiveWalletId == syncedWalletId) return

        withContext(NonCancellable) {
            if (repository.getActiveWalletId() != syncedWalletId) return@withContext

            when (val restoreResult = repository.switchWallet(previousActiveWalletId)) {
                is WalletResult.Success -> {
                    refreshCurrentWalletSnapshots()
                    refreshWalletLastFullSyncTimes()
                    if (_uiState.value.isConnected) {
                        if (repository.isWatchAddressWallet()) {
                            _initialSyncComplete.value = true
                        } else {
                            launchSubscriptions()
                        }
                    } else {
                        _initialSyncComplete.value = true
                    }
                }
                is WalletResult.Error -> {
                    _events.emit(
                        WalletEvent.Error(
                            "Synced wallet, but couldn't restore the previous selection - ${restoreResult.message}",
                        ),
                    )
                }
            }
        }
    }

    fun cancelFullSync() {
        val serverId = _serversState.value.activeServerId ?: repository.getActiveServerId()
        val jobToCancel = fullSyncJob
        fullSyncCancelRequested = true
        fullSyncJob = null
        _syncingWalletId.value = null
        stopHeartbeat()
        _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false, serverVersion = null, error = null)
        viewModelScope.launch(Dispatchers.IO) {
            repository.abortActiveFullSync()
            jobToCancel?.cancelAndJoin()
            repository.setUserDisconnected(false)
            if (serverId != null) {
                withContext(Dispatchers.Main) {
                    connectToServer(serverId)
                }
            }
        }
    }

    /**
     * Get a new receiving address
     */
    fun getNewAddress() {
        viewModelScope.launch {
            when (val result = repository.getNewAddress()) {
                is WalletResult.Success -> {
                    refreshDerivedSnapshotsIfObserved()
                    _events.emit(WalletEvent.AddressGenerated(result.data))
                }
                is WalletResult.Error -> {
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Save a label for an address
     */
    fun getSilentPaymentReceiveMode(): Boolean = repository.getSilentPaymentReceiveMode()

    fun setSilentPaymentReceiveMode(enabled: Boolean) {
        if (enabled) {
            payjoinState.value.activeReceiverSession
                ?.takeIf { !it.status.isTerminal }
                ?.let { session -> cancelPayjoinReceiverSession(session.sessionId) }
        }
        repository.setSilentPaymentReceiveMode(enabled)
        // Enabling must not wait for the next heartbeat: start the scan and
        // resolve the server capability now so the receive screen can warn
        // immediately when the server cannot scan Silent Payments.
        if (enabled) {
            viewModelScope.launch { repository.refreshSilentPaymentStateNow() }
        }
    }

    /** Probe the connected server's Silent Payments support on demand. */
    fun refreshSilentPaymentCapability() {
        viewModelScope.launch { repository.refreshSilentPaymentCapability() }
    }

    fun hasAcknowledgedSilentPaymentScanDisclosure(): Boolean =
        repository.hasAcknowledgedSilentPaymentScanDisclosure()

    fun acknowledgeSilentPaymentScanDisclosure() {
        repository.acknowledgeSilentPaymentScanDisclosure()
    }

    /** Lowest height a Silent Payments scan may start from. */
    fun getSpScanStartMinHeight(): Int = repository.spScanStartMinHeight()

    /** Best-known chain tip for defaulting the scan-start picker. */
    fun getSpScanTipHeight(): Int? = repository.currentTipHeightForScan()

    fun getWalletBirthdayHeight(walletId: String): Int? = repository.getWalletBirthdayHeight(walletId)

    fun getSilentPaymentLabels(): List<github.aeonbtc.ibiswallet.data.model.SilentPaymentLabel> =
        repository.getSilentPaymentLabels()

    fun addSilentPaymentLabel(
        name: String,
    ): WalletResult<github.aeonbtc.ibiswallet.data.model.SilentPaymentLabel> {
        val result = repository.addSilentPaymentLabel(name)
        if (result is WalletResult.Success) {
            viewModelScope.launch { repository.refreshSilentPaymentStateNow() }
        }
        return result
    }

    fun renameSilentPaymentLabel(
        label: Int,
        name: String,
    ): WalletResult<Unit> = repository.renameSilentPaymentLabel(label, name)

    fun deleteSilentPaymentLabel(label: Int): WalletResult<Unit> {
        val result = repository.deleteSilentPaymentLabel(label)
        if (result is WalletResult.Success) {
            viewModelScope.launch { repository.refreshSilentPaymentStateNow() }
        }
        return result
    }

    fun setWalletBirthdayHeight(
        walletId: String,
        height: Int?,
    ) {
        repository.setWalletBirthdayHeight(walletId, height)
    }

    /** Stored SP scan height for the active wallet (0 when never scanned). */
    fun getSilentPaymentScanStartHeight(): Int {
        val walletId = repository.getActiveWalletId() ?: return repository.spScanStartMinHeight()
        return repository.getSilentPaymentScanHeightForWallet(walletId)
    }

    /**
     * Apply a scan-start height for the active wallet (null = current tip)
     * and restart SP scanning from it.
     */
    fun setSilentPaymentScanStartHeight(height: Int?) {
        viewModelScope.launch {
            val walletId = repository.getActiveWalletId() ?: return@launch
            repository.rescanSilentPaymentsFromHeight(walletId, height)
        }
    }

    fun canReceiveSilentPaymentsForWallet(walletId: String): Boolean =
        repository.canReceiveSilentPayments(repository.getWalletMetadata(walletId))

    fun isSilentPaymentEnabledForWallet(walletId: String): Boolean =
        repository.isSilentPaymentEnabledForWallet(walletId)

    fun getSilentPaymentScanStartHeightForWallet(walletId: String): Int =
        repository.getSilentPaymentScanHeightForWallet(walletId)

    fun setSilentPaymentScanStartHeightForWallet(
        walletId: String,
        height: Int?,
    ) {
        viewModelScope.launch {
            repository.rescanSilentPaymentsFromHeight(walletId, height)
        }
    }

    fun saveAddressLabel(
        address: String,
        label: String,
    ) {
        repository.saveAddressLabel(address, label)
        patchAddressLabelInPlace(address, label.ifBlank { null })
        refreshLabelSnapshots()
    }

    /**
     * Delete a label for an address
     */
    fun deleteAddressLabel(address: String) {
        repository.deleteAddressLabel(address)
        patchAddressLabelInPlace(address, null)
        refreshLabelSnapshots()
    }

    /**
     * Update the in-memory address book with a changed label without re-deriving every
     * revealed address / re-scanning wallet outputs. Labels do not move addresses to Used;
     * only on-chain activity does. Labeled unused addresses stay in Receive/Change.
     */
    private fun patchAddressLabelInPlace(address: String, label: String?) {
        val (receive, change, used) = _allAddresses.value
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

        _allAddresses.value = Triple(
            patchedReceive.sortedBy { it.index },
            patchedChange.sortedBy { it.index },
            patchedUsed.sortedWith(compareBy<WalletAddress> { it.keychain }.thenBy { it.index }),
        )
    }

    /**
     * Get all address labels
     */
    fun getAllAddressLabels(): Map<String, String> {
        return _addressLabels.value
    }

    /**
     * Get all transaction labels
     */
    fun getAllTransactionLabels(): Map<String, String> {
        return _transactionLabels.value
    }

    /**
     * Save a label for a transaction
     */
    fun saveTransactionLabel(
        txid: String,
        label: String,
    ) {
        repository.saveTransactionLabel(txid, label)
        refreshLabelSnapshots()
    }

    fun deleteTransactionLabel(txid: String) {
        repository.deleteTransactionLabel(txid)
        refreshLabelSnapshots()
    }

    fun deleteTransactionFromHistory(txid: String) {
        repository.deleteTransactionFromHistory(txid)
    }

    fun deleteAllTransactionsFromHistory() {
        repository.deleteAllTransactionsFromHistory()
    }

    suspend fun searchTransactions(
        query: String,
        limit: Int,
    ): TransactionSearchResult =
        withContext(Dispatchers.IO) {
            repository.searchBitcoinTransactionTxids(
                query = query,
                limit = limit,
            )
        }

    /**
     * Get all addresses (receive, change, used)
     */
    fun getAllAddresses(): Triple<List<WalletAddress>, List<WalletAddress>, List<WalletAddress>> {
        return _allAddresses.value
    }

    /**
     * Get all UTXOs
     */
    fun getAllUtxos(): List<UtxoInfo> {
        return _allUtxos.value
    }

    /**
     * Signs an externally built PSBT (Spark exit CPFP set) with the active
     * hot L1 wallet. Used as the SDK CpfpSigner backend. [expectedOutpoints]
     * and [expectedScripts] bind the signature to the reviewed funding
     * selection; [expectedWalletId] binds it to the reviewed wallet.
     */
    suspend fun signExitCpfpPsbt(
        psbtBytes: ByteArray,
        expectedOutpoints: Set<String>,
        expectedScripts: Set<String>,
        expectedWalletId: String,
    ): ByteArray =
        repository.signExitCpfpPsbt(psbtBytes, expectedOutpoints, expectedScripts, expectedWalletId)

    /**
     * Exact-match destination check for Spark exits against the loaded L1
     * wallet network.
     */
    fun isValidAddressForWallet(address: String): Boolean =
        repository.isValidAddressForWallet(address)

    /** Sweep tool destination check, valid against the active wallet's network. */
    fun isValidSweepDestination(address: String): Boolean =
        repository.isValidSweepDestination(address)

    /** Active wallet id snapshot for Spark exit signer binding. */
    fun getActiveWalletIdForExit(): String =
        repository.getActiveWalletId()
            ?: throw IllegalStateException("No active wallet")

    /**
     * Raw scriptPubkey hex for one of our L1 addresses (exit funding input
     * description). Null when unknown.
     */
    fun fundingScriptHexForAddress(address: String): String? =
        repository.fundingScriptHexForAddress(address)

    /**
     * Refresh the UTXO list asynchronously on IO.
     * Called after freeze/unfreeze since that changes a local flag
     * that doesn't trigger a walletState emission.
     */
    fun refreshUtxos() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshUtxoSnapshot()
        }
    }

    /** Fee rate (economy) for dust flagging, or null when unknown. */
    private fun dustFeeRateOrNull(): Double? =
        (_feeEstimationState.value as? FeeEstimationResult.Success)?.estimates?.minimumFee

    /**
     * Refresh the UTXO snapshot with dust flagging.
     * Must run on Dispatchers.IO (disk + prefs reads).
     */
    private suspend fun refreshUtxoSnapshot() {
        _allUtxos.value = repository.getAllUtxos(dustFeeRateOrNull())
    }

    /**
     * Freeze/unfreeze a UTXO
     */
    fun setUtxoFrozen(
        outpoint: String,
        frozen: Boolean,
    ) {
        repository.setUtxoFrozen(outpoint, frozen)
        refreshUtxos()
    }

    // ==================== BIP 329 Labels ====================

    /**
     * Get label counts (address, transaction) for a wallet.
     */
    fun getLabelCounts(walletId: String): Pair<Int, Int> {
        return repository.getLabelCounts(walletId)
    }

    fun getBitcoinBip329LabelsContent(
        walletId: String,
        includeNetworkTag: Boolean = false,
    ): String {
        if (!includeNetworkTag) {
            return repository.exportBip329Labels(walletId)
        }

        val origin = repository.bip329OriginOrNull(walletId)
        return Bip329Labels.export(
            addressLabels = repository.getAllAddressLabelsForWallet(walletId),
            transactionLabels = repository.getAllTransactionLabelsForWallet(walletId),
            origin = origin,
            network = Bip329LabelNetwork.BITCOIN,
        )
    }

    fun importBitcoinBip329LabelsFromContent(
        walletId: String,
        content: String,
        defaultScope: Bip329LabelScope = Bip329LabelScope.BITCOIN,
    ): Int {
        val result = Bip329Labels.import(content, defaultScope)

        repository.saveAddressLabelsForWallet(walletId, result.bitcoinAddressLabels)
        repository.saveTransactionLabelsForWallet(walletId, result.bitcoinTransactionLabels)

        if (result.outputSpendable.isNotEmpty()) {
            val frozenOutpoints = repository.getFrozenUtxosForWallet(walletId).toMutableSet()
            for ((outpoint, spendable) in result.outputSpendable) {
                if (spendable) {
                    frozenOutpoints.remove(outpoint)
                } else {
                    frozenOutpoints.add(outpoint)
                }
            }
            repository.setFrozenUtxosForWallet(walletId, frozenOutpoints)
        }

        refreshActiveWalletSnapshotsIfNeeded(walletId)
        return result.totalBitcoinLabelsImported
    }

    /**
     * Set a pre-selected UTXO for the Send screen (from AllUtxosScreen)
     */
    fun setPreSelectedUtxo(utxo: UtxoInfo) {
        _preSelectedUtxo.value = utxo
    }

    /**
     * Clear the pre-selected UTXO (after SendScreen has consumed it)
     */
    fun clearPreSelectedUtxo() {
        _preSelectedUtxo.value = null
    }

    /**
     * Update send screen draft state (persists while app is open)
     */
    fun updateSendScreenDraft(draft: SendScreenDraft) {
        _sendScreenDraft.value = draft
    }

    fun checkSendRecipientIsSelfTransfer(address: String) {
        selfTransferCheckJob?.cancel()
        val requestToken = ++selfTransferRequestToken
        val trimmed = address.trim()
        if (trimmed.isBlank()) {
            _sendRecipientIsSelfTransfer.value = false
            return
        }

        selfTransferCheckJob =
            viewModelScope.launch {
                val isOwned = repository.isAddressOwnedByActiveWallet(trimmed)
                if (requestToken == selfTransferRequestToken) {
                    _sendRecipientIsSelfTransfer.value = isOwned
                }
            }
    }

    /**
     * Set a pending send input from an external intent or NFC scan.
     * IbisWalletApp will consume it after unlock and navigate to Send.
     *
     * Unrecognized payloads are dropped (never stored) so a malicious
     * link/tag cannot poison the send flow. The origin is tracked alongside
     * the payload so Send surfaces can show an explicit external-origin banner
     * and require review before the draft becomes editable.
     */
    fun setPendingSendInput(
        input: String?,
        origin: PendingSendOrigin = PendingSendOrigin.EXTERNAL,
    ) {
        if (input == null) {
            _pendingSendInput.value = null
            _pendingSendOrigin.value = PendingSendOrigin.USER_TYPED
            return
        }
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.length > 8_192) return
        if (!github.aeonbtc.ibiswallet.util.isRecognizedSendInput(trimmed)) return
        _pendingSendOrigin.value = origin
        _pendingSendInput.value = trimmed
    }

    /**
     * Consume the pending send input (called after navigation to Send).
     */
    fun consumePendingSendInput() {
        _pendingSendInput.value = null
        _pendingSendOrigin.value = PendingSendOrigin.USER_TYPED
    }

    /**
     * Clear send screen draft (called on successful send or app close)
     */
    private fun clearSendScreenDraft() {
        _sendScreenDraft.value = SendScreenDraft()
        _sendExternalOriginNotice.value = null
        repository.invalidatePreparedSendCache()
    }

    private fun currentBitcoinSendPreparationState(): BitcoinSendPreparationState {
        val currentWalletState = walletState.value
        return BitcoinSendPreparationState(
            walletId = currentWalletState.activeWallet?.id,
            balanceSats = currentWalletState.balanceSats,
            pendingIncomingSats = currentWalletState.pendingIncomingSats,
            pendingOutgoingSats = currentWalletState.pendingOutgoingSats,
            transactionCount = currentWalletState.transactions.size,
            spendUnconfirmed = repository.getSpendUnconfirmed(),
            // Must match the repository's cache key - otherwise changing either
            // setting while a Send draft is alive leaves a stale dry run that the
            // actual send no longer matches (different inputs/fee/change).
            rbfEnabled = repository.getRbfEnabled(),
            consolidateChange = repository.getConsolidateChange(),
        )
    }

    /**
     * Send Bitcoin to an address with specified fee rate
     * @param selectedUtxos Optional list of specific UTXOs to spend from (coin control)
     * @param label Optional label for the transaction
     * @param isMaxSend If true, resolves the largest exact send amount with fees on top
     */
    fun sendBitcoin(
        recipientAddress: String,
        amountSats: ULong,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
        isMaxSend: Boolean = false,
        precomputedFeeSats: Long? = null,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, sendStatus = null, error = null)

            when (
                val result =
                    repository.sendBitcoin(
                        recipientAddress,
                        amountSats,
                        feeRate,
                        selectedUtxos,
                        label,
                        isMaxSend,
                        precomputedFeeSats = precomputedFeeSats?.toULong(),
                        onProgress = { status ->
                            _uiState.value = _uiState.value.copy(sendStatus = status)
                        },
                    )
            ) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSending = false, sendStatus = null)
                    // Clear send screen draft on successful transaction
                    clearSendScreenDraft()
                    _events.emit(WalletEvent.TransactionSent(result.data))
                    // Quick sync to update balance and show the new outgoing tx
                    sync()
                }
                is WalletResult.Error -> {
                    _uiState.value =
                        _uiState.value.copy(
                            isSending = false,
                            sendStatus = null,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                    // Stale inputs - resync in background so retry just works.
                    if (repository.isStaleInputsSendError(result.message)) sync()
                }
            }
        }
    }

    suspend fun sendBitcoinForSwap(
        recipientAddress: String,
        amountSats: Long,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        precomputedFeeSats: Long? = null,
        label: String? = null,
    ): Pair<String, Long> {
        // Prefer the reviewed exact amount (and fee). Re-resolving max at broadcast can
        // diverge from the dry-run the user approved, especially on small balances.
        val recipientAmountSats =
            if (isMaxSend && amountSats <= 0L) {
                getMaxBitcoinSpendableForSwap(
                    recipientAddress = recipientAddress,
                    feeRate = feeRate,
                    selectedUtxos = selectedUtxos,
                )
            } else {
                amountSats
            }
        return when (
            val result = repository.sendBitcoin(
                recipientAddress = recipientAddress,
                amountSats = recipientAmountSats.toULong(),
                feeRateSatPerVb = feeRate,
                selectedUtxos = selectedUtxos,
                isMaxSend = false,
                precomputedFeeSats = precomputedFeeSats?.takeIf { it > 0L }?.toULong(),
                label = label,
                onProgress = {},
            )
        ) {
            is WalletResult.Success -> {
                val walletId = repository.getActiveWalletId()
                if (walletId != null) {
                    repository.markBitcoinCenterSwapTx(walletId, result.data)
                }
                sync()
                result.data to recipientAmountSats
            }
            is WalletResult.Error -> {
                // Prefer the mapped message for stale inputs (the exception
                // carries the raw RPC dump, which must never reach the UI).
                if (repository.isStaleInputsSendError(result.message)) {
                    sync()
                    throw Exception(result.message, result.exception)
                }
                val message = result.exception?.message?.takeIf { it.isNotBlank() } ?: result.message
                throw Exception(message, result.exception)
            }
        }
    }

    /**
     * Build + sign an Ark single-tx board funding transaction without broadcasting.
     * Throws on failure with the repository message.
     */
    suspend fun buildBoardFundingTx(
        recipientAddress: String,
        amountSats: Long,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        precomputedFeeSats: Long? = null,
    ): SignedBoardFunding {
        return when (
            val result = repository.buildSignedBoardFundingTx(
                recipientAddress = recipientAddress,
                amountSats = amountSats.toULong(),
                feeRateSatPerVb = feeRate,
                selectedUtxos = selectedUtxos,
                isMaxSend = isMaxSend,
                precomputedFeeSats = precomputedFeeSats?.takeIf { it > 0L }?.toULong(),
                onProgress = {},
            )
        ) {
            is WalletResult.Success -> result.data
            is WalletResult.Error -> {
                val message = result.exception?.message?.takeIf { it.isNotBlank() } ?: result.message
                throw Exception(message, result.exception)
            }
        }
    }

    /** Broadcast a previously built board funding transaction. Returns the txid. */
    suspend fun broadcastBoardFundingTx(signedPsbtBase64: String): String {
        return when (
            val result = repository.broadcastSignedBoardFundingTx(signedPsbtBase64, onProgress = {})
        ) {
            is WalletResult.Success -> {
                val walletId = repository.getActiveWalletId()
                if (walletId != null) {
                    repository.markBitcoinCenterSwapTx(walletId, result.data)
                }
                sync()
                result.data
            }
            is WalletResult.Error -> {
                val message = result.exception?.message?.takeIf { it.isNotBlank() } ?: result.message
                throw Exception(message, result.exception)
            }
        }
    }

    suspend fun getMaxBitcoinSpendableForSwap(
        recipientAddress: String,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>? = null,
    ): Long {
        return repository.dryRunBuildTx(
            recipientAddress = recipientAddress,
            amountSats = 0u,
            feeRateSatPerVb = feeRate,
            selectedUtxos = selectedUtxos,
            isMaxSend = true,
        ).recipientAmountSats.takeIf { it > 0 }
            ?: throw Exception("Unable to compute max spendable Bitcoin amount")
    }

    suspend fun previewBitcoinFundingForSwap(
        recipientAddress: String,
        amountSats: Long,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
    ): DryRunResult? {
        return repository.dryRunBuildTx(
            recipientAddress = recipientAddress,
            amountSats = amountSats.toULong(),
            feeRateSatPerVb = feeRate,
            selectedUtxos = selectedUtxos,
            isMaxSend = isMaxSend,
        )
    }

    /**
     * Estimate the actual fee using BDK's TxBuilder (dry-run, no network).
     * Call this when the user changes amount, fee rate, or UTXO selection.
     */
    fun estimateFee(
        recipientAddress: String,
        amountSats: ULong,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>? = null,
        isMaxSend: Boolean = false,
        excludeSilentPaymentUtxos: Boolean = false,
    ) {
        val requestKey =
            buildSingleBitcoinSendPreparationKey(
                state = currentBitcoinSendPreparationState(),
                recipientAddress = recipientAddress,
                amountSats = amountSats,
                feeRateSatPerVb = feeRate,
                selectedOutpoints = selectedUtxos?.map { it.outpoint }.orEmpty(),
                isMaxSend = isMaxSend,
                excludeSilentPaymentUtxos = excludeSilentPaymentUtxos,
            )
        if (_isDryRunInProgress.value && requestKey == activeDryRunRequestKey) {
            return
        }
        if (!_isDryRunInProgress.value && requestKey == completedDryRunRequestKey && _dryRunResult.value != null) {
            return
        }

        dryRunJob?.cancel()
        val requestToken = ++dryRunRequestToken
        activeDryRunRequestKey = requestKey
        _dryRunResult.value = null
        _isDryRunInProgress.value = true
        dryRunJob =
            viewModelScope.launch {
                try {
                    val result =
                        repository.dryRunBuildTx(
                            recipientAddress = recipientAddress,
                            amountSats = amountSats,
                            feeRateSatPerVb = feeRate,
                            selectedUtxos = selectedUtxos,
                            isMaxSend = isMaxSend,
                            preparePsbtDetails =
                                walletState.value.activeWallet?.let { wallet ->
                                    wallet.isWatchOnly || wallet.policyType == WalletPolicyType.MULTISIG
                                } == true,
                            excludeSilentPaymentUtxos = excludeSilentPaymentUtxos,
                        )
                    if (requestToken == dryRunRequestToken) {
                        _dryRunResult.value = result
                        completedDryRunRequestKey = requestKey
                    }
                } finally {
                    if (requestToken == dryRunRequestToken) {
                        activeDryRunRequestKey = null
                        _isDryRunInProgress.value = false
                    }
                }
            }
    }

    fun clearDryRunResult() {
        dryRunJob?.cancel()
        dryRunRequestToken += 1
        activeDryRunRequestKey = null
        completedDryRunRequestKey = null
        _dryRunResult.value = null
        _isDryRunInProgress.value = false
        repository.invalidatePreparedSendCache()
    }

    /** Estimate fee for a multi-recipient transaction. */
    fun estimateFeeMulti(
        recipients: List<Recipient>,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>? = null,
    ) {
        val requestKey =
            buildMultiBitcoinSendPreparationKey(
                state = currentBitcoinSendPreparationState(),
                recipients = recipients,
                feeRateSatPerVb = feeRate,
                selectedOutpoints = selectedUtxos?.map { it.outpoint }.orEmpty(),
            )
        if (_isDryRunInProgress.value && requestKey == activeDryRunRequestKey) {
            return
        }
        if (!_isDryRunInProgress.value && requestKey == completedDryRunRequestKey && _dryRunResult.value != null) {
            return
        }

        dryRunJob?.cancel()
        val requestToken = ++dryRunRequestToken
        activeDryRunRequestKey = requestKey
        _dryRunResult.value = null
        _isDryRunInProgress.value = true
        dryRunJob =
            viewModelScope.launch {
                try {
                    val result =
                        repository.dryRunBuildTx(
                            recipients = recipients,
                            feeRateSatPerVb = feeRate,
                            selectedUtxos = selectedUtxos,
                            preparePsbtDetails =
                                walletState.value.activeWallet?.let { wallet ->
                                    wallet.isWatchOnly || wallet.policyType == WalletPolicyType.MULTISIG
                                } == true,
                        )
                    if (requestToken == dryRunRequestToken) {
                        _dryRunResult.value = result
                        completedDryRunRequestKey = requestKey
                    }
                } finally {
                    if (requestToken == dryRunRequestToken) {
                        activeDryRunRequestKey = null
                        _isDryRunInProgress.value = false
                    }
                }
            }
    }

    /** Send to multiple recipients in a single transaction. */
    fun sendBitcoinMulti(
        recipients: List<Recipient>,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
        precomputedFeeSats: Long? = null,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, sendStatus = null, error = null)
            when (
                val result =
                    repository.sendBitcoin(
                        recipients,
                        feeRate,
                        selectedUtxos,
                        label,
                        precomputedFeeSats = precomputedFeeSats?.toULong(),
                        onProgress = { status ->
                            _uiState.value = _uiState.value.copy(sendStatus = status)
                        },
                    )
            ) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSending = false, sendStatus = null)
                    clearSendScreenDraft()
                    _events.emit(WalletEvent.TransactionSent(result.data))
                    // Quick sync to update balance and show the new outgoing tx
                    sync()
                }
                is WalletResult.Error -> {
                    _uiState.value = _uiState.value.copy(isSending = false, sendStatus = null, error = result.message)
                    _events.emit(WalletEvent.Error(result.message))
                    // Stale inputs - resync in background so retry just works.
                    if (repository.isStaleInputsSendError(result.message)) sync()
                }
            }
        }
    }

    /**
     * Sign the reviewed Layer 1 send without broadcasting it. The signed
     * transaction is held in [sendSigningState] until the user presses Send.
     */
    fun signBitcoinSend(
        recipientAddress: String,
        amountSats: ULong,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        precomputedFeeSats: Long? = null,
        excludeSilentPaymentUtxos: Boolean = false,
    ) {
        if (_sendSigningState.value.isSigning || _uiState.value.isSending) return
        // Flip synchronously so a rapid second tap cannot start a second signing job.
        val requestId = ++sendSigningRequestId
        _sendSigningState.value = SendSigningState(isSigning = true)
        viewModelScope.launch {
            when (
                val result =
                    repository.signBitcoinSend(
                        recipientAddress = recipientAddress,
                        amountSats = amountSats,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        precomputedFeeSats = precomputedFeeSats?.toULong(),
                        excludeSilentPaymentUtxos = excludeSilentPaymentUtxos,
                    )
            ) {
                is WalletResult.Success -> {
                    if (requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState(signed = result.data)
                    }
                }
                is WalletResult.Error -> {
                    if (requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState(error = result.message)
                    }
                    if (repository.isStaleInputsSendError(result.message)) sync()
                }
            }
        }
    }

    /** Sign a reviewed multi-recipient Layer 1 send without broadcasting it. */
    fun signBitcoinSendMulti(
        recipients: List<Recipient>,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        precomputedFeeSats: Long? = null,
    ) {
        if (_sendSigningState.value.isSigning || _uiState.value.isSending) return
        // Flip synchronously so a rapid second tap cannot start a second signing job.
        val requestId = ++sendSigningRequestId
        _sendSigningState.value = SendSigningState(isSigning = true)
        viewModelScope.launch {
            when (
                val result =
                    repository.signBitcoinSendMulti(
                        recipients = recipients,
                        feeRateSatPerVb = feeRate,
                        selectedUtxos = selectedUtxos,
                        precomputedFeeSats = precomputedFeeSats?.toULong(),
                    )
            ) {
                is WalletResult.Success -> {
                    if (requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState(signed = result.data)
                    }
                }
                is WalletResult.Error -> {
                    if (requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState(error = result.message)
                    }
                    if (repository.isStaleInputsSendError(result.message)) sync()
                }
            }
        }
    }

    /** Build an unsigned PSBT for the review's export dialog. */
    suspend fun buildUnsignedBitcoinSend(
        recipientAddress: String,
        amountSats: ULong,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        excludeSilentPaymentUtxos: Boolean = false,
    ): String =
        when (
            val result =
                repository.buildUnsignedBitcoinSend(
                    recipientAddress = recipientAddress,
                    amountSats = amountSats,
                    feeRateSatPerVb = feeRate,
                    selectedUtxos = selectedUtxos,
                    excludeSilentPaymentUtxos = excludeSilentPaymentUtxos,
                )
        ) {
            is WalletResult.Success -> result.data
            is WalletResult.Error -> throw Exception(result.message, result.exception)
        }

    /** Build an unsigned multi-recipient PSBT for the review's export dialog. */
    suspend fun buildUnsignedBitcoinSendMulti(
        recipients: List<Recipient>,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
    ): String =
        when (
            val result =
                repository.buildUnsignedBitcoinSendMulti(
                    recipients = recipients,
                    feeRateSatPerVb = feeRate,
                    selectedUtxos = selectedUtxos,
                )
        ) {
            is WalletResult.Success -> result.data
            is WalletResult.Error -> throw Exception(result.message, result.exception)
        }

    /** Broadcast the Layer 1 send that was signed on the review screen. */
    fun broadcastSignedBitcoinSend(label: String? = null) {
        val signed = _sendSigningState.value.signed ?: return
        if (_uiState.value.isSending) return
        val requestId = ++sendSigningRequestId
        // Flip synchronously so a rapid second tap cannot start a second broadcast.
        _uiState.value = _uiState.value.copy(isSending = true, sendStatus = null, error = null)
        viewModelScope.launch {
            when (
                val result =
                    repository.broadcastSignedBitcoinSend(
                        signed = signed,
                        label = label,
                        onProgress = { status ->
                            _uiState.value = _uiState.value.copy(sendStatus = status)
                        },
                    )
            ) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSending = false, sendStatus = null)
                    if (requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState()
                        clearSendScreenDraft()
                    }
                    _events.emit(WalletEvent.TransactionSent(result.data))
                    sync()
                }
                is WalletResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSending = false,
                        sendStatus = null,
                        error = result.message,
                    )
                    // Keep the held signed transaction so a transient broadcast
                    // failure (timeout, lost response, server unreachable) can
                    // be retried with the exact same bytes - rebroadcasting an
                    // already-known tx is a no-op server-side. Stale inputs are
                    // the exception: those inputs may be gone, so the signed tx
                    // can never confirm and must be discarded and re-signed.
                    val staleInputs = repository.isStaleInputsSendError(result.message)
                    if (staleInputs && requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState()
                    }
                    _events.emit(WalletEvent.Error(result.message))
                    if (staleInputs) sync()
                }
            }
        }
    }

    /** Discard the signed Layer 1 send (for example when the review is dismissed). */
    fun clearSignedBitcoinSend() {
        sendSigningRequestId++
        _sendSigningState.value = SendSigningState()
    }

    /**
     * Start an asynchronous BIP77 Payjoin v2 send session using the signed
     * Original PSBT held in [sendSigningState] (instead of broadcasting it on-chain).
     */
    fun startPayjoinSend(
        rawBip21Uri: String,
        feeRate: Double,
        label: String? = null,
        payjoinRequired: Boolean = false,
        onStarted: () -> Unit = {},
    ) {
        val signed = _sendSigningState.value.signed ?: return
        val recipient = signed.recipients.singleOrNull() ?: return
        if (_uiState.value.isSending) return
        val requestId = ++sendSigningRequestId

        viewModelScope.launch {
            if (isPayjoinTorEnabled() || isTorEnabled()) {
                if (!torManager.ensureReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                    _events.emit(WalletEvent.Error(appContext.getString(R.string.payjoin_tor_unavailable)))
                    return@launch
                }
            }
            val result =
                repository.payjoinManager.startSendSession(
                    walletId = signed.walletId,
                    rawBip21Uri = rawBip21Uri,
                    signedOriginalPsbtBase64 = signed.signedPsbtBase64,
                    originalTxid = signed.txid,
                    recipientAddress = recipient.address,
                    amountSats = recipient.amountSats,
                    originalFeeSats = signed.feeSats,
                    feeRateSatPerVb = feeRate,
                    label = label,
                    payjoinRequired = payjoinRequired,
                )
            result
                .onSuccess {
                    if (requestId == sendSigningRequestId) {
                        _sendSigningState.value = SendSigningState()
                        clearSendScreenDraft()
                    }
                    onStarted()
                }
                .onFailure { err ->
                    val message = err.message?.ifBlank { null } ?: "Payjoin failed to start"
                    _events.emit(WalletEvent.Error(message))
                }
        }
    }

    fun approvePendingPayjoinProposal(sessionId: String) {
        viewModelScope.launch {
            repository.payjoinManager.approvePendingSenderProposal(sessionId)
                .onFailure { err ->
                    _events.emit(WalletEvent.Error(err.message ?: "Failed to sign Payjoin proposal"))
                }
        }
    }

    fun broadcastPayjoinSenderFallback(sessionId: String) {
        viewModelScope.launch {
            repository.payjoinManager.broadcastSenderFallback(sessionId)
                .onFailure { err ->
                    _events.emit(WalletEvent.Error(err.message ?: "Fallback broadcast failed"))
                }
        }
    }

    fun cancelPayjoinSenderSession(sessionId: String) {
        viewModelScope.launch {
            repository.payjoinManager.cancelSenderSessionWithoutBroadcast(sessionId)
        }
    }

    fun startPayjoinReceiveSession(
        amountSats: ULong?,
        label: String? = null,
    ) {
        val walletId = walletState.value.activeWallet?.id ?: return
        val address = walletState.value.currentAddress ?: return
        val resolvedLabel =
            label?.trim()?.ifBlank { null }
                ?: walletState.value.currentAddressInfo?.label?.trim()?.ifBlank { null }
        if (getSilentPaymentReceiveMode() && walletState.value.canReceiveSilentPayments) {
            viewModelScope.launch {
                _events.emit(WalletEvent.Error(appContext.getString(R.string.receive_payjoin_sp_conflict_hint)))
            }
            return
        }
        if (github.aeonbtc.ibiswallet.util.SilentPayment.isSilentPaymentAddress(address)) {
            viewModelScope.launch {
                _events.emit(WalletEvent.Error(appContext.getString(R.string.send_payjoin_sp_address_incompatible)))
            }
            return
        }
        viewModelScope.launch {
            if (isPayjoinTorEnabled() || isTorEnabled()) {
                if (!torManager.ensureReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                    _events.emit(WalletEvent.Error(appContext.getString(R.string.payjoin_tor_unavailable)))
                    return@launch
                }
            }
            repository.payjoinManager.startReceiveSession(
                walletId = walletId,
                receiveAddress = address,
                amountSats = amountSats,
                label = resolvedLabel,
            ).onFailure { err ->
                _events.emit(WalletEvent.Error(err.message ?: "Failed to start Payjoin receive"))
            }
        }
    }

    fun cancelPayjoinReceiverSession(sessionId: String) {
        viewModelScope.launch {
            repository.payjoinManager.cancelReceiverSession(sessionId)
        }
    }

    /** Re-authorizes a paused Payjoin receive after spend auth and resumes it (F10). */
    fun confirmPayjoinReceiverSpend(sessionId: String) {
        viewModelScope.launch {
            repository.payjoinManager.authorizeReceiverSession(sessionId)
                .onFailure { err ->
                    _events.emit(WalletEvent.Error(err.message ?: "Failed to confirm Payjoin spend"))
                }
        }
    }

    fun broadcastPayjoinReceiverFallback(sessionId: String) {
        viewModelScope.launch {
            repository.payjoinManager.broadcastReceiverFallback(sessionId)
                .onFailure { err ->
                    _events.emit(WalletEvent.Error(err.message ?: "Fallback broadcast failed"))
                }
        }
    }

    fun dismissPayjoinSession(role: PayjoinRole) {
        repository.payjoinManager.dismissCompletedSession(role)
    }

    fun clearPayjoinError() {
        repository.payjoinManager.clearLastError()
    }

    /** Create PSBT with multiple recipients for watch-only wallets. */
    fun createPsbtMulti(
        recipients: List<Recipient>,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
        precomputedFeeSats: Long? = null,
    ) {
        viewModelScope.launch {
            _psbtState.value = _psbtState.value.copy(isCreating = true, error = null)
            when (
                val result =
                    repository.createPsbt(
                        recipients,
                        feeRate,
                        selectedUtxos,
                        label,
                        precomputedFeeSats = precomputedFeeSats?.toULong(),
                    )
            ) {
                is WalletResult.Success -> {
                    val details = result.data
                    _psbtState.value =
                        _psbtState.value.copy(
                            isCreating = false,
                            psbtId = details.psbtId,
                            unsignedPsbtBase64 = details.psbtBase64,
                            signerExportPsbtBase64 = details.signerExportPsbtBase64,
                            signedData =
                                if (details.requiredSignatures != null &&
                                    details.presentSignatures >= details.requiredSignatures
                                ) {
                                    details.signerExportPsbtBase64
                                } else {
                                    null
                                },
                            pendingLabel = label,
                            presentSignatures = details.presentSignatures,
                            requiredSignatures = details.requiredSignatures,
                            isReadyToBroadcast =
                                details.requiredSignatures != null &&
                                    details.presentSignatures >= details.requiredSignatures,
                            actualFeeSats = details.feeSats,
                            recipientAddress = details.recipientAddress,
                            recipientAmountSats = details.recipientAmountSats,
                            changeAmountSats = details.changeAmountSats,
                            changeAddress = details.changeAddress,
                            changeIsMine = details.changeIsMine,
                            totalInputSats = details.totalInputSats,
                        )
                    clearSendScreenDraft()
                    _events.emit(WalletEvent.PsbtCreated(details.signerExportPsbtBase64))
                }
                is WalletResult.Error -> {
                    _psbtState.value = _psbtState.value.copy(isCreating = false, error = result.message)
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Create an unsigned PSBT for a watch-only wallet.
     * Does not sign or broadcast - the PSBT is exported for external signing.
     */
    fun createPsbt(
        recipientAddress: String,
        amountSats: ULong,
        feeRate: Double = 1.0,
        selectedUtxos: List<UtxoInfo>? = null,
        label: String? = null,
        isMaxSend: Boolean = false,
        precomputedFeeSats: Long? = null,
    ) {
        viewModelScope.launch {
            _psbtState.value = _psbtState.value.copy(isCreating = true, error = null)

            when (
                val result =
                    repository.createPsbt(
                        recipientAddress,
                        amountSats,
                        feeRate,
                        selectedUtxos,
                        label,
                        isMaxSend,
                        precomputedFeeSats = precomputedFeeSats?.toULong(),
                    )
            ) {
                is WalletResult.Success -> {
                    val details = result.data
                    _psbtState.value =
                        _psbtState.value.copy(
                            isCreating = false,
                            psbtId = details.psbtId,
                            unsignedPsbtBase64 = details.psbtBase64,
                            signerExportPsbtBase64 = details.signerExportPsbtBase64,
                            signedData =
                                if (details.requiredSignatures != null &&
                                    details.presentSignatures >= details.requiredSignatures
                                ) {
                                    details.signerExportPsbtBase64
                                } else {
                                    null
                                },
                            pendingLabel = label,
                            presentSignatures = details.presentSignatures,
                            requiredSignatures = details.requiredSignatures,
                            isReadyToBroadcast =
                                details.requiredSignatures != null &&
                                    details.presentSignatures >= details.requiredSignatures,
                            actualFeeSats = details.feeSats,
                            recipientAddress = details.recipientAddress,
                            recipientAmountSats = details.recipientAmountSats,
                            changeAmountSats = details.changeAmountSats,
                            changeAddress = details.changeAddress,
                            changeIsMine = details.changeIsMine,
                            totalInputSats = details.totalInputSats,
                        )
                    clearSendScreenDraft()
                    _events.emit(WalletEvent.PsbtCreated(details.signerExportPsbtBase64))
                }
                is WalletResult.Error -> {
                    _psbtState.value =
                        _psbtState.value.copy(
                            isCreating = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    private suspend fun handlePsbtDetailsResult(
        result: WalletResult<PsbtDetails>,
        label: String? = null,
    ) {
        when (result) {
            is WalletResult.Success -> {
                val details = result.data
                _psbtState.value =
                    _psbtState.value.copy(
                        isCreating = false,
                        psbtId = details.psbtId,
                        unsignedPsbtBase64 = details.psbtBase64,
                        signerExportPsbtBase64 = details.signerExportPsbtBase64,
                        signedData =
                            if (details.requiredSignatures != null &&
                                details.presentSignatures >= details.requiredSignatures
                            ) {
                                details.signerExportPsbtBase64
                            } else {
                                null
                            },
                        pendingLabel = label,
                        presentSignatures = details.presentSignatures,
                        requiredSignatures = details.requiredSignatures,
                        isReadyToBroadcast =
                            details.requiredSignatures != null &&
                                details.presentSignatures >= details.requiredSignatures,
                        actualFeeSats = details.feeSats,
                        recipientAddress = details.recipientAddress,
                        recipientAmountSats = details.recipientAmountSats,
                        changeAmountSats = details.changeAmountSats,
                        totalInputSats = details.totalInputSats,
                        error = null,
                    )
                _uiState.value = _uiState.value.copy(isSending = false)
                _events.emit(WalletEvent.PsbtCreated(details.signerExportPsbtBase64))
            }
            is WalletResult.Error -> {
                _psbtState.value = _psbtState.value.copy(isCreating = false, error = result.message)
                _uiState.value =
                    _uiState.value.copy(
                        isSending = false,
                        error = result.message,
                    )
                _events.emit(WalletEvent.Error(result.message))
            }
        }
    }

    /**
     * Store signed transaction data for user confirmation before broadcasting.
     * Called after scanning the signed PSBT/tx back from the hardware wallet.
     */
    fun setSignedTransactionData(data: String) {
        val sessionId = _psbtState.value.psbtId
        val isHex = data.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        if (sessionId == null || (isHex && data.length % 2 == 0 && data.length > 20)) {
            _psbtState.value = _psbtState.value.copy(signedData = data, error = null)
            return
        }

        viewModelScope.launch {
            _psbtState.value = _psbtState.value.copy(isCombining = true, error = null)
            when (val result = repository.combinePsbtPartial(sessionId, data)) {
                is WalletResult.Success -> {
                    val session = result.data
                    _psbtState.value =
                        _psbtState.value.copy(
                            isCombining = false,
                            signerExportPsbtBase64 = session.signerExportPsbtBase64,
                            signedData =
                                if (session.status == PsbtSessionStatus.READY_TO_BROADCAST) {
                                    session.workingPsbtBase64
                                } else {
                                    null
                                },
                            presentSignatures = session.presentSignatures,
                            requiredSignatures = session.requiredSignatures,
                            isReadyToBroadcast = session.status == PsbtSessionStatus.READY_TO_BROADCAST,
                            error = null,
                        )
                }
                is WalletResult.Error -> {
                    _psbtState.value =
                        _psbtState.value.copy(
                            isCombining = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Broadcast the signed transaction after user confirmation.
     * Uses the signed data previously stored via setSignedTransactionData().
     */
    fun confirmBroadcast() {
        val data = _psbtState.value.signedData ?: return
        viewModelScope.launch {
            _psbtState.value = _psbtState.value.copy(isBroadcasting = true, broadcastStatus = null, error = null)
            val pendingLabel = _psbtState.value.pendingLabel
            val unsignedPsbt = _psbtState.value.unsignedPsbtBase64

            val onProgress: (String) -> Unit = { status ->
                _psbtState.value = _psbtState.value.copy(broadcastStatus = status)
            }

            // Auto-detect format - base64 PSBT vs raw tx hex
            val isHex = data.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
            val result =
                if (isHex && data.length % 2 == 0 && data.length > 20) {
                    if (unsignedPsbt == null) {
                        WalletResult.Error("Original PSBT missing. Cannot verify raw transaction before broadcast.")
                    } else {
                        repository.broadcastRawTx(
                            txHex = data,
                            pendingLabel = pendingLabel,
                            onProgress = onProgress,
                            unsignedPsbtBase64 = unsignedPsbt,
                        )
                    }
                } else if (unsignedPsbt == null) {
                    WalletResult.Error("Original PSBT missing. Cannot verify signed PSBT before broadcast.")
                } else {
                    repository.broadcastSignedPsbt(data, unsignedPsbt, pendingLabel, onProgress)
                }

            when (result) {
                is WalletResult.Success -> {
                    _psbtState.value = PsbtState() // Reset PSBT state
                    _uiState.value = _uiState.value.copy(isSending = false)
                    _events.emit(WalletEvent.TransactionSent(result.data))
                    // Quick sync to update balance and show the broadcast tx
                    sync()
                }
                is WalletResult.Error -> {
                    _psbtState.value =
                        _psbtState.value.copy(
                            isBroadcasting = false,
                            broadcastStatus = null,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Cancel the pending broadcast and return to the PSBT QR display.
     * Clears signed data but keeps the unsigned PSBT for re-scanning.
     */
    fun cancelBroadcast() {
        _psbtState.value = _psbtState.value.copy(signedData = null, error = null)
    }

    /**
     * Clear the PSBT state (e.g., when navigating away from PSBT screen)
     */
    fun clearPsbtState() {
        _psbtState.value = PsbtState()
        repository.invalidatePreparedSendCache()
    }

    /**
     * Decode a manual-broadcast payload (raw tx hex or signed PSBT base64) and
     * cache the structured preview in [manualBroadcastState]. The UI requires
     * the user to look at this preview (outputs + ownership) before the
     * Broadcast button actually fires, so a malicious paste cannot push funds
     * out without an on-screen review.
     */
    fun previewManualBroadcast(data: String) {
        viewModelScope.launch {
            val preview = repository.decodeManualBroadcastPreview(data)
            _manualBroadcastState.value =
                _manualBroadcastState.value.copy(
                    preview = preview,
                    previewInput = data.trim(),
                    error = null,
                )
        }
    }

    /**
     * Broadcast a manually provided signed transaction (raw hex or signed PSBT).
     * Standalone - the transaction may not belong to any loaded wallet.
     *
     * Callers must have already populated [ManualBroadcastState.preview] for
     * exactly this input via [previewManualBroadcast]; otherwise the broadcast
     * is refused so the user cannot bypass the on-screen output review.
     */
    fun broadcastManualTransaction(data: String) {
        viewModelScope.launch {
            val current = _manualBroadcastState.value
            val trimmed = data.trim()
            if (current.preview == null || current.previewInput != trimmed) {
                _manualBroadcastState.value =
                    current.copy(
                        error = "Review the decoded outputs before broadcasting.",
                    )
                return@launch
            }
            _manualBroadcastState.value =
                current.copy(isBroadcasting = true, error = null, broadcastStatus = null)
            val result =
                repository.broadcastManualData(data) { status ->
                    _manualBroadcastState.value =
                        _manualBroadcastState.value.copy(
                            broadcastStatus = status,
                        )
                }
            when (result) {
                is WalletResult.Success -> {
                    _manualBroadcastState.value = ManualBroadcastState(txid = result.data)
                }
                is WalletResult.Error -> {
                    _manualBroadcastState.value =
                        _manualBroadcastState.value.copy(
                            isBroadcasting = false,
                            broadcastStatus = null,
                            error = result.message,
                        )
                }
            }
        }
    }

    /**
     * Clear the manual broadcast state (e.g., when navigating away)
     */
    fun clearManualBroadcastState() {
        _manualBroadcastState.value = ManualBroadcastState()
    }

    /**
     * Import an unsigned or partially signed PSBT into the offline signer and
     * decode its review preview. Runs off the main thread; the screen shows
     * [SignPsbtState.isDecoding] meanwhile. Replaces any previously imported
     * PSBT. Payload bytes are never logged.
     */
    fun setSignerInput(data: String) {
        val trimmed = data.trim()
        if (trimmed.isBlank()) {
            _signState.value =
                _signState.value.copy(
                    inputPsbtBase64 = null,
                    preview = null,
                    error = signerString(R.string.sign_error_empty),
                )
            return
        }
        viewModelScope.launch {
            _signState.value = _signState.value.copy(isDecoding = true, error = null)
            val preview = withContext(Dispatchers.IO) { repository.decodeSignerPreview(trimmed) }
            _signState.value =
                if (preview != null) {
                    _signState.value.copy(
                        isDecoding = false,
                        inputPsbtBase64 = trimmed,
                        preview = preview,
                        previewWalletId = repository.getActiveWalletId(),
                        error = null,
                    )
                } else {
                    _signState.value.copy(
                        isDecoding = false,
                        inputPsbtBase64 = null,
                        preview = null,
                        error = signerInputErrorFor(trimmed),
                    )
                }
        }
    }

    private fun signerInputErrorFor(trimmed: String): String =
        when (SignerInputPolicy.classify(trimmed)) {
            SignerInputKind.EMPTY -> signerString(R.string.sign_error_empty)
            SignerInputKind.AMBIGUOUS -> signerString(R.string.sign_error_ambiguous)
            SignerInputKind.RAW_HEX -> signerString(R.string.sign_error_raw_hex)
            SignerInputKind.LIQUID_PSET -> signerString(R.string.sign_error_liquid_pset)
            SignerInputKind.PSBT_CANDIDATE, SignerInputKind.UNRECOGNIZED ->
                signerString(R.string.sign_error_unrecognized)
        }

    private fun signerString(
        id: Int,
        vararg formatArgs: Any,
    ): String =
        AppLocale.createLocalizedContext(appContext, repository.getAppLocale()).getString(id, *formatArgs)

    /**
     * Sign the imported PSBT with the active wallet's keys. Callers must gate
     * this behind spend authorization (same as broadcast confirmation).
     * Offline-safe - pure descriptor crypto, no network use. Never broadcasts;
     * the signed PSBT is exported back to the online coordinator.
     */
    fun signImportedPsbt() {
        val current = _signState.value
        val input = current.inputPsbtBase64 ?: return
        if (current.preview == null || current.isSigning) return
        if (repository.getActiveWalletId() != current.previewWalletId) {
            _signState.value =
                current.copy(
                    error = signerString(R.string.sign_error_wallet_changed),
                )
            return
        }
        viewModelScope.launch {
            _signState.value = _signState.value.copy(isSigning = true, error = null)
            when (val result = repository.signForeignPsbt(input, current.previewWalletId)) {
                is WalletResult.Success -> {
                    _signState.value =
                        _signState.value.copy(
                            isSigning = false,
                            signedPsbtBase64 = result.data.signedPsbtBase64,
                            isFinalized = result.data.isFinalized,
                            signedTxid = result.data.txid,
                            error = null,
                        )
                }
                is WalletResult.Error -> {
                    _signState.value = _signState.value.copy(isSigning = false, error = result.message)
                }
            }
        }
    }

    /**
     * Clear the offline signer state (e.g., when navigating away)
     */
    fun clearSignState() {
        _signState.value = SignPsbtState()
    }

    /**
     * Bump fee of an unconfirmed transaction using RBF
     */
    fun bumpFee(
        txid: String,
        newFeeRate: Double,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, error = null)

            if (walletState.value.activeWallet?.let { it.isWatchOnly || it.policyType == WalletPolicyType.MULTISIG } == true) {
                _psbtState.value = _psbtState.value.copy(isCreating = true, error = null)
                handlePsbtDetailsResult(repository.createBumpFeePsbt(txid, newFeeRate))
                return@launch
            }

            when (val result = repository.bumpFee(txid, newFeeRate)) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSending = false)
                    _events.emit(WalletEvent.FeeBumped(result.data))
                    // Quick sync to update balance and show the replacement tx
                    sync()
                }
                is WalletResult.Error -> {
                    _uiState.value =
                        _uiState.value.copy(
                            isSending = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Speed up an incoming transaction using CPFP
     */
    fun cpfp(
        parentTxid: String,
        feeRate: Double,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, error = null)

            if (walletState.value.activeWallet?.let { it.isWatchOnly || it.policyType == WalletPolicyType.MULTISIG } == true) {
                _psbtState.value = _psbtState.value.copy(isCreating = true, error = null)
                handlePsbtDetailsResult(repository.createCpfpPsbt(parentTxid, feeRate))
                return@launch
            }

            when (val result = repository.cpfp(parentTxid, feeRate)) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSending = false)
                    _events.emit(WalletEvent.CpfpCreated(result.data))
                    // Quick sync to update balance and show the CPFP tx
                    sync()
                }
                is WalletResult.Error -> {
                    _uiState.value =
                        _uiState.value.copy(
                            isSending = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Cancel an unconfirmed sent transaction by redirecting all funds back to the wallet via RBF.
     */
    fun redirectTransaction(
        txid: String,
        newFeeRate: Double,
        destinationAddress: String? = null,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSending = true, error = null)

            if (walletState.value.activeWallet?.let { it.isWatchOnly || it.policyType == WalletPolicyType.MULTISIG } == true) {
                _psbtState.value = _psbtState.value.copy(isCreating = true, error = null)
                handlePsbtDetailsResult(repository.createRedirectPsbt(txid, newFeeRate, destinationAddress))
                return@launch
            }

            when (val result = repository.redirectTransaction(txid, newFeeRate, destinationAddress)) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isSending = false)
                    _events.emit(WalletEvent.TransactionRedirected(result.data))
                    sync()
                }
                is WalletResult.Error -> {
                    _uiState.value =
                        _uiState.value.copy(
                            isSending = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Check if a transaction can be bumped with RBF
     */
    fun canBumpFee(txid: String): Boolean {
        return repository.canBumpFee(txid)
    }

    /**
     * Check if a transaction can be sped up with CPFP
     */
    fun canCpfp(txid: String): Boolean {
        return repository.canCpfp(txid)
    }

    /**
     * Fetch transaction vsize from Electrum server
     * Returns the ceiled vsize (ceil(weight / 4)) matching mempool.space
     */
    suspend fun fetchTransactionVsize(txid: String): Double? {
        return repository.fetchTransactionVsizeFromElectrum(txid)
    }

    /**
     * Delete a specific wallet by ID
     */
    suspend fun deleteWallet(walletId: String): WalletResult<Unit> {
        if (!isWalletVisibleInCurrentPersona(walletId)) {
            return WalletResult.Error("Wallet not found")
        }
        _uiState.value = _uiState.value.copy(isLoading = true)

        return when (val result = repository.deleteWallet(walletId)) {
            is WalletResult.Success -> {
                _uiState.value = _uiState.value.copy(isLoading = false)
                refreshWalletLastFullSyncTimes()
                _events.emit(WalletEvent.WalletDeleted)
                result
            }
            is WalletResult.Error -> {
                _uiState.value =
                    _uiState.value.copy(
                        isLoading = false,
                        error = result.message,
                    )
                _events.emit(WalletEvent.Error(result.message))
                result
            }
        }
    }

    fun canEditDerivationPath(walletId: String): Boolean =
        isWalletVisibleInCurrentPersona(walletId) && repository.canEditDerivationPath(walletId)

    /**
     * Edit wallet metadata (name and optionally fingerprint for watch-only)
     */
    fun editWallet(
        walletId: String,
        newName: String,
        newGapLimit: Int,
        newFingerprint: String? = null,
        newDerivationPath: String? = null,
        newAddressType: AddressType? = null,
    ) {
        if (!isWalletVisibleInCurrentPersona(walletId)) return
        viewModelScope.launch(Dispatchers.IO) {
            when (
                val result =
                    repository.editWallet(
                        walletId,
                        newName,
                        newGapLimit,
                        newFingerprint,
                        newDerivationPath,
                        newAddressType,
                    )
            ) {
                is WalletResult.Success -> {
                    refreshCurrentWalletSnapshots()
                    if (result.data && _uiState.value.isConnected) {
                        // Derivation path / address type changed - descriptors were
                        // rebuilt and needsFullSync set. Subscriptions own the sync
                        // for regular wallets; watch-address wallets have no
                        // subscription path and sync explicitly.
                        if (repository.isWatchAddressWallet()) {
                            when (val syncResult = repository.sync()) {
                                is WalletResult.Success -> {
                                    refreshWalletLastFullSyncTime(walletId)
                                    _events.emit(WalletEvent.SyncCompleted)
                                }
                                is WalletResult.Error -> {
                                    if (!syncResult.message.contains("already in progress")) {
                                        _events.emit(WalletEvent.Error(syncResult.message))
                                    }
                                }
                            }
                        } else {
                            launchSubscriptions()
                        }
                    } else {
                        refreshWalletLastFullSyncTimes()
                    }
                }
                is WalletResult.Error -> _events.emit(WalletEvent.Error(result.message))
            }
        }
    }

    /**
     * Set whether a wallet requires app authentication before opening.
     */
    fun setWalletLocked(walletId: String, locked: Boolean) {
        if (!isWalletVisibleInCurrentPersona(walletId)) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.setWalletLocked(walletId, locked)
        }
    }

    /**
     * Reorder wallets to the given ID order.
     * Persists the new order and updates the wallet list for all screens.
     */
    fun reorderWallets(orderedIds: List<String>) {
        val visibleIds = orderedIds.filter { isWalletVisibleInCurrentPersona(it) }
        if (visibleIds.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.reorderWallets(visibleIds)
            refreshWalletLastFullSyncTimes()
        }
    }

    /** True when [walletId] belongs to the current duress/normal persona. */
    private fun isWalletVisibleInCurrentPersona(walletId: String): Boolean {
        val duressWalletId = repository.getDuressWalletId()
        val inDuress = _isDuressMode.value || isPersistedDuressSession()
        return if (inDuress) {
            duressWalletId != null && walletId == duressWalletId
        } else {
            duressWalletId == null || walletId != duressWalletId
        }
    }

    /**
     * Switch to a different wallet
     */
    fun switchWallet(walletId: String) {
        viewModelScope.launch {
            clearSignedBitcoinSend()
            val duressWalletId = repository.getDuressWalletId()
            if (_isDuressMode.value) {
                // Refuse switching to any wallet that is not the decoy while in duress.
                if (duressWalletId == null || walletId != duressWalletId) return@launch
            } else if (duressWalletId != null && walletId == duressWalletId) {
                // Decoy must stay hidden outside duress.
                return@launch
            }
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            _initialSyncComplete.value = false

            when (val result = repository.switchWallet(walletId)) {
                is WalletResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    refreshCurrentWalletSnapshots()
                    refreshWalletLastFullSyncTimes()
                    _events.emit(WalletEvent.WalletSwitched)
                    val isLightningNode =
                        repository.getWalletMetadata(walletId)?.walletKind == WalletKind.LIGHTNING_NODE
                    if (isLightningNode) {
                        disconnectBitcoinForLightningNodeWallet()
                        _initialSyncComplete.value = true
                    } else if (_uiState.value.isConnected) {
                        if (repository.isWatchAddressWallet()) {
                            when (val syncResult = repository.sync()) {
                                is WalletResult.Success -> {
                                    refreshWalletLastFullSyncTime(walletId)
                                    _events.emit(WalletEvent.SyncCompleted)
                                }
                                is WalletResult.Error -> {
                                    if (!syncResult.message.contains("already in progress")) {
                                        _events.emit(WalletEvent.Error(syncResult.message))
                                    }
                                }
                            }
                            _initialSyncComplete.value = true
                        } else {
                            // startRealTimeSubscriptions performs the sync (full when
                            // needsFullSync is set, otherwise change-detected) so an
                            // explicit repository.sync() here would run it twice.
                            launchSubscriptions()
                        }
                    } else {
                        val restoreElectrum =
                            !repository.isUserDisconnected() &&
                                repository.hasUserSelectedElectrumServer() &&
                                repository.getElectrumConfig() != null
                        if (restoreElectrum) {
                            _uiState.value =
                                _uiState.value.copy(
                                    isConnecting = true,
                                    isConnected = false,
                                    electrumBannerDismissed = false,
                                )
                        }
                        _initialSyncComplete.value = true
                        // Returning from a Lightning Node wallet - restore Electrum if needed.
                        if (restoreElectrum) {
                            repository.getElectrumConfig()?.let { connectToElectrum(it) }
                        }
                    }
                }
                is WalletResult.Error -> {
                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            error = result.message,
                        )
                    _events.emit(WalletEvent.Error(result.message))
                }
            }
        }
    }

    /**
     * Get stored Electrum config (active server)
     */
    fun getElectrumConfig(): ElectrumConfig? = repository.getElectrumConfig()

    /**
     * Save a new Electrum server
     */
    fun saveServer(config: ElectrumConfig): ElectrumConfig {
        val savedConfig = repository.saveElectrumServer(config)
        refreshServersState()
        return savedConfig
    }

    /**
     * Delete an Electrum server
     */
    fun deleteServer(serverId: String) {
        val wasActive = repository.getActiveServerId() == serverId
        repository.deleteElectrumServer(serverId)
        if (wasActive) {
            // Stop the heartbeat/watchdog and cancel any pending connection
            stopHeartbeat()
            connectionJob?.cancel()
            connectionJob = null
            _uiState.value =
                _uiState.value.copy(
                    isConnecting = false,
                    isConnected = false,
                    serverVersion = null,
                    error = null,
                )
        }
        refreshServersState()
        _events.tryEmit(WalletEvent.ServerDeleted)
    }

    fun reorderServers(orderedIds: List<String>) {
        secureStorage.reorderElectrumServerIds(orderedIds)
        refreshServersState()
    }

    /**
     * Dismiss the Electrum offline banner until the user reconnects.
     * Persists as "user disconnected" so the choice survives app restarts
     * and suppresses auto-connect.
     */
    fun dismissElectrumConnectionBanner() {
        _uiState.value = _uiState.value.copy(electrumBannerDismissed = true)
        repository.setUserDisconnected(true)
    }

    /**
     * Connect to a saved server by ID
     * Automatically enables/disables Tor based on server type
     */
    fun connectToServer(serverId: String) {
        if (!isAppSessionUnlocked) return
        // Lightning Node wallets do not use Electrum for Layer 1.
        if (isActiveLightningNodeWallet()) {
            disconnectBitcoinForLightningNodeWallet()
            return
        }
        val servers = repository.getAllElectrumServers()
        val serverConfig = servers.find { it.id == serverId }
        val serverRequiresTor = serverConfig?.let { it.useTor || it.isOnionAddress() } == true
        val previousJob = connectionJob
        val epoch = ++bitcoinConnectionEpoch
        updateBitcoinTorStateForServer(serverRequiresTor)
        stopHeartbeat()
        stopReconnectRetry()
        repository.setUserDisconnected(false)
        repository.setUserSelectedElectrumServer(true)
        // Update active server immediately so the UI shows the new server while connecting
        _serversState.value =
            _serversState.value.copy(
                activeServerId = serverId,
                hasUserSelectedServer = true,
            )
        _uiState.value =
            _uiState.value.copy(
                isConnecting = true,
                isConnected = false,
                error = null,
                serverVersion = null,
                electrumBannerDismissed = false,
            )
        connectionJob =
            viewModelScope.launch {
                val thisJob = currentCoroutineContext()[Job] ?: return@launch

                try {
                    if (!prepareBitcoinServerSwitch(epoch, previousJob)) return@launch
                    if (!ensureTorReadyForBitcoin(serverRequiresTor, epoch)) return@launch

                    // Connect with timeout
                    val timeoutMs = if (serverRequiresTor) CONNECTION_TIMEOUT_TOR_MS else CONNECTION_TIMEOUT_CLEARNET_MS
                    val result =
                        withTimeoutOrNull(timeoutMs.milliseconds) {
                            repository.connectToServer(serverId)
                        }

                    if (epoch != bitcoinConnectionEpoch) return@launch

                    when (result) {
                        null -> {
                            // Update UI immediately - don't wait for disconnect IO
                            _uiState.value =
                                _uiState.value.copy(
                                    isConnecting = false,
                                    isConnected = false,
                                    error = "Connection timed out",
                                )
                            _events.emit(WalletEvent.Error("Connection timed out"))
                            launch(Dispatchers.IO) { repository.disconnect() }
                            if (_autoSwitchServer.value) attemptAutoSwitch()
                        }
                        is WalletResult.Success -> {
                            // Query server software version (e.g. "Fulcrum 1.10.0")
                            val serverVersion =
                                withContext(Dispatchers.IO) {
                                    repository.getServerVersion()
                                }
                            _uiState.value =
                                _uiState.value.copy(
                                    isConnecting = false,
                                    isConnected = true,
                                    electrumBannerDismissed = false,
                                    serverVersion = serverVersion,
                                )
                            refreshServersState()
                            _events.emit(WalletEvent.Connected)
                            if (secureStorage.getFeeSource() == SecureStorage.FEE_SOURCE_ELECTRUM) {
                                fetchFeeEstimates(force = true)
                            }
                            startHeartbeat()
                            launchSubscriptions()
                        }
                        is WalletResult.Error -> {
                            _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false)
                            val firstUse = result.exception?.findCause<CertificateFirstUseException>()
                            val mismatch = result.exception?.findCause<CertificateMismatchException>()
                            when {
                                firstUse != null -> {
                                    _certDialogState.value =
                                        CertDialogState(
                                            certInfo = firstUse.certInfo,
                                            isFirstUse = true,
                                            pendingServerId = serverId,
                                        )
                                }
                                mismatch != null -> {
                                    _certDialogState.value =
                                        CertDialogState(
                                            certInfo = mismatch.certInfo,
                                            isFirstUse = false,
                                            oldFingerprint = mismatch.storedFingerprint,
                                            pendingServerId = serverId,
                                        )
                                }
                                else -> {
                                    _uiState.value = _uiState.value.copy(error = result.message)
                                    _events.emit(WalletEvent.Error(result.message))
                                    if (_autoSwitchServer.value) attemptAutoSwitch()
                                }
                            }
                        }
                    }
                } finally {
                    if (connectionJob === thisJob) {
                        connectionJob = null
                    }
                }
            }
    }

    /**
     * "Test connection" from the server dialog. Does not alter the active
     * server, connection state or heartbeat; only prepares Tor when the server
     * needs it.
     */
    suspend fun testElectrumServer(config: ElectrumConfig): ServerConnectionTest =
        withContext(Dispatchers.IO) {
            val needsTor = config.isOnionAddress() || repository.isTorEnabled()
            if (needsTor && !torManager.isReady()) {
                torManager.start()
                if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                    return@withContext ServerConnectionTest.Failure(
                        detail = null,
                        kind = ServerConnectionTest.Failure.Kind.TOR_UNAVAILABLE,
                    )
                }
            }
            repository.testServerConnection(config)
        }

    /**
     * Get the key material (mnemonic and/or extended public key) for a wallet
     */
    fun getKeyMaterial(walletId: String): WalletRepository.WalletKeyMaterial? {
        if (!isWalletVisibleInCurrentPersona(walletId)) return null
        return repository.getKeyMaterial(walletId)
    }

    fun getLiquidDescriptor(walletId: String): String? = repository.getLiquidDescriptor(walletId)

    fun canSignMultisigCosigner(walletId: String): Boolean =
        isWalletVisibleInCurrentPersona(walletId) && repository.canSignMultisigCosigner(walletId)

    fun deriveMultisigCosignerKey(
        walletId: String,
        scriptType: github.aeonbtc.ibiswallet.data.model.MultisigScriptType,
        account: Int = 0,
        customPath: String? = null,
    ): WalletResult<github.aeonbtc.ibiswallet.util.MultisigWizardSupport.CosignerKey> {
        if (!isWalletVisibleInCurrentPersona(walletId)) {
            return WalletResult.Error(appContext.getString(R.string.multisig_error_wallet_unavailable))
        }
        return repository.deriveMultisigCosignerKey(walletId, scriptType, account, customPath)
    }

    fun signMessage(
        walletId: String,
        address: String,
        message: String,
    ): WalletResult<String> = repository.signMessage(walletId, address, message)

    fun verifyMessage(
        address: String,
        message: String,
        signatureBase64: String,
    ): WalletResult<Boolean> = repository.verifyMessage(address, message, signatureBase64)

    fun verifyMessageVariant(
        address: String,
        message: String,
        signatureBase64: String,
    ): WalletResult<github.aeonbtc.ibiswallet.util.Bip322MessageSigner.VerifyOutcome> =
        repository.verifyMessageVariant(address, message, signatureBase64)

    /**
     * Get the last full sync timestamp for a wallet
     */
    fun getLastFullSyncTime(walletId: String): Long? =
        _walletLastFullSyncTimes.value[walletId] ?: repository.getLastFullSyncTime(walletId)

    // ==================== Wallet Export/Import ====================

    // ==================== Full App Backup / Restore ====================

    fun getBackupWalletEntries(): List<github.aeonbtc.ibiswallet.ui.screens.BackupWalletEntry> {
        val duressWalletId = repository.getDuressWalletId()
        val inDuress = _isDuressMode.value || isPersistedDuressSession()
        return repository.getAllWalletIds().mapNotNull { id ->
            // Never list the opposite persona's wallets in backup (leaks dual-wallet setup).
            if (inDuress) {
                if (duressWalletId == null || id != duressWalletId) return@mapNotNull null
            } else if (duressWalletId != null && id == duressWalletId) {
                return@mapNotNull null
            }
            val metadata = repository.getWalletMetadata(id) ?: return@mapNotNull null
            github.aeonbtc.ibiswallet.ui.screens.BackupWalletEntry(
                id = id,
                name = metadata.name,
                type =
                    if (metadata.policyType == WalletPolicyType.MULTISIG) {
                        "${metadata.multisigThreshold ?: 0}-of-${metadata.multisigTotalCosigners ?: 0} Multisig"
                    } else {
                        metadata.addressType.displayName
                    },
                isWatchOnly = metadata.isWatchOnly,
            )
        }
    }

    fun exportFullBackup(
        uri: Uri,
        walletIds: List<String>,
        labelWalletIds: List<String>,
        includeServers: Boolean,
        includeAppSettings: Boolean,
        password: String?,
        authorizedLockedWalletIds: Set<String> = emptySet(),
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)

                val walletsArray = org.json.JSONArray()
                val labelWalletIdSet = labelWalletIds.toSet()
                for (walletId in walletIds) {
                    if (!isWalletVisibleInCurrentPersona(walletId)) continue
                    val metadata = repository.getWalletMetadata(walletId) ?: continue
                    // Per-wallet locks are a session gate - locked wallets leave
                    // the backup unless freshly authorized this session.
                    if (metadata.isLocked && walletId !in authorizedLockedWalletIds) continue
                    val keyMaterial = repository.getKeyMaterial(walletId)
                    if (metadata.walletKind != WalletKind.LIGHTNING_NODE && keyMaterial == null) continue

                    val walletEntry = JSONObject().apply {
                        put("wallet", JSONObject().apply {
                            put("name", metadata.name)
                            put("addressType", metadata.addressType.name)
                            put("derivationPath", metadata.derivationPath)
                            put("network", metadata.network.name)
                            put("isWatchOnly", metadata.isWatchOnly)
                            put("isLocked", metadata.isLocked)
                            put("createdAt", metadata.createdAt)
                            put("seedFormat", metadata.seedFormat.name)
                            put("policyType", metadata.policyType.name)
                            put("walletKind", metadata.walletKind.name)
                            if (metadata.gapLimit != StoredWallet.DEFAULT_GAP_LIMIT) {
                                put("gapLimit", metadata.gapLimit)
                            }
                            metadata.birthdayHeight?.let { put("birthdayHeight", it) }
                            metadata.masterFingerprint?.let { put("masterFingerprint", it) }
                            metadata.multisigThreshold?.let { put("multisigThreshold", it) }
                            metadata.multisigTotalCosigners?.let { put("multisigTotalCosigners", it) }
                            metadata.multisigScriptType?.let { put("multisigScriptType", it.name) }
                            metadata.localCosignerFingerprint?.let { put("localCosignerFingerprint", it) }
                            if (metadata.localCosignerFingerprints.isNotEmpty()) {
                                put("localCosignerFingerprints", org.json.JSONArray(metadata.localCosignerFingerprints))
                            }
                        })
                        put("keyMaterial", JSONObject().apply {
                            keyMaterial?.mnemonic?.let { put("mnemonic", it) }
                            keyMaterial?.passphrase?.let { put("passphrase", it) }
                            keyMaterial?.extendedPublicKey?.let { put("extendedPublicKey", it) }
                            keyMaterial?.extendedPrivateKey?.let { put("extendedPrivateKey", it) }
                            keyMaterial?.watchAddress?.let { put("watchAddress", it) }
                            keyMaterial?.privateKey?.let { put("privateKey", it) }
                            keyMaterial?.multisigConfig?.let {
                                put("multisigConfig", secureStorage.multisigConfigToJson(it))
                            }
                            keyMaterial?.localCosignerKeyMaterial?.let {
                                put("localCosignerKeyMaterial", it)
                            }
                        })

                        if (metadata.walletKind == WalletKind.LIGHTNING_NODE) {
                            put("lightningNodeConfig", lightningNodeConfigToJson(secureStorage.getLightningNodeConfig(walletId)))
                            secureStorage
                                .getLightningNodeLightningAddress(walletId)
                                .takeIf { it.isNotBlank() }
                                ?.let { put("lightningAddress", it) }
                        }

                        put("walletSettings", JSONObject().apply {
                            put("liquidEnabled", repository.isLiquidEnabledForWallet(walletId))
                            put("sparkEnabled", repository.isSparkEnabledForWallet(walletId))
                            put("arkEnabled", repository.isArkEnabledForWallet(walletId))
                            put("layer2Provider", repository.getLayer2ProviderForWallet(walletId).name)
                            if (repository.isLiquidWatchOnly(walletId)) {
                                put("liquidWatchOnly", true)
                            }
                            val liquidDescriptor = repository.getLiquidDescriptor(walletId)
                            if (liquidDescriptor != null) {
                                put("liquidDescriptor", liquidDescriptor)
                            }
                            val liquidGap = repository.getLiquidGapLimit(walletId)
                            if (liquidGap != StoredWallet.DEFAULT_GAP_LIMIT) {
                                put("liquidGapLimit", liquidGap)
                            }
                            val frozen = repository.getFrozenUtxosForWallet(walletId)
                            if (frozen.isNotEmpty()) {
                                put("frozenUtxos", org.json.JSONArray(frozen.toList()))
                            }
                            val silentDestinations = repository.getAllSilentPaymentRecipientsForWallet(walletId)
                            val silentUtxos = repository.getSilentPaymentUtxosForWallet(walletId)
                            if (silentUtxos.isNotEmpty()) {
                                put(
                                    "silentPaymentUtxos",
                                    org.json.JSONArray().apply {
                                        silentUtxos.forEach { utxo ->
                                            put(
                                                JSONObject()
                                                    .put("txid", utxo.txid)
                                                    .put("vout", utxo.vout)
                                                    .put("valueSats", utxo.valueSats.toLong())
                                                    .put("scriptPubKeyHex", utxo.scriptPubKeyHex)
                                                    .put("tweakKeyHex", utxo.tweakKeyHex)
                                                    .put("tweakIndex", utxo.tweakIndex)
                                                    .put("isChange", utxo.isChange)
                                                    .put("height", utxo.height)
                                                    .put("spent", utxo.spent)
                                                    .put("spendTxid", utxo.spendTxid)
                                                    .put("spendFeeSats", utxo.spendFeeSats?.toLong())
                                                    .put("spendAddress", utxo.spendAddress)
                                                    .put("spendTimestamp", utxo.spendTimestamp)
                                                    .put("spendHeight", utxo.spendHeight)
                                                    .put("timestamp", utxo.timestamp),
                                            )
                                        }
                                    },
                                )
                            }
                            if (silentDestinations.isNotEmpty()) {
                                put(
                                    "silentPaymentDestinations",
                                    JSONObject().apply {
                                        silentDestinations.forEach { (txid, recipients) ->
                                            put(
                                                txid,
                                                org.json.JSONArray().apply {
                                                    recipients.forEach { recipient ->
                                                        put(
                                                            JSONObject()
                                                                .put("address", recipient.address)
                                                                .put("amountSats", recipient.amountSats.toLong()),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    },
                                )
                            }
                            // SP scan continuity - without the scan height the
                            // restore rescans from genesis, and without the
                            // pending queue mempool receives awaiting fetch are
                            // lost. Markers keep known-non-SP sends RBF-able.
                            val silentScanHeight = repository.getSilentPaymentScanHeightForWallet(walletId)
                            if (silentScanHeight > 0) {
                                put("silentPaymentScanHeight", silentScanHeight)
                            }
                            val silentPending = repository.getSilentPaymentPendingForWallet(walletId)
                            if (silentPending.isNotEmpty()) {
                                put(
                                    "silentPaymentPending",
                                    org.json.JSONArray().apply {
                                        silentPending.forEach { item ->
                                            put(
                                                JSONObject()
                                                    .put("txHash", item.txHash)
                                                    .put("tweakKey", item.tweakKey)
                                                    .put("height", item.height)
                                                    .put("firstSeenMs", item.firstSeenMs)
                                                    .put("lastSeenMs", item.lastSeenMs),
                                            )
                                        }
                                    },
                                )
                            }
                            val knownNonSp = repository.getKnownNonSilentPaymentTxidsForWallet(walletId)
                            if (knownNonSp.isNotEmpty()) {
                                put("silentPaymentKnownNonSp", org.json.JSONArray(knownNonSp))
                            }
                            // SP scan opt-in must survive restore - without it a
                            // restored receiver silently stops detecting new
                            // payments. Omit defaults to keep backups small.
                            if (repository.getSilentPaymentReceiveModeForWallet(walletId)) {
                                put("silentPaymentReceiveMode", true)
                            }
                            if (repository.hasTouchedSilentPaymentReceiveModeForWallet(walletId)) {
                                put("silentPaymentReceiveTouched", true)
                            }
                            val silentLabels = repository.getSilentPaymentLabelsForWallet(walletId)
                            if (silentLabels.isNotEmpty()) {
                                put(
                                    "silentPaymentLabels",
                                    org.json.JSONArray().apply {
                                        silentLabels.forEach { label ->
                                            put(
                                                JSONObject()
                                                    .put("label", label.label)
                                                    .put("name", label.name)
                                                    .put("address", label.address)
                                                    .put("createdAt", label.createdAt),
                                            )
                                        }
                                    },
                                )
                            }
                            val arkFundingTxids = repository.getArkFundingTxidsForWallet(walletId)
                            if (arkFundingTxids.isNotEmpty()) {
                                put("arkFundingTxids", org.json.JSONArray(arkFundingTxids))
                            }
                            // VTXO key restoral after a session-DB wipe needs the
                            // highest revealed index; footprints alone may be pruned.
                            val arkMaxKeyIndex = secureStorage.getArkMaxRevealedKeyIndex(walletId)
                            if (arkMaxKeyIndex >= 0) {
                                put("arkMaxRevealedKeyIndex", arkMaxKeyIndex)
                            }
                        })

                        // Full backup intentionally excludes the local Bark DB (seed+ASP
                        // rebuild; durable copies live on the external SAF folder).
                        // exportArkWalletDataBase64 always returns null - nothing is
                        // embedded, including for legacy callers.

                        if (walletId in labelWalletIdSet) {
                            val addrLabels = repository.getAllAddressLabelsForWallet(walletId)
                            val txLabels = repository.getAllTransactionLabelsForWallet(walletId)
                            val liquidMetadata = secureStorage.getLiquidMetadataSnapshot(walletId)
                            val liquidAddrLabels = repository.getAllLiquidAddressLabelsForWallet(walletId)
                            val sparkAddrLabels = repository.getAllSparkAddressLabelsForWallet(walletId)
                            val sparkTxLabels = repository.getAllSparkTransactionLabelsForWallet(walletId)
                            val arkAddrLabels = repository.getAllArkAddressLabelsForWallet(walletId)
                            val arkMovementLabels = repository.getAllArkMovementLabelsForWallet(walletId)
                            val lnNodeLabels = repository.getAllLnNodeLabelsForWallet(walletId)
                            val lnNodeOnchainLabels = repository.getAllLnNodeOnchainLabelsForWallet(walletId)
                            // Intentionally excluded from the full backup (documented):
                            // pending LN invoices (1h TTL, ephemeral), hidden
                            // history item ids (local-only deletions), wallet
                            // state cache (rebuilt on sync), and the unilateral
                            // exit tx set/funding (separate exportSparkExitBackup
                            // flow - an exit in progress must be re-checked,
                            // not restored, after a restore).
                            val sparkMetadata =
                                SparkBackupMetadata(
                                    transactionSources = repository.getAllSparkTransactionSourcesForWallet(walletId),
                                    paymentRecipients = repository.getAllSparkPaymentRecipientsForWallet(walletId),
                                    depositAddresses = repository.getAllSparkDepositAddressesForWallet(walletId),
                                    pendingDeposits = secureStorage.getAllSparkPendingDeposits(walletId),
                                    onchainDepositAddress = secureStorage.getSparkOnchainDepositAddress(walletId),
                                )
                            put("labels", JSONObject().apply {
                                put("addresses", JSONObject().apply { addrLabels.forEach { (k, v) -> put(k, v) } })
                                put("transactions", JSONObject().apply { txLabels.forEach { (k, v) -> put(k, v) } })
                                put("liquidAddresses", JSONObject().apply {
                                    liquidAddrLabels.forEach { (k, v) -> put(k, v) }
                                })
                                put("liquidTransactions", JSONObject().apply {
                                    liquidMetadata.txLabels.forEach { (k, v) -> put(k, v) }
                                })
                                put("sparkAddresses", JSONObject().apply { sparkAddrLabels.forEach { (k, v) -> put(k, v) } })
                                put("sparkTransactions", JSONObject().apply { sparkTxLabels.forEach { (k, v) -> put(k, v) } })
                                put("arkAddresses", JSONObject().apply { arkAddrLabels.forEach { (k, v) -> put(k, v) } })
                                put("arkMovements", JSONObject().apply { arkMovementLabels.forEach { (k, v) -> put(k, v) } })
                                put("lnNodeLabels", JSONObject().apply { lnNodeLabels.forEach { (k, v) -> put(k, v) } })
                                put("lnNodeOnchainLabels", JSONObject().apply {
                                    lnNodeOnchainLabels.forEach { (k, v) -> put(k, v) }
                                })
                            })
                            if (!sparkMetadata.isEmpty()) {
                                put("sparkMetadata", BackupJsonAdapters.Spark.metadataToJson(sparkMetadata))
                            }

                            val bitcoinSwapDetails = repository.getAllTransactionSwapDetailsForWallet(walletId)
                            val bitcoinTransactionSources = repository.getAllTransactionSourcesForWallet(walletId)
                            if (liquidMetadata.txSources.isNotEmpty() || liquidMetadata.txSwapDetails.isNotEmpty()) {
                                put(
                                    "liquidMetadata",
                                    BackupJsonAdapters.Liquid.metadataToJson(
                                        transactionSources = liquidMetadata.txSources,
                                        swapDetails = liquidMetadata.txSwapDetails,
                                    ),
                                )
                            }
                            if (bitcoinTransactionSources.isNotEmpty() || bitcoinSwapDetails.isNotEmpty()) {
                                put(
                                    "bitcoinMetadata",
                                    BackupJsonAdapters.Bitcoin.metadataToJson(
                                        transactionSources = bitcoinTransactionSources,
                                        swapDetails = bitcoinSwapDetails,
                                    ),
                                )
                            }
                        }
                    }
                    walletsArray.put(walletEntry)
                }

                val payloadJson = JSONObject().apply {
                    put("ibisFullBackup", true)
                    put("version", 1)
                    put("encrypted", password != null)
                    put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
                    put("wallets", walletsArray)

                    if (includeServers) {
                        val serverSettings = buildServerSettingsJson()
                        put("serverSettings", serverSettings)
                        put("electrumServers", serverSettings.getJSONArray("electrumServers"))
                        put("liquidServers", serverSettings.getJSONArray("liquidServers"))
                    }

                    if (includeAppSettings) {
                        put("appSettings", JSONObject().apply {
                            // Intentionally exclude Security screen settings from full app backups.
                            put("layer1Denomination", secureStorage.getLayer1Denomination())
                            put("layer2Denomination", repository.getLayer2Denomination())
                            put("appLocale", repository.getAppLocale().storageValue)
                            put("swipeMode", secureStorage.getSwipeMode())
                            put("balanceDateFormat", secureStorage.getBalanceDateFormat())
                            put("themeMode", secureStorage.getThemeMode())
                            put("typeface", secureStorage.getTypeface())
                            put("autoSwitchServer", secureStorage.isAutoSwitchServerEnabled())
                            put("torEnabled", repository.isTorEnabled())
                            put("spendUnconfirmed", repository.getSpendUnconfirmed())
                            put("rbfEnabled", repository.getRbfEnabled())
                            put("requireCoinControl", repository.getRequireCoinControl())
                            put("consolidateChange", repository.getConsolidateChange())
                            put("dustMaxSats", repository.getDustMaxSats())
                            put("dustProtectionEnabled", repository.getDustProtectionEnabled())
                            put("payjoinEnabled", repository.isPayjoinEnabled())
                            put("payjoinTorEnabled", repository.isPayjoinTorEnabled())
                            put("psbtQrDensity", secureStorage.getPsbtQrDensity().name)
                            put("psbtQrBrightness", secureStorage.getPsbtQrBrightness().toDouble())
                            put("nfcEnabled", repository.isNfcEnabled())
                            put("privacyMode", secureStorage.getPrivacyMode())
                            put("privacyModeHintSeen", repository.hasSeenPrivacyModeHint())
                            put("walletNotificationsEnabled", repository.isWalletNotificationsEnabled())
                            put("foregroundConnectivityEnabled", repository.isForegroundConnectivityEnabled())
                            put("appUpdateCheckEnabled", repository.isAppUpdateCheckEnabled())
                            secureStorage.getSeenAppUpdateVersion()?.let { put("seenAppUpdateVersion", it) }
                            put("mempoolServer", secureStorage.getMempoolServer())
                            repository.getCustomMempoolUrl()?.let { put("mempoolCustomUrl", it) }
                            put("feeSource", secureStorage.getFeeSource())
                            repository.getCustomFeeSourceUrl()?.let { put("feeSourceCustomUrl", it) }
                            put("priceSource", secureStorage.getPriceSource())
                            put("priceCurrency", repository.getPriceCurrency())
                            put("historicalTxFiatEnabled", repository.isHistoricalTxFiatEnabled())
                            put("layer2Enabled", repository.isLayer2Enabled())
                            put("sparkLayer2Enabled", repository.isSparkLayer2Enabled())
                            put("arkLayer2Enabled", repository.isArkLayer2Enabled())
                            put(
                                "arkAutoDelegatedRefreshEnabled",
                                repository.isArkAutoDelegatedRefreshEnabled(),
                            )
                            put(
                                "arkAutoDbBackupEnabled",
                                repository.isArkAutoDbBackupEnabled(),
                            )
                            repository.getArkAutoDbBackupFolderUri()?.let {
                                put("arkAutoDbBackupFolderUri", it)
                            }
                            put("lightningNodeLayer2Enabled", secureStorage.isLightningNodeLayer2Enabled())
                            put("arkServerAddress", secureStorage.getArkServerAddress())
                            put("arkEsploraAddress", secureStorage.getArkEsploraAddress())
                            put("arkCustomEsploraAddress", secureStorage.getArkCustomEsploraAddress())
                            put("arkExplorer", secureStorage.getArkExplorer())
                            secureStorage.getCustomArkExplorerUrl()?.takeIf { it.isNotBlank() }?.let {
                                put("arkExplorerCustomUrl", it)
                            }
                            put("arkAutoBoardEnabled", secureStorage.isArkAutoBoardEnabled())
                            put("arkEsploraAutoFallback", secureStorage.getArkEsploraAutoFallback())
                            put("liquidTorEnabled", repository.isLiquidTorEnabled())
                                            put("sideSwapApiSource", repository.getSideSwapApiSource())
                                            put("liquidAutoSwitch", repository.isLiquidAutoSwitchEnabled())
                            put("electrumServerSelectedByUser", repository.hasUserSelectedElectrumServer())
                            put("liquidServerSelectedByUser", repository.hasUserSelectedLiquidServer())
                            put("liquidExplorer", repository.getLiquidExplorer())
                            repository.getCustomLiquidExplorerUrl()?.let { put("liquidExplorerCustomUrl", it) }
                        })
                    }
                }

                val outputJson = if (password != null) {
                    val plaintext = payloadJson.toString().toByteArray(Charsets.UTF_8)
                    val encrypted = encryptData(plaintext, password)
                    JSONObject().apply {
                        put("ibisFullBackup", true)
                        put("version", 1)
                        put("encrypted", true)
                        put("salt", Base64.encodeToString(encrypted.salt, Base64.NO_WRAP))
                        put("iv", Base64.encodeToString(encrypted.iv, Base64.NO_WRAP))
                        put("data", Base64.encodeToString(encrypted.ciphertext, Base64.NO_WRAP))
                    }
                } else {
                    payloadJson
                }

                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(outputJson.toString(2).toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open output stream")
                }

                _uiState.value = _uiState.value.copy(isLoading = false)
                _fullBackupResultMessage.value =
                    when {
                        walletIds.isNotEmpty() -> "Successfully exported ${walletIds.size} wallet(s)"
                        includeServers || includeAppSettings -> "Successfully exported settings"
                        else -> "Successfully exported backup"
                    }
                _events.emit(
                    WalletEvent.WalletExported(
                        if (walletIds.isNotEmpty()) {
                            "Full backup (${walletIds.size} wallets)"
                        } else {
                            "Full backup (settings)"
                        },
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Export failed")
                _fullBackupResultMessage.value = "Export failed"
                _events.emit(WalletEvent.Error("Full backup export failed"))
            }
        }
    }

    suspend fun parseFullBackup(
        uri: Uri,
        password: String?,
    ): JSONObject {
        return withContext(Dispatchers.IO) {
            val rawBytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                it.readBytesWithLimit(InputLimits.BACKUP_FILE_BYTES)
            } ?: throw IllegalStateException("Could not read file")

            val fileJson = JSONObject(String(rawBytes, Charsets.UTF_8))

            if (!fileJson.optBoolean("ibisFullBackup", false)) {
                throw IllegalStateException("Not a full Ibis backup file. Use Manage Wallets to restore single-wallet backups.")
            }

            if (fileJson.optBoolean("encrypted", false)) {
                if (password.isNullOrEmpty()) {
                    throw IllegalStateException("This backup is encrypted. Please enter the password.")
                }
                val salt = Base64.decode(fileJson.getString("salt"), Base64.NO_WRAP)
                val iv = Base64.decode(fileJson.getString("iv"), Base64.NO_WRAP)
                val ciphertext = Base64.decode(fileJson.getString("data"), Base64.NO_WRAP)
                val plaintext = decryptData(EncryptedPayload(salt, iv, ciphertext), password)
                JSONObject(String(plaintext, Charsets.UTF_8))
            } else {
                fileJson
            }
        }
    }

    suspend fun importFullBackup(
        backupJson: JSONObject,
        walletIds: List<String>,
        labelWalletIds: List<String>,
        importServers: Boolean,
        importAppSettings: Boolean,
    ): Boolean {
        return try {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            var walletsImported = 0
            var walletsSkipped = 0
            var walletsFailed = 0
            val selectedWalletIdSet = walletIds.toSet()
            val labelWalletIdSet = labelWalletIds.toSet()

            if (selectedWalletIdSet.isNotEmpty() || labelWalletIdSet.isNotEmpty()) {
                val walletsArray = backupJson.optJSONArray("wallets") ?: org.json.JSONArray()
                val existingWalletIdsByIdentity =
                    repository.getAllWalletIds().mapNotNull { id ->
                        repository.getKeyMaterial(id)?.let { material ->
                            backupIdentityForKeyMaterial(material)?.let { identity -> identity to id }
                        }
                    }.toMap().toMutableMap()
                // LN Node wallets have no key material to dedupe on - use the
                // connection identity (type/host/port/URI) instead.
                val existingLnWalletIdsByIdentity =
                    repository.getAllWalletIds().mapNotNull { id ->
                        repository.getWalletMetadata(id)
                            ?.takeIf { it.walletKind == WalletKind.LIGHTNING_NODE }
                            ?.let { lnConfigIdentity(secureStorage.getLightningNodeConfig(id)) to id }
                    }.toMap().toMutableMap()

                for (i in 0 until walletsArray.length()) {
                    val walletSelectionId = i.toString()
                    val shouldImportWallet = walletSelectionId in selectedWalletIdSet
                    val shouldImportLabels = walletSelectionId in labelWalletIdSet
                    if (!shouldImportWallet && !shouldImportLabels) continue

                    // Malformed entries must not abort the whole restore - skip them
                    // and keep importing the remaining wallets.
                    val entry = walletsArray.optJSONObject(i)
                    val walletObj = entry?.optJSONObject("wallet")
                    val keyMaterialObj = entry?.optJSONObject("keyMaterial")
                    if (entry == null || walletObj == null || keyMaterialObj == null) {
                        if (shouldImportWallet) {
                            walletsFailed++
                        }
                        continue
                    }

                    // Lightning Node wallets carry no key material (parseBackupJson
                    // would reject them) - create directly from the connection config.
                    if (walletObj.optString("walletKind", "") == WalletKind.LIGHTNING_NODE.name) {
                        if (shouldImportWallet) {
                            try {
                                val lnConfig =
                                    entry.optJSONObject("lightningNodeConfig")
                                        ?.let { lightningNodeConfigFromJson(it) }
                                        ?: LightningNodeConfig()
                                val existingLnId = existingLnWalletIdsByIdentity[lnConfigIdentity(lnConfig)]
                                if (existingLnId != null) {
                                    walletsSkipped++
                                } else {
                                    when (
                                        val createResult =
                                            repository.createLightningNodeWallet(
                                                walletObj.optString("name", "Lightning Node"),
                                                lnConfig,
                                            )
                                    ) {
                                        is WalletResult.Success -> {
                                            walletsImported++
                                            existingLnWalletIdsByIdentity[lnConfigIdentity(lnConfig)] =
                                                createResult.data
                                            // Re-applies the config with restoreNeedsConfirm=true
                                            // so the rail stays offline until the user confirms.
                                            restoreWalletSettings(createResult.data, entry)
                                            if (shouldImportLabels) {
                                                restoreLabelsForWallet(createResult.data, entry)
                                            }
                                        }
                                        is WalletResult.Error -> {
                                            if (BuildConfig.DEBUG) {
                                                android.util.Log.w("WalletViewModel", "LN wallet import failed - ${createResult.message}")
                                            }
                                            walletsFailed++
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                if (BuildConfig.DEBUG) {
                                    android.util.Log.w("WalletViewModel", "Skip LN wallet import - ${e.message}")
                                }
                                walletsFailed++
                            }
                        }
                        continue
                    }

                    val parsed =
                        try {
                            BitcoinUtils.parseBackupJson(walletObj, keyMaterialObj)
                        } catch (e: Exception) {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w("WalletViewModel", "Skip wallet import - ${e.message}")
                            }
                            if (shouldImportWallet) {
                                walletsFailed++
                            }
                            continue
                        }
                    val backupIdentity = backupIdentityForBackupJson(keyMaterialObj)

                    val existingId = backupIdentity?.let { existingWalletIdsByIdentity[it] }
                    if (existingId != null) {
                        if (shouldImportWallet) {
                            walletsSkipped++
                        }
                        // Do NOT apply backup settings (frozen UTXOs, lock state, layer-2
                        // config) to an existing wallet - the entry is reported as
                        // "skipped (already exist)", so mutating it would silently alter
                        // the wallet. Labels are restored only when explicitly selected.
                        if (shouldImportLabels) {
                            restoreLabelsForWallet(existingId, entry)
                        }
                        continue
                    }

                    if (shouldImportWallet) {
                        try {
                            val network = BitcoinUtils.parseSupportedWalletNetwork(parsed.network)
                            val seedFormat =
                                parsed.seedFormat
                                    .takeIf { it.isNotBlank() }
                                    ?.let { SeedFormat.valueOf(it) }
                                    ?: SeedFormat.BIP39

                            // Clamp gap limit from untrusted backup data - an unbounded
                            // value would derive billions of addresses (hang/OOM) at import.
                            val gapLimit =
                                walletObj.optInt("gapLimit", StoredWallet.DEFAULT_GAP_LIMIT)
                                    .coerceIn(1, StoredWallet.MAX_GAP_LIMIT)
                            val fingerprint = walletObj.optString("masterFingerprint", "").ifBlank { null }
                            val birthdayHeight =
                                walletObj.optInt("birthdayHeight", 0).takeIf { it > 0 }
                            val multisigConfig =
                                keyMaterialObj.optJSONObject("multisigConfig")?.let {
                                    secureStorage.multisigConfigFromJson(it)
                                }

                            val config = WalletImportConfig(
                                name = parsed.name,
                                keyMaterial = parsed.keyMaterial,
                                addressType = parsed.addressType,
                                passphrase = parsed.passphrase,
                                customDerivationPath = parsed.customDerivationPath,
                                network = network,
                                isWatchOnly = parsed.isWatchOnly,
                                seedFormat = seedFormat,
                                gapLimit = gapLimit,
                                masterFingerprint = fingerprint,
                                birthdayHeight = birthdayHeight,
                                multisigConfig = multisigConfig,
                                localCosignerKeyMaterial =
                                    keyMaterialObj.optString("localCosignerKeyMaterial", "").ifBlank { null },
                            )
                            // importWallet reports validation/duplicate failures via
                            // WalletResult.Error (it does not throw) and only switches
                            // the active wallet on success - so the result MUST be
                            // checked before applying this entry's settings/labels,
                            // otherwise they would be written onto the wrong wallet.
                            when (val importResult = repository.importWallet(config)) {
                                is WalletResult.Success -> {
                                    val newWalletId = repository.getActiveWalletId()
                                    if (newWalletId == null) {
                                        walletsFailed++
                                    } else {
                                        walletsImported++
                                        backupIdentity?.let { existingWalletIdsByIdentity[it] = newWalletId }
                                        restoreWalletSettings(newWalletId, entry)
                                        // Legacy embedded arkData is ignored (mailbox rescan
                                        // required) - see importArkWalletDataBase64.
                                        restoreArkWalletData(newWalletId, entry)
                                        if (shouldImportLabels) {
                                            restoreLabelsForWallet(newWalletId, entry)
                                        }
                                    }
                                }
                                is WalletResult.Error -> {
                                    if (BuildConfig.DEBUG) {
                                        android.util.Log.w("WalletViewModel", "Wallet import failed - ${importResult.message}")
                                    }
                                    walletsFailed++
                                }
                            }
                        } catch (e: Exception) {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w("WalletViewModel", "Skip wallet import - ${e.message}")
                            }
                            walletsFailed++
                        }
                    }
                }
            }

            if (importServers) {
                val serverSettingsObj = BackupJsonAdapters.Server.settingsFromBackup(backupJson)
                if (serverSettingsObj.length() > 0) {
                    restoreServerSettings(serverSettingsObj)
                }
            }

            if (importAppSettings) {
                val settingsObj = backupJson.optJSONObject("appSettings")
                if (settingsObj != null) {
                    restoreAppSettings(settingsObj)
                }
            }

            _uiState.value = _uiState.value.copy(isLoading = false)

            val msg = buildString {
                append("Restored successfully.")
                if (walletsImported > 0) append(" $walletsImported wallet(s) imported.")
                if (walletsSkipped > 0) append(" $walletsSkipped skipped (already exist).")
                if (walletsFailed > 0) append(" $walletsFailed failed to import.")
            }
            _fullBackupResultMessage.value = msg
            _events.emit(WalletEvent.WalletImported)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.value = _uiState.value.copy(isLoading = false, error = "Restore failed")
            _fullBackupResultMessage.value = "Restore failed"
            _events.emit(WalletEvent.Error("Restore failed"))
            false
        }
    }

    private fun backupIdentityForKeyMaterial(material: WalletRepository.WalletKeyMaterial): String? {
        val typeAndValue =
            when {
                material.mnemonic != null -> "mnemonic:${material.mnemonic.trim()}"
                material.privateKey != null -> "privateKey:${material.privateKey.trim()}"
                material.extendedPrivateKey != null ->
                    "extendedPrivateKey:${material.extendedPrivateKey.trim()}"
                material.watchAddress != null -> "watchAddress:${material.watchAddress.trim()}"
                material.extendedPublicKey != null -> "extendedPublicKey:${material.extendedPublicKey.trim()}"
                else -> null
            } ?: return null

        return backupIdentity(
            typeAndValue = typeAndValue,
            passphrase = material.passphrase,
            localCosignerKeyMaterial = material.localCosignerKeyMaterial,
        )
    }

    private fun backupIdentityForBackupJson(keyMaterialObj: JSONObject): String? {
        val mnemonic = keyMaterialObj.optBackupString("mnemonic")
        val privateKey = keyMaterialObj.optBackupString("privateKey")
        val extendedPrivateKey = keyMaterialObj.optBackupString("extendedPrivateKey")
        val watchAddress = keyMaterialObj.optBackupString("watchAddress")
        val extendedPublicKey = keyMaterialObj.optBackupString("extendedPublicKey")
        val typeAndValue =
            when {
                mnemonic != null -> "mnemonic:${mnemonic.trim()}"
                privateKey != null -> "privateKey:${privateKey.trim()}"
                extendedPrivateKey != null -> "extendedPrivateKey:${extendedPrivateKey.trim()}"
                // Legacy backups stored xprv under extendedPublicKey - identity still unique.
                extendedPublicKey != null && BitcoinUtils.isExtendedPrivateKeyMaterial(extendedPublicKey) ->
                    "extendedPrivateKey:${extendedPublicKey.trim()}"
                watchAddress != null -> "watchAddress:${watchAddress.trim()}"
                extendedPublicKey != null -> "extendedPublicKey:${extendedPublicKey.trim()}"
                else -> null
            } ?: return null

        return backupIdentity(
            typeAndValue = typeAndValue,
            passphrase = keyMaterialObj.optBackupString("passphrase"),
            localCosignerKeyMaterial = keyMaterialObj.optBackupString("localCosignerKeyMaterial"),
        )
    }

    private fun backupIdentity(
        typeAndValue: String,
        passphrase: String?,
        localCosignerKeyMaterial: String?,
    ): String =
        listOf(
            typeAndValue,
            "passphrase:${passphrase ?: ""}",
            "localCosigner:${localCosignerKeyMaterial?.trim() ?: ""}",
        ).joinToString("|")

    private fun JSONObject.optBackupString(name: String): String? =
        optString(name, null.toString()).let { value ->
            if (value == "null" || value.isBlank()) null else value
        }

    private fun lightningNodeConfigToJson(config: LightningNodeConfig): JSONObject =
        JSONObject().apply {
            put("type", config.type.name)
            put("host", config.host)
            put("port", config.port)
            put("useTor", config.useTor)
            put("macaroonHex", config.macaroonHex)
            put("tlsCertPem", config.tlsCertPem)
            put("useTls", config.tlsEnabled)
            // Legacy flag is never restored as true without explicit consent, so
            // never export an inferred-true value - mirror the explicit ack only.
            put("allowInsecureTls", config.acknowledgedInsecure)
            put("acknowledgedInsecure", config.acknowledgedInsecure)
            put("preferSessionTls", config.preferSessionTls)
            put("nwcUri", config.nwcUri)
            put("clnRune", config.clnRune)
        }

    private fun lightningNodeConfigFromJson(json: JSONObject): LightningNodeConfig {
        val tlsCertPem = json.optString("tlsCertPem", "")
        val type =
            github.aeonbtc.ibiswallet.data.model.parseLightningNodeConnectionType(
                json.optString("type"),
            )
        val hasUseTls = json.has("useTls")
        val useTls =
            if (hasUseTls) {
                json.optBoolean("useTls", false)
            } else {
                // Pre-useTls backups - TLS only when a cert was saved or allowInsecure was false.
                tlsCertPem.isNotBlank() || !json.optBoolean("allowInsecureTls", true)
            }
        val defaultPort =
            if (type == github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.CLN_REST) {
                LightningNodeConfig.DEFAULT_CLN_REST_PORT
            } else {
                LightningNodeConfig.DEFAULT_LND_REST_PORT
            }
        val host = json.optString("host", "")
        val port = json.optInt("port", defaultPort)
        if (type == github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.LND_REST ||
            type == github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.CLN_REST
        ) {
            if (ServerUrlValidator.validateHostAndPort(host, port) != null) {
                return LightningNodeConfig()
            }
        }
        return LightningNodeConfig(
            type = type,
            host = host,
            port = port,
            useTor = json.optBoolean("useTor", false),
            macaroonHex = json.optString("macaroonHex", ""),
            tlsCertPem = if (useTls) tlsCertPem else "",
            useTls = useTls,
            allowInsecureTls =
                if (json.has("acknowledgedInsecure")) {
                    // Explicit ack present - mirror it, never trust a standalone
                    // allowInsecureTls=true without ack in the same JSON.
                    json.optBoolean("acknowledgedInsecure", false)
                } else {
                    // Pre-fix backups never recorded explicit consent (any true
                    // came from silent derivation), so fail closed - force
                    // re-pin or re-acknowledgment after restore.
                    false
                },
            // Explicit ack is never inferred - pre-fix backups must re-pin or
            // re-acknowledge before credentials travel over clearnet again.
            acknowledgedInsecure = json.optBoolean("acknowledgedInsecure", false),
            preferSessionTls = false,
            nwcUri = json.optString("nwcUri", ""),
            clnRune = json.optString("clnRune", ""),
        ).withOnionOnlyTor()
    }

    private fun lnConfigIdentity(config: LightningNodeConfig): String =
        "${config.type}|${config.host}|${config.port}|${config.nwcUri}"

    private fun buildServerSettingsJson(): JSONObject {
        val activeId = repository.getActiveServerId()
        val activeLiquidId = repository.getActiveLiquidServerId()
        return JSONObject().apply {
            put(
                "electrumServers",
                org.json.JSONArray().apply {
                    repository.getAllElectrumServers().forEach { server ->
                        put(
                            JSONObject().apply {
                                put("name", server.name ?: "")
                                put("url", server.url)
                                put("port", server.port)
                                put("useSsl", server.useSsl)
                                put("useTor", server.useTor)
                                if (server.id == activeId) put("isActive", true)
                            },
                        )
                    }
                },
            )
            put(
                "liquidServers",
                org.json.JSONArray().apply {
                    repository.getAllLiquidServers().forEach { server ->
                        put(
                            JSONObject().apply {
                                put("name", server.name)
                                put("url", server.url)
                                put("port", server.port)
                                put("useSsl", server.useSsl)
                                put("useTor", server.useTor)
                                if (server.id == activeLiquidId) put("isActive", true)
                            },
                        )
                    }
                },
            )
            put(
                "blockExplorer",
                JSONObject().apply {
                    put("source", secureStorage.getMempoolServer())
                    repository.getCustomMempoolUrl()?.takeIf { it.isNotBlank() }?.let { put("customUrl", it) }
                },
            )
            put(
                "feeSource",
                JSONObject().apply {
                    put("source", secureStorage.getFeeSource())
                    repository.getCustomFeeSourceUrl()?.takeIf { it.isNotBlank() }?.let { put("customUrl", it) }
                },
            )
            put("priceSource", secureStorage.getPriceSource())
            put("priceCurrency", repository.getPriceCurrency())
            put("historicalTxFiatEnabled", repository.isHistoricalTxFiatEnabled())
            put("liquidExplorer", repository.getLiquidExplorer())
            repository.getCustomLiquidExplorerUrl()?.takeIf { it.isNotBlank() }?.let {
                put("liquidExplorerCustomUrl", it)
            }
            put("arkExplorer", secureStorage.getArkExplorer())
            secureStorage.getCustomArkExplorerUrl()?.takeIf { it.isNotBlank() }?.let {
                put("arkExplorerCustomUrl", it)
            }
            put("liquidTorEnabled", repository.isLiquidTorEnabled())
            put("liquidAutoSwitch", repository.isLiquidAutoSwitchEnabled())
            put("electrumServerSelectedByUser", repository.hasUserSelectedElectrumServer())
            put("liquidServerSelectedByUser", repository.hasUserSelectedLiquidServer())
            put("autoSwitchServer", secureStorage.isAutoSwitchServerEnabled())
            put("sideSwapApiSource", repository.getSideSwapApiSource())
        }
    }

    private fun restoreArkWalletData(walletId: String, walletEntry: JSONObject) {
        walletEntry.optString("arkData", "").takeIf { it.isNotBlank() }?.let { arkData ->
            runCatching { repository.importArkWalletDataBase64(walletId, arkData) }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    SecureLog.w(
                        TAG,
                        "Ark data restore failed - ${error.message}",
                        releaseMessage = "Ark DB restore failed",
                    )
                    viewModelScope.launch {
                        _events.emit(
                            WalletEvent.Error(
                                message =
                                    error.message?.takeIf { it.isNotBlank() }
                                        ?: "Ark DB restore failed",
                            ),
                        )
                    }
                }
        }
    }

    private fun restoreLabelsForWallet(walletId: String, walletEntry: JSONObject) {
        val labelsObj = walletEntry.optJSONObject("labels")
        val addrLabels = labelsObj?.optJSONObject("addresses")
        val txLabels = labelsObj?.optJSONObject("transactions")
        val liquidAddrLabels = labelsObj?.optJSONObject("liquidAddresses")
        val liquidTxLabels = labelsObj?.optJSONObject("liquidTransactions")
        val sparkAddrLabels = labelsObj?.optJSONObject("sparkAddresses")
        val sparkTxLabels = labelsObj?.optJSONObject("sparkTransactions")
        val arkAddrLabels = labelsObj?.optJSONObject("arkAddresses")
        val arkMovementLabels = labelsObj?.optJSONObject("arkMovements")
        val lnNodeLabels = labelsObj?.optJSONObject("lnNodeLabels")
        val lnNodeOnchainLabels = labelsObj?.optJSONObject("lnNodeOnchainLabels")

        // Labels come from an untrusted backup file - sanitize control characters
        // so a crafted label can't inject line breaks into the UI.
        val restoredAddressLabels = mutableMapOf<String, String>()
        addrLabels?.keys()?.forEach { addr ->
            BitcoinUtils.sanitizeExternalLabel(addrLabels.optString(addr, ""))
                ?.let { restoredAddressLabels[addr] = it }
        }
        repository.saveAddressLabelsForWallet(walletId, restoredAddressLabels)

        val restoredTransactionLabels = mutableMapOf<String, String>()
        txLabels?.keys()?.forEach { txid ->
            BitcoinUtils.sanitizeExternalLabel(txLabels.optString(txid, ""))
                ?.let { restoredTransactionLabels[txid] = it }
        }
        repository.saveTransactionLabelsForWallet(walletId, restoredTransactionLabels)

        val restoredLiquidAddressLabels = mutableMapOf<String, String>()
        liquidAddrLabels?.keys()?.forEach { address ->
            BitcoinUtils.sanitizeExternalLabel(liquidAddrLabels.optString(address, ""))
                ?.let { restoredLiquidAddressLabels[address] = it }
        }
        repository.saveLiquidAddressLabelsForWallet(walletId, restoredLiquidAddressLabels)

        val restoredLiquidTransactionLabels = mutableMapOf<String, String>()
        liquidTxLabels?.keys()?.forEach { txid ->
            BitcoinUtils.sanitizeExternalLabel(liquidTxLabels.optString(txid, ""))
                ?.let { restoredLiquidTransactionLabels[txid] = it }
        }
        repository.saveLiquidTransactionLabelsForWallet(walletId, restoredLiquidTransactionLabels)

        val restoredSparkAddressLabels = mutableMapOf<String, String>()
        sparkAddrLabels?.keys()?.forEach { address ->
            BitcoinUtils.sanitizeExternalLabel(sparkAddrLabels.optString(address, ""))
                ?.let { restoredSparkAddressLabels[address] = it }
        }
        repository.saveSparkAddressLabelsForWallet(walletId, restoredSparkAddressLabels)

        val restoredSparkTransactionLabels = mutableMapOf<String, String>()
        sparkTxLabels?.keys()?.forEach { paymentId ->
            BitcoinUtils.sanitizeExternalLabel(sparkTxLabels.optString(paymentId, ""))
                ?.let { restoredSparkTransactionLabels[paymentId] = it }
        }
        repository.saveSparkTransactionLabelsForWallet(walletId, restoredSparkTransactionLabels)
        restoreSparkMetadataForWallet(walletId, walletEntry.optJSONObject("sparkMetadata"))

        val restoredArkAddressLabels = mutableMapOf<String, String>()
        arkAddrLabels?.keys()?.forEach { address ->
            BitcoinUtils.sanitizeExternalLabel(arkAddrLabels.optString(address, ""))
                ?.let { restoredArkAddressLabels[address] = it }
        }
        repository.saveArkAddressLabelsForWallet(walletId, restoredArkAddressLabels)

        val restoredArkMovementLabels = mutableMapOf<String, String>()
        arkMovementLabels?.keys()?.forEach { movementId ->
            BitcoinUtils.sanitizeExternalLabel(arkMovementLabels.optString(movementId, ""))
                ?.let { restoredArkMovementLabels[movementId] = it }
        }
        repository.saveArkMovementLabelsForWallet(walletId, restoredArkMovementLabels)

        val restoredLnNodeLabels = mutableMapOf<String, String>()
        lnNodeLabels?.keys()?.forEach { ref ->
            BitcoinUtils.sanitizeExternalLabel(lnNodeLabels.optString(ref, ""))
                ?.let { restoredLnNodeLabels[ref] = it }
        }
        repository.saveLnNodeLabelsForWallet(walletId, restoredLnNodeLabels)

        val restoredLnNodeOnchainLabels = mutableMapOf<String, String>()
        lnNodeOnchainLabels?.keys()?.forEach { txid ->
            BitcoinUtils.sanitizeExternalLabel(lnNodeOnchainLabels.optString(txid, ""))
                ?.let { restoredLnNodeOnchainLabels[txid] = it }
        }
        repository.saveLnNodeOnchainLabelsForWallet(walletId, restoredLnNodeOnchainLabels)

        val metadataObj = walletEntry.optJSONObject("liquidMetadata")
        BackupJsonAdapters.Liquid.transactionSourcesFromMetadata(metadataObj).forEach { (txid, source) ->
            repository.saveLiquidTransactionSourceForWallet(walletId, txid, source)
        }
        BackupJsonAdapters.Liquid.swapDetailsFromMetadata(metadataObj).forEach { (txid, details) ->
            repository.saveLiquidSwapDetailsForWallet(walletId, txid, details)
        }
        BackupJsonAdapters.Bitcoin.swapDetailsFromMetadata(walletEntry.optJSONObject("bitcoinMetadata"))
            .forEach { (txid, details) ->
                repository.saveTransactionSwapDetailsForWallet(walletId, txid, details)
            }
        BackupJsonAdapters.Bitcoin.transactionSourcesFromMetadata(walletEntry.optJSONObject("bitcoinMetadata"))
            .forEach { (txid, source) ->
                repository.saveTransactionSourceForWallet(walletId, txid, source)
            }
    }

    private fun restoreLiquidServers(serversArray: org.json.JSONArray?): String? {
        if (serversArray == null || serversArray.length() == 0) return null
        val existingByKey =
            repository.getAllLiquidServers()
                .associateBy { "${it.cleanUrl()}:${it.port}" }
                .toMutableMap()
        var restoredActiveId: String? = null

        for (i in 0 until serversArray.length()) {
            val obj = serversArray.optJSONObject(i) ?: continue
            val url = obj.optString("url", "")
            if (url.isBlank()) continue
            val port = obj.optInt("port", 995)
            val useSsl = obj.optBoolean("useSsl", true)
            val useTor = obj.optBoolean("useTor", false)

            // Reject malformed hosts/ports - a backup is not a trusted source.
            // Plaintext/clearnet Liquid Electrum is allowed (same as UI server entry):
            // the user must still TOFU-verify the SSL cert on first connect when SSL is on.
            if (ServerUrlValidator.validateHostAndPort(url, port) != null) {
                SecureLog.w(
                    TAG,
                    "Skipping Liquid server from backup with invalid host/port",
                    releaseMessage = "Backup contained an invalid Liquid server",
                )
                continue
            }
            val key =
                "${github.aeonbtc.ibiswallet.data.model.LiquidElectrumConfig(url = url, port = port).cleanUrl()}:$port"
            val existing = existingByKey[key]
            val config =
                github.aeonbtc.ibiswallet.data.model.LiquidElectrumConfig(
                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                    name = obj.optString("name", existing?.name.orEmpty()),
                    url = url,
                    port = port,
                    useSsl = useSsl,
                    useTor = useTor,
                )
            repository.saveLiquidServer(config)
            existingByKey[key] = config
            if (obj.optBoolean("isActive", false)) {
                restoredActiveId = config.id
            }
        }
        if (restoredActiveId != null) {
            repository.setActiveLiquidServerId(restoredActiveId)
            repository.setUserSelectedLiquidServer(true)
        }
        return restoredActiveId
    }

    private fun restoreAppSettings(settings: JSONObject) {
        // Security screen settings are intentionally not restored from full app backups.
        settings.optString("layer1Denomination", "").takeIf { it.isNotBlank() }
            ?.let { secureStorage.setLayer1Denomination(it) }
        settings.optString("layer2Denomination", "").takeIf { it.isNotBlank() }
            ?.let { repository.setLayer2Denomination(it) }
        settings.optString("appLocale", "").takeIf { it.isNotBlank() }
            ?.let { repository.setAppLocale(AppLocale.fromStorageValue(it)) }
        settings.optString("swipeMode", "").takeIf { it.isNotBlank() }
            ?.let { repository.setSwipeMode(it) }
        settings.optString("balanceDateFormat", "").takeIf { it.isNotBlank() }
            ?.let { repository.setBalanceDateFormat(it) }
        settings.optString("themeMode", "").takeIf { it.isNotBlank() }
            ?.let { repository.setThemeMode(it) }
        settings.optString("typeface", "").takeIf { it.isNotBlank() }
            ?.let { repository.setTypeface(it) }
        if (settings.has("torEnabled")) secureStorage.setTorEnabled(settings.getBoolean("torEnabled"))
        if (settings.has("spendUnconfirmed")) repository.setSpendUnconfirmed(settings.getBoolean("spendUnconfirmed"))
        if (settings.has("rbfEnabled")) repository.setRbfEnabled(settings.getBoolean("rbfEnabled"))
        if (settings.has("requireCoinControl")) {
            repository.setRequireCoinControl(settings.getBoolean("requireCoinControl"))
        }
        if (settings.has("consolidateChange")) {
            repository.setConsolidateChange(settings.getBoolean("consolidateChange"))
        }
        if (settings.has("dustMaxSats")) {
            repository.setDustMaxSats(settings.optLong("dustMaxSats", DustPolicy.DEFAULT_MAX_DUST_SATS))
        }
        if (settings.has("dustProtectionEnabled")) {
            repository.setDustProtectionEnabled(settings.getBoolean("dustProtectionEnabled"))
        }
        if (settings.has("payjoinEnabled")) {
            repository.setPayjoinEnabled(settings.getBoolean("payjoinEnabled"))
        }
        if (settings.has("payjoinTorEnabled")) {
            repository.setPayjoinTorEnabled(settings.getBoolean("payjoinTorEnabled"))
        }
        // Custom Payjoin directory/relay overrides were removed; fixed public
        // directories and independent OHTTP relays are used instead.
        settings.optString("psbtQrDensity", "").takeIf { it.isNotBlank() }?.let { name ->
            try { repository.setPsbtQrDensity(SecureStorage.QrDensity.valueOf(name)) } catch (_: Exception) {}
        }
        if (settings.has("psbtQrBrightness")) {
            repository.setPsbtQrBrightness(settings.getDouble("psbtQrBrightness").toFloat())
        }
        if (settings.has("nfcEnabled")) repository.setNfcEnabled(settings.getBoolean("nfcEnabled"))
        if (settings.has("privacyMode")) secureStorage.setPrivacyMode(settings.getBoolean("privacyMode"))
        if (settings.has("privacyModeHintSeen")) {
            repository.setHasSeenPrivacyModeHint(settings.getBoolean("privacyModeHintSeen"))
        }
        if (settings.has("walletNotificationsEnabled")) repository.setWalletNotificationsEnabled(settings.getBoolean("walletNotificationsEnabled"))
        if (settings.has("foregroundConnectivityEnabled")) {
            repository.setForegroundConnectivityEnabled(settings.getBoolean("foregroundConnectivityEnabled"))
        }
        if (settings.has("appUpdateCheckEnabled")) {
            repository.setAppUpdateCheckEnabled(settings.getBoolean("appUpdateCheckEnabled"))
        }
        if (settings.has("seenAppUpdateVersion")) {
            secureStorage.setSeenAppUpdateVersion(
                settings.optString("seenAppUpdateVersion", "").ifBlank { null },
            )
        }
        if (settings.has("layer2Enabled")) repository.setLayer2Enabled(settings.getBoolean("layer2Enabled"))
        if (settings.has("sparkLayer2Enabled")) {
            repository.setSparkLayer2Enabled(settings.getBoolean("sparkLayer2Enabled"))
        }
        if (settings.has("arkLayer2Enabled")) {
            repository.setArkLayer2Enabled(settings.getBoolean("arkLayer2Enabled"))
        }
        if (settings.has("arkAutoDelegatedRefreshEnabled")) {
            repository.setArkAutoDelegatedRefreshEnabled(
                settings.getBoolean("arkAutoDelegatedRefreshEnabled"),
            )
        }
        if (settings.has("arkAutoDbBackupEnabled")) {
            repository.setArkAutoDbBackupEnabled(settings.getBoolean("arkAutoDbBackupEnabled"))
        }
        if (settings.has("arkAutoBoardEnabled")) {
            secureStorage.setArkAutoBoardEnabled(settings.getBoolean("arkAutoBoardEnabled"))
        }
        if (settings.has("arkEsploraAutoFallback")) {
            secureStorage.setArkEsploraAutoFallback(settings.getBoolean("arkEsploraAutoFallback"))
        }
        // SAF tree URI is device-local - never restore onto another install.
        // An enabled-with-no-folder state would silently no-op every backup:
        // reset to disabled so the user re-picks a folder explicitly.
        if (secureStorage.isArkAutoDbBackupEnabled() &&
            secureStorage.getArkAutoDbBackupFolderUri().isNullOrBlank()
        ) {
            repository.setArkAutoDbBackupEnabled(false)
        }
        if (settings.has("lightningNodeLayer2Enabled")) {
            secureStorage.setLightningNodeLayer2Enabled(settings.getBoolean("lightningNodeLayer2Enabled"))
        }
        // Collect first, apply both-or-neither - a testnet ASP paired with a mainnet
        // Esplora passes per-URL validation but can never open (Bark is mainnet-only),
        // so restoring half the pair would strand the wallet on a cryptic error.
        var restoredArkAsp: String? = null
        var restoredArkEsplora: String? = null
        restoreValidatedArkEndpoint(
            value = settings.optString("arkServerAddress", ""),
            onValid = { restoredArkAsp = it },
            debugMessage = "Skipping Ark server URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid Ark server URL",
        )
        restoreValidatedArkEndpoint(
            value = settings.optString("arkEsploraAddress", ""),
            onValid = { restoredArkEsplora = it },
            debugMessage = "Skipping Ark Esplora URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid Ark Esplora URL",
        )
        val aspCandidate = restoredArkAsp
        val esploraCandidate = restoredArkEsplora
        if (aspCandidate != null && esploraCandidate != null &&
            !github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isConsistentPair(
                aspCandidate,
                esploraCandidate,
            )
        ) {
            SecureLog.w(
                TAG,
                "Skipping Ark endpoints from backup - ASP and Esplora look like different networks",
                releaseMessage = "Backup Ark endpoints look like different networks",
            )
        } else {
            aspCandidate?.let(secureStorage::setArkServerAddress)
            esploraCandidate?.let(secureStorage::setArkEsploraAddress)
        }
        restoreValidatedArkEndpoint(
            value = settings.optString("arkCustomEsploraAddress", ""),
            onValid = { secureStorage.setArkCustomEsploraAddress(it) },
            debugMessage = "Skipping custom Ark Esplora URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid custom Ark Esplora URL",
        )

        // These keys are exported into appSettings but were historically only
        // applied by restoreServerSettings - a user importing app settings
        // without servers would silently lose them. Restore them here too.
        if (settings.has("autoSwitchServer")) {
            secureStorage.setAutoSwitchServerEnabled(settings.getBoolean("autoSwitchServer"))
        }
        settings.optString("mempoolServer", "").takeIf { it.isNotBlank() }
            ?.let { repository.setMempoolServer(it) }
        restoreValidatedUrl(
            value = settings.optString("mempoolCustomUrl", ""),
            onValid = repository::setCustomMempoolUrl,
            debugMessage = "Skipping custom mempool URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid block explorer URL",
        )
        settings.optString("feeSource", "").takeIf {
            it.isNotBlank() && it != SecureStorage.FEE_SOURCE_CUSTOM
        }?.let { repository.setFeeSource(it) }
        restoreValidatedUrl(
            value = settings.optString("feeSourceCustomUrl", ""),
            onValid = repository::setCustomFeeSourceUrl,
            debugMessage = "Skipping custom fee source URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid fee source URL",
        )
        settings.optString("priceSource", "").takeIf { it.isNotBlank() }
            ?.let { repository.setPriceSource(it) }
        settings.optString("priceCurrency", "").takeIf { it.isNotBlank() }
            ?.let { repository.setPriceCurrency(it) }
        if (settings.has("historicalTxFiatEnabled")) {
            repository.setHistoricalTxFiatEnabled(settings.getBoolean("historicalTxFiatEnabled"))
        }
        if (settings.has("liquidTorEnabled")) {
            repository.setLiquidTorEnabled(settings.getBoolean("liquidTorEnabled"))
        }
        settings.optString("sideSwapApiSource", "").takeIf { it.isNotBlank() }
            ?.let { repository.setSideSwapApiSource(it) }
        if (settings.has("liquidAutoSwitch")) {
            repository.setLiquidAutoSwitchEnabled(settings.getBoolean("liquidAutoSwitch"))
        }
        if (settings.has("electrumServerSelectedByUser")) {
            val selected = settings.getBoolean("electrumServerSelectedByUser")
            // Don't clear selection if an active Electrum server is already set
            // (e.g. just restored via server settings in the same import).
            repository.setUserSelectedElectrumServer(
                selected || repository.getActiveServerId() != null,
            )
        }
        if (settings.has("liquidServerSelectedByUser")) {
            val selected = settings.getBoolean("liquidServerSelectedByUser")
            repository.setUserSelectedLiquidServer(
                selected || repository.getActiveLiquidServerId() != null,
            )
        }
        settings.optString("liquidExplorer", "").takeIf { it.isNotBlank() }
            ?.let { repository.setLiquidExplorer(it) }
        restoreValidatedUrl(
            value = settings.optString("liquidExplorerCustomUrl", ""),
            onValid = repository::setCustomLiquidExplorerUrl,
            debugMessage = "Skipping custom Liquid explorer URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid Liquid explorer URL",
        )
        settings.optString("arkExplorer", "").takeIf { it.isNotBlank() }
            ?.let { secureStorage.setArkExplorer(it) }
        restoreValidatedUrl(
            value = settings.optString("arkExplorerCustomUrl", ""),
            onValid = { secureStorage.setCustomArkExplorerUrl(it) },
            debugMessage = "Skipping custom Ark explorer URL from backup - failed validation",
            releaseMessage = "Backup contained an invalid Ark explorer URL",
        )
    }

    private fun restoreWalletSettings(walletId: String, walletEntry: JSONObject) {
        val settingsObj = walletEntry.optJSONObject("walletSettings")
        if (settingsObj != null) {
            restoreWalletSettingsObject(walletId, settingsObj)
        }

        // Lightning Node connection + optional public Lightning Address share string.
        // Secrets are kept so a user's own backup can re-fill the form, but the rail
        // stays disabled until they open Connection and save (no auto-dial).
        walletEntry.optJSONObject("lightningNodeConfig")?.let { configJson ->
            val restored = lightningNodeConfigFromJson(configJson)
            if (restored.type != github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.NONE) {
                secureStorage.setLightningNodeConfig(walletId, restored)
                secureStorage.setLightningNodeRestoreNeedsConfirm(walletId, true)
            }
        }
        restoreLightningNodeWalletExtras(walletId, walletEntry)

        val walletObj = walletEntry.optJSONObject("wallet")
        // Wallet lock requires app security to unlock - never strand a restored
        // wallet behind a lock the user cannot open on a security-NONE install.
        if (walletObj != null && walletObj.optBoolean("isLocked", false) &&
            secureStorage.getSecurityMethod() != SecureStorage.SecurityMethod.NONE
        ) {
            repository.setWalletLocked(walletId, true)
        }
    }

    private fun restoreWalletSettingsObject(walletId: String, settingsObj: JSONObject?) {
        settingsObj ?: return
        if (settingsObj.has("liquidEnabled")) {
            repository.setLiquidEnabledForWallet(walletId, settingsObj.getBoolean("liquidEnabled"))
        }
        if (settingsObj.has("sparkEnabled")) {
            repository.setSparkEnabledForWallet(walletId, settingsObj.getBoolean("sparkEnabled"))
        }
        if (settingsObj.has("arkEnabled")) {
            repository.setArkEnabledForWallet(walletId, settingsObj.getBoolean("arkEnabled"))
        }
        settingsObj.optString("layer2Provider", "").takeIf { it.isNotBlank() }?.let { providerName ->
            runCatching {
                repository.setLayer2ProviderForWallet(
                    walletId,
                    github.aeonbtc.ibiswallet.data.model.Layer2Provider.valueOf(providerName),
                )
            }
        }
        // A backup is untrusted input. A Liquid descriptor is only authoritative
        // for a watch-only wallet (where it is the sole key material). For a
        // seed/private-key wallet the descriptor must be re-derived from the
        // seed on load; accepting a backup-provided descriptor would let a
        // crafted backup redirect L-BTC receive addresses to the attacker.
        val backupWalletIsWatchOnly =
            secureStorage.getWalletMetadata(walletId)?.isWatchOnly == true
        if (backupWalletIsWatchOnly && settingsObj.has("liquidWatchOnly")) {
            repository.setLiquidWatchOnly(walletId, settingsObj.getBoolean("liquidWatchOnly"))
        }
        if (backupWalletIsWatchOnly && settingsObj.has("liquidDescriptor")) {
            repository.setLiquidDescriptor(walletId, settingsObj.getString("liquidDescriptor"))
        }
        if (settingsObj.has("liquidGapLimit")) {
            repository.setLiquidGapLimit(
                walletId,
                settingsObj.getInt("liquidGapLimit").coerceIn(1, StoredWallet.MAX_GAP_LIMIT),
            )
        }
        val frozenArr = settingsObj.optJSONArray("frozenUtxos")
        if (frozenArr != null && frozenArr.length() > 0) {
            val outpoints = (0 until frozenArr.length()).map { frozenArr.getString(it) }.toSet()
            repository.setFrozenUtxosForWallet(walletId, outpoints)
        }
        val fundingArr = settingsObj.optJSONArray("arkFundingTxids")
        if (fundingArr != null) {
            val txids = (0 until fundingArr.length()).mapNotNull { i ->
                fundingArr.optString(i, "").takeIf { it.isNotBlank() }
            }
            repository.setArkFundingTxidsForWallet(walletId, txids)
        }
        if (settingsObj.has("arkMaxRevealedKeyIndex")) {
            val restoredMax = settingsObj.optInt("arkMaxRevealedKeyIndex", -1)
            if (restoredMax >= 0) {
                secureStorage.recordArkRevealedKeyIndex(walletId, restoredMax)
            }
        }
        settingsObj.optJSONObject("silentPaymentDestinations")?.let { destObj ->
            val destinations = mutableMapOf<String, List<Recipient>>()
            destObj.keys().forEach { txid ->
                val arr = destObj.optJSONArray(txid) ?: return@forEach
                val recipients =
                    (0 until arr.length()).mapNotNull { i ->
                        val item = arr.optJSONObject(i) ?: return@mapNotNull null
                        val address = item.optString("address", "")
                        val amountSats = item.optLong("amountSats", -1L)
                        if (!github.aeonbtc.ibiswallet.util.SilentPayment.isSilentPaymentAddress(address)) {
                            return@mapNotNull null
                        }
                        if (amountSats <= 0L) return@mapNotNull null
                        Recipient(address = address, amountSats = amountSats.toULong())
                    }
                if (txid.isNotBlank() && recipients.isNotEmpty()) {
                    destinations[txid] = recipients
                }
            }
            if (destinations.isNotEmpty()) {
                repository.saveSilentPaymentRecipientsForWallet(walletId, destinations)
            }
        }
        val silentUtxosArr = settingsObj.optJSONArray("silentPaymentUtxos")
        if (silentUtxosArr != null && silentUtxosArr.length() > 0) {
            val utxos =
                (0 until silentUtxosArr.length()).mapNotNull { i ->
                    val item = silentUtxosArr.optJSONObject(i) ?: return@mapNotNull null
                    val txid = item.optString("txid", "")
                    val script = item.optString("scriptPubKeyHex", "")
                    val tweak = item.optString("tweakKeyHex", "")
                    val valueSats = item.optLong("valueSats", -1L)
                    if (txid.isBlank() || script.isBlank() || tweak.isBlank() || valueSats < 0L) {
                        return@mapNotNull null
                    }
                    github.aeonbtc.ibiswallet.data.model.SilentPaymentUtxo(
                        txid = txid,
                        vout = item.optInt("vout", 0),
                        valueSats = valueSats.toULong(),
                        scriptPubKeyHex = script,
                        tweakKeyHex = tweak,
                        tweakIndex = item.optInt("tweakIndex", 0),
                        isChange = item.optBoolean("isChange", false),
                        height = item.optInt("height", 0),
                        spent = item.optBoolean("spent", false),
                        spendTxid = item.optString("spendTxid", "").takeIf { it.isNotBlank() },
                        spendFeeSats = item.optLong("spendFeeSats", -1L).takeIf { it >= 0L }?.toULong(),
                        spendAddress = item.optString("spendAddress", "").takeIf { it.isNotBlank() },
                        spendTimestamp = item.optLong("spendTimestamp", 0L).takeIf { it > 0L },
                        spendHeight = item.optInt("spendHeight", 0),
                        timestamp = item.optLong("timestamp", 0L).takeIf { it > 0L },
                    )
                }
            if (utxos.isNotEmpty()) {
                // Merge - never overwrite - restoring onto a live walletId with
                // newer UTXOs must not clobber them (a clobbered receive older
                // than the height-100 rescan window would stay invisible until
                // manual rescan). Union by outpoint, preferring confirmed and
                // spent state from either side.
                val merged =
                    repository.getSilentPaymentUtxosForWallet(walletId)
                        .associateBy { "${it.txid.lowercase()}:${it.vout}" }
                        .toMutableMap()
                for (incoming in utxos) {
                    val key = "${incoming.txid.lowercase()}:${incoming.vout}"
                    val prev = merged[key]
                    merged[key] =
                        if (prev == null) {
                            incoming
                        } else {
                            prev.copy(
                                height = maxOf(prev.height, incoming.height),
                                spent = prev.spent || incoming.spent,
                                spendTxid = prev.spendTxid ?: incoming.spendTxid,
                                spendFeeSats = prev.spendFeeSats ?: incoming.spendFeeSats,
                                spendAddress = prev.spendAddress ?: incoming.spendAddress,
                                spendTimestamp = prev.spendTimestamp ?: incoming.spendTimestamp,
                                spendHeight = maxOf(prev.spendHeight, incoming.spendHeight),
                                timestamp = prev.timestamp ?: incoming.timestamp,
                            )
                        }
                }
                repository.saveSilentPaymentUtxosForWallet(walletId, merged.values.toList())
            }
        }
        // SP scan continuity - restore height/pending/markers when present.
        // Height only moves forward; pending merges by txHash keeping the
        // earliest firstSeen so TTL isn't extended by the restore; markers
        // never overwrite existing records.
        settingsObj.optInt("silentPaymentScanHeight", 0).takeIf { it > 0 }?.let { imported ->
            val current = repository.getSilentPaymentScanHeightForWallet(walletId)
            if (imported > current) {
                repository.setSilentPaymentScanHeightForWallet(walletId, imported)
            }
        }
        settingsObj.optJSONArray("silentPaymentPending")?.let { arr ->
            if (arr.length() > 0) {
                val existing =
                    repository.getSilentPaymentPendingForWallet(walletId).associateBy {
                        it.txHash.lowercase()
                    }.toMutableMap()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val txHash = item.optString("txHash", "")
                    val tweakKey = item.optString("tweakKey", "")
                    if (txHash.isBlank() || tweakKey.isBlank()) continue
                    val key = txHash.lowercase()
                    val incoming =
                        github.aeonbtc.ibiswallet.data.model.SilentPaymentPendingItem(
                            txHash = txHash,
                            tweakKey = tweakKey,
                            height = item.optInt("height", 0),
                            firstSeenMs = item.optLong("firstSeenMs", System.currentTimeMillis()),
                            lastSeenMs = item.optLong("lastSeenMs", 0L),
                        )
                    val prev = existing[key]
                    existing[key] =
                        if (prev == null) {
                            incoming
                        } else {
                            prev.copy(
                                height = maxOf(prev.height, incoming.height),
                                firstSeenMs = minOf(prev.firstSeenMs, incoming.firstSeenMs),
                                lastSeenMs = maxOf(prev.lastSeenMs, incoming.lastSeenMs),
                            )
                        }
                }
                repository.saveSilentPaymentPendingForWallet(walletId, existing.values.toList())
            }
        }
        settingsObj.optJSONArray("silentPaymentKnownNonSp")?.let { arr ->
            for (i in 0 until arr.length()) {
                val txid = arr.optString(i, "")
                if (txid.isBlank()) continue
                repository.saveKnownNonSilentPaymentMarkerForWallet(walletId, txid)
            }
        }
        if (settingsObj.has("silentPaymentReceiveMode") || settingsObj.has("silentPaymentReceiveTouched")) {
            repository.setSilentPaymentReceiveModeForWallet(
                walletId,
                settingsObj.optBoolean("silentPaymentReceiveMode", false),
                settingsObj.optBoolean("silentPaymentReceiveTouched", false),
            )
        }
        settingsObj.optJSONArray("silentPaymentLabels")?.let { arr ->
            val restored =
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    val label = obj.optInt("label", 0)
                    val name = obj.optString("name", "").trim()
                    val address = obj.optString("address", "").trim()
                    if (label <= 0 || name.isBlank() || address.isBlank()) {
                        null
                    } else {
                        github.aeonbtc.ibiswallet.data.model.SilentPaymentLabel(
                            label = label,
                            name = name,
                            address = address,
                            createdAt = obj.optLong("createdAt", 0L),
                        )
                    }
                }
            if (restored.isNotEmpty()) {
                repository.saveSilentPaymentLabelsForWallet(walletId, restored)
            }
        }
    }

    fun restoreLightningNodeWalletExtras(
        walletId: String,
        walletEntry: JSONObject,
    ) {
        // Config is restored elsewhere when present; handle optional LN Address.
        walletEntry.optString("lightningAddress", "").takeIf { it.isNotBlank() }?.let { address ->
            secureStorage.setLightningNodeLightningAddress(walletId, address.trim())
        }
    }

    private fun restoreSparkMetadataForWallet(
        walletId: String,
        sparkMetadataObj: JSONObject?,
    ) {
        val metadata = BackupJsonAdapters.Spark.metadataFromJson(sparkMetadataObj) ?: return
        metadata.transactionSources.forEach { (paymentId, source) ->
            repository.saveSparkTransactionSourceForWallet(walletId, paymentId, source)
        }
        metadata.paymentRecipients.forEach { (paymentId, recipient) ->
            repository.saveSparkPaymentRecipientForWallet(walletId, paymentId, recipient)
        }
        metadata.depositAddresses.forEach { (txid, address) ->
            repository.saveSparkDepositAddressForWallet(walletId, txid, address)
        }
        // The on-chain deposit address is a live receive capability, not a
        // label. A backup cannot prove it belongs to this seed, so never
        // restore it (or attacker-chosen pending deposits) from backup input.
        // The Spark SDK derives a fresh address on the next receive request.
        // Pending deposits are rediscovered from the SDK on sync.
    }

    /**
     * Restore server settings from a backup JSON object.
     * Merges Bitcoin and Liquid Electrum servers (skipping duplicates by url+port),
     * then restores explorer and related connectivity settings.
     */
    private fun restoreServerSettings(serverSettingsObj: JSONObject) {
        try {
            // Restore Electrum servers (merge by host:port; update name/ssl/tor when present)
            val serversArray = serverSettingsObj.optJSONArray("electrumServers")
            var restoredElectrumActiveId: String? = null
            if (serversArray != null) {
                val existingByKey =
                    repository.getAllElectrumServers()
                        .associateBy { "${it.cleanUrl()}:${it.port}" }
                        .toMutableMap()

                for (i in 0 until serversArray.length()) {
                    val serverObj = serversArray.optJSONObject(i) ?: continue
                    val url = serverObj.optString("url", "")
                    if (url.isBlank()) continue
                    val port = serverObj.optInt("port", 50001)
                    val useSsl = serverObj.optBoolean("useSsl", false)
                    val rawUseTor = serverObj.optBoolean("useTor", false)
                    val cleaned = ElectrumConfig(url = url).cleanUrl()
                    val useTor = rawUseTor || cleaned.endsWith(".onion", ignoreCase = true)
                    val key = "$cleaned:$port"

                    // Reject malformed hosts/ports - backups are not trusted input.
                    if (ServerUrlValidator.validateHostAndPort(url, port) != null) {
                        SecureLog.w(
                            TAG,
                            "Skipping Electrum server from backup with invalid host/port",
                            releaseMessage = "Backup contained an invalid Electrum server",
                        )
                        continue
                    }
                    // Refuse to silently add a plaintext + non-Tor server from
                    // backup. Auto-switch could later promote such a server to
                    // active and the user would have no awareness of the trust
                    // downgrade. A determined user can re-add it manually.
                    if (!useSsl && !useTor) {
                        SecureLog.w(
                            TAG,
                            "Skipping Electrum server from backup that uses neither SSL nor Tor",
                            releaseMessage = "Backup contained an untrusted Electrum server",
                        )
                        continue
                    }

                    val existing = existingByKey[key]
                    val newConfig =
                        ElectrumConfig(
                            id = existing?.id,
                            name = serverObj.optString("name", "").ifBlank { existing?.name },
                            url = url,
                            port = port,
                            useSsl = useSsl,
                            useTor = useTor,
                        )
                    val saved = repository.saveElectrumServer(newConfig)
                    existingByKey[key] = saved
                    if (serverObj.optBoolean("isActive", false)) {
                        restoredElectrumActiveId = saved.id
                    }
                }

                restoredElectrumActiveId?.let { activeId ->
                    secureStorage.setActiveServerId(activeId)
                    repository.setUserSelectedElectrumServer(true)
                }
            }

            val restoredLiquidActiveId =
                restoreLiquidServers(serverSettingsObj.optJSONArray("liquidServers"))
            if (serverSettingsObj.has("autoSwitchServer")) {
                secureStorage.setAutoSwitchServerEnabled(serverSettingsObj.getBoolean("autoSwitchServer"))
            }
            serverSettingsObj.optString("priceSource", "").takeIf { it.isNotBlank() }
                ?.let { repository.setPriceSource(it) }
            serverSettingsObj.optString("priceCurrency", "").takeIf { it.isNotBlank() }
                ?.let { repository.setPriceCurrency(it) }
            if (serverSettingsObj.has("historicalTxFiatEnabled")) {
                repository.setHistoricalTxFiatEnabled(serverSettingsObj.getBoolean("historicalTxFiatEnabled"))
            }
            if (serverSettingsObj.has("liquidTorEnabled")) {
                repository.setLiquidTorEnabled(serverSettingsObj.getBoolean("liquidTorEnabled"))
            }
            if (serverSettingsObj.has("liquidAutoSwitch")) {
                repository.setLiquidAutoSwitchEnabled(serverSettingsObj.getBoolean("liquidAutoSwitch"))
            }
            // Apply selection flags after server lists. Never clear a just-restored
            // active server with a stale false flag from appSettings-only backups.
            if (serverSettingsObj.has("electrumServerSelectedByUser")) {
                val selected = serverSettingsObj.getBoolean("electrumServerSelectedByUser")
                repository.setUserSelectedElectrumServer(
                    selected || restoredElectrumActiveId != null,
                )
            } else if (restoredElectrumActiveId != null) {
                repository.setUserSelectedElectrumServer(true)
            }
            if (serverSettingsObj.has("liquidServerSelectedByUser")) {
                val selected = serverSettingsObj.getBoolean("liquidServerSelectedByUser")
                repository.setUserSelectedLiquidServer(
                    selected || restoredLiquidActiveId != null,
                )
            } else if (restoredLiquidActiveId != null) {
                repository.setUserSelectedLiquidServer(true)
            }
            refreshServersState()
            serverSettingsObj.optString("liquidExplorer", "").takeIf { it.isNotBlank() }
                ?.let { repository.setLiquidExplorer(it) }
            restoreValidatedUrl(
                value = serverSettingsObj.optString("liquidExplorerCustomUrl", ""),
                onValid = repository::setCustomLiquidExplorerUrl,
                debugMessage = "Skipping custom Liquid explorer URL from backup - failed validation",
                releaseMessage = "Backup contained an invalid Liquid explorer URL",
            )
            serverSettingsObj.optString("arkExplorer", "").takeIf { it.isNotBlank() }
                ?.let { secureStorage.setArkExplorer(it) }
            restoreValidatedUrl(
                value = serverSettingsObj.optString("arkExplorerCustomUrl", ""),
                onValid = { secureStorage.setCustomArkExplorerUrl(it) },
                debugMessage = "Skipping custom Ark explorer URL from backup - failed validation",
                releaseMessage = "Backup contained an invalid Ark explorer URL",
            )
            serverSettingsObj.optString("sideSwapApiSource", "").takeIf { it.isNotBlank() }
                ?.let { repository.setSideSwapApiSource(it) }

            val explorerObj = serverSettingsObj.optJSONObject("blockExplorer")
            if (explorerObj != null) {
                explorerObj.optString("source", "").takeIf { it.isNotBlank() }
                    ?.let { repository.setMempoolServer(it) }
                restoreValidatedUrl(
                    value = explorerObj.optString("customUrl", ""),
                    onValid = repository::setCustomMempoolUrl,
                    debugMessage = "Skipping custom mempool URL from backup - failed validation",
                    releaseMessage = "Backup contained an invalid block explorer URL",
                )
            }

            val feeObj = serverSettingsObj.optJSONObject("feeSource")
            if (feeObj != null) {
                feeObj.optString("source", "").takeIf {
                    it.isNotBlank() && it != SecureStorage.FEE_SOURCE_CUSTOM
                }?.let { repository.setFeeSource(it) }
                restoreValidatedUrl(
                    value = feeObj.optString("customUrl", ""),
                    onValid = repository::setCustomFeeSourceUrl,
                    debugMessage = "Skipping custom fee source URL from backup - failed validation",
                    releaseMessage = "Backup contained an invalid fee source URL",
                )
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                android.util.Log.w("WalletViewModel", "Failed to restore server settings - ${e.message}")
            }
        }
    }

    private fun restoreValidatedUrl(
        value: String,
        onValid: (String) -> Unit,
        debugMessage: String,
        releaseMessage: String,
    ) {
        if (value.isBlank()) return
        if (ServerUrlValidator.validate(value) == null) {
            onValid(value)
        } else {
            SecureLog.w(TAG, debugMessage, releaseMessage = releaseMessage)
        }
    }

    private fun restoreValidatedArkEndpoint(
        value: String,
        onValid: (String) -> Unit,
        debugMessage: String,
        releaseMessage: String,
    ) {
        if (value.isBlank()) return
        val normalized = github.aeonbtc.ibiswallet.util.ArkEndpointValidator.normalize(value)
        if (github.aeonbtc.ibiswallet.util.ArkEndpointValidator.isValid(normalized)) {
            onValid(normalized)
        } else {
            SecureLog.w(TAG, debugMessage, releaseMessage = releaseMessage)
        }
    }

    // ==================== Encryption Helpers ====================
    // Delegates to CryptoUtils for testability.

    private data class EncryptedPayload(
        val salt: ByteArray,
        val iv: ByteArray,
        val ciphertext: ByteArray,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is EncryptedPayload) return false
            return salt.contentEquals(other.salt) &&
                iv.contentEquals(other.iv) &&
                ciphertext.contentEquals(other.ciphertext)
        }

        override fun hashCode(): Int {
            var result = salt.contentHashCode()
            result = 31 * result + iv.contentHashCode()
            result = 31 * result + ciphertext.contentHashCode()
            return result
        }

        fun toCryptoPayload() = CryptoUtils.EncryptedPayload(salt, iv, ciphertext)
    }

    private fun encryptData(
        plaintext: ByteArray,
        password: String,
    ): EncryptedPayload {
        val result = CryptoUtils.encrypt(plaintext, password, PBKDF2_ITERATIONS)
        return EncryptedPayload(result.salt, result.iv, result.ciphertext)
    }

    private fun decryptData(
        payload: EncryptedPayload,
        password: String,
    ): ByteArray {
        return CryptoUtils.decrypt(payload.toCryptoPayload(), password, PBKDF2_ITERATIONS)
    }

    // ==================== Auto-Switch Server ====================

    /**
     * Set auto-switch server on disconnect
     */
    fun setAutoSwitchServer(enabled: Boolean) {
        secureStorage.setAutoSwitchServerEnabled(enabled)
        _autoSwitchServer.value = enabled
    }

    // ==================== Tor Management ====================

    /**
     * Check if Tor is enabled in settings
     */
    fun isTorEnabled(): Boolean = repository.isTorEnabled()

    /**
     * Set Tor enabled state
     */
    fun setTorEnabled(enabled: Boolean) {
        secureStorage.setTorEnabled(enabled)
        if (enabled) {
            startTor()
        } else {
            // Disabling Tor - disconnect from server since the connection
            // is now broken (Tor proxy is gone). The user can reconnect
            // if the server is reachable without Tor.
            if (_uiState.value.isConnected || _uiState.value.isConnecting) {
                disconnect()
            }
            stopTor()
        }
    }

    /**
     * Start the Tor service
     */
    fun startTor() {
        torStopGraceJob?.cancel()
        torStopGraceJob = null
        torManager.start()
    }

    /**
     * Stop the Tor service
     */
    fun stopTor() {
        torStopGraceJob?.cancel()
        torStopGraceJob = null
        if (!shouldKeepTorRunning()) {
            torManager.stop()
        }
    }

    /**
     * Check if Tor is ready for use
     */
    fun isTorReady(): Boolean = torManager.isReady()

    /**
     * Accept a server's certificate after user approval (TOFU).
     * Stores the fingerprint and retries the connection.
     */
    fun acceptCertificate() {
        val state = _certDialogState.value ?: return
        val certInfo = state.certInfo

        // Store the approved fingerprint
        repository.acceptServerCertificate(certInfo.host, certInfo.port, certInfo.sha256Fingerprint)

        // Clear dialog
        _certDialogState.value = null

        // Retry the connection
        if (state.pendingConfig != null) {
            connectToElectrum(state.pendingConfig)
        } else if (state.pendingServerId != null) {
            connectToServer(state.pendingServerId)
        }
    }

    /**
     * Reject a server's certificate - cancel the connection attempt.
     */
    fun rejectCertificate() {
        _certDialogState.value = null
        _uiState.value = _uiState.value.copy(isConnecting = false, error = null)
    }

    /**
     * Clean up resources when ViewModel is cleared
     */
    override fun onCleared() {
        lifecycleCoordinator.dispose()
        stopBtcPriceRefreshLoop()
        btcPriceFetchJob?.cancel()
        ConnectivityKeepAlivePolicy.updateBitcoinState(
            context = appContext,
            connected = false,
            electrumUsesTor = false,
            externalTorRequired = false,
        )
        // Run on IO to avoid blocking the main thread with socket closes
        CoroutineScope(Dispatchers.IO).launch {
            repository.disconnect()
            repository.close()
            torManager.stop()
        }
    }

    /**
     * Disconnect from the current Electrum server
     */
    fun disconnect() {
        if (_uiState.value.isConnecting) {
            cancelConnection()
            return
        }
        stopHeartbeat()
        stopReconnectRetry()
        _uiState.value = _uiState.value.copy(isConnected = false, serverVersion = null)
        viewModelScope.launch(Dispatchers.IO) {
            repository.setUserDisconnected(true)
            repository.disconnect()
        }
    }

    /**
     * Cancel an in-progress connection attempt
     */
    fun cancelConnection() {
        val cancelEpoch = ++bitcoinConnectionEpoch
        stopHeartbeat()
        stopReconnectRetry()
        val jobToCancel = connectionJob
        connectionJob = null
        _uiState.value = _uiState.value.copy(isConnecting = false, isConnected = false, serverVersion = null, error = null)
        viewModelScope.launch(Dispatchers.IO) {
            // A newer connection attempt owns the transport now - tear down only the
            // cancelled job and never abort/disconnect the replacement connection.
            if (bitcoinConnectionEpoch == cancelEpoch) {
                repository.setUserDisconnected(true)
                repository.abortActiveElectrumConnection()
            }
            jobToCancel?.cancelAndJoin()
            if (bitcoinConnectionEpoch == cancelEpoch) {
                repository.disconnect()
            }
        }
    }

    // ==================== Display Settings ====================

    /**
     * Toggle privacy mode (hides all monetary amounts)
     */
    fun togglePrivacyMode() {
        val newValue = !_privacyMode.value
        _privacyMode.value = newValue
        secureStorage.setPrivacyMode(newValue)
    }

    /**
     * Set the Layer 1 denomination preference
     */
    fun setDenomination(denomination: String) {
        secureStorage.setLayer1Denomination(denomination)
        _denominationState.value = denomination
    }

    fun setAppLocale(locale: AppLocale) {
        repository.setAppLocale(locale)
        _appLocale.value = locale
    }

    fun setSwipeMode(mode: String) {
        repository.setSwipeMode(mode)
        _swipeMode.value = mode
    }

    fun setBalanceDateFormat(format: String) {
        repository.setBalanceDateFormat(format)
        _balanceDateFormatState.value = format
    }

    fun setThemeMode(themeMode: String) {
        repository.setThemeMode(themeMode)
        _themeModeState.value = themeMode
    }

    fun setTypeface(typeface: String) {
        repository.setTypeface(typeface)
        _typefaceState.value = typeface
    }

    // ==================== Mempool Server Settings ====================

    /**
     * Get the current mempool server setting
     */
    fun getMempoolServer(): String = secureStorage.getMempoolServer()

    /**
     * Set the mempool server preference
     */
    fun setMempoolServer(server: String) {
        repository.setMempoolServer(server)
        _mempoolServerState.value = server
        _mempoolUrlState.value = secureStorage.getMempoolUrl()
    }

    /**
     * Get the full mempool URL for block explorer
     */
    fun getMempoolUrl(): String = secureStorage.getMempoolUrl()

    /**
     * Get the custom mempool URL
     */
    fun getCustomMempoolUrl(): String {
        return repository.getCustomMempoolUrl() ?: ""
    }

    /**
     * Set the custom mempool URL
     */
    fun setCustomMempoolUrl(url: String) {
        repository.setCustomMempoolUrl(url)
        _mempoolUrlState.value = secureStorage.getMempoolUrl()
    }

    /**
     * Get the custom fee source server URL
     */
    fun getCustomFeeSourceUrl(): String {
        return repository.getCustomFeeSourceUrl() ?: ""
    }

    /**
     * Check if the currently active fee source URL is a .onion address.
     * Returns false if fee source is off, Electrum, or a clearnet URL.
     */
    fun isFeeSourceOnion(): Boolean {
        return secureStorage.getFeeSourceUrl()?.let { url ->
            try {
                java.net.URI(url).host?.endsWith(".onion") == true
            } catch (_: Exception) {
                url.endsWith(".onion")
            }
        } == true
    }

    /**
     * Check if the currently active price source is a .onion address.
     */
    fun isPriceSourceOnion(): Boolean {
        return secureStorage.getPriceSource() == SecureStorage.PRICE_SOURCE_MEMPOOL_ONION
    }

    /**
     * Set the custom fee source server URL
     */
    fun setCustomFeeSourceUrl(url: String) {
        repository.setCustomFeeSourceUrl(url)
        syncForegroundConnectivityPolicy()
    }

    // ==================== Spend Unconfirmed ====================

    /**
     * Get whether spending unconfirmed UTXOs is allowed
     */
    fun getSpendUnconfirmed(): Boolean = repository.getSpendUnconfirmed()

    /**
     * Set whether spending unconfirmed UTXOs is allowed.
     */
    fun setSpendUnconfirmed(enabled: Boolean) {
        repository.setSpendUnconfirmed(enabled)
    }

    fun getRbfEnabled(): Boolean = repository.getRbfEnabled()

    fun setRbfEnabled(enabled: Boolean) {
        repository.setRbfEnabled(enabled)
    }

    fun getRequireCoinControl(): Boolean = repository.getRequireCoinControl()

    fun setRequireCoinControl(enabled: Boolean) {
        repository.setRequireCoinControl(enabled)
    }

    fun getConsolidateChange(): Boolean = repository.getConsolidateChange()

    fun setConsolidateChange(enabled: Boolean) {
        repository.setConsolidateChange(enabled)
    }

    fun getDustMaxSats(): Long = repository.getDustMaxSats()

    fun setDustMaxSats(sats: Long) {
        repository.setDustMaxSats(sats)
        refreshUtxos()
    }

    fun getDustProtectionEnabled(): Boolean = repository.getDustProtectionEnabled()

    fun setDustProtectionEnabled(enabled: Boolean) {
        repository.setDustProtectionEnabled(enabled)
        refreshUtxos()
    }

    fun isPayjoinEnabled(): Boolean = repository.isPayjoinEnabled()

    fun setPayjoinEnabled(enabled: Boolean) {
        repository.setPayjoinEnabled(enabled)
        syncForegroundConnectivityPolicy()
        if (enabled && isPayjoinTorRequired() && !isTorReady()) {
            startTor()
        } else if (!enabled) {
            stopTorIfUnused()
        }
        refreshUtxos()
    }

    private fun stopTorIfUnused() {
        if (!shouldKeepTorRunningForBitcoin(
                isBitcoinElectrumTorRequired() || isFeeSourceOnion() || isPriceSourceOnion() ||
                    repository.hasTorBoundPayjoinSessions(),
            )
        ) {
            stopTor()
        }
    }

    fun isPayjoinTorEnabled(): Boolean = repository.isPayjoinTorEnabled()

    fun setPayjoinTorEnabled(enabled: Boolean) {
        repository.setPayjoinTorEnabled(enabled)
        syncForegroundConnectivityPolicy()
        if (enabled && isPayjoinEnabled() && !isTorReady()) {
            startTor()
        } else if (!enabled) {
            stopTorIfUnused()
        }
    }

    fun isPayjoinTorRequired(): Boolean =
        repository.isPayjoinEnabled() && repository.isPayjoinTorEnabled()

    fun getPsbtQrDensity(): SecureStorage.QrDensity = secureStorage.getPsbtQrDensity()

    fun setPsbtQrDensity(density: SecureStorage.QrDensity) {
        repository.setPsbtQrDensity(density)
        _psbtQrDensityState.value = density
    }

    fun getPsbtQrBrightness(): Float = secureStorage.getPsbtQrBrightness()

    fun setPsbtQrBrightness(brightness: Float) {
        val clampedBrightness = brightness.coerceIn(SecureStorage.MIN_PSBT_QR_BRIGHTNESS, 1f)
        repository.setPsbtQrBrightness(clampedBrightness)
        _psbtQrBrightnessState.value = clampedBrightness
    }

    fun isNfcEnabled(): Boolean = repository.isNfcEnabled()

    fun setNfcEnabled(enabled: Boolean) {
        repository.setNfcEnabled(enabled)
    }

    fun isWalletNotificationsEnabled(): Boolean = repository.isWalletNotificationsEnabled()

    fun setWalletNotificationsEnabled(enabled: Boolean) {
        repository.setWalletNotificationsEnabled(enabled)
    }

    fun isForegroundConnectivityEnabled(): Boolean = repository.isForegroundConnectivityEnabled()

    fun setForegroundConnectivityEnabled(enabled: Boolean) {
        repository.setForegroundConnectivityEnabled(enabled)
        syncForegroundConnectivityPolicy()
        if (shouldKeepTorRunning()) {
            torManager.start()
        } else {
            torManager.stop()
        }
        _settingsRefreshVersion.value += 1
    }

    fun isAppUpdateCheckEnabled(): Boolean = repository.isAppUpdateCheckEnabled()

    fun setAppUpdateCheckEnabled(enabled: Boolean) {
        repository.setAppUpdateCheckEnabled(enabled)
        appUpdateCheckJob?.cancel()
        appUpdateCheckJob = null

        if (!enabled) {
            _appUpdateStatus.value = AppUpdateStatus.Disabled
            _appUpdatePrompt.value = null
        } else {
            _appUpdateStatus.value = AppUpdateStatus.Checking
            checkForAppUpdate(force = true)
        }

        _settingsRefreshVersion.value += 1
    }

    // ==================== Fee Estimation Settings ====================

    /**
     * Set the fee source preference
     */
    fun setFeeSource(source: String) {
        repository.setFeeSource(source)
        _feeSourceState.value = source
        syncForegroundConnectivityPolicy()

        if (source == SecureStorage.FEE_SOURCE_OFF) {
            lastFeeFetchElapsedMs = 0L
            lastFeeFetchSource = SecureStorage.FEE_SOURCE_OFF
            _feeEstimationState.value = FeeEstimationResult.Disabled
        } else {
            fetchFeeEstimates(force = true)
        }
    }

    /**
     * Fetch fee estimates from the configured source
     * Call this when opening the Send screen
     * Uses precise endpoint only if the connected Electrum server supports sub-sat fees
     */
    fun fetchFeeEstimates(force: Boolean = false) {
        val feeSource = secureStorage.getFeeSource()

        if (feeSource == SecureStorage.FEE_SOURCE_OFF) {
            _feeEstimationState.value = FeeEstimationResult.Disabled
            return
        }
        if (!isAppSessionUnlocked) return

        val now = SystemClock.elapsedRealtime()
        if (
            FeeFetchDedupPolicy.shouldSkip(
                force = force,
                inFlight = feeFetchJob?.isActive == true,
                lastSource = lastFeeFetchSource,
                currentSource = feeSource,
                lastSuccessElapsedMs = lastFeeFetchElapsedMs,
                nowElapsedMs = now,
                lastResultWasSuccess = _feeEstimationState.value is FeeEstimationResult.Success,
            )
        ) {
            return
        }

        feeFetchJob?.cancel()
        feeFetchJob =
            viewModelScope.launch {
                lastFeeFetchSource = feeSource
                _feeEstimationState.value = FeeEstimationResult.Loading

                if (feeSource == SecureStorage.FEE_SOURCE_ELECTRUM) {
                    val result = repository.fetchElectrumFeeEstimates()
                    _feeEstimationState.value =
                        result.fold(
                            onSuccess = { estimates ->
                                lastFeeFetchElapsedMs = SystemClock.elapsedRealtime()
                                FeeEstimationResult.Success(estimates)
                            },
                            onFailure = { error ->
                                lastFeeFetchElapsedMs = 0L
                                FeeEstimationResult.Error(error.message ?: "Not connected to server")
                            },
                        )
                    return@launch
                }

                val feeSourceUrl =
                    secureStorage.getFeeSourceUrl() ?: run {
                        _feeEstimationState.value = FeeEstimationResult.Disabled
                        return@launch
                    }

                val useTorProxy =
                    try {
                        java.net.URI(feeSourceUrl).host?.endsWith(".onion") == true
                    } catch (_: Exception) {
                        feeSourceUrl.endsWith(".onion")
                    }

                if (useTorProxy) {
                    if (!torManager.isReady()) {
                        torManager.start()
                        if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                            val msg = if (torState.value.status == TorStatus.ERROR) {
                                "Tor failed to start"
                            } else {
                                "Tor connection timed out"
                            }
                            lastFeeFetchElapsedMs = 0L
                            _feeEstimationState.value = FeeEstimationResult.Error(msg)
                            return@launch
                        }
                        delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
                    }
                }

                val result = feeEstimationService.fetchFeeEstimates(feeSourceUrl, useTorProxy, usePrecise = true)

                _feeEstimationState.value =
                    result.fold(
                        onSuccess = { estimates ->
                            lastFeeFetchElapsedMs = SystemClock.elapsedRealtime()
                            FeeEstimationResult.Success(estimates)
                        },
                        onFailure = { error ->
                            lastFeeFetchElapsedMs = 0L
                            FeeEstimationResult.Error(error.message ?: "Unknown error")
                        },
                    )
            }
    }

    // ==================== BTC/Fiat Price ====================

    /**
     * Set the BTC/fiat price source preference
     */
    fun setPriceSource(source: String) {
        repository.setPriceSource(source)
        _priceSourceState.value = source
        syncForegroundConnectivityPolicy()

        val sanitizedCurrency = BtcPriceService.sanitizeFiatCurrency(source, repository.getPriceCurrency())
        repository.setPriceCurrency(sanitizedCurrency)
        _priceCurrencyState.value = sanitizedCurrency

        if (source == SecureStorage.PRICE_SOURCE_OFF) {
            stopBtcPriceRefreshLoop()
            _btcPriceState.value = null
        } else {
            fetchBtcPrice(force = true)
            startBtcPriceRefreshLoop()
        }
    }

    fun setPriceCurrency(currencyCode: String) {
        val source = secureStorage.getPriceSource()
        val sanitizedCurrency = BtcPriceService.sanitizeFiatCurrency(source, currencyCode)
        repository.setPriceCurrency(sanitizedCurrency)
        _priceCurrencyState.value = sanitizedCurrency

        if (source == SecureStorage.PRICE_SOURCE_OFF) {
            _btcPriceState.value = null
        } else {
            fetchBtcPrice(force = true)
            startBtcPriceRefreshLoop()
        }
    }

    fun setHistoricalTxFiatEnabled(enabled: Boolean) {
        repository.setHistoricalTxFiatEnabled(enabled)
        _historicalTxFiatEnabledState.value = enabled
        if (!enabled) {
            _historicalTxBtcPriceState.value = emptyMap()
        }
        _settingsRefreshVersion.value += 1
    }

    fun setExternalHistoricalTxTimestamps(timestampsById: Map<String, Long?>) {
        _externalHistoricalTxTimestamps.value = timestampsById
    }

    fun reloadRestoredAppSettings() {
        _denominationState.value = secureStorage.getLayer1Denomination()
        _appLocale.value = repository.getAppLocale()
        _mempoolServerState.value = secureStorage.getMempoolServer()
        _mempoolUrlState.value = secureStorage.getMempoolUrl()
        _feeSourceState.value = secureStorage.getFeeSource()
        refreshPricePreferences()
        _privacyMode.value = secureStorage.getPrivacyMode()
        _swipeMode.value = secureStorage.getSwipeMode()
        _balanceDateFormatState.value = secureStorage.getBalanceDateFormat()
        _themeModeState.value = secureStorage.getThemeMode()
        _typefaceState.value = secureStorage.getTypeface()
        _psbtQrDensityState.value = secureStorage.getPsbtQrDensity()
        _psbtQrBrightnessState.value = secureStorage.getPsbtQrBrightness()
        _autoSwitchServer.value = secureStorage.isAutoSwitchServerEnabled()
        _serversState.value = ServersState(
            servers = repository.getAllElectrumServers(),
            activeServerId = repository.getActiveServerId(),
        )

        if (_feeSourceState.value == SecureStorage.FEE_SOURCE_OFF) {
            lastFeeFetchElapsedMs = 0L
            lastFeeFetchSource = SecureStorage.FEE_SOURCE_OFF
            _feeEstimationState.value = FeeEstimationResult.Disabled
        } else {
            fetchFeeEstimates(force = true)
        }

        if (_priceSourceState.value == SecureStorage.PRICE_SOURCE_OFF) {
            stopBtcPriceRefreshLoop()
            _btcPriceState.value = null
        } else {
            fetchBtcPrice(force = true)
            startBtcPriceRefreshLoop()
        }

        if (shouldKeepTorRunning()) {
            startTor()
        } else {
            stopTor()
        }

        syncForegroundConnectivityPolicy()
        _settingsRefreshVersion.value += 1
    }

    /**
     * Fetch BTC/fiat price from the configured source.
     */
    fun fetchBtcPrice(force: Boolean = false) {
        val source = secureStorage.getPriceSource()
        val currencyCode = BtcPriceService.sanitizeFiatCurrency(source, repository.getPriceCurrency())

        if (source == SecureStorage.PRICE_SOURCE_OFF) {
            _btcPriceState.value = null
            return
        }
        if (!isAppSessionUnlocked) return

        val now = SystemClock.elapsedRealtime()
        val recentlyFetchedSameQuote =
            lastBtcPriceFetchSource == source &&
                lastBtcPriceFetchCurrency == currencyCode &&
                now - lastBtcPriceFetchElapsedMs < PRICE_FETCH_DEDUP_WINDOW_MS
        if (!force && (btcPriceFetchJob?.isActive == true || recentlyFetchedSameQuote)) {
            return
        }

        btcPriceFetchJob?.cancel()
        btcPriceFetchJob =
            viewModelScope.launch {
                lastBtcPriceFetchSource = source
                lastBtcPriceFetchCurrency = currencyCode
                lastBtcPriceFetchElapsedMs = SystemClock.elapsedRealtime()

                if (source == SecureStorage.PRICE_SOURCE_MEMPOOL_ONION && !torManager.isReady()) {
                    torManager.start()
                    if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                        if (BuildConfig.DEBUG) {
                            android.util.Log.e("WalletViewModel", "Tor not ready for price fetch")
                        }
                        return@launch
                    }
                    delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
                }

                val price =
                    when (source) {
                        SecureStorage.PRICE_SOURCE_MEMPOOL -> btcPriceService.fetchFromMempool(currencyCode)
                        SecureStorage.PRICE_SOURCE_MEMPOOL_ONION -> btcPriceService.fetchFromMempoolOnion(currencyCode)
                        SecureStorage.PRICE_SOURCE_COINGECKO -> btcPriceService.fetchFromCoinGecko(currencyCode)
                        SecureStorage.PRICE_SOURCE_YADIO -> btcPriceService.fetchFromYadio(currencyCode)
                        else -> null
                    }

                if (
                    secureStorage.getPriceSource() == source &&
                    repository.getPriceCurrency() == currencyCode
                ) {
                    _btcPriceState.value = price
                }
            }
    }

    fun checkForAppUpdate(force: Boolean = false) {
        if (!repository.isAppUpdateCheckEnabled()) {
            _appUpdateStatus.value = AppUpdateStatus.Disabled
            _appUpdatePrompt.value = null
            return
        }
        if (!isAppSessionUnlocked) return

        val now = SystemClock.elapsedRealtime()
        if (appUpdateCheckJob?.isActive == true) return
        if (!force && lastAppUpdateCheckElapsedMs != 0L && now - lastAppUpdateCheckElapsedMs < APP_UPDATE_CHECK_TTL_MS) {
            return
        }

        appUpdateCheckJob =
            viewModelScope.launch {
                _appUpdateStatus.value = AppUpdateStatus.Checking

                val updateStatus =
                    appUpdateService.fetchLatestRelease(AppVersion.parse(BuildConfig.VERSION_NAME)).fold(
                        onSuccess = { release ->
                            lastAppUpdateCheckElapsedMs = SystemClock.elapsedRealtime()
                            when {
                                release == null -> AppUpdateStatus.UpToDate
                                else ->
                                    AppUpdateStatus.UpdateAvailable(
                                        latestVersionName = release.versionName,
                                        releaseUrl = release.htmlUrl,
                                        releaseNotes = release.releaseNotes,
                                        apkUrl = release.apkUrl,
                                        apkSizeBytes = release.apkSizeBytes,
                                    )
                            }
                        },
                        onFailure = {
                            lastAppUpdateCheckElapsedMs = SystemClock.elapsedRealtime()
                            AppUpdateStatus.Error
                        },
                    )

                _appUpdateStatus.value = updateStatus
                updateAppUpdatePrompt(updateStatus)
            }
    }

    fun dismissAppUpdatePrompt() {
        _appUpdatePrompt.value = null
    }

    /** Dismisses the prompt and stops any in-progress APK download. */
    fun dismissAppUpdatePromptAndDownload() {
        cancelAppUpdateDownload()
        if (_appUpdateDownload.value !is AppUpdateDownloadState.Ready) {
            _appUpdateDownload.value = AppUpdateDownloadState.Idle
        }
        _appUpdatePrompt.value = null
    }

    /** Starts downloading the update APK; explicit user tap only, never automatic. */
    fun startAppUpdateDownload() {
        val prompt = _appUpdatePrompt.value ?: return
        val apkUrl = prompt.apkUrl ?: return
        if (appUpdateDownloadJob?.isActive == true) return
        val current = _appUpdateDownload.value
        if (current is AppUpdateDownloadState.Downloading) return

        val destFile = appUpdateApkFile(prompt.latestVersionName)
        pruneOldUpdateApks(destFile)
        appUpdateDownloadJob =
            viewModelScope.launch {
                val reusable =
                    withContext(Dispatchers.IO) {
                        destFile.exists() &&
                            destFile.length() > 0L &&
                            (prompt.apkSizeBytes <= 0L || destFile.length() == prompt.apkSizeBytes) &&
                            AppUpdateInstaller.verifyDownloadedApk(appContext, destFile) ==
                            AppUpdateInstaller.VerifyResult.Verified
                    }
                if (reusable) {
                    _appUpdateDownload.value = AppUpdateDownloadState.Ready(destFile)
                    return@launch
                }
                // Keep a shorter-than-expected file - it is a partial download and
                // the downloader resumes it with a Range request.
                val existingBytes = if (destFile.isFile) destFile.length() else 0L
                val resumable =
                    existingBytes > 0L &&
                        (prompt.apkSizeBytes <= 0L || existingBytes in 1L until prompt.apkSizeBytes)
                if (!resumable) {
                    destFile.delete()
                }
                val startBytes = if (resumable) existingBytes else 0L
                val startProgress =
                    if (prompt.apkSizeBytes > 0L && startBytes > 0L) {
                        (startBytes.toFloat() / prompt.apkSizeBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                _appUpdateDownload.value =
                    AppUpdateDownloadState.Downloading(startProgress, startBytes, prompt.apkSizeBytes)
                try {
                    val result =
                        appUpdateDownloader.download(apkUrl, destFile, prompt.apkSizeBytes) { downloaded, total ->
                            val progress =
                                if (total > 0) {
                                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                            _appUpdateDownload.value =
                                AppUpdateDownloadState.Downloading(progress, downloaded, total)
                        }
                    _appUpdateDownload.value =
                        result.fold(
                            onSuccess = { AppUpdateDownloadState.Ready(it) },
                            onFailure = { AppUpdateDownloadState.Error },
                        )
                } catch (cancelled: CancellationException) {
                    _appUpdateDownload.value = AppUpdateDownloadState.Idle
                    throw cancelled
                }
            }
    }

    fun cancelAppUpdateDownload() {
        appUpdateDownloadJob?.cancel()
        appUpdateDownloadJob = null
        if (_appUpdateDownload.value is AppUpdateDownloadState.Downloading) {
            _appUpdateDownload.value = AppUpdateDownloadState.Idle
        }
    }

    /** Called when a downloaded APK fails package/signer/version verification - drop it and surface the reason. */
    fun markAppUpdateApkInvalid(reason: AppUpdateInstaller.VerifyResult) {
        val current = _appUpdateDownload.value
        if (current is AppUpdateDownloadState.Ready) {
            current.apkFile.delete()
        }
        _appUpdateDownload.value = AppUpdateDownloadState.Invalid(reason)
    }

    /**
     * Verifies the downloaded APK off the main thread (archive/signature
     * verification digests the whole file). A non-verified file is dropped so
     * the UI can surface the exact cause.
     */
    suspend fun verifyReadyAppUpdate(): AppUpdateInstaller.VerifyResult {
        val current =
            _appUpdateDownload.value as? AppUpdateDownloadState.Ready
                ?: return AppUpdateInstaller.VerifyResult.FileUnreadable
        val result =
            withContext(Dispatchers.IO) {
                AppUpdateInstaller.verifyDownloadedApk(appContext, current.apkFile)
            }
        if (result != AppUpdateInstaller.VerifyResult.Verified) {
            markAppUpdateApkInvalid(result)
        }
        return result
    }

    private fun appUpdateApkFile(versionName: String): File {
        val safeName = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(File(appContext.cacheDir, "updates"), "ibis-$safeName.apk")
    }

    private fun pruneOldUpdateApks(keep: File) {
        val dir = keep.parentFile ?: return
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != keep.name && file.name.endsWith(".apk", ignoreCase = true)) {
                file.delete()
            }
        }
    }

    private fun updateAppUpdatePrompt(updateStatus: AppUpdateStatus) {
        when (updateStatus) {
            is AppUpdateStatus.UpdateAvailable -> {
                val changed =
                    lastAppUpdateVersionName != updateStatus.latestVersionName ||
                        lastAppUpdateApkUrl != updateStatus.apkUrl
                if (changed) {
                    cancelAppUpdateDownload()
                    _appUpdateDownload.value = AppUpdateDownloadState.Idle
                }
                lastAppUpdateVersionName = updateStatus.latestVersionName
                lastAppUpdateApkUrl = updateStatus.apkUrl
                _appUpdatePrompt.value = updateStatus
            }

            else -> {
                cancelAppUpdateDownload()
                _appUpdateDownload.value = AppUpdateDownloadState.Idle
                lastAppUpdateVersionName = null
                lastAppUpdateApkUrl = null
                _appUpdatePrompt.value = null
            }
        }
    }

    private fun refreshPricePreferences() {
        val source = secureStorage.getPriceSource()
        _priceSourceState.value = source

        val sanitizedCurrency = BtcPriceService.sanitizeFiatCurrency(source, repository.getPriceCurrency())
        if (sanitizedCurrency != repository.getPriceCurrency()) {
            repository.setPriceCurrency(sanitizedCurrency)
        }
        _priceCurrencyState.value = sanitizedCurrency
        _historicalTxFiatEnabledState.value = repository.isHistoricalTxFiatEnabled()
    }

    private fun normalizeHistoricalPriceTimestamp(timestamp: Long?): Long? {
        if (timestamp == null || timestamp <= 0L) return null
        return if (timestamp > 10_000_000_000L) timestamp / 1000L else timestamp
    }

    private suspend fun refreshHistoricalTxBtcPrices(request: HistoricalTxPriceRequest) {
        if (!isAppSessionUnlocked) {
            _historicalTxBtcPriceState.value = emptyMap()
            return
        }
        val supportsHistoricalPricing = SecureStorage.supportsHistoricalTxFiatPricing(request.priceSource)
        val timestampedTransactions = request.transactions.filter { it.timestamp != null }

        if (!request.enabled || !supportsHistoricalPricing || timestampedTransactions.isEmpty()) {
            _historicalTxBtcPriceState.value = emptyMap()
            return
        }

        if (request.priceSource == SecureStorage.PRICE_SOURCE_MEMPOOL_ONION && !torManager.isReady()) {
            torManager.start()
            if (!torManager.awaitReady(TOR_BOOTSTRAP_TIMEOUT_MS)) {
                if (BuildConfig.DEBUG) {
                    android.util.Log.e("WalletViewModel", "Tor not ready for historical tx pricing")
                }
                _historicalTxBtcPriceState.value = emptyMap()
                return
            }
            delay(TOR_POST_BOOTSTRAP_DELAY_MS.milliseconds)
        }

        val cacheKey = "${request.priceSource}:${request.fiatCurrency}"
        val cacheFile = historicalSeriesCacheFile(cacheKey)
        val oldestNeededTimestamp = timestampedTransactions.mapNotNull { it.timestamp }.minOrNull()
        val newestNeededTimestamp = timestampedTransactions.mapNotNull { it.timestamp }.maxOrNull()

        var cached = historicalPriceSeriesCache[cacheKey]
        if (cached == null) {
            cached = withContext(Dispatchers.IO) { loadHistoricalSeriesFromDisk(cacheFile) }
            cached?.let {
                historicalPriceSeriesCache[cacheKey] = it
                historicalPriceSeriesFetchedAt[cacheKey] = cacheFile.lastModified()
            }
        }
        val cachedSeries = cached

        val cachedOldest = cachedSeries?.firstOrNull()?.time
        val cachedNewest = cachedSeries?.lastOrNull()?.time
        val cacheFresh =
            cachedSeries != null &&
                System.currentTimeMillis() - (historicalPriceSeriesFetchedAt[cacheKey] ?: 0L) <=
                HISTORICAL_PRICE_CACHE_TTL_MS
        // Mempool lets us bound the fetch, so its cache must be revalidated against the needed
        // range. Yadio returns a fixed rolling 365-day window, so it is reused only while fresh.
        val boundedFetchSource =
            request.priceSource == SecureStorage.PRICE_SOURCE_MEMPOOL ||
                request.priceSource == SecureStorage.PRICE_SOURCE_MEMPOOL_ONION
        val cacheCoversOldest =
            cachedSeries != null &&
                if (boundedFetchSource) {
                    oldestNeededTimestamp != null &&
                        cachedOldest != null &&
                        cachedOldest <= oldestNeededTimestamp
                } else {
                    cacheFresh
                }
        val cacheCoversNewest =
            cachedSeries != null &&
                if (boundedFetchSource) {
                    newestNeededTimestamp != null &&
                        cachedNewest != null &&
                        cachedNewest >= newestNeededTimestamp
                } else {
                    cacheFresh &&
                        newestNeededTimestamp != null &&
                        cachedNewest != null &&
                        cachedNewest >= newestNeededTimestamp
                }

        // Mempool.space returns its whole ~27k-point history newest-first, which is what made
        // enabling this feature slow. Only pull what the cache does not already cover: the
        // points added since its newest entry, or down to the oldest transaction.
        val fetchDownTo = if (cacheCoversOldest) cachedNewest else oldestNeededTimestamp
        val fetchedSeries =
            if (cacheCoversOldest && cacheCoversNewest) {
                emptyList()
            } else {
                when (request.priceSource) {
                    SecureStorage.PRICE_SOURCE_MEMPOOL ->
                        btcPriceService.fetchHistoricalSeriesFromMempool(
                            request.fiatCurrency,
                            oldestNeededTimestamp = fetchDownTo,
                        )
                    SecureStorage.PRICE_SOURCE_MEMPOOL_ONION ->
                        btcPriceService.fetchHistoricalSeriesFromMempoolOnion(
                            request.fiatCurrency,
                            oldestNeededTimestamp = fetchDownTo,
                        )
                    SecureStorage.PRICE_SOURCE_YADIO ->
                        btcPriceService.fetchHistoricalSeriesFromYadio(request.fiatCurrency)
                    else -> emptyList()
                }
            }

        val series: List<BtcPriceService.HistoricalPricePoint> =
            if (cachedSeries == null) {
                fetchedSeries
            } else if (fetchedSeries.isEmpty()) {
                cachedSeries
            } else {
                (cachedSeries + fetchedSeries).distinctBy { it.time }.sortedBy { it.time }
            }

        if (fetchedSeries.isNotEmpty()) {
            historicalPriceSeriesCache[cacheKey] = series
            historicalPriceSeriesFetchedAt[cacheKey] = System.currentTimeMillis()
            withContext(Dispatchers.IO) { persistHistoricalSeries(cacheFile, series) }
        }

        if (series.isEmpty()) {
            _historicalTxBtcPriceState.value = emptyMap()
            return
        }

        _historicalTxBtcPriceState.value =
            buildMap {
                timestampedTransactions.forEach { transaction ->
                    val timestamp = transaction.timestamp ?: return@forEach
                    val price = BtcPriceService.resolveHistoricalPrice(series, timestamp) ?: return@forEach
                    put(transaction.txid, price)
                }
            }
    }

    /**
     * Cache file for a parsed price series. Lives in `cacheDir` because it is public market
     * data with no wallet linkage, and the OS may evict it safely.
     */
    private fun historicalSeriesCacheFile(cacheKey: String): File {
        val safeKey = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val directory = File(appContext.cacheDir, "price-history")
        return File(directory, "$safeKey.csv")
    }

    private fun loadHistoricalSeriesFromDisk(file: File): List<BtcPriceService.HistoricalPricePoint>? {
        if (!file.isFile || file.length() == 0L || file.length() > InputLimits.LARGE_JSON_BYTES) return null
        val points =
            runCatching {
                file.bufferedReader().useLines { lines ->
                    lines.mapNotNull { line ->
                        val separator = line.indexOf(',')
                        if (separator <= 0) return@mapNotNull null
                        val time = line.substring(0, separator).toLongOrNull() ?: return@mapNotNull null
                        val price = line.substring(separator + 1).toDoubleOrNull() ?: return@mapNotNull null
                        if (time > 0L && price > 0.0) {
                            BtcPriceService.HistoricalPricePoint(time = time, price = price)
                        } else {
                            null
                        }
                    }.toList()
                }
            }.getOrNull() ?: return null
        return points.sortedBy { it.time }.takeIf { it.isNotEmpty() }
    }

    private fun persistHistoricalSeries(
        file: File,
        points: List<BtcPriceService.HistoricalPricePoint>,
    ) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.bufferedWriter().use { writer ->
                points.forEach { point ->
                    writer.write("${point.time},${point.price}")
                    writer.write("\n")
                }
            }
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        }
    }

    private fun startBtcPriceRefreshLoop() {
        if (!isAppSessionUnlocked) return
        if (secureStorage.getPriceSource() == SecureStorage.PRICE_SOURCE_OFF) return
        if (btcPriceRefreshJob?.isActive == true) return

        btcPriceRefreshJob =
            viewModelScope.launch {
                while (true) {
                    delay(PRICE_REFRESH_INTERVAL_MS.milliseconds)
                    if (secureStorage.getPriceSource() == SecureStorage.PRICE_SOURCE_OFF) {
                        break
                    }
                    fetchBtcPrice()
                }
            }
    }

    private fun stopBtcPriceRefreshLoop() {
        btcPriceRefreshJob?.cancel()
        btcPriceRefreshJob = null
    }

    // ==================== Security Settings ====================

    /**
     * Get the current security method
     */
    fun getSecurityMethod(): SecureStorage.SecurityMethod = repository.getSecurityMethod()

    /**
     * Set the security method
     */
    fun setSecurityMethod(
        method: SecureStorage.SecurityMethod,
        acknowledgedDowngradeRisk: Boolean = false,
    ) {
        repository.setSecurityMethod(method, acknowledgedDowngradeRisk)
    }

    /**
     * Save PIN code
     */
    fun savePin(pin: String) {
        repository.savePin(pin)
    }

    /**
     * Clear PIN code
     */
    fun clearPin() {
        repository.clearPin()
    }

    /**
     * Wrap spend secrets for biometric unlock after the user authenticates in Settings.
     */
    fun enrollBiometricLock(cipher: javax.crypto.Cipher) {
        repository.enrollBiometricLock(cipher)
    }

    /**
     * Check if security is enabled
     */
    fun isSecurityEnabled(): Boolean = repository.isSecurityEnabled()

    /**
     * Get lock timing setting
     */
    fun getLockTiming(): SecureStorage.LockTiming = repository.getLockTiming()

    /**
     * Set lock timing setting
     */
    fun setLockTiming(timing: SecureStorage.LockTiming) {
        repository.setLockTiming(timing)
    }

    /**
     * Get whether screenshots are disabled
     */
    fun getDisableScreenshots(): Boolean = repository.getDisableScreenshots()

    /**
     * Set whether screenshots are disabled
     */
    fun setDisableScreenshots(disabled: Boolean) {
        repository.setDisableScreenshots(disabled)
    }

    fun getRandomizePinPad(): Boolean = repository.getRandomizePinPad()

    fun setRandomizePinPad(enabled: Boolean) {
        repository.setRandomizePinPad(enabled)
    }

    fun getClearClipboardMode(): SecureStorage.ClearClipboardMode =
        repository.getClearClipboardMode()

    fun setClearClipboardMode(mode: SecureStorage.ClearClipboardMode) {
        repository.setClearClipboardMode(mode)
    }

    fun getClearClipboard(): Boolean = repository.getClearClipboard()

    fun setClearClipboard(enabled: Boolean) {
        repository.setClearClipboard(enabled)
    }

    // ==================== Duress PIN / Decoy Wallet ====================

    /**
     * Check if duress mode is enabled in settings
     */
    fun isDuressEnabled(): Boolean = repository.isDuressEnabled()

    /**
     * Set up a duress wallet with a PIN and import config.
     * Creates the decoy wallet, saves the duress PIN, and enables duress mode.
     */
    fun setupDuress(
        pin: String,
        config: WalletImportConfig,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            when (val result = repository.createDuressWallet(config)) {
                is WalletResult.Success -> {
                    repository.saveDuressPin(pin)
                    repository.setDuressEnabled(true)
                    onSuccess()
                }
                is WalletResult.Error -> {
                    onError(result.message)
                }
            }
        }
    }

    /**
     * Disable duress mode - delete the decoy wallet and clear all duress data
     */
    /**
     * Disable duress - delete decoy wallet + L2 dirs (Ark/Spark/Liquid/LN) so forensic
     * residue of the hidden wallet is not left on disk.
     */
    suspend fun disableDuressSuspend(
        onDeleteL2Data: (suspend (walletId: String) -> Unit)? = null,
    ): Boolean {
        _isDuressMode.value = false
        val duressId = repository.getDuressWalletId()
        if (duressId != null && onDeleteL2Data != null) {
            runCatching { onDeleteL2Data(duressId) }
        }
        return repository.deleteDuressWallet() is WalletResult.Success
    }

    fun disableDuress(
        onComplete: () -> Unit = {},
        onDeleteL2Data: (suspend (walletId: String) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            disableDuressSuspend(onDeleteL2Data)
            onComplete()
        }
    }

    /**
     * Enter duress mode - switch to the decoy wallet and clear residual real-wallet UI state.
     * Suspends until the decoy is active so callers can gate unlock until safe.
     * Returns false if the decoy is missing (stale config is cleaned up).
     */
    suspend fun enterDuressMode(): Boolean {
        clearTransientSpendState()
        postUnlockBootstrapJob?.cancel()
        postUnlockBootstrapJob = null
        _initialSyncComplete.value = false
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)

        return when (val result = repository.switchToDuressWallet()) {
            is WalletResult.Success -> {
                _isDuressMode.value = true
                _uiState.value = _uiState.value.copy(isLoading = false)
                refreshCurrentWalletSnapshots()
                refreshWalletLastFullSyncTimes()
                _events.emit(WalletEvent.WalletSwitched)
                if (_uiState.value.isConnected) {
                    launchSubscriptions()
                } else {
                    _initialSyncComplete.value = true
                }
                true
            }
            is WalletResult.Error -> {
                _isDuressMode.value = false
                _uiState.value = _uiState.value.copy(isLoading = false)
                // Only treat as "decoy missing" when its metadata is truly gone -
                // a transient load error (e.g. locked spend session) must never
                // delete the decoy wallet.
                val duressWalletId = repository.getDuressWalletId()
                val metadataGone =
                    duressWalletId == null ||
                        repository.getWalletMetadata(duressWalletId) == null
                if (metadataGone) {
                    repository.deleteDuressWallet()
                }
                false
            }
        }
    }

    /**
     * Exit duress mode - switch back to the real wallet.
     * Also runs when the persisted active wallet is the duress wallet (process death).
     * Suspends until the real wallet is active so unlock does not flash decoy UI.
     */
    suspend fun exitDuressMode() {
        // Also exit when the persisted active wallet is the duress wallet (app was
        // killed mid-duress) even though the in-memory flag reset on cold start -
        // a real-PIN unlock must always land on the real wallet.
        if (!_isDuressMode.value && !isPersistedDuressSession()) return

        clearTransientSpendState()
        postUnlockBootstrapJob?.cancel()
        postUnlockBootstrapJob = null
        _initialSyncComplete.value = false
        // Keep duress filtering until the real wallet is loaded so decoy-only UI
        // does not briefly advertise a multi-wallet real setup during the switch.
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)

        when (val result = repository.switchToRealWallet()) {
            is WalletResult.Success -> {
                _isDuressMode.value = false
                _uiState.value = _uiState.value.copy(isLoading = false)
                refreshCurrentWalletSnapshots()
                refreshWalletLastFullSyncTimes()
                _events.emit(WalletEvent.WalletSwitched)
                if (_uiState.value.isConnected) {
                    launchSubscriptions()
                } else {
                    _initialSyncComplete.value = true
                }
            }
            is WalletResult.Error -> {
                _isDuressMode.value = false
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    /** Drop drafts/inputs that could bridge real → decoy sessions. */
    private fun clearTransientSpendState() {
        _pendingSendInput.value = null
        clearSignedBitcoinSend()
        clearSendScreenDraft()
        _preSelectedUtxo.value = null
        _manualBroadcastState.value = ManualBroadcastState()
        _psbtState.value = PsbtState()
    }

    /** True when the persisted active wallet is the duress (decoy) wallet. */
    private fun isPersistedDuressSession(): Boolean {
        val duressWalletId = repository.getDuressWalletId() ?: return false
        return repository.getActiveWalletId() == duressWalletId
    }

    /**
     * Get the duress wallet ID (for filtering wallet lists)
     */
    fun getDuressWalletId(): String? = repository.getDuressWalletId()

    // ==================== Auto-Wipe ====================

    /**
     * Get the auto-wipe threshold setting
     */
    fun getAutoWipeThreshold(): SecureStorage.AutoWipeThreshold = repository.getAutoWipeThreshold()

    /**
     * Set the auto-wipe threshold
     */
    fun setAutoWipeThreshold(threshold: SecureStorage.AutoWipeThreshold) {
        repository.setAutoWipeThreshold(threshold)
    }

    fun isWipePinEnabled(): Boolean = repository.isWipePinEnabled()

    fun saveWipePin(pin: String) {
        repository.saveWipePin(pin)
    }

    fun clearWipePin() {
        repository.clearWipePin()
    }

    fun isSpendPinEnabled(): Boolean = repository.isSpendPinEnabled()

    fun setSpendPinEnabled(enabled: Boolean) {
        repository.setSpendPinEnabled(enabled)
    }

    fun isBiometricSpendConfirmEnabled(): Boolean = repository.isBiometricSpendConfirmEnabled()

    fun setBiometricSpendConfirmEnabled(enabled: Boolean) {
        repository.setBiometricSpendConfirmEnabled(enabled)
    }

    fun hasPinCode(): Boolean = repository.hasPinCode()

    fun hasBiometricEnrollment(): Boolean = repository.hasBiometricEnrollment()

    fun disablePinLock() {
        repository.disablePinLock()
    }

    fun disableBiometricLock() {
        repository.disableBiometricLock()
    }

    // ==================== Cloak Mode ====================

    fun isCloakModeEnabled(): Boolean = repository.isCloakModeEnabled()

    fun enableCloakMode(code: String) {
        repository.setCloakCode(code)
        repository.setCloakModeEnabled(true)
        repository.setPendingIconAlias(SecureStorage.ALIAS_CALCULATOR)
    }

    fun disableCloakMode() {
        repository.clearCloakData()
        // clearCloakData already schedules the alias swap back to default
    }

    /**
     * Wipe all wallet data. Called when auto-wipe threshold is reached.
     * Clears clipboard, stops Tor and deletes its data, and asks the repository
     * to wipe wallet databases, preferences, and the Electrum cache database.
     *
     * Runs the repository wipe twice if the first pass reports residue, then
     * hands the final [WalletRepository.WipeResult] to [onComplete]. The caller
     * is responsible for what to do on partial failure (typically - log and
     * still kill the process so a half-functional wallet is not reachable).
     */
    fun wipeAllData(onComplete: (WalletRepository.WipeResult) -> Unit = {}) {
        viewModelScope.launch {
            val app = getApplication<Application>()

            // Clear clipboard to prevent sensitive data (addresses, PSBTs) from surviving wipe
            try {
                val clipboard =
                    app.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip()
                } else {
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("", ""),
                    )
                }
            } catch (_: Exception) {
            }

            // Stop Tor and wipe its data directory (relay descriptors, circuit state, etc.)
            try {
                torManager.wipeTorData()
            } catch (_: Exception) {
            }

            // First pass - best-effort destructive wipe + verification.
            var result = repository.wipeAllData()
            if (!result.success) {
                // Retry once. Some filesystems or Keystore aliases need a second
                // pass after handles are released; this materially reduces the
                // odds of leaving recoverable residue without blocking forever.
                result = repository.wipeAllData()
            }

            onComplete(result)
        }
    }

    // ==================== Sweep Private Key ====================

    private val _sweepState = MutableStateFlow(SweepState())
    val sweepState: StateFlow<SweepState> = _sweepState.asStateFlow()
    private var sweepQuoteJob: Job? = null

    fun scanWifBalances(
        wif: String,
        destination: String,
        feeRate: Double,
    ) {
        viewModelScope.launch {
            // Keep the previous balances on screen while a re-check runs; they are
            // replaced on success and dropped if the check fails, so a stale list
            // can never be reviewed against a different key.
            _sweepState.value =
                _sweepState.value.copy(
                    isScanning = true,
                    scanProgress = null,
                    error = null,
                )
            when (
                val result =
                    repository.scanWifBalances(wif, destination, feeRate) { progress ->
                        _sweepState.value = _sweepState.value.copy(scanProgress = progress)
                    }
            ) {
                is WalletResult.Success -> {
                    _sweepState.value =
                        _sweepState.value.copy(
                            isScanning = false,
                            scanResults = result.data,
                            scanProgress = null,
                            quotedDestination = destination.trim(),
                            quotedFeeRate = feeRate,
                        )
                }
                is WalletResult.Error -> {
                    _sweepState.value =
                        _sweepState.value.copy(
                            isScanning = false,
                            scanResults = emptyList(),
                            scanProgress = null,
                            error = result.message,
                            quotedDestination = null,
                            quotedFeeRate = null,
                        )
                }
            }
        }
    }

    /**
     * Refresh the per-address-type fee quote without clearing the scan results,
     * used when the review opens after the destination or fee rate changed.
     */
    fun quoteSweepFees(
        wif: String,
        destination: String,
        feeRate: Double,
    ) {
        // One quote at a time: every pass recreates the shared sweep temp dir,
        // so overlapping jobs would delete each other's in-flight databases.
        if (sweepQuoteJob?.isActive == true) return
        sweepQuoteJob =
            viewModelScope.launch {
                _sweepState.value = _sweepState.value.copy(isQuoting = true)
                when (val result = repository.scanWifBalances(wif, destination, feeRate)) {
                    is WalletResult.Success -> {
                        _sweepState.value =
                            _sweepState.value.copy(
                                isQuoting = false,
                                scanResults = result.data,
                                quotedDestination = destination.trim(),
                                quotedFeeRate = feeRate,
                            )
                    }
                    is WalletResult.Error -> {
                        _sweepState.value =
                            _sweepState.value.copy(
                                isQuoting = false,
                                error = result.message,
                            )
                    }
                }
            }
    }

    fun sweepPrivateKey(
        wif: String,
        destination: String,
        feeRate: Double,
    ) {
        viewModelScope.launch {
            _sweepState.value = _sweepState.value.copy(isSweeping = true, sweepProgress = null)
            when (
                val result =
                    repository.sweepPrivateKey(wif, destination, feeRate) { progress ->
                        _sweepState.value = _sweepState.value.copy(sweepProgress = progress)
                    }
            ) {
                is WalletResult.Success -> {
                    _sweepState.value =
                        _sweepState.value.copy(
                            isSweeping = false,
                            sweepTxids = result.data,
                            sweepProgress = null,
                        )
                    for (txid in result.data) {
                        _events.emit(WalletEvent.TransactionSent(txid))
                    }
                    // Quick sync to update balance with the incoming swept funds
                    sync()
                }
                is WalletResult.Error -> {
                    _sweepState.value =
                        _sweepState.value.copy(
                            isSweeping = false,
                            error = result.message,
                            sweepProgress = null,
                        )
                }
            }
        }
    }

    fun resetSweepState() {
        sweepQuoteJob?.cancel()
        sweepQuoteJob = null
        _sweepState.value = SweepState()
    }

    fun isWifPrivateKey(input: String): Boolean = repository.isWifPrivateKey(input)

    private fun isActiveLightningNodeWallet(): Boolean {
        val activeId = repository.getActiveWalletId()
        if (activeId != null) {
            val meta = repository.getWalletMetadata(activeId)
            if (meta?.walletKind == WalletKind.LIGHTNING_NODE) return true
        }
        return walletState.value.activeWallet?.walletKind == WalletKind.LIGHTNING_NODE
    }

    private fun disconnectBitcoinForLightningNodeWallet() {
        stopHeartbeat()
        stopReconnectRetry()
        connectionJob?.cancel()
        connectionJob = null
        bitcoinConnectionEpoch++
        _uiState.value =
            _uiState.value.copy(
                isConnecting = false,
                isConnected = false,
                serverVersion = null,
                error = null,
            )
        ConnectivityKeepAlivePolicy.updateBitcoinState(
            context = appContext,
            connected = false,
            electrumUsesTor = false,
            externalTorRequired =
                isFeeSourceOnion() || isPriceSourceOnion() || isPayjoinTorRequired() ||
                    repository.hasTorBoundPayjoinSessions(),
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.disconnect() }
        }
    }

    private fun syncForegroundConnectivityPolicy() {
        ConnectivityKeepAlivePolicy.updateForegroundConnectivityEnabled(
            context = appContext,
            enabled = repository.isForegroundConnectivityEnabled(),
        )
        val lightningOnly = isActiveLightningNodeWallet()
        ConnectivityKeepAlivePolicy.updateBitcoinState(
            context = appContext,
            connected = !lightningOnly && _uiState.value.isConnected,
            electrumUsesTor = !lightningOnly && isBitcoinElectrumTorRequired(),
            externalTorRequired =
                isFeeSourceOnion() || isPriceSourceOnion() || isPayjoinTorRequired() ||
                    repository.hasTorBoundPayjoinSessions(),
        )
    }

    private fun isBitcoinElectrumTorRequired(): Boolean {
        return _uiState.value.isConnected &&
            (
                repository.getElectrumConfig()?.let { config ->
                    config.useTor || config.isOnionAddress()
                } == true
            )
    }

    private fun shouldKeepTorRunningForBitcoin(localTorRequirement: Boolean): Boolean {
        syncForegroundConnectivityPolicy()
        return localTorRequirement || ConnectivityKeepAlivePolicy.hasTorRequirementOutsideBitcoin()
    }

    fun shouldKeepTorRunning(): Boolean {
        syncForegroundConnectivityPolicy()
        return repository.isTorEnabled() || ConnectivityKeepAlivePolicy.hasAnyTorRequirement()
    }

    companion object {
        private const val TAG = "WalletViewModel"
        private const val CONNECTION_TIMEOUT_CLEARNET_MS = 15_000L
        // Allows two in-repo Tor attempts (up to ~30s each) plus the 1.5s retry gap.
        private const val CONNECTION_TIMEOUT_TOR_MS = 75_000L
        private const val TOR_BOOTSTRAP_TIMEOUT_MS = 60_000L
        private const val TOR_POST_BOOTSTRAP_DELAY_MS = 2_500L
        // Short verify when Tor already reports CONNECTED (SOCKS probe only).
        private const val TOR_READY_VERIFY_TIMEOUT_MS = 10_000L
        // Grace before tearing down Tor after a non-Tor server is picked.
        // Tor is always stopped when this elapses (unless needed again).
        private const val TOR_STOP_GRACE_MS = 30_000L
        private const val PBKDF2_ITERATIONS = 600_000
        private const val HEARTBEAT_INTERVAL_MS = 60_000L
        private const val HEARTBEAT_RETRY_INTERVAL_MS = 15_000L
        private const val HEARTBEAT_PING_SOCKET_TIMEOUT_MS = 8_000
        private const val HEARTBEAT_PING_LOCK_TIMEOUT_MS = 3_000L
        private const val HEARTBEAT_PING_TIMEOUT_MS = 10_000L
        private const val HEARTBEAT_MAX_FAILURES = 3
        // Push-subscription watchdog. Healthy path is one job-state check per
        // interval; re-subscribe attempts back off to every Nth unhealthy cycle
        // with a cheap sync poll in between.
        private const val REFRESH_WATCHDOG_INTERVAL_MS = 60_000L
        private const val REFRESH_WATCHDOG_RESUBSCRIBE_CYCLES = 5
        private const val FOREGROUND_RESUME_PING_SOCKET_TIMEOUT_MS = 2_500
        private const val FOREGROUND_RESUME_PING_LOCK_TIMEOUT_MS = 750L
        private const val FOREGROUND_RESUME_PING_TIMEOUT_MS = 3_500L
        private const val PRICE_REFRESH_INTERVAL_MS = 300_000L
        private const val PRICE_FETCH_DEDUP_WINDOW_MS = 60_000L
        private const val HISTORICAL_PRICE_CACHE_TTL_MS = 12 * 60 * 60 * 1000L
        private const val APP_UPDATE_CHECK_TTL_MS = 3_600_000L
        private const val RECONNECT_BASE_DELAY_MS = 5_000L
        private const val RECONNECT_MAX_DELAY_MS = 60_000L
        private const val RECONNECT_MAX_ATTEMPTS = 10
        private const val ADDRESS_BOOK_PREVIEW_SIZE = 20
    }
}

/**
 * UI state for wallet operations
 */
data class WalletUiState(
    val isLoading: Boolean = false,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    /** Hides the Electrum offline banner until the next successful connection. */
    val electrumBannerDismissed: Boolean = false,
    val isSending: Boolean = false,
    val sendStatus: String? = null,
    val serverVersion: String? = null,
    val error: String? = null,
)

/**
 * Two-stage send review state. [signed] holds the transaction produced when the
 * user checks "Sign transaction"; the Send button broadcasts it.
 */
data class SendSigningState(
    val isSigning: Boolean = false,
    val signed: SignedBitcoinSend? = null,
    val error: String? = null,
)

sealed class AppUpdateStatus {
    data object Disabled : AppUpdateStatus()

    data object Checking : AppUpdateStatus()

    data object UpToDate : AppUpdateStatus()

    data object Error : AppUpdateStatus()

    data class UpdateAvailable(
        val latestVersionName: String,
        val releaseUrl: String,
        val releaseNotes: String = "",
        val apkUrl: String? = null,
        val apkSizeBytes: Long = 0L,
    ) : AppUpdateStatus()
}

sealed class AppUpdateDownloadState {
    data object Idle : AppUpdateDownloadState()

    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdateDownloadState()

    data class Ready(val apkFile: File) : AppUpdateDownloadState()

    data class Invalid(val reason: AppUpdateInstaller.VerifyResult) : AppUpdateDownloadState()

    data object Error : AppUpdateDownloadState()
}

/**
 * One-time events from the wallet
 */
sealed class WalletEvent {
    data object WalletImported : WalletEvent()

    /** Lightning Node wallet added without leaving the configure screen. */
    data class LightningNodeWalletCreated(
        val walletId: String,
        val walletName: String,
    ) : WalletEvent()

    data object WalletDeleted : WalletEvent()

    data object WalletSwitched : WalletEvent()

    data object Connected : WalletEvent()

    data object SyncCompleted : WalletEvent()

    data object ServerDeleted : WalletEvent()

    data class AddressGenerated(val address: String) : WalletEvent()

    data class TransactionSent(val txid: String) : WalletEvent()

    data class PayjoinSettled(
        val sessionId: String,
        val txid: String,
        val recipientAddress: String,
        val amountSats: ULong,
        val senderFeeSats: Long,
        val totalTxFeeSats: Long?,
        val usedFallback: Boolean,
        val label: String?,
    ) : WalletEvent()

    data class FeeBumped(val newTxid: String) : WalletEvent()

    data class CpfpCreated(val childTxid: String) : WalletEvent()

    data class TransactionRedirected(val newTxid: String) : WalletEvent()

    data class PsbtCreated(val psbtBase64: String) : WalletEvent()

    data class WalletExported(val walletName: String) : WalletEvent()

    data object LabelsRestored : WalletEvent()

    data class Bip329LabelsExported(val count: Int) : WalletEvent()

    data class Bip329LabelsImported(val count: Int) : WalletEvent()

    data class Error(val message: String) : WalletEvent()
}

/**
 * State for sweep private key operations
 */
data class SweepState(
    val isScanning: Boolean = false,
    val isSweeping: Boolean = false,
    val isQuoting: Boolean = false,
    val scanResults: List<WalletRepository.SweepScanResult> = emptyList(),
    val sweepTxids: List<String> = emptyList(),
    val scanProgress: String? = null,
    val sweepProgress: String? = null,
    val error: String? = null,
    /** Destination the current [scanResults] fees were quoted against. */
    val quotedDestination: String? = null,
    /** Fee rate the current [scanResults] fees were quoted at. */
    val quotedFeeRate: Double? = null,
) {
    val totalBalanceSats: ULong get() = scanResults.sumOf { it.balanceSats.toLong() }.toULong()
    val totalFeeSats: ULong get() = scanResults.sumOf { it.feeSats.toLong() }.toULong()
    val totalVBytes: Double get() = scanResults.sumOf { it.vsizeBytes }
    val netReceiveSats: ULong
        get() = if (totalFeeSats >= totalBalanceSats) 0UL else totalBalanceSats - totalFeeSats
    val hasBalance: Boolean get() = scanResults.isNotEmpty()
    val hasFeeQuote: Boolean get() = scanResults.any { it.feeSats > 0UL }
    val isComplete: Boolean get() = sweepTxids.isNotEmpty()

    /** True when the fees on screen were quoted for a different destination or rate. */
    fun isQuoteStale(
        destination: String,
        feeRate: Double,
    ): Boolean = quotedDestination != destination.trim() || quotedFeeRate != feeRate
}

/**
 * State for Electrum servers
 */
data class ServersState(
    val servers: List<ElectrumConfig> = emptyList(),
    val activeServerId: String? = null,
    /** True after the user has connected to / selected an Electrum server. */
    val hasUserSelectedServer: Boolean = false,
)

/**
 * Draft state for Send screen (persisted while app is open/minimized)
 */
data class SendScreenDraft(
    val recipientAddress: String = "",
    val amountInput: String = "",
    val label: String = "",
    val feeRate: Double = 1.0,
    val isMaxSend: Boolean = false,
    val selectedUtxoOutpoints: List<String> = emptyList(),
    val assetId: String? = null,
    val payjoinUri: String? = null,
    val payjoinRequired: Boolean = false,
)

/**
 * State for PSBT creation and signing flow (watch-only wallets)
 */
data class PsbtState(
    val isCreating: Boolean = false,
    val isCombining: Boolean = false,
    val isBroadcasting: Boolean = false,
    val broadcastStatus: String? = null,
    val psbtId: String? = null,
    val unsignedPsbtBase64: String? = null,
    val signerExportPsbtBase64: String? = null,
    val signedData: String? = null, // Signed PSBT/tx data awaiting broadcast confirmation
    val pendingLabel: String? = null,
    val error: String? = null,
    val presentSignatures: Int = 0,
    val requiredSignatures: Int? = null,
    val isReadyToBroadcast: Boolean = false,
    // Actual transaction details from BDK (not client-side estimates)
    val actualFeeSats: ULong = 0UL,
    val recipientAddress: String? = null,
    val recipientAmountSats: ULong = 0UL,
    val changeAmountSats: ULong? = null,
    val totalInputSats: ULong = 0UL,
    val changeAddress: String? = null,
    val changeIsMine: Boolean = true,
)

/**
 * State for manual transaction broadcast (standalone, not tied to any wallet).
 */
data class ManualBroadcastState(
    val isBroadcasting: Boolean = false,
    val broadcastStatus: String? = null,
    val txid: String? = null,
    val error: String? = null,
    val preview: WalletRepository.ManualBroadcastPreview? = null,
    val previewInput: String? = null,
)

/**
 * State for the offline PSBT signer (cold-storage flow).
 * Import an unsigned/partial PSBT, review the decoded preview, sign with the
 * loaded wallet's keys, and export the signed PSBT. Never broadcasts.
 */
data class SignPsbtState(
    val isDecoding: Boolean = false,
    val isSigning: Boolean = false,
    val inputPsbtBase64: String? = null,
    val preview: WalletRepository.SignerPreview? = null,
    /** Wallet that produced [preview]; signing refuses if the active wallet changed. */
    val previewWalletId: String? = null,
    val signedPsbtBase64: String? = null,
    val isFinalized: Boolean = false,
    val signedTxid: String? = null,
    val error: String? = null,
)

/**
 * State for the certificate approval/warning dialog (TOFU)
 */
data class CertDialogState(
    val certInfo: CertificateInfo,
    val isFirstUse: Boolean, // true = first connection, false = cert changed
    val oldFingerprint: String? = null, // non-null when cert changed
    val pendingConfig: ElectrumConfig? = null, // config to retry after approval
    val pendingServerId: String? = null, // server ID to retry after approval
)

/**
 * Walk an exception's cause chain to find a specific exception type.
 * SSLSocket.startHandshake() wraps TrustManager exceptions in SSLHandshakeException,
 * so we need to unwrap to find our TOFU exceptions (CertificateFirstUseException, etc.).
 */
private inline fun <reified T : Throwable> Throwable.findCause(): T? {
    var current: Throwable? = this
    val visited = mutableSetOf<Throwable>()
    while (current != null && visited.add(current)) {
        if (current is T) return current
        current = current.cause
    }
    return null
}
