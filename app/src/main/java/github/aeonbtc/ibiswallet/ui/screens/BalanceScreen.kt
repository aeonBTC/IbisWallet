
package github.aeonbtc.ibiswallet.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.FeeEstimationResult
import github.aeonbtc.ibiswallet.data.model.LiquidSwapDetails
import github.aeonbtc.ibiswallet.data.model.LiquidSwapTxRole
import github.aeonbtc.ibiswallet.data.model.SwapDirection
import github.aeonbtc.ibiswallet.data.model.SwapService
import github.aeonbtc.ibiswallet.data.model.TransactionDetails
import github.aeonbtc.ibiswallet.data.model.TransactionSearchResult
import github.aeonbtc.ibiswallet.data.model.WalletState
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinUiState
import github.aeonbtc.ibiswallet.localization.ProvideLocalizedResources
import github.aeonbtc.ibiswallet.nfc.NfcReaderUiState
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.ui.components.cardGlow
import github.aeonbtc.ibiswallet.ui.components.TransactionFilterButton
import github.aeonbtc.ibiswallet.ui.components.EditableLabelChip
import github.aeonbtc.ibiswallet.ui.components.ElectrumConnectionBanner
import github.aeonbtc.ibiswallet.ui.components.FeeRateSection
import github.aeonbtc.ibiswallet.ui.components.HistoricalFiatText
import github.aeonbtc.ibiswallet.ui.components.HIDDEN_AMOUNT
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisConfirmDialog
import github.aeonbtc.ibiswallet.ui.components.IbisSearchField
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.LayerBalanceCard
import github.aeonbtc.ibiswallet.ui.components.LayerBalanceCardActions
import github.aeonbtc.ibiswallet.ui.components.LayerBalanceCardState
import github.aeonbtc.ibiswallet.ui.components.MAX_FEE_RATE_SAT_VB
import github.aeonbtc.ibiswallet.ui.components.PayjoinReceiverSessionCard
import github.aeonbtc.ibiswallet.ui.components.PayjoinSenderSessionCard
import github.aeonbtc.ibiswallet.ui.components.QrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.QuickReceiveDialog
import github.aeonbtc.ibiswallet.ui.components.ScaledDialog
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.SkeletonHistoryList
import github.aeonbtc.ibiswallet.ui.components.StatusBadge
import github.aeonbtc.ibiswallet.ui.components.TransactionHistoryHideAllDialog
import github.aeonbtc.ibiswallet.ui.components.TxPendingIcon
import github.aeonbtc.ibiswallet.ui.components.formatFeeRate
import github.aeonbtc.ibiswallet.ui.components.TorBrowserErrorDialog
import github.aeonbtc.ibiswallet.ui.theme.AccentGreen
import github.aeonbtc.ibiswallet.ui.theme.AccentRed
import github.aeonbtc.ibiswallet.ui.theme.AccentTeal
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.WarningYellow
import github.aeonbtc.ibiswallet.util.LabelUtils
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import github.aeonbtc.ibiswallet.util.startActivityWithTaskFallback
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * Method for speeding up a transaction
 */
enum class SpeedUpMethod {
    RBF,
    CPFP,
    REDIRECT,
}

@Composable
fun BalanceScreen(
    walletState: WalletState = WalletState(),
    denomination: String = SecureStorage.DENOMINATION_BTC,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    mempoolUrl: String = "https://mempool.space",
    mempoolServer: String = SecureStorage.MEMPOOL_DISABLED,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    historicalBtcPrices: Map<String, Double> = emptyMap(),
    showHistoricalTxPrices: Boolean = false,
    onShowHistoricalTxPricesChange: (Boolean) -> Unit = {},
    privacyMode: Boolean = false,
    onTogglePrivacy: () -> Unit = {},
    addressLabels: Map<String, String> = emptyMap(),
    transactionLabels: Map<String, String> = emptyMap(),
    feeEstimationState: FeeEstimationResult = FeeEstimationResult.Disabled,
    minFeeRate: Double = 1.0,
    onBumpFee: (String, Double) -> Unit = { _, _ -> },
    onCpfp: (String, Double) -> Unit = { _, _ -> },
    onRedirectTransaction: (String, Double, String?) -> Unit = { _, _, _ -> },
    onSaveTransactionLabel: (String, String) -> Unit = { _, _ -> },
    onDeleteTransactionLabel: (String) -> Unit = {},
    onDeleteTransactionFromHistory: (String) -> Unit = {},
    onDeleteAllTransactionsFromHistory: () -> Unit = {},
    onSaveAddressLabelFromTransaction: (String, String) -> Unit = { _, _ -> },
    onDeleteAddressLabelFromTransaction: (String) -> Unit = {},
    searchTransactions: suspend (String, Int) -> TransactionSearchResult =
        { _, _ -> TransactionSearchResult(emptyList(), 0) },
    onFetchTxVsize: suspend (String) -> Double? = { null },
    onRefreshFees: () -> Unit = {},
    onSync: () -> Unit = {},
    onToggleDenomination: () -> Unit = {},
    onManageWallets: () -> Unit = {},
    onScanQrResult: (String) -> Unit = {},
    showLayer2RequiredPlaceholder: Boolean = false,
    onOpenSettings: () -> Unit = {},
    isElectrumConnected: Boolean = false,
    isElectrumConnecting: Boolean = false,
    electrumBannerDismissed: Boolean = false,
    hasElectrumServerConfigured: Boolean = false,
    onConnectElectrumServer: () -> Unit = {},
    onOpenElectrumServerSettings: () -> Unit = {},
    onDismissElectrumBanner: () -> Unit = {},
    dustUtxoCount: Int = 0,
    onReviewDust: () -> Unit = {},
    payjoinState: PayjoinUiState = PayjoinUiState(),
    onApprovePayjoinProposal: (String) -> Unit = {},
    onBroadcastPayjoinSenderFallback: (String) -> Unit = {},
    onCancelPayjoinSenderSession: (String) -> Unit = {},
    onDismissPayjoinSenderSession: () -> Unit = {},
    onBroadcastPayjoinReceiverFallback: (String) -> Unit = {},
    onCancelPayjoinReceiverSession: (String) -> Unit = {},
    onConfirmPayjoinReceiverSpend: (String) -> Unit = {},
    onDismissPayjoinReceiverSession: () -> Unit = {},
) {
    if (showLayer2RequiredPlaceholder) {
        Layer2RequiredPlaceholder(
            walletName = walletState.activeWallet?.name,
            onOpenSettings = onOpenSettings,
        )
        return
    }

    // State for selected transaction dialog
    var selectedTransaction by remember { mutableStateOf<TransactionDetails?>(null) }
    var transactionPendingHistoryDelete by remember { mutableStateOf<TransactionDetails?>(null) }
    var showDeleteAllHistoryDialog by remember { mutableStateOf(false) }

    // QR scanner state
    var showQrScanner by remember { mutableStateOf(false) }

    // Quick receive dialog state
    var showQuickReceive by remember { mutableStateOf(false) }

    // Search state
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Transaction display limit (progressive loading)
    var displayLimit by remember { mutableIntStateOf(25) }

    val useSats = denomination == SecureStorage.DENOMINATION_SATS

    // NFC reader mode - tapping an NFC tag with a bitcoin address or URI
    // routes through pendingSendInput -> Send screen.
    val context = LocalContext.current
    val mainActivity = context as? MainActivity
    val nfcReaderOwner = remember { Any() }
    val nfcAvailable = context.getNfcAvailability().canRead
    DisposableEffect(mainActivity, nfcAvailable) {
        if (mainActivity != null && nfcAvailable) {
            mainActivity.requestNfcReaderMode(nfcReaderOwner)
        }
        onDispose {
            mainActivity?.releaseNfcReaderMode(nfcReaderOwner)
        }
    }
    val isNfcReaderActive = nfcAvailable && mainActivity?.isNfcReaderModeActive == true
    val nfcReaderState by NfcRuntimeStatus.readerState.collectAsState()

    // Keep the open transaction detail in sync with wallet state (fees, RBF/CPFP flags, replacements).
    LaunchedEffect(walletState.transactions) {
        val selected = selectedTransaction ?: return@LaunchedEffect
        val refreshed = walletState.transactions.find { it.txid == selected.txid }
        if (refreshed != null) {
            if (refreshed != selected) {
                selectedTransaction = refreshed
            }
            return@LaunchedEffect
        }
        val replacement =
            walletState.transactions.find { it.replacesTxid == selected.txid }
        if (replacement != null) {
            selectedTransaction = replacement
        }
    }

    // Show transaction detail dialog when a transaction is selected
    selectedTransaction?.let { tx ->
        val explicitTxLabel = transactionLabels[tx.txid]
        val addressLabel = tx.address?.let { addressLabels[it] }
        val txLabel = LabelUtils.resolve(explicitTxLabel, addressLabel)

        TransactionDetailDialog(
            transaction = tx,
            currentBlockHeight = walletState.blockHeight,
            useSats = useSats,
            dateFormat = dateFormat,
            mempoolUrl = mempoolUrl,
            mempoolServer = mempoolServer,
            btcPrice = btcPrice,
            historicalBtcPrice = historicalBtcPrices[tx.txid],
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            label = txLabel,
            availableBalance = walletState.balanceSats,
            feeEstimationState = feeEstimationState,
            minFeeRate = minFeeRate,
            onFetchVsize = onFetchTxVsize,
            onRefreshFees = onRefreshFees,
            onSpeedUp = { method, feeRate, destinationAddress ->
                when (method) {
                    SpeedUpMethod.RBF -> onBumpFee(tx.txid, feeRate)
                    SpeedUpMethod.CPFP -> onCpfp(tx.txid, feeRate)
                    SpeedUpMethod.REDIRECT -> onRedirectTransaction(tx.txid, feeRate, destinationAddress)
                }
            },
            onSaveLabel = { label ->
                onSaveTransactionLabel(tx.txid, label)
            },
            onDeleteLabel =
                txLabel?.let {
                    {
                        onDeleteTransactionLabel(tx.txid)
                        tx.address
                            ?.takeIf { it.isNotBlank() }
                            ?.let(onDeleteAddressLabelFromTransaction)
                    }
            },
            onHideFromHistory = {
                transactionPendingHistoryDelete = tx
            },
            onDismiss = { selectedTransaction = null },
        )
    }

    transactionPendingHistoryDelete?.let { tx ->
        IbisConfirmDialog(
            onDismissRequest = { transactionPendingHistoryDelete = null },
            title = stringResource(R.string.transaction_history_hide_title),
            message = stringResource(R.string.transaction_history_hide_message),
            confirmText = stringResource(R.string.transaction_history_hide_confirm),
            onConfirm = {
                onDeleteTransactionFromHistory(tx.txid)
                transactionPendingHistoryDelete = null
                if (selectedTransaction?.txid == tx.txid) {
                    selectedTransaction = null
                }
            },
        )
    }

    if (showDeleteAllHistoryDialog) {
        TransactionHistoryHideAllDialog(
            entryCount = walletState.transactions.size,
            onDismissRequest = { showDeleteAllHistoryDialog = false },
            onConfirm = {
                onDeleteAllTransactionsFromHistory()
                showDeleteAllHistoryDialog = false
            },
        )
    }

    // Track pull-to-refresh separately from sync state so background/auto syncs
    // don't cause the page to stretch - only user-initiated pull gestures do.
    var isPullRefreshing by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()
    // Set once the pull has observed a live sync, so a completed sync clears the
    // indicator immediately while a sync that never started still can't latch it.
    var pullObservedSync by remember { mutableStateOf(false) }

    LaunchedEffect(isPullRefreshing, walletState.isSyncing) {
        if (!isPullRefreshing) {
            pullObservedSync = false
            return@LaunchedEffect
        }
        if (walletState.isSyncing) {
            pullObservedSync = true
            return@LaunchedEffect
        }
        // sync() can exit before it ever raises isSyncing (offline, wallet not
        // loaded, early error). Give the ViewModel a beat to start the sync,
        // then release the indicator - PullToRefreshBox ignores further pulls
        // while isRefreshing is latched.
        if (!pullObservedSync) {
            delay(PULL_REFRESH_START_GRACE_MS.milliseconds)
        }
        isPullRefreshing = false
    }

    val transactionsById = remember(walletState.transactions) { walletState.transactions.associateBy { it.txid } }
    var searchResultTxids by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchTotalCount by remember { mutableIntStateOf(0) }
    var isSearchFiltering by remember { mutableStateOf(false) }

    LaunchedEffect(isSearchActive, searchQuery.trim()) {
        displayLimit = 25
    }

    LaunchedEffect(
        walletState.transactions,
        transactionLabels,
        addressLabels,
        searchQuery,
        displayLimit,
    ) {
        val trimmedQuery = searchQuery.trim()
        if (trimmedQuery.isBlank()) {
            searchResultTxids = emptyList()
            searchTotalCount = walletState.transactions.size
            isSearchFiltering = false
            return@LaunchedEffect
        }

        isSearchFiltering = true
        searchResultTxids = emptyList()
        searchTotalCount = 0
        delay(150.milliseconds)
        val result = searchTransactions(trimmedQuery, displayLimit)
        searchResultTxids = result.txids
        searchTotalCount = result.totalCount
        isSearchFiltering = false
    }

    val isSearching = searchQuery.trim().isNotBlank()
    val visibleTransactions by remember(
        isSearching,
        searchResultTxids,
        transactionsById,
        walletState.transactions,
        displayLimit,
    ) {
        derivedStateOf {
            if (isSearching) {
                searchResultTxids.mapNotNull(transactionsById::get)
            } else {
                walletState.transactions.take(displayLimit)
            }
        }
    }
    val totalCount by remember(isSearching, searchTotalCount, walletState.transactions) {
        derivedStateOf {
            if (isSearching) searchTotalCount else walletState.transactions.size
        }
    }

    PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
            if (walletState.isInitialized) {
                isPullRefreshing = true
                onSync()
            }
        },
        modifier = Modifier.fillMaxSize(),
        state = pullToRefreshState,
        indicator = {},
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .graphicsLayer {
                        // Add stretch effect only when user is actively pulling
                        val progress = pullToRefreshState.distanceFraction.coerceIn(0f, 1f)
                        translationY = progress * 40f
                    },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (dustUtxoCount > 0) {
                item {
                    DustReviewBanner(
                        count = dustUtxoCount,
                        onReview = onReviewDust,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            item {
                val nfcStatusLabel =
                    if (isNfcReaderActive) {
                        when (nfcReaderState) {
                            NfcReaderUiState.Inactive,
                            NfcReaderUiState.Ready,
                            -> stringResource(R.string.nfc_status_ready)
                            NfcReaderUiState.Detecting -> stringResource(R.string.nfc_status_detecting)
                            NfcReaderUiState.Received -> stringResource(R.string.nfc_status_received)
                        }
                    } else {
                        null
                    }
                if (!walletState.isInitialized) {
                    EmptyWalletCard(onAddWallet = onManageWallets)
                } else {
                    LayerBalanceCard(
                        state =
                            LayerBalanceCardState(
                                amountSats = walletState.balanceSats.toLong(),
                                useSats = useSats,
                                privacyMode = privacyMode,
                                accentColor = BitcoinOrange,
                                fiatText =
                                    if (btcPrice != null && btcPrice > 0) {
                                        if (privacyMode) {
                                            HIDDEN_AMOUNT
                                        } else {
                                            formatFiat(
                                                (walletState.balanceSats.toDouble() / 100_000_000.0) * btcPrice,
                                                fiatCurrency,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                isSyncEnabled = true,
                                isSyncing = walletState.isSyncing,
                                nfcLabel = nfcStatusLabel,
                                nfcColor =
                                    if (nfcReaderState == NfcReaderUiState.Detecting) {
                                        BitcoinOrange
                                    } else {
                                        SuccessGreen
                                    },
                                heightDp = 140,
                                animationKey = walletState.activeWallet?.id,
                            ),
                        actions =
                            LayerBalanceCardActions(
                                onToggleDenomination = onToggleDenomination,
                                onTogglePrivacy = onTogglePrivacy,
                                onSync = onSync,
                                onQuickReceive = { showQuickReceive = true },
                                onScan = { showQrScanner = true },
                                quickReceiveEnabled = walletState.currentAddress != null,
                            ),
                    )
                }
            }

            // Server connection banner - directly under the balance card
            if (!isElectrumConnected && !isElectrumConnecting && !electrumBannerDismissed) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    ElectrumConnectionBanner(
                        isConnecting = false,
                        hasServerConfigured = hasElectrumServerConfigured,
                        onConnect = onConnectElectrumServer,
                        onOpenServerSettings = onOpenElectrumServerSettings,
                        onWorkOffline = onDismissElectrumBanner,
                    )
                }
            }

            payjoinState.activeSenderSession
                ?.takeIf {
                    it.walletId == walletState.activeWallet?.id &&
                        (
                            !it.status.isTerminal ||
                                (it.finalTxid == null && it.status != github.aeonbtc.ibiswallet.data.payjoin.PayjoinSessionStatus.CANCELLED)
                            )
                }?.let { senderSession ->
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        PayjoinSenderSessionCard(
                            session = senderSession,
                            onApproveProposal = { onApprovePayjoinProposal(senderSession.sessionId) },
                            onBroadcastFallback = { onBroadcastPayjoinSenderFallback(senderSession.sessionId) },
                            onCancelSession = { onCancelPayjoinSenderSession(senderSession.sessionId) },
                            onDismiss = onDismissPayjoinSenderSession,
                            useSats = denomination == SecureStorage.DENOMINATION_SATS,
                            privacyMode = privacyMode,
                            btcPrice = btcPrice,
                            fiatCurrency = fiatCurrency,
                        )
                    }
                }

            payjoinState.activeReceiverSession
                ?.takeIf {
                    it.walletId == walletState.activeWallet?.id &&
                        (!it.status.isTerminal || (it.fallbackAvailable && it.finalTxid == null))
                }?.let { receiverSession ->
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        PayjoinReceiverSessionCard(
                            session = receiverSession,
                            onBroadcastFallback = { onBroadcastPayjoinReceiverFallback(receiverSession.sessionId) },
                            onCancelSession = { onCancelPayjoinReceiverSession(receiverSession.sessionId) },
                            onNewSession = {},
                            onDismiss = onDismissPayjoinReceiverSession,
                            showNewSessionButton = false,
                            onConfirmSpend = { onConfirmPayjoinReceiverSpend(receiverSession.sessionId) },
                        )
                    }
                }

            if (walletState.isInitialized) {
                item {
                    Spacer(modifier = Modifier.height(IbisSpacing.Sm))

                    // Transactions header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.loc_f61cc0f6),
                                style = IbisText.rowTitleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (walletState.transactions.isNotEmpty()) {
                                TransactionFilterButton(
                                    icon = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.transaction_history_hide_all_content_description),
                                    tint = TextSecondary,
                                    isSelected = true,
                                    onClick = { showDeleteAllHistoryDialog = true },
                                )
                            }
                            if (historicalBtcPrices.isNotEmpty()) {
                                TransactionFilterButton(
                                    icon = Icons.Default.Schedule,
                                    contentDescription =
                                        if (showHistoricalTxPrices) {
                                            stringResource(R.string.tx_history_show_current_prices)
                                        } else {
                                            stringResource(R.string.tx_history_show_historical_prices)
                                        },
                                    tint = BitcoinOrange,
                                    isSelected = showHistoricalTxPrices,
                                    onClick = { onShowHistoricalTxPricesChange(!showHistoricalTxPrices) },
                                )
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DarkSurfaceVariant)
                                    .clickable {
                                        isSearchActive = !isSearchActive
                                        if (!isSearchActive) searchQuery = ""
                                    },
                        ) {
                            Icon(
                                imageVector = if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                                contentDescription =
                                    if (isSearchActive) {
                                        stringResource(R.string.loc_dda0ea3a)
                                    } else {
                                        stringResource(R.string.loc_b35cde91)
                                    },
                                tint = if (isSearchActive) {
                                    BitcoinOrange
                                } else {
                                    TextSecondary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    // Search field
                    if (isSearchActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        IbisSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = stringResource(R.string.loc_0177e398),
                            accent = BitcoinOrange,
                            modifier = Modifier.fillMaxWidth(),
                            trailingContent =
                                if (isSearchFiltering) {
                                    {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = BitcoinOrange,
                                            strokeWidth = 2.dp,
                                        )
                                    }
                                } else {
                                    null
                                },
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }

                val visibleCount = visibleTransactions.size
                val hasMore = visibleCount < totalCount
                val showTransactionLoadingState =
                    totalCount == 0 &&
                        (
                            walletState.isTransactionHistoryLoading ||
                                (walletState.isSyncing && walletState.transactions.isEmpty())
                        )

                if (showTransactionLoadingState) {
                    item {
                        SkeletonHistoryList(rows = 4)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text =
                                walletState.syncProgress?.status
                                    ?: if (walletState.isTransactionHistoryLoading) {
                                        stringResource(R.string.loc_1ed8a5e9)
                                    } else {
                                        stringResource(R.string.loc_1817b4ae)
                                    },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else if (totalCount == 0 && !isSearchFiltering) {
                    item {
                        // Empty state for transactions
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = DarkCard,
                                ),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text =
                                            if (isSearching) {
                                                stringResource(R.string.loc_167ce23f)
                                            } else {
                                                stringResource(R.string.loc_a317d3d8)
                                            },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextSecondary,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text =
                                            if (isSearching) {
                                                stringResource(R.string.loc_9febfd40)
                                            } else if (walletState.isInitialized) {
                                                stringResource(R.string.loc_2aebf14e)
                                            } else {
                                                stringResource(R.string.loc_2311c49c)
                                            },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(visibleTransactions, key = { it.txid }) { tx ->
                        val label =
                            LabelUtils.resolve(
                                transactionLabels[tx.txid],
                                tx.address?.let { addressLabels[it] },
                            )

                        TransactionItem(
                            transaction = tx,
                            useSats = useSats,
                            dateFormat = dateFormat,
                            label = label,
                            btcPrice = btcPrice,
                            historicalBtcPrice =
                                if (showHistoricalTxPrices) {
                                    historicalBtcPrices[tx.txid]
                                } else {
                                    null
                                },
                            fiatCurrency = fiatCurrency,
                            privacyMode = privacyMode,
                            onClick = { selectedTransaction = tx },
                            modifier = Modifier.animateItem(),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    if (!isSearching && walletState.isTransactionHistoryLoading) {
                        item {
                            SkeletonHistoryList(rows = 3)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.loc_c5f386a2),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Progressive "Show More" / "Show All" buttons
                    if (hasMore) {
                        item {
                            val remaining = totalCount - visibleCount
                            TextButton(
                                onClick = {
                                    displayLimit = if (displayLimit <= 25) {
                                        100
                                    } else {
                                        Int.MAX_VALUE
                                    }
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text =
                                        if (displayLimit <= 25) {
                                            stringResource(R.string.loc_0ee47e3c)
                                        } else {
                                            stringResource(R.string.common_show_all_remaining_format, remaining)
                                        },
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // QR Scanner Dialog - must be outside LazyColumn
    if (showQrScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                showQrScanner = false
                onScanQrResult(code)
            },
            onDismiss = { showQrScanner = false },
        )
    }

    // Quick Receive Dialog - must be outside LazyColumn
    val quickReceiveAddress = walletState.currentAddress
    if (showQuickReceive && quickReceiveAddress != null) {
        QuickReceiveDialog(
            payload = quickReceiveAddress,
            onDismiss = { showQuickReceive = false },
            accentColor = BitcoinOrange,
        )
    }
}

/**
 * Generic card shown on the Bitcoin balance screen while no wallet is loaded.
 *
 * Deliberately not a [LayerBalanceCard]: the privacy eye, sync chip and receive/scan
 * tiles are meaningless without a wallet, so the empty state shows only the add-wallet
 * action and a short hint.
 */
@Composable
private fun EmptyWalletCard(
    onAddWallet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp)
                    .padding(IbisSpacing.Xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.balance_no_wallet_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(IbisSpacing.Lg))
            IbisPrimaryButton(
                onClick = onAddWallet,
                modifier = Modifier.heightIn(min = 48.dp),
                accentColor = BitcoinOrange,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.loc_c2677517))
            }
        }
    }
}

@Composable
private fun Layer2RequiredPlaceholder(
    walletName: String?,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = DarkCard,
                    ),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = walletName ?: stringResource(R.string.loc_ec64ef5e),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.loc_7821917a),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    IbisButton(
                        onClick = onOpenSettings,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.loc_a48e1208), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionItem(
    transaction: TransactionDetails,
    useSats: Boolean = false,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    label: String? = null,
    btcPrice: Double? = null,
    historicalBtcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val swapDetails = transaction.swapDetails
    val isReceived =
        when (swapDetails?.role) {
            LiquidSwapTxRole.FUNDING -> false
            LiquidSwapTxRole.SETTLEMENT -> true
            null -> transaction.amountSats > 0
        }
    val absSats = swapDisplayAmountSats(transaction).toULong()
    val formattedTimestamp =
        remember(transaction.timestamp, dateFormat) {
            transaction.timestamp?.let { formatBalanceTimestamp(it, dateFormat) }.orEmpty()
        }
    val effectiveBtcPrice = historicalBtcPrice ?: btcPrice
    // Pending rows share the balance-card accent wash, in the pending color.
    val statusTint = if (!transaction.isConfirmed) BitcoinOrange else null

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
        shape = RoundedCornerShape(8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = DarkCard,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .cardGlow(statusTint)
                    .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Icon
            Box(
                modifier =
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isReceived) {
                                AccentGreen.copy(alpha = 0.1f)
                            } else {
                                AccentRed.copy(alpha = 0.1f)
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector =
                        if (isReceived) {
                            Icons.AutoMirrored.Filled.CallReceived
                        } else {
                            Icons.AutoMirrored.Filled.CallMade
                        },
                    contentDescription =
                        if (isReceived) {
                            stringResource(R.string.loc_301a5b91)
                        } else {
                            stringResource(R.string.loc_1af68597)
                        },
                    tint = if (isReceived) AccentGreen else AccentRed,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text =
                        when {
                            transaction.isSwapHistory || swapDetails != null ->
                                stringResource(R.string.loc_85a12a5f)
                            isReceived -> stringResource(R.string.loc_301a5b91)
                            else -> stringResource(R.string.loc_1af68597)
                        },
                    style = IbisText.rowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                if (label != null) {
                    Text(
                        text = label,
                        style = IbisText.rowSubtitle,
                        color = AccentTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Date and time
                Text(
                    text = formattedTimestamp,
                    style = IbisText.rowMeta,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            // Amount and status
            Column(horizontalAlignment = Alignment.End) {
                val amountText =
                    if (privacyMode) {
                        HIDDEN_AMOUNT
                    } else {
                        val sign = if (isReceived) "+" else "-"
                        val amount = formatAmount(absSats, useSats)
                        if (useSats) "$sign$amount sats" else "$sign$amount"
                    }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!transaction.isConfirmed) {
                        TxPendingIcon()
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = amountText,
                        style = IbisText.rowTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isReceived) AccentGreen else AccentRed,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }
                // USD value
                if (effectiveBtcPrice != null && effectiveBtcPrice > 0 && !privacyMode) {
                    val usdValue = (absSats.toDouble() / 100_000_000.0) * effectiveBtcPrice
                    Spacer(modifier = Modifier.height(2.dp))
                    HistoricalFiatText(
                        text = formatFiat(usdValue, fiatCurrency),
                        isHistorical = historicalBtcPrice != null && historicalBtcPrice > 0,
                        tint = BitcoinOrange,
                    )
                }
            }
        }
    }
}

private fun TransactionDetails.confirmationProgressText(currentBlockHeight: UInt?): String? {
    if (!isConfirmed) return "0/6"
    val confirmationHeight = confirmationTime?.height ?: return null
    val blockHeight = currentBlockHeight ?: return null
    val confirmations =
        (blockHeight.toLong() - confirmationHeight.toLong() + 1L)
            .coerceAtLeast(1L)
            .coerceAtMost(6L)
            .toInt()
    return if (confirmations >= 6) null else "$confirmations/6"
}

private fun swapFundingAmountSats(
    transaction: TransactionDetails,
    details: LiquidSwapDetails,
): Long? {
    val netWithoutFee =
        transaction.fee?.toLong()?.let { fee ->
            (kotlin.math.abs(transaction.amountSats) - fee).takeIf { it > 0L }
        }
    return transaction.addressAmount?.toLong()?.takeIf { it > 0L }
        ?: netWithoutFee
        ?: details.sendAmountSats.takeIf { it > 0L }
}

private fun swapSettlementAmountSats(
    transaction: TransactionDetails,
    details: LiquidSwapDetails,
): Long? {
    return transaction.addressAmount?.toLong()?.takeIf { it > 0L }
        ?: kotlin.math.abs(transaction.amountSats).takeIf { it > 0L }
        ?: details.expectedReceiveAmountSats.takeIf { it > 0L }
}

private fun swapDisplayAmountSats(transaction: TransactionDetails): Long {
    val details = transaction.swapDetails ?: return kotlin.math.abs(transaction.amountSats)
    return when (details.role) {
        LiquidSwapTxRole.FUNDING ->
            swapFundingAmountSats(transaction, details) ?: kotlin.math.abs(transaction.amountSats)
        LiquidSwapTxRole.SETTLEMENT ->
            swapSettlementAmountSats(transaction, details) ?: kotlin.math.abs(transaction.amountSats)
    }
}

@Composable
private fun swapProviderLabel(service: SwapService): String = stringResource(R.string.loc_c6f76248)

private fun swapProviderColor(service: SwapService): Color = AccentTeal

private fun truncateSwapDetailValue(
    value: String,
    leadingChars: Int = 16,
    trailingChars: Int = 8,
): String {
    if (value.length <= leadingChars + trailingChars + 3) return value
    return "${value.take(leadingChars)}...${value.takeLast(trailingChars)}"
}

@Composable
private fun SwapDetailCopyRow(
    label: String,
    value: String,
    copyLabel: String,
    amountText: String? = null,
    amountColor: Color = MaterialTheme.colorScheme.onBackground,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = truncateSwapDetailValue(value),
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                amountText?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = amountColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val liftPx = 4.dp.roundToPx()
                            layout(placeable.width, (placeable.height - liftPx).coerceAtLeast(0)) {
                                placeable.placeRelative(0, -liftPx)
                            }
                        }
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(DarkSurfaceVariant)
                        .clickable(onClick = onCopy),
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(R.string.common_copy_with_label, copyLabel),
                    tint = if (copied) BitcoinOrange else TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (copied) {
            Text(
                text = stringResource(R.string.loc_e287255d),
                style = MaterialTheme.typography.bodySmall,
                color = BitcoinOrange,
            )
        }
    }
}

@Composable
private fun SwapDetailBadge(
    text: String,
    accentColor: Color,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SwapDetailDirectionBadge(
    direction: SwapDirection,
) {
    val fromText = if (direction == SwapDirection.BTC_TO_LBTC) "BTC" else "L-BTC"
    val toText = if (direction == SwapDirection.BTC_TO_LBTC) "L-BTC" else "BTC"
    val fromColor = if (direction == SwapDirection.BTC_TO_LBTC) BitcoinOrange else AccentTeal
    val toColor = if (direction == SwapDirection.BTC_TO_LBTC) AccentTeal else BitcoinOrange

    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(DarkSurfaceVariant)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = fromText,
            style = MaterialTheme.typography.labelMedium,
            color = fromColor,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "->",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = toText,
            style = MaterialTheme.typography.labelMedium,
            color = toColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}


// Grace period before concluding that a pull-to-refresh never started a sync.
private const val PULL_REFRESH_START_GRACE_MS = 1_500L

/**
 * Transaction Detail Dialog
 * Shows complete transaction details when user taps on a transaction
 */
@Composable
fun TransactionDetailDialog(
    transaction: TransactionDetails,
    currentBlockHeight: UInt? = null,
    useSats: Boolean = false,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    mempoolUrl: String = "https://mempool.space",
    mempoolServer: String = SecureStorage.MEMPOOL_DISABLED,
    btcPrice: Double? = null,
    historicalBtcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    label: String? = null,
    availableBalance: ULong = 0UL,
    feeEstimationState: FeeEstimationResult = FeeEstimationResult.Disabled,
    minFeeRate: Double = 1.0,
    onFetchVsize: suspend (String) -> Double? = { null },
    onRefreshFees: () -> Unit = {},
    onSpeedUp: ((SpeedUpMethod, Double, String?) -> Unit)? = null,
    onSaveLabel: (String) -> Unit = {},
    onDeleteLabel: (() -> Unit)? = null,
    onHideFromHistory: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val swapDetails = transaction.swapDetails
    val isReceived =
        when (swapDetails?.role) {
            LiquidSwapTxRole.FUNDING -> false
            LiquidSwapTxRole.SETTLEMENT -> true
            null -> transaction.amountSats > 0
        }
    val amountAbs = swapDisplayAmountSats(transaction).toULong()
    val scrollState = rememberScrollState()

    // State for showing copy confirmation
    var showCopiedAmount by remember { mutableStateOf(false) }
    var showCopiedTxid by remember { mutableStateOf(false) }
    var showCopiedAddress by remember { mutableStateOf(false) }
    var showCopiedChangeAddress by remember { mutableStateOf(false) }
    var copiedSwapField by remember { mutableStateOf<String?>(null) }
    var swapDetailsExpanded by remember { mutableStateOf(false) }

    // Auto-dismiss copy notifications after 3 seconds
    LaunchedEffect(showCopiedAmount) {
        if (showCopiedAmount) {
            delay(3000.milliseconds)
            showCopiedAmount = false
        }
    }
    LaunchedEffect(showCopiedTxid) {
        if (showCopiedTxid) {
            delay(3000.milliseconds)
            showCopiedTxid = false
        }
    }
    LaunchedEffect(showCopiedAddress) {
        if (showCopiedAddress) {
            delay(3000.milliseconds)
            showCopiedAddress = false
        }
    }
    LaunchedEffect(showCopiedChangeAddress) {
        if (showCopiedChangeAddress) {
            delay(3000.milliseconds)
            showCopiedChangeAddress = false
        }
    }
    LaunchedEffect(copiedSwapField) {
        if (copiedSwapField != null) {
            delay(3000.milliseconds)
            copiedSwapField = null
        }
    }

    // State for showing Tor Browser error dialog
    var showTorBrowserError by remember { mutableStateOf(false) }

    // State for Speed Up dialog
    var showSpeedUpDialog by remember { mutableStateOf(false) }

    // State for Redirect (cancel) dialog
    var showRedirectDialog by remember { mutableStateOf(false) }
    val canRbf = transaction.canRbf
    val canCpfp = transaction.canCpfp
    val canRedirect = canRbf && !isReceived && !transaction.isConfirmed && !transaction.isSelfTransfer

    // State for label editing
    var isEditingLabel by remember { mutableStateOf(false) }
    var labelText by remember(label) { mutableStateOf(label ?: "") }

    // State for fetched vsize from Electrum (fractional - weight/4.0)
    var fetchedVsize by remember { mutableStateOf<Double?>(null) }

    // Fetch actual vsize from Electrum when dialog opens (for sent transactions with fee info)
    LaunchedEffect(transaction.txid) {
        if (!isReceived && transaction.fee != null && transaction.fee > 0UL) {
            fetchedVsize = onFetchVsize(transaction.txid)
        }
    }

    // Check if mempool URL is an onion address
    val isOnionAddress =
        try {
            java.net.URI(mempoolUrl).host?.endsWith(".onion") == true
        } catch (_: Exception) {
            mempoolUrl.endsWith(".onion")
        }
    val canOpenBlockExplorer = mempoolServer != SecureStorage.MEMPOOL_DISABLED && mempoolUrl.isNotBlank()
    val openBlockExplorer = {
        val url = "$mempoolUrl/tx/${transaction.txid}"
        if (isOnionAddress) {
            val torBrowserPackage = "org.torproject.torbrowser"
            val intent =
                Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    setPackage(torBrowserPackage)
                }
            try {
                context.startActivityWithTaskFallback(intent)
            } catch (_: Exception) {
                showTorBrowserError = true
            }
        } else {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            context.startActivityWithTaskFallback(intent)
        }
    }

    // Determine if Speed Up is available
    val canSpeedUp = !transaction.isConfirmed && (canRbf || canCpfp)
    val speedUpMethod =
        when {
            canRbf && !isReceived -> SpeedUpMethod.RBF
            canCpfp -> SpeedUpMethod.CPFP
            else -> null
        }

    val denominationLabel = if (useSats) stringResource(R.string.loc_9384ed0d) else "BTC"
    val amountText =
        if (privacyMode) {
            HIDDEN_AMOUNT
        } else {
            "${if (isReceived) "+" else "-"}${formatAmount(
                amountAbs,
                useSats,
            )} $denominationLabel"
        }
    val confirmationProgressText = transaction.confirmationProgressText(currentBlockHeight)
    val swapIdLabel = stringResource(R.string.loc_3e5cd869)
    val swapDepositAddressLabel = stringResource(R.string.loc_d5ff2eb5)
    val swapReceiveAddressLabel = stringResource(R.string.loc_907247e2)
    val refundAddressLabel = stringResource(R.string.loc_245027bd)

    // Tor Browser error dialog
    if (showTorBrowserError) {
        TorBrowserErrorDialog(
            onDismiss = { showTorBrowserError = false },
        )
    }

    // Speed Up dialog
    if (showSpeedUpDialog && speedUpMethod != null && onSpeedUp != null) {
        val dialogVsize = fetchedVsize ?: transaction.vsize
        // For CPFP, the spendable output is either the received amount or the change amount
        val isReceived = transaction.amountSats > 0
        val cpfpSpendableOutput =
            if (isReceived) {
                transaction.amountSats.toULong()
            } else {
                transaction.changeAmount ?: 0UL
            }
        SpeedUpDialog(
            method = speedUpMethod,
            currentFee = transaction.fee,
            currentFeeRate = transaction.feeRate,
            vsize = dialogVsize,
            availableBalance = availableBalance,
            cpfpSpendableOutput = cpfpSpendableOutput,
            feeEstimationState = feeEstimationState,
            minFeeRate = minFeeRate,
            useSats = useSats,
            onRefreshFees = onRefreshFees,
            onConfirm = { feeRate, _ ->
                onSpeedUp(speedUpMethod, feeRate, null)
                showSpeedUpDialog = false
            },
            onDismiss = { showSpeedUpDialog = false },
        )
    }

    // Redirect (cancel transaction) dialog
    if (showRedirectDialog && canRedirect && onSpeedUp != null) {
        val dialogVsize = fetchedVsize ?: transaction.vsize
        SpeedUpDialog(
            method = SpeedUpMethod.REDIRECT,
            currentFee = transaction.fee,
            currentFeeRate = transaction.feeRate,
            vsize = dialogVsize,
            availableBalance = availableBalance,
            feeEstimationState = feeEstimationState,
            minFeeRate = minFeeRate,
            useSats = useSats,
            onRefreshFees = onRefreshFees,
            onConfirm = { feeRate, destinationAddress ->
                onSpeedUp(SpeedUpMethod.REDIRECT, feeRate, destinationAddress)
                showRedirectDialog = false
            },
            onDismiss = { showRedirectDialog = false },
        )
    }

    ScaledDialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
            ),
    ) {
        ProvideLocalizedResources {
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                color = DarkSurface,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .verticalScroll(scrollState),
                ) {
                    // Header with close button
                    Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.loc_98c5fbdc),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Box(
                        modifier =
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(DarkCard)
                                .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.loc_d2c0aec0),
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Amount display (large, centered)
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isReceived) AccentGreen.copy(alpha = 0.1f) else AccentRed.copy(alpha = 0.1f),
                            )
                            .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopStart)
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(DarkCard.copy(alpha = 0.72f))
                                .clickable(onClick = onHideFromHistory),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.transaction_history_hide_confirm),
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Direction icon
                        Icon(
                            imageVector =
                                when {
                                    transaction.isSelfTransfer -> Icons.AutoMirrored.Filled.CallMade
                                    isReceived -> Icons.AutoMirrored.Filled.CallReceived
                                    else -> Icons.AutoMirrored.Filled.CallMade
                                },
                            contentDescription = null,
                            tint =
                                when {
                                    transaction.isSelfTransfer -> BitcoinOrange
                                    isReceived -> AccentGreen
                                    else -> AccentRed
                                },
                            modifier = Modifier.size(28.dp),
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Direction text
                        Text(
                            text =
                                when {
                                    transaction.isSwapHistory || swapDetails != null ->
                                        stringResource(R.string.loc_85a12a5f)
                                    transaction.isSelfTransfer -> stringResource(R.string.loc_222c0de6)
                                    isReceived -> stringResource(R.string.loc_301a5b91)
                                    else -> stringResource(R.string.loc_1af68597)
                                },
                            style = MaterialTheme.typography.titleSmall,
                            color =
                                when {
                                    transaction.isSelfTransfer -> BitcoinOrange
                                    isReceived -> AccentGreen
                                    else -> AccentRed
                                },
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Amount (based on denomination setting)
                        Text(
                            text = amountText,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isReceived) AccentGreen else AccentRed,
                            modifier =
                                if (privacyMode) {
                                    Modifier
                                } else {
                                    Modifier.clickable {
                                        SecureClipboard.copyAndScheduleClear(context, amountText)
                                        showCopiedAmount = true
                                    }
                                },
                        )
                        if (showCopiedAmount) {
                            Text(
                                text = stringResource(R.string.loc_e287255d),
                                style = MaterialTheme.typography.bodySmall,
                                color = BitcoinOrange,
                            )
                        }

                        if (!privacyMode) {
                            if (btcPrice != null && btcPrice > 0) {
                                val currentFiatValue = (amountAbs.toDouble() / 100_000_000.0) * btcPrice
                                HistoricalFiatText(
                                    text = formatFiat(currentFiatValue, fiatCurrency),
                                    isHistorical = false,
                                    tint = BitcoinOrange,
                                    large = true,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            if (historicalBtcPrice != null && historicalBtcPrice > 0) {
                                val historicalFiatValue =
                                    (amountAbs.toDouble() / 100_000_000.0) * historicalBtcPrice
                                HistoricalFiatText(
                                    text = formatFiat(historicalFiatValue, fiatCurrency),
                                    isHistorical = true,
                                    tint = BitcoinOrange,
                                    large = true,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Speed Up button (for pending transactions)
                if (canSpeedUp && speedUpMethod != null && onSpeedUp != null) {
                    OutlinedButton(
                        onClick = { showSpeedUpDialog = true },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            ButtonDefaults.outlinedButtonColors(
                                contentColor = BitcoinOrange,
                            ),
                        border = BorderStroke(1.dp, BitcoinOrange.copy(alpha = 0.5f)),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (speedUpMethod) {
                                SpeedUpMethod.RBF -> stringResource(R.string.loc_3dae8142)
                                SpeedUpMethod.CPFP -> stringResource(R.string.loc_51321a45)
                                SpeedUpMethod.REDIRECT -> stringResource(R.string.loc_3dae8142)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Cancel Transaction button (redirect to self via RBF)
                if (canRedirect && onSpeedUp != null) {
                    OutlinedButton(
                        onClick = { showRedirectDialog = true },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            ButtonDefaults.outlinedButtonColors(
                                contentColor = ErrorRed,
                            ),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.loc_7f958245),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Transaction details
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                    ) {
                        // Status section
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.loc_7cac602a),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (transaction.isPayjoin) {
                                        StatusBadge(
                                            label = stringResource(R.string.payjoin_label),
                                            color = BitcoinOrange,
                                        )
                                    }
                                    if (canOpenBlockExplorer) {
                                        TransactionExplorerBadge(
                                            tint = BitcoinOrange,
                                            onClick = openBlockExplorer,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f, fill = false),
                                ) {
                                    Icon(
                                        imageVector =
                                            if (transaction.isConfirmed) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.Schedule
                                            },
                                        contentDescription = null,
                                        tint = if (transaction.isConfirmed) AccentGreen else BitcoinOrange,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text =
                                            if (transaction.isConfirmed) {
                                                stringResource(R.string.loc_4ab75d7f)
                                            } else {
                                                stringResource(R.string.loc_1b684325)
                                            },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (transaction.isConfirmed) AccentGreen else BitcoinOrange,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    confirmationProgressText?.let { progress ->
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = progress,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (transaction.isConfirmed) AccentGreen else BitcoinOrange,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    }
                                }
                                if (transaction.timestamp != null) {
                                    Text(
                                        text = formatFullTimestamp(transaction.timestamp * 1000, dateFormat),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = TextSecondary.copy(alpha = 0.1f),
                        )

                        // Transaction ID
                        Column {
                            Text(
                                text = stringResource(R.string.loc_13e398d0),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = transaction.txid,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier =
                                        Modifier
                                            .layout { measurable, constraints ->
                                                val placeable = measurable.measure(constraints)
                                                val liftPx = 4.dp.roundToPx()
                                                layout(placeable.width, (placeable.height - liftPx).coerceAtLeast(0)) {
                                                    placeable.placeRelative(0, -liftPx)
                                                }
                                            }
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(DarkSurfaceVariant)
                                            .clickable {
                                                SecureClipboard.copyAndScheduleClear(
                                                    context,
                                                    transaction.txid,
                                                )
                                                showCopiedTxid = true
                                            },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = stringResource(R.string.loc_ed8814bc),
                                        tint = if (showCopiedTxid) BitcoinOrange else TextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            // Show "Copied!" text
                            if (showCopiedTxid) {
                                Text(
                                    text = stringResource(R.string.loc_e287255d),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BitcoinOrange,
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = TextSecondary.copy(alpha = 0.1f),
                        )

                        // Address (recipient for sent, receiving address for received, or destination for self-transfer)
                        if (transaction.address != null) {
                            val addressLabel =
                                if (isReceived && !transaction.isSelfTransfer) {
                                    stringResource(R.string.loc_b47edf23)
                                } else {
                                    stringResource(R.string.loc_eaf579ea)
                                }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = addressLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                    if (transaction.isSelfTransfer) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "(${stringResource(R.string.loc_222c0de6)})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = BorderColor,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = truncateSwapDetailValue(transaction.address),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        transaction.addressAmount?.let { amount ->
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text =
                                                    if (privacyMode) {
                                                        HIDDEN_AMOUNT
                                                    } else {
                                                        "${if (isReceived || transaction.isSelfTransfer) "+" else "-"}${formatAmount(
                                                            amount,
                                                            useSats,
                                                        )} $denominationLabel"
                                                    },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isReceived || transaction.isSelfTransfer) AccentGreen else AccentRed,
                                            )
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier =
                                            Modifier
                                                .layout { measurable, constraints ->
                                                    val placeable = measurable.measure(constraints)
                                                    val liftPx = 4.dp.roundToPx()
                                                    layout(placeable.width, (placeable.height - liftPx).coerceAtLeast(0)) {
                                                        placeable.placeRelative(0, -liftPx)
                                                    }
                                                }
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(DarkSurfaceVariant)
                                                .clickable {
                                                    SecureClipboard.copyAndScheduleClear(
                                                        context,
                                                        transaction.address,
                                                    )
                                                    showCopiedAddress = true
                                                },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = stringResource(R.string.loc_f3a4dab2),
                                            tint = if (showCopiedAddress) BitcoinOrange else TextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                // Show "Copied!" text
                                if (showCopiedAddress) {
                                    Text(
                                        text = stringResource(R.string.loc_e287255d),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BitcoinOrange,
                                    )
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = TextSecondary.copy(alpha = 0.1f),
                            )

                            // Change Address (for sent transactions and self-transfers)
                            if ((!isReceived || transaction.isSelfTransfer) && transaction.changeAddress != null && transaction.changeAddress != transaction.address) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.loc_a28f34b2),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = truncateSwapDetailValue(transaction.changeAddress),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                            transaction.changeAmount?.let { amount ->
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text =
                                                        if (privacyMode) {
                                                            HIDDEN_AMOUNT
                                                        } else {
                                                            "+${formatAmount(
                                                                amount,
                                                                useSats,
                                                            )} $denominationLabel"
                                                        },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = AccentGreen,
                                                )
                                            }
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier =
                                                Modifier
                                                    .layout { measurable, constraints ->
                                                        val placeable = measurable.measure(constraints)
                                                        val liftPx = 4.dp.roundToPx()
                                                        layout(placeable.width, (placeable.height - liftPx).coerceAtLeast(0)) {
                                                            placeable.placeRelative(0, -liftPx)
                                                        }
                                                    }
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(DarkSurfaceVariant)
                                                    .clickable {
                                                        SecureClipboard.copyAndScheduleClear(
                                                            context,
                                                            transaction.changeAddress,
                                                        )
                                                        showCopiedChangeAddress = true
                                                    },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = stringResource(R.string.loc_90d5f46b),
                                                tint = if (showCopiedChangeAddress) BitcoinOrange else TextSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    // Show "Copied!" text
                                    if (showCopiedChangeAddress) {
                                        Text(
                                            text = stringResource(R.string.loc_e287255d),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BitcoinOrange,
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    color = TextSecondary.copy(alpha = 0.1f),
                                )
                            }
                        }

                        // Fee (if available and it's a sent transaction)
                        if (!isReceived && transaction.fee != null && transaction.fee > 0UL) {
                            Column {
                                Text(
                                    text = stringResource(R.string.loc_f72cc482),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                // Use fetched vsize from Electrum if available, otherwise fall back to BDK's weight/4.0
                                val displayVsize: Double? = fetchedVsize ?: transaction.vsize
                                // Recalculate fee rate using the fractional vsize
                                val displayFeeRate =
                                    if (displayVsize != null && displayVsize > 0.0) {
                                        transaction.fee.toDouble() / displayVsize
                                    } else {
                                        transaction.feeRate
                                    }
                                if (displayFeeRate != null && displayVsize != null) {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.liquid_fee_rate_vbytes_format,
                                                formatFeeRate(displayFeeRate),
                                                formatVBytes(displayVsize),
                                            ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                Text(
                                    text =
                                        if (privacyMode) {
                                            HIDDEN_AMOUNT
                                        } else {
                                            "-${formatAmount(
                                                transaction.fee,
                                                useSats,
                                            )} $denominationLabel"
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BitcoinOrange,
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = TextSecondary.copy(alpha = 0.1f),
                            )
                        }

                        // Label section
                        Column {
                            Text(
                                text = stringResource(R.string.loc_cf667fec),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (isEditingLabel) {
                                IbisTextField(
                                    value = labelText,
                                    onValueChange = { labelText = it },
                                    placeholder = {
                                        Text(
                                            stringResource(R.string.loc_822c6f45),
                                            color = TextSecondary.copy(alpha = 0.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors =
                                        OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BitcoinOrange,
                                            unfocusedBorderColor = BorderColor,
                                            cursorColor = BitcoinOrange,
                                        ),
                                    trailingIcon = {
                                        TextButton(
                                            onClick = {
                                                onSaveLabel(labelText)
                                                isEditingLabel = false
                                            },
                                        ) {
                                            Text(stringResource(R.string.loc_f55495e0), color = BitcoinOrange)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                EditableLabelChip(
                                    label = labelText.takeIf { it.isNotBlank() },
                                    accentColor = AccentTeal,
                                    onClick = { isEditingLabel = true },
                                    onDelete =
                                        onDeleteLabel?.let {
                                            {
                                                labelText = ""
                                                it()
                                            }
                                        },
                                )
                            }
                        }
                        swapDetails?.let { details ->
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = TextSecondary.copy(alpha = 0.1f),
                            )

                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { swapDetailsExpanded = !swapDetailsExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.loc_f02e2a46),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                SwapDetailBadge(
                                    text = swapProviderLabel(details.service),
                                    accentColor = swapProviderColor(details.service),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (swapDetailsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription =
                                        if (swapDetailsExpanded) {
                                            stringResource(R.string.loc_36648ad9)
                                        } else {
                                            stringResource(R.string.loc_511b58c0)
                                        },
                                    tint = BitcoinOrange,
                                )
                            }

                            if (swapDetailsExpanded) {
                                Column {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SwapDetailDirectionBadge(direction = details.direction)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    SwapDetailCopyRow(
                                        label = stringResource(R.string.loc_1598922a),
                                        value = details.swapId,
                                        copyLabel = swapIdLabel,
                                        copied = copiedSwapField == "swap_id",
                                        onCopy = {
                                            SecureClipboard.copyAndScheduleClear(
                                                context,
                                                details.swapId,
                                            )
                                            copiedSwapField = "swap_id"
                                        },
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    SwapDetailCopyRow(
                                        label = swapDepositAddressLabel,
                                        value = details.depositAddress,
                                        copyLabel = swapDepositAddressLabel,
                                        copied = copiedSwapField == "swap_deposit_address",
                                        onCopy = {
                                            SecureClipboard.copyAndScheduleClear(
                                                context,
                                                details.depositAddress,
                                            )
                                            copiedSwapField = "swap_deposit_address"
                                        },
                                    )
                                    details.receiveAddress?.takeIf { it.isNotBlank() }?.let { receiveAddress ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        SwapDetailCopyRow(
                                            label = swapReceiveAddressLabel,
                                            value = receiveAddress,
                                            copyLabel = swapReceiveAddressLabel,
                                            copied = copiedSwapField == "swap_receive_address",
                                            onCopy = {
                                                SecureClipboard.copyAndScheduleClear(
                                                    context,
                                                    receiveAddress,
                                                )
                                                copiedSwapField = "swap_receive_address"
                                            },
                                        )
                                    }
                                    details.refundAddress?.let { refundAddress ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        SwapDetailCopyRow(
                                            label = refundAddressLabel,
                                            value = refundAddress,
                                            copyLabel = refundAddressLabel,
                                            copied = copiedSwapField == "refund_address",
                                            onCopy = {
                                                SecureClipboard.copyAndScheduleClear(
                                                    context,
                                                    refundAddress,
                                                )
                                                copiedSwapField = "refund_address"
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))
                // Close button
                IbisButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.loc_d2c0aec0), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        }
    }
}

/**
 * Tor Browser Error Dialog
 * Shows when Tor Browser is not installed but needed for onion addresses
 */

/**
 * Speed Up Transaction Dialog
 * Allows user to set a new fee rate for RBF, CPFP, or redirect replacement
 */
@Composable
internal fun SpeedUpDialog(
    method: SpeedUpMethod,
    currentFee: ULong?,
    currentFeeRate: Double?,
    vsize: Double?,
    availableBalance: ULong = 0UL,
    cpfpSpendableOutput: ULong = 0UL,
    feeEstimationState: FeeEstimationResult = FeeEstimationResult.Disabled,
    minFeeRate: Double = 1.0,
    useSats: Boolean = true,
    onRefreshFees: () -> Unit = {},
    onConfirm: (Double, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val denominationUnit = if (useSats) stringResource(R.string.loc_9384ed0d) else "BTC"
    val dialogTitle =
        when (method) {
            SpeedUpMethod.RBF -> stringResource(R.string.loc_3dae8142)
            SpeedUpMethod.CPFP -> stringResource(R.string.loc_51321a45)
            SpeedUpMethod.REDIRECT -> stringResource(R.string.loc_92f9c847)
        }
    val dialogDescription =
        when (method) {
            SpeedUpMethod.RBF -> stringResource(R.string.loc_f5040eb4)
            SpeedUpMethod.CPFP -> stringResource(R.string.loc_987ca029)
            SpeedUpMethod.REDIRECT -> stringResource(R.string.loc_a3190b21)
        }
    var appliedFeeRate by remember { mutableDoubleStateOf(0.0) }
    var rawCustomFeeRate by remember { mutableStateOf<Double?>(null) }
    var useCustomDestinationAddress by remember(method) { mutableStateOf(false) }
    var customDestinationInput by remember(method) { mutableStateOf("") }
    var showCustomDestinationQrScanner by remember(method) { mutableStateOf(false) }
    val enteredFeeRate = rawCustomFeeRate ?: appliedFeeRate
    val isBelowMinFeeRate = enteredFeeRate > 0.0 && enteredFeeRate < minFeeRate
    val isBelowCurrentFeeRate =
        currentFeeRate != null &&
            enteredFeeRate > 0.0 &&
            enteredFeeRate <= currentFeeRate
    val isValidFeeRate =
        appliedFeeRate > 0.0 &&
            enteredFeeRate <= MAX_FEE_RATE_SAT_VB &&
            !isBelowMinFeeRate &&
            !isBelowCurrentFeeRate
    val parsedCustomDestination =
        remember(useCustomDestinationAddress, customDestinationInput) {
            if (!useCustomDestinationAddress) {
                null
            } else {
                parseSendRecipient(customDestinationInput)
            }
        }
    val customDestinationHelperText =
        when {
            method != SpeedUpMethod.REDIRECT || !useCustomDestinationAddress -> null
            customDestinationInput.isBlank() -> stringResource(R.string.loc_9f80cab8)
            else -> null
        }
    val customDestinationError =
        when {
            method != SpeedUpMethod.REDIRECT || !useCustomDestinationAddress -> null
            customDestinationInput.isBlank() -> null
            parsedCustomDestination is ParsedSendRecipient.Bitcoin -> null
            parsedCustomDestination is ParsedSendRecipient.Unknown -> parsedCustomDestination.errorMessage
            else -> stringResource(R.string.loc_9f80cab8)
        }
    val resolvedCustomDestination =
        (parsedCustomDestination as? ParsedSendRecipient.Bitcoin)?.address
    val hasValidCustomDestination =
        method != SpeedUpMethod.REDIRECT ||
            !useCustomDestinationAddress ||
            resolvedCustomDestination != null

    // Estimated child tx vsize for CPFP (1 input + 1 output, conservative estimate)
    // P2WPKH - ~110 vB, P2TR - ~111 vB, adding buffer for safety
    val estimatedChildVsize = 150L

    // Dust limit - use 546 sats (Bitcoin Core default, covers all output types)
    // P2TR actual dust is ~387, P2WPKH is ~294
    val dustLimit = 546L

    // Calculate costs differently for RBF vs CPFP vs REDIRECT
    val additionalCost: Long? =
        when (method) {
            SpeedUpMethod.RBF, SpeedUpMethod.REDIRECT -> {
                if (vsize != null && appliedFeeRate > 0.0 && currentFee != null) {
                    val newTotalFee = kotlin.math.round(appliedFeeRate * vsize).toLong()
                    (newTotalFee - currentFee.toLong()).coerceAtLeast(0)
                } else {
                    null
                }
            }
            SpeedUpMethod.CPFP -> {
                if (appliedFeeRate > 0.0) {
                    // Package-aware - child pays target rate for parent+child vsize
                    // minus the fee the parent already pays (matches cpfp()).
                    val parentVsize = vsize ?: 0.0
                    val parentFee = currentFee?.toLong() ?: 0L
                    (
                        kotlin.math.ceil(appliedFeeRate * (parentVsize + estimatedChildVsize)).toLong() -
                            parentFee
                    ).coerceAtLeast(estimatedChildVsize)
                } else {
                    null
                }
            }
        }

    // For CPFP, we can use the parent output PLUS confirmed wallet balance
    // BDK will add more UTXOs if needed to cover the fee
    // For RBF, we need confirmed balance to cover the fee bump
    val fundsForFee =
        when (method) {
            SpeedUpMethod.RBF -> availableBalance
            SpeedUpMethod.REDIRECT -> availableBalance
            SpeedUpMethod.CPFP -> cpfpSpendableOutput + availableBalance
        }

    // Check affordability - need funds >= fee + dust (for change output)
    val canAfford =
        when (method) {
            SpeedUpMethod.RBF -> additionalCost == null || additionalCost <= 0 || additionalCost.toULong() <= fundsForFee
            SpeedUpMethod.REDIRECT -> true // Fee comes from the original inputs, not wallet balance
            SpeedUpMethod.CPFP -> {
                if (additionalCost == null || additionalCost <= 0) {
                    true
                } else {
                    // Need - totalFunds >= fee + dustLimit (to have valid change output)
                    fundsForFee.toLong() >= additionalCost + dustLimit
                }
            }
        }

    // Check if parent output alone can cover fee + dust
    val parentCanCoverAlone =
        method == SpeedUpMethod.CPFP &&
            additionalCost != null &&
            cpfpSpendableOutput.toLong() > additionalCost + dustLimit

    // If parent can't cover alone, wallet UTXOs will be consolidated
    val willConsolidateWallet =
        method == SpeedUpMethod.CPFP &&
            additionalCost != null &&
            !parentCanCoverAlone &&
            canAfford

    // Fetch fee estimates when dialog opens
    LaunchedEffect(Unit) {
        onRefreshFees()
    }

    if (showCustomDestinationQrScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                showCustomDestinationQrScanner = false
                customDestinationInput =
                    when (val parsed = parseSendRecipient(code.trim())) {
                        is ParsedSendRecipient.Bitcoin -> parsed.address
                        else -> code.trim()
                    }
            },
            onDismiss = { showCustomDestinationQrScanner = false },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ProvideLocalizedResources {
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                color = DarkSurface,
            ) {
                Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
            ) {
                // Header
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Method description
                Text(
                    text = dialogDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Current fee info
                if (currentFeeRate != null || (currentFee != null && currentFee > 0UL)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkCard),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.loc_85507fe1),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (currentFeeRate != null) {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.balance_fee_rate_format,
                                            formatFeeRate(currentFeeRate),
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            if (currentFee != null && currentFee > 0UL) {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.balance_fee_amount_format,
                                            formatAmount(currentFee, useSats),
                                            denominationUnit,
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BitcoinOrange,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                FeeRateSection(
                    feeEstimationState = feeEstimationState,
                    currentFeeRate = appliedFeeRate,
                    minFeeRate = minFeeRate,
                    onFeeRateChange = { appliedFeeRate = it },
                    onRawCustomFeeRateChange = { rawCustomFeeRate = it },
                    onRefreshFees = onRefreshFees,
                    enabled = true,
                )

                if (isBelowMinFeeRate) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text =
                            stringResource(
                                R.string.balance_fee_rate_below_minimum_format,
                                formatFeeRate(minFeeRate),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                currentFeeRate?.takeIf { isBelowCurrentFeeRate }?.let { currentRate ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text =
                            stringResource(
                                R.string.balance_fee_rate_higher_than_current_format,
                                formatFeeRate(currentRate),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // New Transaction card (shows estimated fee info)
                if (appliedFeeRate > 0.0 && isValidFeeRate) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkCard),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                        ) {
                            Text(
                                text =
                                    when (method) {
                                        SpeedUpMethod.RBF -> stringResource(R.string.loc_ca3e4dcf)
                                        SpeedUpMethod.REDIRECT -> stringResource(R.string.loc_e5455471)
                                        SpeedUpMethod.CPFP -> stringResource(R.string.loc_42ccefb2)
                                    },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text =
                                    stringResource(
                                        R.string.balance_target_fee_rate_format,
                                        formatFeeRate(appliedFeeRate),
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                            )
                            if (additionalCost != null && additionalCost > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                val costLabel =
                                    if (method == SpeedUpMethod.CPFP) {
                                        stringResource(R.string.loc_4aade885)
                                    } else {
                                        stringResource(R.string.loc_c5f55bb2)
                                    }
                                Text(
                                    text =
                                        stringResource(
                                            R.string.balance_cost_amount_format,
                                            costLabel,
                                            formatAmount(additionalCost.toULong(), useSats),
                                            denominationUnit,
                                        ).trimEnd(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (canAfford) BitcoinOrange else ErrorRed,
                                )
                                if (method == SpeedUpMethod.CPFP) {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.balance_cpfp_estimate_format,
                                                formatFeeRate(appliedFeeRate),
                                                formatVBytes(estimatedChildVsize.toDouble()),
                                            ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    if (willConsolidateWallet) {
                                        Text(
                                            text = stringResource(R.string.loc_9081b0e6),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BitcoinOrange,
                                        )
                                    }
                                }
                                if (!canAfford) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (method == SpeedUpMethod.CPFP) {
                                        val needed = additionalCost + dustLimit
                                        Text(
                                            text = stringResource(R.string.loc_534e1eb2),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ErrorRed,
                                        )
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.balance_need_fee_dust_format,
                                                    formatAmount(needed.toULong(), useSats),
                                                    denominationUnit,
                                                ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ErrorRed,
                                        )
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.balance_have_output_wallet_format,
                                                    formatAmount(fundsForFee, useSats),
                                                    denominationUnit,
                                                ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    } else {
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.balance_insufficient_funds_available_format,
                                                    formatAmount(fundsForFee, useSats),
                                                    denominationUnit,
                                                ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ErrorRed,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (method == SpeedUpMethod.REDIRECT) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    useCustomDestinationAddress = !useCustomDestinationAddress
                                    if (!useCustomDestinationAddress) {
                                        customDestinationInput = ""
                                    }
                                }
                                .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = useCustomDestinationAddress,
                            onCheckedChange = {
                                useCustomDestinationAddress = it
                                if (!it) {
                                    customDestinationInput = ""
                                }
                            },
                            colors =
                                CheckboxDefaults.colors(
                                    checkedColor = BitcoinOrange,
                                    uncheckedColor = TextSecondary,
                                ),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.loc_ee7df965),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = useCustomDestinationAddress,
                        enter = expandVertically(),
                        exit = shrinkVertically(),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            IbisTextField(
                                value = customDestinationInput,
                                onValueChange = { customDestinationInput = it.trim() },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp),
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.loc_a18fd453),
                                        color = TextSecondary.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingIcon = {
                                    ScanPasteIcons(
                                        onScan = { showCustomDestinationQrScanner = true },
                                        onPaste = { text ->
                                            customDestinationInput =
                                                when (val parsed = parseSendRecipient(text)) {
                                                    is ParsedSendRecipient.Bitcoin -> parsed.address
                                                    else -> text
                                                }
                                        },
                                        tint = BitcoinOrange,
                                        scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                                    )
                                },
                                isError = customDestinationError != null,
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = if (customDestinationError != null) ErrorRed else BitcoinOrange,
                                        unfocusedBorderColor = if (customDestinationError != null) ErrorRed else BorderColor,
                                        cursorColor = BitcoinOrange,
                                    ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text =
                                    customDestinationError
                                        ?: (customDestinationHelperText
                                            ?: stringResource(R.string.loc_30261319)),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (customDestinationError != null) ErrorRed else TextSecondary,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Confirm button
                val canConfirm = isValidFeeRate && canAfford && customDestinationError == null && hasValidCustomDestination
                IbisPrimaryButton(
                    onClick = {
                        onConfirm(
                            appliedFeeRate,
                            if (method == SpeedUpMethod.REDIRECT && useCustomDestinationAddress) {
                                resolvedCustomDestination
                            } else {
                                null
                            },
                        )
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = canConfirm,
                    accentColor = BitcoinOrange,
                ) {
                    Text(
                        text =
                            when (method) {
                                SpeedUpMethod.RBF -> stringResource(R.string.loc_0c054d47)
                                SpeedUpMethod.CPFP -> stringResource(R.string.loc_0c054d47)
                                SpeedUpMethod.REDIRECT -> stringResource(R.string.loc_92f9c847)
                            },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))

                // Cancel button
                IbisButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.loc_51bac044),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun TransactionExplorerBadge(
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(tint.copy(alpha = 0.16f))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.loc_1e89ceb8),
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = stringResource(R.string.loc_f07d5799),
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Compact banner shown while unreviewed suspected-dust UTXOs exist.
 * Tapping Review opens the full UTXO list.
 */
@Composable
private fun DustReviewBanner(
    count: Int,
    onReview: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onReview)
                    .padding(IbisSpacing.RowRoomy),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = WarningYellow,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text =
                    if (count == 1) {
                        stringResource(R.string.dust_banner_single)
                    } else {
                        stringResource(R.string.dust_banner_format, count)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.dust_alert_review),
                style = MaterialTheme.typography.labelLarge,
                color = BitcoinOrange,
            )
        }
    }
}
